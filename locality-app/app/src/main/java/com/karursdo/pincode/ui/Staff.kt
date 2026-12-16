package com.karursdo.pincode.ui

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.data.AppUser
import com.karursdo.pincode.data.KIND_TITLE
import com.karursdo.pincode.data.MANAGER_ROLES
import com.karursdo.pincode.data.ROLES
import com.karursdo.pincode.data.Repo
import com.karursdo.pincode.data.Req
import com.karursdo.pincode.data.Supabase
import com.karursdo.pincode.data.fmtDate
import com.karursdo.pincode.data.fmtPin
import com.karursdo.pincode.data.plural
import kotlinx.coroutines.launch

/* =====================================================================
   Staff sign-in — reached only by long-pressing the logo or the tiny link in About.
   ===================================================================== */
@Composable
fun LoginScreen(nav: Nav) {
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    fun go() {
        busy = true; err = null
        scope.launch {
            when (val r = Repo.login(user, pw)) {
                Repo.LoginResult.Ok -> { nav.back(); nav.go("review") }
                is Repo.LoginResult.Fail -> err = r.msg
            }
            busy = false
        }
    }
    Box(Modifier.fillMaxSize().background(C.HeroBrush)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(22.dp)) {
            IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
            Spacer(Modifier.height(30.dp))
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(C.RedBrush), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Shield, null, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("Staff sign-in", style = MaterialTheme.typography.displaySmall, color = Color.White)
            Text("For registered users of the Karur SDO portal — to approve additions, corrections and removals.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(.7f))
            Spacer(Modifier.height(26.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(18.dp)) {
                OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true, leadingIcon = { Icon(Icons.Rounded.Person, null, tint = C.Muted) },
                    shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(pw, { pw = it }, label = { Text("Password") }, singleLine = true, leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = C.Muted) },
                    trailingIcon = { IconButton({ show = !show }) { Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Show password", tint = C.Muted) } },
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { go() }))
                err?.let { Text(it, color = C.Bad, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp)) }
                Spacer(Modifier.height(16.dp))
                ActionButton(if (busy) "Signing in…" else "Sign in", Icons.Rounded.Key, { go() }, Modifier.fillMaxWidth(), primary = true, enabled = !busy)
                Spacer(Modifier.height(10.dp))
                Text("Same username and password as krrsdo.vercel.app. Passwords are checked with PBKDF2-SHA256 and never stored on this phone.",
                    style = MaterialTheme.typography.bodySmall, color = C.Muted)
            }
            Credit()
        }
    }
}

/* =====================================================================
   Review queue
   ===================================================================== */
@Composable
fun ReviewScreen(nav: Nav) {
    val s = Repo.session
    if (s == null) { LaunchedEffect(Unit) { nav.back(); nav.go("login") }; return }
    val scope = rememberCoroutineScope()
    val toast = toaster()
    var group by remember { mutableStateOf("open") }
    var rows by remember { mutableStateOf<List<Req>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Req?>(null) }
    val picked = remember { mutableStateListOf<String>() }
    var busy by remember { mutableStateOf(false) }
    suspend fun load() {
        err = null
        try { rows = Repo.loadRequests(group); picked.clear() } catch (e: Exception) { err = Supabase.friendly(e); rows = emptyList() }
    }
    LaunchedEffect(group) { rows = null; load() }
    val d = Repo.dir
    Column(Modifier.fillMaxSize()) {
        DetailTopBar("Review changes", nav, "${s.displayName} · ${s.role}") {
            IconButton({ scope.launch { load() } }) { Icon(Icons.Rounded.Refresh, "Refresh", tint = C.Ink2) }
            IconButton({ Repo.logout(); nav.back(); toast("Signed out") }) { Icon(Icons.AutoMirrored.Rounded.Logout, "Sign out", tint = C.Ink2) }
        }
        LazyColumn(contentPadding = ScreenPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (s.isManager) item {
                PressCard({ nav.go("users") }, Modifier.fillMaxWidth().padding(top = 12.dp), elevation = 1.dp) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Group, C.RedSoft, C.Red, 40.dp, 12.dp); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Users & permissions", style = MaterialTheme.typography.titleSmall, color = C.Ink)
                            Text("Add, edit, disable users and reset passwords", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                        }
                        RowChevron()
                    }
                }
            }
            item { Chips(listOf("open" to "Open", "done" to "Implemented", "rejected" to "Rejected", "all" to "All"), group, { group = it }, Modifier.padding(top = 12.dp)) }
            err?.let { e -> item { Text(e, color = C.Bad, style = MaterialTheme.typography.bodyMedium) } }
            val list = rows
            if (list == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.Red) } }
            else {
                val selectable = list.filter { it.open && Repo.canApprove(it) }
                if (selectable.isNotEmpty()) item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(picked.size == selectable.size, { on -> picked.clear(); if (on) picked.addAll(selectable.map { it.id }) }, colors = CheckboxDefaults.colors(checkedColor = C.Ok))
                        Text("Select all (${selectable.size})", style = MaterialTheme.typography.labelLarge, color = C.Ink2, modifier = Modifier.weight(1f))
                        ActionButton(if (busy) "Approving…" else "Approve ${if (picked.isEmpty()) "" else picked.size}".trim(), Icons.Rounded.DoneAll, {
                            busy = true
                            scope.launch {
                                var ok = 0
                                for (id in picked.toList()) { val r = list.first { it.id == id }; try { Repo.approve(r, ""); ok++ } catch (e: Exception) { toast(Supabase.friendly(e)); break } }
                                toast("${plural(ok, "request", "requests")} approved and published")
                                Repo.afterReview(); load(); busy = false
                            }
                        }, primary = true, enabled = picked.isNotEmpty() && !busy)
                    }
                }
                if (list.isEmpty()) item { EmptyState(Icons.Rounded.Inbox, "Nothing here", if (group == "open") "No changes are waiting for approval." else "No requests in this list.") }
                items(list, key = { it.id }) { r ->
                    ReqRow(r, d, selectable = r in selectable, checked = r.id in picked, onCheck = { if (it) picked += r.id else picked -= r.id }) { open = r }
                }
            }
        }
    }
    open?.let { r -> ReviewSheet(r, onDismiss = { open = null }) { scope.launch { load() } } }
}

