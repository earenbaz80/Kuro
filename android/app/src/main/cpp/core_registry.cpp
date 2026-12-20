#include "core_registry.hpp"

#include "chip8_core.hpp"

namespace switchos {

namespace {

// This table is the only place that knows which cores exist.
//
// To add the Switch core:
//   1. Create switch_core.cpp with a class that implements IEmulatorCore.
//   2. Add switch_core.cpp to CMakeLists.txt.
//   3. Add a makeSwitch() helper and one line in kEntries below.
//   4. Report its formats in CoreInfo::romExtensions inside its info().
//   5. Add the Kotlin glue branch in EmulatorCores (EmulatorCore.kt).
struct CoreEntry {
    const char* id;
    std::unique_ptr<IEmulatorCore> (*create)();
};

std::unique_ptr<IEmulatorCore> makeChip8() {
    return std::make_unique<Chip8Core>();
}

constexpr CoreEntry kEntries[] = {
    {kChip8CoreId, &makeChip8},
};

constexpr std::size_t kEntryCount = sizeof(kEntries) / sizeof(kEntries[0]);

}  // namespace

std::vector<CoreInfo> availableCores() {
    std::vector<CoreInfo> infos;
    infos.reserve(kEntryCount);
    for (const CoreEntry& entry : kEntries) {
        if (auto core = entry.create()) {
            infos.push_back(core->info());
        }
    }
    return infos;
}

std::unique_ptr<IEmulatorCore> createCore(const std::string& id) {
    for (const CoreEntry& entry : kEntries) {
        if (id == entry.id) {
            return entry.create();
        }
    }
    return nullptr;
}

}  // namespace switchos
