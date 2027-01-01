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
import androidx.compose.ui.graphics.SolidColor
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

private val STAMP_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a", Locale.ENGLISH)
private fun fmtStamp(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(STAMP_FMT)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoOfficeDetailScreen(
    moOfficeId: Long,
    onBack: () -> Unit,
    onOpenFullOffice: (String) -> Unit,
    vm: MoViewModel = hiltViewModel()
) {
    val today = rememberToday()
    LaunchedEffect(Unit) { vm.refresh() }   // pull any updates other users made
    val office by remember(moOfficeId) { vm.office(moOfficeId) }.collectAsState(initial = null)
    val state by vm.state.collectAsState()
    val o = office ?: return
    val row = MoVisits.look(o, today)
    val holder = (state ?: MoVisits.State()).holder(o.beat, MoVisits.periodOf(today)).mo
    val holderName = state?.nameIn(holder, MoVisits.periodOf(today)) ?: MoVisits.post(holder)

    // Matched office-master record (loaded on demand).
    val master by produceState<OfficeMasterEntity?>(initialValue = null, o.matchedOfficeId) {
        value = o.matchedOfficeId?.let { vm.repo.officeMasterDao.byId(it) }
    }

    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val d = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.addVisit(o.id, d)
                    }
                    showPicker = false
                }) { Text("Add visit") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state, title = null) }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        item {
            DashHeader(
                title = "${o.officeName} BO", over = "${MoVisits.beatName(o.beat)}, serial ${o.serialNo}",
                brush = brushOf(holder), onBack = onBack
            ) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val c = countdown(row)
                    Countdown(c.first, c.second, c.third, SolidColor(Color.White.copy(alpha = 0.18f)))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            row.due?.let { "Visit ${if (row.left!! < 0) "was due" else "due"} ${MoVisits.dmy(it)}" } ?: "No visit recorded",
                            style = MaterialTheme.typography.titleMedium, color = Color.White
                        )
                        row.last?.let { Text("Last visit ${MoVisits.dmy(it)}", style = MaterialTheme.typography.bodyMedium, color = Color.White) }
                        Text("Looked after by $holderName", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                    }
                }
            }
        }

        // Visit history + add
        item {
            SectionCard("Visit history · ${row.visits.size}") {
                o.updatedAt?.let { at ->
                    Text(
                        "Last updated by ${o.updatedBy ?: "—"} · ${fmtStamp(at)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (row.visits.isEmpty()) {
                    Text(
                        "No visits recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // Newest first
                    row.visits.sortedDescending().forEachIndexed { i, d ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(fmt(d), fontWeight = FontWeight.Medium)
                                if (d == row.last) Text(
                                    "Most recent visit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(onClick = { vm.removeVisit(o.id, d) }) {
                                Text("Remove", color = Brand.Bad)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("＋ Add visit date") }
                row.due?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Next visit due by ${fmt(it)} (${MoVisits.CYCLE} months after the last visit).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Office details (from the office master, when matched)
        if (master != null) {
            val m = master!!
            item {
                SectionCard("Office record") {
                    FieldRow("Office name", m.officeName)
                    FieldRow("Office ID", m.officeId)
                    FieldRow("Type", m.officeType)
                    FieldRow("Status", m.officeStatus)
                    FieldRow("Sub-division", m.subDivision)
                    FieldRow("Head Office", m.hoName)
                    FieldRow("Sub Office (S.O)", m.soName)
                }
            }
            item {
                SectionCard("Contact & Address") {
                    FieldRow("Contact", m.contact)
                    FieldRow("Email", m.email)
                    FieldRow("Pincode", m.pincode)
                    FieldRow(
                        "Address",
                        listOfNotNull(m.address1, m.address2, m.address3, m.village, m.taluk, m.city)
                            .filter { it.isNotBlank() }.joinToString(", ").ifBlank { null }
                    )
                }
            }
            item {
                OutlinedButton(
                    onClick = { onOpenFullOffice(m.officeId) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Open full office record & staff →") }
            }
        } else {
            item {
                SectionCard("Office record") {
                    Text(
                        "This beat office isn’t linked to a record in the office master " +
                            "(name not found among Karur Sub Division offices). Visit tracking still works.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}
