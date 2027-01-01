package com.karursdo.data.mo

import com.karursdo.data.db.MoBeatOfficeEntity
import com.karursdo.data.db.MoProgrammeEntity
import com.karursdo.data.repo.MoBeatSeed.MO_I
import com.karursdo.data.repo.MoBeatSeed.MO_II
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Mail Overseer visits: who looks after which beat, and what is due when.
 * Kept in step, by hand, with the web module (Leave Orders/mo-dash.js).
 *
 * Two things that are easy to mix up:
 *  - overseer: the post and the person in it, MO I or MO II
 *  - beat: a fixed list of offices, Beat I or Beat II
 * Both use the codes MO_I / MO_II. Every six months the beats are fixed to the overseers and may
 * be interchanged. A fixation is one shared pref, key "mo_beat.<year>H<1|2>".
 */
object MoVisits {
    /** An office falls due this many months after its last visit. */
    const val CYCLE = 3L
    const val FIX_PREFIX = "mo_beat."
    val MOS = listOf(MO_I, MO_II)

    fun post(mo: String) = if (mo == MO_II) "Mail Overseer II" else "Mail Overseer I"
    fun beatName(beat: String) = if (beat == MO_II) "Beat II" else "Beat I"
    fun beatNames(beats: List<String>) = when (beats.size) {
        0 -> "No beat"
        1 -> beatName(beats[0])
        else -> "Beats I and II"
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val DMY = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ENGLISH)
    fun dmy(d: LocalDate): String = d.format(DMY)
    fun days(n: Long) = if (n == 1L) "1 day" else "$n days"

    // ---- Six-month periods: January to June (H1), July to December (H2) ----
    data class Period(val year: Int, val half: Int) {
        val id get() = "${year}H$half"
        val start: LocalDate get() = LocalDate.of(year, if (half == 1) 1 else 7, 1)
        val end: LocalDate get() = start.plusMonths(6).minusDays(1)
        val label get() = (if (half == 1) "January to June " else "July to December ") + year
        val short get() = (if (half == 1) "Jan–Jun " else "Jul–Dec ") + year
        operator fun contains(d: LocalDate) = d >= start && d <= end
        fun shift(n: Int): Period {
            val k = year * 2 + (half - 1) + n
            return Period(Math.floorDiv(k, 2), Math.floorMod(k, 2) + 1)
        }
    }
    fun periodOf(d: LocalDate) = Period(d.year, if (d.monthValue <= 6) 1 else 2)

    /** Overseer of Beat I and of Beat II, with the names of the persons in the posts at the time. */
    @Suppress("PropertyName")
    @Serializable
    data class Fix(
        val MO_I: String = "", val MO_II: String = "",
        val names: Map<String, String> = emptyMap(), val by: String = ""
    ) {
        fun of(beat: String) = if (beat == com.karursdo.data.repo.MoBeatSeed.MO_II) MO_II else MO_I
    }
    fun encode(f: Fix): String = json.encodeToString(Fix.serializer(), f)
    fun decodeFix(s: String): Fix? = runCatching { json.decodeFromString(Fix.serializer(), s) }.getOrNull()
        ?.takeIf { it.MO_I in MOS && it.MO_II in MOS }

    // ---- One office ----
    enum class Tone(val label: String) {
        BAD("Overdue"), WARN("Due within 7 days"), DUE("Due within 30 days"), OK("On track"), NONE("No visit yet")
    }

    data class Row(
        val office: MoBeatOfficeEntity, val visits: List<LocalDate>,
        val last: LocalDate?, val due: LocalDate?, val left: Long?, val tone: Tone
    )

