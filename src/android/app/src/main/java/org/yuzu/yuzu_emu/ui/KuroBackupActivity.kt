// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.utils.BackupCancelledException
import org.yuzu.yuzu_emu.utils.BackupFormatException
import org.yuzu.yuzu_emu.utils.DirectoryInitialization
import org.yuzu.yuzu_emu.utils.KuroBackup
import org.yuzu.yuzu_emu.utils.NativeConfig
import org.yuzu.yuzu_emu.utils.ThemeHelper
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup screen: exports and restores save data and settings (global and per-game) in a
 * single zip file. Games, firmware, keys and profiles are never part of the backup.
 */
class KuroBackupActivity : AppCompatActivity() {
    private val busy = mutableStateOf(false)
    private val statusMessage = mutableStateOf<String?>(null)
    private val statusIsError = mutableStateOf(false)
    private val progressDone = mutableStateOf(0L)
    private val progressTotal = mutableStateOf(-1L)
    private val progressLabel = mutableStateOf("")

    @Volatile
    private var cancelRequested = false

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) startExport(uri)
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) confirmImport(uri)
        }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(YuzuApplication.applyLanguage(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.setTheme(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(ComposeView(this).apply {
            setContent {
                KuroBackupScreen(
                    busy = busy.value,
                    statusMessage = statusMessage.value,
                    statusIsError = statusIsError.value,
                    progressDone = progressDone.value,
                    progressTotal = progressTotal.value,
                    progressLabel = progressLabel.value,
                    onExport = {
                        if (!busy.value) {
                            statusMessage.value = null
                            exportLauncher.launch(suggestedName())
                        }
                    },
                    onImport = {
                        if (!busy.value) {
                            statusMessage.value = null
                            importLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/octet-stream"
                                )
                            )
                        }
                    },
                    onCancel = { cancelRequested = true },
                    onBack = { finish() }
                )
            }
        })
    }

    override fun onDestroy() {
        cancelRequested = true
        super.onDestroy()
    }

    private fun suggestedName(): String =
        "Kuro_Backup_" + SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date()) + ".zip"

    private fun appVersionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
    }.getOrDefault("")

    private fun currentLocations(): KuroBackup.Locations {
        val userDirectory = DirectoryInitialization.userDirectory
            ?: throw IOException("Kuro data directory is not ready")
        val saveDirectory = NativeConfig.getSaveDir().takeIf { it.isNotBlank() }
            ?: throw IOException("Save directory is not available")
        return KuroBackup.Locations(File(userDirectory), File(saveDirectory))
    }

    private fun reportProgress(done: Long, total: Long) {
        runOnUiThread {
            progressDone.value = done
            progressTotal.value = total
        }
    }

    private fun beginProgress(labelRes: Int) {
        busy.value = true
        statusMessage.value = null
        statusIsError.value = false
        cancelRequested = false
        progressDone.value = 0L
        progressTotal.value = -1L
        progressLabel.value = getString(labelRes)
    }

    private fun finishWithMessage(message: String, isError: Boolean) {
        busy.value = false
        progressLabel.value = ""
        statusMessage.value = message
        statusIsError.value = isError
    }

    private fun handleFailure(error: Throwable, failedRes: Int, cancelledRes: Int) {
        when (error) {
            is BackupCancelledException -> finishWithMessage(getString(cancelledRes), false)
            is BackupFormatException ->
                finishWithMessage(getString(R.string.kuro_backup_invalid_file), true)
            else -> finishWithMessage(
                getString(failedRes, error.message ?: error.javaClass.simpleName),
                true
            )
        }
    }

    private fun startExport(uri: Uri) {
        if (busy.value) return
        beginProgress(R.string.kuro_backup_exporting)
        val appVersion = appVersionName()
        val createdAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date())
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val locations = currentLocations()
                    val workDir = File(cacheDir, "kuro_backup_export").apply { mkdirs() }
                    val temp = File(workDir, "backup.zip")
                    temp.delete()
                    try {
                        val manifest = temp.outputStream().buffered().use { out ->
                            KuroBackup.createBackup(
                                locations = locations,
                                output = out,
                                appVersion = appVersion,
                                createdAt = createdAt,
                                progress = { done, total -> reportProgress(done, total) },
                                isCancelled = { cancelRequested }
                            )
                        }
                        contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            temp.inputStream().buffered().use { input -> input.copyTo(out) }
                        } ?: throw IOException("Could not open the destination file")
                        manifest
                    } finally {
                        temp.delete()
                        workDir.delete()
                    }
                }
            }
            result.onSuccess { manifest ->
                finishWithMessage(
                    getString(
                        R.string.kuro_backup_export_success,
                        manifest.saveFiles,
                        formatBackupBytes(manifest.saveBytes),
                        manifest.customConfigCount
                    ),
                    false
                )
            }.onFailure { error ->
                handleFailure(
                    error,
                    R.string.kuro_backup_export_failed,
                    R.string.kuro_backup_export_cancelled
                )
            }
        }
    }

    private fun confirmImport(uri: Uri) {
        if (busy.value) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.kuro_backup_confirm_title)
            .setMessage(R.string.kuro_backup_confirm_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.kuro_backup_confirm_import) { _, _ -> startImport(uri) }
            .show()
    }

    private fun startImport(uri: Uri) {
        if (busy.value) return
        beginProgress(R.string.kuro_backup_importing)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val locations = currentLocations()
                    val input = contentResolver.openInputStream(uri)
                        ?: throw IOException("Could not open the backup file")
                    val summary = input.use { stream ->
                        KuroBackup.restoreBackup(
                            locations = locations,
                            archive = stream,
                            workDirectory = cacheDir,
                            progress = { done, total -> reportProgress(done, total) },
                            isCancelled = { cancelRequested }
                        )
                    }
                    // Pick up the restored global settings.
                    runCatching { NativeConfig.reloadGlobalConfig() }
                        .onFailure { runCatching { NativeConfig.initializeGlobalConfig() } }
                    runCatching { NativeLibrary.initializeSystem(true) }
                    summary
                }
            }
            result.onSuccess { summary ->
                finishWithMessage(
                    getString(
                        R.string.kuro_backup_import_success,
                        summary.restoredSaveFiles,
                        summary.restoredCustomConfigs
                    ),
                    false
                )
            }.onFailure { error ->
                handleFailure(
                    error,
                    R.string.kuro_backup_import_failed,
                    R.string.kuro_backup_import_cancelled
                )
            }
        }
    }
}

