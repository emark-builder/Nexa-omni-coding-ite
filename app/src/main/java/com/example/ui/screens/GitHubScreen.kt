package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.ProjectEntity
import com.example.ui.components.OnlineStatusPill
import com.example.ui.theme.NexaAmber
import com.example.ui.theme.NexaEmerald
import com.example.ui.viewmodel.GitHubViewModel

@Composable
fun GitHubScreen(
    viewModel: GitHubViewModel,
    isOnline: Boolean,
    onProjectImported: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val repos by viewModel.repos.collectAsStateWithLifecycle()
    val localProjects by viewModel.localProjects.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMsg by viewModel.errorMessage.collectAsStateWithLifecycle()

    var tokenInput by remember { mutableStateOf("") }
    var pushTargetProject by remember { mutableStateOf<ProjectEntity?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GitHub Integration", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Optional cloud repository sync using encrypted PAT",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OnlineStatusPill(isOnline = isOnline)
                }
            }

            if (!isOnline) {
                item {
                    Surface(
                        color = NexaAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NexaAmber.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.CloudOff, null, tint = NexaAmber)
                            Text(
                                text = "You are offline. GitHub sync requires internet access. All local device editing continues normally.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (!statusMsg.isNullOrBlank()) {
                item {
                    Surface(
                        color = NexaEmerald.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, NexaEmerald.copy(alpha = 0.4f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaEmerald,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (user == null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Connect GitHub Account", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Enter a GitHub Personal Access Token with 'repo' scope to list, import, push, and pull real repositories. Your token is encrypted with Android Keystore AES-256-GCM and never shared with third parties.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                label = { Text("Personal Access Token (ghp_...)") },
                                leadingIcon = { Icon(Icons.Outlined.Key, null) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("github_token_input")
                            )
                            Button(
                                onClick = { viewModel.connectWithToken(tokenInput) },
                                enabled = !isBusy && isOnline && tokenInput.isNotBlank(),
                                modifier = Modifier.testTag("github_connect_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("Connect GitHub")
                            }
                        }
                    }
                }
            } else {
                // Connected Profile
                val profile = user!!
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = profile.avatarUrl,
                                contentDescription = "GitHub avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(46.dp).clip(CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "@${profile.login} • ${profile.publicRepos} public repos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = viewModel::refreshRepos, enabled = !isBusy && isOnline) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh repositories")
                            }
                            IconButton(onClick = viewModel::disconnect) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Disconnect GitHub")
                            }
                        }
                    }
                }

                // Local Projects Push / Pull
                if (localProjects.isNotEmpty()) {
                    item {
                        Text("Sync Local Projects", style = MaterialTheme.typography.titleMedium)
                    }
                    items(localProjects, key = { "local_${it.id}" }) { proj ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (proj.githubRepo != null) "Linked: ${proj.githubOwner}/${proj.githubRepo} (${proj.githubBranch})" else "Not yet linked to a repo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (proj.githubRepo != null) {
                                        OutlinedButton(
                                            onClick = { viewModel.pullLinkedProject(proj) },
                                            enabled = !isBusy && isOnline
                                        ) {
                                            Text("Pull")
                                        }
                                        Button(
                                            onClick = { viewModel.pushLinkedProject(proj, "Update from Nexa Omni Coding Site") },
                                            enabled = !isBusy && isOnline
                                        ) {
                                            Text("Push")
                                        }
                                    } else {
                                        Button(
                                            onClick = { pushTargetProject = proj },
                                            enabled = !isBusy && isOnline
                                        ) {
                                            Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Export")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Remote Repositories
                item {
                    Text("Your GitHub Repositories (${repos.size})", style = MaterialTheme.typography.titleMedium)
                }

                items(repos, key = { it.id }) { repo ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (repo.isPrivate) {
                                        Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(14.dp), tint = NexaAmber)
                                    }
                                    Text(
                                        text = repo.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Outlined.StarOutline, null, modifier = Modifier.size(14.dp))
                                    Text("${repo.stargazersCount}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (repo.description.isNotBlank()) {
                                Text(
                                    text = repo.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${repo.language.ifBlank { "Mixed" }} • branch: ${repo.defaultBranch} • ${repo.updatedAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { viewModel.importRepoAsLocalProject(repo, onProjectImported) },
                                    enabled = !isBusy && isOnline
                                ) {
                                    Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import")
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    pushTargetProject?.let { proj ->
        var repoName by remember { mutableStateOf(proj.name.lowercase().replace(Regex("[^a-z0-9._-]"), "-")) }
        var isPrivate by remember { mutableStateOf(true) }
        var commitMsg by remember { mutableStateOf("Initial commit from Nexa Omni Coding Site") }

        AlertDialog(
            onDismissRequest = { pushTargetProject = null },
            title = { Text("Export '${proj.name}' to GitHub") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = repoName,
                        onValueChange = { repoName = it },
                        label = { Text("New repository name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = commitMsg,
                        onValueChange = { commitMsg = it },
                        label = { Text("Commit message") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPrivate, onCheckedChange = { isPrivate = it })
                        Text("Private repository", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.pushProjectToNewRepo(proj.id, repoName, isPrivate, commitMsg)
                        pushTargetProject = null
                    },
                    enabled = repoName.trim().isNotEmpty()
                ) {
                    Text("Create & Push")
                }
            },
            dismissButton = {
                TextButton(onClick = { pushTargetProject = null }) { Text("Cancel") }
            }
        )
    }
}
