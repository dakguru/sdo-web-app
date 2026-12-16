package com.karursdo.pincode.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MarkunreadMailbox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.data.Directory
import com.karursdo.pincode.data.KIND
import com.karursdo.pincode.data.Loc
import com.karursdo.pincode.data.Mapping
import com.karursdo.pincode.data.Office
import com.karursdo.pincode.data.Repo
import com.karursdo.pincode.data.TYPE_ORDER
import com.karursdo.pincode.data.fmtDate
import com.karursdo.pincode.data.fmtPin
import com.karursdo.pincode.data.key
import com.karursdo.pincode.data.plural

/* =====================================================================
   Locality
   ===================================================================== */
@Composable
fun LocScreen(nav: Nav, k: String) {
    val d = Repo.dir ?: return
    val l = remember(k, Repo.version) { d.lbk[k] }
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(l?.n ?: "Locality", nav, "Locality information")
        if (l == null) { EmptyState(Icons.Rounded.Search, "Not in the directory", "This locality is no longer listed."); return@Column }
        val offs = l.offices.mapNotNull { d.off[it] }
        val multi = offs.size > 1
        val groups = l.live.groupBy { it.o }.entries.sortedByDescending { e -> if (e.value.any { it.v != null }) 1 else 0 }
        LazyColumn(contentPadding = ScreenPad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.padding(top = 14.dp)) {
                    Text(l.n, style = MaterialTheme.typography.displaySmall, color = C.Ink)
                    Text(
                        if (multi) "Mapped to ${offs.size} post offices" + (if (l.pins.size > 1) " with ${l.pins.size} different PIN Codes" else "") else "Karur Postal Division · Tamil Nadu Circle",
                        style = MaterialTheme.typography.bodyMedium, color = C.Muted,
                    )
                    if (l.al.isNotEmpty()) Text("Also known as " + l.al.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = C.Violet, modifier = Modifier.padding(top = 3.dp))
                }
            }
            if (multi) item {
                Banner(bold("Multiple postal mappings exist. " to true, "Check the street, landmark or other details in the address to choose the right office before sorting." to false),
                    Icons.Rounded.Warning, C.WarnSoft, Color(0xFFFEDF89), Color(0xFF93370D))
            }
            items(groups, key = { it.key }) { (oid, ms) -> MappingCard(d, l, d.off[oid]!!, ms, multi, nav) }
            val retired = l.m.filter { it.ret != null }
            if (retired.isNotEmpty()) item {
                Banner(bold(retired.joinToString("\n") { m -> "No longer mapped to ${d.off[m.o]?.n} (${fmtDate(m.ret!!.at)}${m.ret!!.why?.let { ": $it" } ?: ""})" } to false),
                    Icons.Rounded.Info, C.BlueSoft, Color(0xFFC7D7FE), Color(0xFF1E3A8A))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MappingCard(d: Directory, l: Loc, o: Office, ms: List<Mapping>, multi: Boolean, nav: Nav) {
    val ctx = LocalContext.current
    val toast = toaster()
    val par = d.parentOf(o); val ho = d.headOf(o); val dv = d.dvOf(o)
    val verified = ms.firstOrNull { it.v != null }
    val kinds = ms.mapNotNull { KIND[it.k]?.title }.distinct().joinToString(", ")
    val beats = ms.mapNotNull { it.b }.distinct().joinToString(", ")
    val fromSorting = ms.any { it.s.contains("VS") || it.s.contains("AV") }
    Column(
        Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = C.Navy.copy(.08f), spotColor = C.Navy.copy(.12f))
            .clip(RoundedCornerShape(24.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(24.dp))
    ) {
        // head: PIN block + office
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFFFFF8F9), Color.White))).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.5.dp, Color(0xFFF6C9D1), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("PIN CODE", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = C.RedDeep.copy(.75f), letterSpacing = 1.6.sp)
                PinText(o.p, 26.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(o.n, style = MaterialTheme.typography.titleLarge, color = C.Ink)
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TypePill(o.t)
                    if (verified != null) Pill("Verified", C.OkSoft, C.OkDeep, Icons.Rounded.CheckCircle) else Pill("Official list", C.BlueSoft, C.Blue)
                    if (multi) Pill("One of several", C.WarnSoft, C.WarnDeep)
                    if (ms.any { it.lb }) Pill("Letter box", Color(0xFFE8EDF7), C.Navy2)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line2))
        // key facts
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row { KVText("Locality / Area", l.n, Modifier.weight(1f)); KVText("Office Type", "${o.typeLabel} (${o.t})", Modifier.weight(1f)) }
            Row {
                KV("Account Office", Modifier.weight(1f)) { LinkText(par?.n ?: "—") { par?.let { nav.office(it.id) } } }
                KV("Delivery Office", Modifier.weight(1f)) {
                    Column {
                        if (dv != null) { LinkText(dv.n) { nav.office(dv.id) }; Text("${o.n} is a non-delivery office", style = MaterialTheme.typography.bodySmall, color = C.Muted) }
                        else LinkText(o.n) { nav.office(o.id) }
                    }
                }
            }
            if (ho != null && ho != par) KV("Head Office") { LinkText(ho.n) { nav.office(ho.id) } }
            Row { KVText("Mapping", kinds + (if (beats.isNotEmpty()) " · $beats" else ""), Modifier.weight(1f)); KVText("Sub Division", o.sd, Modifier.weight(1f)) }
            Row { KVText("District / Taluk", o.d.ifBlank { "—" } + (if (o.tk.isNotBlank()) " / ${o.tk}" else ""), Modifier.weight(1f)); KVText("Circle", "Tamil Nadu", Modifier.weight(1f)) }
            Row {
                KVText("Verification", if (verified != null) "VERIFIED" else "OFFICIAL LIST", Modifier.weight(1f), if (verified != null) C.OkDeep else C.Blue)
                KVText("Last verified", verified?.v?.let { fmtDate(it.at) } ?: "—", Modifier.weight(1f))
            }
            if (verified != null) Text("by ${verified.v!!.by}", style = MaterialTheme.typography.bodySmall, color = C.Muted, modifier = Modifier.padding(bottom = 4.dp))
            if (l.cat != null) KVText("Category", l.cat!!)
            val remarks = l.rem ?: ms.mapNotNull { it.x }.joinToString("; ").ifBlank { null }
            if (remarks != null) KVText("Remarks", remarks)
        }
        // sorting guidance
        val guide = when {
            multi -> bold("This name is also mapped to other offices. Confirm the street / landmark before sorting to " to false, o.n to true, " (PIN ${fmtPin(o.p)})." to false)
            dv != null -> bold(o.n to true, " is a non-delivery office. Refer this article to the delivery channel of " to false, dv.n to true, " — PIN ${fmtPin(o.p)}." to false)
            o.t == "BO" -> bold((if (fromSorting) "As per the village sorting list, refer this article to " else "Based on the recorded mapping, refer this article to ") to false, o.n to true,
                (par?.let { ", in account with ${it.n}" } ?: "") + " — PIN ${fmtPin(o.p)}." to false)
            else -> bold("Refer this article to the delivery channel of " to false, o.n to true, (if (beats.isNotEmpty()) " ($beats)" else "") + " — PIN ${fmtPin(o.p)}." to false)
        }
        Column(
            Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(if (multi) Brush.linearGradient(listOf(Color(0xFF7A2E0E), Color(0xFF93370D))) else C.HeroBrush).padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (multi) Icons.Rounded.Warning else Icons.Rounded.LocalShipping, null, tint = C.Gold, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                Text("SORTING GUIDANCE", style = MaterialTheme.typography.labelSmall, color = C.Gold, letterSpacing = 1.2.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text(guide, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
        }
        // actions
        val share = buildString {
            append(l.n).append("\nPIN Code: ").append(o.p).append("\nPost Office: ").append(o.n).append(" (").append(o.t).append(")")
            par?.let { append("\nAccount Office: ").append(it.n) }; dv?.let { append("\nDelivery Office: ").append(it.n) }
            append("\nKarur Postal Division, Tamil Nadu Circle")
        }
        FlowRow(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("Copy PIN", Icons.Rounded.ContentCopy, { copyText(ctx, o.p); toast("PIN Code ${fmtPin(o.p)} copied") })
            ActionButton("Copy Office", Icons.Rounded.ContentCopy, { copyText(ctx, o.n); toast("${o.n} copied") })
            ActionButton("Share", Icons.Rounded.Share, { shareText(ctx, share) })
            ActionButton("Add/Modify Area", Icons.Rounded.AddLocationAlt, { nav.edit(o.id, l.k) }, primary = true)
        }
        // sources
        Column(Modifier.background(Color(0xFFFAFBFC)).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            ms.forEach { m ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Icon(Icons.Rounded.Description, null, tint = C.Faint, modifier = Modifier.size(14.dp).padding(top = 2.dp)); Spacer(Modifier.width(6.dp))
                    Text(
                        "Source: " + m.s.split(",").joinToString("; ") { d.sourceName(it) } + (if (m.r.isNotBlank()) " (${m.r})" else "") +
                            (m.sp?.let { " · the list shows PIN ${fmtPin(it)}, the office master shows ${fmtPin(o.p)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = C.Muted,
                    )
                }
            }
        }
    }
}

@Composable
fun LinkText(text: String, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = C.Navy3,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).let { if (text != "—") it.then(Modifier.clickableNoRipple(onClick)) else it })
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit) = this.then(Modifier.clickable(onClick = onClick))

