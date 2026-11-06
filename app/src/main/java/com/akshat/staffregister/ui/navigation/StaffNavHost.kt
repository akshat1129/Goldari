package com.akshat.staffregister.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.akshat.staffregister.ui.attendance.AttendanceScreen
import com.akshat.staffregister.ui.common.rememberContainer
import com.akshat.staffregister.ui.ledger.AccountScreen
import com.akshat.staffregister.ui.ledger.LedgerScreen
import com.akshat.staffregister.ui.settings.InactiveEmployeesScreen
import com.akshat.staffregister.ui.settings.SettingsScreen

object Routes {
    const val ATTENDANCE = "attendance"
    const val LEDGER = "ledger"
    const val SETTINGS = "settings"
    const val INACTIVE = "inactive"
    const val ACCOUNT = "account/{employeeId}"
    fun account(employeeId: String) = "account/$employeeId"
}

@Composable
fun StaffNavHost() {
    val nav = rememberNavController()
    val container = rememberContainer()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route

    val bottomBar: @Composable () -> Unit = {
        NavigationBar {
            NavigationBarItem(
                selected = current == Routes.ATTENDANCE,
                onClick = { nav.navigateTopLevel(Routes.ATTENDANCE) },
                icon = { Icon(Icons.Default.EventAvailable, contentDescription = null) },
                label = { Text("Attendance") }
            )
            NavigationBarItem(
                selected = current == Routes.LEDGER,
                onClick = { nav.navigateTopLevel(Routes.LEDGER) },
                icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                label = { Text("Ledger") }
            )
        }
    }

    NavHost(navController = nav, startDestination = Routes.ATTENDANCE) {
        composable(Routes.ATTENDANCE) {
            AttendanceScreen(
                onOpenAccount = { nav.navigate(Routes.account(it)) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                bottomBar = bottomBar
            )
        }
        composable(Routes.LEDGER) {
            LedgerScreen(
                onOpenAccount = { nav.navigate(Routes.account(it)) },
                bottomBar = bottomBar
            )
        }
        composable(
            route = Routes.ACCOUNT,
            arguments = listOf(navArgument("employeeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("employeeId")
            if (id != null) {
                AccountScreen(
                    employeeId = id,
                    onOpenDate = { date ->
                        // Show that date in the attendance register for correction.
                        container.attendanceDateRequest.value = date
                        nav.navigateTopLevel(Routes.ATTENDANCE)
                    },
                    onBack = { nav.popBackStack() }
                )
            }
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onOpenInactive = { nav.navigate(Routes.INACTIVE) }
            )
        }
        composable(Routes.INACTIVE) {
            InactiveEmployeesScreen(
                onOpenAccount = { nav.navigate(Routes.account(it)) },
                onBack = { nav.popBackStack() }
            )
        }
    }
}

private fun androidx.navigation.NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(Routes.ATTENDANCE) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
