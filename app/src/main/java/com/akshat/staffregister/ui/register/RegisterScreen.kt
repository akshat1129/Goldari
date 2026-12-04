package com.akshat.staffregister.ui.register

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Today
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

private val RegisterTabs = listOf("Daily page", "Register", "Local")

/** The Register lateral. Phase R0 only sets out its three pages; R1 to R3 fill them in. */
@Composable
fun RegisterScreen(onOpenSettings: () -> Unit, bottomBar: @Composable () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            LateralTopBar(
                title = "Register",
                onOpenSettings = onOpenSettings,
                tabs = RegisterTabs,
                selectedTab = tab,
                onSelectTab = { tab = it }
            )
        },
        bottomBar = bottomBar
    ) { padding ->
        Box(
            Modifier.padding(padding).fillMaxSize().horizontalSwipe(
                onSwipeLeft = { if (tab < RegisterTabs.lastIndex) tab++ },
                onSwipeRight = { if (tab > 0) tab-- }
            )
        ) {
            when (tab) {
                0 -> ComingSoon(
                    Icons.Default.Today, "Daily page",
                    "Today's credit and payment entries will be written here, just like the paper daily page."
                )
                1 -> ComingSoon(
                    Icons.AutoMirrored.Filled.MenuBook, "Register",
                    "Customers and suppliers with their running balances will appear here."
                )
                else -> ComingSoon(
                    Icons.Default.Groups, "Local register",
                    "Small dues from local customers, cleared within a few days, will be kept here."
                )
            }
        }
    }
}
