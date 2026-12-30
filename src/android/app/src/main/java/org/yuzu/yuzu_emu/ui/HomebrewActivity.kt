// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.homebrew.HomebrewManager
import org.yuzu.yuzu_emu.homebrew.HomebrewPackage
import org.yuzu.yuzu_emu.homebrew.HomebrewRepo
import org.yuzu.yuzu_emu.model.Game
import org.yuzu.yuzu_emu.utils.Log
import org.yuzu.yuzu_emu.utils.ThemeHelper
import java.io.File

/**
 * Homebrew section: lists the free homebrew apps of the Homebrew App Store
 * Switch repository, downloads them and registers their NRO in the library.
 */
class HomebrewActivity : AppCompatActivity() {
    private val packages = mutableStateOf<List<HomebrewPackage>>(emptyList())
    private val loading = mutableStateOf(true)
    private val error = mutableStateOf<String?>(null)
    private val progress = mutableStateMapOf<String, HomebrewDownloadState>()
    private val busy = mutableStateOf<String?>(null)
    private val installed = mutableStateOf<Map<String, HomebrewManager.Installed>>(emptyMap())
    private var installJob: Job? = null

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(YuzuApplication.applyLanguage(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setTheme(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        installed.value = HomebrewManager.loadInstalled(applicationContext)
        setContentView(ComposeView(this).apply {
            setContent {
                HomebrewScreen(
                    packages = packages.value,
                    loading = loading.value,
                    error = error.value,
                    progress = progress.toMap(),
                    busyName = busy.value,
                    installed = installed.value,
                    onRefresh = { loadPackages() },
                    onInstall = { pkg -> install(pkg) },
                    onPause = { pkg -> pause(pkg) },
                    onResume = { pkg -> install(pkg) },
                    onUninstall = { pkg -> confirmUninstall(pkg) },
                    onOpen = { pkg -> openInstalled(pkg) },
                    onOpenProject = { url -> openProject(url) },
                    onShare = { pkg -> shareApp(pkg) },
                    onBack = { finish() }
                )
            }
        })
        loadPackages()
    }

    override fun onResume() {
        super.onResume()
        installed.value = HomebrewManager.loadInstalled(applicationContext)
    }

    private fun loadPackages() {
        if (loading.value && packages.value.isNotEmpty()) {
            return
        }
        loading.value = true
        error.value = null
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val hb = runCatching { HomebrewRepo.fetchRepo() }
                val s2 = runCatching { HomebrewRepo.fetchS2Repo() }
                if (hb.isFailure && s2.isFailure) {
                    Result.failure(hb.exceptionOrNull() ?: s2.exceptionOrNull()!!)
                } else {
                    if (hb.isFailure) {
                        Log.warning("[HomebrewActivity] hb-app.store fetch failed: ${hb.exceptionOrNull()?.message}")
                    }
                    if (s2.isFailure) {
                        Log.warning("[HomebrewActivity] switch2homebrew.com fetch failed: ${s2.exceptionOrNull()?.message}")
                    }
                    val combined = (hb.getOrDefault(emptyList()) + s2.getOrDefault(emptyList()))
                        .sortedBy { it.title.lowercase() }
                    Result.success(combined)
                }
            }
            result.onSuccess { list ->
                packages.value = list
                error.value = null
            }.onFailure { e ->
                Log.warning("[HomebrewActivity] Catalog fetch failed: ${e.message}")
                if (packages.value.isEmpty()) {
                    error.value = e.message ?: getString(R.string.homebrew_error)
                }
            }
            loading.value = false
        }
    }

    /** Starts an install, or resumes a paused one (the partial file is reused). */
    private fun install(pkg: HomebrewPackage) {
        if (busy.value != null) return
        val previous = progress[pkg.name]
        busy.value = pkg.name
        progress[pkg.name] = (previous ?: HomebrewDownloadState()).copy(paused = false)
        var job: Job? = null
        job = lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    HomebrewManager.install(applicationContext, pkg) { state ->
                        runOnUiThread {
                            // Ignore late updates once the install was paused.
                            if (progress[pkg.name]?.paused == true) return@runOnUiThread
                            progress[pkg.name] = HomebrewDownloadState(
                                stage = state.stage,
                                downloaded = state.downloaded,
                                total = state.total,
                                paused = false
                            )
                        }
                    }
                }
                progress.remove(pkg.name)
                busy.value = null
                installed.value = HomebrewManager.loadInstalled(applicationContext)
                toast(getString(R.string.homebrew_install_success, pkg.title))
            } catch (e: CancellationException) {
                // Pause: keep the progress entry so the card offers Resume.
                progress[pkg.name] = (progress[pkg.name] ?: HomebrewDownloadState()).copy(paused = true)
                busy.value = null
                throw e
            } catch (e: Exception) {
                progress.remove(pkg.name)
                busy.value = null
                installed.value = HomebrewManager.loadInstalled(applicationContext)
                Log.warning("[HomebrewActivity] Install of ${pkg.name} failed: ${e.message}")
                toast(
                    getString(
                        R.string.homebrew_install_failed,
                        pkg.title
                    ) + (e.message?.let { ": $it" } ?: "")
                )
            } finally {
                if (installJob === job) installJob = null
            }
        }
        installJob = job
    }

    private fun pause(pkg: HomebrewPackage) {
        if (busy.value != pkg.name) return
        progress[pkg.name] = (progress[pkg.name] ?: HomebrewDownloadState()).copy(paused = true)
        installJob?.cancel()
    }

    private fun confirmUninstall(pkg: HomebrewPackage) {
        if (busy.value != null) return
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.homebrew_uninstall_confirm_title, pkg.title))
            .setMessage(R.string.homebrew_uninstall_confirm_text)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.homebrew_uninstall) { _, _ ->
                HomebrewManager.uninstall(applicationContext, pkg.name)
                HomebrewManager.discardPartial(applicationContext, pkg)
                progress.remove(pkg.name)
                installed.value = HomebrewManager.loadInstalled(applicationContext)
                toast(getString(R.string.homebrew_uninstalled, pkg.title))
            }
            .show()
    }

    private fun openInstalled(pkg: HomebrewPackage) {
        val entry = installed.value[pkg.name] ?: return
        val file = File(entry.nroPath)
        if (!file.isFile) {
            installed.value = HomebrewManager.loadInstalled(applicationContext)
            toast(getString(R.string.homebrew_open_missing))
            return
        }
        val game = Game(
            title = entry.title.ifEmpty { pkg.title },
            path = entry.nroPath,
            isHomebrew = true
        )
        try {
            startActivity(game.launchIntent)
        } catch (e: ActivityNotFoundException) {
            Log.warning("[HomebrewActivity] Could not launch ${entry.nroPath}: ${e.message}")
            toast(getString(R.string.homebrew_open_missing))
        }
    }

    private fun shareApp(pkg: HomebrewPackage) {
        val url = pkg.projectUrl.ifEmpty { HomebrewRepo.SITE_URL }
        val text = buildString {
            append(pkg.title)
            if (pkg.version.isNotBlank()) append(" v").append(pkg.version)
            if (pkg.author.isNotBlank()) append(" — ").append(pkg.author)
            append('\n')
            if (pkg.description.isNotBlank()) append(pkg.description).append('\n')
            append(url)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, pkg.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            startActivity(Intent.createChooser(intent, getString(R.string.homebrew_share_chooser)))
        } catch (_: ActivityNotFoundException) {
            toast(text)
        }
    }

    private fun openProject(url: String) {
        if (url.isEmpty()) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            toast(url)
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
    }
}
