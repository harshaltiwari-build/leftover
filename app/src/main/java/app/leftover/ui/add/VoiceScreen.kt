package app.leftover.ui.add

import app.leftover.data.db.canSpend
import kotlin.math.sin
import kotlin.math.PI
import app.leftover.ui.theme.rise
import app.leftover.ui.theme.pressScale
import app.leftover.ui.components.IconTile
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.Canvas
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.AnimatedContent
import app.leftover.ui.theme.rememberReduceMotion
import app.leftover.ui.theme.Motion
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.leftover.data.Snapshot
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.EntryKind
import app.leftover.domain.Money
import app.leftover.domain.ParsedEntry
import app.leftover.domain.SpokenFixes
import app.leftover.domain.VoiceParser
import app.leftover.domain.rupees
import app.leftover.ui.components.BackButton
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Chip
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.SectionLabel
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import app.leftover.ui.components.sheet
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Say or type an entry, or several in one go, check what Leftover understood, then save. Nothing is saved without the review step,
 * and fields it couldn't find are left for you to fill in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceScreen(snapshot: Snapshot, onClose: () -> Unit, onUndo: (List<Long>) -> Unit, onSave: (List<TransactionEntity>, (List<Long>) -> Unit) -> Unit) {
    val c = Leftover.colors
    val context = LocalContext.current
    var heard by rememberSaveable { mutableStateOf<String?>(null) }
    var typed by rememberSaveable { mutableStateOf("") }

    var drafts by rememberSaveable { mutableStateOf<ArrayList<SpokenDraft>?>(null) }
    // What a spoken correction did, or why it couldn't.
    var note by rememberSaveable { mutableStateOf<String?>(null) }

    val accounts = snapshot.accounts.filter { it.type.canSpend && !it.archived }
    fun understand(text: String) = VoiceParser.parseAll(text, snapshot.categories, accounts).mapTo(ArrayList()) { SpokenDraft.of(it, snapshot) }
    fun apply(text: String) {
        heard = text
        drafts = understand(text)
        note = null
    }
    /** While there's something to review, speaking corrects it instead of starting over. */
    fun correct(text: String) {
        val now = drafts ?: return apply(text)
        val fix = SpokenFixes.parse(text, now.map { d -> SpokenFixes.Entry(d.title, snapshot.categories.firstOrNull { it.id == d.categoryId }?.name) }, snapshot.categories, accounts)
        if (fix == null) note = "Heard “$text”, but not what to change. Try ${if (now.size > 1) "“entry two, 150”" else "“make it 150”"} or “cash”."
        else fix.applyTo(now, snapshot).let { (changed, said) -> drafts = ArrayList(changed); note = said }
    }
    fun startOver() { heard = null; typed = ""; drafts = null; note = null }

    // What's been saved since this page opened, newest first. The page stays for the next thing you remember.
    var saved by rememberSaveable { mutableStateOf(ArrayList<SavedSay>()) }
    var lastHeard by rememberSaveable { mutableStateOf("") }
    var asking by rememberSaveable { mutableStateOf(false) }
    val unsaved = drafts?.any { it.keep && it.amount > 0 } == true
    fun leave() { if (unsaved) asking = true else onClose() }
    BackHandler(enabled = unsaved && !asking) { asking = true }

    val language = snapshot.settings.voiceLanguage
    val speech = remember(language) { SpeechController(context, language) { correct(it) } }
    DisposableEffect(Unit) { onDispose { speech.destroy() } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) speech.start() else speech.permissionDenied() }
    fun startListening() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) speech.start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    app.leftover.ui.components.InkTops.Here()
    Box(Modifier.fillMaxSize()) {
    app.leftover.ui.components.InkGround()
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(top = 10.dp)) {
        app.leftover.ui.theme.OnTop {
        val c = Leftover.colors
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
        BackButton(::leave, "Close", close = true)
        Text(if (heard != null) (if ((drafts?.size ?: 0) > 1) "Check the entries" else "Check the entry") else if (speech.listening) (if (speech.ready) "Listening" else "One moment") else "Say it", style = Type.caption, color = c.muted, modifier = Modifier.align(Alignment.Center))
        if (heard != null) IconTile(LeftoverIcons.Repeat, { speech.destroy(); startOver() }, "Start over", Modifier.align(Alignment.CenterEnd))
        else if (saved.isNotEmpty() && !speech.listening) Text(
            "Done", style = Type.captionBold, color = c.ink, modifier = Modifier.align(Alignment.CenterEnd).heightIn(min = 44.dp).clip(Radius.pill).clickable(role = Role.Button, onClick = onClose).padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
        }

    val undo = { done: SavedSay -> onUndo(done.ids); saved = ArrayList(saved - done) }
    if (heard == null && saved.isNotEmpty() && !speech.listening) SavedPage(lastHeard, saved, undo, typed, { typed = it }, { apply(typed); typed = "" }, speech.message, Modifier.weight(1f)) { startListening() }
    else if (heard == null) app.leftover.ui.theme.OnTop {
        val c = Leftover.colors
        Column(Modifier.weight(1f).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
        AnimatedContent(speech.listening, Modifier.weight(1f), transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "voice") { listening ->
            if (listening) {
                Column(Modifier.fillMaxSize().padding(top = 28.dp)) {
                    Text(
                        speech.partial.ifBlank { "Try “chai 30, auto 120”" }, style = Type.h1, color = if (speech.partial.isBlank()) c.ink.copy(alpha = 0.4f) else c.ink,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Heard: ${speech.partial}" },
                    )
                    val soFar = remember(speech.partial) { if (speech.partial.isNotBlank()) understand(speech.partial).filter { it.amount > 0 } else emptyList() }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) { if (soFar.isNotEmpty()) HeardSoFar(soFar, snapshot) }
                    VoiceWave({ speech.level })
                }
            } else {
                // In the middle when there's room, and it scrolls when there isn't.
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    app.leftover.ui.components.EmptyBuddy(app.leftover.domain.Mood.HAPPY, 128.dp, Modifier.rise(0), headphones = true)
                    Spacer(Modifier.height(10.dp))
                    Text("What did you spend?", style = Type.h1, color = c.ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text("Speak in English, Hindi or Hinglish. You can check every entry before saving.", style = Type.body, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp))
                    speech.message?.let { note ->
                        Spacer(Modifier.height(14.dp))
                        Text(note, style = Type.caption, color = c.emberText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(Radius.md).background(c.emberBg).padding(12.dp))
                    }
                    Spacer(Modifier.height(28.dp))
                    Text("Try an example", style = Type.caption, color = c.muted, modifier = Modifier.fillMaxWidth())
                    val examples = listOf("Kal auto 120 cash" to "transport", "Chai 30, samosa 40, auto 60" to "coffee", "Got salary 52000" to "cash")
                    examples.forEachIndexed { i, (example, icon) ->
                        if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 34.dp).height(1.dp).background(c.ink.copy(alpha = 0.10f)))
                        Row(
                            Modifier.rise(i).fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) { typed = example; apply(example) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(LeftoverIcons.forKey(icon), null, tint = c.muted, modifier = Modifier.size(20.dp))
                            Text(example, style = Type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                            Icon(LeftoverIcons.Out, null, tint = c.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(LeftoverIcons.Lock, null, tint = c.muted, modifier = Modifier.size(13.dp))
                        Text("Leftover never keeps your audio.", style = Type.small, color = c.muted)
                    }
                }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                if (speech.listening) IconTile(LeftoverIcons.Pencil, { speech.destroy() }, "Type instead")
                MicButton(speech.listening, onHold = { startListening() }, onLetGo = { speech.stop() }) { if (speech.listening) speech.stop() else startListening() }
                if (speech.listening) IconTile(LeftoverIcons.Repeat, { speech.destroy(); startListening() }, "Start again")
            }
            Spacer(Modifier.height(10.dp))
            Text(if (speech.listening) "Tap to stop" else "Tap or hold to speak", style = Type.caption, color = c.muted)
            Spacer(Modifier.height(14.dp))
            if (speech.listening) Box(Modifier.height(54.dp), contentAlignment = Alignment.Center) { Text("You can check each entry before saving.", style = Type.caption, color = c.muted) }
            else Row(
                Modifier.fillMaxWidth().height(54.dp).clip(Radius.pill).background(c.ink.copy(alpha = 0.07f)).padding(start = 20.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (typed.isEmpty()) Text("Or type an entry", style = Type.body, color = c.muted)
                    BasicTextField(
                        typed, { typed = it.take(120) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) apply(typed) }), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Type an entry" },
                    )
                }
                if (typed.isNotBlank()) IconTile(LeftoverIcons.Arrow, { apply(typed) }, "Understand it", filled = true)
            }
        }
        }
    } else drafts?.let { found ->
        SpokenReview(
            snapshot, heard!!, found, { drafts = ArrayList(it); note = null }, onSave = { txs, said ->
                // A second tap before the page has cleared would add them again.
                if (drafts != null) {
                    val words = heard.orEmpty()
                    onSave(txs) { ids -> saved = ArrayList(listOf(SavedSay(ids, said.title, said.subtitle)) + saved) }
                    lastHeard = words; startOver()
                }
            }, onDiscard = { speech.destroy(); startOver() }, above = { if (saved.isNotEmpty()) SavedList(saved, undo) }, modifier = Modifier.weight(1f),
            listening = speech.listening, hearing = speech.partial, note = note ?: speech.message?.let { if (it == SpeechController.NOT_HEARD) "Didn't catch that. Try ${if (found.size > 1) "“entry two, 150”" else "“make it 150”"} or “cash”." else it }, onSpeak = { note = null; startListening() }, onStop = speech::stop,
        )
    }
    }
    DiscardSheet(asking, onKeep = { asking = false }, onDiscard = onClose)
    }
}

