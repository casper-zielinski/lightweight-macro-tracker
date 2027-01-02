package at.casperzielinski.macrotracker.sync

import androidx.room.withTransaction
import at.casperzielinski.macrotracker.data.room.FoodEntity
import at.casperzielinski.macrotracker.data.room.LogEntity
import at.casperzielinski.macrotracker.data.room.LogWithItem
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.data.room.MealEntity
import at.casperzielinski.macrotracker.data.room.PortionEntity
import at.casperzielinski.macrotracker.data.room.SectionEntity
import at.casperzielinski.macrotracker.data.room.SyncItemEntity
import at.casperzielinski.macrotracker.data.room.newUuid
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

/** Was ein Holen angelegt und ersetzt hat, für das Undo. */
data class AddedItems(
    val logIds: List<Long>,
    val uuids: List<String>,
    val sectionIds: List<Long>,
    val foodIds: List<Long>,
    val replaced: List<ReplacedItem>,
) {
    val allUuids: Set<String> get() = (uuids + replaced.map { it.log.log.uuid }).toSet()
}

data class ReplacedItem(val log: LogWithItem, val sync: SyncItemEntity?)

/** Die lokale Seite des Syncs. Regeln: `docs/PLAN.md`, Abschnitt 10. */
class SyncStore(private val database: MacroDatabase) {
    private val dao = database.syncDao()
    private val logDao = database.logDao()

    /** Die Online-Items, die dieses Gerät noch nicht kennt. */
    suspend fun findNew(userId: String, online: List<OnlineItem>): List<OnlineItem> {
        val known = (dao.knownUuids(userId) + dao.logUuids()).toSet()
        return online.filter { it.id !in known }
    }

    /**
     * Items, die es hier gibt und die online einen anderen Stand haben als zuletzt. Nur ihre Inhalte braucht [findChanged].
     * Hier gelöschte Items bleiben weg, auch wenn sie sich ändern.
     */
    suspend fun findStale(userId: String, online: List<OnlineItem>): List<OnlineItem> {
        val versions = dao.all(userId).associate { it.uuid to it.version }
        val local = dao.logUuids().toSet()
        return online.filter { it.id in local && versions[it.id] != it.version }
    }

    /** Was davon auf einem anderen Gerät wirklich geändert wurde. Beim Rest merkt sich das Gerät den neuen Stand. */
    suspend fun findChanged(userId: String, stale: List<OnlineItem>, contents: List<SharedLog>): List<OnlineItem> =
        database.withTransaction {
            val byId = contents.associateBy { it.id }
            stale.filter { item ->
                val content = byId[item.id] ?: return@filter false
                val sync = syncItem(userId, item.id)
                val isChanged = sync.content?.decode() != content
                if (!isChanged) dao.save(listOf(sync.copy(version = item.version)))
                isChanged
            }
        }

