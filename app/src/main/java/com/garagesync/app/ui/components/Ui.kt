package com.garagesync.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.garagesync.app.data.logic.toLocalDate
import com.garagesync.app.ui.theme.Amber
import com.garagesync.app.ui.theme.Anek
import com.garagesync.app.ui.theme.AnekNumbers
import com.garagesync.app.ui.theme.Navy
import com.garagesync.app.ui.theme.colors
import com.garagesync.app.util.toMillis
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    size: Float = 15f,
    weight: Int = 400,
    color: Color = LocalContentColor.current,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) = Text(
    text, modifier, color = color, fontSize = size.sp, fontWeight = FontWeight(weight), fontFamily = Anek,
    lineHeight = 1.3.em, textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
)

@Composable
fun Figure(text: String, size: Int, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) = Text(
    text, modifier, color = color, fontSize = size.sp, fontWeight = FontWeight.SemiBold, fontFamily = AnekNumbers,
    lineHeight = 1.05.em, letterSpacing = (-0.01).em, maxLines = 1, softWrap = false,
)

/** Large value with its unit set smaller on the same baseline. */
@Composable
fun FigureWithUnit(value: String, unit: String, size: Int, unitSize: Int, modifier: Modifier = Modifier) = Row(modifier) {
    Figure(value, size, Modifier.alignByBaseline())
    if (unit.isNotEmpty()) {
        Spacer(Modifier.width(7.dp))
        Text(
            unit, Modifier.alignByBaseline(), fontSize = unitSize.sp, fontWeight = FontWeight.SemiBold,
            fontFamily = AnekNumbers, maxLines = 1,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Label(text, modifier.semantics { heading() }, size = 18f, weight = 600)

@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    close: Boolean = false,
    isTab: Boolean = false,
    gap: Dp = 14.dp,
    trailing: @Composable RowScope.() -> Unit = {},
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val insets = if (isTab) Modifier.statusBarsPadding() else Modifier.statusBarsPadding().navigationBarsPadding().imePadding()
    Column(Modifier.fillMaxSize().background(colors.background).then(insets)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconTap(if (close) Glyph.Close else Glyph.Back, if (close) "Close" else "Back", onBack, Modifier.offset(x = (-12).dp))
                }
                Label(
                    title,
                    Modifier.weight(1f).offset(x = if (onBack != null) (-12).dp else 0.dp).semantics { heading() },
                    size = if (onBack == null) 26f else 24f, weight = 600, maxLines = 1,
                )
                trailing()
            }
            content()
            Spacer(Modifier.height(10.dp))
        }
        if (bottom != null) Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { bottom() }
    }
}

@Composable
fun IconTap(
    glyph: Glyph,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Color.Transparent,
    size: Int = 24,
    stroke: Float = 2f,
) = Box(
    modifier.size(48.dp).clip(CircleShape).background(background)
        .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
) { GlyphIcon(glyph, size = size, stroke = stroke) }

@Composable
fun TextTap(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) = Box(
    modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
    contentAlignment = Alignment.Center,
) { Label(text, size = 16f, weight = 600, color = color) }

@Composable
fun Hero(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    gap: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) = CompositionLocalProvider(LocalContentColor provides Color.White) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(colors.hero)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    radius: Dp = 26.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(radius)).background(colors.card)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(padding),
    content = content,
)

@Composable
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

@Composable
fun EntryRow(
    title: String,
    subtitle: String,
    value: String = "",
    valueNote: String = "",
    glyph: Glyph? = null,
    chevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .heightIn(min = 60.dp).padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    if (glyph != null) GlyphIcon(glyph)
    Column(Modifier.weight(1f)) {
        Label(title, size = 16f, weight = 500, maxLines = 1)
        if (subtitle.isNotEmpty()) Label(subtitle, size = 14f, color = colors.muted, maxLines = 1)
    }
    if (value.isNotEmpty()) {
        Column(horizontalAlignment = Alignment.End) {
            Label(value, size = 16f, weight = 600)
            if (valueNote.isNotEmpty()) Label(valueNote, size = 14f, color = colors.muted)
        }
    }
    if (chevron) GlyphIcon(Glyph.ChevronRight, size = 20, stroke = 2f)
}

