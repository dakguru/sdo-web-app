package com.karursdo.pincode.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MoveDown
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.data.Change
import com.karursdo.pincode.data.FIRM
import com.karursdo.pincode.data.KIND
import com.karursdo.pincode.data.Names
import com.karursdo.pincode.data.KIND_TITLE
import com.karursdo.pincode.data.LocAtOffice
import com.karursdo.pincode.data.Office
import com.karursdo.pincode.data.Repo
import com.karursdo.pincode.data.Req
import com.karursdo.pincode.data.Supabase
import com.karursdo.pincode.data.clean
import com.karursdo.pincode.data.fmtDate
import com.karursdo.pincode.data.fmtPin
import com.karursdo.pincode.data.key
import com.karursdo.pincode.data.phon
import com.karursdo.pincode.data.plural
import kotlinx.coroutines.launch

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = C.Navy3, unfocusedBorderColor = C.Line, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
    cursorColor = C.Red, focusedLabelColor = C.Navy3,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditOfficeScreen(nav: Nav, id: String, focus: String) {
    val d = Repo.dir ?: return
    val o = d.off[id] ?: run { Column { DetailTopBar("Add/Modify Area", nav); EmptyState(Icons.Rounded.Info, "Office not found", "") }; return }
    val toast = toaster()
    val scope = rememberCoroutineScope()
    LaunchedEffect(id) { Repo.lastOffice = id }
    var tab by rememberSaveable { mutableStateOf("area") }
    var name by rememberSaveable { mutableStateOf("") }
    var beat by rememberSaveable { mutableStateOf(Repo.beatFor(id)) }
    var filter by rememberSaveable { mutableStateOf(focus.let { d.lbk[it]?.n ?: "" }) }
    var pending by remember { mutableStateOf<List<Req>>(emptyList()) }
    var renaming by remember { mutableStateOf<LocAtOffice?>(null) }
    var removing by remember { mutableStateOf<LocAtOffice?>(null) }
    var moving by remember { mutableStateOf<LocAtOffice?>(null) }
    var reviewing by remember { mutableStateOf<Req?>(null) }
    var sheet by remember { mutableStateOf(false) }
    val focusReq = remember { FocusRequester() }
    suspend fun reloadPending() { pending = Repo.officePending(id) }
    LaunchedEffect(id, Repo.version, Repo.outbox.size) { reloadPending() }
    val saved = Repo.outbox.let { Repo.savedFor(id) }
    val waiting = saved + pending

    val all = remember(id, Repo.version) {
        d.oloc[id].orEmpty().sortedWith(compareBy({ it.m.b == null }, { it.m.b?.filter { c -> c.isDigit() }?.toIntOrNull() ?: 0 }, { it.loc.n }))
    }
    fun isFirm(x: LocAtOffice) = x.m.k == "firm" || x.loc.cat == FIRM
    val areas = all.filterNot(::isFirm); val firms = all.filter(::isFirm)
    val list = if (tab == "area") areas else firms
    val shown = list.filter { filter.isBlank() || it.loc.k.contains(key(filter)) }
    val mine = Repo.basket.filter { it.officeId == id }
    val beats = all.mapNotNull { it.m.b }.distinct().sortedWith(compareBy({ it.length }, { it }))
    fun queuedFor(k: String) = mine.firstOrNull { it.k == k && it.kind != "new" && it.kind != "firm" }
    fun pendingFor(k: String) = waiting.firstOrNull { it.locKey == k && (it.kind == "delete" || it.kind == "modify" || it.kind == "correction") }

    fun add() {
        val nm = clean(name)
        if (nm.length < 2) { toast("Type the ${if (tab == "area") "area" else "name"} first"); return }
        Names.entryProblem(nm, tab == "firm").takeIf { it.isNotEmpty() }?.let { toast(it); return }
        val k = key(nm)
        if (all.any { it.loc.k == k }) { toast("$nm is already listed under this office"); return }
        if (mine.any { it.k == k || key(it.newName) == k }) { toast("$nm is already in your list"); return }
        Repo.setBeat(id, clean(beat))
        // typed as an area but clearly an addressee (school, bank, office…): sent as an addressee
        val firm = tab == "firm" || Names.looksFirm(Names.tidy(nm))
        Repo.basket += Change(id, if (firm) "firm" else "new", nm, k, beat = clean(beat).ifBlank { null }, type = if (firm) "firm" else tab)
        Repo.saveBasket(); name = ""
        val elsewhere = d.lbk[k]?.offices?.firstOrNull()?.let { d.off[it] }
        toast(if (elsewhere != null) "$nm added — note: also listed under ${elsewhere.n}" else if (firm && tab != "firm") "$nm added as an addressee" else "$nm added to your list")
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            DetailTopBar(o.n, nav, "Add / Modify Area · PIN ${fmtPin(o.p)}")
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 150.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.imePadding()) {
                d.dvOf(o)?.let { dv ->
                    item {
                        Banner(bold(o.n to true, " is a non-delivery office; its area is delivered by " to false, dv.n to true, ". Delivery areas are usually entered under ${dv.n}." to false),
                            Icons.Rounded.Info, C.WarnSoft, Color(0xFFFEDF89), Color(0xFF93370D), Modifier.padding(top = 6.dp))
                    }
                }
                if (saved.isNotEmpty()) {
                    item {
                        SectionTitle("Saved on this phone · ${saved.size}") {
                            if (Repo.flushing) Text("Sending…", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                            else Text("Send now", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = C.Red,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { scope.launch { if (Repo.flushOutbox() > 0) toast("Saved changes sent") else toast("Still no internet — they will be sent automatically") } }.padding(6.dp))
                        }
                    }
                    items(saved, key = { "q" + it.id }) { r ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFF5F7FB)).border(1.dp, C.Line, RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            KindPill(r.kind); Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.locality + (if (r.kind == "modify") " → ${r.newName}" else ""), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = C.Ink)
                                Text("${r.submittedBy}${r.beat?.let { " · $it" } ?: ""} · Sends automatically when online", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                            }
                            Icon(Icons.Rounded.CloudOff, null, tint = C.Faint, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (pending.isNotEmpty()) {
                    item { SectionTitle("Waiting for approval · ${pending.size}") { Text(if (Repo.session != null) "Tap to review" else "A registered user will review", style = MaterialTheme.typography.bodySmall, color = C.Muted) } }
                    items(pending, key = { "p" + it.id }) { r ->
                        PressCard({ reviewing = r }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = Color(0xFFFFFCF5), border = Color(0xFFFEDF89)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                KindPill(r.kind); Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.locality + (if (r.kind == "modify") " → ${r.newName}" else ""), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = C.Ink)
                                    Text("${r.submittedBy} · ${fmtDate(r.createdAt)}${r.beat?.let { " · $it" } ?: ""} · ${r.status}", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                                }
                                Icon(Icons.Rounded.HourglassTop, null, tint = C.Warn, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                item {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        listOf("area" to "Delivery areas · ${areas.size}", "firm" to "Addressees / Firms · ${firms.size}").forEachIndexed { i, (v, label) ->
                            SegmentedButton(
                                selected = tab == v, onClick = { tab = v }, shape = SegmentedButtonDefaults.itemShape(i, 2),
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = C.Navy, activeContentColor = Color.White, inactiveContainerColor = Color.White, inactiveContentColor = C.Ink2, activeBorderColor = C.Navy, inactiveBorderColor = C.Line),
                                icon = {},
                            ) { Text(label, style = MaterialTheme.typography.labelLarge, fontSize = 12.5.sp, maxLines = 1) }
                        }
                    }
                }
                item {
                    Column(
                        Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = C.Navy.copy(.08f), spotColor = C.Navy.copy(.1f))
                            .clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, Color(0xFFC7D7FE), RoundedCornerShape(20.dp)).padding(14.dp)
                    ) {
                        Text(if (tab == "area") "ADD A NEW AREA, STREET, VILLAGE OR COLONY" else "ADD AN ADDRESSEE, OFFICE OR FIRM NAME", style = MaterialTheme.typography.labelSmall, color = C.Ink2, letterSpacing = 0.9.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth().focusRequester(focusReq),
                            placeholder = { Text(if (tab == "area") "e.g. Bharathi Nagar 2nd Cross" else "e.g. Sri Murugan Textiles, Cheran Nagar", color = C.Faint) },
                            shape = RoundedCornerShape(14.dp), colors = fieldColors(),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { add() }),
                        )
                        MatchPanel(name, o, all, mine, waiting)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                beat, { beat = it }, singleLine = true, modifier = Modifier.weight(1f),
                                placeholder = { Text("Beat (optional)", color = C.Faint) }, shape = RoundedCornerShape(14.dp), colors = fieldColors(),
                            )
                            Spacer(Modifier.width(8.dp))
                            ActionButton("Add", Icons.Rounded.Add, { add(); focusReq.requestFocus() }, Modifier.height(56.dp), primary = true)
                        }
                        if (beats.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Chips(beats.map { it to it.replace("Postman ", "") }, beat, { beat = if (beat == it) "" else it })
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Press Add after each one. Your list is sent together at the end.", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                    }
                }
                item { MiniSearch(filter, { filter = it }, "Find in ${list.size} existing ${if (tab == "area") "areas" else "names"}", Modifier.padding(top = 6.dp)) }
                items(shown, key = { it.loc.k }) { x ->
                    val k = x.loc.k
                    val pend = pendingFor(k); val qd = queuedFor(k)
                    var menu by remember { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth().animateItem().clip(RoundedCornerShape(14.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(14.dp))
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 46.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                x.loc.n, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                                color = if (qd?.kind == "delete") C.Faint else C.Ink,
                                textDecoration = if (qd?.kind == "delete") androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                            )
                            Text(
                                (x.m.b ?: KIND[x.m.k]?.title ?: "") + (if (x.loc.offices.size > 1) " · also under ${plural(x.loc.offices.size - 1, "other office", "other offices")}" else ""),
                                style = MaterialTheme.typography.bodySmall, color = C.Faint,
                            )
                        }
                        when {
                            pend != null -> Pill(if (pend.kind == "delete") "Removal pending" else if (pend.kind == "modify") "Rename pending" else "Move pending", C.WarnSoft, C.WarnDeep)
                            qd != null -> Pill("In your list", Color(0xFFE8EDF7), C.Navy2)
                            else -> Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Change", tint = C.Muted) }
                                DropdownMenu(menu, { menu = false }, containerColor = Color.White) {
                                    DropdownMenuItem({ Text("Correct the name") }, { menu = false; renaming = x }, leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null, tint = C.Navy3) })
                                    DropdownMenuItem({ Text("Move to another office") }, { menu = false; moving = x }, leadingIcon = { Icon(Icons.Rounded.MoveDown, null, tint = C.Navy3) })
                                    DropdownMenuItem({ Text("Remove from this office", color = C.Bad) }, { menu = false; removing = x }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = C.Bad) })
                                }
                            }
                        }
                    }
                }
                if (shown.isEmpty()) item {
                    EmptyState(Icons.Rounded.Inventory2, if (filter.isBlank()) "Nothing listed yet" else "No match", if (filter.isBlank()) "Add the first one above." else "Clear the filter to see all entries.")
                }
            }
        }
        // tray
        AnimatedVisibility(mine.isNotEmpty(), Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            Row(
                Modifier.navigationBarsPadding().padding(14.dp).fillMaxWidth()
                    .shadow(18.dp, RoundedCornerShape(20.dp), ambientColor = C.Navy.copy(.25f), spotColor = C.Navy.copy(.3f))
                    .clip(RoundedCornerShape(20.dp)).background(C.HeroBrush).clickable { sheet = true }.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(C.Red), contentAlignment = Alignment.Center) {
                    Text("${mine.size}", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Your changes", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Text("Review and send for approval", color = Color.White.copy(.65f), style = MaterialTheme.typography.bodySmall)
                }
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 9.dp)) {
                    Text("Review & send", color = C.Navy, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)
                }
            }
        }
    }

    renaming?.let { x ->
        var nn by remember(x) { mutableStateOf(x.loc.n) }
        AlertDialog(
            onDismissRequest = { renaming = null }, containerColor = Color.White,
            title = { Text("Correct the name", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text("The old name is kept as an alternative name so searches still find it.", style = MaterialTheme.typography.bodyMedium, color = C.Muted)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(nn, { nn = it }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                }
            },
            confirmButton = {
                TextButton({
                    val v = clean(nn)
                    val bad = Names.entryProblem(v, tab == "firm")
                    if (bad.isNotEmpty()) { toast(bad); return@TextButton }
                    if (v.isNotEmpty() && v != x.loc.n) { Repo.basket += Change(id, "modify", x.loc.n, x.loc.k, newName = v, type = tab); Repo.saveBasket(); toast("Rename added to your list") }
                    renaming = null
                }) { Text("Add to my list", color = C.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ renaming = null }) { Text("Cancel", color = C.Muted) } },
        )
    }
    removing?.let { x ->
        var why by remember(x) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { removing = null }, containerColor = Color.White,
            title = { Text("Remove from ${o.n}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(bold(x.loc.n to true, " will no longer be listed under this office once a registered user approves it. The history is kept." to false), style = MaterialTheme.typography.bodyMedium, color = C.Ink2)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(why, { why = it }, label = { Text("Reason (optional)") }, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton({ Repo.basket += Change(id, "delete", x.loc.n, x.loc.k, why = clean(why).ifBlank { null }, type = tab); Repo.saveBasket(); removing = null; toast("Removal added to your list") }) {
                    Text("Add removal to my list", color = C.Bad, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton({ removing = null }) { Text("Cancel", color = C.Muted) } },
        )
    }
    moving?.let { x ->
        OfficePicker(title = "Move “${x.loc.n}” to…", exclude = id, onDismiss = { moving = null }) { to ->
            Repo.basket += Change(id, "correction", x.loc.n, x.loc.k, toOfficeId = to.id, type = tab); Repo.saveBasket()
            moving = null; toast("Move to ${to.n} added to your list")
        }
    }
    reviewing?.let { r -> ReviewSheet(r, onDismiss = { reviewing = null }) { scope.launch { reloadPending() } } }
    if (sheet) BasketSheet(o, onDismiss = { sheet = false }) { scope.launch { reloadPending() } }
}

@Composable
fun KindPill(kind: String) = when (kind) {
    "delete" -> Pill("Remove", C.BadSoft, C.Bad)
    "modify" -> Pill("Rename", Color(0xFFE8EDF7), C.Navy2)
    "firm" -> Pill("Add firm", C.VioletSoft, C.Violet)
    "correction" -> Pill("Move", C.WarnSoft, C.WarnDeep)
    "alias" -> Pill("Alt. name", C.VioletSoft, C.Violet)
    else -> Pill("Add", C.OkSoft, C.OkDeep)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BasketSheet(o: Office, onDismiss: () -> Unit, onSent: () -> Unit) {
    val d = Repo.dir ?: return
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val toast = toaster()
    val s = Repo.session
    var name by remember { mutableStateOf(s?.displayName ?: Repo.myName) }
    var publish by remember { mutableStateOf(s != null) }
    var busy by remember { mutableStateOf(false) }
    val items = Repo.basket.filter { it.officeId == o.id }
    ModalBottomSheet(onDismiss, sheetState = state, containerColor = C.Bg) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 18.dp).verticalScroll(rememberScrollState())) {
            Text("Your changes · ${o.n}", style = MaterialTheme.typography.titleLarge, color = C.Ink)
            Text("PIN ${fmtPin(o.p)} · ${plural(items.size, "change", "changes")}", style = MaterialTheme.typography.bodyMedium, color = C.Muted)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(18.dp))) {
                items.forEachIndexed { i, c ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line2))
                    Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        KindPill(c.kind); Spacer(Modifier.width(10.dp))
                        Text(
                            c.name + when (c.kind) { "modify" -> " → ${c.newName}"; "correction" -> " → ${d.off[c.toOfficeId]?.n}"; else -> "" } + (c.beat?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = C.Ink, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        IconButton({ Repo.basket.remove(c); Repo.saveBasket(); if (Repo.basket.none { it.officeId == o.id }) onDismiss() }) {
                            Icon(Icons.Rounded.Close, "Remove from list", tint = C.Faint)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(name, { name = it }, label = { Text("Your name *") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            if (s != null) Row(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).clickable { publish = !publish }.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(publish, { publish = it }, colors = CheckboxDefaults.colors(checkedColor = C.Ok))
                Text("Approve & publish now (signed in as ${s.displayName})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = C.Ink2)
            }
            if (!Repo.online) Text("You're offline. Your changes will be saved on this phone and sent automatically when the internet is back.",
                style = MaterialTheme.typography.bodySmall, color = C.WarnDeep, modifier = Modifier.padding(top = 10.dp))
            Spacer(Modifier.height(14.dp))
            ActionButton(
                if (busy) "Sending…" else if (s != null && publish) "Publish ${plural(items.size, "change", "changes")}" else "Send ${plural(items.size, "change", "changes")} for approval",
                Icons.Rounded.Send, {
                    if (clean(name).isEmpty()) { toast("Enter your name"); return@ActionButton }
                    busy = true; Repo.myName = clean(name)
                    scope.launch {
                        try {
                            val res = Repo.send(items, clean(name), publish)
                            Repo.basket.removeAll(items); Repo.saveBasket()
                            toast(when {
                                res.queued -> "No internet — ${plural(items.size, "change", "changes")} saved on this phone. They will be sent automatically when you're online."
                                res.published > 0 -> "${plural(res.published, "change", "changes")} published"
                                else -> "${plural(items.size, "change", "changes")} sent for approval"
                            })
                            if (res.published > 0) Repo.afterReview()
                            onSent(); state.hide(); onDismiss()
                        } catch (e: Exception) { toast(Supabase.friendly(e)) } finally { busy = false }
                    }
                }, Modifier.fillMaxWidth(), primary = true, enabled = !busy && items.isNotEmpty(),
            )
            Spacer(Modifier.height(8.dp))
            Text(if (s != null) "Every change is recorded in the audit history with your name." else "Nothing changes in the directory until a registered user approves it.",
                style = MaterialTheme.typography.bodySmall, color = C.Muted, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
fun OfficePicker(title: String, exclude: String?, onDismiss: () -> Unit, onPick: (Office) -> Unit) {
    val d = Repo.dir ?: return
    var q by remember { mutableStateOf("") }
    val hits = remember(q) { d.searchOffices(q).map { it.office }.filter { it.id != exclude }.take(60) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Color.White,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, placeholder = { Text("Office name or PIN") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(hits, key = { it.id }) { o ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPick(o) }.padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TypePill(o.t); Spacer(Modifier.width(8.dp))
                            Text(o.n, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(fmtPin(o.p), style = PinStyle, fontSize = 13.sp, color = C.Red)
                        }
                    }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onDismiss) { Text("Cancel", color = C.Muted) } },
    )
}

/** Approve / reject sheet for one request (signed-in users) or a read-only status view. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSheet(r: Req, onDismiss: () -> Unit, onDone: () -> Unit) {
    val d = Repo.dir ?: return
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val toast = toaster()
    var note by remember { mutableStateOf(r.reviewNote ?: "") }
    var busy by remember { mutableStateOf(false) }
    val cur = r.currentOfficeId?.let { d.off[it] }; val nw = r.proposedOfficeId?.let { d.off[it] }
    val canAct = Repo.session != null && r.open
    fun act(block: suspend () -> Unit, msg: String) {
        busy = true
        scope.launch {
            try { block(); toast(msg); Repo.afterReview(); onDone(); state.hide(); onDismiss() }
            catch (e: Exception) { toast(Supabase.friendly(e)) } finally { busy = false }
        }
    }
    ModalBottomSheet(onDismiss, sheetState = state, containerColor = C.Bg) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 18.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) { KindPill(r.kind); Spacer(Modifier.width(8.dp)); StatusPill(r.status) }
            Spacer(Modifier.height(8.dp))
            Text(r.locality + (if (r.kind == "modify") " → ${r.newName}" else ""), style = MaterialTheme.typography.headlineSmall, color = C.Ink)
            Text("${KIND_TITLE[r.kind] ?: r.kind} · ${r.id} · ${fmtDate(r.createdAt)}", style = MaterialTheme.typography.bodySmall, color = C.Muted)
            Spacer(Modifier.height(12.dp))
            val (txt, bg, bd, fg) = when (r.kind) {
                "delete" -> Quad(bold("Remove " to false, r.locality to true, " from " to false, (cur?.n ?: "") to true, " (PIN ${fmtPin(cur?.p)})." to false), C.BadSoft, Color(0xFFFECDCA), Color(0xFF912018))
                "modify" -> Quad(bold("Rename " to false, r.locality to true, " to " to false, (r.newName ?: "") to true, " under ${cur?.n} (PIN ${fmtPin(cur?.p)})." to false), C.BlueSoft, Color(0xFFC7D7FE), Color(0xFF1E3A8A))
                "correction" -> Quad(bold("Move " to false, r.locality to true, " from ${cur?.n ?: "—"} to " to false, (nw?.n ?: "") to true, " (PIN ${fmtPin(nw?.p)})." to false), C.WarnSoft, Color(0xFFFEDF89), Color(0xFF93370D))
                else -> Quad(bold("Add " to false, r.locality to true, " under " to false, (nw?.n ?: "") to true, " — PIN ${fmtPin(nw?.p)}${r.beat?.let { " · $it" } ?: ""}." to false), C.OkSoft, Color(0xFFABEFC6), Color(0xFF05603A))
            }
            Banner(txt, Icons.Rounded.Info, bg, bd, fg)
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 4.dp)) {
                KVText("Submitted by", r.submittedBy + (r.submitterOffice?.let { " · $it" } ?: ""))
                r.details?.let { KVText("Details", it) }
                r.reviewedBy?.let { KVText("Reviewed by", it + " · " + fmtDate(r.reviewedAt)) }
                r.reviewNote?.takeIf { it.isNotBlank() }?.let { KVText("Reviewer's note", it) }
            }
            if (canAct) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(note, { note = it }, label = { Text("Note to the submitter (needed to reject)") }, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                if (Repo.canApprove(r)) ActionButton("Approve & publish", Icons.Rounded.Send, { act({ Repo.approve(r, note) }, "Approved and published") }, Modifier.fillMaxWidth(), primary = true, enabled = !busy)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("Clarify", Icons.Rounded.Info, {
                        if (clean(note).length < 4) toast("Write a short note for the submitter") else act({ Repo.setStatus(r, "Clarification Required", note) }, "Asked for clarification")
                    }, Modifier.weight(1f), enabled = !busy)
                    ActionButton("Reject", Icons.Rounded.Close, {
                        if (clean(note).length < 4) toast("Write a short note for the submitter") else act({ Repo.setStatus(r, "Rejected", note) }, "Rejected")
                    }, Modifier.weight(1f), danger = true, enabled = !busy)
                }
            }
        }
    }
}

private data class Quad<A, B, C2, D>(val a: A, val b: B, val c: C2, val d: D)

@Composable
fun StatusPill(status: String) = when (status) {
    "Implemented", "Approved" -> Pill(status, C.OkSoft, C.OkDeep)
    "Rejected" -> Pill(status, C.BadSoft, C.Bad)
    "Clarification Required" -> Pill("Clarification", C.WarnSoft, C.WarnDeep)
    "Under Review" -> Pill(status, Color(0xFFE8EDF7), C.Navy2)
    else -> Pill(status, C.BlueSoft, C.Blue)
}

@Suppress("unused") private val keep = mutableStateListOf<Int>()


/** Live "already entered?" check shown under the Add field while typing. */
@Composable
private fun MatchPanel(raw: String, o: Office, all: List<LocAtOffice>, mine: List<Change>, pending: List<Req>) {
    val d = Repo.dir ?: return
    val q = key(raw); val pq = phon(raw)
    data class Hit(val rank: Int, val label: String, val bg: Color, val fg: Color, val name: String, val sub: String)
    val hits = remember(q, all, mine.size, pending, Repo.version) {
        if (q.length < 2) return@remember emptyList<Hit>()
        fun hit(k: String) = k.contains(q) || (pq.length > 3 && phon(k).contains(pq))
        val out = ArrayList<Hit>(); val seen = HashSet<String>()
        fun push(h: Hit, k: String) { if (seen.add(k + h.rank)) out += h }
        all.forEach { x -> if (hit(x.loc.k)) push(
            if (x.loc.k == q) Hit(0, "Already here", C.BadSoft, C.Bad, x.loc.n, x.m.b ?: KIND[x.m.k]?.title ?: "")
            else Hit(1, "Listed here", C.WarnSoft, C.WarnDeep, x.loc.n, x.m.b ?: KIND[x.m.k]?.title ?: ""), x.loc.k) }
        mine.forEach { c -> val nm = c.newName?.takeIf { it.isNotBlank() } ?: c.name; val k = key(nm)
            if (hit(k)) push(Hit(if (k == q) 0 else 2, "In your list", Color(0xFFE8EDF7), C.Navy2, nm, ""), k) }
        pending.forEach { p -> val nm = p.newName?.takeIf { it.isNotBlank() } ?: p.locality; val k = key(nm)
            if (hit(k)) push(Hit(if (k == q) 0 else 2, "Awaiting approval", C.WarnSoft, C.WarnDeep, nm, "${p.submittedBy} · ${p.status}"), k) }
        var other = 0
        for (l in d.lbk.values) {
            if (other >= 4) break
            if (!hit(l.k) || o.id in l.offices || l.offices.isEmpty()) continue
            other++
            val ofs = l.offices.mapNotNull { d.off[it] }
            push(Hit(3, "Other office", Color(0xFFF2F4F7), Color(0xFF475467), l.n,
                ofs.take(2).joinToString(", ") { "${it.n} · ${fmtPin(it.p)}" } + if (ofs.size > 2) " +${ofs.size - 2}" else ""), l.k)
        }
        out.sortedBy { it.rank }
    }
    androidx.compose.animation.AnimatedVisibility(q.length >= 2, enter = fadeIn() + androidx.compose.animation.expandVertically(), exit = fadeOut() + androidx.compose.animation.shrinkVertically()) {
        val exact = hits.any { it.rank == 0 }
        Column(
            Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White)
                .border(if (exact) 1.5.dp else 1.dp, if (exact) Color(0xFFFDA29B) else C.Line, RoundedCornerShape(14.dp))
        ) {
            if (hits.isEmpty()) {
                Text("✓ Not listed yet under ${o.n} — you can add it.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = C.OkDeep, modifier = Modifier.fillMaxWidth().background(C.OkSoft).padding(12.dp))
            } else {
                Text(if (exact) "ALREADY ENTERED — NO NEED TO ADD IT AGAIN" else "SIMILAR NAMES ALREADY ENTERED · ${hits.size}",
                    style = MaterialTheme.typography.labelSmall, letterSpacing = 0.8.sp, color = if (exact) C.Bad else C.Muted,
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFF8F9FB)).padding(horizontal = 12.dp, vertical = 8.dp))
                hits.take(6).forEach { h ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pill(h.label.uppercase(), h.bg, h.fg); Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(highlight(h.name, raw), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = C.Ink)
                            if (h.sub.isNotBlank()) Text(h.sub, style = MaterialTheme.typography.bodySmall, color = C.Muted, maxLines = 2)
                        }
                    }
                }
                if (hits.size > 6) Text("+${hits.size - 6} more", style = MaterialTheme.typography.bodySmall, color = C.Muted, modifier = Modifier.padding(start = 12.dp, bottom = 8.dp))
            }
        }
    }
}
