// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

module;

#include <optional>
#include <string>
#include <string_view>

export module common.net;

export namespace Common::Net {

// Make a request, and return the response body if applicable.
std::optional<std::string> MakeRequest(const std::string &url);
std::optional<std::string> MakeRequest(const std::string_view url);

bool HeadRequest(const std::string &url);

}
