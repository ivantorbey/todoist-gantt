package com.example.ganttdivan.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor
import kotlin.math.roundToInt

enum class RowKind { PROJECT, SECTION, TASK }

data class GanttRow(
    val kind: RowKind,
    val id: String,
    val label: String,
    val depth: Int,
    val range: DateRange?,
    val projectId: String,
    val color: String,
    val expandable: Boolean,
    val expanded: Boolean,
    val editable: Boolean,
)

object GanttLayout {
    /** Aplatit l'arbre en lignes visibles en tenant compte des nœuds repliés (ids "p:…"/"s:…"). */
    fun rows(tree: GanttTree, collapsed: Set<String>): List<GanttRow> {
        val out = mutableListOf<GanttRow>()
        for (p in tree.projects) {
            val pKey = projectKey(p.project.id)
            val pOpen = pKey !in collapsed
            val hasChildren = p.sections.any { it.tasks.isNotEmpty() } || p.looseTasks.isNotEmpty()
            out += GanttRow(
                RowKind.PROJECT, p.project.id, p.project.name, 0, p.range, p.project.id,
                p.project.color, hasChildren, pOpen && hasChildren, false,
            )
            if (!pOpen) continue
            p.looseTasks.forEach { out += taskRow(it, p.project, 1) }
            for (s in p.sections) {
                if (s.tasks.isEmpty()) continue
                val sKey = sectionKey(s.section.id)
                val sOpen = sKey !in collapsed
                out += GanttRow(
                    RowKind.SECTION, s.section.id, s.section.name, 1, s.range, p.project.id,
                    p.project.color, true, sOpen, false,
                )
                if (sOpen) s.tasks.forEach { out += taskRow(it, p.project, 2) }
            }
        }
        return out
    }

    private fun taskRow(n: TaskNode, p: Project, base: Int) = GanttRow(
        RowKind.TASK, n.task.id, n.task.content, base + n.depth, n.range, p.id, p.color,
        expandable = false, expanded = false, editable = DateRules.isEditable(n.task),
    )

    fun projectKey(id: String) = "p:$id"
    fun sectionKey(id: String) = "s:$id"

    /** Étendue de la frise : toutes les plages + aujourd'hui, avec une marge. */
    fun timelineBounds(rows: List<GanttRow>, today: LocalDate, padBefore: Long = 30, padAfter: Long = 60): DateRange {
        val env = DateRules.envelope(rows.map { it.range } + DateRange(today, today))!!
        return DateRange(env.start.minusDays(padBefore), env.end.plusDays(padAfter))
    }

    fun dayWidthFor(zoom: ZoomLevel): Float = when (zoom) {
        ZoomLevel.DAY -> 48f
        ZoomLevel.WEEK -> 16f
        ZoomLevel.MONTH -> 4f
    }

    const val MIN_DAY_WIDTH = 1.5f
    const val MAX_DAY_WIDTH = 120f

    fun clampDayWidth(w: Float) = w.coerceIn(MIN_DAY_WIDTH, MAX_DAY_WIDTH)

    /** Niveau d'affichage des graduations déduit de la largeur d'un jour. */
    fun zoomFor(dayWidth: Float): ZoomLevel = when {
        dayWidth >= 28f -> ZoomLevel.DAY
        dayWidth >= 7f -> ZoomLevel.WEEK
        else -> ZoomLevel.MONTH
    }

    /** Graduations principales comprises dans [from, to] pour le niveau donné. */
    fun ticks(from: LocalDate, to: LocalDate, zoom: ZoomLevel): List<LocalDate> {
        var d = when (zoom) {
            ZoomLevel.DAY -> from
            ZoomLevel.WEEK -> from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            ZoomLevel.MONTH -> from.withDayOfMonth(1)
        }
        val out = mutableListOf<LocalDate>()
        while (!d.isAfter(to)) {
            out += d
            d = when (zoom) {
                ZoomLevel.DAY -> d.plusDays(1)
                ZoomLevel.WEEK -> d.plusWeeks(1)
                ZoomLevel.MONTH -> d.plusMonths(1)
            }
        }
        return out
    }
}

/** Projection date ↔ abscisse (pixels) de la frise. */
data class TimeScale(val origin: LocalDate, val dayWidth: Float) {
    fun x(date: LocalDate): Float = ChronoUnit.DAYS.between(origin, date) * dayWidth
    fun dateAt(x: Float): LocalDate = origin.plusDays(floor(x / dayWidth).toLong())

    /** Abscisses [gauche, droite) d'une barre, la date de fin étant incluse. */
    fun barSpan(range: DateRange): Pair<Float, Float> = x(range.start) to x(range.end) + dayWidth

    /** Décalage en jours entiers (pas d'1 jour) correspondant à un déplacement horizontal. */
    fun deltaDays(dx: Float): Int = (dx / dayWidth).roundToInt()
}

enum class DragMode { MOVE, RESIZE_START, RESIZE_END }

object DragMath {
    fun apply(range: DateRange, mode: DragMode, deltaDays: Int): DateRange {
        val d = deltaDays.toLong()
        return when (mode) {
            DragMode.MOVE -> DateRange(range.start.plusDays(d), range.end.plusDays(d))
            DragMode.RESIZE_START -> DateRange(minOf(range.start.plusDays(d), range.end), range.end)
            DragMode.RESIZE_END -> DateRange(range.start, maxOf(range.end.plusDays(d), range.start))
        }
    }

    /**
     * Zone touchée sur une barre : poignées de largeur [handle] de part et d'autre de chaque
     * extrémité, corps sinon. Pour une barre étroite, le corps garde au moins un tiers de la largeur.
     */
    fun hit(x: Float, left: Float, right: Float, handle: Float): DragMode? {
        val width = right - left
        val inner = minOf(handle, width / 3f)
        return when {
            x < left - handle || x > right + handle -> null
            x < left + inner -> DragMode.RESIZE_START
            x > right - inner -> DragMode.RESIZE_END
            else -> DragMode.MOVE
        }
    }
}
