package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.PenaltyCrimsonGlow
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack

@Composable
fun AddCustomExerciseDialog(
    onAdd: (name: String, targetReps: Long, unit: String, step: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalLevelPalette.current
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("30") }
    var unit by remember { mutableStateOf("reps") }
    var step by remember { mutableStateOf("5") }
    var error by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = palette.border.copy(alpha = 0.5f),
        focusedLabelColor = palette.iceHighlight,
        unfocusedLabelColor = SteelBlue,
        focusedTextColor = palette.iceHighlight,
        unfocusedTextColor = palette.iceHighlight,
        cursorColor = palette.primary,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Custom Exercise",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.iceHighlight,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Exercise name (e.g. Pull-ups)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_exercise_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it.filter(Char::isDigit) },
                        label = { Text("Target") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("custom_exercise_target_input"),
                    )
                    OutlinedTextField(
                        value = step,
                        onValueChange = { step = it.filter(Char::isDigit) },
                        label = { Text("Step") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("custom_exercise_step_input"),
                    )
                }
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.take(12) },
                    label = { Text("Unit (reps, sec, mins)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_exercise_unit_input"),
                )
                error?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = PenaltyCrimsonGlow)
                }
            }
        },
        confirmButton = {
            Button(
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = VoidBlack),
                onClick = {
                    val trimmedName = name.trim()
                    val parsedTarget = target.toLongOrNull() ?: 0L
                    val parsedStep = (step.toLongOrNull() ?: 5L).coerceIn(1L, 100L)
                    if (trimmedName.isBlank()) {
                        error = "Enter an exercise name."
                        return@Button
                    }
                    if (parsedTarget < 1L) {
                        error = "Target must be at least 1."
                        return@Button
                    }
                    onAdd(trimmedName, parsedTarget.coerceAtMost(5000L), unit.trim().ifBlank { "reps" }, parsedStep)
                    onDismiss()
                },
                modifier = Modifier.height(48.dp).testTag("custom_exercise_save_button"),
            ) {
                Text("Add Exercise", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        },
    )
}