@Composable
fun ReqRow(r: Req, d: com.karursdo.pincode.data.Directory?, selectable: Boolean = false, checked: Boolean = false, onCheck: (Boolean) -> Unit = {}, onClick: () -> Unit) {
    val cur = r.currentOfficeId?.let { d?.off?.get(it) }; val nw = r.proposedOfficeId?.let { d?.off?.get(it) }
    val office = when (r.kind) { "correction" -> "${cur?.n ?: "—"} → ${nw?.n ?: "—"}"; "delete", "modify" -> cur?.n ?: ""; else -> nw?.n ?: "" }
    val pin = (nw ?: cur)?.p
    PressCard(onClick, Modifier.fillMaxWidth(), elevation = 1.dp) {
        Row(Modifier.padding(start = if (selectable) 4.dp else 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectable) Checkbox(checked, onCheck, colors = CheckboxDefaults.colors(checkedColor = C.Ok))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) { KindPill(r.kind); Spacer(Modifier.width(6.dp)); StatusPill(r.status) }
                Spacer(Modifier.height(6.dp))
                Text(r.locality + (if (r.kind == "modify") " → ${r.newName}" else ""), style = MaterialTheme.typography.titleMedium, color = C.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("$office${r.beat?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodyMedium, color = C.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${KIND_TITLE[r.kind] ?: r.kind} · by ${r.submittedBy} · ${fmtDate(r.createdAt)}", style = MaterialTheme.typography.bodySmall, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                r.reviewNote?.takeIf { it.isNotBlank() && !r.open }?.let { Text("Reviewer: $it", style = MaterialTheme.typography.bodySmall, color = if (r.status == "Rejected") C.Bad else C.Ink2, maxLines = 2) }
            }
            if (pin != null) { Spacer(Modifier.width(8.dp)); PinTag(pin) }
        }
    }
}

/* =====================================================================
   My submissions (anyone)
   ===================================================================== */
