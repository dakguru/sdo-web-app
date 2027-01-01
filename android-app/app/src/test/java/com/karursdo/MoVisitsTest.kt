package com.karursdo

import com.karursdo.data.db.MoBeatOfficeEntity
import com.karursdo.data.db.MoProgrammeEntity
import com.karursdo.data.mo.MoVisits
import com.karursdo.data.mo.MoVisits.Fix
import com.karursdo.data.mo.MoVisits.How
import com.karursdo.data.mo.MoVisits.Period
import com.karursdo.data.mo.MoVisits.Tone
import com.karursdo.data.repo.MoBeatSeed
import com.karursdo.data.repo.MoBeatSeed.MO_I
import com.karursdo.data.repo.MoBeatSeed.MO_II
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class MoVisitsTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val h2 = Period(2026, 2)
    private val h1 = Period(2027, 1)

    private fun office(beat: String, sl: Int, visits: String, by: String? = null) =
        MoBeatOfficeEntity(id = sl + if (beat == MO_II) 100L else 0L, beat = beat, serialNo = sl, officeName = "O$sl", matchedOfficeId = null, visits = visits, updatedBy = by)
    private fun prog(beat: String, date: String, author: String?) =
        MoProgrammeEntity(id = date + author, beat = beat, date = date, details = "x", author = author, createdAt = 0, updatedAt = 0)

    /** The register as it stands: since July 2026 each has been visiting the other's beat. */
    private fun state(vararg prefs: Pair<String, String>) = MoVisits.state(
        listOf(office(MO_I, 1, "2026-06-01,2026-10-05", "Second"), office(MO_I, 2, "2026-11-20", "Second"), office(MO_II, 1, "2026-09-30", "First")),
        emptyList(), mapOf("mo_i_username" to "a", "mo_ii_username" to "b") + prefs, mapOf("a" to "First", "b" to "Second ")
    )

    @Test
    fun `beats hold the approved offices`() {
        assertEquals(31, MoBeatSeed.moI.size)
        assertEquals(29, MoBeatSeed.moII.size)
    }

    @Test
    fun `six month periods`() {
        assertEquals(h2, MoVisits.periodOf(d("2026-12-31")))
        assertEquals(h1, h2.shift(1))
        assertEquals(h2, h1.shift(-1))
        assertEquals(d("2027-06-30"), h1.end)
        assertEquals("January to June 2027", h1.label)
    }

    @Test
    fun `an unfixed period follows the register and then carries on`() {
        val st = state()
        assertEquals(MoVisits.Holder(MO_II, How.RECORDS), st.holder(MO_I, h2))
        assertEquals(MoVisits.Holder(MO_II, How.CARRIED), st.holder(MO_I, h1))
        assertEquals(listOf(MO_II), st.beatsOf(MO_I, h1))
        assertEquals(MoVisits.Holder(MO_I, How.OWN), MoVisits.State().holder(MO_I, h1))
    }

    @Test
    fun `a fixation written by the website is honoured`() {
        val web = """{"MO_I":"MO_I","MO_II":"MO_I","names":{"MO_I":"First","MO_II":"Second"},"by":"Admin","at":5}"""
        val st = state("mo_beat.2027H1" to web)
        assertEquals(listOf(MO_I, MO_II), st.beatsOf(MO_I, h1))
        assertEquals(emptyList<String>(), st.beatsOf(MO_II, h1))
        assertEquals(How.RECORDS, st.holder(MO_I, h2).how)
        val f = Fix(MO_I, MO_II, mapOf(MO_I to "First"), "Admin")
        assertEquals(f, MoVisits.decodeFix(MoVisits.encode(f)))
        assertNull(MoVisits.decodeFix("""{"MO_I":"someone"}"""))
        assertNull(MoVisits.decodeFix("broken"))
    }

    @Test
    fun `a programme belongs to its author, else to the holder of the beat`() {
        val st = state()
        assertEquals(MO_I, st.owner(prog(MO_I, "2026-12-31", "First")))
        assertEquals(MO_II, st.owner(prog(MO_I, "2026-12-31", "Admin")))
        assertEquals(MO_II, st.beatFor(MO_I, d("2027-01-04"), MO_I, "Admin"))
        val both = state("mo_beat.2027H1" to MoVisits.encode(Fix(MO_I, MO_I)))
        assertNull(both.beatFor(MO_II, d("2027-01-04"), null, "Admin"))
        assertEquals(MO_II, both.beatFor(MO_II, d("2027-01-04"), null, "Second"))
    }

    @Test
    fun `visits fall due three months on`() {
        fun look(v: String) = MoVisits.look(office(MO_I, 1, v), d("2026-12-31"))
        assertEquals(d("2027-02-28"), look("2026-11-30").due)
        assertEquals(Tone.BAD, look("2026-09-30").tone)
        assertEquals(Tone.WARN, look("2026-10-07").tone)
        assertEquals(Tone.DUE, look("2026-10-08").tone)
        assertEquals(Tone.DUE, look("2026-10-30").tone)
        assertEquals(Tone.OK, look("2026-10-31").tone)
        assertEquals(Tone.NONE, look("").tone)
    }

    @Test
    fun `figures cap each office at two visits`() {
        val rows = listOf(look("2026-07-01,2026-08-01,2026-12-01"), look("2026-09-01"))
        val f = MoVisits.figures(rows, h2)
        assertEquals(3, f.visits); assertEquals(4, f.target); assertEquals(1, f.overdue)
    }
    private fun look(v: String) = MoVisits.look(office(MO_I, 1, v), d("2026-12-31"))

    @Test
    fun `the strip shows visits made and an old due visit in the first month`() {
        val s = MoVisits.strip(listOf(look("2026-03-01"), look("2026-11-15")), d("2026-12-31"))
        assertEquals(6, s.size)
        assertEquals(1, s[0].due)
        assertEquals(1, s[1].made)
        assertEquals(true, s[2].now)
        assertEquals(1, s[4].due)
    }

    @Test
    fun `the notice asks for the next fixation, then announces it`() {
        val n = state().notice(d("2026-12-31"))!!
        assertEquals("January to June 2027 begins tomorrow.", n.strong)
        assertEquals(h1, n.fix)
        val changed = state("mo_beat.2027H1" to MoVisits.encode(Fix(MO_I, MO_II))).notice(d("2026-12-31"))!!
        assertEquals("The beats change tomorrow for January to June 2027.", changed.strong)
        assertEquals("First on Beat I, Second on Beat II.", changed.text)
        assertNull(state("mo_beat.2027H1" to MoVisits.encode(Fix(MO_I, MO_II))).notice(d("2027-02-01")))
        assertEquals(h1, state().notice(d("2027-02-01"))!!.fix)
    }
}
