package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.AcademicResultSummary
import com.example.data.network.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.components.FamsCard
import com.example.ui.components.FamsPrimaryButton
import com.example.ui.components.StatusDot
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.ResultsUiState
import com.example.ui.viewmodel.ResultsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ResultsScreen(
    role: UserRole?,
    uiState: ResultsUiState,
    viewModel: ResultsViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = FamsTheme.colors
    val isStudent = role == UserRole.STUDENT

    var showUploadDialog by remember { mutableStateOf(false) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri == null || bytes == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    true
                } catch (_: Exception) {
                    false
                }
            }
            Toast.makeText(
                context,
                if (saved) "PDF saved." else "Failed to save PDF.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val startExport: (resultId: String, docId: String?, filename: String) -> Unit = { resultId, docId, filename ->
        viewModel.fetchPdfForExport(resultId, docId) { bytes ->
            if (bytes != null) {
                pendingExportBytes = bytes
                savePdfLauncher.launch(filename.ifBlank { "result.pdf" })
            }
        }
    }

    // Native PdfRenderer overlay when viewing a PDF
    val viewer = uiState.pdfViewerState
    if (viewer != null) {
        PdfViewerOverlay(
            file = viewer.file,
            title = viewer.title,
            onDownload = { startExport(viewer.resultId, viewer.documentId, viewer.title) },
            onClose = viewModel::closePdfViewer,
        )
        return
    }

    if (showUploadDialog && isStudent) {
        UploadResultDialog(
            isUploading = uiState.isUploading,
            externalError = uiState.actionError,
            onDismiss = {
                showUploadDialog = false
                viewModel.clearBanners()
            },
            onUpload = { inst, year, sem, name, bytes ->
                viewModel.uploadNewResult(inst, year, sem, name, bytes) { ok ->
                    if (ok) showUploadDialog = false
                }
            },
        )
    }

    // Detail view when a result is selected
    val detail = uiState.selectedResult
    if (detail != null) {
        ResultDetailScreen(
            role = role,
            detail = detail,
            uiState = uiState,
            onBack = viewModel::closeDetail,
            onViewPdf = { docId, sha, title -> viewModel.openPdfViewer(detail.id, docId, sha, title) },
            onDownloadPdf = { docId, filename -> startExport(detail.id, docId, filename) },
            onReplacePdf = viewModel::replacePdf,
            onReExtractLocal = viewModel::runLocalExtraction,
            onAiExtract = viewModel::runAiExtraction,
            onUpdateSummary = viewModel::updateSummary,
            onAddGrade = viewModel::addGrade,
            onUpdateGrade = viewModel::updateGrade,
            onDeleteGrade = viewModel::deleteGrade,
            onClearGradeError = viewModel::clearGradeModalError,
            onVerify = viewModel::verifySelectedResult,
            onDeleteResult = viewModel::deleteSelectedResult,
            onPostComment = viewModel::postComment,
        )
        return
    }

    // List view
    Box(
        modifier = modifier.fillMaxSize().testTag("results_list_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Results", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(
                            text = if (isStudent) "Upload PDFs, review grades, and reply to comments"
                            else "Read-only view of linked children's results",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    IconButton(onClick = viewModel::refreshList) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh results", tint = colors.textSecondary)
                    }
                }
            }

            if (isStudent) {
                item {
                    FamsPrimaryButton(
                        text = "Upload result PDF",
                        onClick = {
                            viewModel.clearBanners()
                            showUploadDialog = true
                        },
                        modifier = Modifier.testTag("open_upload_pdf_button"),
                    )
                }
            }

            // Student filter chips for parents/admins
            if (!isStudent && uiState.students.size > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipPill(
                            label = "All students",
                            selected = uiState.selectedStudentId == null,
                            onClick = { viewModel.selectStudentFilter(null) },
                        )
                        uiState.students.forEach { st ->
                            FilterChipPill(
                                label = st.displayName,
                                selected = uiState.selectedStudentId == st.id,
                                onClick = { viewModel.selectStudentFilter(st.id) },
                            )
                        }
                    }
                }
            }

            // Status filter
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("All", uiState.statusFilter == null) { viewModel.selectStatusFilter(null) }
                    FilterChipPill("Verified", uiState.statusFilter == "verified") { viewModel.selectStatusFilter("verified") }
                    FilterChipPill("Unverified", uiState.statusFilter == "unverified") { viewModel.selectStatusFilter("unverified") }
                }
            }

            if (!uiState.listError.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.ERROR, message = uiState.listError) }
            }
            if (!uiState.actionSuccess.isNullOrBlank()) {
                item { FamsAlertBanner(tone = AlertTone.SUCCESS, message = uiState.actionSuccess) }
            }

            if (uiState.isLoadingList || uiState.isLoadingDetail) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    }
                }
            } else if (uiState.results.isEmpty()) {
                item {
                    FamsCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(28.dp))
                            Text("No results yet", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text(
                                text = if (isStudent) "Tap Upload result PDF to add your first semester slip."
                                else "Linked children haven't uploaded any results matching this filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            } else {
                items(uiState.results, key = { it.id }) { item ->
                    ResultSummaryCard(
                        item = item,
                        showStudentName = !isStudent,
                        onClick = { viewModel.openResult(item.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = FamsTheme.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else colors.subSurface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else colors.border),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ResultSummaryCard(
    item: AcademicResultSummary,
    showStudentName: Boolean,
    onClick: () -> Unit,
) {
    val colors = FamsTheme.colors
    val verified = item.status.equals("verified", ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("result_card_${item.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = item.institution,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.academicYear} · ${item.semester}",
                        style = monoTextStyle(size = 12, weight = FontWeight.Medium),
                        color = colors.textSecondary,
                    )
                    if (showStudentName && item.studentDisplayName.isNotBlank()) {
                        Text(item.studentDisplayName, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (verified) colors.successBg else colors.warningBg,
                    border = BorderStroke(1.dp, if (verified) colors.successBorder else colors.warningBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        StatusDot(color = if (verified) colors.successDot else colors.warningDot, size = 6.dp)
                        Text(
                            text = if (verified) "Verified" else "Unverified",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (verified) colors.successText else colors.warningText,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "GPA: ${item.printedGpaText ?: FormatUtils.formatGpa(item.recomputedGpa)}",
                    style = monoTextStyle(size = 13, weight = FontWeight.Bold),
                    color = colors.textPrimary,
                )
                Text(
                    text = "${item.gradeCount} course${if (item.gradeCount == 1) "" else "s"}",
                    style = monoTextStyle(size = 12, weight = FontWeight.Normal),
                    color = colors.textMuted,
                )
            }
        }
    }
}
