package com.custom.teldrive.nativeapp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.custom.teldrive.nativeapp.data.ConfigToml
import com.custom.teldrive.nativeapp.data.WorkspaceRepository
import com.custom.teldrive.nativeapp.data.WorkspaceSecrets
import com.custom.teldrive.nativeapp.data.WorkspaceSetupService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val MAX_CONFIG_BYTES = 1_048_576

@Composable
fun WorkspaceSetupSheet(
    repository: WorkspaceRepository?,
    setupService: WorkspaceSetupService? = null,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf("") }
    var databaseUrl by remember { mutableStateOf("") }
    var apiId by remember { mutableStateOf("") }
    var apiHash by remember { mutableStateOf("") }
    var enginePort by remember { mutableStateOf("8080") }
    var lanSharing by remember { mutableStateOf(false) }
    var pastedConfig by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val importConfig = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("Could not open the selected TOML file")
                        input.use {
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(8_192)
                            while (true) {
                                val count = it.read(buffer)
                                if (count < 0) break
                                require(output.size() + count <= MAX_CONFIG_BYTES) { "TOML file is too large" }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray().toString(Charsets.UTF_8)
                        }
                    }
                    val secrets = ConfigToml.parse(content)
                    pastedConfig = content
                    databaseUrl = secrets.neonDatabaseUrl
                    apiId = secrets.apiId
                    apiHash = secrets.apiHash
                    enginePort = secrets.enginePort.toString()
                    errorMessage = null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    errorMessage = error.message ?: "Could not import this config file"
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Add workspace", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Configuration is saved locally before Telegram authentication. The Neon URL and API hash are encrypted at rest.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(label, { label = it }, label = { Text("Workspace name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            databaseUrl,
            { databaseUrl = it; pastedConfig = "" },
            label = { Text("Neon PostgreSQL URL") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(apiId, { apiId = it; pastedConfig = "" }, label = { Text("API ID") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(
                apiHash,
                { apiHash = it; pastedConfig = "" },
                label = { Text("API hash") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            enginePort,
            { enginePort = it.filter { character -> character.isDigit() }.take(5) },
            label = { Text("Local engine port") },
            supportingText = { Text("Loopback only by default; LAN exposure stays disabled until explicitly enabled.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked = lanSharing, onCheckedChange = { lanSharing = it })
            Text("Explicitly allow LAN access")
        }
        TextButton(onClick = { importConfig.launch(arrayOf("*/*")) }) {
            Text("Import config.toml")
        }
        OutlinedTextField(
            pastedConfig,
            { content ->
                pastedConfig = content
                runCatching { ConfigToml.parse(content) }.getOrNull()?.let { enginePort = it.enginePort.toString() }
            },
            label = { Text("Quick paste config.toml (optional)") },
            minLines = 3,
            maxLines = 6,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onCancel, enabled = !saving, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    val targetRepository = repository
                    if (targetRepository == null) {
                        errorMessage = "Local workspace storage is not available"
                        return@Button
                    }
                    saving = true
                    errorMessage = null
                    scope.launch {
                        try {
                            val values = if (pastedConfig.isNotBlank()) {
                                ConfigToml.parse(pastedConfig)
                            } else {
                                WorkspaceSecrets(databaseUrl.trim(), apiId.trim(), apiHash)
                            }
                            val port = enginePort.toIntOrNull()?.takeIf { it in 1..65535 }
                                ?: error("Engine port must be between 1 and 65535")
                            val workspaceLabel = label.ifBlank { "Workspace" }
                            val allowLan = lanSharing
                            withContext(Dispatchers.IO) {
                                if (setupService != null) {
                                    setupService.beginTelegramLogin(
                                        label = workspaceLabel,
                                        secrets = values,
                                        port = port,
                                        lanSharing = allowLan,
                                    )
                                } else {
                                    targetRepository.saveDraft(workspaceLabel, values)
                                }
                            }
                            onSaved()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            errorMessage = error.message ?: "Could not save workspace"
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.weight(1f),
            ) {
                if (saving) CircularProgressIndicator() else Text("Save securely")
            }
        }
    }
}
