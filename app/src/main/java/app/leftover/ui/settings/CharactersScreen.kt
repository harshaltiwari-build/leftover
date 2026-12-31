package app.leftover.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leftover.domain.BuddyChoice
import app.leftover.domain.Casting
import app.leftover.domain.Scene
import app.leftover.ui.components.BuddyShelves
import app.leftover.ui.components.BuddyStage
import app.leftover.ui.components.BuddyView
import app.leftover.ui.components.Divider
import app.leftover.ui.components.LocalCasting
import app.leftover.ui.components.PageHead
import app.leftover.ui.components.PlainToggle
import app.leftover.ui.components.Segmented
import app.leftover.ui.components.SheetPage
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Type

private const val WHO = "Characters"
private const val WHERE = "Where they show"

/** Who keeps you company, and where they turn up. */
@Composable
fun CharactersScreen(choice: BuddyChoice, onBack: () -> Unit, onChange: (BuddyChoice) -> Unit) {
    var view by rememberSaveable { mutableStateOf(WHO) }
    SheetPage({ PageHead("Characters", onBack, folds = { BuddyStage(choice.buddy, 126.dp, Modifier.padding(top = 4.dp)) }) }) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(top = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Segmented(listOf(WHO, WHERE), view, { view = it })
            if (view == WHO) BuddyShelves(choice.buddy, { onChange(choice.copy(buddy = it)) })
            else Column(Modifier.padding(horizontal = 4.dp)) {
                PlainToggle(LeftoverIcons.ChevronDown, "When you pull a page down", "Looks over the edge at the top of Today, Money, Plan and People.", choice.peeks) { onChange(choice.copy(peeks = it)) }
                Divider(Modifier.padding(start = 38.dp))
                PlainToggle(LeftoverIcons.Slip, "Around the app", "Beside page titles, on empty pages, and when something is saved, settled or done.", choice.onEmptyPages) { onChange(choice.copy(onEmptyPages = it)) }
                Divider(Modifier.padding(start = 38.dp))
                PlainToggle(LeftoverIcons.People, "Pick for me", "Leftover brings whoever suits what's going on, like Cutting after a chai. Off, yours does it all.", choice.others) { onChange(choice.copy(others = it)) }
                Divider(Modifier.padding(start = 38.dp))
                PlainToggle(LeftoverIcons.Person, "As your picture", "On Today and in Settings. A photo you add takes its place.", choice.asPicture) { onChange(choice.copy(asPicture = it)) }
                if (choice.buddy == null) Text("Choose a character first, and these start working.", style = Type.caption, color = Leftover.colors.muted, modifier = Modifier.padding(top = 12.dp))
                else if (choice.onEmptyPages || choice.peeks) ShowingNow(choice)
            }
        }
    }
}

/** Who is on each main page this minute, and what brought them. */
@Composable
private fun ShowingNow(choice: BuddyChoice) {
    val c = Leftover.colors
    val casting = LocalCasting.current
    // Shown even with one of the two places off, since the other still uses it.
    val asked = choice.copy(peeks = true)
    Text("Showing now", style = Type.title, color = c.ink, modifier = Modifier.padding(top = 26.dp, bottom = 6.dp).semantics { heading() })
    Casting.pages.zip(listOf("Today", "Money", "Plan", "People")).forEachIndexed { i, (scene: Scene, page) ->
        val cue = casting.at(scene)
        val who = asked.peekingAt(scene, casting) ?: return
        if (i > 0) Divider(Modifier.padding(start = 70.dp))
        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            BuddyView(who, 56.dp, mood = cue?.mood ?: scene.mood, shadow = false, act = cue?.act ?: scene.act)
            Column(Modifier.weight(1f)) {
                Text("${who.label} on $page", style = Type.bodyStrong, color = c.ink)
                if (cue != null) Text(cue.why, style = Type.caption, color = c.muted)
            }
        }
    }
}
