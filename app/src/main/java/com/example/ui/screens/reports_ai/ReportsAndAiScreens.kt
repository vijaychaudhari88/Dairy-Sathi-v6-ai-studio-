package com.example.ui.screens.reports_ai

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.seed.BundledAssetsLoader
import com.example.data.repository.AiStreamState
import com.example.domain.reports.ReportCatalog
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.MonoDigitsStyle
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun ReportsHubScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val scope = rememberCoroutineScope()
    var exportStatus by remember { mutableStateOf<String?>(null) }
    val zipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                val res = vm.container.reportsEngine.exportAll20ReportsZipToSaf(vm.activeFarmerId.value, uri)
                exportStatus = if (res.isSuccess) "Exported all 20 PDF reports in ZIP cleanly." else res.exceptionOrNull()?.message
            }
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("20 Offline PDF Reports Center", style = MaterialTheme.typography.headlineMedium)
            Button(
                onClick = { zipLauncher.launch("DairySathi_20_Reports_${System.currentTimeMillis()}.zip") },
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("export_all_20_reports_btn")
            ) { Text("Export All 20 PDFs as Bulk ZIP") }
            if (!exportStatus.isNullOrBlank()) Text(exportStatus!!, color = LocalDairyColors.current.healthyGreen)
        }
        items(ReportCatalog.all20Reports, key = { it.id }) { def ->
            Card(onClick = { onNavigate(DairyRoute.ReportViewerRoute(def.id)) }, border = cardBorderStroke(), modifier = Modifier.fillMaxWidth().testTag("report_card_${def.id}")) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("${def.id}. ${def.title}", style = MaterialTheme.typography.titleMedium)
                    Text("${def.category} • ${def.subtitle}", color = LocalDairyColors.current.mutedInk)
                }
            }
        }
    }
}

@Composable
fun ReportViewerScreen(vm: DairySathiViewModel, reportId: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("Loading Report...") }
    var lines by remember { mutableStateOf<List<String>>(emptyList()) }
    var pdfMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reportId) {
        val (def, loaded) = vm.container.reportsEngine.generateReportLines(vm.activeFarmerId.value, reportId)
        title = "${def.id}. ${def.title}"
        lines = loaded
    }

    val pdfSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bytes = vm.container.reportsEngine.renderPdfBytes(title, lines)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.onSuccess { pdfMessage = "PDF saved successfully!" }
                    .onFailure { pdfMessage = it.message }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Button(onClick = { pdfSaver.launch("Report_$reportId.pdf") }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_single_pdf_btn")) {
            Text("Save Report as PDF")
        }
        if (!pdfMessage.isNullOrBlank()) Text(pdfMessage!!, color = LocalDairyColors.current.healthyGreen)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(lines) { line ->
                Text(line, style = MonoDigitsStyle)
            }
        }
    }
}

@Composable
fun AiChatScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val aiState by vm.aiState.collectAsState()
    var prompt by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Dairy Sathi Vet & Profit Co-pilot", style = MaterialTheme.typography.headlineMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Why did milk drop after calving?",
                "Mastitis ICAR herbal EVP options",
                "How to reduce feed cost per liter?",
                "Repeat breeder cow mineral plan"
            ).forEach { chip ->
                AssistChip(onClick = { prompt = chip; vm.askGeminiAdvisor(chip) }, label = { Text(chip) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onNavigate(DairyRoute.OfflineHealthTreeRoute) }, modifier = Modifier.weight(1f)) { Text("Offline Vet Tree") }
            OutlinedButton(onClick = { onNavigate(DairyRoute.AiHistorySavedRoute) }, modifier = Modifier.weight(1f)) { Text("Clinical Audit Log") }
        }

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (val st = aiState) {
                is AiStreamState.Idle -> {
                    Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                        Text("Ask anything about your herd, mastitis, close-up ration, breeding, or cost per liter. PII (phone/bank/IFSC) is auto-stripped before sending.", modifier = Modifier.padding(14.dp))
                    }
                }
                is AiStreamState.Loading -> CircularProgressIndicator()
                is AiStreamState.Streaming -> {
                    if (st.redCordEmergency) EmergencyBanner()
                    Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                        Text(st.text, modifier = Modifier.padding(14.dp))
                    }
                }
                is AiStreamState.Success -> {
                    if (st.redCordEmergency) EmergencyBanner()
                    Card(border = cardBorderStroke(MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Model: ${st.modelUsed}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(st.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                is AiStreamState.Error -> {
                    Card(colors = CardDefaults.cardColors(containerColor = LocalDairyColors.current.criticalSurface), modifier = Modifier.fillMaxWidth()) {
                        Text(st.message, color = LocalDairyColors.current.criticalOnSurface, modifier = Modifier.padding(14.dp))
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Ask Dairy Sathi AI...") },
                modifier = Modifier.weight(1f).testTag("ai_chat_input")
            )
            Button(
                onClick = { if (prompt.isNotBlank()) vm.askGeminiAdvisor(prompt) },
                modifier = Modifier.height(56.dp).testTag("ai_chat_send_btn")
            ) { Text("Ask") }
        }
    }
}

@Composable
private fun EmergencyBanner() {
    Card(colors = CardDefaults.cardColors(containerColor = LocalDairyColors.current.criticalRed), modifier = Modifier.fillMaxWidth()) {
        Text("RED-CORD EMERGENCY DETECTED: Contact your Veterinarian immediately — stabilize animal & avoid forceful intervention.", color = Color.White, modifier = Modifier.padding(12.dp))
    }
}

@Composable
fun AiHistorySavedScreen(vm: DairySathiViewModel) {
    val logs = vm.container.db.healthMilkFinanceDao().observeAiHealthAudits(vm.activeFarmerId.collectAsState().value).collectAsState(initial = emptyList()).value
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Clinical & Financial AI Audit History (2-Yr Retention)", style = MaterialTheme.typography.titleLarge) }
        items(logs, key = { it.auditId }) { log ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(log.queryPrompt, style = MaterialTheme.typography.titleMedium)
                    Text("${log.modelUsed} • Math Fixes: ${log.mathCorrectionsApplied} • ${DairyFormatters.formatDateTime(log.queriedAt)}", color = LocalDairyColors.current.mutedInk)
                    Spacer(Modifier.height(4.dp))
                    Text(log.sanitizedResponse.take(260))
                }
            }
        }
    }
}

@Composable
fun OfflineHealthTreeScreen(context: Context = LocalContext.current) {
    val itemsList = remember { BundledAssetsLoader.loadOfflineHealthTree(context) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("100% Offline Veterinary Decision Tree", style = MaterialTheme.typography.titleLarge) }
        items(itemsList, key = { it.id }) { cond ->
            Card(
                border = cardBorderStroke(if (cond.emergencyRedCord) LocalDairyColors.current.criticalRed else null),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${cond.title} [${cond.severity}]", style = MaterialTheme.typography.titleMedium)
                    cond.triageSteps.forEachIndexed { i, step -> Text("${i + 1}. $step") }
                }
            }
        }
    }
}
