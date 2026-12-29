package app.leftover.ui.components

import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Motion
import app.leftover.domain.DayRange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.ticking
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Type
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val fullDay = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

/** Pick the day something happened: today, yesterday, or any earlier day on a month's calendar. One tap picks and closes. */
@Composable
fun DateSheet(open: Boolean, picked: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    SheetWhile(open, onDismiss, "Date") {
        val c = Leftover.colors
        var monthsBack by rememberSaveable { mutableStateOf(java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(picked), YearMonth.from(today)).toInt().coerceAtLeast(0)) }
        val month = YearMonth.from(today).minusMonths(monthsBack.toLong())
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 12.dp)) {
            SheetTitle("Date", onDismiss)
            Row(Modifier.padding(top = 14.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Today", picked == today, { onPick(today) })
                Chip("Yesterday", picked == today.minusDays(1), { onPick(today.minusDays(1)) })
            }
            MonthPages(month, today, latest = today, selected = { it == picked }, onMonth = { monthsBack = java.time.temporal.ChronoUnit.MONTHS.between(it, YearMonth.from(today)).toInt() }, onPick = onPick)
        }
    }
}

/** Pick a day still to come, on a month's calendar. */
@Composable
fun FutureDateSheet(open: Boolean, title: String, picked: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    SheetWhile(open, onDismiss, title) {
        var ahead by rememberSaveable { mutableStateOf(java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(picked)).toInt().coerceAtLeast(0)) }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 12.dp)) {
            SheetTitle(title, onDismiss)
            MonthPages(
                YearMonth.from(today).plusMonths(ahead.toLong()), today, latest = null, selected = { it == picked },
                onMonth = { ahead = java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(today), it).toInt().coerceAtLeast(0) }, onPick = { if (it.isAfter(today)) onPick(it) },
            )
        }
    }
}

/**
 * One month's days with arrows, a swipe or a tap on its name to change it. Today has a ring, and [shaded] days sit on a
 * soft band that runs between the two ends. Days after [latest] can't be picked.
 */
@Composable
fun MonthPages(
    month: YearMonth, today: LocalDate, latest: LocalDate?, selected: (LocalDate) -> Boolean, onMonth: (YearMonth) -> Unit, onPick: (LocalDate) -> Unit, shaded: (LocalDate) -> Boolean = { false },
) {
    val c = Leftover.colors
    var choosing by rememberSaveable { mutableStateOf(false) }
    val last = latest?.let(YearMonth::from)
    fun go(to: YearMonth) { if (last == null || !to.isAfter(last)) onMonth(to) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MonthArrow(if (choosing) "Earlier year" else "Earlier month", back = true, enabled = true) { go(if (choosing) month.minusYears(1) else month.minusMonths(1)) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Row(
                Modifier.heightIn(min = 44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = if (choosing) "Back to the days" else "Choose a month") { choosing = !choosing }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(if (choosing) "${month.year}" else monthName.format(month), style = Type.bodyStrong, color = c.ink)
                Icon(LeftoverIcons.ChevronDown, null, tint = c.muted, modifier = Modifier.size(14.dp).graphicsLayer { if (choosing) rotationZ = 180f })
            }
        }
        val later = if (choosing) month.plusYears(1).let { if (last != null && it.isAfter(last) && month.year < last.year) last else it } else month.plusMonths(1)
        MonthArrow(if (choosing) "Later year" else "Later month", back = false, enabled = last == null || !later.isAfter(last)) { go(later) }
    }
    AnimatedContent(
        choosing to month, label = "month",
        transitionSpec = {
            // Later months come in from the right, earlier ones from the left; the month list just fades.
            val way = if (targetState.first != initialState.first) 0 else if (targetState.second.isAfter(initialState.second)) 1 else -1
            (slideInHorizontally(tween(Motion.ENTER_MS, easing = Motion.settle)) { it / 3 * way } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(220)) { -it / 3 * way } + fadeOut(tween(110)))
        },
    ) { (months, shown) ->
        if (months) MonthChoices(shown.year, { YearMonth.of(shown.year, it) == shown }, { last == null || !YearMonth.of(shown.year, it).isAfter(last) }, Modifier.padding(top = 10.dp)) { onMonth(YearMonth.of(shown.year, it)); choosing = false }
        else MonthDays(shown, today, latest, selected, shaded, onPick) { go(if (it > 0) shown.plusMonths(1) else shown.minusMonths(1)) }
    }
}

