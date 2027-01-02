package at.casperzielinski.macrotracker.data.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FoodEntity::class, SectionEntity::class, LogEntity::class, MealEntity::class, PortionEntity::class,
        SyncItemEntity::class,
    ],
    version = 4,
)
abstract class MacroDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun mealDao(): MealDao
    abstract fun logDao(): LogDao
    abstract fun sectionDao(): SectionDao
    abstract fun backupDao(): BackupDao
    abstract fun syncDao(): SyncDao

    companion object {
        fun create(context: Context): MacroDatabase =
            Room.databaseBuilder(context, MacroDatabase::class.java, "macrotracker.db")
                .addMigrations(SectionsMigration, SyncMigration, VersionMigration)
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

/** Version 3: Sync. Alles Vorhandene stammt vom Handy und bekommt eine eigene UUID. */
private object SyncMigration : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `logs` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'PHONE'")
        for (table in listOf("foods", "logs")) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE `$table` SET `uuid` = $RANDOM_UUID")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_${table}_uuid` ON `$table` (`uuid`)")
        }
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sync_items` (`userId` TEXT NOT NULL, `uuid` TEXT NOT NULL, " +
                "`content` TEXT, `isOwn` INTEGER NOT NULL, PRIMARY KEY(`userId`, `uuid`))",
        )
    }

    /** Eine zufällige UUID (Version 4), für jede Zeile neu. */
    private const val RANDOM_UUID =
        "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-' || " +
            "substr('89AB', 1 + (random() & 3), 1) || substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6)))"
}

/** Version 4: Welchen Online-Stand eines Items dieses Gerät schon kennt. */
private object VersionMigration : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE `sync_items` ADD COLUMN `version` TEXT")
}
