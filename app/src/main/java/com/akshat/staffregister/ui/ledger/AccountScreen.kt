package com.akshat.staffregister.ui.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.core.paiseToInput
import com.akshat.staffregister.domain.BalanceCalculator
import com.akshat.staffregister.domain.PayoutInfo
import com.akshat.staffregister.domain.model.LedgerType
import com.akshat.staffregister.ui.common.EmployeeFormDialog
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.label
import com.akshat.staffregister.ui.common.rememberContainer

private sealed interface FormMode {
    data object Add : FormMode
    data class Edit(val row: LedgerDisplayRow) : FormMode
}

private data class PendingTx(
    val editId: String?,
    val type: LedgerType,
    val date: String,
    val amountPaise: Long,
    val note: String?,
    val baseBalancePaise: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(employeeId: String, onOpenDate: (String) -> Unit, onBack: () -> Unit) {
    val container = rememberContainer()
    val vm: AccountViewModel = viewModel(
        key = "account-$employeeId",
        factory = SimpleFactory { AccountViewModel(container, employeeId) }
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val employee = state.employee

    var menuOpen by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showDeactivate by remember { mutableStateOf(false) }
    var formMode by remember { mutableStateOf<FormMode?>(null) }
    var pending by remember { mutableStateOf<PendingTx?>(null) }
    var actionRow by remember { mutableStateOf<LedgerDisplayRow?>(null) }
    var deleteRow by remember { mutableStateOf<LedgerDisplayRow?>(null) }

    fun commit(p: PendingTx) {
        if (p.editId == null) vm.addTransaction(p.type, p.date, p.amountPaise, p.note)
        else vm.updateTransaction(p.editId, p.type, p.date, p.amountPaise, p.note)
        pending = null
        formMode = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(employee?.name ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (employee != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit details") },
                                    onClick = { menuOpen = false; showEdit = true }
                                )
                                if (employee.isActive) {
                                    DropdownMenuItem(
                                        text = { Text("Deactivate") },
                                        onClick = { menuOpen = false; showDeactivate = true }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Reactivate") },
                                        onClick = { menuOpen = false; vm.setActive(true) }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (employee != null) {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // Cumulative balance is always the headline, whatever month is selected.
                item {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Text(formatInr(state.balancePaise), style = MaterialTheme.typography.displaySmall)
                        Text(
                            BalanceCalculator.meaning(state.balancePaise).label(),
                            style = MaterialTheme.typography.titleMedium
                        )
                        val last = state.lastPayout
                        Text(
                            if (last == null) "No payout recorded yet"
                            else "Last paid: ${Dates.shortDisplay(last.date)}, ${formatInr(last.amountPaise)} " +
                                "(${PayoutInfo.agoLabel(Dates.daysBetween(last.date, Dates.today()))})",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Text(
                            "Daily wage: " + (state.currentWagePaise?.let { formatInr(it) } ?: "not set"),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        if (!employee.isActive) {
                            Text("Inactive: hidden from the attendance register.", modifier = Modifier.padding(top = 4.dp))
                        }
                        employee.notes?.let { Text("Note: $it", modifier = Modifier.padding(top = 4.dp)) }
                    }
                }
                item {
                    Button(
                        onClick = { formMode = FormMode.Add },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Transaction")
                    }
                }

                // Month selector: only a filter for the summary, calendar and list.
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 16.dp, start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.shiftMonth(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            Dates.monthLabel(state.month),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(onClick = { vm.shiftMonth(1) }, enabled = state.canGoNextMonth) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                }
                item {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SummaryLine("Brought forward", formatInr(state.summary.openingPaise))
                            SummaryLine("Wages earned", formatInr(state.summary.wagesEarnedPaise))
                            SummaryLine("Paid out", formatInr(state.summary.paidPaise))
                            HorizontalDivider()
                            SummaryLine("Carried forward", formatInr(state.summary.closingPaise), bold = true)
                        }
                    }
                }
                item {
                    MonthCalendar(
                        month = state.month,
                        statuses = state.dayStatuses,
                        today = Dates.today(),
                        onDateClick = onOpenDate
                    )
                    CalendarLegend()
                }

                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Activity", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        FilterChip(
                            selected = state.showAll,
                            onClick = { vm.toggleShowAll() },
                            label = { Text("Show all activity") }
                        )
                    }
                }
                if (state.rows.isEmpty()) {
                    item {
                        Text(
                            if (state.showAll) "No activity yet." else "No activity this month.",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                }
                // Newest first; each row shows the running balance after it.
                items(state.rows.asReversed(), key = { it.id }) { row ->
                    HistoryRow(
                        row = row,
                        onClick = {
                            if (row.isManual) actionRow = row else onOpenDate(row.date)
                        }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    // ----- add / edit transaction -----
    val mode = formMode
    if (mode != null && employee != null) {
        val editing = (mode as? FormMode.Edit)?.row
        TransactionFormDialog(
            title = if (editing == null) "Add Transaction" else "Edit transaction",
            confirmLabel = if (editing == null) "Save" else "Update",
            initialType = editing?.type ?: LedgerType.WAGE_PAYMENT,
            initialDate = editing?.date ?: Dates.today(),
            initialAmount = editing?.let { paiseToInput(-it.signedAmountPaise) } ?: "",
            initialNote = editing?.note ?: "",
            onDismiss = { formMode = null },
            onSubmit = { type, date, amount, note ->
                // When editing, the old amount is taken out first so the warning reflects the new balance.
                val base = state.balancePaise - (editing?.signedAmountPaise ?: 0L)
                val tx = PendingTx(editing?.id, type, date, amount, note, base)
                if (BalanceCalculator.needsNegativeWarning(base, amount)) pending = tx else commit(tx)
            }
        )
    }

    val warn = pending
    if (warn != null && employee != null) {
        val over = BalanceCalculator.overpaymentPaise(warn.baseBalancePaise, warn.amountPaise)
        val projected = BalanceCalculator.projectedBalance(warn.baseBalancePaise, warn.amountPaise)
        val noun = if (warn.type == LedgerType.ADVANCE) "advance" else "payment"
        NegativeBalanceDialog(
            text = "This $noun is ${formatInr(over)} more than ${employee.name}'s current payable balance. " +
                "Their new balance will be ${formatInr(projected)}. Future wages will offset this advance. " +
                "Record it anyway?",
            onGoBack = { pending = null },
            onConfirm = { commit(warn) }
        )
    }

    // ----- edit / delete an existing entry -----
    actionRow?.let { row ->
        TransactionActionSheet(
            summary = "${row.description} · ${formatInr(-row.signedAmountPaise)} · ${Dates.shortDisplay(row.date)}",
            onEdit = { formMode = FormMode.Edit(row); actionRow = null },
            onDelete = { deleteRow = row; actionRow = null },
            onDismiss = { actionRow = null }
        )
    }

    val toDelete = deleteRow
    if (toDelete != null && employee != null) {
        DeleteTransactionDialog(
            text = "Delete ${toDelete.description.lowercase()} of ${formatInr(-toDelete.signedAmountPaise)} " +
                "for ${employee.name} dated ${Dates.shortDisplay(toDelete.date)}? " +
                "Their balance will increase by that amount.",
            onDismiss = { deleteRow = null },
            onConfirm = { vm.deleteTransaction(toDelete.id); deleteRow = null }
        )
    }

    // ----- employee management -----
    if (showEdit && employee != null) {
        EmployeeFormDialog(
            title = "Edit details",
            confirmLabel = "Save",
            initialName = employee.name,
            initialWage = state.currentWagePaise?.let { paiseToInput(it) } ?: "",
            initialNotes = employee.notes ?: "",
            onDismiss = { showEdit = false },
            onConfirm = { name, wage, notes ->
                vm.saveDetails(name, wage, notes, state.currentWagePaise)
                showEdit = false
            }
        )
    }

    if (showDeactivate && employee != null) {
        AlertDialog(
            onDismissRequest = { showDeactivate = false },
            title = { Text("Deactivate ${employee.name}?") },
            text = {
                Text("They will no longer appear in the attendance register or reminders. Their attendance and ledger history are kept, and you can reactivate them later from Settings → Inactive employees.")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setActive(false)
                    showDeactivate = false
                    onBack()
                }) { Text("Deactivate") }
            },
            dismissButton = { TextButton(onClick = { showDeactivate = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun HistoryRow(row: LedgerDisplayRow, onClick: () -> Unit) {
    val credit = row.signedAmountPaise >= 0
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.description, fontWeight = FontWeight.Medium)
            Text(
                Dates.shortDisplay(row.date) + (row.note?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                (if (credit) "+" else "") + formatInr(row.signedAmountPaise),
                fontWeight = FontWeight.SemiBold,
                color = if (credit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Text("Balance ${formatInr(row.runningPaise)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
