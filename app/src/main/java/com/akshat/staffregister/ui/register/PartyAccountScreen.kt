package com.akshat.staffregister.ui.register

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.core.paiseToInput
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.repository.PartyDraft
import com.akshat.staffregister.domain.RegisterBalances
import com.akshat.staffregister.domain.RegisterRules
import com.akshat.staffregister.domain.model.RegisterEntryType
import com.akshat.staffregister.ui.common.AnimatedAmountText
import com.akshat.staffregister.ui.common.SimpleFactory
import com.akshat.staffregister.ui.common.rememberContainer
import com.akshat.staffregister.ui.common.rememberOriginTracker
import com.akshat.staffregister.ui.ledger.DeleteTransactionDialog
import com.akshat.staffregister.ui.ledger.TransactionActionSheet
import kotlinx.coroutines.launch
import kotlin.math.abs

private sealed interface EntryFormMode {
    data class Add(val type: RegisterEntryType, val origin: Offset?) : EntryFormMode
    data class Edit(val entry: RegisterEntryEntity) : EntryFormMode
}

/** A customer's or supplier's account: balance, quick entries and the full history. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyAccountScreen(partyId: String, onBack: () -> Unit) {
    val container = rememberContainer()
    val scope = rememberCoroutineScope()
    val vm: PartyAccountViewModel = viewModel(
        key = "party-$partyId",
        factory = SimpleFactory { PartyAccountViewModel(container, partyId) }
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val deletePreview by vm.deletePreview.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val party = state.party
    val snackbarHostState = remember { SnackbarHostState() }
    val cs = MaterialTheme.colorScheme

    var menuOpen by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showArchive by remember { mutableStateOf(false) }
    var formMode by remember { mutableStateOf<EntryFormMode?>(null) }
    var actionEntry by remember { mutableStateOf<RegisterEntryEntity?>(null) }
    var deleteEntry by remember { mutableStateOf<RegisterEntryEntity?>(null) }
    var deleteStep by remember { mutableIntStateOf(0) } // 0 = none, 1 = summary, 2 = type the name
    var typedName by remember { mutableStateOf("") }

    fun showUndo(message: String, onUndo: () -> Unit) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message, actionLabel = "Undo", withDismissAction = true, duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    fun closeDelete() {
        deleteStep = 0
        typedName = ""
        vm.cancelDelete()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(party?.name ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (party != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("Edit details") }, onClick = { menuOpen = false; showEdit = true })
                                if (party.isArchived) {
                                    DropdownMenuItem(text = { Text("Unarchive") }, onClick = { menuOpen = false; vm.setArchived(false) })
                                } else {
                                    DropdownMenuItem(text = { Text("Archive") }, onClick = { menuOpen = false; showArchive = true })
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete permanently", color = cs.error) },
                                    onClick = { menuOpen = false; typedName = ""; vm.prepareDelete(); deleteStep = 1 }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background, scrolledContainerColor = cs.background)
            )
        }
    ) { padding ->
        if (party == null) {
            if (!state.isLoading) {
                Text("This party no longer exists.", modifier = Modifier.padding(padding).padding(20.dp))
            }
            return@Scaffold
        }
        val types = RegisterRules.entryTypesFor(party.type)
        val firstTracker = rememberOriginTracker()
        val secondTracker = rememberOriginTracker()

        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = if (snackbarHostState.currentSnackbarData != null) 96.dp else 32.dp)
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        AnimatedAmountText(abs(state.balancePaise), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        MeaningChip(RegisterBalances.meaning(party.type, state.balancePaise), Modifier.padding(vertical = 8.dp))
                        Text(balanceSentence(party.name, party.type, state.balancePaise), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            listOfNotNull(party.type.label(), party.book.label(), party.phone).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        party.note?.let {
                            Text("Note: $it", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                        }
                        if (party.isArchived) {
                            Text(
                                "Archived: hidden from the ${party.book.label()} and its totals.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { firstTracker.mark(); formMode = EntryFormMode.Add(types[0], firstTracker.windowCenter) },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).then(firstTracker.modifier)
                    ) { Text(types[0].label()) }
                    FilledTonalButton(
                        onClick = { secondTracker.mark(); formMode = EntryFormMode.Add(types[1], secondTracker.windowCenter) },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).then(secondTracker.modifier)
                    ) { Text(types[1].label()) }
                }
            }
            item {
                Text("History", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
            }
            if (state.rows.isEmpty()) {
                item {
                    Text("Nothing recorded yet.", color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                }
            }
            items(state.rows, key = { it.entry.id }) { row ->
                Column(Modifier.animateItem()) {
                    EntryRow(row, onClick = { actionEntry = row.entry })
                    HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }

    // ----- add / edit an entry -----
    val mode = formMode
    if (mode != null && party != null) {
        val editing = (mode as? EntryFormMode.Edit)?.entry
        // When editing, the entry's own amount is taken out so the preview shows the new balance.
        val base = state.balancePaise - (editing?.takeIf { !it.settledToday }?.signedAmountPaise ?: 0L)
        EntryFormDialog(
            title = if (editing == null) "${(mode as EntryFormMode.Add).type.label()} · ${party.name}" else "Edit entry · ${party.name}",
            confirmLabel = if (editing == null) "Save" else "Update",
            partyName = party.name,
            partyType = party.type,
            baseBalancePaise = base,
            origin = (mode as? EntryFormMode.Add)?.origin,
            initialType = editing?.type ?: (mode as EntryFormMode.Add).type,
            initialDate = editing?.entryDate ?: Dates.today(),
            initialAmount = editing?.let { paiseToInput(abs(it.signedAmountPaise)) } ?: "",
            initialNote = editing?.note ?: "",
            initialOutstanding = editing?.let { it.signedAmountPaise >= 0 } ?: true,
            onDismiss = { formMode = null },
            onSubmit = { input ->
                if (editing == null) {
                    vm.addEntry(input) { id ->
                        if (id != null) showUndo("${formatInr(input.amountPaise)} ${input.type.label().lowercase()} recorded") { vm.deleteEntry(id) }
                    }
                } else {
                    vm.updateEntry(editing.id, input) { previous ->
                        if (previous != null) showUndo("Entry updated") { vm.revertEntry(previous) }
                    }
                }
                formMode = null
            }
        )
    }

    actionEntry?.let { e ->
        TransactionActionSheet(
            summary = "${e.type.label()} · ${formatInr(abs(e.signedAmountPaise))} · ${Dates.shortDisplay(e.entryDate)}",
            onEdit = { formMode = EntryFormMode.Edit(e); actionEntry = null },
            onDelete = { deleteEntry = e; actionEntry = null },
            onDismiss = { actionEntry = null }
        )
    }

    val toDelete = deleteEntry
    if (toDelete != null && party != null) {
        val after = state.balancePaise - (if (toDelete.settledToday) 0L else toDelete.signedAmountPaise)
        DeleteTransactionDialog(
            text = "Delete the ${toDelete.type.label().lowercase()} of ${formatInr(abs(toDelete.signedAmountPaise))} " +
                "dated ${Dates.shortDisplay(toDelete.entryDate)}? Afterwards: ${balanceSentence(party.name, party.type, after)}.",
            onDismiss = { deleteEntry = null },
            onConfirm = {
                vm.deleteEntry(toDelete.id) { removed -> if (removed != null) showUndo("Entry deleted") { vm.restoreEntry(removed) } }
                deleteEntry = null
            }
        )
    }

    // ----- the party -----
    if (showEdit && party != null) {
        PartyFormDialog(
            title = "Edit details",
            confirmLabel = "Save",
            existing = state.allParties,
            editingId = party.id,
            initial = PartyDraft(party.name, party.type, party.book, party.phone, party.note),
            canChangeType = state.canChangeType,
            askOpeningBalance = false,
            onDismiss = { showEdit = false },
            onConfirm = { draft, _ -> vm.saveDetails(draft); showEdit = false }
        )
    }

    if (showArchive && party != null) {
        val balance = state.balancePaise
        AlertDialog(
            onDismissRequest = { showArchive = false },
            title = { Text("Archive ${party.name}?") },
            text = {
                Column {
                    if (balance != 0L) {
                        Text(balanceSentence(party.name, party.type, balance) + ".", color = cs.error, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        "They will be hidden from the ${party.book.label()} and its totals. Their history is kept, " +
                            "and you can unarchive them from \"Archived parties\" at the bottom of the list."
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.setArchived(true); showArchive = false; onBack() }) {
                    Text(if (balance != 0L) "Archive anyway" else "Archive")
                }
            },
            dismissButton = { TextButton(onClick = { showArchive = false }) { Text("Cancel") } }
        )
    }

    // ----- permanent delete: step 1 (what will be lost); a settled party needs only this one -----
    val preview = deletePreview
    if (deleteStep == 1 && preview != null && party != null) {
        val balance = preview.balancePaise
        val confirmations = RegisterRules.deleteConfirmations(balance)
        AlertDialog(
            onDismissRequest = { closeDelete() },
            title = { Text("Delete ${party.name} permanently?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("This removes ${party.name} and ${entriesPhrase(preview.entries)}.")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (balance == 0L) "Balance: ₹0, fully settled."
                        else balanceSentence(party.name, party.type, balance) + ". Deleting erases this record.",
                        color = if (balance != 0L) cs.error else cs.onSurface,
                        fontWeight = if (balance != 0L) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Archiving is safer: it hides the party but keeps everything. A safety copy is saved before " +
                            "deleting, and Settings → Backup → \"Undo last restore or delete\" can bring it back.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!party.isArchived) {
                        TextButton(onClick = { closeDelete(); showArchive = true }) { Text("Archive instead") }
                    }
                }
            },
            confirmButton = {
                if (confirmations == 1) {
                    TextButton(onClick = { deleteStep = 0; vm.deleteParty { onBack() } }) { Text("Delete", color = cs.error) }
                } else {
                    TextButton(onClick = { deleteStep = 2 }) { Text("Continue") }
                }
            },
            dismissButton = { TextButton(onClick = { closeDelete() }) { Text("Cancel") } }
        )
    }

    // ----- permanent delete: step 2 (money is outstanding: state it again and type the name) -----
    if (deleteStep == 2 && preview != null && party != null) {
        val matches = typedName.trim().equals(party.name.trim(), ignoreCase = true)
        AlertDialog(
            onDismissRequest = { closeDelete() },
            title = { Text("Type the name to confirm") },
            text = {
                Column {
                    Text(
                        balanceSentence(party.name, party.type, preview.balancePaise) + ". To delete anyway, type: ${party.name}",
                        color = cs.error
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = typedName, onValueChange = { typedName = it }, singleLine = true, label = { Text("Name") })
                }
            },
            confirmButton = {
                TextButton(enabled = matches, onClick = { deleteStep = 0; vm.deleteParty { onBack() } }) {
                    Text("Delete permanently", color = if (matches) cs.error else Color.Unspecified)
                }
            },
            dismissButton = { TextButton(onClick = { closeDelete() }) { Text("Cancel") } }
        )
    }

    error?.let {
        AlertDialog(
            onDismissRequest = { vm.clearError() },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { vm.clearError() }) { Text("OK") } }
        )
    }
}

/** One history line: what, when, the amount and the balance after it. */
@Composable
private fun EntryRow(row: PartyEntryRow, onClick: () -> Unit) {
    val e = row.entry
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.type.label() + if (e.settledToday) " · settled same day" else "", fontWeight = FontWeight.Medium)
            Text(
                Dates.shortDisplay(e.entryDate) + (e.note?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                (if (e.signedAmountPaise > 0) "+" else "") + formatInr(e.signedAmountPaise),
                fontWeight = FontWeight.SemiBold,
                color = when {
                    e.settledToday -> cs.onSurfaceVariant
                    e.signedAmountPaise < 0 -> cs.primary
                    else -> cs.onSurface
                }
            )
            Text("Balance ${formatInr(row.runningPaise)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}
