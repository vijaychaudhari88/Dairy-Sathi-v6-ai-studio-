package com.example.domain.milk

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.room.withTransaction
import com.example.data.local.ActivityType
import com.example.data.local.AnimalStatus
import com.example.data.local.Base62IdGenerator
import com.example.data.local.DairySathiDatabase
import com.example.data.local.MilkEntryMode
import com.example.data.local.MilkShift
import com.example.data.local.TransactionTrack
import com.example.data.local.WasteReason
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.MilkCoopLedgerEntity
import com.example.data.local.entities.MilkImportBatchEntity
import com.example.data.local.entities.ProductionRecordEntity
import com.example.data.repository.SyncEngine
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

data class ParsedSmsSlip(
    val formatDetected: String,
    val pourDateKey: String,
    val shift: MilkShift,
    val liters: Double,
    val fatPercent: Double?,
    val snfPercent: Double?,
    val ratePerLiter: Double?,
    val totalAmount: Double?,
    val mathMismatchAlert: Boolean
)

data class ParsedPdfLedgerRow(
    val pourDateKey: String,
    val shift: MilkShift,
    val speciesLabel: String,
    val canIndex: Int,
    val liters: Double,
    val fatPercent: Double,
    val snfPercent: Double,
    val ratePerLiter: Double,
    val amount: Double,
    val mathDelta: Double,
    val requiresAttention: Boolean,
    val attentionReason: String?
)

data class PdfParsePreview(
    val sha256Hash: String,
    val isDuplicateImport: Boolean,
    val usedBitmapFallback: Boolean,
    val rows: List<ParsedPdfLedgerRow>,
    val totalLiters: Double,
    val totalAmount: Double,
    val fallbackBitmaps: List<Bitmap> = emptyList()
)

enum class YieldAnomalySeverity { NONE, MODERATE_DROP, SEVERE_DROP, SUSPICIOUS_SPIKE }

object MilkCalculations {
    /**
     * Track A Sold-First Equation: Total = Sold + Calf + Home + Waste.
     */
    fun computeTotalMilk(sold: Double, calf: Double, home: Double, waste: Double): Double =
        (sold + calf + home + waste).coerceAtLeast(0.0)

    fun estimateCalfMilkLiters(calves: List<AnimalEntity>, nowMs: Long = System.currentTimeMillis()): Double {
        return calves.filter { it.status == AnimalStatus.CALF && !it.sync.isDeleted }.sumOf { calf ->
            val ageDays = calf.dobEpochMs?.let { ((nowMs - it) / 86_400_000L).toInt() } ?: 45
            when {
                ageDays <= 30 -> 3.0
                ageDays <= 60 -> 2.5
                ageDays <= 90 -> 1.5
                else -> 0.5
            }
        }
    }

    /**
     * Wood's Incomplete Gamma 305-Day Lactation Curve: Y(t) = a * t^b * exp(-c * t)
     */
    fun woodsCurveYield(dimDays: Int, peakYieldL: Double = 18.0, a: Double = 11.5, b: Double = 0.22, c: Double = 0.0032): Double {
        val t = dimDays.coerceIn(1, 365).toDouble()
        val raw = a * t.pow(b) * exp(-c * t)
        val peakEstimate = a * (b / c).pow(b) * exp(-b)
        val scale = if (peakEstimate > 0) peakYieldL / peakEstimate else 1.0
        return (raw * scale).coerceAtLeast(0.0)
    }

    fun recommendDailyDmiKg(bodyWeightKg: Double, milkYieldLiters: Double): Double {
        val bw = bodyWeightKg.coerceIn(250.0, 900.0)
        return ((bw * 0.022) + (milkYieldLiters * 0.35)).coerceIn(6.0, 28.0)
    }

