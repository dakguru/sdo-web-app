package com.karursdo.pincode.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Cormorant Garamond italic: the developer credit, as on the website. */
@OptIn(ExperimentalTextApi::class)
val Cormorant = FontFamily(listOf(600, 700).map {
    Font(R.font.cormorant_italic, FontWeight(it), FontStyle.Italic, variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})

private val PinColors = listOf(
    Color(0xFFFF3B4E), Color(0xFFC8102E), Color(0xFFFF6A3D), Color(0xFFFFB020), Color(0xFFFFE8A3),
    Color(0xFFFFB020), Color(0xFFFF6A3D), Color(0xFFC8102E), Color(0xFFFF3B4E),
)

/** A red-to-gold gradient that flows slowly and loops without a seam. */
@Composable
fun rememberPinBrush(span: Float = 420f): Brush {
    val t = rememberInfiniteTransition(label = "pin")
    val x by t.animateFloat(0f, span, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "flow")
    return Brush.linearGradient(PinColors, start = Offset(-x, 0f), end = Offset(span - x, 0f), tileMode = TileMode.Repeated)
}

/** "Karur PIN Code Directory" with an animated red/gold "PIN Code". */
@OptIn(ExperimentalTextApi::class)
@Composable
fun BrandTitle(style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.White, textAlign: TextAlign? = null, maxLines: Int = 1) {
    val brush = rememberPinBrush()
    Text(
        buildAnnotatedString {
            append("Karur ")
            withStyle(SpanStyle(brush = brush)) { append("PIN Code") }
            append(" Directory")
        },
        style = style, color = color, modifier = modifier, maxLines = maxLines, textAlign = textAlign,
    )
}

/* ---------------------------------------------------------------- mail van */

private object VanShapes {
    val cargo = Path().apply { moveTo(6f, 47f); lineTo(6f, 10f); quadraticTo(6f, 5f, 11f, 5f); lineTo(75f, 5f); lineTo(75f, 47f); close() }
    val cab = Path().apply {
        moveTo(75f, 12f); lineTo(94f, 12f); cubicTo(97f, 12f, 99.4f, 13.4f, 100.8f, 15.8f); lineTo(108.4f, 29.2f)
        cubicTo(109.4f, 30.9f, 110f, 32.8f, 110f, 34.8f); lineTo(110f, 43f); quadraticTo(110f, 47f, 106f, 47f); lineTo(75f, 47f); close()
    }
    val glass = Path().apply { moveTo(80f, 16f); lineTo(93f, 16f); cubicTo(94.6f, 16f, 96f, 16.8f, 96.8f, 18.2f); lineTo(102.4f, 28.5f); lineTo(80f, 28.5f); close() }
    val glare = Path().apply { moveTo(82f, 17.5f); lineTo(86f, 17.5f); lineTo(81f, 26.5f) }
    val head = Path().apply { moveTo(107f, 31.5f); lineTo(110.6f, 31.5f); lineTo(110.6f, 36f); lineTo(106f, 36f); close() }
    val body = Brush.verticalGradient(0f to Color(0xFFEF2B36), .6f to Color(0xFFD0121E), 1f to Color(0xFFA50D18), startY = 5f, endY = 47f)
    val glassBrush = Brush.linearGradient(listOf(Color(0xFFCFE6FF), Color(0xFF6F9FD1)), start = Offset(80f, 16f), end = Offset(102f, 28.5f))
}

/** A small red India Post mail van (drawn at 120 x 60 units) with spinning wheels, a light
 *  suspension bob, exhaust puffs and a glowing headlight. */
@Composable
fun MailVan(modifier: Modifier = Modifier, width: androidx.compose.ui.unit.Dp = 74.dp) {
    val emblem: ImageBitmap = ImageBitmap.imageResource(R.drawable.india_post_emblem)
    val t = rememberInfiniteTransition(label = "van")
    val wheel by t.animateFloat(0f, 360f, infiniteRepeatable(tween(320, easing = LinearEasing)), label = "wheel")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val puff by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearOutSlowInEasing)), label = "puff")
    val glow by t.animateFloat(.75f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "glow")
    Canvas(modifier.size(width, width / 2).graphicsLayer { translationY = -bob * 0.8.dp.toPx() }) {
        val s = size.width / 120f
        scale(s, s, pivot = Offset.Zero) {
            drawOval(Color(0x59000000), Offset(6f, 52.5f), Size(108f, 6f))
            for (k in 0..1) {
                val p = (puff + k * .5f) % 1f
                drawCircle(Color.White.copy(alpha = .5f * (1f - p)), 3f * (.5f + 1.1f * p), Offset(3f - 12f * p, 46f - 5f * p))
            }
            drawPath(VanShapes.cargo, VanShapes.body)
            drawPath(VanShapes.cab, VanShapes.body)
            drawPath(VanShapes.glass, VanShapes.glassBrush)
            drawPath(VanShapes.glare, Color.White.copy(alpha = .55f), style = Stroke(1.4f, cap = StrokeCap.Round))
            drawLine(Color(0xFF8D0A14), Offset(75f, 12f), Offset(75f, 47f), 1f)
            drawRoundRect(Color(0xFF8D0A14), Offset(84f, 32f), Size(6f, 1.6f), CornerRadius(.8f))
            drawRect(Color(0xFFFFCC00), Offset(6f, 38f), Size(104f, 2.2f))
        }
        // India Post emblem on the side, with the lettering above the envelope cut away.
        val l = 9f * s; val tp = 8.5f * s; val w = 63f * s; val h = 27.3f * s
        val cut = Path().apply {
            moveTo(l, tp + .235f * h); lineTo(l + .58f * w, tp + .235f * h); lineTo(l + .58f * w, tp)
            lineTo(l + w, tp); lineTo(l + w, tp + h); lineTo(l, tp + h); close()
        }
        clipPath(cut) {
            drawImage(emblem, dstOffset = IntOffset(l.roundToInt(), tp.roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()), filterQuality = FilterQuality.High)
        }
        scale(s, s, pivot = Offset.Zero) {
            drawRoundRect(Color.White.copy(alpha = .25f), Offset(6f, 7f), Size(69f, 2f), CornerRadius(1f))
            drawPath(VanShapes.head, Color(0xFFFFF3B0).copy(alpha = glow))
            drawRoundRect(Color(0xFFFF6A3D), Offset(5f, 30f), Size(2.6f, 5f), CornerRadius(1f))
            drawRoundRect(Color(0xFF3A3F47), Offset(104f, 43f), Size(8f, 4f), CornerRadius(1.5f))
            drawRoundRect(Color(0xFF3A3F47), Offset(4f, 43f), Size(6f, 4f), CornerRadius(1.5f))
            drawArc(Color(0xFF6E0710), 180f, 180f, true, Offset(17f, 36f), Size(22f, 22f))
            drawArc(Color(0xFF6E0710), 180f, 180f, true, Offset(81f, 36f), Size(22f, 22f))
            drawRoundRect(Color(0xFF2A2F37), Offset(99f, 18f), Size(3f, 6f), CornerRadius(1.2f))
            for (cx in listOf(28f, 92f)) {
                val c = Offset(cx, 48f)
                drawCircle(Color(0xFF1D2127), 8.5f, c)
                drawCircle(Color(0xFFB9C0CA), 4.2f, c)
                rotate(wheel, pivot = c) {
                    drawLine(Color(0xFF5B636E), c + Offset(0f, -3.8f), c + Offset(0f, 3.8f), 1.3f)
                    drawLine(Color(0xFF5B636E), c + Offset(-3.8f, 0f), c + Offset(3.8f, 0f), 1.3f)
                }
            }
        }
    }
}

