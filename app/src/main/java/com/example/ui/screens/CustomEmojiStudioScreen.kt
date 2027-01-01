package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CustomEmojiAsset
import com.example.data.CustomEmojiPack
import com.example.data.CustomEmojiStore
import com.example.data.EmojiAssetFormat
import com.example.engine.CustomEmojiRenderer
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.SuccessEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class EmojiQuickFilter(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    RECENT("Recent"),
    ANIMATED("Animated")
}

@Composable
fun CustomEmojiStudioScreen(
    store: CustomEmojiStore,
    onBack: () -> Unit,
    onAddStickerToEditor: (CustomEmojiAsset) -> Unit = {},
    onCopyInlineToken: (String) -> Unit = {},
    defaultEmojiStyle: String = "ANDROID",
    onChangeEmojiStyle: (String) -> Unit = {},
    onAddIosStickerToEditor: ((com.example.data.IosEmojiEntry) -> Unit)? = null
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val packs by store.packs.collectAsStateWithLifecycle()
    val favoriteIds by store.favoriteIds.collectAsStateWithLifecycle()
    val recentIds by store.recentIds.collectAsStateWithLifecycle()
    var studioTabMode by remember(defaultEmojiStyle) {
        mutableStateOf(com.example.data.EmojiStyleMode.fromId(defaultEmojiStyle))
    }
    var showCustomPacksView by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var quickFilter by remember { mutableStateOf(EmojiQuickFilter.ALL) }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedPackId by remember { mutableStateOf<String?>(null) }

    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var showCreatePackDialog by remember { mutableStateOf(false) }
    var editingPack by remember { mutableStateOf<CustomEmojiPack?>(null) }
    var deletingPack by remember { mutableStateOf<CustomEmojiPack?>(null) }
    var inspectingEmoji by remember { mutableStateOf<CustomEmojiAsset?>(null) }

    // Drive lightweight animation clock for GIF / Lottie previews
    var animTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(80L)
            animTimeMs += 80L
        }
    }

    val selectedPack = packs.firstOrNull { it.id == selectedPackId }
    val categories = remember(packs) { store.categories() }

    val displayedEmojis = remember(packs, favoriteIds, recentIds, searchQuery, quickFilter, selectedCategory, selectedPackId) {
        val base = when (quickFilter) {
            EmojiQuickFilter.FAVORITES -> store.favoriteEmojis()
            EmojiQuickFilter.RECENT -> store.recentEmojis()
            EmojiQuickFilter.ANIMATED -> store.searchEmojis(searchQuery, selectedCategory, selectedPackId, animatedOnly = true)
            EmojiQuickFilter.ALL -> store.searchEmojis(searchQuery, selectedCategory, selectedPackId, animatedOnly = false)
        }
        val q = searchQuery.trim().lowercase()
        base.filter { e ->
            val catOk = selectedCategory == "All" || e.category.equals(selectedCategory, ignoreCase = true)
            val packOk = selectedPackId == null || e.packId == selectedPackId
            val qOk = q.isBlank() ||
                e.name.lowercase().contains(q) ||
                e.shortcode.lowercase().contains(q) ||
                e.category.lowercase().contains(q) ||
                e.tags.any { it.lowercase().contains(q) }
            catOk && packOk && qOk
        }
    }

    val assetImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val targetId = selectedPack?.takeIf { !it.isBuiltIn }?.id.orEmpty()
                val res = store.importEmojiAssetFromUri(
                    context = context,
                    uri = uri,
                    packId = targetId,
                    category = selectedPack?.category ?: "Custom"
                )
                res.onSuccess { asset ->
                    selectedPackId = asset.packId
                    statusBanner = "Imported \"${asset.name}\" (${asset.format.label})" to false
                }.onFailure { err ->
                    statusBanner = (err.localizedMessage ?: "Import failed.") to true
                }
            }
        }
    }

    val zipImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = store.importEmojiPackZip(context, uri)
                res.onSuccess { pack ->
                    selectedPackId = pack.id
                    statusBanner = "Imported pack \"${pack.name}\" (${pack.emojis.size} emojis)" to false
                }.onFailure { err ->
                    statusBanner = (err.localizedMessage ?: "ZIP pack import failed.") to true
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "Custom Emoji Studio",
            subtitle = "Independent library • PNG, WebP, GIF & Lottie",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Honest capability & privacy info banner
            item {
                StudioCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = palette.primary.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(palette.primary.copy(0.28f), palette.secondary.copy(0.22f))
                                        )
                                    )
                            ) {
                                Icon(
                                    Icons.Default.SentimentSatisfiedAlt,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "${packs.size} Packs • ${packs.sumOf { it.emojis.size }} Emojis",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    "Original starter packs + local imports stored privately on device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        StatusPill(label = "LOCAL", accent = palette.secondary)
                    }

                    Spacer(Modifier.height(12.dp))

                    // Action row: Import Asset, Import ZIP, New Pack
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                assetImportLauncher.launch(
                                    arrayOf("image/png", "image/webp", "image/gif", "application/json", "*/*")
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("emoji_import_asset_button")
                        ) {
                            Icon(Icons.Default.UploadFile, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                zipImportLauncher.launch(
                                    arrayOf("application/zip", "application/octet-stream", "*/*")
                                )
                            },
                            border = BorderStroke(1.dp, palette.secondary.copy(0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.secondary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("emoji_import_zip_button")
                        ) {
                            Icon(Icons.Default.FolderZip, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ZIP Pack", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { showCreatePackDialog = true },
                            border = BorderStroke(1.dp, palette.border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("emoji_create_pack_button")
                        ) {
                            Icon(Icons.Default.CreateNewFolder, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Pack", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    EmojiStyleSelectorBar(
                        selectedMode = studioTabMode,
                        onSelectMode = { mode ->
                            studioTabMode = mode
                            showCustomPacksView = false
                            onChangeEmojiStyle(mode.id)
                            statusBanner = "Active emoji style: ${mode.label}" to false
                        }
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !showCustomPacksView,
                            onClick = { showCustomPacksView = false },
                            label = { Text("${studioTabMode.label} Pack (112)") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("emoji_studio_tab_style_pack")
                        )
                        FilterChip(
                            selected = showCustomPacksView,
                            onClick = { showCustomPacksView = true },
                            label = { Text("Custom Packs (${packs.size})") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.secondary.copy(alpha = 0.25f), selectedLabelColor = palette.secondary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("emoji_studio_tab_custom_packs")
                        )
                    }

                    statusBanner?.let { (msg, isError) ->
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = (if (isError) ErrorRose else SuccessEmerald).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, (if (isError) ErrorRose else SuccessEmerald).copy(0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    msg,
                                    color = if (isError) ErrorRose else SuccessEmerald,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { statusBanner = null }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss message",
                                        tint = if (isError) ErrorRose else SuccessEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search emojis, shortcodes, or tags...", color = palette.textTertiary) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = palette.textSecondary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, "Clear search", tint = palette.textSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.cardSurfaceSolid.copy(alpha = 0.85f),
                        unfocusedContainerColor = palette.cardSurfaceSolid.copy(alpha = 0.7f),
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emoji_search_input")
                )
            }

            // Quick filter chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmojiQuickFilter.entries.forEach { f ->
                        val active = quickFilter == f
                        FilterChip(
                            selected = active,
                            onClick = { quickFilter = f },
                            label = { Text(f.label) },
                            leadingIcon = if (f == EmojiQuickFilter.ALL) null else {
                                {
                                    when (f) {
                                        EmojiQuickFilter.FAVORITES -> Icon(Icons.Default.Favorite, null, Modifier.size(16.dp))
                                        EmojiQuickFilter.RECENT -> Icon(Icons.Default.History, null, Modifier.size(16.dp))
                                        EmojiQuickFilter.ANIMATED -> Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp))
                                        EmojiQuickFilter.ALL -> Unit
                                    }
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = palette.onPrimary,
                                selectedLeadingIconColor = palette.onPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("emoji_filter_${f.name.lowercase()}")
                        )
                    }
                }
            }

            // Pack shelf
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Emoji Packs", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    if (selectedPackId != null) {
                        TextButton(onClick = { selectedPackId = null }) {
                            Text("Show All", color = palette.secondary)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(packs, key = { it.id }) { pack ->
                        val isSelected = selectedPackId == pack.id
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) palette.primary.copy(alpha = 0.2f) else palette.cardSurfaceSolid.copy(alpha = 0.8f),
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) palette.primary else palette.border
                            ),
                            modifier = Modifier
                                .width(152.dp)
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    selectedPackId = if (isSelected) null else pack.id
                                }
                                .testTag("emoji_pack_card_${pack.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val preview = pack.emojis.firstOrNull()?.unicodeGlyph?.ifBlank { "✨" } ?: "📦"
                                    Text(preview, fontSize = 22.sp)
                                    StatusPill(
                                        label = if (pack.isBuiltIn) "STARTER" else "PACK",
                                        accent = if (pack.isBuiltIn) palette.secondary else palette.gold
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    pack.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${pack.emojis.size} item(s) • ${pack.category}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Selected User Pack Management Card
            if (selectedPack != null) {
                item {
                    StudioCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = palette.gold.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedPack.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    "By ${selectedPack.author} • ${selectedPack.emojis.size} emojis",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.gold
                                )
                                if (selectedPack.description.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(selectedPack.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                            }
                            if (!selectedPack.isBuiltIn) {
                                Row {
                                    IconButton(
                                        onClick = { editingPack = selectedPack },
                                        modifier = Modifier.testTag("emoji_edit_pack_button")
                                    ) {
                                        Icon(Icons.Default.Edit, "Edit pack", tint = palette.secondary)
                                    }
                                    IconButton(
                                        onClick = { deletingPack = selectedPack },
                                        modifier = Modifier.testTag("emoji_delete_pack_button")
                                    ) {
                                        Icon(Icons.Default.Delete, "Delete pack", tint = ErrorRose)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!showCustomPacksView) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(540.dp)) {
                        DualStyleEmojiBrowser(
                            mode = studioTabMode,
                            favoriteIds = favoriteIds,
                            recentIds = recentIds,
                            store = store,
                            showLabels = true,
                            columns = 4,
                            onSelectEntry = { entry ->
                                if (studioTabMode == com.example.data.EmojiStyleMode.IOS_INSPIRED && onAddIosStickerToEditor != null) {
                                    onAddIosStickerToEditor(entry)
                                } else {
                                    val token = if (studioTabMode == com.example.data.EmojiStyleMode.IOS_INSPIRED) {
                                        entry.inlineToken()
                                    } else {
                                        entry.unicodeGlyph
                                    }
                                    onCopyInlineToken(token)
                                    statusBanner = "Copied ${entry.name} ($token)" to false
                                }
                            },
                            onToggleFavorite = { entry ->
                                scope.launch { store.toggleFavorite("ios:${entry.id}") }
                            }
                        )
                    }
                }
            } else {
            // Category chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        val active = selectedCategory == cat
                        FilterChip(
                            selected = active,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.secondary.copy(alpha = 0.25f),
                                selectedLabelColor = palette.secondary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Emoji Grid (4 columns)
            if (displayedEmojis.isEmpty()) {
                item {
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.SentimentSatisfiedAlt,
                                contentDescription = null,
                                tint = palette.textTertiary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("No emojis match this filter", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(
                                "Try another search or import PNG, WebP, GIF, or Lottie JSON assets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                val rows = displayedEmojis.chunked(4)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { asset ->
                            val isFav = asset.id in favoriteIds
                            EmojiGridTile(
                                asset = asset,
                                isFavorite = isFav,
                                animTimeMs = animTimeMs,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    inspectingEmoji = asset
                                    scope.launch { store.recordRecentlyUsed(asset.id) }
                                },
                                onToggleFavorite = {
                                    scope.launch { store.toggleFavorite(asset.id) }
                                }
                            )
                        }
                        repeat(4 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            } // end custom packs toggle
        }
    }

    // Create Pack Dialog
    if (showCreatePackDialog) {
        PackMetadataDialog(
            title = "Create Emoji Pack",
            initialName = "",
            initialAuthor = "Local Creator",
            initialDescription = "",
            initialCategory = "Custom",
            confirmLabel = "Create",
            onDismiss = { showCreatePackDialog = false },
            onConfirm = { name, author, desc, cat ->
                showCreatePackDialog = false
                scope.launch {
                    store.createPack(name, author, desc, cat)
                        .onSuccess { p ->
                            selectedPackId = p.id
                            statusBanner = "Created pack \"${p.name}\"" to false
                        }
                        .onFailure { err ->
                            statusBanner = (err.localizedMessage ?: "Failed to create pack.") to true
                        }
                }
            }
        )
    }

    // Edit Pack Dialog
    editingPack?.let { pack ->
        PackMetadataDialog(
            title = "Edit Pack Details",
            initialName = pack.name,
            initialAuthor = pack.author,
            initialDescription = pack.description,
            initialCategory = pack.category,
            confirmLabel = "Save",
            onDismiss = { editingPack = null },
            onConfirm = { name, author, desc, cat ->
                editingPack = null
                scope.launch {
                    store.updatePackMetadata(pack.id, name, author, desc, cat)
                        .onSuccess { statusBanner = "Updated pack \"${it.name}\"" to false }
                        .onFailure { statusBanner = (it.localizedMessage ?: "Update failed.") to true }
                }
            }
        )
    }

    // Delete Pack Confirmation Dialog
    deletingPack?.let { pack ->
        AlertDialog(
            onDismissRequest = { deletingPack = null },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Delete \"${pack.name}\"?", color = palette.textPrimary) },
            text = {
                Text(
                    "Remove this pack and its ${pack.emojis.size} local emoji file(s) from device storage? Projects using inline tokens will show a fallback symbol.",
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingPack = null
                        scope.launch {
                            store.deletePack(pack.id)
                                .onSuccess {
                                    if (selectedPackId == pack.id) selectedPackId = null
                                    statusBanner = "Deleted pack \"${pack.name}\"" to false
                                }
                                .onFailure { statusBanner = (it.localizedMessage ?: "Delete failed.") to true }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_emoji_pack_button")
                ) { Text("Delete", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPack = null }) { Text("Cancel", color = palette.textSecondary) }
            }
        )
    }

    // Emoji Action Dialog
    inspectingEmoji?.let { asset ->
        val isFav = asset.id in favoriteIds
        val owningPack = packs.firstOrNull { it.id == asset.packId }
        val isDeletable = owningPack?.isBuiltIn == false
        AlertDialog(
            onDismissRequest = { inspectingEmoji = null },
            containerColor = palette.cardSurfaceSolid,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmojiAssetVisual(asset = asset, animTimeMs = animTimeMs, sizeDp = 42)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(asset.name, color = palette.textPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(
                            ":${asset.shortcode}: • ${asset.format.label}${if (asset.isAnimated) " • Animated" else ""}",
                            color = palette.secondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(onClick = { scope.launch { store.toggleFavorite(asset.id) } }) {
                        Icon(
                            if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isFav) "Remove favorite" else "Add favorite",
                            tint = if (isFav) ErrorRose else palette.textSecondary
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pack: ${owningPack?.name ?: "Library"} • Category: ${asset.category}",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (asset.format == EmojiAssetFormat.LOTTIE) {
                        Text(
                            "Validated Lottie JSON (${asset.lottieDurationMs} ms @ ${asset.lottieFrameRate.toInt()} fps). Rendered as an animated motion badge in previews & exports.",
                            color = palette.gold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(
                        "Inline token: ${asset.inlineToken()}",
                        color = palette.textTertiary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        inspectingEmoji = null
                        onAddStickerToEditor(asset)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                    modifier = Modifier.testTag("emoji_add_as_sticker_button")
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Use in Editor")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onCopyInlineToken(asset.inlineToken())
                            inspectingEmoji = null
                            statusBanner = "Copied ${asset.inlineToken()} for text captions" to false
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, null, Modifier.size(14.dp), tint = palette.secondary)
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Token", color = palette.secondary)
                    }
                    if (isDeletable) {
                        TextButton(
                            onClick = {
                                inspectingEmoji = null
                                scope.launch {
                                    store.deleteEmoji(asset.packId, asset.id)
                                    statusBanner = "Removed \"${asset.name}\"" to false
                                }
                            }
                        ) { Text("Delete", color = ErrorRose) }
                    }
                }
            }
        )
    }
}

/**
 * Compact, reusable Emoji Picker for embedding directly inside TextEditorWorkspace
 * and Sticker panels.
 */
@Composable
fun CustomEmojiPickerSheet(
    store: CustomEmojiStore,
    onInsertInline: (String) -> Unit,
    onAddAsSticker: ((CustomEmojiAsset) -> Unit)? = null,
    onOpenFullStudio: (() -> Unit)? = null,
    selectedStyleMode: com.example.data.EmojiStyleMode = com.example.data.EmojiStyleMode.ANDROID,
    onSelectStyleMode: ((com.example.data.EmojiStyleMode) -> Unit)? = null
) {
    val palette = LocalStudioPalette.current
    val scope = rememberCoroutineScope()
    val favoriteIds by store.favoriteIds.collectAsStateWithLifecycle()
    val recentIds by store.recentIds.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmojiStyleSelectorBar(
                selectedMode = selectedStyleMode,
                onSelectMode = { mode -> onSelectStyleMode?.invoke(mode) },
                modifier = Modifier.weight(1f)
            )
            if (onOpenFullStudio != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.primary.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, palette.primary.copy(0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenFullStudio)
                        .testTag("emoji_picker_open_studio_button")
                ) {
                    Text(
                        "Studio",
                        color = palette.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                    )
                }
            }
        }

        DualStyleEmojiBrowser(
            mode = selectedStyleMode,
            favoriteIds = favoriteIds,
            recentIds = recentIds,
            store = store,
            showLabels = false,
            columns = 5,
            onSelectEntry = { entry ->
                val token = if (selectedStyleMode == com.example.data.EmojiStyleMode.IOS_INSPIRED) {
                    entry.inlineToken()
                } else {
                    entry.unicodeGlyph
                }
                onInsertInline(token)
            },
            onToggleFavorite = { entry ->
                scope.launch { store.toggleFavorite("ios:${entry.id}") }
            },
            modifier = Modifier.weight(1f)
        )

        if (onAddAsSticker != null) {
            Text(
                if (selectedStyleMode == com.example.data.EmojiStyleMode.IOS_INSPIRED) {
                    "iOS-Style glossy pack active — inserts original glossy emoji tokens into captions & exports."
                } else {
                    "Android Native active — uses device Unicode emoji rendering."
                },
                color = palette.textTertiary,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun EmojiGridTile(
    asset: CustomEmojiAsset,
    isFavorite: Boolean,
    animTimeMs: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val palette = LocalStudioPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardSurfaceSolid.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (isFavorite) palette.primary.copy(0.55f) else palette.border),
        modifier = modifier
            .aspectRatio(0.95f)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("emoji_tile_${asset.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            if (asset.format != EmojiAssetFormat.UNICODE) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (asset.isAnimated) palette.secondary.copy(0.22f) else palette.primary.copy(0.22f),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        asset.format.label.uppercase(),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (asset.isAnimated) palette.secondary else palette.primary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            Icon(
                if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isFavorite) "Favorite" else "Mark favorite",
                tint = if (isFavorite) ErrorRose else palette.textTertiary.copy(0.6f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .size(16.dp)
                    .clickable(onClick = onToggleFavorite)
            )

            Column(
                modifier = Modifier.align(Alignment.Center).padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmojiAssetVisual(asset = asset, animTimeMs = animTimeMs, sizeDp = 34)
                Spacer(Modifier.height(4.dp))
                Text(
                    asset.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun EmojiAssetVisual(
    asset: CustomEmojiAsset,
    animTimeMs: Long,
    sizeDp: Int = 32
) {
    if (asset.format == EmojiAssetFormat.UNICODE && asset.unicodeGlyph.isNotBlank()) {
        Text(text = asset.unicodeGlyph, fontSize = (sizeDp * 0.85f).sp)
        return
    }
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = asset.id, key2 = if (asset.isAnimated) animTimeMs else 0L) {
        value = withContext(Dispatchers.IO) {
            CustomEmojiRenderer.decodeAssetBitmap(asset, animTimeMs, maxDim = (sizeDp * 3).coerceAtLeast(96))
        }
    }
    val current = bmp
    if (current != null) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = asset.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(sizeDp.dp)
        )
    } else {
        Text(
            text = asset.unicodeGlyph.ifBlank { "✦" },
            fontSize = (sizeDp * 0.72f).sp
        )
    }
}

@Composable
private fun PackMetadataDialog(
    title: String,
    initialName: String,
    initialAuthor: String,
    initialDescription: String,
    initialCategory: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, author: String, description: String, category: String) -> Unit
) {
    val palette = LocalStudioPalette.current
    var name by remember { mutableStateOf(initialName) }
    var author by remember { mutableStateOf(initialAuthor) }
    var desc by remember { mutableStateOf(initialDescription) }
    var category by remember { mutableStateOf(initialCategory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardSurfaceSolid,
        title = { Text(title, color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Pack Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emoji_pack_name_input")
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Creator / Author") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, author, desc, category) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                modifier = Modifier.testTag("emoji_pack_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}
