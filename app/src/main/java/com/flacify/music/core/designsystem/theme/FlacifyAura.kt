package com.flacify.music.core.designsystem.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Immutable gradient palette definition with pre-cached Brush instances
 * (zero per-frame allocation) and mathematically calibrated contrast ramps
 * for both True OLED Pure Black (#000000) and Warm Paper (#ECEBE6).
 */
@Immutable
data class AuraPalette(
    val darkTextColors: List<Color>,
    val darkBarColors: List<Color>,
    val lightTextColors: List<Color>,
    val lightBarColors: List<Color>,
    val lightBloomPrimary: Color,
    val lightBloomSecondary: Color,
    val lightBloomAccent: Color,
    val darkHead: Color,
    val darkHalo: Color,
    val lightHead: Color,
    val lightHalo: Color,
    val swatchColors: List<Color>
) {
    val darkTextBrush: Brush = Brush.linearGradient(colors = darkTextColors)
    val lightTextBrush: Brush = Brush.linearGradient(colors = lightTextColors)
    val darkBarBrush: Brush = Brush.horizontalGradient(colors = darkBarColors)
    val lightBarBrush: Brush = Brush.horizontalGradient(colors = lightBarColors)
    val darkVerticalBarBrush: Brush = Brush.verticalGradient(colors = darkBarColors.reversed())
    val lightVerticalBarBrush: Brush = Brush.verticalGradient(colors = lightBarColors.reversed())
    val swatchBrush: Brush = Brush.horizontalGradient(colors = swatchColors)
}

/**
 * Curated Flacify gradient themes: default Cobalt Aura plus all 9 user-supplied
 * gallery reference palettes, each tuned for crisp WCAG readability on both
 * OLED Black Dark Mode and Warm Paper Light Mode.
 */
enum class AuraTheme(
    val displayName: String,
    val mood: String,
    val palette: AuraPalette
) {
    COBALT_AURA(
        displayName = "Cobalt Aura",
        mood = "Cobalt · Cyan",
        palette = AuraPalette(
            darkTextColors = listOf(DarkAuraStart, DarkAuraMid, DarkAuraEnd),
            darkBarColors = listOf(DarkAuraStart, DarkAuraMid, DarkAuraEnd),
            lightTextColors = listOf(LightAuraTextStart, LightAuraTextMid, LightAuraTextEnd),
            lightBarColors = listOf(LightAuraBarStart, LightAuraBarMid, LightAuraBarEnd),
            lightBloomPrimary = LightAuraBloomCyan,
            lightBloomSecondary = LightAuraBloomCobalt,
            lightBloomAccent = LightAuraBloomAzure,
            darkHead = DarkAuraEnd,
            darkHalo = DarkAuraMid,
            lightHead = LightAuraBarEnd,
            lightHalo = LightAuraBarMid,
            swatchColors = listOf(Color(0xFF1F2EB8), Color(0xFF2095F2), Color(0xFF6DD8FF))
        )
    ),
    AURORA_SKIES(
        displayName = "Aurora Skies",
        mood = "Mint · Violet",
        palette = AuraPalette(
            // #0A2D43 · #56FFA4 · #B084FF · #79C7FF
            darkTextColors = listOf(Color(0xFF56FFA4), Color(0xFF79C7FF), Color(0xFFB084FF)),
            darkBarColors = listOf(Color(0xFF56FFA4), Color(0xFF79C7FF), Color(0xFFB084FF)),
            lightTextColors = listOf(Color(0xFF047A4F), Color(0xFF0B63A3), Color(0xFF6E33CC)),
            lightBarColors = listOf(Color(0xFF0EA66C), Color(0xFF3E9BF0), Color(0xFF8C56E8)),
            lightBloomPrimary = Color(0xFF56FFA4),
            lightBloomSecondary = Color(0xFFB084FF),
            lightBloomAccent = Color(0xFF79C7FF),
            darkHead = Color(0xFFB084FF),
            darkHalo = Color(0xFF56FFA4),
            lightHead = Color(0xFF8C56E8),
            lightHalo = Color(0xFF20B883),
            swatchColors = listOf(Color(0xFF0A2D43), Color(0xFF56FFA4), Color(0xFFB084FF), Color(0xFF79C7FF))
        )
    ),
    EID_SERENITY(
        displayName = "Eid Serenity",
        mood = "Teal · Cream",
        palette = AuraPalette(
            // #20B2AA · #FFF8DC
            darkTextColors = listOf(Color(0xFF2DD4BF), Color(0xFF8FE8DC), Color(0xFFFFF0BA)),
            darkBarColors = listOf(Color(0xFF20B2AA), Color(0xFF8FE8DC), Color(0xFFFFF0BA)),
            lightTextColors = listOf(Color(0xFF0A766F), Color(0xFF0E6B66), Color(0xFF7D6214)),
            lightBarColors = listOf(Color(0xFF149E97), Color(0xFF4CC9C1), Color(0xFFCBB168)),
            lightBloomPrimary = Color(0xFF20B2AA),
            lightBloomSecondary = Color(0xFFFFF0B8),
            lightBloomAccent = Color(0xFF6FE0D8),
            darkHead = Color(0xFFFFF0BA),
            darkHalo = Color(0xFF2DD4BF),
            lightHead = Color(0xFF149E97),
            lightHalo = Color(0xFF20B2AA),
            swatchColors = listOf(Color(0xFF20B2AA), Color(0xFF9BE6DC), Color(0xFFFFF8DC))
        )
    ),
    SNOWY_SKY(
        displayName = "Snowy Sky",
        mood = "Ice · Sky",
        palette = AuraPalette(
            // #FFFFFF · #BBDEFB · #A6ECFF
            darkTextColors = listOf(Color(0xFF6ED4FF), Color(0xFFA8E2FF), Color(0xFFFFFFFF)),
            darkBarColors = listOf(Color(0xFF5CC8FF), Color(0xFFBBDEFB), Color(0xFFFFFFFF)),
            lightTextColors = listOf(Color(0xFF026A9E), Color(0xFF0A5E9E), Color(0xFF2F6E96)),
            lightBarColors = listOf(Color(0xFF26A8E8), Color(0xFF6BC5F8), Color(0xFF92DAFF)),
            lightBloomPrimary = Color(0xFFA6ECFF),
            lightBloomSecondary = Color(0xFFBBDEFB),
            lightBloomAccent = Color(0xFFD6F4FF),
            darkHead = Color(0xFFFFFFFF),
            darkHalo = Color(0xFFA6ECFF),
            lightHead = Color(0xFF26A8E8),
            lightHalo = Color(0xFF59BFFF),
            swatchColors = listOf(Color(0xFFFFFFFF), Color(0xFFBBDEFB), Color(0xFFA6ECFF))
        )
    ),
    WINTER_CHILL(
        displayName = "Winter Chill",
        mood = "Mist · Frost",
        palette = AuraPalette(
            // #ADD8E6 · #FFFFFF
            darkTextColors = listOf(Color(0xFF7AC5DD), Color(0xFFBCE4F0), Color(0xFFFFFFFF)),
            darkBarColors = listOf(Color(0xFF7AC5DD), Color(0xFFADD8E6), Color(0xFFFFFFFF)),
            lightTextColors = listOf(Color(0xFF1B6985), Color(0xFF2B738A), Color(0xFF426F80)),
            lightBarColors = listOf(Color(0xFF3E8FA8), Color(0xFF78BBD0), Color(0xFFAAD6E4)),
            lightBloomPrimary = Color(0xFFADD8E6),
            lightBloomSecondary = Color(0xFFD4ECF5),
            lightBloomAccent = Color(0xFFE6F6FB),
            darkHead = Color(0xFFFFFFFF),
            darkHalo = Color(0xFFADD8E6),
            lightHead = Color(0xFF3E8FA8),
            lightHalo = Color(0xFF69AFC6),
            swatchColors = listOf(Color(0xFFADD8E6), Color(0xFFDCEFF6), Color(0xFFFFFFFF))
        )
    ),
    STARRY_NIGHT(
        displayName = "Starry Night",
        mood = "Navy · Steel",
        palette = AuraPalette(
            // #0C1446 · #2B5C92 · #B3CDE0 · #FFFFFF
            darkTextColors = listOf(Color(0xFF5C8CE8), Color(0xFF8FB8F0), Color(0xFFE6F1FA)),
            darkBarColors = listOf(Color(0xFF3E70C9), Color(0xFF7BAAD9), Color(0xFFDCEAF7)),
            lightTextColors = listOf(Color(0xFF0C1446), Color(0xFF1D497C), Color(0xFF356282)),
            lightBarColors = listOf(Color(0xFF0C1446), Color(0xFF2B5C92), Color(0xFF7BA5C9)),
            lightBloomPrimary = Color(0xFF6B98C7),
            lightBloomSecondary = Color(0xFF2B5C92),
            lightBloomAccent = Color(0xFFB3CDE0),
            darkHead = Color(0xFFE6F1FA),
            darkHalo = Color(0xFF6A99E8),
            lightHead = Color(0xFF2B5C92),
            lightHalo = Color(0xFF4275B0),
            swatchColors = listOf(Color(0xFF0C1446), Color(0xFF2B5C92), Color(0xFFB3CDE0), Color(0xFFFFFFFF))
        )
    ),
    FROSTY_DAWN(
        displayName = "Frosty Dawn",
        mood = "Lavender · Blush",
        palette = AuraPalette(
            // #E0F7FA · #D1C4E9 · #F8BBD0
            darkTextColors = listOf(Color(0xFF8EEAF2), Color(0xFFCBB8F0), Color(0xFFFFB3CE)),
            darkBarColors = listOf(Color(0xFF8EEAF2), Color(0xFFCBB8F0), Color(0xFFF8BBD0)),
            lightTextColors = listOf(Color(0xFF0D6F7A), Color(0xFF5E4299), Color(0xFFA33362)),
            lightBarColors = listOf(Color(0xFF3EB9C7), Color(0xFF9378CC), Color(0xFFE06E99)),
            lightBloomPrimary = Color(0xFFF8BBD0),
            lightBloomSecondary = Color(0xFFD1C4E9),
            lightBloomAccent = Color(0xFFB8EDF2),
            darkHead = Color(0xFFFFB3CE),
            darkHalo = Color(0xFFCBB8F0),
            lightHead = Color(0xFFE06E99),
            lightHalo = Color(0xFF9E82D6),
            swatchColors = listOf(Color(0xFFE0F7FA), Color(0xFFD1C4E9), Color(0xFFF8BBD0))
        )
    ),
    FROSTY_MINT(
        displayName = "Frosty Mint",
        mood = "Emerald · Lime",
        palette = AuraPalette(
            // #17C662 · #F5FF6C
            darkTextColors = listOf(Color(0xFF2BE07A), Color(0xFF9CF55B), Color(0xFFF5FF6C)),
            darkBarColors = listOf(Color(0xFF17C662), Color(0xFF8DF25A), Color(0xFFF5FF6C)),
            lightTextColors = listOf(Color(0xFF097038), Color(0xFF286E13), Color(0xFF626800)),
            lightBarColors = listOf(Color(0xFF11A852), Color(0xFF64BD22), Color(0xFFB6BD08)),
            lightBloomPrimary = Color(0xFF17C662),
            lightBloomSecondary = Color(0xFFEBF558),
            lightBloomAccent = Color(0xFF7BE870),
            darkHead = Color(0xFFF5FF6C),
            darkHalo = Color(0xFF2BE07A),
            lightHead = Color(0xFF11A852),
            lightHalo = Color(0xFF24BA61),
            swatchColors = listOf(Color(0xFF17C662), Color(0xFF84F05E), Color(0xFFF5FF6C))
        )
    ),
    RADIANT_SUNRISE(
        displayName = "Radiant Sunrise",
        mood = "Coral · Amber",
        palette = AuraPalette(
            // #FF5E5B · #FFC371
            darkTextColors = listOf(Color(0xFFFF6B68), Color(0xFFFF9B6A), Color(0xFFFFC971)),
            darkBarColors = listOf(Color(0xFFFF5E5B), Color(0xFFFF9264), Color(0xFFFFC371)),
            lightTextColors = listOf(Color(0xFFBF2626), Color(0xFFB84316), Color(0xFF9E5B00)),
            lightBarColors = listOf(Color(0xFFE84644), Color(0xFFF27D48), Color(0xFFF2AD3D)),
            lightBloomPrimary = Color(0xFFFF7A70),
            lightBloomSecondary = Color(0xFFFFC371),
            lightBloomAccent = Color(0xFFFFA57A),
            darkHead = Color(0xFFFFC971),
            darkHalo = Color(0xFFFF7568),
            lightHead = Color(0xFFE84644),
            lightHalo = Color(0xFFF27B46),
            swatchColors = listOf(Color(0xFFFF5E5B), Color(0xFFFF9266), Color(0xFFFFC371))
        )
    ),
    PURPLE_LAKE(
        displayName = "Purple Lake",
        mood = "Twilight · Slate",
        palette = AuraPalette(
            // #5E4B8E · #B7C9E0
            darkTextColors = listOf(Color(0xFF9E82E0), Color(0xFF95A8E0), Color(0xFFCFE0F2)),
            darkBarColors = listOf(Color(0xFF8B6FD1), Color(0xFF8AA4DB), Color(0xFFC2D7ED)),
            lightTextColors = listOf(Color(0xFF4B387A), Color(0xFF4E5991), Color(0xFF3C6285)),
            lightBarColors = listOf(Color(0xFF5E4B8E), Color(0xFF7B7AB5), Color(0xFF88A9CC)),
            lightBloomPrimary = Color(0xFF8F7BC2),
            lightBloomSecondary = Color(0xFFB7C9E0),
            lightBloomAccent = Color(0xFFA0AED6),
            darkHead = Color(0xFFCFE0F2),
            darkHalo = Color(0xFF9E82E0),
            lightHead = Color(0xFF5E4B8E),
            lightHalo = Color(0xFF7A6AA8),
            swatchColors = listOf(Color(0xFF5E4B8E), Color(0xFF8887BA), Color(0xFFB7C9E0))
        )
    )
}

val LocalAuraPalette = staticCompositionLocalOf { AuraTheme.COBALT_AURA.palette }
val LocalAuraTheme = staticCompositionLocalOf { AuraTheme.COBALT_AURA }

/**
 * Reactive editorial gradient accessor backed by [LocalAuraPalette].
 * Zero global mutable state, zero per-frame Brush allocations, and instant
 * recomposition across every screen, tab, row, scrubber, button, and fader.
 */
object FlacifyAura {

    @Composable
    @ReadOnlyComposable
    fun textBrush(isDark: Boolean): Brush {
        val p = LocalAuraPalette.current
        return if (isDark) p.darkTextBrush else p.lightTextBrush
    }

    @Composable
    @ReadOnlyComposable
    fun barBrush(isDark: Boolean): Brush {
        val p = LocalAuraPalette.current
        return if (isDark) p.darkBarBrush else p.lightBarBrush
    }

    @Composable
    @ReadOnlyComposable
    fun verticalBarBrush(isDark: Boolean): Brush {
        val p = LocalAuraPalette.current
        return if (isDark) p.darkVerticalBarBrush else p.lightVerticalBarBrush
    }

    @Composable
    @ReadOnlyComposable
    fun headColor(isDark: Boolean): Color {
        val p = LocalAuraPalette.current
        return if (isDark) p.darkHead else p.lightHead
    }

    @Composable
    @ReadOnlyComposable
    fun haloColor(isDark: Boolean): Color {
        val p = LocalAuraPalette.current
        return if (isDark) p.darkHalo else p.lightHalo
    }
}

/**
 * Minimal atmospheric aura bloom for warm paper Light Mode driven by the active [AuraTheme]
 * (5-stop radial falloffs so there are never visible seams or heavy blur passes).
 * Dark Mode renders pure solid OLED black (#000000) with zero background gradient
 * or Canvas allocation so pixels turn completely off on OLED panels.
 */
@Composable
fun FlacifyAuraBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val colors = FlacifyTheme.colors
    if (colors.isDark) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
        )
        return
    }

    val palette = LocalAuraPalette.current
    val scale = intensity.coerceIn(0f, 1.5f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val w = size.width
        val h = size.height
        val baseRadius = maxOf(w, h)

        // Primary upper-right bloom (Light Mode only)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to palette.lightBloomPrimary.copy(alpha = 0.24f * scale),
                0.26f to palette.lightBloomPrimary.copy(alpha = 0.14f * scale),
                0.52f to palette.lightBloomAccent.copy(alpha = 0.05f * scale),
                0.76f to Color.Transparent,
                1.00f to Color.Transparent,
                center = Offset(w * 0.88f, h * 0.11f),
                radius = baseRadius * 0.78f
            )
        )

        // Secondary mid-left drift (Light Mode only)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to palette.lightBloomSecondary.copy(alpha = 0.15f * scale),
                0.28f to palette.lightBloomSecondary.copy(alpha = 0.07f * scale),
                0.58f to palette.lightBloomAccent.copy(alpha = 0.025f * scale),
                0.85f to Color.Transparent,
                1.00f to Color.Transparent,
                center = Offset(w * 0.14f, h * 0.56f),
                radius = baseRadius * 0.72f
            )
        )
    }
}

/**
 * Smooth playback progress interpolator:
 * - Glides linearly between periodic playback updates at 60–120 FPS.
 * - Snaps immediately on track change or seek jumps (> 12% delta) so it never rewinds slowly.
 */
@Composable
fun rememberSmoothPlaybackProgress(
    targetFraction: Float,
    resetKey: Any,
    snapImmediately: Boolean = false
): Float {
    val clamped = targetFraction.coerceIn(0f, 1f)
    val animatable = remember(resetKey) { Animatable(clamped) }

    LaunchedEffect(resetKey, clamped, snapImmediately) {
        val delta = clamped - animatable.value
        when {
            snapImmediately || delta < -0.02f || abs(delta) > 0.12f -> animatable.snapTo(clamped)
            abs(delta) > 0.0005f -> animatable.animateTo(
                targetValue = clamped,
                animationSpec = tween(durationMillis = 260, easing = LinearEasing)
            )
        }
    }

    return animatable.value
}