/** One Save on this page: the entries it made, and what to say about them. */
data class SavedSay(val ids: List<Long>, val title: String, val subtitle: String) : java.io.Serializable

/** What you've just saved, each with its own Undo, and room for the next thing. */
@Composable
private fun SavedPage(
    heard: String, saved: List<SavedSay>, onUndo: (SavedSay) -> Unit, typed: String, onType: (String) -> Unit, onTyped: () -> Unit, message: String?, modifier: Modifier, onSpeak: () -> Unit,
) {
    val c = Leftover.colors
    Column(modifier) {
        app.leftover.ui.theme.OnTop {
            val c = Leftover.colors
            Text(remember(heard, c) { pricesIn(heard, c.heroNumber) }, style = Type.h1, color = c.ink, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 24.dp))
        }
        Column(Modifier.weight(1f).sheet().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp)) { SavedList(saved, onUndo) }
            Text(message ?: "Anything else?", style = Type.caption, color = if (message == null) c.muted else c.emberText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(c.lime).clickable(role = Role.Button, onClick = onSpeak).semantics { contentDescription = "Say another" }, contentAlignment = Alignment.Center) {
                    Icon(LeftoverIcons.Mic, null, tint = c.onLime, modifier = Modifier.size(22.dp))
                }
                Row(Modifier.weight(1f).height(56.dp).clip(Radius.pill).background(c.track).padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (typed.isEmpty()) Text("Or type an entry", style = Type.body, color = c.muted)
                        BasicTextField(
                            typed, { onType(it.take(120)) }, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) onTyped() }), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Type an entry" },
                        )
                    }
                    if (typed.isNotBlank()) IconTile(LeftoverIcons.Arrow, onTyped, "Understand it", filled = true)
                }
            }
        }
    }
}

