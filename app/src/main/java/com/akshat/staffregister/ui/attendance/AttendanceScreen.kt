package com.akshat.staffregister.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.domain.WageCalculator
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.DayStatus
import com.akshat.staffregister.domain.model.Half
import com.akshat.staffregister.ui.common.EmployeeFormDialog
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.cellLabel
import com.akshat.staffregister.ui.common.label
import com.akshat.staffregister.ui.common.rememberContainer
import java.time.Instant
import java.time.ZoneOffset

private val Ink = Color(0xFF1B1B1B)
private val FullDayColor = Color(0xFFC8E6C9)   // green
private val HalfDayColor = Color(0xFFFFF59D)   // yellow
private val AbsentColor = Color(0xFFFFCDD2)    // red
private val IncompleteColor = Color(0xFFE0E0E0) // grey

private fun DayStatus.rowColor(): Color = when (this) {
    DayStatus.FULL_DAY -> FullDayColor
    DayStatus.HALF_DAY -> HalfDayColor
    DayStatus.ABSENT -> AbsentColor
    DayStatus.INCOMPLETE -> IncompleteColor
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    onOpenAccount: (String) -> Unit,
    onOpenSettings: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val container = rememberContainer()
    val vm: AttendanceViewModel = viewModel(factory = SimpleFactory { AttendanceViewModel(container) })
    val state by vm.uiState.collectAsStateWithLifecycle()

    var sheetTarget by remember { mutableStateOf<Pair<AttendanceRow, Half>?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Attendance") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        bottomBar = bottomBar
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item {
                DateBar(
                    date = state.date,
                    canGoNext = !state.isToday,
                    onPrev = { vm.shiftDay(-1) },
                    onNext = { vm.shiftDay(1) },
                    onPick = { showPicker = true }
                )
            }
            item { HeaderRow() }
            items(state.rows, key = { it.employeeId }) { row ->
                AttendanceRowItem(
                    row = row,
                    onCell = { half -> sheetTarget = row to half },
                    onLedger = { onOpenAccount(row.employeeId) }
                )
                HorizontalDivider()
            }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!state.isLoading && state.rows.isEmpty()) {
                        Text(
                            "No employees yet. Add your first employee to start the register.",
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    Button(onClick = { showAdd = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Employee")
                    }
                }
            }
        }
    }

    sheetTarget?.let { (row, half) ->
        val current = if (half == Half.FIRST) row.first else row.second
        ModalBottomSheet(onDismissRequest = { sheetTarget = null }) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                Text("${row.name} — ${half.label()}", style = MaterialTheme.typography.titleMedium)
                Text(Dates.display(state.date), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.padding(top = 8.dp))
                StatusOption("Present", current == AttendanceStatus.PRESENT) {
                    vm.setStatus(row.employeeId, half, AttendanceStatus.PRESENT); sheetTarget = null
                }
                StatusOption("Absent", current == AttendanceStatus.ABSENT) {
                    vm.setStatus(row.employeeId, half, AttendanceStatus.ABSENT); sheetTarget = null
                }
                StatusOption("Clear (not marked)", current == null) {
                    vm.setStatus(row.employeeId, half, null); sheetTarget = null
                }
            }
        }
    }

    if (showAdd) {
        EmployeeFormDialog(
            title = "Add Employee",
            confirmLabel = "Add",
            onDismiss = { showAdd = false },
            onConfirm = { name, wage, notes ->
                vm.addEmployee(name, wage, notes)
                showAdd = false
            }
        )
    }

    if (showPicker) {
        DatePickerHost(
            initial = state.date,
            onPick = { vm.setDate(it) },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun DateBar(
    date: String,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
        }
        TextButton(onClick = onPick, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(Dates.display(date), style = MaterialTheme.typography.titleMedium)
        }
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
        }
    }
}

@Composable
private fun HeaderRow() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Employee", Modifier.weight(1.4f), style = MaterialTheme.typography.labelLarge)
        Text("First Half", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
        Text("Second Half", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(48.dp))
    }
    HorizontalDivider()
}

@Composable
private fun AttendanceRowItem(row: AttendanceRow, onCell: (Half) -> Unit, onLedger: () -> Unit) {
    val dayStatus = WageCalculator.dayStatus(row.first, row.second)
    Row(
        Modifier
            .fillMaxWidth()
            .background(dayStatus.rowColor())
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1.4f)) {
            Text(
                row.name, color = Ink, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (!row.wageSet) {
                Text("Wage not set", color = Color(0xFFB71C1C), fontSize = 11.sp)
            }
        }
        StatusCell(row.first, Modifier.weight(1f).padding(horizontal = 3.dp)) { onCell(Half.FIRST) }
        StatusCell(row.second, Modifier.weight(1f).padding(horizontal = 3.dp)) { onCell(Half.SECOND) }
        IconButton(onClick = onLedger) {
            Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Open ledger for ${row.name}", tint = Ink)
        }
    }
}

@Composable
private fun StatusCell(status: AttendanceStatus?, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.65f))
            .border(1.dp, Ink.copy(alpha = 0.25f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            status.cellLabel(),
            color = Ink,
            fontSize = 12.sp,
            fontWeight = if (status == null) FontWeight.Normal else FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StatusOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (selected) Icon(Icons.Default.Check, contentDescription = "Selected")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerHost(initial: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = Dates.parse(initial).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = state)
    }
}
