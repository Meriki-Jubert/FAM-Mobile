package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.ResitItem
import com.example.data.network.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.FamsTextField
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.GpaUiState
import com.example.ui.viewmodel.GpaViewModel

@Composable
fun GpaScreen(
    role: UserRole?,
    uiState: GpaUiState,
    viewModel: GpaViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    val isStudent = role == UserRole.STUDENT
    var editingResit by remember { mutableStateOf<ResitItem?>(null) }

    if (editingResit != null && isStudent) {
        val target = editingResit!!
        ResitStatusDialog(
            resit = target,
            isSaving = uiState.isSavingResit,
            onDismiss = { editingResit = null },
            onSave = { status, note ->
                viewModel.updateResitStatus(target.courseCode, status, note) { ok ->
                    if (ok) editingResit = null
                }
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize().testTag("gpa_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("GPA", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(
                            text = if (isStudent) "Semester trends, target calculator, and resits"
                            else "Read-only academic analytics",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    IconButton(onClick = { viewModel.load() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh GPA", tint = colors.textSecondary)
                    }
                }
            }

            if (!isStudent && uiState.students.size > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.students.forEach { st ->
                            val selected = uiState.selectedStudentId == st.id
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.subSurface,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else colors.border),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { viewModel.selectStudent(st.id) },
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        st.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.error.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.error) }
            }
            if (!uiState.resitMessage.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.SUCCESS, message = uiState.resitMessage) }
            }
            if (!uiState.resitError.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.resitError) }
            }

            if (uiState.isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    }
                }
                return@LazyColumn
            }

            val report = uiState.report
            val scaleReports = report?.reports.orEmpty()
            if (report == null || scaleReports.isEmpty()) {
                item {
                    FamsCard {
                        Text("No verified GPA data yet", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if ((report?.unverifiedResultCount ?: 0) > 0)
                                "${report?.unverifiedResultCount} unverified result(s) waiting for verification."
                            else "Verify a semester result slip to see cumulative GPA analytics and charts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
                return@LazyColumn
            }

            if (scaleReports.size > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        scaleReports.forEachIndexed { index, sr ->
                            val selected = index == uiState.selectedScaleIndex
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.subSurface,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else colors.border),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.selectScale(index) },
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        sr.scale.name.ifBlank { "Scale ${index + 1}" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val active = scaleReports.getOrElse(uiState.selectedScaleIndex) { scaleReports.first() }
            val maxGpa = active.maxGpa ?: 4.0

            // Hero Cumulative GPA card (strictly server values)
            item {
                FamsCard {
                    Text(active.scale.name.ifBlank { "Grading scale" }, style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = FormatUtils.formatGpa(active.cumulativeGpa),
                            style = monoTextStyle(size = 34, weight = FontWeight.Bold),
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "/ ${FormatUtils.formatGpa(maxGpa)}",
                            style = monoTextStyle(size = 16, weight = FontWeight.Medium),
                            color = colors.textMuted,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMini("Credits Earned", FormatUtils.formatHours(active.cumulativeCreditsEarned), Modifier.weight(1f))
                        StatMini("Attempted", FormatUtils.formatHours(active.cumulativeCreditsAttempted), Modifier.weight(1f))
                        StatMini("Quality Pts", FormatUtils.formatHours(active.totalGradePoints), Modifier.weight(1f))
                    }
                    if (report.unverifiedResultCount > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${report.unverifiedResultCount} unverified result(s) excluded from official GPA.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.warningText,
                        )
                    }
                }
            }

            // Discrepancy warnings
            if (active.warnings.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        active.warnings.forEach { w ->
                            FamsAlertBanner(tone = AlertTone.WARNING, title = w.semesterLabel, message = w.message)
                        }
                    }
                }
            }

            // GPA Trend Line Chart
            if (active.semesters.isNotEmpty()) {
                item {
                    FamsCard {
                        Text("Semester & cumulative GPA", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        GpaTrendChart(semesters = active.semesters, maxGpa = maxGpa)
                    }
                }
            }

            // Course Marks Bar Chart
            if (active.courseMarks.any { it.percentMark != null }) {
                item {
                    FamsCard {
                        Text("Course marks (%)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        CourseMarksBarChart(marks = active.courseMarks, weakThreshold = active.weakCourseThreshold)
                    }
                }
            }

            // Target GPA calculator (server-side POST /api/gpa/target)
            item {
                FamsCard {
                    Text("Target GPA calculator", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Calculated by the server using your current ${FormatUtils.formatHours(active.cumulativeCreditsForGpa)} GPA credits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FamsTextField(
                            value = uiState.targetGpaInput,
                            onValueChange = viewModel::onTargetGpaChanged,
                            label = "Target GPA",
                            placeholder = FormatUtils.formatGpa((active.cumulativeGpa ?: 3.0).coerceAtMost(maxGpa)),
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.weight(1f).testTag("target_gpa_input"),
                        )
                        FamsTextField(
                            value = uiState.nextCreditsInput,
                            onValueChange = viewModel::onNextCreditsChanged,
                            label = "Next sem credits",
                            placeholder = "18",
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                            modifier = Modifier.weight(1f).testTag("target_credits_input"),
                        )
                    }
                    if (!uiState.targetError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.targetError)
                    }
                    if (uiState.targetResult != null) {
                        val tr = uiState.targetResult
                        Spacer(modifier = Modifier.height(10.dp))
                        FamsAlertBanner(
                            tone = when {
                                tr.alreadyAchieved || tr.possible -> AlertTone.SUCCESS
                                else -> AlertTone.WARNING
                            },
                            title = tr.neededGpa?.let { "Needed GPA: ${FormatUtils.formatGpa(it)} / ${FormatUtils.formatGpa(tr.maxGpa)}" },
                            message = tr.message,
                            modifier = Modifier.testTag("target_gpa_result"),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    FamsPrimaryButton(
                        text = if (uiState.isCalculatingTarget) "Calculating…" else "Calculate needed GPA",
                        onClick = viewModel::calculateTarget,
                        loading = uiState.isCalculatingTarget,
                        modifier = Modifier.testTag("calculate_target_button"),
                    )
                }
            }

            // Semester breakdown
            item {
                Text("Semesters (${active.semesters.size})", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            }
            itemsIndexed(active.semesters, key = { idx, it -> "sem_${idx}_${it.resultId}" }) { _, sem ->
                FamsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sem.label.ifBlank { "${sem.academicYear} · ${sem.semester}" }, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text(sem.institution, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("GPA ${FormatUtils.formatGpa(sem.gpa)}", style = monoTextStyle(size = 14, weight = FontWeight.Bold), color = colors.textPrimary)
                            Text("Cum ${FormatUtils.formatGpa(sem.cumulativeGpa)}", style = monoTextStyle(size = 11, weight = FontWeight.Normal), color = colors.textSecondary)
                        }
                    }
                }
            }

            // Weak courses
            if (active.weakCourses.isNotEmpty()) {
                item {
                    Text("Weak courses (${active.weakCourses.size})", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                }
                itemsIndexed(active.weakCourses, key = { idx, it -> "weak_${idx}_${it.courseCode}_${it.semesterLabel}" }) { _, wc ->
                    FamsCard(contentPadding = PaddingValues(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(wc.courseCode, style = monoTextStyle(size = 12, weight = FontWeight.Bold), color = colors.textPrimary)
                                Text(wc.courseName, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (wc.reasons.isNotEmpty()) {
                                    Text(wc.reasons.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.warningText)
                                }
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = colors.warningBg, border = BorderStroke(1.dp, colors.warningBorder)) {
                                Text(wc.grade, style = monoTextStyle(size = 12, weight = FontWeight.Bold), color = colors.warningText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }

            // Resits (student edits; parent/admin strictly read-only)
            if (active.resits.isNotEmpty()) {
                item {
                    Text("Resit tracker (${active.resits.size})", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                }
                itemsIndexed(active.resits, key = { idx, it -> "resit_${idx}_${it.courseCode}" }) { _, resit ->
                    FamsCard(contentPadding = PaddingValues(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(resit.courseCode, style = monoTextStyle(size = 12, weight = FontWeight.Bold), color = colors.textPrimary)
                                Text(resit.courseName, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                Text(
                                    text = "Latest: ${resit.latestGrade} · ${resit.lastSemesterLabel}",
                                    style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                                    color = colors.textMuted,
                                )
                                if (!resit.note.isNullOrBlank()) {
                                    Text(resit.note, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val badgeTone = when (resit.effectiveStatus) {
                                    "passed" -> Triple(colors.successBg, colors.successBorder, colors.successText)
                                    "registered" -> Triple(colors.unreadHighlight, colors.border, colors.activeNavText)
                                    else -> Triple(colors.warningBg, colors.warningBorder, colors.warningText)
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = badgeTone.first, border = BorderStroke(1.dp, badgeTone.second)) {
                                    Text(
                                        text = resit.effectiveStatus.replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = badgeTone.third,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                if (isStudent) {
                                    IconButton(onClick = { editingResit = resit }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit resit status", tint = colors.activeNavText, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = FamsTheme.colors
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = colors.subSurface, border = BorderStroke(1.dp, colors.border)) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = monoTextStyle(size = 14, weight = FontWeight.Bold), color = colors.textPrimary)
        }
    }
}

@Composable
private fun ResitStatusDialog(
    resit: ResitItem,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (status: String, note: String?) -> Unit,
) {
    val colors = FamsTheme.colors
    var selected by remember(resit) { mutableStateOf(resit.savedStatus ?: resit.effectiveStatus) }
    var note by remember(resit) { mutableStateOf(resit.note.orEmpty()) }
    val options = listOf("pending", "registered", "passed")

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Update ${resit.courseCode} resit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { st ->
                        val active = selected == st
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else colors.subSurface,
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else colors.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selected = st },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    st.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
                                )
                            }
                        }
                    }
                }
                FamsTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Note (optional)",
                    placeholder = "e.g. Exam scheduled June 12",
                    enabled = !isSaving,
                    imeAction = ImeAction.Done,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !isSaving, onClick = { onSave(selected, note.trim().ifEmpty { null }) }) {
                Text(if (isSaving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}
