package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExportHistoryRecord
import com.example.data.ImportCategory
import com.example.data.ImportedAssetRecord
import com.example.data.ImportedFontRecord
import com.example.data.LocalProjectRecord
import com.example.data.ProjectXmlCodec
import com.example.data.StorageUtils
import com.example.data.StudioLibraryStore
import com.example.data.XmlCompatibilityReport
import com.example.engine.PhotoProcessingEngine
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ImportCenterScreen(
    libraryStore: StudioLibraryStore,
    imports: List<ImportedAssetRecord>,
    onBack: () -> Unit,
    onOpenXmlImport: () -> Unit,
    onOpenMyFonts: () -> Unit,
    onOpenVideoWithUri: (Uri) -> Unit,
    onOpenPhotoWithUri: (Uri) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedFilter by remember { mutableStateOf<ImportCategory?>(null) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                var okCount = 0
                var failCount = 0
                uris.forEach { uri ->
                    val res = libraryStore.registerPickedAsset(context, uri, ImportCategory.VIDEO)
                    if (res.isSuccess) okCount++ else failCount++
                }
                val msg = if (failCount == 0) {
                    "Imported $okCount video(s)"
                } else {
                    "Imported $okCount video(s); $failCount failed"
                }
                onShowMessage(msg)
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = libraryStore.registerPickedAsset(context, uri, ImportCategory.PHOTO)
                res.fold(
                    onSuccess = { onShowMessage("Imported photo: ${it.displayName}") },
                    onFailure = { onShowMessage(it.message ?: "Photo import failed") }
                )
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = libraryStore.registerPickedAsset(context, uri, ImportCategory.AUDIO)
                res.fold(
                    onSuccess = { onShowMessage("Imported audio: ${it.displayName}") },
                    onFailure = { onShowMessage(it.message ?: "Audio import failed") }
                )
            }
        }
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = libraryStore.registerPickedAsset(context, uri, ImportCategory.STICKER)
                res.fold(
                    onSuccess = { onShowMessage("Imported graphic: ${it.displayName}") },
                    onFailure = { onShowMessage(it.message ?: "Sticker import failed") }
                )
            }
        }
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = libraryStore.importFontFromUri(context, uri)
                res.fold(
                    onSuccess = { onShowMessage("Added font \"${it.displayName}\" to My Fonts") },
                    onFailure = { onShowMessage(it.message ?: "Font import failed") }
                )
            }
        }
    }

    val filtered = remember(imports, selectedFilter) {
        if (selectedFilter == null) imports else imports.filter { it.category == selectedFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "Import Center",
            subtitle = "System file & media picker • No broad storage permission",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Import From Device",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImportActionTile(
                            icon = Icons.Default.MovieCreation,
                            label = "Videos",
                            subtitle = "MP4, MOV, MKV",
                            onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                            modifier = Modifier.weight(1f).testTag("import_videos_tile")
                        )
                        ImportActionTile(
                            icon = Icons.Default.Image,
                            label = "Photos",
                            subtitle = "JPG, PNG, WebP",
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f).testTag("import_photos_tile")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImportActionTile(
                            icon = Icons.Default.AudioFile,
                            label = "Audio",
                            subtitle = "MP3, WAV, AAC, M4A",
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f).testTag("import_audio_tile")
                        )
                        ImportActionTile(
                            icon = Icons.Default.FontDownload,
                            label = "Fonts",
                            subtitle = "TTF, OTF",
                            onClick = { fontPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-opentype", "*/*")) },
                            modifier = Modifier.weight(1f).testTag("import_fonts_tile")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImportActionTile(
                            icon = Icons.Default.StickyNote2,
                            label = "Stickers",
                            subtitle = "PNG, JPG, GIF, SVG",
                            onClick = { stickerPicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.weight(1f).testTag("import_stickers_tile")
                        )
                        ImportActionTile(
                            icon = Icons.Default.Code,
                            label = "XML Project",
                            subtitle = "Validate & relink",
                            onClick = onOpenXmlImport,
                            modifier = Modifier.weight(1f).testTag("import_xml_tile")
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Recent Imports (${filtered.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    TextButton(
                        onClick = onOpenMyFonts,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("My Fonts", color = CoralAccent)
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedFilter == null,
                            onClick = { selectedFilter = null },
                            label = { Text("All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoralAccent,
                                selectedLabelColor = ObsidianBlack
                            )
                        )
                    }
                    items(ImportCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedFilter == cat,
                            onClick = { selectedFilter = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoralAccent,
                                selectedLabelColor = ObsidianBlack
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.UploadFile,
                        title = "No imports yet",
                        subtitle = "Choose any category above to bring your own videos, photos, audio, fonts, stickers, or XML projects into Pro Editor.",
                        accent = CoralAccent,
                        testTag = "import_center_empty"
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val dateLabel = remember(item.importedAtMs) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(item.importedAtMs))
                    }
                    val icon = when (item.category) {
                        ImportCategory.VIDEO -> Icons.Default.MovieCreation
                        ImportCategory.PHOTO -> Icons.Default.Image
                        ImportCategory.AUDIO -> Icons.Default.AudioFile
                        ImportCategory.FONT -> Icons.Default.FontDownload
                        ImportCategory.STICKER -> Icons.Default.StickyNote2
                        ImportCategory.XML -> Icons.Default.Code
                    }
                    StudioCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            when (item.category) {
                                ImportCategory.VIDEO -> onOpenVideoWithUri(item.uri)
                                ImportCategory.PHOTO, ImportCategory.STICKER -> onOpenPhotoWithUri(item.uri)
                                ImportCategory.FONT -> onOpenMyFonts()
                                ImportCategory.XML -> onOpenXmlImport()
                                ImportCategory.AUDIO -> onShowMessage("Use Audio tool in Neo Video to add ${item.displayName}")
                            }
                        },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = item.category.label, tint = CoralAccent, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${item.category.label} • ${if (item.sizeBytes > 0) StorageUtils.formatBytes(item.sizeBytes) else "Linked"} • $dateLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    scope.launch { libraryStore.deleteImport(item.id) }
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove import", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportActionTile(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = CharcoalElevated,
        border = BorderStroke(0.8.dp, CharcoalOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = CoralAccent, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun MyFontsScreen(
    libraryStore: StudioLibraryStore,
    fonts: List<ImportedFontRecord>,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var deleteTarget by remember { mutableStateOf<ImportedFontRecord?>(null) }
    var renameTarget by remember { mutableStateOf<ImportedFontRecord?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val categories = listOf("All", "Custom", "Display", "Sans", "Script", "Urdu/Arabic")

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = libraryStore.importFontFromUri(
                    context = context,
                    uri = uri,
                    category = if (selectedCategory == "All") "Custom" else selectedCategory
                )
                res.fold(
                    onSuccess = { onShowMessage("Imported font: ${it.displayName}") },
                    onFailure = { onShowMessage(it.message ?: "Unable to import font") }
                )
            }
        }
    }

    val filtered = remember(fonts, searchQuery, selectedCategory) {
        fonts.filter { f ->
            val catOk = selectedCategory == "All" || f.category.equals(selectedCategory, ignoreCase = true)
            val qOk = searchQuery.isBlank() || f.displayName.contains(searchQuery.trim(), ignoreCase = true)
            catOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "My Fonts",
            subtitle = "${fonts.size} imported • Available in Neo Video & Photo",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GradientActionButton(
                    text = "Import Font (TTF / OTF)",
                    icon = Icons.Default.FontDownload,
                    onClick = {
                        fontPicker.launch(
                            arrayOf(
                                "font/*",
                                "application/x-font-ttf",
                                "application/x-font-opentype",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "my_fonts_import_button"
                )
            }
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search imported fonts...", color = TextTertiary) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("my_fonts_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoralAccent,
                                selectedLabelColor = ObsidianBlack
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.FontDownload,
                        title = "No custom fonts found",
                        subtitle = "Import .ttf or .otf fonts from Downloads or device storage. Imported fonts stay saved for all future projects.",
                        accent = CoralAccent,
                        testTag = "my_fonts_empty_state"
                    )
                }
            } else {
                items(filtered, key = { it.id }) { font ->
                    val composeFamily = remember(font.filePath) {
                        font.loadTypeface()?.let { FontFamily(it) } ?: FontFamily.Default
                    }
                    StudioCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (font.supportsArabicUrdu) "خاموشی کی آواز • Aa Bb" else "Aa Bb — ${font.displayName}",
                                    fontFamily = composeFamily,
                                    fontSize = 20.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${font.displayName} • ${font.extension} • ${font.category} • ${StorageUtils.formatBytes(font.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (font.supportsArabicUrdu) "Urdu / Arabic glyphs detected ✓" else "Latin subset only — no full Urdu/Arabic glyphs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (font.supportsArabicUrdu) SuccessEmerald else WarningAmber
                                )
                            }
                            IconButton(
                                onClick = {
                                    renameTarget = font
                                    renameDraft = font.displayName
                                },
                                modifier = Modifier.testTag("rename_font_${font.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Rename font", tint = TextPrimary, modifier = Modifier.size(19.dp))
                            }
                            IconButton(
                                onClick = { deleteTarget = font },
                                modifier = Modifier.testTag("delete_font_${font.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete font", tint = TextSecondary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = CharcoalElevated,
            title = { Text("Rename Font", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_font_input")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val draft = renameDraft
                    renameTarget = null
                    scope.launch {
                        val res = libraryStore.renameFont(target.id, draft)
                        res.fold(
                            onSuccess = { onShowMessage("Renamed font to ${it.displayName}") },
                            onFailure = { onShowMessage(it.message ?: "Unable to rename font") }
                        )
                    }
                }) { Text("Save", color = CoralAccent) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = CharcoalElevated,
            title = { Text("Delete Font?", color = ErrorRose) },
            text = { Text("Remove \"${target.displayName}\" from My Fonts? Existing projects referencing it will fall back cleanly.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { libraryStore.deleteFont(target.id) }
                    deleteTarget = null
                }) { Text("Delete", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
fun ExportHistoryScreen(
    libraryStore: StudioLibraryStore,
    exports: List<ExportHistoryRecord>,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "Export History",
            subtitle = "${exports.size} completed exports",
            onBack = onBack
        )

        if (exports.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = "No exports yet",
                    subtitle = "Completed videos and photos exported from Neo Video or Neo Photo will appear here for quick sharing.",
                    accent = CoralAccent,
                    testTag = "export_history_empty"
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(exports, key = { it.id }) { exp ->
                    val file = remember(exp.filePath) { File(exp.filePath) }
                    val fileExists = file.exists() && file.length() > 0L
                    val dateLabel = remember(exp.exportedAtMs) {
                        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date(exp.exportedAtMs))
                    }
                    StudioCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (exp.mediaType == "VIDEO") Icons.Default.MovieCreation else Icons.Default.Image,
                                    contentDescription = exp.mediaType,
                                    tint = CoralAccent
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    exp.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    buildString {
                                        append(exp.resolutionLabel)
                                        if (exp.fps > 0) append(" • ${exp.fps} FPS")
                                        if (exp.codec.isNotBlank()) append(" • ${exp.codec}")
                                        append(" • ${StorageUtils.formatBytes(exp.sizeBytes)}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralAccent
                                )
                                Text(
                                    "$dateLabel${if (!fileExists) " • Cache cleared" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                            if (fileExists) {
                                IconButton(onClick = {
                                    runCatching {
                                        PhotoProcessingEngine.shareExportedFile(context, file, exp.mimeType)
                                    }.onFailure {
                                        onShowMessage("Could not share file: ${it.message}")
                                    }
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Share export", tint = TextPrimary, modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(onClick = { scope.launch { libraryStore.deleteExportRecord(exp.id) } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove record", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun XmlImportScreen(
    libraryStore: StudioLibraryStore,
    onBack: () -> Unit,
    onImportAndOpenProject: (LocalProjectRecord) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var parsedProject by remember { mutableStateOf<LocalProjectRecord?>(null) }
    var compatReport by remember { mutableStateOf<XmlCompatibilityReport?>(null) }
    var originalXmlSavedPath by remember { mutableStateOf<String?>(null) }
    var xmlFileName by remember { mutableStateOf("") }
    var parseError by remember { mutableStateOf<String?>(null) }
    var missingItems by remember { mutableStateOf<List<ProjectXmlCodec.MissingMediaItem>>(emptyList()) }
    var relinkingItem by remember { mutableStateOf<ProjectXmlCodec.MissingMediaItem?>(null) }
    var isParsing by remember { mutableStateOf(false) }

    val relinkVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val item = relinkingItem
        relinkingItem = null
        val proj = parsedProject
        if (uri != null && item != null && proj != null) {
            val updated = when (item.kind) {
                ProjectXmlCodec.MissingMediaKind.VIDEO_CLIP -> {
                    val clips = proj.clips.map { if (it.id == item.targetId) it.copy(uri = uri) else it }
                    proj.copy(clips = clips, mediaUri = clips.firstOrNull()?.uri?.toString().orEmpty())
                }
                ProjectXmlCodec.MissingMediaKind.LAYER_IMAGE -> {
                    val layers = proj.layers.map { if (it.id == item.targetId) it.copy(imageUri = uri) else it }
                    proj.copy(layers = layers)
                }
                else -> proj
            }
            parsedProject = updated
            missingItems = missingItems.filterNot { it.targetId == item.targetId && it.kind == item.kind }
            onShowMessage("Relinked ${item.label} successfully.")
        }
    }

    val relinkDocPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val item = relinkingItem
        relinkingItem = null
        val proj = parsedProject
        if (uri != null && item != null && proj != null) {
            scope.launch {
                when (item.kind) {
                    ProjectXmlCodec.MissingMediaKind.AUDIO_TRACK -> {
                        val tracks = proj.audioTracks.map { if (it.id == item.targetId) it.copy(uri = uri) else it }
                        parsedProject = proj.copy(audioTracks = tracks)
                        missingItems = missingItems.filterNot { it.targetId == item.targetId && it.kind == item.kind }
                        onShowMessage("Relinked audio: ${item.label}")
                    }
                    ProjectXmlCodec.MissingMediaKind.CUSTOM_FONT -> {
                        val res = libraryStore.importFontFromUri(context, uri)
                        res.fold(
                            onSuccess = { rec ->
                                val layers = proj.layers.map {
                                    if (it.id == item.targetId) it.copy(customFontPath = rec.filePath) else it
                                }
                                parsedProject = proj.copy(layers = layers)
                                missingItems = missingItems.filterNot { it.targetId == item.targetId && it.kind == item.kind }
                                onShowMessage("Relinked font: ${rec.displayName}")
                            },
                            onFailure = { err ->
                                onShowMessage(err.message ?: "Selected font file is invalid.")
                            }
                        )
                    }
                    else -> Unit
                }
            }
        }
    }

    val xmlPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isParsing = true
            parseError = null
            parsedProject = null
            compatReport = null
            originalXmlSavedPath = null
            missingItems = emptyList()
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: throw IllegalStateException("Could not read selected XML file.")
                        if (content.isBlank()) throw IllegalArgumentException("Selected XML file is empty.")
                        val bundle = ProjectXmlCodec.analyzeAndImportXml(content).getOrThrow()
                        // Preserve original unmodified XML safely inside app storage
                        val backupDir = File(context.filesDir, "imported_xml_originals").apply { mkdirs() }
                        val backupFile = File(backupDir, "orig_${System.currentTimeMillis()}.xml")
                        backupFile.writeText(bundle.originalXml, Charsets.UTF_8)
                        val missing = ProjectXmlCodec.inspectMissingMedia(bundle.project, context)
                        Triple(bundle, missing, backupFile.absolutePath)
                    }
                }
                isParsing = false
                xmlFileName = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "Imported Project.xml" }
                res.fold(
                    onSuccess = { (bundle, missing, savedOrigPath) ->
                        parsedProject = bundle.project
                        compatReport = bundle.report
                        originalXmlSavedPath = savedOrigPath
                        missingItems = missing
                        scope.launch {
                            libraryStore.registerPickedAsset(context, uri, com.example.data.ImportCategory.XML)
                        }
                    },
                    onFailure = { err ->
                        parseError = err.message ?: "Invalid or unsupported XML project file."
                    }
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "Import XML Project",
            subtitle = "Validate schema, detect missing media & relink",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Supported XML Formats", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "• Pro Editor Native (<proEditorProject> v1): full lossless round-trip.\n• Alight Motion (<scene>): reconstructs video, image, text, audio & shape layers with transforms, keyframes, blend modes & supported effects, plus a full compatibility report.\n• Original uploaded XML is preserved unmodified in app storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    GradientActionButton(
                        text = if (isParsing) "Analyzing XML..." else "Select XML File",
                        icon = Icons.Default.FileOpen,
                        enabled = !isParsing,
                        onClick = { xmlPicker.launch(arrayOf("text/xml", "application/xml", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "xml_select_file_button"
                    )
                }
            }

            if (parseError != null) {
                item {
                    StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.6f)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = ErrorRose)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Compatibility Report: Unsupported / Invalid", style = MaterialTheme.typography.titleSmall, color = ErrorRose)
                                Spacer(Modifier.height(4.dp))
                                Text(parseError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }

            parsedProject?.let { proj ->
                item {
                    val report = compatReport
                    StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.55f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessEmerald)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "${report?.sourceFormat ?: "XML"}${if (!report?.sourceVersion.isNullOrBlank()) " (${report?.sourceVersion})" else ""} • $xmlFileName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralAccent
                                )
                            }
                            StatusPill(
                                label = if (missingItems.isEmpty()) "READY" else "${missingItems.size} MISSING",
                                accent = if (missingItems.isEmpty()) SuccessEmerald else WarningAmber
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (!report?.sceneSummary.isNullOrBlank()) {
                            Text(report!!.sceneSummary, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            "Clips: ${proj.clips.size} • Overlays/Text/Shapes: ${proj.layers.size} • Audio: ${proj.audioTracks.size} • Keyframes: ${report?.importedKeyframeCount ?: 0}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        if (originalXmlSavedPath != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Original XML preserved verbatim in app storage.",
                                style = MaterialTheme.typography.labelSmall,
                                color = SuccessEmerald
                            )
                        }
                    }
                }

                compatReport?.let { report ->
                    item {
                        StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = CharcoalOutline) {
                            Text("Compatibility Report", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            if (report.importedProperties.isNotEmpty()) {
                                Text(
                                    "Imported properties: ${report.importedProperties.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (report.importedLayerNames.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Reconstructed Timeline Layers (${report.importedLayerNames.size}):", style = MaterialTheme.typography.labelSmall, color = CoralAccent)
                                report.importedLayerNames.take(12).forEach { ln ->
                                    Text("• $ln", style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (report.importedLayerNames.size > 12) {
                                    Text("… and ${report.importedLayerNames.size - 12} more layers", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                            if (report.unsupportedEffects.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Unsupported effects (${report.unsupportedEffects.size}): ${report.unsupportedEffects.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber
                                )
                            }
                            if (report.unsupportedElements.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Unsupported elements: ${report.unsupportedElements.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber
                                )
                            }
                            if (report.manualAdjustmentNotes.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                report.manualAdjustmentNotes.forEach { note ->
                                    Text("Note: $note", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                if (missingItems.isNotEmpty()) {
                    item {
                        Text("Missing Media & Fonts (Tap to Relink)", style = MaterialTheme.typography.titleSmall, color = WarningAmber)
                    }
                    items(missingItems, key = { "${it.kind.name}_${it.targetId}" }) { item ->
                        StudioCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = WarningAmber.copy(0.45f),
                            onClick = {
                                relinkingItem = item
                                when (item.kind) {
                                    ProjectXmlCodec.MissingMediaKind.VIDEO_CLIP ->
                                        relinkVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    ProjectXmlCodec.MissingMediaKind.LAYER_IMAGE ->
                                        relinkVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    ProjectXmlCodec.MissingMediaKind.AUDIO_TRACK ->
                                        relinkDocPicker.launch(arrayOf("audio/*"))
                                    ProjectXmlCodec.MissingMediaKind.CUSTOM_FONT ->
                                        relinkDocPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
                                }
                            },
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.kind.label}: ${item.label}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text("Original file inaccessible — tap to choose replacement", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Icon(Icons.Default.Link, contentDescription = "Relink media", tint = CoralAccent)
                            }
                        }
                    }
                }

                item {
                    GradientActionButton(
                        text = "Open Project in Neo Video",
                        icon = Icons.Default.PlayArrow,
                        onClick = { onImportAndOpenProject(proj) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "xml_open_project_button"
                    )
                }
            }
        }
    }
}
