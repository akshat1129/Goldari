package com.akshat.staffregister.ui.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.LedgerTransactionEntity
import com.akshat.staffregister.domain.BalanceCalculator
import com.akshat.staffregister.domain.LastPayout
import com.akshat.staffregister.domain.PayoutInfo
import com.akshat.staffregister.domain.WageCalculator
import com.akshat.staffregister.domain.model.DayStatus
import com.akshat.staffregister.domain.model.LedgerEntry
import com.akshat.staffregister.domain.model.LedgerType
import com.akshat.staffregister.domain.model.MonthSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

data class LedgerDisplayRow(
    val id: String,
    val date: String,
    val type: LedgerType,
    val signedAmountPaise: Long,
    val note: String?,
    val attendanceRecordId: String?,
    val runningPaise: Long,
    val description: String
) {
    /** Wage credits come from attendance; only manual payments and advances can be edited here. */
    val isManual: Boolean get() = attendanceRecordId == null
}

data class AccountUiState(
    val employee: EmployeeEntity?,
    val balancePaise: Long,
    val currentWagePaise: Long?,
    val month: YearMonth,
    val showAll: Boolean,
    val summary: MonthSummary,
    val rows: List<LedgerDisplayRow>,
    val dayStatuses: Map<String, DayStatus>,
    val lastPayout: LastPayout?
) {
    val canGoNextMonth: Boolean get() = month < YearMonth.now()
}

private data class LedgerPart(
    val balancePaise: Long,
    val month: YearMonth,
    val showAll: Boolean,
    val summary: MonthSummary,
    val rows: List<LedgerDisplayRow>,
    val dayStatuses: Map<String, DayStatus>,
    val lastPayout: LastPayout?
)

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModel(container: AppContainer, private val employeeId: String) : ViewModel() {
    private val employees = container.employeeRepository
    private val ledger = container.ledgerRepository

    private val month = MutableStateFlow(YearMonth.now())
    private val showAll = MutableStateFlow(false)

    private val monthAttendance = month.flatMapLatest { m ->
        val (start, end) = Dates.monthBounds(m)
        ledger.observeAttendanceInRange(employeeId, start, end)
    }

    private val ledgerPart = combine(
        ledger.observeEntries(employeeId), monthAttendance, month, showAll
    ) { entities, attendance, m, all ->
        val entries = entities.map { LedgerEntry(it.transactionDate, it.type, it.signedAmountPaise) }
        val running = BalanceCalculator.runningBalances(entries)
        val dayById = attendance.associate { it.id to WageCalculator.dayStatus(it.firstHalf, it.secondHalf) }
        val (start, end) = Dates.monthBounds(m)
        val rows = entities.mapIndexed { i, e ->
            LedgerDisplayRow(
                id = e.id,
                date = e.transactionDate,
                type = e.type,
                signedAmountPaise = e.signedAmountPaise,
                note = e.note,
                attendanceRecordId = e.attendanceRecordId,
                runningPaise = running[i],
                description = describe(e, dayById)
            )
        }.filter { all || (it.date >= start && it.date < end) }
        LedgerPart(
            balancePaise = BalanceCalculator.balance(entries),
            month = m,
            showAll = all,
            summary = BalanceCalculator.monthSummary(entries, m),
            rows = rows,
            dayStatuses = attendance.associate { it.workDate to WageCalculator.dayStatus(it.firstHalf, it.secondHalf) },
            lastPayout = PayoutInfo.last(entries)
        )
    }

    val uiState: StateFlow<AccountUiState> = combine(
        employees.observeById(employeeId), employees.observeCurrentWage(employeeId), ledgerPart
    ) { employee, wage, part ->
        AccountUiState(
            employee = employee,
            balancePaise = part.balancePaise,
            currentWagePaise = wage,
            month = part.month,
            showAll = part.showAll,
            summary = part.summary,
            rows = part.rows,
            dayStatuses = part.dayStatuses,
            lastPayout = part.lastPayout
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AccountUiState(null, 0L, null, YearMonth.now(), false, MonthSummary(0, 0, 0, 0), emptyList(), emptyMap(), null)
    )

    private fun describe(e: LedgerTransactionEntity, dayById: Map<String, DayStatus>): String = when (e.type) {
        LedgerType.WAGE_EARNED -> {
            val day = e.attendanceRecordId?.let { dayById[it] }
            val suffix = when (day) {
                DayStatus.FULL_DAY -> " · Full day"
                DayStatus.HALF_DAY -> " · Half day"
                else -> ""
            }
            "Wage earned$suffix"
        }
        LedgerType.WAGE_PAYMENT -> "Wage payment"
        LedgerType.ADVANCE -> "Advance"
        LedgerType.OPENING_BALANCE -> "Opening balance"
    }

    fun shiftMonth(delta: Long) {
        val next = month.value.plusMonths(delta)
        if (next <= YearMonth.now()) month.value = next
    }

    fun toggleShowAll() {
        showAll.value = !showAll.value
    }

    fun addTransaction(type: LedgerType, date: String, amountPaise: Long, note: String?) {
        viewModelScope.launch { ledger.addTransaction(employeeId, type, date, amountPaise, note) }
    }

    fun updateTransaction(id: String, type: LedgerType, date: String, amountPaise: Long, note: String?) {
        viewModelScope.launch { ledger.updateTransaction(id, type, date, amountPaise, note) }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch { ledger.deleteTransaction(id) }
    }

    fun saveDetails(name: String, wagePaise: Long?, notes: String?, currentWagePaise: Long?) {
        viewModelScope.launch {
            employees.updateDetails(employeeId, name, notes)
            if (wagePaise != null && wagePaise != currentWagePaise) employees.changeWage(employeeId, wagePaise)
        }
    }

    fun setActive(active: Boolean) {
        viewModelScope.launch { employees.setActive(employeeId, active) }
    }
}
