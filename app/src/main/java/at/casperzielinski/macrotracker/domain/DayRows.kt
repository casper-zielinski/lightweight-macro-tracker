package at.casperzielinski.macrotracker.domain

/** Eine Zeile der Tagesliste. Einträge gehören zur letzten Section darüber. */
sealed interface DayRow {
    val key: String

    data class Entry(val log: LogItem) : DayRow {
        override val key get() = "log:${log.id}"
    }

    data class Header(val section: Section) : DayRow {
        override val key get() = "section:${section.id}"
    }
}

/** Einträge einer Section in ihrer Reihenfolge. [sectionId] null steht für die ohne Section. */
data class DayGroup(val sectionId: Long?, val logIds: List<Long>)

/** Zuerst die Einträge ohne Section, dann jede Section mit ihren Einträgen. */
fun dayRows(entries: List<LogItem>, sections: List<Section>): List<DayRow> {
    val sectionIds = sections.map { it.id }.toSet()
    val bySection = entries.groupBy { entry -> entry.sectionId?.takeIf { it in sectionIds } }
    return buildList {
        bySection[null].orEmpty().forEach { add(DayRow.Entry(it)) }
        sections.forEach { section ->
            add(DayRow.Header(section))
            bySection[section.id].orEmpty().forEach { add(DayRow.Entry(it)) }
        }
    }
}

/** Die Zeilen, die sich gemeinsam bewegen: ein Eintrag allein, eine Section mit ihren Einträgen. */
fun List<DayRow>.blockOf(key: String): IntRange? {
    val start = indexOfFirst { it.key == key }
    return when {
        start < 0 -> null
        this[start] is DayRow.Entry -> start..start
        else -> start..sectionEnd(start)
    }
}

/** Die Zeilen, mit denen der Block von [key] beim nächsten Schritt den Platz tauscht. */
fun List<DayRow>.neighbourOf(key: String, down: Boolean): IntRange? {
    val block = blockOf(key) ?: return null
    val next = if (down) block.last + 1 else block.first - 1
    if (next !in indices) return null
    if (this[block.first] is DayRow.Entry) return next..next
    if (down) return next..sectionEnd(next)
    val header = (next downTo 0).firstOrNull { this[it] is DayRow.Header } ?: return null
    return header..next
}

/** Verschiebt einen Eintrag um eine Zeile oder eine Section um eine ganze Section. */
fun List<DayRow>.move(key: String, down: Boolean): List<DayRow> {
    val block = blockOf(key) ?: return this
    val neighbour = neighbourOf(key, down) ?: return this
    val (first, second) = if (down) block to neighbour else neighbour to block
    return subList(0, first.first) + slice(second) + slice(first) + subList(second.last + 1, size)
}

fun List<DayRow>.toGroups(): List<DayGroup> {
    val groups = mutableListOf(DayGroup(null, emptyList()))
    forEach { row ->
        when (row) {
            is DayRow.Header -> groups += DayGroup(row.section.id, emptyList())
            is DayRow.Entry -> groups += groups.removeAt(groups.lastIndex).let { it.copy(logIds = it.logIds + row.log.id) }
        }
    }
    return groups
}

private fun List<DayRow>.sectionEnd(header: Int): Int {
    val next = (header + 1..lastIndex).firstOrNull { this[it] is DayRow.Header }
    return (next ?: size) - 1
}
