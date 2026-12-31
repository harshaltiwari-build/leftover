package app.leftover.ui.split

import app.leftover.ui.components.RollingAmount
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import app.leftover.domain.Money
import app.leftover.domain.toLocalDate
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.ui.UiFormat
import app.leftover.ui.components.Amount
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.ListRow
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.components.Travels
import app.leftover.ui.components.travels
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import kotlin.math.abs

/** The People tab: who owes whom at a glance, with every friend and group one tap away. */
@Composable
fun SplitScreen(
    snapshot: Snapshot,
    onSplitBill: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    onOpenGroup: (Long) -> Unit,
    onAddPerson: () -> Unit,
    onAddGroup: () -> Unit,
    onStopRepeat: (Long) -> Unit,
) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val book = snapshot.shared
    val people = book.people.sortedByDescending { abs(book.balanceWith(it.id)) }

    // Nobody added yet: the page says what it's for, with a dinner to try it on.
    val fresh = people.isEmpty() && book.groups.isEmpty()
        val owed = book.owedToYou
        val owing = book.youOwe
        // One headline: whichever side is bigger. The other side goes in the line under it.
        val up = owed >= owing
        val owedBy = book.balances.values.count { it > 0 }
        val owedTo = book.balances.values.count { it < 0 }
    app.leftover.ui.components.InkPage(
        peek = true, end = "That's everyone", scene = app.leftover.domain.Scene.PEOPLE,
        pinned = { c ->
            if (fresh) Text("People", style = Type.title, color = c.ink, modifier = Modifier.travels(Travels.LABEL))
            else { Text(if (up) "You're owed" else "You owe", style = Type.small, color = c.muted, modifier = Modifier.travels(Travels.LABEL)); Amount(if (up) owed else owing, hidden, Type.h2, Modifier.travels(Travels.NUMBER), color = c.heroNumber) }
        },
        head = { c ->
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { app.leftover.ui.components.InkTitle("People", travels = fresh) }; /* The three friends below are company enough. */ if (!fresh) app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.PEOPLE) }
            if (!fresh) Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (up) "You're owed" else "You owe", style = Type.body, color = c.muted, modifier = Modifier.travels(Travels.LABEL))
            RollingAmount(if (up) owed else owing, hidden, Type.display48, color = c.heroNumber)
            Text(
                when {
                    owed == 0L && owing == 0L -> "Everyone is settled up"
                    up && owing > 0 -> "And you owe ${Money.display(owing, hidden)} to ${UiFormat.count(owedTo, "person", "people")}"
                    up -> "By ${UiFormat.count(owedBy, "person", "people")}. Not counted in Left to spend until it arrives."
                    owed > 0 -> "And ${Money.display(owed, hidden)} is coming back from ${UiFormat.count(owedBy, "person", "people")}"
                    else -> "To ${UiFormat.count(owedTo, "person", "people")}"
                },
                style = Type.caption, color = c.muted,
            )
            }
        },
    ) {
            if (fresh) SplitIntro()
            LButton("Split a bill", onSplitBill, icon = LeftoverIcons.Plus)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionHeader("Friends", "Add friend", onAddPerson)
                if (people.isEmpty()) {
                    Text("Add the people you share costs with. Nobody else sees them.", style = Type.caption, color = c.muted)
                } else {
                    Column {
                        people.forEachIndexed { index, person ->
                            if (index > 0) Divider(Modifier.padding(start = 52.dp))
                            val balance = book.balanceWith(person.id)
                            ListRow(inset = 0.dp,
                                onClick = { onOpenPerson(person.id) },
                                leading = { PersonAvatar(person, size = 40.dp) },
                                title = person.name,
                                subtitle = balanceCaption(balance),
                                trailing = { if (balance != 0L) Amount(abs(balance), hidden, Type.bodyExtra, color = if (balance > 0) c.positive else c.emberText) },
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionHeader("Groups", "New group", onAddGroup)
                var showArchived by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                val archivedCount = book.groups.count { it.archived }
                val liveGroups = book.groups.filter { showArchived || !it.archived }
                if (liveGroups.isEmpty()) {
                    Text("Flatmates, a trip or an event: put people together to see one total and the fewest payments to settle.", style = Type.caption, color = c.muted)
                } else {
                    Column {
                        liveGroups.forEachIndexed { index, group ->
                            if (index > 0) Divider(Modifier.padding(start = 52.dp))
                            val summary = book.summary(group.id)
                            ListRow(inset = 0.dp,
                                onClick = { onOpenGroup(group.id) },
                                leading = {
                                    Icon(group.kind.icon(), null, tint = c.ink, modifier = Modifier.size(40.dp).clip(Radius.sm).background(c.track).padding(10.dp))
                                },
                                title = group.name + if (group.archived) " · archived" else "",
                                subtitle = (if (group.startEpochDay != null && group.endEpochDay != null) app.leftover.domain.TripDates.describe(java.time.LocalDate.ofEpochDay(group.startEpochDay), java.time.LocalDate.ofEpochDay(group.endEpochDay), snapshot.today) else group.kind.label()) + " · ${book.groupMembers(group.id).size + 1} people",
                                trailing = { Amount(summary?.total ?: 0, hidden, Type.bodyExtra) },
                            )
                        }
                    }
                }
                if (archivedCount > 0) {
                    Text(
                        if (showArchived) "Hide archived groups" else "Show $archivedCount archived ${if (archivedCount == 1) "group" else "groups"}",
                        style = Type.captionBold, color = c.muted,
                        modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { showArchived = !showArchived }.padding(vertical = 8.dp),
                    )
                }
            }

            val recent = (book.expenses.map { Triple(it.occurredAt, it.title, if (it.paidBy == app.leftover.domain.ME) "You paid ${Money.display(it.total, hidden)}" else "${book.person(it.paidBy)?.name ?: "A friend"} paid ${Money.display(it.total, hidden)}") } +
                book.settlements.map { s -> Triple(s.occurredAt, if (s.direction == app.leftover.data.db.SettleDirection.THEY_PAID) "${book.person(s.personId)?.name ?: "A friend"} paid you back" else "You paid ${book.person(s.personId)?.name ?: "a friend"} back", Money.display(s.amount, hidden)) })
                .sortedByDescending { it.first }.take(5)
            if (recent.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionLabel("Recent")
                    Column {
                        recent.forEachIndexed { index, (at, title, detail) ->
                            if (index > 0) Divider()
                            ListRow(inset = 0.dp, title = title, subtitle = "$detail · ${UiFormat.pastDay(at.toLocalDate(), snapshot.today)}")
                        }
                    }
                }
            }

            if (snapshot.recurring.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionLabel("Repeating bills")
                    Column {
                        snapshot.recurring.forEachIndexed { index, rule ->
                            if (index > 0) Divider(Modifier.padding(start = 52.dp))
                            ListRow(inset = 0.dp,
                                leading = { Icon(LeftoverIcons.Repeat, null, tint = c.ink, modifier = Modifier.size(40.dp).clip(Radius.sm).background(c.track).padding(10.dp)) },
                                title = rule.title,
                                subtitle = "Next on ${UiFormat.dayMonth(app.leftover.domain.RecurringSplits.next(rule, snapshot.today))} · ${rule.participantIds.size + if (rule.includesMe) 1 else 0} people",
                                trailing = {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Amount(rule.total, hidden, Type.bodyExtra)
                                        Text(
                                            "Stop", style = Type.captionBold, color = c.emberText,
                                            modifier = Modifier.heightIn(min = 44.dp).clip(Radius.sm).clickable(role = Role.Button) { onStopRepeat(rule.id) }.padding(horizontal = 8.dp, vertical = 12.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                    Text("Each one is added by itself on its day. Stopping keeps what was already added.", style = Type.small, color = c.muted)
                }
            }
    }
}

/** A section label on the left and a small action on the right, centred on one line. */
@Composable
private fun SectionHeader(title: String, action: String, onAction: () -> Unit) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(title)
        Row(
            Modifier.heightIn(min = 44.dp).clip(Radius.sm).clickable(role = Role.Button, onClick = onAction).padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(LeftoverIcons.Plus, null, tint = c.ink, modifier = Modifier.size(14.dp))
            Text(action, style = Type.captionBold, color = c.ink)
        }
    }
}
