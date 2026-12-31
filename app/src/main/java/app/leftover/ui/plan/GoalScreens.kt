package app.leftover.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.GoalEntity
import app.leftover.data.db.TxType
import app.leftover.domain.AccountTotals
import app.leftover.domain.EntryPictures
import app.leftover.domain.GoalEdit
import app.leftover.domain.GoalPace
import app.leftover.domain.GoalProgress
import app.leftover.domain.GoalStatus
import app.leftover.domain.KeypadInput
import app.leftover.domain.Money
import app.leftover.domain.YearTarget
import app.leftover.domain.rupees
import app.leftover.domain.setAside
import app.leftover.ui.Routes
import app.leftover.ui.UiFormat
import app.leftover.ui.add.DiscardSheet
import app.leftover.ui.components.Amount
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.EmojiText
import app.leftover.ui.components.FutureDateSheet
import app.leftover.ui.components.GridTile
import app.leftover.ui.components.GroupedAmount
import app.leftover.ui.components.HeroCard
import app.leftover.ui.components.HoldButton
import app.leftover.ui.components.IconTile
import app.leftover.ui.components.Keypad
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.PageFooter
import app.leftover.ui.components.PageHead
import app.leftover.ui.components.PictureTile
import app.leftover.ui.components.ProgressBar
import app.leftover.ui.components.RollingAmount
import app.leftover.ui.components.SectionLabel
import app.leftover.ui.components.SheetPage
import app.leftover.ui.components.SheetTitle
import app.leftover.ui.components.SheetWhile
import app.leftover.ui.components.TileGrid
import app.leftover.ui.components.TitledPage
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.components.drawable
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberGrow
import app.leftover.ui.theme.rise
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val monthYear = DateTimeFormatter.ofPattern("MMM yyyy")

internal fun progressOf(snapshot: Snapshot, goal: GoalEntity): GoalProgress {
    val saved = snapshot.ledger.goalSaved(goal.id)
    // With its set-aside off there's no pace to measure against a date.
    val by = goal.targetEpochDay?.takeIf { goal.autoSave }?.let(LocalDate::ofEpochDay)
    return GoalPace.progress(saved, goal.target, goal.setAside, by, snapshot.cycle.nextPayday)
}

private fun statusLine(goal: GoalEntity, progress: GoalProgress, hidden: Boolean): Pair<String, Boolean> = if (!goal.autoSave && progress.status != GoalStatus.DONE) "You add to it yourself" to true else when (progress.status) {
    GoalStatus.DONE -> "Reached!" to true
    GoalStatus.ON_TRACK -> "On track · ${progress.finishDate?.format(monthYear)}" to true
    GoalStatus.STEADY -> (progress.finishDate?.let { "At this pace · ${it.format(monthYear)}" } ?: "Nothing set aside yet") to true
    GoalStatus.BEHIND -> "${Money.display(progress.shortfallPerCycle, hidden)} per payday behind" to false
}

/** What you picked on the empty page, with a usual price to start from. */
private val firstGoals = listOf(Triple("Phone", "📱", 20000L), Triple("Trip", "✈️", 25000L), Triple("Bike", "🏍️", 90000L), Triple("Laptop", "💻", 60000L))

/** A goal's picture, from what it's called. */
@Composable
private fun GoalPicture(name: String, size: androidx.compose.ui.unit.Dp) {
    val emoji = remember(name) { drawable(EntryPictures.find(name)) ?: "🎯" }
    PictureTile(emoji, size = size)
}

