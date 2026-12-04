package com.akshat.staffregister.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.repository.EntryDraft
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
    val allParties: List<PartySummary> = emptyList(),
    /** This party as a summary (with its balance and link). */
    val summary: PartySummary? = null,
    /** The same person's other side, when linked (owner decision 20). */
    val linked: PartySummary? = null
) {
    val sides: LinkedSides? get() = if (summary != null && linked != null) LinkedSides.of(summary, linked) else null
}

class PartyAccountViewModel(container: AppContainer, private val partyId: String) : ViewModel() {
    private val repo = container.registerRepository
    private val backup = container.backupRepository
    private val settings = container.registerSettings

    private val _deletePreview = MutableStateFlow<PartyDeletePreview?>(null)
    val deletePreview: StateFlow<PartyDeletePreview?> = _deletePreview.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val uiState: StateFlow<PartyAccountUiState> = combine(
        repo.observeParty(partyId), repo.observeEntries(partyId), repo.observeParties()
    ) { party, entries, all ->
        val lines = entries.map { RegisterLine(it.entryDate, it.type, it.signedAmountPaise, it.settledToday) }
        val running = RegisterBalances.runningBalances(lines)
        val summary = all.firstOrNull { it.id == partyId }
        PartyAccountUiState(
            isLoading = false,
            party = party,
            balancePaise = RegisterBalances.balance(lines),
            rows = entries.mapIndexed { i, e -> PartyEntryRow(e, running[i]) }.asReversed(),
            canChangeType = RegisterRules.canChangeType(entries.map { it.type }, linked = party?.linkedPartyId != null),
            allParties = all,
            summary = summary,
            linked = party?.linkedPartyId?.let { id -> all.firstOrNull { it.id == id } }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartyAccountUiState())

    // ----- entries (each reports what an Undo needs) -----

    fun addDraft(draft: EntryDraft, onSaved: (String?) -> Unit = {}) {
        viewModelScope.launch { onSaved(repo.addEntry(draft)) }
    }

    fun updateDraft(id: String, draft: EntryDraft, onSaved: (RegisterEntryEntity?) -> Unit = {}) {
        viewModelScope.launch { onSaved(repo.updateEntry(id, draft)) }
    }

    var lastChoiceMoney: Boolean
        get() = settings.lastChoiceMoney
        set(value) {
            settings.lastChoiceMoney = value
        }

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

    fun revertEntries(previous: List<RegisterEntryEntity>) {
        viewModelScope.launch { repo.revertEntries(previous) }
    }

    // ----- linked party and set-off -----

    fun setOff(amountPaise: Long, date: String, note: String?, onSaved: (Pair<String, String>?) -> Unit = {}) {
        viewModelScope.launch { onSaved(repo.setOff(partyId, amountPaise, date, note)) }
    }

    fun updateSetOff(entryId: String, amountPaise: Long, date: String, note: String?, onSaved: (List<RegisterEntryEntity>) -> Unit = {}) {
        viewModelScope.launch { onSaved(repo.updateSetOff(entryId, amountPaise, date, note)) }
    }

    fun link(otherId: String) {
        viewModelScope.launch { repo.linkParties(partyId, otherId)?.let { _error.value = it } }
    }

    fun addLinkedParty() {
        viewModelScope.launch { if (repo.addLinkedParty(partyId) == null) _error.value = "Could not add the other side." }
    }

    fun unlink() {
        viewModelScope.launch { repo.unlinkParty(partyId) }
    }

    /** Deletes the entry (both halves of a set-off) and reports what was removed. */
    fun deleteEntry(id: String, onDeleted: (List<RegisterEntryEntity>) -> Unit = {}) {
        viewModelScope.launch { onDeleted(repo.deleteEntry(id)) }
    }

    fun restoreEntries(entries: List<RegisterEntryEntity>) {
        viewModelScope.launch { repo.restoreEntries(entries) }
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

    fun reportError(message: String) {
        _error.value = message
    }

    fun clearError() {
        _error.value = null
    }
}
