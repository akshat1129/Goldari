package com.akshat.staffregister.ui.register

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.akshat.staffregister.ui.common.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.akshat.staffregister.ui.common.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akshat.staffregister.ui.common.rememberContainer
import kotlinx.coroutines.flow.map

/** Archived customers and suppliers from both books. Opening one allows unarchiving it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedPartiesScreen(onOpenParty: (String) -> Unit, onBack: () -> Unit) {
    val container = rememberContainer()
    val flow = remember(container) {
        container.registerRepository.observeParties().map { all -> all.filter { it.isArchived } }
    }
    val archived by flow.collectAsStateWithLifecycle(initialValue = null)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Archived parties") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            val rows = archived
            if (rows != null && rows.isEmpty()) {
                item {
                    Text("No archived parties.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
                }
            }
            items(rows.orEmpty(), key = { it.id }) { row ->
                PartyRow(row, onClick = { onOpenParty(row.id) }, showBook = true)
            }
        }
    }
}