private val Trail = listOf(
    "Fewer misrouted articles." to Color(0xFF8FD8FF),
    "Better sorting." to Color(0xFFFFB347),
    "One verified postal reference." to Color(0xFFFFD75E),
    "One search" to Color(0xFFFF6B7A),
)

/** The mail van crossing from left to right with the tagline trailing behind it at the same speed.
 *  With [loop] it pauses off-screen and comes round again; otherwise it runs once. */
@Composable
fun VanTrail(modifier: Modifier = Modifier, loop: Boolean = true, startDelayMs: Long = 0, durationMs: Int = 17600) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(loop) {
        delay(startDelayMs)
        do {
            p.snapTo(0f)
            p.animateTo(1f, tween(durationMs, easing = CubicBezierEasing(.4f, .1f, .6f, .9f)))
            if (loop) delay(2400)
        } while (loop)
    }
    BoxWithConstraints(modifier.fillMaxWidth().height(44.dp).clipToBounds()) {
        val lane = constraints.maxWidth.toFloat()
        var row by remember { mutableFloatStateOf(4000f) }
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height - 5.dp.toPx()
            drawLine(
                Brush.horizontalGradient(0f to Color.Transparent, .15f to Color.White.copy(.18f), .85f to Color.White.copy(.18f), 1f to Color.Transparent),
                Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 12.dp.toPx())),
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).wrapContentWidth(Alignment.Start, unbounded = true)
                .onSizeChanged { row = it.width.toFloat() }
                .graphicsLayer { translationX = -row + p.value * (lane + row + 10.dp.toPx()) },
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(Modifier.padding(end = 10.dp, bottom = 15.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Trail.forEach { (t, c) ->
                    Text(
                        t, maxLines = 1, softWrap = false,
                        style = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = c,
                            shadow = Shadow(c.copy(alpha = .4f), blurRadius = 10f)),
                    )
                }
            }
            MailVan(Modifier.padding(bottom = 3.dp))
        }
    }
}

