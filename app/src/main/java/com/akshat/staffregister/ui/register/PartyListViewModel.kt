package com.akshat.staffregister.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.data.repository.PartyDraft
import com.akshat.staffregister.domain.PartyFilter
import com.akshat.staffregister.domain.PartyListLogic
import com.akshat.staffregister.domain.PartySort
import com.akshat.staffregister.domain.PartySummary
import com.akshat.staffregister.domain.RegisterBalances
import com.akshat.staffregister.domain.RegisterTotals
import com.akshat.staffregister.domain.model.RegisterBook
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PartyListUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val filter: PartyFilter = PartyFilter.ALL,
    val sort: PartySort = PartySort.NAME,
    /** The rows to show after search, filter and sort. */
    val rows: List<PartySummary> = emptyList(),
    /** Totals over every party in this book that is not archived (search does not change them). */
    val totals: RegisterTotals = RegisterTotals(0, 0),
    val bookPartyCount: Int = 0,
    val archivedCount: Int = 0,
    /** Every party in both books, for the same-name warning. */
    val allParties: List<PartySummary> = emptyList()
)

/** The Register (main book) or Local list. One instance per book. */
class PartyListViewModel(container: AppContainer, private val book: RegisterBook) : ViewModel() {
    private val repo = container.registerRepository
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(PartyFilter.ALL)
    private val sort = MutableStateFlow(PartySort.NAME)

    val uiState: StateFlow<PartyListUiState> = combine(repo.observeParties(), query, filter, sort) { all, q, f, s ->
        val inBook = all.filter { it.book == book }
        val active = inBook.filter { !it.isArchived }
        PartyListUiState(
            isLoading = false,
            query = q,
            filter = f,
            sort = s,
            rows = PartyListLogic.apply(active, q, f, s),
            totals = RegisterBalances.totals(active),
            bookPartyCount = active.size,
            archivedCount = inBook.count { it.isArchived },
            allParties = all
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartyListUiState())

    fun setQuery(value: String) { query.value = value }
    fun setFilter(value: PartyFilter) { filter.value = value }
    fun toggleSort() { sort.value = if (sort.value == PartySort.NAME) PartySort.BALANCE else PartySort.NAME }

    fun addParty(draft: PartyDraft, opening: OpeningBalance?, linkTo: String? = null, onAdded: (String?) -> Unit = {}) {
        viewModelScope.launch {
            onAdded(
                repo.addParty(
                    draft,
                    openingPaise = opening?.amountPaise,
                    openingOutstanding = opening?.outstanding ?: true,
                    openingDate = opening?.date ?: Dates.today(),
                    linkTo = linkTo
                )
            )
        }
    }
}
