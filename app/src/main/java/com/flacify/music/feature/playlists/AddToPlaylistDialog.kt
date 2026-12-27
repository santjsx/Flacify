package com.flacify.music.feature.playlists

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Playlist
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.ui.component.LocalFlacifyToast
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
    val toast = LocalFlacifyToast.current
    val scope = rememberCoroutineScope()
    var savingId by remember { mutableStateOf<Long?>(null) }
    var addError by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)

    FlacifyAuraPanel(
        indexLabel = "PLAYLISTS",
        onDismiss = onDismiss,
        trailingActionLabel = if (savingId == null) "New +" else null,
        onTrailingAction = if (savingId == null) ({ showCreateDialog = true }) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = "Add to playlist",
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    letterSpacing = (-1.4).sp,
                    brush = auraTextBrush
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = song.title,
                style = FlacifyTheme.typography.caption,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            addError?.let { msg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = msg,
                    style = FlacifyTheme.typography.caption,
                    color = colors.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

            if (playlists.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "No playlists yet.",
                        style = FlacifyTheme.typography.bodyLarge,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Create one with “New +” above.",
                        style = FlacifyTheme.typography.caption,
                        color = colors.tertiaryText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable(enabled = savingId == null, role = Role.Button) {
                                        if (savingId == null) {
                                            savingId = playlist.id
                                            addError = null
                                            scope.launch {
                                                try {
                                                    onAdd(playlist.id)
                                                    onDismiss()
                                                    toast?.show("Added to ${playlist.name}")
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (_: Exception) {
                                                    addError = "Couldn't add song. Try again."
                                                } finally {
                                                    savingId = null
                                                }
                                            }
                                        }
                                    }
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (savingId == playlist.id) "Adding…" else playlist.name,
                                    style = FlacifyTheme.typography.bodyLarge.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Normal
                                    ),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = "${playlist.trackCount} ↗",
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
