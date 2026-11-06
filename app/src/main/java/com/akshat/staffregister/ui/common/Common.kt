package com.akshat.staffregister.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.akshat.staffregister.AppContainer
import com.akshat.staffregister.StaffApp
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.BalanceMeaning
import com.akshat.staffregister.domain.model.Half

class SimpleFactory(private val build: () -> ViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = build() as T
}

@Composable
fun rememberContainer(): AppContainer =
    (LocalContext.current.applicationContext as StaffApp).container

fun BalanceMeaning.label(): String = when (this) {
    BalanceMeaning.DUE_TO_EMPLOYEE -> "Due to employee"
    BalanceMeaning.SETTLED -> "Settled"
    BalanceMeaning.ADVANCE_TO_WORK_OFF -> "Advance to work off"
}

fun Half.label(): String = when (this) {
    Half.FIRST -> "First Half"
    Half.SECOND -> "Second Half"
}

/** Text label so colour is never the only signal. */
fun AttendanceStatus?.cellLabel(): String = when (this) {
    AttendanceStatus.PRESENT -> "✓ Present"
    AttendanceStatus.ABSENT -> "✗ Absent"
    null -> "Not marked"
}