/* =====================================================================
   Post Office
   ===================================================================== */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficeScreen(nav: Nav, id: String) {
    val d = Repo.dir ?: return
    val ctx = LocalContext.current
    val toast = toaster()
    val o = d.off[id]
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(o?.n ?: "Post Office", nav, o?.let { "${it.typeLabel} · PIN ${fmtPin(it.p)}" })
        if (o == null) { EmptyState(Icons.Rounded.Apartment, "Office not found", "It may have been closed or renamed."); return@Column }
        val par = d.parentOf(o); val gpar = par?.let { d.parentOf(it) }; val dv = d.dvOf(o)
        val kids = d.kids[o.id].orEmpty().sortedWith(compareBy({ TYPE_ORDER[it.t] }, { it.n }))
        val samePin = d.pins[o.p].orEmpty().filter { it.id != o.id }
        val locs = remember(id, Repo.version) {
            d.oloc[o.id].orEmpty().sortedWith(compareBy({ it.m.b == null }, { it.m.b?.filter { c -> c.isDigit() }?.toIntOrNull() ?: 0 }, { it.loc.n }))
        }
        var filter by rememberSaveable { mutableStateOf("") }
        var seg by rememberSaveable { mutableStateOf("") }
        val beats = locs.mapNotNull { it.m.b }.distinct().sortedWith(compareBy({ it.length }, { it }))
        val shown = locs.filter { (filter.isBlank() || it.loc.k.contains(key(filter))) && (seg.isEmpty() || it.m.b == seg) }
        LazyColumn(contentPadding = ScreenPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(
                    Modifier.padding(top = 14.dp).fillMaxWidth().shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = C.Navy.copy(.08f), spotColor = C.Navy.copy(.12f))
                        .clip(RoundedCornerShape(24.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(24.dp))
                ) {
                    Row(Modifier.background(Brush.linearGradient(listOf(Color(0xFFF7F9FD), Color.White))).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(if (o.t == "HO") C.RedBrush else C.HeroBrush), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MarkunreadMailbox, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(o.n, style = MaterialTheme.typography.titleLarge, color = C.Ink)
                            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                TypePill(o.t); Pill("Active", C.OkSoft, C.OkDeep)
                                Pill(if (o.nonDelivery) "Non-delivery" else "Delivery office", if (o.nonDelivery) C.Line2 else Color(0xFFE8EDF7), if (o.nonDelivery) C.Muted else C.Navy2)
                                if (o.pv.isNotBlank()) Pill("Formerly ${o.pv}", C.WarnSoft, C.WarnDeep)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("PIN", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = C.Faint, letterSpacing = 1.4.sp)
                            PinText(o.p, 22.sp)
                        }
                    }
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        if (dv != null) KV("Delivery Office") { Column { LinkText(dv.n) { nav.office(dv.id) }; Text("Its area is delivered by ${dv.n}", style = MaterialTheme.typography.bodySmall, color = C.Muted) } }
                        Row {
                            KV("Account Office", Modifier.weight(1f)) { LinkText(par?.n ?: "Karur Division") { par?.let { nav.office(it.id) } } }
                            if (gpar != null) KV("Head Office", Modifier.weight(1f)) { LinkText(gpar.n) { nav.office(gpar.id) } } else KVText("Sub Division", o.sd, Modifier.weight(1f))
                        }
                        Row { KVText("District", o.d.ifBlank { "—" }, Modifier.weight(1f)); KVText("Taluk", o.tk.ifBlank { "—" }, Modifier.weight(1f)) }
                        if (gpar != null) KVText("Sub Division", o.sd)
                        if (o.ad.isNotBlank()) KVText("Address", o.ad)
                    }
                    FlowRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton("Copy PIN", Icons.Rounded.ContentCopy, { copyText(ctx, o.p); toast("PIN Code ${fmtPin(o.p)} copied") })
                        ActionButton("Copy Name", Icons.Rounded.ContentCopy, { copyText(ctx, o.n); toast("${o.n} copied") })
                        if (o.ph.isNotBlank()) ActionButton(o.ph, Icons.Rounded.Call, { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + o.ph.replace(" ", "")))) })
                        if (o.la != null && o.lo != null) ActionButton("Map", Icons.Rounded.Map, {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=${o.la},${o.lo}")))
                        })
                        ActionButton("Share", Icons.Rounded.Share, { shareText(ctx, "${o.n}\nPIN Code: ${o.p}" + (par?.let { "\nAccount Office: ${it.n}" } ?: "") + "\nKarur Postal Division") })
                        ActionButton("Add/Modify Area", Icons.Rounded.AddLocationAlt, { nav.edit(o.id) }, primary = true)
                    }
                }
            }
            if (kids.isNotEmpty()) {
                item { SectionTitle(if (o.t == "HO") "Offices under this H.O · ${kids.size}" else "Branch offices · ${kids.size}") }
                items(kids, key = { "k" + it.id }) { SmallOfficeLine(it) { nav.office(it.id) } }
            }
            if (samePin.isNotEmpty()) {
                item { SectionTitle("Also PIN ${fmtPin(o.p)} · ${samePin.size}") }
                items(samePin.take(40), key = { "s" + it.id }) { SmallOfficeLine(it) { nav.office(it.id) } }
            }
            item { SectionTitle("Localities served · ${locs.size}") { Text("${locs.count { it.m.v != null }} verified", style = MaterialTheme.typography.bodySmall, color = C.OkDeep) } }
            if (locs.isEmpty()) item {
                EmptyState(Icons.Rounded.AddLocationAlt, "No localities recorded yet", "The supplied lists do not name any area for this office.") {
                    ActionButton("Add an area", Icons.Rounded.AddLocationAlt, { nav.edit(o.id) }, primary = true)
                }
            } else {
                item { MiniSearch(filter, { filter = it }, "Filter ${locs.size} localities") }
                if (beats.size > 1) item { Chips(listOf("" to "All") + beats.map { it to it.replace("Postman ", "") }, seg, { seg = it }) }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        shown.forEach { x ->
                            PressCard({ nav.loc(x.loc.k) }, shape = RoundedCornerShape(12.dp)) {
                                Row(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(x.loc.n, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = C.Ink)
                                    if (x.loc.offices.size > 1) { Spacer(Modifier.width(5.dp)); Pill("+${x.loc.offices.size - 1}", C.WarnSoft, C.WarnDeep) }
                                    if (x.m.v != null) { Spacer(Modifier.width(4.dp)); Icon(Icons.Rounded.CheckCircle, "Verified", tint = C.Ok, modifier = Modifier.size(14.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MiniSearch(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    TextField(
        value = value, onValueChange = onChange, singleLine = true,
        placeholder = { Text(placeholder, color = C.Faint, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = C.Muted, modifier = Modifier.size(20.dp)) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = C.Ink),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = C.Red,
        ),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, C.Line, RoundedCornerShape(14.dp)),
    )
}

/* =====================================================================
   PIN Code
   ===================================================================== */
@Composable
fun PinScreen(nav: Nav, p: String) {
    val d = Repo.dir ?: return
    val ctx = LocalContext.current
    val toast = toaster()
    val offs = d.pinOfficesSorted(p)
    Column(Modifier.fillMaxSize()) {
        DetailTopBar("PIN ${fmtPin(p)}", nav, offs.firstOrNull()?.let { "${it.sd} Sub Division" })
        if (offs.isEmpty()) { EmptyState(Icons.Rounded.Warning, "${fmtPin(p)} is not in Karur Division", "No post office of Karur Postal Division uses this PIN Code."); return@Column }
        val dels = d.pinDelivery(p); val nds = offs.filter { it.nonDelivery }
        val total = d.pinLocCount(p)
        LazyColumn(contentPadding = ScreenPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Box(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(C.HeroBrush).padding(20.dp)) {
                    Column {
                        Text("PIN CODE", style = MaterialTheme.typography.labelSmall, color = C.Gold, letterSpacing = 2.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(fmtPin(p), style = PinStyle, fontSize = 44.sp, color = Color.White, modifier = Modifier.weight(1f))
                            ActionButton("Copy", Icons.Rounded.ContentCopy, { copyText(ctx, p); toast("PIN Code ${fmtPin(p)} copied") })
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val counts = listOf("HO", "SO", "BO").mapNotNull { t -> offs.count { it.t == t }.takeIf { it > 0 }?.let { "$it $t" } }.joinToString(" · ")
                            HeroMini("${offs.size}", "Offices · $counts", Modifier.weight(1.3f))
                            HeroMini("%,d".format(total), "Localities", Modifier.weight(1f))
                        }
                    }
                }
            }
            if (dels.size == 1 && offs.size > 1) item {
                val del = dels[0]
                Banner(
                    bold("Delivery office for PIN ${fmtPin(p)}: " to false, del.n to true, (if (del.t == "HO") "." else " — the only delivery S.O for this PIN.") to false,
                        (if (nds.isNotEmpty()) " " + nds.joinToString(", ") { it.n } + (if (nds.size > 1) " are non-delivery offices whose areas are" else " is a non-delivery office whose area is") + " delivered by ${del.n}." else "") to false,
                        (if (offs.any { it.t == "BO" && !it.nonDelivery }) " Branch offices deliver their own villages." else "") to false),
                    Icons.Rounded.CheckCircle, C.OkSoft, Color(0xFFABEFC6), Color(0xFF05603A),
                )
            } else if (offs.size > 1) item {
                Banner(bold("This PIN Code is shared by " to false, "${offs.size} post offices" to true, ". Use the locality to find the office that delivers it." to false),
                    Icons.Rounded.Info, C.BlueSoft, Color(0xFFC7D7FE), Color(0xFF1E3A8A))
            }
            item { SectionTitle("Post offices with this PIN") }
            items(offs, key = { it.id }) { o -> OfficeRow(d, o, onClick = { nav.office(o.id) }) }
        }
    }
}

@Composable
private fun HeroMini(v: String, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(.08f)).border(1.dp, Color.White.copy(.12f), RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(v, style = PinStyle, fontSize = 20.sp, color = Color.White)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(.65f), maxLines = 1)
    }
}
