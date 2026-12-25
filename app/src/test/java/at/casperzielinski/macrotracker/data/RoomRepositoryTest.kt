package at.casperzielinski.macrotracker.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import org.junit.After
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomRepositoryTest : RepositoryContractTest() {
    private val database = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MacroDatabase::class.java)
        .build()
    override val foods = RoomFoodRepository(database)
    override val meals = RoomMealRepository(database)
    override val logs = RoomLogRepository(database, TickingClock())

    @After
    fun closeDatabase() = database.close()
}
