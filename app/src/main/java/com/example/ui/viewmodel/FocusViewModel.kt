package com.example.ui.viewmodel

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.network.AddFocusCourseRequest
import com.example.data.network.ApiFailure
import com.example.data.network.ApiResult
import com.example.data.network.FocusCourseOption
import com.example.data.network.FocusSessionDTO
import com.example.data.network.LinkedStudent
import com.example.data.network.StartFocusSessionRequest
import com.example.data.network.StudentFocusReport
import com.example.data.network.StudentLiveStatus
import com.example.data.network.UserRole
import com.example.data.repository.FamsRepository
import com.example.focus.FocusClockUtils
import com.example.focus.FocusSyncBus
import com.example.focus.FocusSyncEvent
import com.example.focus.FocusTimerService
import com.example.ui.util.ApiErrorFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class FocusUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val students: List<LinkedStudent> = emptyList(),
    val liveStatuses: List<StudentLiveStatus> = emptyList(),
    val selectedStudentId: String? = null,
    val report: StudentFocusReport? = null,
    val selectedCourseCode: String? = null,
    val displayElapsedSeconds: Int = 0,
    val nextCheckinInSeconds: Int? = null,
    val checkinDeadlineInSeconds: Int? = null,
    val capInSeconds: Int? = null,
    val isActionInFlight: Boolean = false,
    val error: String? = null,
    val actionMessage: String? = null,
    val showAddCourseDialog: Boolean = false,
    val addCourseError: String? = null,
    val showGoalsDialog: Boolean = false,
    val goalsError: String? = null,
    val sessionToDelete: FocusSessionDTO? = null,
)

