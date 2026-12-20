// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

module;

#include <chrono>
#include <optional>
#include <string>
#include <string_view>
#include <utility>

#include "common/logging.h"

#ifdef YUZU_BUNDLED_OPENSSL
#include <openssl/cert.h>
#endif

import hydrocarbon;

module common.net;

namespace Common::Net {

// static constexpr auto DefaultTimeout = std::chrono::seconds{30};
static constexpr auto DefaultConnectTimeout = std::chrono::milliseconds{10000};

std::optional<std::string> MakeRequest(const std::string& url) {
    hydro::RequestOptions opts;
#ifdef YUZU_BUNDLED_OPENSSL
    opts.connect.cert = std::string{kCert};
#endif

    opts.connect.connectionTimeout = DefaultConnectTimeout;

    auto res = hydro::get(url, opts);

    if (!res) {
        LOG_ERROR(Frontend, "Failed to download {}: {}", url, res.error());
        return std::nullopt;
    } else if (res->status_code < hydro::Status::Ok || res->status_code >= hydro::Status::MultipleChoices) {
        LOG_ERROR(Frontend, "Received status code {} for {}", res->status_code, url);
        return std::nullopt;
    }

    return res->body;
}

std::optional<std::string> MakeRequest(const std::string_view url) {
    return MakeRequest(std::string(url));
}

bool HeadRequest(const std::string& url) {
    // TODO: add timeouts
    hydro::RequestOptions opts;
#ifdef YUZU_BUNDLED_OPENSSL
    opts.connect.cert = std::string{kCert};
#endif

    opts.connect.connectionTimeout = DefaultConnectTimeout;

    auto res = hydro::head(url, opts);

    if (!res) {
        LOG_ERROR(Frontend, "Failed to download {}: {}", url, res.error());
        return false;
    } else if (res->status_code < hydro::Status::Ok || res->status_code >= hydro::Status::MultipleChoices) {
        LOG_ERROR(Frontend, "Received status code {} for {}", res->status_code, url);
        return false;
    }

    return true;
}

} // namespace Common::Net