/* ---------------------------------------------------------------- splash */

/** Ten-second welcome: logos, title and subtitle fade in one after another while the mail van
 *  crosses with the tagline, then the developer credit appears. Tap anywhere to skip. */
@Composable
fun BrandSplash(onDone: () -> Unit) {
    val logos = remember { Animatable(0f) }
    val eyebrow = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val sub = remember { Animatable(0f) }
    val out = remember { Animatable(0f) }
    var credit by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ease = CubicBezierEasing(.2f, .8f, .2f, 1f)
    fun finish(ms: Int) {
        if (finished) return
        finished = true
        scope.launch { out.animateTo(1f, tween(ms)); onDone() }
    }
    LaunchedEffect(Unit) {
        launch { delay(300); logos.animateTo(1f, tween(1400, easing = ease)) }
        launch { delay(1300); eyebrow.animateTo(1f, tween(900, easing = ease)) }
        launch { delay(1800); title.animateTo(1f, tween(1600, easing = ease)) }
        launch { delay(2800); sub.animateTo(1f, tween(1100, easing = ease)) }
        launch { delay(4300); credit = true }
        delay(9400); finish(600)
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = 1f - out.value }.background(C.HeroBrush)
            .clickable(remember { MutableInteractionSource() }, indication = null) { finish(350) },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Color(0x6BC8102E), Color.Transparent), center = Offset(0f, size.height * .12f), radius = size.width * 1.1f))
            drawRect(Brush.radialGradient(listOf(Color(0x33C9A227), Color.Transparent), center = Offset(size.width, size.height * .2f), radius = size.width * .9f))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.graphicsLayer { alpha = logos.value; val k = .86f + .14f * logos.value; scaleX = k; scaleY = k; translationY = (1f - logos.value) * 30f },
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LogoTile(R.drawable.goi_logo, "Government of India", 58.dp)
                LogoTile(R.drawable.india_post_logo, "India Post", 92.dp)
            }
            Spacer(Modifier.height(26.dp))
            Row(
                Modifier.graphicsLayer { alpha = eyebrow.value }.clip(RoundedCornerShape(50)).background(Color.White.copy(.08f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(C.Gold))
                Spacer(Modifier.width(8.dp))
                Text("DEPARTMENT OF POSTS", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF3E3A6), letterSpacing = 2.sp)
            }
            Spacer(Modifier.height(16.dp))
            BrandTitle(
                MaterialTheme.typography.displaySmall.copy(fontSize = 31.sp, lineHeight = 37.sp, letterSpacing = ((1f - title.value) * 5f - .6f).sp),
                Modifier.graphicsLayer { alpha = title.value; translationY = (1f - title.value) * 26f },
                textAlign = TextAlign.Center, maxLines = 2,
            )
            Box(
                Modifier.padding(top = 10.dp).width(120.dp).height(2.dp)
                    .graphicsLayer { scaleX = ((title.value - .35f) / .65f).coerceIn(0f, 1f); alpha = title.value }
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, C.Red, Color(0xFFFFB020), C.Red, Color.Transparent))),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Karur Postal Division  |  Tamil Nadu Circle", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(.78f),
                modifier = Modifier.graphicsLayer { alpha = sub.value; translationY = (1f - sub.value) * 14f },
            )
            Spacer(Modifier.height(34.dp))
            VanTrail(loop = false, startDelayMs = 3000, durationMs = 6200)
            Spacer(Modifier.weight(1f))
            Box(Modifier.height(64.dp), contentAlignment = Alignment.Center) { if (credit) AnimatedCredit() }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LogoTile(res: Int, label: String, w: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.shadow(14.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Color.White)
            .padding(horizontal = 9.dp, vertical = 7.dp),
    ) {
        Image(painterResource(res), label, contentScale = ContentScale.Fit, modifier = Modifier.height(60.dp).width(w))
    }
}
