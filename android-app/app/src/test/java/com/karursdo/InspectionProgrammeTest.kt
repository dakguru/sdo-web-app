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

    private fun first(on: String, vararg r: Pair<Int, Record>) = Insp.reminders(items(on, *r), d(on))[0]
    private fun block(r: Insp.Reminder) = listOf(r.above, r.number, r.below)

    @Test
    fun `the countdown reads in days and shows the DLI`() {
        val r = first("2026-12-31")
        assertEquals("Melapalayam BO", r.item.office.label)
        assertEquals(listOf("Due in", "2", "days"), block(r))
        assertEquals("DLI 02.01.2026", r.dli)
        assertEquals("Inspection due 02.01.2027", r.text)
        assertEquals("Melapalayam BO inspection due in 2 days", Insp.headline(items("2026-12-31"), d("2026-12-31")))
        assertEquals(listOf("Due in", "1", "day"), block(first("2027-01-01")))
        assertEquals(listOf("Due", "Today", ""), block(first("2027-01-02")))
        assertEquals(listOf("Due", "3", "days ago"), block(first("2027-01-05")))
        assertEquals(listOf("Overdue", "30", "days"), block(first("2027-02-01")))
        assertEquals(listOf("IR pending", "3", "days"), block(first("2027-01-05", 1 to Record(doi = "2027-01-02"))))
        assertTrue(Insp.reminders(items("2026-12-31"), d("2026-12-31")).size >= 6)
    }

    @Test
    fun `due dates stay inside the programmed month`() {
        fun due(n: String) = Insp.dueOn(Insp.OFFICES.first { it.name == n }).toString()
        assertEquals("2027-04-01", due("Emur"))
        assertEquals("2027-06-30", due("Vedichipalayam"))
        assertEquals("2027-09-30", due("Punnam"))
        assertTrue(Insp.OFFICES.all { Insp.dueOn(it).monthValue == it.month })
    }
}
