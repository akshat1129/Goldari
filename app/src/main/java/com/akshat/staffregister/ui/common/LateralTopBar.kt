package com.akshat.staffregister.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable

/**
 * The header every lateral (Attendance, Register, Billing) shares: its title, the Settings gear,
 * and an optional row of tabs underneath for the pages inside that lateral.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LateralTopBar(
    title: String,
    onOpenSettings: () -> Unit,
    tabs: List<String> = emptyList(),
    selectedTab: Int = 0,
    onSelectTab: (Int) -> Unit = {},
    extraActions: @Composable () -> Unit = {}
) {
    val gearTracker = rememberOriginTracker()
    val background = MaterialTheme.colorScheme.background
    Column {
        TopAppBar(
            title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
            actions = {
                extraActions()
                IconButton(
                    onClick = { gearTracker.mark(); onOpenSettings() },
                    modifier = gearTracker.modifier
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = background,
                scrolledContainerColor = background
            )
        )
        if (tabs.isNotEmpty()) {
            PrimaryTabRow(selectedTabIndex = selectedTab, containerColor = background) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = index == selectedTab,
                        onClick = { if (index != selectedTab) onSelectTab(index) },
                        text = { Text(label) },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
