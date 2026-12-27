package com.flacify.music.core.ui.component

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme

@Immutable
private class LoadedArtwork(
    val uri: String,
    val bitmap: Bitmap
) {
    override fun equals(other: Any?): Boolean = other is LoadedArtwork && other.uri == uri
    override fun hashCode(): Int = uri.hashCode()
}

/**
 * Race-free, zero-flash album artwork crossfade:
 * - Decodes incoming artwork completely off the main thread via Coil's ImageLoader.execute().
 * - Keeps the previous cover untouched at 100% opacity until the new cover is fully ready.
 * - Cancels superseded decodes automatically during rapid track skips.
 * - Crossfades smoothly via Compose Crossfade on BOTH disk decodes and memory-cache hits.
 */
@Composable
fun SmoothArtwork(
    artworkUri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackIconSize: Dp = 44.dp,
    crossfadeMs: Int = 520
) {
    val context = LocalContext.current
    val colors = FlacifyTheme.colors
    var settledArt by remember { mutableStateOf<LoadedArtwork?>(null) }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            settledArt = null
            return@LaunchedEffect
        }
        // Same album / same URI: stay completely motionless with zero flicker
        if (settledArt?.uri == artworkUri) return@LaunchedEffect

        val request = ImageRequest.Builder(context)
            .data(artworkUri)
            .memoryCacheKey(artworkUri)
            .allowHardware(true)
            .build()

        when (val result = context.imageLoader.execute(request)) {
            is SuccessResult -> {
                val drawable = result.drawable
                val bitmap = (drawable as? BitmapDrawable)?.bitmap?.takeIf { !it.isRecycled }
                    ?: runCatching {
                        if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                            drawable.toBitmap()
                        } else null
                    }.getOrNull()

                settledArt = bitmap?.takeIf { !it.isRecycled }?.let {
                    LoadedArtwork(uri = artworkUri, bitmap = it)
                }
            }
            is ErrorResult -> {
                settledArt = null
            }
        }
    }

    Crossfade(
        targetState = settledArt,
        animationSpec = tween(durationMillis = crossfadeMs, easing = FastOutSlowInEasing),
        modifier = modifier,
        label = "smoothArtworkCrossfade"
    ) { art ->
        val safeBitmap = art?.bitmap?.takeIf { !it.isRecycled }
        if (safeBitmap != null) {
            val imageBitmap = remember(safeBitmap) { safeBitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FlacifyIcons.MusicNote,
                    contentDescription = null,
                    tint = colors.tertiaryText,
                    modifier = Modifier.size(fallbackIconSize)
                )
            }
        }
    }
}
