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
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IOException("Empty repository")
            return parseS2Repo(body)
        }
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
