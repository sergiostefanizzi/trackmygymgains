package com.trackmygymgains

import android.Manifest
import android.app.Application
import android.content.Context
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.data.settings.ThemeMode
import com.trackmygymgains.testing.InMemoryContainerRule
import com.trackmygymgains.testing.REFERENCE_SHEET_NAME
import com.trackmygymgains.testing.referencePlanExpected
import com.trackmygymgains.ui.common.NoPlanTags
import com.trackmygymgains.ui.day.DayDetailTags
import com.trackmygymgains.ui.history.HistoryTags
import com.trackmygymgains.ui.importplan.ImportTags
import com.trackmygymgains.ui.navigation.BottomBarTags
import com.trackmygymgains.ui.settings.SettingsTags
import com.trackmygymgains.ui.theme.DarkColorScheme
import com.trackmygymgains.ui.theme.LightColorScheme
import com.trackmygymgains.ui.workout.WorkoutTabTags
import com.trackmygymgains.ui.workout.WorkoutTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import android.app.Activity
import android.content.Intent
import android.net.Uri
import org.robolectric.Robolectric
import com.trackmygymgains.data.file.FakeDocProvider
import com.trackmygymgains.testing.referenceSheetXlsx
import com.trackmygymgains.ui.summary.SummaryTags
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToIndex
import org.junit.Assert.assertTrue

private const val FILES_AUTHORITY = "com.trackmygymgains.test.import"

@RunWith(AndroidJUnit4::class)
class MainActivityRobolectricTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val containerRule = InMemoryContainerRule()
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(containerRule).around(composeRule)

    @Test
    fun withoutPlanShowsEmptyStateOnThePlanSection() {
        waitForTag(NoPlanTags.IMPORT)
        composeRule.onNodeWithText(context.getString(R.string.no_plan_text)).assertIsDisplayed()
        composeRule.onNodeWithTag(BottomBarTags.PLAN).assertIsSelected()
    }

    @Test
    fun emptyStatesOpenImportInTheSettingsSection() {
        for (section in listOf(BottomBarTags.PLAN, BottomBarTags.WORKOUT)) {
            waitForTag(BottomBarTags.PLAN)
            composeRule.onNodeWithTag(section).performClick()
            waitForTag(NoPlanTags.IMPORT)
            composeRule.onNodeWithTag(NoPlanTags.IMPORT).performClick()

            waitForTag(ImportTags.PICK_FILE)
            composeRule.onNodeWithTag(BottomBarTags.SETTINGS).assertIsSelected()
            // The settings root is beneath the import screen.
            composeRule.onNodeWithTag(BottomBarTags.SETTINGS).performClick()
            waitForTag(SettingsTags.IMPORT)
        }
    }

    @Test
    fun importShowsTheResultOnceAboveTheBottomBar() {
        importReferenceSheet()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(importedMessage()).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onAllNodes(importedMessage()).assertCountEquals(1)
        composeRule.onNodeWithTag(BottomBarTags.PLAN).assertIsSelected()
        val snackbar = composeRule.onNode(importedMessage()).assertIsDisplayed().getUnclippedBoundsInRoot()
        val bar = composeRule.onNodeWithTag(BottomBarTags.PLAN).getUnclippedBoundsInRoot()
        assertTrue(snackbar.bottom <= bar.top)
        FakeDocProvider.docs = emptyMap()
    }

    @Test
    fun importedMessageIsDismissedWhenADayOpens() {
        importReferenceSheet()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(importedMessage()).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText(referencePlanExpected.first().name).performClick()
        waitForTag(DayDetailTags.START)
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(importedMessage()).fetchSemanticsNodes().isEmpty() }
        FakeDocProvider.docs = emptyMap()
    }

    @Test
    fun themeChoiceAppliesAtOnce() {
        waitForTag(BottomBarTags.SETTINGS)
        composeRule.onNodeWithTag(BottomBarTags.SETTINGS).performClick()
        waitForTag(SettingsTags.IMPORT)

        for ((mode, scheme) in listOf(ThemeMode.DARK to DarkColorScheme, ThemeMode.LIGHT to LightColorScheme)) {
            composeRule.onNodeWithTag(SettingsTags.theme(mode)).performScrollTo().performClick()
            composeRule.onNodeWithTag(SettingsTags.theme(mode)).assertIsSelected()
            composeRule.runOnIdle {
                val background = composeRule.activity.window.decorView.background as ColorDrawable
                assertEquals(scheme.background.toArgb(), background.color)
            }
            assertEquals(mode, containerRule.container!!.themeStore.mode.value)
        }
    }

    private fun importReferenceSheet() {
        Robolectric.setupContentProvider(FakeDocProvider::class.java, FILES_AUTHORITY)
        FakeDocProvider.docs = mapOf("a" to FakeDocProvider.Doc("scheda.xlsx", referenceSheetXlsx(), virtual = false))
        waitForTag(NoPlanTags.IMPORT)
        composeRule.onNodeWithTag(NoPlanTags.IMPORT).performClick()
        waitForTag(ImportTags.PICK_FILE)
        composeRule.onNodeWithTag(ImportTags.PICK_FILE).performClick()
        composeRule.runOnUiThread {
            val shadow = shadowOf(composeRule.activity)
            shadow.receiveResult(
                shadow.nextStartedActivityForResult.intent,
                Activity.RESULT_OK,
                Intent().setData(Uri.parse("content://$FILES_AUTHORITY/doc/a")),
            )
        }
        waitForTag(ImportTags.CONFIRM)
        composeRule.onNodeWithTag(ImportTags.CONFIRM).performClick()
    }

    private fun importedMessage() = hasText("Scheda importata", substring = true)

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }
}

