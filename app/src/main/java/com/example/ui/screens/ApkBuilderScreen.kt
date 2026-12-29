package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.AndroidAppPermission
import com.example.ui.components.LanguageBadge
import com.example.ui.components.OnlineStatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaRose
import com.example.ui.viewmodel.ApkBuilderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkBuilderScreen(
    viewModel: ApkBuilderViewModel,
    isOnline: Boolean,
    onOpenReleaseSheet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val buildRecords by viewModel.buildRecords.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val appName by viewModel.appName.collectAsStateWithLifecycle()
    val packageId by viewModel.packageId.collectAsStateWithLifecycle()
    val versionName by viewModel.versionName.collectAsStateWithLifecycle()
    val versionCode by viewModel.versionCode.collectAsStateWithLifecycle()
    val iconUri by viewModel.iconUri.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val serverUrl by viewModel.buildServerUrl.collectAsStateWithLifecycle()
    val serverToken by viewModel.buildServerToken.collectAsStateWithLifecycle()
    val signingAlias by viewModel.signingAliasHint.collectAsStateWithLifecycle()
    val isBuilding by viewModel.isBuilding.collectAsStateWithLifecycle()
    val statusLog by viewModel.statusLog.collectAsStateWithLifecycle()
    val errorText by viewModel.errorText.collectAsStateWithLifecycle()
    val readyApk by viewModel.readyApkFile.collectAsStateWithLifecycle()

    val selectedProject = projects.firstOrNull { it.id == selectedProjectId }
    var projectMenuExpanded by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for custom APK launcher icon
    val iconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> viewModel.setIconUri(uri) }

    val exportGradleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportGradleProjectZip(uri)
    }

    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri != null) viewModel.saveReadyApkToUri(uri, context)
    }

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
                        Text("Android APK Builder", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Package supported web projects into real Android builds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OnlineStatusPill(isOnline = isOnline)
                }
            }

            // Honest Technical Architecture Notice
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Genuine APK Compilation Only",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Nexa Omni never renames a ZIP/HTML file to .apk or simulates compilation. Because Android phones do not include Gradle/JDK build tools on-device, compile a real signed APK either by (1) exporting the generated Android Gradle + GitHub Actions ZIP, or (2) connecting a remote Gradle build server URL below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onOpenReleaseSheet,
                                modifier = Modifier.testTag("apk_open_release_sheet_button")
                            ) {
                                Icon(Icons.Outlined.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Release / GitHub APK Guide")
                            }
                        }
                    }
                }
            }

            // Project Selector & App Identity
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
                        Text("1. Select Project & Identity", style = MaterialTheme.typography.titleMedium)

                        ExposedDropdownMenuBox(
                            expanded = projectMenuExpanded,
                            onExpandedChange = { projectMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedProject?.name ?: "Choose a coding project...",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Source project") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = projectMenuExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = projectMenuExpanded,
                                onDismissRequest = { projectMenuExpanded = false }
                            ) {
                                if (projects.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No local projects created yet") },
                                        onClick = { projectMenuExpanded = false }
                                    )
                                } else {
                                    projects.forEach { proj ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(proj.name, style = MaterialTheme.typography.bodyMedium)
                                                    val supportNote = if (proj.supportsWebPreview) "APK supported (HTML/CSS/JS)" else "Not supported for WebView APK"
                                                    Text(supportNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            },
                                            onClick = {
                                                viewModel.selectProject(proj)
                                                projectMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedProject != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                selectedProject.languages.forEach { LanguageBadge(it, compact = true) }
                            }
                            if (!selectedProject.supportsWebPreview) {
                                Text(
                                    text = "Unsupported project type: APK WebView/Capacitor packaging requires HTML, CSS, or JavaScript.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexaRose
                                )
                            }
                        }

                        OutlinedTextField(
                            value = appName,
                            onValueChange = viewModel::setAppName,
                            label = { Text("Android app name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("apk_app_name_input")
                        )
                        OutlinedTextField(
                            value = packageId,
                            onValueChange = viewModel::setPackageId,
                            label = { Text("Package ID") },
                            placeholder = { Text("com.example.myapp") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("apk_package_id_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = versionName,
                                onValueChange = viewModel::setVersionName,
                                label = { Text("Version name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = versionCode,
                                onValueChange = viewModel::setVersionCode,
                                label = { Text("Version code") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // App Icon Picker via Android Photo Picker
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(56.dp)
                            ) {
                                if (iconUri != null) {
                                    AsyncImage(
                                        model = Uri.parse(iconUri),
                                        contentDescription = "Selected app icon",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Outlined.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Application Icon", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (iconUri != null) "Custom icon selected" else "Optional — uses Android Photo Picker",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            ) {
                                Icon(Icons.Outlined.Image, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pick")
                            }
                        }
                    }
                }
            }

            // Permissions
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("2. Android Permissions", style = MaterialTheme.typography.titleMedium)
                        AndroidAppPermission.entries.forEach { perm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.togglePermission(perm) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = perm in permissions,
                                    onCheckedChange = { viewModel.togglePermission(perm) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(perm.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(perm.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Build & Export Actions
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("3. Build or Export Android Project", style = MaterialTheme.typography.titleMedium)

                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = viewModel::setBuildServerUrl,
                            label = { Text("Remote Gradle build server URL (optional)") },
                            placeholder = { Text("https://your-build-server.example.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = serverToken,
                            onValueChange = viewModel::setBuildServerToken,
                            label = { Text("Build server bearer token (encrypted)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Outlined.Key, null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = signingAlias,
                            onValueChange = viewModel::setSigningAliasHint,
                            label = { Text("Signing key alias note (never stores passwords)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val safe = appName.ifBlank { "nexa_app" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                    exportGradleLauncher.launch("$safe-android-gradle.zip")
                                },
                                enabled = !isBuilding,
                                modifier = Modifier.weight(1f).testTag("apk_export_gradle_zip_button")
                            ) {
                                Icon(Icons.Outlined.Archive, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export Gradle ZIP")
                            }
                            Button(
                                onClick = { viewModel.startRemoteApkBuild(isOnline) },
                                enabled = !isBuilding,
                                modifier = Modifier.weight(1f).testTag("apk_start_remote_build_button")
                            ) {
                                if (isBuilding) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Build APK")
                            }
                        }

                        if (!errorText.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = errorText.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        if (statusLog.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = statusLog,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        readyApk?.let { apkFile ->
                            Surface(
                                color = NexaEmerald.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NexaEmerald.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.CheckCircle, null, tint = NexaEmerald)
                                        Text(
                                            text = "Verified APK ready (${apkFile.length() / 1024} KB)",
                                            style = MaterialTheme.typography.titleSmall.copy(color = NexaEmerald, fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(
                                            onClick = { saveApkLauncher.launch(apkFile.name) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.Download, null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Save APK")
                                        }
                                        Button(
                                            onClick = viewModel::installReadyApk,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.InstallMobile, null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Install APK")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Build history
            if (buildRecords.isNotEmpty()) {
                item {
                    Text("Recent Packaging History", style = MaterialTheme.typography.titleMedium)
                }
                items(buildRecords, key = { it.id }) { rec ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rec.appName, style = MaterialTheme.typography.titleSmall)
                                Text(rec.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = "${rec.packageId} • v${rec.versionName} (${rec.versionCode}) • ${formatTimestamp(rec.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
