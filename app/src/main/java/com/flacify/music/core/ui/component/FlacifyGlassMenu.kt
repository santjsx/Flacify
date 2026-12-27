package com.flacify.music.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme

/**
 * Editorial dropdown menu with flat matte surface, crisp 0.75dp hairline border,
 * and sharp 4dp architectural corners.
 */
@Composable
fun FlacifyGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 6.dp),
    properties: PopupProperties = PopupProperties(focusable = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = FlacifyTheme.shapes.small

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier
            .widthIn(min = 188.dp, max = 248.dp)
            .clip(shape)
            .border(FlacifyTheme.glass.borderLight, shape),
        offset = offset,
        shape = shape,
        containerColor = FlacifyTheme.colors.surface,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        border = null,
        properties = properties,
        content = content
    )
}

/**
 * Editorial dropdown menu item with subtle inverted selection indicator and hairline rule.
 */
@Composable
fun FlacifyGlassMenuItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val selectedBg = if (selected) FlacifyTheme.colors.surfaceVariant else Color.Transparent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(selectedBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = if (selected) FlacifyTheme.colors.primaryText else FlacifyTheme.colors.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = text,
                    style = FlacifyTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) FlacifyTheme.colors.primaryText else FlacifyTheme.colors.secondaryText,
                    maxLines = 1
                )
            }

            if (selected) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = FlacifyIcons.Check,
                    contentDescription = "Selected",
                    tint = FlacifyTheme.colors.primaryText,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
}
