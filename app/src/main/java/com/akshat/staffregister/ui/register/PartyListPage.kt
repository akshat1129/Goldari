package com.akshat.staffregister.ui.register

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.data.repository.PartyDraft
import com.akshat.staffregister.domain.Clearing
import com.akshat.staffregister.domain.PartyFilter
import com.akshat.staffregister.domain.PartySort
import com.akshat.staffregister.domain.PartySummary
import com.akshat.staffregister.domain.RegisterBalances
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.ui.common.AnimatedAmountText
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.rememberContainer
import com.akshat.staffregister.ui.common.rememberOriginTracker
import kotlin.math.abs

/** The Register (main book) or Local page: search, filters, totals, the party list and Add party. */
@Composable
fun PartyListPage(book: RegisterBook, onOpenParty: (String) -> Unit, onOpenArchived: () -> Unit) {
    val container = rememberContainer()
    val vm: PartyListViewModel = viewModel(
        key = "parties-${book.name}",
        factory = SimpleFactory { PartyListViewModel(container, book) }
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val masked by vm.totalsMasked.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    val addTracker = rememberOriginTracker()
    val cs = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    placeholder = { Text("Search name, phone or note") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Default.Clear, contentDescription = "Clear search") }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(state.filter == PartyFilter.ALL, { vm.setFilter(PartyFilter.ALL) }, { Text("All") })
                    FilterChip(state.filter == PartyFilter.CUSTOMERS, { vm.setFilter(PartyFilter.CUSTOMERS) }, { Text("Customers") })
                    FilterChip(state.filter == PartyFilter.SUPPLIERS, { vm.setFilter(PartyFilter.SUPPLIERS) }, { Text("Suppliers") })
                    FilterChip(
                        selected = false,
                        onClick = vm::toggleSort,
                        label = { Text(if (state.sort == PartySort.NAME) "Sort: Name" else "Sort: Balance") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) }
                    )
                }
            }
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TotalColumn("To receive", state.totals.toReceivePaise, masked, Modifier.weight(1f))
                        TotalColumn("To pay", state.totals.toPayPaise, masked, Modifier.weight(1f))
                        IconButton(onClick = vm::toggleTotalsMasked) {
                            Icon(
                                if (masked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (masked) "Show totals" else "Hide totals",
                                tint = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (!state.isLoading && state.rows.isEmpty()) {
                item {
                    Text(
                        when {
                            state.bookPartyCount == 0 ->
                                "No parties in the ${book.label()} yet.\nTap Add party to add a customer or supplier."
                            else -> "No parties match."
                        },
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                }
            }
            items(state.rows, key = { it.id }) { row ->
                PartyRow(row, onClick = { onOpenParty(row.id) }, modifier = Modifier.animateItem(), overdue = row.id in state.overdueIds)
            }
            if (state.archivedCount > 0) {
                item {
                    TextButton(onClick = onOpenArchived, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text("Archived parties (${state.archivedCount})")
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { addTracker.mark(); showAdd = true },
            icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
            text = { Text("Add party") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).then(addTracker.modifier)
        )
    }

    if (showAdd) {
        PartyFormDialog(
            title = "Add party",
            confirmLabel = "Add",
            existing = state.allParties,
            origin = addTracker.windowCenter,
            initial = PartyDraft("", PartyType.CUSTOMER, book, null, null),
            onDismiss = { showAdd = false },
            onConfirm = { draft, opening, linkTo ->
                vm.addParty(draft, opening, linkTo)
                showAdd = false
            }
        )
    }
}

/** One total on the card. When [masked], the amount is replaced by [RegisterSettings.MASKED_AMOUNT]. */
@Composable
private fun TotalColumn(label: String, paise: Long, masked: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Crossfade(targetState = masked, label = "total-mask") { hide ->
            if (hide) {
                Text(
                    RegisterSettings.MASKED_AMOUNT,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                AnimatedAmountText(paise, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * One party as a card: name, type and phone, the balance and what it means. A Local party with an
 * overdue sale is highlighted and says so in words.
 */
@Composable
fun PartyRow(row: PartySummary, onClick: () -> Unit, modifier: Modifier = Modifier, showBook: Boolean = false, overdue: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val tracker = rememberOriginTracker()
    Surface(
        onClick = { tracker.mark(); onClick() },
        shape = MaterialTheme.shapes.large,
        color = if (overdue) cs.errorContainer.copy(alpha = 0.45f) else cs.surfaceContainer,
        border = BorderStroke(1.dp, if (overdue) cs.error.copy(alpha = 0.5f) else cs.outlineVariant),
        modifier = modifier.then(tracker.modifier).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.name, style = MaterialTheme.typography.titleMedium)
                val details = listOfNotNull(
                    row.type.label(),
                    if (showBook) row.book.label() else null,
                    row.phone
                ).joinToString(" · ")
                Text(details, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                if (overdue) {
                    Text(
                        "Overdue: a sale not cleared in ${Clearing.OVERDUE_AFTER_DAYS} days",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onErrorContainer
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                AnimatedAmountText(abs(row.balancePaise), style = MaterialTheme.typography.titleLarge)
                MeaningChip(RegisterBalances.meaning(row.type, row.balancePaise), Modifier.padding(top = 4.dp))
            }
        }
    }
}
