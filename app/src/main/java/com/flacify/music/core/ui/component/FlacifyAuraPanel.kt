package com.flacify.music.core.ui.component

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.flacify.music.core.designsystem.theme.FlacifyAuraBackdrop
import com.flacify.music.core.designsystem.theme.FlacifyTheme

/**
 * Full-canvas Swiss exhibition overlay replacing generic gray-scrim bottom-sheet slabs.
 * Renders directly onto the app's living aura backdrop (pure OLED #000000 in dark mode,
 * warm #ECEBE6 paper in light mode) with a whisper monospace index header.
 *
 * Configures the Dialog's own window directly for true edge-to-edge transparency and
 * matches the host Activity's status/navigation bar insets so OEM skins never draw a
 * gray status bar scrim or let gesture bars overlap bottom controls.
 */
@Composable
fun FlacifyAuraPanel(
    indexLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = FlacifyTheme.colors
    val motion = FlacifyTheme.motion
    val reducedMotion = com.flacify.music.core.designsystem.theme.LocalReducedMotion.current
    val isLightBackground = !colors.isDark
    val entrance = remember { Animatable(if (reducedMotion) 1f else 0f) }

    // Capture reliable edge-to-edge insets from the host Activity window before entering Dialog
    val hostTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hostBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            entrance.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = motion.durationPanel, easing = motion.easeOut)
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        // Configure the DialogWindow itself (not just activity.window) so there is zero
        // gray dim scrim, transparent system bars, and proper icon luminance.
        ConfigureFullCanvasDialogWindow(isLightBackground = isLightBackground)

        val dialogTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val dialogBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val safeTopPadding = maxOf(dialogTopInset, hostTopInset)
        val safeBottomPadding = maxOf(dialogBottomInset, hostBottomInset)

        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = entrance.value
                    translationY = if (reducedMotion) 0f else (1f - entrance.value) * 28.dp.toPx()
                }
        ) {
            FlacifyAuraBackdrop(intensity = 0.95f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = safeTopPadding, bottom = safeBottomPadding)
            ) {
                // Whisper catalogue index header (zero drag handle pill, zero heavy box)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = indexLabel,
                        style = FlacifyTheme.typography.playbackTimestamp.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = colors.tertiaryText
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (trailingActionLabel != null && onTrailingAction != null) {
                            Text(
                                text = trailingActionLabel,
                                style = FlacifyTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.secondaryText,
                                maxLines = 1,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable(onClick = onTrailingAction)
                                    .padding(vertical = 14.dp, horizontal = 4.dp)
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                        }

                        Text(
                            text = "Close",
                            style = FlacifyTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.primaryText,
                            maxLines = 1,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(onClick = onDismiss)
                                .padding(vertical = 14.dp)
                        )
                    }
                }

                content()
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun ConfigureFullCanvasDialogWindow(isLightBackground: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isLightBackground) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setDimAmount(0f)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = isLightBackground
            controller.isAppearanceLightNavigationBars = isLightBackground
        }
        onDispose {}
    }
}
