package com.karursdo.ui.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.karursdo.ui.components.EmptyState
import com.karursdo.ui.components.KsdSearchField
import com.karursdo.ui.theme.Brand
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
import java.time.format.DateTimeFormatter
import java.util.Locale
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

private val LEAF_MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

private fun toneColor(t: Tone, accent: Color): Color = when (t) {
    Tone.BAD -> Brand.Bad
    Tone.WARN -> Brand.Warn
    Tone.DUE -> accent
    Tone.NEXT -> Brand.Muted
}

private fun statusTone(i: Item): Tone? = when (i.status) {
    Status.OVERDUE -> Tone.BAD
    Status.IR -> if (i.late) Tone.BAD else Tone.WARN
    Status.DUE -> Tone.DUE
    Status.NEXT -> Tone.NEXT
    Status.DONE -> null
}

/** The accent as readable text on the current surface, light or dark. */
@Composable
private fun inkOf(c: Color): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) lerp(c, Color.White, 0.5f) else lerp(c, Color.Black, 0.2f)

/** Dashboard card: what needs the ASP's attention in the 2027 inspection programme. */
@Composable
fun InspectionHomeCard(onOpen: (Int) -> Unit, vm: InspectionViewModel = hiltViewModel()) {
    val rows by vm.rows.collectAsState()
    val loaded = rows ?: return
    val today = LocalDate.now()
    val items = remember(loaded, today) { InspectionProgramme.items(loaded, today) }
    val reminders = remember(items, today) { InspectionProgramme.reminders(items, today) }
    val inspected = items.count { it.rec.doi.isNotBlank() }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "ASP Inspection Programme ${InspectionProgramme.YEAR}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        InspectionProgramme.headline(items, today),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "$inspected",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "of ${items.size} inspected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { inspected.toFloat() / items.size },
                color = Brand.Good,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().clip(CircleShape)
            )
            Spacer(Modifier.height(4.dp))
            reminders.take(4).forEach { r ->
                Spacer(Modifier.height(8.dp))
                ReminderRow(r) { onOpen(r.item.office.sl) }
            }
            TextButton(onClick = { onOpen(0) }, modifier = Modifier.align(Alignment.End)) {
                Text(if (reminders.size > 4) "See all ${reminders.size} reminders" else "Open the programme")
            }
        }
    }
}

@Composable
private fun ReminderRow(r: Reminder, onClick: () -> Unit) {
    val tone = toneColor(r.tone, MaterialTheme.colorScheme.primary)
    val ink = inkOf(tone)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        // A tear-off calendar leaf: the month band carries the urgency.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
        ) {
            Text(
                r.leaf.format(LEAF_MONTH),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(tone.copy(alpha = 0.2f)).padding(vertical = 2.dp)
            )
            Text(
                "${r.leaf.dayOfMonth}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 3.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    r.item.office.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    r.chip,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tone.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
            Text(
                r.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The full programme, month by month. [openSl] opens that office for noting dates. */
@Composable
fun InspectionProgrammeScreen(openSl: Int, onBack: () -> Unit, vm: InspectionViewModel = hiltViewModel()) {
    val rows by vm.rows.collectAsState()
    val canEdit by vm.canEdit.collectAsState()
    val today = LocalDate.now()
    val all = remember(rows, today) { InspectionProgramme.items(rows.orEmpty(), today) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<Status?>(null) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var opened by rememberSaveable { mutableStateOf(false) }

    // Arriving from a reminder: open that office once the saved dates are in.
    LaunchedEffect(rows != null, canEdit) {
        if (!opened && openSl > 0 && rows != null && canEdit) { opened = true; editing = openSl }
    }

    val q = query.trim()
    val shown = all.filter {
        (filter == null || it.status == filter) &&
            (q.isEmpty() || it.office.label.contains(q, true) || it.office.ao.contains(q, true))
    }

    editing?.let { sl ->
        all.firstOrNull { it.office.sl == sl }?.let { item ->
            NoteDatesDialog(item, today, onDismiss = { editing = null }) { rec -> vm.save(sl, rec); editing = null }
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        item { TextButton(onClick = onBack) { Text("← Back") } }
        item {
            Text("Inspection Programme ${InspectionProgramme.YEAR}", style = MaterialTheme.typography.headlineSmall)
            Text(
                InspectionProgramme.headline(all, today),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item { KsdSearchField(query, { query = it }, "Office or account office") }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All ${all.size}") })
                Status.entries.forEach { s ->
                    FilterChip(
                        selected = filter == s,
                        onClick = { filter = if (filter == s) null else s },
                        label = { Text("${s.label} ${all.count { it.status == s }}") }
                    )
                }
            }
        }
        if (shown.isEmpty()) item { EmptyState("🧭", "No office matches this search.") }
        shown.groupBy { it.office.month }.forEach { (month, group) ->
            item(key = "m$month") {
                Text(
                    "${InspectionProgramme.monthName(month)} ${InspectionProgramme.YEAR}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            items(group, key = { it.office.sl }) { item ->
                OfficeCard(item, if (canEdit) ({ editing = item.office.sl }) else null)
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun OfficeCard(item: Item, onEdit: (() -> Unit)?) {
    val o = item.office
    val r = item.rec
    val tone = statusTone(item)?.let { toneColor(it, MaterialTheme.colorScheme.primary) } ?: Brand.Good
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("${o.sl}. ${o.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${o.type} under ${o.ao}, ${InspectionProgramme.days(o.days.toLong())}. Last inspected ${InspectionProgramme.dmy(o.dli)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row {
                DateCell(
                    "Date of inspection",
                    listOf(r.doi, r.doi2).filter { it.isNotBlank() }.joinToString(" & ") { InspectionProgramme.dmy(it) },
                    Modifier.weight(1f)
                )
                DateCell("IR released on", InspectionProgramme.dmy(r.dor), Modifier.weight(1f))
            }
            if (r.irno.isNotBlank()) Text("IR No. ${r.irno}", style = MaterialTheme.typography.bodySmall)
            if (r.remarks.isNotBlank()) Text(r.remarks, style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(tone))
                Spacer(Modifier.width(7.dp))
                Text(
                    item.status.label + if (item.status == Status.IR) ", ${InspectionProgramme.days(item.wait)}" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = inkOf(tone),
                    modifier = Modifier.weight(1f)
                )
                if (onEdit != null) TextButton(onClick = onEdit) { Text(if (r.doi.isBlank()) "Note dates" else "Edit") }
            }
        }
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
