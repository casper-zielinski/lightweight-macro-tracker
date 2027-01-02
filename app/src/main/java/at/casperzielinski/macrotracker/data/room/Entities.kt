package at.casperzielinski.macrotracker.data.room

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import at.casperzielinski.macrotracker.domain.LogSource
import java.util.UUID
import kotlinx.serialization.Serializable

fun newUuid(): String = UUID.randomUUID().toString()

/** [uuid] ist auf allen Geräten gleich. Sie fehlt in Backups bis Version 2 und wird dann neu vergeben. */
@Serializable
@Entity(tableName = "foods", indices = [Index("uuid", unique = true)])
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val referenceGrams: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val isHidden: Boolean,
    @ColumnInfo(defaultValue = "") val uuid: String = newUuid(),
)

@Serializable
@Entity(tableName = "sections", indices = [Index("epochDay")])
data class SectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val epochDay: Long,
    val name: String,
    val position: Int,
)

/** Die Standardwerte sind für ältere Backups: [sectionId] und [position] fehlen in Version 1, [source] und [uuid] bis Version 2. */
@Serializable
@Entity(
    tableName = "logs",
    foreignKeys = [ForeignKey(SectionEntity::class, ["id"], ["sectionId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("epochDay"), Index("loggedAtMillis"), Index("sectionId"), Index("uuid", unique = true)],
)
data class LogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val epochDay: Long,
    val loggedAtMillis: Long,
    val sectionId: Long? = null,
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    @ColumnInfo(defaultValue = "PHONE") val source: LogSource = LogSource.PHONE,
    @ColumnInfo(defaultValue = "") val uuid: String = newUuid(),
)

/** Ohne [logId] ist das Meal eine Vorlage, sonst die Kopie in diesem Log. */
@Serializable
@Entity(
    tableName = "meals",
    foreignKeys = [ForeignKey(LogEntity::class, ["id"], ["logId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("logId")],
)
data class MealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String?,
    val logId: Long?,
)

/** Gehört entweder zu einem Meal ([mealId]) oder ist direkt geloggt ([logId]). */
@Serializable
@Entity(
    tableName = "portions",
    foreignKeys = [
        ForeignKey(FoodEntity::class, ["id"], ["foodId"]),
        ForeignKey(MealEntity::class, ["id"], ["mealId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(LogEntity::class, ["id"], ["logId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("foodId"), Index("mealId"), Index("logId")],
)
data class PortionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val foodId: Long,
    val grams: Double,
    val position: Int,
    val mealId: Long?,
    val logId: Long?,
)

data class PortionWithFood(
    @Embedded val portion: PortionEntity,
    @Relation(parentColumn = "foodId", entityColumn = "id") val food: FoodEntity,
)

data class MealWithPortions(
    @Embedded val meal: MealEntity,
    @Relation(entity = PortionEntity::class, parentColumn = "id", entityColumn = "mealId")
    val portions: List<PortionWithFood>,
)

/** Genau eines von [meal] und [portion] ist gesetzt. */
data class LogWithItem(
    @Embedded val log: LogEntity,
    @Relation(entity = MealEntity::class, parentColumn = "id", entityColumn = "logId")
    val meal: MealWithPortions?,
    @Relation(entity = PortionEntity::class, parentColumn = "id", entityColumn = "logId")
    val portion: PortionWithFood?,
)

/**
 * Was dieses Gerät über ein Online-Item weiß. Bleibt auch, wenn der Eintrag hier gelöscht wird,
 * damit er nicht noch einmal angeboten wird.
 */
@Entity(tableName = "sync_items", primaryKeys = ["userId", "uuid"])
data class SyncItemEntity(
    val userId: String,
    val uuid: String,
    /** JSON des Stands beim letzten Holen oder Hochladen. Null: ausgeblendet, nie geholt. */
    val content: String?,
    /** Von hier hochgeladen. Nur solche Items lassen sich von hier online löschen. */
    val isOwn: Boolean,
    /** Online-Stand, mit dem [content] zuletzt verglichen wurde. Null nach dem Hochladen, dann vergleicht der nächste Check. */
    val version: String? = null,
)

data class LoggedDayRow(val epochDay: Long, val lastLoggedAtMillis: Long)

data class LastUsedGrams(val foodId: Long, val grams: Double, val loggedAtMillis: Long)
