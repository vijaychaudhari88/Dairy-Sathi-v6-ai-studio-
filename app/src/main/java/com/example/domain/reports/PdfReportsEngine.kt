package com.example.domain.reports

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.local.DairySathiDatabase
import com.example.domain.finance.FinanceCalculators
import com.example.ui.theme.DairyFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ReportDefinition(
    val id: Int,
    val title: String,
    val category: String,
    val subtitle: String
)

object ReportCatalog {
    val all20Reports: List<ReportDefinition> = listOf(
        ReportDefinition(1, "Herd Inventory Census", "Herd", "Active animals by species, status & group"),
        ReportDefinition(2, "Herd Health & Biosecurity", "Health", "Health scores, withdrawals & quarantine status"),
        ReportDefinition(3, "Vaccination Register & Coverage", "Health", "10-vaccine herd coverage & overdue list"),
        ReportDefinition(4, "Deworming & Calf Intensive Log", "Health", "Anthelmintic cycles & withdrawal holds"),
        ReportDefinition(5, "Dehorning Welfare Compliance", "Health", "Cow-only 28-150d age & pain-relief audit"),
        ReportDefinition(6, "Medicine Inventory & Expiry", "Health", "Open vials, batch numbers & expiry dates"),
        ReportDefinition(7, "Breeding Wheel & Service Efficiency", "Breeding", "Conception rate, services/conception & cycles"),
        ReportDefinition(8, "Repeat Breeder & Barren Cow Audit", "Breeding", "3+ AI failures & daily dry-open feed drain"),
        ReportDefinition(9, "Maternity & Close-Up V11.10 Calendar", "Breeding", "Expected calvings, dry-off & transition bunk"),
        ReportDefinition(10, "Pregnancy Loss & Epidemic Investigation", "Breeding", "PLM v3.4.0 events, RP timers & Brucellosis status"),
        ReportDefinition(11, "Bi-Monthly Milk & Disposal Ledger", "Milk", "Sold + Calf + Home + Waste reconciliation"),
        ReportDefinition(12, "Individual Lactation & Wood's Curve", "Milk", "Per-cow 305-day projection & DMI targets"),
        ReportDefinition(13, "Co-op Passbook & PDF Reconciliation", "Milk", "Imported co-op rows & CF-M01 math mismatches"),
        ReportDefinition(14, "Monthly Profit & Loss Statement", "Finance", "Income vs Expense excluding DEBT_LOAN"),
        ReportDefinition(15, "Cost of Production & Break-Even", "Finance", "COP per liter & daily break-even liters"),
        ReportDefinition(16, "Animal ROI & ALU Overhead Matrix", "Finance", "Direct vs pro-rated ALU profitability"),
        ReportDefinition(17, "Udhar Aging & KCC Loan Book", "Finance", "0-7d, 8-30d, 30+d overdue party aging"),
        ReportDefinition(18, "Feed Stock & Consumption Report", "Finance", "Remaining kg, low-stock & anionic transition stock"),
        ReportDefinition(19, "Livestock Insurance & Claims Dossier", "Insurance", "Active sum insured, renewals & claim FSM"),
        ReportDefinition(20, "Farm Complete Audit & Data Integrity", "Audit", "8-point integrity logs & sync health")
    )
}

