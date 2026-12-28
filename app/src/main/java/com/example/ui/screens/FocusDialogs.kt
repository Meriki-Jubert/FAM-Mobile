package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.network.FocusGoals
import com.example.data.network.FocusSessionDTO
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.FamsTextField
import com.example.ui.theme.FamsTheme
import com.example.ui.util.FormatUtils

@Composable
fun AddFocusCourseDialog(
    isSaving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (code: String, name: String, credits: String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var credits by remember { mutableStateOf("3") }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = FamsTheme.colors.surface,
        title = { Text("Add custom course", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!error.isNullOrBlank()) {
                    FamsAlertBanner(tone = AlertTone.ERROR, message = error)
                }
                FamsTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = "Course code",
                    placeholder = "e.g. CSC305",
                    imeAction = ImeAction.Next,
                    modifier = Modifier.testTag("focus_add_course_code"),
                )
                FamsTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Course name",
                    placeholder = "e.g. Operating Systems",
                    imeAction = ImeAction.Next,
                    modifier = Modifier.testTag("focus_add_course_name"),
                )
                FamsTextField(
                    value = credits,
                    onValueChange = { credits = it },
                    label = "Credit value",
                    placeholder = "e.g. 3",
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.testTag("focus_add_course_credits"),
                )
            }
        },
        confirmButton = {
            FamsPrimaryButton(
                text = if (isSaving) "Adding…" else "Add course",
                loading = isSaving,
                onClick = { onSave(code, name, credits) },
                modifier = Modifier.testTag("focus_add_course_submit"),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun EditFocusGoalsDialog(
    current: FocusGoals,
    isSaving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (dailyMinutes: String, weeklyMinutes: String) -> Unit,
) {
    var daily by remember(current.dailyTargetMinutes) { mutableStateOf(current.dailyTargetMinutes.toString()) }
    var weekly by remember(current.weeklyTargetMinutes) { mutableStateOf(current.weeklyTargetMinutes.toString()) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = FamsTheme.colors.surface,
        title = { Text("Study targets", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set your daily (10–720 min) and weekly (30–5040 min) study targets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FamsTheme.colors.textSecondary,
                )
                if (!error.isNullOrBlank()) {
                    FamsAlertBanner(tone = AlertTone.ERROR, message = error)
                }
                FamsTextField(
                    value = daily,
                    onValueChange = { daily = it },
                    label = "Daily target (minutes)",
                    placeholder = "60",
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.testTag("focus_goals_daily_input"),
                )
                FamsTextField(
                    value = weekly,
                    onValueChange = { weekly = it },
                    label = "Weekly target (minutes)",
                    placeholder = "420",
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.testTag("focus_goals_weekly_input"),
                )
            }
        },
        confirmButton = {
            FamsPrimaryButton(
                text = if (isSaving) "Saving…" else "Save targets",
                loading = isSaving,
                onClick = { onSave(daily, weekly) },
                modifier = Modifier.testTag("focus_goals_submit"),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun DeleteFocusSessionDialog(
    session: FocusSessionDTO,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = FamsTheme.colors.surface,
        title = { Text("Delete session?", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                text = "Remove ${session.courseCode} (${FormatUtils.formatElapsed(session.durationSeconds)}) from your study totals? This action is recorded in the family audit log.",
                style = MaterialTheme.typography.bodySmall,
                color = FamsTheme.colors.textSecondary,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isDeleting,
                modifier = Modifier.testTag("focus_delete_confirm_button"),
            ) {
                Text("Delete", color = FamsTheme.colors.errorText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text("Cancel")
            }
        },
    )
}
