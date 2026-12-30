// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.homebrew

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Downloads, extracts and removes homebrew packages from the Homebrew App Store
 * Switch repository and the switch2homebrew.com catalog. Every package is stored in
 * `<app files>/homebrew/<name>/` and that folder is registered as a game folder, so the
 * NRO appears in the library and can be launched with the normal game launcher.
 *
 * Downloads go to a persistent partial file. Pausing cancels the coroutine and keeps that
 * file, so resuming continues with an HTTP Range request instead of starting over.
 */
object HomebrewManager {
    private const val PREFS = "kuro_homebrew"
    private const val KEY_INSTALLED = "installed"
    private const val DIR_NAME = "homebrew"
    private const val MAX_EXTRACT_BYTES = 1500L * 1024L * 1024L
    private const val TAG = "HomebrewManager"

    /** Step of an install that the Homebrew screen shows to the user. */
    enum class InstallStage { DOWNLOADING, VERIFYING, INSTALLING }

    data class InstallProgress(
        val stage: InstallStage,
        val downloaded: Long,
        val total: Long
    )

    data class Installed(
        val name: String,
        val title: String,
        val version: String,
        val nroPath: String
    )

    /** The server has no usable copy of the package (missing or outdated file). */
    private class UnavailableException(message: String) : IOException(message)

