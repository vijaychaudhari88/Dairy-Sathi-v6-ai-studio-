package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.data.local.DairySathiDatabase
import com.example.data.local.entities.QueryCacheEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.roundToInt

class QueryCacheManager(private val db: DairySathiDatabase) {
    private val maxCacheBytes = 50L * 1024L * 1024L

    suspend fun getOrCompute(
        key: String,
        tag: String,
        ttlMs: Long,
        compute: suspend () -> String
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = db.coreDao().getValidCache(key, now)
        if (existing != null) {
            db.coreDao().touchCache(key, now)
            return@withContext existing.payloadJson
        }
        val computed = compute()
        val byteSize = computed.toByteArray(Charsets.UTF_8).size
        db.coreDao().putCache(
            QueryCacheEntity(
                cacheKey = key,
                tag = tag,
                payloadJson = computed,
                byteSize = byteSize,
                createdAt = now,
                lastAccessedAt = now,
                expiresAt = now + ttlMs
            )
        )
        enforceLruBudget()
        computed
    }

    suspend fun invalidateByTag(tag: String) {
        db.coreDao().invalidateCacheTag(tag)
    }

    suspend fun pruneExpired() {
        db.coreDao().pruneExpiredCache(System.currentTimeMillis())
    }

    private suspend fun enforceLruBudget() {
        var total = db.coreDao().totalCacheBytes()
        var guard = 0
        while (total > maxCacheBytes && guard < 10) {
            db.coreDao().evictOldestCacheEntries(50)
            total = db.coreDao().totalCacheBytes()
            guard++
        }
    }

    companion object {
        const val TTL_HERD_LIST_MS = 5L * 60_000L
        const val TTL_ANALYTICS_MS = 15L * 60_000L
        const val TTL_WEATHER_RATES_MS = 6L * 3_600_000L
        const val TTL_AI_ADVISORY_MS = 24L * 3_600_000L
        const val TTL_REPORTS_MS = 30L * 60_000L
    }
}

data class StoredPhotoResult(
    val fullPath: String,
    val microThumbBase64: String,
    val sizeBytes: Long,
    val sha256: String
)

class MediaStorageManager(private val context: Context) {
    private val mediaDir = File(context.filesDir, "dairy_media").apply { mkdirs() }
    private val receiptsDir = File(context.filesDir, "receipts_tmp").apply { mkdirs() }
    private val maxMediaBudgetBytes = 500L * 1024L * 1024L

    suspend fun compressAndSavePhoto(uri: Uri, prefix: String = "photo"): Result<StoredPhotoResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: error("Unable to open image stream")
                val rawBytes = inputStream.use { it.readBytes() }
                val decoded = decodeDownsampledBitmap(rawBytes, maxEdgePx = 1600)
                    ?: error("Invalid image data")

                val fileName = "${prefix}_${System.currentTimeMillis()}.webp"
                val outFile = File(mediaDir, fileName)
                ByteArrayOutputStream().use { baos ->
                    @Suppress("DEPRECATION")
                    val format = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        Bitmap.CompressFormat.WEBP
                    }
                    decoded.compress(format, 88, baos)
                    val bytes = baos.toByteArray()
                    outFile.writeBytes(bytes)
                }

                // 64x64 micro-thumbnail <= 1.5 KB for cross-device instant preview
                val thumbBmp = Bitmap.createScaledBitmap(decoded, 64, 64, true)
                val thumbBytes = ByteArrayOutputStream().use { baos ->
                    @Suppress("DEPRECATION")
                    val fmt = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        Bitmap.CompressFormat.WEBP
                    }
                    thumbBmp.compress(fmt, 60, baos)
                    baos.toByteArray()
                }
                val thumbB64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)
                val sha = MessageDigest.getInstance("SHA-256")
                    .digest(outFile.readBytes())
                    .joinToString("") { "%02x".format(it) }

                enforceMediaLruBudget()
                StoredPhotoResult(
                    fullPath = outFile.absolutePath,
                    microThumbBase64 = thumbB64,
                    sizeBytes = outFile.length(),
                    sha256 = sha
                )
            }
        }

    fun getMediaUsageBytes(): Long = mediaDir.listFiles()?.sumOf { it.length() } ?: 0L

    fun purgeTempReceiptsOlderThan(hours: Int = 48) {
        val cutoff = System.currentTimeMillis() - hours * 3_600_000L
        receiptsDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun enforceMediaLruBudget() {
        val files = mediaDir.listFiles()?.sortedBy { it.lastModified() }?.toMutableList() ?: return
        var total = files.sumOf { it.length() }
        while (total > maxMediaBudgetBytes && files.isNotEmpty()) {
            val oldest = files.removeAt(0)
            total -= oldest.length()
            oldest.delete()
        }
    }

    private fun decodeDownsampledBitmap(bytes: ByteArray, maxEdgePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (longest / sampleSize > maxEdgePx * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val curLongest = max(bmp.width, bmp.height)
        if (curLongest <= maxEdgePx) return bmp
        val scale = maxEdgePx.toFloat() / curLongest.toFloat()
        return Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * scale).roundToInt().coerceAtLeast(1),
            (bmp.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    }
}
