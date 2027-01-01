package com.example.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

val StudioTextColorSwatches: List<Long> = listOf(
    0xFFF2EEE7, // Warm Ivory
    0xFFD58B72, // Muted Terracotta
    0xFFDDB692, // Warm Sand
    0xFFD4B483, // Editorial Gold
    0xFF171717, // Deep Charcoal
    0xFF292725, // Dark Graphite
    0xFFA9A39A, // Neutral Grey
    0xFF8C6B4B, // Warm Bronze
    0xFF5A3B34, // Espresso Clay
    0xFFFFFFFF, // Pure White
    0xFFC94A3B, // Cinema Crimson
    0xFF3E6B5C, // Sage Slate
    0xFF2B3A4A, // Deep Slate
    0xFFE5D2B5  // Cream Parchment
)

/**
 * Compact curated swatch strip + expandable real HSV sliders and Hex (#RRGGBB) input.
 */
@Composable
fun StudioColorPicker(
    label: String,
    selectedHex: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    swatches: List<Long> = StudioTextColorSwatches
) {
    var showAdvanced by remember { mutableStateOf(false) }

    val hsv = remember(selectedHex) {
        val out = FloatArray(3)
        AndroidColor.colorToHSV(selectedHex.toInt(), out)
        out
    }
    var hue by remember(selectedHex) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(selectedHex) { mutableFloatStateOf(hsv[1]) }
    var value by remember(selectedHex) { mutableFloatStateOf(hsv[2]) }
    var hexInput by remember(selectedHex) {
        mutableStateOf(String.format("#%06X", selectedHex.toInt() and 0xFFFFFF))
    }

    LaunchedEffect(selectedHex) {
        val arr = FloatArray(3)
        AndroidColor.colorToHSV(selectedHex.toInt(), arr)
        hue = arr[0]
        sat = arr[1]
        value = arr[2]
        hexInput = String.format("#%06X", selectedHex.toInt() and 0xFFFFFF)
    }

    fun emitHsv(h: Float, s: Float, v: Float) {
        val argb = AndroidColor.HSVToColor(255, floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
        onColorSelected(argb.toLong() and 0xFFFFFFFFL)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(selectedHex))
                        .border(1.dp, TextPrimary.copy(alpha = 0.5f), CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Spacer(Modifier.width(6.dp))
                Text(
                    String.format("#%06X", selectedHex.toInt() and 0xFFFFFF),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (showAdvanced) PrimaryAccent.copy(alpha = 0.18f) else CharcoalElevated,
                border = BorderStroke(1.dp, if (showAdvanced) PrimaryAccent else CharcoalOutline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { showAdvanced = !showAdvanced }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Custom color sliders",
                        tint = if (showAdvanced) PrimaryAccent else TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (showAdvanced) "Hide HSV" else "Picker",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showAdvanced) PrimaryAccent else TextPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.forEach { hex ->
                val isSelected = (hex and 0xFFFFFFL) == (selectedHex and 0xFFFFFFL)
                val isLight = ColorUtils.calculateLuminance(hex.toInt()) > 0.55
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) PrimaryAccent else TextPrimary.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onColorSelected(hex) }
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected color",
                            tint = if (isLight) ObsidianBlack else TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (showAdvanced) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CharcoalElevated,
                border = BorderStroke(1.dp, CharcoalOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Hue bar
                    Text("Hue (${hue.toInt()}°)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFFF0000),
                                        Color(0xFFFFFF00),
                                        Color(0xFF00FF00),
                                        Color(0xFF00FFFF),
                                        Color(0xFF0000FF),
                                        Color(0xFFFF00FF),
                                        Color(0xFFFF0000)
                                    )
                                )
                            )
                    )
                    Slider(
                        value = hue,
                        onValueChange = { hue = it; emitHsv(it, sat, value) },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(selectedHex),
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Saturation (${(sat * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Slider(
                                value = sat,
                                onValueChange = { sat = it; emitHsv(hue, it, value) },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(thumbColor = PrimaryAccent, activeTrackColor = PrimaryAccent)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Brightness (${(value * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Slider(
                                value = value,
                                onValueChange = { value = it; emitHsv(hue, sat, it) },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(thumbColor = PrimaryAccent, activeTrackColor = PrimaryAccent)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = hexInput,
                            onValueChange = { raw ->
                                val cleaned = raw.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                                hexInput = cleaned
                                val digits = cleaned.removePrefix("#")
                                if (digits.length == 6) {
                                    digits.toLongOrNull(16)?.let { rgb ->
                                        onColorSelected(0xFF000000L or rgb)
                                    }
                                }
                            },
                            label = { Text("Hex") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                val digits = hexInput.removePrefix("#")
                                if (digits.length == 6) {
                                    digits.toLongOrNull(16)?.let { rgb ->
                                        onColorSelected(0xFF000000L or rgb)
                                    }
                                }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryAccent,
                                unfocusedBorderColor = CharcoalOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(selectedHex))
                                .border(1.dp, CharcoalOutline, RoundedCornerShape(10.dp))
                        )
                    }
                }
            }
        }
    }
}
