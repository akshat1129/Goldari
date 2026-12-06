package com.akshat.staffregister.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akshat.staffregister.ui.theme.LocalLedgerColors
import androidx.compose.material3.TopAppBar as M3TopAppBar

/** The thin gold line under every red header, like the edge of a ledger's cover. */
@Composable
fun GoldRule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(3.dp).background(LocalLedgerColors.current.gold))
}

/**
 * The app's header bar: ledger red with light text and a gold rule underneath. Takes the same
 * main arguments as Material's TopAppBar so screens only change their import.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    withRule: Boolean = true
) {
    val lc = LocalLedgerColors.current
    Column(modifier) {
        M3TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = lc.header,
                scrolledContainerColor = lc.header,
                titleContentColor = lc.onHeader,
                navigationIconContentColor = lc.onHeader,
                actionIconContentColor = lc.onHeader
            )
        )
        if (withRule) GoldRule()
    }
}

/**
 * The header every lateral (Attendance, Register, Billing) shares: its title, the Settings gear,
 * and an optional row of tabs underneath whose gold underline slides to the chosen tab.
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
    val lc = LocalLedgerColors.current
    Column {
        TopAppBar(
            title = { Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1) },
            actions = {
                extraActions()
                IconButton(
                    onClick = { gearTracker.mark(); onOpenSettings() },
                    modifier = gearTracker.modifier
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            },
            withRule = tabs.isEmpty()
        )
        if (tabs.isNotEmpty()) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = lc.header,
                contentColor = lc.onHeader,
                indicator = {
                    TabRowDefaults.PrimaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(selectedTab, matchContentSize = true),
                        width = Dp.Unspecified,
                        height = 3.dp,
                        color = lc.goldBright,
                        shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                    )
                },
                divider = { GoldRule() }
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = index == selectedTab,
                        onClick = { if (index != selectedTab) onSelectTab(index) },
                        text = {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Visible
                            )
                        },
                        selectedContentColor = lc.onHeader,
                        unselectedContentColor = lc.onHeaderDim
                    )
                }
            }
        }
    }
}
