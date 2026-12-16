package com.karursdo.pincode.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.data.fmtPin
import com.karursdo.pincode.data.key
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalSnack = staticCompositionLocalOf<SnackbarHostState> { error("no snackbar") }
val LocalScope = staticCompositionLocalOf<CoroutineScope> { error("no scope") }

@Composable
fun toaster(): (String) -> Unit {
    val s = LocalSnack.current; val sc = LocalScope.current
    return remember(s, sc) { { msg: String -> sc.launch { s.currentSnackbarData?.dismiss(); s.showSnackbar(msg) } } }
}

fun copyText(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Karur PIN", text))
}
fun shareText(ctx: Context, text: String) {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share"))
}

/** Card that sinks slightly under the finger — the "butter" in butter-smooth. */
@Composable
fun PressCard(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    color: Color = C.Card,
    border: Color = C.Line,
    elevation: Dp = 0.dp,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed && onClick != null) 0.975f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier.scale(sc).then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, ambientColor = C.Navy.copy(.10f), spotColor = C.Navy.copy(.14f)) else Modifier),
        shape = shape, color = color, border = BorderStroke(1.dp, border),
    ) {
        Box(
            if (onClick != null) Modifier.combinedClickableCompat(src, onClick, onLongClick?.let { { haptic.performHapticFeedback(HapticFeedbackType.LongPress); it() } })
            else Modifier
        ) { content() }
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(7.dp)).background(bg).padding(horizontal = 7.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(11.dp)); Spacer(Modifier.width(3.dp)) }
        Text(text.uppercase(), color = fg, style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, maxLines = 1)
    }
}

@Composable
fun TypePill(t: String) = when (t) {
    "HO" -> Pill("HO", C.RedSoft, C.RedDeep)
    "SO" -> Pill("SO", Color(0xFFE8EDF7), C.Navy2)
    else -> Pill("BO", C.Line2, C.Ink2)
}

@Composable
fun PinText(pin: String, size: TextUnit = 18.sp, color: Color = C.Red) {
    Text(fmtPin(pin), style = PinStyle, fontSize = size, color = color, maxLines = 1)
}

/** Labelled PIN block used at the right edge of list rows. */
@Composable
fun PinTag(pin: String) {
    Column(horizontalAlignment = Alignment.End) {
        Text("PIN", style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, color = C.Faint, letterSpacing = 1.4.sp)
        PinText(pin, 16.5.sp)
    }
}

@Composable
fun IconTile(icon: ImageVector, bg: Color, fg: Color, size: Dp = 42.dp, radius: Dp = 13.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun BigSearch(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    numeric: Boolean = false, onSubmit: () -> Unit = {},
) {
    Surface(
        modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(20.dp), ambientColor = C.Navy.copy(.12f), spotColor = C.Navy.copy(.18f)),
        shape = RoundedCornerShape(20.dp), color = Color.White, border = BorderStroke(1.dp, C.Line),
    ) {
        TextField(
            value = value, onValueChange = onChange, singleLine = true,
            placeholder = { Text(placeholder, color = C.Faint, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = C.Red, modifier = Modifier.size(24.dp)) },
            trailingIcon = {
                AnimatedVisibility(value.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                    IconButton(onClick = { onChange("") }) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(C.Line2), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Clear", tint = C.Muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, color = C.Ink),
            keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = C.Red,
            ),
            modifier = Modifier.fillMaxWidth().height(62.dp),
        )
    }
}

@Composable
fun Chips(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) ->
            val on = v == selected
            val bg by androidx.compose.animation.animateColorAsState(if (on) C.Navy else Color.White, label = "chip")
            val fg by androidx.compose.animation.animateColorAsState(if (on) Color.White else C.Ink2, label = "chipfg")
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(bg).border(1.dp, if (on) C.Navy else C.Line, RoundedCornerShape(50))
                    .clickable { onSelect(v) }.padding(horizontal = 15.dp, vertical = 8.5.dp)
            ) { Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp) }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 9.dp, start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = C.Muted, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun Banner(text: AnnotatedString, icon: ImageVector, bg: Color, border: Color, fg: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).border(1.dp, border, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp).padding(top = 1.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = fg, style = MaterialTheme.typography.bodyMedium, fontSize = 13.5.sp, lineHeight = 19.5.sp)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = C.Faint, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = C.Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = C.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(16.dp)); action() }
    }
}

/** Bold the parts of [text] that match the query words. */
fun highlight(text: String, query: String, color: Color = C.Red): AnnotatedString {
    val words = query.trim().split(Regex("\\s+")).filter { it.length > 1 }.map { it.lowercase() }
    if (words.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase()
    val marks = BooleanArray(text.length)
    words.forEach { w -> var i = lower.indexOf(w); while (i >= 0) { for (j in i until (i + w.length).coerceAtMost(text.length)) marks[j] = true; i = lower.indexOf(w, i + 1) } }
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val on = marks[i]; var j = i
            while (j < text.length && marks[j] == on) j++
            if (on) withStyle(SpanStyle(color = color, fontWeight = FontWeight.ExtraBold)) { append(text.substring(i, j)) } else append(text.substring(i, j))
            i = j
        }
    }
}

fun bold(vararg parts: Pair<String, Boolean>): AnnotatedString = buildAnnotatedString {
    parts.forEach { (t, b) -> if (b) withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(t) } else append(t) }
}

@Composable
fun RowChevron() = Icon(Icons.Rounded.ChevronRight, null, tint = C.Faint, modifier = Modifier.size(20.dp))

@Composable
fun KV(label: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    Column(modifier.padding(vertical = 9.dp)) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = C.Faint, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        value()
    }
}

@Composable
fun KVText(label: String, value: String, modifier: Modifier = Modifier, color: Color = C.Ink) =
    KV(label, modifier) { Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = color) }

@Composable
fun ActionButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, danger: Boolean = false, enabled: Boolean = true) {
    val bg = when { !enabled -> C.Line2; primary -> C.Red; danger -> C.BadSoft; else -> Color.White }
    val fg = when { !enabled -> C.Faint; primary -> Color.White; danger -> C.Bad; else -> C.Ink2 }
    PressCard(
        onClick = if (enabled) onClick else null, modifier = modifier, shape = RoundedCornerShape(14.dp), color = bg,
        border = if (primary) C.Red else if (danger) Color(0xFFFECDCA) else C.Line,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text(text, color = fg, style = MaterialTheme.typography.labelLarge, fontSize = 13.5.sp, maxLines = 1)
        }
    }
}

val ScreenPad = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp)

fun Modifier.maxContent() = this.widthIn(max = 760.dp)

fun matchesKey(text: String, q: String) = q.isEmpty() || key(text).contains(key(q))

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.combinedClickableCompat(src: MutableInteractionSource, onClick: () -> Unit, onLongClick: (() -> Unit)?): Modifier =
    this.combinedClickable(interactionSource = src, indication = androidx.compose.material3.ripple(color = C.Navy), onClick = onClick, onLongClick = onLongClick)
