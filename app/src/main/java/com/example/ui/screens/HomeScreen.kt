package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ProjectEntity
import com.example.data.model.StorageStats
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.LanguageBadge
import com.example.ui.components.NexaLogoMark
import com.example.ui.components.OnlineStatusPill
import com.example.ui.components.StorageMeterCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaIndigo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    recentProjects: List<ProjectEntity>,
    storageStats: StorageStats,
    isOnline: Boolean,
    onCreateProject: () -> Unit,
    onQuickCode: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenApkBuilder: () -> Unit,
    onOpenGitHub: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val features = listOf(
        StudioFeature("8 Languages", "Auto-detect or pick up to 3", Icons.Outlined.Code, NexaCyan),
        StudioFeature("Offline Storage", "Private device file tree", Icons.Outlined.CloudOff, Color(0xFF10B981)),
        StudioFeature("Live Preview", "Sandboxed WebView runtime", Icons.Outlined.PlayCircleOutline, Color(0xFFF59E0B)),
        StudioFeature("AI Code Review", "Online diagnostics & fixes", Icons.Outlined.AutoAwesome, NexaIndigo),
        StudioFeature("APK Builder", "Gradle/Actions & remote builds", Icons.Outlined.Android, Color(0xFF34D399)),
        StudioFeature("GitHub Sync", "Optional PAT repo import/push", Icons.Outlined.Sync, Color(0xFFA78BFA))
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Branded Header Bar
            item {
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
                        NexaLogoMark(size = 38.dp)
                        Column {
                            Text(
                                text = "Nexa Omni Coding Site",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Code Your Future.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OnlineStatusPill(isOnline = isOnline)
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Open settings"
                            )
                        }
                    }
                }
            }

            // Hero Studio Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.extraLarge)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero_1797698825052),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE8090D16),
                                        Color(0xBA090D16),
                                        Color(0x66090D16)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = NexaCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NexaCyan.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "OFFLINE-FIRST ANDROID STUDIO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = NexaCyan,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "Build, preview & package right from your device.",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = Color(0xFFF8FAFC),
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Jump straight into coding or paste code — the live Coding Sensor auto-detects your language with zero file setup.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFCBD5E1))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onQuickCode,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NexaCyan,
                                    contentColor = Color(0xFF042F3A)
                                ),
                                modifier = Modifier.testTag("home_quick_code_button")
                            ) {
                                Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Quick Code", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onCreateProject,
                                border = BorderStroke(1.dp, NexaCyan.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF1F5F9)),
                                modifier = Modifier.testTag("home_create_project_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Project")
                            }
                            OutlinedButton(
                                onClick = onOpenProjects,
                                border = BorderStroke(1.dp, Color(0x8894A3B8)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF1F5F9)),
                                modifier = Modifier.testTag("home_open_projects_button")
                            ) {
                                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Projects")
                            }
                        }
                    }
                }
            }

            // Recent Projects Section — zero sample/demo items
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Projects",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (recentProjects.isNotEmpty()) {
                        TextButton(onClick = onOpenProjects) {
                            Text("View all")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (recentProjects.isEmpty()) {
                item {
                    EmptyWorkspaceCard(
                        title = "Your workspace is clean",
                        subtitle = "No sample or demo projects are included. Tap Quick Code to jump right in and start typing or pasting — language auto-detects automatically.",
                        action = {
                            Button(onClick = onQuickCode) {
                                Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Coding Now")
                            }
                        }
                    )
                }
            } else {
                items(recentProjects.take(4), key = { it.id }) { project ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recent_project_card_${project.id}")
                            .clickable { onOpenProject(project.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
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
                                            text = "No languages tagged",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        project.languages.forEach { lang ->
                                            LanguageBadge(language = lang, compact = true)
                                        }
                                    }
                                }
                                Text(
                                    text = "Updated ${formatTimestamp(project.updatedAt)}  •  Device local",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "Open project",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Local Storage Overview
            item {
                StorageMeterCard(stats = storageStats)
            }

            // Features Grid
            item {
                Text(
                    text = "Studio Capabilities",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    features.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { feature ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            when (feature.title) {
                                                "APK Builder" -> onOpenApkBuilder()
                                                "GitHub Sync" -> onOpenGitHub()
                                                "Offline Storage" -> onOpenSettings()
                                                else -> onOpenProjects()
                                            }
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = feature.accent.copy(alpha = 0.14f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = feature.icon,
                                                    contentDescription = null,
                                                    tint = feature.accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = feature.title,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = feature.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Storage transparency notice
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Projects are saved privately inside the app's local Android storage so you can edit offline without permissions. Use ZIP Export inside Projects to copy source code to shared folders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

private data class StudioFeature(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)
