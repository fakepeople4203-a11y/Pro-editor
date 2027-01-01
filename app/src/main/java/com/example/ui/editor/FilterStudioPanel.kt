package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BuiltInFilter
import com.example.model.BuiltInStudioCatalog
import com.example.model.ColorGradeState
import com.example.ui.components.EditorSliderRow
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.StudioCoralPink
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * 7-category HD Filter Studio with 0–100% live intensity blending, Before/After toggle,
 * Reset, Apply, Save LUT, and collapsible manual color grading sliders.
 */
@Composable
fun FilterStudioPanel(
    currentGrade: ColorGradeState,
    onGradeChange: (ColorGradeState) -> Unit,
    onSaveLutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedFilter by remember {
        mutableStateOf(
            BuiltInStudioCatalog.filters.firstOrNull { it.name == currentGrade.presetName }
                ?: BuiltInStudioCatalog.filters.first()
        )
    }
    var intensity by remember { mutableFloatStateOf(1f) }
    var showingBefore by remember { mutableStateOf(false) }
    var gradeBeforeToggle by remember { mutableStateOf<ColorGradeState?>(null) }
    var showFineTune by remember { mutableStateOf(false) }

    val filteredCatalog = remember(selectedCategory) {
        if (selectedCategory == "All") {
            BuiltInStudioCatalog.filters
        } else {
            BuiltInStudioCatalog.filters.filter { it.category == selectedCategory }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Category chips (All + 7 HD Filter categories)
        item(key = "filter_categories") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(BuiltInStudioCatalog.filterCategories, key = { it }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioCoralPink,
                            selectedLabelColor = ObsidianBlack,
                            containerColor = CharcoalElevated,
                            labelColor = TextPrimary
                        ),
                        modifier = Modifier.testTag("filter_cat_${cat.lowercase()}")
                    )
                }
            }
        }

        // 2. Horizontal gradient swatch cards
        item(key = "filter_swatches") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(filteredCatalog, key = { it.id }) { filter ->
                    val isSelected = selectedFilter.id == filter.id || currentGrade.presetName == filter.name
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CharcoalElevated,
                        border = BorderStroke(
                            width = if (isSelected) 1.8.dp else 0.8.dp,
                            color = if (isSelected) StudioCoralPink else CharcoalOutline
                        ),
                        modifier = Modifier
                            .width(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                showingBefore = false
                                gradeBeforeToggle = null
                                selectedFilter = filter
                                intensity = 1f
                                onGradeChange(filter.grade)
                            }
                            .testTag("filter_card_${filter.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Brush.linearGradient(filter.swatchColors))
                            ) {
                                if (filter.isPremium) {
                                    Text(
                                        text = "HD",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = ObsidianBlack,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(GoldCreator)
                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected filter",
                                        tint = TextPrimary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .align(Alignment.Center)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = filter.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (isSelected) StudioCoralPink else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Intensity slider (0%–100%)
        item(key = "filter_intensity") {
            EditorSliderRow(
                label = "Intensity",
                value = intensity,
                valueRange = 0f..1f,
                valueLabel = "${(intensity * 100).toInt()}%",
                accent = StudioCoralPink,
                onValueChange = { value ->
                    showingBefore = false
                    gradeBeforeToggle = null
                    intensity = value
                    onGradeChange(selectedFilter.grade.blendWithIntensity(value))
                }
            )
        }

        // 4. Quick actions: Before/After, Reset, Fine-Tune, Save LUT
        item(key = "filter_actions") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = showingBefore,
                        onClick = {
                            if (!showingBefore) {
                                gradeBeforeToggle = currentGrade
                                showingBefore = true
                                onGradeChange(ColorGradeState(presetName = "Original"))
                            } else {
                                showingBefore = false
                                onGradeChange(
                                    gradeBeforeToggle ?: selectedFilter.grade.blendWithIntensity(intensity)
                                )
                                gradeBeforeToggle = null
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Compare, null, Modifier.size(15.dp)) },
                        label = { Text(if (showingBefore) "Showing Original" else "Before / After", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldCreator,
                            selectedLabelColor = ObsidianBlack
                        ),
                        modifier = Modifier.testTag("filter_before_after_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            showingBefore = false
                            gradeBeforeToggle = null
                            val natural = BuiltInStudioCatalog.filters.first()
                            selectedFilter = natural
                            intensity = 1f
                            onGradeChange(ColorGradeState(presetName = "Natural"))
                        },
                        leadingIcon = { Icon(Icons.Default.Refresh, null, Modifier.size(15.dp)) },
                        label = { Text("Reset", fontSize = 11.sp) },
                        modifier = Modifier.testTag("filter_reset_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = showFineTune,
                        onClick = { showFineTune = !showFineTune },
                        leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(15.dp)) },
                        label = { Text(if (showFineTune) "Hide Sliders" else "Fine-Tune", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SuccessEmerald.copy(alpha = 0.25f),
                            selectedLabelColor = SuccessEmerald
                        ),
                        modifier = Modifier.testTag("filter_finetune_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onSaveLutClick,
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(15.dp)) },
                        label = { Text("Save LUT", fontSize = 11.sp) },
                        modifier = Modifier.testTag("filter_save_lut_chip")
                    )
                }
            }
        }

        // 5. Collapsible full color grading sliders (parity with GPU GL shader)
        if (showFineTune) {
            item { EditorSliderRow("Brightness", currentGrade.brightness, -0.6f..0.6f, "%.2f".format(currentGrade.brightness), { showingBefore = false; onGradeChange(currentGrade.copy(brightness = it)) }) }
            item { EditorSliderRow("Contrast", currentGrade.contrast, 0.4f..2.0f, "%.2f".format(currentGrade.contrast), { showingBefore = false; onGradeChange(currentGrade.copy(contrast = it)) }) }
            item { EditorSliderRow("Saturation", currentGrade.saturation, 0f..2f, "%.2f".format(currentGrade.saturation), { showingBefore = false; onGradeChange(currentGrade.copy(saturation = it)) }) }
            item { EditorSliderRow("Vibrance", currentGrade.vibrance, -1f..1f, "%.2f".format(currentGrade.vibrance), { showingBefore = false; onGradeChange(currentGrade.copy(vibrance = it)) }, accent = ElectricViolet) }
            item { EditorSliderRow("Exposure", currentGrade.exposure, -1f..1f, "%.2f".format(currentGrade.exposure), { showingBefore = false; onGradeChange(currentGrade.copy(exposure = it)) }) }
            item { EditorSliderRow("Gamma", currentGrade.gamma, 0.4f..2.2f, "%.2f".format(currentGrade.gamma), { showingBefore = false; onGradeChange(currentGrade.copy(gamma = it)) }, accent = SkyCyan) }
            item { EditorSliderRow("Highlights", currentGrade.highlights, -1f..1f, "%.2f".format(currentGrade.highlights), { showingBefore = false; onGradeChange(currentGrade.copy(highlights = it)) }, accent = SkyCyan) }
            item { EditorSliderRow("Shadows", currentGrade.shadows, -1f..1f, "%.2f".format(currentGrade.shadows), { showingBefore = false; onGradeChange(currentGrade.copy(shadows = it)) }, accent = ElectricViolet) }
            item { EditorSliderRow("Temp", currentGrade.temperature, -1f..1f, "%.2f".format(currentGrade.temperature), { showingBefore = false; onGradeChange(currentGrade.copy(temperature = it)) }, accent = SkyCyan) }
            item { EditorSliderRow("Tint", currentGrade.tint, -1f..1f, "%.2f".format(currentGrade.tint), { showingBefore = false; onGradeChange(currentGrade.copy(tint = it)) }) }
            item { EditorSliderRow("Red Gain", currentGrade.redGain, 0.5f..1.5f, "%.2f".format(currentGrade.redGain), { showingBefore = false; onGradeChange(currentGrade.copy(redGain = it)) }, accent = ErrorRose) }
            item { EditorSliderRow("Green Gain", currentGrade.greenGain, 0.5f..1.5f, "%.2f".format(currentGrade.greenGain), { showingBefore = false; onGradeChange(currentGrade.copy(greenGain = it)) }, accent = TextSecondary) }
            item { EditorSliderRow("Blue Gain", currentGrade.blueGain, 0.5f..1.5f, "%.2f".format(currentGrade.blueGain), { showingBefore = false; onGradeChange(currentGrade.copy(blueGain = it)) }, accent = SkyCyan) }
            item { EditorSliderRow("Vignette", currentGrade.vignette, 0f..1f, "%.2f".format(currentGrade.vignette), { showingBefore = false; onGradeChange(currentGrade.copy(vignette = it)) }) }
            item { EditorSliderRow("Fade", currentGrade.fade, 0f..1f, "%.2f".format(currentGrade.fade), { showingBefore = false; onGradeChange(currentGrade.copy(fade = it)) }) }
            item { EditorSliderRow("Film Grain", currentGrade.grain, 0f..1f, "%.2f".format(currentGrade.grain), { showingBefore = false; onGradeChange(currentGrade.copy(grain = it)) }, accent = GoldCreator) }
            item { EditorSliderRow("Sharpness", currentGrade.sharpen, 0f..1f, "%.2f".format(currentGrade.sharpen), { showingBefore = false; onGradeChange(currentGrade.copy(sharpen = it)) }) }
            item { EditorSliderRow("Blur (GPU)", currentGrade.blurRadius, 0f..25f, "${currentGrade.blurRadius.toInt()}px", { showingBefore = false; onGradeChange(currentGrade.copy(blurRadius = it)) }, accent = SkyCyan) }
        }
    }
}
