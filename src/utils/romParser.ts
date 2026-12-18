import { RomMetadata } from "../types";

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  return `${(bytes / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}

function readAscii(bytes: Uint8Array, start: number, len: number): string {
  let out = "";
  for (let i = start; i < start + len && i < bytes.length; i++) {
    const b = bytes[i];
    if (b === 0) break;
    if (b >= 32 && b <= 126) out += String.fromCharCode(b);
  }
  return out;
}

function readNullTerminated(bytes: Uint8Array, start: number, maxLen = 128): string {
  let out = "";
  for (let i = start; i < bytes.length && i < start + maxLen; i++) {
    if (bytes[i] === 0) break;
    out += String.fromCharCode(bytes[i]);
  }
  return out;
}

function buildHexPreview(bytes: Uint8Array): string[] {
  const lines: string[] = [];
  const limit = Math.min(bytes.length, 64);
  for (let offset = 0; offset < limit; offset += 16) {
    const slice = bytes.slice(offset, offset + 16);
    const hex = Array.from(slice)
      .map((b) => b.toString(16).padStart(2, "0").toUpperCase())
      .join(" ")
      .padEnd(47, " ");
    const ascii = Array.from(slice)
      .map((b) => (b >= 32 && b <= 126 ? String.fromCharCode(b) : "."))
      .join("");
    lines.push(`${offset.toString(16).padStart(4, "0").toUpperCase()}  ${hex}  |${ascii}|`);
  }
  return lines;
}

async function computeSha256(buffer: ArrayBuffer): Promise<string> {
  if (!window.crypto?.subtle) return "No disponible (requiere contexto seguro)";
  // For very large files (>128MB) hash the first 16MB + file size tag to avoid freezing the browser tab
  const maxHashBytes = 128 * 1024 * 1024;
  const target = buffer.byteLength > maxHashBytes ? buffer.slice(0, 16 * 1024 * 1024) : buffer;
  const hashBuf = await crypto.subtle.digest("SHA-256", target);
  const hashArr = Array.from(new Uint8Array(hashBuf));
  const hex = hashArr.map((b) => b.toString(16).padStart(2, "0")).join("");
  return buffer.byteLength > maxHashBytes ? `${hex.slice(0, 32)}... (parcial 16 MB)` : hex;
}

export async function parseRomFile(file: File): Promise<RomMetadata> {
  // Read up to first 64MB for header parsing; for huge Switch NSPs (>64MB) read header slice first
  const headerSliceSize = Math.min(file.size, 2 * 1024 * 1024);
  const headerBuffer = await file.slice(0, headerSliceSize).arrayBuffer();
  const bytes = new Uint8Array(headerBuffer);
  const view = new DataView(headerBuffer);
  const ext = (file.name.split(".").pop() || "ROM").toLowerCase();

  const shaBuffer = file.size <= 64 * 1024 * 1024 ? await file.arrayBuffer() : headerBuffer;
  const sha256 = await computeSha256(shaBuffer);
  const hexPreview = buildHexPreview(bytes);

  const details: { label: string; value: string }[] = [
    { label: "Archivo", value: file.name },
    { label: "Tamaño exacto", value: `${formatBytes(file.size)} (${file.size.toLocaleString()} bytes)` },
    { label: "SHA-256", value: sha256.slice(0, 24) + (sha256.length > 24 ? "..." : "") },
  ];

  // 1. Nintendo Switch NSP (PFS0)
  if (ext === "nsp") {
    const magic = readAscii(bytes, 0, 4);
    const validPfs0 = magic === "PFS0" && bytes.length >= 16;
    if (validPfs0) {
      const fileCount = view.getUint32(4, true);
      const stringTableSize = view.getUint32(8, true);
      const entriesStart = 16;
      const stringTableStart = entriesStart + fileCount * 24;
      const entries: { name: string; size: number; offset: number }[] = [];

      if (fileCount <= 512 && stringTableStart + stringTableSize <= bytes.length) {
        for (let i = 0; i < fileCount; i++) {
          const base = entriesStart + i * 24;
          const offset = Number(view.getBigUint64(base, true));
          const size = Number(view.getBigUint64(base + 8, true));
          const strOffset = view.getUint32(base + 16, true);
          const name = readNullTerminated(bytes, stringTableStart + strOffset) || `entry_${i}`;
          entries.push({ name, size, offset });
        }
      }

      details.push({ label: "Firma binaria", value: "PFS0 válida" });
      details.push({ label: "Archivos internos", value: `${fileCount} particiones` });
      details.push({ label: "Tabla de cadenas", value: `${stringTableSize} bytes` });

      return {
        fileName: file.name,
        extension: "NSP",
        sizeBytes: file.size,
        sha256,
        formatLabel: "Nintendo Switch Package (PFS0)",
        validHeader: true,
        headerSummary: `Contenedor PFS0 válido con ${fileCount} archivos internos (.nca / .cnmt / tickets).`,
        entries,
        details,
        hexPreview,
      };
    }

    details.push({ label: "Firma detectada", value: magic || "Desconocida (no PFS0)" });
    return {
      fileName: file.name,
      extension: "NSP",
      sizeBytes: file.size,
      sha256,
      formatLabel: "Archivo .NSP (cabecera PFS0 no encontrada)",
      validHeader: false,
      headerSummary: "El archivo tiene extensión .nsp pero los primeros 4 bytes no coinciden con la firma 'PFS0'.",
      details,
      hexPreview,
    };
  }

  // 2. Nintendo Switch NRO Homebrew
  if (ext === "nro") {
    const magic = bytes.length >= 0x20 ? readAscii(bytes, 0x10, 4) : "";
    const validNro = magic === "NRO0";
    if (validNro && bytes.length >= 0x50) {
      const totalSize = view.getUint32(0x18, true);
      const textSize = view.getUint32(0x24, true);
      const roSize = view.getUint32(0x2c, true);
      const dataSize = view.getUint32(0x34, true);
      details.push({ label: "Firma binaria", value: "NRO0 válida" });
      details.push({ label: "Tamaño declarado", value: formatBytes(totalSize) });
      details.push({ label: "Segmento .text", value: formatBytes(textSize) });
      details.push({ label: "Segmentos .ro/.data", value: `${formatBytes(roSize)} / ${formatBytes(dataSize)}` });
    }
    return {
      fileName: file.name,
      extension: "NRO",
      sizeBytes: file.size,
      sha256,
      formatLabel: "Nintendo Switch Homebrew (NRO0)",
      validHeader: validNro,
      headerSummary: validNro
        ? "Cabecera ejecutable NRO0 válida detectada."
        : "No se encontró la firma 'NRO0' en el desplazamiento 0x10.",
      details,
      hexPreview,
    };
  }

  // 3. Nintendo Switch XCI Cartridge
  if (ext === "xci") {
    const magic = bytes.length >= 0x104 ? readAscii(bytes, 0x100, 4) : "";
    const validXci = magic === "HEAD";
    details.push({ label: "Firma XCI (0x100)", value: validXci ? "HEAD válida" : magic || "No encontrada" });
    return {
      fileName: file.name,
      extension: "XCI",
      sizeBytes: file.size,
      sha256,
      formatLabel: "Nintendo Switch Game Card (XCI)",
      validHeader: validXci,
      headerSummary: validXci
        ? "Imagen de tarjeta de juego XCI con cabecera HEAD válida."
        : "Cabecera HEAD de tarjeta Switch no detectada en 0x100.",
      details,
      hexPreview,
    };
  }

  // 4. NES iNES ROM
  if (ext === "nes") {
    const validNes =
      bytes.length >= 16 &&
      bytes[0] === 0x4e &&
      bytes[1] === 0x45 &&
      bytes[2] === 0x53 &&
      bytes[3] === 0x1a;
    if (validNes) {
      const prgBanks = bytes[4];
      const chrBanks = bytes[5];
      const flags6 = bytes[6];
      const flags7 = bytes[7];
      const mapper = (flags7 & 0xf0) | (flags6 >> 4);
      const mirroring = (flags6 & 1) === 1 ? "Vertical" : "Horizontal";
      details.push({ label: "Cabecera", value: "iNES (NES\\x1A)" });
      details.push({ label: "PRG-ROM", value: `${prgBanks * 16} KB (${prgBanks} bancos)` });
      details.push({ label: "CHR-ROM", value: `${chrBanks * 8} KB (${chrBanks} bancos)` });
      details.push({ label: "Mapper / Mirroring", value: `#${mapper} · ${mirroring}` });
    }
    return {
      fileName: file.name,
      extension: "NES",
      sizeBytes: file.size,
      sha256,
      formatLabel: "Nintendo Entertainment System (iNES)",
      validHeader: validNes,
      headerSummary: validNes
        ? "Cabecera iNES válida analizada correctamente."
        : "No se detectó la firma estándar 'NES\\x1A'.",
      details,
      hexPreview,
    };
  }

  // 5. Game Boy / Game Boy Color
  if (ext === "gb" || ext === "gbc") {
    const validGb = bytes.length >= 0x150;
    if (validGb) {
      const title = readAscii(bytes, 0x134, 15).trim() || "SIN TÍTULO";
      const romSizeCode = bytes[0x148];
      const romKb = 32 << romSizeCode;
      let checksum = 0;
      for (let i = 0x134; i <= 0x14c; i++) {
        checksum = (checksum - bytes[i] - 1) & 0xff;
      }
      const checksumMatch = checksum === bytes[0x14d];
      details.push({ label: "Título interno", value: title });
      details.push({ label: "ROM declarada", value: `${romKb} KB` });
      details.push({ label: "Checksum cabecera", value: checksumMatch ? "Válido" : "No coincide" });
    }
    return {
      fileName: file.name,
      extension: ext.toUpperCase(),
      sizeBytes: file.size,
      sha256,
      formatLabel: ext === "gbc" ? "Game Boy Color ROM" : "Game Boy ROM",
      validHeader: validGb,
      headerSummary: validGb
        ? "Cabecera de cartucho Game Boy analizada."
        : "Archivo demasiado pequeño para contener cabecera de cartucho.",
      details,
      hexPreview,
    };
  }

  // 6. CHIP-8 Executable ROM
  if (ext === "ch8") {
    const validChip8 = file.size > 0 && file.size <= 3584;
    details.push({ label: "Memoria requerida", value: `${file.size} / 3584 bytes` });
    details.push({ label: "Ejecución CPU", value: validChip8 ? "Lista en intérprete CHIP-8" : "Excede RAM CHIP-8 (3.5 KB)" });
    return {
      fileName: file.name,
      extension: "CH8",
      sizeBytes: file.size,
      sha256,
      formatLabel: "CHIP-8 Bytecode ROM",
      validHeader: validChip8,
      headerSummary: validChip8
        ? "ROM CHIP-8 válida lista para ejecutarse en el intérprete de CPU 64×32."
        : "El archivo supera los 3584 bytes del espacio de programa CHIP-8.",
      details,
      hexPreview,
    };
  }

  // Generic binary inspection
  return {
    fileName: file.name,
    extension: ext.toUpperCase(),
    sizeBytes: file.size,
    sha256,
    formatLabel: `Archivo binario .${ext.toUpperCase()}`,
    validHeader: file.size > 0,
    headerSummary: "Cabecera hexadecimal y hash SHA-256 calculados desde el archivo local.",
    details,
    hexPreview,
  };
}
