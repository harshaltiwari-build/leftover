package app.leftover.ui.components

import app.leftover.ui.theme.rememberGrowOnSight
import app.leftover.ui.theme.CategoryEmoji
import androidx.compose.foundation.shape.RoundedCornerShape
import app.leftover.ui.theme.rememberGrow
import app.leftover.ui.theme.pressScale
import app.leftover.ui.theme.Motion
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.leftover.data.ProfilePhotoStore
import app.leftover.ui.theme.FeatureIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.leftover.domain.Money
import app.leftover.domain.Paise
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.ticking
import app.leftover.ui.theme.Buzz
import app.leftover.ui.theme.rememberHaptics
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type

enum class ButtonKind { Primary, Outline, Quiet }

@Composable
fun LButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 56.dp,
    style: TextStyle = Type.bodyStrong,
) {
    val c = Leftover.colors
    val container = when {
        !enabled -> c.track
        kind == ButtonKind.Primary -> c.lime
        kind == ButtonKind.Outline -> c.surface
        else -> Color.Transparent
    }
    val content = when {
        !enabled -> c.muted
        kind == ButtonKind.Primary -> c.onLime
        else -> c.ink
    }
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(press)
            .heightIn(min = height)
            .clip(Radius.button)
            .background(container)
            .let { if (enabled && kind == ButtonKind.Outline) it.border(1.dp, c.border, Radius.button) else it }
            .clickable(press, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = style, color = content, textAlign = TextAlign.Center)
        if (icon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun IconTile(icon: ImageVector, onClick: () -> Unit, label: String, modifier: Modifier = Modifier, filled: Boolean = false, size: Dp = 44.dp) {
    val c = Leftover.colors
    val press = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .pressScale(press, 0.92f)
            .clip(Radius.pill)
            .background(if (filled) c.lime else c.surface)
            .let { if (filled) it else it.border(1.dp, c.hairline, Radius.pill) }
            .clickable(press, LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) c.onLime else c.ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun BackButton(onClick: () -> Unit, label: String = "Back", close: Boolean = false) =
    IconTile(if (close) LeftoverIcons.Close else LeftoverIcons.Back, onClick, label)

@Composable
fun Card(
    modifier: Modifier = Modifier,
    shape: Shape = Radius.lg,
    color: Color = Leftover.colors.surface,
    bordered: Boolean = true,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Leftover.colors
    // Cards lie flat on the page, marked out by a hairline.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color)
            .let { if (bordered) it.border(1.dp, c.hairline, shape) else it }
            .padding(padding),
        content = content,
    )
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Leftover.colors.hairline))
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Type.bodyExtra, color = Leftover.colors.ink, modifier = modifier.semantics { heading() })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dashed: Boolean = false,
    /** Centre the label in the chip, for chips that share a row at equal widths. */
    center: Boolean = false,
    /** Optional press-and-hold action, for chips that can be removed. */
    onLongClick: (() -> Unit)? = null,
    /** RadioButton when the chips are a pick-one group; Checkbox when several can be on. */
    role: Role = Role.RadioButton,
) {
    val c = Leftover.colors
    val tapped = ticking(onClick)
    val bg by animateColorAsState(if (selected) c.chipSelected else c.track, label = "chip-bg")
    val fg = if (selected) c.onChipSelected else c.ink
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(Radius.pill)
            .background(bg)
            .let { if (onLongClick != null) it.combinedClickable(role = role, onClick = tapped, onLongClick = onLongClick).semantics { this.selected = selected } else it.selectable(selected, role, tapped) }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
    ) {
        if (icon != null) FeatureIcon(icon, fg, 16.dp)
        // One line normally; at large text sizes the label may use two, but never breaks inside a word on a single-line chip.
        Text(text, style = Type.captionBold, color = fg, maxLines = if (LocalDensity.current.fontScale >= 1.3f) 2 else 1, softWrap = LocalDensity.current.fontScale >= 1.3f, textAlign = if (center) TextAlign.Center else TextAlign.Start)
    }
}

