package at.casperzielinski.macrotracker.ui.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.casperzielinski.macrotracker.AppContainer
import at.casperzielinski.macrotracker.sync.Account
import at.casperzielinski.macrotracker.sync.AddedItems
import at.casperzielinski.macrotracker.sync.OnlineItem
import at.casperzielinski.macrotracker.sync.PendingChange
import at.casperzielinski.macrotracker.sync.RemoteLogs
import at.casperzielinski.macrotracker.sync.SharedLog
import at.casperzielinski.macrotracker.sync.Supabase
import at.casperzielinski.macrotracker.sync.SupabaseException
import at.casperzielinski.macrotracker.sync.SyncStore
import at.casperzielinski.macrotracker.sync.User
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SyncUiState(
    val day: LocalDate,
    val user: User? = null,
    val isOpen: Boolean = false,
    /** Gesetzt, sobald ein Code unterwegs ist. */
    val codeSentTo: String? = null,
    /** Neue und geänderte Online-Items aller Tage. */
    val newCount: Int = 0,
    /** Wie viele davon es hier schon gibt. */
    val changedCount: Int = 0,
    /** Neue und geänderte Online-Items von [day]. Null: noch nicht geladen. */
    val incoming: List<SharedLog>? = null,
    /** Gibt es hier schon, wurde aber auf einem anderen Gerät geändert. */
    val changed: Set<String> = emptySet(),
    /** Auch hier geändert: Die Online-Änderung würde das überschreiben. */
    val conflicts: Set<String> = emptySet(),
    val otherDays: Map<LocalDate, Int> = emptyMap(),
    /** Was an [day] noch nicht online ist. Ohne Items, bei denen erst eine Online-Änderung zu prüfen ist. */
    val pending: List<PendingChange> = emptyList(),
    /** Abgewählt. Alles andere ist ausgewählt. */
    val skipped: Set<String> = emptySet(),
    /** Gerade geholt, lässt sich noch rückgängig machen. */
    val addedCount: Int = 0,
    val updatedCount: Int = 0,
    val isBusy: Boolean = false,
    val error: SyncError? = null,
)

enum class SyncError { Offline, InvalidEmail, EmailNotAllowed, TooManyEmails, WrongCode, SignedOut, Other }

