package com.example.ui.screens.finance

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ClaimStatus
import com.example.data.local.PaymentStatus
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.DebtRecordEntity
import com.example.data.local.entities.InsuranceClaimEntity
import com.example.domain.finance.FinanceCalculators
import com.example.ui.components.AnimalFormPreset
import com.example.ui.components.AnimalSelectSheet
import com.example.ui.components.FinanceCalcKeypad
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.MonoDigitsStyle
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun FinanceDashboardScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val txns by vm.transactions.collectAsState()
    val debts by vm.debts.collectAsState()
    val prods by vm.productions.collectAsState()
    val dairy = LocalDairyColors.current
    val mask = vm.userPrefs.collectAsState().value.privacyMaskAmounts
    val kpis = remember(txns, debts, prods) {
        FinanceCalculators.computeKpis(txns, debts, prods.sumOf { it.totalLiters })
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Financial P&L, COP/L & Inventory", style = MaterialTheme.typography.headlineMedium) }
        item {
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Income: ${DairyFormatters.formatInr(kpis.totalIncome, mask)} • Expense: ${DairyFormatters.formatInr(kpis.totalExpense, mask)}")
                    Text(
                        "Net Profit: ${DairyFormatters.formatInr(kpis.netProfit, mask)}",
                        style = MonoDigitsStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (kpis.netProfit >= 0) dairy.healthyGreen else dairy.criticalRed
                    )
                    Text("COP: ${DairyFormatters.formatInr(kpis.costPerLiter, mask)}/L • Break-Even: ${"%.1f".format(kpis.breakEvenLitersPerDay)} L/day")
                    Text("Udhar Payable: ${DairyFormatters.formatInr(kpis.openPayables, mask)} • Receivable: ${DairyFormatters.formatInr(kpis.openReceivables, mask)}")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onNavigate(DairyRoute.AddEditTransactionRoute("EXPENSE")) }, modifier = Modifier.weight(1f).height(56.dp).testTag("fin_add_exp_btn")) { Text("+ Expense") }
                Button(onClick = { onNavigate(DairyRoute.AddEditTransactionRoute("INCOME")) }, modifier = Modifier.weight(1f).height(56.dp).testTag("fin_add_inc_btn")) { Text("+ Income") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.FeedStockRoute) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Feed Stock") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.DebtsUdharRoute) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Udhar/KCC") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.InsuranceHubRoute) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Insurance") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.AnimalRoiMatrixRoute) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Animal ROI Matrix") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.AllTransactionsRoute) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("All (${txns.size})") }
            }
        }
        items(txns.take(15), key = { it.transactionId }) { t ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.notes.ifBlank { t.masterCategoryId }, style = MaterialTheme.typography.titleMedium)
                        Text("${t.track} • ${DairyFormatters.formatDate(t.transactionDate)}")
                    }
                    Text(
                        DairyFormatters.formatInr(t.amount, mask),
                        style = MonoDigitsStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (t.track == TransactionTrack.INCOME) dairy.financeIncomeAccent else dairy.financeExpenseAccent
                    )
                }
            }
        }
    }
}

