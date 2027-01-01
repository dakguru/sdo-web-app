package com.karursdo.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.karursdo.ui.theme.LocalHeaderBrush
import java.time.LocalDate

/** Building blocks of the dashboards: Home, Inspection Programme and Mail Overseers. */
object Dash {
    val Bad = Color(0xFFDC2626)
    val Warn = Color(0xFFB45309)
    val Due = Color(0xFF4F46E5)
    val Far = Color(0xFF0F766E)
    val Done = Color(0xFF059669)

    private fun g(a: Long, b: Long) = Brush.linearGradient(listOf(Color(a), Color(b)))
    val BadBrush = g(0xFFDC2626, 0xFFA3123F)
    val WarnBrush = g(0xFFC2410C, 0xFFB4234A)
    val DueBrush = g(0xFF4F46E5, 0xFF7C3AED)
    val FarBrush = g(0xFF0F766E, 0xFF0369A1)
    val DoneBrush = g(0xFF047857, 0xFF0F766E)
    val MoIBrush = g(0xFF1D4ED8, 0xFF0E7490)
    val MoIIBrush = g(0xFF7E22CE, 0xFFBE185D)
}

/** Today's date; looked up again whenever the app comes back to the front. */
@Composable
fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }
    return today
}

/** A small phone, or large text: what stood side by side needs more room. */
@Composable
fun isTight(): Boolean = LocalConfiguration.current.let { it.screenWidthDp / it.fontScale < 330 }

/** A colour as readable text on the current surface, light or dark. */
@Composable
fun inkOf(c: Color): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) lerp(c, Color.White, 0.55f) else lerp(c, Color.Black, 0.15f)

/** Tap with a gentle press. The scale is applied while drawing, so nothing is laid out again. */
fun Modifier.pressable(shape: RoundedCornerShape, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = 700f), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .clickable(source, LocalIndication.current, onClick = onClick)
}

@Composable
fun DashCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) { Column(Modifier.padding(16.dp), content = content) }
}

/** Gradient header of a dashboard screen, with an optional way back. */
@Composable
fun DashHeader(
    title: String,
    over: String,
    modifier: Modifier = Modifier,
    brush: Brush = LocalHeaderBrush.current,
    onBack: (() -> Unit)? = null,
    end: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Column(
        modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(28.dp)).background(brush)
            .padding(start = if (onBack != null) 8.dp else 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(over, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
            end()
        }
        Column(Modifier.padding(start = if (onBack != null) 12.dp else 0.dp), content = content)
    }
}

/** The coloured countdown: "Due in / 2 / days". */
@Composable
fun Countdown(above: String, number: String, below: String, brush: Brush, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.width(78.dp).heightIn(min = 78.dp).clip(RoundedCornerShape(18.dp)).background(brush)
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        val small = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)
        Text(above, style = small, color = Color.White, maxLines = 1)
        Text(
            number, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1,
            fontSize = if (number.length > 3) 17.sp else 27.sp, lineHeight = 30.sp
        )
        if (below.isNotEmpty()) Text(below, style = small, color = Color.White, maxLines = 1)
    }
}

/** One office on a dashboard: countdown, name, what is due, and the date it is counted from. */
@Composable
fun CountdownRow(
    above: String, number: String, below: String, brush: Brush,
    title: String, text: String, chip: String?,
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(shape, onClick) else Modifier.clip(shape))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(8.dp)
    ) {
        Countdown(above, number, below, brush)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (chip != null) {
                Spacer(Modifier.height(5.dp))
                SoftChip(chip, MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun SoftChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

/** Progress ring for a coloured header. */
@Composable
fun Ring(done: Int, total: Int, label: String, modifier: Modifier = Modifier) {
    var target by remember { mutableStateOf(0f) }
    LaunchedEffect(done, total) { target = if (total == 0) 0f else done.toFloat() / total }
    val sweep by animateFloatAsState(target, tween(900), label = "ring")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(82.dp).clearAndSetSemantics { contentDescription = "$done of $total $label" }
    ) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
            drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, style = stroke)
            if (sweep > 0f) drawArc(Color.White, -90f, 360f * sweep, false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$done", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 22.sp)
            Text("of $total", color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** [filled] marks are done; the others are still to come. */
data class StripMark(val color: Color, val filled: Boolean)
data class StripMonth(val label: String, val sub: String?, val marks: List<StripMark>, val now: Boolean, val spoken: String)

/** Months side by side, one square per office, stacked from the bottom. */
@Composable
fun MonthStrip(months: List<StripMonth>, perRow: Int, modifier: Modifier = Modifier) {
    val rows = months.maxOfOrNull { (it.marks.size + perRow - 1) / perRow } ?: 0
    val cell = 10.dp
    val short = months.size > 6 && isTight()
    Row(modifier.fillMaxWidth()) {
        months.forEach { m ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (m.now) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                    .padding(vertical = 6.dp)
                    .clearAndSetSemantics { contentDescription = m.spoken }
            ) {
                Canvas(Modifier.width(cell * perRow).height(cell * rows.coerceAtLeast(1))) {
                    val c = cell.toPx()
                    val side = c * 0.78f
                    m.marks.forEachIndexed { i, k ->
                        val at = Offset((i % perRow) * c + (c - side) / 2, size.height - (i / perRow + 1) * c + (c - side) / 2)
                        val r = CornerRadius(side * 0.3f)
                        if (k.filled) drawRoundRect(k.color, at, Size(side, side), r)
                        else {
                            val w = 1.6.dp.toPx()
                            drawRoundRect(k.color, at + Offset(w / 2, w / 2), Size(side - w, side - w), r, style = Stroke(w))
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    if (short) m.label.take(1) else m.label, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), maxLines = 1,
                    fontWeight = if (m.now) FontWeight.ExtraBold else FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface
                )
                if (m.sub != null) Text(
                    m.sub, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StripLegend(items: List<Pair<String, StripMark>>, modifier: Modifier = Modifier) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier
    ) {
        items.forEach { (label, k) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(9.dp)) {
                    val r = CornerRadius(size.width * 0.3f)
                    if (k.filled) drawRoundRect(k.color, cornerRadius = r)
                    else drawRoundRect(k.color, cornerRadius = r, style = Stroke(1.6.dp.toPx()))
                }
                Spacer(Modifier.width(5.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
