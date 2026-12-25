package at.casperzielinski.macrotracker.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.casperzielinski.macrotracker.AppContainer
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class BackupResult { Exported, ExportFailed, Imported, InvalidFile }

class BackupViewModel(private val repository: BackupRepository) : ViewModel() {
    private val resultEvents = Channel<BackupResult>(Channel.BUFFERED)
    val results: Flow<BackupResult> = resultEvents.receiveAsFlow()

    fun export(write: suspend (String) -> Unit) = launchCatchingFileErrors(onError = BackupResult.ExportFailed) {
        write(repository.export())
        BackupResult.Exported
    }

    fun import(read: suspend () -> String) = launchCatchingFileErrors(onError = BackupResult.InvalidFile) {
        repository.import(read())
        BackupResult.Imported
    }

    private fun launchCatchingFileErrors(onError: BackupResult, block: suspend () -> BackupResult) {
        viewModelScope.launch {
            val result = try {
                block()
            } catch (_: InvalidBackupException) {
                onError
            } catch (_: IOException) {
                onError
            } catch (_: SecurityException) {
                onError
            }
            resultEvents.send(result)
        }
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { BackupViewModel(container.backup) }
        }
    }
}