@RunWith(AndroidJUnit4::class)
class MainActivityWithPlanRobolectricTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val containerRule = InMemoryContainerRule(
        ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()),
    )
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(containerRule).around(composeRule)

    @Test
    fun withPlanShowsHomeWithDays() {
        val first = referencePlanExpected.first()
        waitForDays()
        composeRule.onNodeWithText(first.name, useUnmergedTree = true).assertIsDisplayed()
        val exercises =
            context.resources.getQuantityString(R.plurals.exercises_count, first.exercises.size, first.exercises.size)
        val sets = context.getString(R.string.exercise_sets_only, first.exercises.sumOf { it.sets })
        composeRule
            .onNodeWithText(context.getString(R.string.workout_day_counts, exercises, sets), useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText(first.exercises.first().name, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun allFourSectionsAreReachable() {
        waitForDays()
        composeRule.onNodeWithTag(BottomBarTags.WORKOUT).performClick()
        waitForTag(WorkoutTabTags.DAY_LIST)
        composeRule.onNodeWithTag(BottomBarTags.HISTORY).performClick()
        waitForTag(HistoryTags.EMPTY)
        composeRule.onNodeWithTag(BottomBarTags.SETTINGS).performClick()
        waitForTag(SettingsTags.IMPORT)
        composeRule.onNodeWithTag(BottomBarTags.PLAN).performClick()
        waitForDays()
        composeRule.onNodeWithTag(BottomBarTags.PLAN).assertIsSelected()
    }

    private fun waitForDays() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("FULL BODY 1")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }
}

@RunWith(AndroidJUnit4::class)
class MainActivityWithOpenSessionRobolectricTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val containerRule = InMemoryContainerRule(
        ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()),
        seedOpenSession = true,
    )
    private val notificationPermission = object : ExternalResource() {
        override fun before() {
            shadowOf(ApplicationProvider.getApplicationContext<Application>())
                .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(containerRule).around(notificationPermission).around(composeRule)

    @Test
    fun startsOnTheWorkoutSection() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(WorkoutTags.MENU)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(BottomBarTags.WORKOUT).assertIsSelected()
        composeRule.onNodeWithText("PULL UP").assertIsDisplayed()
    }

    @Test
    fun cancellingShowsTheDayChooserWithoutNotFound() {
        waitForTag(WorkoutTags.MENU)
        composeRule.onNodeWithTag(WorkoutTags.MENU).performClick()
        composeRule.onNodeWithTag(WorkoutTags.CANCEL_SESSION).performClick()
        composeRule.onNodeWithTag(WorkoutTags.CANCEL_CONFIRM).performClick()

        waitForTag(WorkoutTabTags.DAY_LIST)
        composeRule.onNodeWithText(context.getString(R.string.workout_not_found)).assertDoesNotExist()
        composeRule.onAllNodesWithText(context.getString(R.string.workout_never_done)).onFirst().assertIsDisplayed()
    }

    @Test
    fun summaryAfterAWorkoutClosesBackToTheDayChooser() {
        waitForTag(WorkoutTags.MENU)
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToIndex(referencePlanExpected.first().exercises.size)
        composeRule.onNodeWithTag(WorkoutTags.FINISH).performClick()
        composeRule.onNodeWithTag(WorkoutTags.FINISH_CONFIRM).performClick()

        waitForTag(SummaryTags.DURATION)
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToIndex(referencePlanExpected.first().exercises.size + 1)
        composeRule.onNodeWithText("Fine").assertIsDisplayed().performClick()
        waitForTag(WorkoutTabTags.DAY_LIST)
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }
}
