package com.flacify.music.core.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.flacify.music.core.designsystem.theme.FlacifyTheme

/**
 * Editorial input field with flat surface fill, sharp hairline borders, and high-contrast ink focus.
 */
@Composable
fun FlacifyGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholderText: String = "",
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    errorMessage: String? = null,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        isError = errorMessage != null,
        supportingText = errorMessage?.let {
            { Text(it, style = FlacifyTheme.typography.caption) }
        },
        enabled = enabled,
        placeholder = {
            Text(
                text = placeholderText,
                style = FlacifyTheme.typography.bodyMedium,
                color = FlacifyTheme.colors.tertiaryText
            )
        },
        textStyle = FlacifyTheme.typography.bodyLarge.copy(color = FlacifyTheme.colors.primaryText),
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = FlacifyTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = FlacifyTheme.colors.accent,
            unfocusedBorderColor = FlacifyTheme.colors.divider,
            focusedContainerColor = FlacifyTheme.colors.background,
            unfocusedContainerColor = FlacifyTheme.colors.background,
            cursorColor = FlacifyTheme.colors.accent,
            errorBorderColor = FlacifyTheme.colors.error,
            errorCursorColor = FlacifyTheme.colors.error,
            errorSupportingTextColor = FlacifyTheme.colors.error,
            focusedTextColor = FlacifyTheme.colors.primaryText,
            unfocusedTextColor = FlacifyTheme.colors.primaryText
        ),
        modifier = modifier.fillMaxWidth()
    )
}
