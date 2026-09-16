package nl.silkepilon.windesheim.ui.today

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
        vm.refresh()
        // LessonRepository.refresh() hops onto a real Dispatchers.IO thread to write the cache
        // file, and TodayViewModel.refresh() is fire-and-forget (launched on viewModelScope), so
        // the coroutine that updates `ui` finishes on a real background thread after this call
        // returns. UnconfinedTestDispatcher only makes *virtual*-dispatcher work run inline; it
        // can't make a real thread hop synchronous. Poll with a small real sleep for the async
        // update instead of asserting immediately.
        var tries = 0
        while (vm.ui.value.state == null && tries++ < 200) Thread.sleep(5)
        assertThat(vm.ui.value.state?.minutesToNext).isEqualTo(23)
        assertThat(vm.ui.value.needsKey).isFalse()
    }
}
