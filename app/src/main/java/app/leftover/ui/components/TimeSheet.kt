package app.leftover.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.domain.EntryTime
import app.leftover.ui.UiFormat
import app.leftover.ui.theme.Buzz
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberHaptics
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.LocalTime

/** Pick the time something happened on [day]: three wheels to turn or tap, and the usual parts of a day. A time still to come can't be saved. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeSheet(open: Boolean, day: LocalDate, picked: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    SheetWhile(open, onDismiss, "Time") {
        val c = Leftover.colors
        val first = EntryTime.twelve(picked.hour)
        var hour by rememberSaveable(open) { mutableStateOf(first.first) }
        var minute by rememberSaveable(open) { mutableStateOf(picked.minute) }
        var pm by rememberSaveable(open) { mutableStateOf(first.second) }
        val time = EntryTime.of(hour, minute, pm)
        val now = LocalDateTime.now()
        val ahead = EntryTime.ahead(day, time, now)
        fun set(t: LocalTime) { val (h, later) = EntryTime.twelve(t.hour); hour = h; minute = t.minute; pm = later }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SheetTitle("Time", onDismiss)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (day == now.toLocalDate()) Chip("Now", time == LocalTime.of(now.hour, now.minute), { set(now.toLocalTime()) })
                listOf("Morning" to 9, "Afternoon" to 13, "Evening" to 18, "Night" to 21).filterNot { (_, h) -> EntryTime.ahead(day, LocalTime.of(h, 0), now) }
                    .forEach { (word, h) -> Chip(word, time == LocalTime.of(h, 0), { set(LocalTime.of(h, 0)) }) }
            }
            Box(contentAlignment = Alignment.Center) {
                // The row in the middle is the one picked.
                Box(Modifier.fillMaxWidth().height(ROW).background(c.track, Radius.md))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Wheel((1..12).toList(), hour, { "$it" }, { "$it o'clock" }, Modifier.weight(1f)) { hour = it }
                    Text(":", style = Type.h1, color = c.ink)
                    Wheel((0..59).toList(), minute, { "%02d".format(it) }, { "$it minutes" }, Modifier.weight(1f)) { minute = it }
                    Wheel(listOf(false, true), pm, { if (it) "pm" else "am" }, { if (it) "pm" else "am" }, Modifier.weight(1f)) { pm = it }
                }
            }
            LButton(if (ahead) "That's later than now" else "Set ${UiFormat.clock(time)}", { onPick(time) }, enabled = !ahead)
        }
    }
}

private val ROW = 48.dp

/** A column of choices that settles with one in the middle. Turning it ticks; tapping a row brings it to the middle. */
@Composable
private fun <T> Wheel(items: List<T>, picked: T, word: (T) -> String, says: (T) -> String, modifier: Modifier, onPick: (T) -> Unit) {
    val c = Leftover.colors
    val list = rememberLazyListState(items.indexOf(picked).coerceAtLeast(0))
    val haptics = rememberHaptics()
    val now by rememberUpdatedState(picked)
    val pick by rememberUpdatedState(onPick)
    // Picked from outside, by a chip: turn to it.
    var turningTo by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(picked) {
        val at = items.indexOf(picked)
        if (list.firstVisibleItemIndex == at && list.firstVisibleItemScrollOffset == 0) return@LaunchedEffect
        turningTo = at
        try { list.animateScrollToItem(at) } finally { if (turningTo == at) turningTo = null }
    }
    // Turned by hand: whichever row is nearest the middle. Only a hand on it counts, so a turn to a chip's time doesn't stop on the way.
    LaunchedEffect(list) {
        snapshotFlow { Triple(list.isScrollInProgress, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset) }.drop(1).filter { !it.first && turningTo == null }.distinctUntilChanged().collect { (_, index, offset) ->
            val high = list.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return@collect
            val at = (index + if (offset > high / 2) 1 else 0).coerceIn(items.indices)
            if (items[at] != now) { haptics.play(Buzz.TICK); pick(items[at]) }
        }
    }
    LazyColumn(modifier.height(ROW * 5), list, contentPadding = PaddingValues(vertical = ROW * 2), flingBehavior = rememberSnapFlingBehavior(list), horizontalAlignment = Alignment.CenterHorizontally) {
        items(items.size) { i ->
            val on = items[i] == picked
            Box(
                Modifier.fillMaxWidth().height(ROW).selectable(on, role = Role.RadioButton) { haptics.play(Buzz.TICK); pick(items[i]) }
                    .semantics { contentDescription = says(items[i]) },
                contentAlignment = Alignment.Center,
            ) { Text(word(items[i]), style = if (on) Type.h1 else Type.title, color = if (on) c.ink else c.muted, textAlign = TextAlign.Center, maxLines = 1) }
        }
    }
}