@Composable
fun GoalsScreen(
    snapshot: Snapshot, onSelectTab: (String) -> Unit, onOpenGoal: (Long) -> Unit, onAddGoal: (String?) -> Unit, onUpdateGoal: (GoalEntity) -> Unit = {},
    onSetYearTarget: (Long, Int) -> Unit = { _, _ -> },
) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val ledger = snapshot.ledger
    val totalSaved = snapshot.goals.sumOf { ledger.goalSaved(it.id) }
    val reserved = ledger.leftToSpend.goalsTotal

    if (snapshot.goals.isEmpty()) {
        androidx.activity.compose.BackHandler { onSelectTab(Routes.PLAN) }
        TitledPage(
            "Saving for something?", { onSelectTab(Routes.PLAN) }, "Name it, price it, pick a date. Leftover works out each payday's share.",
            footer = { LButton("Set a goal", { onAddGoal(null) }) }, spacing = 30.dp,
        ) {
            app.leftover.ui.components.SavingScene(Modifier.align(Alignment.CenterHorizontally))
            TileGrid(firstGoals) { (label, emoji, _) -> GridTile(label, { onAddGoal(label) }, Modifier.weight(1f)) { EmojiText(emoji, 28.dp) } }
            YearTargetCard(snapshot, onSetYearTarget)
        }
        return
    }

    PlanScaffold(current = Routes.GOALS, onSelectTab = onSelectTab, action = { IconTile(LeftoverIcons.Plus, { onAddGoal(null) }, "New goal", filled = true) }, headline = {
        val c = Leftover.colors
        Text("Saved across ${UiFormat.count(snapshot.goals.size, "goal")}", style = Type.body, color = c.muted)
        RollingAmount(totalSaved, hidden, Type.display48, color = c.heroNumber)
        if (reserved > 0) Text("${Money.display(reserved, hidden)} still to set aside this month", style = Type.caption, color = c.muted)
    }) {
        app.leftover.domain.GoalsBehind.of(ledger).firstOrNull()?.let { behind -> BehindStrip(behind, hidden, behind.canRaise(snapshot.settings.usualIncome), onUpdateGoal) }
        snapshot.goals.forEach { goal ->
            val progress = progressOf(snapshot, goal)
            val (status, good) = statusLine(goal, progress, hidden)
            Card(shape = Radius.xl, modifier = Modifier.clickable(role = Role.Button) { onOpenGoal(goal.id) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GoalPicture(goal.name, 44.dp)
                        Text(goal.name, style = Type.title, color = c.ink, modifier = Modifier.weight(1f))
                        Text("${progress.percent}%", style = Type.bodyStrong, color = c.ink)
                    }
                    ProgressBar(progress.fraction, color = CategoryPalette.of(goal.cover), height = 10.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${Money.display(progress.saved, hidden)} of ${Money.display(progress.target, hidden)}", style = Type.caption, color = c.muted)
                        Text(status, style = Type.captionBold, color = if (good) c.positive else c.emberText)
                    }
                }
            }
        }

        val yearSet = snapshot.settings.yearTarget > 0
        if (yearSet) YearTargetCard(snapshot, onSetYearTarget)
        LButton("Set another goal", { onAddGoal(null) }, kind = ButtonKind.Outline, icon = LeftoverIcons.Plus, height = 52.dp)
        if (!yearSet) {
            app.leftover.ui.components.SectionLabel("Suggestions")
            YearTargetCard(snapshot, onSetYearTarget)
        }
    }
}

