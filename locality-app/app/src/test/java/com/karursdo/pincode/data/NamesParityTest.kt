package com.karursdo.pincode.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Names.kt must give exactly what Leave Orders/locality-names.js gives on the website.
 *  The fixture holds the JavaScript's output for every real name (regenerate it when the JS changes). */
class NamesParityTest {
    private fun office(n: String) = Office("X", n, "BO", "639000", "", "", "", "", "D", "", null, null, "", "")

    @Test fun matchesTheWebsite() {
        val rows = javaClass.classLoader!!.getResourceAsStream("names-fixture.tsv")!!.bufferedReader().readLines().filter { it.isNotBlank() }
        val bad = mutableListOf<String>()
        for (line in rows) {
            val c = line.split('\t')
            val (n, tidy, area, off, place, probA, probF) = Row(c)
            val o = office(off)
            if (Names.tidy(n) != tidy) bad += "tidy [$n] js=[$tidy] kt=[${Names.tidy(n)}]"
            if (Names.area(n) != area) bad += "area [$n] js=[$area] kt=[${Names.area(n)}]"
            if (Names.withPlace(n, o) != place) bad += "place [$n @$off] js=[$place] kt=[${Names.withPlace(n, o)}]"
            if (Names.entryProblem(n, false) != probA) bad += "entry [$n] js=[$probA] kt=[${Names.entryProblem(n, false)}]"
            if (Names.entryProblem(n, true) != probF) bad += "firm entry [$n] js=[$probF] kt=[${Names.entryProblem(n, true)}]"
        }
        assertEquals("Mismatches (first 15 of ${bad.size} in ${rows.size} rows):\n" + bad.take(15).joinToString("\n"), 0, bad.size)
    }
    @Test fun addresseeDetectionMatchesTheWebsite() {
        val bad = javaClass.classLoader!!.getResourceAsStream("names-firm.tsv")!!.bufferedReader().readLines().filter { it.isNotBlank() }
            .map { it.split('\t') }.filter { Names.looksFirm(Names.tidy(it[0])) != (it[1] == "1") }.map { it[0] }
        assertEquals("looksFirm differs on: " + bad.take(15), 0, bad.size)
    }
    private data class Row(val a: String, val b: String, val c: String, val d: String, val e: String, val f: String, val g: String) {
        constructor(x: List<String>) : this(x[0], x.getOrElse(1) { "" }, x.getOrElse(2) { "" }, x.getOrElse(3) { "" }, x.getOrElse(4) { "" }, x.getOrElse(5) { "" }, x.getOrElse(6) { "" })
    }
}
