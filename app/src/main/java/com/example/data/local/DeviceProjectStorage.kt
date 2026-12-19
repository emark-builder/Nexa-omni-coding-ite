package com.example.data.local

import android.content.Context
import android.net.Uri
import android.os.StatFs
import com.example.data.model.ProjectNodeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Mirrors all project files and folder hierarchies inside app-private device storage
 * (filesDir/nexa_projects/<projectId>/) so files are genuinely saved on disk offline
 * with zero broad storage permissions, and provides safe ZIP import/export via SAF.
 */
class DeviceProjectStorage(private val context: Context) {

    val projectsRoot: File
        get() = File(context.applicationContext.filesDir, "nexa_projects").apply { mkdirs() }

    val exportsDir: File
        get() = File(context.applicationContext.filesDir, "nexa_exports").apply { mkdirs() }

    val apksDir: File
        get() = File(context.applicationContext.filesDir, "nexa_apks").apply { mkdirs() }

    fun projectDir(projectId: String): File =
        File(projectsRoot, sanitizeSegment(projectId)).apply { mkdirs() }

    fun sanitizeRelativePath(raw: String): String {
        val normalized = raw
            .replace('\\', '/')
            .trim()
            .trimStart('/')
            .split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString("/")
        return normalized
    }

    private fun sanitizeSegment(segment: String): String =
        segment.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    suspend fun writeNode(projectId: String, relativePath: String, isDirectory: Boolean, content: String) =
        withContext(Dispatchers.IO) {
            val clean = sanitizeRelativePath(relativePath)
            if (clean.isBlank()) return@withContext
            val root = projectDir(projectId)
            val target = File(root, clean)
            if (!target.canonicalPath.startsWith(root.canonicalPath)) return@withContext

            if (isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                target.writeText(content, Charsets.UTF_8)
            }
        }

    suspend fun deletePath(projectId: String, relativePath: String) =
        withContext(Dispatchers.IO) {
            val clean = sanitizeRelativePath(relativePath)
            if (clean.isBlank()) return@withContext
            val root = projectDir(projectId)
            val target = File(root, clean)
            if (!target.canonicalPath.startsWith(root.canonicalPath)) return@withContext
            target.deleteRecursively()
        }

    suspend fun deleteProjectDir(projectId: String) =
        withContext(Dispatchers.IO) {
            projectDir(projectId).deleteRecursively()
        }

    suspend fun clearAllProjects() =
        withContext(Dispatchers.IO) {
            projectsRoot.deleteRecursively()
            projectsRoot.mkdirs()
        }

    suspend fun computeDirectoryBytes(dir: File): Long = withContext(Dispatchers.IO) {
        if (!dir.exists()) return@withContext 0L
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun getAvailableDeviceBytes(): Pair<Long, Long> = withContext(Dispatchers.IO) {
        runCatching {
            val stat = StatFs(context.applicationContext.filesDir.absolutePath)
            stat.availableBytes to stat.totalBytes
        }.getOrDefault(0L to 0L)
    }

    suspend fun exportProjectToZipUri(
        nodes: List<ProjectNodeEntity>,
        outputUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            var count = 0
            resolver.openOutputStream(outputUri)?.use { os ->
                ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                    nodes.forEach { node ->
                        val clean = sanitizeRelativePath(node.relativePath)
                        if (clean.isBlank()) return@forEach
                        if (node.isDirectory) {
                            zos.putNextEntry(ZipEntry("$clean/"))
                            zos.closeEntry()
                        } else {
                            zos.putNextEntry(ZipEntry(clean))
                            zos.write(node.content.toByteArray(Charsets.UTF_8))
                            zos.closeEntry()
                            count++
                        }
                    }
                }
            } ?: error("Unable to open output location for writing.")
            count
        }
    }

    suspend fun exportSingleFileToUri(content: String, outputUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.applicationContext.contentResolver.openOutputStream(outputUri)?.use { os ->
                    os.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file.")
                Unit
            }
        }

    data class ImportedZipEntry(
        val relativePath: String,
        val isDirectory: Boolean,
        val content: String
    )

    suspend fun readZipFromUri(
        inputUri: Uri,
        maxTotalBytes: Long = 20L * 1024L * 1024L,
        maxEntries: Int = 500
    ): Result<List<ImportedZipEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = mutableListOf<ImportedZipEntry>()
            var totalBytes = 0L
            context.applicationContext.contentResolver.openInputStream(inputUri)?.use { ins ->
                ZipInputStream(BufferedInputStream(ins)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entries.size >= maxEntries) {
                            error("ZIP archive exceeds maximum limit of $maxEntries entries.")
                        }
                        val rawName = entry.name
                        // Zip-slip protection
                        if (rawName.contains("..")) {
                            zis.closeEntry()
                            entry = zis.nextEntry
                            continue
                        }
                        val clean = sanitizeRelativePath(rawName)
                        if (clean.isBlank() || clean.startsWith("__MACOSX/")) {
                            zis.closeEntry()
                            entry = zis.nextEntry
                            continue
                        }
                        if (entry.isDirectory) {
                            entries.add(ImportedZipEntry(clean, true, ""))
                        } else {
                            val bytes = zis.readBytes()
                            totalBytes += bytes.size
                            if (totalBytes > maxTotalBytes) {
                                error("ZIP archive exceeds 20 MB import safety limit.")
                            }
                            val text = if (isLikelyBinary(clean, bytes)) {
                                // Skip unsupported binary blobs cleanly or note empty
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            } else {
                                String(bytes, Charsets.UTF_8)
                            }
                            entries.add(ImportedZipEntry(clean, false, text))
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("Unable to open selected ZIP archive.")
            entries
        }
    }

    private fun isLikelyBinary(path: String, bytes: ByteArray): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        val binaryExts = setOf("png", "jpg", "jpeg", "webp", "gif", "ico", "pdf", "zip", "jar", "apk", "so", "dex", "class", "ttf", "woff", "woff2", "mp3", "mp4")
        if (ext in binaryExts) return true
        val sample = bytes.take(512)
        return sample.any { it == 0.toByte() }
    }

    suspend fun saveApkFile(fileName: String, bytes: ByteArray): File = withContext(Dispatchers.IO) {
        val target = File(apksDir, sanitizeSegment(fileName))
        FileOutputStream(target).use { it.write(bytes) }
        target
    }
}
