package com.akshat.staffregister.ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.akshat.staffregister.ui.common.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.akshat.staffregister.ui.common.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.rememberContainer
import com.akshat.staffregister.ui.ledger.LedgerListItem
import com.akshat.staffregister.ui.ledger.LedgerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InactiveEmployeesScreen(onOpenAccount: (String) -> Unit, onBack: () -> Unit) {
    val container = rememberContainer()
    val vm: LedgerViewModel = viewModel(factory = SimpleFactory { LedgerViewModel(container) })
    val state by vm.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Inactive employees") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (!state.isLoading && state.inactive.isEmpty()) {
                item { Text("No inactive employees.", modifier = Modifier.padding(16.dp)) }
            }
            items(state.inactive, key = { it.id }) { row ->
                LedgerListItem(row, onClick = { onOpenAccount(row.id) })
                HorizontalDivider()
            }
        }
    }
}
