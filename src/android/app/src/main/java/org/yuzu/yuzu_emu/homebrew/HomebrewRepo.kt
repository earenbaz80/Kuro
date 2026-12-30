// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.homebrew

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * One package of the Homebrew App Store Switch repository
 * (https://hb-app.store, repo at https://switch.cdn.fortheusers.org/repo.json).
 */
data class HomebrewPackage(
    val name: String,
    val title: String,
    val description: String,
    val author: String,
    val version: String,
    val license: String,
    val projectUrl: String,
    val category: String,
    val details: String,
    val changelog: String,
    val filesizeKb: Long,
    val extractedKb: Long,
    val md5: String,
    val updated: String,
    val downloads: Long,
    val screens: Int,
    val binary: String,
    /** Catalog that lists this package: [HomebrewRepo.SOURCE_HB] or [HomebrewRepo.SOURCE_S2]. */
    val source: String = HomebrewRepo.SOURCE_HB,
    /** Direct HTTPS package URL (switch2homebrew.com catalog). */
    val downloadUrl: String = "",
    /** SHA-256 of the downloaded file (switch2homebrew.com catalog). */
    val sha256: String = "",
    /** Date the site first listed the app (switch2homebrew.com `addedAt`, dd/MM/yyyy). Used by the New filter. */
    val addedAt: String = "",
    /** Package kind of the switch2homebrew.com catalog: "nro" or "zip". */
    val archiveKind: String = "",
    /** NRO file name inside a switch2homebrew.com package. */
    val marker: String = ""
) {
    /** Only packages that ship a NRO app can run in the emulator. */
    val isInstallable: Boolean
        get() = when (source) {
            HomebrewRepo.SOURCE_S2 -> downloadUrl.isNotEmpty() &&
                (archiveKind == "nro" || archiveKind == "zip") &&
                (archiveKind == "nro" || marker.isEmpty() || marker.endsWith(".nro", true))
            else -> binary.endsWith(".nro", ignoreCase = true)
        }

    /** Path of the NRO inside the package zip, without the leading slash. */
    val nroZipPath: String
        get() = binary.trimStart('/')

    /** File name for a direct NRO package (switch2homebrew.com). */
    val directNroName: String
        get() = marker.ifEmpty {
            downloadUrl.substringBefore('?').substringAfterLast('/').ifEmpty { "$name.nro" }
        }
}

object HomebrewRepo {
    const val REPO_URL = "https://switch.cdn.fortheusers.org/repo.json"
    const val SITE_URL = "https://hb-app.store/switch"
    const val SOURCE_HB = "hb"
    const val SOURCE_S2 = "s2"
    // switch2homebrew.com catalog: package list with direct URLs and SHA-256, published by the
    // site's companion store (https://switch2homebrew.com, https://github.com/coldbreathAI/Switch2Homebrew-Store).
    const val S2_REPO_URL =
        "https://raw.githubusercontent.com/coldbreathAI/Switch2Homebrew-Store/main/source/catalog-reviewed.json"
    // Site catalog of switch2homebrew.com. It has the per-app dates (addedAt, release check date)
    // that the reviewed package list above does not include.
    const val S2_API_URL = "https://switch2homebrew.com/api/catalog"
    private const val ZIPS_URL = "https://switch.cdn.fortheusers.org/zips/"
    // Old repository host. Some zips time out on the main CDN; this mirror still serves them.
    const val LEGACY_ZIPS_URL = "https://switchbru.com/appstore/zips/"
    private const val PACKAGES_URL = "https://switch.cdn.fortheusers.org/packages/"

    fun zipUrl(name: String): String = ZIPS_URL + name + ".zip"

    /** Package zip URLs in the order the installer tries them. */
    fun zipUrls(name: String): List<String> = listOf(
        ZIPS_URL + name + ".zip",
        LEGACY_ZIPS_URL + name + ".zip"
    )

    fun iconUrl(name: String): String = PACKAGES_URL + name + "/icon.png"

    /** The switch2homebrew.com catalog has no per-app icon URL. */
    fun iconUrl(pkg: HomebrewPackage): String =
        if (pkg.source == SOURCE_S2) "" else iconUrl(pkg.name)

    /** Screenshots are numbered from 1 to the package `screens` count. */
    fun screenshotUrl(name: String, number: Int): String =
        PACKAGES_URL + name + "/screen" + number + ".png"

    fun newClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    /** Client for package downloads: no overall call timeout, so large files can finish. */
    fun newDownloadClient(): OkHttpClient = newClient()
        .newBuilder()
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    /**
     * True when [catalogVersion] is newer than [installedVersion].
     * Leading v/V is ignored and number groups are compared left to right.
     * When either version has no numbers, any different text counts as an update.
     */
    fun isNewerVersion(catalogVersion: String, installedVersion: String): Boolean {
        val catalog = versionNumbers(catalogVersion)
        val installed = versionNumbers(installedVersion)
        if (catalog.isEmpty() || installed.isEmpty()) {
            return installedVersion.isNotBlank() &&
                normalizeVersion(catalogVersion) != normalizeVersion(installedVersion)
        }
        val count = maxOf(catalog.size, installed.size)
        for (index in 0 until count) {
            val catalogPart = catalog.getOrElse(index) { 0 }
            val installedPart = installed.getOrElse(index) { 0 }
            if (catalogPart != installedPart) {
                return catalogPart > installedPart
            }
        }
        return false
    }

    /** Names of installable packages whose catalog version is newer than the installed one. */
    fun updatesFor(
        packages: List<HomebrewPackage>,
        installed: Map<String, HomebrewManager.Installed>
    ): Set<String> = packages.filter { pkg ->
        val entry = installed[pkg.name]
        entry != null && pkg.isInstallable && isNewerVersion(pkg.version, entry.version)
    }.map { it.name }.toSet()

    private fun versionNumbers(version: String): List<Int> =
        Regex("\\d+").findAll(version)
            .mapNotNull { it.value.toIntOrNull() }
            .toList()

    private fun normalizeVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V").lowercase()

    @Throws(IOException::class)
    fun fetchRepo(client: OkHttpClient = newClient()): List<HomebrewPackage> {
        val request = Request.Builder()
            .url(REPO_URL)
            .header("User-Agent", "Kuro-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IOException("Empty repository")
            return parseRepo(body)
        }
    }

    @Throws(IOException::class)
    fun fetchS2Repo(client: OkHttpClient = newClient()): List<HomebrewPackage> {
        val request = Request.Builder()
            .url(S2_REPO_URL)
            .header("User-Agent", "Kuro-Android")
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            response.body?.string() ?: throw IOException("Empty repository")
        }
        val packages = parseS2Repo(body)
        // Dates are optional: when the site catalog fails, the packages keep no date.
        val dates = runCatching { fetchS2Dates(client) }.getOrDefault(S2Dates())
        return applyS2Dates(packages, dates)
    }

    private fun fetchS2Dates(client: OkHttpClient): S2Dates {
        val request = Request.Builder()
            .url(S2_API_URL)
            .header("User-Agent", "Kuro-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return S2Dates()
            val body = response.body?.string() ?: return S2Dates()
            return parseS2Dates(body)
        }
    }

    /**
     * Per-app dates of the switch2homebrew.com catalog (dd/MM/yyyy).
     * [added] holds only `addedAt` (listing date, used by the New filter).
     * [best] holds the best available date: `addedAt`, then the release check date, then the last edit.
     */
    data class S2Dates(
        val added: Map<String, String> = emptyMap(),
        val best: Map<String, String> = emptyMap()
    )

    /** Copies the site catalog dates into the matching Switch 2 packages. */
    fun applyS2Dates(
        packages: List<HomebrewPackage>,
        dates: S2Dates
    ): List<HomebrewPackage> = packages.map { pkg ->
        val id = pkg.name.removePrefix("s2_")
        val best = dates.best[id].orEmpty()
        val added = dates.added[id].orEmpty()
        if (best.isEmpty() && added.isEmpty()) {
            pkg
        } else {
            pkg.copy(
                updated = if (pkg.updated.isEmpty() && best.isNotEmpty()) best else pkg.updated,
                addedAt = if (pkg.addedAt.isEmpty()) added else pkg.addedAt
            )
        }
    }

    /** Reads catalog ids and their dates from the switch2homebrew.com site catalog. */
    fun parseS2Dates(json: String): S2Dates {
        val added = mutableMapOf<String, String>()
        val best = mutableMapOf<String, String>()
        val entries = JSONObject(json).optJSONArray("entries") ?: return S2Dates()
        for (index in 0 until entries.length()) {
            val obj = entries.optJSONObject(index) ?: continue
            val id = obj.optString("id")
            if (id.isEmpty()) continue
            val addedIso = isoDate(obj.optString("addedAt"))
            val bestIso = addedIso
                .ifEmpty {
                    isoDate(obj.optJSONObject("releaseReview")?.optString("checkedOn") ?: "")
                }
                .ifEmpty { isoDate(obj.optString("editedAt")) }
            if (addedIso.isNotEmpty()) {
                added[id] = repoDate(addedIso)
            }
            if (bestIso.isNotEmpty()) {
                best[id] = repoDate(bestIso)
            }
        }
        return S2Dates(added, best)
    }

    /** Returns the YYYY-MM-DD prefix of an ISO timestamp when it is a valid-looking date. */
    private fun isoDate(value: String): String {
        val trimmed = value.trim()
        if (trimmed.length < 10) return ""
        val date = trimmed.substring(0, 10)
        val parts = date.split("-")
        if (parts.size != 3) return ""
        val year = parts[0].toIntOrNull() ?: return ""
        val month = parts[1].toIntOrNull() ?: return ""
        val day = parts[2].toIntOrNull() ?: return ""
        if (year < 2000 || month !in 1..12 || day !in 1..31) return ""
        return date
    }

    /** Converts YYYY-MM-DD to the dd/MM/yyyy format used by the package dates. */
    private fun repoDate(iso: String): String {
        val parts = iso.split("-")
        return parts[2] + "/" + parts[1] + "/" + parts[0]
    }

    private fun s2Category(category: String): String = when (category.lowercase()) {
        "emulation" -> "emu"
        "ports" -> "game"
        "utilities" -> "tool"
        "development" -> "advanced"
        else -> "other"
    }

    private fun s2Author(project: String): String {
        val clean = project.substringBefore('?').trimEnd('/')
        if (clean.contains("github.com/")) {
            val parts = clean.substringAfter("github.com/").split('/')
            if (parts.size >= 2 && parts[0].isNotEmpty() && parts[1].isNotEmpty()) {
                return parts[0] + "/" + parts[1]
            }
        }
        return "switch2homebrew.com"
    }

    fun parseS2Repo(json: String): List<HomebrewPackage> {
        val packages = mutableListOf<HomebrewPackage>()
        val entries = JSONObject(json).optJSONArray("entries") ?: return emptyList()
        for (index in 0 until entries.length()) {
            val obj = entries.optJSONObject(index) ?: continue
            val id = obj.optString("id")
            if (id.isEmpty()) continue
            val pkg = obj.optJSONObject("package")
            val url = pkg?.optString("url") ?: ""
            val kind = if (url.isNotEmpty()) (pkg?.optString("kind") ?: "") else ""
            val marker = pkg?.optString("marker") ?: ""
            val version = (pkg?.optString("version") ?: "").removePrefix("v").removePrefix("V")
            val size = pkg?.optLong("size") ?: 0L
            val summary = obj.optString("summary")
            val requirement = obj.optString("requirement")
            val sourceUrl = obj.optString("source")
            val project = pkg?.optString("source").orEmpty().ifEmpty { sourceUrl }
            val details = summary +
                (if (requirement.isNotEmpty()) "\n\n" + requirement else "")
            packages.add(
                HomebrewPackage(
                    name = "s2_" + id,
                    title = obj.optString("name").ifEmpty { id },
                    description = summary,
                    author = s2Author(project),
                    version = version.ifEmpty { "-" },
                    license = "",
                    projectUrl = sourceUrl.ifEmpty { project },
                    category = s2Category(obj.optString("category")),
                    details = details,
                    changelog = "",
                    filesizeKb = if (size > 0) (size + 1023) / 1024 else 0,
                    extractedKb = 0,
                    md5 = "",
                    updated = "",
                    downloads = 0,
                    screens = 0,
                    binary = marker,
                    source = SOURCE_S2,
                    downloadUrl = url,
                    sha256 = pkg?.optString("sha256") ?: "",
                    archiveKind = kind,
                    marker = marker
                )
            )
        }
        return packages.sortedBy { it.title.lowercase() }
    }

    fun parseRepo(json: String): List<HomebrewPackage> {
        val packages = mutableListOf<HomebrewPackage>()
        val array = JSONObject(json).optJSONArray("packages") ?: return emptyList()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val name = obj.optString("name")
            if (name.isEmpty()) continue
            packages.add(
                HomebrewPackage(
                    name = name,
                    title = obj.optString("title").ifEmpty { name },
                    description = obj.optString("description"),
                    author = obj.optString("author"),
                    version = obj.optString("version").ifEmpty { "1.0" },
                    license = obj.optString("license"),
                    projectUrl = obj.optString("url"),
                    category = obj.optString("category"),
                    details = obj.optString("details"),
                    changelog = obj.optString("changelog"),
                    filesizeKb = obj.optLong("filesize"),
                    extractedKb = obj.optLong("extracted"),
                    md5 = obj.optString("md5"),
                    updated = obj.optString("updated"),
                    downloads = obj.optLong("app_dls"),
                    screens = obj.optInt("screens"),
                    binary = obj.optString("binary")
                )
            )
        }
        return packages.sortedBy { it.title.lowercase() }
    }
}
