package com.example.data.local

import androidx.room.ColumnInfo
import java.security.SecureRandom
import kotlin.math.abs

object Base62IdGenerator {
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private val rng = SecureRandom()

    fun newId(prefix: String = ""): String {
        val now = System.currentTimeMillis()
        val timeChars = encodeBase62(now, 8)
        val randChars = buildString(12) {
            repeat(12) {
                append(ALPHABET[rng.nextInt(ALPHABET.length)])
            }
        }
        val raw = "$timeChars$randChars"
        return if (prefix.isNotBlank()) "${prefix}_${raw.take(16)}" else raw
    }

    private fun encodeBase62(value: Long, length: Int): String {
        var v = abs(value)
        val chars = CharArray(length)
        for (i in length - 1 downTo 0) {
            chars[i] = ALPHABET[(v % 62L).toInt()]
            v /= 62L
        }
        return String(chars)
    }
}

enum class SyncStatus {
    LOCAL_ONLY,
    PENDING_UPLOAD,
    SYNCED,
    CONFLICT,
    EXCLUDED
}

enum class TimestampConfidence {
    DEVICE_UNVERIFIED,
    NTP_CALIBRATED,
    SERVER_CONFIRMED
}

data class SyncMetadata(
    val userRecordedAt: Long = System.currentTimeMillis(),
    val serverNormalizedAt: Long = System.currentTimeMillis(),
    val timestampConfidence: TimestampConfidence = TimestampConfidence.DEVICE_UNVERIFIED,
    val firebaseSynced: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val deviceLastModified: String = "local_device",
    @ColumnInfo(defaultValue = "0")
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    @ColumnInfo(defaultValue = "4.3.0")
    val schemaVersion: String = "4.3.0"
)

class ClockDriftCalibrator {
    private val samples = ArrayDeque<Long>(5)

    @Synchronized
    fun recordServerSample(serverTimeMs: Long, deviceTimeMs: Long = System.currentTimeMillis()): Long {
        val offset = serverTimeMs - deviceTimeMs
        if (samples.size >= 5) {
            samples.removeFirst()
        }
        samples.addLast(offset)
        return averageOffsetMs()
    }

    @Synchronized
    fun averageOffsetMs(): Long {
        if (samples.isEmpty()) return 0L
        return samples.sum() / samples.size
    }

    @Synchronized
    fun normalize(deviceTimeMs: Long = System.currentTimeMillis()): Long = deviceTimeMs + averageOffsetMs()

    @Synchronized
    fun hasSignificantDrift(): Boolean = abs(averageOffsetMs()) > 3_600_000L
}
