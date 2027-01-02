package at.casperzielinski.macrotracker.ui.sync

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.sync.PendingChange
import at.casperzielinski.macrotracker.sync.SharedFood
import at.casperzielinski.macrotracker.sync.SharedLog
import at.casperzielinski.macrotracker.sync.SharedPortion
import at.casperzielinski.macrotracker.sync.User
import at.casperzielinski.macrotracker.ui.components.formatDisplayGrams
import at.casperzielinski.macrotracker.ui.components.roundedCarbs
import at.casperzielinski.macrotracker.ui.components.roundedFat
import at.casperzielinski.macrotracker.ui.components.roundedKcal
import at.casperzielinski.macrotracker.ui.components.roundedProtein
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DayFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

data class SyncCallbacks(
    val onSendCode: (String) -> Unit = {},
    val onSignIn: (String) -> Unit = {},
    val onUseOtherEmail: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onCheck: () -> Unit = {},
    val onToggle: (String) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onUndo: () -> Unit = {},
    val onHide: () -> Unit = {},
    val onUpload: () -> Unit = {},
    val onSelectDay: (LocalDate) -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncSheet(state: SyncUiState, callbacks: SyncCallbacks, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        SyncSheetContent(state, callbacks)
    }
}

@Composable
fun SyncSheetContent(state: SyncUiState, callbacks: SyncCallbacks) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (state.user == null) {
            SignIn(state, callbacks)
        } else {
            Incoming(state, callbacks)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Outgoing(state, callbacks)
            ErrorText(state.error)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.user.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = callbacks.onSignOut) { Text(stringResource(R.string.account_sign_out)) }
            }
        }
    }
}

@Composable
private fun SignIn(state: SyncUiState, callbacks: SyncCallbacks) {
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable(state.codeSentTo) { mutableStateOf("") }
    val isCodeStep = state.codeSentTo != null
    val value = if (isCodeStep) code else email
    val submit = {
        if (value.isNotBlank() && !state.isBusy) {
            if (isCodeStep) callbacks.onSignIn(code) else callbacks.onSendCode(email)
        }
    }

    Title(stringResource(R.string.account_title))
    Muted(
        state.codeSentTo?.let { stringResource(R.string.account_code_text, it) } ?: stringResource(R.string.account_text),
    )
    OutlinedTextField(
        value = value,
        onValueChange = { if (isCodeStep) code = it else email = it },
        label = { Text(stringResource(if (isCodeStep) R.string.account_code else R.string.account_email)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isCodeStep) KeyboardType.Number else KeyboardType.Email,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        modifier = Modifier.fillMaxWidth(),
    )
    ErrorText(state.error)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isCodeStep) {
            TextButton(onClick = callbacks.onUseOtherEmail) { Text(stringResource(R.string.account_other_email)) }
        }
        Button(onClick = submit, enabled = value.isNotBlank() && !state.isBusy) {
            Text(stringResource(if (isCodeStep) R.string.account_sign_in else R.string.account_send))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Incoming(state: SyncUiState, callbacks: SyncCallbacks) {
    val incoming = state.incoming
    val (skipped, selected) = incoming.orEmpty().partition { it.id in state.skipped }
    val doneCount = state.addedCount + state.updatedCount

    Title(stringResource(R.string.sync_title_day, state.day.format(DayFormatter)))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Subtitle(stringResource(R.string.sync_new_title), Modifier.weight(1f))
        TextButton(onClick = callbacks.onCheck, enabled = !state.isBusy) { Text(stringResource(R.string.sync_check)) }
    }
    if (doneCount > 0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = listOfNotNull(
                    R.plurals.sync_added.takeIf { state.addedCount > 0 }?.let { it to state.addedCount },
                    R.plurals.sync_updated.takeIf { state.updatedCount > 0 }?.let { it to state.updatedCount },
                ).map { (text, count) -> pluralStringResource(text, count, count) }.joinToString(", "),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = callbacks.onUndo, enabled = !state.isBusy) { Text(stringResource(R.string.action_undo)) }
        }
    }
    when {
        incoming == null -> Muted(stringResource(if (state.isBusy) R.string.sync_loading else R.string.sync_not_checked))
        incoming.isEmpty() -> if (doneCount == 0) Muted(stringResource(R.string.sync_new_none))
        else -> {
            val hasChanges = incoming.any { it.id in state.changed }
            Muted(stringResource(if (hasChanges) R.string.sync_changed_text else R.string.sync_new_text))
            ItemList(
                items = incoming.map { item ->
                    item to when (item.id) {
                        in state.conflicts -> R.string.sync_online_conflict
                        in state.changed -> R.string.sync_online_changed
                        else -> null
                    }
                },
                skipped = state.skipped,
                onToggle = callbacks.onToggle,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (skipped.isNotEmpty()) {
                    val isDismiss = skipped.any { it.id in state.changed }
                    TextButton(onClick = callbacks.onHide, enabled = !state.isBusy) {
                        Text(stringResource(if (isDismiss) R.string.sync_dismiss else R.string.sync_hide))
                    }
                }
                Button(onClick = callbacks.onAdd, enabled = selected.isNotEmpty() && !state.isBusy) {
                    val isUpdate = selected.any { it.id in state.changed }
                    Text(stringResource(if (isUpdate) R.string.sync_update else R.string.sync_add))
                }
            }
        }
    }
    if (state.otherDays.isNotEmpty()) {
        Muted(stringResource(R.string.sync_other_days))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.otherDays.forEach { (day, count) ->
                SuggestionChip(
                    onClick = { callbacks.onSelectDay(day) },
                    label = { Text(stringResource(R.string.sync_day_count, day.format(DayFormatter), count)) },
                )
            }
        }
    }
}

