package com.example.ganttdivan.ui.gantt

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ganttdivan.data.TodoistColors
import com.example.ganttdivan.domain.DateRange
import com.example.ganttdivan.domain.DragMath
import com.example.ganttdivan.domain.DragMode
import com.example.ganttdivan.domain.GanttLayout
import com.example.ganttdivan.domain.GanttRow
import com.example.ganttdivan.domain.RowKind
import com.example.ganttdivan.domain.TimeScale
import com.example.ganttdivan.domain.ZoomLevel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val HEADER_HEIGHT = 44.dp
private val ROW_HEIGHT = 36.dp
private val FR = Locale.FRENCH
private val PREVIEW_FMT = DateTimeFormatter.ofPattern("EEE d MMM", FR)

fun projectColor(name: String) = Color(TodoistColors.argb(name))

fun formatRange(r: DateRange): String =
    if (r.start == r.end) PREVIEW_FMT.format(r.start)
    else "${PREVIEW_FMT.format(r.start)} → ${PREVIEW_FMT.format(r.end)} (${r.days} j)"

/**
 * Gantt : colonne gauche figée (arborescence repliable) + frise dessinée sur Canvas,
 * synchronisées verticalement via [GanttState].
 *
 * @param onPreview plage provisoire pendant un geste d'édition (null = fin de l'aperçu).
 * @param onDragEnd null = lecture seule.
 */
