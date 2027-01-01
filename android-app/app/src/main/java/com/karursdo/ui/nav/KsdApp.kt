package com.karursdo.ui.nav

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Villa
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Villa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.karursdo.ui.directory.DirectoryScreen
import com.karursdo.ui.directory.EmployeeDetailScreen
import com.karursdo.ui.directory.OfficeDetailScreen
import com.karursdo.ui.directory.OutsiderDetailScreen
import com.karursdo.ui.cpv.CpvDetailScreen
import com.karursdo.ui.cpv.CpvListScreen
import com.karursdo.ui.home.HomeScreen
import com.karursdo.ui.inspection.InspectionProgrammeScreen
import com.karursdo.ui.people.BirthdaysScreen
import com.karursdo.ui.people.RetirementsScreen
import com.karursdo.ui.performance.PerformanceHomeScreen
import com.karursdo.ui.phone.PhoneDirectoryScreen
import com.karursdo.ui.sb46.Sb46DetailScreen
import com.karursdo.ui.sb46.Sb46ListScreen
import com.karursdo.ui.performance.PerformanceOfficeScreen
import com.karursdo.ui.ingest.ImportScreen
import com.karursdo.ui.mo.MoLandingScreen
import com.karursdo.ui.mo.MoOfficeDetailScreen
import com.karursdo.ui.mo.MoOverseerScreen
import com.karursdo.ui.offices.OfficeManagementScreen
import com.karursdo.ui.offices.OfficeMasterDetailScreen
import com.karursdo.data.repo.UserDataRepository
import com.karursdo.ui.chat.ChatScreen
import com.karursdo.ui.events.EventsAdminScreen
import com.karursdo.ui.scaffolds.ArrangementsScreen
import com.karursdo.ui.user.ProfileScreen
import com.karursdo.ui.user.UserAdminScreen

