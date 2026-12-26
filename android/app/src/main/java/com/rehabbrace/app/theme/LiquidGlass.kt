package com.rehabbrace.app.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass styling tokens matched directly to BitChord's LiquidGlass.kt
 * (Kyant0/backdrop constants: surface opacity 0.40, dark indicator 0.14, 0.5dp rim @ 10%).
 */
object GlassTokens {
    val EdgeWidth = 0.5.dp
    const val SurfaceOpacity = 0.42f
    const val CardOpacity = 0.72f
    const val DarkIndicatorOpacity = 0.14f
    val PillShape = RoundedCornerShape(percent = 50)
    val CardShape = RoundedCornerShape(22.dp)
}

fun isGlassBlurSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
    sdkInt >= Build.VERSION_CODES.S

@Composable
fun glassContentColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White

@Composable
fun glassIndicatorColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color.White.copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = GlassTokens.DarkIndicatorOpacity)
    }

/**
 * High-contrast floating Liquid Glass surface:
 * translucent tint, directional top-left specular rim highlight, and soft elevation shadow.
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: CornerBasedShape = GlassTokens.PillShape,
    opacity: Float = 0.62f,
    elevated: Boolean = true,
): Modifier {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val tintBase = if (isLight) Color(0xFFFAFAFA) else Color(0xFF141418)
    val rimTop = if (isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.24f)
    val rimBottom = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.05f)

    return this
        .then(if (elevated) Modifier.shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black) else Modifier)
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    tintBase.copy(alpha = (opacity + 0.10f).coerceAtMost(0.95f)),
                    tintBase.copy(alpha = opacity),
                )
            ),
            shape = shape,
        )
        .border(
            width = 0.75.dp,
            brush = Brush.linearGradient(colors = listOf(rimTop, rimBottom)),
            shape = shape,
        )
}

/**
 * Glass card matching BitChord's surfaceVariant (#1C1C1E) with crisp hairline rim.
 */
@Composable
fun Modifier.liquidGlassCard(
    shape: CornerBasedShape = GlassTokens.CardShape,
    accentBorder: Color? = null,
): Modifier {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val fill = if (isLight) Color(0xFFF2F2F7).copy(alpha = 0.88f) else Color(0xFF1C1C1E).copy(alpha = 0.82f)
    val borderBrush = if (accentBorder != null) {
        Brush.linearGradient(listOf(accentBorder.copy(alpha = 0.65f), accentBorder.copy(alpha = 0.20f)))
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isLight) 0.70f else 0.14f),
                Color.White.copy(alpha = if (isLight) 0.15f else 0.04f),
            )
        )
    }

    return this
        .clip(shape)
        .background(fill, shape)
        .border(GlassTokens.EdgeWidth, borderBrush, shape)
}
