package com.flacify.music.core.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.navigation.NavigationDestination
import kotlinx.coroutines.launch

private val CoreDockDestinations = listOf(
    NavigationDestination.HOME,
    NavigationDestination.LIBRARY,
    NavigationDestination.MORE
)

/**
 * Dynamic bottom clearance so scrollable content clears the flush editorial bottom rail.
 */
@Composable
fun rememberFloatingDockBottomClearance(hasActiveTrack: Boolean = true): Dp {
    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val railHeight = if (hasActiveTrack) 126.dp else 50.dp
    return navBarsBottom + railHeight + 16.dp
}

/**
 * Flush Swiss editorial bottom rail:
 * - No floating pill box, no shadows, no tab icons.
 * - Permanent 2dp hairline progress slot at top of the fixed 76dp MiniPlayer (CLS = 0).
 * - Pure typographic 3-word navigation bar: Home · Library · Settings.
 */
@Composable
fun UnifiedFloatingDock(
    currentSong: Song?,
    isPlaying: Boolean,
    currentDestination: NavigationDestination,
    onDestinationSelected: (NavigationDestination) -> Unit,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentPositionMs: Long = 0L,
    durationMs: Long = 0L,
    destinations: List<NavigationDestination> = CoreDockDestinations,
) {
    val colors = FlacifyTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .navigationBarsPadding()
    ) {
        // MiniPlayer section (strict fixed 76dp height invariant when active)
        AnimatedVisibility(
            visible = currentSong != null,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                expandFrom = Alignment.Bottom
            ) + fadeIn(),
            exit = shrinkVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                shrinkTowards = Alignment.Bottom
            ) + fadeOut()
        ) {
            if (currentSong != null) {
                EditorialMiniPlayer(
                    song = currentSong,
                    isPlaying = isPlaying,
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    onPlayPauseClick = onPlayPauseClick,
                    onSkipNextClick = onSkipNextClick,
                    onContainerClick = onMiniPlayerClick
                )
            }
        }

        // Razor hairline separator above typographic navigation row
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

        // Pure typographic navigation row (NO icons, NO pill box; locked to 24dp rail)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEachIndexed { index, destination ->
                val selected = destination == currentDestination
                val labelColor by animateColorAsState(
                    targetValue = if (selected) colors.primaryText else colors.tertiaryText,
                    animationSpec = tween(durationMillis = 160),
                    label = "navLabelColor"
                )
                val dotAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = tween(durationMillis = 180),
                    label = "navDotAlpha"
                )
                val horizontalAlign = when (index) {
                    0 -> Alignment.Start
                    destinations.lastIndex -> Alignment.End
                    else -> Alignment.CenterHorizontally
                }
                Column(
                    modifier = Modifier
                        .height(48.dp)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onDestinationSelected(destination) }
                        )
                        .padding(
                            start = if (index == 0) 0.dp else 12.dp,
                            end = if (index == destinations.lastIndex) 0.dp else 12.dp
                        ),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = horizontalAlign
                ) {
                    Text(
                        text = destination.label,
                        style = if (selected) {
                            FlacifyTheme.typography.navigationLabel.copy(
                                brush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)
                            )
                        } else {
                            FlacifyTheme.typography.navigationLabel
                        },
                        fontWeight = FontWeight.Medium,
                        color = if (selected) androidx.compose.ui.graphics.Color.Unspecified else labelColor,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 14.dp, height = 2.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(com.flacify.music.core.designsystem.theme.FlacifyAura.barBrush(colors.isDark))
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onContainerClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val barBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.barBrush(colors.isDark)

    // Fixed 76dp total height with permanently reserved 10dp progress bar slot (6 + 2 + 2)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .background(colors.surface)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onContainerClick
            )
    ) {
        // Permanently reserved smooth aura gradient progress bar along top edge (CLS = 0)
        val effectiveDuration = if (durationMs > 0L) durationMs else song.durationMs
        val rawProgress = if (effectiveDuration > 0L) {
            (currentPositionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val smoothProgress = com.flacify.music.core.designsystem.theme.rememberSmoothPlaybackProgress(
            targetFraction = rawProgress,
            resetKey = song.id
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(colors.divider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .graphicsLayer {
                        scaleX = smoothProgress.coerceIn(0f, 1f)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    }
                    .background(barBrush)
            )
        }
        Spacer(Modifier.height(6.dp))

        // Fixed 48dp control row centered inside remaining 66dp (keeps 76dp CLS=0 invariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmoothArtwork(
                    artworkUri = song.artworkUri.takeIf { song.hasValidArtwork },
                    contentDescription = "Album art for ${song.title}",
                    fallbackIconSize = 16.dp,
                    crossfadeMs = 380,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.surfaceVariant)
                )

                Spacer(Modifier.width(12.dp))

                AnimatedContent(
                    targetState = song,
                    contentKey = { it.id },
                    transitionSpec = {
                        (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(200, easing = FastOutSlowInEasing)) { 6 }) togetherWith
                            (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                                slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { -6 })
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    label = "miniPlayerMetaCrossfade"
                ) { displayedSong ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = displayedSong.title,
                            color = colors.primaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeight = 18.sp,
                                letterSpacing = (-0.25).sp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = displayedSong.artistName.ifBlank { "Unknown" },
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeight = 16.sp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                MiniPlayPauseTextButton(
                    isPlaying = isPlaying,
                    onClick = onPlayPauseClick
                )

                MiniNextTextButton(
                    onClick = onSkipNextClick
                )
            }
        }
    }
}