    fun evaluateYieldDelta(todayLiters: Double, rolling7dAvgLiters: Double): YieldAnomalySeverity {
        if (rolling7dAvgLiters <= 0.5) return YieldAnomalySeverity.NONE
        val deltaRatio = (todayLiters - rolling7dAvgLiters) / rolling7dAvgLiters
        return when {
            deltaRatio <= -0.30 -> YieldAnomalySeverity.SEVERE_DROP
            deltaRatio <= -0.15 -> YieldAnomalySeverity.MODERATE_DROP
            deltaRatio >= 0.50 -> YieldAnomalySeverity.SUSPICIOUS_SPIKE
            else -> YieldAnomalySeverity.NONE
        }
    }
}

/**
 * Offline <10ms Regex Co-op SMS Parser supporting Format A (AMCS English),
 * Format B (Mandali Gujarati/Devanagari), and Format C (Tabular Compact) + CF-M01 math check.
 */
object OfflineCoopSmsParser {
    private val amcsRegex = Regex(
        """(?:Dt|Date)[:\s]*([0-9]{1,2}[-/][0-9]{1,2}[-/][0-9]{2,4}).*?([ME]|Morning|Evening).*?(?:Qty|Wt|Milk)[:\s]*([0-9]+(?:\.[0-9]+)?)\s*(?:L|KG)?.*?(?:Fat)[:\s]*([0-9]+(?:\.[0-9]+)?)?(?:.*?SNF[:\s]*([0-9]+(?:\.[0-9]+)?)?)?(?:.*?Rate[:\s]*(?:Rs\.?|₹)?\s*([0-9]+(?:\.[0-9]+)?)?)?(?:.*?(?:Amt|Total)[:\s]*(?:Rs\.?|₹)?\s*([0-9]+(?:\.[0-9]+)?)?)?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val gujaratiHindiRegex = Regex(
        """(?:તા\.|दिनांक|તારીખ)[:\s]*([0-9]{1,2}[-/][0-9]{1,2}[-/][0-9]{2,4})?.*?(સવાર|સાંજ|सुबह|शाम|AM|PM|M|E).*?(?:દૂધ|લિટર|दूध|लीटर|Qty)[:\s]*([0-9]+(?:\.[0-9]+)?).*?(?:ફેટ|फैट|Fat)[:\s]*([0-9]+(?:\.[0-9]+)?)?(?:.*?(?:ભાવ|रकम|Amt|કુલ)[:\s₹]*([0-9]+(?:\.[0-9]+)?)?)?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val compactRegex = Regex(
        """([0-9]{1,2}/[0-9]{1,2})\s+([ME])\s+([0-9]+(?:\.[0-9]+)?)\s+([0-9]+(?:\.[0-9]+)?)\s+([0-9]+(?:\.[0-9]+)?)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(smsBody: String): ParsedSmsSlip? {
        val text = smsBody.trim()
        if (text.isEmpty()) return null

        amcsRegex.find(text)?.let { m ->
            val dt = m.groupValues[1]
            val shift = if (m.groupValues[2].startsWith("E", true)) MilkShift.EVENING else MilkShift.MORNING
            val liters = m.groupValues[3].toDoubleOrNull() ?: return null
            val fat = m.groupValues[4].toDoubleOrNull()
            val snf = m.groupValues[5].toDoubleOrNull()
            val rate = m.groupValues[6].toDoubleOrNull()
            val amt = m.groupValues[7].toDoubleOrNull()
            return buildResult("FORMAT_A_AMCS", dt, shift, liters, fat, snf, rate, amt)
        }

        gujaratiHindiRegex.find(text)?.let { m ->
            val dt = m.groupValues[1].ifBlank { "Today" }
            val shToken = m.groupValues[2]
            val shift = if (shToken.contains("સાંજ") || shToken.contains("शाम") || shToken.equals("E", true) || shToken.equals("PM", true)) {
                MilkShift.EVENING
            } else MilkShift.MORNING
            val liters = m.groupValues[3].toDoubleOrNull() ?: return null
            val fat = m.groupValues[4].toDoubleOrNull()
            val amt = m.groupValues[5].toDoubleOrNull()
            return buildResult("FORMAT_B_MANDALI_REGIONAL", dt, shift, liters, fat, null, null, amt)
        }

        compactRegex.find(text)?.let { m ->
            val dt = m.groupValues[1]
            val shift = if (m.groupValues[2].equals("E", true)) MilkShift.EVENING else MilkShift.MORNING
            val liters = m.groupValues[3].toDoubleOrNull() ?: return null
            val fat = m.groupValues[4].toDoubleOrNull()
            val amt = m.groupValues[5].toDoubleOrNull()
            return buildResult("FORMAT_C_COMPACT", dt, shift, liters, fat, null, null, amt)
        }

        return null
    }

    private fun buildResult(
        format: String,
        dateKey: String,
        shift: MilkShift,
        liters: Double,
        fat: Double?,
        snf: Double?,
        rate: Double?,
        amount: Double?
    ): ParsedSmsSlip {
        val mismatch = if (rate != null && amount != null && liters > 0.0) {
            abs((liters * rate) - amount) > 2.0
        } else false
        return ParsedSmsSlip(format, dateKey, shift, liters, fat, snf, rate, amount, mismatch)
    }
}

object CameraReceiptClahePrep {
    /**
     * Converts captured camera frame to high-contrast grayscale JPEG <= 80 KB for crisp OCR accuracy & minimal bandwidth.
     */
    fun compressGrayscaleHighContrast(rawBytes: ByteArray, maxBytes: Int = 80 * 1024): ByteArray {
        val src = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return rawBytes
        val maxEdge = 1280f
        val scale = minOf(1f, maxEdge / maxOf(src.width, src.height))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true)
        } else src

        val outBmp = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        val paint = Paint().apply {
            val gray = ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.45f
            val shift = -0.5f * contrast * 255f + 128f
            val cm = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, shift,
                    0f, contrast, 0f, 0f, shift,
                    0f, 0f, contrast, 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            gray.postConcat(cm)
            colorFilter = ColorMatrixColorFilter(gray)
        }
        canvas.drawBitmap(scaled, 0f, 0f, paint)

        var quality = 85
        var result: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            outBmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            result = baos.toByteArray()
            quality -= 10
        } while (result.size > maxBytes && quality >= 30)
        return result
    }
}

class SpatialCoopPdfParser(private val context: Context, private val db: DairySathiDatabase) {

    private data class WordPos(val text: String, val x: Float, val y: Float)

    suspend fun parsePdfUri(farmerId: String, uri: Uri): Result<PdfParsePreview> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected PDF")
            val sha = MessageDigest.getInstance("SHA-256").digest(rawBytes).joinToString("") { "%02x".format(it) }
            val duplicate = db.healthMilkFinanceDao().findImportBatchByHash(farmerId, sha) != null

            PDFBoxResourceLoader.init(context.applicationContext)
            val rows = mutableListOf<ParsedPdfLedgerRow>()
            var scannedFallbackBitmaps = emptyList<Bitmap>()

            PDDocument.load(rawBytes.inputStream()).use { doc ->
                val allWords = mutableListOf<WordPos>()
                val stripper = object : PDFTextStripper() {
                    override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                        if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return
                        val first = textPositions.first()
                        allWords += WordPos(text.trim(), first.xDirAdj, first.yDirAdj)
                    }
                }
                stripper.getText(doc)

                if (allWords.size >= 8) {
                    val lineGroups = clusterWordsByY(allWords, tolerancePx = 6f)
                    lineGroups.forEach { line ->
                        val sorted = line.sortedBy { it.x }
                        parseLineWords(sorted)?.let { rows += it }
                    }
                }
            }

            // Fallback to native PdfRenderer at 200 DPI if scanned image PDF (0 text positions extracted)
            val usedFallback = rows.isEmpty()
            if (usedFallback) {
                scannedFallbackBitmaps = renderPdfPagesToBitmaps(uri, maxPages = 3)
            }

            PdfParsePreview(
                sha256Hash = sha,
                isDuplicateImport = duplicate,
                usedBitmapFallback = usedFallback,
                rows = rows,
                totalLiters = rows.sumOf { it.liters },
                totalAmount = rows.sumOf { it.amount },
                fallbackBitmaps = scannedFallbackBitmaps
            )
        }
    }

    private fun clusterWordsByY(words: List<WordPos>, tolerancePx: Float): List<List<WordPos>> {
        val sorted = words.sortedBy { it.y }
        val lines = mutableListOf<MutableList<WordPos>>()
        for (w in sorted) {
            val target = lines.lastOrNull { abs(it.first().y - w.y) <= tolerancePx }
            if (target != null) target += w else lines += mutableListOf(w)
        }
        return lines
    }

    private fun parseLineWords(words: List<WordPos>): ParsedPdfLedgerRow? {
        val joined = words.joinToString(" ") { it.text }
        val dateMatch = Regex("""([0-9]{1,2}[-/][0-9]{1,2}[-/][0-9]{2,4})""").find(joined) ?: return null
        val nums = words.mapNotNull { it.text.replace(",", "").toDoubleOrNull() }
        if (nums.size < 4) return null
        val shift = when {
            joined.contains("E", ignoreCase = true) || joined.contains("PM", ignoreCase = true) -> MilkShift.EVENING
            else -> MilkShift.MORNING
        }
        val species = if (joined.contains("BUF", ignoreCase = true) || joined.contains("BH", ignoreCase = true)) "BUFFALO" else "COW"
        val liters = nums[0]
        val fat = nums.getOrElse(1) { 4.2 }
        val snf = nums.getOrElse(2) { 8.5 }
        val rate = nums.getOrElse(3) { 42.0 }
        val amount = nums.last()
        val delta = (liters * rate) - amount
        val mismatch = abs(delta) > 2.5
        return ParsedPdfLedgerRow(
            pourDateKey = dateMatch.groupValues[1],
            shift = shift,
            speciesLabel = species,
            canIndex = 1,
            liters = liters,
            fatPercent = fat,
            snfPercent = snf,
            ratePerLiter = rate,
            amount = amount,
            mathDelta = delta,
            requiresAttention = mismatch,
            attentionReason = if (mismatch) "Math check mismatch (Δ₹${"%.1f".format(abs(delta))})" else null
        )
    }

    private fun renderPdfPagesToBitmaps(uri: Uri, maxPages: Int): List<Bitmap> {
        val list = mutableListOf<Bitmap>()
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return list
        pfd.use {
            PdfRenderer(it).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        // ~200 DPI scaled safely
                        val w = (page.width * 2).coerceIn(800, 1800)
                        val h = (page.height * 2).coerceIn(1000, 2400)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        list += bmp
                    }
                }
            }
        }
        return list
    }
}

class MilkRepository(
    private val db: DairySathiDatabase,
    private val syncEngine: SyncEngine
) {
    suspend fun saveProductionRecord(
        farmerId: String,
        mode: MilkEntryMode,
        animalId: String?,
        shift: MilkShift,
        startDateMs: Long,
        endDateMs: Long,
        soldLiters: Double,
        calfLiters: Double,
        homeLiters: Double,
        wasteLiters: Double,
        wasteReason: WasteReason,
        pricePerLiter: Double?,
        fat: Double?,
        snf: Double?,
        source: String,
        notes: String = "",
        isMockData: Boolean = false
    ): ProductionRecordEntity = withContext(Dispatchers.IO) {
        val total = MilkCalculations.computeTotalMilk(soldLiters, calfLiters, homeLiters, wasteLiters)
        val revenue = pricePerLiter?.takeIf { it > 0.0 && soldLiters > 0.0 }?.let { soldLiters * it }
        val txnId = if (revenue != null && revenue > 0.0) Base62IdGenerator.newId("txn") else null

        val rec = ProductionRecordEntity(
            farmerId = farmerId,
            entryMode = mode,
            animalId = animalId,
            shift = shift,
            periodStartDate = startDateMs,
            periodEndDate = endDateMs,
            totalLiters = total,
            soldLiters = soldLiters,
            calfLiters = calfLiters,
            homeLiters = homeLiters,
            wasteLiters = wasteLiters,
            wasteReason = wasteReason,
            pricePerLiter = pricePerLiter,
            totalRevenue = revenue,
            fatPercent = fat,
            snfPercent = snf,
            entrySource = source,
            linkedTransactionId = txnId,
            notes = notes,
            isMockData = isMockData
        )
        db.withTransaction {
            db.healthMilkFinanceDao().upsertProduction(rec)
            if (txnId != null && revenue != null) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        transactionId = txnId,
                        farmerId = farmerId,
                        track = TransactionTrack.INCOME,
                        masterCategoryId = "inc_milk",
                        leafCategoryId = "inc_milk_leaf_1",
                        amount = revenue,
                        transactionDate = endDateMs,
                        animalId = animalId,
                        isAutoGenerated = true,
                        sourceRecordId = rec.productionId,
                        sourceCollection = "production_records",
                        notes = "Milk Sale (${com.example.ui.theme.DairyFormatters.formatLiters(soldLiters)})",
                        isMockData = isMockData
                    )
                )
            }
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animalId,
                    activityType = ActivityType.MILK_RECORDED,
                    title = "Milk recorded: ${com.example.ui.theme.DairyFormatters.formatLiters(total)}",
                    subtitle = "Sold ${"%.1f".format(soldLiters)}L • Waste ${"%.1f".format(wasteLiters)}L",
                    entrySource = source,
                    relatedRecordId = rec.productionId,
                    isMockData = isMockData
                )
            )
        }
        syncEngine.enqueueChange(farmerId, "production_records", rec.productionId, 3, mapOf("totalLiters" to total.toString()), isMockData = isMockData)
        rec
    }

    suspend fun commitPdfImportBatch(
        farmerId: String,
        fileName: String,
        coopName: String,
        preview: PdfParsePreview
    ): MilkImportBatchEntity = withContext(Dispatchers.IO) {
        val batch = MilkImportBatchEntity(
            farmerId = farmerId,
            fileName = fileName,
            sha256Hash = preview.sha256Hash,
            coopName = coopName,
            rowCount = preview.rows.size,
            totalLiters = preview.totalLiters,
            totalAmount = preview.totalAmount
        )
        val ledgerRows = preview.rows.map { r ->
            MilkCoopLedgerEntity(
                farmerId = farmerId,
                importBatchId = batch.importBatchId,
                pourDateKey = r.pourDateKey,
                shift = r.shift,
                speciesLabel = r.speciesLabel,
                canIndex = r.canIndex,
                liters = r.liters,
                fatPercent = r.fatPercent,
                snfPercent = r.snfPercent,
                ratePerLiter = r.ratePerLiter,
                amount = r.amount,
                rowMathDelta = r.mathDelta,
                requiresAttention = r.requiresAttention,
                attentionReason = r.attentionReason
            )
        }
        db.withTransaction {
            db.healthMilkFinanceDao().insertImportBatch(batch)
            db.healthMilkFinanceDao().insertCoopLedgerRows(ledgerRows)
            if (preview.totalAmount > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.INCOME,
                        masterCategoryId = "inc_milk",
                        leafCategoryId = "inc_milk_leaf_1",
                        amount = preview.totalAmount,
                        transactionDate = System.currentTimeMillis(),
                        vendorOrParty = coopName.ifBlank { "Milk Co-op" },
                        isAutoGenerated = true,
                        sourceRecordId = batch.importBatchId,
                        sourceCollection = "milk_import_batches",
                        notes = "PDF Co-op Import: $fileName (${preview.rows.size} rows)"
                    )
                )
            }
        }
        batch
    }
}
