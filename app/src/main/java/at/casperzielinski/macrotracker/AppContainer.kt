package at.casperzielinski.macrotracker

import android.content.Context
import at.casperzielinski.macrotracker.backup.BackupRepository
import at.casperzielinski.macrotracker.backup.RoomBackupRepository
import at.casperzielinski.macrotracker.data.PrefsStreakResetStore
import at.casperzielinski.macrotracker.data.RoomFoodRepository
import at.casperzielinski.macrotracker.data.RoomLogRepository
import at.casperzielinski.macrotracker.data.RoomMealRepository
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.domain.FoodRepository
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.StreakResetStore
import at.casperzielinski.macrotracker.sync.Account
import at.casperzielinski.macrotracker.sync.RemoteLogs
import at.casperzielinski.macrotracker.sync.Supabase
import at.casperzielinski.macrotracker.sync.SyncStore

/** Manuelle DI. Zugriff über [Context.appContainer]. */
interface AppContainer {
    val foods: FoodRepository
    val meals: MealRepository
    val logs: LogRepository
    val backup: BackupRepository
    val streakReset: StreakResetStore
    val account: Account
    val remoteLogs: RemoteLogs
    val syncStore: SyncStore
}

class RoomAppContainer(context: Context) : AppContainer {
    private val database = MacroDatabase.create(context)
    override val foods = RoomFoodRepository(database)
    override val meals = RoomMealRepository(database)
    override val logs = RoomLogRepository(database)
    override val backup = RoomBackupRepository(database)
    override val streakReset = PrefsStreakResetStore(context)
    private val supabase = Supabase(context.getSharedPreferences("account", Context.MODE_PRIVATE))
    override val account: Account = supabase
    override val remoteLogs: RemoteLogs = supabase
    override val syncStore = SyncStore(database)
}

val Context.appContainer: AppContainer
    get() = (applicationContext as MacroTrackerApp).container