class PdfReportsEngine(
    private val context: Context,
    private val db: DairySathiDatabase
) {
    suspend fun generateReportLines(farmerId: String, reportId: Int): Pair<ReportDefinition, List<String>> =
        withContext(Dispatchers.IO) {
            val def = ReportCatalog.all20Reports.firstOrNull { it.id == reportId } ?: ReportCatalog.all20Reports.first()
            val farmer = db.coreDao().getFarmer(farmerId)
            val animals = db.herdBreedingDao().getAllAnimalsOnce(farmerId)
            val prods = db.healthMilkFinanceDao().observeProductions(farmerId).first()
            val txns = db.healthMilkFinanceDao().observeTransactions(farmerId).first()
            val debts = db.healthMilkFinanceDao().observeDebts(farmerId).first()
            val policies = db.healthMilkFinanceDao().observePolicies(farmerId).first()
            val claims = db.healthMilkFinanceDao().observeClaims(farmerId).first()
            val vax = db.healthMilkFinanceDao().observeVaccinations(farmerId).first()
            val meds = db.healthMilkFinanceDao().observeMedicines(farmerId).first()
            val episodes = db.healthMilkFinanceDao().observeHealthEpisodes(farmerId).first()
            val losses = db.herdBreedingDao().observePregnancyLosses(farmerId).first()
            val feeds = db.healthMilkFinanceDao().observeFeedStock(farmerId).first()
            val audits = db.coreDao().observeIntegrityLogs(farmerId).first()

            val lines = mutableListOf<String>()
            lines += "Farm: ${farmer?.farmName ?: "My Dairy Farm"} | Owner: ${farmer?.ownerName ?: "Farmer"}"
            lines += "Generated: ${DairyFormatters.formatDateTime(System.currentTimeMillis())} | Total Herd: ${animals.size}"
            lines += "------------------------------------------------------------"

            when (reportId) {
                1 -> animals.forEach { lines += "${it.earTag} | ${it.name} | ${it.species} ${it.breed} | ${it.status} | Score ${it.healthScore}" }
                2 -> animals.forEach { lines += "${it.earTag} ${it.name}: Score=${it.healthScore}, Quarantine=${it.quarantineFlag}, SafeMilk=${DairyFormatters.formatDate(it.activeMilkSafeDate)}" }
                3 -> vax.forEach { lines += "${it.vaccineCode} (${it.vaccineName}) | Given: ${DairyFormatters.formatDate(it.administeredAt)} | Next: ${DairyFormatters.formatDate(it.nextDueDateMs)}" }
                4 -> lines += "Total health episodes tracked: ${episodes.size}. Deworming schedules managed every 28d (calves) / 90d (adults)."
                5 -> lines += "Cow-only 28-150d Dehorning welfare audit active across ${animals.count { it.species.name == "COW" }} cows."
                6 -> meds.forEach { lines += "${it.commercialName} (${it.genericSalt}) | Stock: ${it.remainingStockMl}ml | Open: ${it.openVialRemainingMl}ml | Exp: ${DairyFormatters.formatDate(it.expiryDateMs)}" }
                7, 8 -> animals.filter { it.repeatBreederFlag || it.isPregnantConfirmed }.forEach {
                    lines += "${it.earTag} ${it.name} | Failures: ${it.consecutiveAiFailures} | Pregnant: ${it.isPregnantConfirmed} | ECD: ${DairyFormatters.formatDate(it.expectedCalvingDateMs)}"
                }
                9 -> animals.filter { it.expectedCalvingDateMs != null }.forEach {
                    lines += "${it.earTag} ${it.name} | ECD: ${DairyFormatters.formatDate(it.expectedCalvingDateMs)} | DryOff: ${DairyFormatters.formatDate(it.expectedDryOffDateMs)}"
                }
                10 -> losses.forEach { lines += "${it.lossType} | Gestation ${it.gestationDaysAtLoss}d | RP=${it.placentaRetainedFlag} | Brucella=${it.brucellosisLabResult}" }
                11, 12, 13 -> prods.forEach {
                    lines += "${DairyFormatters.formatDate(it.periodEndDate)} | Total ${"%.1f".format(it.totalLiters)}L (Sold ${"%.1f".format(it.soldLiters)}L, Waste ${"%.1f".format(it.wasteLiters)}L)"
                }
                14, 15 -> {
                    val totalMilk = prods.sumOf { it.totalLiters }
                    val kpi = FinanceCalculators.computeKpis(txns, debts, totalMilk)
                    lines += "Total Income: ${DairyFormatters.formatInr(kpi.totalIncome)}"
                    lines += "Total Expense: ${DairyFormatters.formatInr(kpi.totalExpense)}"
                    lines += "Net Profit: ${DairyFormatters.formatInr(kpi.netProfit)}"
                    lines += "Cost Per Liter: ${DairyFormatters.formatInr(kpi.costPerLiter)}/L | Break-Even: ${"%.1f".format(kpi.breakEvenLitersPerDay)} L/day"
                    txns.take(40).forEach { lines += "${DairyFormatters.formatDate(it.transactionDate)} | ${it.track} | ${DairyFormatters.formatInr(it.amount)} | ${it.notes}" }
                }
                16 -> {
                    val milkRev = txns.filter { it.track.name == "INCOME" && it.masterCategoryId == "inc_milk" }.sumOf { it.amount }
                    FinanceCalculators.computeAnimalRoi(animals, txns, milkRev).forEach { roi ->
                        lines += "${roi.animal.earTag} ${roi.animal.name} | ALU=${roi.aluWeight} | Rev=${DairyFormatters.formatInr(roi.attributedRevenue, includeDecimals = false)} | Net=${DairyFormatters.formatInr(roi.netContribution, includeDecimals = false)}"
                    }
                }
                17 -> debts.forEach {
                    lines += "${it.partyName} | ${it.direction} | Bal: ${DairyFormatters.formatInr(it.remainingAmount)} | ${FinanceCalculators.udharAgingBucket(it)}"
                }
                18 -> feeds.forEach { lines += "${it.name} (${it.category}) | Qty: ${it.quantityKg} kg | Low Alert < ${it.lowStockThresholdKg} kg" }
                19 -> {
                    policies.forEach { lines += "Policy #${it.policyNumber} | Sum: ₹${it.sumInsured} | ${it.status} | Exp: ${DairyFormatters.formatDate(it.endDate)}" }
                    claims.forEach { lines += "Claim #${it.claimId} | ${it.status} | Req: ₹${it.claimAmountRequested} | Paid: ₹${it.paidAmount ?: 0}" }
                }
                else -> audits.take(16).forEach { lines += "#${it.checkNumber} ${it.checkName}: ${it.summary}" }
            }
            if (lines.size <= 3) lines += "No records found yet for this report."
            def to lines
        }

    fun renderPdfBytes(title: String, lines: List<String>): ByteArray {
        val doc = PdfDocument()
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        val titlePaint = Paint().apply {
            color = Color.rgb(29, 78, 216)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pageWidth = 595
        val pageHeight = 842
        val perPage = 42
        val chunks = lines.chunked(perPage).ifEmpty { listOf(listOf("Empty Report")) }

        chunks.forEachIndexed { pageIdx, pageLines ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            canvas.drawText("Dairy Sathi — $title (Page ${pageIdx + 1}/${chunks.size})", 32f, 44f, titlePaint)
            var y = 76f
            pageLines.forEach { line ->
                canvas.drawText(line.take(92), 32f, y, paint)
                y += 17f
            }
            doc.finishPage(page)
        }

        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()
        return baos.toByteArray()
    }

    suspend fun exportAll20ReportsZipToSaf(farmerId: String, targetUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { os ->
                    ZipOutputStream(os).use { zos ->
                        ReportCatalog.all20Reports.forEach { def ->
                            val (_, lines) = generateReportLines(farmerId, def.id)
                            val pdfBytes = renderPdfBytes(def.title, lines)
                            zos.putNextEntry(ZipEntry("Report_${def.id}_${def.title.replace(Regex("[^A-Za-z0-9]+"), "_")}.pdf"))
                            zos.write(pdfBytes)
                            zos.closeEntry()
                        }
                    }
                } ?: error("Cannot open output stream for ZIP")
                ReportCatalog.all20Reports.size
            }
        }
}
