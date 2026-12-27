package com.flacify.music.feature.playlists

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Playlist
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.component.FlacifyGlassSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AddToPlaylistSheet(
    song: Song,
    playlistRepository: PlaylistRepository,
    onDismiss: () -> Unit
) {
    val playlists by playlistRepository.getAllPlaylists().collectAsStateWithLifecycle(initialValue = emptyList())
    AddToPlaylistSheet(
        song = song,
        playlists = playlists,
        onAdd = { playlistRepository.addSongToPlaylist(it, song.id) },
        onCreate = { playlistRepository.createPlaylist(it, song.id) },
        onDismiss = onDismiss
    )
}

@Composable
fun AddToPlaylistSheet(
    song: Song,
    playlists: List<Playlist>,
    onAdd: suspend (Long) -> Unit,
    onCreate: suspend (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var savingId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val colors = FlacifyTheme.colors

    FlacifyGlassSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Add to playlist",
                        style = FlacifyTheme.typography.heading2,
                        color = colors.primaryText
                    )
                    Text(
                        text = song.title,
                        style = FlacifyTheme.typography.caption,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "New +",
                    style = FlacifyTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.primaryText,
                    modifier = Modifier
                        .clickable(enabled = savingId == null) { showCreateDialog = true }
                        .padding(vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = savingId == null) {
                                    if (savingId == null) {
                                        savingId = playlist.id
                                        scope.launch {
                                            try {
                                                onAdd(playlist.id)
                                                Toast.makeText(context, "Added to ${playlist.name}", Toast.LENGTH_SHORT).show()
                                                onDismiss()
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "Couldn't add song.", Toast.LENGTH_SHORT).show()
                                            } finally {
                                                savingId = null
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = 17.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (savingId == playlist.id) "Adding…" else playlist.name,
                                style = FlacifyTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                color = colors.primaryText
                            )
                            Text(
                                text = playlist.trackCount.toString(),
                                style = FlacifyTheme.typography.trackDuration,
                                color = colors.tertiaryText
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NewPlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = onCreate,
            onCreated = {
                showCreateDialog = false
                onDismiss()
            },
            addSong = true
        )
    }
}