    /** The downloaded file does not match the catalog hash or is not a valid package. */
    private class VerificationException(message: String) : IOException(message)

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

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, DIR_NAME).apply { mkdirs() }

    /** Partial download file of a package. It survives a paused install. */
    private fun partFile(context: Context, pkg: HomebrewPackage): File {
        val name = if (pkg.source == HomebrewRepo.SOURCE_S2 && pkg.archiveKind != "zip") {
            pkg.name + ".nro.part"
        } else {
            pkg.name + ".zip.part"
        }
        return File(cacheDir(context), name)
    }

    /** Marks that a partial file already holds the full download. */
    private fun doneFile(part: File): File = File(part.absolutePath + ".done")

    /** Deletes a paused partial download of a package. */
    fun discardPartial(context: Context, pkg: HomebrewPackage) {
        val part = partFile(context, pkg)
        part.delete()
        doneFile(part).delete()
    }

    @Throws(IOException::class)
    suspend fun install(
        context: Context,
        pkg: HomebrewPackage,
        onProgress: (InstallProgress) -> Unit
    ) {
        if (!pkg.isInstallable) {
            throw IOException("Package has no NRO app")
        }
        val part = partFile(context, pkg)
        val done = doneFile(part)
        var keepPartial = false
        try {
            if (done.isFile && part.isFile && part.length() > 0L) {
                // The download finished earlier and the install was paused (or failed) later.
                onProgress(InstallProgress(InstallStage.VERIFYING, part.length(), part.length()))
            } else {
                val hadPartial = part.isFile && part.length() > 0L
                download(context, pkg, part, onProgress)
                if (!verifyDownload(context, pkg, part, onProgress)) {
                    part.delete()
                    done.delete()
                    if (!hadPartial) {
                        throw VerificationException(context.getString(R.string.homebrew_verify_failed))
                    }
                    // A resumed partial was corrupt: start over once from zero.
                    download(context, pkg, part, onProgress)
                    if (!verifyDownload(context, pkg, part, onProgress)) {
                        throw VerificationException(context.getString(R.string.homebrew_verify_failed))
                    }
                }
                done.createNewFile()
            }
            val size = part.length()
            onProgress(InstallProgress(InstallStage.INSTALLING, size, size))
            if (pkg.source == HomebrewRepo.SOURCE_S2) {
                installS2Package(context, pkg, part)
            } else {
                installZipPackage(context, pkg, part)
            }
        } catch (e: CancellationException) {
            // Paused: keep the partial file so the next install resumes from it.
            keepPartial = true
            throw e
        } finally {
            if (!keepPartial) {
                part.delete()
                done.delete()
            }
        }
    }

    /** Installs a hb-app.store package from a downloaded zip. */
    private fun installZipPackage(context: Context, pkg: HomebrewPackage, zipFile: File) {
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
    }

    /** Installs a switch2homebrew.com package (direct NRO or ZIP) from a downloaded file. */
    private fun installS2Package(context: Context, pkg: HomebrewPackage, downloadFile: File) {
        val isZip = pkg.archiveKind == "zip"
        val root = installRoot()
        val target = File(root, pkg.name)
        val staging = File(root, ".staging-" + pkg.name)
        staging.deleteRecursively()
        staging.mkdirs()
        try {
            val nro: File
            if (isZip) {
                unzip(downloadFile, staging)
                nro = findNroByName(staging, pkg.marker)
                    ?: throw IOException("No NRO found in package")
            } else {
                nro = File(staging, pkg.directNroName)
                nro.parentFile?.mkdirs()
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

    /**
     * Tries each mirror of the package, keeping the partial file across attempts.
     * Throws [UnavailableException] when no mirror has the file.
     */
    private suspend fun download(
        context: Context,
        pkg: HomebrewPackage,
        part: File,
        onProgress: (InstallProgress) -> Unit
    ) {
        val urls = if (pkg.source == HomebrewRepo.SOURCE_S2) {
            listOf(pkg.downloadUrl)
        } else {
            HomebrewRepo.zipUrls(pkg.name)
        }
        val fallbackTotal = pkg.filesizeKb * 1024L
        var lastError: IOException? = null
        for (url in urls) {
            try {
                downloadUrl(url, part, fallbackTotal) { downloaded, total ->
                    onProgress(InstallProgress(InstallStage.DOWNLOADING, downloaded, total))
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                currentCoroutineContext().ensureActive()
                Log.warning("[$TAG] Download of ${pkg.name} from $url failed: ${e.message}")
                lastError = e
            }
        }
        if (lastError is UnavailableException) {
            throw IOException(context.getString(R.string.homebrew_unavailable), lastError)
        }
        throw lastError ?: IOException("No download source")
    }

    /**
     * Downloads [url] into [part], resuming with an HTTP Range request when the partial
     * file already has bytes. A server that ignores the range (HTTP 200) restarts the file.
     */
    private suspend fun downloadUrl(
        url: String,
        part: File,
        fallbackTotal: Long,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        val client = HomebrewRepo.newDownloadClient()
        var attemptsLeft = 2
        while (true) {
            currentCoroutineContext().ensureActive()
            val existing = if (part.isFile) part.length() else 0L
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Kuro-Android")
                .apply {
                    if (existing > 0L) {
                        header("Range", "bytes=$existing-")
                    }
                }
                .build()
            val call = client.newCall(request)
            // Pause cancels the coroutine; cancel the call too so the pause is immediate.
            val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause is CancellationException) {
                    call.cancel()
                }
            }
            try {
                val restart = call.execute().use { response ->
                    if (response.code == 416) {
                        // The partial does not fit this file: start over from zero.
                        part.delete()
                        if (existing > 0L && attemptsLeft > 1) {
                            attemptsLeft -= 1
                            return@use true
                        }
                        throw IOException("HTTP 416")
                    }
                    if (!response.isSuccessful) {
                        val message = "HTTP ${response.code}"
                        if (response.code == 404 || response.code == 410) {
                            throw UnavailableException(message)
                        }
                        throw IOException(message)
                    }
                    val body = response.body ?: throw IOException("Empty response")
                    val resuming = existing > 0L && response.code == 206
                    val startSize = if (resuming) existing else 0L
                    val remaining = body.contentLength().takeIf { it > 0L }
                    val total = when {
                        remaining != null && resuming -> existing + remaining
                        remaining != null -> remaining
                        fallbackTotal > 0L -> fallbackTotal
                        else -> 0L
                    }
                    var downloaded = startSize
                    onProgress(downloaded, total)
                    body.byteStream().use { input ->
                        FileOutputStream(part, resuming).use { output ->
                            val buffer = ByteArray(64 * 1024)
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
                    false
                }
                if (!restart) {
                    return
                }
            } catch (e: IOException) {
                currentCoroutineContext().ensureActive()
                throw e
            } finally {
                handle?.dispose()
            }
        }
    }

    /** Checks the downloaded file against the catalog hash (or its package structure). */
    private suspend fun verifyDownload(
        context: Context,
        pkg: HomebrewPackage,
        file: File,
        onProgress: (InstallProgress) -> Unit
    ): Boolean {
        val size = if (file.isFile) file.length() else 0L
        onProgress(InstallProgress(InstallStage.VERIFYING, size, size))
        currentCoroutineContext().ensureActive()
        if (!file.isFile || size <= 0L) {
            return false
        }
        if (pkg.source == HomebrewRepo.SOURCE_S2) {
            if (pkg.sha256.isNotEmpty()) {
                return sha256(file).equals(pkg.sha256, ignoreCase = true)
            }
            return if (pkg.archiveKind == "zip") isReadableZip(file) else true
        }
        if (pkg.md5.isNotEmpty()) {
            return md5(file).equals(pkg.md5, ignoreCase = true)
        }
        return isReadableZip(file)
    }

    /** Reads every zip entry so truncated or corrupt archives are rejected. */
    private fun isReadableZip(file: File): Boolean {
        return try {
            var total = 0L
            ZipInputStream(file.inputStream().buffered()).use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    input.nextEntry ?: break
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_EXTRACT_BYTES) return false
                    }
                    input.closeEntry()
                }
            }
            true
        } catch (e: IOException) {
            false
        }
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
