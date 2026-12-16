package com.karursdo.pincode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.data.Directory
import com.karursdo.pincode.data.Office
import com.karursdo.pincode.data.Repo
import com.karursdo.pincode.data.TYPE_ORDER
import com.karursdo.pincode.data.fmtPin
import com.karursdo.pincode.data.key
import com.karursdo.pincode.data.plural
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/** Shared frame for a tab: pull-to-refresh, list with title + search on top. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabList(content: LazyListScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val state = rememberLazyListState()
    val focus = LocalFocusManager.current
    LaunchedEffect(state) { snapshotFlow { state.isScrollInProgress }.collect { if (it) focus.clearFocus() } }
    PullToRefreshBox(isRefreshing = Repo.syncing, onRefresh = { scope.launch { Repo.refresh() } }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = state, contentPadding = ScreenPad, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) { content() }
    }
}

@Composable
private fun TabTitle(title: String, sub: String) {
    Column(Modifier.padding(top = 16.dp, bottom = 6.dp, start = 2.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = C.Ink)
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = C.Muted)
    }
}

/* =====================================================================
   1. Find by Area
   ===================================================================== */
@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
fun AreaTab(nav: Nav) {
    val d = Repo.dir ?: return
    var q by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    var debounced by remember { mutableStateOf(q) }
    var limit by remember { mutableIntStateOf(40) }
    LaunchedEffect(Unit) { snapshotFlow { q }.debounce(120).collect { debounced = it; limit = 40 } }
    val hits = remember(debounced, type, Repo.version) { d.searchLocs(debounced, type.ifEmpty { null }) }
    TabList {
        item { TabTitle("Find by Area", "Village, street, colony or landmark") }
        item { BigSearch(q, { q = it }, "Search area, village, street…") }
        item { Chips(listOf("" to "All", "HO" to "HO", "SO" to "SO", "BO" to "BO"), type, { type = it }, Modifier.padding(top = 4.dp)) }
        if (key(debounced).isEmpty()) {
            item { AreaHome(d, nav) }
        } else if (hits.isEmpty()) {
            item { NoResult(nav, debounced) }
        } else {
            val multi = hits.count { it.loc.offices.size > 1 }
            item {
                SectionTitle("${plural(hits.size, "match", "matches")} for “${debounced.trim()}”") {
                    if (multi > 0) Pill("$multi with several offices", C.WarnSoft, C.WarnDeep)
                }
            }
            items(hits.take(limit), key = { it.loc.k }) { h -> LocRow(d, h, debounced, { nav.loc(h.loc.k) }, Modifier.animateItem()) }
            if (hits.size > limit) item {
                ActionButton("Show more (${hits.size - limit})", Icons.Rounded.TravelExplore, { limit += 40 }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AreaHome(d: Directory, nav: Nav) {
    Column {
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.HeroBrush).padding(18.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Verified, null, tint = C.Gold, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text("ONE SEARCH · ONE VERIFIED POSTAL REFERENCE", style = MaterialTheme.typography.labelSmall, color = C.Gold, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text("Every village, street and colony of Karur Division — with the office that delivers it.",
                    style = MaterialTheme.typography.titleMedium, color = Color.White, fontSize = 17.sp, lineHeight = 23.sp)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeroStat("%,d".format(d.locs.size), "Localities", Modifier.weight(1f))
                    HeroStat("%,d".format(d.off.size), "Post offices", Modifier.weight(1f))
                    HeroStat("${d.pins.size}", "PIN Codes", Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                VanTrail(Modifier.padding(horizontal = 0.dp))
            }
        }
        SectionTitle("Quick access")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickCard("PIN Code", "Every office & area under a PIN", Icons.Rounded.Pin, C.RedSoft, C.Red, Modifier.weight(1f)) { nav.tab("pin") }
            QuickCard("Post Office", "HO, SO and BO directory", Icons.Rounded.Apartment, C.BlueSoft, C.Navy3, Modifier.weight(1f)) { nav.tab("offices") }
        }
        Spacer(Modifier.height(10.dp))
        QuickCard("Add/Modify Area", "Send a correction for review", Icons.Rounded.AddLocationAlt, C.WarnSoft, C.WarnDeep, Modifier.fillMaxWidth()) { nav.tab("add") }
        SectionTitle("Tips")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(18.dp)).padding(14.dp)) {
            listOf(
                "Type part of a name — “kumar” finds Kumarapalayam and Kumaran Nagar.",
                "Different spellings work: Kulithalai finds Kulittalai.",
                "A name under several offices is flagged — check the street before sorting.",
            ).forEach { t ->
                Row(Modifier.padding(vertical = 5.dp)) {
                    Icon(Icons.Rounded.Lightbulb, null, tint = C.Gold, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(9.dp))
                    Text(t, style = MaterialTheme.typography.bodyMedium, color = C.Ink2)
                }
            }
        }
        Credit()
    }
}

@Composable
private fun HeroStat(v: String, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(.08f)).border(1.dp, Color.White.copy(.12f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(v, style = PinStyle, fontSize = 20.sp, color = Color.White)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(.65f), maxLines = 1)
    }
}

@Composable
private fun QuickCard(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    PressCard(onClick, modifier, elevation = 1.dp) {
        Column(Modifier.padding(14.dp)) {
            IconTile(icon, bg, fg, 40.dp, 12.dp)
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = C.Ink)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = C.Muted, maxLines = 2)
        }
    }
}

