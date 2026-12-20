// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.updater

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.yuzu.yuzu_emu.NativeLibrary
import java.util.concurrent.TimeUnit

/** Checks the latest release of Kuro on GitHub. It never talks to Eden's servers. */
object KuroUpdateChecker {
    private const val TAG = "KuroUpdate"
    private const val REPO = "earenbaz80/Kuro"
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/$REPO/releases/latest"

    private fun normalize(version: String): String =
        version.trim().removePrefix("v").removePrefix("V")

    /** Returns the latest release if its version differs from [currentVersion]. */
    fun checkForUpdate(currentVersion: String): NativeLibrary.UpdateResult? {
        val client = OkHttpClient.Builder()
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Kuro-Android")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                val tag = json.optString("tag_name")
                Log.i(TAG, "Latest release $tag, installed $currentVersion")
                if (tag.isEmpty() || normalize(tag) == normalize(currentVersion)) {
                    return null
                }
                val release = NativeLibrary.UpdateResult(
                    tag = tag,
                    title = json.optString("name").ifEmpty { tag },
                    body = json.optString("body"),
                    url = json.optString("html_url")
                )
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (index in 0 until assets.length()) {
                        val asset = assets.optJSONObject(index) ?: continue
                        val name = asset.optString("name")
                        val downloadUrl = asset.optString("browser_download_url")
                        if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotEmpty()) {
                            release.addAsset(downloadUrl)
                        }
                    }
                }
                release
            }
        } catch (e: Exception) {
            Log.w(TAG, "Update check failed", e)
            null
        } finally {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
        }
    }
}
