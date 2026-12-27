package com.flacify.music.core.ui.state

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.ui.component.FlacifyGlassDialog

/**
 * Confirmation Dialog for Destructive Actions (unified editorial dialog chrome).
 */
@Composable
fun FlacifyDestructiveConfirmDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    dismissLabel: String = "Cancel",
    @Suppress("UNUSED_PARAMETER") icon: ImageVector = FlacifyIcons.Delete,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return

    FlacifyGlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = FlacifyTheme.typography.heading2,
                color = FlacifyTheme.colors.primaryText
            )
        },
        text = {
            Text(
                text = message,
                style = FlacifyTheme.typography.bodyMedium,
                color = FlacifyTheme.colors.secondaryText
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = dismissLabel,
                    color = FlacifyTheme.colors.secondaryText,
                    style = FlacifyTheme.typography.primaryButton
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlacifyTheme.colors.error,
                    contentColor = FlacifyTheme.colors.onAccent
                ),
                shape = FlacifyTheme.shapes.small
            ) {
                Text(
                    text = confirmLabel,
                    style = FlacifyTheme.typography.primaryButton
                )
            }
        }
    )
}

/**
 * Unsaved Changes Confirmation Dialog (unified editorial dialog chrome).
 */
@Composable
fun FlacifyUnsavedChangesDialog(
    visible: Boolean,
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit
) {
    if (!visible) return

    FlacifyGlassDialog(
        onDismissRequest = onKeepEditing,
        title = {
            Text(
                text = "Discard changes?",
                style = FlacifyTheme.typography.heading2,
                color = FlacifyTheme.colors.primaryText
            )
        },
        text = {
            Text(
                text = "You have unsaved changes that will be lost if you leave this screen.",
                style = FlacifyTheme.typography.bodyMedium,
                color = FlacifyTheme.colors.secondaryText
            )
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing) {
                Text(
                    text = "Keep editing",
                    color = FlacifyTheme.colors.secondaryText,
                    style = FlacifyTheme.typography.primaryButton
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDiscard,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlacifyTheme.colors.error,
                    contentColor = FlacifyTheme.colors.onAccent
                ),
                shape = FlacifyTheme.shapes.small
            ) {
                Text(
                    text = "Discard",
                    style = FlacifyTheme.typography.primaryButton
                )
            }
        }
    )
}
