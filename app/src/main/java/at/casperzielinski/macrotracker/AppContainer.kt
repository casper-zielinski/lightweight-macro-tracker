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

/** Manuelle DI. Zugriff über [Context.appContainer]. */
interface AppContainer {
    val foods: FoodRepository
    val meals: MealRepository
    val logs: LogRepository
    val backup: BackupRepository
    val streakReset: StreakResetStore
}

class RoomAppContainer(context: Context) : AppContainer {
    private val database = MacroDatabase.create(context)
    override val foods = RoomFoodRepository(database)
    override val meals = RoomMealRepository(database)
    override val logs = RoomLogRepository(database)
    override val backup = RoomBackupRepository(database)
    override val streakReset = PrefsStreakResetStore(context)
}

val Context.appContainer: AppContainer
    get() = (applicationContext as MacroTrackerApp).container