class FocusViewModel(
    private val role: UserRole?,
    private val appContext: Context,
    private val repository: FamsRepository,
    private val onSessionExpired: () -> Unit,
    private val onPasswordChangeRequired: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private var syncedAtMonotonicMs: Long = 0L
    private var serverOffsetMs: Long = 0L
    private var lastReconcileMonoMs: Long = 0L
    private var tickJob: Job? = null

    init {
        load(isRefresh = false)
        observeNotificationServiceEvents()
    }

    private fun observeNotificationServiceEvents() {
        if (role != UserRole.STUDENT) return
        viewModelScope.launch {
            FocusSyncBus.events.collect { event ->
                when (event) {
                    is FocusSyncEvent.SessionUpdated -> {
                        val updated = event.session
                        _uiState.update { state ->
                            val nextReport = state.report?.copy(activeSession = updated)
                            state.copy(
                                report = nextReport,
                                displayElapsedSeconds = updated?.liveElapsedSeconds ?: 0,
                            )
                        }
                        syncedAtMonotonicMs = SystemClock.elapsedRealtime()
                        restartTickerIfNeeded()
                    }
                    is FocusSyncEvent.RefreshRequested -> {
                        if (!event.notice.isNullOrBlank()) {
                            _uiState.update { it.copy(actionMessage = event.notice) }
                        }
                        load(isRefresh = true, quiet = true)
                    }
                    is FocusSyncEvent.SessionExpired -> onSessionExpired()
                }
            }
        }
    }

    fun load(
        studentId: String? = _uiState.value.selectedStudentId,
        isRefresh: Boolean = true,
        quiet: Boolean = false,
    ) {
        viewModelScope.launch {
            if (!quiet) {
                _uiState.update { state ->
                    if (isRefresh && state.report != null) {
                        state.copy(isRefreshing = true, error = null)
                    } else {
                        state.copy(isLoading = true, error = null)
                    }
                }
            }

            when (val res = repository.getFocusReport(studentId = studentId)) {
                is ApiResult.Success -> {
                    val payload = res.data
                    val fetched = payload.data
                    val nowMono = SystemClock.elapsedRealtime()
                    val nowWall = System.currentTimeMillis()
                    syncedAtMonotonicMs = nowMono
                    lastReconcileMonoMs = nowMono
                    FocusClockUtils.parseIsoMs(fetched?.serverNow)?.let { serverMs ->
                        serverOffsetMs = serverMs - nowWall
                    }

                    val active = fetched?.activeSession
                    val defaultCourseCode = _uiState.value.selectedCourseCode
                        ?.takeIf { code -> fetched?.courses?.any { it.courseCode == code } == true }
                        ?: active?.courseCode
                        ?: fetched?.courses?.firstOrNull()?.courseCode

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            students = payload.students,
                            liveStatuses = payload.liveStatuses,
                            selectedStudentId = studentId ?: payload.students.firstOrNull()?.id,
                            report = fetched,
                            selectedCourseCode = defaultCourseCode,
                            displayElapsedSeconds = active?.liveElapsedSeconds ?: 0,
                            nextCheckinInSeconds = FocusClockUtils.secondsUntilServerTimestamp(
                                active?.nextCheckinAt,
                                serverOffsetMs,
                                nowWall,
                            ),
                            checkinDeadlineInSeconds = FocusClockUtils.secondsUntilServerTimestamp(
                                active?.checkinDeadlineAt,
                                serverOffsetMs,
                                nowWall,
                            ),
                            capInSeconds = FocusClockUtils.secondsUntilServerTimestamp(
                                active?.capAt,
                                serverOffsetMs,
                                nowWall,
                            ),
                            error = null,
                        )
                    }

                    if (role == UserRole.STUDENT) {
                        FocusTimerService.syncSession(appContext, active, fetched?.serverNow)
                    }
                    restartTickerIfNeeded()
                }

                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = if (quiet) state.error else ApiErrorFormatter.format(res.failure),
                        )
                    }
                }
            }
        }
    }

    fun syncForegroundServiceIfNeeded() {
        if (role != UserRole.STUDENT) return
        val report = _uiState.value.report ?: return
        FocusTimerService.syncSession(appContext, report.activeSession, report.serverNow)
    }

    fun selectStudent(studentId: String) {
        _uiState.update { it.copy(selectedStudentId = studentId) }
        load(studentId = studentId, isRefresh = false)
    }

    fun selectCourse(courseCode: String) {
        _uiState.update { it.copy(selectedCourseCode = courseCode, error = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, actionMessage = null) }
    }

    fun openAddCourseDialog() {
        _uiState.update { it.copy(showAddCourseDialog = true, addCourseError = null) }
    }

    fun dismissAddCourseDialog() {
        _uiState.update { it.copy(showAddCourseDialog = false, addCourseError = null) }
    }

    fun openGoalsDialog() {
        _uiState.update { it.copy(showGoalsDialog = true, goalsError = null) }
    }

    fun dismissGoalsDialog() {
        _uiState.update { it.copy(showGoalsDialog = false, goalsError = null) }
    }

    fun requestDeleteSession(session: FocusSessionDTO) {
        _uiState.update { it.copy(sessionToDelete = session) }
    }

    fun dismissDeleteSession() {
        _uiState.update { it.copy(sessionToDelete = null) }
    }

    fun startSelectedCourse() {
        if (role != UserRole.STUDENT) return
        val state = _uiState.value
        val course: FocusCourseOption = state.report?.courses?.firstOrNull {
            it.courseCode == state.selectedCourseCode
        } ?: run {
            _uiState.update { it.copy(error = "Select or add a course first.") }
            return
        }
        if (state.isActionInFlight) return

        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, error = null, actionMessage = null) }
            val req = StartFocusSessionRequest(
                courseCode = course.courseCode,
                courseName = course.courseName,
                creditValue = course.creditValue,
                source = course.source,
            )
            when (val res = repository.startFocusSession(req)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isActionInFlight = false, actionMessage = "Started ${course.courseCode}.") }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, error = ApiErrorFormatter.format(res.failure)) }
                    load(isRefresh = true, quiet = true)
                }
            }
        }
    }

    fun pauseActiveSession() {
        val session = _uiState.value.report?.activeSession ?: return
        if (role != UserRole.STUDENT || _uiState.value.isActionInFlight) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, error = null, actionMessage = null) }
            when (val res = repository.pauseFocusSession(session.id)) {
                is ApiResult.Success -> {
                    val msg = when (res.data.autoEvent) {
                        "auto_3h" -> "Session reached the 3-hour limit and stopped automatically."
                        "checkin_timeout" -> "Paused automatically because the 45-min check-in timed out."
                        else -> "Session paused."
                    }
                    _uiState.update { it.copy(isActionInFlight = false, actionMessage = msg) }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun resumeActiveSession() {
        val session = _uiState.value.report?.activeSession ?: return
        if (role != UserRole.STUDENT || _uiState.value.isActionInFlight) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, error = null, actionMessage = null) }
            when (val res = repository.resumeFocusSession(session.id)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isActionInFlight = false, actionMessage = "Session resumed.") }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun confirmStillStudying() {
        val session = _uiState.value.report?.activeSession ?: return
        if (role != UserRole.STUDENT || _uiState.value.isActionInFlight) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, error = null, actionMessage = null) }
            when (val res = repository.confirmFocusCheckin(session.id)) {
                is ApiResult.Success -> {
                    val msg = if (res.data.timedOut) {
                        "Check-in expired; session was paused at the 45-minute prompt."
                    } else {
                        "Check-in confirmed. Keep going!"
                    }
                    _uiState.update { it.copy(isActionInFlight = false, actionMessage = msg) }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun stopActiveSession() {
        val session = _uiState.value.report?.activeSession ?: return
        if (role != UserRole.STUDENT || _uiState.value.isActionInFlight) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, error = null, actionMessage = null) }
            when (val res = repository.stopFocusSession(session.id)) {
                is ApiResult.Success -> {
                    val msg = if (res.data.autoStopped) {
                        "Session automatically stopped at the 3-hour cap."
                    } else {
                        "Session stopped and saved."
                    }
                    _uiState.update { it.copy(isActionInFlight = false, actionMessage = msg) }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun confirmDeleteSession() {
        val target = _uiState.value.sessionToDelete ?: return
        if (role != UserRole.STUDENT || _uiState.value.isActionInFlight) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, sessionToDelete = null, error = null) }
            when (val res = repository.deleteFocusSession(target.id)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isActionInFlight = false, actionMessage = "Deleted ${target.courseCode} session.") }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun addCustomCourse(code: String, name: String, creditsText: String) {
        if (role != UserRole.STUDENT) return
        val cleanCode = code.trim().uppercase()
        val cleanName = name.trim()
        val credits = creditsText.trim().toDoubleOrNull() ?: 0.0
        if (cleanCode.isEmpty() || cleanName.isEmpty()) {
            _uiState.update { it.copy(addCourseError = "Course code and name are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, addCourseError = null) }
            val req = AddFocusCourseRequest(
                courseCode = cleanCode,
                courseName = cleanName,
                creditValue = credits.coerceIn(0.0, 50.0),
            )
            when (val res = repository.addFocusCourse(req)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isActionInFlight = false,
                            showAddCourseDialog = false,
                            selectedCourseCode = res.data.course.courseCode,
                            actionMessage = "Added ${res.data.course.courseCode}.",
                        )
                    }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, addCourseError = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun toggleCourseExcluded(courseCode: String, excluded: Boolean) {
        if (role != UserRole.STUDENT || _uiState.value.isActionInFlight) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, error = null) }
            when (val res = repository.setFocusCourseExcluded(courseCode, excluded)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isActionInFlight = false,
                            actionMessage = if (res.data.excluded) "${res.data.courseCode} excluded from suggestions."
                            else "${res.data.courseCode} included in suggestions.",
                        )
                    }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, error = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    fun saveGoals(dailyMinutesText: String, weeklyMinutesText: String) {
        if (role != UserRole.STUDENT) return
        val daily = dailyMinutesText.trim().toIntOrNull()
        val weekly = weeklyMinutesText.trim().toIntOrNull()
        if (daily == null || daily !in 10..720) {
            _uiState.update { it.copy(goalsError = "Daily target must be between 10 and 720 minutes.") }
            return
        }
        if (weekly == null || weekly !in 30..5040) {
            _uiState.update { it.copy(goalsError = "Weekly target must be between 30 and 5040 minutes.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionInFlight = true, goalsError = null) }
            when (val res = repository.updateFocusGoals(daily, weekly)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isActionInFlight = false,
                            showGoalsDialog = false,
                            actionMessage = "Study targets updated.",
                        )
                    }
                    load(isRefresh = true, quiet = true)
                }
                is ApiResult.Error -> {
                    if (checkAuthGate(res.failure)) return@launch
                    _uiState.update { it.copy(isActionInFlight = false, goalsError = ApiErrorFormatter.format(res.failure)) }
                }
            }
        }
    }

    private fun restartTickerIfNeeded() {
        tickJob?.cancel()
        val active = _uiState.value.report?.activeSession
        if (active == null || active.status != "running") return

        tickJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val current = _uiState.value.report?.activeSession ?: break
                if (current.status != "running") break

                val nowMono = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                val elapsed = FocusClockUtils.computeLiveElapsedSeconds(current, syncedAtMonotonicMs, nowMono)
                val nextCheckin = FocusClockUtils.secondsUntilServerTimestamp(current.nextCheckinAt, serverOffsetMs, nowWall)
                val deadline = FocusClockUtils.secondsUntilServerTimestamp(current.checkinDeadlineAt, serverOffsetMs, nowWall)
                val cap = FocusClockUtils.secondsUntilServerTimestamp(current.capAt, serverOffsetMs, nowWall)

                _uiState.update {
                    it.copy(
                        displayElapsedSeconds = elapsed,
                        nextCheckinInSeconds = nextCheckin,
                        checkinDeadlineInSeconds = deadline,
                        capInSeconds = cap,
                    )
                }

                val crossedCheckin = !current.checkinPending && nextCheckin == 0 && current.nextCheckinAt != null
                val crossedDeadline = current.checkinPending && deadline == 0 && current.checkinDeadlineAt != null
                val crossedCap = cap == 0 && current.capAt != null
                val periodicDue = (nowMono - lastReconcileMonoMs) >= 60_000L

                if (crossedCheckin || crossedDeadline || crossedCap || periodicDue) {
                    lastReconcileMonoMs = nowMono
                    load(isRefresh = true, quiet = true)
                }
            }
        }
    }

    private fun checkAuthGate(failure: ApiFailure): Boolean = when (failure) {
        is ApiFailure.Unauthorized -> {
            FocusTimerService.stop(appContext)
            onSessionExpired()
            true
        }
        is ApiFailure.PasswordChangeRequired -> {
            onPasswordChangeRequired()
            true
        }
        else -> false
    }

    override fun onCleared() {
        tickJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val role: UserRole?,
        private val appContext: Context,
        private val repository: FamsRepository,
        private val onSessionExpired: () -> Unit,
        private val onPasswordChangeRequired: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FocusViewModel(role, appContext.applicationContext, repository, onSessionExpired, onPasswordChangeRequired) as T
    }
}
