package com.smsplayers.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Shapes
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Uygulamanın renk paleti: gece mavisi zemin, mor → pembe → turuncu marka geçişi. */
object Brand {
    // Yumuşak, doygunluğu düşürülmüş palet: gözü yormaz, TV'lerde de parlamaz.
    val Bg = Color(0xFF0E1322)
    val BgTop = Color(0xFF1C2147)
    val Surface = Color(0xFF131A2E)
    val Container = Color(0xFF171E34)
    val ContainerHigh = Color(0xFF1F2842)
    val ContainerHighest = Color(0xFF29324F)
    val Violet = Color(0xFF9A8CFF)
    val Pink = Color(0xFFFF8FB3)
    val Orange = Color(0xFFFFA283)
    val Cyan = Color(0xFF6FE0EE)
    val Green = Color(0xFF6EE7B7)
    val Blue = Color(0xFF8DBBFF)
    val Amber = Color(0xFFFCD34D)
    val Red = Color(0xFFFF8A8A)
    /** Seçili / odaklı öğe rengi (liste satırları, düğmeler, kareler). */
    val Select = Color(0xFF2D6CDF)
    val Text = Color(0xFFEBEFFA)
    val TextDim = Color(0xFFA6AEC8)

    val gradient = listOf(Violet, Pink, Orange)
    val background: Brush get() = Brush.verticalGradient(listOf(BgTop, Bg, Bg))

    /** Cam (glass) kart zemini ve kenarlığı. */
    val Glass = Color.White.copy(alpha = 0.07f)
    val GlassHigh = Color.White.copy(alpha = 0.11f)
    val GlassBorder = Color.White.copy(alpha = 0.09f)
}

/** Yarı saydam, ince kenarlıklı yumuşak kart görünümü. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(28.dp)): Modifier =
    this.clip(shape).background(Brand.Glass).border(1.dp, Brand.GlassBorder, shape)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

private val AppColors = darkColorScheme(
    primary = Brand.Orange,
    onPrimary = Color(0xFF2A1208),
    primaryContainer = Color(0xFF4A2A1E),
    onPrimaryContainer = Color(0xFFFFE3D8),
    secondary = Brand.Violet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E2463),
    onSecondaryContainer = Color(0xFFE6DEFF),
    tertiary = Brand.Cyan,
    onTertiary = Color(0xFF00363F),
    background = Brand.Bg,
    onBackground = Brand.Text,
    surface = Brand.Bg,
    onSurface = Brand.Text,
    surfaceVariant = Brand.ContainerHigh,
    onSurfaceVariant = Brand.TextDim,
    surfaceTint = Brand.Violet,
    outline = Color(0xFF3A4566),
    outlineVariant = Color(0xFF283250),
    error = Brand.Red,
    onError = Color(0xFF2B0000),
    surfaceBright = Color(0xFF2C3654),
    surfaceDim = Brand.Bg,
    surfaceContainerLowest = Color(0xFF070A13),
    surfaceContainerLow = Color(0xFF0F1424),
    surfaceContainer = Brand.Container,
    surfaceContainerHigh = Brand.ContainerHigh,
    surfaceContainerHighest = Brand.ContainerHighest
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, shapes = AppShapes, content = content)
}

/** Profil avatarları için renk geçişleri. */
val ProfileGradients = listOf(
    Color(0xFF9A8CFF) to Color(0xFFE48AC8),
    Color(0xFFFFA283) to Color(0xFFF0728F),
    Color(0xFF6FE0EE) to Color(0xFF7BA7FF),
    Color(0xFF6EE7A8) to Color(0xFF3FBFB0),
    Color(0xFFFCC96B) to Color(0xFFF59A6B),
    Color(0xFF8B93FF) to Color(0xFFC08CFF)
)

fun profileGradient(i: Int): Pair<Color, Color> = ProfileGradients[Math.floorMod(i, ProfileGradients.size)]

/** Uygulama logosu: üstte "SMS", altında şimşek. */
@Composable
fun AppLogo(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.linearGradient(listOf(Color(0xFF34307A), Color(0xFF0E1322)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                "SMS", color = Color.White, fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.27f).sp, letterSpacing = (size.value * 0.012f).sp
            )
            Canvas(Modifier.size(size * 0.38f)) {
                val s = this.size.minDimension
                val bolt = Path().apply {
                    moveTo(s * 0.60f, s * 0.02f)
                    lineTo(s * 0.20f, s * 0.56f)
                    lineTo(s * 0.46f, s * 0.56f)
                    lineTo(s * 0.36f, s * 0.98f)
                    lineTo(s * 0.80f, s * 0.38f)
                    lineTo(s * 0.54f, s * 0.38f)
                    close()
                }
                drawPath(bolt, Color(0xFFFFB84D))
                drawPath(bolt, Color(0xFFFFE0A3), style = Stroke(width = s * 0.04f, join = StrokeJoin.Round))
            }
        }
    }
}

/** Arka plana yumuşak renkli ışık lekeleri. */
fun Modifier.brandGlow(): Modifier = this.drawBehind {
    val r1 = size.maxDimension * 0.65f
    val c1 = Offset(size.width * 0.08f, size.height * 0.02f)
    drawCircle(Brush.radialGradient(listOf(Brand.Violet.copy(alpha = 0.22f), Color.Transparent), center = c1, radius = r1), radius = r1, center = c1)
    val r2 = size.maxDimension * 0.55f
    val c2 = Offset(size.width * 0.98f, size.height * 0.98f)
    drawCircle(Brush.radialGradient(listOf(Brand.Orange.copy(alpha = 0.10f), Color.Transparent), center = c2, radius = r2), radius = r2, center = c2)
}

/** TV kumandasıyla gezinirken odaklanan öğe yumuşakça büyür ve ince bir çerçeve alır. */
@Composable
fun Modifier.focusRing(
    interaction: MutableInteractionSource,
    shape: Shape,
    color: Color = Brand.Select,
    width: androidx.compose.ui.unit.Dp = 2.5.dp
): Modifier {
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(180), label = "focusScale")
    val ring by animateFloatAsState(if (focused) 0.9f else 0f, tween(180), label = "focusRing")
    val w = if (width > 2.5.dp) 2.5.dp else width
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .border(w, color.copy(alpha = ring), shape)
}

@Composable
fun ProfileAvatar(name: String, colorIndex: Int, size: Dp, modifier: Modifier = Modifier) {
    val (a, b) = profileGradient(colorIndex)
    Box(
        modifier.size(size).background(Brush.linearGradient(listOf(a, b)), RoundedCornerShape(size * 0.36f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            color = Color.White.copy(alpha = 0.95f), fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.42f).sp
        )
    }
}

/** Renkli zemin üzerinde kısa yazı (platform rozeti). */
@Composable
fun TextBadge(text: String, color: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).background(color, RoundedCornerShape(size * 0.25f)), contentAlignment = Alignment.Center) {
        Text(
            text, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1,
            fontSize = (size.value * (if (text.length > 2) 0.28f else 0.4f)).sp
        )
    }
}

/** Yarı saydam renkli zemin üzerinde simge (ayar satırları için). */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).background(tint.copy(alpha = 0.14f), RoundedCornerShape(size * 0.36f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier = modifier,
        style = MaterialTheme.typography.labelMedium, color = Brand.TextDim,
        fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp
    )
}