@Composable
fun GanttChart(
    rows: List<GanttRow>,
    state: GanttState,
    today: LocalDate,
    onToggle: (GanttRow) -> Unit,
    onTaskTap: (String) -> Unit,
    modifier: Modifier = Modifier,
    onPreview: (String, DateRange?) -> Unit = { _, _ -> },
    onDragEnd: ((String, DateRange) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val rowH = with(density) { ROW_HEIGHT.toPx() }
    val headerH = with(density) { HEADER_HEIGHT.toPx() }

    // Étendue de la frise, recalculée quand les données changent.
    val bounds = remember(rows, today) { GanttLayout.timelineBounds(rows, today) }
    LaunchedEffect(bounds) { state.setBounds(bounds.start, bounds.end) }
    state.contentHeight = rows.size * rowH

    BoxWithConstraints(modifier) {
        val leftWidth = if (maxWidth >= 840.dp) 300.dp else if (maxWidth >= 600.dp) 230.dp else 150.dp
        Row(Modifier.fillMaxSize()) {
            TreeColumn(rows, state, rowH, onToggle, onTaskTap, Modifier.width(leftWidth).fillMaxHeight())
            VerticalDivider()
            Timeline(
                rows, state, today, rowH, headerH, onTaskTap, onPreview, onDragEnd,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun TreeColumn(
    rows: List<GanttRow>,
    state: GanttState,
    rowH: Float,
    onToggle: (GanttRow) -> Unit,
    onTaskTap: (String) -> Unit,
    modifier: Modifier,
) {
    val scrollState = rememberScrollableState { delta ->
        val before = state.scrollY
        state.scrollBy(0f, -delta)
        before - state.scrollY
    }
    Box(
        modifier
            .clipToBounds()
            .scrollable(scrollState, Orientation.Vertical),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(HEADER_HEIGHT)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text("Projets / tâches", style = MaterialTheme.typography.labelLarge)
        }
        Box(
            Modifier
                .padding(top = HEADER_HEIGHT)
                .fillMaxSize()
                .clipToBounds(),
        ) {
            val first = (state.scrollY / rowH).toInt().coerceAtLeast(0)
            val visible = ((state.viewportHeight / rowH).toInt() + 2)
            val last = (first + visible).coerceAtMost(rows.lastIndex)
            for (i in first..last) {
                val row = rows[i]
                TreeRow(
                    row,
                    Modifier
                        .offset { IntOffset(0, (i * rowH - state.scrollY).roundToInt()) }
                        .fillMaxWidth()
                        .height(ROW_HEIGHT)
                        .clickable { if (row.kind == RowKind.TASK) onTaskTap(row.id) else onToggle(row) },
                )
            }
        }
        HorizontalDivider(Modifier.padding(top = HEADER_HEIGHT))
    }
}

@Composable
private fun TreeRow(row: GanttRow, modifier: Modifier) {
    Row(modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width((8 + row.depth * 14).dp))
        Text(
            when {
                !row.expandable -> " "
                row.expanded -> "▾"
                else -> "▸"
            },
            Modifier.width(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(
            Modifier
                .size(if (row.kind == RowKind.TASK) 8.dp else 10.dp)
                .clip(CircleShape)
                .background(projectColor(row.color)),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            row.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = when (row.kind) {
                RowKind.PROJECT -> MaterialTheme.typography.titleSmall
                RowKind.SECTION -> MaterialTheme.typography.labelLarge
                RowKind.TASK -> MaterialTheme.typography.bodyMedium
            },
            fontWeight = if (row.kind == RowKind.PROJECT) FontWeight.Bold else null,
        )
    }
}

/** Zone touchée sur une barre de tâche éditable. */
private data class BarHit(val row: GanttRow, val mode: DragMode)

@Composable
private fun Timeline(
    rows: List<GanttRow>,
    state: GanttState,
    today: LocalDate,
    rowH: Float,
    headerH: Float,
    onTaskTap: (String) -> Unit,
    onPreview: (String, DateRange?) -> Unit,
    onDragEnd: ((String, DateRange) -> Unit)?,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val palette = remember(colors) {
        TimelineColors(
            header = colors.surfaceContainer,
            text = colors.onSurface,
            muted = colors.onSurfaceVariant,
            grid = colors.outlineVariant.copy(alpha = 0.5f),
            gridStrong = colors.outlineVariant,
            weekend = colors.onSurface.copy(alpha = 0.04f),
            rowAlt = colors.onSurface.copy(alpha = 0.025f),
            today = Color(0xFFE53935),
            previewBg = colors.inverseSurface,
            previewText = colors.inverseOnSurface,
        )
    }

    // Valeurs lues dans les gestures sans relancer pointerInput (un geste en cours survit aux recompositions).
    val currentRows by rememberUpdatedState(rows)
    val currentTap by rememberUpdatedState(onTaskTap)
    val currentPreview by rememberUpdatedState(onPreview)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    var dragging by remember { mutableStateOf<String?>(null) }
    var flingJob by remember { mutableStateOf<Job?>(null) }

    val handlePx = with(density) { 14.dp.toPx() }
    val wheelStep = with(density) { 56.dp.toPx() }

    fun rowAt(y: Float): Int? {
        if (y < headerH) return null
        val i = ((y - headerH + state.scrollY) / rowH).toInt()
        return i.takeIf { it in currentRows.indices }
    }

    fun barHit(pos: Offset): BarHit? {
        val row = rowAt(pos.y)?.let { currentRows[it] } ?: return null
        if (row.kind != RowKind.TASK) return null
        val range = row.range ?: return null
        val (l, r) = state.scale.barSpan(range)
        val mode = DragMath.hit(pos.x + state.scrollX, l, r, handlePx) ?: return null
        return BarHit(row, mode)
    }

    fun tap(pos: Offset) {
        barHit(pos)?.let { currentTap(it.row.id); return }
        // Tap sur une ligne de tâche hors barre : ouvre aussi la fiche.
        rowAt(pos.y)?.let { currentRows[it] }?.takeIf { it.kind == RowKind.TASK }?.let { currentTap(it.id) }
    }

    fun fling(vx: Float, vy: Float) {
        flingJob = scope.launch {
            launch {
                var last = 0f
                AnimationState(0f, -vx).animateDecay(exponentialDecay()) {
                    state.scrollBy(value - last, 0f); last = value
                }
            }
            launch {
                var last = 0f
                AnimationState(0f, -vy).animateDecay(exponentialDecay()) {
                    state.scrollBy(0f, value - last); last = value
                }
            }
        }
    }

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged {
                state.viewportWidth = it.width.toFloat()
                state.viewportHeight = it.height - headerH
                state.reclamp()
                if (!state.centeredOnce && it.width > 0) {
                    state.centeredOnce = true
                    state.center(today)
                }
            }
            // Molette : défilement horizontal ; Maj+molette : vertical ; Ctrl+molette : zoom.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type != PointerEventType.Scroll) continue
                        val c = e.changes.first()
                        val d = c.scrollDelta
                        when {
                            e.keyboardModifiers.isCtrlPressed ->
                                state.zoomAround(if (d.y < 0f) 1.15f else 1f / 1.15f, c.position.x)
                            e.keyboardModifiers.isShiftPressed -> state.scrollBy(0f, d.y * wheelStep)
                            else -> state.scrollBy((d.y + d.x) * wheelStep, 0f)
                        }
                        c.consume()
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    flingJob?.cancel()
                    val slop = viewConfiguration.touchSlop
                    val editable = currentDragEnd != null
                    val hit = if (editable) barHit(down.position)?.takeIf { it.row.editable } else null

                    var mode: DragMode? = null
                    var alreadyPanning = false
                    if (hit != null && down.type == PointerType.Mouse) {
                        // Souris : glisser directement sur la barre (la molette sert au défilement).
                        mode = hit.mode
                    } else if (hit != null) {
                        // Tactile : appui long sur la barre (corps = déplacer, extrémités = redimensionner).
                        val outcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id }
                                if (c == null || !c.pressed) return@withTimeoutOrNull "up"
                                if (e.changes.size > 1 || (c.position - down.position).getDistance() > slop) {
                                    return@withTimeoutOrNull "moved"
                                }
                            }
                            @Suppress("UNREACHABLE_CODE") "up"
                        }
                        when (outcome) {
                            null -> {
                                mode = hit.mode
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            "up" -> {
                                tap(down.position); return@awaitEachGesture
                            }
                            else -> alreadyPanning = true
                        }
                    }

                    if (hit != null && mode != null) {
                        val original = hit.row.range!!
                        val id = hit.row.id
                        val scale = state.scale
                        var current = original
                        var movedFar = down.type != PointerType.Mouse
                        dragging = id
                        currentPreview(id, original)
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            val dx = c.position.x - down.position.x
                            if (abs(dx) > slop) movedFar = true
                            c.consume()
                            val next = DragMath.apply(original, mode, scale.deltaDays(dx))
                            if (next != current) {
                                current = next
                                currentPreview(id, next)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        dragging = null
                        if (!movedFar) {
                            currentPreview(id, null)
                            tap(down.position)
                        } else if (current != original) {
                            currentDragEnd?.invoke(id, current)
                        } else {
                            currentPreview(id, null)
                        }
                        return@awaitEachGesture
                    }

                    // Défilement 2D (un doigt) et zoom horizontal (pincement).
                    val velocity = VelocityTracker()
                    velocity.addPosition(down.uptimeMillis, down.position)
                    var pastSlop = alreadyPanning
                    var acc = Offset.Zero
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.changes.none { it.pressed }) break
                        val zoom = e.calculateZoom()
                        val pan = e.calculatePan()
                        if (!pastSlop) {
                            acc += pan
                            if (acc.getDistance() > slop || (e.changes.size > 1 && zoom != 1f)) pastSlop = true
                        }
                        if (pastSlop) {
                            if (zoom != 1f) state.zoomAround(zoom, e.calculateCentroid(useCurrent = true).x)
                            state.scrollBy(-pan.x, -pan.y)
                            e.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                        e.changes.firstOrNull { it.id == down.id }?.let { c: PointerInputChange ->
                            velocity.addPosition(c.uptimeMillis, c.position)
                        }
                    }
                    if (!pastSlop) {
                        tap(down.position)
                    } else {
                        val v = velocity.calculateVelocity()
                        fling(v.x, v.y)
                    }
                }
            },
    ) {
        drawTimeline(rows, state, today, rowH, headerH, palette, measurer, dragging)
    }
}

