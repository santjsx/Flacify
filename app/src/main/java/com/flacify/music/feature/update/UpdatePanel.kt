package com.flacify.music.feature.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flacify.music.BuildConfig
import com.flacify.music.R
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.update.ReleaseInfo
import com.flacify.music.core.update.UpdateState

/**
 * Full-canvas Swiss exhibition OTA update overlay matching Flacify's visual system.
 * Uses a single GPU-composited scaleX progress bar, locked 52dp button footprint (CLS = 0),
 * and respects [FORCE_UPDATE] by locking dismiss/skip/back controls.
 */
@Composable
fun UpdatePanel(
    state: UpdateState,
    onStartDownload: (ReleaseInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onSnooze: (ReleaseInfo) -> Unit,
    onSkip: (ReleaseInfo) -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val release: ReleaseInfo? = when (state) {
        is UpdateState.UpdateAvailable -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.Verifying -> state.release
        is UpdateState.PermissionRequired -> state.release
        is UpdateState.ReadyToInstall -> state.release
        is UpdateState.Error -> state.release
        else -> null
    }
    val isForced = release?.isForceUpdate == true

    // Prevent hardware back from dismissing mandatory updates or active verification
    BackHandler(enabled = isForced || state is UpdateState.Verifying) {
        // Intentionally blocked
    }

    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraBarBrush = FlacifyAura.barBrush(colors.isDark)

    val canClose = !isForced && state !is UpdateState.Verifying
    val indexLabel = when {
        isForced -> "REQUIRED UPDATE"
        state is UpdateState.Error -> "UPDATE ERROR"
        state is UpdateState.PermissionRequired -> "PERMISSION"
        else -> "UPDATE"
    }

    FlacifyAuraPanel(
        indexLabel = indexLabel,
        onDismiss = { if (canClose) onDismiss() },
        trailingActionLabel = if (state is UpdateState.Downloading) "Cancel" else null,
        onTrailingAction = if (state is UpdateState.Downloading) onCancelDownload else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.accent)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isForced) "Update required" else "Update available",
                        style = FlacifyTheme.typography.displayHero.copy(
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            letterSpacing = (-1.1).sp,
                            brush = auraTextBrush
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (release != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val meta = buildList {
                            add("v${BuildConfig.VERSION_NAME} → v${release.versionName}")
                            if (release.publishedAt.isNotBlank()) add(release.publishedAt)
                            if (release.apkAsset.sizeBytes > 0L) add(formatSize(release.apkAsset.sizeBytes))
                        }.joinToString("  ·  ")
                        Text(
                            text = meta,
                            style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.5.sp),
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

            // Scrollable changelog / state detail area
            val changelogLines = remember(release?.changelog) {
                parseChangelogLines(release?.changelog.orEmpty())
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 18.dp)
            ) {
                when (state) {
                    is UpdateState.Error -> {
                        item {
                            Text(
                                text = "Unable to complete update",
                                style = FlacifyTheme.typography.heading2,
                                color = colors.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = state.message,
                                style = FlacifyTheme.typography.bodyLarge,
                                color = colors.primaryText
                            )
                        }
                    }

                    is UpdateState.PermissionRequired -> {
                        item {
                            Text(
                                text = "Allow installs from Flacify",
                                style = FlacifyTheme.typography.heading2,
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Android requires permission to install updates downloaded outside the Play Store. Grant access and return — installation starts automatically.",
                                style = FlacifyTheme.typography.bodyLarge,
                                color = colors.secondaryText
                            )
                        }
                    }

                    else -> {
                        if (changelogLines.isNotEmpty()) {
                            items(changelogLines) { line ->
                                when (line.kind) {
                                    ChangelogKind.HEADING -> {
                                        Text(
                                            text = line.text,
                                            style = FlacifyTheme.typography.playbackTimestamp.copy(
                                                fontSize = 10.5.sp,
                                                letterSpacing = 1.2.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = colors.tertiaryText,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                                        )
                                    }
                                    ChangelogKind.BULLET -> {
                                        Row(
                                            modifier = Modifier.padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = "—",
                                                style = FlacifyTheme.typography.bodyMedium,
                                                color = colors.tertiaryText,
                                                modifier = Modifier.width(20.dp)
                                            )
                                            Text(
                                                text = line.text,
                                                style = FlacifyTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                                color = colors.primaryText,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    ChangelogKind.TEXT -> {
                                        Text(
                                            text = line.text,
                                            style = FlacifyTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                            color = colors.secondaryText,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        } else if (release != null) {
                            item {
                                Text(
                                    text = release.title,
                                    style = FlacifyTheme.typography.bodyLarge,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }
                }
            }

            // Permanently reserved download telemetry slot (CLS = 0)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                if (state is UpdateState.Downloading) {
                    val p = state.progress
                    val frac = if (p.totalBytes > 0L) (p.bytesDownloaded.toFloat() / p.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.divider)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .graphicsLayer {
                                    scaleX = frac
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .background(auraBarBrush)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val leftText = "${p.percent}%  ·  ${formatSize(p.bytesDownloaded)} / ${formatSize(p.totalBytes)}"
                        val rightText = buildList {
                            if (p.bytesPerSecond > 0L) add("${formatSize(p.bytesPerSecond)}/s")
                            p.etaSeconds?.let { add("${it}s left") }
                        }.joinToString("  ·  ")
                        Text(
                            text = leftText,
                            style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.sp),
                            color = colors.primaryText,
                            maxLines = 1
                        )
                        Text(
                            text = rightText,
                            style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.sp),
                            color = colors.tertiaryText,
                            maxLines = 1
                        )
                    }
                } else {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                }
            }

            // Locked 52dp primary CTA footprint (zero CLS across state swaps)
            val primaryLabel = when (state) {
                is UpdateState.UpdateAvailable -> "Update now"
                is UpdateState.Downloading -> "Downloading…"
                is UpdateState.Verifying -> "Verifying integrity…"
                is UpdateState.PermissionRequired -> "Grant permission"
                is UpdateState.ReadyToInstall -> "Install update"
                is UpdateState.Error -> if (state.canRetry) "Retry" else "Close"
                else -> "Update now"
            }
            val primaryEnabled = state !is UpdateState.Downloading && state !is UpdateState.Verifying

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(FlacifyTheme.shapes.micro)
                    .background(if (primaryEnabled) colors.accent else colors.disabledState)
                    .clickable(enabled = primaryEnabled, role = Role.Button) {
                        when (state) {
                            is UpdateState.UpdateAvailable -> onStartDownload(state.release)
                            is UpdateState.PermissionRequired -> onInstall()
                            is UpdateState.ReadyToInstall -> onInstall()
                            is UpdateState.Error -> when {
                                !state.canRetry -> onDismiss()
                                state.release != null -> onStartDownload(state.release)
                                else -> onRetryCheck()
                            }
                            else -> Unit
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = primaryLabel,
                    style = FlacifyTheme.typography.primaryButton.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (primaryEnabled) colors.onAccent else colors.tertiaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Respectful secondary controls (hidden for [FORCE_UPDATE] releases)
            if (release != null && !isForced && state is UpdateState.UpdateAvailable) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Later",
                        style = FlacifyTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable(role = Role.Button) { onSnooze(release) }
                            .padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                    Text(
                        text = "Skip this version",
                        style = FlacifyTheme.typography.bodyMedium,
                        color = colors.tertiaryText,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable(role = Role.Button) { onSkip(release) }
                            .padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

private enum class ChangelogKind { HEADING, BULLET, TEXT }
private data class ChangelogLine(val kind: ChangelogKind, val text: String)

private fun parseChangelogLines(markdown: String): List<ChangelogLine> {
    if (markdown.isBlank()) return emptyList()
    return markdown.lineSequence()
        .map { it.trim() }
        .filter { line ->
            line.isNotEmpty() &&
                !line.equals("[FORCE_UPDATE]", ignoreCase = true) &&
                !line.startsWith("min_supported_version:", ignoreCase = true)
        }
        .map { line ->
            when {
                line.startsWith("#") -> ChangelogLine(ChangelogKind.HEADING, stripInlineMarkdown(line.trimStart('#').trim()).uppercase())
                line.startsWith("- ") || line.startsWith("* ") -> ChangelogLine(ChangelogKind.BULLET, stripInlineMarkdown(line.drop(2)))
                else -> ChangelogLine(ChangelogKind.TEXT, stripInlineMarkdown(line))
            }
        }
        .toList()
}

private fun stripInlineMarkdown(raw: String): String {
    return raw
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.0f KB".format(kb)
    val mb = kb / 1024.0
    return "%.1f MB".format(mb)
}
