// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import coil.request.ImageRequest
import com.switchos.switchui.SwitchPalette
import com.switchos.switchui.rememberSwitchUiFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.homebrew.HomebrewManager
import org.yuzu.yuzu_emu.homebrew.HomebrewPackage
import org.yuzu.yuzu_emu.homebrew.HomebrewRepo
import java.util.GregorianCalendar
import java.util.Locale

private val CATEGORIES = listOf(
    "" to R.string.homebrew_all,
    "game" to R.string.homebrew_cat_game,
    "tool" to R.string.homebrew_cat_tool,
    "emu" to R.string.homebrew_cat_emu,
    "advanced" to R.string.homebrew_cat_advanced,
    "concept" to R.string.homebrew_cat_concept,
    "legacy" to R.string.homebrew_cat_legacy,
    "other" to R.string.homebrew_cat_other
)

private fun categoryKey(category: String): String = when (category.lowercase(Locale.ROOT)) {
    "game", "tool", "emu", "advanced", "concept", "legacy" -> category.lowercase(Locale.ROOT)
    else -> "other"
}

private fun categoryLabelRes(category: String): Int =
    when (categoryKey(category)) {
        "game" -> R.string.homebrew_cat_game
        "tool" -> R.string.homebrew_cat_tool
        "emu" -> R.string.homebrew_cat_emu
        "advanced" -> R.string.homebrew_cat_advanced
        "concept" -> R.string.homebrew_cat_concept
        "legacy" -> R.string.homebrew_cat_legacy
        else -> R.string.homebrew_cat_other
    }

private const val QUICK_INSTALLED = "installed"
private const val QUICK_NEW = "new"
private const val QUICK_UPDATES = "updates"
private const val QUICK_SWITCH1 = "s1"
private const val QUICK_SWITCH2 = "s2"
private const val SORT_NAME = "name"
private const val SORT_SIZE_ASC = "size_asc"
private const val SORT_SIZE_DESC = "size_desc"
private const val SORT_DATE = "date"
private const val SORT_DOWNLOADS = "downloads"

// Packages updated in this window count as new.
private const val RECENT_WINDOW_MS = 90L * 24L * 60L * 60L * 1000L
private const val DAY_MS = 24L * 60L * 60L * 1000L

private val QUICK_FILTERS = listOf(
    QUICK_INSTALLED to R.string.homebrew_filter_installed,
    QUICK_UPDATES to R.string.homebrew_filter_updates,
    QUICK_NEW to R.string.homebrew_filter_new,
    QUICK_SWITCH1 to R.string.homebrew_filter_switch1,
    QUICK_SWITCH2 to R.string.homebrew_filter_switch2
)

/** Progress of a running or paused Homebrew install, shown on cards and in the detail. */
data class HomebrewDownloadState(
    val stage: HomebrewManager.InstallStage = HomebrewManager.InstallStage.DOWNLOADING,
    val downloaded: Long = 0L,
    val total: Long = 0L,
    val paused: Boolean = false
) {
    val percent: Int
        get() = if (total > 0L) {
            ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
        } else {
            0
        }
}

private val SORTS = listOf(
    SORT_NAME to R.string.homebrew_sort_name,
    SORT_SIZE_ASC to R.string.homebrew_sort_size_small,
    SORT_SIZE_DESC to R.string.homebrew_sort_size_large,
    SORT_DATE to R.string.homebrew_sort_date,
    SORT_DOWNLOADS to R.string.homebrew_sort_downloads
)

private fun sortLabelRes(sort: String): Int =
    SORTS.firstOrNull { it.first == sort }?.second ?: R.string.homebrew_sort_name

/** Repository dates use dd/MM/yyyy. Returns 0 when the date is missing or invalid. */
private fun repoDateMillis(value: String): Long {
    val parts = value.trim().split("/")
    if (parts.size != 3) return 0L
    val day = parts[0].toIntOrNull() ?: return 0L
    val month = parts[1].toIntOrNull() ?: return 0L
    val year = parts[2].toIntOrNull() ?: return 0L
    if (year < 2000) return 0L
    return runCatching {
        val calendar = GregorianCalendar(Locale.US)
        calendar.isLenient = false
        calendar.timeInMillis = 0L
        calendar.set(year, month - 1, day, 0, 0, 0)
        calendar.timeInMillis
    }.getOrDefault(0L)
}

