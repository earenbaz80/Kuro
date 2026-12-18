#include "rom_parser.hpp"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <sstream>

namespace switchos {

namespace {

uint32_t readU32LE(const uint8_t* d, size_t off) {
    return static_cast<uint32_t>(d[off]) |
           (static_cast<uint32_t>(d[off + 1]) << 8) |
           (static_cast<uint32_t>(d[off + 2]) << 16) |
           (static_cast<uint32_t>(d[off + 3]) << 24);
}

uint64_t readU64LE(const uint8_t* d, size_t off) {
    return static_cast<uint64_t>(readU32LE(d, off)) |
           (static_cast<uint64_t>(readU32LE(d, off + 4)) << 32);
}

std::string extractAscii(const uint8_t* d, size_t len, size_t off, size_t count) {
    if (off + count > len) return "";
    std::string out;
    out.reserve(count);
    for (size_t i = 0; i < count; ++i) {
        char c = static_cast<char>(d[off + i]);
        out.push_back((c >= 32 && c <= 126) ? c : '.');
    }
    return out;
}

std::string buildHexPreview(const uint8_t* d, size_t len) {
    size_t n = std::min<size_t>(len, 64);
    std::ostringstream oss;
    for (size_t i = 0; i < n; ++i) {
        if (i > 0) oss << ((i % 16 == 0) ? '\n' : ' ');
        char buf[4];
        std::snprintf(buf, sizeof(buf), "%02X", d[i]);
        oss << buf;
    }
    return oss.str();
}

std::string uppercaseExtension(const std::string& fileName) {
    size_t dot = fileName.find_last_of('.');
    if (dot == std::string::npos) return "BIN";
    std::string ext = fileName.substr(dot + 1);
    for (char& ch : ext) ch = static_cast<char>(std::toupper(static_cast<unsigned char>(ch)));
    return ext.empty() ? "BIN" : ext;
}

}  // namespace

RomParseResult parseRomHeader(const std::string& fileName,
                              uint64_t totalFileSize,
                              const uint8_t* headerData,
                              size_t headerSize) {
    RomParseResult res;
    res.extension = uppercaseExtension(fileName);
    res.hexPreview = (headerData && headerSize > 0) ? buildHexPreview(headerData, headerSize) : "";

    if (!headerData || headerSize == 0) {
        res.formatLabel = "Archivo vacio";
        res.summary = "No se pudieron leer bytes del archivo.";
        return res;
    }

    // 1. NSP (PFS0 Partition File System)
    if (res.extension == "NSP") {
        std::string magic = extractAscii(headerData, headerSize, 0, 4);
        if (magic == "PFS0" && headerSize >= 16) {
            uint32_t fileCount = readU32LE(headerData, 4);
            uint32_t strTableSize = readU32LE(headerData, 8);
            res.validHeader = true;
            res.formatLabel = "Nintendo Switch Package (PFS0)";

            size_t entryTableStart = 16;
            size_t strTableStart = entryTableStart + static_cast<size_t>(fileCount) * 24;
            size_t maxEntries = std::min<uint32_t>(fileCount, 64);

            for (size_t i = 0; i < maxEntries; ++i) {
                size_t eOff = entryTableStart + i * 24;
                if (eOff + 24 > headerSize) break;
                uint64_t offset = readU64LE(headerData, eOff);
                uint64_t size = readU64LE(headerData, eOff + 8);
                uint32_t nameOffset = readU32LE(headerData, eOff + 16);

                std::string name = "archivo_" + std::to_string(i);
                size_t nameAbs = strTableStart + nameOffset;
                if (nameAbs < headerSize && nameOffset < strTableSize) {
                    std::string parsedName;
                    for (size_t p = nameAbs; p < headerSize && parsedName.size() < 128; ++p) {
                        if (headerData[p] == 0) break;
                        if (headerData[p] >= 32 && headerData[p] <= 126) {
                            parsedName.push_back(static_cast<char>(headerData[p]));
                        }
                    }
                    if (!parsedName.empty()) name = parsedName;
                }
                res.pfs0Entries.push_back({name, offset, size});
            }

            res.summary = "Cabecera PFS0 valida · " + std::to_string(fileCount) +
                          " archivos internos (.nca/.cnmt/.tik)";
            return res;
        }
        res.formatLabel = "Paquete NSP sin cabecera PFS0";
        res.summary = "No inicia con la firma PFS0 en el offset 0x00.";
        return res;
    }

    // 2. NRO (Homebrew Switch)
    if (res.extension == "NRO") {
        std::string magic = extractAscii(headerData, headerSize, 0x10, 4);
        if (magic == "NRO0" && headerSize >= 0x40) {
            uint32_t totalNroSize = readU32LE(headerData, 0x18);
            res.validHeader = true;
            res.formatLabel = "Switch Homebrew (NRO0)";
            res.summary = "Firma NRO0 valida · Tamano declarado: " + std::to_string(totalNroSize) + " bytes";
            return res;
        }
        res.formatLabel = "NRO no valido";
        res.summary = "No se encontro firma NRO0 en offset 0x10.";
        return res;
    }

    // 3. XCI (Game Card Image)
    if (res.extension == "XCI") {
        std::string magic = extractAscii(headerData, headerSize, 0x100, 4);
        if (magic == "HEAD") {
            res.validHeader = true;
            res.formatLabel = "Switch Game Card (XCI)";
            res.summary = "Cabecera HEAD valida detectada en offset 0x100.";
            return res;
        }
        res.formatLabel = "XCI no verificado";
        res.summary = "No se detecto firma HEAD en offset 0x100.";
        return res;
    }

    // 4. NES (iNES)
    if (res.extension == "NES") {
        if (headerSize >= 16 && headerData[0] == 'N' && headerData[1] == 'E' &&
            headerData[2] == 'S' && headerData[3] == 0x1A) {
            uint8_t prgBanks = headerData[4];
            uint8_t chrBanks = headerData[5];
            uint8_t mapper = static_cast<uint8_t>((headerData[6] >> 4) | (headerData[7] & 0xF0u));
            res.validHeader = true;
            res.formatLabel = "Nintendo NES (iNES)";
            res.summary = "PRG: " + std::to_string(prgBanks * 16) + " KB · CHR: " +
                          std::to_string(chrBanks * 8) + " KB · Mapper #" + std::to_string(mapper);
            return res;
        }
        res.formatLabel = "ROM NES no iNES";
        res.summary = "No contiene firma NES\\x1A.";
        return res;
    }

    // 5. Game Boy / GBC
    if (res.extension == "GB" || res.extension == "GBC") {
        if (headerSize >= 0x150) {
            std::string title = extractAscii(headerData, headerSize, 0x134, 15);
            uint8_t checksum = 0;
            for (size_t i = 0x134; i <= 0x14C; ++i) {
                checksum = static_cast<uint8_t>(checksum - headerData[i] - 1);
            }
            res.validHeader = checksum == headerData[0x14D];
            res.formatLabel = (res.extension == "GBC") ? "Game Boy Color" : "Game Boy";
            res.summary = "Titulo interno: " + title + " · Checksum " +
                          (res.validHeader ? "valido" : "invalido");
            return res;
        }
    }

    // 6. CHIP-8
    if (res.extension == "CH8") {
        res.validHeader = totalFileSize > 0 && totalFileSize <= 3584;
        res.formatLabel = "CHIP-8 Executable";
        res.summary = res.validHeader
                          ? "Binario listo para CPU C++17 (" + std::to_string(totalFileSize) + " bytes)."
                          : "Tamano fuera del rango ejecutable CHIP-8 (max 3584 bytes).";
        return res;
    }

    res.formatLabel = "Binario " + res.extension;
    res.summary = "Tamano total: " + std::to_string(totalFileSize) + " bytes.";
    return res;
}

}  // namespace switchos
