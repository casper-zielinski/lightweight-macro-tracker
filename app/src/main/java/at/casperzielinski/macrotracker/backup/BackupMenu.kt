package at.casperzielinski.macrotracker.backup

import android.content.ContentResolver
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import java.io.FileNotFoundException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Menü mit Export und Import für die TopBar von Home. Öffnet die Dateidialoge und meldet das Ergebnis. */
@Composable
fun BackupMenu() {
    val context = LocalContext.current
    val viewModel = viewModel<BackupViewModel>(factory = BackupViewModel.factory(context.appContainer))
    var importUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON)) { uri ->
        if (uri != null) viewModel.export { context.contentResolver.write(uri, it) }
    }
    // Manche Dateimanager kennen den JSON-Typ nicht, deshalb alle Dateien anzeigen.
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importUri = it }

    LaunchedEffect(viewModel) {
        viewModel.results.collect { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
    }

    BackupMenuContent(
        onExport = { exportLauncher.launch("macro-tracker-${LocalDate.now()}.json") },
        onImport = { importLauncher.launch(arrayOf("*/*")) },
    )
    importUri?.let { uri ->
        ImportDialog(
            onConfirm = {
                importUri = null
                viewModel.import { context.contentResolver.read(uri) }
            },
            onDismiss = { importUri = null },
        )
    }
}

@Composable
private fun BackupMenuContent(onExport: () -> Unit, onImport: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.backup_menu))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.backup_export)) },
                onClick = {
                    expanded = false
                    onExport()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.backup_import)) },
                onClick = {
                    expanded = false
                    onImport()
                },
            )
        }
    }
}

@Composable
private fun ImportDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import_title)) },
        text = { Text(stringResource(R.string.backup_import_text)) },
        confirmButton = { TextButton(onConfirm) { Text(stringResource(R.string.backup_import_confirm)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

private val BackupResult.message: Int
    get() = when (this) {
        BackupResult.Exported -> R.string.backup_exported
        BackupResult.ExportFailed -> R.string.backup_export_failed
        BackupResult.Imported -> R.string.backup_imported
        BackupResult.InvalidFile -> R.string.backup_invalid_file
    }

private suspend fun ContentResolver.write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
    // "wt" kürzt eine vorhandene, längere Datei.
    val stream = openOutputStream(uri, "wt") ?: throw FileNotFoundException(uri.toString())
    stream.bufferedWriter().use { it.write(text) }
}

private suspend fun ContentResolver.read(uri: Uri): String = withContext(Dispatchers.IO) {
    val stream = openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
    stream.bufferedReader().use { it.readText() }
}

private const val JSON = "application/json"

@Preview
@Composable
private fun BackupMenuPreview() = BackupMenuContent(onExport = {}, onImport = {})

@Preview
@Composable
private fun ImportDialogPreview() = ImportDialog(onConfirm = {}, onDismiss = {})
