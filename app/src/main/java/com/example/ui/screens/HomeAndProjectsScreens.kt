package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ProEditorWordmark
import com.example.ui.components.QuickToolTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioAsyncAsset
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.YaseenEditsCreatorBadge
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.CharcoalOutlineSubtle
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.ObsidianBlack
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
    onApplyTemplate: (CreativeTemplate) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ProEditorWordmark(compact = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenPremium,
                        modifier = Modifier.testTag("home_premium_button")
                    ) {
                        Icon(Icons.Default.WorkspacePremium, "Membership", tint = GoldCreator)
                    }
                    Box {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_button")
                        ) {
                            Icon(Icons.Default.Notifications, "Notifications", tint = TextPrimary)
                        }
                        if (unreadNotifications > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 10.dp, end = 10.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(ErrorRose)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, "Settings", tint = TextPrimary)
                    }
                }
            }
        }

        // Hero Studio Card with Create Project, Import Media & Photo Studio actions
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(216.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(CharcoalElevated)
            ) {
                StudioAsyncAsset(
                    resId = R.drawable.img_home_banner_1798289424328,
                    contentDescription = "Pro Editor creative hero",
                    maxSizePx = 960,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(ObsidianBlack.copy(0.55f), ObsidianBlack.copy(0.84f), ObsidianBlack.copy(0.95f))
                        )
                    )
                )
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        YaseenEditsCreatorBadge(onClick = onOpenAboutCreator)
                        StatusPill(
                            label = if (isGuestMode) "GUEST • LOCAL" else "${profile?.aiCredits ?: 25} AI CR",
                            accent = SkyCyan
                        )
                    }
                    Column {
                        Text(
                            text = if (isGuestMode) {
                                "Pro Studio Workspace"
                            } else {
                                "Welcome, ${profile?.displayName?.substringBefore(" ") ?: "Creator"}"
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = studioConfig?.announcement
                                ?: if (isGuestMode) {
                                    "Multi-track editing, grading, masks & MP4 export saved on device."
                                } else {
                                    "Multi-track editing, pro LUTs & cloud project sync."
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GradientActionButton(
                                text = "New Project",
                                icon = Icons.Default.Add,
                                onClick = onOpenVideoStudio,
                                modifier = Modifier.weight(1.15f).height(48.dp),
                                testTag = "home_new_video_button"
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CharcoalElevated.copy(0.94f),
                                border = BorderStroke(1.dp, SkyCyan.copy(0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("home_import_media_button")
                                    .clickable(onClick = onImportMedia)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Default.Upload, null, tint = SkyCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Import", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CharcoalElevated.copy(0.94f),
                                border = BorderStroke(1.dp, ElectricViolet.copy(0.55f)),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("home_new_photo_button")
                                    .clickable(onClick = onOpenPhotoStudio)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(Icons.Default.PhotoCamera, null, tint = ElectricViolet, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Photo", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val cloudCount = (projectsState as? CloudUiState.Success)?.data?.size ?: 0
                HomeStatMiniCard("${localProjects.size}", "Local Drafts", SkyCyan, Modifier.weight(1f))
                HomeStatMiniCard(if (isGuestMode) "OFFLINE" else "$cloudCount", if (isGuestMode) "Storage Mode" else "Cloud Synced", ElectricViolet, Modifier.weight(1f))
                HomeStatMiniCard("M3", "Render Engine", SuccessEmerald, Modifier.weight(1f))
            }
        }

        // Quick Tools Grid
        item {
            Spacer(Modifier.height(22.dp))
            SectionHeader(
                title = "Creative Suite",
                subtitle = "Every tool launches a real working module",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToolTile(Icons.Default.MovieCreation, "Video", ElectricViolet, onOpenVideoStudio, Modifier.weight(1f), "Media3")
                QuickToolTile(Icons.Default.ColorLens, "Photo", SkyCyan, onOpenPhotoStudio, Modifier.weight(1f), "Collage")
                QuickToolTile(Icons.Default.AutoAwesome, "AI Lab", GoldCreator, onOpenAiTools, Modifier.weight(1f), "Gemini")
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToolTile(Icons.Default.FilterVintage, "LUTs", Color(0xFFEC4899), onOpenEffectsStore, Modifier.weight(1f), "8+ Looks")
                QuickToolTile(Icons.Default.GridView, "Templates", SuccessEmerald, onOpenTemplates, Modifier.weight(1f), "RTL Ready")
                QuickToolTile(
                    Icons.Default.FolderOpen,
                    "Projects",
                    Color(0xFFF59E0B),
                    onOpenProjects,
                    Modifier.weight(1f),
                    if (isGuestMode) "On Device" else "Cloud + Local"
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
            StudioCard(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                borderColor = GoldCreator.copy(alpha = 0.4f),
                onClick = onOpenAboutCreator
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StudioAsyncAsset(
                        resId = R.drawable.img_creator_logo_1798289425501,
                        contentDescription = "Yaseen Edits logo",
                        maxSizePx = 192,
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("OFFICIAL CREATOR IDENTITY", style = MaterialTheme.typography.labelSmall, color = GoldCreator)
                        Text("Created by Yaseen Edits", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Tap to explore developer story & branding controls", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Icon(Icons.Default.Star, null, tint = GoldCreator)
                }
            }
        }
    }
}

@Composable
private fun TemplatePreviewCard(template: CreativeTemplate, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(168.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = CharcoalElevated,
        border = BorderStroke(1.dp, CharcoalOutline)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                StudioAsyncAsset(
                    resId = R.drawable.img_template_cinema_1798289424920,
                    contentDescription = template.title,
                    maxSizePx = 480,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(template.accentColor.copy(0.28f), ObsidianBlack.copy(0.86f)))
                    )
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
            Column(Modifier.padding(10.dp)) {
                Text(template.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${template.category} • ${template.durationLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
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
                // Rich aspect-aware thumbnail tile
                Box(
                    modifier = Modifier
                        .size(width = 74.dp, height = 56.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.28f), CharcoalHigh)
                            )
                        )
                ) {
                    Icon(
                        if (isPhoto) Icons.Default.PhotoCamera else Icons.Default.MovieCreation,
                        contentDescription = project.projectType,
                        tint = TextPrimary.copy(alpha = 0.9f),
                        modifier = Modifier.align(Alignment.Center).size(22.dp)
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
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onRename != null) {
                        IconButton(onClick = onRename, modifier = Modifier.testTag("project_rename_button")) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename project", tint = TextSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (onDuplicate != null) {
                        IconButton(onClick = onDuplicate, modifier = Modifier.testTag("project_duplicate_button")) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate project", tint = SkyCyan, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("project_delete_button")) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = ErrorRose, modifier = Modifier.size(20.dp))
                        }
                    }
                }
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
    onDeleteCloudProject: (String) -> Unit
) {
    var renameTarget by remember { mutableStateOf<LocalProjectRecord?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteLocalTarget by remember { mutableStateOf<LocalProjectRecord?>(null) }
    var deleteCloudTarget by remember { mutableStateOf<EditorProject?>(null) }

    val cloudProjects = (projectsState as? CloudUiState.Success)?.data.orEmpty()
    val syncedCloudIds = remember(localProjects) { localProjects.mapNotNull { it.cloudProjectId }.toSet() }
    val unlinkedCloudProjects = remember(cloudProjects, syncedCloudIds) {
        cloudProjects.filterNot { it.id in syncedCloudIds }
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        StudioTopBar(
            title = "My Projects",
            subtitle = if (isGuestMode) "Stored locally on device" else "Local & cloud-synced edits",
            onBack = onBack
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GradientActionButton("New Video", onNewVideo, Modifier.weight(1f), Icons.Default.MovieCreation, testTag = "projects_new_video")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalElevated,
                border = BorderStroke(1.dp, SkyCyan.copy(0.5f)),
                modifier = Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onNewPhoto)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.PhotoCamera, null, tint = SkyCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("New Photo", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
            }
        }

        if (localProjects.isEmpty() && unlinkedCloudProjects.isEmpty()) {
            when {
                !isGuestMode && projectsState is CloudUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricViolet)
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
                            Icon(Icons.Default.FolderOpen, null, tint = TextTertiary, modifier = Modifier.size(56.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("No saved projects yet", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text("Tap New Video or New Photo to start editing.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (localProjects.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "On This Device (${localProjects.size})",
                            subtitle = "Tap any project to reopen, rename, duplicate, or delete"
                        )
                    }
                    items(localProjects, key = { it.id }) { rec ->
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
    onSelectTemplate: (CreativeTemplate) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Reels", "Typography", "Intros", "Outros", "Vlogs")
    val filtered = remember(selectedCategory) {
        if (selectedCategory == "All") BuiltInStudioCatalog.templates
        else BuiltInStudioCatalog.templates.filter { it.category == selectedCategory }
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        StudioTopBar(title = "Templates Library", subtitle = "Tap any template to load into studio", onBack = onBack)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet,
                        selectedLabelColor = TextPrimary
                    )
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered) { template ->
                TemplatePreviewCard(template = template, onClick = { onSelectTemplate(template) })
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
    val categories = listOf("All", "Cinema", "Film", "Warm", "Moody", "Portrait")
    val itemsList = remember(selectedCat) {
        if (selectedCat == "All") BuiltInStudioCatalog.filters
        else BuiltInStudioCatalog.filters.filter { it.category == selectedCat }
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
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
                        selectedLabelColor = TextPrimary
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
