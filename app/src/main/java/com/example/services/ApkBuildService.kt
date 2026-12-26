package com.example.services

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.model.AndroidAppPermission
import com.example.data.model.ApkBuildRequest
import com.example.data.model.ProjectNodeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Genuine Android APK project packager & remote build client.
 * - Exports a complete, real Gradle + WebView/Capacitor-ready Android project ZIP
 *   (including GitHub Actions workflow `.github/workflows/build-apk.yml` that compiles a REAL signed APK).
 * - Connects to a user-configured remote APK build server URL to trigger authentic Gradle builds.
 * - Verifies downloaded `.apk` binaries contain a real `AndroidManifest.xml` & `classes.dex`.
 * - Launches the Android system package installer via FileProvider.
 * NEVER renames a ZIP/HTML/JS file to .apk and NEVER fakes a build.
 */
class ApkBuildService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    data class RemoteBuildOutcome(
        val success: Boolean,
        val apkBytes: ByteArray? = null,
        val logOutput: String,
        val errorMessage: String? = null
    )

    suspend fun exportGradleApkProjectZip(
        request: ApkBuildRequest,
        nodes: List<ProjectNodeEntity>,
        outputUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val iconPngBytes = request.iconUri?.let { loadIconPngBytes(Uri.parse(it)) }
            context.applicationContext.contentResolver.openOutputStream(outputUri)?.use { os ->
                ZipOutputStream(os).use { zos ->
                    writeGradleProjectEntries(zos, request, nodes, iconPngBytes)
                }
            } ?: error("Could not open export location.")

            buildString {
                appendLine("Packaged complete Android Gradle project ZIP for '${request.appName}'.")
                appendLine("Package ID: ${request.packageId}  •  Version: ${request.versionName} (${request.versionCode})")
                appendLine("Included web assets: ${nodes.count { !it.isDirectory }} files")
                appendLine("Included .github/workflows/build-apk.yml for genuine cloud APK compilation via GitHub Actions.")
            }
        }
    }

    suspend fun triggerRemoteBuild(
        serverUrl: String,
        authToken: String?,
        request: ApkBuildRequest,
        nodes: List<ProjectNodeEntity>
    ): RemoteBuildOutcome = withContext(Dispatchers.IO) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext RemoteBuildOutcome(
                success = false,
                logOutput = "No remote APK build server configured.",
                errorMessage = "Enter a valid Android Gradle build server URL in Settings or APK Builder, or export the ready-to-build Gradle ZIP to compile via GitHub Actions / Android Studio."
            )
        }

        val tempZip = File.createTempFile("nexa_build_src_", ".zip", context.cacheDir)
        try {
            val iconPngBytes = request.iconUri?.let { loadIconPngBytes(Uri.parse(it)) }
            tempZip.outputStream().use { os ->
                ZipOutputStream(os).use { zos ->
                    writeGradleProjectEntries(zos, request, nodes, iconPngBytes)
                }
            }

            val permissionsJson = JSONArray().apply {
                request.permissions.forEach { put(it.manifestName) }
            }
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("appName", request.appName)
                .addFormDataPart("packageId", request.packageId)
                .addFormDataPart("versionName", request.versionName)
                .addFormDataPart("versionCode", request.versionCode.toString())
                .addFormDataPart("permissions", permissionsJson.toString())
                .addFormDataPart(
                    "projectZip",
                    "project.zip",
                    tempZip.asRequestBody("application/zip".toMediaType())
                )
                .build()

            val httpReq = Request.Builder()
                .url("$cleanUrl/build-apk")
                .apply {
                    if (!authToken.isNullOrBlank()) header("Authorization", "Bearer $authToken")
                }
                .post(body)
                .build()

            client.newCall(httpReq).execute().use { res ->
                val contentType = res.header("Content-Type").orEmpty()
                if (!res.isSuccessful) {
                    val errBody = res.body?.string().orEmpty().take(1200)
                    return@withContext RemoteBuildOutcome(
                        success = false,
                        logOutput = errBody.ifBlank { "HTTP ${res.code} ${res.message}" },
                        errorMessage = "Remote build server returned HTTP ${res.code}. Check build logs and server configuration."
                    )
                }
                if (contentType.contains("application/vnd.android.package-archive") ||
                    contentType.contains("application/octet-stream")
                ) {
                    val bytes = res.body?.bytes() ?: ByteArray(0)
                    val tempApk = File.createTempFile("nexa_verify_", ".apk", context.cacheDir)
                    tempApk.writeBytes(bytes)
                    val valid = verifyGenuineApk(tempApk)
                    tempApk.delete()
                    if (!valid) {
                        return@withContext RemoteBuildOutcome(
                            success = false,
                            logOutput = "Downloaded artifact failed APK verification (missing AndroidManifest.xml or classes.dex).",
                            errorMessage = "Server did not return a valid installable Android APK."
                        )
                    }
                    RemoteBuildOutcome(
                        success = true,
                        apkBytes = bytes,
                        logOutput = "Build succeeded on remote server (${bytes.size / 1024} KB). Verified valid Android APK structure."
                    )
                } else {
                    val jsonText = res.body?.string().orEmpty()
                    val logs = runCatching { JSONObject(jsonText).optString("logs", jsonText) }.getOrDefault(jsonText)
                    RemoteBuildOutcome(
                        success = false,
                        logOutput = logs.take(2000),
                        errorMessage = "Server responded with metadata instead of a compiled APK binary. Ensure your endpoint returns application/vnd.android.package-archive."
                    )
                }
            }
        } catch (e: Exception) {
            RemoteBuildOutcome(
                success = false,
                logOutput = e.stackTraceToString().take(800),
                errorMessage = "Remote build failed: ${e.localizedMessage ?: "Network error"}."
            )
        } finally {
            tempZip.delete()
        }
    }

    /**
     * Confirms a file is genuinely an Android APK archive rather than a renamed ZIP/HTML file.
     */
    fun verifyGenuineApk(file: File): Boolean = runCatching {
        if (!file.exists() || file.length() < 1024) return false
        ZipFile(file).use { zip ->
            val hasManifest = zip.getEntry("AndroidManifest.xml") != null
            val hasDex = zip.getEntry("classes.dex") != null
            hasManifest && hasDex
        }
    }.getOrDefault(false)

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true

    fun openInstallUnknownAppsSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(apkFile: File): Result<Unit> = runCatching {
        require(verifyGenuineApk(apkFile)) { "Refusing to install: file is not a valid compiled Android APK." }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    private fun writeGradleProjectEntries(
        zos: ZipOutputStream,
        req: ApkBuildRequest,
        nodes: List<ProjectNodeEntity>,
        iconPngBytes: ByteArray?
    ) {
        val pkgPath = req.packageId.replace('.', '/')
        val permissionsXml = req.permissions.joinToString("\n") {
            "    <uses-permission android:name=\"${it.manifestName}\" />"
        }
        val entryHtmlPath = nodes
            .filter { !it.isDirectory }
            .firstOrNull { it.relativePath.equals("index.html", ignoreCase = true) }
            ?.relativePath
            ?: nodes
                .filter { !it.isDirectory }
                .firstOrNull {
                    it.relativePath.lowercase().endsWith(".html") ||
                        it.relativePath.lowercase().endsWith(".htm")
                }
                ?.relativePath
            ?: "index.html"
        val iconAttrLine = if (iconPngBytes != null) "\n        android:icon=\"@mipmap/ic_launcher\"" else ""
        val safeAppNameKt = escapeKotlin(req.appName)
        val safeVersionKt = escapeKotlin(req.versionName)
        val safeArtifactName = req.appName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "app" }

        putText(zos, "gradle.properties", """
            org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
            android.useAndroidX=true
            android.nonTransitiveRClass=true
            kotlin.code.style=official
        """.trimIndent())

        putText(zos, "gradle/wrapper/gradle-wrapper.properties", """
            distributionBase=GRADLE_USER_HOME
            distributionPath=wrapper/dists
            distributionUrl=https\://services.gradle.org/distributions/gradle-8.10.2-bin.zip
            networkTimeout=10000
            validateDistributionUrl=true
            zipStoreBase=GRADLE_USER_HOME
            zipStorePath=wrapper/dists
        """.trimIndent())

        putText(zos, ".gitignore", """
            .gradle/
            build/
            app/build/
            local.properties
            .idea/
            *.jks
            *.keystore
        """.trimIndent())

        putText(zos, "settings.gradle.kts", """
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories {
                    google()
                    mavenCentral()
                }
            }
            rootProject.name = "$safeAppNameKt"
            include(":app")
        """.trimIndent())

        putText(zos, "build.gradle.kts", """
            plugins {
                id("com.android.application") version "8.7.3" apply false
                id("org.jetbrains.kotlin.android") version "2.0.21" apply false
            }
        """.trimIndent())

        putText(zos, "capacitor.config.json", JSONObject().apply {
            put("appId", req.packageId)
            put("appName", req.appName)
            put("webDir", "app/src/main/assets/www")
        }.toString(2))

        putText(zos, "app/proguard-rules.pro", """
            # Add project-specific ProGuard rules here.
        """.trimIndent())

        putText(zos, "app/build.gradle.kts", """
            plugins {
                id("com.android.application")
                id("org.jetbrains.kotlin.android")
            }

            android {
                namespace = "${req.packageId}"
                compileSdk = 35

                defaultConfig {
                    applicationId = "${req.packageId}"
                    minSdk = 24
                    targetSdk = 35
                    versionCode = ${req.versionCode}
                    versionName = "$safeVersionKt"
                }

                buildTypes {
                    release {
                        isMinifyEnabled = false
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro"
                        )
                    }
                }
                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
                kotlinOptions {
                    jvmTarget = "17"
                }
            }

            dependencies {
                implementation("androidx.core:core-ktx:1.15.0")
                implementation("androidx.appcompat:appcompat:1.7.0")
                implementation("androidx.webkit:webkit:1.12.1")
            }
        """.trimIndent())

        putText(zos, "app/src/main/AndroidManifest.xml", """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
            $permissionsXml
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"$iconAttrLine
                    android:supportsRtl="true"
                    android:theme="@style/Theme.NexaGeneratedApp">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true"
                        android:configChanges="orientation|screenSize|keyboardHidden">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent())

        putText(zos, "app/src/main/res/values/strings.xml", """
            <resources>
                <string name="app_name">${escapeXml(req.appName)}</string>
            </resources>
        """.trimIndent())

        putText(zos, "app/src/main/res/values/themes.xml", """
            <resources>
                <style name="Theme.NexaGeneratedApp" parent="Theme.AppCompat.DayNight.NoActionBar" />
            </resources>
        """.trimIndent())

        putText(zos, "app/src/main/java/$pkgPath/MainActivity.kt", """
            package ${req.packageId}

            import android.annotation.SuppressLint
            import android.os.Bundle
            import android.webkit.RenderProcessGoneDetail
            import android.webkit.WebChromeClient
            import android.webkit.WebResourceRequest
            import android.webkit.WebView
            import android.webkit.WebViewClient
            import androidx.activity.OnBackPressedCallback
            import androidx.appcompat.app.AppCompatActivity
            import androidx.webkit.WebViewAssetLoader

            class MainActivity : AppCompatActivity() {
                private lateinit var webView: WebView
                private val startUrl = "https://appassets.androidplatform.net/assets/www/${entryHtmlPath.trimStart('/')}"

                @SuppressLint("SetJavaScriptEnabled")
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    webView = WebView(this)
                    val loader = WebViewAssetLoader.Builder()
                        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
                        .build()
                    webView.settings.javaScriptEnabled = true
                    webView.settings.domStorageEnabled = true
                    webView.settings.allowFileAccess = false
                    webView.settings.allowContentAccess = false
                    webView.webChromeClient = WebChromeClient()
                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                            loader.shouldInterceptRequest(request.url)

                        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                            recreate()
                            return true
                        }
                    }
                    setContentView(webView)
                    webView.loadUrl(startUrl)

                    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                        override fun handleOnBackPressed() {
                            if (webView.canGoBack()) webView.goBack() else finish()
                        }
                    })
                }
            }
        """.trimIndent())

        putText(zos, ".github/workflows/build-apk.yml", """
            name: Build Android APK
            on:
              workflow_dispatch:
              push:
                branches: [ main, master ]
            jobs:
              build:
                runs-on: ubuntu-latest
                steps:
                  - uses: actions/checkout@v4
                  - uses: actions/setup-java@v4
                    with:
                      distribution: temurin
                      java-version: 17
                  - uses: android-actions/setup-android@v3
                  - name: Install Android SDK Platform 35
                    run: sdkmanager "platforms;android-35" "build-tools;35.0.0"
                  - uses: gradle/actions/setup-gradle@v4
                    with:
                      gradle-version: 8.10.2
                  - name: Build Debug APK
                    run: gradle assembleDebug --stacktrace
                  - name: Upload APK Artifact
                    uses: actions/upload-artifact@v4
                    with:
                      name: $safeArtifactName-apk
                      path: app/build/outputs/apk/debug/app-debug.apk
        """.trimIndent())

        putText(zos, "README.md", """
            # ${req.appName}
            Generated by **Nexa Omni Coding Site**.

            ## How to build a genuine installable APK
            1. Push this project to GitHub and run the **Build Android APK** workflow in GitHub Actions, then download the compiled `.apk` artifact.
            2. Or open this folder in **Android Studio** and run **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
            3. For release signing, configure your own keystore in `app/build.gradle.kts` or CI secrets. Never commit keystore passwords to Git.
        """.trimIndent())

        if (iconPngBytes != null) {
            zos.putNextEntry(ZipEntry("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"))
            zos.write(iconPngBytes)
            zos.closeEntry()
        }

        // Bundle the user's actual project files under app/src/main/assets/www/
        nodes.filter { !it.isDirectory }.forEach { node ->
            val path = "app/src/main/assets/www/${node.relativePath.trimStart('/')}"
            putText(zos, path, node.content)
        }
    }

    private fun putText(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun escapeKotlin(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("$", "\\$")

    private fun loadIconPngBytes(uri: Uri): ByteArray? = runCatching {
        context.applicationContext.contentResolver.openInputStream(uri)?.use { ins ->
            val bmp = BitmapFactory.decodeStream(ins) ?: return@use null
            val scaled = Bitmap.createScaledBitmap(bmp, 192, 192, true)
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        }
    }.getOrNull()
}