internal fun filterHomebrewCatalog(
    packages: List<HomebrewPackage>,
    query: String,
    category: String,
    quickFilter: String,
    sort: String,
    installed: Set<String>,
    nowMillis: Long,
    updates: Set<String> = emptySet()
): List<HomebrewPackage> {
    val text = query.trim().lowercase(Locale.getDefault())
    val filtered = packages.filter { pkg ->
        val matchesCategory = category.isEmpty() ||
            (category == "other" && categoryKey(pkg.category) == "other") ||
            categoryKey(pkg.category) == category
        val matchesQuery = text.isEmpty() ||
            pkg.title.lowercase(Locale.getDefault()).contains(text) ||
            pkg.author.lowercase(Locale.getDefault()).contains(text) ||
            pkg.description.lowercase(Locale.getDefault()).contains(text)
        val matchesQuick = when (quickFilter) {
            QUICK_INSTALLED -> pkg.name in installed
            QUICK_UPDATES -> pkg.name in updates
            QUICK_NEW -> {
                // Switch 2 only counts the date the site first listed the app, not its release check date.
                val date = repoDateMillis(
                    if (pkg.source == HomebrewRepo.SOURCE_S2) pkg.addedAt else pkg.updated
                )
                date > 0L && date <= nowMillis + DAY_MS && nowMillis - date <= RECENT_WINDOW_MS
            }
            QUICK_SWITCH2 -> pkg.source == HomebrewRepo.SOURCE_S2
            QUICK_SWITCH1 -> pkg.source != HomebrewRepo.SOURCE_S2
            else -> true
        }
        matchesCategory && matchesQuery && matchesQuick
    }
    val byTitle = compareBy<HomebrewPackage> { it.title.lowercase(Locale.getDefault()) }
    return when (sort) {
        SORT_SIZE_ASC -> filtered.sortedWith(
            compareBy<HomebrewPackage> { it.filesizeKb <= 0L }
                .thenBy { it.filesizeKb }
                .then(byTitle)
        )
        SORT_SIZE_DESC -> filtered.sortedWith(
            compareBy<HomebrewPackage> { it.filesizeKb <= 0L }
                .thenByDescending { it.filesizeKb }
                .then(byTitle)
        )
        SORT_DATE -> filtered.sortedWith(
            compareByDescending<HomebrewPackage> { repoDateMillis(it.updated) }.then(byTitle)
        )
        SORT_DOWNLOADS -> filtered.sortedWith(
            compareByDescending<HomebrewPackage> { it.downloads }.then(byTitle)
        )
        else -> filtered.sortedWith(byTitle)
    }
}

private fun formatSize(kb: Long): String = when {
    kb <= 0L -> ""
    kb >= 1024L * 1024L -> String.format(Locale.US, "%.2f GB", kb / (1024.0 * 1024.0))
    kb >= 1024L -> String.format(Locale.US, "%.1f MB", kb / 1024.0)
    else -> "$kb KB"
}

