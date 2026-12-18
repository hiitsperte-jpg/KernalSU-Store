package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.UiThemeStyle
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalUiThemeStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient backdrop that adapts to the active UI theme style:
 * - Liquid Gl-ass: animated luminous aurora mesh
 * - One UI: solid deep black / clean soft gray canvas
 * - pixel: clean Material You background surface
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier
) {
    val style = LocalUiThemeStyle.current
    if (style != UiThemeStyle.LIQUID_GLASS) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val isDark = LocalIsDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val transition = rememberInfiniteTransition(label = "liquid_aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )

    val baseBg = if (isDark) Color(0xFF050B11) else Color(0xFFE7F2F5)
    val baseGradient = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF07121C), Color(0xFF050B11), Color(0xFF08151E))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFE6F4F5), Color(0xFFF0F6FA), Color(0xFFE3F0ED))
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .background(baseGradient)
    ) {
        val w = size.width
        val h = size.height
        val maxDim = maxOf(w, h)

        val orb1 = Offset(w * (0.16f + 0.08f * cos(phase)), h * (0.12f + 0.05f * sin(phase)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(primary.copy(alpha = if (isDark) 0.28f else 0.22f), Color.Transparent),
                center = orb1,
                radius = maxDim * 0.56f
            ),
            center = orb1,
            radius = maxDim * 0.56f
        )

        val orb2 = Offset(w * (0.88f + 0.06f * sin(phase * 0.9f)), h * (0.36f + 0.06f * cos(phase * 0.8f)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(secondary.copy(alpha = if (isDark) 0.25f else 0.24f), Color.Transparent),
                center = orb2,
                radius = maxDim * 0.52f
            ),
            center = orb2,
            radius = maxDim * 0.52f
        )

        val iris = if (isDark) Color(0xFF5D8BFF) else Color(0xFF88B0FF)
        val orb3 = Offset(w * (0.20f + 0.07f * sin(phase + 1.5f)), h * (0.78f + 0.05f * cos(phase + 1.0f)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(iris.copy(alpha = if (isDark) 0.19f else 0.17f), Color.Transparent),
                center = orb3,
                radius = maxDim * 0.48f
            ),
            center = orb3,
            radius = maxDim * 0.48f
        )

        val orb4 = Offset(w * (0.84f + 0.05f * cos(phase + 2.1f)), h * (0.90f + 0.04f * sin(phase + 2.0f)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(tertiary.copy(alpha = if (isDark) 0.12f else 0.14f), Color.Transparent),
                center = orb4,
                radius = maxDim * 0.40f
            ),
            center = orb4,
            radius = maxDim * 0.40f
        )
    }
}

/**
 * Refined translucent Liquid Glass container with crisp legibility, multi-stop
 * frosted fill, diagonal specular rim, and subtle top-edge refraction sheen.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    cornerRadius: Dp = 24.dp,
    tint: Color? = null,
    elevated: Boolean = false,
    heavyFrost: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val style = LocalUiThemeStyle.current

    if (style != UiThemeStyle.LIQUID_GLASS) {
        val solidBg = when (style) {
            UiThemeStyle.ONE_UI -> when {
                tint != null -> tint.copy(alpha = if (isDark) 0.22f else 0.14f)
                heavyFrost -> MaterialTheme.colorScheme.surfaceContainerHigh
                elevated -> MaterialTheme.colorScheme.surfaceContainerLow
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            UiThemeStyle.PIXEL -> when {
                tint != null -> tint.copy(alpha = if (isDark) 0.24f else 0.16f)
                heavyFrost -> MaterialTheme.colorScheme.surfaceContainerHigh
                elevated -> MaterialTheme.colorScheme.surfaceContainer
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            UiThemeStyle.LIQUID_GLASS -> Color.Transparent
        }
        val borderColor = when (style) {
            UiThemeStyle.ONE_UI -> MaterialTheme.colorScheme.outlineVariant.copy(
                alpha = if (isDark) 0.55f else 0.65f
            )
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        }
        val solidModifier = modifier
            .clip(shape)
            .background(solidBg, shape)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        Box(modifier = solidModifier) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface
            ) {
                content()
            }
        }
        return
    }

    val fillBrush = when {
        tint != null -> Brush.linearGradient(
            colors = listOf(
                tint.copy(alpha = if (isDark) 0.34f else 0.50f),
                tint.copy(alpha = if (isDark) 0.20f else 0.32f)
            )
        )
        isDark && heavyFrost -> Brush.linearGradient(
            colors = listOf(
                Color(0xD815232E),
                Color(0xCC0D1821),
                Color(0xD8111E28)
            )
        )
        isDark -> {
            val a1 = if (elevated) 0.16f else 0.11f
            val a2 = if (elevated) 0.09f else 0.06f
            val a3 = if (elevated) 0.12f else 0.08f
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = a1),
                    Color(0xFFD5F2EE).copy(alpha = a2),
                    Color.White.copy(alpha = a3)
                )
            )
        }
        heavyFrost -> Brush.linearGradient(
            colors = listOf(
                Color(0xE8FFFFFF),
                Color(0xDCF2F9FA),
                Color(0xE8FFFFFF)
            )
        )
        else -> {
            val a1 = if (elevated) 0.84f else 0.72f
            val a2 = if (elevated) 0.66f else 0.54f
            val a3 = if (elevated) 0.76f else 0.64f
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = a1),
                    Color(0xFFF3FBFA).copy(alpha = a2),
                    Color.White.copy(alpha = a3)
                )
            )
        }
    }

    val rimBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (elevated || heavyFrost) 0.44f else 0.28f),
                Color.White.copy(alpha = 0.09f),
                Color(0xFF7BFFCA).copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color.White.copy(alpha = 0.50f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.74f)
            )
        )
    }

    val baseModifier = modifier
        .clip(shape)
        .background(brush = fillBrush, shape = shape)
        .drawBehind {
            val r = cornerRadius.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.11f else 0.38f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.42f
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, size.height * 0.44f),
                cornerRadius = CornerRadius(r, r)
            )
        }
        .border(width = 1.dp, brush = rimBrush, shape = shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Box(modifier = baseModifier) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface
        ) {
            content()
        }
    }
}

@Composable
fun glassPillBorder(): Brush {
    val isDark = LocalIsDarkTheme.current
    val style = LocalUiThemeStyle.current
    if (style != UiThemeStyle.LIQUID_GLASS) {
        val c = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (style == UiThemeStyle.ONE_UI) 0.6f else 0.35f)
        return Brush.linearGradient(colors = listOf(c, c))
    }
    return if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.48f),
                Color.White.copy(alpha = 0.12f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.98f),
                Color.White.copy(alpha = 0.55f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
            )
        )
    }
}
