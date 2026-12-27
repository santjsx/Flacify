package com.flacify.music.feature.favorites

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.data.repository.PlaybackRepository
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.component.ConfirmRemovalDialog
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.ui.component.SmoothArtwork
import kotlinx.coroutines.launch

private val CollectionEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Full-canvas Swiss exhibition Favorites screen:
 * zero bottom-sheet slabs, zero drag handles, zero dim scrims.
 * Renders directly on the active theme canvas (pure #000000 OLED in dark mode,
 * warm atmospheric paper in light mode) with numbered archival rows and sharp
 * 0.5.dp square hairline action frames.
 */
@Composable
fun FavoritesSheet(
    songRepository: SongRepository,
    playbackRepository: PlaybackRepository,
    onBrowseSongs: () -> Unit,
    onDismiss: () -> Unit
) {
    val favorites by songRepository.getFavoriteSongs().collectAsStateWithLifecycle(initialValue = emptyList())
    val currentSong by playbackRepository.currentSong.collectAsStateWithLifecycle()
    val isPlaying by playbackRepository.isPlaying.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var songToRemove by remember { mutableStateOf<Song?>(null) }

    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraBarBrush = FlacifyAura.barBrush(colors.isDark)

    val totalMinutes = remember(favorites) {
        (favorites.sumOf { it.durationMs } / 60_000L).toInt()
    }
    val metaLine = remember(favorites.size, totalMinutes) {
        val trackWord = if (favorites.size == 1) "track" else "tracks"
        if (totalMinutes > 0) "${favorites.size} $trackWord  ·  $totalMinutes min"
        else "${favorites.size} $trackWord"
    }

    FlacifyAuraPanel(
        indexLabel = "07 / FAVORITES",
        onDismiss = onDismiss
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Monumental exhibition title + superscript count + real runtime colophon
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 18.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "Favorites",
                        style = FlacifyTheme.typography.displayHero.copy(
                            fontSize = 44.sp,
                            lineHeight = 46.sp,
                            letterSpacing = (-1.8).sp,
                            brush = auraTextBrush
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = favorites.size.toString(),
                        style = FlacifyTheme.typography.playbackTimestamp.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = colors.tertiaryText,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (favorites.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = metaLine,
                        style = FlacifyTheme.typography.playbackTimestamp.copy(
                            fontSize = 11.5.sp,
                            letterSpacing = 0.2.sp
                        ),
                        color = colors.tertiaryText,
                        maxLines = 1
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SquareHairlineAction(
                            label = "Play all →",
                            onClick = { playbackRepository.playSong(favorites.first(), favorites) }
                        )

                        Text(
                            text = "Shuffle",
                            style = FlacifyTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.secondaryText,
                            maxLines = 1,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    val shuffled = favorites.shuffled()
                                    playbackRepository.playSong(shuffled.first(), shuffled)
                                }
                                .padding(vertical = 14.dp, horizontal = 4.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.divider,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            if (favorites.isEmpty()) {
                // Rare asymmetric watermark empty state (zero heart icon, zero centered box)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Column {
                        Text(
                            text = "Saved.",
                            style = FlacifyTheme.typography.displayHero.copy(
                                fontSize = 66.sp,
                                lineHeight = 68.sp,
                                letterSpacing = (-2.6).sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = colors.tertiaryText.copy(alpha = 0.28f),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Mark tracks in the player to keep them here.",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    }

                    Box(modifier = Modifier.padding(bottom = 28.dp)) {
                        SquareHairlineAction(
                            label = "→ Browse songs",
                            onClick = {
                                onDismiss()
                                onBrowseSongs()
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
                ) {
                    itemsIndexed(favorites, key = { _, song -> song.id }) { index, song ->
                        val isRowPlaying = currentSong?.id == song.id && isPlaying
                        ArchivalTrackRow(
                            index = index + 1,
                            song = song,
                            isPlaying = isRowPlaying,
                            auraTextBrush = auraTextBrush,
                            auraBarBrush = auraBarBrush,
                            removeDescription = "Remove ${song.title} from favorites",
                            onClick = { playbackRepository.playSong(song, favorites) },
                            onRemove = { songToRemove = song }
                        )
                    }
                }
            }
        }
    }

    songToRemove?.let { song ->
        ConfirmRemovalDialog(
            title = "Remove favorite?",
            message = "Remove “${song.title}” from favorites?",
            action = "Remove",
            onDismiss = { songToRemove = null },
            onConfirm = {
                scope.launch {
                    songRepository.setFavorite(song.id, false)
                    playbackRepository.updateFavoriteStatus(song.id, false)
                }
                songToRemove = null
            }
        )
    }
}

@Composable
internal fun ArchivalTrackRow(
    index: Int,
    song: Song,
    isPlaying: Boolean,
    auraTextBrush: Brush,
    auraBarBrush: Brush,
    removeDescription: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = FlacifyTheme.colors

    Box(modifier = Modifier.fillMaxWidth()) {
        if (isPlaying) {
            Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .padding(vertical = 12.dp)
                        .width(2.5.dp)
                        .background(auraBarBrush)
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(start = 24.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = index.toString().padStart(2, '0'),
                    style = if (isPlaying) {
                        FlacifyTheme.typography.trackDuration.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            brush = auraTextBrush
                        )
                    } else {
                        FlacifyTheme.typography.trackDuration.copy(fontSize = 11.sp)
                    },
                    color = if (isPlaying) Color.Unspecified else colors.tertiaryText,
                    modifier = Modifier.width(28.dp)
                )

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.surfaceVariant)
                ) {
                    SmoothArtwork(
                        artworkUri = if (song.hasValidArtwork) song.artworkUri else null,
                        contentDescription = song.albumTitle,
                        modifier = Modifier.fillMaxSize(),
                        fallbackIconSize = 18.dp,
                        crossfadeMs = 360
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = if (isPlaying) {
                            FlacifyTheme.typography.songTitle.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                brush = auraTextBrush
                            )
                        } else {
                            FlacifyTheme.typography.songTitle.copy(fontSize = 15.5.sp)
                        },
                        color = if (isPlaying) Color.Unspecified else colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = song.artistName,
                        style = FlacifyTheme.typography.caption.copy(fontSize = 12.sp),
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = song.formattedDuration,
                    style = if (isPlaying) {
                        FlacifyTheme.typography.trackDuration.copy(
                            fontSize = 11.5.sp,
                            brush = auraTextBrush
                        )
                    } else {
                        FlacifyTheme.typography.trackDuration.copy(fontSize = 11.5.sp)
                    },
                    color = if (isPlaying) Color.Unspecified else colors.tertiaryText,
                    maxLines = 1
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button, onClick = onRemove)
                        .semantics { contentDescription = removeDescription },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "—",
                        style = FlacifyTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = colors.tertiaryText
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.divider,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}

@Composable
internal fun SquareHairlineAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    val isDark = colors.isDark
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val auraTextBrush = FlacifyAura.textBrush(isDark)
    val auraHalo = FlacifyAura.haloColor(isDark)

    val tapFlash = remember { Animatable(0f) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = if (isPressed) 100 else 260, easing = CollectionEaseOut),
        label = "squareActionScale"
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 90 else 300, easing = CollectionEaseOut),
        label = "squareActionGlow"
    )
    val intensity = maxOf(pressGlow, tapFlash.value)
    val restingBorder = if (isDark) Color.White.copy(alpha = 0.18f) else colors.primaryText.copy(alpha = 0.18f)
    val borderColor by animateColorAsState(
        targetValue = if (intensity > 0.08f) {
            auraHalo.copy(alpha = (if (isDark) 0.58f else 0.48f) * intensity.coerceIn(0.45f, 1f))
        } else {
            restingBorder
        },
        animationSpec = tween(durationMillis = 200, easing = CollectionEaseOut),
        label = "squareActionBorder"
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RectangleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    scope.launch {
                        tapFlash.snapTo(1f)
                        tapFlash.animateTo(0f, tween(420, easing = CollectionEaseOut))
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            if (intensity > 0.01f) {
                val r = size.width * 0.65f
                val peak = (if (isDark) 0.22f else 0.16f) * intensity
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to auraHalo.copy(alpha = peak),
                        0.7f to auraHalo.copy(alpha = peak * 0.25f),
                        1f to Color.Transparent,
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(size.width / 2f, size.height / 2f)
                )
            }
            val stroke = 0.5.dp.toPx()
            val inset = stroke / 2f
            drawRect(
                color = borderColor,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke)
            )
        }

        Text(
            text = label,
            style = FlacifyTheme.typography.button.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.2).sp,
                brush = auraTextBrush
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}
