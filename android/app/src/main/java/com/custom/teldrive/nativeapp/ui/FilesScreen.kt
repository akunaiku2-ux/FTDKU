package com.custom.teldrive.nativeapp.ui

import java.io.IOException
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.custom.teldrive.nativeapp.data.TeldriveApiClient
import com.custom.teldrive.nativeapp.data.TeldriveApiException
import com.custom.teldrive.nativeapp.data.TeldriveFile
import com.custom.teldrive.nativeapp.data.WorkspaceProfile
import com.custom.teldrive.nativeapp.data.WorkspaceRepository
import kotlinx.coroutines.CancellationException

private data class FolderBreadcrumb(val id: String, val name: String)

@Composable
fun FilesScreen(
    workspace: WorkspaceProfile?,
    repository: WorkspaceRepository?,
    modifier: Modifier = Modifier,
) {
    val profileId = workspace?.profileId
    val breadcrumbs = remember(profileId) { mutableStateListOf<FolderBreadcrumb>() }
    val parentId = breadcrumbs.lastOrNull()?.id
    var files by remember(profileId) { mutableStateOf<List<TeldriveFile>>(emptyList()) }
    var nextCursor by remember(profileId) { mutableStateOf<String?>(null) }
    var message by remember(profileId) {
        mutableStateOf(
            when {
                workspace == null || repository == null -> "Select or add a workspace to browse files."
                workspace.authState != WorkspaceProfile.READY -> "Complete Telegram sign-in for ${workspace.displayLabel} to browse files."
                else -> null
            },
        )
    }
    var isLoading by remember(profileId) { mutableStateOf(workspace?.authState == WorkspaceProfile.READY && repository != null) }
    var isLoadingMore by remember(profileId) { mutableStateOf(false) }
    var requestedCursor by remember(profileId) { mutableStateOf<String?>(null) }
    var refreshGeneration by remember(profileId) { mutableIntStateOf(0) }

    LaunchedEffect(profileId, workspace?.authState, parentId, refreshGeneration) {
        files = emptyList()
        nextCursor = null
        requestedCursor = null
        message = null
        if (workspace == null || repository == null) {
            message = "Select or add a workspace to browse files."
        } else if (workspace.authState != WorkspaceProfile.READY) {
            message = "Complete Telegram sign-in for ${workspace.displayLabel} to browse files."
        } else {
            isLoading = true
            try {
                val page = requestFilePage(repository, workspace, parentId, null)
                files = page.items
                nextCursor = page.nextCursor
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: TeldriveApiException) {
                message = when (error.statusCode) {
                    401 -> "The session has expired. Sign in again to browse files."
                    else -> "The local engine returned HTTP ${error.statusCode}."
                }
            } catch (_: IOException) {
                message = "Could not reach the local Teldrive engine."
            } catch (_: Exception) {
                message = "Could not load files. Check the workspace configuration and try again."
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(profileId, parentId, requestedCursor, refreshGeneration) {
        val cursor = requestedCursor ?: return@LaunchedEffect
        val activeRepository = repository ?: return@LaunchedEffect
        val activeWorkspace = workspace ?: return@LaunchedEffect
        isLoadingMore = true
        try {
            val page = requestFilePage(activeRepository, activeWorkspace, parentId, cursor)
            files = files + page.items
            nextCursor = page.nextCursor
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: TeldriveApiException) {
            message = if (error.statusCode == 401) {
                "The session has expired. Sign in again to browse files."
            } else {
                "Could not load the next page (HTTP ${error.statusCode})."
            }
        } catch (_: IOException) {
            message = "The local Teldrive engine became unavailable."
        } catch (_: Exception) {
            message = "Could not load the next page. Try refreshing."
        } finally {
            isLoadingMore = false
            requestedCursor = null
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (breadcrumbs.isNotEmpty()) {
                IconButton(onClick = { breadcrumbs.removeAt(breadcrumbs.lastIndex) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to parent folder")
                }
            }
            Column(Modifier.weight(1f)) {
                Text("Files", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    breadcrumbs.lastOrNull()?.name ?: workspace?.displayLabel ?: "No workspace",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { refreshGeneration++ }, enabled = !isLoading && !isLoadingMore) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh files")
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 10.dp))
        if (isLoading) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
        } else if (message != null) {
            Column(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(message.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (workspace?.authState == WorkspaceProfile.READY && repository != null) {
                    Button(onClick = { refreshGeneration++ }) { Text("Try again") }
                }
            }
        } else if (files.isEmpty()) {
            Text("This folder is empty.", Modifier.padding(top = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(files, key = { it.id }) { file ->
                    FileRow(file) {
                        if (file.kind == "folder") breadcrumbs.add(FolderBreadcrumb(file.id, file.name))
                    }
                }
                nextCursor?.let { cursor ->
                    item(key = "load-more") {
                        Button(
                            onClick = { requestedCursor = cursor },
                            enabled = !isLoadingMore,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        ) {
                            if (isLoadingMore) CircularProgressIndicator() else Text("Load more")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileRow(file: TeldriveFile, onClick: () -> Unit) {
    val isFolder = file.kind == "folder"
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = isFolder, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (isFolder) Icons.Filled.Folder else Icons.Outlined.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(file.name, style = MaterialTheme.typography.bodyLarge, fontWeight = if (isFolder) FontWeight.Medium else FontWeight.Normal)
            val details = listOfNotNull(file.mimeType, file.size?.let(::formatBytes)).joinToString(" · ")
            if (details.isNotBlank()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private suspend fun requestFilePage(
    repository: WorkspaceRepository,
    workspace: WorkspaceProfile,
    parentId: String?,
    cursor: String?,
) = with(repository) {
    val secrets = readSecrets(workspace.profileId) ?: error("Workspace credentials are missing")
    require(secrets.enginePort in 1..65535) { "Workspace engine port is invalid" }
    if (secrets.accessToken.isBlank()) throw TeldriveApiException(401, "Workspace is not signed in")
    TeldriveApiClient("http://127.0.0.1:${secrets.enginePort}")
        .listFiles(secrets.accessToken, parentId = parentId, cursor = cursor)
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1_000 -> "$bytes B"
    bytes < 1_000_000 -> "%.1f KB".format(bytes / 1_000.0)
    bytes < 1_000_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    else -> "%.1f GB".format(bytes / 1_000_000_000.0)
}
