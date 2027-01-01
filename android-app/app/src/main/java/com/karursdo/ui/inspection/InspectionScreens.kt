package com.karursdo.ui.inspection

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karursdo.data.inspection.InspectionProgramme
import com.karursdo.data.inspection.InspectionProgramme.Item
import com.karursdo.data.inspection.InspectionProgramme.Record
import com.karursdo.data.inspection.InspectionProgramme.Reminder
import com.karursdo.data.inspection.InspectionProgramme.Status
import com.karursdo.data.inspection.InspectionProgramme.Tone
import com.karursdo.data.repo.EventsRepository
import com.karursdo.data.repo.SessionManager
import com.karursdo.data.repo.UserDataRepository
import com.karursdo.data.sync.SyncEngine
import com.karursdo.ui.components.Countdown
import com.karursdo.ui.components.CountdownRow
import com.karursdo.ui.components.Dash
import com.karursdo.ui.components.DashCard
import com.karursdo.ui.components.DashHeader
import com.karursdo.ui.components.EmptyState
import com.karursdo.ui.components.KsdSearchField
import com.karursdo.ui.components.MonthStrip
import com.karursdo.ui.components.Ring
import com.karursdo.ui.components.SoftChip
import com.karursdo.ui.components.StripLegend
import com.karursdo.ui.components.StripMark
import com.karursdo.ui.components.StripMonth
import com.karursdo.ui.components.inkOf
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InspectionViewModel @Inject constructor(
    private val userRepo: UserDataRepository,
    private val session: SessionManager,
    private val syncEngine: SyncEngine
) : ViewModel() {

    /** Pref key -> value for everything noted; null until the first read. */
    val rows: StateFlow<Map<String, String>?> = userRepo.globalPrefsFlow(InspectionProgramme.PREFIX)
        .map { list -> list.associate { it.key to it.value } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Admin / ASP / PA may note dates, as on the web portal; everyone else views. */
    val canEdit: StateFlow<Boolean> = session.current.flatMapLatest { u ->
        if (u == null) flowOf(false)
        else userRepo.designationFlow(u.username).map { EventsRepository.canManage(u, it?.value) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun save(sl: Int, rec: Record) = viewModelScope.launch {
        userRepo.setGlobalPref(
            InspectionProgramme.PREFIX + sl,
            InspectionProgramme.encode(rec.copy(by = session.authorName().orEmpty()))
        )
        // Saved on the phone already; an offline push is retried by the next sync.
        runCatching { syncEngine.syncNow() }
    }
}

private fun brushOf(t: Tone) = when (t) {
    Tone.BAD -> Dash.BadBrush
    Tone.WARN -> Dash.WarnBrush
    Tone.DUE -> Dash.DueBrush
    Tone.NEXT -> Dash.FarBrush
}

private fun colorOf(s: Status) = when (s) {
    Status.OVERDUE -> Dash.Bad
    Status.DUE -> Dash.Due
    Status.IR -> Dash.Warn
    Status.DONE -> Dash.Done
    Status.NEXT -> Color(0xFF64748B)
}

/** The year at a glance: one mark per office under its month. Inspected offices are filled. */
@Composable
private fun YearStrip(items: List<Item>, today: LocalDate) {
    val ink = Status.entries.associateWith { inkOf(colorOf(it)) }
    val months = (1..12).map { m ->
        val xs = items.filter { it.office.month == m }
        val done = xs.count { it.rec.doi.isNotBlank() }
        StripMonth(
            label = InspectionProgramme.monthName(m).take(3), sub = null,
            marks = xs.sortedByDescending { it.rec.doi.isNotBlank() }
                .map { StripMark(ink.getValue(it.status), it.rec.doi.isNotBlank()) },
            now = today.year == InspectionProgramme.YEAR && today.monthValue == m,
            spoken = "${InspectionProgramme.monthName(m)}: $done of ${xs.size} inspected"
        )
    }
    MonthStrip(months, perRow = 2)
    Spacer(Modifier.height(8.dp))
    StripLegend(
        listOf(
            "IR released" to StripMark(ink.getValue(Status.DONE), true),
            "IR pending" to StripMark(ink.getValue(Status.IR), true),
            "Due this month" to StripMark(ink.getValue(Status.DUE), false),
            "Overdue" to StripMark(ink.getValue(Status.OVERDUE), false),
            "Upcoming" to StripMark(ink.getValue(Status.NEXT), false)
        )
    )
}

/** Dashboard card: what needs the ASP's attention in the 2027 inspection programme. */
@Composable
fun InspectionHomeCard(onOpen: (Int) -> Unit, vm: InspectionViewModel = hiltViewModel()) {
    val rows by vm.rows.collectAsState()
    InspectionCard(rows ?: return, rememberToday(), onOpen)
}

@Composable
fun InspectionCard(rows: Map<String, String>, today: LocalDate, onOpen: (Int) -> Unit) {
    val items = remember(rows, today) { InspectionProgramme.items(rows, today) }
    val reminders = remember(items, today) { InspectionProgramme.reminders(items, today) }
    val inspected = items.count { it.rec.doi.isNotBlank() }

    Surface(
        shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().background(Dash.DueBrush).clickable { onOpen(0) }.padding(18.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "ASP Inspection Programme ${InspectionProgramme.YEAR}",
                        style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.88f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        InspectionProgramme.headline(items, today),
                        style = MaterialTheme.typography.titleLarge, color = Color.White
                    )
                }
                Spacer(Modifier.width(12.dp))
                Ring(inspected, items.size, "inspected")
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                reminders.take(4).forEachIndexed { i, r ->
                    if (i > 0) Spacer(Modifier.height(8.dp))
                    ReminderRow(r) { onOpen(r.item.office.sl) }
                }
                Spacer(Modifier.height(14.dp))
                YearStrip(items, today)
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = { onOpen(0) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (reminders.size > 6) "See all ${reminders.size} reminders" else "Open the programme")
                }
            }
        }
    }
}

