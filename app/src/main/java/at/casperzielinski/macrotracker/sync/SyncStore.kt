package at.casperzielinski.macrotracker.sync

import androidx.room.withTransaction
import at.casperzielinski.macrotracker.data.room.LogEntity
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.data.room.MealEntity
import at.casperzielinski.macrotracker.data.room.PortionEntity
import at.casperzielinski.macrotracker.data.room.SectionEntity
import at.casperzielinski.macrotracker.data.room.SyncItemEntity
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.domain.NEW_ID
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.serialization.json.Json

/** Eine lokale Änderung, die noch nicht online ist. */
data class PendingChange(val item: SharedLog, val kind: Kind) {
    enum class Kind { New, Changed, Deleted }
}

/** Was ein Holen angelegt hat, für das Undo. */
data class AddedItems(val logIds: List<Long>, val uuids: List<String>, val sectionIds: List<Long>, val foodIds: List<Long>)

/** Die lokale Seite des Syncs. Regeln: `docs/PLAN.md`, Abschnitt 10. */
class SyncStore(private val database: MacroDatabase) {
    private val dao = database.syncDao()
    private val logDao = database.logDao()

    /** Die Online-Items, die dieses Gerät noch nicht kennt. */
    suspend fun findNew(userId: String, online: List<OnlineItem>): List<OnlineItem> {
        val known = (dao.knownUuids(userId) + dao.logUuids()).toSet()
        return online.filter { it.id !in known }
    }

    /** Hängt Kopien an ihren Tag an. Vorhandene Einträge und Foods bleiben, wie sie sind. */
    suspend fun addToLog(userId: String, items: List<SharedLog>): AddedItems = database.withTransaction {
        val logIds = mutableListOf<Long>()
        val uuids = mutableListOf<String>()
        val sectionIds = mutableListOf<Long>()
        val foodIds = mutableListOf<Long>()
        val foods = dao.foods().toMutableList()

        suspend fun localFood(food: SharedFood): Long {
            val match = foods.find { it.uuid == food.id } ?: foods.find { !it.isHidden && it.isSameAs(food) }
            if (match != null) return match.id
            val id = database.foodDao().insert(food.toEntity())
            foods += food.toEntity().copy(id = id)
            foodIds += id
            return id
        }

        suspend fun localSection(epochDay: Long, name: String?): Long? {
            if (name == null) return null
            dao.sections(epochDay).find { it.name.equals(name, ignoreCase = true) }?.let { return it.id }
            val position = database.sectionDao().nextPosition(epochDay)
            return database.sectionDao().insert(SectionEntity(NEW_ID, epochDay, name, position)).also { sectionIds += it }
        }

        val existing = dao.logUuids().toSet()
        for (item in items.filter { it.isUsable && it.id !in existing }.sortedBy { it.loggedAtMillis }) {
            val epochDay = item.day.toEpochDay()
            val section = localSection(epochDay, item.section)
            val position = logDao.nextPosition(epochDay, section)
            val logId = logDao.insert(LogEntity(NEW_ID, epochDay, item.loggedAtMillis, section, position, item.source, item.id))
            // Wie in der App: Eine einzelne Portion ohne Namen ist kein Meal.
            val mealId = if (item.name == null && item.portions.size == 1) null else database.mealDao().insert(MealEntity(NEW_ID, item.name, logId))
            database.mealDao().insertPortions(
                item.portions.mapIndexed { index, portion ->
                    PortionEntity(NEW_ID, localFood(portion.food), portion.grams, index, mealId, logId.takeIf { mealId == null })
                },
            )
            logIds += logId
            uuids += item.id
        }
        // Gemerkt wird der lokale Stand. Er kann abweichen, wenn ein vorhandenes Food andere Werte hat.
        dao.save(uuids.map { SyncItemEntity(userId, it, localCopy(it)?.encode(), isOwn = false) })
        AddedItems(logIds, uuids, sectionIds, foodIds)
    }

    /** Danach gelten die Items wieder als neu. */
    suspend fun undo(userId: String, added: AddedItems) = database.withTransaction {
        added.logIds.forEach { logDao.delete(it) }
        added.uuids.forEach { dao.delete(userId, it) }
        added.sectionIds.forEach { dao.deleteSectionIfEmpty(it) }
        added.foodIds.forEach { dao.deleteFoodIfUnused(it) }
    }

    /** Diese Items werden hier nicht mehr angeboten. Online bleiben sie. */
    suspend fun hide(userId: String, uuids: List<String>) =
        dao.save(uuids.map { SyncItemEntity(userId, it, content = null, isOwn = false) })

    /** Was an diesem Tag seit dem letzten Holen oder Hochladen passiert ist. */
    fun observePending(userId: String, date: LocalDate): Flow<List<PendingChange>> = combine(
        logDao.observeDay(date.toEpochDay()),
        database.sectionDao().observeDay(date.toEpochDay()),
        dao.observe(userId),
    ) { logs, sections, syncItems ->
        val sectionNames = sections.associate { it.id to it.name }
        val known = syncItems.associateBy { it.uuid }
        val changes = logs.mapNotNull { log ->
            val item = log.toShared(sectionNames[log.log.sectionId])
            val sync = known[item.id]
            when {
                // Web-Items aus einem Backup hat die Web App schon.
                sync == null -> PendingChange(item, PendingChange.Kind.New).takeIf { item.source == LogSource.PHONE }
                sync.content?.decode() != item -> PendingChange(item, PendingChange.Kind.Changed)
                else -> null
            }
        }
        val deleted = syncItems.filter { it.isOwn }.mapNotNull { it.content?.decode() }
            .filter { it.date == date.toString() && dao.getLog(it.id) == null }
        changes + deleted.map { PendingChange(it, PendingChange.Kind.Deleted) }
    }.distinctUntilChanged()

    /** Nach dem Hochladen: Genau dieser Stand ist jetzt online. */
    suspend fun markUploaded(userId: String, items: List<SharedLog>) = database.withTransaction {
        dao.save(items.map { SyncItemEntity(userId, it.id, it.encode(), isOwn = dao.get(userId, it.id)?.isOwn ?: true) })
    }

    suspend fun markDeleted(userId: String, uuids: List<String>) = database.withTransaction {
        uuids.forEach { dao.delete(userId, it) }
    }

    private suspend fun localCopy(uuid: String): SharedLog? = dao.getLog(uuid)?.let { log ->
        log.toShared(log.log.sectionId?.let { database.sectionDao().get(it)?.name })
    }

    private fun SharedLog.encode() = Json.encodeToString(this)
    private fun String.decode() = Json.decodeFromString<SharedLog>(this)
}
