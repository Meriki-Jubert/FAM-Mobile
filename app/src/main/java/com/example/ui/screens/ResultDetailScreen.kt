package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.AcademicResultDetail
import com.example.data.network.GradeInputRequest
import com.example.data.network.ResultCommentDTO
import com.example.data.network.ResultGrade
import com.example.data.network.SummaryUpdateRequest
import com.example.data.network.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.FamsTextField
import com.example.ui.components.StatusDot
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.ResultsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ResultDetailScreen(
    role: UserRole?,
    detail: AcademicResultDetail,
    uiState: ResultsUiState,
    onBack: () -> Unit,
    onViewPdf: (documentId: String?, sha256: String?, title: String) -> Unit,
    onDownloadPdf: (documentId: String?, filename: String) -> Unit,
    onReplacePdf: (filename: String, bytes: ByteArray) -> Unit,
    onReExtractLocal: () -> Unit,
    onAiExtract: () -> Unit,
    onUpdateSummary: (SummaryUpdateRequest, (Boolean) -> Unit) -> Unit,
    onAddGrade: (GradeInputRequest, (Boolean) -> Unit) -> Unit,
    onUpdateGrade: (gradeId: String, GradeInputRequest, (Boolean) -> Unit) -> Unit,
    onDeleteGrade: (gradeId: String) -> Unit,
    onClearGradeError: () -> Unit,
    onVerify: () -> Unit,
    onDeleteResult: () -> Unit,
    onPostComment: (body: String, parentCommentId: String?, (Boolean) -> Unit) -> Unit,
) {
    val isStudent = role == UserRole.STUDENT
    val isParent = role == UserRole.PARENT
    val colors = FamsTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showGradeDialog by remember { mutableStateOf(false) }
    var editingGrade by remember { mutableStateOf<ResultGrade?>(null) }
    var showSummaryDialog by remember { mutableStateOf(false) }
    var showAiConsent by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<ResultCommentDTO?>(null) }

    BackHandler(onBack = onBack)

    val replacePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c ->
                        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (c.moveToFirst() && i >= 0) c.getString(i) else null
                    } ?: "replacement.pdf"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) name to bytes else null
            }
            if (loaded != null) {
                onReplacePdf(loaded.first, loaded.second)
            }
        }
    }

    if (showGradeDialog) {
        val scaleLetters = uiState.myScale?.letterGrades?.takeIf { it.isNotEmpty() }
            ?: detail.gradingScaleLetterGrades
        GradeFormDialog(
            initialGrade = editingGrade,
            allowedLetterGrades = scaleLetters,
            isSaving = uiState.isSavingGrade,
            serverError = uiState.gradeModalError,
            onDismiss = {
                showGradeDialog = false
                editingGrade = null
                onClearGradeError()
            },
            onSave = { req ->
                val target = editingGrade
                if (target == null) {
                    onAddGrade(req) { ok -> if (ok) showGradeDialog = false }
                } else {
                    onUpdateGrade(target.id, req) { ok ->
                        if (ok) {
                            showGradeDialog = false
                            editingGrade = null
                        }
                    }
                }
            },
        )
    }

    if (showSummaryDialog) {
        SummaryEditDialog(
            detail = detail,
            isSaving = uiState.isSavingSummary,
            onDismiss = { showSummaryDialog = false },
            onSave = { req -> onUpdateSummary(req) { ok -> if (ok) showSummaryDialog = false } },
        )
    }

    if (showAiConsent) {
        AiExtractConsentDialog(
            onDismiss = { showAiConsent = false },
            onConfirm = {
                showAiConsent = false
                onAiExtract()
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Delete this result?") },
            text = { Text("This hides the result from your active records while keeping the audit trail and archived PDF on the server.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteResult()
                    },
                ) { Text("Delete", color = colors.errorText) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = colors.textSecondary) }
            },
        )
    }

    val isVerified = detail.status.equals("verified", ignoreCase = true)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .testTag("result_detail_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Back bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Results")
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isVerified) colors.successBg else colors.warningBg,
                        border = BorderStroke(1.dp, if (isVerified) colors.successBorder else colors.warningBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatusDot(color = if (isVerified) colors.successDot else colors.warningDot, size = 7.dp)
                            Text(
                                text = if (isVerified) "Verified" else "Unverified",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isVerified) colors.successText else colors.warningText,
                            )
                        }
                    }
                }
            }

            // Action banners
            if (!uiState.actionSuccess.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.SUCCESS, message = uiState.actionSuccess) }
            }
            if (!uiState.actionError.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.actionError) }
            }
            if (!uiState.pdfError.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.pdfError) }
            }

            // Summary card
            item {
                FamsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(detail.institution, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                            Text(
                                text = "${detail.academicYear} · ${detail.semester}",
                                style = monoTextStyle(size = 13, weight = FontWeight.Medium),
                                color = colors.textSecondary,
                            )
                            if (detail.studentDisplayName.isNotBlank() && isParent) {
                                Text(
                                    text = detail.studentDisplayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted,
                                )
                            }
                        }
                        if (isStudent) {
                            IconButton(onClick = { showSummaryDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit summary", tint = colors.activeNavText)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniMetric("Printed GPA", detail.printedGpaText ?: FormatUtils.formatGpa(detail.printedGpa), Modifier.weight(1f))
                        MiniMetric("Recomputed", FormatUtils.formatGpa(detail.recomputedGpa), Modifier.weight(1f))
                        MiniMetric("Earned", detail.creditsEarned?.let { FormatUtils.formatHours(it) } ?: "—", Modifier.weight(1f))
                    }
                    if (detail.gpaMismatchFlag != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FamsAlertBanner(tone = AlertTone.WARNING, message = detail.gpaMismatchFlag.message)
                    }
                    if (isStudent) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isVerified) {
                                FamsPrimaryButton(
                                    text = if (uiState.isVerifying) "Verifying…" else "Verify result",
                                    onClick = onVerify,
                                    loading = uiState.isVerifying,
                                    modifier = Modifier.weight(1f).testTag("verify_result_button"),
                                )
                            }
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                enabled = !uiState.isDeleting,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.errorBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.errorBg,
                                    contentColor = colors.errorText,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete result", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // PDF Document card (available to both student & parent)
            item {
                val doc = detail.currentDocument
                FamsCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = colors.activeNavText, modifier = Modifier.size(20.dp))
                        Text("Result PDF", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    }
                    if (doc != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(doc.originalFilename, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "v${doc.versionNumber} · ${FormatUtils.formatBytes(doc.fileSizeBytes)} · ${FormatUtils.formatIsoTimestamp(doc.uploadedAt)}",
                            style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                            color = colors.textMuted,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FamsPrimaryButton(
                                text = if (uiState.isLoadingPdf) "Opening…" else "View PDF",
                                onClick = { onViewPdf(doc.id, doc.sha256Hash, doc.originalFilename) },
                                loading = uiState.isLoadingPdf,
                                modifier = Modifier.weight(1f).testTag("view_pdf_button"),
                            )
                            OutlinedButton(
                                onClick = { onDownloadPdf(doc.id, doc.originalFilename) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("download_pdf_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.border),
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = "Download PDF", modifier = Modifier.size(18.dp))
                            }
                            if (isStudent) {
                                OutlinedButton(
                                    onClick = { replacePicker.launch(arrayOf("application/pdf")) },
                                    enabled = !uiState.isReplacingPdf,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.border),
                                ) {
                                    Icon(Icons.Outlined.SwapHoriz, contentDescription = "Replace PDF", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("No PDF document attached.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    }
                    if (detail.documents.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = colors.borderSubtle)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Archived versions", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                        detail.documents.filterNot { it.isActive }.forEach { oldDoc ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "v${oldDoc.versionNumber} · ${oldDoc.originalFilename}",
                                    style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { onViewPdf(oldDoc.id, oldDoc.sha256Hash, oldDoc.originalFilename) }) {
                                    Text("View")
                                }
                            }
                        }
                    }
                }
            }

            // Auto-Read PDF Extraction Panel — STRICTLY STUDENT ONLY (NEVER FOR PARENTS)
            if (isStudent) {
                item {
                    FamsCard(modifier = Modifier.testTag("extraction_panel")) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.DocumentScanner, contentDescription = null, tint = colors.activeNavText, modifier = Modifier.size(20.dp))
                            Text("Auto-Read PDF Extraction", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Status: ${detail.extractionStatus}" +
                                (detail.extractionSource?.let { " · Source: $it" } ?: ""),
                            style = monoTextStyle(size = 12, weight = FontWeight.Medium),
                            color = colors.textSecondary,
                        )
                        detail.extractionSummary?.message?.takeIf { it.isNotBlank() }?.let { msg ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(msg, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        }
                        if (detail.flags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            detail.flags.forEach { flag ->
                                FamsAlertBanner(
                                    tone = if (flag.severity == "error") AlertTone.ERROR else AlertTone.WARNING,
                                    message = flag.message,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onReExtractLocal,
                                enabled = !uiState.isExtractingLocal && !uiState.isExtractingAi,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("re_extract_local_button"),
                            ) {
                                if (uiState.isExtractingLocal) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Re-extract local", maxLines = 1)
                                }
                            }
                            if (uiState.aiFallbackEnabled) {
                                FamsPrimaryButton(
                                    text = if (uiState.isExtractingAi) "Reading (90s)…" else "AI extract",
                                    onClick = { showAiConsent = true },
                                    loading = uiState.isExtractingAi,
                                    enabled = !uiState.isExtractingLocal,
                                    modifier = Modifier.weight(1f).testTag("ai_extract_button"),
                                )
                            }
                        }
                    }
                }
            }

            // Grades section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Course grades (${detail.grades.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    if (isStudent) {
                        TextButton(
                            onClick = {
                                editingGrade = null
                                onClearGradeError()
                                showGradeDialog = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("add_grade_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add grade")
                        }
                    }
                }
            }

            if (detail.grades.isEmpty()) {
                item {
                    FamsCard {
                        Text(
                            text = if (isStudent) "No course grades entered yet. Add grades manually or run extraction."
                            else "No course grades have been recorded for this result yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            } else {
                items(detail.grades, key = { it.id }) { g ->
                    FamsCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = g.courseCode,
                                        style = monoTextStyle(size = 13, weight = FontWeight.Bold),
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "${FormatUtils.formatHours(g.creditValue)} cr",
                                        style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                                        color = colors.textMuted,
                                    )
                                }
                                Text(g.courseName, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                val marksLine = listOfNotNull(
                                    g.caMark?.let { "CA ${FormatUtils.formatHours(it)}" },
                                    g.examMark?.let { "Exam ${FormatUtils.formatHours(it)}" },
                                    g.mark?.let { "Final ${FormatUtils.formatHours(it)}" },
                                ).joinToString(" · ")
                                if (marksLine.isNotEmpty()) {
                                    Text(marksLine, style = monoTextStyle(size = 11, weight = FontWeight.Normal), color = colors.textMuted)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.subSurface,
                                border = BorderStroke(1.dp, colors.border),
                            ) {
                                Text(
                                    text = g.grade,
                                    style = monoTextStyle(size = 13, weight = FontWeight.Bold),
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        if (g.flags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            g.flags.forEach { flag ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = if (flag.severity == "error") colors.errorText else colors.warningText,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = flag.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (flag.severity == "error") colors.errorText else colors.warningText,
                                    )
                                }
                            }
                        }
                        if (isStudent) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = {
                                    editingGrade = g
                                    onClearGradeError()
                                    showGradeDialog = true
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit grade", tint = colors.activeNavText, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteGrade(g.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete grade", tint = colors.errorText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Comments & replies section
            item {
                Spacer(modifier = Modifier.height(6.dp))
                FamsCard {
                    Text("Comments & replies", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!uiState.commentError.isNullOrBlank()) {
                        FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.commentError)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (uiState.isLoadingComments) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else if (uiState.comments.isEmpty()) {
                        Text(
                            text = if (isParent) "No comments yet. Leave feedback for your child below."
                            else "No comments from parents yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    } else {
                        val topLevel = uiState.comments.filter { it.parentCommentId == null }
                        val repliesByParent = uiState.comments.filter { it.parentCommentId != null }.groupBy { it.parentCommentId }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            topLevel.forEach { comment ->
                                CommentItem(
                                    comment = comment,
                                    isReply = false,
                                    canReply = isStudent && comment.authorRole == "parent",
                                    onReply = { replyingTo = comment },
                                )
                                repliesByParent[comment.id].orEmpty().forEach { reply ->
                                    CommentItem(
                                        comment = reply,
                                        isReply = true,
                                        canReply = false,
                                        onReply = {},
                                    )
                                }
                            }
                        }
                    }

                    // Input: Parent can always post top-level; Student can only reply to a selected parent comment
                    if (isParent || replyingTo != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = colors.borderSubtle)
                        Spacer(modifier = Modifier.height(10.dp))
                        if (replyingTo != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Replying to ${replyingTo?.authorDisplayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.activeNavText,
                                )
                                TextButton(onClick = { replyingTo = null }) { Text("Cancel") }
                            }
                        }
                        FamsTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            label = if (replyingTo != null) "Your reply" else "Add a comment",
                            placeholder = "Write a note…",
                            singleLine = false,
                            imeAction = ImeAction.Send,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FamsPrimaryButton(
                            text = if (uiState.isPostingComment) "Posting…" else if (replyingTo != null) "Post reply" else "Post comment",
                            onClick = {
                                val text = commentDraft.trim()
                                if (text.isNotEmpty()) {
                                    onPostComment(text, replyingTo?.id) { ok ->
                                        if (ok) {
                                            commentDraft = ""
                                            replyingTo = null
                                        }
                                    }
                                }
                            },
                            enabled = commentDraft.isNotBlank(),
                            loading = uiState.isPostingComment,
                            modifier = Modifier.testTag("post_comment_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = FamsTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = colors.subSurface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = monoTextStyle(size = 16, weight = FontWeight.Bold), color = colors.textPrimary)
        }
    }
}

@Composable
private fun CommentItem(
    comment: ResultCommentDTO,
    isReply: Boolean,
    canReply: Boolean,
    onReply: () -> Unit,
) {
    val colors = FamsTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 20.dp else 0.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.subSurface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${comment.authorDisplayName} (${comment.authorRole})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                )
                Text(
                    text = FormatUtils.formatIsoTimestamp(comment.createdAt),
                    style = monoTextStyle(size = 10, weight = FontWeight.Normal),
                    color = colors.textMuted,
                )
            }
            Text(comment.body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            if (canReply) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onReply, modifier = Modifier.heightIn(min = 36.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.Reply, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reply", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
