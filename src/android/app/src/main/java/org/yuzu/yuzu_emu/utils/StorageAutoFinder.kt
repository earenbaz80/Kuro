// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.model.DirectoryType
import org.yuzu.yuzu_emu.model.Game
import org.yuzu.yuzu_emu.model.GameDir

/**
 * Finds prod.keys, a firmware ZIP and ROM folders on all shared storage volumes
 * (internal storage and removable SD cards) without asking the user to navigate
 * to a specific folder.
 */
object StorageAutoFinder {
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val PREFS_NAME = "kuro_auto_search"
    private const val PREF_KEYS = "remembered_keys"
    private const val PREF_FIRMWARE = "remembered_firmware"
    private const val PREF_ROM_FOLDERS = "remembered_rom_folders"

    fun hasAllFilesAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isScopedStorageBlocking(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false
        }
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.Q) {
            return false
        }
        return !Environment.isExternalStorageLegacy()
    }

    fun canScanRawStorage(context: Context): Boolean {
        if (!hasAllFilesAccess(context) || isScopedStorageBlocking(context)) {
            return false
        }
        val roots = storageRoots(context)
        if (roots.isEmpty()) {
            return false
        }
        return roots.any { root ->
            runCatching { root.listFiles() }.getOrNull() != null
        }
    }

    fun allFilesPermissionIntent(context: Context): Intent {
        val appIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            appIntent.resolveActivity(context.packageManager) != null
        ) {
            return appIntent
        }
        return Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    }

    fun storageRoots(context: Context): List<File> {
        val paths = linkedSetOf<String>()

        runCatching { Environment.getExternalStorageDirectory()?.absolutePath }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { paths.add(it) }

        runCatching {
            context.getExternalFilesDirs(null).filterNotNull().forEach { dir ->
                val path = dir.absolutePath
                val androidMarker = path.indexOf("/Android/")
                if (androidMarker > 0) {
                    paths.add(path.substring(0, androidMarker))
                }
            }
        }

        return paths
            .map { it.trimEnd('/') }
            .distinct()
            .map { File(it) }
            .filter { it.exists() && it.isDirectory && it.canRead() }
            .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
    }

    /**
     * Scans shared storage for keys, firmware and ROM folders.
     *
     * [onProgress] receives the number of folders checked and the current path.
     * [isCancelled] is checked before each folder; when it returns true, [scan]
     * returns null. It returns an empty result when raw storage cannot be read.
     */
    fun scan(
        context: Context,
        onProgress: (visited: Int, currentPath: String) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): StorageAutoRules.ScanResult? {
        if (!canScanRawStorage(context)) {
            Log.info("[StorageAutoFinder] Raw storage scan is not available")
            return StorageAutoRules.ScanResult()
        }
        val roots = storageRoots(context)
        val remembered = loadRemembered(context)
        val result = StorageAutoRules.scanTree(
            roots = roots,
            extensions = Game.extensions,
            remembered = remembered,
            onProgress = onProgress,
            isCancelled = isCancelled
        )
        if (result == null) {
            Log.info("[StorageAutoFinder] Scan cancelled")
            return null
        }

        Log.info(
            "[StorageAutoFinder] roots=${roots.map { it.absolutePath }} " +
                "keys=${result.keysCandidates.map { it.absolutePath }} " +
                "firmware=${result.firmwareCandidates.map { it.absolutePath }} " +
                "romDirs=${result.romFolders.map { it.absolutePath }}"
        )
        return result
    }

    fun loadRemembered(context: Context): StorageAutoRules.RememberedLocations {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return StorageAutoRules.RememberedLocations(
            keys = prefs.getStringSet(PREF_KEYS, emptySet()).orEmpty().toList(),
            firmware = prefs.getStringSet(PREF_FIRMWARE, emptySet()).orEmpty().toList(),
            romFolders = prefs.getStringSet(PREF_ROM_FOLDERS, emptySet()).orEmpty().toList()
        )
    }

    fun rememberKeys(context: Context, file: File?) {
        rememberPath(context, PREF_KEYS, file)
    }

    fun rememberFirmware(context: Context, file: File?) {
        rememberPath(context, PREF_FIRMWARE, file)
    }

    fun rememberRomFolders(context: Context, folders: List<File>) {
        if (folders.isEmpty()) {
            return
        }
        val paths = folders.map { it.absolutePath }.toSet()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(PREF_ROM_FOLDERS, paths)
            .apply()
    }

    fun rememberedKeysFile(context: Context): File? =
        loadRemembered(context).keys.map { File(it) }.firstOrNull { it.isFile }

    fun rememberedFirmwareFile(context: Context): File? =
        loadRemembered(context).firmware.map { File(it) }.firstOrNull { it.isFile }

    fun versionMismatch(
        keysFile: File?,
        firmwareFile: File?
    ): Pair<String, String>? = StorageAutoRules.versionMismatch(keysFile, firmwareFile)

    private fun rememberPath(context: Context, key: String, file: File?) {
        if (file == null || !file.isFile) {
            return
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(key, setOf(file.absolutePath))
            .apply()
    }

    fun installKeys(keysFile: File?): Boolean {
        if (keysFile == null) {
            return false
        }
        val resultCode = runCatching {
            NativeLibrary.installKeys(Uri.fromFile(keysFile).toString(), "keys")
        }.getOrDefault(-1)
        if (resultCode == 0) {
            runCatching { NativeLibrary.reloadKeys() }
            Log.info("[StorageAutoFinder] Installed keys from ${keysFile.absolutePath}")
            return true
        }
        Log.error(
            "[StorageAutoFinder] Could not install keys from " +
                "${keysFile.absolutePath} (code $resultCode)"
        )
        return false
    }

    fun addRomFolders(scanResult: StorageAutoRules.ScanResult): Int {
        return addRomFolders(scanResult.roots, scanResult.romFolders)
    }

    fun candidateLabel(file: File): String {
        val date = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(file.lastModified()))
        val size = if (file.length() >= 1024L * 1024L) {
            String.format(
                java.util.Locale.US,
                "%.1f MB",
                file.length() / (1024.0 * 1024.0)
            )
        } else {
            "${file.length()} B"
        }
        return "${file.name}\n${file.parent} · $size · $date"
    }

    private fun addRomFolders(roots: List<File>, folders: List<File>): Int {
        if (roots.isEmpty() || folders.isEmpty()) {
            return 0
        }

        val existingDirs = NativeConfig.getGameDirs().toList()
        val existingUris = existingDirs.map { it.uriString }.toMutableSet()
        var added = 0

        folders.forEach { folder ->
            if (!folder.exists() || !folder.isDirectory || !folder.canRead()) {
                return@forEach
            }
            val folderPath = folder.absolutePath
            if (existingUris.contains(folderPath) ||
                isCoveredByExistingFolder(folder, roots, existingDirs)
            ) {
                return@forEach
            }
            NativeConfig.addGameDir(GameDir(folderPath, deepScan = true))
            existingUris.add(folderPath)
            added++
            Log.info("[StorageAutoFinder] Added ROM folder: $folderPath")
        }

        if (added > 0) {
            NativeConfig.saveGlobalConfig()
        }
        return added
    }

    private fun isCoveredByExistingFolder(
        folder: File,
        roots: List<File>,
        existingDirs: List<GameDir>
    ): Boolean {
        val folderPath = folder.absolutePath.trimEnd('/')
        return existingDirs.any { gameDir ->
            if (gameDir.type != DirectoryType.GAME) {
                return@any false
            }
            val existingFolder = if (gameDir.uriString.startsWith("content://")) {
                fileForTreeUri(gameDir.uriString, roots)
            } else {
                File(gameDir.uriString)
            } ?: return@any false
            val existingPath = existingFolder.absolutePath.trimEnd('/')
            if (folderPath == existingPath) {
                return@any true
            }
            if (!folderPath.startsWith(existingPath + File.separator)) {
                return@any false
            }
            val relativePath = folderPath.removePrefix(existingPath + File.separator)
            val depth = relativePath.trimEnd(File.separatorChar).count { it == File.separatorChar } + 1
            val scanDepth = if (gameDir.deepScan) 5 else 1
            depth <= scanDepth
        }
    }

    private fun fileForTreeUri(uriString: String, roots: List<File>): File? {
        val treeUri = Uri.parse(uriString)
        if (treeUri.scheme != "content" ||
            treeUri.authority != EXTERNAL_STORAGE_AUTHORITY ||
            !DocumentsContract.isTreeUri(treeUri)
        ) {
            return null
        }
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return null
        val volumeId = documentId.substringBefore(':')
        val relativePath = documentId.substringAfter(':', "").trim('/')

        val root = if (volumeId == "primary") {
            val primaryPath = runCatching {
                Environment.getExternalStorageDirectory()?.absolutePath?.trimEnd('/')
            }.getOrNull()
            roots.firstOrNull { it.absolutePath.trimEnd('/') == primaryPath }
                ?: roots.firstOrNull()
        } else {
            roots.firstOrNull { it.name == volumeId }
        } ?: return null

        return if (relativePath.isEmpty()) {
            root
        } else {
            File(root, relativePath)
        }
    }
}