@Composable
fun FactRow(label: String, value: String, minHeight: Dp = 50.dp, onClick: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .heightIn(min = minHeight).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    Label(label, size = 16f, color = colors.muted)
    Label(value, Modifier.weight(1f), size = 16f, weight = 600, align = TextAlign.End)
}

@Composable
fun FactPanel(facts: List<Pair<String, String>>, minHeight: Dp = 50.dp) =
    Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
        facts.forEachIndexed { i, (label, value) ->
            if (i > 0) Divider()
            FactRow(label, value, minHeight)
        }
    }

@Composable
fun Stat(value: String, label: String, mutedColor: Color = colors.muted) = Column {
    Label(value, size = 18f, weight = 600)
    Label(label, size = 14f, color = mutedColor)
}

@Composable
fun Pill(text: String, background: Color, ink: Color, modifier: Modifier = Modifier, small: Boolean = false) = Label(
    text,
    modifier.clip(RoundedCornerShape(if (small) 9.dp else 12.dp)).background(background)
        .padding(horizontal = if (small) 8.dp else 11.dp, vertical = if (small) 3.dp else 6.dp),
    size = if (small) 12.5f else 14f, weight = 600, color = ink, maxLines = 1,
)

@Composable
fun FilledButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Amber,
    ink: Color = Navy,
    height: Dp = 50.dp,
    size: Float = 16f,
    enabled: Boolean = true,
    busy: Boolean = false,
) = Box(
    modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.45f).height(height).clip(CircleShape).background(background)
        .clickable(enabled = enabled && !busy, role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) {
    if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = ink, strokeWidth = 2.dp) else Label(text, size = size, weight = 600, color = ink)
}

@Composable
fun SaveButton(text: String, enabled: Boolean, onClick: () -> Unit) = FilledButton(
    text, onClick, background = colors.strong, ink = colors.onStrong, height = 60.dp, size = 18f, enabled = enabled,
)

@Composable
fun OutlineButton(
    text: String,
    glyph: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ink: Color = colors.ink,
    busy: Boolean = false,
) = Row(
    modifier.fillMaxWidth().height(52.dp).clip(CircleShape).border(1.dp, colors.outline, CircleShape)
        .clickable(enabled = !busy, role = Role.Button, onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = ink, strokeWidth = 2.dp) else GlyphIcon(glyph, size = 22, stroke = 2f, tint = ink)
    Label(text, size = 16f, weight = 600, color = ink)
}

@Composable
fun Segments(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    height: Dp = 48.dp,
    strong: Boolean = false,
) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.line).padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    options.forEachIndexed { i, text ->
        val on = i == selected
        Choice(
            text, on, { onSelect(i) }, Modifier.weight(1f), height,
            background = if (!on) Color.Transparent else if (strong) colors.strong else colors.segment,
            ink = if (on && strong) colors.onStrong else colors.ink,
        )
    }
}

@Composable
fun Choice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    offBackground: Color = colors.card,
    background: Color = if (selected) colors.strong else offBackground,
    ink: Color = if (selected) colors.onStrong else colors.ink,
    size: Float = 16f,
) = Box(
    modifier.height(height).clip(CircleShape).background(background).selectable(selected, role = Role.Tab, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Label(text, size = size, weight = 600, color = ink, maxLines = 1) }

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "",
    helper: String = "",
    placeholder: String = "",
    big: Boolean = false,
    onPanel: Boolean = false,
    password: Boolean = false,
    singleLine: Boolean = true,
    keyboard: KeyboardType = KeyboardType.Text,
    capitals: KeyboardCapitalization = KeyboardCapitalization.Sentences,
) {
    val textSize = if (big) 32 else if (onPanel) 18 else 21
    val style = TextStyle(
        color = colors.ink, fontSize = textSize.sp, fontFamily = if (big) AnekNumbers else Anek,
        fontWeight = if (onPanel) FontWeight.Medium else FontWeight.SemiBold,
    )
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(if (onPanel) 20.dp else 22.dp))
            .background(if (onPanel) colors.field else colors.card).padding(start = 18.dp, end = 18.dp, top = 11.dp, bottom = 8.dp),
    ) {
        Label(label, size = if (onPanel) 14f else 15f, weight = if (big) 500 else 400, color = colors.muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = if (big) 44.dp else 38.dp).semantics { contentDescription = label },
                textStyle = style,
                singleLine = singleLine,
                cursorBrush = SolidColor(colors.ink),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else keyboard,
                    capitalization = if (password || keyboard != KeyboardType.Text) KeyboardCapitalization.None else capitals,
                    autoCorrectEnabled = if (password || keyboard == KeyboardType.Email) false else null,
                ),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(placeholder, style = style, color = colors.muted.copy(alpha = 0.6f), maxLines = 1)
                        }
                        inner()
                    }
                },
            )
            if (unit.isNotEmpty()) Label(unit, Modifier.padding(start = 6.dp), size = if (big) 17f else 16f, weight = 600)
        }
        if (helper.isNotEmpty()) Label(helper, size = 14f, color = colors.muted)
    }
}

