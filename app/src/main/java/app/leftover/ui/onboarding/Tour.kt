package app.leftover.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.domain.Buddy
import app.leftover.domain.BuddyAct
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.BuddyShelves
import app.leftover.ui.components.BuddyStage
import app.leftover.ui.components.BuddyView
import app.leftover.ui.components.InkGround
import app.leftover.ui.components.InkTops
import app.leftover.ui.components.LButton
import app.leftover.ui.components.LabeledField
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.OnTop
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch

private class TourPage(val buddy: Buddy, val title: String, val text: String, val show: @Composable ColumnScope.(progress: () -> Float, life: () -> Float) -> Unit)

private val tour = listOf(
    TourPage(Buddy.DABBA, "See where it goes", "Everything you've spent, day by day. Below it is what's left until payday, once bills and savings are set aside.") { come, life -> SpentDemo(come, life) },
    TourPage(Buddy.CUTTING, "Add it in seconds", "Type it, say it, or share a payment screenshot. Leftover picks the category and the logo.") { come, life -> AddDemo(come, life) },
    TourPage(Buddy.GHADI, "Nothing sneaks up on you", "Rent, recharges and EMIs show up before they're due, and goals grow a little every payday.") { come, life -> ComingDemo(come, life) },
    TourPage(Buddy.NOTE, "Split without the chasing", "Leftover remembers who owes whom. Friends don't need the app: they scan a UPI QR and it's settled.") { come, life -> SplitDemo(come, life) },
    TourPage(Buddy.TIJORI, "Only you can see it", "Nobody else sees your money. Back it up yourself, or turn on Sync to have it on all your devices.") { come, life -> PrivateDemo(come, life) },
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
                // Once it has come in, the example plays through what it's about, over and over. Only the page you're on moves.
                val turn = if (still || !here) null else rememberInfiniteTransition("life").animateFloat(0f, 1f, infiniteRepeatable(tween(LIFE_MS, easing = LinearEasing), RepeatMode.Restart), "life")
                val life = { turn?.value ?: 0f }
                OnTop {
                    Box(Modifier.fillMaxSize()) {
                        // The example is a picture of the feature; the words under it say the same, so a screen reader gets those.
                        Column(
                            Modifier.align(Alignment.Center).widthIn(max = 468.dp).fillMaxWidth().padding(bottom = if (short) 100.dp else 134.dp).verticalScroll(rememberScrollState())
                                // Inside the scroll, so what moves isn't cut off at the example's own edge.
                                .padding(horizontal = 24.dp, vertical = if (short) 0.dp else 16.dp).clearAndSetSemantics {},
                            verticalArrangement = Arrangement.spacedBy(if (short) 10.dp else 14.dp),
                        ) { page.show(this, { come.value }, life) }
                        // Stands quietly on the sheet's edge, so the example is what moves. It slides at its own pace while pages turn.
                        BuddyView(
                            page.buddy, if (short) 88.dp else 118.dp,
                            Modifier.align(if (index % 2 == 0) Alignment.BottomEnd else Alignment.BottomStart).padding(horizontal = 24.dp).offset(y = if (short) 4.dp else 6.dp)
                                .graphicsLayer { translationX = ((index - pager.currentPage) - pager.currentPageOffsetFraction) * 90.dp.toPx() },
                            shadow = false, still = !here, act = BuddyAct.OWN, calm = true,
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
            Column(Modifier.fillMaxWidth().clip(Radius.xl).background(c.surface).padding(vertical = 16.dp, horizontal = 16.dp)) { BuddyStage(chosen, 102.dp) }
            LabeledField("Your name, if you like", name, "What should they call you?", { onName(it.take(24)) }, androidx.compose.ui.text.input.KeyboardType.Text, capitalize = true)
            BuddyShelves(chosen, onChoose)
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(12.dp))
        LButton("Continue", onNext)
    }
}
