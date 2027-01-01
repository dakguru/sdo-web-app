package com.karursdo

import com.karursdo.data.inspection.InspectionProgramme as Insp
import com.karursdo.data.inspection.InspectionProgramme.Record
import com.karursdo.data.inspection.InspectionProgramme.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Guards the rules shared, by hand, with the web module (Leave Orders/inspection.js). */
class InspectionProgrammeTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun items(on: String, vararg r: Pair<Int, Record>) =
        Insp.items(r.associate { "insp2027.${it.first}" to Insp.encode(it.second) }, d(on))

    @Test
    fun `programme matches the approved totals`() {
        assertEquals(68, Insp.OFFICES.size)
        assertEquals(81, Insp.OFFICES.sumOf { it.days })
        assertEquals(listOf(10, 24, 20, 14), Insp.OFFICES.groupBy { (it.month - 1) / 3 }.toSortedMap().values.map { it.size })
    }

    @Test
    fun `status follows the calendar and the noted dates`() {
        assertEquals("The 2027 programme begins in 2 days", Insp.headline(items("2026-12-30"), d("2026-12-30")))
        assertEquals(3, Insp.reminders(items("2026-12-30"), d("2026-12-30")).size)
        assertEquals(Status.DUE, items("2027-01-31")[0].status)
        assertEquals(Status.OVERDUE, items("2027-02-01")[0].status)
        val seen = 1 to Record(doi = "2027-01-05")
        assertEquals(false, items("2027-01-20", seen)[0].late)
        assertTrue(items("2027-01-21", seen)[0].late)
        assertEquals(Status.DONE, items("2027-01-21", 1 to Record(doi = "2027-01-05", dor = "2027-01-09"))[0].status)
    }

    @Test
    fun `impossible dates are refused`() {
        val on = d("2027-08-20")
        assertNull(Insp.check(Record(doi = "2027-08-10", doi2 = "2027-08-11", dor = "2027-08-20"), on))
        assertNotNull(Insp.check(Record(dor = "2027-08-10"), on))
        assertNotNull(Insp.check(Record(doi = "2027-08-21"), on))
        assertNotNull(Insp.check(Record(doi = "2027-08-10", doi2 = "2027-08-11", dor = "2027-08-10"), on))
    }
}
