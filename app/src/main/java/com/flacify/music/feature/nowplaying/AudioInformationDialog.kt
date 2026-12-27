package com.flacify.music.feature.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.component.FlacifyGlassDialog

@Composable
fun AudioInformationDialog(
    song: Song,
    onDismiss: () -> Unit
) {
    val format = when {
        song.mimeType.contains("flac", ignoreCase = true) -> "FLAC"
        song.mimeType.contains("wav", ignoreCase = true) -> "WAV (PCM)"
        song.mimeType.contains("alac", ignoreCase = true) -> "ALAC"
        song.mimeType.contains("aiff", ignoreCase = true) -> "AIFF"
        song.mimeType.contains("ogg", ignoreCase = true) -> "OGG Vorbis"
        song.mimeType.contains("opus", ignoreCase = true) -> "Opus"
        song.mimeType.contains("mp4", ignoreCase = true) || song.mimeType.contains("m4a", ignoreCase = true) -> "AAC / MP4"
        song.mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
        else -> song.mimeType.ifBlank { "Audio" }
    }

    FlacifyGlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Audio details",
                style = FlacifyTheme.typography.heading2,
                color = FlacifyTheme.colors.primaryText
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                InfoRow(label = "Title", value = song.title)
                InfoRow(label = "Artist", value = song.artistName)
                InfoRow(label = "Album", value = song.albumTitle)
                if (song.year > 0) InfoRow(label = "Year", value = song.year.toString(), numeric = true)
                InfoRow(label = "Format", value = format, numeric = true)
                if (song.sampleRate > 0) InfoRow(label = "Sample rate", value = "${song.sampleRate} Hz", numeric = true)
                if (song.bitrate > 0) InfoRow(label = "Bitrate", value = "${song.bitrate / 1000} kbps", numeric = true)
                if (song.fileSize > 0) InfoRow(label = "Size", value = "%.2f MB".format(song.fileSize / (1024.0 * 1024.0)), numeric = true)
            }
        },
        confirmButton = {
            Box(
                modifier = Modifier
                    .clip(FlacifyTheme.shapes.micro)
                    .background(FlacifyTheme.colors.accent)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Close",
                    color = FlacifyTheme.colors.onAccent,
                    style = FlacifyTheme.typography.primaryButton,
                    maxLines = 1
                )
            }
        }
    )
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    numeric: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = FlacifyTheme.typography.caption,
                color = FlacifyTheme.colors.tertiaryText
            )
            Text(
                text = value,
                style = if (numeric) FlacifyTheme.typography.playbackTimestamp else FlacifyTheme.typography.caption,
                color = FlacifyTheme.colors.primaryText,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 16.dp)
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
    }
}

