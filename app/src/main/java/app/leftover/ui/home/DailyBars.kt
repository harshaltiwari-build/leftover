package app.leftover.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.leftover.domain.Money
import app.leftover.domain.PayCycle
import app.leftover.domain.SpendingPace
import app.leftover.ui.theme.Buzz
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberGrow
import app.leftover.ui.theme.rememberHaptics

/**
 * What went out each day of this cycle, growing up from a dashed line: today's bar solid, days with nothing left as
 * dashes. With balances hidden only the line shows, since the shape alone gives spending away. Dragging along it picks a
 * day (counted from 0) and ticks at each one; a tap opens the reports. A cycle that's [over] has no today to light up.
 */
@Composable
fun DailyBars(pace: SpendingPace, cycle: PayCycle, hidden: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier, picked: Int? = null, over: Boolean = false, onPick: (Int) -> Unit = {}) {
    val c = Leftover.colors
    val grow = rememberGrow(900, delayMs = 220)
    val measurer = rememberTextMeasurer()
    val caption = Type.small.copy(color = c.muted)
    val marks = remember(cycle, caption) {
        (listOf(1, 8, 15, 22) + cycle.totalDays).distinct().map { day -> day to measurer.measure(cycle.start.plusDays(day - 1L).dayOfMonth.toString(), caption) }
    }
    val daily = if (hidden) emptyList() else pace.daily
    val top = daily.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val haptics = rememberHaptics()
    val at by rememberUpdatedState(picked)
    val pick by rememberUpdatedState(onPick)
    val said = if (hidden) "Daily spending, hidden" else "Daily spending. ${Money.format(pace.spent)} ${if (over) "in all" else "so far this cycle"}"
    Spacer(
        modifier.fillMaxWidth().height(92.dp)
            .then(if (hidden) Modifier else Modifier.pointerInput(pace.totalDays, pace.day) {
                fun touch(x: Float) {
                    val day = dayAt(x, size.width, pace.totalDays, pace.day)
                    if (day != at) { haptics.play(Buzz.PASS); pick(day) }
                }
                detectHorizontalDragGestures(onDragStart = { touch(it.x) }) { change, _ -> change.consume(); touch(change.position.x) }
            })
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onOpen)
            .clearAndSetSemantics { contentDescription = said; role = Role.Button; onClick("Open insights") { onOpen(); true } }
            .drawBehind {
                val slot = size.width / pace.totalDays
                val bar = (slot * 0.66f).coerceAtMost(10.dp.toPx())
                val base = size.height - 24.dp.toPx()
                val dash = 3.dp.toPx()
                for (i in 0 until pace.totalDays) {
                    val x = slot * i + (slot - bar) / 2
                    val spent = daily.getOrElse(i) { 0L }
                    if (spent <= 0) {
                        drawRoundRect(if (i == picked) c.lime else c.ink.copy(alpha = if (i < pace.day) 0.45f else 0.2f), Offset(x, base - dash), Size(bar, dash), CornerRadius(dash / 2))
                    } else {
                        val full = (base * spent / top).coerceAtLeast(bar)
                        val height = (full * Motion.barProgress(grow.value, i, pace.day)).coerceAtLeast(dash)
                        drawRoundRect(if (i == (picked ?: if (over) -1 else pace.day - 1)) c.lime else c.ink.copy(alpha = if (picked == null) 0.5f else 0.3f), Offset(x, base - height), Size(bar, height), CornerRadius(minOf(bar, height) / 2))
                    }
                }
                marks.forEach { (day, label) ->
                    val middle = slot * (day - 0.5f)
                    drawText(label, topLeft = Offset((middle - label.size.width / 2).coerceIn(0f, size.width - label.size.width), base + 8.dp.toPx()))
                }
            },
    )
}

/** The day under a finger at [x], never one that hasn't come yet. */
internal fun dayAt(x: Float, width: Int, totalDays: Int, soFar: Int): Int = (x / width.coerceAtLeast(1) * totalDays).toInt().coerceIn(0, (soFar - 1).coerceAtLeast(0))
