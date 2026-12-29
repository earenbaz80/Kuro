// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.homebrew

import android.content.Context
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.Request
import org.json.JSONObject
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.model.GameDir
import org.yuzu.yuzu_emu.utils.GameFolderOperations
import org.yuzu.yuzu_emu.utils.Log
import org.yuzu.yuzu_emu.utils.NativeConfig
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Downloads, extracts and removes homebrew packages from the Homebrew App Store
 * Switch repository. Every package is stored in `<app files>/homebrew/<name>/`
 * and that folder is registered as a game folder, so the NRO appears in the
 * library and can be launched with the normal game launcher.
 */
object HomebrewManager {
    private const val PREFS = "kuro_homebrew"
    private const val KEY_INSTALLED = "installed"
    private const val DIR_NAME = "homebrew"
    private const val MAX_EXTRACT_BYTES = 1500L * 1024L * 1024L
    private const val TAG = "HomebrewManager"

    data class Installed(
        val name: String,
        val title: String,
        val version: String,
        val nroPath: String
    )

    fun installRoot(): File {
        val context = YuzuApplication.appContext
        val base = context.getExternalFilesDir(null)?.canonicalPath ?: context.filesDir.absolutePath
        return File(base, DIR_NAME).apply { mkdirs() }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadInstalled(context: Context): Map<String, Installed> {
        val raw = prefs(context).getString(KEY_INSTALLED, null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            val result = mutableMapOf<String, Installed>()
            json.keys().forEach { name ->
                val obj = json.optJSONObject(name) ?: return@forEach
                result[name] = Installed(
                    name = name,
                    title = obj.optString("title"),
                    version = obj.optString("version"),
                    nroPath = obj.optString("nroPath")
                )
            }
            result
        } catch (e: Exception) {
            Log.warning("[$TAG] Could not read installed packages: ${e.message}")
            emptyMap()
        }
    }

    private fun saveInstalled(context: Context, installed: Map<String, Installed>) {
        val json = JSONObject()
        installed.values.forEach { entry ->
            json.put(
                entry.name,
                JSONObject()
                    .put("title", entry.title)
                    .put("version", entry.version)
                    .put("nroPath", entry.nroPath)
            )
        }
        prefs(context).edit().putString(KEY_INSTALLED, json.toString()).apply()
    }

    /** Adds the homebrew folder as a game folder so the library lists the NROs. */
    fun ensureGameDir() {
        val root = installRoot().absolutePath
        val existing = NativeConfig.getGameDirs()
        if (existing.none { it.uriString == root }) {
            NativeConfig.addGameDir(GameDir(root, deepScan = true))
            NativeConfig.saveGlobalConfig()
            Log.info("[$TAG] Added game folder $root")
        }
        GameFolderOperations.markGameFoldersChanged()
    }

    @Throws(IOException::class)
    suspend fun install(
        context: Context,
        pkg: HomebrewPackage,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        if (!pkg.isInstallable) {
            throw IOException("Package has no NRO app")
        }
        val cacheDir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        if (pkg.source == HomebrewRepo.SOURCE_S2) {
            installS2(context, pkg, cacheDir, onProgress)
            return
        }
        val zipFile = File(cacheDir, pkg.name + ".zip")
        zipFile.delete()

        try {
            download(context, pkg, zipFile, onProgress)

            val root = installRoot()
            val target = File(root, pkg.name)
            val staging = File(root, ".staging-" + pkg.name)
            staging.deleteRecursively()
            staging.mkdirs()
            try {
                unzip(zipFile, staging)
                val nro = findNro(staging, pkg.nroZipPath)
                    ?: throw IOException("No NRO found in package")
                if (target.exists()) {
                    target.deleteRecursively()
                }
                if (!staging.renameTo(target)) {
                    staging.copyRecursively(target, overwrite = true)
                    staging.deleteRecursively()
                }
                val installedNro = File(target, nro.relativeTo(staging).path)
                if (!installedNro.isFile) {
                    throw IOException("Could not move package files")
                }
                val installed = loadInstalled(context).toMutableMap()
                installed[pkg.name] = Installed(
                    name = pkg.name,
                    title = pkg.title,
                    version = pkg.version,
                    nroPath = installedNro.absolutePath
                )
                saveInstalled(context, installed)
                ensureGameDir()
                Log.info("[$TAG] Installed ${pkg.name} ${pkg.version} at ${installedNro.absolutePath}")
            } finally {
                staging.deleteRecursively()
            }
        } finally {
            zipFile.delete()
        }
    }

    /** Installs a package of the switch2homebrew.com catalog (direct NRO or ZIP). */
    private suspend fun installS2(
        context: Context,
        pkg: HomebrewPackage,
        cacheDir: File,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        val isZip = pkg.archiveKind == "zip"
        val downloadFile = File(cacheDir, if (isZip) pkg.name + ".zip" else pkg.directNroName)
        downloadFile.delete()
        val root = installRoot()
        val target = File(root, pkg.name)
        val staging = File(root, ".staging-" + pkg.name)
        staging.deleteRecursively()
        staging.mkdirs()
        try {
            downloadDirect(pkg, downloadFile, onProgress)
            val nro: File
            if (isZip) {
                unzip(downloadFile, staging)
                nro = findNroByName(staging, pkg.marker)
                    ?: throw IOException("No NRO found in package")
            } else {
                nro = File(staging, pkg.directNroName)
                downloadFile.copyTo(nro, overwrite = true)
            }
            if (target.exists()) {
                target.deleteRecursively()
            }
            if (!staging.renameTo(target)) {
                staging.copyRecursively(target, overwrite = true)
                staging.deleteRecursively()
            }
            val installedNro = File(target, nro.relativeTo(staging).path)
            if (!installedNro.isFile) {
                throw IOException("Could not move package files")
            }
            val installed = loadInstalled(context).toMutableMap()
            installed[pkg.name] = Installed(
                name = pkg.name,
                title = pkg.title,
                version = pkg.version,
                nroPath = installedNro.absolutePath
            )
            saveInstalled(context, installed)
            ensureGameDir()
            Log.info("[$TAG] Installed ${pkg.name} ${pkg.version} at ${installedNro.absolutePath}")
        } finally {
            staging.deleteRecursively()
            downloadFile.delete()
        }
    }

    /** Downloads a switch2homebrew.com package and checks its SHA-256. */
    private suspend fun downloadDirect(
        pkg: HomebrewPackage,
        file: File,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        try {
            val client = HomebrewRepo.newClient()
            val request = Request.Builder()
                .url(pkg.downloadUrl)
                .header("User-Agent", "Kuro-Android")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty response")
                val total = body.contentLength().takeIf { it > 0 } ?: (pkg.filesizeKb * 1024L)
                body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
            }
            if (pkg.sha256.isNotEmpty()) {
                val actual = sha256(file)
                if (!actual.equals(pkg.sha256, ignoreCase = true)) {
                    throw IOException("SHA-256 mismatch")
                }
            }
        } catch (e: IOException) {
            file.delete()
            throw e
        }
    }

