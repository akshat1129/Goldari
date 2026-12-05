package com.akshat.staffregister.ui.billing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.data.repository.toCartLine
import com.akshat.staffregister.domain.BillDoc
import com.akshat.staffregister.domain.BillLayout
import com.akshat.staffregister.domain.BillTotals
import com.akshat.staffregister.domain.model.BillStatus
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.rememberContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BillUiState(val isLoading: Boolean = true, val doc: BillDoc? = null, val missing: Boolean = false)

class BillViewModel(container: AppContainer, private val billId: String) : ViewModel() {
    private val repo = container.billRepository

    val uiState: StateFlow<BillUiState> = combine(repo.observeBill(billId), repo.observeLines(billId)) { bill, lines ->
        if (bill == null) {
            BillUiState(isLoading = false, missing = true)
        } else {
            BillUiState(
                isLoading = false,
                doc = BillDoc(
                    number = bill.billNumber,
                    date = bill.billDate,
                    time = billTime(bill.createdAt),
                    customerName = bill.customerName,
                    lines = lines.map { it.toCartLine() },
                    totals = BillTotals(bill.subtotalPaise, bill.discountPaise, bill.roundOffPaise, bill.totalPaise),
                    paidMode = bill.paidMode,
                    paidPaise = bill.paidPaise,
                    cancelled = bill.status == BillStatus.CANCELLED
                )
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BillUiState())

    fun cancel(onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(repo.cancel(billId)) }
    }
}

/**
 * One bill, laid out as it is printed (scope 9.4 and 10.2). Bills are not edited; a wrong one is
 * cancelled from the menu and stays in the list, struck through. Reprint, Save image and Share
 * come with printing in Phase B3.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillScreen(billId: String, onBack: () -> Unit) {
    val container = rememberContainer()
    val vm: BillViewModel = viewModel(key = "bill-$billId", factory = SimpleFactory { BillViewModel(container, billId) })
    val state by vm.uiState.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }
    val doc = state.doc

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(doc?.let { "Bill #${it.number}" } ?: "Bill") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (doc != null && !doc.cancelled) {
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Cancel bill", color = cs.error) },
                                    onClick = { menu = false; confirmCancel = true }
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                state.missing -> Text("This bill no longer exists.", color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                doc != null -> {
                    // The receipt: fixed-width lines on a paper-white card, the same lines the printer gets.
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = cs.surfaceContainerLowest,
                        border = BorderStroke(1.dp, cs.outlineVariant),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        Text(
                            BillLayout.render(doc) { Dates.compact(it) }.joinToString("\n"),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = if (doc.cancelled) cs.onSurfaceVariant else cs.onSurface,
                            softWrap = false,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    if (doc.cancelled) {
                        Text(
                            "This bill was cancelled. It is kept here for the record.",
                            color = cs.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (confirmCancel && doc != null) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("Cancel bill #${doc.number}?") },
            text = {
                Text(
                    "The bill stays in the list, struck through, and is no longer counted in the day's total. " +
                        "Bills cannot be changed: to correct one, cancel it and make a new bill."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancel = false
                    vm.cancel { ok ->
                        scope.launch { snackbarHostState.showSnackbar(if (ok) "Bill #${doc.number} cancelled" else "The bill could not be cancelled") }
                    }
                }) { Text("Cancel bill", color = cs.error) }
            },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Keep") } }
        )
    }
}
