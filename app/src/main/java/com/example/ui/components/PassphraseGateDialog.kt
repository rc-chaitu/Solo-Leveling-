package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.security.CloudKeyDerivation
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.PenaltyCrimsonGlow
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack

enum class PassphraseMode {
    NONE,
    SETUP_NEW,
    UNLOCK_EXISTING,
    CHANGE_PASSPHRASE,
}

@Composable
fun PassphraseGateDialog(
    mode: PassphraseMode,
    isBusy: Boolean,
    errorMessage: String?,
    onSubmitPassphrase: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (mode == PassphraseMode.NONE) return

    val palette = LocalLevelPalette.current
    var passphrase by remember(mode) { mutableStateOf("") }
    var confirmPassphrase by remember(mode) { mutableStateOf("") }
    var localError by remember(mode) { mutableStateOf<String?>(null) }

    val needsConfirm = mode == PassphraseMode.SETUP_NEW || mode == PassphraseMode.CHANGE_PASSPHRASE
    val title = when (mode) {
        PassphraseMode.SETUP_NEW -> "Create Recovery Passphrase"
        PassphraseMode.UNLOCK_EXISTING -> "Unlock Encrypted Backup"
        PassphraseMode.CHANGE_PASSPHRASE -> "Change Recovery Passphrase"
        PassphraseMode.NONE -> ""
    }
    val subtitle = when (mode) {
        PassphraseMode.SETUP_NEW ->
            "Your progress is end-to-end encrypted with AES-256-GCM before leaving this phone. You will only need this passphrase when signing in on a new phone."
        PassphraseMode.UNLOCK_EXISTING ->
            "An encrypted cloud backup was found for your Google account. Enter your personal recovery passphrase to decrypt and restore your progress."
        PassphraseMode.CHANGE_PASSPHRASE ->
            "Creates a new PBKDF2-derived sync key and re-encrypts your Firestore backup. Your previous passphrase will no longer unlock new backups."
        PassphraseMode.NONE -> ""
    }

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
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = if (mode == PassphraseMode.UNLOCK_EXISTING) Icons.Filled.CloudDone else Icons.Filled.Key,
                contentDescription = title,
                tint = palette.glow,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.iceHighlight,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SteelBlue)

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = {
                        passphrase = it
                        localError = null
                    },
                    label = { Text("Recovery passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !isBusy,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("passphrase_input"),
                )

                if (needsConfirm) {
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = {
                            confirmPassphrase = it
                            localError = null
                        },
                        label = { Text("Confirm passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        enabled = !isBusy,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("passphrase_confirm_input"),
                    )
                    Text(
                        text = "Minimum ${CloudKeyDerivation.MIN_PASSPHRASE_LENGTH} characters. Derived locally with PBKDF2-HMAC-SHA256 (256,000 iterations).",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.glow.copy(alpha = 0.85f),
                    )
                }

                val displayError = localError ?: errorMessage
                if (!displayError.isNullOrBlank()) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.labelSmall,
                        color = PenaltyCrimsonGlow,
                        modifier = Modifier.testTag("passphrase_error_text"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = VoidBlack),
                onClick = {
                    if (needsConfirm) {
                        if (passphrase.length < CloudKeyDerivation.MIN_PASSPHRASE_LENGTH) {
                            localError = "Passphrase must be at least ${CloudKeyDerivation.MIN_PASSPHRASE_LENGTH} characters."
                            return@Button
                        }
                        if (passphrase != confirmPassphrase) {
                            localError = "Passphrases do not match."
                            return@Button
                        }
                    } else if (passphrase.isBlank()) {
                        localError = "Enter your recovery passphrase."
                        return@Button
                    }
                    onSubmitPassphrase(passphrase)
                },
                modifier = Modifier.height(48.dp).testTag("passphrase_submit_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VoidBlack)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Encrypting…")
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when (mode) {
                                PassphraseMode.UNLOCK_EXISTING -> "Unlock & Restore"
                                PassphraseMode.CHANGE_PASSPHRASE -> "Re-Encrypt Backup"
                                else -> "Protect & Sync"
                            }
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isBusy,
                onClick = onDismiss,
                modifier = Modifier.height(48.dp).testTag("passphrase_dismiss_button"),
            ) {
                Text(if (mode == PassphraseMode.CHANGE_PASSPHRASE) "Cancel" else "Later")
            }
        },
    )
}
