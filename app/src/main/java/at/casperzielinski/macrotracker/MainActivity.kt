package at.casperzielinski.macrotracker

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import at.casperzielinski.macrotracker.data.seed.importStarterDataOnce
import at.casperzielinski.macrotracker.ui.navigation.AddFoodRoute
import at.casperzielinski.macrotracker.ui.navigation.HomeRoute
import at.casperzielinski.macrotracker.ui.navigation.MacroTrackerNavHost
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import at.casperzielinski.macrotracker.widget.MacroWidgetUpdater
import java.time.LocalDate
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var openAddFoodSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val initialRoutes = if (shouldOpenAddFood(intent)) {
            listOf(HomeRoute, AddFoodRoute(LocalDate.now().toEpochDay()))
        } else {
            listOf(HomeRoute)
        }

        lifecycleScope.launch { importStarterDataOnce(applicationContext) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                MacroWidgetUpdater.observeTodayAndUpdate(applicationContext)
            }
        }

        setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(
                    initialBackStack = initialRoutes,
                    openAddFoodSignal = openAddFoodSignal,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (shouldOpenAddFood(intent)) {
            openAddFoodSignal++
        }
    }

    private fun shouldOpenAddFood(intent: Intent?): Boolean =
        intent?.getBooleanExtra(EXTRA_OPEN_ADD_FOOD, false) == true ||
            intent?.action == ACTION_OPEN_ADD_FOOD

    companion object {
        const val ACTION_OPEN_ADD_FOOD = "at.casperzielinski.macrotracker.ACTION_OPEN_ADD_FOOD"
        const val EXTRA_OPEN_ADD_FOOD = "open_add_food"
    }
}