private fun formatBackupBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L ->
        String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L ->
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun KuroBackupScreen(
    busy: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    progressDone: Long,
    progressTotal: Long,
    progressLabel: String,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit
) {
    val palette = rememberSwitchPalette(LocalContext.current)
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "← " + stringResource(R.string.kuro_backup_back),
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.kuro_backup_title),
                color = palette.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.kuro_backup_description),
                color = palette.textSecondary,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.kuro_backup_includes_title),
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.kuro_backup_includes_saves),
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
                Text(
                    text = stringResource(R.string.kuro_backup_includes_settings),
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.kuro_backup_excludes),
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.kuro_backup_close_game_hint),
                color = palette.labelBlue,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onExport,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.selectionCyan)
            ) {
                Text(
                    text = stringResource(R.string.kuro_backup_export),
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onImport,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.kuro_backup_import),
                    color = palette.accentRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            if (busy) {
                Spacer(Modifier.height(16.dp))
                if (progressTotal > 0L) {
                    val fraction = (progressDone.toFloat() / progressTotal).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = fraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = palette.selectionCyan,
                        trackColor = palette.surfaceAlt
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = palette.selectionCyan,
                        trackColor = palette.surfaceAlt
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = backupProgressText(progressLabel, progressDone, progressTotal),
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
                TextButton(onClick = onCancel) {
                    Text(
                        text = stringResource(R.string.kuro_backup_cancel),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }

            val message = statusMessage
            if (!busy && !message.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = message,
                    color = if (statusIsError) palette.accentRed else palette.labelBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun backupProgressText(label: String, done: Long, total: Long): String =
    if (total > 0L) {
        val percent = ((done * 100L) / total).coerceIn(0L, 100L)
        stringResource(
            R.string.kuro_backup_progress_percent,
            label,
            percent,
            formatBackupBytes(done),
            formatBackupBytes(total)
        )
    } else {
        stringResource(R.string.kuro_backup_progress_bytes, label, formatBackupBytes(done))
    }