@Composable
fun AddEditTransactionScreen(vm: DairySathiViewModel, initialTrack: String, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val categories by vm.financialCategories.collectAsState()
    var track by remember { mutableStateOf(enumValues<TransactionTrack>().firstOrNull { it.name == initialTrack } ?: TransactionTrack.EXPENSE) }
    var expr by remember { mutableStateOf("") }
    var selectedMaster by remember(track, categories) {
        mutableStateOf(categories.firstOrNull { it.track == track && it.depth == 1 }?.categoryId ?: "exp_misc")
    }
    var vendor by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val accent = when (track) {
        TransactionTrack.INCOME -> LocalDairyColors.current.financeIncomeAccent
        TransactionTrack.EXPENSE -> LocalDairyColors.current.financeExpenseAccent
        TransactionTrack.DEBT_LOAN -> LocalDairyColors.current.financeDebtAccent
    }
    val masters = remember(categories, track) { categories.filter { it.track == track && it.depth == 1 } }
    val parsedTags = remember(notes) { FinanceCalculators.parseHashtagItems(notes) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TransactionTrack.entries.forEach { t ->
                FilterChip(selected = track == t, onClick = { track = t }, label = { Text(t.name) }, modifier = Modifier.weight(1f).height(48.dp))
            }
        }
        FinanceCalcKeypad(expression = expr, onExpressionChange = { expr = it }, accentColor = accent)

        Text("Category", style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            masters.forEach { c ->
                FilterChip(selected = selectedMaster == c.categoryId, onClick = { selectedMaster = c.categoryId }, label = { Text(c.nameEn) })
            }
        }

        OutlinedTextField(value = vendor, onValueChange = { vendor = it }, label = { Text("Vendor / Dairy / Party Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Note Workspace (#kapasiya 450, #mineral 200)") },
            modifier = Modifier.fillMaxWidth().testTag("txn_notes_input")
        )
        if (parsedTags.isNotEmpty()) {
            Text("Parsed Tags: " + parsedTags.joinToString(" • ") { "#${it.hashtag} (${it.itemText})" }, color = LocalDairyColors.current.mutedInk)
        }
        if (!errorMsg.isNullOrBlank()) Text(errorMsg!!, color = LocalDairyColors.current.criticalRed)

        Button(
            onClick = {
                val amount = FinanceCalculators.evaluateExpression(expr)
                if (amount == null || amount <= 0.0) {
                    errorMsg = "Enter valid amount > ₹0"
                    return@Button
                }
                scope.launch {
                    val res = vm.container.financeInsuranceRepository.saveTransaction(
                        farmerId = vm.activeFarmerId.value,
                        track = track,
                        masterCategoryId = selectedMaster,
                        leafCategoryId = null,
                        amount = amount,
                        dateMs = System.currentTimeMillis(),
                        vendorOrParty = vendor,
                        paymentStatus = PaymentStatus.COMPLETED,
                        notes = notes
                    )
                    if (res.isSuccess) onSaved() else errorMsg = res.exceptionOrNull()?.message
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_transaction_btn")
        ) { Text("Save ${track.name}") }
    }
}

@Composable
fun AllTransactionsScreen(vm: DairySathiViewModel) {
    val txns by vm.transactions.collectAsState()
    val mask = vm.userPrefs.collectAsState().value.privacyMaskAmounts
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("All Transactions (${txns.size})", style = MaterialTheme.typography.titleLarge) }
        items(txns, key = { it.transactionId }) { t ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.notes.ifBlank { t.masterCategoryId }, style = MaterialTheme.typography.titleMedium)
                        Text("${t.track} • ${t.vendorOrParty.orEmpty()} • ${DairyFormatters.formatDate(t.transactionDate)}")
                    }
                    Text(DairyFormatters.formatInr(t.amount, mask), style = MonoDigitsStyle)
                }
            }
        }
    }
}

@Composable
fun ManageCategoriesScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val cats by vm.financialCategories.collectAsState()
    var newName by remember { mutableStateOf("") }
    var track by remember { mutableStateOf(TransactionTrack.EXPENSE) }
    var status by remember { mutableStateOf<String?>(null) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("2-Depth Hybrid Categories (Levenshtein Dedupe)", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionTrack.entries.forEach { t -> FilterChip(selected = track == t, onClick = { track = t }, label = { Text(t.name) }) }
            }
            OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("New Custom Category") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Button(onClick = {
                scope.launch {
                    val res = vm.container.financeInsuranceRepository.createOrDedupeCategory(vm.activeFarmerId.value, track, null, newName)
                    status = if (res.isSuccess) { newName = ""; "Added custom category" } else res.exceptionOrNull()?.message
                }
            }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Add Custom Folder") }
            if (!status.isNullOrBlank()) Text(status!!)
        }
        items(cats.filter { it.track == track }, key = { it.categoryId }) { c ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${if (c.depth == 2) "  ↳ " else ""}${c.nameEn} (${c.nameGu})")
                    if (!c.isSystemDefault) Text("Custom")
                }
            }
        }
    }
}