private data class BottomDest(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

private val TAB_ROUTES = listOf(HomeRoute, MessageRoute, OfficeManagementRoute, MoRoute, ProfileRoute)
private fun tabOf(d: NavDestination?) = TAB_ROUTES.indexOfFirst { d?.hasRoute(it::class) == true }

/** The bottom bar around whatever [navController] shows. */
@Composable
fun KsdShell(navController: NavHostController, content: @Composable (PaddingValues) -> Unit) {
    val backStack by navController.currentBackStackEntryAsState()

    val bottomDests = remember { listOf(
        BottomDest(HomeRoute, "Home", Icons.Outlined.Home, Icons.Rounded.Home),
        BottomDest(MessageRoute, "Messages", Icons.Outlined.ChatBubbleOutline, Icons.Rounded.ChatBubble),
        BottomDest(OfficeManagementRoute, "Offices", Icons.Outlined.Villa, Icons.Rounded.Villa),
        BottomDest(MoRoute, "Overseers", Icons.Outlined.Route, Icons.Rounded.Route),
        BottomDest(ProfileRoute, "Profile", Icons.Outlined.AccountCircle, Icons.Rounded.AccountCircle)
    ) }

    // The tab stays lit while the user is on a screen opened from it.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val here = tabOf(backStack?.destination)
    LaunchedEffect(here) { if (here >= 0) tab = here }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                bottomDests.forEachIndexed { i, dest ->
                    val selected = tab == i
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            // Tapping the lit tab goes back to its first screen.
                            tab = i
                            if (!(selected && navController.popBackStack(dest.route, inclusive = false)) && here != i) {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(if (selected) dest.selectedIcon else dest.icon, contentDescription = null) },
                        label = { Text(dest.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    ) { padding -> content(padding) }
}

@Composable
fun KsdApp(onLogout: () -> Unit = {}) {
    val navController = rememberNavController()
    KsdShell(navController) { padding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            // Between tabs: a quick cross-fade. Into a screen and back: a short slide with it.
            enterTransition = {
                if (tabOf(targetState.destination) >= 0) fadeIn(tween(200))
                else fadeIn(tween(240)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 8 }
            },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = {
                fadeOut(tween(160)) + slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 8 }
            },
            // Consume the Scaffold's inset padding so screens that pad by WindowInsets.ime
            // (the chat input bar) measure the keyboard relative to the content area rather
            // than the whole screen — without this the bar floats a bottom-bar's height above
            // the keyboard.
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    onOpenImport = { navController.navigate(ImportRoute) },
                    onOpenDirectory = { navController.navigate(DirectoryRoute) },
                    onOpenArrangements = { navController.navigate(ArrangementsRoute) },
                    onOpenMailOverseers = {
                        navController.navigate(MoRoute) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenOverseer = { mo -> navController.navigate(MoOverseerRoute(mo)) },
                    onOpenMoOffice = { id -> navController.navigate(MoOfficeDetailRoute(id)) },
                    onOpenCpv = { navController.navigate(CpvRoute) },
                    onOpenSb46 = { navController.navigate(Sb46Route) },
                    onOpenBirthdays = { navController.navigate(BirthdaysRoute) },
                    onOpenRetirements = { navController.navigate(RetirementsRoute) },
                    onOpenPerformance = { navController.navigate(PerformanceRoute) },
                    onOpenPhoneDirectory = { navController.navigate(PhoneDirectoryRoute) },
                    onOpenInspection = { sl -> navController.navigate(InspectionProgrammeRoute(sl)) }
                )
            }
            composable<PerformanceRoute> {
                PerformanceHomeScreen(
                    onBack = { navController.popBackStack() },
                    onOpenOffice = { office, mode ->
                        navController.navigate(PerformanceOfficeRoute(office, mode))
                    }
                )
            }
            composable<PerformanceOfficeRoute> { entry ->
                val r = entry.toRoute<PerformanceOfficeRoute>()
                PerformanceOfficeScreen(
                    officeName = r.office,
                    initialMode = r.mode,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<PhoneDirectoryRoute> {
                PhoneDirectoryScreen(onBack = { navController.popBackStack() })
            }
            composable<InspectionProgrammeRoute> { entry ->
                InspectionProgrammeScreen(
                    openSl = entry.toRoute<InspectionProgrammeRoute>().sl,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<BirthdaysRoute> {
                BirthdaysScreen(onBack = { navController.popBackStack() })
            }
            composable<RetirementsRoute> {
                RetirementsScreen(onBack = { navController.popBackStack() })
            }
            composable<CpvRoute> {
                CpvListScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBatch = { key, title -> navController.navigate(CpvDetailRoute(key, title)) }
                )
            }
            composable<CpvDetailRoute> { entry ->
                val r = entry.toRoute<CpvDetailRoute>()
                CpvDetailScreen(
                    officeKey = r.officeKey,
                    title = r.title,
                    onBack = { navController.popBackStack() }
                )
            }
            // SB-46 notices — tracking only. Raising a batch, allotting the Speed Post article
            // numbers, printing the labels and writing the Final Report all need the physical
            // label sheet or a desk, so they stay in the web module at /sb-46.
            composable<Sb46Route> {
                Sb46ListScreen(
                    onBack = { navController.popBackStack() },
                    onOpenOffice = { id, name -> navController.navigate(Sb46DetailRoute(id, name)) }
                )
            }
            composable<Sb46DetailRoute> { entry ->
                val r = entry.toRoute<Sb46DetailRoute>()
                Sb46DetailScreen(
                    officeId = r.officeId,
                    officeName = r.officeName,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<DirectoryRoute> {
                DirectoryScreen(
                    onOpenOffice = { o ->
                        navController.navigate(
                            OfficeDetailRoute(o.officeId, o.officeName ?: o.officeId)
                        )
                    },
                    onOpenEmployee = { type, id ->
                        navController.navigate(EmployeeDetailRoute(type, id))
                    },
                    onOpenOutsider = { id -> navController.navigate(OutsiderDetailRoute(id)) }
                )
            }
            composable<OfficeDetailRoute> { entry ->
                val r = entry.toRoute<OfficeDetailRoute>()
                OfficeDetailScreen(
                    officeId = r.officeId,
                    officeName = r.officeName,
                    onOpenEmployee = { type, id ->
                        navController.navigate(EmployeeDetailRoute(type, id))
                    }
                )
            }
            composable<EmployeeDetailRoute> { entry ->
                val r = entry.toRoute<EmployeeDetailRoute>()
                EmployeeDetailScreen(
                    type = r.type,
                    employeeId = r.employeeId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<OutsiderDetailRoute> { entry ->
                val r = entry.toRoute<OutsiderDetailRoute>()
                OutsiderDetailScreen(
                    resourceId = r.resourceId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<OfficeManagementRoute> {
                OfficeManagementScreen(
                    onOpenOffice = { id -> navController.navigate(OfficeMasterDetailRoute(id)) }
                )
            }
            composable<OfficeMasterDetailRoute> { entry ->
                val r = entry.toRoute<OfficeMasterDetailRoute>()
                OfficeMasterDetailScreen(
                    officeId = r.officeId,
                    onBack = { navController.popBackStack() },
                    onOpenEmployee = { type, id ->
                        navController.navigate(EmployeeDetailRoute(type, id))
                    },
                    onOpenOffice = { id -> navController.navigate(OfficeMasterDetailRoute(id)) }
                )
            }
            composable<MoRoute> {
                MoLandingScreen(
                    onOpenOverseer = { mo -> navController.navigate(MoOverseerRoute(mo)) },
                    onOpenOffice = { id -> navController.navigate(MoOfficeDetailRoute(id)) }
                )
            }
            composable<MoOverseerRoute> { entry ->
                val r = entry.toRoute<MoOverseerRoute>()
                MoOverseerScreen(
                    mo = r.mo,
                    onBack = { navController.popBackStack() },
                    onOpenOffice = { id -> navController.navigate(MoOfficeDetailRoute(id)) }
                )
            }
            composable<MoOfficeDetailRoute> { entry ->
                val r = entry.toRoute<MoOfficeDetailRoute>()
                MoOfficeDetailScreen(
                    moOfficeId = r.moOfficeId,
                    onBack = { navController.popBackStack() },
                    onOpenFullOffice = { officeId ->
                        navController.navigate(OfficeMasterDetailRoute(officeId))
                    }
                )
            }
            composable<ArrangementsRoute> {
                ArrangementsScreen(onOpenImport = { navController.navigate(ImportRoute) })
            }
            composable<MessageRoute> { ChatScreen() }
            composable<ImportRoute> { ImportScreen() }
            composable<ProfileRoute> {
                ProfileScreen(
                    onOpenFavorite = { itemType, itemId ->
                        when (itemType) {
                            UserDataRepository.KIND_EMPLOYEE -> {
                                val parts = itemId.split(":", limit = 2)
                                if (parts.size == 2) {
                                    navController.navigate(EmployeeDetailRoute(parts[0], parts[1]))
                                }
                            }
                            UserDataRepository.KIND_OUTSIDER ->
                                navController.navigate(OutsiderDetailRoute(itemId))
                            UserDataRepository.KIND_OFFICE ->
                                navController.navigate(OfficeMasterDetailRoute(itemId))
                        }
                    },
                    onOpenUserAdmin = { navController.navigate(UserAdminRoute) },
                    onOpenEvents = { navController.navigate(EventsAdminRoute) },
                    onLogout = onLogout
                )
            }
            composable<UserAdminRoute> {
                UserAdminScreen(onBack = { navController.popBackStack() })
            }
            composable<EventsAdminRoute> {
                EventsAdminScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
