package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.network.CourseFocusAggregation
import com.example.data.network.CourseStudySuggestion
import com.example.data.network.FocusCourseOption
import com.example.data.network.FocusGoals
import com.example.data.network.FocusPeriodTotals
import com.example.data.network.FocusSessionDTO
import com.example.data.network.FocusSuggestionSummary
import com.example.data.network.StudentFocusReport
import com.example.data.network.UserRole
import com.example.ui.screens.FocusScreen
import com.example.ui.theme.FamsTheme
import com.example.ui.viewmodel.FocusUiState
import com.example.ui.viewmodel.FocusViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h2400dp-xhdpi")
class FocusScreenRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `student focus screen renders active session with overlapping course codes across sections`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context)
        val viewModel = FocusViewModel(
            role = UserRole.STUDENT,
            appContext = context,
            repository = container.repository,
            onSessionExpired = {},
            onPasswordChangeRequired = {},
        )

        val activeSession = FocusSessionDTO(
            id = "sess-1",
            studentId = "stu-1",
            courseCode = "CSC101",
            courseName = "Intro to Computer Science",
            status = "running",
            startedAt = "2026-12-28T10:00:00Z",
            liveElapsedSeconds = 125,
            checkinPending = true,
            nextCheckinAt = "2026-12-28T10:45:00Z",
            checkinDeadlineAt = "2026-12-28T10:50:00Z",
            capAt = "2026-12-28T13:00:00Z",
        )

        val report = StudentFocusReport(
            studentId = "stu-1",
            timezone = "Africa/Douala",
            serverNow = "2026-12-28T10:02:05Z",
            goals = FocusGoals(dailyTargetMinutes = 60, weeklyTargetMinutes = 420),
            activeSession = activeSession,
            courses = listOf(
                FocusCourseOption(
                    courseCode = "CSC101",
                    courseName = "Intro to Computer Science",
                    creditValue = 3.0,
                    source = "result",
                ),
            ),
            report = FocusPeriodTotals(
                todaySeconds = 125,
                weekSeconds = 125,
                monthSeconds = 125,
                dayLabel = "Today",
                weekLabel = "This week",
                monthLabel = "This month",
                courses = listOf(
                    CourseFocusAggregation(
                        courseCode = "CSC101",
                        courseName = "Intro to Computer Science",
                        todaySeconds = 125,
                        weekSeconds = 125,
                        monthSeconds = 125,
                        sessionCount = 1,
                    ),
                ),
            ),
            suggestions = listOf(
                CourseStudySuggestion(
                    courseCode = "CSC101",
                    courseName = "Intro to Computer Science",
                    creditValue = 3.0,
                    grade = "C",
                    suggestedHours = 3.5,
                    currentWeekHours = 0.0,
                    isWeak = true,
                    reason = "Needs extra review",
                ),
            ),
            suggestionSummary = FocusSuggestionSummary(
                rawTotalHours = 3.5,
                totalSuggestedHours = 3.5,
                targetWeeklyHours = 7.0,
                maxWeeklyHours = 21.0,
            ),
            recentSessions = listOf(
                FocusSessionDTO(
                    id = "CSC101",
                    studentId = "stu-1",
                    courseCode = "CSC101",
                    courseName = "Intro to Computer Science",
                    status = "completed",
                    startedAt = "2026-12-27T10:00:00Z",
                    durationSeconds = 1800,
                ),
            ),
        )

        val state = FocusUiState(
            isLoading = false,
            report = report,
            selectedCourseCode = "CSC101",
            displayElapsedSeconds = 125,
            nextCheckinInSeconds = 2575,
            checkinDeadlineInSeconds = 2875,
            capInSeconds = 10675,
        )

        composeTestRule.setContent {
            FamsTheme {
                FocusScreen(
                    role = UserRole.STUDENT,
                    uiState = state,
                    viewModel = viewModel,
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("focus_active_timer_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("focus_elapsed_clock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("focus_checkin_card").assertIsDisplayed()
    }
}
