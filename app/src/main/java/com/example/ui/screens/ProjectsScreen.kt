package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ProgrammingLanguage
import com.example.data.model.ProjectEntity
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.EditLanguagesDialog
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.LanguageBadge
import com.example.ui.components.TextPromptDialog
import com.example.ui.components.formatTimestamp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    onCreateProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onUpdateLanguages: (String, List<ProgrammingLanguage>) -> Unit,
    onDuplicateProject: (String, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onImportZip: (Uri, String) -> Unit,
    onExportZip: (String, Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterLanguage by remember { mutableStateOf<ProgrammingLanguage?>(null) }

    var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var duplicateTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var langTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var exportTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingImportUri = uri
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val target = exportTarget
        if (uri != null && target != null) {
            onExportZip(target.id, uri)
        }
        exportTarget = null
    }

    val filtered = remember(projects, searchQuery, filterLanguage) {
        projects.filter { p ->
            val matchesQuery = searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true)
            val matchesLang = filterLanguage == null || filterLanguage in p.languages
            matchesQuery && matchesLang
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Projects", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${projects.size} saved locally on device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                        modifier = Modifier.testTag("projects_import_zip_button")
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import ZIP")
                    }
                    Button(
                        onClick = onCreateProject,
                        modifier = Modifier.testTag("projects_create_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search local projects...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            // Language filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterLanguage == null,
                    onClick = { filterLanguage = null },
                    label = { Text("All") }
                )
                ProgrammingLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = filterLanguage == lang,
                        onClick = { filterLanguage = if (filterLanguage == lang) null else lang },
                        label = { Text(lang.displayName) }
                    )
                }
            }

            // Project list
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyWorkspaceCard(
                            title = if (projects.isEmpty()) "No local projects yet" else "No matching projects",
                            subtitle = if (projects.isEmpty()) {
                                "Create an empty project or import an existing ZIP archive to begin coding offline."
                            } else {
                                "Try clearing your search query or language filter."
                            },
                            action = if (projects.isEmpty()) {
                                {
                                    Button(onClick = onCreateProject) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Create Project")
                                    }
                                }
                            } else null
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { project ->
                        var menuOpen by remember { mutableStateOf(false) }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("project_item_${project.id}")
                                .clickable { onOpenProject(project.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = project.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (project.languages.isEmpty()) {
                                            Text(
                                                text = "No languages selected",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            project.languages.forEach { LanguageBadge(it, compact = true) }
                                        }
                                    }
                                    val syncTag = if (project.githubRepo != null) {
                                        " • GitHub: ${project.githubOwner}/${project.githubRepo}"
                                    } else ""
                                    Text(
                                        text = "Updated ${formatTimestamp(project.updatedAt)}$syncTag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Outlined.MoreVert, contentDescription = "Project options")
                                    }
                                    DropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                                            onClick = {
                                                menuOpen = false
                                                renameTarget = project
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Edit languages") },
                                            leadingIcon = { Icon(Icons.Outlined.Code, null) },
                                            onClick = {
                                                menuOpen = false
                                                langTarget = project
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Duplicate") },
                                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                            onClick = {
                                                menuOpen = false
                                                duplicateTarget = project
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export ZIP") },
                                            leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                                            onClick = {
                                                menuOpen = false
                                                exportTarget = project
                                                val safeName = project.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                                exportZipLauncher.launch("$safeName.zip")
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                                            },
                                            onClick = {
                                                menuOpen = false
                                                deleteTarget = project
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    renameTarget?.let { target ->
        TextPromptDialog(
            title = "Rename Project",
            label = "New project name",
            initialValue = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenameProject(target.id, newName)
                renameTarget = null
            }
        )
    }

    duplicateTarget?.let { target ->
        TextPromptDialog(
            title = "Duplicate Project",
            label = "Copy name",
            initialValue = "${target.name} Copy",
            confirmLabel = "Duplicate",
            onDismiss = { duplicateTarget = null },
            onConfirm = { copyName ->
                onDuplicateProject(target.id, copyName)
                duplicateTarget = null
            }
        )
    }

    langTarget?.let { target ->
        EditLanguagesDialog(
            current = target.languages,
            onDismiss = { langTarget = null },
            onSave = { updated ->
                onUpdateLanguages(target.id, updated)
                langTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        DeleteConfirmDialog(
            title = "Delete '${target.name}'?",
            message = "This permanently deletes all local files and folders for this project from your device storage. This action cannot be undone.",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeleteProject(target.id)
                deleteTarget = null
            }
        )
    }

    pendingImportUri?.let { uri ->
        TextPromptDialog(
            title = "Import ZIP Project",
            label = "Project name",
            initialValue = "Imported Project",
            confirmLabel = "Import",
            supportingText = "Text source files and folder structures will be imported privately to device storage (max 20 MB, zip-slip protected).",
            onDismiss = { pendingImportUri = null },
            onConfirm = { name ->
                onImportZip(uri, name)
                pendingImportUri = null
            }
        )
    }
}
