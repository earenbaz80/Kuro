import React from "react";
import { Screenshot } from "../types";
import { sounds } from "../utils/audio";
import { ArrowLeft, Trash2, Camera, Download } from "lucide-react";

interface AlbumModalProps {
  screenshots: Screenshot[];
  onBack: () => void;
  onDeleteScreenshot: (id: string) => void;
}

export const AlbumModal: React.FC<AlbumModalProps> = ({ screenshots, onBack, onDeleteScreenshot }) => {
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
            <h1 className="text-2xl font-extrabold text-slate-900 dark:text-white">Álbum</h1>
            <p className="text-slate-600 dark:text-slate-300 text-xs">
              Capturas de pantalla tomadas durante tus partidas.
            </p>
          </div>
        </div>
      </div>

      {screenshots.length === 0 ? (
        <div className="flex-1 flex flex-col items-center justify-center text-center p-12 bg-white dark:bg-[#383838] rounded-2xl border border-slate-300 dark:border-[#4A4A4A] my-auto shadow-md">
          <Camera className="w-16 h-16 text-slate-400 dark:text-slate-500 mb-4" />
          <h2 className="text-xl font-bold text-slate-900 dark:text-white mb-2">No hay capturas guardadas</h2>
          <p className="text-slate-600 dark:text-slate-300 text-xs max-w-md">
            Pulsa el botón de <strong className="text-slate-900 dark:text-white">Captura</strong> mientras juegas a cualquier título para guardar tus momentos favoritos aquí.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {screenshots.map((item) => (
            <div
              key={item.id}
              className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl overflow-hidden shadow-md hover:shadow-lg transition-all group"
            >
              <div className="relative aspect-video bg-black overflow-hidden shadow-inner">
                <img
                  src={item.dataUrl}
                  alt={item.gameTitle}
                  className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                />
                <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-transparent to-transparent opacity-0 group-hover:opacity-100 transition-opacity flex items-end p-3">
                  <span className="text-white font-bold text-xs">{item.gameTitle}</span>
                </div>
              </div>
              <div className="p-4 flex items-center justify-between">
                <span className="text-slate-600 dark:text-slate-300 text-xs">{item.timestamp}</span>
                <div className="flex items-center gap-2">
                  <a
                    href={item.dataUrl}
                    download={`switch-${item.gameTitle}-${item.id}.png`}
                    className="p-2 bg-slate-100 dark:bg-[#2D2D2D] hover:bg-slate-200 dark:hover:bg-[#4A4A4A] rounded-lg text-slate-800 dark:text-white transition-colors shadow-sm hover:shadow"
                    title="Descargar imagen"
                  >
                    <Download className="w-4 h-4" />
                  </a>
                  <button
                    onClick={() => {
                      sounds.playClick();
                      onDeleteScreenshot(item.id);
                    }}
                    className="p-2 bg-red-100 dark:bg-red-900/30 hover:bg-red-600 text-red-600 dark:text-red-400 hover:text-white rounded-lg transition-colors shadow-sm hover:shadow cursor-pointer"
                    title="Eliminar"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