    /**
     * Hängt neue Items an ihren Tag an und ersetzt die, die es hier schon gibt. Alles andere bleibt, wie es ist.
     * [versions]: der Online-Stand je Item.
     */
    suspend fun addToLog(
        userId: String,
        items: List<SharedLog>,
        versions: Map<String, String> = emptyMap(),
    ): AddedItems = database.withTransaction {
        val logIds = mutableListOf<Long>()
        val uuids = mutableListOf<String>()
        val sectionIds = mutableListOf<Long>()
        val foodIds = mutableListOf<Long>()
        val replaced = mutableListOf<ReplacedItem>()
        val foods = dao.foods().toMutableList()

        suspend fun create(food: FoodEntity): Long {
            val id = database.foodDao().insert(food)
            foods += food.copy(id = id)
            foodIds += id
            return id
        }

        suspend fun localFood(food: SharedFood): Long {
            val match = foods.find { it.uuid == food.id } ?: foods.find { !it.isHidden && it.isSameAs(food) }
            return match?.id ?: create(food.toEntity())
        }

        // Eine Änderung soll hier genauso aussehen. Hat das Food hier andere Werte, bekommt der Eintrag eine eigene,
        // unsichtbare Kopie.
        suspend fun exactFood(food: SharedFood): Long {
            val byId = foods.find { it.uuid == food.id }
            if (byId == null || byId.isSameAs(food)) return localFood(food)
            return foods.find { it.isSameAs(food) }?.id ?: create(food.toEntity().copy(uuid = newUuid(), isHidden = true))
        }

        suspend fun localSection(epochDay: Long, name: String?): Long? {
            if (name == null) return null
            dao.sections(epochDay).find { it.name.equals(name, ignoreCase = true) }?.let { return it.id }
            val position = database.sectionDao().nextPosition(epochDay)
            return database.sectionDao().insert(SectionEntity(NEW_ID, epochDay, name, position)).also { sectionIds += it }
        }

        for (item in items.filter { it.isUsable }.sortedBy { it.loggedAtMillis }) {
            val old = dao.getLog(item.id)
            val epochDay = item.day.toEpochDay()
            val section = localSection(epochDay, item.section)
            val isSamePlace = old != null && old.log.epochDay == epochDay && old.log.sectionId == section
            val position = if (isSamePlace) old.log.position else logDao.nextPosition(epochDay, section)
            val foodIdOf = item.portions.associate { it.food to if (old == null) localFood(it.food) else exactFood(it.food) }
            if (old != null) {
                replaced += ReplacedItem(old, dao.get(userId, item.id))
                logDao.delete(old.log.id)
            }
            val logId = logDao.insert(LogEntity(old?.log?.id ?: NEW_ID, epochDay, item.loggedAtMillis, section, position, item.source, item.id))
            // Wie in der App: Eine einzelne Portion ohne Namen ist kein Meal.
            val mealId = if (item.name == null && item.portions.size == 1) null else database.mealDao().insert(MealEntity(NEW_ID, item.name, logId))
            database.mealDao().insertPortions(
                item.portions.mapIndexed { index, portion ->
                    PortionEntity(NEW_ID, foodIdOf.getValue(portion.food), portion.grams, index, mealId, logId.takeIf { mealId == null })
                },
            )
            if (old == null) {
                logIds += logId
                uuids += item.id
            }
        }
        // Gemerkt wird der lokale Stand. Er kann abweichen, wenn ein vorhandenes Food andere Werte hat.
        dao.save(uuids.map { SyncItemEntity(userId, it, localCopy(it)?.encode(), isOwn = false, versions[it]) })
        dao.save(
            replaced.map { (log, sync) ->
                val uuid = log.log.uuid
                val isOwn = sync?.isOwn ?: (log.log.source == LogSource.PHONE)
                SyncItemEntity(userId, uuid, localCopy(uuid)?.encode(), isOwn, versions[uuid])
            },
        )
        AddedItems(logIds, uuids, sectionIds, foodIds, replaced)
    }

    /** Danach gelten die Items wieder als neu oder geändert. */
    suspend fun undo(userId: String, added: AddedItems) = database.withTransaction {
        added.logIds.forEach { logDao.delete(it) }
        added.allUuids.forEach { dao.delete(userId, it) }
        added.replaced.forEach { (log, sync) ->
            logDao.delete(log.log.id)
            restore(log)
            if (sync != null) dao.save(listOf(sync))
        }
        added.sectionIds.forEach { dao.deleteSectionIfEmpty(it) }
        added.foodIds.forEach { dao.deleteFoodIfUnused(it) }
    }

    /**
     * Neue Items werden hier nicht mehr angeboten. Bei geänderten bleibt die eigene Version, bis sie sich online wieder ändern.
     */
    suspend fun hide(userId: String, uuids: List<String>, versions: Map<String, String> = emptyMap()) =
        database.withTransaction { dao.save(uuids.map { syncItem(userId, it).copy(version = versions[it]) }) }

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

    /** Was dieses Gerät über das Item weiß. Nach einem Import fehlt die Zeile, dann gilt der lokale Stand. */
    private suspend fun syncItem(userId: String, uuid: String): SyncItemEntity = dao.get(userId, uuid)
        ?: localCopy(uuid).let { SyncItemEntity(userId, uuid, it?.encode(), isOwn = it?.source == LogSource.PHONE) }

    private suspend fun restore(log: LogWithItem) {
        val section = log.log.sectionId?.takeIf { database.sectionDao().get(it) != null }
        logDao.insert(log.log.copy(sectionId = section))
        log.meal?.let { database.mealDao().insert(it.meal) }
        database.mealDao().insertPortions((log.meal?.portions ?: listOfNotNull(log.portion)).map { it.portion })
    }

    private suspend fun localCopy(uuid: String): SharedLog? = dao.getLog(uuid)?.let { log ->
        log.toShared(log.log.sectionId?.let { database.sectionDao().get(it)?.name })
    }

    private fun SharedLog.encode() = Json.encodeToString(this)
    private fun String.decode() = Json.decodeFromString<SharedLog>(this)
}