@Composable
fun FeedStockScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val stocks by vm.feedStock.collectAsState()
    var name by remember { mutableStateOf("") }
    var kg by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("CONCENTRATE") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Feed Inventory & Transition Anionic Stock", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Feed Item (Kapasiya / Maize / Silage)") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = kg, onValueChange = { kg = it }, label = { Text("Qty (kg)") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Total Cost (₹)") }, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("CONCENTRATE", "GREEN_FODDER", "ANIONIC_SALT").forEach { c ->
                    FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                }
            }
            Button(onClick = {
                val q = kg.toDoubleOrNull() ?: return@Button
                scope.launch {
                    vm.container.financeInsuranceRepository.saveFeedPurchaseAndStock(vm.activeFarmerId.value, name.ifBlank { "Cattle Feed" }, cat, q, cost.toDoubleOrNull() ?: 0.0)
                    name = ""; kg = ""; cost = ""
                }
            }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Add Stock & Auto-Expense") }
        }
        items(stocks, key = { it.stockId }) { s ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${s.name} (${s.category})", style = MaterialTheme.typography.titleMedium)
                    Text("Remaining: ${s.quantityKg} kg • Low Alert < ${s.lowStockThresholdKg} kg")
                }
            }
        }
    }
}

@Composable
fun DebtsUdharScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val debts by vm.debts.collectAsState()
    var party by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf("PAYABLE") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Udhar & KCC Loan Aging", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PAYABLE", "RECEIVABLE", "KCC_LOAN").forEach { d -> FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d) }) }
            }
            OutlinedTextField(value = party, onValueChange = { party = it }, label = { Text("Party / Bank Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Principal (₹)") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                val amt = amount.toDoubleOrNull() ?: return@Button
                scope.launch {
                    vm.container.db.healthMilkFinanceDao().upsertDebt(
                        DebtRecordEntity(farmerId = vm.activeFarmerId.value, direction = direction, partyName = party.ifBlank { "Agro Store" }, principalAmount = amt, remainingAmount = amt, dueDate = System.currentTimeMillis() + 15L * 86_400_000L)
                    )
                    party = ""; amount = ""
                }
            }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Add Udhar / Loan Entry") }
        }
        items(debts, key = { it.debtId }) { d ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${d.partyName} (${d.direction}) — ${FinanceCalculators.udharAgingBucket(d)}", style = MaterialTheme.typography.titleMedium)
                    Text("Remaining: ${DairyFormatters.formatInr(d.remainingAmount)} • Due: ${DairyFormatters.formatDate(d.dueDate)}")
                }
            }
        }
    }
}

@Composable
fun AnimalRoiMatrixScreen(vm: DairySathiViewModel) {
    val animals by vm.activeAnimals.collectAsState()
    val txns by vm.transactions.collectAsState()
    val milkRev = txns.filter { it.track == TransactionTrack.INCOME && it.masterCategoryId == "inc_milk" }.sumOf { it.amount }
    val rows = remember(animals, txns, milkRev) { FinanceCalculators.computeAnimalRoi(animals, txns, milkRev) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Per-Animal ROI & ALU Overhead Matrix", style = MaterialTheme.typography.titleLarge) }
        items(rows, key = { it.animal.animalId }) { r ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${r.animal.name} (${r.animal.earTag}) • ALU ${r.aluWeight}", style = MaterialTheme.typography.titleMedium)
                    Text("Rev ${DairyFormatters.formatInr(r.attributedRevenue, includeDecimals = false)} | Direct ${DairyFormatters.formatInr(r.directExpense, includeDecimals = false)} | Net ${DairyFormatters.formatInr(r.netContribution, includeDecimals = false)}")
                }
            }
        }
    }
}

