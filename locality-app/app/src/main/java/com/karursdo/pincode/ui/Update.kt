package com.karursdo.pincode.ui

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.BuildConfig
import com.karursdo.pincode.data.AppUpdate

/** Floating card shown when the website lists a newer app version: a pulsing update icon, the
 *  installed and latest version names and codes, what's new, and Update now / Later. */
@Composable
fun UpdateBanner(u: AppUpdate, onUpdate: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "update")
    val ring by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing)), label = "ring")
    val shine by t.animateFloat(
        -.4f, 1.4f,
        infiniteRepeatable(keyframes { durationMillis = 3800; -.4f at 0; -.4f at 1500; 1.4f at 2700; 1.4f at 3800 }),
        label = "shine",
    )
    val border = rememberPinBrush(700f)
    var w by remember { mutableFloatStateOf(1f) }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.fillMaxWidth()
            .shadow(22.dp, shape, ambientColor = C.Red, spotColor = C.Red)
            .clip(shape).background(C.HeroBrush)
            .background(Brush.radialGradient(listOf(Color(0x55C8102E), Color.Transparent), center = Offset(0f, 0f), radius = 700f))
            .border(1.5.dp, border, shape)
            .onSizeChanged { w = it.width.toFloat() }
            .drawWithContent {
                drawContent()
                val x = shine * w
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .10f), Color.Transparent),
                    start = Offset(x - 140f, 0f), end = Offset(x + 140f, size.height)))
            }
            .padding(16.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(54.dp).graphicsLayer { val k = .75f + .55f * ring; scaleX = k; scaleY = k; alpha = (1f - ring) * .55f }
                        .clip(CircleShape).background(C.Red))
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(C.RedBrush), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = C.Gold, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(5.dp))
                        Text("NEW VERSION AVAILABLE", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF3E3A6), letterSpacing = 1.4.sp)
                    }
                    Text("Update to v${u.name}", style = MaterialTheme.typography.titleLarge, color = Color.White, fontSize = 19.sp)
                    Text("Get the latest features and fixes", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(.7f))
                }
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(.08f)).clickable(onClick = onLater), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Later", tint = Color.White.copy(.75f), modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                VersionChip("Installed", "v${BuildConfig.VERSION_NAME}", BuildConfig.VERSION_CODE, latest = false)
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = C.Gold, modifier = Modifier.padding(horizontal = 8.dp).size(20.dp))
                VersionChip("Latest", "v${u.name}", u.code, latest = true)
            }
            if (u.notes.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                u.notes.take(3).forEach { n ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(16.dp).padding(top = 1.dp)); Spacer(Modifier.width(8.dp))
                        Text(n, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(.88f))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(15.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFE11D48), C.Red, Color(0xFFE0571F))))
                        .clickable(onClick = onUpdate),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                    Text("Update now", style = MaterialTheme.typography.labelLarge, color = Color.White, fontSize = 15.sp)
                }
                Box(
                    Modifier.height(48.dp).clip(RoundedCornerShape(15.dp)).border(1.dp, Color.White.copy(.22f), RoundedCornerShape(15.dp))
                        .clickable(onClick = onLater).padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Later", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(.85f)) }
            }
        }
    }
}

@Composable
private fun RowScope.VersionChip(label: String, name: String, code: Int, latest: Boolean) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
            .background(if (latest) Brush.linearGradient(listOf(Color(0x40FFB020), Color(0x26C8102E))) else Brush.linearGradient(listOf(Color.White.copy(.06f), Color.White.copy(.06f))))
            .border(1.dp, if (latest) Color(0x99FFB020) else Color.White.copy(.12f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (latest) Color(0xFFFFD75E) else Color.White.copy(.55f), letterSpacing = 1.sp)
        Text(
            name, style = PinStyle, fontSize = 17.sp, color = if (latest) Color.White else Color.White.copy(.6f),
            textDecoration = if (latest) null else TextDecoration.LineThrough,
        )
        Text("Version code $code", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(if (latest) .8f else .5f), fontWeight = FontWeight.SemiBold)
    }
}
