import React from "react";
import { Game } from "../../types";
import { formatBytes } from "../../utils/romParser";
import { Home, FileCode, CheckCircle2, AlertTriangle, HardDrive } from "lucide-react";

interface RomInspectorViewProps {
  game: Game;
  onExit: () => void;
}

export const RomInspectorView: React.FC<RomInspectorViewProps> = ({ game, onExit }) => {
  const meta = game.romMetadata;

  return (
    <div className="fixed inset-0 z-50 bg-slate-950/95 backdrop-blur-md flex flex-col items-center justify-center p-4 overflow-y-auto">
      <div className="w-full max-w-4xl bg-slate-900 border border-slate-800 rounded-2xl shadow-2xl overflow-hidden text-white">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 bg-slate-950 border-b border-slate-800">
          <div className="flex items-center gap-3">
            <FileCode className="w-6 h-6 text-cyan-400" />
            <div>
              <h2 className="font-bold text-lg">{game.title}</h2>
              <p className="text-xs text-slate-400">{meta?.formatLabel || "Inspector binario de ROM"}</p>
            </div>
          </div>
          <button
            onClick={onExit}
            className="flex items-center gap-1.5 px-4 py-2 bg-slate-800 hover:bg-slate-700 text-white text-xs font-bold rounded-xl transition-colors shadow-md cursor-pointer"
          >
            <Home className="w-4 h-4" />
            <span>Volver a Home</span>
          </button>
        </div>

        {!meta ? (
          <div className="p-8 text-center text-slate-400 text-sm">
            No se encontraron metadatos binarios para este archivo.
          </div>
        ) : (
          <div className="p-6 space-y-6 max-h-[78vh] overflow-y-auto">
            {/* Validation Banner */}
            <div
              className={`p-4 rounded-xl border flex items-start gap-3 ${
                meta.validHeader
                  ? "bg-emerald-950/40 border-emerald-700/60 text-emerald-200"
                  : "bg-amber-950/40 border-amber-700/60 text-amber-200"
              }`}
            >
              {meta.validHeader ? (
                <CheckCircle2 className="w-5 h-5 text-emerald-400 shrink-0 mt-0.5" />
              ) : (
                <AlertTriangle className="w-5 h-5 text-amber-400 shrink-0 mt-0.5" />
              )}
              <div className="text-xs space-y-1">
                <div className="font-bold text-sm">{meta.headerSummary}</div>
                <p className="text-slate-300">
                  {meta.extension === "NSP" || meta.extension === "XCI" || meta.extension === "NRO"
                    ? "Nota técnica: Este emulador web analiza la estructura binaria real (cabeceras PFS0/NRO0/HEAD, particiones y SHA-256). La ejecución de binarios comerciales ARM64 encriptados de Nintendo Switch requiere un emulador nativo con claves prod.keys y GPU Tegra X1."
                    : "Nota técnica: Cabecera e integridad verificadas desde el archivo real. Para ejecutar ROMs directamente en CPU web, utiliza archivos .ch8 (CHIP-8) o los títulos integrados."}
                </p>
              </div>
            </div>

            {/* Real Metadata Grid */}
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
              {meta.details.map((d, idx) => (
                <div key={idx} className="bg-slate-950 border border-slate-800 rounded-xl p-3">
                  <div className="text-[11px] text-slate-400">{d.label}</div>
                  <div className="text-xs font-mono font-bold text-white mt-0.5 break-all">{d.value}</div>
                </div>
              ))}
            </div>

            {/* NSP PFS0 Partition Entries */}
            {meta.entries && meta.entries.length > 0 && (
              <div>
                <h3 className="text-sm font-bold text-slate-200 mb-2 flex items-center gap-2">
                  <HardDrive className="w-4 h-4 text-cyan-400" />
                  <span>Archivos dentro del paquete PFS0 ({meta.entries.length})</span>
                </h3>
                <div className="bg-slate-950 border border-slate-800 rounded-xl overflow-hidden">
                  <div className="max-h-48 overflow-y-auto divide-y divide-slate-800">
                    {meta.entries.map((entry, idx) => (
                      <div key={idx} className="px-4 py-2 flex items-center justify-between text-xs font-mono">
                        <span className="text-cyan-300 truncate pr-4">{entry.name}</span>
                        <span className="text-slate-400 shrink-0 tabular-nums">{formatBytes(entry.size)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            )}

            {/* Real Hex Dump */}
            <div>
              <h3 className="text-sm font-bold text-slate-200 mb-2">Volcado Hexadecimal Real (Primeros 64 bytes)</h3>
              <pre className="bg-slate-950 border border-slate-800 rounded-xl p-4 text-[11px] font-mono text-emerald-300 overflow-x-auto leading-relaxed">
                {meta.hexPreview.join("\n")}
              </pre>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
