import React, { useState, useEffect, useCallback } from "react";
import { Game, Screenshot, UserProfile, ActiveTab, SwitchTheme, SwitchLanguage, GyroCalibration } from "./types";
import { INITIAL_GAMES, DEFAULT_USER, formatPlaytime } from "./utils/gamesData";
import { deleteRomBytes } from "./utils/romStorage";
import { sounds } from "./utils/audio";
import { HeaderBar } from "./components/HeaderBar";
import { HomeMenu } from "./components/HomeMenu";
import { EShop } from "./components/EShop";
import { AlbumModal } from "./components/AlbumModal";
import { ControllersModal } from "./components/ControllersModal";
import { SettingsModal } from "./components/SettingsModal";
import { UserProfileModal } from "./components/UserProfileModal";
import { GameCanvas } from "./components/games/GameCanvas";
import { Newspaper, ShoppingBag, Camera, Gamepad2, Settings, Power, ArrowLeft } from "lucide-react";

export default function App() {
  const [games, setGames] = useState<Game[]>(() => {
    try {
      const saved = localStorage.getItem("switchjs_games");
      if (saved) {
        const parsed = JSON.parse(saved);
        if (Array.isArray(parsed) && parsed.length > 0 && typeof parsed[0].playtimeSeconds === "number") {
          return parsed;
        }
      }
    } catch {}
    return INITIAL_GAMES;
  });

  const [screenshots, setScreenshots] = useState<Screenshot[]>(() => {
    try {
      const saved = localStorage.getItem("switchjs_screenshots");
      return saved ? JSON.parse(saved) : [];
    } catch {
      return [];
    }
  });

  const [user, setUser] = useState<UserProfile>(() => {
    try {
      const saved = localStorage.getItem("switchjs_user");
      return saved ? JSON.parse(saved) : DEFAULT_USER;
    } catch {
      return DEFAULT_USER;
    }
  });

  const [theme, setTheme] = useState<SwitchTheme>(() => {
    return localStorage.getItem("switchjs_theme") === "dark" ? "dark" : "light";
  });

  const [lang, setLang] = useState<SwitchLanguage>(() => {
    return localStorage.getItem("switchjs_lang") === "en" ? "en" : "es";
  });

  const [gyroCalibration, setGyroCalibration] = useState<GyroCalibration>(() => {
    try {
      const saved = localStorage.getItem("switchjs_gyro_cal");
      return saved ? JSON.parse(saved) : { alpha: 0, beta: 0, gamma: 0 };
    } catch {
      return { alpha: 0, beta: 0, gamma: 0 };
    }
  });

  const [activeTab, setActiveTab] = useState<ActiveTab>("home");
  const [activeGame, setActiveGame] = useState<Game | null>(null);
  const [isAsleep, setIsAsleep] = useState(false);
  const [connectedGamepadCount, setConnectedGamepadCount] = useState(0);

  useEffect(() => {
    localStorage.setItem("switchjs_games", JSON.stringify(games));
  }, [games]);

  useEffect(() => {
    localStorage.setItem("switchjs_screenshots", JSON.stringify(screenshots));
  }, [screenshots]);

  useEffect(() => {
    localStorage.setItem("switchjs_user", JSON.stringify(user));
  }, [user]);

  useEffect(() => {
    localStorage.setItem("switchjs_theme", theme);
    document.documentElement.classList.toggle("dark", theme === "dark");
  }, [theme]);

  useEffect(() => {
    localStorage.setItem("switchjs_lang", lang);
  }, [lang]);

  useEffect(() => {
    localStorage.setItem("switchjs_gyro_cal", JSON.stringify(gyroCalibration));
  }, [gyroCalibration]);

  useEffect(() => {
    const syncGamepads = () => {
      const gps = navigator.getGamepads ? Array.from(navigator.getGamepads()).filter(Boolean) : [];
      setConnectedGamepadCount(gps.length);
    };
    syncGamepads();
    window.addEventListener("gamepadconnected", syncGamepads);
    window.addEventListener("gamepaddisconnected", syncGamepads);
    return () => {
      window.removeEventListener("gamepadconnected", syncGamepads);
      window.removeEventListener("gamepaddisconnected", syncGamepads);
    };
  }, []);

  useEffect(() => {
    const onEsc = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        if (activeGame) {
          sounds.playHome();
          setActiveGame(null);
        } else if (activeTab !== "home") {
          sounds.playClick();
          setActiveTab("home");
        }
      }
    };
    window.addEventListener("keydown", onEsc);
    return () => window.removeEventListener("keydown", onEsc);
  }, [activeGame, activeTab]);

  const handleToggleTheme = () => {
    setTheme((prev) => (prev === "light" ? "dark" : "light"));
  };

  const handleAddGame = (newGame: Game) => {
    setGames((prev) => [newGame, ...prev]);
  };

  const handleRemoveGame = (gameId: string) => {
    const target = games.find((g) => g.id === gameId);
    if (target?.romId) {
      deleteRomBytes(target.romId).catch(() => {});
    }
    localStorage.removeItem(`switchjs_save_${gameId}`);
    setGames((prev) => prev.filter((g) => g.id !== gameId));
  };

  const handlePlaytimeTick = useCallback((gameId: string, deltaSeconds: number) => {
    setGames((prev) =>
      prev.map((g) =>
        g.id === gameId
          ? {
              ...g,
              playtimeSeconds: (g.playtimeSeconds || 0) + deltaSeconds,
              lastPlayedAt: new Date().toISOString(),
            }
          : g
      )
    );
  }, []);

  const handleCaptureScreenshot = (dataUrl: string) => {
    if (!activeGame) return;
    const newShot: Screenshot = {
      id: `shot-${Date.now()}`,
      gameId: activeGame.id,
      gameTitle: activeGame.title,
      dataUrl,
      timestamp: new Date().toLocaleString(),
    };
    setScreenshots((prev) => [newShot, ...prev]);
  };

  const handleDeleteScreenshot = (id: string) => {
    setScreenshots((prev) => prev.filter((s) => s.id !== id));
  };

  const handleClearSaveStates = () => {
    const keys: string[] = [];
    for (let i = 0; i < localStorage.length; i++) {
      const k = localStorage.key(i);
      if (k && k.startsWith("switchjs_save_")) keys.push(k);
    }
    keys.forEach((k) => localStorage.removeItem(k));
  };

  if (isAsleep) {
    return (
      <div
        onClick={() => {
          sounds.playHome();
          setIsAsleep(false);
        }}
        className="fixed inset-0 bg-black flex flex-col items-center justify-center cursor-pointer select-none"
      >
        <div className="text-slate-500 font-mono text-xl animate-pulse">
          {lang === "es" ? "Modo de espera (Pulsa para encender)" : "Sleep Mode (Click to wake)"}
        </div>
      </div>
    );
  }

  const playedGames = games.filter((g) => g.playtimeSeconds > 0 || g.romMetadata);

  return (
    <div className="min-h-screen bg-[#EBECEE] dark:bg-[#2D2D2D] flex flex-col select-none text-slate-900 dark:text-slate-100 font-sans overflow-hidden relative transition-colors duration-200">
      <HeaderBar
        user={user}
        activeTab={activeTab}
        onSelectTab={setActiveTab}
        theme={theme}
        onToggleTheme={handleToggleTheme}
        lang={lang}
      />

      <main className="flex-1 flex flex-col overflow-hidden bg-[#EBECEE] dark:bg-[#2D2D2D] transition-colors duration-200">
        {activeGame ? (
          <GameCanvas
            game={activeGame}
            gyroCalibration={gyroCalibration}
            onPlaytimeTick={handlePlaytimeTick}
            onExit={() => setActiveGame(null)}
            onCapture={handleCaptureScreenshot}
          />
        ) : (
          <>
            {activeTab === "home" && (
              <HomeMenu
                games={games}
                lang={lang}
                onSelectGame={(game) => setActiveGame(game)}
                onRemoveGame={handleRemoveGame}
                onOpenEShop={() => {
                  sounds.playEShop();
                  setActiveTab("eshop");
                }}
              />
            )}
            {activeTab === "eshop" && (
              <EShop
                lang={lang}
                installedGameIds={games.map((g) => g.id)}
                onBack={() => setActiveTab("home")}
                onAddGame={handleAddGame}
              />
            )}
            {activeTab === "album" && (
              <AlbumModal
                screenshots={screenshots}
                onBack={() => setActiveTab("home")}
                onDeleteScreenshot={handleDeleteScreenshot}
              />
            )}
            {activeTab === "controllers" && (
              <ControllersModal
                lang={lang}
                gyroCalibration={gyroCalibration}
                onCalibrateGyro={setGyroCalibration}
                onBack={() => setActiveTab("home")}
              />
            )}
            {activeTab === "settings" && (
              <SettingsModal
                onBack={() => setActiveTab("home")}
                theme={theme}
                onSelectTheme={setTheme}
                lang={lang}
                onSelectLang={setLang}
                gamesCount={games.length}
                screenshotsCount={screenshots.length}
                onClearSaveStates={handleClearSaveStates}
              />
            )}
            {activeTab === "profile" && (
              <UserProfileModal
                user={user}
                games={games}
                screenshotsCount={screenshots.length}
                lang={lang}
                onUpdateUser={setUser}
                onBack={() => setActiveTab("home")}
              />
            )}
            {activeTab === "activity" && (
              <div className="flex-1 flex flex-col px-10 py-6 max-w-7xl mx-auto w-full overflow-y-auto bg-[#EBECEE] dark:bg-[#2D2D2D] transition-colors duration-200">
                <div className="flex items-center gap-4 mb-6 pb-4 border-b border-slate-300 dark:border-[#454545]">
                  <button
                    onClick={() => {
                      sounds.playClick();
                      setActiveTab("home");
                    }}
                    className="p-2.5 bg-white dark:bg-[#3A3A3A] hover:bg-slate-200 dark:hover:bg-[#4A4A4A] rounded-xl shadow-md hover:shadow-lg border border-slate-300 dark:border-[#4D4D4D] text-slate-900 dark:text-white transition-colors cursor-pointer"
                  >
                    <ArrowLeft className="w-5 h-5" />
                  </button>
                  <div>
                    <h1 className="text-2xl font-extrabold text-slate-900 dark:text-white">
                      {lang === "es" ? "Registro de actividad real" : "Real Activity Log"}
                    </h1>
                    <p className="text-slate-600 dark:text-slate-300 text-xs">
                      {lang === "es"
                        ? "Historial real de tiempo jugado, estados guardados y ROMs importadas."
                        : "Real history of tracked playtime, save states, and imported ROMs."}
                    </p>
                  </div>
                </div>

                {playedGames.length === 0 ? (
                  <div className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-8 text-center shadow-md">
                    <p className="text-sm font-bold text-slate-900 dark:text-white mb-1">
                      {lang === "es" ? "Todavía no hay actividad registrada" : "No activity recorded yet"}
                    </p>
                    <p className="text-xs text-slate-600 dark:text-slate-300">
                      {lang === "es"
                        ? "Inicia cualquier juego o importa un archivo ROM/.NSP para ver tu historial real aquí."
                        : "Launch any game or import a ROM/.NSP file to see real activity here."}
                    </p>
                  </div>
                ) : (
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                    {playedGames.map((g) => {
                      const hasSave = Boolean(localStorage.getItem(`switchjs_save_${g.id}`));
                      return (
                        <div
                          key={g.id}
                          className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-5 shadow-md flex items-center justify-between gap-4"
                        >
                          <div>
                            <h3 className="font-bold text-sm text-slate-900 dark:text-white">{g.title}</h3>
                            <p className="text-xs text-slate-600 dark:text-slate-300 mt-0.5">
                              {formatPlaytime(g.playtimeSeconds, lang)}
                              {hasSave ? " · Estado guardado" : ""}
                              {g.romMetadata ? ` · ${g.romMetadata.formatLabel}` : ""}
                            </p>
                          </div>
                          <button
                            onClick={() => {
                              sounds.playSnap();
                              setActiveGame(g);
                            }}
                            className="px-4 py-2 bg-red-600 hover:bg-red-500 text-white text-xs font-bold rounded-xl shadow-md cursor-pointer shrink-0"
                          >
                            {lang === "es" ? "Abrir" : "Open"}
                          </button>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            )}
          </>
        )}
      </main>

      {/* Bottom Nintendo Switch Application Dock & Footer */}
      <footer className="w-full bg-[#EBECEE] dark:bg-[#2D2D2D] border-t border-slate-300 dark:border-[#454545] py-4 px-10 flex flex-col items-center gap-3 transition-colors duration-200 shadow-lg">
        <div className="flex items-center justify-center gap-5">
          <button
            onClick={() => {
              sounds.playClick();
              setActiveTab("activity");
              setActiveGame(null);
            }}
            className={`w-14 h-14 rounded-full bg-white dark:bg-[#3D3D3D] shadow-md hover:shadow-lg hover:scale-105 flex items-center justify-center text-red-600 dark:text-red-400 border border-slate-200 dark:border-[#4D4D4D] transition-all cursor-pointer ${
              activeTab === "activity" ? "ring-4 ring-[#00C2E0] dark:ring-[#19D3F3]" : ""
            }`}
            title={lang === "es" ? "Registro de actividad" : "Activity Log"}
          >
            <Newspaper className="w-6 h-6" />
          </button>

          <button
            onClick={() => {
              sounds.playEShop();
              setActiveTab("eshop");
              setActiveGame(null);
            }}
            className={`w-14 h-14 rounded-full bg-white dark:bg-[#3D3D3D] shadow-md hover:shadow-lg hover:scale-105 flex items-center justify-center text-amber-500 dark:text-amber-400 border border-slate-200 dark:border-[#4D4D4D] transition-all cursor-pointer ${
              activeTab === "eshop" ? "ring-4 ring-[#00C2E0] dark:ring-[#19D3F3]" : ""
            }`}
            title="eShop / ROMs"
          >
            <ShoppingBag className="w-6 h-6" />
          </button>

          <button
            onClick={() => {
              sounds.playClick();
              setActiveTab("album");
              setActiveGame(null);
            }}
            className={`w-14 h-14 rounded-full bg-white dark:bg-[#3D3D3D] shadow-md hover:shadow-lg hover:scale-105 flex items-center justify-center text-blue-600 dark:text-sky-400 border border-slate-200 dark:border-[#4D4D4D] transition-all cursor-pointer ${
              activeTab === "album" ? "ring-4 ring-[#00C2E0] dark:ring-[#19D3F3]" : ""
            }`}
            title={lang === "es" ? "Álbum" : "Album"}
          >
            <Camera className="w-6 h-6" />
          </button>

          <button
            onClick={() => {
              sounds.playClick();
              setActiveTab("controllers");
              setActiveGame(null);
            }}
            className={`w-14 h-14 rounded-full bg-white dark:bg-[#3D3D3D] shadow-md hover:shadow-lg hover:scale-105 flex items-center justify-center text-slate-800 dark:text-slate-100 border border-slate-200 dark:border-[#4D4D4D] transition-all cursor-pointer ${
              activeTab === "controllers" ? "ring-4 ring-[#00C2E0] dark:ring-[#19D3F3]" : ""
            }`}
            title={lang === "es" ? "Mandos" : "Controllers"}
          >
            <Gamepad2 className="w-6 h-6" />
          </button>

          <button
            onClick={() => {
              sounds.playClick();
              setActiveTab("settings");
              setActiveGame(null);
            }}
            className={`w-14 h-14 rounded-full bg-white dark:bg-[#3D3D3D] shadow-md hover:shadow-lg hover:scale-105 flex items-center justify-center text-slate-800 dark:text-slate-100 border border-slate-200 dark:border-[#4D4D4D] transition-all cursor-pointer ${
              activeTab === "settings" ? "ring-4 ring-[#00C2E0] dark:ring-[#19D3F3]" : ""
            }`}
            title={lang === "es" ? "Configuración" : "Settings"}
          >
            <Settings className="w-6 h-6" />
          </button>

          <button
            onClick={() => {
              sounds.playSnap();
              setIsAsleep(true);
            }}
            className="w-14 h-14 rounded-full bg-white dark:bg-[#3D3D3D] shadow-md hover:shadow-lg hover:scale-105 flex items-center justify-center text-slate-800 dark:text-slate-100 border border-slate-200 dark:border-[#4D4D4D] transition-all cursor-pointer"
            title={lang === "es" ? "Modo de espera" : "Sleep Mode"}
          >
            <Power className="w-6 h-6 text-red-500" />
          </button>
        </div>

        <div className="w-full flex items-center justify-between text-xs text-slate-700 dark:text-slate-300 px-2 font-medium">
          <button
            onClick={() => {
              sounds.playClick();
              setActiveTab("controllers");
              setActiveGame(null);
            }}
            className="px-2.5 py-1 bg-white dark:bg-[#3D3D3D] rounded-lg shadow-sm border border-slate-300 dark:border-[#4D4D4D] inline-flex items-center gap-1.5 cursor-pointer hover:border-[#00C2E0]"
          >
            <Gamepad2 className="w-3.5 h-3.5" />
            <span>
              {connectedGamepadCount > 0
                ? `${connectedGamepadCount} ${lang === "es" ? "mando(s) activo(s)" : "controller(s) active"}`
                : (lang === "es" ? "Teclado activo" : "Keyboard active")}
            </span>
          </button>
          <div className="flex items-center gap-4">
            <button
              onClick={() => {
                sounds.playClick();
                setActiveTab("home");
                setActiveGame(null);
              }}
              className="px-2.5 py-1 rounded-lg bg-white dark:bg-[#3D3D3D] border border-slate-300 dark:border-[#4D4D4D] shadow-sm cursor-pointer hover:border-[#00C2E0]"
            >
              Ⓑ {lang === "es" ? "Volver (Esc)" : "Back (Esc)"}
            </button>
          </div>
        </div>
      </footer>
    </div>
  );
}
