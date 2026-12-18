#pragma once

#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace switchos {

struct Pfs0EntryInfo {
    std::string name;
    uint64_t offset;
    uint64_t size;
};

struct RomParseResult {
    std::string formatLabel;
    std::string extension;
    bool validHeader = false;
    std::string summary;
    std::string hexPreview;
    std::vector<Pfs0EntryInfo> pfs0Entries;
};

RomParseResult parseRomHeader(const std::string& fileName,
                              uint64_t totalFileSize,
                              const uint8_t* headerData,
                              size_t headerSize);

}  // namespace switchos
