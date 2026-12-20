// SPDX-FileCopyrightText: Copyright 2026 SwitchOS UI authors
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Diagnostic crash handler. It is compiled only when KURO_CRASH_HANDLER is set:
//   -DKURO_CRASH_HANDLER=ON
//
// The handlers are installed from a library constructor, before Eden's NCE
// handlers. Eden keeps the action it finds as its "original" action, so every
// fault Eden cannot handle comes back here. We print the trace to logcat and to
// a file in the app folder, then give the signal back to the action that was
// there before us.
//
// logcat needs no root. Read it with:
//   adb logcat -d -s KuroCrash
// Or read the file with:
//   adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log

#ifdef KURO_CRASH_HANDLER

#include <android/log.h>
#include <dlfcn.h>
#include <fcntl.h>
#include <signal.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <unwind.h>

#include <cinttypes>
#include <cstdarg>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>

namespace {

constexpr const char* kTag = "KuroCrash";
constexpr const char* kCrashFile = "/data/user/0/dev.eden.eden_emulator.debug/kuro_crash.log";
constexpr int kMaxFrames = 64;
constexpr int kMaxSignals = 8;

struct SavedAction {
    int signal = 0;
    struct sigaction action {};
    bool previous_is_art = false;
};

SavedAction g_saved[kMaxSignals];
int g_saved_count = 0;

// ART overrides sigaction (libsigchain). Eden bypasses it by calling the libc
// symbol directly, so we must do the same or Eden will not see our handler.
using SigActionFn = int (*)(int, const struct sigaction*, struct sigaction*);
SigActionFn g_sigaction = nullptr;

SigActionFn ResolveLibcSigAction() {
    void* libc = dlopen("libc.so", RTLD_NOW);
    void* symbol = libc != nullptr ? dlsym(libc, "sigaction") : nullptr;
    if (symbol == nullptr) {
        symbol = dlsym(RTLD_DEFAULT, "sigaction");
    }
    return reinterpret_cast<SigActionFn>(symbol);
}

int RawSigAction(int sig, const struct sigaction* act, struct sigaction* oldact) {
    if (g_sigaction == nullptr) {
        return sigaction(sig, act, oldact);
    }
    return g_sigaction(sig, act, oldact);
}

void WriteCrashFile(const char* text, size_t length) {
    // Raw syscall: safe inside a signal handler.
    const long fd = syscall(SYS_openat, AT_FDCWD, kCrashFile, O_WRONLY | O_CREAT | O_APPEND,
                            0600);
    if (fd < 0) {
        return;
    }
    syscall(SYS_write, fd, text, length);
    syscall(SYS_close, fd);
}

void LogLine(const char* format, ...) {
    char buffer[320];
    va_list args;
    va_start(args, format);
    const int length = vsnprintf(buffer, sizeof(buffer) - 1, format, args);
    va_end(args);
    if (length < 0) {
        return;
    }
    const size_t size = static_cast<size_t>(length) < sizeof(buffer) - 1
                            ? static_cast<size_t>(length)
                            : sizeof(buffer) - 1;
    buffer[size] = '\0';
    __android_log_write(ANDROID_LOG_FATAL, kTag, buffer);
    buffer[size] = '\n';
    WriteCrashFile(buffer, size + 1);
}

const char* SignalName(int sig) {
    switch (sig) {
    case SIGSEGV:
        return "SIGSEGV";
    case SIGBUS:
        return "SIGBUS";
    case SIGABRT:
        return "SIGABRT";
    case SIGILL:
        return "SIGILL";
    case SIGFPE:
        return "SIGFPE";
    default:
        return "other";
    }
}

const void* ActionAddress(const struct sigaction& action) {
    return reinterpret_cast<const void*>(action.sa_sigaction);
}

bool IsArtHandler(const void* address) {
    if (address == nullptr) {
        return false;
    }
    Dl_info info {};
    if (dladdr(address, &info) == 0 || info.dli_fname == nullptr) {
        return false;
    }
    return strstr(info.dli_fname, "libsigchain.so") != nullptr ||
           strstr(info.dli_fname, "libart.so") != nullptr;
}

bool IsArtModuleName(const char* name) {
    if (name == nullptr) {
        return false;
    }
    return strstr(name, "libart.so") != nullptr || strstr(name, ".oat") != nullptr ||
           strstr(name, ".art") != nullptr;
}

// ART handles SIGSEGV/SIGBUS faults that occur in its own JIT/oat code or in a
// libc call started by ART (for example, null checks in compiled Java code).
// Those faults arrive with libsigchain as the previous handler. They are
// expected and handled by ART, so they must not be logged as crashes.
bool IsArtManagedFault(const SavedAction& saved, uintptr_t fault_pc, uintptr_t fault_lr) {
    if (!saved.previous_is_art || fault_pc == 0) {
        return false;
    }
    Dl_info info {};
    if (dladdr(reinterpret_cast<void*>(fault_pc), &info) == 0 || info.dli_fbase == nullptr ||
        info.dli_fname == nullptr) {
        return true;
    }
    if (IsArtModuleName(info.dli_fname)) {
        return true;
    }
    if (fault_lr != 0) {
        Dl_info lr_info {};
        if (dladdr(reinterpret_cast<void*>(fault_lr), &lr_info) == 0 ||
            lr_info.dli_fbase == nullptr || lr_info.dli_fname == nullptr) {
            return true;
        }
        if (IsArtModuleName(lr_info.dli_fname)) {
            return true;
        }
    }
    return false;
}

void DescribeAction(const void* address, const char* prefix, int sig, int flags) {
    Dl_info info {};
    if (address != nullptr && dladdr(address, &info) != 0 && info.dli_fbase != nullptr) {
        const char* name = info.dli_fname != nullptr ? info.dli_fname : "?";
        const char* slash = strrchr(name, '/');
        const auto offset =
            reinterpret_cast<uintptr_t>(address) - reinterpret_cast<uintptr_t>(info.dli_fbase);
        LogLine("%s %s: handler=%p %s+0x%" PRIxPTR " flags=0x%x", prefix, SignalName(sig),
                address, slash != nullptr ? slash + 1 : name, offset, flags);
    } else {
        LogLine("%s %s: handler=%p flags=0x%x", prefix, SignalName(sig), address, flags);
    }
}

void DescribeCurrentAction(int sig, const char* prefix) {
    struct sigaction current {};
    if (RawSigAction(sig, nullptr, &current) != 0) {
        return;
    }
    DescribeAction(ActionAddress(current), prefix, sig, current.sa_flags);
}

struct TraceState {
    uintptr_t pcs[kMaxFrames] {};
    int count = 0;
    int skip = 1;
};

_Unwind_Reason_Code CollectFrame(struct _Unwind_Context* context, void* argument) {
    auto* state = static_cast<TraceState*>(argument);
    const auto pc = static_cast<uintptr_t>(_Unwind_GetIP(context));
    if (pc == 0) {
        return _URC_NO_REASON;
    }
    if (state->skip > 0) {
        --state->skip;
        return _URC_NO_REASON;
    }
    if (state->count >= kMaxFrames) {
        return _URC_END_OF_STACK;
    }
    state->pcs[state->count++] = pc;
    return _URC_NO_REASON;
}

void RestoreSavedHandlers() {
    for (int i = 0; i < g_saved_count; ++i) {
        RawSigAction(g_saved[i].signal, &g_saved[i].action, nullptr);
    }
}

void Handler(int sig, siginfo_t* info, void* raw_context) {
    uintptr_t fault_pc = 0;
    uintptr_t fault_lr = 0;
#if defined(__aarch64__)
    if (raw_context != nullptr) {
        auto* context = static_cast<ucontext_t*>(raw_context);
        fault_pc = context->uc_mcontext.pc;
        fault_lr = context->uc_mcontext.regs[30];
    }
#endif

    const SavedAction* saved = nullptr;
    for (int i = 0; i < g_saved_count; ++i) {
        if (g_saved[i].signal == sig) {
            saved = &g_saved[i];
            break;
        }
    }

    if (saved == nullptr || !IsArtManagedFault(*saved, fault_pc, fault_lr)) {
        // First line: this one only uses write(), so it survives almost anything.
        LogLine("FATAL %s(%d) code=%d fault=%p tid=%d", SignalName(sig), sig,
                info ? info->si_code : -1, info ? info->si_addr : nullptr,
                static_cast<int>(syscall(SYS_gettid)));

#if defined(__aarch64__)
        if (raw_context != nullptr) {
            auto* context = static_cast<ucontext_t*>(raw_context);
            LogLine("pc=%p lr=%p sp=%p", reinterpret_cast<void*>(context->uc_mcontext.pc),
                    reinterpret_cast<void*>(context->uc_mcontext.regs[30]),
                    reinterpret_cast<void*>(context->uc_mcontext.sp));
        }
#endif

        LogLine("handler was ours, installed at %p",
                reinterpret_cast<const void*>(&Handler));
        DescribeCurrentAction(sig, "current action for this signal:");

        TraceState state;
        _Unwind_Backtrace(&CollectFrame, &state);

        LogLine("frames=%d", state.count);
        for (int i = 0; i < state.count; ++i) {
            const auto pc = state.pcs[i];
            Dl_info info_module {};
            if (dladdr(reinterpret_cast<void*>(pc), &info_module) != 0 &&
                info_module.dli_fbase != nullptr) {
                const char* name = info_module.dli_fname != nullptr ? info_module.dli_fname : "?";
                const char* slash = strrchr(name, '/');
                const auto offset = pc - reinterpret_cast<uintptr_t>(info_module.dli_fbase);
                LogLine("#%02d %s+0x%" PRIxPTR " pc=0x%" PRIxPTR " base=0x%" PRIxPTR, i,
                        slash != nullptr ? slash + 1 : name, offset, pc,
                        reinterpret_cast<uintptr_t>(info_module.dli_fbase));
            } else {
                LogLine("#%02d ? pc=0x%" PRIxPTR, i, pc);
            }
        }
    }

    // Pass the signal to the action that was there before us. Call it directly
    // with the same siginfo and context, so handlers that inspect the fault
    // (ART, Eden NCE) see the original cause and not a synthetic tgkill.
    for (int i = 0; i < g_saved_count; ++i) {
        if (g_saved[i].signal != sig) {
            continue;
        }
        const struct sigaction& previous = g_saved[i].action;
        if ((previous.sa_flags & SA_SIGINFO) != 0) {
            if (previous.sa_sigaction != nullptr) {
                previous.sa_sigaction(sig, info, raw_context);
                return;
            }
        } else {
            if (previous.sa_handler == SIG_IGN) {
                return;
            }
            if (previous.sa_handler != SIG_DFL && previous.sa_handler != nullptr) {
                previous.sa_handler(sig);
                return;
            }
        }
        break;
    }

    // No previous handler: put the old action back and re-raise.
    RestoreSavedHandlers();
    syscall(SYS_tgkill, getpid(), static_cast<pid_t>(syscall(SYS_gettid)), sig);
}

void Install() {
    static const int signals[] = {SIGSEGV, SIGBUS, SIGABRT, SIGILL, SIGFPE};

    g_sigaction = ResolveLibcSigAction();
    LogLine("installing crash handler (Handler=%p, raw sigaction=%p)",
            reinterpret_cast<const void*>(&Handler), reinterpret_cast<void*>(g_sigaction));

    for (const int sig : signals) {
        if (g_saved_count >= kMaxSignals) {
            break;
        }
        if (RawSigAction(sig, nullptr, &g_saved[g_saved_count].action) != 0) {
            continue;
        }
        g_saved[g_saved_count].signal = sig;
        g_saved[g_saved_count].previous_is_art =
            IsArtHandler(ActionAddress(g_saved[g_saved_count].action));
        DescribeAction(ActionAddress(g_saved[g_saved_count].action), "previous action:", sig,
                       g_saved[g_saved_count].action.sa_flags);

        struct sigaction action {};
        action.sa_sigaction = &Handler;
        action.sa_flags = SA_SIGINFO | SA_ONSTACK;
        sigemptyset(&action.sa_mask);

        if (RawSigAction(sig, &action, nullptr) == 0) {
            ++g_saved_count;
        }
    }

    LogLine("crash handler ready for %d signals", g_saved_count);
    for (const int sig : signals) {
        DescribeCurrentAction(sig, "after install:");
    }
}

// SDL3 already defines JNI_OnLoad for this library, so install the handler from a
// library constructor instead. It runs at load time, before Eden's NCE handlers.
__attribute__((constructor)) void KuroCrashHandlerOnLoad() {
    Install();
}

} // namespace

#endif
