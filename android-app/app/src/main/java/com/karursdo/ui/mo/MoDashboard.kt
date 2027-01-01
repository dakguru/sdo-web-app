package com.karursdo.ui.mo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karursdo.data.db.MoProgrammeEntity
import com.karursdo.data.mo.MoVisits
import com.karursdo.data.mo.MoVisits.Period
import com.karursdo.data.mo.MoVisits.State
import com.karursdo.data.mo.MoVisits.Tone
import com.karursdo.data.mo.MoVisitsRepository
import com.karursdo.data.repo.DirectoryRepository
import com.karursdo.data.repo.EventsRepository
import com.karursdo.data.repo.MoBeatSeed.MO_I
import com.karursdo.data.repo.MoBeatSeed.MO_II
import com.karursdo.data.repo.SessionManager
import com.karursdo.data.repo.SessionUser
import com.karursdo.data.repo.UserDataRepository
import com.karursdo.data.sync.SyncEngine
import com.karursdo.ui.components.CountdownRow
import com.karursdo.ui.components.Dash
import com.karursdo.ui.components.DashCard
import com.karursdo.ui.components.DashHeader
import com.karursdo.ui.components.EmptyState
import com.karursdo.ui.components.InitialsAvatar
import com.karursdo.ui.components.KsdSearchField
import com.karursdo.ui.components.MonthStrip
import com.karursdo.ui.components.Ring
import com.karursdo.ui.components.SegmentedToggle
import com.karursdo.ui.components.StripLegend
import com.karursdo.ui.components.StripMark
import com.karursdo.ui.components.StripMonth
import com.karursdo.ui.components.inkOf
import com.karursdo.ui.components.isTight
import com.karursdo.ui.components.rememberToday
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

private val ISO_DISPLAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
private val MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val MONTH_FULL = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
internal fun fmt(d: LocalDate): String = d.format(ISO_DISPLAY)

/** Each overseer keeps one colour everywhere, whichever beat they hold. */
fun brushOf(mo: String): Brush = if (mo == MO_II) Dash.MoIIBrush else Dash.MoIBrush

internal fun colorOf(t: Tone) = when (t) {
    Tone.BAD -> Dash.Bad
    Tone.WARN -> Dash.Warn
    Tone.DUE -> Dash.Due
    Tone.OK, Tone.NONE -> Dash.Far
}

private fun brushOf(t: Tone) = when (t) {
    Tone.BAD -> Dash.BadBrush
    Tone.WARN -> Dash.WarnBrush
    Tone.DUE -> Dash.DueBrush
    Tone.OK, Tone.NONE -> Dash.FarBrush
}

