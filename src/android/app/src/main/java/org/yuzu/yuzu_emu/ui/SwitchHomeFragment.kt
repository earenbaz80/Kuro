// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.hardware.BatteryState
import android.hardware.input.InputManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.Settings as AndroidSettings
import android.view.InputDevice
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.switchos.switchui.SwitchController
import com.switchos.switchui.SwitchControllerKind
import com.switchos.switchui.SwitchGame
import com.switchos.switchui.SwitchLanguage
import com.switchos.switchui.SwitchLibraryFilter
import com.switchos.switchui.SwitchSortOrder
import com.switchos.switchui.SwitchSettingsAction
import com.switchos.switchui.SwitchSettingsGroup
import com.switchos.switchui.SwitchStatus
import com.switchos.switchui.SwitchSystemInfo
import com.switchos.switchui.SwitchThemeMode
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.switchos.switchui.SwitchUiHost
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.yuzu.yuzu_emu.HomeNavigationDirections
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.features.DocumentProvider
import org.yuzu.yuzu_emu.features.settings.model.BooleanSetting
import org.yuzu.yuzu_emu.features.settings.model.IntSetting
import org.yuzu.yuzu_emu.features.settings.model.Settings
import org.yuzu.yuzu_emu.features.settings.ui.SettingsSubscreen
import org.yuzu.yuzu_emu.overlay.OverlayColorActivity
import org.yuzu.yuzu_emu.fragments.MessageDialogFragment
import org.yuzu.yuzu_emu.fragments.ProgressDialogFragment
import org.yuzu.yuzu_emu.fragments.SystemInfoDialogFragment
import org.yuzu.yuzu_emu.model.Game
import org.yuzu.yuzu_emu.model.GamesViewModel
import org.yuzu.yuzu_emu.ui.main.MainActivity
import org.yuzu.yuzu_emu.utils.BluetoothConnectPermission
import org.yuzu.yuzu_emu.utils.DirectoryInitialization
import org.yuzu.yuzu_emu.utils.FileUtil
import org.yuzu.yuzu_emu.utils.GameHelper
import org.yuzu.yuzu_emu.utils.GameMetadata
import org.yuzu.yuzu_emu.utils.GpuDriverHelper
import org.yuzu.yuzu_emu.utils.Log
import org.yuzu.yuzu_emu.utils.NativeConfig
import org.yuzu.yuzu_emu.utils.PathUtil
import org.yuzu.yuzu_emu.utils.StorageAutoFinder
import org.yuzu.yuzu_emu.utils.StorageAutoFlow

private sealed interface IconCacheEntry
private class LoadedIcon(val image: ImageBitmap) : IconCacheEntry
private object MissingIcon : IconCacheEntry

private data class SetupCheckSummary(
    val fileAccess: Boolean,
    val dataFolderReady: Boolean,
    val dataFolderPath: String,
    val gameFolders: Int
)

/**
 * Our Home Menu in place of the old games screen. The navigation graph still uses the
 * `gamesFragment` id, so Back, Settings and the folder picker keep working as before.
 *
 * The emulation is untouched: a game starts with [Game.launchIntent], the same intent
 * the original game adapter uses.
 */
class SwitchHomeFragment : Fragment() {

    private val gamesViewModel: GamesViewModel by activityViewModels()

    // The app stores the last played time in the default preferences. We bump this on
    // resume so the list re-sorts after a game closes.
    private var resumeTick by mutableIntStateOf(0)
    private var closeSettingsKey by mutableIntStateOf(0)

