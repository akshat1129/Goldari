package com.akshat.staffregister.ui.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.data.local.EmployeeEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LedgerRow(val id: String, val name: String, val balancePaise: Long)

data class LedgerUiState(
    val active: List<LedgerRow>,
    val inactive: List<LedgerRow>,
    val isLoading: Boolean
)

class LedgerViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.employeeRepository

    val uiState: StateFlow<LedgerUiState> = combine(
        repo.activeEmployees, repo.observeInactive(), repo.observeBalances()
    ) { active, inactive, balances ->
        fun rows(list: List<EmployeeEntity>) = list.map { LedgerRow(it.id, it.name, balances[it.id] ?: 0L) }
        LedgerUiState(rows(active), rows(inactive), false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedgerUiState(emptyList(), emptyList(), true))
}
