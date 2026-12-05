package com.akshat.staffregister.ui.billing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.core.paiseToInput
import com.akshat.staffregister.core.parseRupeesToPaise
import com.akshat.staffregister.domain.BillCustomer
import com.akshat.staffregister.domain.PartyPickerLogic
import com.akshat.staffregister.domain.PartySummary
import com.akshat.staffregister.domain.model.PaymentMode
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.ui.common.GrowInDialog

/** The shared dialog card. */
@Composable
private fun DialogCard(origin: Offset?, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    GrowInDialog(origin = origin, onDismiss = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) { content() }
        }
    }
}

/**
 * Who the bill is for (scope 9.1): Walk-in, a saved customer (search), or a name typed for this
 * bill only.
 */
@Composable
fun CustomerDialog(
    current: BillCustomer,
    customers: List<PartySummary>,
    recentIds: List<String>,
    origin: Offset?,
    onDismiss: () -> Unit,
    onPick: (BillCustomer) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf((current as? BillCustomer.OneOff)?.name ?: "") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val suggestions = PartyPickerLogic.suggestions(customers, recentIds, query, limit = 6)
    val typed = query.trim().replace(Regex("""\s+"""), " ")

    DialogCard(origin, onDismiss) {
        Text("Customer", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { onPick(BillCustomer.WalkIn) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Walk-in (no name)")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Name") },
            placeholder = { Text("Search customers or type a name") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (typed.isNotEmpty()) onPick(BillCustomer.OneOff(typed)) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        if (query.isBlank() && suggestions.isNotEmpty()) {
            Text("Recent", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
        }
        suggestions.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(BillCustomer.Party(p.id, p.name)) }.padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull("Customer", if (p.book == RegisterBook.LOCAL) "Local" else null, p.phone).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
        if (typed.isNotEmpty()) {
            TextButton(onClick = { onPick(BillCustomer.OneOff(typed)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Just this bill: \"$typed\"", modifier = Modifier.fillMaxWidth(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    }
}

/** The bill's discount in rupees; 0 or empty removes it. */
@Composable
fun DiscountDialog(currentPaise: Long, subtotalPaise: Long, origin: Offset?, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var text by remember { mutableStateOf(if (currentPaise > 0) paiseToInput(currentPaise) else "") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val paise = if (text.isBlank()) 0L else parseRupeesToPaise(text)
    val error = when {
        paise == null -> "Enter an amount, e.g. 10"
        paise >= subtotalPaise && paise > 0 -> "The discount must be less than ${formatInr(subtotalPaise)}"
        else -> null
    }
    fun save() { if (error == null) onSave(paise!!) }
    DialogCard(origin, onDismiss) {
        Text("Discount", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Discount (₹)") },
            singleLine = true,
            isError = error != null && text.isNotBlank(),
            supportingText = { Text(if (text.isNotBlank() && error != null) error else "Taken off the subtotal before rounding.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (currentPaise > 0) TextButton(onClick = { onSave(0) }) { Text("Remove", color = cs.error) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { save() }, enabled = error == null) { Text("Save") }
        }
    }
}

/** How the bill is paid (scope 9.3). One tap saves the bill. */
@Composable
fun PaymentDialog(totalPaise: Long, customerLabel: String, saving: Boolean, origin: Offset?, onDismiss: () -> Unit, onPay: (PaymentMode) -> Unit) {
    val cs = MaterialTheme.colorScheme
    DialogCard(origin, onDismiss) {
        Text("Payment", style = MaterialTheme.typography.headlineSmall)
        Text(customerLabel, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(formatInr(totalPaise), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onPay(PaymentMode.CASH) }, enabled = !saving, modifier = Modifier.weight(1f).height(56.dp)) {
                Icon(Icons.Default.Payments, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Cash")
            }
            FilledTonalButton(onClick = { onPay(PaymentMode.UPI) }, enabled = !saving, modifier = Modifier.weight(1f).height(56.dp)) {
                Icon(Icons.Default.QrCode2, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("UPI")
            }
        }
        Text(
            "The bill is saved as paid in full.",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Back") }
        }
    }
}