private fun Modifier.selectable(selected: Boolean, role: Role, onClick: () -> Unit): Modifier =
    this.clickable(role = role, onClick = onClick).semantics { this.selected = selected }

@Composable
fun Segmented(options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, round: Boolean = false, style: TextStyle = if (options.size > 3) Type.tab else Type.captionBold) {
    val outer = if (round) Radius.pill else Radius.md
    val inner = if (round) Radius.pill else Radius.sm
    val c = Leftover.colors
    val index = options.indexOf(selected)
    // The pill slides to the option you pick.
    val at = animateFloatAsState(index.coerceAtLeast(0).toFloat(), spring(dampingRatio = 0.85f, stiffness = 500f), label = "segment")
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 44.dp).clip(outer).background(c.track).padding(4.dp).drawBehind {
            if (index < 0) return@drawBehind
            val gap = 4.dp.toPx()
            val part = (size.width - gap * (options.size - 1)) / options.size
            val outline = inner.createOutline(Size(part, size.height), layoutDirection, this)
            translate(left = (part + gap) * at.value) { drawOutline(outline, if (c.isDark) c.lime else c.surface) }
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(inner)
                    .selectable(on, Role.RadioButton, ticking { onSelect(option) })
                    .padding(horizontal = if (options.size > 3) 1.dp else 2.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option, style = style, color = if (on && c.isDark) c.onLime else c.ink, maxLines = 2, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun LSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, decorative: Boolean = false) {
    val c = Leftover.colors
    val flip = ticking { onChange(!checked) }
    val track by animateColorAsState(if (checked) c.chipSelected else if (c.isDark) Color(0xFF6B7262) else Color(0xFF8A8F7F), label = "switch-track")
    // Ink with a lime knob when it's on; in the dark, the other way round.
    val knob by animateColorAsState(if (checked) (if (c.isDark) c.onLime else c.lime) else Color.White, label = "switch-knob-colour")
    val knobX by animateDpAsState(if (checked) 18.dp else 0.dp, label = "switch-knob")
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 44.dp)
            .let {
                if (decorative) it.clearAndSetSemantics {}
                else it.clickable(role = Role.Switch, onClick = flip).semantics {
                    contentDescription = label
                    toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 46.dp, height = 28.dp).clip(CircleShape).background(track).padding(3.dp)) {
            Box(Modifier.padding(start = knobX).size(22.dp).clip(CircleShape).background(knob))
        }
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 58.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { haptics.play(Buzz.TICK); onChange(it) })
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyStrong, color = Leftover.colors.ink)
            if (subtitle != null) Text(subtitle, style = Type.small, color = Leftover.colors.muted)
        }
        LSwitch(checked, onChange, title, decorative = true)
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Leftover.colors.ink, track: Color = Leftover.colors.track, height: Dp = 8.dp) {
    // Fills from empty the first time, then moves with the value. Only the drawing changes, so long lists stay smooth.
    val grown = rememberGrowOnSight(easing = Motion.settle)
    val animated = animateFloatAsState(fraction.coerceIn(0f, 1f), tween(Motion.ENTER_MS, easing = Motion.settle), label = "progress")
    Box(
        modifier.then(grown.modifier).fillMaxWidth().height(height).clip(CircleShape).background(track).drawBehind {
            drawRoundRect(color, size = Size(size.width * animated.value * grown.progress.value, size.height), cornerRadius = CornerRadius(size.height / 2))
        },
    )
}

/** What picture tiles sit on, where what's behind them is already their usual colour. */
val LocalTileColor = androidx.compose.runtime.compositionLocalOf<Color?> { null }

