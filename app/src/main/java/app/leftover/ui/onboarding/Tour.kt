package app.leftover.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.domain.Buddy
import app.leftover.domain.Mood
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.BuddyShelves
import app.leftover.ui.components.BuddyStage
import app.leftover.ui.components.BuddyView
import app.leftover.ui.components.InkGround
import app.leftover.ui.components.InkTops
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.components.PictureTile
import app.leftover.ui.components.ProgressBar
import app.leftover.ui.plan.BillPicture
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.OnTop
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch

private class TourPage(val buddy: Buddy, val title: String, val text: String, val show: @Composable ColumnScope.(progress: () -> Float) -> Unit)

private val tour = listOf(
    TourPage(Buddy.DABBA, "Know what's really left", "Your balance isn't what you can spend. Leftover sets aside bills and savings first, and shows what's left until payday.") { LeftDemo(it) },
    TourPage(Buddy.CUTTING, "Add it in seconds", "Type it, say it, or share a payment screenshot. Leftover picks the category and the logo.") { AddDemo(it) },
    TourPage(Buddy.GHADI, "Nothing sneaks up on you", "Rent, recharges and EMIs show up before they're due, and goals grow a little every payday.") { ComingDemo(it) },
    TourPage(Buddy.NOTE, "Split without the chasing", "Leftover remembers who owes whom. Friends don't need the app: they scan a UPI QR and it's settled.") { SplitDemo(it) },
    TourPage(Buddy.TIJORI, "It stays on this phone", "Leftover can't go online, so nobody else sees your money. Back it up yourself whenever you like.") { PrivateDemo(it) },
)

/** What Leftover does, one page each, with one of the characters showing it. Opens on the first run and again from Settings. */
@Composable
fun TourScreen(onBack: () -> Unit, onDone: () -> Unit, doneLabel: String = "Let's set it up") {
    InkTops.Here()
    val pager = rememberPagerState { tour.size }
    val scope = rememberCoroutineScope()
    val still = rememberReduceMotion()
    val short = LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale < 700
    val last = pager.currentPage == tour.lastIndex
    fun go(page: Int) { scope.launch { if (still) pager.scrollToPage(page) else pager.animateScrollToPage(page, animationSpec = tween(420, easing = Motion.settle)) } }
    androidx.activity.compose.BackHandler { if (pager.currentPage == 0) onBack() else go(pager.currentPage - 1) }

    Box(Modifier.fillMaxSize()) {
        InkGround()
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            OnTop {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    BackButton({ if (pager.currentPage == 0) onBack() else go(pager.currentPage - 1) })
                    if (!last) Box(Modifier.heightIn(min = 44.dp).clip(Radius.pill).clickable(role = Role.Button, onClick = onDone).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text("Skip", style = Type.bodyStrong, color = Leftover.colors.muted)
                    }
                }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { index ->
                val page = tour[index]
                val come = remember { Animatable(if (still) 1f else 0f) }
                val here = pager.currentPage == index
                LaunchedEffect(here) { if (here && come.value < 1f) come.animateTo(1f, tween(1_300, easing = Motion.settle)) }
                OnTop {
                    Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                        // The example is a picture of the feature; the words under it say the same, so a screen reader gets those.
                        Column(
                            Modifier.align(Alignment.Center).widthIn(max = 420.dp).fillMaxWidth().padding(bottom = if (short) 100.dp else 150.dp).verticalScroll(rememberScrollState()).clearAndSetSemantics {},
                            verticalArrangement = Arrangement.spacedBy(if (short) 10.dp else 14.dp),
                        ) { page.show(this) { come.value } }
                        // Stands on the sheet's edge, and slides at its own pace while pages turn.
                        BuddyView(
                            page.buddy, if (short) 108.dp else 164.dp,
                            Modifier.align(if (index % 2 == 0) Alignment.BottomEnd else Alignment.BottomStart).offset(y = if (short) 5.dp else 8.dp)
                                .graphicsLayer { translationX = ((index - pager.currentPage) - pager.currentPageOffsetFraction) * 90.dp.toPx() },
                            if (index == tour.lastIndex) Mood.CALM else Mood.HAPPY, shadow = false,
                        )
                    }
                }
            }
            val c = Leftover.colors
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.ground).navigationBarsPadding().padding(horizontal = 24.dp).padding(top = 26.dp, bottom = 16.dp)) {
                AnimatedContent(
                    pager.currentPage, Modifier.fillMaxWidth(), label = "words",
                    transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(Motion.ENTER_MS, easing = Motion.settle)) { it / 6 }) togetherWith fadeOut(tween(110)) },
                ) { index ->
                    Column(Modifier.heightIn(min = if (short) 104.dp else 128.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tour[index].title, style = Type.h1, color = c.ink, modifier = Modifier.semantics { heading() })
                        Text(tour[index].text, style = Type.body, color = c.muted)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Page ${pager.currentPage + 1} of ${tour.size}" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tour.indices.forEach { i ->
                            val w by animateDpAsState(if (i == pager.currentPage) 24.dp else 8.dp, tween(Motion.ENTER_MS, easing = Motion.settle), label = "dot")
                            Box(Modifier.size(w, 8.dp).clip(Radius.pill).background(if (i == pager.currentPage) c.ink else c.border))
                        }
                    }
                    LButton(if (last) doneLabel else "Next", { if (last) onDone() else go(pager.currentPage + 1) }, Modifier.width(if (last) 190.dp else 130.dp))
                }
            }
        }
    }
}

/** How far the [i]th of a page's parts has come in, as the whole page goes from 0 to 1. */
private fun part(whole: Float, i: Int): Float = ((whole - i * 0.16f) / 0.36f).coerceIn(0f, 1f)

