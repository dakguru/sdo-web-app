package com.karursdo.pincode.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.karursdo.pincode.BuildConfig
import com.karursdo.pincode.data.Repo
import com.karursdo.pincode.data.fmtDate
import com.karursdo.pincode.data.fmtDateTime
import kotlinx.coroutines.launch

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val TABS = listOf(
    Tab("area", "Find Area", Icons.Rounded.LocationOn),
    Tab("pin", "PIN Code", Icons.Rounded.Pin),
    Tab("offices", "Post Office", Icons.Rounded.Apartment),
    Tab("add", "Add/Modify", Icons.Rounded.AddLocationAlt),
)

/** Navigation helpers shared by every screen. */
class Nav(val c: NavHostController) {
    fun loc(k: String) = c.navigate("loc/${enc(k)}")
    fun office(id: String) = c.navigate("office/${enc(id)}")
    fun pin(p: String) = c.navigate("pin/$p")
    fun edit(officeId: String, focus: String = "") = c.navigate("edit/${enc(officeId)}?focus=${enc(focus)}")
    fun go(route: String) = c.navigate(route)
    fun tab(route: String) = c.navigate(route) {
        runCatching { c.graph }.getOrNull()?.let { g -> popUpTo(g.startDestinationId) { saveState = true } }
        launchSingleTop = true; restoreState = true
    }
    fun back() { c.popBackStack() }
    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinApp() {
    val nav = rememberNavController()
    val n = remember(nav) { Nav(nav) }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Repo.lastFlush) {
        val n = Repo.lastFlush
        if (n > 0) { Repo.lastFlush = 0; snack.showSnackbar(if (n == 1) "Your saved changes have been sent" else "$n saved batches of changes have been sent") }
    }
    val scope = rememberCoroutineScope()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "area"
    val ready = Repo.dir != null
    val isTab = TABS.any { it.route == route }
    var about by remember { mutableStateOf(false) }
    var splash by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var updateLater by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val darkHeader = isTab || route == "login"
    androidx.compose.runtime.SideEffect {
        (view.context as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !darkHeader }
    }

    LaunchedEffect(Unit) { Repo.load() }

    CompositionLocalProvider(LocalSnack provides snack, LocalScope provides scope) {
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = C.Bg,
            contentWindowInsets = WindowInsets(0),
            snackbarHost = {
                SnackbarHost(snack) { Snackbar(it, containerColor = C.Navy, contentColor = Color.White, shape = RoundedCornerShape(14.dp)) }
            },
            bottomBar = {
                AnimatedVisibility(isTab && ready, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    BottomTabs(route) { r ->
                        nav.navigate(r) {
                            popUpTo(nav.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
                    }
                }
            },
        ) { pad ->
            Column(Modifier.fillMaxSize().padding(pad)) {
                AnimatedVisibility(isTab, enter = fadeIn(), exit = fadeOut()) {
                    BrandHeader(
                        onAbout = { about = true },
                        onStaff = { if (!ready) Unit else if (Repo.session != null) n.go("review") else n.go("login") },
                    )
                }
                val d = Repo.dir
                if (d == null) { Splash(); return@Column }
                NavHost(
                    nav, startDestination = "area", modifier = Modifier.fillMaxSize(),
                    enterTransition = { if (initialState.destination.route in TABS.map { it.route } && targetState.destination.route in TABS.map { it.route }) fadeIn(tween(220)) else slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(300)) },
                    exitTransition = { if (targetState.destination.route in TABS.map { it.route } && initialState.destination.route in TABS.map { it.route }) fadeOut(tween(160)) else fadeOut(tween(200)) },
                    popEnterTransition = { fadeIn(tween(260)) },
                    popExitTransition = { slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 3 } + fadeOut(tween(260)) },
                ) {
                    composable("area") { AreaTab(n) }
                    composable("pin") { PinTab(n) }
                    composable("offices") { OfficesTab(n) }
                    composable("add") { AddTab(n) }
                    composable("loc/{k}", listOf(navArgument("k") { type = NavType.StringType })) { LocScreen(n, dec(it.arguments?.getString("k"))) }
                    composable("office/{id}", listOf(navArgument("id") { type = NavType.StringType })) { OfficeScreen(n, dec(it.arguments?.getString("id"))) }
                    composable("pin/{p}", listOf(navArgument("p") { type = NavType.StringType })) { PinScreen(n, it.arguments?.getString("p") ?: "") }
                    composable("edit/{id}?focus={focus}", listOf(navArgument("id") { type = NavType.StringType }, navArgument("focus") { type = NavType.StringType; defaultValue = "" })) {
                        EditOfficeScreen(n, dec(it.arguments?.getString("id")), dec(it.arguments?.getString("focus")))
                    }
                    composable("login") { LoginScreen(n) }
                    composable("review") { ReviewScreen(n) }
                    composable("users") { UsersScreen(n) }
                    composable("mine") { MineScreen(n) }
                }
            }
        }
        if (about) AboutSheet(n) { about = false }
        val upd = Repo.update
        AnimatedVisibility(
            upd != null && !updateLater && !splash,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = if (isTab && ready) 84.dp else 16.dp),
            enter = slideInVertically(tween(520, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(400)),
            exit = slideOutVertically(tween(320)) { it } + fadeOut(tween(250)),
        ) {
            upd?.let { u ->
                UpdateBanner(u,
                    onUpdate = { runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u.url))) } },
                    onLater = { updateLater = true })
            }
        }
        if (splash) BrandSplash { splash = false }
    }
    }
}

