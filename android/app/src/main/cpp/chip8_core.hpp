#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <vector>

#include "emulator_core.hpp"

namespace switchos {

inline constexpr const char* kChip8CoreId = "chip8";

class Chip8Core final : public IEmulatorCore {
public:
    static constexpr int kWidth = 64;
    static constexpr int kHeight = 32;
    static constexpr int kMemorySize = 4096;
    static constexpr int kProgramStart = 0x200;

    Chip8Core();

    // IEmulatorCore
    CoreInfo info() const override;
    void reset() override;
    bool loadRom(const uint8_t* data, size_t size) override;
    void setInput(const CoreInput& input) override;
    void run(int32_t cycles) override;
    bool tickTimers() override;
    bool copyFrame(uint32_t* outPixels,
                   size_t outCapacity,
                   uint32_t fgColor,
                   uint32_t bgColor) const override;
    std::vector<uint8_t> saveState() const override;
    bool loadState(const uint8_t* data, size_t size) override;

    // CHIP-8 specific helpers, kept for direct use and for tests.
    void setKeyMask(uint16_t mask);
    void stepCycle();

    const std::array<uint8_t, kWidth * kHeight>& display() const { return display_; }
    void renderRgba32(uint32_t* outPixels, uint32_t fgColor, uint32_t bgColor) const;

    std::vector<uint8_t> exportState() const;
    bool importState(const uint8_t* data, size_t size);

private:
    std::array<uint8_t, kMemorySize> memory_{};
    std::array<uint8_t, 16> v_{};
    uint16_t i_ = 0;
    uint16_t pc_ = kProgramStart;
    uint8_t sp_ = 0;
    std::array<uint16_t, 16> stack_{};
    uint8_t delayTimer_ = 0;
    uint8_t soundTimer_ = 0;
    uint16_t keyMask_ = 0;
    std::array<uint8_t, kWidth * kHeight> display_{};
    uint32_t rngState_ = 0x9E3779B9u;

    uint8_t nextRandomByte();
};

}  // namespace switchos
