package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val languagesCsv: String, // Max 3 comma-separated language IDs
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val githubOwner: String? = null,
    val githubRepo: String? = null,
    val githubBranch: String? = null
) {
    val languages: List<ProgrammingLanguage>
        get() = ProgrammingLanguage.decodeList(languagesCsv)

    val supportsWebPreview: Boolean
        get() = languages.any { it.runsInLocalBrowser }
}

@Entity(
    tableName = "project_nodes",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["projectId", "relativePath"], unique = true)
    ]
)
data class ProjectNodeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val relativePath: String, // Forward-slash normalized relative path e.g. "src/index.html"
    val name: String,
    val parentPath: String,   // "" for root, or "src" / "src/assets"
    val isDirectory: Boolean,
    val content: String = "",
    val sizeBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "apk_build_records",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class BuildRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val appName: String,
    val packageId: String,
    val versionName: String,
    val versionCode: Int,
    val status: String, // "EXPORTED_PROJECT", "BUILDING", "SUCCEEDED", "FAILED"
    val outputPath: String? = null,
    val logSummary: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
