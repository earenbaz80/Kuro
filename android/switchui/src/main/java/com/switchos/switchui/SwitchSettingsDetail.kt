// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt

/** One option of a [SwitchSettingControl.Choice]. */
data class SwitchSettingChoice(
    val value: Int,
    val label: String
)

/** UI control of one row in [SwitchSettingsDetailScreen]. */
sealed interface SwitchSettingControl {
    data class Toggle(val checked: Boolean) : SwitchSettingControl
    data class Choice(
        val value: Int,
        val choices: List<SwitchSettingChoice>,
        val warningValues: Set<Int> = emptySet(),
        val warning: String = ""
    ) : SwitchSettingControl
    data class Slider(
        val value: Int,
        val min: Int,
        val max: Int,
        val unit: String = "",
        val format: ((Int) -> String)? = null
    ) : SwitchSettingControl
    data class Text(
        val value: String,
        val numeric: Boolean = false,
        val hint: String = "",
        val min: Int? = null,
        val max: Int? = null,
        val validate: (String) -> Boolean = { true },
        val error: String = ""
    ) : SwitchSettingControl
    data class Value(val value: String) : SwitchSettingControl
    data class Action(val label: String = "") : SwitchSettingControl
    data object Info : SwitchSettingControl
}

/** One setting row. The app owns the backend value; the screen only reports actions. */
data class SwitchSettingEntry(
    val id: String,
    val title: String,
    val description: String = "",
    val control: SwitchSettingControl,
    val enabled: Boolean = true,
    val hasOptions: Boolean = false
)

/** A titled group of [SwitchSettingEntry] rows. An empty title starts the list without header. */
data class SwitchSettingsSection(
    val title: String = "",
    val entries: List<SwitchSettingEntry>
)

/**
 * Native settings detail screen in the SwitchUI style.
 *
 * Used by the settings sections that already live in Compose. The callbacks go to the
 * app, which reads and writes the value through Kuro's settings backend.
 */
@Composable
fun SwitchSettingsDetailScreen(
    title: String,
    sections: List<SwitchSettingsSection>,
    themeMode: SwitchThemeMode,
    lang: SwitchLanguage = SwitchLanguage.ES,
    onBack: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onChoice: (String, Int) -> Unit,
    onSlider: (String, Int) -> Unit,
    onText: (String, String) -> Unit,
    onValueClick: (String) -> Unit,
    onOptionsClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = paletteFor(themeMode)
    var choiceEntry by remember { mutableStateOf<SwitchSettingEntry?>(null) }
    var textEntry by remember { mutableStateOf<SwitchSettingEntry?>(null) }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SwitchIcons.ArrowBack,
                            contentDescription = t(lang, "Atrás", "Back"),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 23.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            sections.forEach { section ->
                if (section.title.isNotBlank()) {
                    item(key = "header_" + section.title) {
                        Text(
                            text = section.title,
                            color = palette.textSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, bottom = 2.dp)
                        )
                    }
                }
                items(section.entries, key = { it.id }) { entry ->
                    SwitchSettingRow(
                        palette = palette,
                        entry = entry,
                        lang = lang,
                        onToggle = onToggle,
                        onChoiceClick = { choiceEntry = entry },
                        onTextClick = {
                            textEntry = entry
                        },
                        onSlider = onSlider,
                        onValueClick = onValueClick,
                        onOptionsClick = { onOptionsClick(entry.id) }
                    )
                }
            }
        }

        choiceEntry?.let { entry ->
            val control = entry.control as? SwitchSettingControl.Choice
            if (control != null) {
                ChoiceDialog(
                    palette = palette,
                    entry = entry,
                    control = control,
                    lang = lang,
                    onDismiss = { choiceEntry = null },
                    onSelected = { value ->
                        choiceEntry = null
                        onChoice(entry.id, value)
                    }
                )
            }
        }

        textEntry?.let { entry ->
            val control = entry.control as? SwitchSettingControl.Text
            if (control != null) {
                TextDialog(
                    palette = palette,
                    entry = entry,
                    control = control,
                    lang = lang,
                    onDismiss = { textEntry = null },
                    onSave = { value ->
                        textEntry = null
                        onText(entry.id, value)
                    }
                )
            }
        }
    }
}

