package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald

/**
 * In-app "Release / GitHub APK" bottom sheet showing build metadata,
 * checksum verification commands, required GitHub Secrets (never hardcoded),
 * and release checklist alongside AI Studio's Generate APK/AAB workflow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseApkSheet(
    onDismiss: () -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val versionTag = "v${BuildConfig.VERSION_NAME}"

    val copyText: (String, String) -> Unit = { label, value ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        onCopiedMessage("Copied $label to clipboard.")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.testTag("release_apk_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NexaEmerald.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RocketLaunch,
                        contentDescription = null,
                        tint = NexaEmerald,
                        modifier = Modifier.padding(8.dp).size(20.dp)
                    )
                }
                Column {
                    Text("Release / GitHub APK", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "CI/CD workflow ready • AI Studio Generate APK/AAB intact",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Build Metadata Card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetadataRow("Application ID", BuildConfig.APPLICATION_ID)
                    MetadataRow("Version", "${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
                    MetadataRow("Suggested Tag", versionTag)
                    MetadataRow("Build Type", BuildConfig.BUILD_TYPE)
                    MetadataRow("Baseline Debug APK", "~27 MB (app-debug.apk)")
                    MetadataRow("Workflow File", ".github/workflows/android-apk.yml")
                }
            }

            // Required GitHub Secrets (names only — never hardcoded values)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Key, null, tint = NexaCyan, modifier = Modifier.size(18.dp))
                        Text("Required GitHub Secrets", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "Add these under Repository → Settings → Secrets and variables → Actions. Without them, the workflow still builds & uploads the unsigned/debug APK cleanly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(
                        "KEYSTORE_BASE64" to "Base64-encoded upload keystore (.jks)",
                        "STORE_PASSWORD" to "Keystore password",
                        "KEY_ALIAS" to "Key alias (defaults to \"upload\")",
                        "KEY_PASSWORD" to "Signing key password"
                    ).forEach { (secret, desc) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = secret,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { copyText(secret, secret) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy $secret", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Copyable Release Commands
            Text("Copyable Release Commands", style = MaterialTheme.typography.titleSmall)

            CopyableCommandCard(
                label = "Build Debug APK & Checksum",
                command = "./gradlew :app:assembleDebug && sha256sum app/build/outputs/apk/debug/app-debug.apk",
                onCopy = { copyText("Debug build command", it) }
            )
            CopyableCommandCard(
                label = "Generate Upload Keystore",
                command = "keytool -genkeypair -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload",
                onCopy = { copyText("keytool command", it) }
            )
            CopyableCommandCard(
                label = "Encode Keystore (Linux)",
                command = "base64 -w 0 my-upload-key.jks",
                onCopy = { copyText("base64 command", it) }
            )
            CopyableCommandCard(
                label = "Tag & Trigger GitHub Release",
                command = "git tag $versionTag && git push origin $versionTag",
                onCopy = { copyText("git tag command", it) }
            )
            CopyableCommandCard(
                label = "Verify Downloaded APK Checksum",
                command = "sha256sum -c app-debug.apk.sha256",
                onCopy = { copyText("checksum verify command", it) }
            )

            // Quick Release Checklist
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.CheckCircle, null, tint = NexaEmerald, modifier = Modifier.size(18.dp))
                Text(
                    text = "Full checklist & troubleshooting live in docs/GITHUB_APK_RELEASE.md",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Android, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Prefer one-click builds? Use Generate APK/AAB directly from the AI Studio menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        )
    }
}

@Composable
private fun CopyableCommandCard(
    label: String,
    command: String,
    onCopy: (String) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = command,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                )
            }
            IconButton(onClick = { onCopy(command) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}
