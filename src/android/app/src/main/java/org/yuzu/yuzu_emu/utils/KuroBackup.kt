// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** The chosen file is not a valid Kuro backup. */
class BackupFormatException(message: String) : IOException(message)

/** The user cancelled the backup or the restore. */
class BackupCancelledException : IOException("Backup cancelled")

/**
 * Single-file backup of Kuro save data and settings.
 *
 * Archive layout:
 *  - `backup.json`: manifest with the format version and counts.
 *  - `saves/...`: contents of `<saveDir>/user/save` (all game saves).
 *  - `config/config.ini`: global settings, when present.
 *  - `config/custom/<name>.ini`: per-game settings.
 *
 * Games, firmware (`nand/system`), keys, profiles, caches and logs are not included.
 */
object KuroBackup {
    const val FORMAT_VERSION = 1
    const val MANIFEST_NAME = "backup.json"
    private const val SAVES_PREFIX = "saves/"
    private const val SAVE_SUBDIR = "user/save"
    private const val CONFIG_GLOBAL_NAME = "config/config.ini"
    private const val CONFIG_CUSTOM_PREFIX = "config/custom/"
    private const val STAGING_DIR = "kuro_backup_staging"
    private const val ROLLBACK_DIR = "kuro_backup_rollback"
    private const val MAX_ENTRIES = 100_000
    private const val MAX_TOTAL_BYTES = 8L * 1024L * 1024L * 1024L
    private const val MAX_MANIFEST_BYTES = 1024L * 1024L
    private const val BUFFER_SIZE = 64 * 1024
    private const val PROGRESS_STEP = 256L * 1024L

    /** Directories the backup reads from and writes to. */
    data class Locations(
        val userDirectory: File,
        val saveDirectory: File
    ) {
        /** Save data lives under `<saveDir>/user/save`; `nand/system` is firmware and stays out. */
        val savesDirectory: File get() = File(saveDirectory, SAVE_SUBDIR)
        val configDirectory: File get() = File(userDirectory, "config")
        val globalConfigFile: File get() = File(configDirectory, "config.ini")
        val customConfigDirectory: File get() = File(configDirectory, "custom")
    }

    /** Contents of `backup.json`. */
    data class Manifest(
        val format: Int = FORMAT_VERSION,
        val appVersion: String = "",
        val createdAt: String = "",
        val hasSaves: Boolean = false,
        val saveFiles: Int = 0,
        val saveBytes: Long = 0L,
        val hasGlobalConfig: Boolean = false,
        val customConfigCount: Int = 0
    ) {
        fun toJson(): String = JSONObject()
            .put("format", format)
            .put("app", "Kuro")
            .put("appVersion", appVersion)
            .put("createdAt", createdAt)
            .put("hasSaves", hasSaves)
            .put("saveFiles", saveFiles)
            .put("saveBytes", saveBytes)
            .put("hasGlobalConfig", hasGlobalConfig)
            .put("customConfigCount", customConfigCount)
            .toString(2)
    }

    /** What a restore wrote back. */
    data class RestoreSummary(
        val manifest: Manifest,
        val restoredSaveFiles: Int,
        val restoredSaveBytes: Long,
        val restoredCustomConfigs: Int,
        val restoredGlobalConfig: Boolean
    )

    private data class Snapshot(
        val hadSaves: Boolean,
        val hadGlobalConfig: Boolean,
        val hadCustomDirectory: Boolean
    )

    /** Returns null when the JSON is not a manifest of a supported Kuro backup. */
    fun parseManifest(text: String): Manifest? = try {
        val obj = JSONObject(text)
        if (obj.optInt("format", -1) != FORMAT_VERSION) {
            null
        } else {
            Manifest(
                format = FORMAT_VERSION,
                appVersion = obj.optString("appVersion"),
                createdAt = obj.optString("createdAt"),
                hasSaves = obj.optBoolean("hasSaves", false),
                saveFiles = obj.optInt("saveFiles", 0).coerceAtLeast(0),
                saveBytes = obj.optLong("saveBytes", 0L).coerceAtLeast(0L),
                hasGlobalConfig = obj.optBoolean("hasGlobalConfig", false),
                customConfigCount = obj.optInt("customConfigCount", 0).coerceAtLeast(0)
            )
        }
    } catch (_: Exception) {
        null
    }