@Composable
private fun NoResult(nav: Nav, q: String) {
    EmptyState(Icons.Rounded.SearchOff, "No verified postal mapping found", "Check the spelling or try part of the name. If the area is missing, add it under its post office.") {
        ActionButton("Add/Modify Area", Icons.Rounded.AddLocationAlt, { nav.tab("add") }, primary = true)
    }
}

/* =====================================================================
   2. Find by PIN Code
   ===================================================================== */
@Composable
fun PinTab(nav: Nav) {
    val d = Repo.dir ?: return
    var q by rememberSaveable { mutableStateOf("") }
    val pins = remember(q, Repo.version) { d.searchPins(q) }
    val digits = q.filter { it.isDigit() }
    TabList {
        item { TabTitle("Find by PIN Code", "Every office and area under a PIN") }
        item { BigSearch(q, { q = it }, "Type a PIN, e.g. 639 001", numeric = false) }
        if (digits.length == 6 && d.pins[digits] == null) item {
            Banner(bold(fmtPin(digits) to true, " is not a PIN Code of any Post Office in Karur Postal Division." to false),
                Icons.Rounded.Warning, C.BadSoft, Color(0xFFFECDCA), Color(0xFF912018), Modifier.padding(top = 10.dp))
        }
        item { SectionTitle(if (q.isBlank()) "${d.pins.size} PIN Codes in Karur Division" else plural(pins.size, "PIN Code", "PIN Codes")) }
        items(pins, key = { it }) { p -> PinRow(d, p, { nav.pin(p) }, Modifier.animateItem()) }
        if (pins.isEmpty() && digits.length != 6) item { EmptyState(Icons.Rounded.SearchOff, "No PIN Code found", "Karur Division PIN Codes start with 639 or 621.") }
    }
}

/* =====================================================================
   3. Find a Post Office
   ===================================================================== */
@Composable
fun OfficesTab(nav: Nav) {
    val d = Repo.dir ?: return
    var q by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    var sd by rememberSaveable { mutableStateOf("") }
    val hits = remember(q, type, sd, Repo.version) {
        val h = d.searchOffices(q, type.ifEmpty { null }, sd.ifEmpty { null })
        if (key(q).isEmpty()) h.sortedWith(compareBy({ TYPE_ORDER[it.office.t] }, { it.office.n })) else h
    }
    TabList {
        item { TabTitle("Find a Post Office", "HO, SO and BO directory") }
        item { BigSearch(q, { q = it }, "Office name or PIN Code") }
        item { Chips(listOf("" to "All types", "HO" to "Head Offices", "SO" to "Sub Offices", "BO" to "Branch Offices"), type, { type = it }, Modifier.padding(top = 4.dp)) }
        item { Chips(listOf("" to "All sub divisions", "Karur" to "Karur", "Aravakurichi" to "Aravakurichi", "Kulittalai" to "Kulittalai", "Manaparai" to "Manaparai"), sd, { sd = it }) }
        item { SectionTitle("${hits.size} of ${d.off.size} post offices") }
        items(hits.take(400), key = { it.office.id }) { h -> OfficeRow(d, h.office, q, h.similar, { nav.office(h.office.id) }, Modifier.animateItem()) }
        if (hits.isEmpty()) item { EmptyState(Icons.Rounded.SearchOff, "No office matches", "Try part of the name or the PIN Code.") }
    }
}

/* =====================================================================
   4. Add / Modify Area — choose the office
   ===================================================================== */
