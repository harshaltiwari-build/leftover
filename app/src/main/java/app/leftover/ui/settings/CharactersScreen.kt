package app.leftover.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.leftover.domain.BuddyChoice
import app.leftover.ui.components.BuddyShelves
import app.leftover.ui.components.BuddyStage
import app.leftover.ui.components.Divider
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
    SheetPage({ PageHead("Characters", onBack, folds = { BuddyStage(choice.buddy, 148.dp, Modifier.padding(top = 4.dp)) }) }) {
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
                PlainToggle(LeftoverIcons.People, "Let the others help", "Each page brings the one that suits it. Off, yours does it all.", choice.others) { onChange(choice.copy(others = it)) }
                Divider(Modifier.padding(start = 38.dp))
                PlainToggle(LeftoverIcons.Person, "As your picture", "On Today and in Settings. A photo you add takes its place.", choice.asPicture) { onChange(choice.copy(asPicture = it)) }
                if (choice.buddy == null) Text("Choose a character first, and these start working.", style = Type.caption, color = Leftover.colors.muted, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}
