package app.taskmonitor.feature.processes.list

/** Keeps the rows in their places while a finger is on them. New numbers appear, new rows wait at the end of their part. */
internal class HeldOrder {

    private var view: ListOptions? = null
    private var places: Map<Any, Int> = emptyMap()

    /** Another sorting or search is a wish of the user, so it takes effect at once. */
    fun arrange(rows: List<ProcessRow>, view: ListOptions, isHeld: Boolean): List<ProcessRow> {
        if (isHeld && view == this.view) return rows.inOldPlaces()
        this.view = view
        places = rows.withIndex().associate { (index, row) -> row.key to index }
        return rows
    }

    /** Nothing leaves its title or the app it belongs to, or it would look like a part of something else. */
    private fun List<ProcessRow>.inOldPlaces(): List<ProcessRow> = splitBefore { it is ProcessRow.Title }.flatMap { part ->
        val title = part.first().takeIf { it is ProcessRow.Title }
        val families = (if (title == null) part else part.drop(1)).splitBefore { it !is ProcessRow.Single || !it.isInside }
        listOfNotNull(title) + families.sortedBy { it.first().place }.flatMap { family ->
            family.take(1) + family.drop(1).sortedBy { it.place }
        }
    }

    private val ProcessRow.place: Int get() = places[key] ?: Int.MAX_VALUE
}

/** Cuts the list in front of every row that [begins] something. */
private fun List<ProcessRow>.splitBefore(begins: (ProcessRow) -> Boolean): List<List<ProcessRow>> {
    val parts = mutableListOf<MutableList<ProcessRow>>()
    for (row in this) if (parts.isEmpty() || begins(row)) parts += mutableListOf(row) else parts.last() += row
    return parts
}
