package com.karursdo.ui.mo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karursdo.data.db.MoBeatOfficeEntity
import com.karursdo.data.db.MoProgrammeEntity
import com.karursdo.data.db.OfficeMasterEntity
import com.karursdo.data.repo.MoBeatSeed
import com.karursdo.data.repo.DirectoryRepository
import com.karursdo.ui.components.EmptyState
import com.karursdo.ui.components.FieldRow
import com.karursdo.ui.components.Pill
import com.karursdo.ui.components.PressableCard
import com.karursdo.ui.components.SectionCard
import com.karursdo.report.MoReportPdf
import com.karursdo.report.MoReportRow
import com.karursdo.ui.theme.Brand
import com.karursdo.ui.theme.LocalHeaderBrush
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

import com.karursdo.data.mo.MoVisits
import com.karursdo.data.mo.MoVisits.Tone
import com.karursdo.ui.components.Countdown
import com.karursdo.ui.components.DashHeader
import com.karursdo.ui.components.SoftChip
import com.karursdo.ui.components.rememberToday

/** The three kinds of Mail Overseer programme entry. */
enum class ProgKind(val label: String) { BO("BO Visit"), HQ("Head Quarters"), OTHER("Others") }

/** A branch office the overseer can pick for a BO-visit programme, with its current due status. */
data class BoOption(val name: String, val beat: String, val status: Tone)

/** Every BO under the sub-division (both beats), the soonest due first. */
internal fun buildBoOptions(st: MoVisits.State, today: LocalDate): List<BoOption> =
    st.rows(MoVisits.MOS, today).map { BoOption(it.office.officeName, it.office.beat, it.tone) }.distinctBy { it.name.lowercase() }

/** Compose the stored programme text from the structured entry. */
private fun composeProgramme(kind: ProgKind, place: String, details: String): String {
    val tail = details.trim().let { if (it.isNotEmpty()) " — $it" else "" }
    return when (kind) {
        ProgKind.BO -> "BO Visit: ${place.trim()}$tail"
        ProgKind.HQ -> "Head Quarters$tail"
        ProgKind.OTHER -> "${place.trim()}$tail"
    }
}

private data class ParsedProg(val kind: ProgKind, val place: String, val details: String)

/** Best-effort reverse of [composeProgramme], to pre-fill the edit dialog. */
private fun parseProgramme(stored: String): ParsedProg {
    val s = stored.trim()
    fun split(t: String): Pair<String, String> {
        val i = t.indexOf(" — ")
        return if (i >= 0) t.substring(0, i).trim() to t.substring(i + 3).trim() else t.trim() to ""
    }
    return when {
        s.startsWith("BO Visit:") -> split(s.removePrefix("BO Visit:").trim())
            .let { ParsedProg(ProgKind.BO, it.first, it.second) }
        s.startsWith("Head Quarters") ->
            ParsedProg(ProgKind.HQ, "", s.removePrefix("Head Quarters").trim().removePrefix("—").trim())
        else -> split(s).let { ParsedProg(ProgKind.OTHER, it.first, it.second) }
    }
}

