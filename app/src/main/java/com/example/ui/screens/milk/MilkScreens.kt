package com.example.ui.screens.milk

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.MilkEntryMode
import com.example.data.local.MilkShift
import com.example.data.local.WasteReason
import com.example.domain.milk.CameraReceiptClahePrep
import com.example.domain.milk.MilkCalculations
import com.example.domain.milk.OfflineCoopSmsParser
import com.example.domain.milk.PdfParsePreview
import com.example.domain.milk.YieldAnomalySeverity
import com.example.ui.components.AnimalFormPreset
import com.example.ui.components.AnimalSelectSheet
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun MilkHubScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val prods by vm.productions.collectAsState()
    val totalL = prods.sumOf { it.totalLiters }
    val soldL = prods.sumOf { it.soldLiters }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Milk Production & Co-op Slips", style = MaterialTheme.typography.headlineMedium)
            Text("Cumulative Logged: ${DairyFormatters.formatLiters(totalL)} (Sold: ${DairyFormatters.formatLiters(soldL)})", color = LocalDairyColors.current.mutedInk)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNavigate(DairyRoute.BiMonthlyMilkEntryRoute()) }, modifier = Modifier.weight(1f).height(58.dp).testTag("milk_bimonthly_btn")) { Text("Bi-Monthly Entry") }
                Button(onClick = { onNavigate(DairyRoute.IndividualMilkCopilotRoute()) }, modifier = Modifier.weight(1f).height(58.dp).testTag("milk_copilot_btn")) { Text("Cow Copilot") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.MilkSlipCameraOcrRoute) }, modifier = Modifier.weight(1f).height(52.dp).testTag("milk_ocr_btn")) { Text("Camera Slip OCR") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.CoopPdfImportReviewRoute) }, modifier = Modifier.weight(1f).height(52.dp).testTag("milk_pdf_btn")) { Text("Import Co-op PDF") }
            }
        }
        items(prods.take(20), key = { it.productionId }) { p ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${DairyFormatters.formatLiters(p.totalLiters)} (${p.entryMode} • ${p.entrySource})", style = MaterialTheme.typography.titleMedium)
                    Text("Sold ${"%.1f".format(p.soldLiters)}L • Calf ${"%.1f".format(p.calfLiters)}L • Home ${"%.1f".format(p.homeLiters)}L • Waste ${"%.1f".format(p.wasteLiters)}L")
                }
            }
        }
    }
}

