package app.leftover.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.ui.theme.Buzz
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long a finger has to stay before it counts. */
const val HOLD_MS = 900

/**
 * A button for something you'd regret doing by accident: it fills up while you hold it and only acts once it's full. Let go
 * early and it drains again, and says what it wants. A screen reader has no way to hold, so there it's one plain action,
 * [onAsk], which should ask first.
 */
@Composable
fun HoldButton(text: String, onHeld: () -> Unit, onAsk: () -> Unit, modifier: Modifier = Modifier, height: Dp = 52.dp) {
    val c = Leftover.colors
    val full = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val held by rememberUpdatedState(onHeld)
    var early by remember { mutableStateOf(false) }
    val says = if (early) "Keep holding" else text
    Box(
        modifier.fillMaxWidth().clip(Radius.pill).background(c.ink.copy(alpha = 0.07f))
            .clearAndSetSemantics { contentDescription = text; role = Role.Button; onClick(text) { onAsk(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    var done = false
                    haptics.play(Buzz.TICK)
                    val filling = scope.launch {
                        full.animateTo(1f, tween(((1f - full.value) * HOLD_MS).toInt(), easing = LinearEasing))
                        done = true
                        haptics.play(Buzz.DONE)
                        held()
                    }
                    waitForUpOrCancellation()?.consume()
                    if (!done) {
                        filling.cancel()
                        scope.launch { full.animateTo(0f, tween(220)) }
                        scope.launch { early = true; delay(1_400); early = false }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = height).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Text(says, style = Type.bodyStrong, color = c.emberText) }
        // The same words again on the filled part, so each letter turns as the edge passes it.
        Box(
            Modifier.matchParentSize().drawWithContent { clipRect(right = size.width * full.value) { this@drawWithContent.drawContent() } }.background(if (c.isDark) c.ember else c.emberText),
            contentAlignment = Alignment.Center,
        ) { Text(says, style = Type.bodyStrong, color = if (c.isDark) Color(0xFF20251B) else Color.White) }
    }
}
