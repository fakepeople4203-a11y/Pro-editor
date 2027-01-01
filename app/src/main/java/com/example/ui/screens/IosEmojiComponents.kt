package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomEmojiStore
import com.example.data.EmojiStyleMode
import com.example.data.IosEmojiEntry
import com.example.data.IosStyleEmojiCatalog
import com.example.engine.IosStyleEmojiRenderer
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalStudioPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Midnight Violet segmented selector allowing users to switch independently between
 * native Android Unicode emojis and the original glossy iOS-inspired emoji asset pack.
 */
@Composable
fun EmojiStyleSelectorBar(
    selectedMode: EmojiStyleMode,
    onSelectMode: (EmojiStyleMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.secondaryBackground.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EmojiStyleMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                val tag = if (mode == EmojiStyleMode.ANDROID) "emoji_style_android" else "emoji_style_ios"
                val icon = if (mode == EmojiStyleMode.ANDROID) Icons.Default.Android else Icons.Default.AutoAwesome
                val activeBrush = if (mode == EmojiStyleMode.IOS_INSPIRED) {
                    Brush.horizontalGradient(listOf(palette.primary, palette.secondary))
                } else {
                    Brush.horizontalGradient(listOf(palette.cardHigh, palette.primary.copy(alpha = 0.55f)))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) activeBrush
                            else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag(tag)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (isSelected && mode == EmojiStyleMode.IOS_INSPIRED) palette.onPrimary
                            else if (isSelected) palette.textPrimary
                            else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected && mode == EmojiStyleMode.IOS_INSPIRED) palette.onPrimary
                            else if (isSelected) palette.textPrimary
                            else palette.textSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(5.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) Color.Black.copy(alpha = 0.22f) else palette.cardSurfaceSolid
                        ) {
                            Text(
                                mode.badge,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected && mode == EmojiStyleMode.IOS_INSPIRED) palette.onPrimary
                                else if (isSelected) palette.secondary
                                else palette.textTertiary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IosEmojiAssetVisual(
    entry: IosEmojiEntry,
    sizeDp: Int = 32
) {
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = entry.id, key2 = sizeDp) {
        value = withContext(Dispatchers.IO) {
            IosStyleEmojiRenderer.renderBitmap(entry, sizePx = (sizeDp * 3).coerceIn(64, 224))
        }
    }
    val current = bmp
    if (current != null) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = entry.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(sizeDp.dp)
        )
    } else {
        Text(text = entry.unicodeGlyph, fontSize = (sizeDp * 0.78f).sp)
    }
}

/**
 * Reusable browseable grid of the 112-item dual-mode emoji catalog supporting BOTH
 * native Android Unicode rendering and the original glossy iOS-inspired pack with
 * search, all 8 categories, Favorites, and Recently Used persistence.
 */
