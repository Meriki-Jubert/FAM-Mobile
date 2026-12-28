package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.CourseMarkChartPoint
import com.example.data.network.SemesterGpaSummary
import com.example.ui.theme.FamsTheme
import com.example.ui.theme.monoTextStyle
import com.example.ui.util.FormatUtils

@Composable
fun GpaTrendChart(
    semesters: List<SemesterGpaSummary>,
    maxGpa: Double,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val secondary = colors.successDot
    val gridColor = colors.border

    val safeMax = maxGpa.coerceAtLeast(1.0)
    val points = semesters.filter { it.gpa != null || it.cumulativeGpa != null }
    if (points.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Legend
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendItem(color = primary, label = "Semester GPA")
            LegendItem(color = secondary, label = "Cumulative GPA")
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(top = 8.dp, bottom = 8.dp, start = 4.dp, end = 4.dp)) {
                val h = size.height
                val w = size.width
                val step = if (points.size > 1) w / (points.size - 1) else w / 2f

                // Horizontal grid lines (0%, 50%, 100%)
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = h * (1f - frac)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                    )
                }

                // Cumulative line
                val cumPath = Path()
                var cumStarted = false
                points.forEachIndexed { idx, sem ->
                    val v = sem.cumulativeGpa ?: return@forEachIndexed
                    val x = if (points.size > 1) idx * step else w / 2f
                    val y = h * (1f - (v / safeMax).toFloat().coerceIn(0f, 1f))
                    if (!cumStarted) {
                        cumPath.moveTo(x, y)
                        cumStarted = true
                    } else {
                        cumPath.lineTo(x, y)
                    }
                }
                if (cumStarted && points.size > 1) {
                    drawPath(
                        path = cumPath,
                        color = secondary,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Semester line
                val semPath = Path()
                var semStarted = false
                points.forEachIndexed { idx, sem ->
                    val v = sem.gpa ?: return@forEachIndexed
                    val x = if (points.size > 1) idx * step else w / 2f
                    val y = h * (1f - (v / safeMax).toFloat().coerceIn(0f, 1f))
                    if (!semStarted) {
                        semPath.moveTo(x, y)
                        semStarted = true
                    } else {
                        semPath.lineTo(x, y)
                    }
                }
                if (semStarted && points.size > 1) {
                    drawPath(
                        path = semPath,
                        color = primary,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Dots
                points.forEachIndexed { idx, sem ->
                    val x = if (points.size > 1) idx * step else w / 2f
                    sem.cumulativeGpa?.let { v ->
                        val y = h * (1f - (v / safeMax).toFloat().coerceIn(0f, 1f))
                        drawCircle(color = secondary, radius = 4.5.dp.toPx(), center = Offset(x, y))
                    }
                    sem.gpa?.let { v ->
                        val y = h * (1f - (v / safeMax).toFloat().coerceIn(0f, 1f))
                        drawCircle(color = primary, radius = 4.5.dp.toPx(), center = Offset(x, y))
                    }
                }
            }
        }

        // Labels row below chart
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (points.size == 1) Arrangement.Center else Arrangement.SpaceBetween,
        ) {
            points.forEach { sem ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = sem.semester.take(8),
                        style = monoTextStyle(size = 10, weight = FontWeight.Medium),
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = FormatUtils.formatGpa(sem.gpa),
                        style = monoTextStyle(size = 11, weight = FontWeight.Bold),
                        color = colors.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
fun CourseMarksBarChart(
    marks: List<CourseMarkChartPoint>,
    weakThreshold: Double,
    modifier: Modifier = Modifier,
) {
    val colors = FamsTheme.colors
    val validMarks = marks.filter { it.percentMark != null }
    if (validMarks.isEmpty()) return

    val okColor = colors.successDot
    val weakColor = colors.errorText
    val gridColor = colors.border

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendItem(color = okColor, label = "Strong / Pass")
            LegendItem(color = weakColor, label = "Needs focus")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            validMarks.forEach { pt ->
                val pct = (pt.percentMark ?: 0.0).toFloat().coerceIn(0f, 100f)
                val barColor = if (pt.isWeak || pct < weakThreshold) weakColor else okColor
                Column(
                    modifier = Modifier.width(46.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${pct.toInt()}%",
                        style = monoTextStyle(size = 10, weight = FontWeight.SemiBold),
                        color = colors.textSecondary,
                    )
                    Canvas(modifier = Modifier.width(24.dp).height(110.dp)) {
                        drawRoundRect(
                            color = gridColor.copy(alpha = 0.45f),
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                        val barH = size.height * (pct / 100f)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(0f, size.height - barH),
                            size = Size(size.width, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                    Text(
                        text = pt.courseCode,
                        style = monoTextStyle(size = 9, weight = FontWeight.Medium),
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = FamsTheme.colors.textSecondary)
    }
}
