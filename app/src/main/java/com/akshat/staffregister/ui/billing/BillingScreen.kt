package com.akshat.staffregister.ui.billing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.akshat.staffregister.ui.common.ComingSoon
import com.akshat.staffregister.ui.common.LateralTopBar
import com.akshat.staffregister.ui.common.horizontalSwipe
import com.akshat.staffregister.ui.common.rememberOriginTracker

private val BillingTabs = listOf("New bill", "Bills")

/**
 * The Billing lateral: New bill and Bills (filled in from Phase B2), and the item list (Phase B1),
 * which opens from the icon in the top bar (scope Section 4).
 */
@Composable
fun BillingScreen(onOpenSettings: () -> Unit, onOpenItems: () -> Unit, bottomBar: @Composable () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val itemsTracker = rememberOriginTracker()
    val openItems = { itemsTracker.mark(); onOpenItems() }
    Scaffold(
        topBar = {
            LateralTopBar(
                title = "Billing",
                onOpenSettings = onOpenSettings,
                tabs = BillingTabs,
                selectedTab = tab,
                onSelectTab = { tab = it },
                extraActions = {
                    IconButton(onClick = openItems, modifier = itemsTracker.modifier) {
                        Icon(Icons.Default.Inventory2, contentDescription = "Items")
                    }
                }
            )
        },
        bottomBar = bottomBar
    ) { padding ->
        Box(
            Modifier.padding(padding).fillMaxSize().horizontalSwipe(
                onSwipeLeft = { if (tab < BillingTabs.lastIndex) tab++ },
                onSwipeRight = { if (tab > 0) tab-- }
            )
        ) {
            if (tab == 0) {
                ComingSoon(
                    Icons.Default.AddShoppingCart, "New bill",
                    "Making bills comes in the next phase. The item list is ready now: add the shop's items " +
                        "with their prices, so billing can start from them.",
                    actionLabel = "Open item list",
                    onAction = openItems
                )
            } else {
                ComingSoon(
                    Icons.AutoMirrored.Filled.ReceiptLong, "Bills",
                    "Every bill you make will be listed here by date."
                )
            }
        }
    }
}
