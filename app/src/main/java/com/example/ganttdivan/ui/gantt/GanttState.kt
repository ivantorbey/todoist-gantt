package com.example.ganttdivan.ui.gantt

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import com.example.ganttdivan.domain.GanttLayout
import com.example.ganttdivan.domain.TimeScale
import com.example.ganttdivan.domain.ZoomLevel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * État de la vue Gantt : largeur d'un jour (px), défilements horizontal/vertical (px),
 * origine et étendue de la frise. Partagé entre la colonne figée et la frise.
 */
@Stable
class GanttState(private val density: Float, initialZoom: ZoomLevel) {
    var dayWidth by mutableFloatStateOf(GanttLayout.dayWidthFor(initialZoom) * density)
        private set
    var scrollX by mutableFloatStateOf(0f)
        private set
    var scrollY by mutableFloatStateOf(0f)
        private set
    var origin: LocalDate by mutableStateOf(LocalDate.now().minusDays(30))
        private set
    var totalDays by mutableIntStateOf(120)
        private set

    var viewportWidth by mutableFloatStateOf(0f)
    var viewportHeight by mutableFloatStateOf(0f)
    var contentHeight by mutableFloatStateOf(0f)

    /** Graduations au niveau correspondant à la largeur courante (en dp). */
    val zoom: ZoomLevel get() = GanttLayout.zoomFor(dayWidth / density)

    val scale: TimeScale get() = TimeScale(origin, dayWidth)

    internal var centeredOnce = false

    fun setBounds(start: LocalDate, end: LocalDate) {
        val shift = ChronoUnit.DAYS.between(start, origin)
        origin = start
        totalDays = (ChronoUnit.DAYS.between(start, end) + 1).toInt()
        scrollX += shift * dayWidth
        clamp()
    }

    fun scrollBy(dx: Float, dy: Float) {
        scrollX += dx
        scrollY += dy
        clamp()
    }

    /** Zoom horizontal autour de l'abscisse [pivotX] (relative à la frise). */
    fun zoomAround(factor: Float, pivotX: Float) {
        val days = (scrollX + pivotX) / dayWidth
        dayWidth = (dayWidth * factor).coerceIn(
            GanttLayout.MIN_DAY_WIDTH * density, GanttLayout.MAX_DAY_WIDTH * density,
        )
        scrollX = days * dayWidth - pivotX
        clamp()
    }

    fun setZoom(level: ZoomLevel) {
        zoomAround(GanttLayout.dayWidthFor(level) * density / dayWidth, viewportWidth / 2f)
    }

    /** Centre la frise sur [date] (bouton « Aujourd'hui »). */
    fun center(date: LocalDate) {
        scrollX = scale.x(date) + dayWidth / 2f - viewportWidth / 2f
        clamp()
    }

    private fun clamp() {
        val maxX = (totalDays * dayWidth - viewportWidth).coerceAtLeast(0f)
        scrollX = scrollX.coerceIn(0f, maxX)
        val maxY = (contentHeight - viewportHeight).coerceAtLeast(0f)
        scrollY = scrollY.coerceIn(0f, maxY)
    }

    fun reclamp() = clamp()
}

@Composable
fun rememberGanttState(initialZoom: ZoomLevel): GanttState {
    val density = LocalDensity.current.density
    return remember { GanttState(density, initialZoom) }
}
