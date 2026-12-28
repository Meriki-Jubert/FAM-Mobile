package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.AcademicResultDetail
import com.example.data.network.GradeInputRequest
import com.example.data.network.ResultGrade
import com.example.data.network.SummaryUpdateRequest
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsTextField
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_PDF_BYTES = 10 * 1024 * 1024

@Composable
fun UploadResultDialog(
    isUploading: Boolean,
    externalError: String?,
    onDismiss: () -> Unit,
    onUpload: (institution: String, academicYear: String, semester: String, filename: String, bytes: ByteArray) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = FamsTheme.colors

    var institution by remember { mutableStateOf("") }
    var academicYear by remember { mutableStateOf("2025/2026") }
    var semester by remember { mutableStateOf("Semester 1") }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var selectedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            localError = null
            val result = withContext(Dispatchers.IO) {
                try {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
                        } ?: "result.pdf"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext Result.failure<Pair<String, ByteArray>>(Exception("Unable to read selected file."))
                    if (bytes.size > MAX_PDF_BYTES) {
                        return@withContext Result.failure<Pair<String, ByteArray>>(Exception("PDF exceeds the 10 MB maximum size."))
                    }
                    Result.success(name to bytes)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            result.onSuccess { (name, bytes) ->
                selectedName = name
                selectedBytes = bytes
            }.onFailure { err ->
                localError = err.message ?: "Failed to read PDF file."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Upload result PDF", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "PDF max 10 MB. Digital PDFs are read automatically on your server with local backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
                if (!localError.isNullOrBlank()) {
                    FamsAlertBanner(tone = AlertTone.ERROR, message = localError ?: "")
                }
                if (!externalError.isNullOrBlank()) {
                    FamsAlertBanner(tone = AlertTone.ERROR, message = externalError)
                }
                FamsTextField(
                    value = institution,
                    onValueChange = { institution = it; localError = null },
                    label = "Institution",
                    placeholder = "e.g. University of Buea",
                    enabled = !isUploading,
                    imeAction = ImeAction.Next,
                )
                FamsTextField(
                    value = academicYear,
                    onValueChange = { academicYear = it; localError = null },
                    label = "Academic year",
                    placeholder = "e.g. 2025/2026",
                    enabled = !isUploading,
                    imeAction = ImeAction.Next,
                )
                FamsTextField(
                    value = semester,
                    onValueChange = { semester = it; localError = null },
                    label = "Semester",
                    placeholder = "e.g. Semester 1",
                    enabled = !isUploading,
                    imeAction = ImeAction.Done,
                )

                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.border),
                ) {
                    Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = selectedName ?: "Choose PDF file",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isUploading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Uploading & reading PDF… (up to 90s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isUploading,
                onClick = {
                    val bytes = selectedBytes
                    val name = selectedName
                    when {
                        institution.isBlank() || academicYear.isBlank() || semester.isBlank() ->
                            localError = "Fill in institution, academic year, and semester."
                        bytes == null || name == null ->
                            localError = "Select a PDF file to upload."
                        else -> onUpload(institution.trim(), academicYear.trim(), semester.trim(), name, bytes)
                    }
                },
                modifier = Modifier.testTag("confirm_upload_pdf_button"),
            ) {
                Text(if (isUploading) "Uploading…" else "Upload")
            }
        },
        dismissButton = {
            TextButton(enabled = !isUploading, onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GradeFormDialog(
    initialGrade: ResultGrade?,
    allowedLetterGrades: List<String>,
    isSaving: Boolean,
    serverError: String?,
    onDismiss: () -> Unit,
    onSave: (GradeInputRequest) -> Unit,
) {
    val colors = FamsTheme.colors
    var courseCode by remember(initialGrade) { mutableStateOf(initialGrade?.courseCode.orEmpty()) }
    var courseName by remember(initialGrade) { mutableStateOf(initialGrade?.courseName.orEmpty()) }
    var creditValue by remember(initialGrade) { mutableStateOf(initialGrade?.creditValue?.let { trimNum(it) }.orEmpty()) }
    var caMark by remember(initialGrade) { mutableStateOf(initialGrade?.caMark?.let { trimNum(it) }.orEmpty()) }
    var examMark by remember(initialGrade) { mutableStateOf(initialGrade?.examMark?.let { trimNum(it) }.orEmpty()) }
    var mark by remember(initialGrade) { mutableStateOf(initialGrade?.mark?.let { trimNum(it) }.orEmpty()) }
    var grade by remember(initialGrade) { mutableStateOf(initialGrade?.grade.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                if (initialGrade == null) "Add course grade" else "Edit course grade",
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!serverError.isNullOrBlank()) {
                    FamsAlertBanner(
                        tone = AlertTone.ERROR,
                        message = serverError,
                        modifier = Modifier.testTag("grade_modal_server_error"),
                    )
                }
                if (!localError.isNullOrBlank()) {
                    FamsAlertBanner(tone = AlertTone.WARNING, message = localError ?: "")
                }

                FamsTextField(
                    value = courseCode,
                    onValueChange = { courseCode = it.uppercase(); localError = null },
                    label = "Course code",
                    placeholder = "e.g. CSC301",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.testTag("grade_course_code_input"),
                )
                FamsTextField(
                    value = courseName,
                    onValueChange = { courseName = it; localError = null },
                    label = "Course name",
                    placeholder = "e.g. Databases",
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                )
                FamsTextField(
                    value = creditValue,
                    onValueChange = { creditValue = it; localError = null },
                    label = "Credit value",
                    placeholder = "e.g. 4",
                    keyboardType = KeyboardType.Decimal,
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FamsTextField(
                        value = caMark,
                        onValueChange = { caMark = it },
                        label = "CA (opt.)",
                        placeholder = "25",
                        keyboardType = KeyboardType.Decimal,
                        enabled = !isSaving,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                    FamsTextField(
                        value = examMark,
                        onValueChange = { examMark = it },
                        label = "Exam (opt.)",
                        placeholder = "50",
                        keyboardType = KeyboardType.Decimal,
                        enabled = !isSaving,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                }
                FamsTextField(
                    value = mark,
                    onValueChange = { mark = it },
                    label = "Final mark (optional)",
                    placeholder = "e.g. 75",
                    keyboardType = KeyboardType.Decimal,
                    enabled = !isSaving,
                    imeAction = ImeAction.Next,
                )
                FamsTextField(
                    value = grade,
                    onValueChange = { grade = it.uppercase(); localError = null },
                    label = "Grade",
                    placeholder = "e.g. B+",
                    enabled = !isSaving,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.testTag("grade_letter_input"),
                )
                if (allowedLetterGrades.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        allowedLetterGrades.forEach { g ->
                            val selected = grade.equals(g, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.subSurface,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else colors.border),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clickable(enabled = !isSaving) { grade = g },
                            ) {
                                Text(
                                    text = g,
                                    style = monoTextStyle(size = 11, weight = FontWeight.SemiBold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val credits = creditValue.trim().toDoubleOrNull()
                    val markNum = mark.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                    val caNum = caMark.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                    val examNum = examMark.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                    when {
                        courseCode.isBlank() || courseName.isBlank() || grade.isBlank() ->
                            localError = "Course code, name, and grade are required."
                        credits == null || credits < 0.0 ->
                            localError = "Enter a valid credit value."
                        mark.isNotBlank() && markNum == null ->
                            localError = "Final mark must be a valid number."
                        else -> onSave(
                            GradeInputRequest(
                                courseCode = courseCode.trim().uppercase(),
                                courseName = courseName.trim(),
                                creditValue = credits,
                                caMark = caNum,
                                examMark = examNum,
                                mark = markNum,
                                grade = grade.trim().uppercase(),
                            ),
                        )
                    }
                },
                modifier = Modifier.testTag("save_grade_button"),
            ) {
                Text(if (isSaving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
    )
}

@Composable
fun SummaryEditDialog(
    detail: AcademicResultDetail,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (SummaryUpdateRequest) -> Unit,
) {
    val colors = FamsTheme.colors
    var academicYear by remember(detail) { mutableStateOf(detail.academicYear) }
    var semester by remember(detail) { mutableStateOf(detail.semester) }
    var attempted by remember(detail) { mutableStateOf(detail.attemptedCredits?.let { trimNum(it) }.orEmpty()) }
    var earned by remember(detail) { mutableStateOf(detail.creditsEarned?.let { trimNum(it) }.orEmpty()) }
    var printedGpaText by remember(detail) { mutableStateOf(detail.printedGpaText.orEmpty()) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Edit result summary", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Updating summary details resets a verified result back to unverified.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.warningText,
                )
                FamsTextField(academicYear, { academicYear = it }, "Academic year", enabled = !isSaving)
                FamsTextField(semester, { semester = it }, "Semester", enabled = !isSaving)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FamsTextField(
                        value = attempted,
                        onValueChange = { attempted = it },
                        label = "Credits attempted",
                        keyboardType = KeyboardType.Decimal,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f),
                    )
                    FamsTextField(
                        value = earned,
                        onValueChange = { earned = it },
                        label = "Credits earned",
                        keyboardType = KeyboardType.Decimal,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f),
                    )
                }
                FamsTextField(
                    value = printedGpaText,
                    onValueChange = { printedGpaText = it },
                    label = "Printed GPA (on slip)",
                    placeholder = "e.g. 3.45",
                    keyboardType = KeyboardType.Decimal,
                    enabled = !isSaving,
                    imeAction = ImeAction.Done,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    onSave(
                        SummaryUpdateRequest(
                            academicYear = academicYear.trim().ifEmpty { null },
                            semester = semester.trim().ifEmpty { null },
                            attemptedCredits = attempted.trim().toDoubleOrNull(),
                            creditsEarned = earned.trim().toDoubleOrNull(),
                            printedGpaText = printedGpaText.trim().ifEmpty { null },
                        ),
                    )
                },
            ) {
                Text(if (isSaving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
    )
}

@Composable
fun AiExtractConsentDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = FamsTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Send PDF to AI reader?", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                text = "Your server redacts your name and matricule from digital PDFs before sending to the configured AI provider. Scanned PDFs may be sent as images only with this explicit consent. AI extraction can take up to 90 seconds. Do you want to continue?",
                style = MaterialTheme.typography.bodySmall,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_ai_extract_button")) {
                Text("I consent — Run AI")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
    )
}

private fun trimNum(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