/** Die Wolke auf Home: gleicht den gewählten Tag mit den Online-Daten ab, immer nur auf Knopfdruck. */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncViewModel(
    private val account: Account,
    private val remote: RemoteLogs,
    private val store: SyncStore,
) : ViewModel() {

    private data class Local(
        val isOpen: Boolean = false,
        val codeSentTo: String? = null,
        /** Neu oder geändert. */
        val newItems: List<OnlineItem>? = null,
        val changed: Set<String> = emptySet(),
        val contents: Map<String, SharedLog> = emptyMap(),
        val skipped: Set<String> = emptySet(),
        val added: AddedItems? = null,
        /** Die Online-Items zu [added]. */
        val taken: List<OnlineItem> = emptyList(),
        /** So viele Vorgänge laufen gerade. */
        val running: Int = 0,
        val error: SyncError? = null,
    ) {
        val versions: Map<String, String> get() = newItems.orEmpty().associate { it.id to it.version }
    }

    private val day = MutableStateFlow(LocalDate.now())
    private val local = MutableStateFlow(Local())

    private val pending = combine(account.user, day, ::Pair).flatMapLatest { (user, day) ->
        if (user == null) flowOf(emptyList<PendingChange>()) else store.observePending(user.id, day)
    }

    val state: StateFlow<SyncUiState> = combine(account.user, day, local, pending) { user, day, local, pending ->
        toUiState(user, day, local, pending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncUiState(day.value))

    init {
        viewModelScope.launch {
            var last: User? = null
            account.user.collect { user ->
                // Ein anderer Account darf nichts vom vorigen sehen.
                if (user != last) local.update { Local(isOpen = it.isOpen, running = it.running, error = it.error) }
                last = user
                // Gerade angemeldet. Beim Öffnen der App prüft schon checkQuietly.
                if (user != null && local.value.isOpen) refresh(user, quiet = false)
            }
        }
    }

    fun selectDay(date: LocalDate) {
        if (day.value == date) return
        day.value = date
        local.update { it.copy(skipped = emptySet(), added = null) }
        if (local.value.isOpen) viewModelScope.launch { busy { loadContents() } }
    }

    /** Fragt im Hintergrund, ob es Neues gibt. Holt nichts und meldet keine Fehler. */
    fun checkQuietly() {
        val user = account.user.value ?: return
        viewModelScope.launch { refresh(user, quiet = true) }
    }

    fun open() {
        local.update { it.copy(isOpen = true, error = null, skipped = emptySet(), added = null) }
        checkAgain()
    }

    fun close() = local.update { it.copy(isOpen = false, error = null, codeSentTo = null, added = null) }

    fun checkAgain() {
        val user = account.user.value ?: return
        viewModelScope.launch { refresh(user, quiet = false) }
    }

    fun toggle(id: String) = local.update {
        it.copy(skipped = if (id in it.skipped) it.skipped - id else it.skipped + id)
    }

    fun sendCode(email: String) = runBusy {
        val address = email.trim()
        account.sendCode(address)
        local.update { it.copy(codeSentTo = address) }
    }

    fun signIn(code: String) {
        val email = local.value.codeSentTo ?: return
        runBusy { account.signIn(email, code.filterNot { it.isWhitespace() }) }
    }

    fun useOtherEmail() = local.update { it.copy(codeSentTo = null, error = null) }

    fun signOut() {
        viewModelScope.launch { account.signOut() }
    }

    /** Hängt die ausgewählten neuen Items an den Tag an und ersetzt die geänderten. */
    fun addSelected() {
        val user = account.user.value ?: return
        val items = state.value.run { incoming.orEmpty().filter { it.id !in skipped } }
        if (items.isEmpty()) return
        runBusy {
            val added = store.addToLog(user.id, items, local.value.versions)
            local.update { old ->
                val (taken, left) = old.newItems.orEmpty().partition { it.id in added.allUuids }
                old.copy(added = added, taken = taken, newItems = left)
            }
        }
    }

    fun undoAdd() {
        val user = account.user.value ?: return
        val added = local.value.added ?: return
        runBusy {
            store.undo(user.id, added)
            local.update { it.copy(added = null, taken = emptyList(), newItems = it.newItems.orEmpty() + it.taken) }
        }
    }

    fun hideUnselected() {
        val user = account.user.value ?: return
        val ids = state.value.run { incoming.orEmpty().map { it.id }.filter { it in skipped } }
        runBusy {
            store.hide(user.id, ids, local.value.versions)
            local.update { it.copy(newItems = it.newItems?.filterNot { item -> item.id in ids }, skipped = it.skipped - ids.toSet()) }
        }
    }

    /** Bringt die ausgewählten Änderungen online. Schlägt etwas fehl, bleiben sie offen. */
    fun upload() {
        val user = account.user.value ?: return
        val (deleted, saved) = state.value.run { pending.filter { it.item.id !in skipped } }
            .partition { it.kind == PendingChange.Kind.Deleted }
        runBusy {
            if (saved.isNotEmpty()) {
                val items = saved.map { it.item }
                remote.put(items)
                store.markUploaded(user.id, items)
            }
            if (deleted.isNotEmpty()) {
                val ids = deleted.map { it.item.id }
                remote.delete(ids)
                store.markDeleted(user.id, ids)
            }
        }
    }

    private suspend fun refresh(user: User, quiet: Boolean) {
        val load = suspend {
            val online = remote.list()
            val stale = store.findStale(user.id, online)
            val loaded = if (stale.isEmpty()) emptyList() else remote.get(stale.map { it.id })
            val changed = store.findChanged(user.id, stale, loaded)
            val new = store.findNew(user.id, online) + changed
            if (account.user.value == user) {
                local.update { old ->
                    // Inhalte bleiben nur, solange online noch derselbe Stand liegt.
                    val current = (old.newItems.orEmpty() + old.taken).filter { it in online }.map { it.id }.toSet()
                    old.copy(
                        newItems = new,
                        changed = changed.map { it.id }.toSet(),
                        contents = old.contents.filterKeys { it in current } + loaded.associateBy { it.id },
                    )
                }
            }
            if (local.value.isOpen) loadContents()
        }
        if (quiet) {
            try {
                load()
            } catch (_: IOException) {
            }
        } else {
            busy(load)
        }
    }

    /** Die Inhalte kommen erst zum Aussuchen und nur für den gewählten Tag. */
    private suspend fun loadContents() {
        val missing = local.value.run {
            newItems.orEmpty().filter { it.date == day.value.toString() && it.id !in contents }.map { it.id }
        }
        if (missing.isEmpty()) return
        val loaded = remote.get(missing).associateBy { it.id }
        local.update { it.copy(contents = it.contents + loaded) }
    }

    private fun runBusy(block: suspend () -> Unit) {
        if (local.value.running > 0) return
        viewModelScope.launch { busy(block) }
    }

    private suspend fun busy(block: suspend () -> Unit) {
        local.update { it.copy(running = it.running + 1, error = null) }
        val error = try {
            block()
            null
        } catch (e: SupabaseException) {
            e.toError()
        } catch (_: IOException) {
            SyncError.Offline
        }
        local.update { it.copy(running = it.running - 1, error = error ?: it.error) }
    }

    private fun toUiState(user: User?, day: LocalDate, local: Local, pending: List<PendingChange>): SyncUiState {
        val byDay = local.newItems.orEmpty().groupBy { it.date }
        val today = byDay[day.toString()].orEmpty()
        val changed = local.newItems.orEmpty().map { it.id }.filter { it in local.changed }.toSet()
        val (conflicts, uploadable) = pending.partition { it.item.id in changed }
        return SyncUiState(
            day = day,
            user = user,
            isOpen = local.isOpen,
            codeSentTo = local.codeSentTo,
            newCount = local.newItems.orEmpty().size,
            changedCount = changed.size,
            changed = changed,
            conflicts = conflicts.map { it.item.id }.toSet(),
            incoming = if (local.newItems == null || today.any { it.id !in local.contents }) {
                null
            } else {
                today.mapNotNull { local.contents[it.id] }.filter { it.isUsable }.sortedBy { it.loggedAtMillis }
            },
            otherDays = (byDay - day.toString()).map { (date, items) -> LocalDate.parse(date) to items.size }.sortedBy { it.first }.toMap(),
            pending = uploadable,
            skipped = local.skipped,
            addedCount = local.added?.uuids?.size ?: 0,
            updatedCount = local.added?.replaced?.size ?: 0,
            isBusy = local.running > 0,
            error = local.error,
        )
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { SyncViewModel(container.account, container.remoteLogs, container.syncStore) }
        }
    }
}

private fun SupabaseException.toError(): SyncError = when (code) {
    "otp_expired" -> SyncError.WrongCode
    "over_email_send_rate_limit", "over_request_rate_limit" -> SyncError.TooManyEmails
    "email_address_invalid", "validation_failed" -> SyncError.InvalidEmail
    "email_address_not_authorized" -> SyncError.EmailNotAllowed
    Supabase.SIGNED_OUT -> SyncError.SignedOut
    else -> SyncError.Other
}