private fun Modifier.comes(progress: () -> Float, i: Int): Modifier = graphicsLayer { val p = part(progress(), i); alpha = p; translationY = (1f - p) * 18.dp.toPx() }

@Composable
private fun Glass(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = Leftover.colors
    Row(modifier.fillMaxWidth().clip(Radius.lg).background(c.ink.copy(alpha = 0.08f)).heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

@Composable
private fun DemoRow(title: String, sub: String?, value: String, modifier: Modifier, picture: @Composable () -> Unit) = Glass(modifier) {
    val c = Leftover.colors
    picture()
    Column(Modifier.weight(1f)) {
        Text(title, style = Type.bodyStrong, color = c.ink)
        if (sub != null) Text(sub, style = Type.small, color = c.muted)
    }
    Text(value, style = Type.bodyExtra, color = c.ink)
}

@Composable
private fun LeftDemo(progress: () -> Float) {
    val c = Leftover.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Triple("In your accounts", "₹45,000", LeftoverIcons.Bank), Triple("Rent and bills", "− ₹12,600", LeftoverIcons.Home), Triple("For your goals", "− ₹3,000", LeftoverIcons.Target)).forEachIndexed { i, (name, value, icon) ->
            Row(Modifier.comes(progress, i).fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, null, tint = c.muted, modifier = Modifier.size(20.dp))
                Text(name, style = Type.body, color = c.muted, modifier = Modifier.weight(1f))
                Text(value, style = Type.bodyExtra, color = c.ink)
            }
        }
        Box(Modifier.comes(progress, 3).fillMaxWidth().height(1.dp).background(c.ink.copy(alpha = 0.18f)))
        Column(Modifier.comes(progress, 4)) {
            Text("Left to spend", style = Type.body, color = c.muted)
            Text("₹29,400", style = Type.display48, color = c.heroNumber)
        }
    }
}

@Composable
private fun AddDemo(progress: () -> Float) {
    val c = Leftover.colors
    Row(
        Modifier.comes(progress, 0).clip(RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)).background(c.lime).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LeftoverIcons.Mic, null, tint = c.onLime, modifier = Modifier.size(20.dp))
        Text("Chai 20 and Uber 180", style = Type.title, color = c.onLime)
    }
    Spacer(Modifier.height(2.dp))
    DemoRow("Chai", "Coffee", "₹20", Modifier.comes(progress, 2)) { PictureTile("☕", colorKey = "peach") }
    DemoRow("Uber", "Transport", "₹180", Modifier.comes(progress, 3)) { BillPicture("Uber", "transport", 40.dp) }
}

@Composable
private fun ComingDemo(progress: () -> Float) {
    val c = Leftover.colors
    DemoRow("Rent", "In 3 days", "₹9,000", Modifier.comes(progress, 0)) { BillPicture("Rent", "home", 40.dp) }
    DemoRow("Netflix", "In 4 days", "₹499", Modifier.comes(progress, 1)) { BillPicture("Netflix", "tv", 40.dp) }
    Glass(Modifier.comes(progress, 2)) {
        PictureTile("🏖️", colorKey = "sky")
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("Goa trip", style = Type.bodyStrong, color = c.ink)
                Text("₹18,000 of ₹30,000", style = Type.small, color = c.muted)
            }
            ProgressBar(0.6f, color = c.heroNumber, track = c.ink.copy(alpha = 0.16f))
        }
    }
}

@Composable
private fun SplitDemo(progress: () -> Float) {
    DemoRow("Dinner", "You paid, for 3 people", "₹1,200", Modifier.comes(progress, 0)) { PictureTile("🍜", colorKey = "peach") }
    listOf("Aarav" to "sky", "Meera" to "lavender").forEachIndexed { i, (name, tint) ->
        DemoRow(name, "owes you", "₹400", Modifier.comes(progress, i + 1)) { PictureTile(name.take(1), colorKey = tint) }
    }
}

@Composable
private fun PrivateDemo(progress: () -> Float) {
    val c = Leftover.colors
    val facts: List<Pair<ImageVector, String>> = listOf(
        LeftoverIcons.Shield to "No internet permission at all", LeftoverIcons.Person to "No account, no bank login", LeftoverIcons.EyeOff to "No ads, nothing tracked", LeftoverIcons.Lock to "Opens with your fingerprint, if you like",
    )
    facts.forEachIndexed { i, (icon, text) ->
        Row(Modifier.comes(progress, i).fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(40.dp).clip(Radius.sm).background(c.ink.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = c.heroNumber, modifier = Modifier.size(20.dp)) }
            Text(text, style = Type.bodyStrong, color = c.ink)
        }
    }
}

/** Your name, if you want to give it, and who keeps you company. */
@Composable
fun CompanyScreen(name: String, onName: (String) -> Unit, chosen: Buddy?, onChoose: (Buddy?) -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    val c = Leftover.colors
    OnboardingFrame(step = 1, onBack = onBack, onSkip = onNext) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).imePadding().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Who keeps you company?", style = Type.h1, color = c.ink, modifier = Modifier.semantics { heading() })
                Text("They peek in now and then and sit with you on empty pages. Change them any time in Settings.", style = Type.body, color = c.muted)
            }
            Column(Modifier.fillMaxWidth().clip(Radius.xl).background(c.surface).padding(vertical = 16.dp, horizontal = 16.dp)) { BuddyStage(chosen, 120.dp) }
            LabeledField("Your name, if you like", name, "What should they call you?", { onName(it.take(24)) }, androidx.compose.ui.text.input.KeyboardType.Text, capitalize = true)
            BuddyShelves(chosen, onChoose)
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(12.dp))
        LButton("Continue", onNext)
    }
}
