package com.switchos.emulator

data class Pfs0EntryInfo(
    val name: String,
    val offset: Long,
    val size: Long
)

data class RomParseResult(
    val formatLabel: String,
    val extension: String,
    val validHeader: Boolean,
    val summary: String,
    val hexPreview: String,
    val pfs0Entries: Array<Pfs0EntryInfo>
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RomParseResult) return false
        return formatLabel == other.formatLabel &&
            extension == other.extension &&
            validHeader == other.validHeader &&
            summary == other.summary &&
            hexPreview == other.hexPreview &&
            pfs0Entries.contentEquals(other.pfs0Entries)
    }

    override fun hashCode(): Int {
        var result = formatLabel.hashCode()
        result = 31 * result + extension.hashCode()
        result = 31 * result + validHeader.hashCode()
        result = 31 * result + summary.hashCode()
        result = 31 * result + hexPreview.hashCode()
        result = 31 * result + pfs0Entries.contentHashCode()
        return result
    }
}

object NativeBridge {
    init {
        System.loadLibrary("switchos_native")
    }

    /** Catalog of compiled cores. The data comes from switchos::availableCores(). */
    external fun nativeCoreList(): Array<CoreDescriptor>

    external fun nativeInitChip8()
    external fun nativeLoadChip8Rom(romBytes: ByteArray): Boolean
    external fun nativeStepChip8(
        cycles: Int,
        keyMask: Int,
        fgColor: Int,
        bgColor: Int
    ): IntArray?

    external fun nativeTickChip8Timers(): Boolean
    external fun nativeExportChip8State(): ByteArray?
    external fun nativeImportChip8State(stateBytes: ByteArray): Boolean

    external fun nativeParseRomHeader(
        fileName: String,
        totalFileSize: Long,
        headerBytes: ByteArray
    ): RomParseResult
}