private fun formatCount(value: Long): String = when {
    value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 1_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
    else -> value.toString()
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
internal fun HomebrewScreen(
    packages: List<HomebrewPackage>,
    loading: Boolean,
    error: String?,
    progress: Map<String, HomebrewDownloadState>,
    busyName: String?,
    installed: Map<String, HomebrewManager.Installed>,
    onRefresh: () -> Unit,
    onInstall: (HomebrewPackage) -> Unit,
    onPause: (HomebrewPackage) -> Unit,
    onResume: (HomebrewPackage) -> Unit,
    onUninstall: (HomebrewPackage) -> Unit,
    onOpen: (HomebrewPackage) -> Unit,
    onOpenProject: (String) -> Unit,
    onShare: (HomebrewPackage) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = rememberSwitchPalette(context)
    val feedback = rememberSwitchUiFeedback()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var quickFilter by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SORT_NAME) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = packages.firstOrNull { it.name == selectedName }
    val nowMillis = remember { System.currentTimeMillis() }
    val gridState = rememberLazyGridState()
    LaunchedEffect(query, category, quickFilter, sort) {
        gridState.scrollToItem(0)
    }

    var lastErrorSound by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(error) {
        val message = error?.takeIf { it.isNotBlank() }
        if (message == null) {
            lastErrorSound = null
        } else if (message != lastErrorSound) {
            lastErrorSound = message
            feedback.error()
        }
    }

    val updates = remember(packages, installed) {
        HomebrewRepo.updatesFor(packages, installed)
    }

    val filtered = remember(packages, query, category, quickFilter, sort, installed, nowMillis, updates) {
        filterHomebrewCatalog(
            packages = packages,
            query = query,
            category = category,
            quickFilter = quickFilter,
            sort = sort,
            installed = installed.keys,
            nowMillis = nowMillis,
            updates = updates
        )
    }

    BackHandler(enabled = selected != null) {
        feedback.click()
        selectedName = null
    }

    if (selected != null) {
        HomebrewDetail(
            pkg = selected,
            installedEntry = installed[selected.name],
            state = progress[selected.name],
            busy = busyName == selected.name,
            anyBusy = busyName != null,
            hasUpdate = selected.name in updates,
            palette = palette,
            onBack = { feedback.click(); selectedName = null },
            onInstall = { feedback.click(); onInstall(selected) },
            onPause = { onPause(selected) },
            onResume = { onResume(selected) },
            onUninstall = { feedback.click(); onUninstall(selected) },
            onOpen = { feedback.click(); onOpen(selected) },
            onOpenProject = { feedback.click(); onOpenProject(selected.projectUrl) },
            onShare = { feedback.click(); onShare(selected) }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { feedback.click(); onBack() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "← " + stringResource(R.string.homebrew_back),
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.homebrew_title),
                        color = palette.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = stringResource(R.string.homebrew_subtitle, packages.size),
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = { feedback.click(); onRefresh() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.homebrew_refresh),
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.homebrew_search)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(8.dp))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CATEGORIES) { entry ->
                    HomebrewChip(
                        label = stringResource(entry.second),
                        selected = category == entry.first,
                        palette = palette,
                        onClick = {
                            feedback.click()
                            category = entry.first
                        }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(QUICK_FILTERS) { entry ->
                    HomebrewChip(
                        label = stringResource(entry.second),
                        selected = quickFilter == entry.first,
                        palette = palette,
                        onClick = {
                            feedback.click()
                            quickFilter = if (quickFilter == entry.first) "" else entry.first
                        }
                    )
                }
                item {
                    Box {
                        HomebrewChip(
                            label = stringResource(
                                R.string.homebrew_sort_label,
                                stringResource(sortLabelRes(sort))
                            ),
                            selected = sort != SORT_NAME,
                            palette = palette,
                            onClick = {
                                feedback.click()
                                sortMenuOpen = true
                            }
                        )
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            SORTS.forEach { entry ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(entry.second)) },
                                    onClick = {
                                        feedback.click()
                                        sort = entry.first
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            when {
                loading && packages.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.homebrew_loading),
                            color = palette.textSecondary,
                            fontSize = 16.sp
                        )
                    }
                }

                packages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.homebrew_error),
                            color = palette.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        if (!error.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = error,
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { feedback.click(); onRefresh() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.selectionCyan
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.homebrew_retry),
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                filtered.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.homebrew_empty),
                            color = palette.textSecondary,
                            fontSize = 15.sp
                        )
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 200.dp),
                        modifier = Modifier.fillMaxSize(),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(filtered, key = { it.name }) { pkg ->
                            val entry = installed[pkg.name]
                            HomebrewCard(
                                pkg = pkg,
                                installedEntry = entry,
                                state = progress[pkg.name],
                                busy = busyName == pkg.name,
                                anyBusy = busyName != null,
                                hasUpdate = pkg.name in updates,
                                palette = palette,
                                onPause = { onPause(pkg) },
                                onResume = { onResume(pkg) },
                                onClick = {
                                    feedback.click()
                                    selectedName = pkg.name
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomebrewChip(
    label: String,
    selected: Boolean,
    palette: SwitchPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) palette.selectionCyan else palette.surfaceAlt)
            .border(
                1.dp,
                if (selected) palette.selectionCyan else palette.border,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HomebrewCard(
    pkg: HomebrewPackage,
    installedEntry: HomebrewManager.Installed?,
    state: HomebrewDownloadState?,
    busy: Boolean,
    anyBusy: Boolean,
    hasUpdate: Boolean,
    palette: SwitchPalette,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onClick: () -> Unit
) {
    val icon = rememberRemoteBitmap(HomebrewRepo.iconUrl(pkg), 160)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon.asImageBitmap(),
                    contentDescription = pkg.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Text(
                    text = "…",
                    color = palette.textSecondary,
                    fontSize = 22.sp
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = pkg.title,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.homebrew_by, pkg.author, pkg.version),
            color = palette.textSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (hasUpdate && installedEntry != null) {
            Spacer(Modifier.height(4.dp))
            HomebrewUpdateBadge(
                installedVersion = installedEntry.version,
                catalogVersion = pkg.version,
                palette = palette,
                compact = true
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(categoryLabelRes(pkg.category)),
                color = palette.labelBlue,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatSize(pkg.filesizeKb),
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        }
        Text(
            text = if (pkg.updated.isNotBlank()) {
                stringResource(R.string.homebrew_date, pkg.updated)
            } else {
                stringResource(R.string.homebrew_no_date)
            },
            color = if (pkg.updated.isNotBlank()) palette.textSecondary else palette.accentRed,
            fontSize = 11.sp,
            fontWeight = if (pkg.updated.isNotBlank()) FontWeight.Normal else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        when {
            state != null -> {
                HomebrewProgressBlock(
                    state = state,
                    busy = busy,
                    canResume = !anyBusy,
                    palette = palette,
                    compact = true,
                    onPause = onPause,
                    onResume = onResume
                )
            }

            !pkg.isInstallable -> {
                Text(
                    text = stringResource(R.string.homebrew_console_only),
                    color = palette.accentRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            hasUpdate -> {
                Text(
                    text = stringResource(R.string.homebrew_update),
                    color = palette.labelBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            installedEntry != null -> {
                Text(
                    text = stringResource(R.string.homebrew_installed),
                    color = palette.labelBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomebrewDetail(
    pkg: HomebrewPackage,
    installedEntry: HomebrewManager.Installed?,
    state: HomebrewDownloadState?,
    busy: Boolean,
    anyBusy: Boolean,
    hasUpdate: Boolean,
    palette: SwitchPalette,
    onBack: () -> Unit,
    onInstall: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onUninstall: () -> Unit,
    onOpen: () -> Unit,
    onOpenProject: () -> Unit,
    onShare: () -> Unit
) {
    val icon = rememberRemoteBitmap(HomebrewRepo.iconUrl(pkg), 220)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "← " + stringResource(R.string.homebrew_back),
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (icon != null) {
                        Image(
                            bitmap = icon.asImageBitmap(),
                            contentDescription = pkg.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Text(text = "…", color = palette.textSecondary, fontSize = 22.sp)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pkg.title,
                        color = palette.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = stringResource(R.string.homebrew_by, pkg.author, pkg.version),
                        color = palette.textSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(categoryLabelRes(pkg.category)) +
                            " · " + formatSize(pkg.filesizeKb) +
                            " · " + stringResource(
                                R.string.homebrew_downloads,
                                formatCount(pkg.downloads)
                            ),
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = if (pkg.updated.isNotBlank()) {
                            stringResource(R.string.homebrew_date, pkg.updated)
                        } else {
                            stringResource(R.string.homebrew_no_date)
                        },
                        color = if (pkg.updated.isNotBlank()) {
                            palette.textSecondary
                        } else {
                            palette.accentRed
                        },
                        fontSize = 12.sp,
                        fontWeight = if (pkg.updated.isNotBlank()) {
                            FontWeight.Normal
                        } else {
                            FontWeight.SemiBold
                        }
                    )
                    if (pkg.license.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.homebrew_license, pkg.license),
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (installedEntry != null) {
                        Spacer(Modifier.height(4.dp))
                        if (hasUpdate) {
                            HomebrewUpdateBadge(
                                installedVersion = installedEntry.version,
                                catalogVersion = pkg.version,
                                palette = palette,
                                compact = false
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.homebrew_installed) +
                                    " " + installedEntry.version,
                                color = palette.labelBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (state != null) {
                HomebrewProgressBlock(
                    state = state,
                    busy = busy,
                    canResume = !anyBusy,
                    palette = palette,
                    compact = false,
                    onPause = onPause,
                    onResume = onResume
                )
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pkg.isInstallable) {
                    val label = when {
                        installedEntry == null -> R.string.homebrew_install
                        hasUpdate -> R.string.homebrew_update
                        else -> R.string.homebrew_reinstall
                    }
                    Button(
                        onClick = onInstall,
                        enabled = !anyBusy && state?.paused != true,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.selectionCyan
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(label),
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                if (installedEntry != null) {
                    OutlinedButton(
                        onClick = onOpen,
                        enabled = !anyBusy,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.homebrew_open),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                    OutlinedButton(
                        onClick = onUninstall,
                        enabled = !anyBusy,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.homebrew_uninstall),
                            color = palette.accentRed,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
                if (pkg.projectUrl.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onOpenProject,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.homebrew_project),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.homebrew_share),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }

            if (!pkg.isInstallable) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.homebrew_console_only_note),
                    color = palette.accentRed,
                    fontSize = 12.sp
                )
            }

            if (pkg.screens > 0) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.homebrew_screenshots),
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(pkg.screens) { index ->
                        HomebrewScreenshot(
                            url = HomebrewRepo.screenshotUrl(pkg.name, index + 1),
                            palette = palette
                        )
                    }
                }
            }

            val detailsText = pkg.details.ifBlank { pkg.description }
            if (detailsText.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.homebrew_details),
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = detailsText.replace("\\n", "\n"),
                    color = palette.textPrimary,
                    fontSize = 13.sp
                )
            }

            val changelog = pkg.changelog.replace("\\n", "\n").trim()
            if (changelog.isNotBlank() && changelog.lowercase(Locale.ROOT) != "n/a") {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.homebrew_changelog),
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = changelog,
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun HomebrewUpdateBadge(
    installedVersion: String,
    catalogVersion: String,
    palette: SwitchPalette,
    compact: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.labelBlue.copy(alpha = 0.16f))
            .border(1.dp, palette.labelBlue, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (compact) {
                stringResource(R.string.homebrew_update_available, installedVersion, catalogVersion)
            } else {
                stringResource(
                    R.string.homebrew_update_available_banner,
                    installedVersion,
                    catalogVersion
                )
            },
            color = palette.labelBlue,
            fontSize = if (compact) 11.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomebrewProgressBlock(
    state: HomebrewDownloadState,
    busy: Boolean,
    canResume: Boolean,
    palette: SwitchPalette,
    compact: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit
) {
    val downloading = state.stage == HomebrewManager.InstallStage.DOWNLOADING
    val barHeight = if (compact) 4.dp else 6.dp
    if (downloading && state.total > 0L) {
        LinearProgressIndicator(
            progress = state.percent / 100f,
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(2.dp)),
            color = palette.selectionCyan,
            trackColor = palette.surfaceAlt
        )
    } else {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(2.dp)),
            color = palette.selectionCyan,
            trackColor = palette.surfaceAlt
        )
    }
    Spacer(Modifier.height(4.dp))
    val stageText = when {
        state.paused -> stringResource(R.string.homebrew_paused_progress, state.percent)
        downloading -> if (state.total > 0L) {
            stringResource(
                R.string.homebrew_stage_downloading_size,
                state.percent,
                formatBytes(state.downloaded),
                formatBytes(state.total)
            )
        } else {
            stringResource(R.string.homebrew_stage_downloading_percent, state.percent)
        }
        state.stage == HomebrewManager.InstallStage.VERIFYING ->
            stringResource(R.string.homebrew_stage_verifying)
        else -> stringResource(R.string.homebrew_stage_installing)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stageText,
            color = palette.textSecondary,
            fontSize = if (compact) 11.sp else 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (state.paused) {
            TextButton(
                onClick = onResume,
                enabled = canResume,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = stringResource(R.string.homebrew_resume),
                    color = palette.selectionCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (busy) {
            TextButton(
                onClick = onPause,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = stringResource(R.string.homebrew_pause),
                    color = palette.selectionCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HomebrewScreenshot(url: String, palette: SwitchPalette) {
    val bitmap = rememberRemoteBitmap(url, 720, 16f / 9f)
    Box(
        modifier = Modifier
            .width(280.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceAlt)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "…", color = palette.textSecondary, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun rememberRemoteBitmap(
    url: String,
    size: Int,
    aspectRatio: Float? = null
): Bitmap? {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, url, size) {
        value = if (url.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val builder = ImageRequest.Builder(context)
                        .data(url)
                        .allowHardware(false)
                    builder.size(if (aspectRatio != null) (size * aspectRatio).toInt() else size, size)
                    val result = context.imageLoader.execute(builder.build())
                    (result.drawable as? BitmapDrawable)?.bitmap
                }.getOrNull()
            }
        }
    }
    return bitmap
}
