package com.switchos.emulator

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.security.MessageDigest

class MainActivity : ComponentActivity() {
    private lateinit var sensorMgr: ControllerSensorManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sensorMgr = ControllerSensorManager(applicationContext)

        setContent {
            SwitchOsRoot(sensorMgr = sensorMgr)
        }
    }

    override fun onResume() {
        super.onResume()
        sensorMgr.start()
    }

    override fun onPause() {
        super.onPause()
        sensorMgr.stop()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (sensorMgr.handleKeyEvent(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (sensorMgr.handleKeyEvent(event)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (sensorMgr.handleMotionEvent(event)) return true
        return super.onGenericMotionEvent(event)
    }

    @Composable
    private fun SwitchOsRoot(sensorMgr: ControllerSensorManager) {
        var themeMode by remember { mutableStateOf(SwitchThemeMode.LIGHT) }
        var lang by remember { mutableStateOf(SwitchLanguage.ES) }
        var selectedIndex by remember { mutableIntStateOf(0) }
        var screen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }

        val library = remember {
            mutableStateListOf(
                RomLibraryItem(
                    id = "chip8-maze-1977",
                    title = "CHIP-8 Maze (1977)",
                    formatLabel = "CHIP-8 Executable",
                    extension = "CH8",
                    sha256Short = sha256Short(Chip8Builtin.MAZE_BYTES),
                    isExecutableChip8 = true,
                    romBytes = Chip8Builtin.MAZE_BYTES,
                    parseResult = null
                )
            )
        }

        val openRomLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                importRomUri(uri)?.let { newItem ->
                    library.add(0, newItem)
                    selectedIndex = 0
                    SwitchAudio.playSnap()
                }
            }
        }

        val palette = paletteFor(themeMode)

        when (val currentScreen = screen) {
            AppScreen.Home -> HomeScreen(
                palette = palette,
                lang = lang,
                library = library,
                selectedIndex = selectedIndex,
                sensorMgr = sensorMgr,
                onSelectIndex = { selectedIndex = it },
                onOpenItem = { item ->
                    screen = if (item.isExecutableChip8) AppScreen.PlayChip8(item)
                    else AppScreen.InspectRom(item)
                },
                onImportRom = { openRomLauncher.launch(arrayOf("*/*")) },
                onOpenControllers = { screen = AppScreen.Controllers },
                onOpenSettings = { screen = AppScreen.Settings }
            )

            is AppScreen.PlayChip8 -> Chip8PlayerScreen(
                palette = palette,
                item = currentScreen.item,
                sensorMgr = sensorMgr,
                onBack = { screen = AppScreen.Home }
            )

            is AppScreen.InspectRom -> RomInspectorScreen(
                palette = palette,
                item = currentScreen.item,
                onBack = { screen = AppScreen.Home }
            )

            AppScreen.Controllers -> ControllersScreen(
                palette = palette,
                sensorMgr = sensorMgr,
                onBack = { screen = AppScreen.Home }
            )

            AppScreen.Settings -> SettingsScreen(
                palette = palette,
                themeMode = themeMode,
                lang = lang,
                onSetTheme = { themeMode = it },
                onSetLang = { lang = it },
                onBack = { screen = AppScreen.Home }
            )
        }
    }

    private fun importRomUri(uri: Uri): RomLibraryItem? {
        var fileName = "rom.bin"
        var totalSize = 0L

        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                if (sizeIdx >= 0) totalSize = cursor.getLong(sizeIdx)
            }
        }

        val headerBytes = contentResolver.openInputStream(uri)?.use { stream ->
            val buf = ByteArray(16 * 1024)
            val read = stream.read(buf)
            if (read > 0) buf.copyOf(read) else ByteArray(0)
        } ?: return null

        if (totalSize <= 0L) totalSize = headerBytes.size.toLong()

        val parseResult = NativeBridge.nativeParseRomHeader(fileName, totalSize, headerBytes)
        val isChip8 = EmulatorCores.supports(parseResult.extension) && parseResult.validHeader
        val fullChip8Bytes = if (isChip8) {
            contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } else null

        val digestSource = fullChip8Bytes ?: headerBytes
        return RomLibraryItem(
            id = "rom-${System.currentTimeMillis()}",
            title = fileName.substringBeforeLast('.'),
            formatLabel = parseResult.formatLabel,
            extension = parseResult.extension,
            sha256Short = sha256Short(digestSource),
            isExecutableChip8 = isChip8 && fullChip8Bytes != null,
            romBytes = fullChip8Bytes,
            parseResult = parseResult
        )
    }

    private fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}
