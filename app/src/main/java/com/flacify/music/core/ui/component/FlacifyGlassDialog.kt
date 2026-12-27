package com.flacify.music.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.flacify.music.core.designsystem.theme.FlacifyTheme

/**
 * Editorial modal dialog with flat matte surface, crisp 0.75dp hairline border,
 * sharp 6dp corners, and hairline action bar separator.
 */
@Composable
fun FlacifyGlassDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false)
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxDialogHeight = screenHeight * 0.75f
    val shape = FlacifyTheme.shapes.micro

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        Box(
            modifier = modifier
                .padding(horizontal = FlacifyTheme.spacing.lg)
                .widthIn(min = 280.dp, max = 380.dp)
                .heightIn(max = maxDialogHeight)
                .clip(shape)
                .background(FlacifyTheme.colors.surface)
                .border(FlacifyTheme.glass.borderSubtle, shape = shape)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxDialogHeight)
            ) {
                if (title != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 18.dp)
                    ) {
                        title()
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
                }

                if (text != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 18.dp)
                    ) {
                        text()
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    confirmButton()
                }
            }
        }
    }
}

@Composable
fun ConfirmRemovalDialog(
    title: String,
    message: String,
    action: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    FlacifyGlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                title,
                style = FlacifyTheme.typography.heading2,
                color = FlacifyTheme.colors.primaryText
            )
        },
        text = {
            Text(
                message,
                style = FlacifyTheme.typography.bodyMedium,
                color = FlacifyTheme.colors.secondaryText
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = FlacifyTheme.shapes.micro,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlacifyTheme.colors.error,
                    contentColor = FlacifyTheme.colors.onAccent
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text(action, style = FlacifyTheme.typography.primaryButton, maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    "Cancel",
                    style = FlacifyTheme.typography.primaryButton,
                    color = FlacifyTheme.colors.secondaryText,
                    maxLines = 1
                )
            }
        }
    )
}

