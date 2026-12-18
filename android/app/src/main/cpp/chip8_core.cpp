#include "chip8_core.hpp"

#include <algorithm>
#include <cstring>

namespace switchos {

namespace {
constexpr std::array<uint8_t, 80> kFontSet = {
    0xF0, 0x90, 0x90, 0x90, 0xF0,  // 0
    0x20, 0x60, 0x20, 0x20, 0x70,  // 1
    0xF0, 0x10, 0xF0, 0x80, 0xF0,  // 2
    0xF0, 0x10, 0xF0, 0x10, 0xF0,  // 3
    0x90, 0x90, 0xF0, 0x10, 0x10,  // 4
    0xF0, 0x80, 0xF0, 0x10, 0xF0,  // 5
    0xF0, 0x80, 0xF0, 0x90, 0xF0,  // 6
    0xF0, 0x10, 0x20, 0x40, 0x40,  // 7
    0xF0, 0x90, 0xF0, 0x90, 0xF0,  // 8
    0xF0, 0x90, 0xF0, 0x10, 0xF0,  // 9
    0xF0, 0x90, 0xF0, 0x90, 0x90,  // A
    0xE0, 0x90, 0xE0, 0x90, 0xE0,  // B
    0xF0, 0x80, 0x80, 0x80, 0xF0,  // C
    0xE0, 0x90, 0x90, 0x90, 0xE0,  // D
    0xF0, 0x80, 0xF0, 0x80, 0xF0,  // E
    0xF0, 0x80, 0xF0, 0x80, 0x80   // F
};

constexpr uint32_t kStateMagic = 0x43385354u;  // "C8ST"
}  // namespace

Chip8Core::Chip8Core() {
    reset();
}

void Chip8Core::reset() {
    memory_.fill(0);
    std::copy(kFontSet.begin(), kFontSet.end(), memory_.begin() + 0x50);
    v_.fill(0);
    i_ = 0;
    pc_ = kProgramStart;
    sp_ = 0;
    stack_.fill(0);
    delayTimer_ = 0;
    soundTimer_ = 0;
    keyMask_ = 0;
    display_.fill(0);
}

CoreInfo Chip8Core::info() const {
    CoreInfo out;
    out.id = kChip8CoreId;
    out.displayName = "CHIP-8";
    out.romExtensions.push_back("ch8");
    out.frameWidth = kWidth;
    out.frameHeight = kHeight;
    out.hasSoftwareFrame = true;
    out.available = true;
    out.note = "Nucleo C++17 activo";
    return out;
}

void Chip8Core::setInput(const CoreInput& input) {
    setKeyMask(static_cast<uint16_t>(input.buttons & 0xFFFFu));
}

void Chip8Core::run(int32_t cycles) {
    for (int32_t i = 0; i < cycles; ++i) {
        stepCycle();
    }
}

bool Chip8Core::copyFrame(uint32_t* outPixels,
                          size_t outCapacity,
                          uint32_t fgColor,
                          uint32_t bgColor) const {
    if (!outPixels || outCapacity < display_.size()) {
        return false;
    }
    renderRgba32(outPixels, fgColor, bgColor);
    return true;
}

std::vector<uint8_t> Chip8Core::saveState() const {
    return exportState();
}

bool Chip8Core::loadState(const uint8_t* data, size_t size) {
    return importState(data, size);
}

bool Chip8Core::loadRom(const uint8_t* data, size_t size) {
    if (!data || size == 0 || size > (kMemorySize - kProgramStart)) {
        return false;
    }
    reset();
    std::memcpy(memory_.data() + kProgramStart, data, size);
    return true;
}

void Chip8Core::setKeyMask(uint16_t mask) {
    keyMask_ = mask;
}

uint8_t Chip8Core::nextRandomByte() {
    uint32_t x = rngState_;
    x ^= x << 13;
    x ^= x >> 17;
    x ^= x << 5;
    rngState_ = x;
    return static_cast<uint8_t>(x & 0xFFu);
}

void Chip8Core::stepCycle() {
    if (pc_ + 1 >= kMemorySize) {
        pc_ = kProgramStart;
        return;
    }

    const uint16_t opcode = (static_cast<uint16_t>(memory_[pc_]) << 8) | memory_[pc_ + 1];
    pc_ += 2;

    const uint16_t nnn = opcode & 0x0FFFu;
    const uint8_t nn = opcode & 0x00FFu;
    const uint8_t n = opcode & 0x000Fu;
    const uint8_t x = (opcode >> 8) & 0x0Fu;
    const uint8_t y = (opcode >> 4) & 0x0Fu;

    switch (opcode & 0xF000u) {
        case 0x0000:
            if (opcode == 0x00E0) {
                display_.fill(0);
            } else if (opcode == 0x00EE && sp_ > 0) {
                --sp_;
                pc_ = stack_[sp_];
            }
            break;
        case 0x1000:
            pc_ = nnn;
            break;
        case 0x2000:
            if (sp_ < stack_.size()) {
                stack_[sp_++] = pc_;
                pc_ = nnn;
            }
            break;
        case 0x3000:
            if (v_[x] == nn) pc_ += 2;
            break;
        case 0x4000:
            if (v_[x] != nn) pc_ += 2;
            break;
        case 0x5000:
            if ((opcode & 0x000Fu) == 0 && v_[x] == v_[y]) pc_ += 2;
            break;
        case 0x6000:
            v_[x] = nn;
            break;
        case 0x7000:
            v_[x] = static_cast<uint8_t>(v_[x] + nn);
            break;
        case 0x8000:
            switch (n) {
                case 0x0:
                    v_[x] = v_[y];
                    break;
                case 0x1:
                    v_[x] |= v_[y];
                    break;
                case 0x2:
                    v_[x] &= v_[y];
                    break;
                case 0x3:
                    v_[x] ^= v_[y];
                    break;
                case 0x4: {
                    uint16_t sum = static_cast<uint16_t>(v_[x]) + v_[y];
                    v_[0xF] = sum > 255 ? 1 : 0;
                    v_[x] = static_cast<uint8_t>(sum & 0xFFu);
                    break;
                }
                case 0x5:
                    v_[0xF] = v_[x] >= v_[y] ? 1 : 0;
                    v_[x] = static_cast<uint8_t>(v_[x] - v_[y]);
                    break;
                case 0x6:
                    v_[0xF] = v_[x] & 0x01u;
                    v_[x] >>= 1;
                    break;
                case 0x7:
                    v_[0xF] = v_[y] >= v_[x] ? 1 : 0;
                    v_[x] = static_cast<uint8_t>(v_[y] - v_[x]);
                    break;
                case 0xE:
                    v_[0xF] = (v_[x] >> 7) & 0x01u;
                    v_[x] <<= 1;
                    break;
            }
            break;
        case 0x9000:
            if ((opcode & 0x000Fu) == 0 && v_[x] != v_[y]) pc_ += 2;
            break;
        case 0xA000:
            i_ = nnn;
            break;
        case 0xB000:
            pc_ = static_cast<uint16_t>((nnn + v_[0]) & 0x0FFFu);
            break;
        case 0xC000:
            v_[x] = nextRandomByte() & nn;
            break;
        case 0xD000: {
            const uint8_t vx = v_[x] % kWidth;
            const uint8_t vy = v_[y] % kHeight;
            v_[0xF] = 0;
            for (uint8_t row = 0; row < n; ++row) {
                if (i_ + row >= kMemorySize) break;
                const uint8_t spriteRow = memory_[i_ + row];
                const int py = (vy + row) % kHeight;
                for (int col = 0; col < 8; ++col) {
                    if ((spriteRow & (0x80u >> col)) != 0) {
                        const int px = (vx + col) % kWidth;
                        const int idx = py * kWidth + px;
                        if (display_[idx] == 1) {
                            v_[0xF] = 1;
                        }
                        display_[idx] ^= 1;
                    }
                }
            }
            break;
        }
        case 0xE000: {
            const bool pressed = ((keyMask_ >> (v_[x] & 0x0Fu)) & 1u) != 0;
            if (nn == 0x9E && pressed) pc_ += 2;
            if (nn == 0xA1 && !pressed) pc_ += 2;
            break;
        }
        case 0xF000:
            switch (nn) {
                case 0x07:
                    v_[x] = delayTimer_;
                    break;
                case 0x0A: {
                    int found = -1;
                    for (int k = 0; k < 16; ++k) {
                        if (((keyMask_ >> k) & 1u) != 0) {
                            found = k;
                            break;
                        }
                    }
                    if (found < 0) {
                        pc_ -= 2;
                    } else {
                        v_[x] = static_cast<uint8_t>(found);
                    }
                    break;
                }
                case 0x15:
                    delayTimer_ = v_[x];
                    break;
                case 0x18:
                    soundTimer_ = v_[x];
                    break;
                case 0x1E:
                    i_ = static_cast<uint16_t>((i_ + v_[x]) & 0x0FFFu);
                    break;
                case 0x29:
                    i_ = static_cast<uint16_t>(0x50 + (v_[x] & 0x0Fu) * 5);
                    break;
                case 0x33:
                    if (i_ + 2 < kMemorySize) {
                        memory_[i_] = v_[x] / 100;
                        memory_[i_ + 1] = (v_[x] / 10) % 10;
                        memory_[i_ + 2] = v_[x] % 10;
                    }
                    break;
                case 0x55:
                    for (uint8_t idx = 0; idx <= x && (i_ + idx) < kMemorySize; ++idx) {
                        memory_[i_ + idx] = v_[idx];
                    }
                    break;
                case 0x65:
                    for (uint8_t idx = 0; idx <= x && (i_ + idx) < kMemorySize; ++idx) {
                        v_[idx] = memory_[i_ + idx];
                    }
                    break;
            }
            break;
    }
}

bool Chip8Core::tickTimers() {
    if (delayTimer_ > 0) --delayTimer_;
    bool playBeep = soundTimer_ > 0;
    if (soundTimer_ > 0) --soundTimer_;
    return playBeep;
}

void Chip8Core::renderRgba32(uint32_t* outPixels, uint32_t fgColor, uint32_t bgColor) const {
    if (!outPixels) return;
    for (size_t idx = 0; idx < display_.size(); ++idx) {
        outPixels[idx] = display_[idx] ? fgColor : bgColor;
    }
}

std::vector<uint8_t> Chip8Core::exportState() const {
    // Fixed binary layout: magic(4) + memory(4096) + v(16) + i(2) + pc(2) + sp(1) + stack(32) + delay(1) + sound(1) + display(2048)
    std::vector<uint8_t> buf;
    buf.reserve(4 + kMemorySize + 16 + 2 + 2 + 1 + 32 + 2 + display_.size());

    auto pushU16 = [&buf](uint16_t val) {
        buf.push_back(static_cast<uint8_t>(val & 0xFFu));
        buf.push_back(static_cast<uint8_t>((val >> 8) & 0xFFu));
    };
    auto pushU32 = [&buf](uint32_t val) {
        buf.push_back(static_cast<uint8_t>(val & 0xFFu));
        buf.push_back(static_cast<uint8_t>((val >> 8) & 0xFFu));
        buf.push_back(static_cast<uint8_t>((val >> 16) & 0xFFu));
        buf.push_back(static_cast<uint8_t>((val >> 24) & 0xFFu));
    };

    pushU32(kStateMagic);
    buf.insert(buf.end(), memory_.begin(), memory_.end());
    buf.insert(buf.end(), v_.begin(), v_.end());
    pushU16(i_);
    pushU16(pc_);
    buf.push_back(sp_);
    for (uint16_t s : stack_) pushU16(s);
    buf.push_back(delayTimer_);
    buf.push_back(soundTimer_);
    buf.insert(buf.end(), display_.begin(), display_.end());
    return buf;
}

bool Chip8Core::importState(const uint8_t* data, size_t size) {
    const size_t expectedSize = 4 + kMemorySize + 16 + 2 + 2 + 1 + 32 + 2 + display_.size();
    if (!data || size != expectedSize) return false;

    auto readU16 = [data](size_t offset) -> uint16_t {
        return static_cast<uint16_t>(data[offset]) |
               (static_cast<uint16_t>(data[offset + 1]) << 8);
    };
    auto readU32 = [data](size_t offset) -> uint32_t {
        return static_cast<uint32_t>(data[offset]) |
               (static_cast<uint32_t>(data[offset + 1]) << 8) |
               (static_cast<uint32_t>(data[offset + 2]) << 16) |
               (static_cast<uint32_t>(data[offset + 3]) << 24);
    };

    if (readU32(0) != kStateMagic) return false;
    size_t pos = 4;
    std::memcpy(memory_.data(), data + pos, kMemorySize);
    pos += kMemorySize;
    std::memcpy(v_.data(), data + pos, 16);
    pos += 16;
    i_ = readU16(pos);
    pos += 2;
    pc_ = readU16(pos);
    pos += 2;
    sp_ = data[pos++];
    if (sp_ > stack_.size()) sp_ = 0;
    for (size_t s = 0; s < stack_.size(); ++s) {
        stack_[s] = readU16(pos);
        pos += 2;
    }
    delayTimer_ = data[pos++];
    soundTimer_ = data[pos++];
    std::memcpy(display_.data(), data + pos, display_.size());
    return true;
}

}  // namespace switchos
