package at.casperzielinski.macrotracker.data.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FoodEntity::class, LogEntity::class, MealEntity::class, PortionEntity::class],
    version = 1,
)
abstract class MacroDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun mealDao(): MealDao
    abstract fun logDao(): LogDao
    abstract fun backupDao(): BackupDao

    companion object {
        fun create(context: Context): MacroDatabase =
            Room.databaseBuilder(context, MacroDatabase::class.java, "macrotracker.db").build()
    }
}