private fun dec(s: String?) = java.net.URLDecoder.decode(s ?: "", "UTF-8")

@Composable
private fun BottomTabs(route: String, onSelect: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        NavigationBar(containerColor = Color.White, tonalElevation = 0.dp, modifier = Modifier.navigationBarsPadding().height(72.dp), windowInsets = WindowInsets(0)) {
            TABS.forEach { t ->
                val on = route == t.route
                NavigationBarItem(
                    selected = on,
                    onClick = { if (!on) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(t.route) },
                    icon = {
                        if (t.route == "add" && Repo.basket.isNotEmpty())
                            BadgedBox(badge = { Badge(containerColor = C.Red) { Text("${Repo.basket.size}") } }) { Icon(t.icon, t.label) }
                        else Icon(t.icon, t.label)
                    },
                    label = { Text(t.label, style = MaterialTheme.typography.labelMedium, fontSize = 11.sp, maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = C.Red, selectedTextColor = C.Red, indicatorColor = C.RedSoft,
                        unselectedIconColor = C.Faint, unselectedTextColor = C.Muted,
                    ),
                )
            }
        }
    }
}

/** Brand bar. Long-press the logo (or tap the tiny staff dot) to reach the staff sign-in. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BrandHeader(onAbout: () -> Unit, onStaff: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val s = Repo.session
    Box(Modifier.fillMaxWidth().background(C.HeroBrush)) {
        Column(Modifier.statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(C.RedBrush)
                        .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                            onClick = onAbout, onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onStaff() }),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Mail, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    BrandTitle(MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp))
                    Text("Karur Postal Division · Tamil Nadu Circle", color = Color.White.copy(.68f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (s != null) {
                    IconButton(onClick = onStaff) {
                        BadgedBox(badge = { if (Repo.openRequests > 0) Badge(containerColor = C.Gold, contentColor = C.Navy) { Text("${Repo.openRequests}") } }) {
                            Icon(Icons.Rounded.VerifiedUser, "Review changes", tint = C.Gold)
                        }
                    }
                }
                IconButton(onClick = onAbout) { Icon(Icons.Rounded.Info, "About", tint = Color.White.copy(.85f)) }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(C.GoldBrush))
        }
    }
}

@Composable
private fun Splash() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.material3.CircularProgressIndicator(color = C.Red, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(12.dp))
            Text("Loading the directory…", color = C.Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun DetailTopBar(title: String, nav: Nav, sub: String? = null, actions: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().background(Color.White)) {
        Column(Modifier.statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = C.Ink) }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontSize = 17.sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = C.Muted, maxLines = 1)
                }
                actions()
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        }
    }
}

@Composable
fun Credit(modifier: Modifier = Modifier) {
    var disclaimer by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Department of Posts · Karur Postal Division", style = MaterialTheme.typography.bodySmall, color = C.Faint)
        Text(
            "Disclaimer", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = C.Navy3,
            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { disclaimer = true }.padding(horizontal = 8.dp, vertical = 6.dp),
        )
        AnimatedCredit()
    }
    if (disclaimer) DisclaimerDialog { disclaimer = false }
}

/** "Developed by …": rises into view, then a soft gold shine sweeps across it every few seconds
 *  while a gradient underline draws in and gently glows. */
