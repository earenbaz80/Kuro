package com.switchos.emulator

/** Input snapshot for one frame. A core reads only the fields it understands. */
data class CoreInput(
    val buttons: Int = 0,
    val leftStickX: Float = 0f,
    val leftStickY: Float = 0f,
    val rightStickX: Float = 0f,
    val rightStickY: Float = 0f,
    val gyroX: Float = 0f,
    val gyroY: Float = 0f,
    val gyroZ: Float = 0f
)

/**
 * Catalog entry for one core, as reported by `switchos::availableCores()`.
 *
 * Native code owns this data. Kotlin does not keep a second copy: to add a core,
 * register it in `core_registry.cpp` and it shows up here after a rebuild.
 */
data class CoreDescriptor(
    val id: String,
    val displayName: String,
    val romExtensions: Array<String>,
    val frameWidth: Int,
    val frameHeight: Int,
    val hasSoftwareFrame: Boolean,
    val available: Boolean,
    val note: String
)

/**
 * Contract that every emulation core fulfils. This mirrors IEmulatorCore in C++.
 *
 * The Compose screens talk to this interface only. A new core, for example the
 * Switch core, needs its operations in Kotlin, but never changes the UI.
 */
interface EmulatorCore {
    val id: String
    val displayName: String

    /** File extensions this core runs, without the dot ("ch8"). */
    val romExtensions: List<String>

    /** Size of the software framebuffer, in pixels. */
    val frameWidth: Int
    val frameHeight: Int

    /** False while the core is a placeholder that cannot run anything. */
    val available: Boolean

    fun reset()

    fun loadRom(bytes: ByteArray): Boolean

    /** Runs one frame and returns the pixels, or null if there is no frame. */
    fun runFrame(cycles: Int, input: CoreInput): IntArray?

    /** Advances the frame timers. Returns true when a beep must play. */
    fun tickTimers(): Boolean

    fun saveState(): ByteArray?

    fun loadState(bytes: ByteArray): Boolean
}

/**
 * CHIP-8 glue. The name, size and formats come from native [CoreDescriptor];
 * the emulation loop runs in C++17 behind JNI.
 */
private class Chip8Core(private val descriptor: CoreDescriptor) : EmulatorCore {
    override val id = descriptor.id
    override val displayName = descriptor.displayName
    override val romExtensions = descriptor.romExtensions.toList()
    override val frameWidth = descriptor.frameWidth
    override val frameHeight = descriptor.frameHeight
    override val available = descriptor.available

    private val foreground = 0xFF19D3F3.toInt()
    private val background = 0xFF0A0F1A.toInt()

    override fun reset() = NativeBridge.nativeInitChip8()

    override fun loadRom(bytes: ByteArray): Boolean = NativeBridge.nativeLoadChip8Rom(bytes)

    override fun runFrame(cycles: Int, input: CoreInput): IntArray? =
        NativeBridge.nativeStepChip8(
            cycles = cycles,
            keyMask = input.buttons,
            fgColor = foreground,
            bgColor = background
        )

    override fun tickTimers(): Boolean = NativeBridge.nativeTickChip8Timers()

    override fun saveState(): ByteArray? = NativeBridge.nativeExportChip8State()

    override fun loadState(bytes: ByteArray): Boolean = NativeBridge.nativeImportChip8State(bytes)
}

/**
 * Reads the core catalog from native code and binds each entry to its Kotlin
 * operations. The list of cores is not written here.
 */
object EmulatorCores {
    /** Id that binds an entry to [Chip8Core]. The catalog itself is native. */
    private const val CHIP8_ID = "chip8"

    private val catalog: List<CoreDescriptor> by lazy {
        NativeBridge.nativeCoreList().toList()
    }

    private val cores: List<EmulatorCore> by lazy {
        catalog.mapNotNull { descriptor ->
            when (descriptor.id) {
                CHIP8_ID -> Chip8Core(descriptor)
                // A core registered in C++ without Kotlin glue stays listed but
                // is not runnable. Its descriptor keeps available = false there.
                else -> null
            }
        }
    }

    /** Every core the native side compiled in, including the unavailable ones. */
    fun catalog(): List<CoreDescriptor> = catalog

    /** Returns the available core that runs this extension, or null. */
    fun coreForExtension(extension: String): EmulatorCore? =
        cores.firstOrNull { core ->
            core.available && core.romExtensions.any { it.equals(extension, ignoreCase = true) }
        }

    fun supports(extension: String): Boolean = coreForExtension(extension) != null
}
