package com.akshat.staffregister.ui.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.domain.BalanceCalculator
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.label
import com.akshat.staffregister.ui.common.rememberContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(onOpenAccount: (String) -> Unit, bottomBar: @Composable () -> Unit) {
    val container = rememberContainer()
    val vm: LedgerViewModel = viewModel(factory = SimpleFactory { LedgerViewModel(container) })
    val state by vm.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Ledger") }) },
        bottomBar = bottomBar
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (!state.isLoading && state.active.isEmpty()) {
                item {
                    Text(
                        "No active employees. Add employees from the Attendance tab.",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            items(state.active, key = { it.id }) { row ->
                LedgerListItem(row, onClick = { onOpenAccount(row.id) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
internal fun LedgerListItem(row: LedgerRow, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        headlineContent = { Text(row.name) },
        supportingContent = { Text(BalanceCalculator.meaning(row.balancePaise).label()) },
        trailingContent = {
            Text(formatInr(row.balancePaise), style = MaterialTheme.typography.titleMedium)
        }
    )
}
