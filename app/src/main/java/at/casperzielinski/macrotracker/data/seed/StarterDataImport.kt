package at.casperzielinski.macrotracker.data.seed

import android.content.Context
import at.casperzielinski.macrotracker.appContainer

/** Führt [addStarterData] nur einmal pro Installation aus, damit Löschen und Umbenennen bleiben. */
suspend fun importStarterDataOnce(context: Context) {
    val prefs = context.getSharedPreferences("starter_data", Context.MODE_PRIVATE)
    if (prefs.getBoolean(IMPORTED_V1, false)) return
    addStarterData(context.appContainer.foods, context.appContainer.meals)
    prefs.edit().putBoolean(IMPORTED_V1, true).apply()
}

private const val IMPORTED_V1 = "imported_v1"
