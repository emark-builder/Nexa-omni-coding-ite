package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.StudioContainer
import com.example.data.model.AndroidAppPermission
import com.example.data.model.ApkBuildRequest
import com.example.data.model.BuildRecordEntity
import com.example.data.model.ProjectEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class ApkBuilderViewModel(private val container: StudioContainer) : ViewModel() {

    val projects: StateFlow<List<ProjectEntity>> = container.repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val buildRecords: StateFlow<List<BuildRecordEntity>> = container.repository.buildRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _appName = MutableStateFlow("")
    val appName: StateFlow<String> = _appName.asStateFlow()

    private val _packageId = MutableStateFlow("com.developer.myapp")
    val packageId: StateFlow<String> = _packageId.asStateFlow()

    private val _versionName = MutableStateFlow("1.0.0")
    val versionName: StateFlow<String> = _versionName.asStateFlow()

    private val _versionCode = MutableStateFlow("1")
    val versionCode: StateFlow<String> = _versionCode.asStateFlow()

    private val _iconUri = MutableStateFlow<String?>(null)
    val iconUri: StateFlow<String?> = _iconUri.asStateFlow()

    private val _permissions = MutableStateFlow(setOf(AndroidAppPermission.INTERNET))
    val permissions: StateFlow<Set<AndroidAppPermission>> = _permissions.asStateFlow()

    private val _buildServerUrl = MutableStateFlow("")
    val buildServerUrl: StateFlow<String> = _buildServerUrl.asStateFlow()

    private val _buildServerToken = MutableStateFlow("")
    val buildServerToken: StateFlow<String> = _buildServerToken.asStateFlow()

    private val _signingAliasHint = MutableStateFlow("")
    val signingAliasHint: StateFlow<String> = _signingAliasHint.asStateFlow()

    private val _isBuilding = MutableStateFlow(false)
    val isBuilding: StateFlow<Boolean> = _isBuilding.asStateFlow()

    private val _statusLog = MutableStateFlow("")
    val statusLog: StateFlow<String> = _statusLog.asStateFlow()

    private val _errorText = MutableStateFlow<String?>(null)
    val errorText: StateFlow<String?> = _errorText.asStateFlow()

    private val _readyApkFile = MutableStateFlow<File?>(null)
    val readyApkFile: StateFlow<File?> = _readyApkFile.asStateFlow()

    init {
        viewModelScope.launch {
            val s = container.settingsStore.settingsFlow.first()
            _buildServerUrl.value = s.apkBuildServerUrl
            _signingAliasHint.value = container.credentialStore.getKeystoreAliasHint()
            _buildServerToken.value = container.credentialStore.getBuildServerToken().orEmpty()
        }
    }

    fun selectProject(project: ProjectEntity) {
        _selectedProjectId.value = project.id
        if (_appName.value.isBlank()) _appName.value = project.name
        val sanitized = project.name.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }
        _packageId.value = "com.developer.$sanitized"
        _errorText.value = null
    }

    fun setAppName(v: String) { _appName.value = v }
    fun setPackageId(v: String) { _packageId.value = v }
    fun setVersionName(v: String) { _versionName.value = v }
    fun setVersionCode(v: String) { _versionCode.value = v.filter { it.isDigit() } }
    fun setIconUri(uri: Uri?) { _iconUri.value = uri?.toString() }
    fun setBuildServerUrl(v: String) {
        _buildServerUrl.value = v
        viewModelScope.launch { container.settingsStore.updateApkBuildServerUrl(v) }
    }
    fun setBuildServerToken(v: String) {
        _buildServerToken.value = v
        container.credentialStore.saveBuildServerToken(v)
    }
    fun setSigningAliasHint(v: String) {
        _signingAliasHint.value = v
        container.credentialStore.saveKeystoreAliasHint(v)
    }

    fun togglePermission(permission: AndroidAppPermission) {
        val current = _permissions.value
        _permissions.value = if (permission in current) current - permission else current + permission
    }

    private fun validateRequest(): Result<ApkBuildRequest> = runCatching {
        val projectId = _selectedProjectId.value ?: error("Select a project to package.")
        val project = projects.value.firstOrNull { it.id == projectId } ?: error("Selected project not found.")
        require(project.supportsWebPreview) {
            "Only web projects containing HTML, CSS, or JavaScript can be packaged into a WebView/Capacitor Android APK. ${project.name} uses ${project.languages.joinToString { it.displayName }}."
        }
        val name = _appName.value.trim()
        require(name.isNotBlank()) { "Enter an Android application name." }
        val pkg = _packageId.value.trim()
        require(Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$").matches(pkg)) {
            "Package ID must follow reverse-domain format (e.g. com.company.myapp)."
        }
        val vName = _versionName.value.trim().ifBlank { "1.0.0" }
        val vCode = _versionCode.value.toIntOrNull()?.coerceAtLeast(1) ?: 1
        ApkBuildRequest(
            projectId = projectId,
            appName = name,
            packageId = pkg,
            versionName = vName,
            versionCode = vCode,
            iconUri = _iconUri.value,
            permissions = _permissions.value
        )
    }

    fun exportGradleProjectZip(outputUri: Uri) {
        val req = validateRequest().getOrElse {
            _errorText.value = it.localizedMessage
            return
        }
        viewModelScope.launch {
            _isBuilding.value = true
            _errorText.value = null
            _statusLog.value = "Packaging Android Gradle & GitHub Actions APK project..."
            val nodes = container.repository.getNodesSnapshot(req.projectId)
            val hasHtml = nodes.any { !it.isDirectory && it.relativePath.lowercase().endsWith(".html") }
            if (!hasHtml) {
                _isBuilding.value = false
                _errorText.value = "Project must contain at least one .html entry file (e.g. index.html) before packaging."
                _statusLog.value = ""
                return@launch
            }
            val result = container.apkBuildService.exportGradleApkProjectZip(req, nodes, outputUri)
            result.onSuccess { log ->
                _statusLog.value = log
                container.repository.insertBuildRecord(
                    BuildRecordEntity(
                        projectId = req.projectId,
                        appName = req.appName,
                        packageId = req.packageId,
                        versionName = req.versionName,
                        versionCode = req.versionCode,
                        status = "EXPORTED_PROJECT",
                        logSummary = log
                    )
                )
            }.onFailure { err ->
                _errorText.value = err.localizedMessage ?: "Export failed."
                _statusLog.value = ""
            }
            _isBuilding.value = false
        }
    }

    fun startRemoteApkBuild(isOnline: Boolean) {
        if (!isOnline) {
            _errorText.value = "Remote APK compilation requires an internet connection. Offline, you can export the Android Gradle project ZIP."
            return
        }
        val req = validateRequest().getOrElse {
            _errorText.value = it.localizedMessage
            return
        }
        viewModelScope.launch {
            _isBuilding.value = true
            _errorText.value = null
            _readyApkFile.value = null
            _statusLog.value = "Uploading project archive to configured Gradle build server..."

            val nodes = container.repository.getNodesSnapshot(req.projectId)
            val outcome = container.apkBuildService.triggerRemoteBuild(
                serverUrl = _buildServerUrl.value,
                authToken = _buildServerToken.value.ifBlank { null },
                request = req,
                nodes = nodes
            )
            _statusLog.value = outcome.logOutput
            if (outcome.success && outcome.apkBytes != null) {
                val safeName = req.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val apkFile = container.storage.saveApkFile("${safeName}-v${req.versionName}.apk", outcome.apkBytes)
                _readyApkFile.value = apkFile
                container.repository.insertBuildRecord(
                    BuildRecordEntity(
                        projectId = req.projectId,
                        appName = req.appName,
                        packageId = req.packageId,
                        versionName = req.versionName,
                        versionCode = req.versionCode,
                        status = "SUCCEEDED",
                        outputPath = apkFile.absolutePath,
                        logSummary = outcome.logOutput
                    )
                )
            } else {
                _errorText.value = outcome.errorMessage ?: "APK build failed."
                container.repository.insertBuildRecord(
                    BuildRecordEntity(
                        projectId = req.projectId,
                        appName = req.appName,
                        packageId = req.packageId,
                        versionName = req.versionName,
                        versionCode = req.versionCode,
                        status = "FAILED",
                        logSummary = outcome.logOutput
                    )
                )
            }
            _isBuilding.value = false
        }
    }

    fun installReadyApk() {
        val file = _readyApkFile.value ?: return
        if (!container.apkBuildService.canRequestPackageInstalls()) {
            _errorText.value = "Allow 'Install unknown apps' permission for Nexa Omni Coding Site in Android settings, then tap Install APK again."
            container.apkBuildService.openInstallUnknownAppsSettings()
            return
        }
        container.apkBuildService.launchApkInstaller(file)
            .onFailure { err -> _errorText.value = err.localizedMessage ?: "Unable to start installer." }
    }

    fun saveReadyApkToUri(outputUri: Uri, context: android.content.Context) {
        val file = _readyApkFile.value ?: return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(outputUri)?.use { os ->
                    file.inputStream().use { ins -> ins.copyTo(os) }
                } ?: error("Could not open save location.")
            }.onSuccess {
                _statusLog.value = "Saved genuine APK (${file.length() / 1024} KB) to your selected location."
            }.onFailure { err ->
                _errorText.value = err.localizedMessage ?: "Failed to save APK."
            }
        }
    }
}
