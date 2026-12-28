package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.AlertTone
import com.example.ui.components.FamsAlertBanner
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfViewerOverlay(
    file: File,
    title: String,
    onDownload: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = FamsTheme.colors
    var pageCount by remember(file) { mutableStateOf(0) }
    var renderError by remember(file) { mutableStateOf<String?>(null) }
    val renderedPages = remember(file) { mutableStateMapOf<Int, Bitmap>() }

    BackHandler(onBack = onClose)

    // Render all pages off the main thread (result slips are typically 1-5 pages).
    LaunchedEffect(file) {
        renderedPages.clear()
        renderError = null
        pageCount = 0
        withContext(Dispatchers.IO) {
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                val total = renderer.pageCount
                withContext(Dispatchers.Main) { pageCount = total }
                val safeTotal = total.coerceAtMost(20)
                for (i in 0 until safeTotal) {
                    val page = renderer.openPage(i)
                    try {
                        val scale = 2.0f
                        val bmpWidth = (page.width * scale).toInt().coerceIn(400, 1800)
                        val bmpHeight = (page.height * scale).toInt().coerceIn(400, 2600)
                        val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        withContext(Dispatchers.Main) {
                            renderedPages[i] = bitmap
                        }
                    } finally {
                        page.close()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    renderError = "Could not display PDF: ${e.message ?: "Invalid document"}"
                }
            } finally {
                try { renderer?.close() } catch (_: Exception) {}
                try { pfd?.close() } catch (_: Exception) {}
            }
        }
    }

    DisposableEffect(file) {
        onDispose {
            renderedPages.clear()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pdf_viewer_overlay"),
        color = colors.appBackground,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = colors.frostedBar, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onClose, modifier = Modifier.testTag("pdf_viewer_close")) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close PDF viewer",
                                tint = colors.textPrimary,
                            )
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (pageCount > 0) {
                                Text(
                                    text = "$pageCount page${if (pageCount == 1) "" else "s"}",
                                    style = monoTextStyle(size = 11, weight = FontWeight.Normal),
                                    color = colors.textMuted,
                                )
                            }
                        }
                        IconButton(onClick = onDownload, modifier = Modifier.testTag("pdf_viewer_download")) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = "Save PDF copy",
                                tint = colors.activeNavText,
                            )
                        }
                    }
                    HorizontalDivider(color = colors.border)
                }
            }

            if (renderError != null) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    FamsAlertBanner(tone = AlertTone.ERROR, message = renderError ?: "")
                }
            } else if (pageCount == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        Text("Rendering PDF…", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.subSurface)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(pageCount.coerceAtMost(20)) { index ->
                        val bitmap = renderedPages[index]
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, colors.border),
                        ) {
                            Column {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Page ${index + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat()),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(320.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.surface)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    Text(
                                        text = "Page ${index + 1} / $pageCount",
                                        style = monoTextStyle(size = 11, weight = FontWeight.Medium),
                                        color = colors.textMuted,
                                    )
                                }
                            }
                        }
                    }
                    if (pageCount > 20) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Showing first 20 of $pageCount pages. Tap Download to open the full PDF.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
