package com.custom.teldrive.nativeapp.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.custom.teldrive.nativeapp.data.WorkspaceRepository
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.custom.teldrive.nativeapp.data.WorkspaceProfile
import com.custom.teldrive.nativeapp.data.WorkspaceSetupService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class AppTab(val title: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Files("Files", Icons.Filled.Folder),
    Gallery("Gallery", Icons.Filled.Image),
    Transfers("Transfers", Icons.Filled.SwapVert),
    Settings("Settings", Icons.Filled.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeldriveRoot(
    repository: WorkspaceRepository? = null,
    setupService: WorkspaceSetupService? = null,
) {
    var selectedTab by remember { mutableStateOf(AppTab.Home) }
    var showWorkspaces by remember { mutableStateOf(false) }
    var showWorkspaceSetup by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<WorkspaceProfile?>(null) }
    var workspaceActionError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val workspaces = repository?.workspaces?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    val selectedWorkspace = repository?.selectedWorkspace?.collectAsStateWithLifecycle(initialValue = null)?.value

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Teldrive", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(selectedWorkspace?.displayLabel ?: "No workspace selected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { /* Search flow is added with the API client. */ }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search files")
                    }
                    IconButton(onClick = { showWorkspaces = true }) {
                        Icon(Icons.Filled.AccountCircle, contentDescription = "Switch workspace")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }
    ) { insets ->
        when (selectedTab) {
            AppTab.Home -> HomeScreen(Modifier.padding(insets))
            AppTab.Files -> EmptyFeatureScreen("Files", "Browse folders and files from your connected drive.", Modifier.padding(insets))
            AppTab.Gallery -> EmptyFeatureScreen("Gallery", "Photos and videos will appear here when a workspace is connected.", Modifier.padding(insets))
            AppTab.Transfers -> EmptyFeatureScreen("Transfers", "Uploads, downloads, and Aria2 tasks will be shown here.", Modifier.padding(insets))
            AppTab.Settings -> EmptyFeatureScreen("Settings", "Workspace, transfer, security, and app preferences.", Modifier.padding(insets))
        }
    }

    if (showWorkspaces) {
        ModalBottomSheet(onDismissRequest = { showWorkspaces = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Workspaces", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text("Profile credentials stay on this device and are encrypted with Android Keystore.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (workspaces.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text("No workspace connected", fontWeight = FontWeight.Medium)
                                Text("Add a Neon-backed profile to begin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    workspaces.forEachIndexed { index, profile ->
                        if (index > 0) HorizontalDivider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(profile.displayLabel, fontWeight = FontWeight.Medium)
                                Text(
                                    buildString {
                                        append(profile.authState.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() })
                                        if (profile.isSelected) append(" · selected")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = {
                                    if (repository == null) return@TextButton
                                    scope.launch {
                                        try {
                                            repository.activate(profile.profileId)
                                            showWorkspaces = false
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (error: Exception) {
                                            workspaceActionError = error.message ?: "Could not select workspace"
                                        }
                                    }
                                },
                            ) { Text(if (profile.isSelected) "Active" else "Use") }
                            IconButton(onClick = { pendingDelete = profile }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${profile.displayLabel}")
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        showWorkspaces = false
                        showWorkspaceSetup = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Add workspace")
                }
            }
        }
    }
    if (showWorkspaceSetup) {
        ModalBottomSheet(onDismissRequest = { showWorkspaceSetup = false }) {
            WorkspaceSetupSheet(
                repository = repository,
                setupService = setupService,
                onSaved = {
                    showWorkspaceSetup = false
                    showWorkspaces = true
                },
                onCancel = { showWorkspaceSetup = false },
            )
        }
    }
    pendingDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove workspace?") },
            text = { Text("Remove ${profile.displayLabel} and erase its locally encrypted credentials? This does not delete cloud data.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    val target = repository ?: return@TextButton
                    scope.launch {
                        try {
                            target.delete(profile.profileId)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            workspaceActionError = error.message ?: "Could not remove workspace"
                        }
                    }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
    workspaceActionError?.let { message ->
        AlertDialog(
            onDismissRequest = { workspaceActionError = null },
            title = { Text("Workspace action failed") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { workspaceActionError = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            AssistChip(onClick = {}, label = { Text("No drive connected") }, leadingIcon = {
                Icon(Icons.Filled.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
            })
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your library", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Connect a workspace to see your storage", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.height(10.dp))
                    Text("— / — used", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        item {
            Text("Categories", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CategoryCard("Images", Icons.Filled.Image, Modifier.weight(1f))
                CategoryCard("Videos", Icons.Outlined.Movie, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CategoryCard("Audio", Icons.Outlined.AudioFile, Modifier.weight(1f))
                CategoryCard("Documents", Icons.Outlined.Description, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent files", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            Text("Recent activity will appear after connecting a workspace.", Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CategoryCard(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun EmptyFeatureScreen(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
