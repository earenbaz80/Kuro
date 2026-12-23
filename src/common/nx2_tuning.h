// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

#pragma once

#include <cstdlib>

#if defined(__ANDROID__)
#include <sys/system_properties.h>
#endif

namespace Common::Nx2Tuning {

// Reads an integer tuning knob from an environment variable, or from an Android system property
// (`debug.eden.*`, set with `adb shell setprop`) when running on Android. Returns `fallback` if
// neither is set, so memory settings can be tried on a device without rebuilding.
inline int GetInt(const char* env_name, const char* prop_name, int fallback) {
    if (env_name != nullptr) {
        if (const char* value = std::getenv(env_name); value != nullptr && value[0] != '\0') {
            return std::atoi(value);
        }
    }
#if defined(__ANDROID__)
    if (prop_name != nullptr) {
        char value[PROP_VALUE_MAX]{};
        if (__system_property_get(prop_name, value) > 0 && value[0] != '\0') {
            return std::atoi(value);
        }
    }
#else
    (void)prop_name;
#endif
    return fallback;
}

} // namespace Common::Nx2Tuning