@Composable
private fun SwitchSettingRow(
    palette: SwitchPalette,
    entry: SwitchSettingEntry,
    lang: SwitchLanguage,
    onToggle: (String, Boolean) -> Unit,
    onChoiceClick: () -> Unit,
    onTextClick: () -> Unit,
    onSlider: (String, Int) -> Unit,
    onValueClick: (String) -> Unit,
    onOptionsClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val alpha = if (entry.enabled) 1f else 0.45f
    val baseModifier = Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(palette.surfaceAlt)
        .border(1.dp, palette.border, shape)

    val control = entry.control
    if (control is SwitchSettingControl.Slider) {
        SliderRow(
            palette = palette,
            entry = entry,
            control = control,
            alpha = alpha,
            onSlider = onSlider,
            modifier = baseModifier
        )
        return
    }

    val onClick = when (control) {
        is SwitchSettingControl.Toggle -> {
            { onToggle(entry.id, !control.checked) }
        }
        is SwitchSettingControl.Choice -> onChoiceClick
        is SwitchSettingControl.Text -> onTextClick
        is SwitchSettingControl.Value, is SwitchSettingControl.Action -> {
            { onValueClick(entry.id) }
        }
        else -> null
    }
    Row(
        modifier = baseModifier
            .alpha(alpha)
            .then(
                if (entry.enabled && onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingTitle(palette, entry, Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        when (control) {
            is SwitchSettingControl.Toggle -> SwitchToggle(
                checked = control.checked,
                palette = palette
            )
            is SwitchSettingControl.Choice -> {
                val label = control.choices
                    .firstOrNull { it.value == control.value }
                    ?.label
                    ?: control.value.toString()
                ControlValueText(palette, label, control.choices.size > 1)
            }
            is SwitchSettingControl.Text -> {
                ControlValueText(
                    palette,
                    control.value.ifBlank { t(lang, "Vacío", "Empty") },
                    true
                )
            }
            is SwitchSettingControl.Value -> {
                ControlValueText(palette, control.value, true)
            }
            is SwitchSettingControl.Action -> {
                ControlValueText(palette, control.label, true)
            }
            else -> Unit
        }
        if (entry.hasOptions && entry.enabled) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOptionsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SwitchIcons.Settings,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingTitle(
    palette: SwitchPalette,
    entry: SwitchSettingEntry,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = entry.title,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        if (entry.description.isNotBlank()) {
            Text(
                text = entry.description,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun ControlValueText(
    palette: SwitchPalette,
    value: String,
    showChevron: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.widthIn(max = 160.dp)
    ) {
        Text(
            text = value,
            color = palette.selectionCyan,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (showChevron) {
            Icon(
                imageVector = SwitchIcons.ChevronRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SwitchToggle(
    checked: Boolean,
    palette: SwitchPalette
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(26.dp)
            .clip(shape)
            .background(if (checked) palette.selectionCyan else palette.border.copy(alpha = 0.7f)),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) Color.White else palette.surface)
        )
    }
}

@Composable
private fun SliderRow(
    palette: SwitchPalette,
    entry: SwitchSettingEntry,
    control: SwitchSettingControl.Slider,
    alpha: Float,
    onSlider: (String, Int) -> Unit,
    modifier: Modifier
) {
    var local by remember(entry.id, control.value) {
        mutableStateOf(control.value.coerceIn(control.min, control.max).toFloat())
    }
    Column(
        modifier = modifier
            .alpha(alpha)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingTitle(palette, entry, Modifier.weight(1f))
            val position = local.roundToInt()
            Text(
                text = control.format?.invoke(position) ?: (position.toString() + control.unit),
                color = palette.selectionCyan,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            valueRange = control.min.toFloat()..control.max.toFloat(),
            enabled = entry.enabled,
            onValueChangeFinished = { onSlider(entry.id, local.roundToInt()) },
            colors = SliderDefaults.colors(
                thumbColor = palette.selectionCyan,
                activeTrackColor = palette.selectionCyan,
                inactiveTrackColor = palette.border,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )
    }
}

@Composable
private fun ChoiceDialog(
    palette: SwitchPalette,
    entry: SwitchSettingEntry,
    control: SwitchSettingControl.Choice,
    lang: SwitchLanguage,
    onDismiss: () -> Unit,
    onSelected: (Int) -> Unit
) {
    var warningValue by remember(entry.id) { mutableStateOf<Int?>(null) }
    val warned = warningValue
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.border, shape)
                .padding(vertical = 10.dp)
        ) {
            Text(
                text = if (warned != null) {
                    t(lang, "Advertencia", "Warning")
                } else {
                    entry.title
                },
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
            if (warned != null) {
                Text(
                    text = control.warning,
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp)
                ) {
                    control.choices.forEach { choice ->
                        val selected = choice.value == control.value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) {
                                        palette.selectionCyan.copy(alpha = 0.14f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable {
                                    if (choice.value in control.warningValues &&
                                        control.warning.isNotBlank()
                                    ) {
                                        warningValue = choice.value
                                    } else {
                                        onSelected(choice.value)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = choice.label,
                                color = if (selected) palette.selectionCyan else palette.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palette.selectionCyan)
                                )
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceAlt)
                    .clickable(
                        onClick = if (warned != null) {
                            { onSelected(warned) }
                        } else {
                            onDismiss
                        }
                    )
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (warned != null) "OK" else t(lang, "Cerrar", "Close"),
                    color = palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun TextDialog(
    palette: SwitchPalette,
    entry: SwitchSettingEntry,
    control: SwitchSettingControl.Text,
    lang: SwitchLanguage,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by remember(entry.id) { mutableStateOf(control.value) }
    val trimmed = draft.trim()
    val numericValue = trimmed.toIntOrNull()
    val valid = (if (control.numeric) {
        numericValue != null &&
            (control.min == null || numericValue >= control.min) &&
            (control.max == null || numericValue <= control.max)
    } else {
        true
    }) && control.validate(trimmed)
    val rangeHint = if (control.numeric && control.min != null && control.max != null) {
        "${control.min} - ${control.max}"
    } else {
        ""
    }
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.border, shape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = entry.title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
            if (entry.description.isNotBlank()) {
                Text(
                    text = entry.description,
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceAlt)
                    .border(1.dp, if (valid) palette.border else palette.accentRed, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = control.hint.ifBlank {
                            t(lang, "Escribí un valor", "Enter a value")
                        },
                        color = palette.textSecondary,
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (control.numeric) {
                            KeyboardType.Number
                        } else {
                            KeyboardType.Text
                        }
                    ),
                    cursorBrush = SolidColor(palette.selectionCyan),
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (control.hint.isNotBlank() || rangeHint.isNotBlank() || !valid) {
                val hintText = buildList {
                    if (control.hint.isNotBlank()) add(control.hint)
                    if (rangeHint.isNotBlank()) add(rangeHint)
                }.joinToString(" · ")
                val message = if (!valid && control.error.isNotBlank()) {
                    control.error
                } else {
                    hintText
                }
                if (message.isNotBlank()) {
                    Text(
                        text = message,
                        color = if (valid) palette.textSecondary else palette.accentRed,
                        fontSize = 12.sp
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceAlt)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = t(lang, "Cancelar", "Cancel"),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (valid) palette.selectionCyan else palette.border
                        )
                        .clickable(enabled = valid) { onSave(trimmed) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = t(lang, "Guardar", "Save"),
                        color = if (valid) Color.Black else palette.textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