/** Rounded tile in a category's soft tint, with its icon. One you picked yourself, or that its [name] suggests, is an emoji. */
@Composable
fun CategoryTile(iconKey: String, colorKey: String, modifier: Modifier = Modifier, size: Dp = 40.dp, name: String? = null) {
    val c = Leftover.colors
    app.leftover.domain.Brands.ofIcon(iconKey)?.let { return BrandTile(it, modifier, size) }
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(LocalTileColor.current ?: CategoryPalette.tile(colorKey, c.isDark)), contentAlignment = Alignment.Center) { Emoji(iconKey, size * 0.5f, name) }
}

/** The same tile with any one [emoji] in it. */
@Composable
fun PictureTile(emoji: String, modifier: Modifier = Modifier, size: Dp = 40.dp, colorKey: String = "grey") {
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(LocalTileColor.current ?: CategoryPalette.tile(colorKey, Leftover.colors.isDark)), contentAlignment = Alignment.Center) { EmojiText(emoji, size * 0.5f) }
}

/** A category's icon as a line drawing, or its emoji when it has no icon of ours. */
@Composable
fun CategoryGlyph(iconKey: String, size: Dp, name: String? = null) {
    val icon = remember(iconKey) { LeftoverIcons.forKey(iconKey) }
    if (icon == LeftoverIcons.Other) Emoji(iconKey, size, name) else FeatureIcon(icon, Leftover.colors.ink, size)
}

/** A category's emoji. One you made yourself, with no icon of its own, gets the picture its [name] suggests. */
@Composable
fun Emoji(iconKey: String, size: Dp, name: String? = null) {
    app.leftover.domain.Brands.ofIcon(iconKey)?.let { return BrandTile(it, size = size) }
    val named = remember(iconKey, name) { if (iconKey == "other" || iconKey == "income") drawable(app.leftover.domain.EntryPictures.find(name)) else null }
    EmojiText(named ?: CategoryEmoji.forKey(iconKey), size)
}

/** An emoji at a fixed [size], whatever the text size, and silent: the name beside it says it. */
@Composable
fun EmojiText(emoji: String, size: Dp) {
    val font = with(LocalDensity.current) { size.toSp() }
    Text(emoji, fontSize = font, lineHeight = font * 1.2f, color = Leftover.colors.ink, maxLines = 1, softWrap = false, modifier = Modifier.clearAndSetSemantics {})
}

@Composable
fun Avatar(initial: String, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp, content: Color = Leftover.colors.ink) {
    Box(modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(initial.take(1).uppercase(), style = Type.bodyExtra, color = content)
    }
}

/** Shows an amount or the hidden placeholder, so "Hide balances" works everywhere with one call. */
@Composable
fun Amount(value: Paise, hidden: Boolean, style: TextStyle, modifier: Modifier = Modifier, color: Color = Leftover.colors.ink, signed: Boolean = false, showPaise: Boolean = false) {
    Text(
        text = if (hidden) Money.HIDDEN else Money.format(value, showPaise = showPaise, signed = signed),
        style = style,
        color = color,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Clip,
    )
}

@Composable
fun Banner(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier, trailing: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(Radius.md)
            .background(background)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text, style = Type.bodyStrong, color = foreground, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = Type.captionBold, color = foreground)
    }
}

@Composable
fun ListRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
    title: String,
    subtitle: String? = null,
    titleColor: Color = Leftover.colors.ink,
    /** Space at the sides: none when the row sits straight on a sheet. */
    inset: Dp = 16.dp,
) {
    // At very large text sizes the amount drops under the name instead of squeezing it.
    val stacked = LocalDensity.current.fontScale >= 1.4f && trailing != null
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(horizontal = inset, vertical = 9.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.bodyStrong, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = Type.caption, color = Leftover.colors.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (!stacked) trailing?.invoke(this)
        }
        if (stacked) Row(Modifier.fillMaxWidth().padding(start = if (leading != null) 56.dp else 0.dp, top = 4.dp), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) { trailing?.invoke(this) }
    }
}

