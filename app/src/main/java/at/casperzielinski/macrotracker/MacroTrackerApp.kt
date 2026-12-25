package at.casperzielinski.macrotracker

import android.app.Application

class MacroTrackerApp : Application() {
    val container: AppContainer by lazy { RoomAppContainer(this) }
}
