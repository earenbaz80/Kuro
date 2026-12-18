import React, { useState } from "react";
import { Game, SwitchLanguage } from "../types";
import { sounds } from "../utils/audio";
import { parseRomFile, formatBytes } from "../utils/romParser";
import { saveRomBytes } from "../utils/romStorage";
import { CHIP8_MAZE_BYTES } from "../utils/chip8Builtin";
import { Download, ArrowLeft, Upload, FileCode, CheckCircle2, Cpu, AlertCircle } from "lucide-react";

interface EShopProps {
  lang: SwitchLanguage;
  installedGameIds: string[];
  onBack: () => void;
  onAddGame: (game: Game) => void;
}

export const EShop: React.FC<EShopProps> = ({ lang, installedGameIds, onBack, onAddGame }) => {
  const [parsing, setParsing] = useState(false);
  const [importStatus, setImportStatus] = useState<{ ok: boolean; text: string } | null>(null);

  const handleFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    setParsing(true);
    setImportStatus(null);
    try {
      const metadata = await parseRomFile(file);
      const romId = `rom-${Date.now()}`;
      const baseTitle = file.name.replace(/\.[^/.]+$/, "");
      const isChip8 = metadata.extension === "CH8" && metadata.validHeader;

      if (isChip8) {
        const bytes = new Uint8Array(await file.arrayBuffer());
        await saveRomBytes(romId, bytes);
      }

      const romGame: Game = {
        id: romId,
        title: baseTitle,
        description: metadata.headerSummary,
        category: metadata.extension,
        developer: metadata.formatLabel,
        bannerColor: metadata.extension === "NSP"
          ? "from-red-600 to-rose-800"
          : isChip8
          ? "from-cyan-600 to-blue-800"
          : "from-slate-700 to-slate-900",
        playtimeSeconds: 0,
        lastPlayedAt: null,
        gameType: isChip8 ? "chip8" : "rom-inspector",
        controls: isChip8
          ? "Teclado CHIP-8: 1-4, Q-R, A-F, Z-V / Flechas"
          : `Archivo binario (${formatBytes(file.size)})`,
        romId: isChip8 ? romId : undefined,
        romMetadata: metadata,
      };

      onAddGame(romGame);
      sounds.playSnap();
      setImportStatus({
        ok: true,
        text: isChip8
          ? `"${file.name}" cargado en el emulador CPU CHIP-8 y añadido al menú HOME.`
          : `"${file.name}" analizado (${metadata.formatLabel}, ${formatBytes(file.size)}) y añadido al menú HOME.`,
      });
    } catch (err: any) {
      setImportStatus({
        ok: false,
        text: err?.message || "No se pudo leer el archivo seleccionado.",
      });
    } finally {
      setParsing(false);
      e.target.value = "";
    }
  };

  const handleInstallChip8Maze = async () => {
    const id = "chip8-maze-1977";
    if (installedGameIds.includes(id)) return;
    sounds.playSnap();
    await saveRomBytes(id, CHIP8_MAZE_BYTES);
    onAddGame({
      id,
      title: "CHIP-8 Maze (1977)",
      description: "ROM binaria real de CHIP-8 ejecutada en intérprete CPU 64×32.",
      category: "CH8",
      developer: "Joseph Weisbecker (CPU CHIP-8)",
      bannerColor: "from-cyan-600 to-teal-800",
      playtimeSeconds: 0,
      lastPlayedAt: null,
      gameType: "chip8",
      controls: "Pulsa cualquier tecla CHIP-8 (1-4 / Q-R / A-F / Espacio) para regenerar",
      romId: id,
    });
  };

  const isMazeInstalled = installedGameIds.includes("chip8-maze-1977");

  return (
    <div className="flex-1 flex flex-col px-10 py-6 max-w-7xl mx-auto w-full overflow-y-auto bg-[#EBECEE] dark:bg-[#2D2D2D] transition-colors duration-200">
      {/* Top Bar */}
      <div className="flex items-center justify-between mb-6 pb-4 border-b border-slate-300 dark:border-[#454545]">
        <div className="flex items-center gap-4">
          <button
            onClick={() => {
              sounds.playClick();
              onBack();
            }}
            className="p-2.5 bg-white dark:bg-[#3A3A3A] hover:bg-slate-200 dark:hover:bg-[#4A4A4A] border border-slate-300 dark:border-[#4D4D4D] rounded-xl text-slate-900 dark:text-white transition-colors shadow-md hover:shadow-lg cursor-pointer"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div>
            <h1 className="text-2xl font-extrabold text-slate-900 dark:text-white">
              {lang === "es" ? "Gestor de ROMs y eShop" : "ROM Loader & eShop"}
            </h1>
            <p className="text-slate-600 dark:text-slate-300 text-xs">
              {lang === "es"
                ? "Carga archivos locales (.nsp, .nro, .xci, .nes, .gb, .ch8) con lectura binaria real y SHA-256."
                : "Load local files (.nsp, .nro, .xci, .nes, .gb, .ch8) with real binary header parsing & SHA-256."}
            </p>
          </div>
        </div>
      </div>

      {/* Real NSP & ROM Uploader Box */}
      <div className="bg-white dark:bg-[#383838] p-6 rounded-2xl border border-slate-300 dark:border-[#4A4A4A] mb-6 shadow-md flex flex-col md:flex-row items-center justify-between gap-6">
        <div className="flex items-center gap-4">
          <div className="w-14 h-14 rounded-2xl bg-red-500/10 dark:bg-red-950/40 border border-red-400 flex items-center justify-center text-red-600 dark:text-red-400 shadow-sm shrink-0">
            <FileCode className="w-7 h-7" />
          </div>
          <div>
            <h2 className="font-bold text-lg text-slate-900 dark:text-white">
              {lang === "es" ? "Importar ROM o paquete .NSP local" : "Import local ROM or .NSP package"}
            </h2>
            <p className="text-slate-600 dark:text-slate-300 text-xs max-w-2xl">
              {lang === "es"
                ? "Analiza cabeceras reales PFS0 (.nsp), NRO0 (.nro), HEAD (.xci), iNES (.nes), Game Boy (.gb/.gbc) y ejecuta binarios .ch8 directamente en el emulador CHIP-8."
                : "Parses real PFS0 (.nsp), NRO0 (.nro), HEAD (.xci), iNES (.nes), Game Boy (.gb/.gbc) headers and executes .ch8 binaries on the CHIP-8 CPU."}
            </p>
          </div>
        </div>

        <label className="px-6 py-3.5 bg-red-600 hover:bg-red-500 text-white font-bold rounded-xl shadow-md hover:shadow-lg transition-all flex items-center gap-2 cursor-pointer whitespace-nowrap active:scale-95">
          <Upload className="w-5 h-5" />
          <span>{parsing ? "Analizando..." : (lang === "es" ? "Seleccionar .NSP / ROM" : "Select .NSP / ROM")}</span>
          <input
            type="file"
            accept=".nsp,.xci,.nro,.ch8,.nes,.gb,.gbc,.gba,.sfc,.bin,.zip,.rom"
            onChange={handleFileUpload}
            disabled={parsing}
            className="hidden"
          />
        </label>
      </div>

      {importStatus && (
        <div
          className={`p-4 rounded-xl mb-6 flex items-center gap-3 shadow-sm border ${
            importStatus.ok
              ? "bg-emerald-50 dark:bg-emerald-950/40 border-emerald-300 dark:border-emerald-700 text-emerald-800 dark:text-emerald-200"
              : "bg-red-50 dark:bg-red-950/40 border-red-300 dark:border-red-700 text-red-800 dark:text-red-200"
          }`}
        >
          {importStatus.ok ? (
            <CheckCircle2 className="w-5 h-5 text-emerald-600 dark:text-emerald-400 shrink-0" />
          ) : (
            <AlertCircle className="w-5 h-5 text-red-600 dark:text-red-400 shrink-0" />
          )}
          <div className="text-xs font-medium">{importStatus.text}</div>
        </div>
      )}

      {/* Real Downloadable Homebrew / Public Domain ROMs */}
      <h2 className="text-xl font-bold text-slate-900 dark:text-white mb-4">
        {lang === "es" ? "ROMs ejecutables verificadas (CHIP-8 CPU)" : "Verified Executable ROMs (CHIP-8 CPU)"}
      </h2>
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <div className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-5 flex flex-col justify-between shadow-md">
          <div>
            <div className="flex justify-between items-start mb-3 text-xs text-slate-500 dark:text-slate-300">
              <span className="font-bold uppercase tracking-wider">CHIP-8 · 42 bytes</span>
              <span>Dominio público</span>
            </div>
            <div className="flex items-center gap-3 mb-3">
              <div className="w-12 h-12 rounded-xl bg-gradient-to-br from-cyan-600 to-teal-800 flex items-center justify-center text-white shadow-md">
                <Cpu className="w-6 h-6" />
              </div>
              <div>
                <h3 className="text-slate-900 dark:text-white font-bold text-base">CHIP-8 Maze (1977)</h3>
                <span className="text-slate-500 dark:text-slate-300 text-xs">Joseph Weisbecker</span>
              </div>
            </div>
            <p className="text-slate-600 dark:text-slate-300 text-xs mb-4">
              Programa binario auténtico de 1977 ejecutado instrucción a instrucción en la máquina virtual CHIP-8 integrada.
            </p>
          </div>

          <button
            onClick={handleInstallChip8Maze}
            disabled={isMazeInstalled}
            className={`w-full py-2.5 rounded-xl font-bold text-xs flex items-center justify-center gap-2 transition-all shadow-md ${
              isMazeInstalled
                ? "bg-emerald-100 dark:bg-emerald-900/40 text-emerald-700 dark:text-emerald-300 border border-emerald-300 dark:border-emerald-700 cursor-default"
                : "bg-red-600 hover:bg-red-500 text-white cursor-pointer active:scale-95"
            }`}
          >
            <Download className="w-4 h-4" />
            <span>{isMazeInstalled ? "Instalada en tu menú HOME" : "Instalar ROM real en HOME"}</span>
          </button>
        </div>
      </div>
    </div>
  );
};
