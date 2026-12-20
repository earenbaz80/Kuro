// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.fragments

import android.Manifest
import android.app.Activity
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.transition.MaterialSharedAxis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.yuzu.yuzu_emu.NativeLibrary
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.YuzuApplication
import org.yuzu.yuzu_emu.adapters.InstallableAdapter
import org.yuzu.yuzu_emu.databinding.FragmentInstallablesBinding
import org.yuzu.yuzu_emu.model.AddonViewModel
import org.yuzu.yuzu_emu.model.DriverViewModel
import org.yuzu.yuzu_emu.model.GamesViewModel
import org.yuzu.yuzu_emu.model.HomeViewModel
import org.yuzu.yuzu_emu.model.Installable
import org.yuzu.yuzu_emu.model.TaskState
import org.yuzu.yuzu_emu.ui.kuroDocumentPickerIntent
import org.yuzu.yuzu_emu.ui.main.MainActivity
import org.yuzu.yuzu_emu.utils.FileUtil
import org.yuzu.yuzu_emu.utils.InstallableActions
import org.yuzu.yuzu_emu.utils.KuroDiagnostics
import org.yuzu.yuzu_emu.utils.NativeConfig
import org.yuzu.yuzu_emu.utils.StorageAutoFinder
import org.yuzu.yuzu_emu.utils.StorageAutoFlow
import org.yuzu.yuzu_emu.utils.ViewUtils.updateMargins
import org.yuzu.yuzu_emu.utils.collect
import java.io.BufferedOutputStream
import java.io.File
import java.math.BigInteger
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

class InstallableFragment : Fragment() {
    private var _binding: FragmentInstallablesBinding? = null
    private val binding get() = _binding!!

    private val homeViewModel: HomeViewModel by activityViewModels()
    private val gamesViewModel: GamesViewModel by activityViewModels()
    private val addonViewModel: AddonViewModel by activityViewModels()
    private val driverViewModel: DriverViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterTransition = MaterialSharedAxis(MaterialSharedAxis.X, true)
        returnTransition = MaterialSharedAxis(MaterialSharedAxis.X, false)
        reenterTransition = MaterialSharedAxis(MaterialSharedAxis.X, false)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInstallablesBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        homeViewModel.setStatusBarShadeVisibility(visible = false)

        binding.toolbarInstallables.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        homeViewModel.openImportSaves.collect(viewLifecycleOwner) {
            if (it) {
                importSaves.launch(arrayOf("application/zip"))
                homeViewModel.setOpenImportSaves(false)
            }
        }

        val installables = listOf(
            Installable(
                R.string.kuro_auto_search,
                R.string.kuro_auto_search_description,
                install = { requestAutoSearch() }
            ),
            Installable(
                R.string.kuro_export_diagnostics,
                R.string.kuro_export_diagnostics_description,
                install = {
                    val stamp = LocalDateTime.now()
                        .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
                    exportDiagnosticsLauncher.launch("kuro-diagnostics-$stamp.zip")
                }
            ),
            Installable(
                R.string.user_data,
                R.string.user_data_description,
                install = { importUserDataLauncher.launch(arrayOf("application/zip")) },
                export = { exportUserDataLauncher.launch("export.zip") }
            ),
            Installable(
                R.string.manage_save_data,
                R.string.manage_save_data_description,
                install = {
                    MessageDialogFragment.newInstance(
                        requireActivity(),
                        titleId = R.string.import_save_warning,
                        descriptionId = R.string.import_save_warning_description,
                        positiveAction = { homeViewModel.setOpenImportSaves(true) }
                    ).show(parentFragmentManager, MessageDialogFragment.TAG)
                },
                export = {
                    val oldSaveDataFolder = File(
                        NativeConfig.getSaveDir() +
                            NativeLibrary.getDefaultProfileSaveDataRoot(false)
                    )
                    val futureSaveDataFolder = File(
                        NativeConfig.getSaveDir() +
                            NativeLibrary.getDefaultProfileSaveDataRoot(true)
                    )
                    if (!oldSaveDataFolder.exists() && !futureSaveDataFolder.exists()) {
                        Toast.makeText(
                            YuzuApplication.appContext,
                            R.string.no_save_data_found,
                            Toast.LENGTH_SHORT
                        ).show()
                        return@Installable
                    } else {
                        exportSaves.launch(
                            "${getString(R.string.save_data)} " +
                                LocalDateTime.now().format(
                                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                                )
                        )
                    }
                }
            ),
            Installable(
                R.string.install_game_content,
                R.string.install_game_content_description,
                install = { installGameUpdateLauncher.launch(arrayOf("*/*")) }
            ),
            Installable(
                R.string.install_firmware,
                R.string.install_firmware_description,
                install = {
                    getFirmwareLauncher.launch(
                        kuroDocumentPickerIntent(arrayOf("application/zip"))
                    )
                }
            ),
            Installable(
                R.string.uninstall_firmware,
                R.string.uninstall_firmware_description,
                install = {
                    InstallableActions.uninstallFirmware(
                        activity = requireActivity(),
                        fragmentManager = parentFragmentManager,
                        homeViewModel = homeViewModel
                    )
                }
            ),
            Installable(
                R.string.install_prod_keys,
                R.string.install_prod_keys_description,
                install = {
                    getProdKeyLauncher.launch(kuroDocumentPickerIntent(arrayOf("*/*")))
                }
            ),
            Installable(
                R.string.install_amiibo_keys,
                R.string.install_amiibo_keys_description,
                install = {
                    getAmiiboKeyLauncher.launch(kuroDocumentPickerIntent(arrayOf("*/*")))
                }
            )
        )