@Composable
fun InsuranceHubScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val policies by vm.policies.collectAsState()
    val claims by vm.claims.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("INS v3.3.0 Livestock Insurance & Claims", style = MaterialTheme.typography.titleLarge) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNavigate(DairyRoute.AddEditPolicyRoute()) }, modifier = Modifier.weight(1f).height(54.dp)) { Text("+ Add Policy") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.InsuranceClaimsRoute()) }, modifier = Modifier.weight(1f).height(54.dp)) { Text("Claims (${claims.size})") }
            }
        }
        items(policies, key = { it.policyId }) { p ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Policy #${p.policyNumber} (${p.earTagSnapshot})", style = MaterialTheme.typography.titleMedium)
                    Text("${p.providerName} • Sum Insured: ₹${p.sumInsured} • Status: ${p.status}")
                }
            }
        }
    }
}

@Composable
fun AddEditPolicyScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var selected by remember { mutableStateOf(animals.firstOrNull()) }
    var showPicker by remember { mutableStateOf(false) }
    var polNum by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("New India Assurance") }
    var sumInsured by remember { mutableStateOf("75000") }
    var premium by remember { mutableStateOf("2200") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Add Livestock Insurance Policy", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text(selected?.let { "${it.name} (${it.earTag})" } ?: "Select Animal")
        }
        OutlinedTextField(value = polNum, onValueChange = { polNum = it }, label = { Text("Policy Number") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("Insurer / Scheme") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = sumInsured, onValueChange = { sumInsured = it }, label = { Text("Sum Insured (₹)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = premium, onValueChange = { premium = it }, label = { Text("Annual Premium (₹)") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            val ani = selected ?: return@Button
            val now = System.currentTimeMillis()
            scope.launch {
                vm.container.financeInsuranceRepository.upsertPolicy(vm.activeFarmerId.value, ani, polNum.ifBlank { "NDLM-${now % 10000}" }, provider, sumInsured.toLongOrNull() ?: 50000L, premium.toDoubleOrNull() ?: 0.0, now, now + 365L * 86_400_000L)
                onSaved()
            }
        }, modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight)) { Text("Save Policy") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.INSURANCE_ACTIVE, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun InsuranceClaimsScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val claims by vm.claims.collectAsState()
    var ifsc by remember { mutableStateOf("SBIN0001234") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Forward-Only Insurance Claims FSM", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = ifsc, onValueChange = { ifsc = it }, label = { Text("Bank IFSC (AAAA0BBBBBB)") }, modifier = Modifier.fillMaxWidth())
            if (!statusMsg.isNullOrBlank()) Text(statusMsg!!, color = LocalDairyColors.current.criticalRed)
        }
        items(claims, key = { it.claimId }) { cl ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Claim #${cl.claimId} • Status: ${cl.status}", style = MaterialTheme.typography.titleMedium)
                    Text("Requested: ₹${cl.claimAmountRequested} • Paid: ₹${cl.paidAmount ?: 0}")
                    val nextTarget = when (cl.status) {
                        ClaimStatus.DRAFT -> ClaimStatus.FILED
                        ClaimStatus.FILED -> ClaimStatus.UNDER_REVIEW
                        ClaimStatus.UNDER_REVIEW -> ClaimStatus.APPROVED
                        ClaimStatus.APPROVED, ClaimStatus.PARTIAL -> ClaimStatus.PAID
                        else -> null
                    }
                    if (nextTarget != null) {
                        Button(onClick = {
                            scope.launch {
                                val res = vm.container.financeInsuranceRepository.advanceClaimStatus(cl, nextTarget, cl.claimAmountRequested, ifsc)
                                if (res.isFailure) statusMsg = res.exceptionOrNull()?.message else statusMsg = null
                            }
                        }) { Text("Advance → ${nextTarget.name}") }
                    }
                }
            }
        }
    }
}
