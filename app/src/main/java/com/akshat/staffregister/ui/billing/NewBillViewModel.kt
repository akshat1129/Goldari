package com.akshat.staffregister.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.data.repository.PartyDraft
import com.akshat.staffregister.data.repository.SavedBill
import com.akshat.staffregister.domain.BillCustomer
import com.akshat.staffregister.domain.BillMath
import com.akshat.staffregister.domain.BillPayment
import com.akshat.staffregister.domain.BillOutputText
import com.akshat.staffregister.domain.OutputMessage
import com.akshat.staffregister.domain.BillTotals
import com.akshat.staffregister.domain.Cart
import com.akshat.staffregister.domain.CartError
import com.akshat.staffregister.domain.CartLine
import com.akshat.staffregister.domain.CatalogueCategory
import com.akshat.staffregister.domain.CatalogueItem
import com.akshat.staffregister.domain.CatalogueSearch
import com.akshat.staffregister.domain.CategoryFilter
import com.akshat.staffregister.domain.PartySummary
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewBillUiState(
    val cart: Cart = Cart(),
    val totals: BillTotals = BillTotals(0, 0, 0, 0),
    val cartError: CartError? = CartError.EMPTY,
    val query: String = "",
    val filter: CategoryFilter = CategoryFilter.All,
    /** Items offered under the search box: only while searching or with a category chip chosen. */
    val picks: List<CatalogueItem> = emptyList(),
    val categories: List<CatalogueCategory> = emptyList(),
    val hasUncategorised: Boolean = false,
    val activeItemCount: Int = 0,
    /** Today's list price of each item on sale, shown when a cart line is changed. */
    val listPrices: Map<String, Long> = emptyMap(),
    val customers: List<PartySummary> = emptyList(),
    val recentPartyIds: List<String> = emptyList(),
    val saving: Boolean = false
) {
    val isPicking: Boolean get() = query.isNotBlank() || filter != CategoryFilter.All
}

/**
 * The New bill tab (scope 9.1). The cart lives here and is written to preferences on every change,
 * so a bill left halfway is still there when the app is opened again.
 */
class NewBillViewModel(container: AppContainer) : ViewModel() {
    private val bills = container.billRepository
    private val register = container.registerRepository
    private val output = container.billOutput
    private val outputSettings = container.billingSettings
    private val store = container.cartStore
    private val cart = MutableStateFlow(store.load())
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow<CategoryFilter>(CategoryFilter.All)
    private val saving = MutableStateFlow(false)

    private val catalogue = combine(
        container.catalogueRepository.observeItems(),
        container.catalogueRepository.observeCategories()
    ) { items, cats -> items.filter { !it.isArchived } to cats }

    private val customers = combine(
        container.registerRepository.observeParties(),
        container.registerRepository.observeRecentPartyIds()
    ) { parties, recent -> parties.filter { it.type == PartyType.CUSTOMER } to recent }

    val uiState: StateFlow<NewBillUiState> =
        combine(cart, query, filter, catalogue, customers) { c, q, f, (items, cats), (parties, recent) ->
            val chip = when (f) {
                is CategoryFilter.Only -> if (cats.any { it.id == f.categoryId }) f else CategoryFilter.All
                CategoryFilter.None -> if (items.any { it.categoryId == null }) f else CategoryFilter.All
                CategoryFilter.All -> f
            }
            val picking = q.isNotBlank() || chip != CategoryFilter.All
            NewBillUiState(
                cart = c,
                totals = BillMath.totals(c.lines, c.discountPaise),
                cartError = BillMath.cartError(c),
                query = q,
                filter = chip,
                picks = if (picking) CatalogueSearch.apply(items, q, chip) else emptyList(),
                // Only categories with something on sale get a chip here.
                categories = cats.filter { c -> items.any { it.categoryId == c.id } },
                hasUncategorised = items.any { it.categoryId == null },
                activeItemCount = items.size,
                listPrices = items.associate { it.id to it.pricePaise },
                customers = parties,
                recentPartyIds = recent
            )
        }.combine(saving) { s, busy -> s.copy(saving = busy) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewBillUiState(cart = cart.value))

    private fun change(block: (Cart) -> Cart) {
        cart.update(block)
        store.save(cart.value)
    }

    fun setQuery(value: String) { query.value = value }

    fun setFilter(value: CategoryFilter) { filter.value = value }

    /** Adds a line; the search is cleared so the cart shows again. */
    fun addLine(line: CartLine) {
        change { BillMath.add(it, line) }
        query.value = ""
        filter.value = CategoryFilter.All
    }

    fun replaceLine(index: Int, line: CartLine) = change { BillMath.replace(it, index, line) }

    fun removeLine(index: Int): CartLine? {
        val line = cart.value.lines.getOrNull(index) ?: return null
        change { BillMath.remove(it, index) }
        return line
    }

    fun reinsertLine(index: Int, line: CartLine) = change { BillMath.reinsert(it, index, line) }

    fun setCustomer(customer: BillCustomer) = change { it.copy(customer = customer) }

    /**
     * Saves [name] as a new customer in [book] (scope 9.3: credit needs a saved party, or creates
     * one) and puts them on the bill. Reports false if the name is empty.
     */
    fun addCustomer(name: String, book: RegisterBook, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val clean = name.trim().replace(Regex("""\s+"""), " ")
            val id = register.addParty(PartyDraft(clean, PartyType.CUSTOMER, book, null, null))
            if (id != null) change { it.copy(customer = BillCustomer.Party(id, clean)) }
            onDone(id != null)
        }
    }

    fun setDiscount(paise: Long) = change { it.copy(discountPaise = paise) }

    /** Empties the cart. Returns what it held, for Undo. */
    fun clear(): Cart {
        val old = cart.value
        change { Cart() }
        return old
    }

    fun restore(old: Cart) = change { old }

    /**
     * Saves the bill, settled by [payment], dated today; a credit bill also writes its register
     * entries. On success the cart is emptied.
     */
    fun generate(payment: BillPayment, onDone: (SavedBill?) -> Unit) {
        if (saving.value) return
        saving.value = true
        viewModelScope.launch {
            val saved = try {
                bills.generate(cart.value, payment, Dates.today())
            } finally {
                saving.value = false
            }
            if (saved != null) change { Cart() }
            onDone(saved)
        }
    }

    /** A printer is chosen, so a new bill will be printed. */
    val printerChosen: Boolean get() = outputSettings.state.value.printer != null

    /** After a bill is saved: its gallery image and its print (scope 9.1), then what to tell the owner. */
    fun finishBill(saved: SavedBill, onResult: (OutputMessage) -> Unit) {
        viewModelScope.launch {
            val (print, image) = output.afterGenerate(saved.id)
            onResult(BillOutputText.afterGenerate(saved.number, print, image))
        }
    }

    /** Retry after a failed print. */
    fun retryPrint(saved: SavedBill, onResult: (OutputMessage) -> Unit) {
        viewModelScope.launch { onResult(BillOutputText.afterPrint(saved.number, output.print(saved.id))) }
    }
}
