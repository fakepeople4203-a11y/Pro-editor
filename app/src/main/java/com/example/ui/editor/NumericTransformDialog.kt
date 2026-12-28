package com.example.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class NumericTransformValues(
    val posX: Float,
    val posY: Float,
    val scale: Float,
    val rotationDegrees: Float,
    val opacity: Float,
    val anchorX: Float,
    val anchorY: Float
)

@Composable
fun NumericTransformDialog(
    title: String,
    initial: NumericTransformValues,
    onDismiss: () -> Unit,
    onApply: (NumericTransformValues) -> Unit
) {
    var posXText by remember { mutableStateOf("%.1f".format(initial.posX * 100f)) }
    var posYText by remember { mutableStateOf("%.1f".format(initial.posY * 100f)) }
    var scaleText by remember { mutableStateOf("%.2f".format(initial.scale)) }
    var rotText by remember { mutableStateOf("%.1f".format(initial.rotationDegrees)) }
    var opText by remember { mutableStateOf("%.0f".format(initial.opacity * 100f)) }
    var anchorXText by remember { mutableStateOf("%.0f".format(initial.anchorX * 100f)) }
    var anchorYText by remember { mutableStateOf("%.0f".format(initial.anchorY * 100f)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text(title, color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Enter exact transform values (applied with Undo support).", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = posXText,
                        onValueChange = { posXText = it },
                        label = { Text("Pos X (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("numeric_pos_x")
                    )
                    OutlinedTextField(
                        value = posYText,
                        onValueChange = { posYText = it },
                        label = { Text("Pos Y (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("numeric_pos_y")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = scaleText,
                        onValueChange = { scaleText = it },
                        label = { Text("Scale (x)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("numeric_scale")
                    )
                    OutlinedTextField(
                        value = rotText,
                        onValueChange = { rotText = it },
                        label = { Text("Rotate (°)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("numeric_rotation")
                    )
                }
                OutlinedTextField(
                    value = opText,
                    onValueChange = { opText = it },
                    label = { Text("Opacity (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("numeric_opacity")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = anchorXText,
                        onValueChange = { anchorXText = it },
                        label = { Text("Anchor X (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("numeric_anchor_x")
                    )
                    OutlinedTextField(
                        value = anchorYText,
                        onValueChange = { anchorYText = it },
                        label = { Text("Anchor Y (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("numeric_anchor_y")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val px = (posXText.toFloatOrNull()?.div(100f) ?: initial.posX).coerceIn(-0.5f, 1.5f)
                    val py = (posYText.toFloatOrNull()?.div(100f) ?: initial.posY).coerceIn(-0.5f, 1.5f)
                    val sc = (scaleText.toFloatOrNull() ?: initial.scale).coerceIn(0.15f, 5f)
                    val rot = (rotText.toFloatOrNull() ?: initial.rotationDegrees) % 360f
                    val op = (opText.toFloatOrNull()?.div(100f) ?: initial.opacity).coerceIn(0f, 1f)
                    val ax = (anchorXText.toFloatOrNull()?.div(100f) ?: initial.anchorX).coerceIn(0f, 1f)
                    val ay = (anchorYText.toFloatOrNull()?.div(100f) ?: initial.anchorY).coerceIn(0f, 1f)
                    onApply(NumericTransformValues(px, py, sc, rot, op, ax, ay))
                },
                modifier = Modifier.testTag("numeric_transform_apply")
            ) {
                Text("Apply", color = SkyCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
