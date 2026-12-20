import fs from "fs";
import path from "path";
import zlib from "zlib";

const crcTable = (() => {
  const table = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let k = 0; k < 8; k++) {
      c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
    table[i] = c >>> 0;
  }
  return table;
})();

function crc32(buf: Buffer): number {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = crcTable[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

export const ANDROID_EXPORT_WHITELIST = [
  "build.gradle.kts",
  "settings.gradle.kts",
  "gradle.properties",
  "gradlew",
  "gradlew.bat",
  "gradle/wrapper/gradle-wrapper.jar",
  "gradle/wrapper/gradle-wrapper.properties",
  "app/",
  "switchui/",
  "switchui-demo/",
] as const;

const SKIPPED_DIRECTORY_NAMES = new Set([".gradle", "build", ".idea", "node_modules"]);
const SKIPPED_FILE_NAMES = new Set(["local.properties"]);
const SECRET_FILE_EXTENSIONS = /\.(jks|keystore|p12|pfx)$/i;

export function isAndroidExportAllowed(
  rel: string,
  whitelist: readonly string[] = ANDROID_EXPORT_WHITELIST
): boolean {
  const normalized = rel.split("\\").join("/");
  if (!normalized || normalized.startsWith("/") || normalized.includes("\0")) {
    return false;
  }

  const parts = normalized.split("/");
  if (parts.some((part) => part === "" || part === "." || part === "..")) {
    return false;
  }

  if (parts.slice(0, -1).some((part) => SKIPPED_DIRECTORY_NAMES.has(part))) {
    return false;
  }

  const fileName = parts[parts.length - 1];
  const lowerName = fileName.toLowerCase();
  if (
    SKIPPED_FILE_NAMES.has(lowerName) ||
    lowerName === ".env" ||
    lowerName.startsWith(".env.") ||
    SECRET_FILE_EXTENSIONS.test(lowerName)
  ) {
    return false;
  }

  return whitelist.some((entry) =>
    entry.endsWith("/") ? normalized.startsWith(entry) : normalized === entry
  );
}

function collectFiles(
  baseDir: string,
  currentDir: string,
  whitelist: readonly string[],
  out: { rel: string; data: Buffer }[]
) {
  const entries = fs.readdirSync(currentDir, { withFileTypes: true });
  for (const entry of entries) {
    if (entry.isDirectory() && SKIPPED_DIRECTORY_NAMES.has(entry.name)) continue;
    const fullPath = path.resolve(currentDir, entry.name);
    if (!fullPath.startsWith(baseDir + path.sep)) continue;

    if (entry.isDirectory()) {
      collectFiles(baseDir, fullPath, whitelist, out);
    } else if (entry.isFile()) {
      const rel = path.relative(baseDir, fullPath).split(path.sep).join("/");
      if (!isAndroidExportAllowed(rel, whitelist)) continue;
      out.push({ rel, data: fs.readFileSync(fullPath) });
    }
  }
}

export function buildDirectoryZipBuffer(
  rootDirName: string,
  absDirPath: string,
  whitelist: readonly string[] = ANDROID_EXPORT_WHITELIST
): Buffer {
  const baseDir = path.resolve(absDirPath);
  if (!fs.existsSync(baseDir)) {
    throw new Error("Android project directory not found");
  }

  const files: { rel: string; data: Buffer }[] = [];
  collectFiles(baseDir, baseDir, whitelist, files);

  const localParts: Buffer[] = [];
  const centralParts: Buffer[] = [];
  let offset = 0;

  for (const file of files) {
    const zipPath = `${rootDirName}/${file.rel}`;
    const nameBuf = Buffer.from(zipPath, "utf8");
    const crc = crc32(file.data);
    const compressed = zlib.deflateRawSync(file.data);

    const localHeader = Buffer.alloc(30);
    localHeader.writeUInt32LE(0x04034b50, 0);
    localHeader.writeUInt16LE(20, 4);
    localHeader.writeUInt16LE(0x0800, 6);
    localHeader.writeUInt16LE(8, 8);
    localHeader.writeUInt16LE(0, 10);
    localHeader.writeUInt16LE(0, 12);
    localHeader.writeUInt32LE(crc, 14);
    localHeader.writeUInt32LE(compressed.length, 18);
    localHeader.writeUInt32LE(file.data.length, 22);
    localHeader.writeUInt16LE(nameBuf.length, 26);
    localHeader.writeUInt16LE(0, 28);

    localParts.push(localHeader, nameBuf, compressed);

    const centralHeader = Buffer.alloc(46);
    centralHeader.writeUInt32LE(0x02014b50, 0);
    centralHeader.writeUInt16LE(20, 4);
    centralHeader.writeUInt16LE(20, 6);
    centralHeader.writeUInt16LE(0x0800, 8);
    centralHeader.writeUInt16LE(8, 10);
    centralHeader.writeUInt16LE(0, 12);
    centralHeader.writeUInt16LE(0, 14);
    centralHeader.writeUInt32LE(crc, 16);
    centralHeader.writeUInt32LE(compressed.length, 20);
    centralHeader.writeUInt32LE(file.data.length, 24);
    centralHeader.writeUInt16LE(nameBuf.length, 28);
    centralHeader.writeUInt16LE(0, 30);
    centralHeader.writeUInt16LE(0, 32);
    centralHeader.writeUInt16LE(0, 34);
    centralHeader.writeUInt16LE(0, 36);
    centralHeader.writeUInt32LE(0, 38);
    centralHeader.writeUInt32LE(offset, 42);

    centralParts.push(centralHeader, nameBuf);
    offset += localHeader.length + nameBuf.length + compressed.length;
  }

  const centralDir = Buffer.concat(centralParts);
  const endRecord = Buffer.alloc(22);
  endRecord.writeUInt32LE(0x06054b50, 0);
  endRecord.writeUInt16LE(0, 4);
  endRecord.writeUInt16LE(0, 6);
  endRecord.writeUInt16LE(files.length, 8);
  endRecord.writeUInt16LE(files.length, 10);
  endRecord.writeUInt32LE(centralDir.length, 12);
  endRecord.writeUInt32LE(offset, 16);
  endRecord.writeUInt16LE(0, 20);

  return Buffer.concat([...localParts, centralDir, endRecord]);
}
