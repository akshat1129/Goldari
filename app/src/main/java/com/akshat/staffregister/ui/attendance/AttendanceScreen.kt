package com.akshat.staffregister.ui.attendance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.akshat.staffregister.ui.common.rememberOriginTracker
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.Half
import com.akshat.staffregister.ui.common.EmployeeFormDialog
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.cellLabel
import com.akshat.staffregister.ui.common.rememberContainer
import com.akshat.staffregister.ui.theme.LocalStatusColors
import java.time.Instant
import java.time.ZoneOffset
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.key


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    onOpenAccount: (String) -> Unit,
    onOpenSettings: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val container = rememberContainer()
    val vm: AttendanceViewModel = viewModel(factory = SimpleFactory { AttendanceViewModel(container) })
    val state by vm.uiState.collectAsStateWithLifecycle()

    // Show a date requested from the employee calendar or a reminder tap, but only while this
    // screen is actually showing (the navigation host switches to this tab first).
    LaunchedEffect(Unit) {
        container.attendanceDateRequest.collect { requested ->
            if (requested != null) {
                vm.setDate(requested)
                container.attendanceDateRequest.value = null
            }
        }
    }

    var showAdd by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    val gearTracker = rememberOriginTracker()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Attendance", style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(
                        onClick = { gearTracker.mark(); onOpenSettings() },
                        modifier = gearTracker.modifier
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = bottomBar
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                DateBar(
                    date = state.date,
                    canGoNext = !state.isToday,
                    onPrev = { vm.shiftDay(-1) },
                    onNext = { vm.shiftDay(1) },
                    onPick = { showPicker = true }
                )
            }
            item { HeaderRow() }
            item {
                // The register slides sideways when the date changes.
                AnimatedContent(
                    targetState = state,
                    contentKey = { it.date },
                    transitionSpec = dateSlide { it.date },
                    label = "register"
                ) { shown ->
                    Column(Modifier.fillMaxWidth()) {
                        shown.rows.forEach { row ->
                            key(row.employeeId) {
                                AttendanceRowCard(
                                    row = row,
                                    onCycle = { half -> vm.cycleStatus(row.employeeId, half) },
                                    onLedger = { onOpenAccount(row.employeeId) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!state.isLoading && state.rows.isEmpty()) {
                        Text(
                            "No employees yet. Add your first employee to start the register.",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    FilledTonalButton(onClick = { showAdd = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Employee")
                    }
                }
            }
        }
    }

    if (showAdd) {
        EmployeeFormDialog(
            title = "Add Employee",
            confirmLabel = "Add",
            onDismiss = { showAdd = false },
            onConfirm = { name, wage, notes ->
                vm.addEmployee(name, wage, notes)
                showAdd = false
            }
        )
    }

    if (showPicker) {
        DatePickerHost(
            initial = state.date,
            onPick = { vm.setDate(it) },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun DateBar(
    date: String,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
        }
        TextButton(onClick = onPick, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            AnimatedContent(
                targetState = date,
                transitionSpec = dateSlide { it },
                label = "dateLabel"
            ) { d ->
                Text(
                    Dates.compact(d),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
        }
    }
}

@Composable
private fun HeaderRow() {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("EMPLOYEE", Modifier.weight(1.2f), style = style, color = color)
        Text("FIRST HALF", Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.Center)
        Text("SECOND HALF", Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.Center)
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun AttendanceRowCard(
    row: AttendanceRow,
    onCycle: (Half) -> Unit,
    onLedger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val walletTracker = rememberOriginTracker()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1.2f)) {
                Text(
                    row.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!row.wageSet) {
                    Text("Wage not set", color = cs.error, fontSize = 11.sp)
                }
            }
            StatusChip(row.first, Modifier.weight(1f)) { onCycle(Half.FIRST) }
            StatusChip(row.second, Modifier.weight(1f)) { onCycle(Half.SECOND) }
            IconButton(
                onClick = { walletTracker.mark(); onLedger() },
                modifier = walletTracker.modifier
            ) {
                Icon(
                    Icons.Default.AccountBalanceWallet,
                    contentDescription = "Open ledger for ${row.name}",
                    tint = cs.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * One tap cycles Not marked -> Present -> Absent. Only this button carries green or red. The colour
 * fades between states and the button gives a tiny press "squish".
 */
@Composable
private fun StatusChip(status: AttendanceStatus?, modifier: Modifier, onClick: () -> Unit) {
    val sc = LocalStatusColors.current
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val targetBg: Color
    val targetFg: Color
    when (status) {
        AttendanceStatus.PRESENT -> { targetBg = sc.presentBg; targetFg = sc.presentFg }
        AttendanceStatus.ABSENT -> { targetBg = sc.absentBg; targetFg = sc.absentFg }
        null -> { targetBg = Color.Transparent; targetFg = cs.onSurfaceVariant }
    }
    val bg by animateColorAsState(targetBg, tween(180), label = "chipBg")
    val fg by animateColorAsState(targetFg, tween(180), label = "chipFg")
    val dashAlpha by animateFloatAsState(if (status == null) 1f else 0f, tween(180), label = "chipDash")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(90), label = "chipPress")
    val dash = cs.outline
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(bg)
            .drawBehind {
                if (dashAlpha > 0f) {
                    drawRoundRect(
                        color = dash.copy(alpha = dashAlpha),
                        cornerRadius = CornerRadius(12.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                    )
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClickLabel = "Change status",
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            status.cellLabel(),
            color = fg,
            fontSize = if (status == null) 10.sp else 12.sp,
            fontWeight = if (status == null) FontWeight.Normal else FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerHost(initial: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = Dates.parse(initial).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = state)
    }
}

/** Slides forward in time in from the right and backward in from the left. */
private fun <S> dateSlide(dateOf: (S) -> String): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
    val dir = if (dateOf(targetState) > dateOf(initialState)) 1 else -1
    (slideInHorizontally(tween(260)) { it * dir } + fadeIn(tween(260))) togetherWith
            (slideOutHorizontally(tween(260)) { -it * dir } + fadeOut(tween(160)))
}
