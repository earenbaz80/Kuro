#pragma once

#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace switchos {

// Static description of a core. The Kotlin side reads only this data.
struct CoreInfo {
    std::string id;                 // Stable key, for example "chip8".
    std::string displayName;        // Human readable, for example "CHIP-8".
    std::vector<std::string> romExtensions;  // Formats it runs, no dot: "ch8".
    int frameWidth = 0;             // Software framebuffer width in pixels.
    int frameHeight = 0;            // Software framebuffer height in pixels.
    bool hasSoftwareFrame = false;  // True when copyFrame() delivers pixels.
    bool available = false;         // False while the core is only planned.
    std::string note;               // Short status text for the UI.
};

// Input snapshot for one frame. A core reads only the fields it understands.
struct CoreInput {
    std::uint32_t buttons = 0;  // Digital buttons, one bit each.
    float leftStickX = 0.0f;
    float leftStickY = 0.0f;
    float rightStickX = 0.0f;
    float rightStickY = 0.0f;
    float gyroX = 0.0f;
    float gyroY = 0.0f;
    float gyroZ = 0.0f;
};

// Contract every emulation core fulfils.
//
// The UI talks to this interface only. A new core, for example the Switch core,
// needs no change in the Compose screens.
//
// A core with hasSoftwareFrame = false draws the picture itself, for example
// with Vulkan on its own surface. Such a core returns false from copyFrame().
class IEmulatorCore {
public:
    virtual ~IEmulatorCore() = default;

    virtual CoreInfo info() const = 0;

    // Clears all state. loadRom() calls it too.
    virtual void reset() = 0;

    // Loads a ROM image. Returns false if the data is not valid for this core.
    virtual bool loadRom(const std::uint8_t* data, std::size_t size) = 0;

    // Stores the input for the next run() call.
    virtual void setInput(const CoreInput& input) = 0;

    // Runs the emulation for one batch of work. The UI calls it once per frame.
    virtual void run(std::int32_t cycles) = 0;

    // Advances the frame timers. Returns true when a beep must play.
    virtual bool tickTimers() = 0;

    // Writes the software framebuffer as 0xAARRGGBB pixels.
    // Returns false if the core has no software framebuffer.
    virtual bool copyFrame(std::uint32_t* outPixels,
                           std::size_t outCapacity,
                           std::uint32_t foreground,
                           std::uint32_t background) const = 0;

    // Serializes the full core state. An empty vector means "no state".
    virtual std::vector<std::uint8_t> saveState() const = 0;

    // Restores a state from saveState(). Returns false if the data is bad.
    virtual bool loadState(const std::uint8_t* data, std::size_t size) = 0;
};

}  // namespace switchos
