package app.leftover.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverColors
import app.leftover.ui.theme.OnHero
import app.leftover.ui.theme.Radius

/** The one ink card on a page, for its main number. [content] is handed the colours that read on it. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, spacing: Dp = 6.dp, padding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 18.dp), content: @Composable ColumnScope.(LeftoverColors) -> Unit) = OnHero {
    val c = Leftover.colors
    Column(modifier.fillMaxWidth().clip(Radius.xl).background(c.ground).padding(padding), verticalArrangement = Arrangement.spacedBy(spacing)) { content(c) }
}
