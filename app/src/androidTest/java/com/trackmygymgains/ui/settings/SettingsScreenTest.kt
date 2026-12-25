package com.trackmygymgains.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trackmygymgains.R
import com.trackmygymgains.data.settings.ThemeMode
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun str(id: Int, vararg args: Any) = context.getString(id, *args)

    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var imports = 0

    private fun show(plan: ActivePlanInfo? = null) {
        rule.setContent {
            TrackMyGymGainsTheme {
                SettingsScreen(
                    themeMode = themeMode,
                    plan = plan,
                    version = "1.2.3",
                    onThemeChange = { themeMode = it },
                    onImport = { imports++ },
                )
            }
        }
    }

    @Test
    fun withoutPlanOffersTheImport() {
        show()

        rule.onNodeWithTag(SettingsTags.PLAN).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.settings_import)).assertIsDisplayed()
        rule.onNodeWithTag(SettingsTags.IMPORT).performClick()
        assertEquals(1, imports)
    }

    @Test
    fun withPlanShowsNameAndImportDate() {
        val importedAt = LocalDate.of(2026, 12, 3).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()
        show(ActivePlanInfo("Scheda di prova", importedAt.toEpochMilli()))

        rule.onNodeWithText("Scheda di prova").assertIsDisplayed()
        rule.onNodeWithText(str(R.string.settings_plan_imported, "3 dic 2026")).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.settings_import_new)).assertIsDisplayed()
    }

    @Test
    fun themeChoiceIsASingleSelection() {
        show()

        rule.onNodeWithTag(SettingsTags.theme(ThemeMode.SYSTEM)).assertIsSelected()
        for (mode in listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM)) {
            rule.onNodeWithTag(SettingsTags.theme(mode)).performScrollTo().performClick()
            assertEquals(mode, themeMode)
            ThemeMode.entries.forEach {
                val card = rule.onNodeWithTag(SettingsTags.theme(it))
                if (it == mode) card.assertIsSelected() else card.assertIsNotSelected()
            }
        }
    }

    @Test
    fun showsTheAppVersion() {
        show()

        rule.onNodeWithText("1.2.3").performScrollTo().assertIsDisplayed()
    }
}