@Composable
internal fun AnimatedCredit() {
    val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(900, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, .8f, .2f, 1f))) }
    val loop = androidx.compose.animation.core.rememberInfiniteTransition(label = "credit")
    val shine by loop.animateFloat(
        -0.3f, 1.3f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.keyframes<Float> { durationMillis = 4200; -0.3f at 900; 1.3f at 2500 }),
        label = "shine",
    )
    val glow by loop.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable<Float>(tween(2500, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "glow",
    )
    var w by remember { mutableStateOf(600f) }
    val style = TextStyle(fontFamily = Cormorant, fontWeight = FontWeight.Bold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 14.sp, letterSpacing = 0.3.sp)
    val base = Brush.horizontalGradient(listOf(C.Red, Color(0xFFE0473D), Color(0xFFD97706), C.Gold))
    val x = shine * w
    val band = w * .22f
    val highlight = Brush.linearGradient(
        listOf(Color.Transparent, Color(0xFFFFF6D6).copy(alpha = .95f), Color.Transparent),
        start = androidx.compose.ui.geometry.Offset(x - band, 0f), end = androidx.compose.ui.geometry.Offset(x + band, 0f),
    )
    val text = "Developed by Arun Selvaraj, Instructor, WTC Karur"
    Column(
        Modifier.graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 18f },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Text(text, style = style.copy(brush = base), modifier = Modifier.onSizeChanged { if (it.width > 0) w = it.width.toFloat() })
            Text(text, style = style.copy(brush = highlight))
        }
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.width(64.dp).height(2.dp)
                .graphicsLayer {
                    scaleX = ((enter.value - .3f) / .7f).coerceIn(0f, 1f) * (.82f + .18f * glow)
                    alpha = .55f + .45f * glow
                }
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.horizontalGradient(listOf(Color.Transparent, C.Red, C.Gold, Color.Transparent))),
        )
    }
}

