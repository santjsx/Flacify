package com.flacify.music.core.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.designsystem.theme.LocalReducedMotion
import kotlinx.coroutines.delay

@Immutable
data class FlacifyToastMessage(
    val text: String,
    val id: Int
)

@Stable
class FlacifyToastState {
    var current by mutableStateOf<FlacifyToastMessage?>(null)
        private set

    private var nextId by mutableIntStateOf(0)

    fun show(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        nextId += 1
        current = FlacifyToastMessage(text = trimmed, id = nextId)
    }

    fun dismiss() {
        current = null
    }
}

val LocalFlacifyToast = staticCompositionLocalOf<FlacifyToastState?> { null }

/**
 * Editorial in-app toast anchored cleanly above the floating dock
 * (never overlaps the MiniPlayer or bottom navigation).
 * Sharp hairline geometry with a 2dp aura accent bar on the left edge.
 */
@Composable
fun FlacifyToastHost(
    state: FlacifyToastState,
    hasActiveTrack: Boolean,
    modifier: Modifier = Modifier
) {
    val active = state.current
    var lastMessage by remember { mutableStateOf<FlacifyToastMessage?>(null) }
    if (active != null) {
        lastMessage = active
    }

    LaunchedEffect(active?.id) {
        if (active != null) {
            delay(2200L)
            if (state.current?.id == active.id) {
                state.dismiss()
            }
        }
    }

    val colors = FlacifyTheme.colors
    val motion = FlacifyTheme.motion
    val reducedMotion = LocalReducedMotion.current
    val bottomPadding = rememberFloatingDockBottomClearance(hasActiveTrack = hasActiveTrack) - 10.dp
    val surfaceColor = if (colors.isDark) Color(0xFF141416) else colors.surface
    val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else colors.divider
    val barBrush = FlacifyAura.verticalBarBrush(colors.isDark)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = bottomPadding.coerceAtLeast(16.dp)),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = active != null,
            enter = if (reducedMotion) {
                fadeIn(tween(motion.durationFast, easing = motion.easeOut))
            } else {
                fadeIn(tween(180, easing = motion.easeOut)) +
                    slideInVertically(tween(180, easing = motion.easeOut)) { 18 }
            },
            exit = if (reducedMotion) {
                fadeOut(tween(120, easing = motion.easeOut))
            } else {
                fadeOut(tween(140, easing = motion.easeOut)) +
                    slideOutVertically(tween(140, easing = motion.easeOut)) { 14 }
            }
        ) {
            val message = lastMessage?.text.orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(surfaceColor, RectangleShape)
                    .border(0.5.dp, borderColor, RectangleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state::dismiss
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(44.dp)
                        .background(barBrush)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = message,
                    style = FlacifyTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp)
                )
            }
        }
    }
}
