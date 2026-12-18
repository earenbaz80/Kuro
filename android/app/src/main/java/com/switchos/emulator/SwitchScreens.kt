package com.switchos.emulator

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AppScreen {
    data object Home : AppScreen
    data class PlayChip8(val item: RomLibraryItem) : AppScreen
    data class InspectRom(val item: RomLibraryItem) : AppScreen
    data object Controllers : AppScreen
    data object Settings : AppScreen
}

@Composable
fun SwitchHeaderBar(
    palette: SwitchPalette,
    sensorMgr: ControllerSensorManager
) {
    var timeText by remember { mutableStateOf("00:00") }
    var batteryPct by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            timeText = fmt.format(Date())
            val (pct, chg) = sensorMgr.readBatteryInfo()
            batteryPct = pct
            charging = chg
            online = sensorMgr.isNetworkOnline()
            delay(5000)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(palette.surface)
                .border(1.dp, palette.border, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0284C7)),
                contentAlignment = Alignment.Center
            ) {
                Text("J", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Text(
                text = "SwitchOS NDK",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = timeText,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Icon(
                imageVector = if (online) Icons.Default.Wifi else Icons.Default.WifiOff,
                contentDescription = null,
                tint = if (online) palette.textPrimary else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            if (batteryPct >= 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$batteryPct%",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = null,
                        tint = if (charging) Color(0xFF10B981) else palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    palette: SwitchPalette,
    lang: SwitchLanguage,
    library: List<RomLibraryItem>,
    selectedIndex: Int,
    sensorMgr: ControllerSensorManager,
    onSelectIndex: (Int) -> Unit,
    onOpenItem: (RomLibraryItem) -> Unit,
    onImportRom: () -> Unit,
    onOpenControllers: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        SwitchHeaderBar(palette = palette, sensorMgr = sensorMgr)

        val current = library.getOrNull(selectedIndex)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center
        ) {
            if (current != null) {
                Text(
                    text = current.title,
                    color = palette.selectionCyan,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
                Text(
                    text = "${current.formatLabel} · ${current.extension}" +
                        if (current.sha256Short.isNotEmpty()) " · SHA-256 ${current.sha256Short}" else "",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(library) { idx, item ->
                    val isSelected = idx == selectedIndex
                    Column(
                        modifier = Modifier
                            .width(168.dp)
                            .shadow(if (isSelected) 12.dp else 4.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) palette.selectionCyan else palette.border,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (isSelected) {
                                    SwitchAudio.playSnap()
                                    onOpenItem(item)
                                } else {
                                    SwitchAudio.playClick()
                                    onSelectIndex(idx)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                                .background(
                                    if (item.extension == "NSP") Color(0xFFB91C1C)
                                    else if (item.isExecutableChip8) Color(0xFF0E7490)
                                    else Color(0xFF334155)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (item.isExecutableChip8) Icons.Default.Memory else Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = item.title,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (item.isExecutableChip8) "CPU C++17" else item.extension,
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Bottom Console Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DockActionButton(
                    palette = palette,
                    icon = Icons.Default.UploadFile,
                    label = if (lang == SwitchLanguage.ES) "Cargar .NSP / ROM" else "Load .NSP / ROM",
                    accent = palette.accentRed,
                    onClick = {
                        SwitchAudio.playClick()
                        onImportRom()
                    }
                )
                DockActionButton(
                    palette = palette,
                    icon = Icons.Default.Gamepad,
                    label = if (lang == SwitchLanguage.ES)
                        "Mandos (${sensorMgr.connectedControllers.size})"
                    else "Controllers (${sensorMgr.connectedControllers.size})",
                    accent = palette.selectionCyan,
                    onClick = {
                        SwitchAudio.playClick()
                        onOpenControllers()
                    }
                )
                DockActionButton(
                    palette = palette,
                    icon = Icons.Default.Settings,
                    label = if (lang == SwitchLanguage.ES) "Ajustes" else "Settings",
                    accent = palette.textPrimary,
                    onClick = {
                        SwitchAudio.playClick()
                        onOpenSettings()
                    }
                )
            }

            if (current != null) {
                Button(
                    onClick = {
                        SwitchAudio.playSnap()
                        onOpenItem(current)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.shadow(6.dp, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (current.isExecutableChip8)
                            (if (lang == SwitchLanguage.ES) "Iniciar C++" else "Launch C++")
                        else (if (lang == SwitchLanguage.ES) "Inspeccionar" else "Inspect"),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DockActionButton(
    palette: SwitchPalette,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .shadow(6.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(label, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
fun Chip8PlayerScreen(
    palette: SwitchPalette,
    item: RomLibraryItem,
    sensorMgr: ControllerSensorManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val saveFile = remember(item.id) { File(context.filesDir, "${item.id}.c8sav") }

    var touchMask by remember { mutableIntStateOf(0) }
    var gyroEnabled by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val bitmap = remember {
        Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
    }
    var frameCounter by remember { mutableIntStateOf(0) }

    val core = remember(item.id) { EmulatorCores.coreForExtension(item.extension) }

    DisposableEffect(item.id) {
        core?.reset()
        item.romBytes?.let { core?.loadRom(it) }
        onDispose { }
    }

    LaunchedEffect(item.id) {
        while (true) {
            val gyroMask = if (gyroEnabled && sensorMgr.gyroActive) {
                var m = 0
                if (sensorMgr.gyroY < -0.55f) m = m or (1 shl 4)
                if (sensorMgr.gyroY > 0.55f) m = m or (1 shl 6)
                if (sensorMgr.gyroX < -0.55f) m = m or (1 shl 2)
                if (sensorMgr.gyroX > 0.55f) m = m or (1 shl 8)
                m
            } else 0

            val combinedMask = touchMask or sensorMgr.hardwareKeyMask or gyroMask
            val pixels = core?.runFrame(cycles = 10, input = CoreInput(buttons = combinedMask))
            if (pixels != null && pixels.size == 64 * 32) {
                bitmap.setPixels(pixels, 0, 64, 0, 0, 64, 32)
            }
            if (core?.tickTimers() == true) {
                SwitchAudio.playChip8Beep()
            }
            frameCounter++
            delay(16L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF111827))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = {
                        SwitchAudio.playClick()
                        onBack()
                    },
                    modifier = Modifier
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color(0xFF1E293B))
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                }
                Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        gyroEnabled = !gyroEnabled
                        if (gyroEnabled) sensorMgr.calibrateGyro()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (gyroEnabled) palette.selectionCyan else Color(0xFF334155)
                    )
                ) {
                    Text(
                        if (gyroEnabled) "Giro ON" else "Giro OFF",
                        color = if (gyroEnabled) Color.Black else Color.White,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = {
                        val bytes = core?.saveState()
                        if (bytes != null) {
                            saveFile.writeBytes(bytes)
                            SwitchAudio.playSnap()
                            statusBanner = "Estado guardado en ${saveFile.name}"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Guardar", fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        if (saveFile.exists() && core?.loadState(saveFile.readBytes()) == true) {
                            SwitchAudio.playSnap()
                            statusBanner = "Estado cargado correctamente"
                        } else {
                            statusBanner = "No hay estado guardado"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("Cargar", fontSize = 12.sp)
                }
            }
        }

        statusBanner?.let {
            Text(it, color = palette.selectionCyan, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live C++ 64x32 framebuffer
            Box(
                modifier = Modifier
                    .weight(1.4f)
                    .fillMaxHeight()
                    .shadow(10.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A0F1A))
                    .border(2.dp, Color(0xFF334155), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Reference frameCounter so Compose redraws every frame
                if (frameCounter >= 0) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f)
                    )
                }
            }

            // Touch Keypad for CHIP-8
            val keys = listOf(0x1, 0x2, 0x3, 0xC, 0x4, 0x5, 0x6, 0xD, 0x7, 0x8, 0x9, 0xE, 0xA, 0x0, 0xB, 0xF)
            Column(
                modifier = Modifier.weight(0.6f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                keys.chunked(4).forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowKeys.forEach { k ->
                            val isDown = ((touchMask or sensorMgr.hardwareKeyMask) and (1 shl k)) != 0
                            Surface(
                                color = if (isDown) palette.selectionCyan else Color(0xFF1E293B),
                                shape = RoundedCornerShape(8.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clickable {
                                        touchMask = touchMask xor (1 shl k)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = k.toString(16).uppercase(),
                                        color = if (isDown) Color.Black else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RomInspectorScreen(
    palette: SwitchPalette,
    item: RomLibraryItem,
    onBack: () -> Unit
) {
    val parsed = item.parseResult
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(
                onClick = {
                    SwitchAudio.playClick()
                    onBack()
                },
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = palette.textPrimary)
            }
            Column {
                Text(item.title, color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text(parsed?.formatLabel ?: item.formatLabel, color = palette.textSecondary, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (parsed != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(4.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = if (parsed.validHeader) "Cabecera verificada por C++17" else "Formato sin firma estandar",
                            color = if (parsed.validHeader) Color(0xFF059669) else Color(0xFFD97706),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(parsed.summary, color = palette.textPrimary, fontSize = 13.sp)
                        if (item.sha256Short.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("SHA-256: ${item.sha256Short}", color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }

                if (parsed.pfs0Entries.isNotEmpty()) {
                    item {
                        Text(
                            "Entradas PFS0 (.nsp) analizadas en C++ (${parsed.pfs0Entries.size})",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    itemsIndexed(parsed.pfs0Entries) { _, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surface)
                                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(entry.name, color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("${entry.size} bytes", color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(4.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceAlt)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text("Primeros 64 bytes (Hexadecimal)", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(parsed.hexPreview, color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ControllersScreen(
    palette: SwitchPalette,
    sensorMgr: ControllerSensorManager,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(
                onClick = {
                    SwitchAudio.playClick()
                    onBack()
                },
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = palette.textPrimary)
            }
            Text("Mandos Bluetooth y Giroscopio (Android API)", color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        }

        Spacer(Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .shadow(4.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(16.dp)
            ) {
                Text("Mandos InputDevice conectados (${sensorMgr.connectedControllers.size})", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (sensorMgr.connectedControllers.isEmpty()) {
                    Text(
                        "Ningun mando Bluetooth o USB detectado. Empareja un Joy-Con, Pro Controller o mando generico en Bluetooth de Android.",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    sensorMgr.connectedControllers.forEach { ctrl ->
                        Text(
                            "• ${ctrl.name} (VID 0x${ctrl.vendorId.toString(16)} / PID 0x${ctrl.productId.toString(16)})",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
                if (sensorMgr.lastButtonLabel.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Ultimo boton: ${sensorMgr.lastButtonLabel}", color = palette.selectionCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { sensorMgr.vibrateTest() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                ) {
                    Text("Probar vibracion", color = Color.White, fontSize = 12.sp)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .shadow(4.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(16.dp)
            ) {
                Text("Giroscopio Hardware (SensorManager)", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (!sensorMgr.hasGyroHardware) {
                    Text("Este dispositivo no reporta sensor TYPE_GYROSCOPE.", color = palette.textSecondary, fontSize = 12.sp)
                } else {
                    Text("Eje X: ${"%.3f".format(sensorMgr.gyroX)} rad/s", color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    Text("Eje Y: ${"%.3f".format(sensorMgr.gyroY)} rad/s", color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    Text("Eje Z: ${"%.3f".format(sensorMgr.gyroZ)} rad/s", color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        SwitchAudio.playSnap()
                        sensorMgr.calibrateGyro()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.selectionCyan)
                ) {
                    Text("Calibrar a cero", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    palette: SwitchPalette,
    themeMode: SwitchThemeMode,
    lang: SwitchLanguage,
    onSetTheme: (SwitchThemeMode) -> Unit,
    onSetLang: (SwitchLanguage) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var audioOn by remember { mutableStateOf(SwitchAudio.enabled) }
    var saveDeletedMsg by remember { mutableStateOf<String?>(null) }
    // Catalog published by native code through availableCores().
    val cores = remember { EmulatorCores.catalog() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(
                onClick = {
                    SwitchAudio.playClick()
                    onBack()
                },
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = palette.textPrimary)
            }
            Text(
                if (lang == SwitchLanguage.ES) "Configuracion del sistema" else "System Settings",
                color = palette.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp
            )
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    SwitchAudio.playSnap()
                    onSetTheme(SwitchThemeMode.LIGHT)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (themeMode == SwitchThemeMode.LIGHT) palette.selectionCyan else palette.surface
                )
            ) {
                Text(
                    if (lang == SwitchLanguage.ES) "Blanco sencillo" else "Basic White",
                    color = if (themeMode == SwitchThemeMode.LIGHT) Color.Black else palette.textPrimary
                )
            }
            Button(
                onClick = {
                    SwitchAudio.playSnap()
                    onSetTheme(SwitchThemeMode.DARK)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (themeMode == SwitchThemeMode.DARK) palette.selectionCyan else palette.surface
                )
            ) {
                Text(
                    if (lang == SwitchLanguage.ES) "Negro sencillo" else "Basic Black",
                    color = if (themeMode == SwitchThemeMode.DARK) Color.Black else palette.textPrimary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text("Audio PCM (AudioTrack)", color = palette.textPrimary, fontWeight = FontWeight.Bold)
            Switch(
                checked = audioOn,
                onCheckedChange = {
                    audioOn = it
                    SwitchAudio.enabled = it
                    if (it) SwitchAudio.playClick()
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onSetLang(SwitchLanguage.ES) }) { Text("Espanol") }
            Button(onClick = { onSetLang(SwitchLanguage.EN) }) { Text("English") }
            Button(
                onClick = {
                    val deleted = context.filesDir.listFiles { f -> f.name.endsWith(".c8sav") }?.count { it.delete() } ?: 0
                    saveDeletedMsg = "Estados eliminados: $deleted"
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
            ) {
                Text("Borrar estados .c8sav", color = Color.White)
            }
        }

        saveDeletedMsg?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = palette.selectionCyan, fontSize = 12.sp)
        }

        Spacer(Modifier.height(18.dp))

        Text(
            if (lang == SwitchLanguage.ES) "Núcleos de emulación (C++)" else "Emulation cores (C++)",
            color = palette.textSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(6.dp))

        if (cores.isEmpty()) {
            Text(
                if (lang == SwitchLanguage.ES) "Ningún núcleo registrado" else "No cores registered",
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }

        cores.forEach { core ->
            val formats = if (core.romExtensions.isEmpty()) {
                "-"
            } else {
                core.romExtensions.joinToString(", ") { it.uppercase() }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(core.displayName, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                    Text(
                        if (lang == SwitchLanguage.ES) "Formatos: $formats" else "Formats: $formats",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Text(
                    when {
                        core.available && lang == SwitchLanguage.ES -> "Disponible"
                        core.available -> "Available"
                        lang == SwitchLanguage.ES -> "No disponible"
                        else -> "Not available"
                    },
                    color = if (core.available) palette.selectionCyan else palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
