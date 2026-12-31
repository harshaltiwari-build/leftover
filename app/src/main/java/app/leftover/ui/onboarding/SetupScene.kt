package app.leftover.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.domain.Buddy
import app.leftover.domain.BuddyAct
import app.leftover.ui.components.BuddyView
import app.leftover.ui.components.LocalBuddy
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type

/** Who stands beside each setup question. It's the same one from start to finish, and it leaves the moving to your answers. */
internal object SetupCast {
    val FIRST = Buddy.HISAAB
    val RHYTHM = Buddy.BATUA
    val BALANCE = Buddy.TIJORI
}

/** A setup question with somebody beside it. */
@Composable
internal fun SetupQuestion(title: String, text: String, buddy: Buddy, size: Dp = 72.dp) {
    val c = Leftover.colors
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = Type.h1.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading), color = c.ink, modifier = Modifier.semantics { heading() })
            Text(text, style = Type.body, color = c.muted)
        }
        if (LocalBuddy.current.buddy != null) BuddyView(buddy, size, act = BuddyAct.OWN, calm = true)
    }
}