/** Same text as the website's footer Disclaimer. */
@Composable
fun DisclaimerDialog(onDismiss: () -> Unit) {
    val points = listOf(
        "For reference only." to " This directory is an internal working aid for postal staff of Karur Postal Division, to help identify the Post Office and PIN Code for a locality. It is not an official publication of the Department of Posts.",
        "Source of the data." to " Office, PIN Code and locality details are compiled from departmental office lists, village sorting lists and delivery-area lists, and from additions approved by registered users. They may contain errors or be out of date.",
        "Verify before acting." to " Where a name is listed under more than one office, or anything looks doubtful, confirm with the concerned Post Office before sorting or delivering. Departmental orders and instructions always prevail over this directory.",
        "No liability." to " The developer and the Division are not responsible for any mis-sorting, delay or loss arising from the use of this information.",
        "Corrections welcome." to " If you find a wrong or missing entry, use Add/Modify Area. Every change is reviewed by a registered user before it is published.",
        "Privacy." to " No personal details of staff or customers are shown. The name you give when sending a change is kept only to record who submitted it.",
    )
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss, containerColor = Color.White,
        title = { Text("Disclaimer", style = MaterialTheme.typography.titleLarge, color = C.Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Please read before relying on this directory.", style = MaterialTheme.typography.bodyMedium, color = C.Muted)
                points.forEachIndexed { i, (h, b) ->
                    Row(Modifier.padding(top = 10.dp)) {
                        Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = C.Ink, modifier = Modifier.width(22.dp))
                        Text(bold(h to true, b to false), style = MaterialTheme.typography.bodyMedium, color = C.Ink2)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onDismiss) { Text("I understand", color = C.Red, fontWeight = FontWeight.Bold) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutSheet(nav: Nav, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val d = Repo.dir ?: return
    val close: (() -> Unit) -> Unit = { then -> scope.launch { state.hide() }.invokeOnCompletion { onDismiss(); then() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = C.Bg, dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle(color = C.Line) }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
            Text("Karur PIN Code Directory", style = MaterialTheme.typography.headlineSmall, color = C.Ink)
            Text("Find the right office. Verify the right PIN. Sort mail correctly.", style = MaterialTheme.typography.bodyMedium, color = C.Muted)
            Spacer(Modifier.height(16.dp))
            val offs = d.off.values
            val stats = listOf(
                "Post Offices" to offs.size, "Head Offices" to offs.count { it.t == "HO" }, "Sub Offices" to offs.count { it.t == "SO" },
                "Branch Offices" to offs.count { it.t == "BO" }, "PIN Codes" to d.pins.size, "Localities" to d.locs.size,
            )
            stats.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { (k, v) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(12.dp)) {
                            Text("%,d".format(v), style = PinStyle, fontSize = 22.sp, color = if (k == "Head Offices") C.Red else C.Ink)
                            Text(k, style = MaterialTheme.typography.bodySmall, color = C.Muted, maxLines = 1)
                        }
                    }
                }
            }
            val links = d.officeLinks; val ver = d.verifiedLinks
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(14.dp)) {
                Text("Accuracy control", style = MaterialTheme.typography.titleSmall, color = C.Ink)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(C.Line2)) {
                    Box(Modifier.fillMaxWidth(if (links > 0) ver.toFloat() / links else 0f).height(8.dp).clip(CircleShape).background(C.Ok))
                }
                Spacer(Modifier.height(8.dp))
                Text("%,d of %,d office links verified · %,d names mapped to more than one office".format(ver, links, d.multiOffice), style = MaterialTheme.typography.bodySmall, color = C.Muted)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (Repo.online) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff, null, tint = if (Repo.online) C.Ok else C.Warn)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (Repo.online) "Up to date" else "Offline — showing saved copy", style = MaterialTheme.typography.titleSmall, color = C.Ink)
                    Text(
                        (if (Repo.lastSync > 0) "Synced " + fmtDateTime(Repo.lastSync) else "Bundled data of " + fmtDate(runCatching { java.time.Instant.parse(d.generated).toEpochMilli() }.getOrNull())) +
                            (if (d.liveBeats) " · beat areas live" else ""),
                        style = MaterialTheme.typography.bodySmall, color = C.Muted,
                    )
                }
                IconButton(onClick = { scope.launch { Repo.refresh() } }, enabled = !Repo.syncing) { Icon(Icons.Rounded.Refresh, "Sync now", tint = C.Navy3) }
            }
            Spacer(Modifier.height(10.dp))
            PressCard({ close { nav.go("mine") } }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.Outbox, C.BlueSoft, C.Navy3, 38.dp, 12.dp); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("My submissions", style = MaterialTheme.typography.titleSmall, color = C.Ink)
                        Text("Track changes you sent from this phone", style = MaterialTheme.typography.bodySmall, color = C.Muted)
                    }
                    RowChevron()
                }
            }
            Credit()
            // Deliberately tiny and quiet: only staff who know it is here will use it.
            val s = Repo.session
            Text(
                if (s == null) "Staff sign-in" else "Signed in as ${s.displayName} · Sign out",
                style = MaterialTheme.typography.bodySmall, fontSize = 10.5.sp, color = C.Faint.copy(.7f),
                modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(6.dp))
                    .clickable { if (s == null) close { nav.go("login") } else { Repo.logout(); onDismiss() } }.padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = C.Faint.copy(.5f), modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Suppress("unused") private val keepImports = listOf<Any>(EnterTransition.None, ExitTransition.None)
