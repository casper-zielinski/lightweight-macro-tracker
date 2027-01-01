package at.casperzielinski.macrotracker.ui.streak

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.domain.DinoStage
import at.casperzielinski.macrotracker.domain.Streak
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme

/** Kopf mit der Streak für die TopBar von Home. Öffnet das Streak-Modal. */
@Composable
fun StreakAction() {
    val context = LocalContext.current
    val viewModel = viewModel<StreakViewModel>(factory = StreakViewModel.factory(context.appContainer))
    val streak by viewModel.state.collectAsStateWithLifecycle()
    val isSignedIn by viewModel.isSignedIn.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }

    streak?.let { StreakActionContent(streak = it, isSignedIn = isSignedIn, onReset = viewModel::reset) }
}

@Composable
fun StreakActionContent(streak: Streak, isSignedIn: Boolean, onReset: () -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var isConfirming by rememberSaveable { mutableStateOf(false) }
    val label = pluralStringResource(R.plurals.streak_description, streak.days, streak.days)

    TextButton(onClick = { isOpen = true }) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clearAndSetSemantics { contentDescription = label },
        ) {
            DinoHead(streak.stage)
            Spacer(Modifier.width(6.dp))
            Text(
                text = streak.days.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }

    if (isOpen) {
        StreakDialog(streak = streak, onReset = { isConfirming = true }, onDismiss = { isOpen = false })
    }
    if (isConfirming) {
        ResetStreakDialog(
            days = streak.days,
            isSignedIn = isSignedIn,
            onConfirm = {
                isConfirming = false
                onReset()
            },
            onDismiss = { isConfirming = false },
        )
    }
}

@Composable
private fun StreakDialog(streak: Streak, onReset: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 420.dp),
        ) {
            StreakDialogContent(streak, onReset, onDismiss)
        }
    }
}

@Composable
private fun StreakDialogContent(streak: Streak, onReset: () -> Unit, onDismiss: () -> Unit) {
    val stage = streak.stage
    val accent = Color(stage.art.accent)

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DinoScene(stage, Modifier.fillMaxWidth())
        Column(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = pluralStringResource(R.plurals.streak_days, streak.days, streak.days),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(stage.label),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                )
            }
            StageSteps(stage, accent)
            Text(
                text = stage.next?.let { next ->
                    val left = next.fromDay - streak.days
                    pluralStringResource(R.plurals.streak_next_stage, left, stringResource(next.label), left)
                } ?: stringResource(R.string.streak_final_stage),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(
                    if (streak.days > 0 && !streak.isTodayLogged) R.string.streak_hint_today else R.string.streak_hint,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onReset, enabled = streak.days > 0) {
                    Text(
                        text = stringResource(R.string.streak_reset),
                        color = if (streak.days > 0) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

/** Ein Balken je Stufe, erreichte leuchten. */
@Composable
private fun StageSteps(stage: DinoStage, accent: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DinoStage.entries.forEach { step ->
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .background(
                        color = if (step <= stage) accent else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(4.dp),
                    ),
            )
        }
    }
}

@Composable
private fun ResetStreakDialog(days: Int, isSignedIn: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.streak_reset_title)) },
        text = {
            val text = pluralStringResource(R.plurals.streak_reset_text, days, days)
            Text(if (isSignedIn) "$text " + stringResource(R.string.streak_reset_everywhere) else text)
        },
        confirmButton = {
            TextButton(onConfirm) {
                Text(stringResource(R.string.streak_reset_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

private val DinoStage.label: Int
    get() = when (this) {
        DinoStage.Hatchling -> R.string.dino_hatchling
        DinoStage.Nestling -> R.string.dino_nestling
        DinoStage.Sprinter -> R.string.dino_sprinter
        DinoStage.Hunter -> R.string.dino_hunter
        DinoStage.Brawler -> R.string.dino_brawler
        DinoStage.Alpha -> R.string.dino_alpha
        DinoStage.Thunder -> R.string.dino_thunder
        DinoStage.Titan -> R.string.dino_titan
        DinoStage.Inferno -> R.string.dino_inferno
        DinoStage.Eclipse -> R.string.dino_eclipse
        DinoStage.KingRex -> R.string.dino_king_rex
    }

@Preview
@Composable
private fun StreakDialogPreview() = MacroTrackerTheme {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        StreakDialogContent(Streak(days = 23, isTodayLogged = true), onReset = {}, onDismiss = {})
    }
}
