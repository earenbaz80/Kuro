#pragma once

#include <memory>
#include <string>
#include <vector>

#include "emulator_core.hpp"

namespace switchos {

// Every core compiled into this build, in the order the UI should show them.
std::vector<CoreInfo> availableCores();

// Creates a core by id. Returns nullptr for an unknown or unbuilt core.
std::unique_ptr<IEmulatorCore> createCore(const std::string& id);

}  // namespace switchos
