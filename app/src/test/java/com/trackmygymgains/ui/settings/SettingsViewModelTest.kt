package com.trackmygymgains.ui.settings

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.trackmygymgains.data.db.AppDatabase
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.settings.InMemoryThemeStore
import com.trackmygymgains.data.settings.ThemeMode
import com.trackmygymgains.testing.REFERENCE_SHEET_NAME
import com.trackmygymgains.testing.referencePlanExpected
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    private val importedAt = Instant.parse("2026-12-03T10:00:00Z")
    private val themeStore = InMemoryThemeStore()
    private lateinit var db: AppDatabase
    private lateinit var repo: PlanRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PlanRepository(db, Clock.fixed(importedAt, ZoneOffset.UTC))
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun themeChoiceIsWrittenToTheStore() {
        val vm = SettingsViewModel(themeStore, repo)
        assertEquals(ThemeMode.SYSTEM, vm.themeMode.value)

        vm.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, themeStore.mode.value)
        assertEquals(ThemeMode.DARK, vm.themeMode.value)
    }

    @Test
    fun activePlanIsNullUntilOneIsImported() = runTest {
        val vm = SettingsViewModel(themeStore, repo)
        assertNull(vm.activePlan.value)

        repo.importPlan(ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()), "scheda.xlsx")

        assertEquals(
            ActivePlanInfo(REFERENCE_SHEET_NAME, importedAt.toEpochMilli()),
            vm.activePlan.filterNotNull().first(),
        )
    }
}