    fun visits(s: String): List<LocalDate> =
        s.split(",").mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }.sorted()

    fun look(o: MoBeatOfficeEntity, today: LocalDate): Row {
        val v = visits(o.visits)
        val last = v.lastOrNull()
        val due = last?.plusMonths(CYCLE)
        val left = due?.let { ChronoUnit.DAYS.between(today, it) }
        val tone = when {
            left == null -> Tone.NONE
            left < 0 -> Tone.BAD
            left <= 7 -> Tone.WARN
            left <= 30 -> Tone.DUE
            else -> Tone.OK
        }
        return Row(o, v, last, due, left, tone)
    }

    data class Figures(val offices: Int, val overdue: Int, val week: Int, val month: Int, val visits: Int, val target: Int)

    fun figures(rows: List<Row>, p: Period) = Figures(
        offices = rows.size,
        overdue = rows.count { it.tone == Tone.BAD },
        week = rows.count { it.tone == Tone.WARN },
        month = rows.count { it.tone == Tone.WARN || it.tone == Tone.DUE },
        // Two rounds fall in six months; an extra visit to one office does not make up for another.
        visits = rows.sumOf { r -> minOf(2, r.visits.count { it in p }) },
        target = rows.size * 2
    )

    fun headline(rows: List<Row>): String {
        val over = rows.count { it.tone == Tone.BAD }
        val week = rows.count { it.tone == Tone.WARN }
        fun visits(n: Int) = if (n == 1) "1 visit" else "$n visits"
        return when {
            over > 0 -> "${visits(over)} overdue" + if (week > 0) ", $week due within 7 days" else ""
            week > 0 -> "${visits(week)} due within 7 days"
            else -> rows.firstOrNull { it.left != null }?.let { "Next visit is due in ${days(it.left!!)}" } ?: "No visits recorded yet"
        }
    }

    // ---- Six months at a glance: the round just made and the round to come ----
    data class Mark(val date: LocalDate, val tone: Tone?)   // null tone = visit made
    data class Month(val month: YearMonth, val marks: List<Mark>, val now: Boolean) {
        val made get() = marks.count { it.tone == null }
        val due get() = marks.size - made
    }

    fun strip(rows: List<Row>, today: LocalDate): List<Month> {
        val now = YearMonth.from(today)
        val first = now.minusMonths(2)
        return (0L..5L).map { i ->
            val m = first.plusMonths(i)
            val made = rows.flatMap { r -> r.visits.filter { YearMonth.from(it) == m } }.map { Mark(it, null) }
            // A visit due before the strip begins still has to be seen: it goes in the first month.
            val due = rows.filter { r -> r.due != null && YearMonth.from(r.due).let { it == m || (i == 0L && it < first) } }
                .map { Mark(it.due!!, it.tone) }
            Month(m, (made + due).sortedBy { it.date }, m == now)
        }
    }

    // ---- Everything known ----
    enum class How { FIXED, RECORDS, CARRIED, OWN }
    data class Holder(val mo: String, val how: How)
    data class Notice(val strong: String, val text: String, val fix: Period?)

    data class State(
        val offices: List<MoBeatOfficeEntity> = emptyList(),
        val programmes: List<MoProgrammeEntity> = emptyList(),
        val users: Map<String, String> = emptyMap(),      // overseer -> username
        val names: Map<String, String> = emptyMap(),      // overseer -> name
        val fixes: Map<String, Fix> = emptyMap()          // period id -> fixation
    ) {
        fun name(mo: String) = names[mo]?.ifBlank { null } ?: post(mo)
        fun nameIn(mo: String, p: Period) = fixes[p.id]?.names?.get(mo)?.ifBlank { null } ?: name(mo)

        /** What the visit register itself shows for a period not fixed: who noted most of the visits. */
        private fun fromRecords(beat: String, p: Period): String? {
            val by = offices.filter { it.beat == beat && visits(it.visits).lastOrNull()?.let { d -> d in p } == true }
                .mapNotNull { it.updatedBy?.trim() }
            val i = by.count { it == name(MO_I) }
            val ii = by.count { it == name(MO_II) }
            return if (i == ii) null else if (i > ii) MO_I else MO_II
        }

        private val held = ConcurrentHashMap<String, Holder>()
        fun holder(beat: String, p: Period): Holder = held.getOrPut("$beat ${p.id}") { findHolder(beat, p) }

        private fun findHolder(beat: String, p: Period): Holder {
            for (k in 0..5) {
                val q = p.shift(-k)
                val f = fixes[q.id]
                val mo = if (f != null) f.of(beat) else fromRecords(beat, q)
                if (mo != null) return Holder(mo, if (k > 0) How.CARRIED else if (f != null) How.FIXED else How.RECORDS)
            }
            return Holder(beat, How.OWN)
        }

        fun beatsOf(mo: String, p: Period) = MOS.filter { holder(it, p).mo == mo }

        /** The offices of these beats, the soonest due first. */
        fun rows(beats: List<String>, today: LocalDate): List<Row> =
            offices.filter { it.beat in beats }.map { look(it, today) }
                .sortedWith(compareBy({ it.due ?: LocalDate.MAX }, { it.office.serialNo }))

        /**
         * Whose tour programme an entry is. An overseer's own entry is theirs; one keyed in by the
         * office belongs to whoever looks after that beat on the day.
         */
        fun owner(p: MoProgrammeEntity): String = ownerOf(p.beat, p.date, p.author)
        private fun ownerOf(beat: String, date: String, author: String?): String =
            MOS.firstOrNull { !author.isNullOrBlank() && author.trim() == names[it] }
                ?: (runCatching { LocalDate.parse(date) }.getOrNull()?.let { holder(beat, periodOf(it)).mo } ?: beat)

        fun programmesOf(mo: String) = programmes.filter { owner(it) == mo }.sortedBy { it.date }

        /** The beat code to store so that the entry counts as [mo]'s; null when it cannot be theirs. */
        fun beatFor(mo: String, date: LocalDate, officeBeat: String?, author: String?): String? {
            val held = beatsOf(mo, periodOf(date))
            val beat = officeBeat?.takeIf { it in held } ?: held.firstOrNull() ?: mo
            return beat.takeIf { ownerOf(it, date.toString(), author) == mo }
        }

        /** What to say about the beat fixation, when there is something to say. */
        fun notice(today: LocalDate): Notice? {
            val p = periodOf(today)
            val next = p.shift(1)
            val left = ChronoUnit.DAYS.between(today, next.start)
            val at = if (left == 1L) "tomorrow" else "in ${days(left)}"
            if (left <= 30) {
                val f = fixes[next.id] ?: return Notice("${next.label} begins $at.", "The beats are not fixed yet.", next)
                val same = MOS.all { f.of(it) == holder(it, p).mo }
                return Notice(
                    if (same) "The beats stay as they are for ${next.label}." else "The beats change $at for ${next.label}.",
                    "${nameIn(f.MO_I, next)} on Beat I, ${nameIn(f.MO_II, next)} on Beat II.", null
                )
            }
            if (fixes[p.id] != null) return null
            return Notice("The beats for ${p.label} are not fixed yet.", "Shown as last looked after.", p)
        }
    }

    /** [prefs]: key -> value; [displayNames]: username -> name. */
    fun state(
        offices: List<MoBeatOfficeEntity>, programmes: List<MoProgrammeEntity>,
        prefs: Map<String, String>, displayNames: Map<String, String>
    ): State {
        val users = buildMap {
            prefs["mo_i_username"]?.ifBlank { null }?.let { put(MO_I, it) }
            prefs["mo_ii_username"]?.ifBlank { null }?.let { put(MO_II, it) }
        }
        return State(
            offices, programmes, users,
            users.mapValues { (_, u) -> displayNames[u]?.trim()?.ifBlank { null } ?: u },
            prefs.filterKeys { it.startsWith(FIX_PREFIX) }
                .mapNotNull { (k, v) -> decodeFix(v)?.let { k.removePrefix(FIX_PREFIX) to it } }.toMap()
        )
    }
}