@Composable
private fun MonthDays(month: YearMonth, today: LocalDate, latest: LocalDate?, selected: (LocalDate) -> Boolean, shaded: (LocalDate) -> Boolean, onPick: (LocalDate) -> Unit, onSwipe: (Int) -> Unit) {
    val c = Leftover.colors
    val far = with(LocalDensity.current) { 56.dp.toPx() }
    val swipe by rememberUpdatedState(onSwipe)
    Column(
        Modifier.fillMaxWidth().pointerInput(far) {
            var moved = 0f
            detectHorizontalDragGestures(onDragStart = { moved = 0f }, onDragEnd = { if (moved < -far) swipe(1) else if (moved > far) swipe(-1) }) { change, by -> change.consume(); moved += by }
        },
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).clearAndSetSemantics {}) {
            "MTWTFSS".forEach { Text("$it", style = Type.small, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        // Always six weeks, so the sheet doesn't change height from month to month.
        val first = month.atDay(1).let { it.minusDays(it.dayOfWeek.value - 1L) }
        repeat(6) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { d ->
                    val day = first.plusDays(week * 7L + d)
                    val on = selected(day)
                    val can = latest == null || !day.isAfter(latest)
                    val band = shaded(day)
                    // The band starts and stops in the middle of the end days, under their circles.
                    val from = if (band && shaded(day.minusDays(1))) 0f else 0.5f
                    val to = if (band && shaded(day.plusDays(1))) 1f else 0.5f
                    Box(
                        Modifier.weight(1f).heightIn(min = 46.dp)
                            .drawBehind { if (to > from) { val h = 38.dp.toPx(); drawRect(c.track, Offset(size.width * from, (size.height - h) / 2), Size(size.width * (to - from), h)) } }
                            .selectable(on, enabled = can, role = Role.RadioButton, onClick = ticking { onPick(day) }).semantics { contentDescription = fullDay.format(day) + if (day == today) ", today" else "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(if (on) c.chipSelected else Color.Transparent).then(if (day == today && !on) Modifier.border(1.5.dp, c.limeDeep, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${day.dayOfMonth}", style = if (on) Type.bodyStrong else Type.body, modifier = Modifier.clearAndSetSemantics {},
                                color = if (on) c.onChipSelected else if (can && YearMonth.from(day) == month) c.ink else c.ink.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private val shortMonth = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

/** The twelve months of a year as tiles, with a small [note] under each when there's something to say about it. */
@Composable
fun MonthChoices(year: Int, selected: (Int) -> Boolean, enabled: (Int) -> Boolean, modifier: Modifier = Modifier, note: ((Int) -> String?)? = null, onPick: (Int) -> Unit) {
    val c = Leftover.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..12).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { m ->
                    val on = selected(m)
                    val can = enabled(m)
                    Column(
                        Modifier.weight(1f).heightIn(min = 66.dp).clip(Radius.md).background(if (on) c.chipSelected else if (can) c.track else c.track.copy(alpha = 0.4f))
                            .selectable(on, enabled = can, role = Role.RadioButton) { onPick(m) }.semantics(mergeDescendants = true) { contentDescription = monthName.format(YearMonth.of(year, m)) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Text(shortMonth.format(YearMonth.of(year, m)), style = Type.bodyStrong, color = if (on) c.onChipSelected else c.ink.copy(alpha = if (can) 1f else 0.35f))
                        note?.invoke(m)?.takeIf { can }?.let { Text(it, style = Type.small, color = if (on) c.onChipSelected else c.muted, maxLines = 1) }
                    }
                }
            }
        }
    }
}

/** Pick a first and last day on one calendar. The button says how many days that is. */
@Composable
fun DateRangeSheet(
    open: Boolean, title: String, start: LocalDate?, end: LocalDate?, today: LocalDate, latest: LocalDate?, confirm: (Int) -> String, onPicked: (LocalDate, LocalDate) -> Unit, onDismiss: () -> Unit,
) = WindowSheet(open, onDismiss) {
    val c = Leftover.colors
    var range by remember { mutableStateOf(DayRange(start, end)) }
    var month by remember { mutableStateOf(YearMonth.from(end?.let { if (latest != null && it.isAfter(latest)) latest else it } ?: today)) }
    SheetTitle(title, onDismiss)
    Row(Modifier.padding(top = 14.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayBox("From", range.start, !range.settingEnd, Modifier.weight(1f)) { range = range.copy(settingEnd = false); range.start?.let { month = YearMonth.from(it) } }
        DayBox("To", range.end ?: range.start.takeIf { !range.settingEnd }, range.settingEnd, Modifier.weight(1f)) { if (range.start != null) range = range.copy(settingEnd = true); range.end?.let { month = YearMonth.from(it) } }
    }
    MonthPages(month, today, latest, selected = { it == range.start || it == range.end }, onMonth = { month = it }, onPick = { range = range.tap(it) }, shaded = { range.end != null && it in range })
    LButton(if (range.days == 0) "Pick the first day" else confirm(range.days), { range.span?.let { onPicked(it.first, it.second) }; onDismiss() }, Modifier.padding(top = 10.dp), enabled = range.days > 0)
}

@Composable
private fun DayBox(label: String, day: LocalDate?, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Leftover.colors
    Column(
        modifier.clip(Radius.md).background(c.track).border(if (active) 2.dp else 0.dp, if (active) c.ink else Color.Transparent, Radius.md).selectable(active, role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$label, ${day?.let(fullDay::format) ?: "not picked"}" }.padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, style = Type.small, color = c.muted)
        Text(day?.let(shortDay::format) ?: "Pick a day", style = Type.bodyStrong, color = if (day == null) c.muted else c.ink)
    }
}

private val shortDay = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** A sheet in its own window, for pages where the tab bar floats on top of everything the page draws. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WindowSheet(open: Boolean, onDismiss: () -> Unit, footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var drawn by remember { mutableStateOf(open) }
    if (open) drawn = true
    LaunchedEffect(open) { if (!open && drawn) { state.hide(); drawn = false } }
    val c = Leftover.colors
    if (drawn) ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, shape = SheetShape, containerColor = c.ground, contentColor = c.ink, dragHandle = { SheetHandle(Modifier.padding(top = 10.dp, bottom = 6.dp)) }) {
        Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 12.dp), content = content)
        if (footer != null) Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp)) { footer() }
    }
}

@Composable
fun MonthArrow(name: String, back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = Leftover.colors
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(c.track.copy(alpha = if (enabled) 1f else 0.4f)).clickable(enabled = enabled, onClickLabel = name, role = Role.Button, onClick = ticking(onClick)).semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) { Icon(LeftoverIcons.Chevron, null, tint = c.ink.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(18.dp).graphicsLayer { if (back) rotationZ = 180f }) }
}

/** A sheet's name with a round close button. */
@Composable
fun SheetTitle(title: String, onClose: () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = Type.h2, color = c.ink, modifier = Modifier.weight(1f))
        Box(Modifier.size(44.dp).clip(CircleShape).background(c.track).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = "Close $title" }, contentAlignment = Alignment.Center) {
            Icon(LeftoverIcons.Close, null, tint = c.ink, modifier = Modifier.size(18.dp))
        }
    }
}
