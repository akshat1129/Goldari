package com.akshat.staffregister.ui.billing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddShoppingCart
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

private val BillingTabs = listOf("New bill", "Bills")

/** The Billing lateral. Phase R0 only sets out its pages; B1 to B4 fill them in. */
@Composable
fun BillingScreen(onOpenSettings: () -> Unit, bottomBar: @Composable () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            LateralTopBar(
                title = "Billing",
                onOpenSettings = onOpenSettings,
                tabs = BillingTabs,
                selectedTab = tab,
                onSelectTab = { tab = it }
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
                    "Pick items, adjust prices and print the bill. Coming in the billing phases."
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