    private val bluetoothConnectPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val autoFilesPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            resumeTick++
        }

    private val autoReadPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            resumeTick++
        }

    // Decoded game icons, kept in a size-bounded cache across recompositions and resumes.
    private val iconCache = object : LruCache<String, IconCacheEntry>(ICON_CACHE_MAX_BYTES) {
        override fun sizeOf(key: String, value: IconCacheEntry): Int = when (value) {
            is LoadedIcon -> value.image.asAndroidBitmap().allocationByteCount.coerceAtLeast(1)
            MissingIcon -> 1
        }
    }
    private val avatarLock = Any()
    private var avatarCacheKey: String? = null
    private var avatarCacheImage: ImageBitmap? = null
    private val backgroundLock = Any()
    private var backgroundCacheKey: String? = null
    private var backgroundCacheImage: ImageBitmap? = null

    // Last real controller charge seen while not charging. Joy-Cons report Full
    // as soon as they charge, so this keeps their level visible meanwhile.
    private val lastControllerBattery = mutableMapOf<String, Int>()

    private var homeVideo: VideoView? = null
    private var videoPaused = false

    private var bgModeState by mutableStateOf(BG_VIDEO)
    private var bgImageState by mutableStateOf<String?>(null)
    private var bgVideoState by mutableStateOf(BG_VIDEO_AURORA)
    private var coverModeState by mutableStateOf(COVER_NORMAL)

    override fun onResume() {
        super.onResume()
        YuzuApplication.syncKuroPrefsFromNative(requireContext())
        resumeTick++
        if (videoPaused) {
            videoPaused = false
            homeVideo?.start()
        }
    }

    override fun onPause() {
        super.onPause()
        if (homeVideo?.isPlaying == true) {
            homeVideo?.pause()
            videoPaused = true
        }
    }

    override fun onDestroyView() {
        homeVideo = null
        super.onDestroyView()
    }

    private val getGamesDirectory =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null) {
                (requireActivity() as MainActivity).processGamesDir(uri, true)
            }
        }

    private val getExeFSFolder =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                launchExeFSFolder(uri)
            }
        }

    // The dock's Add games button asks what to add: a games folder or a loose ExeFS folder.
    private fun showAddGamesMenu() {
        val options = arrayOf(
            getString(R.string.add_games),
            getString(R.string.launch_exefs_folder)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.add_games)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> getGamesDirectory.launch(kuroFolderPickerIntent())
                    1 -> getExeFSFolder.launch(null)
                }
            }
            .show()
    }

    // Loose ExeFS titles (Switch 2) are loaded from exefs/main and need its sibling files, which
    // content URIs can't reach, so they launch through the real path with all files access.
    private fun launchExeFSFolder(uri: Uri) {
        if (!GameHelper.hasAllFilesAccess()) {
            Toast.makeText(
                requireContext(),
                R.string.exefs_folder_needs_permission,
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
            intent.data = "package:${requireContext().packageName}".toUri()
            startActivity(intent)
            return
        }

        val path = PathUtil.getPathFromUri(uri)
        if (path == null) {
            Toast.makeText(requireContext(), R.string.exefs_folder_bad_path, Toast.LENGTH_LONG)
                .show()
            return
        }

        val folder = File(path)
        val games = GameHelper.findExeFSGames(folder)
        when (games.size) {
            0 -> Toast.makeText(
                requireContext(),
                R.string.exefs_folder_no_main,
                Toast.LENGTH_LONG
            ).show()

            1 -> launchExeFSGame(games[0])

            else -> {
                val labels = games.map { game ->
                    val dir = File(game.path).parentFile?.relativeTo(folder)?.path
                    if (dir.isNullOrEmpty()) folder.name else dir
                }.toTypedArray()
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.exefs_folder_choose)
                    .setItems(labels) { _, which -> launchExeFSGame(games[which]) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun launchExeFSGame(game: Game) {
        PreferenceManager.getDefaultSharedPreferences(requireContext()).edit {
            putLong(game.keyLastPlayedTime, System.currentTimeMillis())
        }
        startActivity(game.launchIntent)
    }

    private val firstRunProdKeyPicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null) {
                (requireActivity() as MainActivity).processKey(uri, "keys")
            }
        }

    private val firstRunFirmwarePicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null) {
                (requireActivity() as MainActivity).processFirmware(uri)
            }
        }

    private val getBackgroundImage =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val ctx = requireContext()
                runCatching {
                    ctx.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val value = uri.toString()
                bgImageState = value
                bgModeState = BG_IMAGE
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                    putString(KEY_BG_IMAGE, value)
                    putString(KEY_BG_MODE, BG_IMAGE)
                }
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        clearLegacyBatteryCache(prefs)
        val edenPrefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        bgModeState = prefs.getString(KEY_BG_MODE, BG_VIDEO) ?: BG_VIDEO
        bgImageState = prefs.getString(KEY_BG_IMAGE, null)
        bgVideoState = prefs.getString(KEY_BG_VIDEO, BG_VIDEO_AURORA) ?: BG_VIDEO_AURORA
        coverModeState = prefs.getString(KEY_COVER_MODE, COVER_NORMAL) ?: COVER_NORMAL

        (view as ComposeView).setContent {
            val allGames by gamesViewModel.games.collectAsState()
            val tick = resumeTick
            val lastPlayed = remember(allGames, tick) {
                allGames.associate { it.path to edenPrefs.getLong(it.keyLastPlayedTime, 0L) }
            }

            val context = LocalContext.current
            var showFirstRun by rememberSaveable {
                mutableStateOf(edenPrefs.getBoolean(Settings.PREF_FIRST_APP_LAUNCH, true))
            }
            var firstRunStep by remember { mutableStateOf<FirstRunStep?>(null) }
            var checkPassed by rememberSaveable { mutableStateOf(false) }
            val checkPassedState by rememberUpdatedState(checkPassed)
            var fileAccessGranted by remember { mutableStateOf(true) }
            var dataFolderReady by remember { mutableStateOf(true) }
            var dataFolderPath by remember { mutableStateOf("") }
            var gameFolderCount by remember { mutableStateOf(0) }
            var autoScanning by rememberSaveable { mutableStateOf(false) }
            var autoScanMessage by rememberSaveable { mutableStateOf<String?>(null) }
            var autoScanProgress by rememberSaveable { mutableStateOf<String?>(null) }
            var autoPermissionNeeded by rememberSaveable { mutableStateOf(false) }
            val requestAutoPermission: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching {
                        autoFilesPermissionLauncher.launch(
                            StorageAutoFinder.allFilesPermissionIntent(context)
                        )
                    }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                } else {
                    autoReadPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            }
            LaunchedEffect(showFirstRun) {
                if (!showFirstRun) return@LaunchedEffect
                while (true) {
                    val nextStep = withContext(Dispatchers.IO) { readFirstRunStep() }
                    firstRunStep = nextStep
                    if (nextStep == null && checkPassedState) {
                        edenPrefs.edit { putBoolean(Settings.PREF_FIRST_APP_LAUNCH, false) }
                        gamesViewModel.reloadGames(directoriesChanged = true, firstStartup = false)
                        showFirstRun = false
                        break
                    }
                    delay(400L)
                }
            }
            // Keeps the first-run check (file access, data folder, games folder) up to date.
            LaunchedEffect(showFirstRun) {
                if (!showFirstRun) return@LaunchedEffect
                while (true) {
                    val summary = withContext(Dispatchers.IO) {
                        val granted = runCatching {
                            StorageAutoFinder.hasAllFilesAccess(context)
                        }.getOrDefault(false)
                        val dirReady = runCatching {
                            if (!DirectoryInitialization.areDirectoriesReady) {
                                return@runCatching false
                            }
                            val dir = File(
                                DirectoryInitialization.userDirectory ?: return@runCatching false
                            )
                            if (!dir.isDirectory) return@runCatching false
                            val probe = File(dir, ".kuro_setup_check")
                            runCatching {
                                probe.writeText("ok")
                                probe.delete()
                            }.getOrDefault(false)
                        }.getOrDefault(false)
                        val path = runCatching {
                            if (DirectoryInitialization.areDirectoriesReady) {
                                DirectoryInitialization.userDirectory.orEmpty()
                            } else {
                                ""
                            }
                        }.getOrDefault("")
                        val folders = runCatching {
                            NativeConfig.getGameDirs().size
                        }.getOrDefault(0)
                        SetupCheckSummary(granted, dirReady, path, folders)
                    }
                    fileAccessGranted = summary.fileAccess
                    dataFolderReady = summary.dataFolderReady
                    dataFolderPath = summary.dataFolderPath
                    gameFolderCount = summary.gameFolders
                    delay(700L)
                }
            }
            LaunchedEffect(showFirstRun, tick) {
                if (!showFirstRun) return@LaunchedEffect
                val needsSetup = withContext(Dispatchers.IO) { readFirstRunStep() != null }
                if (!needsSetup) return@LaunchedEffect
                when (StorageAutoFlow.checkState(context)) {
                    StorageAutoFlow.State.NEED_PERMISSION -> {
                        autoPermissionNeeded = true
                        return@LaunchedEffect
                    }
                    StorageAutoFlow.State.UNAVAILABLE -> {
                        autoPermissionNeeded = false
                        autoScanMessage = context.getString(R.string.kuro_setup_auto_unavailable)
                        return@LaunchedEffect
                    }
                    StorageAutoFlow.State.READY -> Unit
                }
                autoPermissionNeeded = false
                autoScanning = true
                autoScanMessage = null
                autoScanProgress = null
                val mainHandler = Handler(Looper.getMainLooper())
                val result = try {
                    StorageAutoFlow.run(
                        activity = requireActivity(),
                        onInstallFirmware = { firmware ->
                            (requireActivity() as MainActivity).processFirmware(
                                Uri.parse(firmware.absolutePath)
                            )
                        },
                        onProgress = { visited ->
                            mainHandler.post {
                                if (autoScanning) {
                                    autoScanProgress = context.getString(
                                        R.string.kuro_auto_search_progress,
                                        visited
                                    )
                                }
                            }
                        },
                        onRomFoldersSynced = {
                            gamesViewModel.syncFoldersFromNativeConfig()
                            gamesViewModel.reloadGames(directoriesChanged = true)
                        }
                    )
                } finally {
                    mainHandler.removeCallbacksAndMessages(null)
                }
                autoScanning = false
                autoScanProgress = null
                autoScanMessage = when (result) {
                    StorageAutoFlow.Result.Cancelled -> null
                    StorageAutoFlow.Result.Unavailable ->
                        context.getString(R.string.kuro_setup_auto_unavailable)
                    is StorageAutoFlow.Result.Completed -> StorageAutoFlow.summary(
                        context,
                        result,
                        StorageAutoFlow.SummaryStyle.SETUP
                    )
                }
            }
            val skipFirstRun: () -> Unit = {
                edenPrefs.edit { putBoolean(Settings.PREF_FIRST_APP_LAUNCH, false) }
                showFirstRun = false
                gamesViewModel.reloadGames(directoriesChanged = true, firstStartup = false)
            }
            // Opens the initial check again from Settings without deleting any data.
            LaunchedEffect(closeSettingsKey) {
                if (closeSettingsKey > 0) {
                    firstRunStep = null
                    checkPassed = false
                    showFirstRun = true
                }
            }
            var themeMode by remember(tick) { mutableStateOf(readTheme()) }
            var lang by remember(tick) { mutableStateOf(readLang()) }
            val invertConfirmBack = remember(tick) {
                BooleanSetting.INVERT_CONFIRM_BACK_CONTROLLER_BUTTONS.getBoolean()
            }
            var coverMode by remember { mutableStateOf(coverModeState) }
            var barStyle by remember {
                mutableStateOf(prefs.getString(KEY_BAR_STYLE, BAR_TRANSLUCENT) ?: BAR_TRANSLUCENT)
            }
            var status by remember { mutableStateOf(readStatus()) }
            val hasJoyCon = status.controllers.any {
                it.kind == SwitchControllerKind.JOYCON_LEFT ||
                    it.kind == SwitchControllerKind.JOYCON_RIGHT
            }
            LaunchedEffect(hasJoyCon) {
                if (hasJoyCon) {
                    requestBluetoothConnectPermissionIfNeeded()
                }
            }
            var profileAvatar by remember { mutableStateOf<ImageBitmap?>(null) }
            var profileName by remember { mutableStateOf("") }
            var customSettingsPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
            LaunchedEffect(allGames, tick) {
                customSettingsPaths = withContext(Dispatchers.IO) {
                    runCatching {
                        if (!DirectoryInitialization.areDirectoriesReady) {
                            return@runCatching emptySet<String>()
                        }
                        val dir = DirectoryInitialization.userDirectory
                            ?: return@runCatching emptySet<String>()
                        allGames.filter { game ->
                            File(dir, "config/custom/${game.settingsName}.ini").isFile
                        }.map { it.path }.toSet()
                    }.getOrDefault(emptySet())
                }
            }
            val gameIconLoader: suspend (SwitchGame) -> ImageBitmap? = remember {
                { game -> getGameIcon(game.id) }
            }
            // Keep the list stable across status updates.
            val switchGames = remember(allGames, lastPlayed, customSettingsPaths) {
                allGames.map {
                    it.toSwitchGame(
                        lastPlayed[it.path] ?: 0L,
                        hasCustomSettings = it.path in customSettingsPaths
                    )
                }
            }
            val initialLibraryQuery = remember {
                prefs.getString(KEY_LIBRARY_QUERY, "") ?: ""
            }
            val initialLibrarySort = remember {
                runCatching {
                    SwitchSortOrder.valueOf(prefs.getString(KEY_LIBRARY_SORT, "") ?: "")
                }.getOrDefault(SwitchSortOrder.NAME_ASC)
            }
            val initialLibraryFilter = remember {
                runCatching {
                    SwitchLibraryFilter.valueOf(prefs.getString(KEY_LIBRARY_FILTER, "") ?: "")
                }.getOrDefault(SwitchLibraryFilter.ALL)
            }

            LaunchedEffect(tick) {
                status = readStatus()
                val header = withContext(Dispatchers.IO) { loadProfileHeader() }
                profileName = header.first
                profileAvatar = header.second
            }

            val inputManager = remember {
                requireContext().applicationContext.getSystemService(Context.INPUT_SERVICE) as InputManager
            }

            // Refresh as soon as a controller is connected, disconnected or changes (battery included).
            DisposableEffect(inputManager) {
                val handler = Handler(Looper.getMainLooper())
                val listener = object : InputManager.InputDeviceListener {
                    override fun onInputDeviceAdded(deviceId: Int) {
                        status = readStatus()
                    }

                    override fun onInputDeviceRemoved(deviceId: Int) {
                        status = readStatus()
                    }

                    override fun onInputDeviceChanged(deviceId: Int) {
                        status = readStatus()
                    }
                }
                inputManager.registerInputDeviceListener(listener, handler)
                status = readStatus()
                onDispose {
                    inputManager.unregisterInputDeviceListener(listener)
                }
            }

            LaunchedEffect(Unit) {
                while (true) {
                    delay(1000L)
                    status = readClockAndBattery(status)
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
            SwitchUiHost(
                games = switchGames,
                status = status,
                themeMode = themeMode,
                lang = lang,
                followSystemLang = YuzuApplication.languageCodeForIndex(
                    IntSetting.APP_LANGUAGE.getInt()
                ) == "system",
                onSetFollowSystemLang = {
                    if (IntSetting.APP_LANGUAGE.getInt() != 0) {
                        val localeUpdated =
                            YuzuApplication.setKuroLanguage(requireContext(), "system")
                        if (!localeUpdated) {
                            requireActivity().recreate()
                        }
                    }
                },
                system = SwitchSystemInfo(coreName = "Kuro", coreVersion = appVersionName()),
                onLaunchGame = { switchGame ->
                    allGames.firstOrNull { it.path == switchGame.id }?.let {
                        // Same key the original game adapter writes when a game opens.
                        edenPrefs.edit { putLong(it.keyLastPlayedTime, System.currentTimeMillis()) }
                        startActivity(it.launchIntent)
                    }
                },
                onSetTheme = { newMode ->
                    val nativeMode = if (newMode == SwitchThemeMode.DARK) {
                        AppCompatDelegate.MODE_NIGHT_YES
                    } else {
                        AppCompatDelegate.MODE_NIGHT_NO
                    }
                    if (IntSetting.THEME_MODE.getInt() != nativeMode) {
                        themeMode = newMode
                        YuzuApplication.setKuroTheme(
                            requireContext(),
                            newMode == SwitchThemeMode.DARK
                        )
                        requireActivity().recreate()
                    }
                },
                onSetLang = { newLang ->
                    val nativeIndex = YuzuApplication.languageIndexForCode(newLang.code)
                    if (IntSetting.APP_LANGUAGE.getInt() != nativeIndex) {
                        lang = newLang
                        val localeUpdated =
                            YuzuApplication.setKuroLanguage(requireContext(), newLang.code)
                        if (!localeUpdated) {
                            requireActivity().recreate()
                        }
                    }
                },
                onExit = { requireActivity().finishAndRemoveTask() },
                onOpenControllers = {
                    openComposeSettings(KuroNativeSettings.SECTION_CONTROLS)
                },
                onOpenProfiles = {
                    val action = HomeNavigationDirections.actionGlobalSettingsSubscreenActivity(
                        SettingsSubscreen.PROFILE_MANAGER,
                        null
                    )
                    findNavController().navigate(action)
                },
                profileAvatar = profileAvatar,
                profileName = profileName,
                loadGameIcon = gameIconLoader,
                onOpenGameOptions = { switchGame ->
                    allGames.firstOrNull { it.path == switchGame.id }?.let { game ->
                        val action =
                            HomeNavigationDirections.actionGlobalPerGamePropertiesFragment(game)
                        findNavController().navigate(action)
                    }
                },
                onRequestGames = { showAddGamesMenu() },
                onOpenAlbum = { openAlbum() },
                onOpenMultiplayer = {
                    (requireActivity() as MainActivity).displayMultiplayerDialog()
                },
                onOpenCast = { openCast() },
                onOpenHomebrew = {
                    startActivity(Intent(requireContext(), HomebrewActivity::class.java))
                },
                systemActions = remember(tick, lang) {
                    listOf(
                        SwitchSettingsAction(
                            id = "app_settings",
                            title = context.getString(R.string.kuro_extra_app_settings),
                            description = context.getString(R.string.kuro_extra_app_settings_description)
                        ),
                        SwitchSettingsAction(
                            id = "data_system_info",
                            title = context.getString(R.string.system_information),
                            description = context.getString(R.string.system_information_description)
                        ),
                        SwitchSettingsAction(
                            id = "data_about",
                            title = context.getString(R.string.about),
                            description = context.getString(R.string.about_description)
                        ),
                        SwitchSettingsAction(
                            id = "data_share_app",
                            title = context.getString(R.string.share_app),
                            description = context.getString(R.string.share_app_description)
                        ),
                        SwitchSettingsAction(
                            id = "data_licenses",
                            title = context.getString(R.string.licenses),
                            description = context.getString(R.string.licenses_description)
                        )
                    )
                },
                settingsGroups = remember(tick, lang) {
                    buildSettingsGroups(context)
                },
                onSettingsAction = { id -> handleSettingsAction(id) },
                closeSettingsKey = closeSettingsKey,
                homeBackground = when {
                    bgModeState == BG_OFF -> null
                    bgModeState == BG_IMAGE && !bgImageState.isNullOrEmpty() -> {
                        { HomeImageBackground(bgImageState!!) }
                    }
                    bgModeState == BG_IMAGE -> null
                    else -> {
                        { HomeVideoBackground(bgVideoRes(bgVideoState)) { homeVideo = it } }
                    }
                },
                coverMode = coverMode,
                onSetCoverMode = { mode ->
                    coverMode = mode
                    coverModeState = mode
                    prefs.edit { putString(KEY_COVER_MODE, mode) }
                },
                initialLibraryQuery = initialLibraryQuery,
                initialLibrarySort = initialLibrarySort,
                initialLibraryFilter = initialLibraryFilter,
                onLibraryQueryChange = { value ->
                    prefs.edit { putString(KEY_LIBRARY_QUERY, value) }
                },
                onLibrarySortChange = { value ->
                    prefs.edit { putString(KEY_LIBRARY_SORT, value.name) }
                },
                onLibraryFilterChange = { value ->
                    prefs.edit { putString(KEY_LIBRARY_FILTER, value.name) }
                },
                barStyle = barStyle,
                onSetBarStyle = { style ->
                    barStyle = style
                    prefs.edit { putString(KEY_BAR_STYLE, style) }
                },
                homeBackgroundMode = bgModeState,
                homeBackgroundVideo = bgVideoState,
                onSetHomeBackgroundVideo = { id ->
                    bgVideoState = id
                    prefs.edit { putString(KEY_BG_VIDEO, id) }
                },
                onSetHomeBackgroundMode = { mode ->
                    bgModeState = mode
                    prefs.edit { putString(KEY_BG_MODE, mode) }
                    if (mode == BG_IMAGE && bgImageState.isNullOrEmpty()) {
                        getBackgroundImage.launch(arrayOf("image/*"))
                    }
                },
                onPickHomeBackgroundImage = {
                    getBackgroundImage.launch(arrayOf("image/*"))
                },
                invertConfirmBack = invertConfirmBack,
                modifier = Modifier.fillMaxSize()
            )
            val currentFirstRunStep = firstRunStep
            if (showFirstRun && (currentFirstRunStep != null || !checkPassed)) {
                val stepToShow = if (!checkPassed) FirstRunStep.CHECK else currentFirstRunStep!!
                FirstRunOnboarding(
                    step = stepToShow,
                    onAddKeys = {
                        firstRunProdKeyPicker.launch(kuroDocumentPickerIntent(arrayOf("*/*")))
                    },
                    onAddFirmware = {
                        firstRunFirmwarePicker.launch(
                            kuroDocumentPickerIntent(arrayOf("application/zip"))
                        )
                    },
                    onChooseRoms = { getGamesDirectory.launch(kuroFolderPickerIntent()) },
                    onOpenDownloadLink = { openSetupDownloadLink() },
                    onSkip = skipFirstRun,
                    autoScanning = autoScanning,
                    autoScanProgress = autoScanProgress,
                    autoScanMessage = autoScanMessage,
                    showAutoPermission = autoPermissionNeeded && !autoScanning,
                    onAutoScan = { requestAutoPermission() },
                    checkFileAccess = fileAccessGranted,
                    checkDataFolderOk = dataFolderReady,
                    checkDataFolderPath = dataFolderPath,
                    checkGameFolderCount = gameFolderCount,
                    onGrantPermission = { requestAutoPermission() },
                    onContinue = { checkPassed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
            }
        }
    }

    private fun buildSettingsGroups(context: Context): List<SwitchSettingsGroup> =
        KuroSettingsCatalog.buildGroups(context)

    private fun handleSettingsAction(id: String) {
        when (id) {
            "app_settings" -> openComposeSettings(KuroNativeSettings.SECTION_APP_EXTRAS)
            "controls" -> openComposeSettings(KuroNativeSettings.SECTION_CONTROLS)
            "controls_test" -> startActivity(
                Intent(requireContext(), ControllerTestActivity::class.java)
            )
            "emu_device_profile" -> startActivity(
                Intent(requireContext(), DeviceProfileActivity::class.java)
            )
            "emu_system" -> startActivity(
                KuroSettingsDetailActivity.createIntent(
                    requireContext(),
                    KuroNativeSettings.SECTION_SYSTEM
                )
            )
            "emu_graphics" -> startActivity(
                KuroSettingsDetailActivity.createIntent(
                    requireContext(),
                    KuroNativeSettings.SECTION_GRAPHICS
                )
            )
            "emu_audio" -> startActivity(
                KuroSettingsDetailActivity.createIntent(
                    requireContext(),
                    KuroNativeSettings.SECTION_AUDIO
                )
            )
            "emu_input_overlay" ->
                openComposeSettings(KuroNativeSettings.SECTION_INPUT_OVERLAY)
            "emu_overlay_color" ->
                startActivity(OverlayColorActivity.createIntent(requireContext()))
            "emu_performance_overlay" ->
                openComposeSettings(KuroNativeSettings.SECTION_PERFORMANCE_OVERLAY)
            "emu_device_overlay" ->
                openComposeSettings(KuroNativeSettings.SECTION_SOC_OVERLAY)
            "emu_gpu_driver" -> openSettingsSubscreen(SettingsSubscreen.DRIVER_MANAGER)
            "emu_freedreno" -> openSettingsSubscreen(SettingsSubscreen.FREEDRENO_SETTINGS)
            "emu_post_processing" ->
                openComposeSettings(KuroNativeSettings.SECTION_POST_PROCESSING)
            "emu_frame_gen" -> openComposeSettings(KuroNativeSettings.SECTION_FRAME_GEN)
            "emu_lossless" -> openSettingsSubscreen(SettingsSubscreen.LOSSLESS_MANAGER)
            "emu_advanced" -> openComposeSettings(KuroNativeSettings.SECTION_ADVANCED)
            "data_homebrew" -> startActivity(
                Intent(requireContext(), HomebrewActivity::class.java)
            )
            "data_backup" -> startActivity(
                Intent(requireContext(), KuroBackupActivity::class.java)
            )
            "data_manage" -> openSettingsSubscreen(SettingsSubscreen.INSTALLABLE)
            "data_setup_check" -> closeSettingsKey++
            "data_game_folders" -> openSettingsSubscreen(SettingsSubscreen.GAME_FOLDERS)
            "data_verify" -> verifyInstalledContent()
            "data_share_log" -> shareLog()
            "data_share_gpu_log" -> shareGpuLog()
            "data_share_app" -> shareApp()
            "data_user_folder" -> openUserFolder()
            "data_system_info" -> SystemInfoDialogFragment.newInstance()
                .show(parentFragmentManager, SystemInfoDialogFragment.TAG)
            "data_about" -> openSettingsSubscreen(SettingsSubscreen.ABOUT)
            "data_licenses" -> openSettingsSubscreen(SettingsSubscreen.LICENSES)
        }
    }

    private fun openAlbum() {
        startActivity(Intent(requireContext(), KuroGalleryActivity::class.java))
    }

    private fun readFirstRunStep(): FirstRunStep? = when {
        !NativeLibrary.areKeysPresent() -> FirstRunStep.KEYS
        !NativeLibrary.isFirmwareAvailable() -> FirstRunStep.FIRMWARE
        NativeConfig.getGameDirs().isEmpty() -> FirstRunStep.ROMS
        else -> null
    }

    private fun openSetupDownloadLink() {
        val url = "https://prodkeys.net/v23-2027/"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), url, Toast.LENGTH_LONG).show()
        }
    }

    private fun openCast() {
        val smartView = Intent().apply {
            setClassName(
                "com.samsung.android.smartmirroring",
                "com.samsung.android.smartmirroring.CastingDialog"
            )
        }
        val castSettings = Intent(android.provider.Settings.ACTION_CAST_SETTINGS)
        for (intent in listOf(smartView, castSettings)) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        Toast.makeText(
            requireContext(),
            R.string.cast_unavailable,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun openComposeSettings(section: String) {
        startActivity(KuroSettingsDetailActivity.createIntent(requireContext(), section))
    }

    private fun openSettingsSubscreen(destination: SettingsSubscreen) {
        val action = HomeNavigationDirections.actionGlobalSettingsSubscreenActivity(
            destination,
            null
        )
        findNavController().navigate(action)
    }

    private fun verifyInstalledContent() {
        ProgressDialogFragment.newInstance(
            requireActivity(),
            titleId = R.string.verifying,
            cancellable = true
        ) { progressCallback, _ ->
            val result = NativeLibrary.verifyInstalledContents(progressCallback)
            return@newInstance if (progressCallback.invoke(100, 100)) {
                MessageDialogFragment.newInstance(
                    titleId = R.string.verify_no_result,
                    descriptionId = R.string.verify_no_result_description
                )
            } else if (result.isEmpty()) {
                MessageDialogFragment.newInstance(
                    titleId = R.string.verify_success,
                    descriptionId = R.string.operation_completed_successfully
                )
            } else {
                val failedNames = result.joinToString("\n")
                val errorMessage = YuzuApplication.appContext.getString(
                    R.string.verification_failed_for,
                    failedNames
                )
                MessageDialogFragment.newInstance(
                    titleId = R.string.verify_failure,
                    descriptionString = errorMessage
                )
            }
        }.show(parentFragmentManager, ProgressDialogFragment.TAG)
    }

    private fun findLogDocument(vararg names: String): DocumentFile? {
        val activity = requireActivity()
        for (name in names) {
            val doc = DocumentFile.fromSingleUri(
                activity,
                DocumentsContract.buildDocumentUri(
                    DocumentProvider.AUTHORITY,
                    "${DocumentProvider.ROOT_ID}/log/$name"
                )
            ) ?: continue
            if (doc.exists()) {
                return doc
            }
        }
        return null
    }

    private fun shareLog() {
        val currentLog = findLogDocument("kuro_log.txt", "eden_log.txt")
        val oldLog = findLogDocument("kuro_log.txt.old.txt", "eden_log.txt.old.txt")
        val log = if (!Log.gameLaunched && oldLog != null) oldLog else currentLog
        if (log == null) {
            Toast.makeText(
                requireContext(),
                getText(R.string.share_log_missing),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val intent = Intent(Intent.ACTION_SEND)
            .setDataAndType(log.uri, FileUtil.TEXT_PLAIN)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.putExtra(Intent.EXTRA_STREAM, log.uri)
        startActivity(Intent.createChooser(intent, getText(R.string.share_log)))
    }

    private fun shareApp() {
        val version = appVersionName()
        val title = if (version.isEmpty()) {
            getString(R.string.app_name)
        } else {
            getString(R.string.share_app_title, version)
        }
        val text = getString(R.string.share_app_text, title, getString(R.string.kuro_releases_url))
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, getText(R.string.share_app_chooser)))
    }

    private fun shareGpuLog() {
        val currentLog = findLogDocument("kuro_gpu.log", "eden_gpu.log")
        val oldLog = findLogDocument("kuro_gpu.log.old.txt", "eden_gpu.log.old.txt")
        val log = if (!Log.gameLaunched && oldLog != null) oldLog else currentLog
        if (log == null) {
            Toast.makeText(
                requireContext(),
                getText(R.string.share_gpu_log_missing),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val intent = Intent(Intent.ACTION_SEND)
            .setDataAndType(log.uri, FileUtil.TEXT_PLAIN)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.putExtra(Intent.EXTRA_STREAM, log.uri)
        startActivity(Intent.createChooser(intent, getText(R.string.share_gpu_log)))
    }

    private fun openUserFolder() {
        val authority = "${requireContext().packageName}.user"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            data = DocumentsContract.buildRootUri(authority, DocumentProvider.ROOT_ID)
            addFlags(
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
        }
        try {
            val browse = Intent(intent).setAction("android.provider.action.BROWSE")
            startActivity(browse)
            return
        } catch (_: ActivityNotFoundException) {
        }
        val fallbackPackages = listOf("com.google.android.documentsui", "com.android.documentsui")
        for (pkg in fallbackPackages) {
            val fallback = Intent(Intent.ACTION_MAIN).apply {
                setClassName(pkg, "com.android.documentsui.files.FilesActivity")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            try {
                startActivity(fallback)
                showNoLinkNotification()
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
        Toast.makeText(
            requireContext(),
            resources.getString(R.string.no_file_manager),
            Toast.LENGTH_LONG
        ).show()
    }

    private fun showNoLinkNotification() {
        val builder = NotificationCompat.Builder(
            requireContext(),
            getString(R.string.notice_notification_channel_id)
        )
            .setSmallIcon(R.drawable.ic_stat_notification_logo)
            .setContentTitle(getString(R.string.notification_no_directory_link))
            .setContentText(getString(R.string.notification_no_directory_link_description))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        with(NotificationManagerCompat.from(requireContext())) {
            if (ActivityCompat.checkSelfPermission(
                    requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Toast.makeText(
                    requireContext(),
                    resources.getString(R.string.notification_permission_not_granted),
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            notify(0, builder.build())
        }
    }

    private fun readTheme(): SwitchThemeMode {
        val dark = when (IntSetting.THEME_MODE.getInt()) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        return if (dark) SwitchThemeMode.DARK else SwitchThemeMode.LIGHT
    }

    private fun readLang(): SwitchLanguage {
        val code = YuzuApplication.languageCodeForIndex(IntSetting.APP_LANGUAGE.getInt())
        if (code == "system") {
            return SwitchLanguage.fromLocale(Locale.getDefault())
        }
        val languageCode = if (code == "pt") "pt-PT" else code
        return SwitchLanguage.fromCode(languageCode)
            ?: SwitchLanguage.fromLocale(Locale.getDefault())
    }

    private fun requestBluetoothConnectPermissionIfNeeded() {
        val context = context ?: return
        if (BluetoothConnectPermission.isGranted(context)) return
        bluetoothConnectPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }

    private fun readStatus(): SwitchStatus {
        val context = requireContext().applicationContext
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val connectivity =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val input = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val controllers = readControllers(input)
        return SwitchStatus(
            time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
            batteryPercent = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
            charging = isPhoneCharging(context),
            online = connectivity.activeNetwork != null,
            controllerCount = controllers.size,
            controllers = controllers
        )
    }

    private fun readClockAndBattery(current: SwitchStatus): SwitchStatus {
        val context = requireContext().applicationContext
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val input = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val controllers = readControllers(input)
        return current.copy(
            time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
            batteryPercent = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
            charging = isPhoneCharging(context),
            controllerCount = controllers.size,
            controllers = controllers
        )
    }

    private fun readControllers(input: InputManager): List<SwitchController> {
        val controllers = mutableListOf<SwitchController>()
        for (id in input.inputDeviceIds) {
            val device = input.getInputDevice(id) ?: continue
            if ((device.sources and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) continue
            val name = device.name.orEmpty()
            val lower = name.lowercase(Locale.getDefault())
            val vendor = device.vendorId
            val product = device.productId
            val kind = when {
                vendor == 0x057E && product == 0x2006 -> SwitchControllerKind.JOYCON_LEFT
                vendor == 0x057E && product == 0x2007 -> SwitchControllerKind.JOYCON_RIGHT
                vendor == 0x057E && product == 0x2009 -> SwitchControllerKind.PRO
                lower.contains("joy-con") &&
                    (lower.contains("(l)") || lower.contains("left")) -> SwitchControllerKind.JOYCON_LEFT
                lower.contains("joy-con") &&
                    (lower.contains("(r)") || lower.contains("right")) -> SwitchControllerKind.JOYCON_RIGHT
                lower.contains("pro controller") -> SwitchControllerKind.PRO
                else -> SwitchControllerKind.OTHER
            }
            var battery = -1
            var charging = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    val state: BatteryState = device.batteryState
                    if (state.isPresent) {
                        val key = "${device.vendorId}:${device.productId}:$name"
                        val capacity = state.capacity
                        var percent = if (capacity >= 0f) {
                            (capacity * 100f).roundToInt().coerceIn(0, 100)
                        } else {
                            -1
                        }
                        val isCharging = state.status == BatteryState.STATUS_CHARGING
                        if (!isCharging && percent >= 0) {
                            lastControllerBattery[key] = percent
                        }
                        if (isCharging && percent >= 100) {
                            // While charging, Joy-Con reports Full instead of its
                            // real level. Show the last real value until unplugged.
                            percent = lastControllerBattery[key] ?: -1
                        }
                        battery = percent
                        charging = isCharging
                    }
                }
            }
            controllers.add(SwitchController(kind, name, battery, charging))
        }
        return controllers.sortedBy {
            when (it.kind) {
                SwitchControllerKind.JOYCON_LEFT -> 0
                SwitchControllerKind.JOYCON_RIGHT -> 1
                SwitchControllerKind.PRO -> 2
                SwitchControllerKind.OTHER -> 3
            }
        }
    }

    private fun appVersionName(): String = runCatching {
        requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName
            ?: ""
    }.getOrDefault("")

    private suspend fun getGameIcon(path: String): ImageBitmap? {
        when (val cached = iconCache.get(path)) {
            is LoadedIcon -> return cached.image
            MissingIcon -> return null
            null -> {}
        }
        return withContext(Dispatchers.IO) {
            val image = decodeGameIcon(path)
            iconCache.put(path, image?.let(::LoadedIcon) ?: MissingIcon)
            image
        }
    }

    private fun loadProfileHeader(): Pair<String, ImageBitmap?> = runCatching {
        val uuid = NativeLibrary.getCurrentUser() ?: return@runCatching "" to null
        val name = runCatching { NativeLibrary.getUserUsername(uuid) }.getOrNull().orEmpty()
        name to decodeProfileAvatar(uuid)
    }.getOrElse { "" to null }

    private fun decodeProfileAvatar(uuid: String): ImageBitmap? {
        val path = runCatching { NativeLibrary.getUserImagePath(uuid) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return try {
            val file = File(path)
            val key = "$path|${file.lastModified()}|${file.length()}"
            synchronized(avatarLock) {
                if (avatarCacheKey == key) {
                    return avatarCacheImage
                }
            }
            val image = decodeSampledBitmap(path, AVATAR_MAX_DIMENSION)
            synchronized(avatarLock) {
                avatarCacheKey = key
                avatarCacheImage = image
            }
            image
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun cachedBackground(uriString: String, maxDimension: Int): ImageBitmap? {
        synchronized(backgroundLock) {
            return if (backgroundCacheKey == "$uriString|$maxDimension") {
                backgroundCacheImage
            } else {
                null
            }
        }
    }

    private fun loadBackgroundImage(
        context: Context,
        uriString: String,
        maxDimension: Int
    ): ImageBitmap? {
        val key = "$uriString|$maxDimension"
        cachedBackground(uriString, maxDimension)?.let { return it }
        val image = runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@runCatching null
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }?.asImageBitmap()
        }.getOrNull()
        synchronized(backgroundLock) {
            backgroundCacheKey = key
            backgroundCacheImage = image
        }
        return image
    }

    @Composable
    private fun HomeImageBackground(uriString: String) {
        val context = LocalContext.current
        val maxDimension = remember(context) {
            val metrics = context.resources.displayMetrics
            maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtMost(BG_MAX_DIMENSION)
        }
        var art by remember(uriString) { mutableStateOf(cachedBackground(uriString, maxDimension)) }

        LaunchedEffect(uriString, maxDimension) {
            if (art == null) {
                val appContext = context.applicationContext
                art = withContext(Dispatchers.IO) {
                    loadBackgroundImage(appContext, uriString, maxDimension)
                }
            }
        }

        art?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    private fun bgVideoRes(id: String): Int = when (id) {
        BG_VIDEO_HEX -> R.raw.kuro_home_bg_hex
        BG_VIDEO_NEON -> R.raw.kuro_home_bg_neon
        BG_VIDEO_RAIN -> R.raw.kuro_home_bg_rain
        else -> R.raw.kuro_home_bg
    }

    @Composable
    private fun HomeVideoBackground(videoRes: Int, onView: (VideoView?) -> Unit) {
        key(videoRes) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        // Always fill the window and crop the video, on phones and on TV.
                        object : VideoView(ctx) {
                            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                                setMeasuredDimension(
                                    View.MeasureSpec.getSize(widthMeasureSpec),
                                    View.MeasureSpec.getSize(heightMeasureSpec)
                                )
                            }
                        }.apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            isFocusable = false
                            isFocusableInTouchMode = false
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                mp.setVolume(0f, 0f)
                                runCatching {
                                    mp.setVideoScalingMode(
                                        MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                                    )
                                }
                                mp.start()
                            }
                            setVideoURI(
                                Uri.parse("android.resource://${ctx.packageName}/$videoRes")
                            )
                            onView(this)
                        }
                    },
                    update = {},
                    onRelease = { view ->
                        view.stopPlayback()
                        onView(null)
                    }
                )
                if (videoRes == R.raw.kuro_home_bg_hex) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000))
                    )
                }
            }
        }
    }

    companion object {
        private const val PREFS = "switchui"
        private const val KEY_BG_MODE = "home_bg_mode"
        private const val KEY_BG_IMAGE = "home_bg_image"
        private const val KEY_BG_VIDEO = "home_bg_video"
        private const val KEY_COVER_MODE = "home_cover_mode"
        private const val KEY_BAR_STYLE = "bar_style"
        private const val KEY_LIBRARY_QUERY = "library_query"
        private const val KEY_LIBRARY_SORT = "library_sort"
        private const val KEY_LIBRARY_FILTER = "library_filter"
        private const val KEY_BATTERY_PREFIX = "controller_battery_"
        private const val ICON_CACHE_MAX_BYTES = 16 * 1024 * 1024
        private const val AVATAR_MAX_DIMENSION = 128
        private const val BG_MAX_DIMENSION = 1920
        private const val KEY_BATTERY_TIME_PREFIX = "controller_battery_time_"
        private const val BAR_TRANSLUCENT = "translucent"
        private const val COVER_NORMAL = "normal"
        private const val BG_VIDEO = "video"
        private const val BG_IMAGE = "image"
        private const val BG_OFF = "off"
        private const val BG_VIDEO_AURORA = "aurora"
        private const val BG_VIDEO_HEX = "hex"
        private const val BG_VIDEO_NEON = "neon"
        private const val BG_VIDEO_RAIN = "rain"
    }
}
