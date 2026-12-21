// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

#pragma once

#include <format>
#include <string>
#include <string_view>

namespace Common {

template <typename Range>
std::string JoinToString(const Range& range, std::string_view separator) {
    std::string out;
    bool first = true;
    for (const auto& value : range) {
        if (!first) {
            out += separator;
        }
        first = false;
        out += std::format("{}", value);
    }
    return out;
}

template <typename Range>
std::string JoinHexBytes(const Range& range) {
    std::string out;
    for (const auto& value : range) {
        out += std::format("{:02x}", static_cast<unsigned int>(value));
    }
    return out;
}

} // namespace Common
