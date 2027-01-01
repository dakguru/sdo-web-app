package com.karursdo.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MarkunreadMailbox
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karursdo.data.db.EventEntity
import com.karursdo.data.db.MoProgrammeEntity
import com.karursdo.data.mo.MoVisits
import com.karursdo.data.mo.MoVisitsRepository
import com.karursdo.data.repo.DirectoryRepository
import com.karursdo.data.repo.SessionManager
import com.karursdo.ui.components.Dash
import com.karursdo.ui.components.DashHeader
import com.karursdo.ui.components.SectionCard
import com.karursdo.ui.components.isTight
import com.karursdo.ui.components.pressable
import com.karursdo.ui.components.rememberToday
import com.karursdo.ui.inspection.InspectionHomeCard
import com.karursdo.ui.mo.BeatNotice
import com.karursdo.ui.mo.OverseerPanel
import com.karursdo.ui.people.BirthdayPerson
import com.karursdo.ui.people.RetirementPerson
import com.karursdo.ui.people.buildBirthdays
import com.karursdo.ui.people.buildRetirements
import com.karursdo.ui.theme.AppPalette
import com.karursdo.ui.theme.Brand
import com.karursdo.ui.theme.LocalHeaderBrush
import com.karursdo.ui.theme.ThemeController
import com.karursdo.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

private val HOME_DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