@Composable
fun MineScreen(nav: Nav) {
    var rows by remember { mutableStateOf<List<Req>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Req?>(null) }
    LaunchedEffect(Unit) { try { rows = Repo.loadMine() } catch (e: Exception) { err = Supabase.friendly(e); rows = emptyList() } }
    Column(Modifier.fillMaxSize()) {
        DetailTopBar("My submissions", nav, "Sent from this phone")
        LazyColumn(contentPadding = ScreenPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Spacer(Modifier.height(6.dp)) }
            val saved = Repo.outbox.flatMap { it.reqs }
            if (saved.isNotEmpty()) {
                item { SectionTitle("Saved on this phone · ${saved.size}") { Text(if (Repo.flushing) "Sending…" else "Sent when online", style = MaterialTheme.typography.bodySmall, color = C.Muted) } }
                items(saved, key = { "q" + it.id }) { r -> ReqRow(r, Repo.dir) {} }
                item { Spacer(Modifier.height(6.dp)) }
            }
            if (Repo.outbox.isEmpty()) err?.let { e -> item { Text(e, color = C.Bad, style = MaterialTheme.typography.bodyMedium) } }
            val list = rows
            when {
                list == null -> item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.Red) } }
                list.isEmpty() && Repo.outbox.isNotEmpty() -> {}
                list.isEmpty() -> item { EmptyState(Icons.Rounded.Outbox, "No submissions yet", "Changes you send from Add/Modify Area appear here with their status.") }
                else -> items(list, key = { it.id }) { r -> ReqRow(r, Repo.dir) { open = r } }
            }
        }
    }
    open?.let { r -> ReviewSheet(r, onDismiss = { open = null }) {} }
}