private data class TimelineColors(
    val header: Color,
    val text: Color,
    val muted: Color,
    val grid: Color,
    val gridStrong: Color,
    val weekend: Color,
    val rowAlt: Color,
    val today: Color,
    val previewBg: Color,
    val previewText: Color,
)

private val MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", FR)
private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", FR)
private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", FR)

private fun DrawScope.drawTimeline(
    rows: List<GanttRow>,
    state: GanttState,
    today: LocalDate,
    rowH: Float,
    headerH: Float,
    c: TimelineColors,
    measurer: TextMeasurer,
    dragging: String?,
) {
    val scale = state.scale
    val sx = state.scrollX
    val sy = state.scrollY
    val w = size.width
    val zoom = state.zoom
    val from = scale.dateAt(sx)
    val to = scale.dateAt(sx + w)
    val dpx = density

    // --- Corps : fond, week-ends, grille ---
    clipRect(top = headerH) {
        val firstRow = (sy / rowH).toInt().coerceAtLeast(0)
        val lastRow = ((sy + size.height) / rowH).toInt().coerceAtMost(rows.lastIndex)
        for (i in firstRow..lastRow) {
            if (i % 2 == 1) drawRect(c.rowAlt, Offset(0f, headerH + i * rowH - sy), Size(w, rowH))
        }
        if (zoom != ZoomLevel.MONTH) {
            var d = from
            while (!d.isAfter(to)) {
                if (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) {
                    drawRect(c.weekend, Offset(scale.x(d) - sx, headerH), Size(scale.dayWidth, size.height))
                }
                d = d.plusDays(1)
            }
        }
        for (t in GanttLayout.ticks(from, to, zoom)) {
            val strong = when (zoom) {
                ZoomLevel.DAY -> t.dayOfWeek == DayOfWeek.MONDAY
                ZoomLevel.WEEK -> t.dayOfMonth <= 7
                ZoomLevel.MONTH -> t.monthValue == 1
            }
            val x = scale.x(t) - sx
            drawLine(if (strong) c.gridStrong else c.grid, Offset(x, headerH), Offset(x, size.height), 1f)
        }

        // --- Barres ---
        for (i in firstRow..lastRow) {
            val row = rows[i]
            val range = row.range ?: continue
            val (l0, r0) = scale.barSpan(range)
            val l = l0 - sx
            val r = r0 - sx
            if (r < -200 * dpx || l > w) continue
            val cy = headerH + i * rowH - sy + rowH / 2f
            val color = projectColor(row.color)
            if (row.kind == RowKind.TASK) {
                drawTaskBar(row, l, r, cy, color, c, measurer, dragging == row.id)
            } else {
                drawSummaryBar(l, r, cy, color, if (row.kind == RowKind.PROJECT) 10f * dpx else 8f * dpx)
            }
        }

        // --- Aujourd'hui ---
        val tx = scale.x(today) + scale.dayWidth / 2f - sx
        drawLine(c.today, Offset(tx, headerH), Offset(tx, size.height), 2f * dpx)
    }

    // --- En-tête figé ---
    drawRect(c.header, Offset.Zero, Size(w, headerH))
    drawHeader(state, from, to, headerH, c, measurer)
    drawLine(c.gridStrong, Offset(0f, headerH), Offset(w, headerH), 1f)
    val tx = scale.x(today) + scale.dayWidth / 2f - sx
    drawCircle(c.today, 4f * dpx, Offset(tx, headerH - 4f * dpx))

    // --- Aperçu des dates pendant un geste ---
    if (dragging != null) {
        val i = rows.indexOfFirst { it.id == dragging }
        val range = rows.getOrNull(i)?.range
        if (range != null) {
            val label = formatRange(range)
            val layout = measurer.measure(label, TextStyle(fontSize = 13.sp, color = c.previewText, fontWeight = FontWeight.Medium))
            val (l0, _) = scale.barSpan(range)
            val pad = 6f * dpx
            val bw = layout.size.width + 2 * pad
            val bh = layout.size.height + 2 * pad
            val x = (l0 - sx).coerceIn(4f * dpx, (w - bw - 4f * dpx).coerceAtLeast(4f * dpx))
            var y = headerH + i * rowH - sy - bh - 2f * dpx
            if (y < headerH + 2f * dpx) y = headerH + (i + 1) * rowH - sy + 2f * dpx
            drawRoundRect(c.previewBg, Offset(x, y), Size(bw, bh), CornerRadius(6f * dpx))
            drawText(layout, topLeft = Offset(x + pad, y + pad))
        }
    }
}

