package com.flacify.music.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.ui.component.SongRow
import com.flacify.music.core.ui.component.rememberFloatingDockBottomClearance
import com.flacify.music.core.ui.state.FlacifyEmptyStateLayout
import com.flacify.music.core.ui.state.FlacifyStateLoader

enum class SearchFilter(val title: String) {
    ALL("All"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists")
}

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    modifier: Modifier = Modifier
) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val page by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching = query.isNotBlank() && page.query != query.trim()
    val results = if (query.isBlank() || isSearching) emptyList() else page.songs
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val currentSong by viewModel.currentPlayingSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val bottomClearance = rememberFloatingDockBottomClearance(hasActiveTrack = currentSong != null)

    val dismissOnScroll = remember(focusManager) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) focusManager.clearFocus()
                return Offset.Zero
            }
        }
    }

    var selectedFilter by remember { mutableStateOf(SearchFilter.ALL) }

    BackHandler(enabled = query.isNotEmpty()) {
        viewModel.clearQuery()
    }

    val filteredResults = remember(results, selectedFilter, query) {
        if (selectedFilter == SearchFilter.ALL) results
        else {
            results.filter { song ->
                when (selectedFilter) {
                    SearchFilter.SONGS -> song.title.contains(query.trim(), ignoreCase = true)
                    SearchFilter.ALBUMS -> song.albumTitle.contains(query.trim(), ignoreCase = true)
                    SearchFilter.ARTISTS -> song.artistName.contains(query.trim(), ignoreCase = true)
                    SearchFilter.ALL -> true
                }
            }
        }
    }

    val colors = FlacifyTheme.colors

    val auraTextBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)
    val auraBarBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.barBrush(colors.isDark)

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .nestedScroll(dismissOnScroll)
    ) {
        Spacer(modifier = Modifier.height(44.dp))

        Text(
            text = "Search",
            style = FlacifyTheme.typography.displayHero.copy(
                fontSize = 50.sp,
                lineHeight = 50.sp,
                letterSpacing = (-2.2).sp,
                brush = auraTextBrush
            ),
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Bare editorial underline input (zero box fill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 24.dp, end = if (query.isNotEmpty()) 12.dp else 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Song, album, or artist",
                        style = FlacifyTheme.typography.heading2.copy(fontWeight = FontWeight.Normal),
                        color = colors.tertiaryText
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = viewModel::updateQuery,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    textStyle = FlacifyTheme.typography.heading2.copy(
                        color = colors.primaryText,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(com.flacify.music.core.designsystem.theme.FlacifyAura.haloColor(colors.isDark)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { viewModel.clearQuery() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = FlacifyIcons.Close,
                        contentDescription = "Clear search",
                        tint = colors.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(1.5.dp)
                    .background(auraBarBrush)
            )
        } else {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                thickness = 1.dp,
                color = colors.divider
            )
        }

        // Plain-text filter row (stable Medium weight — zero width shift on selection)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchFilter.entries.forEach { filter ->
                val isSelected = filter == selectedFilter
                Column(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { selectedFilter = filter },
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = filter.title,
                        style = if (isSelected) {
                            FlacifyTheme.typography.bodyMedium.copy(brush = auraTextBrush)
                        } else {
                            FlacifyTheme.typography.bodyMedium
                        },
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) androidx.compose.ui.graphics.Color.Unspecified else colors.tertiaryText,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(1.5.dp)
                            .background(
                                if (isSelected) auraBarBrush
                                else SolidColor(androidx.compose.ui.graphics.Color.Transparent)
                            )
                    )
                }
            }
        }

        if (query.isBlank()) {
            Spacer(modifier = Modifier.weight(1f))
        } else if (isSearching) {
            FlacifyStateLoader(text = "Searching…")
        } else if (filteredResults.isEmpty()) {
            FlacifyEmptyStateLayout(
                title = "No results.",
                explanation = "Nothing matched “$query”.",
                icon = FlacifyIcons.Search,
                primaryActionLabel = "Clear",
                onPrimaryAction = {
                    viewModel.clearQuery()
                    focus.requestFocus()
                }
            )
        } else {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                thickness = 0.5.dp,
                color = colors.divider
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomClearance)
            ) {
                items(filteredResults, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSong?.id == song.id && isPlaying,
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.playSong(song)
                        }
                    )
                }
            }
        }
    }
}
