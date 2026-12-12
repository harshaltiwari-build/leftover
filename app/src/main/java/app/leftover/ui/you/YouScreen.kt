package app.leftover.ui.you

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.leftover.data.Snapshot
import app.leftover.domain.Money
import app.leftover.ui.components.Avatar
import app.leftover.ui.components.Card
import app.leftover.ui.components.Divider
import app.leftover.ui.components.SettingsRow
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

/** The fourth tab: how your money went (Insights, Reports), the people you split with, your profile, and Settings. */
@Composable
fun YouScreen(
    snapshot: Snapshot,
    onOpenProfile: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSplit: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = Leftover.colors
    val hidden = snapshot.settings.hideBalances
    val owed = snapshot.ledger.leftToSpend.comingBack
    Column(
        Modifier.fillMaxSize().background(c.ground).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("You", style = Type.h1, color = c.ink)
        Row(
            Modifier.fillMaxWidth().clip(Radius.xl).background(c.hero).clickable(role = Role.Button, onClick = onOpenProfile).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Avatar(snapshot.settings.name, snapshot.settings.profilePhoto, 52.dp, Type.h2)
            Column(Modifier.weight(1f)) {
                Text(snapshot.settings.name.ifBlank { "Your profile" }, style = Type.h2, color = c.onHero)
                Text("${snapshot.transactions.size} entries · see your year so far", style = Type.small, color = c.onHeroMuted)
            }
        }
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            SettingsRow("Insights", "Trends, what changed and why, last cycle's recap", onOpenInsights)
            Divider()
            SettingsRow("Reports", "Any dates, any category · save as PDF", onOpenReports)
        }
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            SettingsRow("People and splits", if (owed > 0) "Friends owe you ${Money.display(owed, hidden)}" else "Split bills, trips and flat costs", onOpenSplit)
        }
        Card(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            SettingsRow("Settings", "Tracking, reminders, security and backup, look", onOpenSettings)
        }
    }
}