private fun DrawScope.drawTaskBar(
    row: GanttRow,
    l: Float,
    r: Float,
    cy: Float,
    color: Color,
    c: TimelineColors,
    measurer: TextMeasurer,
    isDragging: Boolean,
) {
    val dpx = density
    val h = 20f * dpx
    val top = cy - h / 2f
    val alpha = if (row.editable) 1f else 0.55f
    if (isDragging) {
        drawRoundRect(color.copy(alpha = 0.25f), Offset(l - 3 * dpx, top - 3 * dpx), Size(r - l + 6 * dpx, h + 6 * dpx), CornerRadius(7f * dpx))
    }
    drawRoundRect(color.copy(alpha = alpha), Offset(l, top), Size(r - l, h), CornerRadius(4f * dpx))
    // Poignées (repères visuels) aux extrémités des barres éditables.
    if (row.editable && r - l > 22 * dpx) {
        val gripColor = Color.White.copy(alpha = 0.7f)
        for (x in listOf(l + 4 * dpx, r - 4 * dpx)) {
            drawLine(gripColor, Offset(x, top + 5 * dpx), Offset(x, top + h - 5 * dpx), 1.5f * dpx)
        }
    }
    // Libellé dans la barre si la place suffit, sinon à droite.
    val label = if (row.editable) row.label else "↻ ${row.label}"
    val inside = r - l - 16 * dpx
    val style = TextStyle(fontSize = 12.sp)
    val full = measurer.measure(label, style.copy(color = Color.White), maxLines = 1)
    if (full.size.width <= inside) {
        drawText(full, topLeft = Offset(l + 8 * dpx, cy - full.size.height / 2f))
    } else {
        val maxW = (size.width - r - 6 * dpx).coerceAtLeast(0f)
        if (maxW > 24 * dpx) {
            val outside = measurer.measure(
                label, style.copy(color = c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = maxW.toInt()),
            )
            drawText(outside, topLeft = Offset(r + 6 * dpx, cy - outside.size.height / 2f))
        }
    }
}