/* =====================================================================
   Users & permissions (Admin / ASP / PA)
   ===================================================================== */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsersScreen(nav: Nav) {
    val s = Repo.session
    if (s == null || !s.isManager) { Column { DetailTopBar("Users & permissions", nav); EmptyState(Icons.Rounded.Lock, "Administrators only", "Only Admin, ASP and PA accounts can manage users.") }; return }
    val scope = rememberCoroutineScope()
    val toast = toaster()
    var users by remember { mutableStateOf<List<AppUser>?>(null) }
    var editing by remember { mutableStateOf<AppUser?>(null) }
    var adding by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf<AppUser?>(null) }
    var deleting by remember { mutableStateOf<AppUser?>(null) }
    var q by remember { mutableStateOf("") }
    suspend fun load() { users = try { Repo.users() } catch (e: Exception) { toast(Supabase.friendly(e)); emptyList() } }
    LaunchedEffect(Unit) { load() }
    fun run(block: suspend () -> Unit, msg: String) = scope.launch {
        try { block(); toast(msg); load() } catch (e: Exception) { toast(e.message?.takeIf { e is IllegalArgumentException } ?: Supabase.friendly(e)) }
    }
    val activeManagers = users.orEmpty().count { it.active && it.isManager }
    Column(Modifier.fillMaxSize()) {
        DetailTopBar("Users & permissions", nav, users?.let { "${it.size} accounts · ${it.count { u -> u.active }} active" }) {
            IconButton({ adding = true }) { Icon(Icons.Rounded.Add, "Add user", tint = C.Red) }
        }
        LazyColumn(contentPadding = ScreenPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { MiniSearch(q, { q = it }, "Search users", Modifier.padding(top = 12.dp)) }
            val list = users
            if (list == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.Red) } }
            else items(list.filter { matchesKey(it.username + " " + it.displayName + " " + it.role, q) }, key = { it.username }) { u ->
                val me = u.username == s.username
                PressCard({ editing = u }, Modifier.fillMaxWidth(), elevation = 1.dp, color = if (u.active) Color.White else Color(0xFFFAFAFB)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(if (u.isManager) C.RedBrush else C.HeroBrush), contentAlignment = Alignment.Center) {
                            Text(u.displayName.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(u.displayName + if (me) " (you)" else "", style = MaterialTheme.typography.titleSmall, color = if (u.active) C.Ink else C.Faint, maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                                Text("@${u.username}", style = MaterialTheme.typography.bodySmall, color = C.Muted); Spacer(Modifier.width(6.dp))
                                Pill(u.role, if (u.isManager) C.RedSoft else Color(0xFFE8EDF7), if (u.isManager) C.RedDeep else C.Navy2)
                                if (u.mustChange) { Spacer(Modifier.width(4.dp)); Pill("Must change password", C.WarnSoft, C.WarnDeep) }
                            }
                        }
                        Switch(
                            u.active, { on ->
                                when {
                                    me && !on -> toast("You can't disable your own account")
                                    !on && u.isManager && activeManagers <= 1 -> toast("Keep at least one active Admin / ASP / PA")
                                    else -> run({ Repo.updateUser(u.username, active = on) }, if (on) "${u.displayName} enabled" else "${u.displayName} disabled")
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = C.Ok),
                        )
                    }
                }
            }
        }
    }

    if (adding) UserDialog(null, onDismiss = { adding = false }) { name, user, role, pw, must ->
        run({ Repo.addUser(user, name, role, pw ?: "", must) }, "User $user added"); adding = false
    }
    editing?.let { u ->
        UserDialog(u, onDismiss = { editing = null }, onReset = { editing = null; resetting = u }, onDelete = { editing = null; deleting = u }) { name, _, role, _, must ->
            if (u.username == s.username && role !in MANAGER_ROLES) { toast("You can't remove your own administrator role"); return@UserDialog }
            if (u.isManager && role !in MANAGER_ROLES && activeManagers <= 1) { toast("Keep at least one active Admin / ASP / PA"); return@UserDialog }
            run({ Repo.updateUser(u.username, name = name, role = role, mustChange = must) }, "Saved"); editing = null
        }
    }
    resetting?.let { u ->
        var pw by remember(u) { mutableStateOf("") }
        var must by remember(u) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { resetting = null }, containerColor = Color.White,
            title = { Text("Reset password", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text("New password for ${u.displayName} (@${u.username})", style = MaterialTheme.typography.bodyMedium, color = C.Muted)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(pw, { pw = it }, label = { Text("New password (min 6)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                    Row(Modifier.clickable { must = !must }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(must, { must = it }, colors = CheckboxDefaults.colors(checkedColor = C.Red)); Text("Ask to change it at next sign-in", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = { TextButton({ run({ Repo.updateUser(u.username, password = pw, mustChange = must) }, "Password reset"); resetting = null }) { Text("Reset", color = C.Red, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ resetting = null }) { Text("Cancel", color = C.Muted) } },
        )
    }
    deleting?.let { u ->
        AlertDialog(
            onDismissRequest = { deleting = null }, containerColor = Color.White,
            title = { Text("Delete ${u.displayName}?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("The account @${u.username} is removed for good and can no longer sign in to the portal or this app. To keep the history, disable it instead.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton({
                    when {
                        u.username == s.username -> toast("You can't delete your own account")
                        u.isManager && u.active && activeManagers <= 1 -> toast("Keep at least one active Admin / ASP / PA")
                        else -> run({ Repo.deleteUser(u.username) }, "User deleted")
                    }
                    deleting = null
                }) { Text("Delete", color = C.Bad, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel", color = C.Muted) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserDialog(
    u: AppUser?, onDismiss: () -> Unit, onReset: () -> Unit = {}, onDelete: () -> Unit = {},
    onSave: (name: String, user: String, role: String, password: String?, mustChange: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(u?.displayName ?: "") }
    var user by remember { mutableStateOf(u?.username ?: "") }
    var role by remember { mutableStateOf(u?.role ?: "USER") }
    var pw by remember { mutableStateOf("") }
    var must by remember { mutableStateOf(u?.mustChange ?: true) }
    var roleOpen by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Color.White,
        title = { Text(if (u == null) "Add user" else "Edit user", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Display name") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(user, { user = it.lowercase().trim() }, label = { Text("Username") }, singleLine = true, enabled = u == null, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ExposedDropdownMenuBox(roleOpen, { roleOpen = it }) {
                    OutlinedTextField(
                        ROLES.firstOrNull { it.first == role }?.second ?: role, {}, readOnly = true, label = { Text("Role") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(roleOpen) }, shape = RoundedCornerShape(14.dp), colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(roleOpen, { roleOpen = false }, containerColor = Color.White) {
                        ROLES.forEach { (v, label) -> DropdownMenuItem({ Text(label) }, { role = v; roleOpen = false }) }
                    }
                }
                if (u == null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(pw, { pw = it }, label = { Text("Password (min 6)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.padding(top = 4.dp).clickable { must = !must }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(must, { must = it }, colors = CheckboxDefaults.colors(checkedColor = C.Red)); Text("Must change password at next sign-in", style = MaterialTheme.typography.bodyMedium)
                }
                Text(if (role in MANAGER_ROLES) "Can approve changes and manage users." else "Can approve changes in the directory.", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                if (u != null) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("Reset password", Icons.Rounded.Key, onReset)
                    ActionButton("Delete", Icons.Rounded.Lock, onDelete, danger = true)
                }
            }
        },
        confirmButton = { TextButton({ onSave(name, user, role, pw.ifEmpty { null }, must) }) { Text(if (u == null) "Add user" else "Save", color = C.Red, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = C.Muted) } },
    )
}

@Suppress("unused") private val keepIcons = listOf(Icons.Rounded.CheckCircle, fmtPin("639001"), 0.sp)
