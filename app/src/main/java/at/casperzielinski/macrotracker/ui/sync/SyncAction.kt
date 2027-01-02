package at.casperzielinski.macrotracker.ui.sync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.domain.LogSource

/** Auf demselben Screen immer dasselbe ViewModel, egal wer es holt. */
@Composable
fun syncViewModel(): SyncViewModel =
    viewModel(factory = SyncViewModel.factory(LocalContext.current.appContainer))

/** Wolke für die TopBar von Home. */
@Composable
fun SyncAction() {
    val viewModel = syncViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    SyncButton(newCount = state.newCount, onClick = viewModel::open)
}

@Composable
fun SyncButton(newCount: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        BadgedBox(
            badge = {
                if (newCount > 0) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.clearAndSetSemantics {},
                    ) { Text(if (newCount > 99) "99+" else newCount.toString()) }
                }
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_cloud),
                contentDescription = if (newCount > 0) {
                    pluralStringResource(R.plurals.sync_open_new, newCount, newCount)
                } else {
                    stringResource(R.string.sync_open)
                },
            )
        }
    }
}

/** Hinweis über der Tagesliste, solange online etwas Neues oder Geändertes liegt. [changedCount] ist ein Teil von [newCount]. */
@Composable
fun NewOnlineBanner(newCount: Int, changedCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_cloud), contentDescription = null, modifier = Modifier.size(22.dp))
            Text(
                text = when (changedCount) {
                    0 -> pluralStringResource(R.plurals.sync_banner, newCount, newCount)
                    newCount -> pluralStringResource(R.plurals.sync_banner_changed, changedCount, changedCount)
                    else -> pluralStringResource(R.plurals.sync_banner_both, changedCount, changedCount, newCount - changedCount)
                },
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(R.string.sync_review), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Globus: in der Web App geloggt. Handy: hier geloggt. */
@Composable
fun SourceIcon(source: LogSource, modifier: Modifier = Modifier) {
    val isWeb = source == LogSource.WEB
    Icon(
        painter = painterResource(if (isWeb) R.drawable.ic_web else R.drawable.ic_phone),
        contentDescription = stringResource(if (isWeb) R.string.source_web else R.string.source_phone),
        tint = if (isWeb) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.size(20.dp),
    )
}
