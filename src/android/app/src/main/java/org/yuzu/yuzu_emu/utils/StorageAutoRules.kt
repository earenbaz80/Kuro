// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Storage rules for the automatic search. This object has no Android
 * dependencies so the JVM unit tests can cover it.
 */
object StorageAutoRules {
    const val MAX_SCAN_DEPTH = 12
    const val MAX_ZIP_INSPECTIONS = 200
    const val MAX_ROM_FOLDERS = 50
    const val MIN_UNNAMED_FIRMWARE_ZIP_SIZE = 10L * 1024L * 1024L
    const val MIN_FIRMWARE_NCA_COUNT = 20
    const val MAX_CANDIDATES = 20
    const val MAX_COVERED_ROM_DEPTH = 5
    private const val PROGRESS_FOLDER_INTERVAL = 10
    private const val PROGRESS_TIME_INTERVAL_MS = 250L
    private const val CANCEL_FILE_INTERVAL = 32
    private val VERSION_REGEX = Regex("""(?<!\d)(?<!\d\.)(\d+\.\d+(?:\.\d+){0,2})(?!\d|\.\d)""")

    data class ScanResult(
        val roots: List<File> = emptyList(),
        val keysCandidates: List<File> = emptyList(),
        val firmwareCandidates: List<File> = emptyList(),
        val romFolders: List<File> = emptyList()
    )

    data class RememberedLocations(
        val keys: List<String> = emptyList(),
        val firmware: List<String> = emptyList(),
        val romFolders: List<String> = emptyList()
    )

    fun isKeysFileName(name: String): Boolean = name.equals("prod.keys", ignoreCase = true)

    fun extensionOf(name: String): String =
        name.lowercase(Locale.ROOT).substringAfterLast('.', "")

    fun folderHasGameFile(directory: File, extensions: Set<String>): Boolean {
        val children = runCatching { directory.listFiles() }.getOrNull() ?: return false
        return children.any { child -> child.isFile && extensionOf(child.name) in extensions }
    }

    fun sortKeysCandidates(candidates: List<File>): List<File> = candidates.sortedWith(
        compareByDescending<File> { it.lastModified() }
            .thenBy { it.absolutePath.count { c -> c == File.separatorChar } }
            .thenBy { it.absolutePath }
    ).take(MAX_CANDIDATES)

    fun findFirmwareZips(zipCandidates: List<File>): List<File> {
        val orderedZips = zipCandidates.sortedWith(
            compareByDescending<File> { it.name.contains("firmware", ignoreCase = true) }
                .thenByDescending { it.lastModified() }
                .thenBy { it.absolutePath }
        )

        val matches = mutableListOf<File>()
        var inspected = 0
        for (zip in orderedZips) {
            val namedFirmware = zip.name.contains("firmware", ignoreCase = true)
            if (!namedFirmware && zip.length() < MIN_UNNAMED_FIRMWARE_ZIP_SIZE) {
                continue
            }
            if (inspected >= MAX_ZIP_INSPECTIONS || matches.size >= MAX_CANDIDATES) {
                break
            }
            inspected++
            if (looksLikeFirmwareZip(zip, namedFirmware)) {
                matches.add(zip)
            }
        }
        return matches
    }

