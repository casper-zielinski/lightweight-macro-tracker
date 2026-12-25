package at.casperzielinski.macrotracker.backup

import at.casperzielinski.macrotracker.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private var written: String? = null
    private var imported: String? = null
    private val repository = object : BackupRepository {
        override suspend fun export() = "data"
        override suspend fun import(json: String) {
            if (json == "broken") throw InvalidBackupException("broken")
            imported = json
        }
    }
    private val viewModel = BackupViewModel(repository)

    @Test
    fun exportWritesTheBackup() = runTest {
        viewModel.export { written = it }

        assertEquals("data", written)
        assertEquals(BackupResult.Exported, viewModel.results.first())
    }

    @Test
    fun importReadsTheBackup() = runTest {
        viewModel.import { "file" }

        assertEquals("file", imported)
        assertEquals(BackupResult.Imported, viewModel.results.first())
    }

    @Test
    fun invalidFileIsReported() = runTest {
        viewModel.import { "broken" }

        assertNull(imported)
        assertEquals(BackupResult.InvalidFile, viewModel.results.first())
    }

    @Test
    fun fileErrorsAreReported() = runTest {
        viewModel.export { throw IOException("disk full") }
        assertEquals(BackupResult.ExportFailed, viewModel.results.first())

        viewModel.import { throw SecurityException("no access") }
        assertEquals(BackupResult.InvalidFile, viewModel.results.first())
    }
}
