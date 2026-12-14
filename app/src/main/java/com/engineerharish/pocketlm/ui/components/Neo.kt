package com.engineerharish.pocketlm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material.icons.filled.Menu
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.engineerharish.pocketlm.ui.theme.Neo

/**
 * The neubrutalist look: thick ink border + hard offset shadow.
 * [reserve] keeps space for the shadow so pressed buttons don't change size.
 */
fun Modifier.neo(
    color: Color = Neo.Card,
    radius: Dp = Neo.Radius,
    shadow: Dp = Neo.Shadow,
    reserve: Dp = shadow,
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .padding(end = reserve, bottom = reserve)
        .drawBehind {
            if (shadow > 0.dp) {
                val s = shadow.toPx()
                drawRoundRect(
                    color = Neo.Ink,
                    topLeft = Offset(s, s),
                    size = size,
                    cornerRadius = CornerRadius(radius.toPx()),
                )
            }
        }
        .clip(shape)
        .background(color)
        .border(Neo.Border, Neo.Ink, shape)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NeoCard(
    modifier: Modifier = Modifier,
    color: Color = Neo.Card,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 14.dp,
    onLongClick: (() -> Unit)? = null,
    radius: Dp = Neo.Radius,
    content: @Composable ColumnScope.() -> Unit,
) {
    var m = modifier.neo(color, radius = radius)
    if (onLongClick != null) m = m.combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
    else if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(contentPadding), content = content)
}

@Composable
fun NeoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Neo.Yellow,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    small: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shadow = if (small) 3.dp else Neo.Shadow
    val down = pressed && enabled
    Box(
        modifier
            .heightIn(min = if (small) 44.dp else 56.dp)
            .offset(x = if (down) shadow else 0.dp, y = if (down) shadow else 0.dp)
            .neo(
                color = if (enabled) color else Neo.Line,
                radius = 12.dp,
                shadow = if (down || !enabled) 0.dp else shadow,
                reserve = shadow,
            )
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (small) 12.dp else 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = Neo.Ink)
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) Neo.Ink else Neo.InkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NeoIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Neo.Card,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(50.dp)
            .neo(color = if (enabled) color else Neo.Line, radius = 12.dp, shadow = 3.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) Neo.Ink else Neo.InkSoft)
    }
}

/** Set by the main screen: opens the side menu. Null where there is no side menu. */
val LocalOpenDrawer = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun NeoTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val openDrawer = LocalOpenDrawer.current
        if (onBack != null) NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
        else if (openDrawer != null) NeoIconButton(Icons.Filled.Menu, "Menu", openDrawer)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        }
        actions()
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Neo.InkSoft,
        modifier = modifier.padding(top = 10.dp, bottom = 2.dp),
    )
}

@Composable
fun NeoBadge(text: String, color: Color = Neo.Yellow) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .border(2.dp, Neo.Ink, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Neo.Ink)
    }
}

/** A row with a title, helper text and a switch. The whole row is tappable (big touch target). */
@Composable
fun NeoToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (enabled) Neo.Ink else Neo.InkSoft)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        }
        NeoSwitchVisual(checked, enabled)
    }
}

@Composable
private fun NeoSwitchVisual(checked: Boolean, enabled: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .size(width = 56.dp, height = 32.dp)
            .clip(shape)
            .background(if (checked && enabled) Neo.Green else Neo.Line)
            .border(Neo.Border, if (enabled) Neo.Ink else Neo.InkSoft, shape)
            .padding(5.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (enabled) Neo.Ink else Neo.InkSoft),
        )
    }
}

@Composable
fun NeoSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().neo(radius = 12.dp, shadow = 3.dp)) {
        options.forEachIndexed { i, label ->
            Box(
                Modifier
                    .weight(1f)
                    .height(46.dp)
                    .background(if (i == selectedIndex) Neo.Yellow else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontWeight = if (i == selectedIndex) FontWeight.Black else FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            if (i < options.lastIndex) Spacer(Modifier.width(Neo.Border).height(46.dp).background(Neo.Ink))
        }
    }
}

@Composable
fun NeoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    maxLines: Int = 6,
) {
    Box(modifier.neo(radius = 12.dp, shadow = 3.dp).padding(horizontal = 12.dp, vertical = 12.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Neo.Ink),
            cursorBrush = SolidColor(Neo.Ink),
            minLines = minLines,
            maxLines = maxLines,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Neo.InkSoft)
                inner()
            },
        )
    }
}

@Composable
fun NeoProgress(fraction: Float, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(16.dp)
            .clip(shape)
            .background(Neo.Line)
            .border(2.dp, Neo.Ink, shape),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(16.dp)
                .background(Neo.Yellow),
        )
    }
}

@Composable
fun NeoSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
    help: String? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            NeoBadge(valueText, Neo.Card)
        }
        if (help != null) Text(help, style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Neo.Ink,
                activeTrackColor = Neo.Ink,
                inactiveTrackColor = Neo.Line,
                activeTickColor = Neo.Ink,
                inactiveTickColor = Neo.InkSoft,
            ),
        )
    }
}

@Composable
fun NeoDivider() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(2.dp)
            .background(Neo.Line),
    )
}