@Composable
fun GoalDetailScreen(
    snapshot: Snapshot,
    id: Long,
    onBack: () -> Unit,
    onUpdate: (GoalEntity) -> Unit,
    onMoveMoney: (GoalEntity, Long, Long, Boolean) -> Unit,
    onRemove: (GoalEntity, Long?) -> Unit,
) {
    val c = Leftover.colors
    val goal = snapshot.goals.firstOrNull { it.id == id }
    val hidden = snapshot.settings.hideBalances
    if (goal == null) {
        Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().padding(20.dp)) {
            BackButton(onBack)
            app.leftover.ui.components.SceneHint(app.leftover.domain.Scene.GONE, "This goal isn't here any more.")
        }
        return
    }
    val ledger = snapshot.ledger
    val progress = progressOf(snapshot, goal)
    var monthly by remember(goal.id, goal.perCycle) { mutableFloatStateOf((goal.perCycle / 100).toFloat()) }
    var moving by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var digits by rememberSaveable { mutableStateOf("") }

    val whatIf = GoalPace.progress(progress.saved, goal.target, rupees(monthly.toLong()), goal.targetEpochDay?.let(LocalDate::ofEpochDay), snapshot.cycle.nextPayday)
    val delta = rupees(monthly.toLong()) - goal.setAside
    val history = snapshot.transactions.filter { it.goalId == goal.id }.take(6)
    val mainAccount = snapshot.accounts.firstOrNull { it.includeInLeft && it.type != app.leftover.data.db.AccountType.CARD }

    val head: @Composable androidx.compose.foundation.layout.ColumnScope.(app.leftover.ui.theme.LeftoverColors) -> Unit = { c ->
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            BackButton(onBack)
            app.leftover.ui.components.TitleBuddy(app.leftover.domain.Scene.GOAL, buddy = remember(goal.name) { app.leftover.domain.Casting.forGoal(goal.name) })
            Text(
                "Edit", style = Type.captionBold, color = c.ink,
                modifier = Modifier.heightIn(min = 44.dp).clip(Radius.pill).border(1.dp, c.ink, Radius.pill).clickable(role = Role.Button) { editing = true }.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ProgressRing(progress.fraction, CategoryPalette.of(goal.cover))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(goal.name, style = Type.h1, color = c.ink)
                Text("${Money.display(progress.saved, hidden)} of ${Money.display(progress.target, hidden)}", style = Type.bodyStrong, color = c.ink)
                Text(statusLine(goal, progress, hidden).first, style = Type.caption, color = c.muted)
            }
        }
        val milestone = when {
            progress.fraction >= 1f -> "You did it. ${goal.name} is fully funded."
            progress.fraction >= 0.5f -> "Halfway there."
            else -> null
        }
        AnimatedVisibility(visible = milestone != null, enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
            Text(milestone.orEmpty(), style = Type.bodyExtra, color = c.ink, modifier = Modifier.clip(Radius.pill).background(c.surface.copy(alpha = 0.7f)).padding(horizontal = 14.dp, vertical = 8.dp))
        }
        }
    }
    if (moving != null) {
        app.leftover.ui.components.InkTops.Here()
        Box(Modifier.fillMaxSize()) {
            app.leftover.ui.components.InkGround()
            Column(Modifier.fillMaxSize()) {
            app.leftover.ui.theme.OnTop { Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 20.dp)) { head(Leftover.colors) } }
            val deposit = moving == true
            val movingPaise = KeypadInput.toPaise(digits)
            val tooMuch = !deposit && movingPaise > progress.saved
            Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.ground).padding(horizontal = 20.dp).padding(top = 22.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (deposit) "Add money to ${goal.name}" else "Take money out of ${goal.name}", style = Type.title, color = c.ink)
                app.leftover.ui.components.AmountDisplay(digits)
                Text(
                    if (deposit) "Comes from ${mainAccount?.name ?: "your account"} and stops counting toward Left to spend." else "Goes back to ${mainAccount?.name ?: "your account"} and counts toward Left to spend.",
                    style = Type.caption, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                if (tooMuch) {
                    Text("Only ${Money.display(progress.saved, hidden)} is saved here.", style = Type.captionBold, color = c.emberText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.weight(1f))
                Keypad({ digits = KeypadInput.press(digits, it) }, keyHeight = 48.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.imePadding().navigationBarsPadding()) {
                    LButton("Cancel", { moving = null; digits = "" }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline)
                    LButton(
                        if (deposit) "Add" else "Take out", modifier = Modifier.weight(1f), enabled = digits.isNotEmpty() && digits != "0" && mainAccount != null && !tooMuch,
                        onClick = { onMoveMoney(goal, KeypadInput.toPaise(digits), mainAccount!!.id, deposit); moving = null; digits = "" },
                    )
                }
            }
            }
        }
        return
    }

    app.leftover.ui.components.InkPage(
        onBack = onBack,
        pinned = { c ->
            Text(goal.name, style = Type.small, color = c.muted, maxLines = 1)
            Text("${Money.display(progress.saved, hidden)} of ${Money.display(progress.target, hidden)}", style = Type.title, color = c.heroNumber, maxLines = 1)
        },
        head = head, bottom = 24.dp, spacing = 14.dp,
        footer = {
            Row(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LButton("Take out", { moving = false }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, enabled = progress.saved > 0)
                LButton("Add money", { moving = true }, modifier = Modifier.weight(2f))
            }
        },
    ) {
            Card(shape = Radius.xl, padding = PaddingValues(18.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text("What if I save", style = Type.bodyExtra, color = c.ink)
                    Text("${Money.format(rupees(monthly.toLong()))} / payday", style = Type.h2, color = c.ink)
                }
                Slider(
                    value = monthly, onValueChange = { monthly = (it / 500f).toInt() * 500f }, valueRange = 500f..20000f,
                    colors = SliderDefaults.colors(thumbColor = c.chipSelected, activeTrackColor = c.chipSelected, inactiveTrackColor = c.track),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoBox("You'd get it by", whatIf.finishDate?.format(monthYear) ?: "—", c.surfaceAlt, c.ink, Modifier.weight(1f))
                    InfoBox("Left to spend impact", if (delta == 0L) "No change" else (if (delta > 0) "−" else "+") + Money.format(kotlin.math.abs(delta)) + "/month", c.surfaceAlt, c.ink, Modifier.weight(1f))
                }
                if (delta != 0L) {
                    Spacer(Modifier.height(10.dp))
                    LButton("Use ${Money.format(rupees(monthly.toLong()))} per payday", { onUpdate(goal.copy(perCycle = rupees(monthly.toLong()), autoSave = true)) }, height = 48.dp, kind = ButtonKind.Outline)
                }
            }
            Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                ToggleRow("Auto set-aside on payday", if (goal.autoSave) "${Money.display(goal.perCycle, hidden)} reserved every month" else "Off. Nothing is held back for it.", goal.autoSave, { onUpdate(goal.copy(autoSave = it)) })
            }
            GoalMonthsCard(remember(snapshot.transactions, goal.id) { app.leftover.domain.GoalMonths.of(snapshot.transactions, goal.id, snapshot.today) }, goal.target, hidden)
            if (progress.saved >= goal.target) Card { app.leftover.ui.components.SceneHint(app.leftover.domain.Scene.GOAL_REACHED, "Every rupee of it is set aside.", title = "You did it") }
            SectionLabel("History")
            Card(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
                if (history.isEmpty()) app.leftover.ui.components.SceneHint(app.leftover.domain.Scene.GOAL_JUST_SET, "No money moved yet. Add some to get started.", size = 82.dp, buddy = remember(goal.name) { app.leftover.domain.Casting.forGoal(goal.name) })
                history.forEachIndexed { index, tx ->
                    if (index > 0) Divider()
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(if (tx.type == TxType.GOAL_SAVE) "Added" else "Taken out", style = Type.bodyStrong, color = c.ink)
                            Text(UiFormat.pastDay(UiFormat.date(tx), snapshot.today), style = Type.small, color = c.muted)
                        }
                        Amount(if (tx.type == TxType.GOAL_SAVE) tx.amount else -tx.amount, hidden, Type.bodyExtra, color = if (tx.type == TxType.GOAL_SAVE) c.positive else c.ink, signed = true)
                    }
                }
            }
    }
    val backTo = mainAccount ?: snapshot.accounts.firstOrNull { it.type == AccountType.BANK || it.type == AccountType.CASH }
    EditGoalSheet(editing, goal, progress.saved, snapshot, backTo, onUpdate, { onRemove(goal, backTo?.id) }, { editing = false })
}

