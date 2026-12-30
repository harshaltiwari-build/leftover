package app.leftover.ui.sms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.data.db.TxSource
import app.leftover.domain.Scene
import app.leftover.ui.components.ButtonKind
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LButton
import app.leftover.ui.components.PlainRow
import app.leftover.ui.components.TitledPage
import app.leftover.ui.components.ToggleRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Type

/**
 * Category rules, and payments that reach Leftover from somewhere else. Leftover has no way to read SMS or notifications:
 * a payment gets here only when you share it, or when an app you set up sends it.
 */
@Composable
fun OtherAppsScreen(
    snapshot: Snapshot, onBack: () -> Unit, onOpenReview: () -> Unit, onOpenRules: () -> Unit,
    onAcceptLinks: (Boolean) -> Unit, onDeleteTextEntries: () -> Unit,
) {
    val c = Leftover.colors
    val waiting = snapshot.pendingSms.size
    val received = snapshot.transactions.count { it.source == TxSource.SMS || it.source == TxSource.NOTIFICATION }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    TitledPage("Rules and other apps", onBack, "File places your way, and take in payments from elsewhere.", spacing = 22.dp, scene = Scene.OTHER_APPS) {
        Card(padding = PaddingValues(16.dp)) {
            Text("Got a payment text or screenshot?", style = Type.bodyExtra, color = c.ink)
            Text(
                "Share it to Leftover and the amount and place are filled in for you. Leftover can't read your messages, so it only sees what you share.",
                style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 6.dp),
            )
        }
        Column {
            PlainRow(LeftoverIcons.List, "Capture rules", onOpenRules, helper = "Always file a merchant under a category", value = snapshot.rules.size.takeIf { it > 0 }?.toString())
            Divider(Modifier.padding(start = 38.dp))
            PlainRow(LeftoverIcons.CheckCircle, "Review queue", onOpenReview, value = if (waiting == 0) "Nothing waiting" else "$waiting waiting", warning = waiting > 0)
            Divider(Modifier.padding(start = 38.dp))
            ToggleRow(
                "Accept entries from other apps",
                "Tasker, Automate and similar apps can send a spend to Leftover. It waits in your review queue; nothing is added without you.",
                snapshot.settings.acceptLinks, onAcceptLinks,
            )
            if (snapshot.settings.acceptLinks) {
                Text("Link: leftover://capture?amount=180&merchant=Blue%20Tokai&kind=expense", style = Type.small, color = c.muted)
            }
        }

        // Only for people who have such entries, most of them from versions that read bank texts.
        if (confirmDelete) {
            Card(padding = PaddingValues(16.dp)) {
                Text("Delete payments from texts and apps?", style = Type.bodyExtra, color = c.ink)
                Text(
                    "This removes $received saved ${if (received == 1) "payment" else "payments"} that came from bank texts or other apps, and $waiting waiting. Entries you added yourself stay. This can't be undone.",
                    style = Type.caption, color = c.muted, modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LButton("Keep", { confirmDelete = false }, modifier = Modifier.weight(1f), kind = ButtonKind.Outline, height = 48.dp)
                    LButton("Delete", { confirmDelete = false; onDeleteTextEntries() }, modifier = Modifier.weight(1f), height = 48.dp)
                }
            }
        } else if (received > 0 || waiting > 0 || snapshot.smsSenders.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().height(48.dp).clickable(role = Role.Button) { confirmDelete = true },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) { Text("Delete payments from texts and apps", style = Type.bodyStrong, color = c.emberText) }
        }
    }
}
