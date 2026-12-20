// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

internal data class KuroGalleryImage(
    val uri: Uri,
    val name: String,
    val dateAdded: Long
)

internal fun loadKuroGalleryImages(context: Context): List<KuroGalleryImage> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        loadFromMediaStore(context)
    } else {
        loadFromAppFolder(context)
    }
}

private fun loadFromMediaStore(context: Context): List<KuroGalleryImage> {
    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_ADDED
    )
    val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
    val selectionArgs = arrayOf("${Environment.DIRECTORY_PICTURES}/Kuro/%")
    val sortOrder =
        "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"
    val images = mutableListOf<KuroGalleryImage>()
    runCatching {
        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(collection, id)
                val name = cursor.getString(nameColumn) ?: "Kuro_$id.png"
                images.add(KuroGalleryImage(uri, name, cursor.getLong(dateColumn)))
            }
        }
    }
    return images
}

private fun loadFromAppFolder(context: Context): List<KuroGalleryImage> {
    val directory = File(
        context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
        "Kuro"
    )
    return directory.listFiles { file ->
        file.isFile && file.name.startsWith("Kuro_") && file.extension.equals("png", true)
    }?.sortedByDescending { it.lastModified() }
        ?.map { file ->
            KuroGalleryImage(Uri.fromFile(file), file.name, file.lastModified() / 1000)
        }
        .orEmpty()
}
