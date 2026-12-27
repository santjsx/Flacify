package com.flacify.music.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Song

/**
 * Ultra-minimal editorial track row:
 * sharp thumbnail (or track index number inside albums), title + whisper artist only,
 * tabular duration, and quiet overflow control.
 */
@Composable
fun SongRow(
    song: Song,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actionIcon: ImageVector = FlacifyIcons.More,
    actionLabel: String = "Song options",
    showDivider: Boolean = true,
    trackIndex: Int? = null,
    showArtwork: Boolean = trackIndex == null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        val isDark = FlacifyTheme.colors.isDark
        val textBrush = if (isPlaying) {
            com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(isDark)
        } else null
        val dotBrush = if (isPlaying) {
            com.flacify.music.core.designsystem.theme.FlacifyAura.barBrush(isDark)
        } else null

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(
                    start = 24.dp,
                    end = if (onMoreClick != null) 8.dp else 24.dp,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (trackIndex != null) {
                Text(
                    text = trackIndex.toString().padStart(2, '0'),
                    style = if (textBrush != null) {
                        FlacifyTheme.typography.trackDuration.copy(brush = textBrush)
                    } else {
                        FlacifyTheme.typography.trackDuration
                    },
                    color = if (isPlaying) androidx.compose.ui.graphics.Color.Unspecified else FlacifyTheme.colors.tertiaryText,
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.width(28.dp)
                )
            } else if (showArtwork) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(FlacifyTheme.shapes.micro)
                        .background(FlacifyTheme.colors.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (song.hasValidArtwork) {
                        AsyncImage(
                            model = song.artworkUri,
                            contentDescription = "${song.title} artwork",
                            modifier = Modifier.size(40.dp),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = FlacifyIcons.MusicNote,
                            contentDescription = null,
                            tint = FlacifyTheme.colors.tertiaryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPlaying && dotBrush != null) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(FlacifyTheme.shapes.circle)
                                .background(dotBrush)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                    }
                    Text(
                        text = song.title,
                        style = if (textBrush != null) {
                            FlacifyTheme.typography.primaryContentBold.copy(brush = textBrush)
                        } else {
                            FlacifyTheme.typography.songTitle
                        },
                        color = if (isPlaying) androidx.compose.ui.graphics.Color.Unspecified else FlacifyTheme.colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = song.artistName.ifBlank { "Unknown" },
                    style = FlacifyTheme.typography.artistName,
                    color = FlacifyTheme.colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = song.formattedDuration,
                style = if (textBrush != null) {
                    FlacifyTheme.typography.trackDuration.copy(brush = textBrush)
                } else {
                    FlacifyTheme.typography.trackDuration
                },
                color = if (isPlaying) androidx.compose.ui.graphics.Color.Unspecified else FlacifyTheme.colors.tertiaryText
            )

            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = actionLabel,
                        tint = FlacifyTheme.colors.tertiaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                thickness = 0.5.dp,
                color = FlacifyTheme.colors.divider
            )
        }
    }
}
