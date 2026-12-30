package com.karursdo.ui.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.karursdo.data.db.MoProgrammeEntity
import com.karursdo.data.db.UserAccountDao
import com.karursdo.data.repo.DirectoryRepository
import com.karursdo.data.repo.MoBeatSeed
import com.karursdo.data.repo.UserDataRepository
import com.karursdo.data.repo.UserDataRepository.Companion.PREF_MO_I_USER
import com.karursdo.data.repo.UserDataRepository.Companion.PREF_MO_II_USER
import com.karursdo.ui.components.SectionCard
import com.karursdo.ui.components.StatCard
import com.karursdo.ui.mo.moBeatShort
import com.karursdo.ui.mo.moOverdueCount
import androidx.lifecycle.viewModelScope
import com.karursdo.ui.theme.Brand
import com.karursdo.ui.theme.LocalHeaderBrush
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

private val HOME_DATE_FMT = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)

@HiltViewModel
class HomeViewModel @Inject constructor(
    repo: DirectoryRepository,
    userRepo: UserDataRepository,
    userAccountDao: UserAccountDao,
    eventsRepo: com.karursdo.data.repo.EventsRepository,
    val themeController: com.karursdo.ui.theme.ThemeController
) : ViewModel() {
    // Karur Sub Division events & announcements shown on the dashboard banner.
    val events = eventsRepo.events()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<com.karursdo.data.db.EventEntity>())

    // Mail Overseer OVERDUE-office counts, recomputed whenever visits change.
    val moIOverdue = repo.moBeatDao.byBeat(MoBeatSeed.MO_I).map { moOverdueCount(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val moIIOverdue = repo.moBeatDao.byBeat(MoBeatSeed.MO_II).map { moOverdueCount(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Today's Mail Overseer programme (both beats).
    val todayProgrammes = repo.programmesForDate(LocalDate.now().toString())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<MoProgrammeEntity>())

    // Today's birthdays (DS/GDS/OUT) and retirements (DS/GDS) — computed from staff DOB.
    val todayBirthdays = combine(repo.employeeDao.allFlow(), repo.outsiderDao.all()) { emps, outs ->
        com.karursdo.ui.people.buildBirthdays(emps, outs).filter { it.days == 0 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayRetirements = repo.employeeDao.allFlow().map { emps ->
        com.karursdo.ui.people.buildRetirements(emps).filter { it.days == 0 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // beat -> admin-tagged Mail Overseer display name, for the programme banner.
    val moNames: StateFlow<Map<String, String>> = combine(
        userRepo.globalPrefFlow(PREF_MO_I_USER),
        userRepo.globalPrefFlow(PREF_MO_II_USER),
        userAccountDao.all()
    ) { pI, pII, users ->
        val nameOf = users.associateBy({ it.username }, { it.displayName })
        buildMap {
            pI?.value?.ifBlank { null }?.let { u -> nameOf[u]?.let { put(MoBeatSeed.MO_I, it) } }
            pII?.value?.ifBlank { null }?.let { u -> nameOf[u]?.let { put(MoBeatSeed.MO_II, it) } }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
}

@Composable
fun HomeScreen(
    onOpenImport: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenArrangements: () -> Unit,
    onOpenMoBeat: (String) -> Unit,
    onOpenCpv: () -> Unit = {},
    onOpenSb46: () -> Unit = {},
    onOpenBirthdays: () -> Unit = {},
    onOpenRetirements: () -> Unit = {},
    onOpenPerformance: () -> Unit = {},
    onOpenPhoneDirectory: () -> Unit = {},
    onOpenInspection: (Int) -> Unit = {},
    vm: HomeViewModel = hiltViewModel()
) {
    val events by vm.events.collectAsState()
    val moIOverdue by vm.moIOverdue.collectAsState()
    val moIIOverdue by vm.moIIOverdue.collectAsState()
    val todayProgrammes by vm.todayProgrammes.collectAsState()
    val moNames by vm.moNames.collectAsState()
    val todayBirthdays by vm.todayBirthdays.collectAsState()
    val todayRetirements by vm.todayRetirements.collectAsState()
    val todayLabel = remember { LocalDate.now().format(HOME_DATE_FMT) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(LocalHeaderBrush.current)
                    .padding(18.dp)
            ) {
                Text(
                    "Karur Sub Division",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Text(
                    "Staff directory · Office management · Mail Overseer beats",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Department of Posts · Karur Sub Division",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
        // ---- ASP Inspection Programme reminders ----
        item { com.karursdo.ui.inspection.InspectionHomeCard(onOpen = onOpenInspection) }

        // ---- Events & announcements banner (replaces the old stat counts) ----
        item { EventsBanner(events = events) }

        // ---- Today's birthdays & retirements (shown ABOVE the MO programme) ----
        item {
            TodayPeopleCard(
                birthdays = todayBirthdays,
                retirements = todayRetirements,
                onOpenBirthdays = onOpenBirthdays,
                onOpenRetirements = onOpenRetirements
            )
        }

        // ---- Today's Mail Overseer programme (shown ABOVE the due-office counts) ----
        item {
            SectionCard("Today's MO Programme · $todayLabel") {
                if (todayProgrammes.isEmpty()) {
                    Text(
                        "No Mail Overseer programme set for today.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    todayProgrammes.forEach { p ->
                        // Show the admin-tagged MO's name; fall back to "MO I/II" if untagged.
                        ProgrammeLine(label = moNames[p.beat] ?: moBeatShort(p.beat), p = p)
                    }
                }
            }
        }

        // ---- Mail Overseer due offices ----
        item {
            Text(
                "Mail Overseer — Overdue Offices",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard(
                    "MO - I", moIOverdue, Modifier.weight(1f),
                    onClick = { onOpenMoBeat(MoBeatSeed.MO_I) }
                )
                StatCard(
                    "MO - II", moIIOverdue, Modifier.weight(1f),
                    onClick = { onOpenMoBeat(MoBeatSeed.MO_II) }
                )
            }
        }

        item {
            SectionCard("Quick access") {
                val tiles = listOf(
                    QuickAction("🏅", "Delivery Performance", Brand.Emerald, onOpenPerformance),
                    QuickAction("🧭", "Inspection Programme", Brand.Indigo) { onOpenInspection(0) },
                    QuickAction("📇", "Staff Directory", Brand.Indigo, onOpenDirectory),
                    QuickAction("📞", "Phone Directory", Brand.Teal, onOpenPhoneDirectory),
                    QuickAction("🔁", "Arrangements", Brand.Teal, onOpenArrangements),
                    QuickAction("✅", "Cent % Verification", Brand.Pink, onOpenCpv),
                    QuickAction("📮", "SB-46 Notices", Brand.Orange, onOpenSb46),
                    QuickAction("🎂", "Birthdays", Brand.Violet, onOpenBirthdays),
                    QuickAction("🗓️", "Retirements", Brand.Rose, onOpenRetirements),
                    QuickAction("⬆️", "Update data", Brand.PrimaryDarker, onOpenImport)
                )
                tiles.chunked(2).forEach { rowTiles ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTiles.forEach { QuickTile(it, Modifier.weight(1f)) }
                        if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            val mode by vm.themeController.mode.collectAsState()
            val palette by vm.themeController.palette.collectAsState()
            SectionCard("Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        com.karursdo.ui.theme.ThemeMode.SYSTEM to "🌗 System",
                        com.karursdo.ui.theme.ThemeMode.LIGHT to "☀️ Light",
                        com.karursdo.ui.theme.ThemeMode.DARK to "🌙 Dark"
                    ).forEach { (m, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = mode == m,
                            onClick = { vm.themeController.setMode(m) },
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
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    com.karursdo.ui.theme.AppPalette.values().forEach { p ->
                        val selected = palette == p
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { vm.themeController.setPalette(p) }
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
        item { Spacer(Modifier.height(24.dp)) }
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

private fun buildBannerItems(events: List<com.karursdo.data.db.EventEntity>): List<BannerItem> {
    val today = LocalDate.now()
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
 * Dashboard events & announcements banner (replaces the old stat counts). A rich navy card
 * listing important messages and upcoming Karur Sub Division events with a live day-countdown.
 */
@Composable
private fun EventsBanner(events: List<com.karursdo.data.db.EventEntity>) {
    val items = remember(events) { buildBannerItems(events) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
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

/** One Quick-access action: emoji icon, label, accent and tap handler. */
private data class QuickAction(
    val icon: String,
    val label: String,
    val accent: Color,
    val onClick: () -> Unit
)

/** A tappable Quick-access tile: coloured icon chip over a label. */
@Composable
private fun QuickTile(action: QuickAction, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = action.onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                    .background(action.accent.copy(alpha = 0.14f))
            ) { Text(action.icon, fontSize = 22.sp) }
            Spacer(Modifier.height(8.dp))
            Text(
                action.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Dashboard card summarising today's birthdays and retirements. */
@Composable
private fun TodayPeopleCard(
    birthdays: List<com.karursdo.ui.people.BirthdayPerson>,
    retirements: List<com.karursdo.ui.people.RetirementPerson>,
    onOpenBirthdays: () -> Unit,
    onOpenRetirements: () -> Unit
) {
    SectionCard("Today · Birthdays & Retirements") {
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
                        "${birthdays.size} birthday${if (birthdays.size == 1) "" else "s"} today · tap to view all",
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
                        "${retirements.size} retiring today · tap to view all",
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