    fun looksLikeFirmwareZip(zip: File, namedFirmware: Boolean): Boolean {
        return runCatching {
            ZipFile(zip).use { archive ->
                var ncaCount = 0
                var hasRegisteredPath = false
                val entries = archive.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) {
                        continue
                    }
                    val entryName = entry.name
                    if (entryName.endsWith(".nca", ignoreCase = true)) {
                        ncaCount++
                    }
                    if (entryName.contains("Contents/registered", ignoreCase = true)) {
                        hasRegisteredPath = true
                    }
                    if (hasRegisteredPath || ncaCount >= MIN_FIRMWARE_NCA_COUNT) {
                        return@use true
                    }
                }
                hasRegisteredPath || (namedFirmware && ncaCount > 0)
            }
        }.getOrDefault(false)
    }

    fun selectRomFolders(directories: List<File>): List<File> {
        val directoriesByDepth = directories.sortedWith(
            compareBy<File> { it.absolutePath.length }.thenBy { it.absolutePath }
        )
        val selected = mutableListOf<File>()

        for (directory in directoriesByDepth) {
            if (selected.size >= MAX_ROM_FOLDERS) {
                break
            }
            if (selected.none { parent -> isCoveredByParent(directory, parent) }) {
                selected.add(directory)
            }
        }

        return selected
    }

    fun isCoveredByParent(
        folder: File,
        parent: File,
        maxDepth: Int = MAX_COVERED_ROM_DEPTH
    ): Boolean {
        val parentPath = parent.absolutePath.trimEnd('/') + File.separator
        if (!folder.absolutePath.startsWith(parentPath)) {
            return false
        }
        val relativePath = folder.absolutePath.removePrefix(parentPath)
        if (relativePath.isEmpty()) {
            return true
        }
        val depth = relativePath.trimEnd(File.separatorChar).count { it == File.separatorChar } + 1
        return depth <= maxDepth
    }

    /**
     * Checks the locations of the last successful search first. Returns a full
     * result only when all three file types are still there.
     */
    fun quickScan(
        remembered: RememberedLocations,
        extensions: Set<String>
    ): ScanResult? {
        val keys = sortKeysCandidates(
            remembered.keys.map { File(it) }
                .filter { it.isFile && isKeysFileName(it.name) }
        )
        val firmware = remembered.firmware.map { File(it) }
            .filter {
                it.isFile && extensionOf(it.name) == "zip" && looksLikeFirmwareZip(it, true)
            }
            .take(MAX_CANDIDATES)
        val roms = remembered.romFolders.map { File(it) }
            .filter { it.isDirectory && folderHasGameFile(it, extensions) }
        if (keys.isEmpty() || firmware.isEmpty() || roms.isEmpty()) {
            return null
        }
        return ScanResult(
            keysCandidates = keys,
            firmwareCandidates = firmware,
            romFolders = roms
        )
    }

    fun scanTree(
        roots: List<File>,
        extensions: Set<String>,
        remembered: RememberedLocations = RememberedLocations(),
        onProgress: (visited: Int, currentPath: String) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): ScanResult? {
        quickScan(remembered, extensions)?.let { quick ->
            return ScanResult(
                roots = roots,
                keysCandidates = quick.keysCandidates,
                firmwareCandidates = quick.firmwareCandidates,
                romFolders = quick.romFolders
            )
        }

        val keysCandidates = mutableListOf<File>()
        val zipCandidates = mutableListOf<File>()
        val gameDirectories = mutableListOf<File>()
        val visited = HashSet<String>()
        val queue = ArrayDeque<Pair<File, Int>>()
        var visitedCount = 0
        var lastProgressAt = 0L

        roots.forEach { queue.addLast(it to 0) }

        while (queue.isNotEmpty()) {
            if (isCancelled()) {
                return null
            }
            val (directory, depth) = queue.removeFirst()
            val canonicalPath = runCatching { directory.canonicalPath }
                .getOrDefault(directory.absolutePath)
            if (!visited.add(canonicalPath)) {
                continue
            }
            visitedCount++
            val now = System.currentTimeMillis()
            if (visitedCount == 1 ||
                visitedCount % PROGRESS_FOLDER_INTERVAL == 0 ||
                now - lastProgressAt >= PROGRESS_TIME_INTERVAL_MS
            ) {
                lastProgressAt = now
                onProgress(visitedCount, directory.absolutePath)
            }

            val children = runCatching { directory.listFiles() }.getOrNull() ?: continue
            var hasGameFile = false
            var childCount = 0

            for (child in children) {
                if (childCount++ % CANCEL_FILE_INTERVAL == 0 && isCancelled()) {
                    return null
                }
                val name = child.name
                if (child.isDirectory) {
                    if (name.startsWith(".")) {
                        continue
                    }
                    if (depth == 0 && name.equals("Android", ignoreCase = true)) {
                        continue
                    }
                    if (name.equals("LOST.DIR", ignoreCase = true) ||
                        name.equals("\$RECYCLE.BIN", ignoreCase = true) ||
                        name.equals("System Volume Information", ignoreCase = true)
                    ) {
                        continue
                    }
                    if (depth < MAX_SCAN_DEPTH) {
                        queue.addLast(child to depth + 1)
                    }
                } else if (child.isFile) {
                    val lowerName = name.lowercase(Locale.ROOT)
                    if (isKeysFileName(name)) {
                        keysCandidates.add(child)
                    } else if (lowerName.endsWith(".zip")) {
                        zipCandidates.add(child)
                    }
                    if (extensionOf(name) in extensions) {
                        hasGameFile = true
                    }
                }
            }

            if (hasGameFile) {
                gameDirectories.add(directory)
            }
        }

        return ScanResult(
            roots = roots,
            keysCandidates = sortKeysCandidates(keysCandidates),
            firmwareCandidates = findFirmwareZips(zipCandidates),
            romFolders = selectRomFolders(gameDirectories)
        )
    }

    /** First version-like number in a text, for example 23.5.0 in "Keys-23.5.0". */
    fun extractVersion(text: String): String? = VERSION_REGEX.find(text)?.groupValues?.get(1)

    fun isVersionOlder(candidate: String, reference: String): Boolean {
        fun parts(value: String): List<Int> =
            value.split('.').mapNotNull { it.toIntOrNull() }
        val left = parts(candidate)
        val right = parts(reference)
        if (left.isEmpty() || right.isEmpty()) {
            return false
        }
        for (index in 0 until maxOf(left.size, right.size)) {
            val a = left.getOrElse(index) { 0 }
            val b = right.getOrElse(index) { 0 }
            if (a != b) {
                return a < b
            }
        }
        return false
    }

    /**
     * Version of prod.keys taken from its parent folder name first and from its
     * own name second, for example 23.5.0 in "Keys-23.5.0/prod.keys". Other
     * numbers in the absolute path are ignored on purpose.
     */
    fun keysVersion(keysFile: File?): String? {
        if (keysFile == null) {
            return null
        }
        return extractVersion(keysFile.parentFile?.name.orEmpty())
            ?: extractVersion(keysFile.name)
    }

    fun firmwareVersion(firmwareFile: File?): String? =
        firmwareFile?.let { extractVersion(it.name) }

    /**
     * Returns (keys version, firmware version) when the keys look older than
     * the firmware. Returns null when either version is unknown or they match.
     */
    fun versionMismatch(
        keysFile: File?,
        firmwareFile: File?
    ): Pair<String, String>? {
        val keys = keysVersion(keysFile) ?: return null
        val firmware = firmwareVersion(firmwareFile) ?: return null
        return if (isVersionOlder(keys, firmware)) keys to firmware else null
    }
}
