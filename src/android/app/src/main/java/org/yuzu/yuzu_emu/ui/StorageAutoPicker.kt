// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.FragmentActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.yuzu.yuzu_emu.utils.StorageAutoFinder

/**
 * Shows a list of files found by the automatic search so the user can choose
 * which prod.keys or firmware to install. Returns null if the user cancels.
 */
internal suspend fun chooseAutoSearchCandidate(
    activity: FragmentActivity,
    @StringRes titleRes: Int,
    candidates: List<File>
): File? = suspendCancellableCoroutine { continuation ->
    var dialog: AlertDialog? = null
    var answered = false

    fun complete(choice: File?) {
        if (answered) {
            return
        }
        answered = true
        if (continuation.isActive) {
            continuation.resume(choice)
        }
    }

    val labels = candidates.map { StorageAutoFinder.candidateLabel(it) }.toTypedArray()
    dialog = MaterialAlertDialogBuilder(activity)
        .setTitle(titleRes)
        .setItems(labels) { _, which -> complete(candidates.getOrNull(which)) }
        .setNegativeButton(android.R.string.cancel) { _, _ -> complete(null) }
        .setOnCancelListener { complete(null) }
        .show()

    continuation.invokeOnCancellation {
        if (!answered) {
            answered = true
            dialog?.dismiss()
        }
    }
}