@Composable
fun BiMonthlyMilkEntryScreen(vm: DairySathiViewModel, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    val suggestedCalf = remember(animals) { "%.1f".format(MilkCalculations.estimateCalfMilkLiters(animals) * 15) }

    var soldStr by remember { mutableStateOf("") }
    var calfStr by remember { mutableStateOf(suggestedCalf) }
    var homeStr by remember { mutableStateOf("15.0") }
    var wasteStr by remember { mutableStateOf("0.0") }
    var wasteReason by remember { mutableStateOf(WasteReason.NONE) }
    var priceStr by remember { mutableStateOf("48.0") }
    var fatStr by remember { mutableStateOf("4.5") }
    var showSmsDialog by remember { mutableStateOf(false) }
    var smsInput by remember { mutableStateOf("") }
    var smsStatus by remember { mutableStateOf<String?>(null) }

    val totalL = MilkCalculations.computeTotalMilk(
        soldStr.toDoubleOrNull() ?: 0.0,
        calfStr.toDoubleOrNull() ?: 0.0,
        homeStr.toDoubleOrNull() ?: 0.0,
        wasteStr.toDoubleOrNull() ?: 0.0
    )

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Track A: Sold-First Milk Entry", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showSmsDialog = true }, modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_sms_parser_btn")) {
            Text("Paste Co-op SMS (AMCS / Mandali GU-HI / Compact)")
        }
        if (!smsStatus.isNullOrBlank()) Text(smsStatus!!, color = LocalDairyColors.current.healthyGreen)

        OutlinedTextField(value = soldStr, onValueChange = { soldStr = it }, label = { Text("Sold to Dairy / Customers (Liters)") }, modifier = Modifier.fillMaxWidth().testTag("milk_sold_input"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = calfStr, onValueChange = { calfStr = it }, label = { Text("Calf Allocation (L)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = homeStr, onValueChange = { homeStr = it }, label = { Text("Home Use (L)") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = wasteStr, onValueChange = { wasteStr = it }, label = { Text("Waste / Spilled / Antibiotic Hold (L)") }, modifier = Modifier.fillMaxWidth())
        if ((wasteStr.toDoubleOrNull() ?: 0.0) > 0.0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(WasteReason.WITHDRAWAL, WasteReason.MASTITIS, WasteReason.SPILL).forEach { wr ->
                    FilterChip(selected = wasteReason == wr, onClick = { wasteReason = wr }, label = { Text(wr.name) })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = priceStr, onValueChange = { priceStr = it }, label = { Text("Price ₹/L (Optional)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = fatStr, onValueChange = { fatStr = it }, label = { Text("Avg Fat %") }, modifier = Modifier.weight(1f))
        }

        Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
            Text(
                "Total Herd Milk = ${DairyFormatters.formatLiters(totalL)} (Sold + Calf + Home + Waste)",
                modifier = Modifier.padding(14.dp),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Button(
            onClick = {
                val now = System.currentTimeMillis()
                scope.launch {
                    vm.container.milkRepository.saveProductionRecord(
                        farmerId = vm.activeFarmerId.value,
                        mode = MilkEntryMode.BI_MONTHLY,
                        animalId = null,
                        shift = MilkShift.FULL_DAY,
                        startDateMs = now - 14L * 86_400_000L,
                        endDateMs = now,
                        soldLiters = soldStr.toDoubleOrNull() ?: 0.0,
                        calfLiters = calfStr.toDoubleOrNull() ?: 0.0,
                        homeLiters = homeStr.toDoubleOrNull() ?: 0.0,
                        wasteLiters = wasteStr.toDoubleOrNull() ?: 0.0,
                        wasteReason = wasteReason,
                        pricePerLiter = priceStr.toDoubleOrNull(),
                        fat = fatStr.toDoubleOrNull(),
                        snf = null,
                        source = if (smsStatus != null) "SMS" else "MANUAL"
                    )
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_bimonthly_milk_btn")
        ) { Text("Save Bi-Monthly Cycle") }
    }

    if (showSmsDialog) {
        AlertDialog(
            onDismissRequest = { showSmsDialog = false },
            title = { Text("Offline Co-op SMS Parser") },
            text = {
                OutlinedTextField(value = smsInput, onValueChange = { smsInput = it }, label = { Text("Paste SMS from Amul / Banas / AMCS") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = OfflineCoopSmsParser.parse(smsInput)
                    if (parsed != null) {
                        soldStr = parsed.liters.toString()
                        parsed.fatPercent?.let { fatStr = it.toString() }
                        parsed.ratePerLiter?.let { priceStr = it.toString() }
                        smsStatus = "Parsed ${parsed.formatDetected}: ${parsed.liters}L" + if (parsed.mathMismatchAlert) " (Math check warning)" else ""
                    } else {
                        smsStatus = "Unrecognized SMS format"
                    }
                    showSmsDialog = false
                }) { Text("Parse SMS") }
            }
        )
    }
}

@Composable
fun IndividualMilkCopilotScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    val prods by vm.productions.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var litersStr by remember { mutableStateOf("") }

    val rollingAvg = remember(selected, prods) {
        val list = selected?.let { a -> prods.filter { it.animalId == a.animalId }.take(7) }.orEmpty()
        if (list.isEmpty()) 14.0 else list.sumOf { it.totalLiters } / list.size
    }
    val anomaly = remember(litersStr, rollingAvg) {
        litersStr.toDoubleOrNull()?.let { MilkCalculations.evaluateYieldDelta(it, rollingAvg) } ?: YieldAnomalySeverity.NONE
    }
    val woodsEst = remember(selected) { MilkCalculations.woodsCurveYield(dimDays = 60, peakYieldL = 18.0) }
    val dmi = remember(selected, litersStr) {
        MilkCalculations.recommendDailyDmiKg(selected?.weightKg ?: 450.0, litersStr.toDoubleOrNull() ?: rollingAvg)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Track B: Per-Cow Copilot & Wood's 305d Curve", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(selected?.let { "${it.name} (${it.earTag})" } ?: "Select Milking Cow / Buffalo")
        }
        Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("7d Avg Yield: ${"%.1f".format(rollingAvg)} L • Wood's Day-60 Curve Est: ${"%.1f".format(woodsEst)} L")
                Text("Recommended Dry Matter Intake (DMI): ${"%.1f".format(dmi)} kg/day")
            }
        }
        OutlinedTextField(value = litersStr, onValueChange = { litersStr = it }, label = { Text("Today Yield (Liters)") }, modifier = Modifier.fillMaxWidth())
        if (anomaly != YieldAnomalySeverity.NONE) {
            Surface(color = LocalDairyColors.current.urgentSurface, shape = MaterialTheme.shapes.small) {
                Text("YIELD TRIAGE (${anomaly.name}): Check mastitis, feed refusal, or estrus drop.", color = LocalDairyColors.current.urgentOnSurface, modifier = Modifier.padding(10.dp))
            }
        }
        Button(
            onClick = {
                val ani = selected ?: return@Button
                val l = litersStr.toDoubleOrNull() ?: return@Button
                val now = System.currentTimeMillis()
                scope.launch {
                    vm.container.milkRepository.saveProductionRecord(
                        farmerId = vm.activeFarmerId.value,
                        mode = MilkEntryMode.INDIVIDUAL_DAILY,
                        animalId = ani.animalId,
                        shift = MilkShift.FULL_DAY,
                        startDateMs = now,
                        endDateMs = now,
                        soldLiters = l,
                        calfLiters = 0.0,
                        homeLiters = 0.0,
                        wasteLiters = 0.0,
                        wasteReason = WasteReason.NONE,
                        pricePerLiter = null,
                        fat = null,
                        snf = null,
                        source = "COPILOT"
                    )
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight)
        ) { Text("Save Per-Cow Yield") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.MILKING_ONLY, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun MilkSlipCameraOcrScreen(vm: DairySathiViewModel, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewBmp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var status by remember { mutableStateOf("Pick or snap a dairy collection slip (auto-compressed <= 80 KB grayscale)") }
    var extractedText by remember { mutableStateOf("") }
    var extractedLiters by remember { mutableStateOf("") }

    var hasCameraPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCameraPerm = it }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val prepared = CameraReceiptClahePrep.compressGrayscaleHighContrast(raw)
                val bmp = BitmapFactory.decodeByteArray(prepared, 0, prepared.size) ?: return@launch
                previewBmp = bmp
                status = "Compressed to ${prepared.size / 1024} KB grayscale. Sending to Gemini OCR..."
                val res = vm.container.geminiAiRepository.extractMilkSlipFromBitmap(bmp)
                if (res.isSuccess) {
                    val o = res.getOrThrow()
                    extractedLiters = o.liters.toString()
                    extractedText = "Date: ${o.dateStr} | Shift: ${o.shift} | ${o.liters}L @ ₹${o.ratePerLiter}/L = ₹${o.totalAmount}"
                    status = "Gemini Structured OCR Complete"
                } else {
                    status = res.exceptionOrNull()?.message ?: "OCR failed — enter liters below."
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Milk Slip Camera / Photo OCR (Gemini Vision)", style = MaterialTheme.typography.titleLarge)
        if (previewBmp != null) {
            Image(bitmap = previewBmp!!.asImageBitmap(), contentDescription = "Processed Milk Slip", modifier = Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit)
        } else {
            Image(painter = painterResource(R.drawable.img_milk_slip_placeholder), contentDescription = "Receipt Placeholder", modifier = Modifier.fillMaxWidth().height(160.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop)
        }
        Text(status)
        if (extractedText.isNotBlank()) {
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Text(extractedText, modifier = Modifier.padding(12.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { if (!hasCameraPerm) permLauncher.launch(Manifest.permission.CAMERA) else picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).height(52.dp)) {
                Text(if (hasCameraPerm) "Pick Slip Photo" else "Allow Camera")
            }
            Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).height(52.dp).testTag("ocr_pick_photo_btn")) {
                Text("Select Slip Image")
            }
        }
        OutlinedTextField(value = extractedLiters, onValueChange = { extractedLiters = it }, label = { Text("Confirmed Liters (Sold)") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                val l = extractedLiters.toDoubleOrNull() ?: return@Button
                val now = System.currentTimeMillis()
                scope.launch {
                    vm.container.milkRepository.saveProductionRecord(vm.activeFarmerId.value, MilkEntryMode.BI_MONTHLY, null, MilkShift.FULL_DAY, now, now, l, 0.0, 0.0, 0.0, WasteReason.NONE, null, null, null, "CAMERA_OCR")
                    onSaved()
                }
            },
            enabled = extractedLiters.toDoubleOrNull() != null,
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight)
        ) { Text("Save OCR Slip Record") }
    }
}

@Composable
fun CoopPdfImportReviewScreen(vm: DairySathiViewModel, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<PdfParsePreview?>(null) }
    var fileName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Pick a Co-op 15-day / monthly passbook PDF") }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileName = uri.lastPathSegment ?: "coop_statement.pdf"
            scope.launch {
                val res = vm.container.spatialPdfParser.parsePdfUri(vm.activeFarmerId.value, uri)
                if (res.isSuccess) {
                    val p = res.getOrThrow()
                    preview = p
                    status = when {
                        p.isDuplicateImport -> "DUPLICATE WARNING: This PDF (SHA-256) was already imported!"
                        p.usedBitmapFallback -> "Scanned PDF detected — rendered ${p.fallbackBitmaps.size} pages at 200 DPI."
                        else -> "Parsed ${p.rows.size} pour rows • ${DairyFormatters.formatLiters(p.totalLiters)} • ${DairyFormatters.formatInr(p.totalAmount)}"
                    }
                } else {
                    status = res.exceptionOrNull()?.message ?: "Failed to parse PDF"
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Spatial (X,Y) Co-op PDF Importer", style = MaterialTheme.typography.titleLarge)
        Button(onClick = { pdfLauncher.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("pick_coop_pdf_btn")) {
            Text("Select Co-op PDF Statement")
        }
        Text(status)
        preview?.let { p ->
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(p.rows) { row ->
                    Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${row.pourDateKey} (${row.shift}) • ${row.liters}L • Fat ${row.fatPercent}% • ₹${row.amount}")
                            row.attentionReason?.let { Text(it, color = LocalDairyColors.current.criticalRed) }
                        }
                    }
                }
            }
            if (!p.isDuplicateImport && p.rows.isNotEmpty()) {
                Button(
                    onClick = {
                        scope.launch {
                            vm.container.milkRepository.commitPdfImportBatch(vm.activeFarmerId.value, fileName, "Dairy Co-op", p)
                            onSaved()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight)
                ) { Text("Commit ${p.rows.size} Rows & Auto-Income") }
            }
        }
    }
}
