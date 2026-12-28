package at.casperzielinski.macrotracker.data.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FoodEntity::class, SectionEntity::class, LogEntity::class, MealEntity::class, PortionEntity::class],
    version = 2,
)
abstract class MacroDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun mealDao(): MealDao
    abstract fun logDao(): LogDao
    abstract fun sectionDao(): SectionDao
    abstract fun backupDao(): BackupDao

    companion object {
        fun create(context: Context): MacroDatabase =
            Room.databaseBuilder(context, MacroDatabase::class.java, "macrotracker.db")
                .addMigrations(SectionsMigration)
                .build()
    }
}

/** Version 2: Sections. Vorhandene Logs bleiben ohne Section und behalten ihre Reihenfolge. */
private object SectionsMigration : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`epochDay` INTEGER NOT NULL, `name` TEXT NOT NULL, `position` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sections_epochDay` ON `sections` (`epochDay`)")
        db.execSQL(
            "ALTER TABLE `logs` ADD COLUMN `sectionId` INTEGER " +
                "REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL",
        )
        db.execSQL("ALTER TABLE `logs` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_logs_sectionId` ON `logs` (`sectionId`)")
    }
}
