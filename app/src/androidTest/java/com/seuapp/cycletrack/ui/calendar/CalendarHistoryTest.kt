package com.seuapp.cycletrack.ui.calendar

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.auth.FirebaseAuth
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.data.local.realm.dao.ClinicalProfileDao
import com.seuapp.cycletrack.data.local.realm.dao.CycleDao
import com.seuapp.cycletrack.data.local.realm.dao.MedicationDao
import com.seuapp.cycletrack.data.local.realm.dao.PregnancyDao
import com.seuapp.cycletrack.data.repository.ClinicalRepositoryImpl
import com.seuapp.cycletrack.data.repository.CycleRepositoryImpl
import com.seuapp.cycletrack.data.repository.PregnancyRepositoryImpl
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.usecase.PeriodRegistration
import com.seuapp.cycletrack.presentation.ui.calendar.CalendarScreen
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackTheme
import com.seuapp.cycletrack.presentation.viewmodel.HomeViewModel
import com.seuapp.cycletrack.reminders.CycleReminderManager
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates
import io.realm.Realm
import io.realm.RealmConfiguration
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarHistoryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = CycleRepositoryImpl(CycleDao())
    private var originalConfiguration: RealmConfiguration? = null
    private lateinit var testConfiguration: RealmConfiguration

    @Before
    fun isolateDatabase() {
        Realm.init(context)
        originalConfiguration = Realm.getDefaultConfiguration()
        testConfiguration = RealmConfiguration.Builder()
            .directory(context.cacheDir)
            .name("calendar-test-" + UUID.randomUUID() + ".realm")
            .build()
        Realm.setDefaultConfiguration(testConfiguration)
    }

    @After
    fun restoreDatabase() {
        val original = originalConfiguration
        if (original == null) Realm.removeDefaultConfiguration() else Realm.setDefaultConfiguration(original)
        Realm.deleteRealm(testConfiguration)
    }

    @Test
    fun concurrentBackfillWritesEachStartOnceAndUpdatesTheNearestNeighbor() = runBlocking {
        val start = LocalDate.now().minusDays(90)
        val previous = Cycle.createManual("history-user", start, 5, 60)
        val next = Cycle.createManual("history-user", start.plusDays(60), 5)
        repository.upsertCycles(listOf(previous, next))
        val date = start.plusDays(28)

        val first = async { repository.recordPeriodStart("history-user", date) }
        val second = async { repository.recordPeriodStart("history-user", date) }
        assertEquals(
            setOf(PeriodRegistration.HISTORICAL, PeriodRegistration.ALREADY_RECORDED),
            setOf(first.await(), second.await()),
        )
        val history = repository.getCyclesInRange("history-user", start.toEpochDay(), next.startDate.toEpochDay())
        assertEquals(listOf(next.startDate, date, previous.startDate), history.map { it.startDate })
        assertEquals(listOf(28, 32), history.takeLast(2).reversed().map { it.cycleLength })
    }

    @Test
    fun selectedDayOpensTheLogForThatDate() {
        val today = LocalDate.now()
        val session = UserSession(FirebaseAuth.getInstance())
        val pregnancy = PregnancyRepositoryImpl(PregnancyDao())
        val reminders = CycleReminderManager(
            context, ClinicalRepositoryImpl(ClinicalProfileDao(), MedicationDao()), session, repository, pregnancy,
        )
        val viewModel = HomeViewModel(repository, pregnancy, session, reminders)
        var selectedDate: LocalDate? = null
        val language = AppLanguage.current(compose.activity)
        compose.setContent {
            CycleTrackTheme {
                CalendarScreen(viewModel = viewModel, onLogDate = { selectedDate = it })
            }
        }

        compose.onNodeWithContentDescription(LocalizedDates.formatLongWithYear(today, language)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.calendar_log_date)).performClick()
        compose.runOnIdle { assertEquals(today, selectedDate) }
    }
}