/**
 * What it's called, its price, its date and its colour, and a way to remove it. Nothing changes until Save. The calendar and
 * the last question take the sheet's place while they're open.
 */
@Composable
private fun EditGoalSheet(open: Boolean, goal: GoalEntity, saved: Long, snapshot: Snapshot, backTo: AccountEntity?, onSave: (GoalEntity) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    var name by rememberSaveable(open) { mutableStateOf(goal.name) }
    var price by rememberSaveable(open) { mutableStateOf((goal.target / 100).toString()) }
    var day by rememberSaveable(open) { mutableStateOf(goal.targetEpochDay) }
    var cover by rememberSaveable(open) { mutableStateOf(goal.cover) }
    var picking by rememberSaveable(open) { mutableStateOf(false) }
    var removing by rememberSaveable(open) { mutableStateOf(false) }
    val rupeesTyped = price.toLongOrNull() ?: 0L
    val date = day?.let(LocalDate::ofEpochDay)
    // An untouched price keeps any paise it had.
    val target = if (rupeesTyped == goal.target / 100) goal.target else rupees(rupeesTyped)
    val changed = GoalEdit.of(goal, name, target, date, cover, saved, snapshot.cycle.nextPayday)

    SheetWhile(open && !picking && !removing, onDismiss, "Edit goal") {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SheetTitle("Edit goal", onDismiss)
            LabeledField("Saving for", name, "New phone", { name = it.take(28) }, KeyboardType.Text, capitalize = true)
            LabeledField("Price", price, "20,000", { price = it.filter(Char::isDigit).trimStart('0').take(8) }, KeyboardType.Number, prefix = "₹")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("By when?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(date?.let(UiFormat::dayMonthYear) ?: "Pick a date", date != null, { picking = true })
                    Chip("No date", date == null, { day = null })
                }
                if (changed.perCycle != goal.perCycle) Text(
                    "${Money.format(changed.perCycle)} each payday from now on, instead of ${Money.format(goal.perCycle)}." + if (goal.autoSave) "" else " Its set-aside is off, so nothing is held back yet.",
                    style = Type.caption, color = c.muted,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Colour")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("sky", "lime", "lavender", "peach", "mint", "rose").forEach { key ->
                        Box(
                            Modifier.border(2.dp, if (cover == key) c.ink else Color.Transparent, Radius.md).clip(Radius.md).selectable(cover == key, role = Role.RadioButton) { cover = key }.padding(6.dp)
                                .semantics { contentDescription = "$key colour" },
                        ) { Box(Modifier.size(34.dp).clip(Radius.sm).background(CategoryPalette.of(key))) }
                    }
                }
            }
            LButton("Save", { onSave(changed); onDismiss() }, enabled = name.isNotBlank() && rupeesTyped > 0)
            // With money in it, where that goes is worth reading first.
            HoldButton("Hold to remove this goal", onHeld = { if (saved > 0) removing = true else { onDismiss(); onRemove() } }, onAsk = { removing = true })
        }
    }
    FutureDateSheet(open && picking, "By when?", date ?: snapshot.today.plusMonths(6), snapshot.today, onPick = { day = it.toEpochDay(); picking = false }, onDismiss = { picking = false })
    SheetWhile(open && removing, { removing = false }, "Remove ${goal.name}?") {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SheetTitle("Remove ${goal.name}?") { removing = false }
            Text(
                when {
                    saved <= 0 -> "Nothing is saved in it yet."
                    backTo == null -> "Add a bank or cash account first, so what you saved has somewhere to go."
                    else -> "The ${Money.display(saved, hidden)} saved in it goes back to ${backTo.name}. What you added before stays in your entries."
                },
                style = Type.body, color = c.muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LButton("Remove", { onDismiss(); onRemove() }, Modifier.weight(1f), ButtonKind.Outline, enabled = saved <= 0 || backTo != null, height = 52.dp)
                LButton("Keep it", { removing = false }, Modifier.weight(1f), height = 52.dp)
            }
        }
    }
}