/** Looks like a [Field], but opens something instead of taking text. */
@Composable
fun PickField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, onClear: (() -> Unit)? = null) = Row(
    modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.card).clickable(role = Role.Button, onClick = onClick)
        .padding(start = 18.dp, end = 6.dp, top = 11.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Label(label, color = colors.muted)
        Box(Modifier.heightIn(min = 38.dp), contentAlignment = Alignment.CenterStart) { Label(value, size = 21f, weight = 600) }
    }
    if (onClear != null) IconTap(Glyph.Close, "Clear $label", onClear, size = 20)
}

@Composable
fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Label(text, Modifier.weight(1f), size = 17f, weight = 600)
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier.size(26.dp).clip(shape).background(if (checked) colors.strong else Color.Transparent)
            .border(2.dp, if (checked) colors.strong else colors.slate, shape),
        contentAlignment = Alignment.Center,
    ) { if (checked) GlyphIcon(Glyph.Check, size = 22, stroke = 3f, tint = colors.onStrong) }
}

@Composable
fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Column(Modifier.weight(1f)) {
        Label(title, size = 16f, weight = 500)
        Label(subtitle, size = 14f, color = colors.muted)
    }
    Box(Modifier.size(50.dp, 30.dp).clip(CircleShape).background(if (checked) colors.strong else colors.slate)) {
        Box(
            Modifier.offset(x = if (checked) 24.dp else 4.dp, y = 4.dp).size(22.dp).clip(CircleShape)
                .background(if (checked) colors.onStrong else Color.White),
        )
    }
}

@Composable
fun Initial(name: String, size: Dp, textSize: Float, background: Color = Amber, ink: Color = Navy, weight: Int = 700) = Box(
    Modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center,
) {
    val letter = name.firstOrNull(Char::isLetter)
    // Accounts made with a phone number have no letter to show until a name is added.
    if (letter != null) Label(letter.uppercase(), size = textSize, weight = weight, color = ink)
    else GlyphIcon(Glyph.Phone, size = (size.value * 0.5f).toInt(), tint = ink)
}

@Composable
fun Legend(color: Color, label: String, value: String, modifier: Modifier = Modifier, size: Float = 15f) = Row(
    modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
) {
    Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(color))
    Label(label, size = size, maxLines = 1)
    Label(value, size = size, weight = 600)
}

/** The little drawn receipt that opens an attached bill. */
@Composable
fun BillCard(title: String, isPdf: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(colors.card).clickable(onClick = onClick)
        .padding(start = 14.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    Column(
        Modifier.size(58.dp, 74.dp).clip(RoundedCornerShape(10.dp)).background(colors.field).padding(horizontal = 9.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        @Composable
        fun Bar(width: Dp, height: Dp, color: Color, modifier: Modifier = Modifier) =
            Box(modifier.size(width, height).clip(CircleShape).background(color))
        Bar(24.dp, 5.dp, colors.ink)
        Bar(40.dp, 3.dp, colors.outline)
        Bar(40.dp, 3.dp, colors.outline)
        Bar(28.dp, 3.dp, colors.outline)
        Bar(18.dp, 6.dp, Amber, Modifier.align(Alignment.End))
    }
    Column(Modifier.weight(1f)) {
        Label(title, size = 17f, weight = 600)
        Label(if (isPdf) "PDF, tap to view" else "Photo, tap to view", size = 14f, color = colors.muted)
    }
    GlyphIcon(Glyph.ChevronRight, size = 22, stroke = 2f)
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Label(text, size = 16f) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = colors.danger) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
)

/** The picker works in UTC days, so convert both ways or the date slips by one in some time zones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(initialMillis: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toMillis()) }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state) }
}
