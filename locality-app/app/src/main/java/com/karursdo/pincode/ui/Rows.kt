package com.karursdo.pincode.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.data.Directory
import com.karursdo.pincode.data.KIND
import com.karursdo.pincode.data.Office
import com.karursdo.pincode.data.fmtPin
import com.karursdo.pincode.data.plural

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocRow(d: Directory, hit: Directory.LocHit, query: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val l = hit.loc
    val offs = l.offices.mapNotNull { d.off[it] }
    val multi = offs.size > 1
    val pinConflict = l.pins.size > 1
    val firm = l.cat == com.karursdo.pincode.data.FIRM || l.live.any { it.k == "firm" }
    PressCard(onClick, modifier.fillMaxWidth(), elevation = 1.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                when { firm -> Icons.Rounded.Storefront; multi -> Icons.Rounded.AccountTree; else -> Icons.Rounded.LocationOn },
                if (multi) C.WarnSoft else C.BlueSoft, if (multi) C.WarnDeep else C.Navy3,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(highlight(l.n, query), style = MaterialTheme.typography.titleMedium, color = C.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                FlowRow(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (l.verified) Pill("Verified", C.OkSoft, C.OkDeep, Icons.Rounded.CheckCircle)
                    if (multi) Pill(if (pinConflict) "${l.pins.size} PIN codes" else "${offs.size} offices", if (pinConflict) C.BadSoft else C.WarnSoft, if (pinConflict) C.Bad else C.WarnDeep)
                    if (hit.similar) Pill("Similar spelling", C.VioletSoft, C.Violet)
                    if (hit.alias != null) Pill("Also known as ${hit.alias}", C.VioletSoft, C.Violet)
                }
                Spacer(Modifier.height(5.dp))
                if (!multi) {
                    val o = offs[0]; val m = l.live.first { it.o == o.id }
                    val par = d.parentOf(o)
                    Text(
                        bold(o.n to true, ((if (o.t == "BO" && par != null) " · a/w ${par.n}" else "") + " · " + (KIND[m.k]?.title ?: "") + (m.b?.let { " · $it" } ?: "")) to false),
                        style = MaterialTheme.typography.bodyMedium, color = C.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    offs.take(3).forEach { o ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                            PinText(o.p, 12.5.sp); Spacer(Modifier.width(7.dp))
                            Text(o.n, style = MaterialTheme.typography.bodyMedium, color = C.Ink2, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (offs.size > 3) Text("+ ${offs.size - 3} more offices", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                }
            }
            if (!multi) { Spacer(Modifier.width(10.dp)); PinTag(offs[0].p) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficeRow(d: Directory, o: Office, query: String = "", similar: Boolean = false, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val par = d.parentOf(o); val dv = d.dvOf(o); val n = d.locCount(o)
    PressCard(onClick, modifier.fillMaxWidth(), elevation = 1.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            when (o.t) {
                "HO" -> IconTile(Icons.Rounded.Apartment, C.RedSoft, C.Red)
                "SO" -> IconTile(Icons.Rounded.Business, androidx.compose.ui.graphics.Color(0xFFE8EDF7), C.Navy2)
                else -> IconTile(Icons.Rounded.Storefront, C.Line2, C.Ink2)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(highlight(o.n, query), style = MaterialTheme.typography.titleMedium, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                FlowRow(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TypePill(o.t)
                    if (o.nonDelivery) Pill("Non-delivery", C.Line2, C.Muted)
                    if (similar) Pill("Similar spelling", C.VioletSoft, C.Violet)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    (dv?.let { "Delivered by ${it.n} · " } ?: "") + (par?.let { "A/w ${it.n} · " } ?: "") + "${o.sd} Sub Dn" + (if (n > 0) " · " + plural(n, "locality", "localities") else ""),
                    style = MaterialTheme.typography.bodyMedium, color = C.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp)); PinTag(o.p)
        }
    }
}

@Composable
fun PinRow(d: Directory, p: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val offs = d.pinOfficesSorted(p)
    val dels = d.pinDelivery(p)
    val main = dels.firstOrNull() ?: offs.firstOrNull { it.t != "BO" } ?: offs.firstOrNull()
    val bo = offs.count { it.t == "BO" }
    PressCard(onClick, modifier.fillMaxWidth(), elevation = 1.dp) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(104.dp)) {
                Text("PIN CODE", style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, color = C.Faint, letterSpacing = 1.4.sp)
                PinText(p, 22.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(main?.n ?: "", style = MaterialTheme.typography.titleMedium, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    plural(offs.size, "office", "offices") + (if (bo > 0) " · $bo BO" else "") + " · " + plural(d.pinLocCount(p), "locality", "localities"),
                    style = MaterialTheme.typography.bodyMedium, color = C.Muted, maxLines = 1,
                )
                Text(offs.firstOrNull()?.sd?.let { "$it Sub Division" } ?: "", style = MaterialTheme.typography.bodySmall, color = C.Faint)
            }
            RowChevron()
        }
    }
}

@Composable
fun SmallOfficeLine(o: Office, onClick: () -> Unit) {
    PressCard(onClick, Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            TypePill(o.t); Spacer(Modifier.width(9.dp))
            Text(o.n, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = C.Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(fmtPin(o.p), style = PinStyle, fontSize = 13.sp, color = C.Red)
            Spacer(Modifier.width(4.dp)); RowChevron()
        }
    }
}

@Composable
fun PinGlyph() = IconTile(Icons.Rounded.Tag, C.RedSoft, C.Red)