@Composable
private fun InfoBox(label: String, value: String, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(Radius.md).background(background).padding(12.dp)) {
        Text(label, style = Type.smallBold, color = foreground.copy(alpha = 0.75f))
        Text(value, style = Type.title, color = foreground)
    }
}

@Composable
private fun ProgressRing(fraction: Float, color: Color) {
    val c = Leftover.colors
    Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(c.track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(color, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(fraction * 100).toInt()}%", style = Type.h1, color = c.ink)
            Text("saved", style = Type.smallBold, color = c.ink)
        }
    }
}

/** A new goal, one question at a time: what it is, what it costs, and by when. The last one draws what each payday adds up to. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddGoalScreen(snapshot: Snapshot, onClose: () -> Unit, onSave: (GoalEntity) -> Unit, startWith: String? = null) {
    val c = Leftover.colors
    val first = firstGoals.firstOrNull { it.first == startWith }
    var step by rememberSaveable { mutableIntStateOf(if (startWith.isNullOrBlank()) 0 else 1) }
    var name by rememberSaveable { mutableStateOf(startWith.orEmpty()) }
    var cover by rememberSaveable { mutableStateOf("sky") }
    var target by rememberSaveable { mutableStateOf(first?.third?.toString().orEmpty()) }
    var months by rememberSaveable { mutableIntStateOf(6) }
    var asking by rememberSaveable { mutableStateOf(false) }
    // "By when": a number of paydays, a day you picked, or no date at all.
    var pickedDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var undated by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }

    val price = target.toLongOrNull() ?: 0L
    val perCycle = ((price + months - 1) / months + 99) / 100 * 100
    val finish = pickedDay?.let(LocalDate::ofEpochDay) ?: GoalPace.finishDate(snapshot.cycle.nextPayday, months)
    val others = snapshot.goals.sumOf { it.perCycle / 100 }
    val usual = firstGoals.firstOrNull { it.first == name }?.third ?: FestivalFund.all.firstOrNull { it.name == name }?.target

    fun back() = when { step > 0 -> step--; name.isNotBlank() -> asking = true; else -> onClose() }
    fun pick(label: String, cost: Long, inMonths: Int = 6, colour: String = cover) { name = label; target = cost.toString(); months = inMonths; cover = colour }
    BackHandler(enabled = !asking) { back() }

    Box(Modifier.fillMaxSize()) {
        SheetPage({
            PageHead(listOf("What are you saving for?", "How much does it cost?", "By when?")[step], ::back, scene = app.leftover.domain.Scene.NEW_GOAL) {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp).semantics { contentDescription = "Step ${step + 1} of 3" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val c = Leftover.colors
                    repeat(3) { Box(Modifier.weight(1f).height(4.dp).clip(Radius.pill).background(if (it <= step) c.lime else c.track)) }
                }
            }
        }) {
            Column(Modifier.weight(1f).imePadding()) {
                key(step) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).rise().padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                        if (step > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GoalPicture(name, 32.dp)
                            Text(name.ifBlank { "New goal" } + if (step == 2) " · ${Money.format(rupees(price))}" else "", style = Type.bodyStrong, color = c.ink)
                        }
                        when (step) {
                            0 -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    GoalPicture(name, 52.dp)
                                    BigField(name, { name = it.take(28) }, "New phone", "Name", Type.h1, KeyboardType.Text, Modifier.weight(1f)) { if (name.isNotBlank()) step = 1 }
                                }
                                TileGrid(firstGoals) { (label, emoji, cost) -> GridTile(label, { pick(label, cost) }, Modifier.weight(1f)) { EmojiText(emoji, 28.dp) } }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SectionLabel("Or an occasion")
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FestivalFund.all.forEach { fund -> Chip(fund.name, name == fund.name, { pick(fund.name, fund.target, fund.months, fund.cover) }) }
                                    }
                                }
                            }
                            1 -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("₹", style = Type.display48, color = if (price > 0) c.ink else c.subtle)
                                    BigField(target, { target = it.filter(Char::isDigit).trimStart('0').take(8) }, "0", "Target", Type.display48, KeyboardType.Number, Modifier.weight(1f), focus = true) { if (price > 0) step = 2 }
                                }
                                Text(
                                    (if (usual != null && price == usual) "A usual price. Change it to yours. " else if (price >= 1_000) "${Money.format(rupees(price))}. " else "") + "Leftover never moves money, it only keeps track.",
                                    style = Type.caption, color = c.muted,
                                )
                            }
                            else -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(3 to "3 months", 6 to "6 months", 12 to "1 year", 24 to "2 years").forEach { (m, label) -> Chip(label, !undated && pickedDay == null && months == m, { months = m; pickedDay = null; undated = false }) }
                                    Chip(pickedDay?.let { UiFormat.dayMonthYear(LocalDate.ofEpochDay(it)) } ?: "Pick a date", pickedDay != null, { picking = true })
                                    Chip("No date", undated, { undated = true; pickedDay = null })
                                }
                                if (!undated && pickedDay == null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Or an exact number", style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
                                    IconTile(LeftoverIcons.Minus, { if (months > 1) months-- }, "One payday fewer")
                                    Text(UiFormat.count(months, "payday"), style = Type.bodyStrong, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 100.dp))
                                    IconTile(LeftoverIcons.Plus, { if (months < 60) months++ }, "One payday more")
                                }
                                if (undated) Text("Nothing is set aside for you. Add money whenever you have some to spare, and give it a date any time.", style = Type.body, color = c.muted)
                                else GoalClimb(perCycle, price, months, snapshot.cycle.nextPayday, finish, name)
                                if (!undated) Text(
                                    "Your Left to spend will be ${Money.format(rupees(perCycle))} lower each month, starting with this one. " +
                                        if (others in 1 until perCycle) "That's more than your other goals combined, so consider a later date." else if (others > 0) "Your other goals stay on track." else "You can change this any time.",
                                    style = Type.caption, color = c.muted,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SectionLabel("Colour")
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("sky", "lime", "lavender", "peach", "mint", "rose").forEach { key ->
                                            Box(
                                                Modifier.border(2.dp, if (cover == key) c.ink else Color.Transparent, Radius.md).clip(Radius.md).selectable(cover == key, role = Role.RadioButton) { cover = key }.padding(6.dp)
                                                    .semantics { contentDescription = "$key colour" },
                                            ) { Box(Modifier.size(34.dp).clip(Radius.sm).background(CategoryPalette.of(key))) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                PageFooter {
                    if (step < 2) LButton("Continue", { step++ }, enabled = if (step == 0) name.isNotBlank() else price > 0)
                    else LButton("Start goal", enabled = price > 0, onClick = {
                        onSave(GoalEntity(name = name.trim().ifBlank { "New goal" }, target = rupees(price), perCycle = if (undated) 0L else rupees(perCycle), cover = cover, targetEpochDay = if (undated) null else finish.toEpochDay()))
                        onClose()
                    })
                }
            }
        }
        app.leftover.ui.components.FutureDateSheet(picking, "By when?", finish, snapshot.today, onPick = { day ->
            pickedDay = day.toEpochDay(); undated = false; picking = false
            months = GoalPace.paydaysUntil(snapshot.cycle.nextPayday, day).coerceIn(1, 60)
        }, onDismiss = { picking = false })
        DiscardSheet(asking, onKeep = { asking = false }, onDiscard = onClose)
    }
}

/** One large answer to type, with nothing round it but a line. */
@Composable
private fun BigField(value: String, onChange: (String) -> Unit, hint: String, label: String, style: androidx.compose.ui.text.TextStyle, keyboard: KeyboardType, modifier: Modifier, focus: Boolean = false, onDone: () -> Unit) {
    val c = Leftover.colors
    val asked = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { asked.requestFocus() }
    Column(modifier) {
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, style = style, color = c.subtle, modifier = Modifier.clearAndSetSemantics {})
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().focusRequester(asked).semantics { contentDescription = label }, textStyle = style.copy(color = c.ink), singleLine = true, cursorBrush = SolidColor(c.limeDeep),
                visualTransformation = if (keyboard == KeyboardType.Number) GroupedAmount else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next, capitalization = KeyboardCapitalization.Sentences), keyboardActions = KeyboardActions(onNext = { onDone() }),
            )
        }
        Divider()
    }
}