private val MiniTransportEaseOut = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun MiniPlayPauseTextButton(
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val isDark = colors.isDark
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val auraTextBrush = FlacifyAura.textBrush(isDark)
    val auraHalo = FlacifyAura.haloColor(isDark)
    val shape = androidx.compose.ui.graphics.RectangleShape
    val tapFlash = remember { Animatable(0f) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.945f else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) 110 else 280,
            easing = MiniTransportEaseOut
        ),
        label = "miniPlayPauseScale"
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 90 else 320,
            easing = MiniTransportEaseOut
        ),
        label = "miniPlayPausePressGlow"
    )
    val clickIntensity = maxOf(pressGlow, tapFlash.value)

    val restingBorder = if (isDark) {
        Color.White.copy(alpha = if (isPlaying) 0.24f else 0.15f)
    } else {
        colors.primaryText.copy(alpha = if (isPlaying) 0.24f else 0.14f)
    }
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (clickIntensity > 0.08f) {
            auraHalo.copy(alpha = (if (isDark) 0.56f else 0.46f) * clickIntensity.coerceIn(0.45f, 1f))
        } else {
            restingBorder
        },
        animationSpec = tween(durationMillis = 220, easing = MiniTransportEaseOut),
        label = "miniPlayPauseBorder"
    )

    Box(
        modifier = Modifier
            .width(62.dp)
            .height(48.dp)
            .semantics { contentDescription = if (isPlaying) "Pause" else "Play" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    scope.launch {
                        tapFlash.snapTo(1f)
                        tapFlash.animateTo(0f, tween(440, easing = MiniTransportEaseOut))
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(62.dp)
                .height(34.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                if (clickIntensity > 0.01f) {
                    val r = size.width * 0.65f
                    val peak = (if (isDark) 0.24f else 0.18f) * clickIntensity
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to auraHalo.copy(alpha = peak),
                            0.68f to auraHalo.copy(alpha = peak * 0.28f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                }
                val strokePx = 0.5.dp.toPx()
                val inset = strokePx / 2f
                drawRect(
                    color = borderColor,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - strokePx, size.height - strokePx),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
                )
            }

            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    val dir = if (targetState) 8 else -8
                    (slideInVertically(tween(210, easing = MiniTransportEaseOut)) { dir } +
                        fadeIn(tween(180, easing = MiniTransportEaseOut))) togetherWith
                        (slideOutVertically(tween(160, easing = MiniTransportEaseOut)) { -dir } +
                            fadeOut(tween(140, easing = MiniTransportEaseOut)))
                },
                label = "miniPlayPauseFlip"
            ) { playing ->
                val useGradient = playing || clickIntensity > 0.15f
                Text(
                    text = if (playing) "Pause" else "Play",
                    style = FlacifyTheme.typography.button.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.25).sp,
                        brush = if (useGradient) auraTextBrush else null
                    ),
                    color = if (useGradient) Color.Unspecified else colors.primaryText,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MiniNextTextButton(
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val isDark = colors.isDark
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val auraTextBrush = FlacifyAura.textBrush(isDark)
    val auraHalo = FlacifyAura.haloColor(isDark)
    val shape = androidx.compose.ui.graphics.RectangleShape
    val tapFlash = remember { Animatable(0f) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.945f else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) 110 else 280,
            easing = MiniTransportEaseOut
        ),
        label = "miniNextScale"
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 90 else 320,
            easing = MiniTransportEaseOut
        ),
        label = "miniNextPressGlow"
    )
    val nudgeProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) FlacifyTheme.motion.durationMicroExit else FlacifyTheme.motion.durationNormal,
            easing = FlacifyTheme.motion.easeOut
        ),
        label = "miniNextNudge"
    )
    val glow = maxOf(pressGlow, tapFlash.value)
    val showGradient = glow > 0.14f

    val restingBorder = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        colors.primaryText.copy(alpha = 0.14f)
    }
    val motion = FlacifyTheme.motion
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (glow > 0.08f) {
            auraHalo.copy(alpha = (if (isDark) 0.55f else 0.45f) * glow.coerceIn(0.45f, 1f))
        } else {
            restingBorder
        },
        animationSpec = tween(durationMillis = motion.durationNormal, easing = motion.easeOut),
        label = "miniNextBorder"
    )

    Box(
        modifier = Modifier
            .width(54.dp)
            .height(48.dp)
            .semantics { contentDescription = "Skip next" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    scope.launch {
                        tapFlash.snapTo(1f)
                        tapFlash.animateTo(0f, tween(420, easing = motion.easeOut))
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .height(34.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                if (glow > 0.01f) {
                    val r = size.width * 0.65f
                    val peak = (if (isDark) 0.22f else 0.17f) * glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to auraHalo.copy(alpha = peak),
                            0.68f to auraHalo.copy(alpha = peak * 0.28f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                }
                val strokePx = 0.5.dp.toPx()
                val inset = strokePx / 2f
                drawRect(
                    color = borderColor,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - strokePx, size.height - strokePx),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
                )
            }

            Text(
                text = "Next",
                style = FlacifyTheme.typography.button.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.2).sp,
                    brush = if (showGradient) auraTextBrush else null
                ),
                color = if (showGradient) Color.Unspecified else colors.secondaryText,
                maxLines = 1,
                modifier = Modifier.graphicsLayer { translationX = nudgeProgress * 2.dp.toPx() }
            )
        }
    }
}


