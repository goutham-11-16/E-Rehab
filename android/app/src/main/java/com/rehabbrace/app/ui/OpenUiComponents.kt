package com.rehabbrace.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rehabbrace.app.exercise.ElbowRules
import com.rehabbrace.app.theme.AccentAmber
import com.rehabbrace.app.theme.AccentBlue
import com.rehabbrace.app.theme.AccentGreen
import com.rehabbrace.app.theme.AccentRed

/**
 * Motion & interaction primitives inspired by 21ar/open-ui references:
 *  - Blood Oxygen (2444949528): pulsing radial sensor gauge & calm crossfade transitions
 *  - BurnBar (2966865554): spring-loaded ticking counters & bouncy tactile press states
 */
object OpenUiMotion {
    val SnappySpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium,
    )
    val SmoothTween = tween<Float>(durationMillis = 280, easing = FastOutSlowInEasing)
}

/**
 * Radial elbow ROM arc gauge (Blood Oxygen–inspired live circular pulse).
 */
@Composable
fun ElbowRadialGauge(
    angleDeg: Float,
    safeMinDeg: Float = ElbowRules.SAFE_MIN_DEG,
    safeMaxDeg: Float = ElbowRules.SAFE_MAX_DEG,
    size: Dp = 112.dp,
    modifier: Modifier = Modifier,
) {
    val clamped = angleDeg.coerceIn(ElbowRules.HARD_MIN_FLEX_DEG, ElbowRules.HARD_MAX_FLEX_DEG)
    val progress by animateFloatAsState(
        targetValue = clamped / ElbowRules.HARD_MAX_FLEX_DEG,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "romGauge",
    )

    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val zoneColor = when {
        clamped > safeMaxDeg || clamped < safeMinDeg -> AccentRed
        clamped > safeMaxDeg - 14f -> AccentAmber
        else -> AccentGreen
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2f + 4.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Ambient sensor pulse ring behind active arc (Blood Oxygen style)
            drawCircle(
                color = zoneColor.copy(alpha = pulseAlpha * 0.45f),
                radius = this.size.minDimension * 0.42f,
            )

            // Base track
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )

            // Live active ROM sweep
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(AccentBlue, zoneColor, zoneColor),
                ),
                startAngle = 140f,
                sweepAngle = 260f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SpringCounterText(
                value = "${clamped.toInt()}°",
                color = Color.White,
                fontSize = 26,
            )
            Text(
                text = "ELBOW",
                fontSize = 9.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 1.2.sp,
                color = Color.White.copy(alpha = 0.52f),
            )
        }
    }
}

/**
 * Spring-loaded vertical ticking numerical counter (BurnBar-inspired).
 */
@Composable
fun SpringCounterText(
    value: String,
    color: Color = Color.White,
    fontSize: Int = 20,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (slideInVertically(animationSpec = tween(180)) { h -> h / 3 } + fadeIn(tween(150))) togetherWith
                (slideOutVertically(animationSpec = tween(150)) { h -> -h / 3 } + fadeOut(tween(120)))
        },
        modifier = modifier,
        label = "springCounter",
    ) { text ->
        Text(
            text = text,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.W800,
            color = color,
        )
    }
}

/**
 * Horizontal Elbow Rule Bar (0° ── Safe Zone ── 145° with live moving dot).
 */
@Composable
fun ElbowRomRuleBar(
    angleDeg: Float,
    safeMinDeg: Float = ElbowRules.SAFE_MIN_DEG,
    safeMaxDeg: Float = ElbowRules.SAFE_MAX_DEG,
    modifier: Modifier = Modifier,
) {
    val fraction = ((angleDeg - ElbowRules.HARD_MIN_FLEX_DEG) /
        (ElbowRules.HARD_MAX_FLEX_DEG - ElbowRules.HARD_MIN_FLEX_DEG)).coerceIn(0f, 1f)
    val dotColor = when {
        angleDeg > safeMaxDeg || angleDeg < safeMinDeg -> AccentRed
        angleDeg > safeMaxDeg - 14f -> AccentAmber
        else -> AccentGreen
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.10f)),
        ) {
            // Safe green band
            val safeStart = (safeMinDeg / ElbowRules.HARD_MAX_FLEX_DEG).coerceIn(0f, 1f)
            val safeEnd = (safeMaxDeg / ElbowRules.HARD_MAX_FLEX_DEG).coerceIn(0f, 1f)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .offset(x = maxWidth * safeStart)
                        .width(maxWidth * (safeEnd - safeStart))
                        .fillMaxHeight()
                        .background(AccentGreen.copy(alpha = 0.35f)),
                )
                Box(
                    modifier = Modifier
                        .offset(x = (maxWidth * fraction - 5.dp).coerceIn(0.dp, maxWidth - 10.dp))
                        .size(10.dp)
                        .align(Alignment.CenterStart)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0° Straight", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Safe ${safeMinDeg.toInt()}°–${safeMaxDeg.toInt()}°", fontSize = 9.sp, color = AccentGreen, fontWeight = FontWeight.W600)
            Text("145° Max", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Tactile spring-scale wrapper for interactive cards & chips (open-ui press response).
 */
@Composable
fun Modifier.springClickable(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = OpenUiMotion.SnappySpring,
        label = "pressScale",
    )
    return this
        .scale(scale)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
}
