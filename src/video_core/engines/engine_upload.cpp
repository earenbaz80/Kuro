// SPDX-FileCopyrightText: Copyright 2026 Eden Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

// SPDX-FileCopyrightText: Copyright 2019 yuzu Emulator Project
// SPDX-License-Identifier: GPL-2.0-or-later

#include <cstring>
#include <algorithm>

#include "common/assert.h"
#include "video_core/engines/engine_upload.h"
#include "video_core/guest_memory.h"
#include "video_core/memory_manager.h"
#include "video_core/rasterizer_interface.h"
#include "video_core/textures/decoders.h"

import common;
import common.memory;

namespace Tegra::Engines::Upload {

State::State(MemoryManager& memory_manager_, Registers& regs_)
    : regs{regs_}, memory_manager{memory_manager_} {}

State::~State() = default;

void State::BindRasterizer(VideoCore::RasterizerInterface* rasterizer_) {
    rasterizer = rasterizer_;
}

void State::ProcessExec(const bool is_linear_) {
    write_offset = 0;
    flushed_offset = 0;
    copy_size = regs.line_length_in * regs.line_count;
    inner_buffer.resize_destructive(copy_size);
    is_linear = is_linear_;
}

void State::ProcessData(const u32 data, const bool is_last_call) {
    const u32 sub_copy_size = (std::min)(4U, copy_size - write_offset);
    std::memcpy(&inner_buffer[write_offset], &data, sub_copy_size);
    write_offset += sub_copy_size;
    if (!is_last_call) {
        return;
    }
    if (native_partial && is_linear && regs.line_count == 1) {
        const u32 count = write_offset - flushed_offset;
        if (count) {
            rasterizer->AccelerateInlineToMemory(regs.dest.Address() + flushed_offset, count,
                std::span<const u8>{inner_buffer.data() + flushed_offset, count});
            flushed_offset = write_offset;
        }
        return;
    }
    ProcessData(inner_buffer);
}

void State::ProcessData(const u32* data, size_t num_data) {
    if (native_partial && is_linear && regs.line_count == 1) {
        const auto count = std::min<size_t>(num_data * sizeof(u32), copy_size - write_offset);
        if (count) {
            rasterizer->AccelerateInlineToMemory(regs.dest.Address() + write_offset, count,
                std::span<const u8>{reinterpret_cast<const u8*>(data), count});
            write_offset += static_cast<u32>(count);
            flushed_offset = write_offset;
        }
        return;
    }
    std::span<const u8> read_buffer(reinterpret_cast<const u8*>(data), num_data * sizeof(u32));
    ProcessData(read_buffer);
}

void State::ProcessData(std::span<const u8> read_buffer) {
    const GPUVAddr address{regs.dest.Address()};
    if (is_linear) {
        for (size_t line = 0; line < regs.line_count; ++line) {
            const GPUVAddr dest_line = address + line * regs.dest.pitch;
            std::span<const u8> buffer(read_buffer.data() + line * regs.line_length_in,
                                       regs.line_length_in);
            rasterizer->AccelerateInlineToMemory(dest_line, regs.line_length_in, buffer);
        }
    } else {
        u32 width = regs.dest.width;
        u32 x_elements = regs.line_length_in;
        u32 x_offset = regs.dest.x;
        const u32 bpp_shift = Common::FoldRight(
            4U, [](u32 x, u32 y) { return (std::min)(x, static_cast<u32>(std::countr_zero(y))); },
            width, x_elements, x_offset, static_cast<u32>(address));
        width >>= bpp_shift;
        x_elements >>= bpp_shift;
        x_offset >>= bpp_shift;
        const u32 bytes_per_pixel = 1U << bpp_shift;
        const u32 block_height = regs.dest.BlockHeight();
        const u32 block_depth = regs.dest.BlockDepth();
        const u32 height = regs.dest.height;

        // Only read and write the tiled blocks touched by these lines. Reading the whole surface
        // for a small upload turns a row-by-row upload of a large texture into gigabytes of copies.
        if (regs.dest.depth == 1 && block_depth == 0 && height != 0) {
            const u32 rows_per_block = Tegra::Texture::GOB_SIZE_Y << block_height;
            const std::size_t block_size = Tegra::Texture::CalculateSize(
                true, bytes_per_pixel, width, rows_per_block, 1, block_height, 0);
            const u32 y0 = (std::min)(regs.dest.y, height);
            const u32 lines = (std::min)(regs.line_count, height - y0);
            if (lines == 0) {
                return;
            }
            const u32 first_block = y0 / rows_per_block;
            const u32 last_block = (y0 + lines - 1) / rows_per_block;
            for (u32 block = first_block; block <= last_block; ++block) {
                const u32 block_y0 = block * rows_per_block;
                const u32 in_y0 = (std::max)(y0, block_y0);
                const u32 in_y1 = (std::min)(y0 + lines, block_y0 + rows_per_block);
                const u32 in_lines = in_y1 - in_y0;
                const std::size_t in_off =
                    static_cast<std::size_t>(in_y0 - y0) * regs.line_length_in;
                const std::size_t in_len =
                    static_cast<std::size_t>(in_lines) * regs.line_length_in;
                if (in_off + in_len > read_buffer.size()) {
                    break;
                }
                Tegra::Memory::GpuGuestMemoryScoped<
                    u8, Tegra::Memory::GuestMemoryFlags::SafeReadCachedWrite>
                    tmp(memory_manager, address + static_cast<u64>(block) * block_size,
                        block_size, &tmp_buffer);
                Tegra::Texture::SwizzleSubrect(tmp, read_buffer.subspan(in_off, in_len),
                                               bytes_per_pixel, width, rows_per_block, 1,
                                               x_offset, in_y0 - block_y0, x_elements, in_lines,
                                               block_height, 0, regs.line_length_in);
            }
            return;
        }

        const std::size_t dst_size = Tegra::Texture::CalculateSize(
            true, bytes_per_pixel, width, height, regs.dest.depth, block_height, block_depth);

        Tegra::Memory::GpuGuestMemoryScoped<u8,
                                            Tegra::Memory::GuestMemoryFlags::SafeReadCachedWrite>
            tmp(memory_manager, address, dst_size, &tmp_buffer);

        Tegra::Texture::SwizzleSubrect(tmp, read_buffer, bytes_per_pixel, width, height,
                                       regs.dest.depth, x_offset, regs.dest.y, x_elements,
                                       regs.line_count, block_height, block_depth,
                                       regs.line_length_in);
    }
}

} // namespace Tegra::Engines::Upload