@HiltViewModel
class HomeViewModel @Inject constructor(
    repo: DirectoryRepository,
    eventsRepo: com.karursdo.data.repo.EventsRepository,
    moVisits: MoVisitsRepository,
    session: SessionManager,
    val themeController: ThemeController
) : ViewModel() {
    val user = session.current
    val mo: StateFlow<MoVisits.State?> = moVisits.state

    // Karur Sub Division events & announcements shown on the dashboard banner.
    val events = eventsRepo.events()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<EventEntity>())

    // Today's birthdays (DS/GDS/OUT) and retirements (DS/GDS), worked out from the staff DOB off the main thread.
    val todayBirthdays = combine(repo.employeeDao.allFlow(), repo.outsiderDao.all()) { emps, outs ->
        buildBirthdays(emps, outs).filter { it.days == 0 }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayRetirements = repo.employeeDao.allFlow().map { emps ->
        buildRetirements(emps).filter { it.days == 0 }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable
fun HomeScreen(
    onOpenImport: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenArrangements: () -> Unit,
    onOpenMailOverseers: () -> Unit,
    onOpenOverseer: (String) -> Unit,
    onOpenMoOffice: (Long) -> Unit,
    onOpenCpv: () -> Unit = {},
    onOpenSb46: () -> Unit = {},
    onOpenBirthdays: () -> Unit = {},
    onOpenRetirements: () -> Unit = {},
    onOpenPerformance: () -> Unit = {},
    onOpenPhoneDirectory: () -> Unit = {},
    onOpenInspection: (Int) -> Unit = {},
    vm: HomeViewModel = hiltViewModel()
) {
    val user by vm.user.collectAsState()
    val mo by vm.mo.collectAsState()
    val events by vm.events.collectAsState()
    val birthdays by vm.todayBirthdays.collectAsState()
    val retirements by vm.todayRetirements.collectAsState()
    val mode by vm.themeController.mode.collectAsState()
    val palette by vm.themeController.palette.collectAsState()
    val actions = remember {
        listOf(
            QuickAction(Icons.Rounded.Explore, "Inspection Programme", Dash.DueBrush) { onOpenInspection(0) },
            QuickAction(Icons.Rounded.Route, "Mail Overseers", Dash.MoIBrush, onOpenMailOverseers),
            QuickAction(Icons.Rounded.EmojiEvents, "Delivery Performance", Dash.DoneBrush, onOpenPerformance),
            QuickAction(Icons.Rounded.Badge, "Staff Directory", Dash.MoIIBrush, onOpenDirectory),
            QuickAction(Icons.Rounded.Call, "Phone Directory", Dash.FarBrush, onOpenPhoneDirectory),
            QuickAction(Icons.Rounded.SwapHoriz, "Arrange\u00ADments", Dash.WarnBrush, onOpenArrangements),
            QuickAction(Icons.Rounded.Verified, "Cent % Verification", Dash.MoIBrush, onOpenCpv),
            QuickAction(Icons.Rounded.MarkunreadMailbox, "SB-46 Notices", Dash.BadBrush, onOpenSb46),
            QuickAction(Icons.Rounded.Cake, "Birthdays", Dash.MoIIBrush, onOpenBirthdays),
            QuickAction(Icons.Rounded.EventAvailable, "Retirements", Dash.WarnBrush, onOpenRetirements),
            QuickAction(Icons.Rounded.CloudUpload, "Update data", Dash.DueBrush, onOpenImport)
        )
    }
    HomeContent(
        name = user?.let { it.displayName.ifBlank { it.username } }.orEmpty(),
        now = LocalTime.now(), today = rememberToday(), actions = actions,
        inspection = { InspectionHomeCard(onOpen = onOpenInspection) },
        mo = mo, events = events, birthdays = birthdays, retirements = retirements,
        onOpenMailOverseers = onOpenMailOverseers, onOpenOverseer = onOpenOverseer, onOpenMoOffice = onOpenMoOffice,
        onOpenBirthdays = onOpenBirthdays, onOpenRetirements = onOpenRetirements,
        mode = mode, palette = palette,
        onMode = { vm.themeController.setMode(it) }, onPalette = { vm.themeController.setPalette(it) }
    )
}

private fun greeting(t: LocalTime) = when {
    t.hour < 12 -> "Good morning"
    t.hour < 16 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
fun HomeContent(
    name: String, now: LocalTime, today: LocalDate, actions: List<QuickAction>,
    inspection: @Composable () -> Unit,
    mo: MoVisits.State?, events: List<EventEntity>,
    birthdays: List<BirthdayPerson>, retirements: List<RetirementPerson>,
    onOpenMailOverseers: () -> Unit, onOpenOverseer: (String) -> Unit, onOpenMoOffice: (Long) -> Unit,
    onOpenBirthdays: () -> Unit, onOpenRetirements: () -> Unit,
    mode: ThemeMode, palette: AppPalette, onMode: (ThemeMode) -> Unit, onPalette: (AppPalette) -> Unit
) {
    val tours = remember(mo, today) { mo?.programmes?.filter { it.date == today.toString() }.orEmpty() }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "hero") {
            DashHeader(title = name.ifBlank { "Karur Sub Division" }, over = greeting(now)) {
                Spacer(Modifier.height(4.dp))
                Text(today.format(HOME_DATE_FMT), style = MaterialTheme.typography.bodyMedium, color = Color.White)
                Text(
                    "Department of Posts, Karur Sub Division",
                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
        item(key = "quick") {
            val across = if (isTight()) 3 else 4
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                actions.chunked(across).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { QuickTile(it, Modifier.weight(1f)) }
                        repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        // ---- ASP Inspection Programme countdowns ----
        item(key = "inspection") { inspection() }

        // ---- Mail Overseer visits ----
        if (mo != null) {
            item(key = "moHead") {
                val all = remember(mo, today) { mo.rows(MoVisits.MOS, today) }
                Column(Modifier.padding(top = 4.dp)) {
                    Text("Mail Overseer Visits", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text(MoVisits.headline(all), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // The beats are fixed on the Mail Overseers screen, so the notice leads there.
            item(key = "moNotice") { Box(Modifier.clickable(onClick = onOpenMailOverseers)) { BeatNotice(mo, today, false) {} } }
            items(MoVisits.MOS, key = { it }, contentType = { "overseer" }) { m ->
                OverseerPanel(mo, m, today, 2, { onOpenOverseer(m) }, onOpenMoOffice)
            }
        }
        if (tours.isNotEmpty() && mo != null) item(key = "tours") {
            SectionCard("Mail Overseers' tour today") {
                tours.forEach { ProgrammeLine(label = mo.name(mo.owner(it)), p = it) }
            }
        }

        item(key = "events") { EventsBanner(events, today) }
        item(key = "people") { TodayPeopleCard(birthdays, retirements, onOpenBirthdays, onOpenRetirements) }
        item(key = "look") { AppearanceCard(mode, palette, onMode, onPalette) }
    }
}

private val EVENT_IN_FMT = DateTimeFormatter.ISO_LOCAL_DATE
private val EVENT_OUT_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

/** Parsed, display-ready event with computed days-remaining (null for a standing announcement). */
private data class BannerItem(
    val id: String,
    val title: String,
    val dateText: String?,
    val daysLeft: Long?,
    val important: Boolean
)

private fun buildBannerItems(events: List<EventEntity>, today: LocalDate): List<BannerItem> {
    return events.mapNotNull { e ->
        val date = e.date.trim().takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it, EVENT_IN_FMT) }.getOrNull() }
        val days = date?.let { java.time.temporal.ChronoUnit.DAYS.between(today, it) }
        // Drop dated events that are more than a day in the past; keep announcements (no date).
        if (days != null && days < 0) null
        else BannerItem(
            id = e.id,
            title = e.title,
            dateText = date?.format(EVENT_OUT_FMT),
            daysLeft = days,
            important = e.important
        )
    }.sortedWith(
        compareByDescending<BannerItem> { it.important }
            .thenBy { it.daysLeft == null }               // dated events before standing announcements
            .thenBy { it.daysLeft ?: Long.MAX_VALUE }
    )
}

private fun daysLeftLabel(days: Long): String = when {
    days == 0L -> "Today"
    days == 1L -> "Tomorrow"
    else -> "$days days left"
}

/**
 * Dashboard events & announcements banner (replaces the old stat counts). A coloured card
 * listing important messages and upcoming Karur Sub Division events with a live day-countdown.
 */
@Composable
private fun EventsBanner(events: List<EventEntity>, today: LocalDate) {
    val items = remember(events, today) { buildBannerItems(events, today) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(LocalHeaderBrush.current)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📢", fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Events & Announcements",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "Karur Sub Division",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) {
            Text(
                "No events or announcements yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                "Admin / ASP / PA users can add them from Profile → Manage events.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        } else {
            items.forEachIndexed { i, item ->
                if (i > 0) Spacer(Modifier.height(8.dp))
                EventRow(item)
            }
        }
    }
}

@Composable
private fun EventRow(item: BannerItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (item.important) 0.22f else 0.12f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(if (item.important) "⭐" else if (item.dateText == null) "📌" else "🗓️", fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            item.dateText?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            }
        }
        item.daysLeft?.let { d ->
            Spacer(Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (d == 0L) Brand.Amber else Color.White.copy(alpha = 0.24f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    daysLeftLabel(d),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (d == 0L) Brand.Ink else Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/** One Quick-access action: icon, label, colour and tap handler. */
class QuickAction(val icon: ImageVector, val label: String, val brush: Brush, val onClick: () -> Unit)

@Composable
private fun QuickTile(action: QuickAction, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.pressable(RoundedCornerShape(18.dp), action.onClick).padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(19.dp)).background(action.brush)
        ) { Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(
            action.label, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp, lineHeight = 15.sp, fontSize = if (isTight()) 10.sp else 12.sp),
            color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, minLines = 2, maxLines = 2
        )
    }
}

@Composable
private fun AppearanceCard(mode: ThemeMode, palette: AppPalette, onMode: (ThemeMode) -> Unit, onPalette: (AppPalette) -> Unit) {
    SectionCard("Appearance") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.SYSTEM to "System",
                ThemeMode.LIGHT to "Light",
                ThemeMode.DARK to "Dark"
            ).forEach { (m, label) ->
                androidx.compose.material3.FilterChip(
                    selected = mode == m,
                    onClick = { onMode(m) },
                    label = { Text(label) },
                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Theme",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            AppPalette.entries.forEach { p ->
                val selected = palette == p
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPalette(p) }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(p.swatch)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                    ) {
                        if (selected) Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        p.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Dashboard card summarising today's birthdays and retirements. */
@Composable
private fun TodayPeopleCard(
    birthdays: List<BirthdayPerson>,
    retirements: List<RetirementPerson>,
    onOpenBirthdays: () -> Unit,
    onOpenRetirements: () -> Unit
) {
    SectionCard("Birthdays & retirements today") {
        // Birthdays
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenBirthdays).padding(vertical = 6.dp)
        ) {
            Text("🎂", fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (birthdays.isEmpty()) {
                    Text("No birthdays today", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        birthdays.joinToString(", ") { it.name },
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${birthdays.size} birthday${if (birthdays.size == 1) "" else "s"} today",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text("›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(6.dp))
        // Retirements
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenRetirements).padding(vertical = 6.dp)
        ) {
            Text("🗓️", fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (retirements.isEmpty()) {
                    Text("No retirements today", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        retirements.joinToString(", ") { it.name },
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${retirements.size} retiring today",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text("›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** One line of today's programme: the MO's name (or beat) + the details + author. */
@Composable
private fun ProgrammeLine(label: String, p: MoProgrammeEntity) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 10.dp).widthIn(max = 120.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(p.details, style = MaterialTheme.typography.bodyMedium)
            p.author?.let {
                Text(
                    "updated by $it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
