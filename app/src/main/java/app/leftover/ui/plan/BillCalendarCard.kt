package app.leftover.ui.plan

import app.leftover.domain.Brands
import app.leftover.ui.components.BrandTile
import app.leftover.ui.theme.land
import app.leftover.ui.theme.Motion
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.domain.BillCalendar
import app.leftover.domain.BillDayState
import app.leftover.domain.BillOnDay
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.LocalDate

/** This pay cycle as a calendar, each bill's icon on its day and a tick once it's paid. Tap a day to see what's on it. */
@Composable
fun BillCalendarCard(snapshot: Snapshot) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val cycle = snapshot.cycle
    val byDay = remember(snapshot) { BillCalendar.of(snapshot.bills, snapshot.ledger.emis, cycle, snapshot.today).groupBy { it.date } }
    if (byDay.isEmpty()) return
    var picked by rememberSaveable { mutableStateOf<Long?>(null) }

    Card(shape = Radius.xl, padding = PaddingValues(16.dp)) {
        Column(Modifier.animateContentSize(tween(Motion.ENTER_MS, easing = Motion.settle)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${UiFormat.dayMonth(cycle.start)} to ${UiFormat.dayMonth(cycle.end)}", style = Type.title, color = c.ink)
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, style = Type.smallBold, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
            BillCalendar.weeks(cycle).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    week.forEach { date ->
                        if (date == null) Box(Modifier.weight(1f))
                        else DayCell(date, byDay[date].orEmpty(), date == snapshot.today, picked == date.toEpochDay(), byDay.keys.count { it.isBefore(date) }, Modifier.weight(1f)) { picked = if (picked == date.toEpochDay()) null else date.toEpochDay() }
                    }
                }
            }
            picked?.let(LocalDate::ofEpochDay)?.let { date ->
                byDay[date].orEmpty().forEach { bill ->
                    Divider()
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BillPicture(bill.name, bill.icon, 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(bill.name, style = Type.bodyStrong, color = c.ink)
                            Text("${UiFormat.dayMonth(date)} · ${stateText(bill.state)}", style = Type.small, color = if (bill.state == BillDayState.LATE) c.emberText else c.muted)
                        }
                        Amount(bill.amount, hidden, Type.bodyExtra)
                    }
                }
            }
        }
    }
}

private fun stateText(state: BillDayState) = when (state) {
    BillDayState.PAID -> "Paid"
    BillDayState.PAST -> "Date passed"
    BillDayState.LATE -> "Not marked paid"
    BillDayState.DUE -> "Due"
}

@Composable
private fun DayCell(date: LocalDate, bills: List<BillOnDay>, isToday: Boolean, picked: Boolean, order: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = Leftover.colors
    val allPaid = bills.isNotEmpty() && bills.all { it.state == BillDayState.PAID }
    val late = bills.any { it.state == BillDayState.LATE }
    val description = "${UiFormat.dayMonth(date)}${if (isToday) ", today" else ""}: " + if (bills.isEmpty()) "no bills" else bills.joinToString { "${it.name}, ${stateText(it.state).lowercase()}" }
    Column(
        modifier.heightIn(min = 50.dp).clip(Radius.xs)
            .background(if (late) c.emberBg else if (bills.isNotEmpty()) (if (c.isDark) c.border else c.track) else Color.Transparent)
            .let { if (picked || isToday) it.border(if (picked) 2.dp else 1.dp, c.ink, Radius.xs) else it }
            .let { if (bills.isNotEmpty()) it.clickable(role = Role.Button, onClick = onClick) else it }
            .semantics(mergeDescendants = true) { contentDescription = description }.padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text("${date.dayOfMonth}", style = if (isToday) Type.smallBold else Type.small, color = if (late) c.emberText else if (isToday || bills.isNotEmpty()) c.ink else c.muted, modifier = Modifier.clearAndSetSemantics {})
        if (bills.isNotEmpty()) Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            when {
                allPaid -> Box(Modifier.land(order = order).size(20.dp).clip(Radius.pill).background(c.positive), contentAlignment = Alignment.Center) { Icon(LeftoverIcons.Check, null, tint = c.surface, modifier = Modifier.size(13.dp)) }
                bills.size > 1 -> Text("${bills.size}", style = Type.smallBold, color = c.ink, modifier = Modifier.clearAndSetSemantics {})
                Brands.find(bills.single().name) != null -> BrandTile(Brands.find(bills.single().name)!!, size = 20.dp)
                else -> Icon(LeftoverIcons.forKey(bills.single().icon), null, tint = if (late) c.emberText else c.ink, modifier = Modifier.size(18.dp))
            }
        }
    }
}
