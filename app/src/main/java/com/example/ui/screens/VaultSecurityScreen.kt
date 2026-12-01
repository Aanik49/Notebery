package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.security.AppSecurityPreferences
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricAvailability
import com.example.security.VaultCryptoManager
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.CloudVaultUiState
import com.example.ui.viewmodel.SyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultSecurityScreen(
    userEmail: String,
    userDisplayName: String,
    totalLocalNotes: Int,
    preferences: AppSecurityPreferences,
    cloudVaultState: CloudVaultUiState,
    syncState: SyncUiState,
    onSetupVaultPassphrase: (String) -> Unit,
    onUnlockCloudVault: (String) -> Unit,
    onSyncNow: () -> Unit,
    onClearLocalVaultKey: () -> Unit,
    onOpenPinSetup: () -> Unit,
    onClearPin: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleLockOnBackground: (Boolean) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val biometricStatus = remember(context) { BiometricAuthHelper.checkAvailability(context) }

    var showSetupPassphraseDialog by remember { mutableStateOf(false) }
    var showUnlockPassphraseDialog by remember { mutableStateOf(false) }
    var showCiphertextInspector by remember { mutableStateOf(false) }

    val cloudMeta = (cloudVaultState as? CloudVaultUiState.Ready)?.meta
    val cloudEnvelopes = (cloudVaultState as? CloudVaultUiState.Ready)?.envelopes.orEmpty()
    val lastSyncFormatted = remember(preferences.lastSyncEpochMs) {
        if (preferences.lastSyncEpochMs <= 0L) "Not synced yet"
        else SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(preferences.lastSyncEpochMs))
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Text("Encrypted Vault & Privacy", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Zero-knowledge AES-256-GCM cloud backups, PIN & Biometric lock, and theme controls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. END-TO-END ENCRYPTED CLOUD BACKUP CARD
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.EnhancedEncryption,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("End-to-End Encrypted Sync", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    syncState.isVaultUnlocked -> "Unlocked • AES-256-GCM + PBKDF2-SHA256"
                                    cloudMeta != null -> "Cloud vault found • Enter passphrase to unlock"
                                    else -> "Not configured • Notes stored offline only"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (syncState.keyFingerprint != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Key Fingerprint: ${syncState.keyFingerprint}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Local notes: $totalLocalNotes • Cloud blobs: ${cloudEnvelopes.size} • Last sync: $lastSyncFormatted",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (cloudVaultState is CloudVaultUiState.Error) {
                        Text(
                            text = "Cloud error: ${cloudVaultState.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (syncState.errorMessage != null) {
                        Text(
                            text = syncState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (syncState.statusMessage != null) {
                        Text(
                            text = syncState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!syncState.isVaultUnlocked) {
                            if (cloudMeta != null) {
                                Button(
                                    onClick = { showUnlockPassphraseDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vault_unlock_passphrase_button")
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Unlock Cloud Vault")
                                }
                            } else {
                                Button(
                                    onClick = { showSetupPassphraseDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vault_setup_passphrase_button")
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enable E2EE Backup")
                                }
                            }
                        } else {
                            Button(
                                onClick = onSyncNow,
                                enabled = !syncState.isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vault_sync_now_button")
                            ) {
                                if (syncState.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Backup & Sync Now")
                                }
                            }
                            OutlinedButton(onClick = onClearLocalVaultKey) {
                                Text("Lock Key")
                            }
                        }
                    }

                    if (syncState.isVaultUnlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-sync encrypted changes", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = preferences.autoSyncEnabled,
                                onCheckedChange = onToggleAutoSync
                            )
                        }
                    }

                    if (cloudEnvelopes.isNotEmpty()) {
                        TextButton(
                            onClick = { showCiphertextInspector = !showCiphertextInspector },
                            modifier = Modifier.testTag("vault_inspect_ciphertext_button")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showCiphertextInspector) "Hide Zero-Knowledge Inspector" else "Inspect Raw Cloud Ciphertext (${cloudEnvelopes.size})")
                        }

                        if (showCiphertextInspector) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "Firestore stores ONLY AES-256-GCM ciphertext:",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    cloudEnvelopes.take(3).forEach { env ->
                                        Text(
                                            text = "• ${env.id}\n  IV: ${env.iv}\n  CT: ${env.ciphertext.take(44)}…",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. BIOMETRIC & PIN CODE APP LOCK CARD
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text("Biometric & PIN Privacy Lock", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (preferences.isPinEnabled) "PIN Lock Active" else "App Lock Disabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenPinSetup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vault_setup_pin_button")
                        ) {
                            Icon(Icons.Default.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (preferences.isPinEnabled) "Change PIN" else "Set 4-Digit PIN")
                        }
                        if (preferences.isPinEnabled) {
                            OutlinedButton(
                                onClick = onClearPin,
                                modifier = Modifier.testTag("vault_remove_pin_button")
                            ) {
                                Text("Disable")
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Biometric Unlock", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = when (biometricStatus) {
                                        BiometricAvailability.AVAILABLE -> "Fingerprint or Face ID ready"
                                        BiometricAvailability.NOT_ENROLLED -> "Enroll fingerprint/face in Android Settings"
                                        BiometricAvailability.UNAVAILABLE -> "Biometric hardware unavailable on device"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = preferences.biometricEnabled,
                            onCheckedChange = onToggleBiometric,
                            enabled = preferences.isPinEnabled && biometricStatus == BiometricAvailability.AVAILABLE,
                            modifier = Modifier.testTag("vault_biometric_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-lock on background", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Require PIN or Biometrics when returning to Noteberry",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.lockOnBackground,
                            onCheckedChange = onToggleLockOnBackground,
                            enabled = preferences.isPinEnabled
                        )
                    }

                    if (preferences.isPinEnabled) {
                        OutlinedButton(
                            onClick = onLockNow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_lock_now_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock Noteberry Now")
                        }
                    }
                }
            }
        }

        // 3. APPEARANCE / DARK MODE CARD
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Theme & Dark Mode", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 4. GOOGLE ACCOUNT CARD
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(userDisplayName.ifBlank { "Google Account" }, style = MaterialTheme.typography.titleSmall)
                        Text(
                            userEmail.ifBlank { "Signed in" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("vault_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }

    // Set Up New E2EE Passphrase Dialog
    if (showSetupPassphraseDialog) {
        var passphrase by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var generatedSuggestion by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showSetupPassphraseDialog = false },
            title = { Text("Create E2EE Vault Passphrase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Your passphrase derives a 256-bit AES-GCM key locally. Noteberry servers never receive your passphrase or plaintext notes.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Vault passphrase (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.testTag("e2ee_passphrase_input")
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text("Confirm passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    TextButton(
                        onClick = {
                            val generated = VaultCryptoManager.generateRecoveryPassphrase()
                            generatedSuggestion = generated
                            passphrase = generated
                            confirm = generated
                        }
                    ) {
                        Text("Generate Strong 6-Word Recovery Key")
                    }
                    if (generatedSuggestion != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Save this key safely:\n$generatedSuggestion",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSetupPassphraseDialog = false
                        onSetupVaultPassphrase(passphrase)
                    },
                    enabled = passphrase.length >= 6 && passphrase == confirm,
                    modifier = Modifier.testTag("e2ee_setup_confirm_button")
                ) { Text("Encrypt & Backup") }
            },
            dismissButton = {
                TextButton(onClick = { showSetupPassphraseDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Unlock Existing Cloud Vault Passphrase Dialog
    if (showUnlockPassphraseDialog) {
        var passphrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showUnlockPassphraseDialog = false },
            title = { Text("Unlock Encrypted Cloud Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your vault passphrase to decrypt and restore your backed-up notes on this device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Vault passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.testTag("e2ee_unlock_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnlockPassphraseDialog = false
                        onUnlockCloudVault(passphrase)
                    },
                    enabled = passphrase.length >= 6
                ) { Text("Unlock & Sync") }
            },
            dismissButton = {
                TextButton(onClick = { showUnlockPassphraseDialog = false }) { Text("Cancel") }
            }
        )
    }
}
