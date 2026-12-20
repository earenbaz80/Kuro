// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.utils

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StorageAutoRulesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val extensions = setOf("nsp", "xci")

    private fun file(path: String, bytes: Int = 16): File {
        val result = File(temp.root, path)
        result.parentFile?.mkdirs()
        result.writeBytes(ByteArray(bytes))
        return result
    }

    private fun zip(path: String, entries: List<String>): File {
        val result = File(temp.root, path)
        result.parentFile?.mkdirs()
        ZipOutputStream(result.outputStream().buffered()).use { zip ->
            entries.forEach { name ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(ByteArray(8))
                zip.closeEntry()
            }
        }
        return result
    }

    @Test
    fun keysFileNameIgnoresCase() {
        assertTrue(StorageAutoRules.isKeysFileName("prod.keys"))
        assertTrue(StorageAutoRules.isKeysFileName("PROD.KEYS"))
        assertFalse(StorageAutoRules.isKeysFileName("prod.keys.bak"))
    }

    @Test
    fun firmwareZipWithRegisteredFolderIsDetected() {
        val archive = zip("any.zip", listOf("Contents/registered/00.nca"))
        assertTrue(StorageAutoRules.looksLikeFirmwareZip(archive, false))
    }

    @Test
    fun firmwareZipWithManyNcaIsDetectedWithoutName() {
        val entries = (1..20).map { "dir/$it.nca" }
        val archive = zip("any.zip", entries)
        assertTrue(StorageAutoRules.looksLikeFirmwareZip(archive, false))
    }

    @Test
    fun namedFirmwareZipNeedsOneNca() {
        val archive = zip("firmware.zip", listOf("dir/00.nca"))
        assertTrue(StorageAutoRules.looksLikeFirmwareZip(archive, true))
        val plain = zip("firmware-plain.zip", listOf("readme.txt"))
        assertFalse(StorageAutoRules.looksLikeFirmwareZip(plain, true))
    }

    @Test
    fun findFirmwareZipsSkipsSmallUnnamedZipsAndBrokenFiles() {
        val other = zip("random.zip", listOf("readme.txt"))
        val broken = file("broken.zip", 8)
        val firmware = zip("Firmware.23.5.0.zip", listOf("a.nca"))
        val matches = StorageAutoRules.findFirmwareZips(listOf(other, broken, firmware))
        assertEquals(listOf(firmware), matches)
    }

    @Test
    fun romFoldersCollapseNestedSubfolders() {
        val parent = File(temp.root, "roms/switch").apply { mkdirs() }
        val nested = File(parent, "a/b/c/d").apply { mkdirs() }
        val deep = File(parent, "a/b/c/d/e/f").apply { mkdirs() }
        val selected = StorageAutoRules.selectRomFolders(listOf(deep, nested, parent))
        assertTrue(selected.contains(parent))
        assertFalse(selected.contains(nested))
        assertTrue(selected.contains(deep))
    }

    @Test
    fun romFoldersCapAtFifty() {
        val dirs = (1..60).map { File(temp.root, "r$it") }
        assertEquals(StorageAutoRules.MAX_ROM_FOLDERS, StorageAutoRules.selectRomFolders(dirs).size)
    }

    @Test
    fun keysSortedNewestFirstAndCapped() {
        val old = file("a/prod.keys").apply { setLastModified(1000) }
        val recent = file("b/c/prod.keys").apply { setLastModified(2000) }
        assertEquals(listOf(recent, old), StorageAutoRules.sortKeysCandidates(listOf(old, recent)))
        val many = (1..25).map { file("k$it/prod.keys") }
        assertEquals(
            StorageAutoRules.MAX_CANDIDATES,
            StorageAutoRules.sortKeysCandidates(many).size
        )
    }

    @Test
    fun versionExtractionAndComparison() {
        assertEquals(
            "23.5.0",
            StorageAutoRules.extractVersion("/storage/emulated/0/NS/Keys-23.5.0/prod.keys")
        )
        assertNull(StorageAutoRules.extractVersion("/storage/emulated/0/prod.keys"))
        assertEquals("23.5.0", StorageAutoRules.extractVersion("Firmware.23.5.0.zip"))
        assertTrue(StorageAutoRules.isVersionOlder("22.1.0", "23.5.0"))
        assertFalse(StorageAutoRules.isVersionOlder("23.5.0", "23.5.0"))
        assertFalse(StorageAutoRules.isVersionOlder("24.0.0", "23.5.0"))
        assertTrue(StorageAutoRules.isVersionOlder("23.5", "23.5.1"))
    }

    @Test
    fun mismatchDetectedFromKeysFolderAndFirmwareFile() {
        val keys = file("Keys-23.5.0/prod.keys")
        val firmware = file("Firmware.24.0.0.zip")
        assertEquals(
            "23.5.0" to "24.0.0",
            StorageAutoRules.versionMismatch(keys, firmware)
        )
        assertNull(StorageAutoRules.versionMismatch(keys, file("Firmware.23.5.0.zip")))
        assertNull(StorageAutoRules.versionMismatch(keys, null))
        val unversioned = file("stuff/prod.keys")
        assertNull(StorageAutoRules.versionMismatch(unversioned, firmware))
        // Numbers earlier in the absolute path must not be taken as the version.
        assertEquals(
            "23.5.0",
            StorageAutoRules.keysVersion(File("/storage/1.2.3/Keys-23.5.0/prod.keys"))
        )
        assertNull(StorageAutoRules.keysVersion(File("/storage/1.2.3/keys/prod.keys")))
    }

    @Test
    fun scanTreeFindsKeysFirmwareAndRoms() {
        val root = File(temp.root, "storage").apply { mkdirs() }
        val keys = file("storage/NS/Keys-23.5.0/prod.keys")
        val firmware = zip("storage/NS/Firmware.23.5.0.zip", listOf("Contents/registered/00.nca"))
        val rom = file("storage/NS/roms/Mario.nsp")
        file("storage/.hidden/secret/prod.keys")
        file("storage/Android/data/other/prod.keys")
        file("storage/downloads/notes.zip", 64)

        val result = StorageAutoRules.scanTree(listOf(root), extensions)

        assertNotNull(result)
        result!!
        assertEquals(listOf(keys), result.keysCandidates)
        assertEquals(listOf(firmware), result.firmwareCandidates)
        assertEquals(listOf(File(rom.parent!!).absolutePath), result.romFolders.map { it.absolutePath })
    }

    @Test
    fun scanTreeReportsProgressAndCanBeCancelled() {
        val root = File(temp.root, "s").apply { mkdirs() }
        (1..15).forEach { File(root, "d$it").mkdirs() }

        var progressCalls = 0
        var lastVisited = 0
        val result = StorageAutoRules.scanTree(
            roots = listOf(root),
            extensions = extensions,
            onProgress = { visited, _ ->
                progressCalls++
                lastVisited = visited
            }
        )
        assertNotNull(result)
        assertTrue(progressCalls >= 2)
        assertTrue(lastVisited >= 10)

        var checks = 0
        val cancelled = StorageAutoRules.scanTree(
            roots = listOf(root),
            extensions = extensions,
            isCancelled = {
                checks++
                checks > 1
            }
        )
        assertNull(cancelled)
        assertTrue(checks >= 2)
    }

    @Test
    fun quickScanSkipsFullTraversalWhenRememberedFilesExist() {
        val root = File(temp.root, "storage")
        val keys = file("storage/remembered/prod.keys")
        val firmware = zip("storage/remembered/Firmware.23.5.0.zip", listOf("Contents/registered/a.nca"))
        val roms = File(root, "remembered/roms").apply { mkdirs() }
        File(roms, "game.xci").writeBytes(ByteArray(8))
        file("storage/other/prod.keys")
        val remembered = StorageAutoRules.RememberedLocations(
            keys = listOf(keys.absolutePath),
            firmware = listOf(firmware.absolutePath),
            romFolders = listOf(roms.absolutePath)
        )

        val quick = StorageAutoRules.scanTree(listOf(root), extensions, remembered)
        assertNotNull(quick)
        quick!!
        assertEquals(listOf(keys), quick.keysCandidates)
        assertEquals(listOf(firmware), quick.firmwareCandidates)
        assertEquals(listOf(roms), quick.romFolders)

        // If one remembered item is gone, the full scan runs again.
        firmware.delete()
        val full = StorageAutoRules.scanTree(listOf(root), extensions, remembered)
        assertNotNull(full)
        full!!
        assertEquals(2, full.keysCandidates.size)
        assertTrue(full.firmwareCandidates.isEmpty())
    }
}