@Composable
internal fun ProgrammeRow(
    p: MoProgrammeEntity,
    faded: Boolean = false,
    onEdit: (() -> Unit)?,
    onRemove: (() -> Unit)?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            .then(if (faded) Modifier.alpha(0.72f) else Modifier)
    ) {
        Column(Modifier.weight(1f)) {
            Text(fmt(LocalDate.parse(p.date)), fontWeight = FontWeight.SemiBold)
            Text(p.details, style = MaterialTheme.typography.bodyMedium)
            p.author?.let {
                Text(
                    "— $it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (onEdit != null && onRemove != null) Column(horizontalAlignment = Alignment.End) {
            TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                Text("Edit")
            }
            TextButton(onClick = onRemove, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                Text("Remove", color = Brand.Bad)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ProgrammeDialog(
    who: String,
    existing: MoProgrammeEntity?,
    boOptions: List<BoOption>,
    onDismiss: () -> Unit,
    refuse: (List<LocalDate>, String?) -> String?,
    /** Dates, the beat of the chosen branch office (if one), and the programme text. */
    onSave: (List<LocalDate>, String?, String) -> Unit
) {
    val editing = existing != null
    val today = remember { LocalDate.now() }
    val parsed = remember(existing) { existing?.let { parseProgramme(it.details) } }

    var dates by remember { mutableStateOf(existing?.let { listOf(LocalDate.parse(it.date)) } ?: emptyList()) }
    var kind by remember { mutableStateOf(parsed?.kind ?: ProgKind.BO) }
    var boName by remember { mutableStateOf(if (parsed?.kind == ProgKind.BO) parsed.place else "") }
    var otherPlace by remember { mutableStateOf(if (parsed?.kind == ProgKind.OTHER) parsed.place else "") }
    var details by remember { mutableStateOf(parsed?.details ?: "") }
    var boQuery by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (dates.maxOrNull() ?: today)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        dates = if (editing) listOf(d) else (dates + d).distinct().sorted()
                    }
                    showPicker = false
                }) { Text(if (editing) "Set date" else "Add date") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state, title = null) }
    }

    val placeOk = when (kind) {
        ProgKind.BO -> boName.isNotBlank()
        ProgKind.HQ -> true
        ProgKind.OTHER -> otherPlace.isNotBlank()
    }
    val filteredBo = remember(boQuery, boOptions) {
        if (boQuery.isBlank()) boOptions else boOptions.filter { it.name.contains(boQuery, true) }
    }

    val officeBeat = if (kind == ProgKind.BO) boOptions.firstOrNull { it.name == boName }?.beat else null
    val refusal = if (dates.isEmpty()) null else refuse(dates, officeBeat)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text((if (editing) "Edit programme · " else "Add programme · ") + who) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                FieldLabel(if (editing) "Date" else "Date(s)")
                if (dates.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        dates.forEach { d ->
                            FilterChip(
                                selected = true,
                                onClick = { if (!editing) dates = dates - d },
                                label = { Text(fmt(d)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                OutlinedButton(onClick = { showPicker = true }, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        when {
                            editing -> "Change date"
                            dates.isEmpty() -> "＋ Pick a date"
                            else -> "＋ Add another date"
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))
                FieldLabel("Programme type")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProgKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                when (kind) {
                    ProgKind.BO -> {
                        FieldLabel("Branch office, soonest due first")
                        OutlinedTextField(
                            value = boQuery,
                            onValueChange = { boQuery = it },
                            placeholder = { Text("Search branch office…") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = 210.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .verticalScroll(rememberScrollState())
                                .padding(4.dp)
                        ) {
                            if (filteredBo.isEmpty()) {
                                Text(
                                    "No matching branch office.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            filteredBo.forEach { opt ->
                                BoOptionRow(opt, selected = opt.name == boName, onClick = { boName = opt.name })
                            }
                        }
                    }
                    ProgKind.OTHER -> {
                        FieldLabel("Please specify")
                        OutlinedTextField(
                            value = otherPlace,
                            onValueChange = { otherPlace = it.take(80) },
                            placeholder = { Text("e.g. RMS office, Court, Training…") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ProgKind.HQ -> {
                        Text(
                            "Programme at Head Quarters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                FieldLabel("Programme details")
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    placeholder = { Text("Short programme details") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                refusal?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val place = if (kind == ProgKind.BO) boName else otherPlace
                    onSave(dates, officeBeat, composeProgramme(kind, place, details))
                },
                enabled = dates.isNotEmpty() && placeOk && refusal == null
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun BoOptionRow(opt: BoOption, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Text(
            if (selected) "◉" else "○",
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(opt.name, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(
                MoVisits.beatName(opt.beat),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SoftChip(opt.status.label, colorOf(opt.status))
    }
}

// ------------------------------- Programme report (PDF) -------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportCard(st: MoVisits.State, mo: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var from by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(LocalDate.now()) }
    var picking by remember { mutableStateOf<String?>(null) }
    var generating by remember { mutableStateOf(false) }
    var lastFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    if (picking != null) {
        val init = if (picking == "from") from else to
        val state = rememberDatePickerState(
            initialSelectedDateMillis = init.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        if (picking == "from") from = d else to = d
                    }
                    picking = null
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } }
        ) { DatePicker(state = state, title = null) }
    }

    SectionCard("Programme report") {
        Text(
            "A date-wise PDF of ${st.name(mo)}'s tour programme for a period.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField("From", from, Modifier.weight(1f)) { picking = "from" }
            DateField("To", to, Modifier.weight(1f)) { picking = "to" }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                error = null; generating = true; lastFile = null
                val lo = minOf(from, to); val hi = maxOf(from, to)
                scope.launch {
                    runCatching {
                        val progs = st.programmesOf(mo).filter { LocalDate.parse(it.date) in lo..hi }
                        val rows = progs.map { MoReportRow(LocalDate.parse(it.date), it.details, it.author) }
                        withContext(kotlinx.coroutines.Dispatchers.Default) {
                            MoReportPdf.generate(context, MoVisits.post(mo), st.names[mo], lo, hi, rows)
                        }
                    }.onSuccess {
                        lastFile = it; generating = false; MoReportPdf.open(context, it)
                    }.onFailure {
                        error = it.message ?: "Could not generate the report."; generating = false
                    }
                }
            },
            enabled = !generating,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text(if (generating) "Generating…" else "Generate PDF report", fontWeight = FontWeight.SemiBold) }

        lastFile?.let { f ->
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { MoReportPdf.open(context, f) },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)
                ) { Text("Open") }
                OutlinedButton(
                    onClick = { MoReportPdf.share(context, f) },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)
                ) { Text("Share") }
            }
        }
        error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Bad)
        }
    }
}

@Composable
private fun DateField(label: String, date: LocalDate, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(fmt(date), fontWeight = FontWeight.SemiBold)
        }
    }
}

