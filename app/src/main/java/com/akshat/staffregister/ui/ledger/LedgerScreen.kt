package com.akshat.staffregister.ui.ledger

import com.akshat.staffregister.ui.common.AnimatedAmountText
import com.akshat.staffregister.ui.common.rememberOriginTracker
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.domain.BalanceCalculator
import com.akshat.staffregister.ui.common.BalanceChip
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.rememberContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(onOpenAccount: (String) -> Unit, bottomBar: @Composable () -> Unit) {
    val container = rememberContainer()
    val vm: LedgerViewModel = viewModel(factory = SimpleFactory { LedgerViewModel(container) })
    val state by vm.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ledger", style = MaterialTheme.typography.headlineSmall) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = bottomBar
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            if (!state.isLoading && state.active.isEmpty()) {
                item {
                    Text(
                        "No active employees. Add employees from the Attendance tab.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            items(state.active, key = { it.id }) { row ->
                LedgerListItem(row, onClick = { onOpenAccount(row.id) }, modifier = Modifier.animateItem())
            }
        }
    }
}

/** One employee as a card: name, balance meaning chip, and the cumulative balance. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LedgerListItem(row: LedgerRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val tracker = rememberOriginTracker()
    Surface(
        onClick = { tracker.mark(); onClick() },
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.then(tracker.modifier).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.name, style = MaterialTheme.typography.titleMedium)
                BalanceChip(BalanceCalculator.meaning(row.balancePaise), Modifier.padding(top = 6.dp))
            }
            AnimatedAmountText(row.balancePaise, style = MaterialTheme.typography.titleLarge)
        }
    }
}