@Composable
private fun SavedList(saved: List<SavedSay>, onUndo: (SavedSay) -> Unit) {
    val c = Leftover.colors
    Column {
        saved.forEachIndexed { index, done ->
            if (index > 0) Divider()
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.lime), contentAlignment = Alignment.Center) { Icon(LeftoverIcons.Check, null, tint = c.onLime, modifier = Modifier.size(20.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(done.title, style = Type.bodyStrong, color = c.ink)
                    Text(done.subtitle, style = Type.small, color = c.muted)
                }
                Box(Modifier.heightIn(min = 44.dp).clip(Radius.pill).background(c.track).clickable(role = Role.Button, onClickLabel = "Undo ${done.title}") { onUndo(done) }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { Text("Undo", style = Type.captionBold, color = c.ink) }
            }
        }
    }
}

/** The mic, which turns into a stop square while it's listening. Hold it to speak only for as long as you hold. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MicButton(listening: Boolean, onHold: () -> Unit, onLetGo: () -> Unit, onClick: () -> Unit) {
    val c = Leftover.colors
    val press = remember { MutableInteractionSource() }
    var held by remember { mutableStateOf(false) }
    val letGo by rememberUpdatedState(onLetGo)
    LaunchedEffect(press) { press.interactions.collect { if (held && (it is PressInteraction.Release || it is PressInteraction.Cancel)) { held = false; letGo() } } }
    val stop by animateFloatAsState(if (listening) 1f else 0f, tween(Motion.ENTER_MS, easing = Motion.settle), label = "mic")
    Box(
        Modifier.size(88.dp).pressScale(press, 0.92f).drawBehind { drawCircle(c.ink.copy(alpha = 0.08f)) }.padding(6.dp).clip(CircleShape).background(c.chipSelected)
            .combinedClickable(press, LocalIndication.current, role = Role.Button, onLongClick = { if (!listening) { held = true; onHold() } }, onClick = onClick)
            .semantics { contentDescription = if (listening) "Stop listening" else "Start listening" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(LeftoverIcons.Mic, null, tint = c.onChipSelected, modifier = Modifier.size(32.dp).graphicsLayer { alpha = 1f - stop; scaleX = 1f - 0.4f * stop; scaleY = scaleX })
        Box(Modifier.size(24.dp).graphicsLayer { alpha = stop; scaleX = 0.5f + 0.5f * stop; scaleY = scaleX }.background(c.onChipSelected, RoundedCornerShape(6.dp)))
    }
}

/** Three lines across the screen that swell with your voice. */
@Composable
private fun VoiceWave(level: () -> Float) {
    val color = Leftover.colors.ink
    val still = rememberReduceMotion()
    val phase = rememberInfiniteTransition(label = "wave").animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "wave")
    val loud = animateFloatAsState(level(), spring(stiffness = 260f), label = "loud")
    Canvas(Modifier.fillMaxWidth().height(72.dp)) {
        val turn = if (still) 0f else phase.value * 2f * PI.toFloat()
        val height = size.height / 2 * (0.10f + 0.85f * loud.value)
        listOf(Triple(1f, 1f, 3.dp), Triple(0.7f, 2f, 1.5.dp), Triple(0.45f, 3f, 1.dp)).forEachIndexed { i, (tall, speed, width) ->
            val line = Path()
            for (step in 0..60) {
                val x = step / 60f
                // Pinned at both edges and fullest in the middle.
                val y = sin(x * (5f + i * 2f) + turn * speed) * sin(x * PI.toFloat()) * height * tall
                if (step == 0) line.moveTo(0f, size.height / 2 + y) else line.lineTo(x * size.width, size.height / 2 + y)
            }
            drawPath(line, color.copy(alpha = if (i == 0) 1f else 0.4f), style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
