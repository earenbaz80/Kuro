import React, { useState, useEffect } from "react";
import { Game, SwitchLanguage } from "../types";
import { sounds } from "../utils/audio";
import { formatPlaytime } from "../utils/gamesData";
import { Play, Gamepad, Plus, Trash2 } from "lucide-react";

interface HomeMenuProps {
  games: Game[];
  lang: SwitchLanguage;
  onSelectGame: (game: Game) => void;
  onRemoveGame: (gameId: string) => void;
  onOpenEShop: () => void;
}

export const HomeMenu: React.FC<HomeMenuProps> = ({
  games,
  lang,
  onSelectGame,
  onRemoveGame,
  onOpenEShop,
}) => {
  const [selectedIndex, setSelectedIndex] = useState(0);

  const safeIndex = Math.min(selectedIndex, Math.max(0, games.length - 1));
  const selectedGame = games[safeIndex] || games[0];
  const hasSaveState = selectedGame ? Boolean(localStorage.getItem(`switchjs_save_${selectedGame.id}`)) : false;

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "ArrowRight") {
        e.preventDefault();
        sounds.playClick();
        setSelectedIndex((prev) => Math.min(prev + 1, games.length - 1));
      } else if (e.key === "ArrowLeft") {
        e.preventDefault();
        sounds.playClick();
        setSelectedIndex((prev) => Math.max(prev - 1, 0));
      } else if (e.key === "Enter") {
        e.preventDefault();
        if (selectedGame) {
          sounds.playSnap();
          onSelectGame(selectedGame);
        }
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [games.length, selectedGame, onSelectGame]);

  return (
    <div className="flex-1 flex flex-col justify-between px-10 py-6 max-w-7xl mx-auto w-full bg-[#EBECEE] dark:bg-[#2D2D2D] transition-colors duration-200">
      {/* Top Section: Game Title in Switch Cyan + Real Playtime */}
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold text-[#00A8CC] dark:text-[#19D3F3] tracking-tight mb-1">
            {selectedGame?.title}
          </h1>
          {selectedGame && (
            <p className="text-xs text-slate-600 dark:text-slate-300">
              {selectedGame.developer} · {formatPlaytime(selectedGame.playtimeSeconds, lang)}
              {hasSaveState && (lang === "es" ? " · Estado guardado disponible" : " · Save state available")}
            </p>
          )}
        </div>

        {selectedGame && selectedGame.romMetadata && (
          <button
            onClick={() => {
              sounds.playClick();
              onRemoveGame(selectedGame.id);
              setSelectedIndex(0);
            }}
            className="flex items-center gap-1.5 px-3 py-2 bg-white dark:bg-[#3A3A3A] hover:bg-red-50 dark:hover:bg-red-950/40 text-red-600 dark:text-red-400 border border-slate-300 dark:border-[#4D4D4D] rounded-xl text-xs font-bold shadow-md hover:shadow-lg cursor-pointer"
            title={lang === "es" ? "Eliminar ROM importada" : "Remove imported ROM"}
          >
            <Trash2 className="w-4 h-4" />
            <span>{lang === "es" ? "Quitar ROM" : "Remove ROM"}</span>
          </button>
        )}
      </div>

      {/* Main Game Grid (Horizontal Switch Carousel) */}
      <div className="my-auto">
        <div className="flex items-center gap-6 overflow-x-auto pb-4 pt-3 px-2 no-scrollbar scroll-smooth">
          {games.map((game, index) => {
            const isSelected = index === safeIndex;
            return (
              <div
                key={game.id}
                onClick={() => {
                  sounds.playClick();
                  setSelectedIndex(index);
                }}
                onDoubleClick={() => {
                  sounds.playSnap();
                  onSelectGame(game);
                }}
                className={`flex-shrink-0 cursor-pointer transition-all duration-200 rounded-xl overflow-hidden relative group bg-white dark:bg-[#3A3A3A] ${
                  isSelected
                    ? "w-64 h-64 border-4 border-[#00C2E0] dark:border-[#19D3F3] shadow-2xl scale-105 z-10"
                    : "w-52 h-52 opacity-85 hover:opacity-100 border border-slate-300 dark:border-[#4A4A4A] shadow-md hover:shadow-lg"
                }`}
              >
                <div className={`w-full h-full bg-gradient-to-br ${game.bannerColor} p-6 flex flex-col justify-between relative overflow-hidden`}>
                  <div className="absolute inset-0 bg-black/10 dark:bg-black/20"></div>
                  <div className="z-10 flex justify-between items-start">
                    <span className="text-[11px] font-bold uppercase tracking-wider bg-black/45 px-2.5 py-1 rounded-md text-white backdrop-blur-md shadow-sm">
                      {game.category}
                    </span>
                  </div>

                  <div className="z-10">
                    <div className="w-14 h-14 rounded-2xl bg-white/20 backdrop-blur-md flex items-center justify-center mb-3 border border-white/40 shadow-inner group-hover:scale-110 transition-transform">
                      <Gamepad className="w-8 h-8 text-white" />
                    </div>
                    <h3 className="text-white font-black text-lg leading-tight drop-shadow-md line-clamp-2">
                      {game.title}
                    </h3>
                  </div>
                </div>
              </div>
            );
          })}

          <button
            onClick={() => {
              sounds.playEShop();
              onOpenEShop();
            }}
            className="flex-shrink-0 w-52 h-52 rounded-xl border-2 border-dashed border-slate-400 dark:border-[#525252] bg-white/70 dark:bg-[#363636] hover:border-[#00C2E0] dark:hover:border-[#19D3F3] cursor-pointer flex flex-col items-center justify-center gap-3 transition-all group shadow-md hover:shadow-lg"
          >
            <div className="w-14 h-14 rounded-full bg-slate-200 dark:bg-[#4A4A4A] group-hover:bg-[#00A8CC] dark:group-hover:bg-[#19D3F3] flex items-center justify-center transition-colors shadow-sm">
              <Plus className="w-7 h-7 text-slate-700 dark:text-slate-200 group-hover:text-white dark:group-hover:text-slate-900" />
            </div>
            <span className="text-xs font-bold text-slate-700 dark:text-slate-200 px-3 text-center">
              {lang === "es" ? "Cargar ROM / eShop" : "Load ROM / eShop"}
            </span>
          </button>
        </div>
      </div>

      {/* Play Prompt Action */}
      <div className="flex justify-end items-center pb-2">
        {selectedGame && (
          <button
            onClick={() => {
              sounds.playSnap();
              onSelectGame(selectedGame);
            }}
            className="flex items-center gap-3 px-8 py-3.5 bg-red-600 hover:bg-red-500 text-white font-bold rounded-2xl shadow-xl hover:shadow-2xl transition-all transform hover:scale-105 active:scale-95 cursor-pointer"
          >
            <Play className="w-5 h-5 fill-white" />
            <span className="text-base">
              {selectedGame.gameType === "rom-inspector"
                ? (lang === "es" ? `Inspeccionar ${selectedGame.title}` : `Inspect ${selectedGame.title}`)
                : (lang === "es" ? `Jugar ${selectedGame.title}` : `Play ${selectedGame.title}`)}
            </span>
          </button>
        )}
      </div>
    </div>
  );
};
