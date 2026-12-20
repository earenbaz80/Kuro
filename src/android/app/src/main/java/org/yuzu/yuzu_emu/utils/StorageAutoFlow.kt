// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import android.content.Context
import androidx.annotation.StringRes
import androidx.fragment.app.FragmentActivity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.ui.chooseAutoSearchCandidate

/**
 * Single automatic search flow shared by the onboarding and the installables screen.
 * Keep permission checks, scanning, candidate selection, installation and result
 * messages here so both screens cannot drift apart.
 */
object StorageAutoFlow {
    enum class State {
        READY,
        NEED_PERMISSION,
        UNAVAILABLE
    }

    sealed interface Result {
        data object Cancelled : Result
        data object Unavailable : Result
        data class Completed(
            val romFoldersAdded: Int,
            val keysInstalled: Boolean,
            val firmwareFile: File?,
            val versionMismatch: Pair<String, String>?
        ) : Result
    }

    enum class SummaryStyle {
        SETUP,
        INSTALLABLE
    }

    fun checkState(context: Context): State = when {
        StorageAutoFinder.isScopedStorageBlocking(context) -> State.UNAVAILABLE
        !StorageAutoFinder.hasAllFilesAccess(context) -> State.NEED_PERMISSION
        !StorageAutoFinder.canScanRawStorage(context) -> State.UNAVAILABLE
        else -> State.READY
    }

    /**
     * Scans shared storage, adds and remembers ROM folders, installs prod.keys,
     * selects firmware and warns about version mismatches. [onProgress] runs on
     * the main dispatcher for each folder checked. [onRomFoldersSynced] runs on
     * the main dispatcher after new ROM folders were added.
     */
    suspend fun run(
        activity: FragmentActivity,
        onInstallFirmware: (File) -> Unit,
        onProgress: (visited: Int) -> Unit = {},
        isCancelled: () -> Boolean = { false },
        onRomFoldersSynced: () -> Unit = {}
    ): Result {
        val appContext = activity.applicationContext
        val scanResult = withContext(Dispatchers.IO) {
            runCatching {
                StorageAutoFinder.scan(
                    appContext,
                    onProgress = { visited, _ -> onProgress(visited) },
                    isCancelled = isCancelled
                )
            }.getOrNull()
        } ?: return Result.Cancelled
        if (scanResult.roots.isEmpty()) {
            return Result.Unavailable
        }

        if (scanResult.romFolders.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                StorageAutoFinder.rememberRomFolders(appContext, scanResult.romFolders)
            }
        }
        val romFoldersAdded = withContext(Dispatchers.IO) {
            runCatching { StorageAutoFinder.addRomFolders(scanResult) }.getOrDefault(0)
        }
        if (romFoldersAdded > 0) {
            onRomFoldersSynced()
        }

        val keysNeeded = withContext(Dispatchers.IO) { !NativeLibrary.areKeysPresent() }
        var keysInstalled = false
        var pickedKeys: File? = null
        if (keysNeeded && scanResult.keysCandidates.isNotEmpty()) {
            val chosenKeys = chooseCandidate(
                activity,
                R.string.kuro_choose_keys_title,
                scanResult.keysCandidates
            )
            pickedKeys = chosenKeys
            if (chosenKeys != null) {
                keysInstalled = withContext(Dispatchers.IO) {
                    StorageAutoFinder.installKeys(chosenKeys)
                }
                if (keysInstalled) {
                    withContext(Dispatchers.IO) {
                        StorageAutoFinder.rememberKeys(appContext, chosenKeys)
                    }
                }
            }
        }

        val firmwareNeeded = withContext(Dispatchers.IO) {
            !NativeLibrary.isFirmwareAvailable()
        }
        val firmwareFile = if (firmwareNeeded && scanResult.firmwareCandidates.isNotEmpty()) {
            chooseCandidate(
                activity,
                R.string.kuro_choose_firmware_title,
                scanResult.firmwareCandidates
            )
        } else {
            null
        }
        if (firmwareFile != null) {
            withContext(Dispatchers.IO) {
                StorageAutoFinder.rememberFirmware(appContext, firmwareFile)
            }
        }

        val keysFileForVersion = pickedKeys ?: withContext(Dispatchers.IO) {
            StorageAutoFinder.rememberedKeysFile(appContext)
        }
        // Compare with the firmware file name only: firmwareVersion()
        // reads the live system and crashes if no game is running.
        val firmwareFileForVersion = firmwareFile ?: withContext(Dispatchers.IO) {
            StorageAutoFinder.rememberedFirmwareFile(appContext)
        }
        val mismatch = StorageAutoFinder.versionMismatch(
            keysFileForVersion,
            firmwareFileForVersion
        )

        if (firmwareFile != null) {
            onInstallFirmware(firmwareFile)
        }

        return Result.Completed(
            romFoldersAdded = romFoldersAdded,
            keysInstalled = keysInstalled,
            firmwareFile = firmwareFile,
            versionMismatch = mismatch
        )
    }

    private suspend fun chooseCandidate(
        activity: FragmentActivity,
        @StringRes titleRes: Int,
        candidates: List<File>
    ): File? = if (candidates.size == 1) {
        candidates[0]
    } else {
        chooseAutoSearchCandidate(activity, titleRes, candidates)
    }

    fun summary(
        context: Context,
        result: Result.Completed,
        style: SummaryStyle
    ): String {
        val setup = style == SummaryStyle.SETUP
        val parts = mutableListOf<String>()
        if (result.keysInstalled) {
            parts.add(
                context.getString(
                    if (setup) {
                        R.string.kuro_setup_auto_found_keys
                    } else {
                        R.string.kuro_auto_search_found_keys
                    }
                )
            )
        }
        if (result.firmwareFile != null) {
            parts.add(
                context.getString(
                    if (setup) {
                        R.string.kuro_setup_auto_found_firmware
                    } else {
                        R.string.kuro_auto_search_found_firmware
                    }
                )
            )
        }
        if (result.romFoldersAdded > 0) {
            parts.add(
                context.getString(
                    if (setup) {
                        R.string.kuro_setup_auto_found_roms
                    } else {
                        R.string.kuro_auto_search_found_roms
                    },
                    result.romFoldersAdded
                )
            )
        }
        val summary = when {
            parts.isEmpty() -> context.getString(
                if (setup) {
                    R.string.kuro_setup_auto_found_none
                } else {
                    R.string.kuro_auto_search_nothing_found
                }
            )
            setup -> parts.joinToString(" ")
            else -> context.getString(R.string.kuro_auto_search_done, parts.joinToString(", "))
        }
        val mismatch = result.versionMismatch ?: return summary
        return summary + "\n" + context.getString(
            R.string.kuro_auto_search_keys_old,
            mismatch.first,
            mismatch.second
        )
    }
}
