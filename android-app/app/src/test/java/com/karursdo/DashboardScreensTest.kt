package com.karursdo

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.karursdo.data.db.MoBeatOfficeEntity
import com.karursdo.data.db.MoProgrammeEntity
import com.karursdo.data.inspection.InspectionProgramme
import com.karursdo.data.mo.MoVisits
import com.karursdo.data.repo.MoBeatSeed
import com.karursdo.ui.components.Dash
import com.karursdo.ui.home.HomeContent
import com.karursdo.ui.home.QuickAction
import com.karursdo.ui.inspection.InspectionCard
import com.karursdo.ui.inspection.InspectionProgrammeContent
import com.karursdo.ui.mo.FixBeatsForm
import com.karursdo.ui.mo.MoLandingContent
import com.karursdo.ui.mo.MoOverseerContent
import com.karursdo.ui.mo.ProgrammeDialog
import com.karursdo.ui.mo.buildBoOptions
import com.karursdo.ui.nav.HomeRoute
import com.karursdo.ui.nav.KsdShell
import com.karursdo.ui.nav.MoOverseerRoute
import com.karursdo.ui.nav.MoRoute
import com.karursdo.ui.theme.AppPalette
import com.karursdo.ui.theme.KarurSdoTheme
import com.karursdo.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * Draws the dashboards with made-up visits, on a phone-sized screen tall enough to show it all.
 * The pictures are left in app/build/screens for looking at.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w392dp-h2600dp-xhdpi")
class DashboardScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.of(2026, 12, 31)
    private val names = mapOf("a" to "First Overseer A", "b" to "Second Overseer S")

    private fun state(vararg prefs: Pair<String, String>): MoVisits.State {
        fun rows(beat: String, seed: List<MoBeatSeed.SeedOffice>, base: Long, by: String) = seed.mapIndexed { i, s ->
            val last = today.minusDays((i * 37L % 95))
            MoBeatOfficeEntity(base + i, beat, s.serial, s.name, null, "${last.minusDays(80)},$last", by)
        }
        return MoVisits.state(
            rows(MoBeatSeed.MO_I, MoBeatSeed.moI, 1, "Second Overseer S") + rows(MoBeatSeed.MO_II, MoBeatSeed.moII, 100, "First Overseer A"),
            listOf(
                MoProgrammeEntity("1", MoBeatSeed.MO_II, "2026-12-31", "BO Visit: Emur — Annual visit", "First Overseer A", 0, 0),
                MoProgrammeEntity("2", MoBeatSeed.MO_II, "2027-01-04", "Head Quarters", "First Overseer A", 0, 0),
                MoProgrammeEntity("3", MoBeatSeed.MO_II, "2026-12-01", "Court duty", "First Overseer A", 0, 0)
            ),
            mapOf("mo_i_username" to "a", "mo_ii_username" to "b") + prefs, names
        )
    }

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) = rule.setContent {
        KarurSdoTheme(darkTheme = dark) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } }
    }

    private fun save(name: String) {
        rule.waitForIdle()
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b))
            File("build/screens").mkdirs()
            File("build/screens/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
    }

    @Composable
    private fun Home() = HomeContent(
        "Office User", LocalTime.of(9, 0), today,
        listOf("Inspection Programme", "Mail Overseers", "Delivery Performance", "Staff Directory", "Phone Directory", "Arrange\u00ADments")
            .map { QuickAction(Icons.Rounded.Explore, it, Dash.DueBrush) {} },
        { InspectionCard(emptyMap(), today) {} }, state(), emptyList(), emptyList(), emptyList(),
        {}, {}, {}, {}, {}, ThemeMode.LIGHT, AppPalette.ROYAL_NAVY, {}, {}
    )

    @Test fun home() {
        show { Home() }
        rule.onNodeWithText("Melapalayam BO inspection due in 2 days").assertIsDisplayed()
        rule.onNodeWithText("DLI 02.01.2026").assertIsDisplayed()
        save("home")
    }

    @Test fun homeDark() { show(true) { Home() }; save("home-dark") }

    @Test @Config(qualifiers = "w320dp-h2600dp-xhdpi", fontScale = 1.3f) fun homeSmallPhoneLargeText() { show { Home() }; save("home-small") }

    @Test fun inspection() {
        val done = mapOf(
            "insp2027.1" to InspectionProgramme.encode(InspectionProgramme.Record(doi = "2027-01-04", dor = "2027-01-08", irno = "IR/1")),
            "insp2027.2" to InspectionProgramme.encode(InspectionProgramme.Record(doi = "2027-01-18"))
        )
        show { InspectionProgrammeContent(done, true, LocalDate.of(2027, 2, 5), 0, {}, { _, _ -> }) }
        rule.onNodeWithText("2. Minnampalli BO").assertIsDisplayed()
        save("inspection")
    }

    @Test fun inspectionDark() { show(true) { InspectionProgrammeContent(emptyMap(), false, today, 0, {}, { _, _ -> }) }; save("inspection-dark") }

    @Test fun overseers() {
        var fix: MoVisits.Period? = null
        show { MoLandingContent(state(), today, true, {}, {}) { fix = it } }
        rule.onNodeWithText("January to June 2027 begins tomorrow.").assertIsDisplayed()
        save("overseers")
        rule.onNodeWithText("Fix the beats").performClick()
        assertEquals("2027H1", fix?.id)
    }

    @Test fun overseer() {
        var opened = 0L
        show(true) { MoOverseerContent(state(), MoBeatSeed.MO_I, today, {}, { opened = it }, {}, {}, {}) }
        rule.onNodeWithText("Beat II, 29 offices, interchanged").assertIsDisplayed()
        save("overseer-dark")
        rule.onAllNodesWithText(" BO", substring = true).onFirst().performClick()
        assertEquals(true, opened >= 100)
    }

    @Test fun overseerProgramme() {
        show { MoOverseerContent(state(), MoBeatSeed.MO_I, today, {}, {}, {}, {}, {}, startTab = 1) }
        rule.onNode(hasText("Head Quarters")).assertIsDisplayed()
        save("overseer-programme")
    }

    @Test fun fixBeats() {
        var saved: Pair<String, String>? = null
        show { Surface { FixBeatsForm(state(), MoVisits.Period(2027, 1), {}) { i, ii -> saved = i to ii } } }
        save("fix-beats")
        rule.onNodeWithText("Own beats").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(MoBeatSeed.MO_I to MoBeatSeed.MO_II, saved)
    }

    // On the larger test screens even a bare AlertDialog with a text field never settles, so this uses the default one.
    @Test @Config(qualifiers = "w320dp-h470dp-mdpi") fun programmeForm() {
        val st = state()
        var refusal: String? by mutableStateOf("No beat on that day")
        var saved = ""
        show {
            ProgrammeDialog("First Overseer A", st.programmes[0], buildBoOptions(st, today), {}, { _, _ -> refusal }) { d, beat, text -> saved = "$d $beat $text" }
        }
        rule.onNodeWithText("No beat on that day").assertExists()
        rule.onNodeWithText("Save").assertIsNotEnabled()
        refusal = null
        rule.onNodeWithText("Save").assertIsEnabled().performClick()
        val beat = st.offices.first { it.officeName == "Emur" }.beat
        assertEquals("[2026-12-31] $beat BO Visit: Emur — Annual visit", saved)
    }

    @Test fun tabs() {
        show {
            val nav = rememberNavController()
            KsdShell(nav) {
                NavHost(nav, HomeRoute) {
                    composable<HomeRoute> { TextButton({ nav.navigate(MoOverseerRoute("MO_I")) }) { Text("home screen") } }
                    composable<MoRoute> { TextButton({ nav.navigate(MoOverseerRoute("MO_II")) }) { Text("overseers screen") } }
                    composable<MoOverseerRoute> { Text("one overseer") }
                }
            }
        }
        fun tap(t: String) { rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
        fun see(t: String) { rule.onNodeWithText(t).assertIsDisplayed() }
        tap("home screen"); see("one overseer")
        tap("Home"); see("home screen")                 // the lit tab goes back to its first screen
        tap("Overseers"); see("overseers screen")
        tap("overseers screen"); see("one overseer")
        tap("Home"); see("home screen")
        tap("Overseers"); see("one overseer")           // the other tab was kept where it was
        tap("Overseers"); see("overseers screen")
    }
}