@Composable
fun DualStyleEmojiBrowser(
    mode: EmojiStyleMode,
    favoriteIds: Set<String>,
    recentIds: List<String>,
    store: CustomEmojiStore?,
    onSelectEntry: (IosEmojiEntry) -> Unit,
    onToggleFavorite: (IosEmojiEntry) -> Unit,
    showLabels: Boolean = false,
    columns: Int = 5,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var quickTab by remember { mutableStateOf("ALL") } // ALL, FAV, RECENT

    val favKeyFor: (IosEmojiEntry) -> String = { "ios:${it.id}" }

    val filteredEntries = remember(query, selectedCategory, quickTab, favoriteIds, recentIds) {
        val base = when (quickTab) {
            "FAV" -> IosStyleEmojiCatalog.entries.filter { favKeyFor(it) in favoriteIds || it.id in favoriteIds }
            "RECENT" -> {
                val mapped = recentIds.mapNotNull { rid ->
                    IosStyleEmojiCatalog.byId(rid.removePrefix("ios:"))
                }.distinctBy { it.id }
                mapped
            }
            else -> IosStyleEmojiCatalog.entries
        }
        val q = query.trim().lowercase()
        base.filter { e ->
            val catOk = selectedCategory == "All" || e.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isBlank() ||
                e.name.lowercase().contains(q) ||
                e.shortcode.lowercase().contains(q) ||
                e.category.lowercase().contains(q) ||
                e.tags.any { it.lowercase().contains(q) } ||
                e.unicodeGlyph == q
            catOk && qOk
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Search
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    if (mode == EmojiStyleMode.IOS_INSPIRED) "Search glossy iOS-style emojis..."
                    else "Search Android Unicode emojis...",
                    color = palette.textTertiary
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, "Clear search", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.primary,
                unfocusedBorderColor = palette.border,
                focusedContainerColor = palette.cardSurfaceSolid,
                unfocusedContainerColor = palette.cardSurfaceSolid,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary
            ),
            modifier = Modifier.fillMaxWidth().testTag("dual_emoji_search_input")
        )

        // Quick tabs (All / Favorites / Recent) + 8 Categories
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = quickTab == "ALL",
                onClick = { quickTab = "ALL" },
                label = { Text("All (${IosStyleEmojiCatalog.entries.size})") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary),
                modifier = Modifier.heightIn(min = 48.dp).testTag("dual_emoji_tab_all")
            )
            FilterChip(
                selected = quickTab == "FAV",
                onClick = { quickTab = "FAV" },
                label = { Text("Favorites") },
                leadingIcon = { Icon(Icons.Default.Favorite, null, Modifier.size(15.dp)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary, selectedLeadingIconColor = palette.onPrimary),
                modifier = Modifier.heightIn(min = 48.dp).testTag("dual_emoji_tab_favorites")
            )
            FilterChip(
                selected = quickTab == "RECENT",
                onClick = { quickTab = "RECENT" },
                label = { Text("Recent") },
                leadingIcon = { Icon(Icons.Default.History, null, Modifier.size(15.dp)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary, selectedLeadingIconColor = palette.onPrimary),
                modifier = Modifier.heightIn(min = 48.dp).testTag("dual_emoji_tab_recent")
            )
        }

        // Category pills
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IosStyleEmojiCatalog.categories.forEach { cat ->
                val active = selectedCategory == cat
                FilterChip(
                    selected = active,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.secondary.copy(alpha = 0.25f),
                        selectedLabelColor = palette.secondary
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("dual_emoji_cat_${cat.lowercase()}")
                )
            }
        }

        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when (quickTab) {
                        "FAV" -> "Tap the heart on any emoji to pin favorites here."
                        "RECENT" -> "Recently used emojis appear here automatically."
                        else -> "No emojis match \"$query\" in $selectedCategory."
                    },
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = true),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredEntries.chunked(columns)) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { entry ->
                            val isFav = favKeyFor(entry) in favoriteIds || entry.id in favoriteIds
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.cardSurfaceSolid,
                                border = BorderStroke(
                                    1.dp,
                                    if (isFav) palette.primary.copy(alpha = 0.6f)
                                    else if (mode == EmojiStyleMode.IOS_INSPIRED) palette.primary.copy(alpha = 0.22f)
                                    else palette.borderSubtle
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(if (showLabels) 0.90f else 1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onSelectEntry(entry)
                                        if (store != null) {
                                            scope.launch { store.recordRecentlyUsed(favKeyFor(entry)) }
                                        }
                                    }
                                    .testTag("dual_emoji_item_${mode.id.lowercase()}_${entry.id}")
                            ) {
                                Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                    if (showLabels) {
                                        Icon(
                                            if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = if (isFav) "Remove favorite" else "Favorite ${entry.name}",
                                            tint = if (isFav) ErrorRose else palette.textTertiary.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .minimumInteractiveComponentSize()
                                                .size(16.dp)
                                                .clickable { onToggleFavorite(entry) }
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.align(Alignment.Center),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (mode == EmojiStyleMode.IOS_INSPIRED) {
                                            IosEmojiAssetVisual(entry = entry, sizeDp = if (showLabels) 34 else 30)
                                        } else {
                                            Text(entry.unicodeGlyph, fontSize = if (showLabels) 26.sp else 24.sp)
                                        }
                                        if (showLabels) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                entry.name,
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
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
