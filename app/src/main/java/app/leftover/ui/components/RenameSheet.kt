package app.leftover.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.leftover.domain.Rename
import app.leftover.ui.theme.LeftoverIcons

/** The pencil beside a page's name, and the sheet it opens. [others] are the names already taken. */
@Composable
fun RenameButton(name: String, max: Int = 30, others: List<String> = emptyList(), onRename: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconTile(LeftoverIcons.Pencil, { open = true }, "Rename $name")
    RenameSheet(open, name, max, others, onRename) { open = false }
}

/** One name to change. Nothing else about it moves: its entries, balance and dates stay as they are. In its own window, so a page's header can open it. */
@Composable
fun RenameSheet(open: Boolean, name: String, max: Int = 30, others: List<String> = emptyList(), onRename: (String) -> Unit, onDismiss: () -> Unit) {
    WindowSheet(open, onDismiss) {
        var typed by rememberSaveable(name) { mutableStateOf(name) }
        var problem by rememberSaveable(name) { mutableStateOf<String?>(null) }
        SheetTitle("Rename", onDismiss)
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LabeledField("Name", typed, name, { typed = it.take(max); problem = null }, KeyboardType.Text, capitalize = true, error = problem)
            LButton("Save name", {
                when (val r = Rename.check(typed, max, others)) {
                    is Rename.Result.Ok -> { if (r.name != name) onRename(r.name); onDismiss() }
                    is Rename.Result.Invalid -> problem = r.message
                }
            })
        }
    }
}
