// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.SharedPreferences
import android.os.BatteryManager
import androidx.core.content.edit
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.switchos.switchui.SwitchGame
import org.yuzu.yuzu_emu.model.Game
import org.yuzu.yuzu_emu.utils.FileUtil
import org.yuzu.yuzu_emu.utils.GameMetadata
import java.io.File
import java.util.Locale

internal fun decodeGameIcon(path: String): ImageBitmap? {
    // Loose ExeFS (Switch 2) entries have no package icon: the Home shows its default one.
    val file = File(path)
    if (path.startsWith("/") && file.name.equals("main", ignoreCase = true) &&
        file.parentFile?.name.equals("exefs", ignoreCase = true)) return null
    return runCatching {
        val data = GameMetadata.getIcon(path)
        if (data.isEmpty()) return null
        BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
    }.getOrNull()
}


internal fun decodeSampledBitmap(path: String, maxDimension: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val opts = BitmapFactory.Options().apply {
        inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
    }
    return BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
}

internal fun computeInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    var sample = 1
    val maxDim = maxOf(width, height)
    while (maxDim / (sample * 2) >= maxDimension) {
        sample *= 2
    }
    return sample
}


internal fun Game.toSwitchGame(
    lastPlayed: Long,
    hasCustomSettings: Boolean = false
): SwitchGame = SwitchGame(
    id = path,
    title = title.ifEmpty { FileUtil.getFilename(android.net.Uri.parse(path)) },
    format = if (isLooseExeFS || path.endsWith(".nup", ignoreCase = true)) "NX2" else path.substringAfterLast('.', "").uppercase(Locale.getDefault()),
    titleId = programIdHex.takeIf { programId.isNotEmpty() },
    lastPlayed = lastPlayed,
    isHomebrew = isHomebrew,
    hasCustomSettings = hasCustomSettings
)


internal fun isPhoneCharging(context: Context): Boolean {
    val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val status = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
    return battery.isCharging ||
        status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
}

internal fun clearLegacyBatteryCache(prefs: android.content.SharedPreferences) {
    val legacyKeys = prefs.all.keys.filter {
        it.startsWith("controller_battery_") || it.startsWith("controller_battery_time_")
    }
    if (legacyKeys.isNotEmpty()) {
        prefs.edit {
            legacyKeys.forEach { remove(it) }
        }
    }
}

private fun kuroRootUri(): Uri =
    DocumentsContract.buildRootUri("com.android.externalstorage.documents", "primary")

internal fun kuroDocumentPickerIntent(mimeTypes: Array<String>): Intent =
    Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = if (mimeTypes.size == 1) mimeTypes[0] else "*/*"
        putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes)
        putExtra(DocumentsContract.EXTRA_INITIAL_URI, kuroRootUri())
    }

internal fun kuroFolderPickerIntent(): Intent =
    Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
        putExtra(DocumentsContract.EXTRA_INITIAL_URI, kuroRootUri())
    }