@Composable
fun AddTab(nav: Nav) {
    val d = Repo.dir ?: return
    var q by rememberSaveable { mutableStateOf("") }
    var sd by rememberSaveable { mutableStateOf("") }
    val groups = remember(q, sd, Repo.version) {
        val offs = d.searchOffices(q, null, sd.ifEmpty { null }).map { it.office }
        val sdo = mapOf("Karur" to 0, "Aravakurichi" to 1, "Kulittalai" to 2, "Manaparai" to 3)
        offs.groupBy { it.p }.entries
            .sortedWith(compareBy({ e -> e.value.minOf { sdo[it.sd] ?: 9 } }, { it.key }))
            .map { e -> e.key to e.value.sortedWith(compareBy<Office>({ TYPE_ORDER[it.t] }, { if (it.nonDelivery) 1 else 0 }, { it.n })) }
    }
    val last = Repo.lastOffice?.let { d.off[it] }
    TabList {
        item { TabTitle("Add / Modify Area", "Send a correction for review") }
        item {
            Banner(bold("Choose the Post Office, then add areas, streets, villages or addressee / firm names — or correct and remove existing ones. " to false,
                "A registered user approves every change before it is published." to true),
                Icons.Rounded.Verified, C.BlueSoft, Color(0xFFC7D7FE), Color(0xFF1E3A8A))
        }
        if (Repo.basket.isNotEmpty()) item {
            val byOffice = Repo.basket.groupBy { it.officeId }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                byOffice.forEach { (oid, list) ->
                    val o = d.off[oid] ?: return@forEach
                    PressCard({ nav.edit(oid) }, Modifier.fillMaxWidth(), color = C.WarnSoft, border = Color(0xFFFEDF89)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconTile(Icons.Rounded.History, Color.White, C.WarnDeep, 38.dp, 12.dp); Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${plural(list.size, "unsent change", "unsent changes")} · ${o.n}", style = MaterialTheme.typography.titleSmall, color = C.Ink)
                                Text("Tap to review and send", style = MaterialTheme.typography.bodySmall, color = C.WarnDeep)
                            }
                            RowChevron()
                        }
                    }
                }
            }
        }
        if (Repo.outbox.isNotEmpty()) item {
            val n = Repo.outbox.sumOf { it.count }
            PressCard({ nav.edit(Repo.outbox.first().officeId) }, Modifier.fillMaxWidth(), color = Color(0xFFF5F7FB), border = C.Line) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.CloudOff, Color.White, C.Navy2, 38.dp, 12.dp); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${plural(n, "change", "changes")} saved on this phone", style = MaterialTheme.typography.titleSmall, color = C.Ink)
                        Text(if (Repo.flushing) "Sending…" else "Sent automatically when you're online", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                    }
                    RowChevron()
                }
            }
        }
        if (last != null && Repo.basket.none { it.officeId == last.id }) item {
            PressCard({ nav.edit(last.id) }, Modifier.fillMaxWidth(), elevation = 1.dp) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.History, C.OkSoft, C.OkDeep, 38.dp, 12.dp); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Continue with ${last.n}", style = MaterialTheme.typography.titleSmall, color = C.Ink)
                        Text("PIN ${fmtPin(last.p)} · ${plural(d.locCount(last), "entry", "entries")}", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                    }
                    RowChevron()
                }
            }
        }
        item { BigSearch(q, { q = it }, "Type office name or PIN Code", Modifier.padding(top = 4.dp)) }
        item { Chips(listOf("" to "All", "Karur" to "Karur", "Aravakurichi" to "Aravakurichi", "Kulittalai" to "Kulittalai", "Manaparai" to "Manaparai"), sd, { sd = it }) }
        groups.forEach { (pin, offs) ->
            item(key = "h$pin") {
                Row(Modifier.padding(top = 12.dp, start = 2.dp).animateItem(), verticalAlignment = Alignment.CenterVertically) {
                    PinText(pin, 16.sp); Spacer(Modifier.width(10.dp))
                    Text(plural(offs.size, "office", "offices").uppercase(), style = MaterialTheme.typography.labelSmall, color = C.Muted, letterSpacing = 1.sp)
                }
            }
            items(offs, key = { it.id }) { o ->
                PressCard({ nav.edit(o.id) }, Modifier.fillMaxWidth().animateItem(), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        TypePill(o.t); Spacer(Modifier.width(10.dp))
                        Text(highlight(o.n, q), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = C.Ink, modifier = Modifier.weight(1f), maxLines = 1)
                        if (o.nonDelivery) { Pill("Non-delivery", C.Line2, C.Muted); Spacer(Modifier.width(6.dp)) }
                        Text(plural(d.locCount(o), "entry", "entries"), style = MaterialTheme.typography.bodySmall, color = C.Faint)
                        Spacer(Modifier.width(2.dp)); RowChevron()
                    }
                }
            }
        }
        if (groups.isEmpty()) item { EmptyState(Icons.Rounded.SearchOff, "No office found", "Try part of the name or the PIN Code.") }
    }
}
