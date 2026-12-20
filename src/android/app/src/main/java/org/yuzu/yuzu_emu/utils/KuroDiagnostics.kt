// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.yuzu.yuzu_emu.NativeLibrary

/**
 * Builds a ZIP with app version, device and GPU information, configuration and
 * logs so a user can share it to report a problem. It never includes keys,
 * firmware, games or save data.
 */
object KuroDiagnostics {
    private const val MAX_LOG_BYTES = 4 * 1024 * 1024

    fun writeZip(context: Context, uri: Uri): Boolean {
        return runCatching {
            val stream = context.contentResolver.openOutputStream(uri) ?: return false
            ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                addText(zip, "info/diagnostics.txt", buildDeviceInfo(context))
                val userDirectory = userDirectory(context)
                val files = buildList {
                    add(userDirectory.resolve("config/config.ini") to "config/config.ini")
                    add(userDirectory.resolve("log/kuro_log.txt") to "logs/kuro_log.txt")
                    add(userDirectory.resolve("log/eden_log.txt") to "logs/eden_log.txt")
                    add(userDirectory.resolve("log/kuro_log.txt.old.txt") to "logs/kuro_log.txt.old.txt")
                    add(userDirectory.resolve("log/eden_log.txt.old.txt") to "logs/eden_log.txt.old.txt")
                    add(File(context.filesDir, "kuro_crash.log") to "logs/kuro_crash.log")
                    add(File(userDirectory, "kuro_crash.log") to "logs/kuro_crash.log")
                }
                val addedEntries = HashSet<String>()
                files.forEach { (source, entryName) ->
                    if (source.isFile && addedEntries.add(entryName)) {
                        addFile(zip, entryName, source)
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun userDirectory(context: Context): File {
        val path = runCatching { DirectoryInitialization.userDirectory }.getOrNull()
            ?: context.getExternalFilesDir(null)?.absolutePath
            ?: context.filesDir.absolutePath
        return File(path)
    }

    private fun File.resolve(relative: String): File = File(this, relative)

    private fun addText(zip: ZipOutputStream, entryName: String, text: String) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun addFile(zip: ZipOutputStream, entryName: String, source: File) {
        val length = source.length()
        zip.putNextEntry(ZipEntry(entryName))
        source.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var written = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) {
                    break
                }
                val remaining = MAX_LOG_BYTES - written
                if (remaining <= 0) {
                    break
                }
                val toWrite = minOf(read.toLong(), remaining).toInt()
                zip.write(buffer, 0, toWrite)
                written += toWrite
            }
            if (length > MAX_LOG_BYTES) {
                zip.write("\n[truncated by Kuro diagnostics]\n".toByteArray(Charsets.UTF_8))
            }
        }
        zip.closeEntry()
    }

    private fun buildDeviceInfo(context: Context): String {
        val lines = mutableListOf<String>()
        fun add(label: String, value: String?) {
            lines.add("$label: ${value?.takeIf { it.isNotBlank() } ?: "N/A"}")
        }

        val versionName = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
        val buildVersion = runCatching { NativeLibrary.getBuildVersion() }.getOrNull()
        add("App version", versionName)
        add("Build version", buildVersion)
        add("Android", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        add("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
        add("ABIs", Build.SUPPORTED_ABIS.joinToString(", "))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add("SoC", "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}")
        }
        add("CPU", runCatching { NativeLibrary.getCpuSummary() }.getOrNull())
        // Only call getters that are safe before an emulation session starts.
        // getGpuDriver() and firmwareVersion() read the live system and crash
        // with SIGSEGV when no game is running.
        add("GPU model", runCatching { NativeLibrary.getGpuModel() }.getOrNull())
        add(
            "Vulkan driver",
            runCatching { NativeLibrary.getVulkanDriverVersion() }.getOrNull()
        )
        add("Vulkan API", runCatching { NativeLibrary.getVulkanApiVersion() }.getOrNull())
        add("Firmware available", runCatching { NativeLibrary.isFirmwareAvailable() }.getOrNull()?.toString())
        add("Keys present", runCatching { NativeLibrary.areKeysPresent() }.getOrNull()?.toString())
        return lines.joinToString("\n") + "\n"
    }
}