/** Above, number and below of the countdown block. */
internal fun countdown(r: MoVisits.Row): Triple<String, String, String> {
    val n = r.left ?: return Triple("No visit", "–", "yet")
    val unit = if (n == 1L || n == -1L) "day" else "days"
    return when {
        n < 0 -> Triple("Overdue", "${-n}", unit)
        n == 0L -> Triple("Due", "Today", "")
        else -> Triple("Due in", "$n", unit)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MoViewModel @Inject constructor(
    val repo: DirectoryRepository,
    private val visits: MoVisitsRepository,
    private val userRepo: UserDataRepository,
    private val session: SessionManager,
    private val syncEngine: SyncEngine
) : ViewModel() {
    val state: StateFlow<State?> = visits.state
    val user: StateFlow<SessionUser?> = session.current

    /** Admin / ASP / PA fix the beats, as on the web portal; everyone else views. */
    val canFix: StateFlow<Boolean> = session.current.flatMapLatest { u ->
        if (u == null) flowOf(false)
        else userRepo.designationFlow(u.username).map { EventsRepository.canManage(u, it?.value) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun office(id: Long) = repo.moBeatDao.flowById(id)

    /** Saved on the phone first; the push is retried by the next sync when offline. */
    private fun edit(block: suspend () -> Unit) = viewModelScope.launch {
        block()
        runCatching { syncEngine.syncNow() }
    }

    fun refresh() = viewModelScope.launch { runCatching { syncEngine.syncNow() } }
    fun addVisit(id: Long, date: LocalDate) = edit { repo.addMoVisit(id, date.toString()) }
    fun removeVisit(id: Long, date: LocalDate) = edit { repo.removeMoVisit(id, date.toString()) }
    fun fixBeats(p: Period, beatI: String, beatII: String) = edit { state.value?.let { visits.saveFix(it, p, beatI, beatII) } }
    fun deleteProgramme(id: String) = edit { repo.deleteProgramme(id) }

    /** Stores each date under a beat that makes the entry count as [mo]'s. The dialog has refused the rest. */
    fun saveProgramme(mo: String, existing: MoProgrammeEntity?, dates: List<LocalDate>, officeBeat: String?, details: String) = edit {
        val st = state.value ?: return@edit
        val author = if (existing != null) existing.author else session.authorName()
        dates.forEach { d ->
            val beat = st.beatFor(mo, d, officeBeat, author) ?: return@forEach
            if (existing != null) repo.editProgramme(existing.id, beat, d.toString(), details)
            else repo.addProgramme(beat, listOf(d.toString()), details)
        }
    }

    fun author(): String? = session.authorName()
}

// ------------------------------- Pieces shared with Home -------------------------------

/** The overseer's coloured band: who, which post, which beat. */
@Composable
private fun OverseerBand(st: State, mo: String, p: Period, onClick: () -> Unit) {
    val beats = st.beatsOf(mo, p)
    val name = st.nameIn(mo, p)
    val tight = isTight()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().background(brushOf(mo)).clickable(onClick = onClick).padding(16.dp)
    ) {
        InitialsAvatar(name, size = 50, onHero = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(MoVisits.post(mo), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.88f))
            Text(name, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (tight) Text(
                "${MoVisits.beatNames(beats)}, ${beatLine(st, mo, beats)}",
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White
            )
        }
        if (!tight) Column(modifier = Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
            Text(MoVisits.beatNames(beats), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(beatLine(st, mo, beats), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
        }
    }
}

private fun beatLine(st: State, mo: String, beats: List<String>): String = when {
    beats.isEmpty() -> "this half-year"
    beats.size == 1 && beats[0] != mo -> "interchanged"
    else -> "${st.offices.count { it.beat in beats }} offices"
}

@Composable
private fun Figures(f: MoVisits.Figures) {
    val all = listOf<@Composable (Modifier) -> Unit>(
        { Figure("${f.overdue}", "Overdue", Dash.Bad, f.overdue == 0, it) },
        { Figure("${f.week}", "Due in 7 days", Dash.Warn, f.week == 0, it) },
        { Figure("${f.month}", "Due in 30 days", Dash.Due, f.month == 0, it) },
        { Figure("${f.visits}/${f.target}", "Visits made", Dash.Done, false, it) }
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        all.chunked(if (isTight()) 2 else 4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { it(Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun Figure(value: String, label: String, color: Color, quiet: Boolean, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clip(RoundedCornerShape(16.dp))
            .background(if (quiet) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else color.copy(alpha = 0.13f))
            .padding(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Text(
            value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1,
            color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else inkOf(color)
        )
        Text(
            label, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified),
            color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 2, maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun VisitRow(r: MoVisits.Row, modifier: Modifier = Modifier, onOpen: (Long) -> Unit) {
    val c = countdown(r)
    CountdownRow(
        c.first, c.second, c.third, brushOf(r.tone), "${r.office.officeName} BO",
        r.due?.let { "Visit ${if (r.left!! < 0) "was due" else "due"} ${MoVisits.dmy(it)}" } ?: "No visit recorded",
        r.last?.let { "Last visit ${MoVisits.dmy(it)}" }, modifier
    ) { onOpen(r.office.id) }
}

/** One overseer's dashboard card, for Home and the Mail Overseers screen. */
@Composable
fun OverseerPanel(st: State, mo: String, today: LocalDate, next: Int, onOpen: () -> Unit, onOpenOffice: (Long) -> Unit) {
    val p = MoVisits.periodOf(today)
    val rows = remember(st, mo, today) { st.rows(st.beatsOf(mo, p), today) }
    val tour = remember(st, mo, today) { st.programmesOf(mo).firstOrNull { it.date >= today.toString() } }
    Surface(
        shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            OverseerBand(st, mo, p, onOpen)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                if (rows.isEmpty()) {
                    Text("No beat to look after in ${p.label}.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Figures(MoVisits.figures(rows, p))
                    rows.take(next).forEach { VisitRow(it, onOpen = onOpenOffice) }
                }
                Text(
                    tour?.let { t ->
                        val d = LocalDate.parse(t.date)
                        val at = when (ChronoUnit.DAYS.between(today, d)) { 0L -> "Today"; 1L -> "Tomorrow"; else -> MoVisits.dmy(d) }
                        "Tour programme, $at: ${t.details}"
                    } ?: "No tour programme entered ahead.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3, overflow = TextOverflow.Ellipsis
                )
                FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Open dashboard") }
            }
        }
    }
}

/** The line about the beat fixation, when there is something to say. */
@Composable
fun BeatNotice(st: State, today: LocalDate, canFix: Boolean, onFix: (Period) -> Unit) {
    val n = remember(st, today) { st.notice(today) } ?: return
    val warn = n.fix != null
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background((if (warn) Color(0xFFF59E0B) else Dash.Done).copy(alpha = 0.18f)).padding(14.dp)
    ) {
        Text(n.strong, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Text(n.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
        if (warn && canFix) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = { onFix(n.fix!!) }) { Text("Fix the beats") }
        }
    }
}

// ------------------------------- Beat fixation -------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FixBeatsSheet(st: State, period: Period, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        FixBeatsForm(st, period, onDismiss, onSave)
    }
}

@Composable
fun FixBeatsForm(st: State, period: Period, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    val i = st.holder(MO_I, period).mo
    val ii = st.holder(MO_II, period).mo
    var pick by remember(period) { mutableStateOf(i to ii) }
    val nI = st.name(MO_I)
    val nII = st.name(MO_II)
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
        Text("Fix the beats", style = MaterialTheme.typography.headlineSmall)
        Text(period.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        listOf(
            Triple(MO_I to MO_II, "Own beats", "$nI on Beat I, $nII on Beat II"),
            Triple(MO_II to MO_I, "Interchanged", "$nII on Beat I, $nI on Beat II"),
            Triple(MO_I to MO_I, "Both beats to $nI", "$nII has no beat"),
            Triple(MO_II to MO_II, "Both beats to $nII", "$nI has no beat")
        ).forEach { (v, title, text) ->
            val on = pick == v
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp))
                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .selectable(on, role = Role.RadioButton) { pick = v }.padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                RadioButton(selected = on, onClick = null)
                Spacer(Modifier.width(12.dp))
                val ink = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = ink)
                    Text(text, style = MaterialTheme.typography.bodySmall, color = ink)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(onClick = { onSave(pick.first, pick.second) }, modifier = Modifier.weight(1f)) { Text("Save") }
        }
    }
}

// ------------------------------- Mail Overseers (MO tab) -------------------------------

@Composable
fun MoLandingScreen(onOpenOverseer: (String) -> Unit, onOpenOffice: (Long) -> Unit, vm: MoViewModel = hiltViewModel()) {
    val state by vm.state.collectAsState()
    val canFix by vm.canFix.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }   // pull other users' latest updates
    var fixing by remember { mutableStateOf<Period?>(null) }
    val st = state ?: return Loading()
    fixing?.let { p -> FixBeatsSheet(st, p, { fixing = null }) { i, ii -> vm.fixBeats(p, i, ii); fixing = null } }
    MoLandingContent(st, rememberToday(), canFix, onOpenOverseer, onOpenOffice) { fixing = it }
}

@Composable
private fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

@Composable
fun MoLandingContent(
    st: State, today: LocalDate, canFix: Boolean,
    onOpenOverseer: (String) -> Unit, onOpenOffice: (Long) -> Unit, onFix: (Period) -> Unit
) {
    val p = MoVisits.periodOf(today)
    val all = remember(st, today) { st.rows(MoVisits.MOS, today) }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "head") {
            val f = MoVisits.figures(all, p)
            DashHeader(title = "Mail Overseer Visits", over = p.label, end = { Ring(f.visits, f.target, "visits made") }) {
                Text(MoVisits.headline(all), style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
        item(key = "notice") { BeatNotice(st, today, canFix, onFix) }
        items(MoVisits.MOS, key = { it }) { mo -> OverseerPanel(st, mo, today, 3, { onOpenOverseer(mo) }, onOpenOffice) }
        item(key = "beats") {
            DashCard {
                Text("Six-month beats", style = MaterialTheme.typography.titleLarge)
                listOf(p, p.shift(1)).forEach { q -> PeriodRow(st, q, if (canFix) ({ onFix(q) }) else null) }
            }
        }
    }
}

@Composable
private fun PeriodRow(st: State, q: Period, onFix: (() -> Unit)?) {
    val fixed = st.fixes[q.id]
    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(q.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                if (fixed != null) "Fixed" + (if (fixed.by.isNotBlank()) " by ${fixed.by}" else "") else "Not fixed. Shown as last looked after.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onFix != null) TextButton(onClick = onFix) { Text(if (fixed != null) "Change" else "Fix") }
    }
    MoVisits.MOS.forEach { b ->
        val mo = st.holder(b, q).mo
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text(MoVisits.beatName(b), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(64.dp))
            Box(Modifier.size(12.dp).clip(CircleShape).background(brushOf(mo)))
            Spacer(Modifier.width(8.dp))
            Text(st.nameIn(mo, q), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ------------------------------- One overseer -------------------------------

@Composable
fun MoOverseerScreen(mo: String, onBack: () -> Unit, onOpenOffice: (Long) -> Unit, vm: MoViewModel = hiltViewModel()) {
    val state by vm.state.collectAsState()
    val canFix by vm.canFix.collectAsState()
    val user by vm.user.collectAsState()
    val today = rememberToday()
    LaunchedEffect(Unit) { vm.refresh() }
    val st = state ?: return Loading()

    // An overseer enters their own programme only; the office may enter either.
    val mine = st.users.filterValues { it == user?.username }.keys
    val mayEdit = canFix || mine.isEmpty() || mo in mine

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MoProgrammeEntity?>(null) }
    if (adding || editing != null) {
        val e = editing
        val author = if (e != null) e.author else vm.author()
        val options = remember(st, today) { buildBoOptions(st, today) }
        val close = { adding = false; editing = null }
        ProgrammeDialog(
            who = st.name(mo), existing = e, boOptions = options, onDismiss = close,
            refuse = { dates, beat ->
                dates.firstOrNull { st.beatFor(mo, it, beat, author) == null }
                    ?.let { "${st.name(mo)} has no beat on ${MoVisits.dmy(it)}. Fix the beats first." }
            },
            onSave = { dates, beat, text -> vm.saveProgramme(mo, e, dates, beat, text); close() }
        )
    }
    MoOverseerContent(
        st, mo, today, onBack, onOpenOffice,
        onAdd = if (mayEdit) ({ adding = true }) else null,
        onEdit = { editing = it }, onRemove = { vm.deleteProgramme(it.id) }
    )
}

@Composable
fun MoOverseerContent(
    st: State, mo: String, today: LocalDate, onBack: () -> Unit, onOpenOffice: (Long) -> Unit,
    onAdd: (() -> Unit)?, onEdit: (MoProgrammeEntity) -> Unit, onRemove: (MoProgrammeEntity) -> Unit, startTab: Int = 0
) {
    val p = MoVisits.periodOf(today)
    val beats = remember(st, mo, p) { st.beatsOf(mo, p) }
    val rows = remember(st, beats, today) { st.rows(beats, today) }
    val f = remember(rows, p) { MoVisits.figures(rows, p) }
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var query by rememberSaveable { mutableStateOf("") }
    var tone by rememberSaveable { mutableStateOf<Tone?>(null) }
    var showPast by rememberSaveable { mutableStateOf(false) }
    val shown = remember(rows, query, tone) {
        rows.filter { (tone == null || it.tone == tone) && it.office.officeName.contains(query.trim(), true) }
    }
    val (ahead, past) = remember(st, mo, today) { st.programmesOf(mo).partition { it.date >= today.toString() } }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "head", contentType = "head") {
            DashHeader(
                title = st.nameIn(mo, p), over = MoVisits.post(mo), brush = brushOf(mo), onBack = onBack,
                end = { Ring(f.visits, f.target, "visits made") }
            ) {
                Text(
                    MoVisits.beatNames(beats) + (if (beats.isEmpty()) "" else ", ${rows.size} offices") +
                        (if (beats.size == 1 && beats[0] != mo) ", interchanged" else ""),
                    style = MaterialTheme.typography.titleMedium, color = Color.White
                )
                Text(p.label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
            }
        }
        if (rows.isNotEmpty()) item(key = "figures", contentType = "figures") {
            DashCard {
                Figures(f)
                Spacer(Modifier.height(14.dp))
                VisitStrip(rows, today)
            }
        }
        item(key = "tabs", contentType = "tabs") {
            SegmentedToggle(listOf("Offices", "Tour programme"), tab, { tab = it }, counts = listOf(rows.size, ahead.size))
        }
        if (tab == 0) {
            item(key = "search", contentType = "search") { KsdSearchField(query, { query = it }, "Branch office") }
            item(key = "filters", contentType = "filters") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(selected = tone == null, onClick = { tone = null }, label = { Text("All ${rows.size}") }, shape = CircleShape)
                    Tone.entries.forEach { t ->
                        val n = rows.count { it.tone == t }
                        if (n > 0 || tone == t) FilterChip(
                            selected = tone == t, onClick = { tone = if (tone == t) null else t },
                            label = { Text("${t.label} $n") },
                            leadingIcon = { Box(Modifier.size(9.dp).clip(CircleShape).background(inkOf(colorOf(t)))) },
                            shape = CircleShape
                        )
                    }
                }
            }
            if (shown.isEmpty()) item(key = "none") {
                EmptyState("📮", if (rows.isEmpty()) "No beat to look after in ${p.label}." else "No office matches.")
            }
            items(shown, key = { it.office.id }, contentType = { "office" }) { r ->
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = Modifier.animateItem()) {
                    VisitRow(r, onOpen = onOpenOffice)
                }
            }
        } else {
            item(key = "programme", contentType = "programme") {
                DashCard {
                    if (ahead.isEmpty()) Text("No tour programme entered ahead.", style = MaterialTheme.typography.bodyMedium)
                    ahead.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        ProgrammeRow(e, onEdit = onAdd?.let { { onEdit(e) } }, onRemove = onAdd?.let { { onRemove(e) } })
                    }
                    if (onAdd != null) {
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Add programme") }
                    }
                }
            }
            if (past.isNotEmpty()) item(key = "pastToggle") {
                TextButton(onClick = { showPast = !showPast }) {
                    Text((if (showPast) "Hide" else "Show") + (if (past.size == 1) " 1 earlier entry" else " ${past.size} earlier entries"))
                }
            }
            if (showPast) items(past.asReversed(), key = { it.id }, contentType = { "past" }) { e ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Box(Modifier.padding(horizontal = 14.dp)) {
                        ProgrammeRow(e, faded = true, onEdit = onAdd?.let { { onEdit(e) } }, onRemove = onAdd?.let { { onRemove(e) } })
                    }
                }
            }
            item(key = "report", contentType = "report") { ReportCard(st, mo) }
        }
    }
}

/** Six months: the round just made (filled) and the round to come. */
@Composable
private fun VisitStrip(rows: List<MoVisits.Row>, today: LocalDate) {
    val months = remember(rows, today) { MoVisits.strip(rows, today) }
    val done = inkOf(Dash.Done)
    val ink = Tone.entries.associateWith { inkOf(colorOf(it)) }
    MonthStrip(
        months.map { m ->
            val sub = listOfNotNull(m.made.takeIf { it > 0 }?.let { "$it made" }, m.due.takeIf { it > 0 }?.let { "$it due" })
            StripMonth(
                m.month.format(MONTH), sub.joinToString("\n"),
                m.marks.map { k -> if (k.tone == null) StripMark(done, true) else StripMark(ink.getValue(k.tone), false) },
                m.now, "${m.month.format(MONTH_FULL)}: ${m.made} visits made, ${m.due} due"
            )
        },
        perRow = 4
    )
    Spacer(Modifier.height(8.dp))
    StripLegend(
        listOf(
            "Visit made" to StripMark(done, true),
            "Overdue" to StripMark(ink.getValue(Tone.BAD), false),
            "Within 7 days" to StripMark(ink.getValue(Tone.WARN), false),
            "Within 30 days" to StripMark(ink.getValue(Tone.DUE), false),
            "Later" to StripMark(ink.getValue(Tone.OK), false)
        )
    )
}
