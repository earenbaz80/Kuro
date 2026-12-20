// SPDX-FileCopyrightText: Copyright 2025 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

// SPDX-FileCopyrightText: 2023 yuzu Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

include(":app")
// Switch UI lives in one place: <workspace>/android/switchui.
// CI can point SWITCHUI_DIR (or -Pswitchui.dir=...) to its checkout of that module.
val switchUiDir = providers.gradleProperty("switchui.dir")
    .orElse(providers.environmentVariable("SWITCHUI_DIR"))
    .orNull
    ?.let { file(it) }
    ?: file("../../../../android/switchui")
require(switchUiDir.isDirectory) {
    "Switch UI module not found at ${switchUiDir.path}. " +
        "Keep it in android/switchui or set SWITCHUI_DIR to that directory."
}
include(":switchui")
project(":switchui").projectDir = switchUiDir
val switchUiDemoDir = switchUiDir.parentFile?.resolve("switchui-demo")
if (switchUiDemoDir != null && switchUiDemoDir.isDirectory) {
    include(":switchui-demo")
    project(":switchui-demo").projectDir = switchUiDemoDir
}

include("Eden")
project(":Eden").projectDir = file("../..")
