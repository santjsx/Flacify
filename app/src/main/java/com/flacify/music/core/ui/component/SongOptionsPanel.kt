package com.flacify.music.core.ui.component

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.AudioQuality
import com.flacify.music.core.model.Song
import com.flacify.music.feature.nowplaying.AudioInformationDialog

/**
 * Full-canvas Swiss exhibition track options overlay.
 * Replaces dim-scrim bottom-sheet slabs with a calm, spacious action sheet
 * directly on the active FlacifyAuraPanel canvas.
 */
@Composable
fun SongOptionsPanel(
    song: Song,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val toast = LocalFlacifyToast.current
    val colors = FlacifyTheme.colors
    var showAudioInfo by remember { mutableStateOf(false) }

    val metaLine = remember(song.id, song.mimeType, song.durationMs, song.fileSize, song.audioQuality) {
        val parts = mutableListOf<String>()
        when (song.audioQuality) {
            AudioQuality.HI_RES_LOSSLESS -> parts.add("HI-RES")
            AudioQuality.LOSSLESS -> parts.add("LOSSLESS")
            null -> Unit
        }
        if (song.durationMs > 0L) parts.add(song.formattedDuration)
        if (song.fileSize > 0L) parts.add("%.1f MB".format(song.fileSize / (1024.0 * 1024.0)))
        parts.joinToString("  ·  ")
    }

    val subtitleLine = remember(song.artistName, song.albumTitle) {
        if (song.albumTitle.isNotBlank()) "${song.artistName}  ·  ${song.albumTitle}" else song.artistName
    }

    FlacifyAuraPanel(
        indexLabel = "TRACK",
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 32.dp)
        ) {
            // Minimal editorial track header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmoothArtwork(
                        artworkUri = song.artworkUri.takeIf { song.hasValidArtwork },
                        contentDescription = "Album art for ${song.title}",
                        fallbackIconSize = 24.dp,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(FlacifyTheme.shapes.micro)
                            .background(colors.surfaceVariant)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = FlacifyTheme.typography.heading2.copy(
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                letterSpacing = (-0.5).sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = colors.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitleLine,
                            style = FlacifyTheme.typography.caption,
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (metaLine.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = metaLine,
                                style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 10.5.sp),
                                color = colors.tertiaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 01 / PLAYBACK
            item {
                OptionGroupHeader("01 / PLAYBACK")
                OptionActionRow(label = "Play now", trailing = "↗") {
                    onDismiss()
                    onPlayNow()
                }
                OptionActionRow(label = "Play next", trailing = "↗") {
                    onPlayNext()
                    onDismiss()
                    toast?.show("Playing next")
                }
                OptionActionRow(label = "Add to queue", trailing = "↗") {
                    onAddToQueue()
                    onDismiss()
                    toast?.show("Added to queue")
                }
            }

            // 02 / LIBRARY
            item {
                Spacer(modifier = Modifier.height(24.dp))
                OptionGroupHeader("02 / LIBRARY")
                OptionActionRow(
                    label = if (song.isFavorite) "Remove favorite" else "Favorite",
                    trailing = if (song.isFavorite) "Saved" else "↗"
                ) {
                    val adding = !song.isFavorite
                    onToggleFavorite()
                    onDismiss()
                    toast?.show(if (adding) "Added to favorites" else "Removed from favorites")
                }
                OptionActionRow(label = "Add to playlist", trailing = "↗") {
                    onDismiss()
                    onAddToPlaylist()
                }
                if (onGoToAlbum != null && song.albumId > 0L) {
                    OptionActionRow(label = "Go to album", trailing = "↗") {
                        onDismiss()
                        onGoToAlbum()
                    }
                }
                if (onGoToArtist != null && song.artistId > 0L) {
                    OptionActionRow(label = "Go to artist", trailing = "↗") {
                        onDismiss()
                        onGoToArtist()
                    }
                }
                if (onRemoveFromPlaylist != null) {
                    OptionActionRow(label = "Remove from playlist", trailing = "", isDestructive = true) {
                        onDismiss()
                        onRemoveFromPlaylist()
                    }
                }
            }

            // 03 / TRACK
            item {
                Spacer(modifier = Modifier.height(24.dp))
                OptionGroupHeader("03 / INFO")
                OptionActionRow(label = "Audio details", trailing = "↗") {
                    showAudioInfo = true
                }
                OptionActionRow(label = "Share", trailing = "↗") {
                    val shareText = if (song.artistName.isNotBlank()) "${song.title} — ${song.artistName}" else song.title
                    runCatching {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, null))
                    }.onFailure {
                        toast?.show("Unable to share")
                    }
                    onDismiss()
                }
            }
        }
    }

    if (showAudioInfo) {
        AudioInformationDialog(
            song = song,
            onDismiss = { showAudioInfo = false }
        )
    }
}

@Composable
private fun OptionGroupHeader(label: String) {
    val colors = FlacifyTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = FlacifyTheme.typography.playbackTimestamp.copy(
                fontSize = 10.sp,
                lineHeight = 14.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium
            ),
            color = colors.tertiaryText,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

@Composable
private fun OptionActionRow(
    label: String,
    trailing: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = FlacifyTheme.typography.bodyLarge.copy(
                    fontSize = 17.5.sp,
                    letterSpacing = (-0.25).sp,
                    fontWeight = FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (isDestructive) colors.error else colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (trailing.isNotEmpty()) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = trailing,
                    style = FlacifyTheme.typography.bodyMedium,
                    color = colors.tertiaryText,
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}
