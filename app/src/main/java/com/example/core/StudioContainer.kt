package com.example.core

import android.content.Context
import com.example.data.local.DeviceProjectStorage
import com.example.data.local.NexaDatabase
import com.example.data.repository.ProjectRepository
import com.example.services.AiCodeReviewService
import com.example.services.ApkBuildService
import com.example.services.CodeExecutionService
import com.example.services.GitHubService

class StudioContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: NexaDatabase = NexaDatabase.getInstance(appContext)
    val storage: DeviceProjectStorage = DeviceProjectStorage(appContext)
    val repository: ProjectRepository = ProjectRepository(database.nexaDao(), storage)
    val settingsStore: SettingsStore = SettingsStore(appContext)
    val credentialStore: SecureCredentialStore = SecureCredentialStore(appContext)
    val networkMonitor: NetworkMonitor = NetworkMonitor(appContext)
    val aiReviewService: AiCodeReviewService = AiCodeReviewService()
    val executionService: CodeExecutionService = CodeExecutionService()
    val gitHubService: GitHubService = GitHubService()
    val apkBuildService: ApkBuildService = ApkBuildService(appContext)
}