/** Each payday's share stacking up to the price, with the goal waiting at the top. */
@Composable
private fun GoalClimb(perCycle: Long, price: Long, months: Int, from: LocalDate, to: LocalDate, name: String) = HeroCard(padding = PaddingValues(20.dp)) { c ->
    val drawn = rememberGrow()
    Text(Money.format(rupees(perCycle)), style = Type.display36, color = c.heroNumber)
    Text(if (months == 1) "on your next payday" else "each payday, for $months paydays", style = Type.body, color = c.muted)
    Box(Modifier.padding(top = 12.dp).semantics { contentDescription = "${Money.format(rupees(price))} by ${UiFormat.dayMonthYear(to)}" }) {
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val bars = months.coerceAtMost(12)
            val slot = size.width / bars; val gap = if (bars > 1) 4.dp.toPx() else 0f; val room = size.height - 54.dp.toPx()
            repeat(bars) { i ->
                val h = room * (i + 1) / bars * Motion.barProgress(drawn.value, i, bars)
                drawRoundRect(if (i == 0) c.lime else c.ink.copy(alpha = 0.26f), Offset(slot * i + gap / 2, size.height - h), Size(slot - gap, h), CornerRadius(5.dp.toPx()))
            }
            drawLine(c.muted, Offset(0f, 54.dp.toPx()), Offset(size.width, 54.dp.toPx()), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
        }
        Box(Modifier.align(Alignment.TopEnd)) { GoalPicture(name, 44.dp) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(UiFormat.dayMonth(from), style = Type.small, color = c.muted)
        Text(UiFormat.dayMonthYear(to), style = Type.smallBold, color = c.ink)
    }
}

/** One number for the whole year: what you'd like your accounts to hold on 31 December, and what that takes each month. */
@Composable
private fun YearTargetCard(snapshot: Snapshot, onSet: (Long, Int) -> Unit) {
    val c = Leftover.colors
    val s = snapshot.settings
    val hidden = s.hideBalances
    val ledger = snapshot.ledger
    var editing by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    val have = remember(ledger) { AccountTotals.of(snapshot.accounts, ledger::balance, 0).have }
    val current = YearTarget(s.yearTargetYear, s.yearTarget, have, snapshot.today).takeIf { it.target > 0 && !it.over }
    val year = current?.year ?: YearTarget.yearFor(snapshot.today)
    fun toggle() {
        editing = !editing
        typed = current?.let { (it.target / 100).toString() }.orEmpty()
    }
    // The whole card opens it, not just the button.
    Card(Modifier.clip(Radius.xl).clickable(enabled = !editing, role = Role.Button, onClick = ::toggle), shape = Radius.xl, padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (current == null) "Set a target for $year" else "Your target for $year", style = Type.bodyExtra, color = c.ink)
                Text(
                    when {
                        current == null -> "Choose what you'd like in your accounts, all together, on 31 Dec."
                        current.reached -> "You have ${Money.display(have, hidden)} of ${Money.display(current.target, hidden)}. You're there."
                        else -> "${Money.display(have, hidden)} of ${Money.display(current.target, hidden)}. ${Money.display(current.perMonth, hidden)} more each month gets you there by 31 Dec."
                    },
                    style = Type.caption, color = c.muted,
                )
            }
            IconTile(if (editing) LeftoverIcons.Close else if (current == null) LeftoverIcons.Plus else LeftoverIcons.Pencil, ::toggle, if (editing) "Close" else if (current == null) "Set a target for $year" else "Change the target")
        }
        if (current != null && !editing) ProgressBar(current.fraction, Modifier.padding(top = 14.dp), height = 10.dp)
        if (editing) {
            LabeledField("In your accounts on 31 Dec", typed, "100000", { typed = it.filter(Char::isDigit).trimStart('0').take(9) }, KeyboardType.Number, Modifier.padding(top = 16.dp), prefix = "₹")
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (current != null) LButton("Remove", { onSet(0, 0); editing = false }, Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                LButton("Save target", { onSet(rupees(typed.toLong()), year); editing = false }, Modifier.weight(1f), enabled = typed.isNotEmpty(), height = 48.dp)
            }
        }
    }
}

