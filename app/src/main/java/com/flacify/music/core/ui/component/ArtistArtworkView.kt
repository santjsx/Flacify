package com.flacify.music.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.flacify.music.core.data.artist.ArtistNormalizer
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Artist
import java.io.File

/**
 * Square editorial artist photograph container with strict fixed geometry (CLS = 0).
 *
 * Exact fallback priority:
 * 1. User-selected artist image
 * 2. Verified cached artist portrait
 * 3. Deterministic local album artwork fallback
 * 4. Neutral square Unicode-safe initials placeholder (or neutral icon for Unknown Artist)
 */
@Composable
fun ArtistArtworkView(
    artist: Artist,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 4.dp,
    targetDecodePx: Int? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val colors = FlacifyTheme.colors

    val decodePx = targetDecodePx ?: with(density) {
        size.roundToPx().coerceIn(128, 768)
    }

    val resolvedModel: Any? = remember(
        artist.userImageUri,
        artist.cachedImagePath,
        artist.fallbackAlbumArtUri,
        artist.isUnknown
    ) {
        when {
            !artist.userImageUri.isNullOrBlank() -> {
                val uri = artist.userImageUri
                if (uri.startsWith("/")) File(uri) else uri
            }
            !artist.cachedImagePath.isNullOrBlank() -> {
                val file = File(artist.cachedImagePath)
                if (file.exists()) file else artist.fallbackAlbumArtUri
            }
            !artist.isUnknown && artist.fallbackAlbumArtUri != null -> artist.fallbackAlbumArtUri
            else -> null
        }
    }

    val shape = remember(cornerRadius) { androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius) }

    Box(
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .clip(shape)
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        // Always keep neutral initials/icon rendered underneath so rapid scrolling
        // never triggers subcomposition overhead or blank flashes.
        ArtistInitialsPlaceholder(artist = artist, containerSize = size)

        if (resolvedModel != null) {
            val request = remember(resolvedModel, artist.artworkCacheKey, decodePx) {
                ImageRequest.Builder(context)
                    .data(resolvedModel)
                    .memoryCacheKey("${artist.artworkCacheKey}_$decodePx")
                    .diskCacheKey("${artist.artworkCacheKey}_$decodePx")
                    .size(decodePx, decodePx)
                    .crossfade(150)
                    .allowHardware(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = "${artist.name} image",
                contentScale = ContentScale.Crop,
                // Upper-center framing keeps heads/faces visible on portrait artist photos
                alignment = androidx.compose.ui.BiasAlignment(0f, -0.65f),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ArtistInitialsPlaceholder(
    artist: Artist,
    containerSize: Dp
) {
    val colors = FlacifyTheme.colors
    val initials = remember(artist.name, artist.isUnknown) {
        ArtistNormalizer.extractInitials(artist.name, artist.isUnknown)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (artist.isUnknown) {
            val iconSize = (containerSize.value * 0.40f).coerceIn(18f, 44f).dp
            Icon(
                imageVector = FlacifyIcons.Artist,
                contentDescription = null,
                tint = colors.tertiaryText,
                modifier = Modifier.size(iconSize)
            )
        } else {
            val fontSize = (containerSize.value * 0.30f).coerceIn(14f, 40f).sp
            Text(
                text = initials,
                style = FlacifyTheme.typography.heading2.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.3).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
