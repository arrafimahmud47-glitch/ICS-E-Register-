package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.FinancialTransaction
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.print.PrintTemplateType
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.FinancialSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FinancialRegisterScreen(
    language: AppLanguage,
    userRole: UserRole,
    transactions: List<FinancialTransaction>,
    summary: FinancialSummary,
    parseTakaToPaisa: (String) -> Long?,
    onAddTransaction: (FinancialTransaction) -> Unit,
    onUpdateAudited: (String, String, String, Long) -> Unit,
    onPrintLedger: (PrintTemplateType) -> Unit,
    canLoadMore: Boolean = false,
    onLoadMore: () -> Unit = {}
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    var activeTab by remember { mutableStateOf("CASHBOOK") } // CASHBOOK, INCOME, EXPENDITURE
    var showAddDialog by remember { mutableStateOf(false) }
    var correctionTarget by remember { mutableStateOf<FinancialTransaction?>(null) }

    val filtered = remember(transactions, activeTab) {
        when (activeTab) {
            "INCOME" -> transactions.filter { it.typeEnum() == TransactionType.INCOME }
            "EXPENDITURE" -> transactions.filter { it.typeEnum() == TransactionType.EXPENDITURE }
            else -> transactions
        }
    }

    Scaffold(
        floatingActionButton = {
            if (userRole.canEdit()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = DeepForestGreen,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_transaction_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.newEntry)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Balance Formula Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepForestGreen)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(strings.currentBalance, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                                Text(
                                    BilingualStrings.formatBdt(summary.currentBalancePaisa, language),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(onClick = {
                                val tpl = when (activeTab) {
                                    "INCOME" -> PrintTemplateType.INCOME_REGISTER
                                    "EXPENDITURE" -> PrintTemplateType.EXPENDITURE_REGISTER
                                    else -> PrintTemplateType.CASHBOOK
                                }
                                onPrintLedger(tpl)
                            }) {
                                Icon(Icons.Filled.Print, contentDescription = strings.printNow, tint = Color.White)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${strings.openingBalance}: ${BilingualStrings.formatBdt(summary.openingBalancePaisa, language)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                "${if (bn) "মাসিক নিট" else "Monthly Net"}: ${BilingualStrings.formatBdt(summary.monthlyNetPaisa, language)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "+ ${strings.monthlyIncome}: ${BilingualStrings.formatBdt(summary.totalIncomePaisa, language)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB7E4C7)
                            )
                            Text(
                                "- ${strings.monthlyExpense}: ${BilingualStrings.formatBdt(summary.totalExpensePaisa, language)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFFDAD6)
                            )
                        }
                    }
                }
            }

            // Category Breakdown
            if (summary.categoryTotals.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (bn) "খাতভিত্তিক হিসাব" else "Category-Wise Breakdown",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val maxAbs = summary.categoryTotals.values.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1L) ?: 1L
                            summary.categoryTotals.entries.take(5).forEach { (cat, net) ->
                                Column {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(cat, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            BilingualStrings.formatBdt(net, language),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (net >= 0) StatusIncome else StatusExpense
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (kotlin.math.abs(net).toFloat() / maxAbs.toFloat()).coerceIn(0.05f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = if (net >= 0) StatusIncome else StatusExpense
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Separate Income & Expenditure Statement Tables
            if (transactions.isNotEmpty()) {
                item {
                    val incList = transactions.filter { it.typeEnum() == TransactionType.INCOME }
                    val expList = transactions.filter { it.typeEnum() == TransactionType.EXPENDITURE }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (bn) "আয় ও ব্যয় পৃথক সারণী (BDT)" else "Separate Income & Expenditure Statement (BDT)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (bn) "আয় টেবিল (${incList.size}টি এন্ট্রি)" else "Income Table (${incList.size} entries)",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusIncome,
                                fontWeight = FontWeight.SemiBold
                            )
                            incList.take(4).forEach { row ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${row.category} (${row.reference})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text(BilingualStrings.formatBdt(row.amountPaisa, language), style = MaterialTheme.typography.bodySmall, color = StatusIncome, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text(
                                text = if (bn) "ব্যয় টেবিল (${expList.size}টি এন্ট্রি)" else "Expenditure Table (${expList.size} entries)",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusExpense,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            expList.take(4).forEach { row ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${row.category} • ${row.txDate} (${row.reference})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text(BilingualStrings.formatBdt(row.amountPaisa, language), style = MaterialTheme.typography.bodySmall, color = StatusExpense, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Register Tabs
            item {
                FilterChipStrip(
                    options = listOf(
                        "CASHBOOK" to if (bn) "ক্যাশবুক" else "Cashbook",
                        "INCOME" to if (bn) "আয় রেজিস্টার" else "Income",
                        "EXPENDITURE" to if (bn) "ব্যয় রেজিস্টার" else "Expenditure"
                    ),
                    selectedKey = activeTab,
                    onSelect = { activeTab = it }
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyRegisterState(strings.emptyStateTitle, strings.emptyStateHint, Icons.Filled.AccountBalanceWallet)
                }
            } else {
                items(filtered, key = { it.id }) { tx ->
                    val isIncome = tx.typeEnum() == TransactionType.INCOME
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tx.reference} • ${tx.category}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(BilingualStrings.formatDateDisplay(tx.txDate, language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "${if (isIncome) "+" else "-"}${BilingualStrings.formatBdt(tx.amountPaisa, language)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isIncome) StatusIncome else StatusExpense
                                )
                            }
                            if (tx.description.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(tx.description, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (tx.receiptName.isNotBlank()) {
                                Text(
                                    "${if (bn) "রশিদ" else "Receipt"}: ${tx.receiptName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (tx.revisionCount > 0L) {
                                Spacer(Modifier.height(6.dp))
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                    Text(
                                        text = "${strings.auditTrail} (#${tx.revisionCount}): ${tx.correctionNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            if (userRole.canEdit()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { correctionTarget = tx }) {
                                        Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (bn) "সংশোধন নোট" else "Audited Correction")
                                    }
                                }
                            }
                        }
                    }
                }
                if (canLoadMore) {
                    item {
                        OutlinedButton(
                            onClick = onLoadMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("load_more_transactions_button")
                        ) {
                            Text(if (bn) "আরও লেনদেন লোড করুন" else "Load More Entries")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            language = language,
            existingTransactions = transactions,
            parseTakaToPaisa = parseTakaToPaisa,
            onDismiss = { showAddDialog = false },
            onSave = { tx ->
                onAddTransaction(tx)
                showAddDialog = false
            }
        )
    }

    correctionTarget?.let { target ->
        var newDesc by remember { mutableStateOf(target.description) }
        var reason by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { correctionTarget = null },
            title = { Text(strings.auditTrail) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (bn) "আর্থিক নিরাপত্তা নীতির কারণে টাকার পরিমাণ পরিবর্তন বা মুছে ফেলা যায় না। শুধু বিবরণ ও সংশোধনের কারণ অডিট ইতিহাসে যুক্ত হবে।"
                        else "Amounts cannot be silently altered or deleted. Update description with a mandatory audit correction reason.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = newDesc,
                        onValueChange = { newDesc = it },
                        label = { Text(if (bn) "সংশোধিত বিবরণ" else "Updated Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; err = null },
                        label = { Text(if (bn) "সংশোধনের কারণ *" else "Correction Reason *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.trim().isEmpty()) {
                        err = if (bn) "কারণ উল্লেখ করা আবশ্যক" else "Correction reason is required"
                        return@Button
                    }
                    onUpdateAudited(target.id, newDesc, reason, target.revisionCount)
                    correctionTarget = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { correctionTarget = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun AddTransactionDialog(
    language: AppLanguage,
    existingTransactions: List<FinancialTransaction>,
    parseTakaToPaisa: (String) -> Long?,
    onDismiss: () -> Unit,
    onSave: (FinancialTransaction) -> Unit
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    var txType by remember { mutableStateOf(TransactionType.INCOME) }
    var txDate by remember { mutableStateOf(today) }
    var reference by remember { mutableStateOf("TX-${today.take(4)}-${(existingTransactions.size + 1).toString().padStart(3, '0')}") }
    var category by remember { mutableStateOf(if (bn) "অনুদান" else "Grant") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var receiptName by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedPaisa = parseTakaToPaisa(amountText)
    val isDuplicate = parsedPaisa != null && existingTransactions.any {
        it.txDate == txDate.trim() &&
            it.txType == txType.name &&
            it.category.equals(category.trim(), ignoreCase = true) &&
            it.amountPaisa == parsedPaisa
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newEntry) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMsg != null) Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                if (isDuplicate) {
                    Surface(color = StatusWarning.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.duplicateTxWarning, style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = txType == TransactionType.INCOME,
                        onClick = { txType = TransactionType.INCOME },
                        label = { Text(if (bn) "আয় (+)" else "Income (+)") }
                    )
                    FilterChip(
                        selected = txType == TransactionType.EXPENDITURE,
                        onClick = { txType = TransactionType.EXPENDITURE },
                        label = { Text(if (bn) "ব্যয় (-)" else "Expense (-)") }
                    )
                }
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text(if (bn) "ভাউচার / সূত্র *" else "Reference *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = txDate, onValueChange = { txDate = it }, label = { Text(if (bn) "তারিখ" else "Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(if (bn) "খাত *" else "Category *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text(if (bn) "পরিমাণ (BDT ৳) *" else "Amount (BDT ৳) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(if (bn) "বিবরণ / উদ্দেশ্য" else "Description / Purpose") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = receiptName, onValueChange = { receiptName = it }, label = { Text(if (bn) "রশিদ নম্বর / ফাইল" else "Receipt Attachment Ref") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reference.trim().isEmpty()) { errorMsg = strings.refRequiredError; return@Button }
                    val paisa = parseTakaToPaisa(amountText)
                    if (paisa == null || paisa <= 0L) { errorMsg = strings.amountInvalidError; return@Button }
                    onSave(
                        FinancialTransaction(
                            txType = txType.name,
                            txDate = txDate.ifBlank { today },
                            reference = reference,
                            category = category.ifBlank { "General" },
                            amountPaisa = paisa,
                            description = description,
                            receiptName = receiptName
                        )
                    )
                },
                modifier = Modifier.testTag("save_tx_button")
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