@Composable
fun CenteredHint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Type.caption, color = Leftover.colors.muted, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth().padding(24.dp))
}

/** A labelled single-line input in the app's field style. [error] replaces the hint line when set. */
@Composable
fun LabeledField(
    label: String,
    value: String,
    hint: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    error: String? = null,
    capitalize: Boolean = false,
    password: Boolean = false,
    /** What a password manager may fill in here. */
    fill: androidx.compose.ui.autofill.ContentType? = null,
) {
    val c = Leftover.colors
    // Rupees get their commas as you type.
    val rupees = prefix == "₹"
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(label)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(Radius.md).background(c.surface).border(1.dp, if (error != null) c.emberText else c.border, Radius.md).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prefix != null) {
                Text(prefix, style = Type.title, color = c.muted)
                Spacer(Modifier.width(6.dp))
            }
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text(if (rupees && hint.length > 3 && hint.all(Char::isDigit)) app.leftover.domain.AccountForm.grouped(hint) else hint, style = Type.bodyStrong, color = c.subtle)
                BasicTextField(
                    value, onChange, textStyle = Type.bodyStrong.copy(color = c.ink), cursorBrush = SolidColor(c.ink), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard, capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.None),
                    visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else if (rupees && value.all(Char::isDigit)) GroupedAmount else androidx.compose.ui.text.input.VisualTransformation.None,
                    // Screen readers announce the field by its label, not just "edit box".
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = label; if (fill != null) contentType = fill },
                )
            }
        }
        if (error != null) Text(error, style = Type.small, color = c.emberText)
    }
}

/** A settings line: title and helper on the left, an optional value and a chevron on the right. A warning tints the value. */
@Composable
fun SettingsRow(
    title: String, helper: String?, onClick: () -> Unit, modifier: Modifier = Modifier, value: String? = null, warning: Boolean = false,
    icon: ImageVector? = FeatureIcons.settings[title],
) {
    val c = Leftover.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) TintedIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyStrong, color = c.ink)
            if (helper != null) Text(helper, style = Type.small, color = c.muted)
        }
        if (value != null) Text(value, style = Type.captionBold, color = if (warning) c.emberText else c.muted)
        Icon(LeftoverIcons.Chevron, null, tint = c.muted, modifier = Modifier.size(18.dp))
    }
}

/** A decorative icon. Tagged with its name so tests can check every feature shows one. */
@Composable
fun FeatureIcon(icon: ImageVector, tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Icon(icon, null, tint = tint, modifier = modifier.size(size).testTag("icon:${icon.name}"))
}

/** An icon on a small rounded tile, leading a row. */
@Composable
fun IconBadge(icon: ImageVector, background: Color, tint: Color, size: Dp = 38.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(background), contentAlignment = Alignment.Center) { FeatureIcon(icon, tint, maxOf(20.dp, size * 0.42f)) }
}

/** Your profile photo, or your initial on lavender when there isn't one. */
@Composable
fun Avatar(name: String, photo: String?, size: Dp, initialStyle: TextStyle, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    var image by remember(photo) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(photo) { image = withContext(Dispatchers.IO) { ProfilePhotoStore.load(context, photo, side = px)?.asImageBitmap() } }
    val buddy = LocalBuddy.current.picture
    Box(modifier.size(size).clip(Radius.pill).background(c.lavender), contentAlignment = Alignment.Center) {
        val shown = image
        when {
            shown != null -> Image(shown, "Your photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            buddy != null -> { LocalSeat.current?.picture(buddy); BuddyView(buddy, size * 0.86f, still = size < 60.dp, shadow = false) }
            // No name yet (setup lets you skip it): a person, not a made-up letter.
            name.isBlank() -> FeatureIcon(app.leftover.ui.theme.LeftoverIcons.Person, c.lavenderInk, size * 0.5f)
            else -> Text(name.take(1).uppercase(), style = initialStyle, color = c.lavenderInk)
        }
    }
}

