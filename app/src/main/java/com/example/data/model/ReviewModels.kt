package com.example.data.model

enum class IssueSeverity(val label: String) {
    ERROR("Error"),
    WARNING("Warning"),
    INFO("Info")
}

data class DiagnosticIssue(
    val line: Int,
    val severity: IssueSeverity,
    val title: String,
    val explanation: String,
    val suggestion: String
)

data class ExecutionResult(
    val success: Boolean,
    val runtimeName: String,
    val stdout: String,
    val stderr: String,
    val exitCode: Int?,
    val durationMs: Long,
    val errorMessage: String? = null
)

data class ConsoleEntry(
    val id: Long,
    val level: String, // "LOG", "WARN", "ERROR", "INFO"
    val message: String,
    val source: String = "",
    val lineNumber: Int = 0
)

data class StorageStats(
    val totalProjectsBytes: Long = 0L,
    val projectCount: Int = 0,
    val fileCount: Int = 0,
    val availableDeviceBytes: Long = 0L,
    val totalDeviceBytes: Long = 0L
)

data class GitHubUser(
    val login: String,
    val name: String,
    val avatarUrl: String,
    val publicRepos: Int,
    val htmlUrl: String
)

data class GitHubRepo(
    val id: Long,
    val name: String,
    val fullName: String,
    val ownerLogin: String,
    val description: String,
    val defaultBranch: String,
    val isPrivate: Boolean,
    val stargazersCount: Int,
    val htmlUrl: String,
    val language: String,
    val updatedAt: String
)

enum class AndroidAppPermission(val manifestName: String, val label: String, val description: String) {
    INTERNET("android.permission.INTERNET", "Internet Access", "Allow web content to load remote APIs and assets."),
    CAMERA("android.permission.CAMERA", "Camera", "Allow web apps using getUserMedia to access camera."),
    RECORD_AUDIO("android.permission.RECORD_AUDIO", "Microphone", "Allow audio recording inside WebView."),
    ACCESS_FINE_LOCATION("android.permission.ACCESS_FINE_LOCATION", "Location", "Allow geolocation API access."),
    VIBRATE("android.permission.VIBRATE", "Vibration", "Allow haptic feedback via Vibration API.")
}

data class ApkBuildRequest(
    val projectId: String,
    val appName: String,
    val packageId: String,
    val versionName: String,
    val versionCode: Int,
    val iconUri: String?,
    val permissions: Set<AndroidAppPermission>
)
