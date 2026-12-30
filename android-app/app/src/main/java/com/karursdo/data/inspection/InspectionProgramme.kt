package com.karursdo.data.inspection

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * ASP Inspection Programme 2027 — the approved list of 68 offices and the rules that turn
 * the noted dates into statuses and dashboard reminders.
 *
 * Kept in step, by hand, with the web module (Leave Orders/inspection.js). What the user notes
 * against an office is one shared pref, key "insp2027.<Sl.No>", so it syncs through app_prefs
 * and both apps read and write the same rows. Dates are yyyy-MM-dd, or blank.
 */
object InspectionProgramme {
    const val YEAR = 2027
    const val PREFIX = "insp2027."
    private const val DEFAULT_IR_DAYS = 15

    data class Office(
        val sl: Int, val month: Int, val name: String, val type: String,
        val ao: String, val dli: String, val days: Int, val officeId: String
    ) {
        val label: String get() = "$name ${if (type == "BO") "BO" else "SO"}"
    }

    @Serializable
    data class Record(
        val planned: String = "", val doi: String = "", val doi2: String = "",
        val dor: String = "", val irno: String = "", val remarks: String = "", val by: String = ""
    ) {
        val lastDay: String get() = doi2.ifBlank { doi }
    }

    @Serializable
    private data class Settings(val irDays: Int = DEFAULT_IR_DAYS)

    enum class Status(val label: String) {
        OVERDUE("Overdue"), DUE("Due this month"), IR("IR to be released"), DONE("Completed"), NEXT("Upcoming")
    }

    data class Item(val office: Office, val rec: Record, val status: Status, val late: Boolean, val wait: Long)

    enum class Tone { BAD, WARN, DUE, NEXT }

