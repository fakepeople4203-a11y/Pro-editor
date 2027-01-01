package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LocalProjectRecord
import com.example.model.BuiltInFilter
import com.example.model.BuiltInStudioCatalog
import com.example.model.ColorPreset
import com.example.model.CreativeTemplate
import com.example.model.EditorProject
import com.example.model.StudioConfig
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassHeroCta
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ProEditorWordmark
import com.example.ui.components.QuickToolTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioAsyncAsset
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.YaseenEditXCreatorBadge
import com.example.ui.components.YaseenEditXCreatorMark
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.CharcoalOutlineSubtle
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SecondaryBackground
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.formatDuration
import androidx.compose.material.icons.filled.Upload
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontWeight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.UploadFile
import com.example.data.UserTemplateRecord

@Composable
fun HomeDashboardScreen(
    isGuestMode: Boolean,
    profile: UserProfile?,
    studioConfig: StudioConfig?,
    projectsState: CloudUiState<List<EditorProject>>,
    localProjects: List<LocalProjectRecord>,
    unreadNotifications: Int,
    onOpenVideoStudio: () -> Unit,
    onImportMedia: () -> Unit = onOpenVideoStudio,
    onOpenPhotoStudio: () -> Unit,
    onOpenAiTools: () -> Unit,
    onOpenEffectsStore: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenLocalProject: (LocalProjectRecord) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenAboutCreator: () -> Unit,
    onApplyTemplate: (CreativeTemplate) -> Unit,
    onOpenCollab: () -> Unit = onOpenProjects,
    onOpenUploadXml: () -> Unit = onOpenProjects,
    onOpenImportCenter: () -> Unit = onImportMedia,
    onOpenMyFonts: () -> Unit = onOpenSettings,
    onOpenExportHistory: () -> Unit = onOpenProjects,
    onOpenEmojiStudio: () -> Unit = onOpenSettings,
    onOpenEditDoctor: () -> Unit = onOpenAiTools,
    onOpenStyleDna: () -> Unit = onOpenAiTools,
    onOpenEmotionSync: () -> Unit = onOpenAiTools,
    onOpenTimeMachine: () -> Unit = onOpenProjects,
    onOpenMultiVersion: () -> Unit = onOpenProjects
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val showGuestInline = maxWidth >= 380.dp
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProEditorWordmark(
                            compact = true,
                            modifier = Modifier.weight(1f, fill = false).padding(end = 6.dp)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isGuestMode && showGuestInline) {
                                StatusPill(
                                    label = "GUEST • LOCAL",
                                    accent = TextSecondary,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                            IconButton(
                                onClick = onOpenPremium,
                                modifier = Modifier.testTag("home_premium_button")
                            ) {
                                Icon(
                                    Icons.Default.WorkspacePremium,
                                    "Membership",
                                    tint = GoldCreator,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = onOpenNotifications,
                                    modifier = Modifier.testTag("home_notifications_button")
                                ) {
                                    Icon(
                                        Icons.Default.Notifications,
                                        "Notifications",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                if (unreadNotifications > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 11.dp, end = 11.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(ErrorRose)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("home_settings_button")
                            ) {
                                Icon(
                                    Icons.Default.Settings,
                                    "Settings",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    if (isGuestMode && !showGuestInline) {
                        Spacer(Modifier.height(6.dp))
                        StatusPill(label = "GUEST • LOCAL", accent = TextSecondary)
                    }
                }
            }
            HorizontalDivider(thickness = 0.8.dp, color = CharcoalOutlineSubtle)
            Spacer(Modifier.height(14.dp))
        }

        // Clean 4-Card Primary Hub: NEO VIDEO, NEO PHOTO, COLLAB, UPLOAD XML
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Prominent Liquid Glass Hero CTA: New Video
                GlassHeroCta(
                    title = "New Video",
                    subtitle = "Multi-track timeline, AI Studio, Urdu & English text, 4K export",
                    icon = Icons.Default.MovieCreation,
                    onClick = onOpenVideoStudio,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_new_video_button"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryHubCard(
                        title = "NEO PHOTO",
                        subtitle = "Retouch & collage",
                        icon = Icons.Default.PhotoCamera,
                        onClick = onOpenPhotoStudio,
                        modifier = Modifier.weight(1f).testTag("home_new_photo_button")
                    )
                    PrimaryHubCard(
                        title = "COLLAB",
                        subtitle = "Share & feedback",
                        icon = Icons.Default.Groups,
                        onClick = onOpenCollab,
                        modifier = Modifier.weight(1f).testTag("home_collab_button")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryHubCard(
                        title = "UPLOAD XML",
                        subtitle = "Import & relink",
                        icon = Icons.Default.Code,
                        onClick = onOpenUploadXml,
                        modifier = Modifier.weight(1f).testTag("home_upload_xml_button")
                    )
                    PrimaryHubCard(
                        title = "NEW PROJECT",
                        subtitle = "Blank canvas",
                        icon = Icons.Default.Add,
                        onClick = onOpenVideoStudio,
                        modifier = Modifier.weight(1f).testTag("home_create_project_button")
                    )
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_import_media_button"),
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(12.dp),
                    onClick = onImportMedia
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = "Import Media", tint = SkyCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Import Media from Device",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Quick Tools Strip
        item {
            Spacer(Modifier.height(22.dp))
            SectionHeader(
                title = "Quick Tools",
                subtitle = if (isGuestMode) "Local workspace ready" else "Synced with your account",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickToolTile(Icons.Default.UploadFile, "Import Hub", SkyCyan, onOpenImportCenter, Modifier.width(96.dp))
                }
                item {
                    QuickToolTile(Icons.Default.FontDownload, "My Fonts", SkyCyan, onOpenMyFonts, Modifier.width(96.dp))
                }
                item {
                    QuickToolTile(Icons.Default.FilterVintage, "Filters", SkyCyan, onOpenEffectsStore, Modifier.width(96.dp))
                }
                item {
                    QuickToolTile(Icons.Default.AutoAwesome, "AI Lab", SkyCyan, onOpenAiTools, Modifier.width(96.dp))
                }
                item {
                    QuickToolTile(Icons.Default.History, "Exports", SkyCyan, onOpenExportHistory, Modifier.width(96.dp))
                }
                item {
                    QuickToolTile(Icons.Default.GridView, "Templates", SkyCyan, onOpenTemplates, Modifier.width(96.dp))
                }
                item {
                    QuickToolTile(
                        androidx.compose.material.icons.Icons.Default.SentimentSatisfiedAlt,
                        "Emojis",
                        ElectricViolet,
                        onOpenEmojiStudio,
                        Modifier.width(96.dp)
                    )
                }
            }
        }

        // Signature Studios Strip (AI Edit Doctor, Style DNA, Emotion Sync)
        item {
            Spacer(Modifier.height(22.dp))
            SectionHeader(
                title = "Signature Studios",
                subtitle = "Exclusive diagnostics, style identity & mood sync",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToolTile(
                    androidx.compose.material.icons.Icons.Default.AutoFixHigh,
                    "Edit Doctor",
                    SuccessEmerald,
                    onOpenEditDoctor,
                    Modifier.weight(1f).testTag("home_edit_doctor_button")
                )
                QuickToolTile(
                    androidx.compose.material.icons.Icons.Default.Palette,
                    "Style DNA",
                    ElectricViolet,
                    onOpenStyleDna,
                    Modifier.weight(1f).testTag("home_style_dna_button")
                )
                QuickToolTile(
                    androidx.compose.material.icons.Icons.Default.AutoAwesome,
                    "Emotion Sync",
                    SkyCyan,
                    onOpenEmotionSync,
                    Modifier.weight(1f).testTag("home_emotion_sync_button")
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToolTile(
                    Icons.Default.History,
                    "Time Machine",
                    SkyCyan,
                    onOpenTimeMachine,
                    Modifier.weight(1f).testTag("home_time_machine_button")
                )
                QuickToolTile(
                    androidx.compose.material.icons.Icons.Default.Layers,
                    "Versions",
                    ElectricViolet,
                    onOpenMultiVersion,
                    Modifier.weight(1f).testTag("home_versions_button")
                )
            }
        }

        // Featured Templates Carousel
        item {
            Spacer(Modifier.height(24.dp))
            SectionHeader(
                title = "Trending Templates",
                subtitle = "English, Urdu & Arabic typography ready",
                actionLabel = "See All",
                onActionClick = onOpenTemplates,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(BuiltInStudioCatalog.templates) { template ->
                    TemplatePreviewCard(template = template, onClick = { onApplyTemplate(template) })
                }
            }
        }

        // Recent Projects (local-first in Guest Mode, merged with cloud when signed in)
        item {
            Spacer(Modifier.height(24.dp))
            SectionHeader(
                title = "Recent Projects",
                subtitle = if (isGuestMode) {
                    "Saved privately on this device (no account required)"
                } else {
                    "Local drafts & cloud-synced workspace"
                },
                actionLabel = "Manage",
                onActionClick = onOpenProjects,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(10.dp))
            val recentLocal = localProjects.take(3)
            val cloudList = (projectsState as? CloudUiState.Success)?.data.orEmpty()
            val syncedIds = localProjects.mapNotNull { it.cloudProjectId }.toSet()
            val extraCloud = cloudList.filterNot { it.id in syncedIds }.take((3 - recentLocal.size).coerceAtLeast(0))

            if (recentLocal.isEmpty() && extraCloud.isEmpty()) {
                if (projectsState is CloudUiState.Loading && !isGuestMode) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SkyCyan, modifier = Modifier.size(28.dp))
                    }
                } else {
                    EmptyStateCard(
                        icon = Icons.Default.MovieCreation,
                        title = "Start your first edit",
                        subtitle = "Create a timeline project or import a video clip to save drafts locally on device.",
                        actionLabel = "Create New Project",
                        onActionClick = onOpenVideoStudio,
                        accent = SkyCyan,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        testTag = "home_empty_projects_card"
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    recentLocal.forEach { rec ->
                        ProjectSummaryRow(
                            project = rec.toEditorProject(),
                            updatedAtMs = rec.updatedAtMs,
                            layerCount = rec.layers.size,
                            badgeLabel = if (rec.cloudProjectId != null) "Synced" else "Local",
                            badgeColor = if (rec.cloudProjectId != null) SuccessEmerald else SkyCyan,
                            onOpen = { onOpenLocalProject(rec) }
                        )
                    }
                    extraCloud.forEach { proj ->
                        ProjectSummaryRow(
                            project = proj,
                            badgeLabel = "Cloud",
                            badgeColor = ElectricViolet,
                            onOpen = if (proj.projectType == "PHOTO") onOpenPhotoStudio else onOpenVideoStudio
                        )
                    }
                }
            }
        }

        // Creator Identity Banner
        item {
            Spacer(Modifier.height(24.dp))
            GlassCard(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(14.dp),
                onClick = onOpenAboutCreator
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    YaseenEditXCreatorMark(size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Created by Yaseen EditX", style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Official creator profile & brand identity", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Default.Star, null, tint = GoldCreator.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun TemplatePreviewCard(template: CreativeTemplate, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(162.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = CharcoalElevated,
        border = BorderStroke(0.8.dp, CharcoalOutline)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                StudioAsyncAsset(
                    resId = R.drawable.studio_template_warm_1798547507434,
                    contentDescription = template.title,
                    maxSizePx = 480,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(ObsidianBlack.copy(alpha = 0.45f))
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ObsidianBlack.copy(0.7f),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                ) {
                    Text(
                        text = template.aspectRatio.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (template.isPremium) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = GoldCreator,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    ) {
                        Text(
                            text = "PRO",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianBlack,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier.align(Alignment.Center).size(36.dp).clip(CircleShape)
                        .background(ObsidianBlack.copy(0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = template.defaultCaption,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                )
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(template.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${template.category} • ${template.durationLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeStatMiniCard(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = CharcoalBase,
        border = BorderStroke(1.dp, CharcoalOutlineSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun formatUpdatedTimestamp(ms: Long?): String? {
    if (ms == null || ms <= 0L) return null
    val diffMin = ((System.currentTimeMillis() - ms) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1 -> "Just now"
        diffMin < 60 -> "${diffMin}m ago"
        diffMin < 60 * 24 -> "${diffMin / 60}h ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ms))
    }
}

@Composable
private fun ProjectSummaryRow(
    project: EditorProject,
    onOpen: () -> Unit,
    updatedAtMs: Long? = null,
    layerCount: Int = 0,
    badgeLabel: String? = null,
    badgeColor: Color = SkyCyan,
    onRename: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    StudioCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val isPhoto = project.projectType == "PHOTO"
                val accent = if (isPhoto) SkyCyan else ElectricViolet
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CharcoalHigh)
                        .border(0.8.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        if (isPhoto) Icons.Default.PhotoCamera else Icons.Default.MovieCreation,
                        contentDescription = project.projectType,
                        tint = TextPrimary.copy(alpha = 0.9f),
                        modifier = Modifier.align(Alignment.Center).size(20.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = ObsidianBlack.copy(0.78f),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    ) {
                        Text(
                            text = if (isPhoto) project.aspectRatio else formatDuration(project.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            project.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (badgeLabel != null) {
                            StatusPill(label = badgeLabel, accent = badgeColor)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    val timeStr = formatUpdatedTimestamp(updatedAtMs)
                    val metaParts = buildList {
                        add(project.aspectRatio)
                        add("${project.clipCount} clips")
                        if (layerCount > 0) add("${layerCount}L")
                        if (timeStr != null) add(timeStr)
                    }.joinToString(" • ")
                    Text(
                        metaParts,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(project.adjustmentsSummary, style = MaterialTheme.typography.bodySmall, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onRename != null || onDuplicate != null || onDelete != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onRename != null) {
                        IconButton(onClick = onRename, modifier = Modifier.testTag("project_rename_button")) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename project", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onDuplicate != null) {
                        IconButton(onClick = onDuplicate, modifier = Modifier.testTag("project_duplicate_button")) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate project", tint = SkyCyan, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("project_delete_button")) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = ErrorRose, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryHubCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    featured: Boolean = false
) {
    GlassCard(
        modifier = modifier.heightIn(min = 96.dp),
        cornerRadius = 18.dp,
        borderColor = if (featured) SkyCyan.copy(alpha = 0.48f) else Color.Unspecified,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalHigh)
                    .border(0.8.dp, if (featured) SkyCyan.copy(alpha = 0.35f) else CharcoalOutline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = SkyCyan, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.3.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MyProjectsScreen(
    isGuestMode: Boolean,
    projectsState: CloudUiState<List<EditorProject>>,
    localProjects: List<LocalProjectRecord>,
    onBack: () -> Unit,
    onNewVideo: () -> Unit,
    onNewPhoto: () -> Unit,
    onOpenLocalProject: (LocalProjectRecord) -> Unit,
    onRenameLocalProject: (String, String) -> Unit,
    onDuplicateLocalProject: (String) -> Unit,
    onDeleteLocalProject: (String) -> Unit,
    onDeleteCloudProject: (String) -> Unit,
    onOpenUploadXml: () -> Unit = onNewVideo,
    showBackButton: Boolean = true
) {
    var renameTarget by remember { mutableStateOf<LocalProjectRecord?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteLocalTarget by remember { mutableStateOf<LocalProjectRecord?>(null) }
    var deleteCloudTarget by remember { mutableStateOf<EditorProject?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("All") }
    var sortMode by remember { mutableStateOf("Recent") }

    val cloudProjects = (projectsState as? CloudUiState.Success)?.data.orEmpty()
    val syncedCloudIds = remember(localProjects) { localProjects.mapNotNull { it.cloudProjectId }.toSet() }
    val unlinkedCloudProjects = remember(cloudProjects, syncedCloudIds) {
        cloudProjects.filterNot { it.id in syncedCloudIds }
    }

    val filteredLocal = remember(localProjects, searchQuery, filterTab, sortMode) {
        val base = localProjects.filter { rec ->
            val qOk = searchQuery.isBlank() || rec.title.contains(searchQuery.trim(), ignoreCase = true)
            val tabOk = when (filterTab) {
                "Video" -> rec.projectType != "PHOTO"
                "Photo" -> rec.projectType == "PHOTO"
                "Drafts" -> rec.cloudProjectId == null
                "Imported" -> rec.id.startsWith("xml_") || rec.title.contains("xml", ignoreCase = true) || rec.title.contains("import", ignoreCase = true)
                else -> true
            }
            qOk && tabOk
        }
        when (sortMode) {
            "Name" -> base.sortedBy { it.title.lowercase() }
            "Duration" -> base.sortedByDescending { it.durationMs }
            else -> base.sortedByDescending { it.updatedAtMs }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(
            title = "Projects",
            subtitle = if (isGuestMode) "${localProjects.size} saved on device" else "Local & cloud-synced edits",
            onBack = if (showBackButton) onBack else null
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientActionButton("New Video", onNewVideo, Modifier.weight(1f), Icons.Default.MovieCreation, testTag = "projects_new_video")
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(0.8.dp, CharcoalOutline),
                    modifier = Modifier.weight(0.9f).height(48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onNewPhoto)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.PhotoCamera, null, tint = SkyCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Photo", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(0.8.dp, CharcoalOutline),
                    modifier = Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenUploadXml)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Code, "Import XML", tint = SkyCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search projects...", color = TextTertiary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                trailingIcon = {
                    IconButton(onClick = {
                        sortMode = when (sortMode) {
                            "Recent" -> "Name"
                            "Name" -> "Duration"
                            else -> "Recent"
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort: $sortMode", tint = SkyCyan)
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Recent", "Video", "Photo", "Drafts", "Imported")) { tab ->
                    FilterChip(
                        selected = filterTab == tab,
                        onClick = { filterTab = tab },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SkyCyan,
                            selectedLabelColor = ObsidianBlack
                        )
                    )
                }
            }
        }

        if (filteredLocal.isEmpty() && unlinkedCloudProjects.isEmpty()) {
            when {
                !isGuestMode && projectsState is CloudUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SkyCyan)
                    }
                }
                !isGuestMode && projectsState is CloudUiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(projectsState.message, color = ErrorRose, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                else -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.FolderOpen, null, tint = TextTertiary, modifier = Modifier.size(52.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (localProjects.isEmpty()) "No saved projects yet" else "No matching projects",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                if (localProjects.isEmpty()) "Tap New Video, Photo, or Import XML to start." else "Try clearing your search or switching category filters.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredLocal.isNotEmpty()) {
                    item {
                        Text(
                            text = "On this device (${filteredLocal.size}) • Sorted by $sortMode",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                        )
                    }
                    items(filteredLocal, key = { it.id }) { rec ->
                        ProjectSummaryRow(
                            project = rec.toEditorProject(),
                            updatedAtMs = rec.updatedAtMs,
                            layerCount = rec.layers.size,
                            badgeLabel = if (rec.cloudProjectId != null) "Synced" else "Local",
                            badgeColor = if (rec.cloudProjectId != null) SuccessEmerald else SkyCyan,
                            onOpen = { onOpenLocalProject(rec) },
                            onRename = {
                                renameTarget = rec
                                renameDraft = rec.title
                            },
                            onDuplicate = { onDuplicateLocalProject(rec.id) },
                            onDelete = { deleteLocalTarget = rec }
                        )
                    }
                }
                if (unlinkedCloudProjects.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        SectionHeader(
                            title = "Cloud Projects (${unlinkedCloudProjects.size})",
                            subtitle = "Saved in your Google account"
                        )
                    }
                    items(unlinkedCloudProjects, key = { "cloud_${it.id}" }) { proj ->
                        ProjectSummaryRow(
                            project = proj,
                            badgeLabel = "Cloud",
                            badgeColor = ElectricViolet,
                            onOpen = if (proj.projectType == "PHOTO") onNewPhoto else onNewVideo,
                            onDelete = { deleteCloudTarget = proj }
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = CharcoalElevated,
            title = { Text("Rename Project", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(100) },
                    label = { Text("Project Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_project_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameDraft.trim().isNotBlank()) {
                            onRenameLocalProject(target.id, renameDraft.trim())
                            renameTarget = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_rename_project_button")
                ) { Text("Save", color = SkyCyan) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    deleteLocalTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteLocalTarget = null },
            containerColor = CharcoalElevated,
            title = { Text("Delete Project?", color = ErrorRose) },
            text = {
                Text(
                    "Remove \"${target.title}\" from this device? This cannot be undone.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteLocalProject(target.id)
                        deleteLocalTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_project_button")
                ) { Text("Delete", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { deleteLocalTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    deleteCloudTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCloudTarget = null },
            containerColor = CharcoalElevated,
            title = { Text("Delete Cloud Project?", color = ErrorRose) },
            text = {
                Text(
                    "Remove \"${target.title}\" from your Google account?",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCloudProject(target.id)
                    deleteCloudTarget = null
                }) { Text("Delete", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCloudTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
fun TemplatesLibraryScreen(
    onBack: () -> Unit,
    onSelectTemplate: (CreativeTemplate) -> Unit,
    userTemplates: List<UserTemplateRecord> = emptyList(),
    onDeleteUserTemplate: (String) -> Unit = {}
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    val categories = remember {
        listOf("All", "My Templates") + BuiltInStudioCatalog.templates.map { it.category }.distinct()
    }
    val filtered = remember(selectedCategory, searchQuery) {
        BuiltInStudioCatalog.templates.filter { t ->
            val catOk = selectedCategory == "All" || t.category == selectedCategory
            val qOk = searchQuery.isBlank() || t.title.contains(searchQuery.trim(), ignoreCase = true) ||
                t.category.contains(searchQuery.trim(), ignoreCase = true)
            selectedCategory != "My Templates" && catOk && qOk
        }
    }
    val filteredUser = remember(userTemplates, searchQuery, selectedCategory) {
        if (selectedCategory != "My Templates" && selectedCategory != "All") emptyList()
        else userTemplates.filter {
            searchQuery.isBlank() || it.title.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(title = "Templates", subtitle = "Tap any template to open in Neo Video", onBack = onBack)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search templates...", color = TextTertiary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SkyCyan,
                        selectedLabelColor = ObsidianBlack
                    )
                )
            }
        }
        if (selectedCategory == "My Templates" && filteredUser.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Default.GridView,
                    title = "No saved templates yet",
                    subtitle = "Save any edited project as a reusable template to see it here.",
                    accent = SkyCyan
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredUser, key = { "u_${it.id}" }) { ut ->
                    StudioCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ut.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = { onDeleteUserTemplate(ut.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete template", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text("${ut.aspectRatio} • ${ut.category}", style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                    }
                }
                items(filtered) { template ->
                    TemplatePreviewCard(template = template, onClick = { onSelectTemplate(template) })
                }
            }
        }
    }
}

@Composable
fun EffectsAndFiltersStoreScreen(
    customPresets: List<ColorPreset>,
    onBack: () -> Unit,
    onApplyFilter: (BuiltInFilter) -> Unit
) {
    var selectedCat by remember { mutableStateOf("All") }
    val categories = BuiltInStudioCatalog.filterCategories
    val itemsList = remember(selectedCat) {
        if (selectedCat == "All") BuiltInStudioCatalog.filters
        else BuiltInStudioCatalog.filters.filter { it.category == selectedCat }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(title = "Effects & LUT Store", subtitle = "Preview & apply cinematic color packs", onBack = onBack)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet,
                        selectedLabelColor = ObsidianBlack
                    )
                )
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(itemsList) { filter ->
                StudioCard(modifier = Modifier.fillMaxWidth(), onClick = { onApplyFilter(filter) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(filter.swatchColors))
                        ) {
                            Icon(Icons.Default.Palette, null, tint = TextPrimary.copy(0.85f), modifier = Modifier.align(Alignment.Center))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(filter.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (filter.isPremium) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(shape = RoundedCornerShape(4.dp), color = GoldCreator) {
                                        Text("PRO", style = MaterialTheme.typography.labelSmall, color = ObsidianBlack, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                            }
                            Text(filter.category, style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                            Text(filter.grade.summary(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Icon(Icons.Default.AutoFixHigh, "Apply filter", tint = ElectricViolet)
                    }
                }
            }

            if (customPresets.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    SectionHeader(title = "Your Saved Custom LUTs", subtitle = "Synced across devices")
                }
                items(customPresets, key = { it.id }) { preset ->
                    StudioCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onApplyFilter(
                                BuiltInFilter(
                                    id = preset.id,
                                    name = preset.name,
                                    category = "Custom",
                                    isPremium = false,
                                    grade = com.example.model.ColorGradeState(
                                        presetName = preset.name,
                                        brightness = preset.brightness.toFloat(),
                                        contrast = preset.contrast.toFloat(),
                                        saturation = preset.saturation.toFloat(),
                                        exposure = preset.exposure.toFloat(),
                                        temperature = preset.temperature.toFloat(),
                                        tint = preset.tint.toFloat(),
                                        vignette = preset.vignette.toFloat(),
                                        sharpen = preset.sharpen.toFloat(),
                                        fade = preset.fade.toFloat(),
                                        grain = preset.grain.toFloat()
                                    ),
                                    swatchColors = listOf(ElectricViolet, SkyCyan)
                                )
                            )
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FilterVintage, null, tint = SkyCyan)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(preset.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Custom Saved Preset", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
    }
}
