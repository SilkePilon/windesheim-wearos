package nl.silkepilon.windesheim.ui.today

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.settings.Settings
import org.junit.*
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()
    private val now = LocalDateTime.parse("2026-09-23T14:07").atZone(ZoneId.of("Europe/Amsterdam")).toInstant().toEpochMilli()

    @Before fun setMain() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun resetMain() { Dispatchers.resetMain() }

    @Test fun `without key ui asks for key`() = runTest {
        val vm = TodayViewModel(LessonRepository({ ics }, tmp.newFile()), MutableStateFlow(Settings()), clock = { now })
        assertThat(vm.ui.value.needsKey).isTrue()
    }

    @Test fun `with key ui exposes today state`() = runTest {
        val vm = TodayViewModel(LessonRepository({ ics }, tmp.newFile()), MutableStateFlow(Settings(icalKey = "k")), clock = { now })
        vm.refresh().join()
        // refresh()'s Job only covers the network/cache work (LessonRepository.refresh); the
        // `ui` StateFlow is a sibling coroutine (combine().stateIn() on viewModelScope) that
        // reacts to that work's result, so it can still be mid-propagation the instant the Job
        // completes. Suspend on the flow itself (no sleep, no fixed poll interval) until it
        // reflects the finished refresh.
        val state = vm.ui.first { !it.loading }
        assertThat(state.state?.minutesToNext).isEqualTo(23)
        assertThat(state.needsKey).isFalse()
    }
}
