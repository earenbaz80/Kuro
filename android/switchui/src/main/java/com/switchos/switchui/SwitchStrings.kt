// SPDX-FileCopyrightText: Copyright 2026 Kuro UI authors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.switchos.switchui

/** Translations of the Home Menu and Settings for every language Kuro ships. */
internal object SwitchStrings {
    private val keys = listOf(
        "Profiles",
        "Start game",
        "Add games",
        "Search",
        "Order: ",
        "Controllers",
        "Settings",
        "No games in the library",
        "No games match",
        "Use the orange button to add a folder",
        "Options",
        "Search games",
        "Folder",
        "Close",
        "Left Joy-Con",
        "Right Joy-Con",
        "Controller",
        "Recent",
        "Back",
        "System Settings",
        "Appearance",
        "Basic White",
        "Basic Black",
        "Language",
        "Audio",
        "System sounds",
        "Home background",
        "Animated",
        "Image",
        "Off",
        "Hexagons",
        "Neon",
        "Rain",
        "Choose background image",
        "Game covers",
        "Current",
        "Small",
        "Carousel",
        "Emulation",
        "Core",
        "Version",
        "Firmware",
        "Graphics and game settings",
        "Charging",
        "Bars and controllers",
        "Translucent",
        "Transparent",
        "Icons only",
        "Power off",
        "System",
        "Bars",
        "Album",
        "Multiplayer",
        "Follow system",
        "Controls",
        "Data",
        "Application",
        "Information",
        "Empty",
        "Enter a value",
        "Cancel",
        "Save",
        "Warning",
    )

    private val powerOffLabels: Map<SwitchLanguage, String> = mapOf(
        SwitchLanguage.AR to "إيقاف التشغيل",
        SwitchLanguage.CKB to "کوژاندنەوە",
        SwitchLanguage.CS to "Vypnout",
        SwitchLanguage.DE to "Ausschalten",
        SwitchLanguage.FA to "خاموش کردن",
        SwitchLanguage.FR to "Éteindre",
        SwitchLanguage.HE to "כיבוי",
        SwitchLanguage.HU to "Kikapcsolás",
        SwitchLanguage.ID to "Matikan",
        SwitchLanguage.IT to "Spegni",
        SwitchLanguage.JA to "電源を切る",
        SwitchLanguage.KO to "전원 끄기",
        SwitchLanguage.NB to "Slå av",
        SwitchLanguage.PL to "Wyłącz",
        SwitchLanguage.PT_BR to "Desligar",
        SwitchLanguage.PT_PT to "Desligar",
        SwitchLanguage.RU to "Выключить",
        SwitchLanguage.SR to "Искључи",
        SwitchLanguage.TH to "ปิดเครื่อง",
        SwitchLanguage.UK to "Вимкнути",
        SwitchLanguage.VI to "Tắt máy",
        SwitchLanguage.ZH_CN to "关机",
        SwitchLanguage.ZH_TW to "關機",
    )

    private val tables: Map<SwitchLanguage, List<String>> = switchStringTables

    private val extraTranslations: Map<SwitchLanguage, Map<String, String>> =
        switchStringExtraTranslations

    fun translate(lang: SwitchLanguage, key: String): String? {
        if (key == "Power off") return powerOffLabels[lang]
        extraTranslations[lang]?.get(key)?.let { return it }
        val index = keys.indexOf(key)
        if (index < 0) return null
        return tables[lang]?.getOrNull(index)
    }
}
