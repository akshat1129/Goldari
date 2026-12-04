package com.akshat.staffregister.ui.register

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.domain.PartyBalanceMeaning
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType
import com.akshat.staffregister.ui.theme.LocalStatusColors
import kotlin.math.abs

// Owner-facing words for the register. Pure functions, so the wording is unit tested.

fun RegisterEntryType.label(): String = when (this) {
    RegisterEntryType.CREDIT_SALE -> "Credit sale"
    RegisterEntryType.PAYMENT_RECEIVED -> "Payment received"
    RegisterEntryType.PURCHASE_ON_CREDIT -> "Purchase on credit"
    RegisterEntryType.PAYMENT_MADE -> "Payment made"
    RegisterEntryType.DISCOUNT -> "Discount"
    RegisterEntryType.OPENING_BALANCE -> "Opening balance"
    RegisterEntryType.SET_OFF -> "Set-off"
}

fun PartyType.label(): String = when (this) {
    PartyType.CUSTOMER -> "Customer"
    PartyType.SUPPLIER -> "Supplier"
}

fun RegisterBook.label(): String = when (this) {
    RegisterBook.MAIN -> "Main register"
    RegisterBook.LOCAL -> "Local register"
}

fun PartyBalanceMeaning.label(): String = when (this) {
    PartyBalanceMeaning.TO_RECEIVE -> "To receive"
    PartyBalanceMeaning.TO_PAY -> "To pay"
    PartyBalanceMeaning.ADVANCE -> "Advance"
    PartyBalanceMeaning.SETTLED -> "Settled"
}

/** The two ways an opening balance can go, worded for the party's type. */
fun openingDirectionLabels(type: PartyType): Pair<String, String> = when (type) {
    PartyType.CUSTOMER -> "They owe the shop" to "Paid in advance"
    PartyType.SUPPLIER -> "Shop owes them" to "Paid in advance"
}

/** A plain sentence for a balance, e.g. "Sharma Stores will owe ₹22,000". [future] = "will" vs present tense. */
fun balanceSentence(name: String, type: PartyType, balancePaise: Long, future: Boolean = false): String {
    val amount = formatInr(abs(balancePaise))
    return when {
        balancePaise == 0L -> if (future) "$name will be fully settled" else "$name is fully settled"
        balancePaise < 0L -> if (future) "$name will have an advance of $amount" else "$name has an advance of $amount"
        type == PartyType.CUSTOMER -> if (future) "$name will owe the shop $amount" else "$name owes the shop $amount"
        else -> if (future) "The shop will owe $name $amount" else "The shop owes $name $amount"
    }
}

/** The customer side of a linked person, e.g. "Ramesh owes the shop ₹5,000". */
fun customerSideSentence(name: String, balancePaise: Long): String = when {
    balancePaise > 0 -> "$name owes the shop ${formatInr(balancePaise)}"
    balancePaise < 0 -> "$name has paid ${formatInr(-balancePaise)} in advance"
    else -> "Nothing due on the customer side"
}

/** The supplier side of a linked person, e.g. "The shop owes Ramesh ₹3,000". */
fun supplierSideSentence(name: String, balancePaise: Long): String = when {
    balancePaise > 0 -> "The shop owes $name ${formatInr(balancePaise)}"
    balancePaise < 0 -> "The shop has paid $name ${formatInr(-balancePaise)} in advance"
    else -> "Nothing due on the supplier side"
}

/** The person's overall figure across both sides: customer balance less supplier balance. */
fun overallSentence(netPaise: Long): String = when {
    netPaise > 0 -> "Overall ${formatInr(netPaise)} to receive"
    netPaise < 0 -> "Overall ${formatInr(-netPaise)} to pay"
    else -> "Overall settled"
}

/** The small tag on a daily page row: where the entry went. */
fun dailyTag(settledToday: Boolean, book: RegisterBook?): String = when {
    settledToday -> "Settled"
    book == RegisterBook.LOCAL -> "Local"
    else -> "Register"
}

/** "no entries", "their 1 entry", "all 3 of their entries" */
fun entriesPhrase(count: Int): String = when (count) {
    0 -> "no entries"
    1 -> "their 1 entry"
    else -> "all $count of their entries"
}

/** "To receive" (green), "To pay" (amber), "Advance" (blue) or "Settled" (neutral). Text, never colour alone. */
@Composable
fun MeaningChip(meaning: PartyBalanceMeaning, modifier: Modifier = Modifier) {
    val sc = LocalStatusColors.current
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when (meaning) {
        PartyBalanceMeaning.TO_RECEIVE -> sc.presentBg to sc.presentFg
        PartyBalanceMeaning.TO_PAY -> sc.halfBg to sc.halfFg
        PartyBalanceMeaning.ADVANCE -> cs.secondaryContainer to cs.onSecondaryContainer
        PartyBalanceMeaning.SETTLED -> cs.surfaceContainerHighest to cs.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(12.dp), color = bg, modifier = modifier) {
        Text(
            meaning.label(),
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}
