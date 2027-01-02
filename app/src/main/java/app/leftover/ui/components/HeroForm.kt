package app.leftover.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.leftover.domain.AccountForm
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type

/** The thing you're adding, as the page's main card, filled in by you: a picture and its name, and one big amount. For an account, a bill or a goal. */
@Composable
fun HeroForm(
    name: String, onName: (String) -> Unit, nameLabel: String, nameHint: String,
    amount: String, onAmount: (String) -> Unit, amountLabel: String, caption: String,
    /** Editing one that's there already: a pencil shows its name can be changed. */
    renames: Boolean = false, picture: @Composable () -> Unit,
) {
    val typing = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    HeroCard(spacing = 20.dp, padding = PaddingValues(18.dp)) { c ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            picture()
            CardField(nameLabel, name, nameHint, Type.title, KeyboardType.Text, Modifier.weight(1f).focusRequester(typing), onChange = onName)
            if (renames) IconTile(app.leftover.ui.theme.LeftoverIcons.Pencil, { typing.requestFocus() }, "Rename")
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("₹", style = Type.display36, color = c.heroNumber)
                CardField(amountLabel, amount, "0", Type.display36, KeyboardType.Number, main = true, onChange = onAmount)
            }
            Text(caption, style = Type.caption, color = c.muted)
        }
    }
}

/** A field on [HeroForm]: just the words, with the hint in their place until you type. */
@Composable
private fun CardField(label: String, value: String, hint: String, style: androidx.compose.ui.text.TextStyle, keyboard: KeyboardType, modifier: Modifier = Modifier, main: Boolean = false, onChange: (String) -> Unit) {
    val c = Leftover.colors
    Box(modifier.fillMaxWidth().heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(hint, style = style, color = if (main) c.heroNumber else c.muted)
        BasicTextField(
            value, onChange, textStyle = style.copy(color = if (main) c.heroNumber else c.ink), cursorBrush = SolidColor(c.ink), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None),
            visualTransformation = if (keyboard == KeyboardType.Number) GroupedAmount else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/** Shows the commas in an amount without putting them in what's typed. */
internal object GroupedAmount : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val shown = AccountForm.grouped(text.text)
        return TransformedText(AnnotatedString(shown), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int { var left = offset; var at = 0; while (left > 0 && at < shown.length) { if (shown[at] != ',') left--; at++ }; return at }
            override fun transformedToOriginal(offset: Int): Int = shown.take(offset).count { it != ',' }
        })
    }
}