@Composable
private fun ReminderRow(r: Reminder, onClick: () -> Unit) =
    CountdownRow(r.above, r.number, r.below, brushOf(r.tone), r.item.office.label, r.text, r.dli, onClick = onClick)

/** The full programme, month by month. [openSl] opens that office for noting dates. */
@Composable
fun InspectionProgrammeScreen(openSl: Int, onBack: () -> Unit, vm: InspectionViewModel = hiltViewModel()) {
    val rows by vm.rows.collectAsState()
    val canEdit by vm.canEdit.collectAsState()
    InspectionProgrammeContent(rows, canEdit, rememberToday(), openSl, onBack, vm::save)
}

@Composable
fun InspectionProgrammeContent(
    rows: Map<String, String>?, canEdit: Boolean, today: LocalDate, openSl: Int,
    onBack: () -> Unit, onSave: (Int, Record) -> Unit
) {
    val all = remember(rows, today) { InspectionProgramme.items(rows.orEmpty(), today) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<Status?>(null) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var opened by rememberSaveable { mutableStateOf(false) }

    // Arriving from a reminder: open that office once the saved dates are in.
    LaunchedEffect(rows != null, canEdit) {
        if (!opened && openSl > 0 && rows != null && canEdit) { opened = true; editing = openSl }
    }

    val shown = remember(all, query, filter) {
        val q = query.trim()
        all.filter {
            (filter == null || it.status == filter) &&
                (q.isEmpty() || it.office.label.contains(q, true) || it.office.ao.contains(q, true))
        }.groupBy { it.office.month }
    }

    editing?.let { sl ->
        all.firstOrNull { it.office.sl == sl }?.let { item ->
            NoteDatesDialog(item, today, onDismiss = { editing = null }) { rec -> onSave(sl, rec); editing = null }
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "head", contentType = "head") {
            DashHeader(
                title = "Inspection Programme ${InspectionProgramme.YEAR}", over = "ASP, Karur Sub Division",
                brush = Dash.DueBrush, onBack = onBack
            ) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        InspectionProgramme.headline(all, today), style = MaterialTheme.typography.titleMedium,
                        color = Color.White, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Ring(all.count { it.rec.doi.isNotBlank() }, all.size, "inspected")
                }
            }
        }
        item(key = "year", contentType = "year") { DashCard { YearStrip(all, today) } }
        item(key = "search", contentType = "search") { KsdSearchField(query, { query = it }, "Office or account office") }
        item(key = "filters", contentType = "filters") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All ${all.size}") }, shape = CircleShape)
                Status.entries.forEach { s ->
                    FilterChip(
                        selected = filter == s,
                        onClick = { filter = if (filter == s) null else s },
                        label = { Text("${s.label} ${all.count { it.status == s }}") },
                        leadingIcon = { Box(Modifier.size(9.dp).clip(CircleShape).background(inkOf(colorOf(s)))) },
                        shape = CircleShape
                    )
                }
            }
        }
        if (shown.isEmpty()) item(key = "none") { EmptyState("🧭", "No office matches this search.") }
        shown.forEach { (month, group) ->
            item(key = "m$month", contentType = "month") {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 10.dp).animateItem()) {
                    Text(
                        "${InspectionProgramme.monthName(month)} ${InspectionProgramme.YEAR}",
                        style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (group.size == 1) "1 office" else "${group.size} offices",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(group, key = { it.office.sl }, contentType = { "office" }) { item ->
                OfficeCard(item, today, if (canEdit) ({ editing = item.office.sl }) else null, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun OfficeCard(item: Item, today: LocalDate, onEdit: (() -> Unit)?, modifier: Modifier) {
    val o = item.office
    val r = item.rec
    DashCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val rem = if (item.status == Status.DONE) null else InspectionProgramme.reminder(item, today)
            if (rem == null) Countdown("Inspection", "Done", "", Dash.DoneBrush)
            else Countdown(rem.above, rem.number, rem.below, brushOf(rem.tone))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${o.sl}. ${o.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${o.type} under ${o.ao}, ${InspectionProgramme.days(o.days.toLong())}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (rem != null) Text(rem.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SoftChip("DLI ${InspectionProgramme.dmy(o.dli)}", MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    if (onEdit != null) TextButton(onClick = onEdit) { Text(if (r.doi.isBlank()) "Note dates" else "Edit dates") }
                }
            }
        }
        if (r.doi.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Row {
                DateCell(
                    "Date of inspection",
                    listOf(r.doi, r.doi2).filter { it.isNotBlank() }.joinToString(" & ") { InspectionProgramme.dmy(it) },
                    Modifier.weight(1f)
                )
                DateCell("IR released on", InspectionProgramme.dmy(r.dor), Modifier.weight(1f))
            }
        }
        if (r.irno.isNotBlank()) Text("IR No. ${r.irno}", style = MaterialTheme.typography.bodySmall)
        if (r.remarks.isNotBlank()) Text(r.remarks, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun DateCell(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "Not yet" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun NoteDatesDialog(item: Item, today: LocalDate, onDismiss: () -> Unit, onSave: (Record) -> Unit) {
    var rec by remember(item.office.sl) { mutableStateOf(item.rec) }
    var error by remember { mutableStateOf<String?>(null) }
    val two = item.office.days > 1

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.office.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Programmed for ${InspectionProgramme.monthName(item.office.month)}. " +
                        "Last inspected on ${InspectionProgramme.dmy(item.office.dli)}.",
                    style = MaterialTheme.typography.bodySmall
                )
                DateField(if (two) "Date of inspection (first day)" else "Date of inspection", rec.doi) { rec = rec.copy(doi = it); error = null }
                if (two) DateField("Second day of inspection", rec.doi2) { rec = rec.copy(doi2 = it); error = null }
                DateField("Date of release of IR", rec.dor) { rec = rec.copy(dor = it); error = null }
                DateField("Tour date (planned)", rec.planned) { rec = rec.copy(planned = it); error = null }
                OutlinedTextField(
                    value = rec.irno, onValueChange = { rec = rec.copy(irno = it.take(80)) },
                    label = { Text("IR number") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = rec.remarks, onValueChange = { rec = rec.copy(remarks = it.take(500)) },
                    label = { Text("Remarks") }, minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val bad = InspectionProgramme.check(rec, today)
                if (bad == null) onSave(rec.copy(irno = rec.irno.trim(), remarks = rec.remarks.trim())) else error = bad
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: String, onPick: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { picking = true }.padding(vertical = 6.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                InspectionProgramme.dmy(value).ifBlank { "Choose a date" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
        if (value.isNotBlank()) TextButton(onClick = { onPick("") }) { Text("Clear") }
    }
    if (picking) {
        // Open on the chosen date, else today, but never before the programme year.
        val first = LocalDate.of(InspectionProgramme.YEAR, 1, 1)
        val start = InspectionProgramme.date(value)
            ?: LocalDate.now().let { if (it < first) first else it }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}
