package nl.silkepilon.windesheim.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.domain.today.TodayState

data class TodayUi(
    val loading: Boolean = true,
    val needsKey: Boolean = false,
    val state: TodayState? = null,
    val error: String? = null,
    val updatedAt: Long? = null,
    val now: Long = 0L,
)

class TodayViewModel(
    private val repo: LessonRepository,
    settingsFlow: Flow<Settings>,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val error = MutableStateFlow<String?>(null)
    private val loading = MutableStateFlow(false)
    private val tick = MutableStateFlow(clock())
    private val settings = settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private data class Base(
        val loading: Boolean,
        val needsKey: Boolean,
        val state: TodayState?,
        val error: String?,
        val now: Long,
    )

    val ui: StateFlow<TodayUi> = combine(
        combine(repo.lessons, settings, error, loading, tick) { lessons, s, err, load, now ->
            Base(
                loading = load && lessons.isEmpty(),
                needsKey = s.icalKey.isBlank(),
                state = if (lessons.isEmpty()) null else TodayPlanner.plan(lessons, now),
                error = err,
                now = now,
            )
        },
        repo.lastUpdated,
    ) { base, updatedAt ->
        TodayUi(
            loading = base.loading,
            needsKey = base.needsKey,
            state = base.state,
            error = base.error,
            updatedAt = updatedAt,
            now = base.now,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TodayUi())

    init {
        viewModelScope.launch { repo.loadCache(); refresh() }
        // Runs on Dispatchers.Default (not the test-scheduler-controlled Main dispatcher) so
        // a `while (true) { delay(...) }` ticker can't spin the virtual clock forever under
        // kotlinx-coroutines-test's runTest, which otherwise auto-advances through the delay
        // with no idle point and hangs the test process.
        viewModelScope.launch(Dispatchers.Default) { while (true) { delay(30_000); tick.value = clock() } }
    }

    fun refresh(force: Boolean = false): Job {
        val key = settings.value.icalKey
        if (key.isBlank()) return Job().apply { complete() }
        return viewModelScope.launch {
            loading.value = true
            repo.refresh(key, force).onFailure { error.value = it.message }.onSuccess { error.value = null }
            loading.value = false
            tick.value = clock()
        }
    }
}