    data class Reminder(val item: Item, val tone: Tone, val text: String, val chip: String, val leaf: LocalDate)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val DMY = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ENGLISH)

    fun date(s: String): LocalDate? = runCatching { LocalDate.parse(s) }.getOrNull()
    fun dmy(s: String): String = date(s)?.format(DMY).orEmpty()
    fun days(n: Long): String = if (n == 1L) "1 day" else "$n days"
    fun monthName(m: Int): String = java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
    fun monthEnd(m: Int): LocalDate = YearMonth.of(YEAR, m).atEndOfMonth()
    fun encode(r: Record): String = json.encodeToString(Record.serializer(), r)

    /** [rows]: pref key -> value for every key that starts with [PREFIX]. */
    fun items(rows: Map<String, String>, today: LocalDate): List<Item> {
        val irDays = rows[PREFIX + "settings"]
            ?.let { runCatching { json.decodeFromString(Settings.serializer(), it).irDays }.getOrNull() }
            ?.takeIf { it in 1..90 } ?: DEFAULT_IR_DAYS
        return OFFICES.map { o ->
            val raw = rows[PREFIX + o.sl]?.let { runCatching { json.decodeFromString(Record.serializer(), it) }.getOrNull() } ?: Record()
            fun clean(s: String) = if (date(s) == null) "" else s
            val r = raw.copy(planned = clean(raw.planned), doi = clean(raw.doi), doi2 = clean(raw.doi2), dor = clean(raw.dor))
            val wait = if (r.doi.isNotBlank() && r.dor.isBlank()) ChronoUnit.DAYS.between(LocalDate.parse(r.lastDay), today) else 0L
            val status = when {
                r.dor.isNotBlank() -> Status.DONE
                r.doi.isNotBlank() -> Status.IR
                monthEnd(o.month) < today -> Status.OVERDUE
                LocalDate.of(YEAR, o.month, 1) <= today -> Status.DUE
                else -> Status.NEXT
            }
            Item(o, r, status, wait > irDays, wait)
        }
    }

    fun headline(items: List<Item>, today: LocalDate): String {
        val start = LocalDate.of(YEAR, 1, 1)
        if (today < start) {
            val d = ChronoUnit.DAYS.between(today, start)
            return "The $YEAR programme begins " + if (d == 1L) "tomorrow" else "in ${days(d)}"
        }
        fun part(s: Status, one: String, many: String): String? {
            val c = items.count { it.status == s }
            return if (c == 0) null else "$c ${if (c == 1) one else many}"
        }
        val parts = listOfNotNull(
            part(Status.OVERDUE, "inspection overdue", "inspections overdue"),
            part(Status.IR, "IR to release", "IRs to release"),
            part(Status.DUE, "inspection due this month", "inspections due this month")
        )
        return when {
            parts.isNotEmpty() -> parts.joinToString(", ")
            items.any { it.status == Status.NEXT } -> "All inspections are up to date"
            else -> "The $YEAR programme is complete"
        }
    }

    /** Most pressing first: late IRs, overdue inspections, pending IRs, this month's offices, then what is next. */
    fun reminders(items: List<Item>, today: LocalDate): List<Reminder> {
        fun rank(i: Item) = when {
            i.late -> 0
            i.status == Status.OVERDUE -> 1
            i.status == Status.IR -> 2
            else -> 3
        }
        val out = items.filter { it.status == Status.IR || it.status == Status.OVERDUE || it.status == Status.DUE }
            .sortedWith(
                compareBy<Item> { rank(it) }
                    .thenByDescending { it.wait }
                    .thenBy { if (it.status == Status.DUE) it.rec.planned.ifBlank { "9" } else "" }
                    .thenBy { it.office.sl }
            )
            .map { i ->
                val end = monthEnd(i.office.month)
                when (i.status) {
                    Status.IR -> Reminder(
                        i, if (i.late) Tone.BAD else Tone.WARN, "Inspected on ${dmy(i.rec.lastDay)}. Release the IR.",
                        if (i.wait == 0L) "Today" else "${days(i.wait)} since", LocalDate.parse(i.rec.lastDay)
                    )
                    Status.OVERDUE -> Reminder(
                        i, Tone.BAD, "Programmed for ${monthName(i.office.month)}, not yet inspected.",
                        "${days(ChronoUnit.DAYS.between(end, today))} over", date(i.rec.planned) ?: end
                    )
                    else -> {
                        val left = ChronoUnit.DAYS.between(today, end)
                        tour(i, today) ?: Reminder(
                            i, Tone.DUE, "Inspect this month. Last inspected ${dmy(i.office.dli)}.",
                            if (left == 0L) "Last day" else "${days(left)} left", end
                        )
                    }
                }
            }
        val next = items.firstOrNull { it.status == Status.NEXT }?.office?.month ?: return out
        val start = LocalDate.of(YEAR, next, 1)
        if (ChronoUnit.DAYS.between(today, start) > 10 && out.isNotEmpty()) return out
        return out + items.filter { it.status == Status.NEXT && it.office.month == next }.map { i ->
            tour(i, today) ?: Reminder(
                i, Tone.NEXT, "Coming up in ${monthName(next)}. Last inspected ${dmy(i.office.dli)}.",
                "From ${start.format(DMY).take(5)}", start
            )
        }
    }

    private fun tour(i: Item, today: LocalDate): Reminder? {
        val p = date(i.rec.planned) ?: return null
        val d = ChronoUnit.DAYS.between(today, p)
        if (d < 0) return Reminder(i, Tone.WARN, "Tour date ${p.format(DMY)} has passed. Note the date of inspection.", "${days(-d)} ago", p)
        val chip = when (d) { 0L -> "Today"; 1L -> "Tomorrow"; else -> "In ${days(d)}" }
        return Reminder(
            i, if (i.status == Status.DUE) Tone.DUE else Tone.NEXT,
            "Tour date ${p.format(DMY)}. Last inspected ${dmy(i.office.dli)}.", chip, p
        )
    }

    /** What is wrong with the entry, or null when it can be saved. */
    fun check(r: Record, today: LocalDate): String? {
        val planned = date(r.planned); val doi = date(r.doi); val doi2 = date(r.doi2); val dor = date(r.dor)
        return when {
            doi != null && doi < LocalDate.of(YEAR, 1, 1) -> "The date of inspection cannot be before 01.01.$YEAR."
            doi != null && doi > today -> "The date of inspection cannot be in the future. Use Tour date to plan ahead."
            doi2 != null && doi == null -> "Enter the first day of inspection."
            doi2 != null && doi != null && doi2 <= doi -> "The second day must be after the first day."
            doi2 != null && doi2 > today -> "The second day cannot be in the future."
            dor != null && doi == null -> "Enter the date of inspection first."
            dor != null && doi != null && dor < (doi2 ?: doi) -> "The IR cannot be released before the inspection (${dmy(r.lastDay)})."
            dor != null && dor > today -> "The date of release cannot be in the future."
            planned != null && planned.year != YEAR -> "The tour date must be in $YEAR."
            else -> null
        }
    }

    // Sl.No, month, office, status, account office, DLI, days, office id
    val OFFICES: List<Office> = listOf(
        Office(1, 1, "Melapalayam", "BO", "Puliyur CF SO", "2026-01-02", 1, "29106857"),
        Office(2, 1, "Minnampalli", "BO", "Vangal SO", "2026-01-17", 1, "29106861"),
        Office(3, 1, "Kathalapatti", "BO", "Karur Collectorate SO", "2026-01-30", 1, "29106813"),
        Office(4, 2, "Kuppachipalayam", "BO", "Vangal SO", "2026-02-02", 1, "29106834"),
        Office(5, 2, "S.Vellalapatti", "BO", "Pasupathipalayam SO", "2026-02-03", 1, "29106952"),
        Office(6, 2, "Punjaithottakurichi", "BO", "Pugalur SF SO", "2026-02-12", 1, "29106938"),
        Office(7, 2, "Athur", "BO", "Andankoil SO", "2026-02-13", 1, "29106752"),
        Office(8, 2, "Kadaparai", "BO", "Vengamedu SO", "2026-02-14", 1, "29106786"),
        Office(9, 3, "Panjamadevi", "BO", "Pasupathipalayam SO", "2026-03-02", 1, "29106908"),
        Office(10, 3, "Kattalai", "BO", "Mayanur SO", "2026-03-06", 1, "29106814"),
        Office(11, 4, "Emur", "BO", "Karur Collectorate SO", "2026-03-09", 1, "29106770"),
        Office(12, 4, "Vangal East", "BO", "Vangal SO", "2026-04-01", 1, "29106998"),
        Office(13, 4, "Nadayanur", "BO", "Velayuthampalayam SO", "2026-04-02", 1, "29106879"),
        Office(14, 4, "Punnamchatram", "BO", "Kagithapuram SO", "2026-04-04", 1, "29106940"),
        Office(15, 4, "East Thavittupalayam", "BO", "Pugalur SF SO", "2026-04-04", 1, "29106766"),
        Office(16, 4, "Uppidamangalam", "BO", "Puliyur CF SO", "2026-04-06", 1, "29106990"),
        Office(17, 4, "Kadambankurichi", "BO", "Pugalur SF SO", "2026-04-21", 1, "29106785"),
        Office(18, 4, "Thumbivadi", "BO", "Sengunthapuram SO", "2026-04-21", 1, "29106986"),
        Office(19, 5, "Puliyur", "BO", "Puliyur CF SO", "2026-05-07", 1, "29106933"),
        Office(20, 5, "Viswanathapuri", "BO", "Sengunthapuram SO", "2026-05-08", 1, "29107016"),
        Office(21, 5, "West Orathai", "BO", "Pugalur SF SO", "2026-05-12", 1, "29107017"),
        Office(22, 5, "Renganathampettai", "BO", "Pasupathipalayam SO", "2026-05-13", 1, "29106949"),
        Office(23, 5, "Kodangipatti", "BO", "Thanthonimalai SO", "2026-05-19", 1, "29106821"),
        Office(24, 5, "Karuppur", "BO", "Mayanur SO", "2026-05-25", 1, "29106811"),
        Office(25, 5, "Manavasi", "BO", "Mayanur SO", "2026-05-26", 1, "29106848"),
        Office(26, 5, "Thoranakkalpatti", "BO", "Tirumanilaiyur SO", "2026-05-26", 1, "29106984"),
        Office(27, 6, "Koyampalli", "BO", "Puliyur CF SO", "2026-06-06", 1, "29106829"),
        Office(28, 6, "Kakkavadi", "BO", "Tirumanilaiyur SO", "2026-06-08", 1, "29106788"),
        Office(29, 6, "Pallamarudapatti", "BO", "Sengunthapuram SO", "2026-06-11", 1, "29106904"),
        Office(30, 6, "Vennamalai", "BO", "Vengamedu SO", "2026-06-17", 1, "29107013"),
        Office(31, 6, "Valayalkaranpudur", "BO", "Mayanur SO", "2026-06-18", 1, "29106996"),
        Office(32, 6, "Senapiratti", "BO", "Pasupathipalayam SO", "2026-06-19", 1, "29106961"),
        Office(33, 6, "Paganatham", "BO", "Thanthonimalai SO", "2026-06-23", 1, "29106898"),
        Office(34, 6, "Vedichipalayam", "BO", "Puliyur CF SO", "2026-07-07", 1, "29107002"),
        Office(35, 7, "Palaiyur", "BO", "Pasupathipalayam SO", "2026-07-07", 1, "29106899"),
        Office(36, 7, "Sukkaliyur", "BO", "Tirumanilaiyur SO", "2026-07-08", 1, "29106972"),
        Office(37, 7, "Renganathapuram", "BO", "Mayanur SO", "2026-07-09", 1, "29106950"),
        Office(38, 7, "Appipalayam", "BO", "Tirumanilaiyur SO", "2026-07-15", 1, "29106748"),
        Office(39, 7, "Mudiganam", "BO", "Sengunthapuram SO", "2026-07-22", 1, "29106867"),
        Office(40, 8, "Poolampalayam", "BO", "Andankoil SO", "2026-08-06", 1, "29106925"),
        Office(41, 8, "Thanthonimalai", "CL II SO", "Karur HO", "2026-08-10", 2, "29661947"),
        Office(42, 8, "Puthambur", "BO", "Tirumanilaiyur SO", "2026-08-10", 1, "29106941"),
        Office(43, 8, "Semangi", "BO", "Velayuthampalayam SO", "2026-08-17", 1, "29106959"),
        Office(44, 8, "Nerur", "BO", "Pasupathipalayam SO", "2026-08-20", 1, "29106893"),
        Office(45, 8, "Thalapatti", "BO", "Tirumanilaiyur SO", "2026-08-21", 1, "29106975"),
        Office(46, 8, "Pavithram", "BO", "Sengunthapuram SO", "2026-08-21", 1, "29106914"),
        Office(47, 9, "Mookanankurichi", "BO", "Thanthonimalai SO", "2026-09-04", 1, "29106865"),
        Office(48, 9, "Vengamedu", "CL II SO", "Karur HO", "2026-09-07", 2, "29661958"),
        Office(49, 9, "Somur", "BO", "Puliyur CF SO", "2026-09-09", 1, "29106970"),
        Office(50, 9, "Tirumanilaiyur", "CL II SO", "Karur HO", "2026-09-10", 2, "29661952"),
        Office(51, 9, "Karur West", "CL III SO", "Karur HO", "2026-09-16", 2, "29661924"),
        Office(52, 9, "Karur Collectorate", "CL III SO", "Karur HO", "2026-09-22", 2, "29661923"),
        Office(53, 9, "Velayuthampalayam", "CL I SO", "Karur HO", "2026-09-30", 2, "29661956"),
        Office(54, 9, "Punnam", "BO", "Kagithapuram SO", "2026-10-05", 1, "29106939"),
        Office(55, 10, "Moolimangalam", "BO", "Kagithapuram SO", "2026-10-06", 1, "29106866"),
        Office(56, 10, "Vettamangalam", "BO", "Velayuthampalayam SO", "2026-10-15", 1, "29107015"),
        Office(57, 10, "Nanniyur", "BO", "Pugalur SF SO", "2026-10-17", 1, "29106889"),
        Office(58, 10, "Pallapalayam", "BO", "Sengunthapuram SO", "2026-10-22", 1, "29106905"),
        Office(59, 10, "Gandhigramam", "CL III SO", "Karur HO", "2026-10-23", 2, "29661920"),
        Office(60, 10, "Mayanur", "CL II SO", "Karur HO", "2026-10-23", 2, "29661932"),
        Office(61, 11, "Vangal", "CL III SO", "Karur HO", "2026-11-04", 2, "29661955"),
        Office(62, 11, "Nanjaipugalur", "BO", "Pugalur SF SO", "2026-11-06", 1, "29106887"),
        Office(63, 11, "Punjaipugalur", "BO", "Pugalur SF SO", "2026-11-11", 1, "29106937"),
        Office(64, 11, "Puliyur CF", "CL I SO", "Karur HO", "2026-11-18", 2, "29661942"),
        Office(65, 11, "Andankoil", "CL III SO", "Karur HO", "2026-11-30", 2, "29661915"),
        Office(66, 12, "Pugalur SF", "CL II SO", "Karur HO", "2026-12-03", 2, "29661941"),
        Office(67, 12, "Othaiyur", "BO", "Tirumanilaiyur SO", "2026-12-04", 1, "29109278"),
        Office(68, 12, "Manmangalam", "SO", "Karur HO", "2026-12-24", 2, "29106853")
    )
}