        binding.listInstallables.apply {
            layoutManager = GridLayoutManager(
                requireContext(),
                resources.getInteger(R.integer.grid_columns)
            )
            adapter = InstallableAdapter(installables)
        }

        setInsets()
    }

    private fun setInsets() =
        ViewCompat.setOnApplyWindowInsetsListener(
            binding.root
        ) { _: View, windowInsets: WindowInsetsCompat ->
            val barInsets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutoutInsets = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())

            val leftInsets = barInsets.left + cutoutInsets.left
            val rightInsets = barInsets.right + cutoutInsets.right

            binding.toolbarInstallables.updateMargins(left = leftInsets, right = rightInsets)
            binding.listInstallables.updateMargins(left = leftInsets, right = rightInsets)

            binding.listInstallables.updatePadding(bottom = barInsets.bottom)

            windowInsets
        }

    private fun showAutoSearchUnavailable() {
        if (!isAdded) return
        Toast.makeText(
            requireContext(),
            R.string.kuro_auto_search_unavailable,
            Toast.LENGTH_LONG
        ).show()
    }

    private fun handleAutoSearchState() {
        if (!isAdded) return
        when (StorageAutoFlow.checkState(requireContext())) {
            StorageAutoFlow.State.READY -> startAutoSearch()
            StorageAutoFlow.State.UNAVAILABLE -> showAutoSearchUnavailable()
            StorageAutoFlow.State.NEED_PERMISSION -> Toast.makeText(
                requireContext(),
                R.string.kuro_auto_search_permission_required,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private val autoSearchPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            handleAutoSearchState()
        }

    private val autoSearchReadPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            handleAutoSearchState()
        }

    private fun requestAutoSearch() {
        val ctx = requireContext()
        when (StorageAutoFlow.checkState(ctx)) {
            StorageAutoFlow.State.READY -> startAutoSearch()
            StorageAutoFlow.State.UNAVAILABLE -> showAutoSearchUnavailable()
            StorageAutoFlow.State.NEED_PERMISSION -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching {
                        autoSearchPermissionLauncher.launch(
                            StorageAutoFinder.allFilesPermissionIntent(ctx)
                        )
                    }.onFailure {
                        Toast.makeText(
                            ctx,
                            R.string.kuro_auto_search_permission_required,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    autoSearchReadPermissionLauncher.launch(
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    )
                }
            }
        }
    }

    private fun startAutoSearch() {
        if (!isAdded) return
        val ctx = requireContext()
        if (StorageAutoFlow.checkState(ctx) != StorageAutoFlow.State.READY) {
            handleAutoSearchState()
            return
        }
        val cancelled = AtomicBoolean(false)
        val progressHandler = Handler(Looper.getMainLooper())
        val dialog = MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.kuro_auto_search_scanning_title)
            .setMessage(R.string.kuro_auto_search_running)
            .setNegativeButton(android.R.string.cancel) { _, _ -> cancelled.set(true) }
            .setOnCancelListener { cancelled.set(true) }
            .show()
        viewLifecycleOwner.lifecycleScope.launch {
            val result = try {
                StorageAutoFlow.run(
                    activity = requireActivity(),
                    onInstallFirmware = { firmware ->
                        InstallableActions.processFirmware(
                            activity = requireActivity(),
                            fragmentManager = parentFragmentManager,
                            homeViewModel = homeViewModel,
                            result = Uri.parse(firmware.absolutePath)
                        )
                    },
                    onProgress = { visited ->
                        progressHandler.post {
                            if (dialog.isShowing) {
                                dialog.setMessage(
                                    ctx.getString(R.string.kuro_auto_search_progress, visited)
                                )
                            }
                        }
                    },
                    isCancelled = { cancelled.get() },
                    onRomFoldersSynced = {
                        gamesViewModel.syncFoldersFromNativeConfig()
                        gamesViewModel.reloadGames(directoriesChanged = true)
                    }
                )
            } finally {
                progressHandler.removeCallbacksAndMessages(null)
                dialog.dismiss()
            }
            if (!isAdded) return@launch
            when (result) {
                StorageAutoFlow.Result.Cancelled -> Toast.makeText(
                    ctx,
                    R.string.kuro_auto_search_cancelled,
                    Toast.LENGTH_SHORT
                ).show()
                StorageAutoFlow.Result.Unavailable -> showAutoSearchUnavailable()
                is StorageAutoFlow.Result.Completed -> Toast.makeText(
                    ctx,
                    StorageAutoFlow.summary(
                        ctx,
                        result,
                        StorageAutoFlow.SummaryStyle.INSTALLABLE
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private val exportDiagnosticsLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { result ->
            if (result == null) return@registerForActivityResult
            val appContext = YuzuApplication.appContext
            viewLifecycleOwner.lifecycleScope.launch {
                Toast.makeText(
                    appContext,
                    R.string.kuro_diagnostics_exporting,
                    Toast.LENGTH_SHORT
                ).show()
                val ok = withContext(Dispatchers.IO) {
                    runCatching { KuroDiagnostics.writeZip(appContext, result) }.getOrDefault(false)
                }
                if (!isAdded) return@launch
                Toast.makeText(
                    appContext,
                    if (ok) {
                        R.string.kuro_diagnostics_export_success
                    } else {
                        R.string.kuro_diagnostics_export_failed
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    private val getProdKeyLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null) {
                InstallableActions.processKey(
                    activity = requireActivity(),
                    fragmentManager = parentFragmentManager,
                    gamesViewModel = gamesViewModel,
                    result = uri,
                    extension = "keys"
                )
            }
        }

    private val getAmiiboKeyLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null) {
                InstallableActions.processKey(
                    activity = requireActivity(),
                    fragmentManager = parentFragmentManager,
                    gamesViewModel = gamesViewModel,
                    result = uri,
                    extension = "bin"
                )
            }
        }

    private val getFirmwareLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null) {
                InstallableActions.processFirmware(
                    activity = requireActivity(),
                    fragmentManager = parentFragmentManager,
                    homeViewModel = homeViewModel,
                    result = uri
                )
            }
        }

    private val installGameUpdateLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { documents ->
            InstallableActions.verifyAndInstallContent(
                activity = requireActivity(),
                fragmentManager = parentFragmentManager,
                addonViewModel = addonViewModel,
                documents = documents,
                programId = addonViewModel.game?.programId
            )
        }

    private val importUserDataLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { result ->
            if (result != null) {
                InstallableActions.importUserData(
                    activity = requireActivity(),
                    fragmentManager = parentFragmentManager,
                    gamesViewModel = gamesViewModel,
                    driverViewModel = driverViewModel,
                    result = result
                )
            }
        }

    private val exportUserDataLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { result ->
            if (result != null) {
                InstallableActions.exportUserData(
                    activity = requireActivity(),
                    fragmentManager = parentFragmentManager,
                    result = result
                )
            }
        }

    private val importSaves =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { result ->
            if (result == null) {
                return@registerForActivityResult
            }

            val cacheSaveDir = File("${requireContext().cacheDir.path}/saves/")
            cacheSaveDir.mkdir()

            ProgressDialogFragment.newInstance(
                requireActivity(),
                R.string.save_files_importing,
                false
            ) { progressCallback, _ ->
                try {
                    FileUtil.unzipToInternalStorage(
                        result.toString(),
                        cacheSaveDir,
                        progressCallback
                    )
                    val files = cacheSaveDir.listFiles()
                    var successfulImports = 0
                    var failedImports = 0
                    if (files != null) {
                        for (file in files) {
                            if (file.isDirectory) {
                                val baseSaveDir =
                                    NativeLibrary.getSavePath(BigInteger(file.name, 16).toString())
                                if (baseSaveDir.isEmpty()) {
                                    failedImports++
                                    continue
                                }

                                val internalSaveFolder = File(
                                    "${NativeConfig.getSaveDir()}$baseSaveDir"
                                )
                                internalSaveFolder.deleteRecursively()
                                internalSaveFolder.mkdir()
                                file.copyRecursively(target = internalSaveFolder, overwrite = true)
                                successfulImports++
                            }
                        }
                    }

                    withContext(Dispatchers.Main) {
                        if (successfulImports == 0) {
                            MessageDialogFragment.newInstance(
                                requireActivity(),
                                titleId = R.string.save_file_invalid_zip_structure,
                                descriptionId = R.string.save_file_invalid_zip_structure_description
                            ).show(parentFragmentManager, MessageDialogFragment.TAG)
                            return@withContext
                        }
                        val successString = if (failedImports > 0) {
                            """
                            ${
                            requireContext().resources.getQuantityString(
                                R.plurals.saves_import_success,
                                successfulImports,
                                successfulImports
                            )
                            }
                            ${
                            requireContext().resources.getQuantityString(
                                R.plurals.saves_import_failed,
                                failedImports,
                                failedImports
                            )
                            }
                            """
                        } else {
                            requireContext().resources.getQuantityString(
                                R.plurals.saves_import_success,
                                successfulImports,
                                successfulImports
                            )
                        }
                        MessageDialogFragment.newInstance(
                            requireActivity(),
                            titleId = R.string.import_complete,
                            descriptionString = successString
                        ).show(parentFragmentManager, MessageDialogFragment.TAG)
                    }

                    cacheSaveDir.deleteRecursively()
                } catch (e: Exception) {
                    Toast.makeText(
                        YuzuApplication.appContext,
                        getString(R.string.fatal_error),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }.show(parentFragmentManager, ProgressDialogFragment.TAG)
        }

    private val exportSaves = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { result ->
        if (result == null) {
            return@registerForActivityResult
        }

        ProgressDialogFragment.newInstance(
            requireActivity(),
            R.string.save_files_exporting,
            false
        ) { _, _ ->
            val cacheSaveDir = File("${requireContext().cacheDir.path}/saves/")
            cacheSaveDir.mkdir()

            val oldSaveDataFolder = File(
                NativeConfig.getSaveDir() +
                    NativeLibrary.getDefaultProfileSaveDataRoot(false)
            )
            if (oldSaveDataFolder.exists()) {
                oldSaveDataFolder.copyRecursively(cacheSaveDir)
            }

            val futureSaveDataFolder = File(
                NativeConfig.getSaveDir() +
                    NativeLibrary.getDefaultProfileSaveDataRoot(true)
            )
            if (futureSaveDataFolder.exists()) {
                futureSaveDataFolder.copyRecursively(cacheSaveDir)
            }

            val saveFilesTotal = cacheSaveDir.listFiles()?.size ?: 0
            if (saveFilesTotal == 0) {
                cacheSaveDir.deleteRecursively()
                return@newInstance getString(R.string.no_save_data_found)
            }

            val zipResult = FileUtil.zipFromInternalStorage(
                cacheSaveDir,
                cacheSaveDir.path,
                BufferedOutputStream(requireContext().contentResolver.openOutputStream(result))
            )
            cacheSaveDir.deleteRecursively()

            return@newInstance when (zipResult) {
                TaskState.Completed -> getString(R.string.export_success)
                TaskState.Cancelled, TaskState.Failed -> getString(R.string.export_failed)
            }
        }.show(parentFragmentManager, ProgressDialogFragment.TAG)
    }
}