/** Barre de section/projet : plus fine, hachurée, lecture seule. */
private fun DrawScope.drawSummaryBar(l: Float, r: Float, cy: Float, color: Color, h: Float) {
    val dpx = density
    val top = cy - h / 2f
    drawRect(color.copy(alpha = 0.22f), Offset(l, top), Size(r - l, h))
    clipRect(left = l, top = top, right = r, bottom = top + h) {
        val step = 6f * dpx
        var x = l - h
        while (x < r) {
            drawLine(color, Offset(x, top + h), Offset(x + h, top), 1.4f * dpx)
            x += step
        }
    }
    drawRect(color, Offset(l, top), Size(r - l, h), style = Stroke(1f * dpx))
    // Petits crochets aux extrémités, façon « résumé ».
    drawLine(color, Offset(l, top), Offset(l, top + h + 4 * dpx), 2f * dpx)
    drawLine(color, Offset(r, top), Offset(r, top + h + 4 * dpx), 2f * dpx)
}

private fun DrawScope.drawHeader(
    state: GanttState,
    from: LocalDate,
    to: LocalDate,
    headerH: Float,
    c: TimelineColors,
    measurer: TextMeasurer,
) {
    val scale = state.scale
    val sx = state.scrollX
    val dpx = density
    val zoom = state.zoom
    val topStyle = TextStyle(fontSize = 12.sp, color = c.text, fontWeight = FontWeight.SemiBold)
    val subStyle = TextStyle(fontSize = 11.sp, color = c.muted)
    val mid = headerH / 2f

    // Rang supérieur : mois (jour/semaine) ou année (mois), libellé collant au bord gauche.
    val periods: List<Pair<LocalDate, String>> = if (zoom == ZoomLevel.MONTH) {
        (from.year..to.year).map { LocalDate.of(it, 1, 1) to it.toString() }
    } else {
        GanttLayout.ticks(from, to, ZoomLevel.MONTH).map { it to MONTH_FMT.format(it) }
    }
    periods.forEachIndexed { idx, (start, label) ->
        val startX = scale.x(start) - sx
        val nextX = periods.getOrNull(idx + 1)?.let { scale.x(it.first) - sx } ?: Float.MAX_VALUE
        val layout = measurer.measure(label, topStyle, maxLines = 1)
        val x = maxOf(startX, 0f) + 6 * dpx
        if (x + layout.size.width < nextX - 4 * dpx || nextX == Float.MAX_VALUE) {
            drawText(layout, topLeft = Offset(x, (mid - layout.size.height) / 2f + 2 * dpx))
        }
        if (startX > 0) drawLine(c.gridStrong, Offset(startX, 0f), Offset(startX, mid), 1f)
    }

    // Rang inférieur : graduations.
    for (t in GanttLayout.ticks(from, to, zoom)) {
        val x = scale.x(t) - sx
        val label = when (zoom) {
            ZoomLevel.DAY -> "${t.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, FR)} ${t.dayOfMonth}"
            ZoomLevel.WEEK -> "S${t.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)} · ${DAY_MONTH.format(t)}"
            ZoomLevel.MONTH -> MONTH_SHORT.format(t)
        }
        val slot = when (zoom) {
            ZoomLevel.DAY -> scale.dayWidth
            ZoomLevel.WEEK -> scale.dayWidth * 7
            ZoomLevel.MONTH -> scale.dayWidth * t.lengthOfMonth()
        }
        val layout = measurer.measure(label, subStyle, maxLines = 1)
        if (layout.size.width < slot - 4 * dpx) {
            val lx = if (zoom == ZoomLevel.DAY) x + (slot - layout.size.width) / 2f else x + 4 * dpx
            drawText(layout, topLeft = Offset(lx, mid + (mid - layout.size.height) / 2f))
        }
        drawLine(c.grid, Offset(x, mid + 4 * dpx), Offset(x, headerH), 1f)
    }
}
