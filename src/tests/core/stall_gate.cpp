// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

#include <catch2/catch_test_macros.hpp>

#include <atomic>
#include <chrono>
#include <condition_variable>
#include <mutex>
#include <thread>
#include <vector>

#include "core/arm/arm_interface.h"

TEST_CASE("StallGate[WaitReturnsImmediatelyWithNoStalls]", "[core]") {
    Core::StallGate gate;

    REQUIRE(gate.stalls.load() == 0);
    gate.Wait();
    REQUIRE(gate.stalls.load() == 0);
}

TEST_CASE("StallGate[WaitBlocksUntilAllStallsEnd]", "[core]") {
    Core::StallGate gate;
    gate.Begin();
    gate.Begin();

    std::mutex done_mutex;
    std::condition_variable done_cv;
    bool done = false;
    std::atomic<bool> started{false};

    std::thread waiter([&] {
        started.store(true, std::memory_order_release);
        gate.Wait();
        std::lock_guard lock{done_mutex};
        done = true;
        done_cv.notify_all();
    });

    while (!started.load(std::memory_order_acquire)) {
        std::this_thread::yield();
    }

    bool done_before_end = false;
    bool done_after_first_end = false;
    {
        std::unique_lock lock{done_mutex};
        done_before_end = done_cv.wait_for(lock, std::chrono::milliseconds{50},
                                           [&] { return done; });
        lock.unlock();

        gate.End();

        lock.lock();
        done_after_first_end = done_cv.wait_for(lock, std::chrono::milliseconds{50},
                                                [&] { return done; });
    }

    gate.End();

    bool done_after_final_end = false;
    {
        std::unique_lock lock{done_mutex};
        done_after_final_end = done_cv.wait_for(lock, std::chrono::seconds{2},
                                                [&] { return done; });
    }

    waiter.join();

    REQUIRE_FALSE(done_before_end);
    REQUIRE_FALSE(done_after_first_end);
    REQUIRE(done_after_final_end);
    REQUIRE(gate.stalls.load() == 0);
}

TEST_CASE("StallGate[EndWakesAllWaiters]", "[core]") {
    Core::StallGate gate;
    gate.Begin();

    constexpr int waiter_count = 3;
    std::atomic<int> ready{0};
    std::atomic<int> woken{0};
    std::vector<std::thread> waiters;
    waiters.reserve(waiter_count);

    for (int i = 0; i < waiter_count; ++i) {
        waiters.emplace_back([&] {
            ready.fetch_add(1, std::memory_order_release);
            gate.Wait();
            woken.fetch_add(1, std::memory_order_release);
        });
    }

    while (ready.load(std::memory_order_acquire) < waiter_count) {
        std::this_thread::yield();
    }
    std::this_thread::sleep_for(std::chrono::milliseconds{50});

    const int woken_before_end = woken.load(std::memory_order_acquire);
    gate.End();
    for (auto& waiter : waiters) {
        waiter.join();
    }

    REQUIRE(woken_before_end == 0);
    REQUIRE(woken.load(std::memory_order_acquire) == waiter_count);
}
