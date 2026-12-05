package com.akshat.staffregister.ui.billing

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.data.local.BillRow
import com.akshat.staffregister.domain.BillLabels
import com.akshat.staffregister.domain.model.BillStatus
import com.akshat.staffregister.ui.common.DateBar
import com.akshat.staffregister.ui.common.WorkDatePickerDialog
import com.akshat.staffregister.ui.common.dateSlide
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "4:32 PM" from a bill's time. */
fun billTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

/** The Bills tab (scope 9.4): a date bar like the daily page, and search by customer or number. */
@Composable
fun BillsTab(vm: BillsViewModel, onOpenBill: (String) -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    var picking by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = vm::setQuery,
            placeholder = { Text("Search customer or bill number") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Default.Clear, contentDescription = "Clear search") }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        )
        if (!state.isSearching) {
            DateBar(
                date = state.date,
                canGoNext = !state.isToday,
                onPrev = { vm.shiftDay(-1) },
                onNext = { vm.shiftDay(1) },
                onPick = { picking = true }
            )
        }
        AnimatedContent(
            targetState = state,
            contentKey = { if (it.isSearching) "search" else it.date },
            transitionSpec = dateSlide { if (it.isSearching) "9999-12-31" else it.date },
            label = "billsDay",
            modifier = Modifier.weight(1f)
        ) { s ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                item {
                    val summary = when {
                        s.isSearching -> when (s.rows.size) {
                            0 -> "No bills match."
                            1 -> "1 bill found"
                            else -> "${s.rows.size} bills found"
                        }
                        s.isLoading -> ""
                        s.rows.isEmpty() -> "No bills on this day."
                        else -> (if (s.dayCount == 1) "1 bill" else "${s.dayCount} bills") + " · " + formatInr(s.dayTotalPaise)
                    }
                    Text(
                        summary,
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurfaceVariant,
                        textAlign = if (s.rows.isEmpty()) TextAlign.Center else TextAlign.Start,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (s.rows.isEmpty()) 24.dp else 8.dp)
                    )
                }
                items(s.rows, key = { it.id }) { row ->
                    BillRowCard(row, showDate = s.isSearching, onClick = { onOpenBill(row.id) })
                }
            }
        }
    }

    if (picking) {
        WorkDatePickerDialog(
            initial = state.date,
            onPick = { picking = false; vm.setDate(it) },
            onDismiss = { picking = false }
        )
    }
}

@Composable
private fun BillRowCard(row: BillRow, showDate: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val cancelled = row.status == BillStatus.CANCELLED
    val strike = if (cancelled) TextDecoration.LineThrough else null
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "#${row.billNumber}  " + (row.customerName ?: "Walk-in"),
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = strike,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val when_ = if (showDate) Dates.shortDisplay(row.billDate) + ", " + billTime(row.createdAt) else billTime(row.createdAt)
                val items = if (row.lineCount == 1) "1 item" else "${row.lineCount} items"
                Text(
                    listOfNotNull(when_, items, if (cancelled) "Cancelled" else null).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (cancelled) cs.error else cs.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatInr(row.totalPaise),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = strike,
                    color = if (cancelled) cs.onSurfaceVariant else cs.onSurface
                )
                row.paidMode?.let {
                    Text(BillLabels.paymentLabel(it), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}
