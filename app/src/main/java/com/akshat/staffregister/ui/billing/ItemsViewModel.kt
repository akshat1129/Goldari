package com.akshat.staffregister.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.data.local.ItemEntity
import com.akshat.staffregister.domain.CatalogueCategory
import com.akshat.staffregister.domain.CatalogueItem
import com.akshat.staffregister.domain.CatalogueSearch
import com.akshat.staffregister.domain.CategoryFilter
import com.akshat.staffregister.domain.ItemDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ItemsUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val filter: CategoryFilter = CategoryFilter.All,
    /** The list shows archived items instead of the ones on sale. */
    val showArchived: Boolean = false,
    /** The rows to show after search and the category chip. */
    val rows: List<CatalogueItem> = emptyList(),
    val categories: List<CatalogueCategory> = emptyList(),
    /** Every item, archived included, for the same-name warning. */
    val allItems: List<CatalogueItem> = emptyList(),
    val activeCount: Int = 0,
    val archivedCount: Int = 0,
    /** Some item on this list has no category, so the "No category" chip is offered. */
    val hasUncategorised: Boolean = false
) {
    val categoryNames: Map<String, String> get() = categories.associate { it.id to it.name }
}

/** The Items screen (the price list), opened from the Billing top bar. */
class ItemsViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.catalogueRepository
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow<CategoryFilter>(CategoryFilter.All)
    private val showArchived = MutableStateFlow(false)

    val uiState: StateFlow<ItemsUiState> =
        combine(repo.observeItems(), repo.observeCategories(), query, filter, showArchived) { all, cats, q, f, archived ->
            val shown = all.filter { it.isArchived == archived }
            // A chip whose category was deleted, or that no longer has anything to show, falls back to All.
            val chip = when (f) {
                is CategoryFilter.Only -> if (cats.any { it.id == f.categoryId }) f else CategoryFilter.All
                CategoryFilter.None -> if (shown.any { it.categoryId == null }) f else CategoryFilter.All
                CategoryFilter.All -> f
            }
            ItemsUiState(
                isLoading = false,
                query = q,
                filter = chip,
                showArchived = archived,
                rows = CatalogueSearch.apply(shown, q, chip),
                categories = cats,
                allItems = all,
                activeCount = all.count { !it.isArchived },
                archivedCount = all.count { it.isArchived },
                hasUncategorised = shown.any { it.categoryId == null }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ItemsUiState())

    fun setQuery(value: String) { query.value = value }
    fun setFilter(value: CategoryFilter) { filter.value = value }
    fun setShowArchived(value: Boolean) {
        showArchived.value = value
        query.value = ""
        filter.value = CategoryFilter.All
    }

    fun addItem(draft: ItemDraft, onAdded: (String?) -> Unit = {}) {
        viewModelScope.launch { onAdded(repo.addItem(draft)) }
    }

    /** Saves an edit; [onSaved] gets the item as it was before, for Undo. */
    fun updateItem(id: String, draft: ItemDraft, onSaved: (ItemEntity?) -> Unit = {}) {
        viewModelScope.launch {
            val before = repo.getItem(id)
            onSaved(if (repo.updateItem(id, draft)) before else null)
        }
    }

    /** Undo of an edit: puts the earlier details back. */
    fun revert(before: ItemEntity) {
        viewModelScope.launch {
            repo.updateItem(before.id, ItemDraft(before.name, before.categoryId, before.pricingUnit, before.packLabel, before.pricePaise))
        }
    }

    fun setArchived(id: String, archived: Boolean) {
        viewModelScope.launch { repo.setArchived(id, archived) }
    }

    fun delete(id: String, onDeleted: (ItemEntity) -> Unit) {
        viewModelScope.launch { repo.deleteItem(id)?.let(onDeleted) }
    }

    fun restore(item: ItemEntity) {
        viewModelScope.launch { repo.restoreItem(item) }
    }

    fun addCategory(name: String, onAdded: (String?) -> Unit = {}) {
        viewModelScope.launch { onAdded(repo.addCategory(name)) }
    }

    fun renameCategory(id: String, name: String) {
        viewModelScope.launch { repo.renameCategory(id, name) }
    }

    fun moveCategory(id: String, delta: Int) {
        viewModelScope.launch { repo.moveCategory(id, delta) }
    }

    fun countItems(categoryId: String, onCount: (Int) -> Unit) {
        viewModelScope.launch { onCount(repo.itemCount(categoryId)) }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch { repo.deleteCategory(id) }
    }
}
