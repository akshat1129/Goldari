package com.akshat.staffregister.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.repository.PartyDeletePreview
import com.akshat.staffregister.data.repository.PartyDraft
import com.akshat.staffregister.domain.PartySummary
import com.akshat.staffregister.domain.RegisterBalances
import com.akshat.staffregister.domain.RegisterLine
import com.akshat.staffregister.domain.RegisterRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One history line with the balance after it. */
data class PartyEntryRow(val entry: RegisterEntryEntity, val runningPaise: Long)

data class PartyAccountUiState(
    val isLoading: Boolean = true,
    val party: PartyEntity? = null,
    val balancePaise: Long = 0L,
    /** Newest first, as in the staff ledger. */
    val rows: List<PartyEntryRow> = emptyList(),
    val canChangeType: Boolean = true,
    val allParties: List<PartySummary> = emptyList()
)

class PartyAccountViewModel(container: AppContainer, private val partyId: String) : ViewModel() {
    private val repo = container.registerRepository
    private val backup = container.backupRepository

    private val _deletePreview = MutableStateFlow<PartyDeletePreview?>(null)
    val deletePreview: StateFlow<PartyDeletePreview?> = _deletePreview.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val uiState: StateFlow<PartyAccountUiState> = combine(
        repo.observeParty(partyId), repo.observeEntries(partyId), repo.observeParties()
    ) { party, entries, all ->
        val lines = entries.map { RegisterLine(it.entryDate, it.type, it.signedAmountPaise, it.settledToday) }
        val running = RegisterBalances.runningBalances(lines)
        PartyAccountUiState(
            isLoading = false,
            party = party,
            balancePaise = RegisterBalances.balance(lines),
            rows = entries.mapIndexed { i, e -> PartyEntryRow(e, running[i]) }.asReversed(),
            canChangeType = RegisterRules.canChangeType(entries.map { it.type }),
            allParties = all
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartyAccountUiState())

    // ----- entries (each reports what an Undo needs) -----

    fun addEntry(input: EntryInput, onSaved: (String?) -> Unit = {}) {
        viewModelScope.launch {
            onSaved(repo.addEntry(partyId, input.type, input.date, input.amountPaise, input.note, input.outstanding))
        }
    }

    fun updateEntry(id: String, input: EntryInput, onSaved: (RegisterEntryEntity?) -> Unit = {}) {
        viewModelScope.launch {
            onSaved(repo.updateEntry(id, input.type, input.date, input.amountPaise, input.note, input.outstanding))
        }
    }

    fun revertEntry(previous: RegisterEntryEntity) {
        viewModelScope.launch { repo.revertEntry(previous) }
    }

    fun deleteEntry(id: String, onDeleted: (RegisterEntryEntity?) -> Unit = {}) {
        viewModelScope.launch { onDeleted(repo.deleteEntry(id)) }
    }

    fun restoreEntry(entry: RegisterEntryEntity) {
        viewModelScope.launch { repo.restoreEntry(entry) }
    }

    // ----- the party -----

    fun saveDetails(draft: PartyDraft) {
        viewModelScope.launch {
            if (!repo.updateParty(partyId, draft)) {
                _error.value = "The type cannot change once entries are recorded, so nothing was changed."
            }
        }
    }

    fun setArchived(archived: Boolean) {
        viewModelScope.launch { repo.setArchived(partyId, archived) }
    }

    fun prepareDelete() {
        viewModelScope.launch { _deletePreview.value = repo.deletePreview(partyId) }
    }

    fun cancelDelete() {
        _deletePreview.value = null
    }

    /** Saves a safety copy first; if that fails, nothing is deleted. [onDone] runs after the delete. */
    fun deleteParty(onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                backup.saveSafetyCopy()
                repo.deleteParty(partyId)
                _deletePreview.value = null
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = "Could not delete safely, so nothing was deleted."
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
}