    /** Rejects absolute paths, backslashes, drive letters and `..` segments (zip-slip). */
    fun isSafeEntryName(name: String): Boolean {
        val trimmed = name.trimEnd('/')
        if (trimmed.isEmpty() || trimmed.length > 4096) return false
        if (trimmed.startsWith("/") || trimmed.contains('\\') || trimmed.contains(':')) return false
        if (trimmed.any { it.code < 0x20 }) return false
        return trimmed.split('/').none { part -> part.isEmpty() || part == "." || part == ".." }
    }

    /** Maps a zip entry name to a file inside [baseDir], or null when it would escape it. */
    fun resolveEntry(baseDir: File, entryName: String): File? {
        if (!isSafeEntryName(entryName)) return null
        return runCatching {
            val base = baseDir.canonicalFile
            val target = File(base, entryName.trimEnd('/')).canonicalFile
            if (target.path.startsWith(base.path + File.separator)) target else null
        }.getOrNull()
    }

    /**
     * Writes a backup zip to [output] (the stream is closed) and returns its manifest.
     *
     * @param progress called with bytes processed and total bytes.
     * @param isCancelled checked between chunks; throws [BackupCancelledException] when true.
     */
    fun createBackup(
        locations: Locations,
        output: OutputStream,
        appVersion: String = "",
        createdAt: String = "",
        progress: (doneBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): Manifest {
        val savesRoot = locations.savesDirectory
        val saveFiles = if (savesRoot.isDirectory) {
            savesRoot.walkTopDown()
                .filter { it.isFile }
                .sortedBy { it.path }
                .toList()
        } else {
            emptyList()
        }
        val hasSaves = savesRoot.isDirectory
        val globalConfig = locations.globalConfigFile.takeIf { it.isFile }
        val customRoot = locations.customConfigDirectory
        val customFiles = if (customRoot.isDirectory) {
            customRoot.walkTopDown()
                .filter { it.isFile && it.extension.equals("ini", ignoreCase = true) }
                .sortedBy { it.path }
                .toList()
        } else {
            emptyList()
        }
        val saveBytes = saveFiles.sumOf { it.length() }
        val totalBytes = saveBytes +
            (globalConfig?.length() ?: 0L) +
            customFiles.sumOf { it.length() }
        val manifest = Manifest(
            format = FORMAT_VERSION,
            appVersion = appVersion,
            createdAt = createdAt,
            hasSaves = hasSaves,
            saveFiles = saveFiles.size,
            saveBytes = saveBytes,
            hasGlobalConfig = globalConfig != null,
            customConfigCount = customFiles.size
        )

        ZipOutputStream(BufferedOutputStream(output, BUFFER_SIZE)).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST_NAME))
            zip.write(manifest.toJson().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            var done = 0L
            progress(0L, totalBytes)
            for (file in saveFiles) {
                if (isCancelled()) throw BackupCancelledException()
                val relative = file.relativeTo(savesRoot).path.replace('\\', '/')
                done = copyIntoZip(
                    zip, SAVES_PREFIX + relative, file, done, totalBytes, progress, isCancelled
                )
            }
            if (globalConfig != null) {
                if (isCancelled()) throw BackupCancelledException()
                done = copyIntoZip(
                    zip, CONFIG_GLOBAL_NAME, globalConfig, done, totalBytes, progress, isCancelled
                )
            }
            for (file in customFiles) {
                if (isCancelled()) throw BackupCancelledException()
                val relative = file.relativeTo(customRoot).path.replace('\\', '/')
                done = copyIntoZip(
                    zip, CONFIG_CUSTOM_PREFIX + relative, file, done, totalBytes, progress,
                    isCancelled
                )
            }
            zip.finish()
        }
        return manifest
    }

    /**
     * Restores a backup zip read from [archive].
     *
     * The archive is extracted and validated in [workDirectory] before any real data is touched.
     * Current save data and settings are snapshotted there too, so a failure while applying
     * restores them. When the backup has no save data (`hasSaves` false), current saves are kept.
     */
    fun restoreBackup(
        locations: Locations,
        archive: InputStream,
        workDirectory: File,
        progress: (doneBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): RestoreSummary {
        val staging = File(workDirectory, STAGING_DIR)
        val rollback = File(workDirectory, ROLLBACK_DIR)
        staging.deleteRecursively()
        rollback.deleteRecursively()
        if (!staging.mkdirs()) {
            throw IOException("Could not create the backup work directory")
        }
        try {
            val dataFiles = extractArchive(archive, staging, progress, isCancelled)
            val manifestFile = File(staging, MANIFEST_NAME)
            if (!manifestFile.isFile) {
                throw BackupFormatException("Missing backup manifest")
            }
            val manifest = parseManifest(manifestFile.readText(Charsets.UTF_8))
                ?: throw BackupFormatException("Unsupported backup manifest")
            if (dataFiles == 0) {
                throw BackupFormatException("The backup contains no save data or settings")
            }
            if (isCancelled()) throw BackupCancelledException()

            val snapshot = snapshotCurrent(locations, rollback)
            try {
                applyStaging(locations, staging, manifest)
            } catch (e: Exception) {
                runCatching { restoreSnapshot(locations, rollback, snapshot) }
                    .onFailure { e.addSuppressed(it) }
                throw IOException(e.message ?: "Could not restore the backup", e)
            }

            val stagedSaves = File(staging, "saves")
            val stagedCustom = File(staging, "config/custom")
            return RestoreSummary(
                manifest = manifest,
                restoredSaveFiles = if (manifest.hasSaves) countFiles(stagedSaves) else 0,
                restoredSaveBytes = if (manifest.hasSaves) totalSize(stagedSaves) else 0L,
                restoredCustomConfigs = countFiles(stagedCustom),
                restoredGlobalConfig = File(staging, CONFIG_GLOBAL_NAME).isFile
            )
        } finally {
            staging.deleteRecursively()
            rollback.deleteRecursively()
        }
    }

    private fun isAllowedEntry(name: String): Boolean =
        name == MANIFEST_NAME ||
            (name.startsWith(SAVES_PREFIX) && name.length > SAVES_PREFIX.length) ||
            name == CONFIG_GLOBAL_NAME ||
            (name.startsWith(CONFIG_CUSTOM_PREFIX) &&
                name.length > CONFIG_CUSTOM_PREFIX.length &&
                name.endsWith(".ini", ignoreCase = true))

    private fun extractArchive(
        archive: InputStream,
        staging: File,
        progress: (doneBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean
    ): Int {
        var entries = 0
        var allowedFiles = 0
        var totalWritten = 0L
        var sinceReport = 0L
        ZipInputStream(BufferedInputStream(archive, BUFFER_SIZE)).use { zip ->
            while (true) {
                if (isCancelled()) throw BackupCancelledException()
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > MAX_ENTRIES) throw BackupFormatException("Too many entries")
                val name = entry.name
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                if (!isSafeEntryName(name)) {
                    throw BackupFormatException("Unsafe entry: $name")
                }
                if (!isAllowedEntry(name)) {
                    zip.closeEntry()
                    continue
                }
                val target = resolveEntry(staging, name)
                    ?: throw BackupFormatException("Unsafe entry: $name")
                val parent = target.parentFile
                if (parent != null && !parent.isDirectory && !parent.mkdirs()) {
                    throw IOException("Could not create directory ${parent.path}")
                }
                val entryLimit = if (name == MANIFEST_NAME) MAX_MANIFEST_BYTES else MAX_TOTAL_BYTES
                var entryBytes = 0L
                target.outputStream().buffered(BUFFER_SIZE).use { out ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        if (isCancelled()) throw BackupCancelledException()
                        val read = zip.read(buffer)
                        if (read < 0) break
                        entryBytes += read
                        totalWritten += read
                        if (entryBytes > entryLimit || totalWritten > MAX_TOTAL_BYTES) {
                            throw BackupFormatException("The backup is too large")
                        }
                        out.write(buffer, 0, read)
                        sinceReport += read
                        if (sinceReport >= PROGRESS_STEP) {
                            sinceReport = 0L
                            progress(totalWritten, -1L)
                        }
                    }
                }
                zip.closeEntry()
                progress(totalWritten, -1L)
                if (name != MANIFEST_NAME) allowedFiles++
            }
        }
        return allowedFiles
    }

    private fun copyIntoZip(
        zip: ZipOutputStream,
        entryName: String,
        file: File,
        doneIn: Long,
        total: Long,
        progress: (doneBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean
    ): Long {
        var done = doneIn
        var sinceReport = 0L
        zip.putNextEntry(ZipEntry(entryName))
        file.inputStream().buffered(BUFFER_SIZE).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                if (isCancelled()) throw BackupCancelledException()
                val read = input.read(buffer)
                if (read < 0) break
                zip.write(buffer, 0, read)
                done += read
                sinceReport += read
                if (sinceReport >= PROGRESS_STEP) {
                    sinceReport = 0L
                    progress(done, total)
                }
            }
        }
        zip.closeEntry()
        progress(done, total)
        return done
    }

    private fun snapshotCurrent(locations: Locations, rollback: File): Snapshot {
        if (!rollback.mkdirs()) throw IOException("Could not create the rollback directory")
        val hadSaves = locations.savesDirectory.exists()
        if (hadSaves) {
            copyDirectory(locations.savesDirectory, File(rollback, "saves"))
        }
        val hadGlobal = locations.globalConfigFile.isFile
        if (hadGlobal) {
            val dest = File(rollback, CONFIG_GLOBAL_NAME)
            dest.parentFile?.mkdirs()
            locations.globalConfigFile.copyTo(dest, overwrite = true)
        }
        val hadCustom = locations.customConfigDirectory.isDirectory
        if (hadCustom) {
            copyDirectory(locations.customConfigDirectory, File(rollback, "config/custom"))
        }
        return Snapshot(hadSaves, hadGlobal, hadCustom)
    }

    private fun applyStaging(locations: Locations, staging: File, manifest: Manifest) {
        if (manifest.hasSaves) {
            replaceDirectory(locations.savesDirectory, File(staging, "saves"))
        }
        val stagedGlobal = File(staging, CONFIG_GLOBAL_NAME)
        if (stagedGlobal.isFile) {
            locations.configDirectory.mkdirs()
            stagedGlobal.copyTo(locations.globalConfigFile, overwrite = true)
        }
        val stagedCustom = File(staging, "config/custom")
        locations.customConfigDirectory.deleteRecursively()
        if (stagedCustom.isDirectory) {
            copyDirectory(stagedCustom, locations.customConfigDirectory)
        } else {
            locations.customConfigDirectory.mkdirs()
        }
    }

    private fun restoreSnapshot(locations: Locations, rollback: File, snapshot: Snapshot) {
        if (snapshot.hadSaves) {
            val saved = File(rollback, "saves")
            if (saved.isDirectory) replaceDirectory(locations.savesDirectory, saved)
        } else {
            locations.savesDirectory.deleteRecursively()
        }
        if (snapshot.hadGlobalConfig) {
            val savedGlobal = File(rollback, CONFIG_GLOBAL_NAME)
            if (savedGlobal.isFile) {
                locations.configDirectory.mkdirs()
                savedGlobal.copyTo(locations.globalConfigFile, overwrite = true)
            }
        } else {
            locations.globalConfigFile.delete()
        }
        if (snapshot.hadCustomDirectory) {
            val savedCustom = File(rollback, "config/custom")
            if (savedCustom.isDirectory) {
                replaceDirectory(locations.customConfigDirectory, savedCustom)
            }
        } else {
            locations.customConfigDirectory.deleteRecursively()
        }
    }

    private fun replaceDirectory(target: File, source: File?) {
        target.deleteRecursively()
        if (source == null || !source.isDirectory) {
            target.mkdirs()
            return
        }
        copyDirectory(source, target)
    }

    private fun copyDirectory(source: File, target: File) {
        target.mkdirs()
        source.listFiles()?.forEach { child ->
            val dest = File(target, child.name)
            if (child.isDirectory) {
                copyDirectory(child, dest)
            } else {
                child.copyTo(dest, overwrite = true)
            }
        }
    }

    private fun countFiles(dir: File): Int =
        if (dir.isDirectory) dir.walkTopDown().count { it.isFile } else 0

    private fun totalSize(dir: File): Long =
        if (dir.isDirectory) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
}