/** Ready-made goals for the occasions that quietly cost a lot. The amount and months are only a starting point. */
data class FestivalFund(val name: String, val cover: String, val target: Long, val months: Int) {
    companion object {
        val all = listOf(
            FestivalFund("Diwali", "peach", 10000L, 3),
            FestivalFund("Eid", "mint", 10000L, 3),
            FestivalFund("Raksha Bandhan", "rose", 5000L, 2),
            FestivalFund("Wedding season", "lavender", 20000L, 4),
            FestivalFund("Birthday gifts", "sky", 5000L, 2),
        )
    }
}

/**
 * The goal furthest behind its date, and two ways to catch up: set aside more each payday, or move the date to when
 * the current saving gets there. One tap each.
 */
@Composable
private fun BehindStrip(behind: app.leftover.domain.BehindGoal, hidden: Boolean, canRaise: Boolean, onUpdateGoal: (GoalEntity) -> Unit) {
    val c = Leftover.colors
    val goal = behind.goal
    val monthYear = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.ENGLISH)
    val target = goal.targetEpochDay?.let(LocalDate::ofEpochDay)
    Column(Modifier.fillMaxWidth().clip(Radius.lg).background(c.emberBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${goal.name} is behind", style = Type.bodyExtra, color = c.emberText)
        Text(
            if (hidden) "At the current saving it won't reach its date${target?.let { " of ${it.format(monthYear)}" }.orEmpty()}."
            else "${Money.format(behind.progress.shortfallPerCycle)} more each payday gets it there by ${target?.format(monthYear) ?: "its date"}" +
                (behind.newDate?.let { ". At ${Money.format(goal.perCycle)} it lands in ${it.format(monthYear)}." } ?: "."),
            style = Type.caption, color = c.emberText,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canRaise) LButton(
                if (hidden) "Save enough each payday" else "Save ${Money.format(behind.raiseTo)} a payday", { onUpdateGoal(goal.copy(perCycle = behind.raiseTo)) },
                modifier = Modifier.weight(1f), kind = ButtonKind.Primary, height = 44.dp,
            )
            behind.newDate?.let { date ->
                LButton("Move to ${date.format(monthYear)}", { onUpdateGoal(goal.copy(targetEpochDay = date.toEpochDay())) }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 44.dp)
            }
        }
    }
}
