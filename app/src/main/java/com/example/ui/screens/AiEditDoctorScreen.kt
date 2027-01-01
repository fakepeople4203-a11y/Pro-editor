package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SavedDoctorReportSummary
import com.example.data.SignatureFeaturesStore
import com.example.engine.AiEditDoctorEngine
import com.example.engine.DoctorCategory
import com.example.engine.DoctorFixResult
import com.example.engine.DoctorIssue
import com.example.engine.DoctorQualityReport
import com.example.engine.DoctorScanConfig
import com.example.engine.DoctorSeverity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.formatTimecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiEditDoctorScreen(
    editorState: EditorStudioUiState,
    featuresStore: SignatureFeaturesStore,
    enabledCategories: Set<DoctorCategory> = DoctorCategory.entries.toSet(),
    autoScanOnOpen: Boolean = true,
    allowAutoFix: Boolean = true,
    onApplyFix: (DoctorFixResult) -> Unit,
    onUndoLastFix: () -> Unit,
    onJumpToTimelineMs: (Long) -> Unit = {},
    onProceedToExport: () -> Unit = {},
    onBack: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reportHistory by featuresStore.reportHistory.collectAsStateWithLifecycle()

    var isScanning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<DoctorQualityReport?>(null) }
    var resolvedCount by remember { mutableIntStateOf(0) }
    var selectedSeverity by remember { mutableStateOf<DoctorSeverity?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun runScan(saveHistory: Boolean = true) {
        scope.launch {
            isScanning = true
            errorMessage = null
            feedbackMessage = null
            try {
                val config = DoctorScanConfig(
                    enabledCategories = enabledCategories.ifEmpty { DoctorCategory.entries.toSet() },
                    sampleBlackFrames = true,
                    allowAutoFix = allowAutoFix
                )
                val result = withContext(Dispatchers.IO) {
                    AiEditDoctorEngine.inspectProject(
                        context = context,
                        projectTitle = editorState.projectTitle,
                        projectType = editorState.projectType,
                        clips = editorState.clips,
                        layers = editorState.layers,
                        audioTracks = editorState.audioTracks,
                        grade = editorState.grade,
                        exportSettings = editorState.exportSettings,
                        config = config
                    )
                }.copy(resolvedCount = resolvedCount)
                report = result
                if (saveHistory) {
                    featuresStore.saveDoctorReport(result)
                }
            } catch (e: Exception) {
                errorMessage = "Inspection failed: ${e.message ?: "unexpected error"}"
            } finally {
                isScanning = false
            }
        }
    }

    LaunchedEffect(autoScanOnOpen) {
        if (autoScanOnOpen && report == null) {
            runScan(saveHistory = true)
        }
    }

    val activeReport = report
    val filteredIssues = remember(activeReport, selectedSeverity) {
        val list = activeReport?.issues.orEmpty()
        if (selectedSeverity == null) list else list.filter { it.severity == selectedSeverity }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "AI Edit Doctor",
            subtitle = "Pre-export diagnostics & safe fixes",
            onBack = onBack,
            actions = {
                if (editorState.canUndo) {
                    IconButton(
                        onClick = {
                            onUndoLastFix()
                            feedbackMessage = "Reverted last fix safely."
                            runScan(saveHistory = false)
                        },
                        modifier = Modifier.testTag("doctor_undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo last fix",
                            tint = palette.secondary
                        )
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Health Dashboard Header
            item {
                StudioCard(borderColor = palette.primary.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        DoctorHealthGauge(
                            score = activeReport?.healthScore ?: 0,
                            isScanning = isScanning
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                editorState.projectTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                when {
                                    isScanning -> "Running real checks on clips, text, fonts, audio & export..."
                                    activeReport == null -> "Tap Recheck Project to inspect before exporting."
                                    activeReport.criticalCount > 0 && activeReport.remainingCount > 0 ->
                                        "${activeReport.criticalCount} critical issue${if (activeReport.criticalCount == 1) "" else "s"} need attention before export."
                                    activeReport.warningCount > 0 && activeReport.remainingCount > 0 ->
                                        "Project is exportable with ${activeReport.remainingCount} recommendation${if (activeReport.remainingCount == 1) "" else "s"}."
                                    else -> "Project looks clean and ready for export."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            if (activeReport != null) {
                                Text(
                                    "${activeReport.totalChecks} checks performed in ${activeReport.scanDurationMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondary
                                )
                            }
                        }
                    }

                    if (isScanning) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.primary,
                            trackColor = palette.borderSubtle
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GradientActionButton(
                            text = if (isScanning) "Scanning..." else "Recheck Project",
                            icon = Icons.Default.Refresh,
                            enabled = !isScanning,
                            onClick = { runScan(saveHistory = true) },
                            modifier = Modifier.weight(1f),
                            testTag = "doctor_recheck_button"
                        )
                        OutlinedButton(
                            onClick = onProceedToExport,
                            border = BorderStroke(1.dp, palette.border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doctor_open_export_button")
                        ) {
                            Icon(Icons.Default.MovieCreation, null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export", color = palette.textPrimary)
                        }
                    }
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                item {
                    StatusPill(
                        label = feedbackMessage!!,
                        accent = SuccessEmerald,
                        icon = Icons.Default.CheckCircle,
                        testTag = "doctor_feedback_pill"
                    )
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                item {
                    StatusPill(
                        label = errorMessage!!,
                        accent = ErrorRose,
                        icon = Icons.Default.ErrorOutline
                    )
                }
            }

            // Final Quality Report Metrics
            if (activeReport != null) {
                item {
                    StudioCard {
                        Text(
                            "Final Quality Report",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReportStatBox("Checks", activeReport.totalChecks.toString(), palette.secondary, Modifier.weight(1f))
                            ReportStatBox("Passed", activeReport.passedCount.toString(), SuccessEmerald, Modifier.weight(1f))
                            ReportStatBox("Warnings", activeReport.warningCount.toString(), WarningAmber, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReportStatBox("Critical", activeReport.criticalCount.toString(), ErrorRose, Modifier.weight(1f))
                            ReportStatBox("Resolved", activeReport.resolvedCount.toString(), palette.primary, Modifier.weight(1f))
                            ReportStatBox("Remaining", activeReport.remainingCount.toString(), palette.gold, Modifier.weight(1f))
                        }
                    }
                }

                // Severity Filter Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedSeverity == null,
                            onClick = { selectedSeverity = null },
                            label = { Text("All (${activeReport.issues.size})") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("doctor_filter_all"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = palette.onPrimary
                            )
                        )
                        DoctorSeverity.entries.forEach { sev ->
                            val count = activeReport.issues.count { it.severity == sev }
                            FilterChip(
                                selected = selectedSeverity == sev,
                                onClick = { selectedSeverity = sev },
                                label = { Text("${sev.label} ($count)") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("doctor_filter_${sev.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = severityColor(sev).copy(alpha = 0.25f),
                                    selectedLabelColor = severityColor(sev)
                                )
                            )
                        }
                    }
                }

                // Diagnostic Issue Cards
                if (filteredIssues.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.CheckCircle,
                            title = "No items in this category",
                            subtitle = "Try switching the severity filter above to review all checks."
                        )
                    }
                } else {
                    items(filteredIssues, key = { it.id }) { issue ->
                        DoctorIssueCard(
                            issue = issue,
                            allowAutoFix = allowAutoFix,
                            onApplyAutoFix = {
                                val fixResult = AiEditDoctorEngine.applySafeFix(
                                    issue = issue,
                                    clips = editorState.clips,
                                    layers = editorState.layers,
                                    audioTracks = editorState.audioTracks,
                                    exportSettings = editorState.exportSettings
                                )
                                if (fixResult.applied) {
                                    onApplyFix(fixResult)
                                    resolvedCount += 1
                                    val updatedIssues = activeReport.issues.map {
                                        if (it.id == issue.id) it.copy(resolved = true) else it
                                    }
                                    val updatedReport = activeReport.copy(
                                        issues = updatedIssues,
                                        resolvedCount = resolvedCount
                                    )
                                    report = updatedReport
                                    scope.launch { featuresStore.saveDoctorReport(updatedReport) }
                                    feedbackMessage = "${fixResult.summary} (Undo available)"
                                } else {
                                    errorMessage = fixResult.summary
                                }
                            },
                            onJumpToTimestamp = onJumpToTimelineMs
                        )
                    }
                }

                // Checks performed disclosure (transparency — zero fake claims)
                item {
                    StudioCard {
                        Text(
                            "Executed Inspections",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        activeReport.checksPerformed.forEach { line ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, null, tint = palette.secondary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(line, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
            } else if (!isScanning) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.HealthAndSafety,
                        title = "Ready to inspect your project",
                        subtitle = "AI Edit Doctor checks text clipping, safe margins, contrast ratios, missing media/audio, timeline gaps, fonts, and export codecs."
                    )
                }
            }

            // Scan History
            if (reportHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, null, tint = palette.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan History", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        }
                        Text(
                            "Clear All",
                            style = MaterialTheme.typography.labelMedium,
                            color = ErrorRose,
                            modifier = Modifier
                                .clickable { scope.launch { featuresStore.clearAllReports() } }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                }
                items(reportHistory.take(5), key = { it.id }) { summary ->
                    DoctorHistoryRow(
                        summary = summary,
                        onDelete = { scope.launch { featuresStore.deleteReport(summary.id) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun DoctorHealthGauge(score: Int, isScanning: Boolean) {
    val palette = LocalStudioPalette.current
    val animated by animateFloatAsState(
        targetValue = (score / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "doctor_health_arc"
    )
    val ringColor = when {
        score >= 85 -> SuccessEmerald
        score >= 60 -> WarningAmber
        else -> ErrorRose
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(82.dp)
    ) {
        if (isScanning) {
            CircularProgressIndicator(
                color = palette.primary,
                trackColor = palette.borderSubtle,
                strokeWidth = 6.dp,
                modifier = Modifier.size(74.dp)
            )
        } else {
            Canvas(modifier = Modifier.size(76.dp)) {
                drawArc(
                    color = palette.borderSubtle,
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(ringColor, palette.secondary, ringColor)),
                    startAngle = 140f,
                    sweepAngle = 260f * animated,
                    useCenter = false,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (isScanning) "..." else "$score",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                "HEALTH",
                fontSize = 8.sp,
                color = palette.textTertiary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ReportStatBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val palette = LocalStudioPalette.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.secondaryBackground.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DoctorIssueCard(
    issue: DoctorIssue,
    allowAutoFix: Boolean,
    onApplyAutoFix: () -> Unit,
    onJumpToTimestamp: (Long) -> Unit
) {
    val palette = LocalStudioPalette.current
    val accent = if (issue.resolved) SuccessEmerald else severityColor(issue.severity)
    val icon = when {
        issue.resolved -> Icons.Default.CheckCircle
        issue.severity == DoctorSeverity.CRITICAL -> Icons.Default.ErrorOutline
        issue.severity == DoctorSeverity.WARNING -> Icons.Default.Warning
        issue.severity == DoctorSeverity.INFO -> Icons.Default.Info
        else -> Icons.Default.CheckCircle
    }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = issue.severity.label, tint = accent, modifier = Modifier.size(20.dp).padding(top = 2.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        issue.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = if (issue.resolved) "RESOLVED" else issue.severity.label.uppercase(),
                        accent = accent
                    )
                }
                Text(issue.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = issue.category.label, accent = palette.textTertiary)
                    val ts = issue.timelinePositionMs
                    if (ts != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.secondary.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, palette.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clickable { onJumpToTimestamp(ts) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Schedule, null, tint = palette.secondary, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(formatTimecode(ts), style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                            }
                        }
                    }
                }

                if (issue.severity != DoctorSeverity.PASSED && !issue.resolved) {
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "Suggestion: ${issue.recommendation}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                    if (issue.canAutoFix && allowAutoFix) {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onApplyAutoFix,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doctor_fix_${issue.fixType.name.lowercase()}")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(issue.fixLabel, fontWeight = FontWeight.SemiBold)
                        }
                    } else if (issue.manualGuidance.isNotBlank()) {
                        Text(
                            "Manual fix: ${issue.manualGuidance}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.gold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DoctorHistoryRow(summary: SavedDoctorReportSummary, onDelete: () -> Unit) {
    val palette = LocalStudioPalette.current
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(summary.projectTitle, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                Text(
                    "${fmt.format(Date(summary.scannedAtMs))} • Health ${summary.healthScore}/100 • ${summary.criticalCount} critical, ${summary.warningCount} warning, ${summary.resolvedCount} resolved",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, "Delete report", tint = palette.textTertiary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun severityColor(severity: DoctorSeverity): Color = when (severity) {
    DoctorSeverity.CRITICAL -> ErrorRose
    DoctorSeverity.WARNING -> WarningAmber
    DoctorSeverity.INFO -> Color(0xFF67DCEB)
    DoctorSeverity.PASSED -> SuccessEmerald
}