@Composable
private fun Outgoing(state: SyncUiState, callbacks: SyncCallbacks) {
    Subtitle(stringResource(R.string.sync_pending_title))
    if (state.pending.isEmpty()) {
        Muted(stringResource(if (state.conflicts.isEmpty()) R.string.sync_pending_none else R.string.sync_pending_conflict))
        return
    }
    Muted(stringResource(R.string.sync_pending_text))
    ItemList(
        items = state.pending.map { (item, kind) ->
            item to when (kind) {
                PendingChange.Kind.New -> null
                PendingChange.Kind.Changed -> R.string.sync_kind_changed
                PendingChange.Kind.Deleted -> R.string.sync_kind_deleted
            }
        },
        skipped = state.skipped,
        onToggle = callbacks.onToggle,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Button(onClick = callbacks.onUpload, enabled = !state.isBusy && state.pending.any { it.item.id !in state.skipped }) {
            Text(stringResource(R.string.sync_upload))
        }
    }
}

/** Jedes Item mit einem Hinweis, was damit ist. */
@Composable
private fun ItemList(items: List<Pair<SharedLog, Int?>>, skipped: Set<String>, onToggle: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            items.forEach { (item, note) -> ItemRow(item, note, isSelected = item.id !in skipped, onToggle = { onToggle(item.id) }) }
        }
    }
}

@Composable
private fun ItemRow(item: SharedLog, @StringRes note: Int?, isSelected: Boolean, onToggle: () -> Unit) {
    val macros = item.macros
    val details = listOfNotNull(
        note?.let { stringResource(it) },
        item.section,
        item.portions.singleOrNull()?.let { formatDisplayGrams(it.grams) },
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isSelected, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isSelected, onCheckedChange = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (details.isNotEmpty()) Details(details.joinToString(" · "))
            Details(
                stringResource(
                    R.string.sync_item_macros,
                    macros.roundedKcal(), macros.roundedProtein(), macros.roundedCarbs(), macros.roundedFat(),
                ),
            )
        }
        SourceIcon(item.source)
    }
}

@Composable
private fun Details(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Subtitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.semantics { heading() })
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(error: SyncError?) {
    if (error == null) return
    val text = when (error) {
        SyncError.Offline -> R.string.sync_error_offline
        SyncError.InvalidEmail -> R.string.sync_error_email
        SyncError.EmailNotAllowed -> R.string.sync_error_email_blocked
        SyncError.TooManyEmails -> R.string.sync_error_rate
        SyncError.WrongCode -> R.string.sync_error_code
        SyncError.SignedOut -> R.string.sync_error_signed_out
        SyncError.Other -> R.string.sync_error_other
    }
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Preview
@Composable
private fun SyncSheetPreview() {
    val oats = SharedFood("f", "Oats", 100.0, 372.0, 13.5, 58.7, 7.0)
    fun item(id: String, name: String, source: LogSource) =
        SharedLog(id, "2026-12-31", 0, source, "Breakfast", name, listOf(SharedPortion(60.0, oats)))
    MacroTrackerTheme {
        Surface {
            SyncSheetContent(
                state = SyncUiState(
                    day = LocalDate.of(2026, 12, 31),
                    user = User("u", "casper@example.com"),
                    incoming = listOf(item("1", "Skyr berry bowl", LogSource.WEB), item("2", "Oats", LogSource.WEB)),
                    changed = setOf("2"),
                    otherDays = mapOf(LocalDate.of(2027, 1, 1) to 2),
                    pending = listOf(PendingChange(item("3", "Oats bowl", LogSource.PHONE), PendingChange.Kind.Changed)),
                    skipped = setOf("2"),
                ),
                callbacks = SyncCallbacks(),
            )
        }
    }
}