    /** The server has no usable copy of the package (missing or outdated file). */
    private class UnavailableException(message: String) : IOException(message)

    /** Downloads the package zip, trying each mirror until one gives a valid file. */
    private suspend fun download(
        context: Context,
        pkg: HomebrewPackage,
        zipFile: File,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        var lastError: IOException? = null
        for (url in HomebrewRepo.zipUrls(pkg.name)) {
            zipFile.delete()
            try {
                val client = HomebrewRepo.newClient()
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Kuro-Android")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val message = "HTTP ${response.code}"
                        if (response.code == 404 || response.code == 410) {
                            throw UnavailableException(message)
                        }
                        throw IOException(message)
                    }
                    val body = response.body ?: throw IOException("Empty response")
                    val total = body.contentLength().takeIf { it > 0 } ?: (pkg.filesizeKb * 1024L)
                    body.byteStream().use { input ->
                        zipFile.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var downloaded = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                onProgress(downloaded, total)
                            }
                        }
                    }
                }
                if (pkg.md5.isNotEmpty()) {
                    val actual = md5(zipFile)
                    if (!actual.equals(pkg.md5, ignoreCase = true)) {
                        throw UnavailableException("MD5 mismatch")
                    }
                }
                return
            } catch (e: IOException) {
                Log.warning("[$TAG] Download of ${pkg.name} from $url failed: ${e.message}")
                lastError = e
            }
        }
        zipFile.delete()
        if (lastError is UnavailableException) {
            throw IOException(context.getString(R.string.homebrew_unavailable), lastError)
        }
        throw lastError ?: IOException("No download source")
    }

    fun uninstall(context: Context, name: String) {
        val target = File(installRoot(), name)
        if (target.exists()) {
            target.deleteRecursively()
        }
        val installed = loadInstalled(context).toMutableMap()
        installed.remove(name)
        saveInstalled(context, installed)
        GameFolderOperations.markGameFoldersChanged()
        Log.info("[$TAG] Uninstalled $name")
    }

    private fun findNroByName(root: File, marker: String): File? {
        if (marker.isNotEmpty()) {
            val byName = root.walkTopDown().firstOrNull { file ->
                file.isFile && file.name.equals(marker, ignoreCase = true)
            }
            if (byName != null) {
                return byName
            }
        }
        return root.walkTopDown().firstOrNull { file ->
            file.isFile && file.extension.equals("nro", ignoreCase = true)
        }
    }

    private fun findNro(root: File, preferredPath: String): File? {
        if (preferredPath.isNotEmpty()) {
            val preferred = File(root, preferredPath)
            if (preferred.isFile) {
                return preferred
            }
        }
        return root.walkTopDown().firstOrNull { file ->
            file.isFile && file.extension.equals("nro", ignoreCase = true)
        }
    }

    private fun unzip(zipFile: File, destination: File) {
        var total = 0L
        ZipInputStream(zipFile.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (name.startsWith("/") || name.split('/').any { it == ".." }) {
                    input.closeEntry()
                    continue
                }
                if (entry.isDirectory) {
                    File(destination, name).mkdirs()
                    input.closeEntry()
                    continue
                }
                // Package manager metadata, not needed to run the app.
                if (name == "info.json" || name == "manifest.install") {
                    input.closeEntry()
                    continue
                }
                val outFile = File(destination, name)
                outFile.parentFile?.mkdirs()
                outFile.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_EXTRACT_BYTES) {
                            throw IOException("Package is too large")
                        }
                        output.write(buffer, 0, read)
                    }
                }
                input.closeEntry()
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
