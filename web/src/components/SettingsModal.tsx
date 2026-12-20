import React, { useState, useEffect } from "react";
import { SwitchTheme, SwitchLanguage } from "../types";
import { sounds } from "../utils/audio";
import { formatBytes } from "../utils/romParser";
import { ArrowLeft, Monitor, Volume2, Globe, Shield, Check, Trash2, Download, Smartphone } from "lucide-react";

interface SettingsModalProps {
  onBack: () => void;
  theme: SwitchTheme;
  onSelectTheme: (theme: SwitchTheme) => void;
  lang: SwitchLanguage;
  onSelectLang: (lang: SwitchLanguage) => void;
  gamesCount: number;
  screenshotsCount: number;
  onClearSaveStates: () => void;
}

export const SettingsModal: React.FC<SettingsModalProps> = ({
  onBack,
  theme,
  onSelectTheme,
  lang,
  onSelectLang,
  gamesCount,
  screenshotsCount,
  onClearSaveStates,
}) => {
  const [soundEnabled, setSoundEnabled] = useState(sounds.enabled);
  const [storageUsage, setStorageUsage] = useState<string>("Calculando...");
  const [saveCount, setSaveCount] = useState(0);

  const refreshStorageStats = async () => {
    let saves = 0;
    let localBytes = 0;
    for (let i = 0; i < localStorage.length; i++) {
      const k = localStorage.key(i);
      if (k) {
        if (k.startsWith("switchjs_save_")) saves++;
        const val = localStorage.getItem(k) || "";
        localBytes += (k.length + val.length) * 2;
      }
    }
    setSaveCount(saves);

    if (navigator.storage?.estimate) {
      try {
        const est = await navigator.storage.estimate();
        const used = est.usage ?? localBytes;
        const quota = est.quota ?? 0;
        setStorageUsage(
          quota > 0
            ? `${formatBytes(used)} / ${formatBytes(quota)}`
            : formatBytes(used)
        );
        return;
      } catch {}
    }
    setStorageUsage(formatBytes(localBytes));
  };

  useEffect(() => {
    refreshStorageStats();
  }, [gamesCount, screenshotsCount]);

  return (
    <div className="flex-1 flex flex-col px-10 py-6 max-w-7xl mx-auto w-full overflow-y-auto bg-[#EBECEE] dark:bg-[#2D2D2D] transition-colors duration-200">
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
              {lang === "es" ? "Configuración de la consola" : "System Settings"}
            </h1>
            <p className="text-slate-600 dark:text-slate-300 text-xs">
              {lang === "es"
                ? "Tema del sistema, audio, idioma y almacenamiento real del navegador."
                : "System theme, audio, language, and real browser storage metrics."}
            </p>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {/* Authentic Nintendo Switch Themes Selector */}
        <div className="md:col-span-2 bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-6 shadow-md">
          <div className="flex items-center gap-3 mb-4">
            <Monitor className="w-5 h-5 text-[#00A8CC] dark:text-[#19D3F3]" />
            <div>
              <h3 className="text-slate-900 dark:text-white font-bold text-base">
                {lang === "es" ? "Temas" : "Themes"}
              </h3>
              <p className="text-slate-600 dark:text-slate-300 text-xs">
                {lang === "es"
                  ? "Alterna entre Blanco sencillo y Negro sencillo."
                  : "Switch between Basic White and Basic Black."}
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <button
              onClick={() => {
                sounds.playSnap();
                onSelectTheme("light");
              }}
              className={`p-4 rounded-xl border-2 text-left transition-all flex items-center gap-4 cursor-pointer shadow-md hover:shadow-lg ${
                theme === "light"
                  ? "border-[#00C2E0] bg-cyan-50/70 dark:bg-cyan-950/30"
                  : "border-slate-200 dark:border-[#4A4A4A] bg-slate-50 dark:bg-[#2F2F2F] hover:border-slate-300 dark:hover:border-[#606060]"
              }`}
            >
              <div className="w-24 h-16 rounded-lg bg-[#EBECEE] border border-slate-300 p-2 flex flex-col justify-between shrink-0 shadow-inner">
                <div className="flex justify-between items-center">
                  <div className="w-2.5 h-2.5 rounded-full bg-blue-500"></div>
                  <div className="w-5 h-1.5 rounded bg-slate-400"></div>
                </div>
                <div className="flex gap-1.5">
                  <div className="w-5 h-5 rounded bg-red-500 border border-[#00C2E0]"></div>
                  <div className="w-5 h-5 rounded bg-blue-500"></div>
                  <div className="w-5 h-5 rounded bg-amber-400"></div>
                </div>
              </div>

              <div className="flex-1 min-w-0">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-sm text-slate-900 dark:text-white">
                    {lang === "es" ? "Blanco sencillo" : "Basic White"}
                  </span>
                  {theme === "light" && (
                    <span className="w-5 h-5 rounded-full bg-[#00A8CC] text-white flex items-center justify-center shrink-0 shadow-sm">
                      <Check className="w-3.5 h-3.5" />
                    </span>
                  )}
                </div>
                <p className="text-xs text-slate-600 dark:text-slate-300 mt-1">
                  {lang === "es" ? "Tema claro oficial." : "Official light theme."}
                </p>
              </div>
            </button>

            <button
              onClick={() => {
                sounds.playSnap();
                onSelectTheme("dark");
              }}
              className={`p-4 rounded-xl border-2 text-left transition-all flex items-center gap-4 cursor-pointer shadow-md hover:shadow-lg ${
                theme === "dark"
                  ? "border-[#19D3F3] bg-cyan-50/70 dark:bg-[#253B42]"
                  : "border-slate-200 dark:border-[#4A4A4A] bg-slate-50 dark:bg-[#2F2F2F] hover:border-slate-300 dark:hover:border-[#606060]"
              }`}
            >
              <div className="w-24 h-16 rounded-lg bg-[#2D2D2D] border border-[#4A4A4A] p-2 flex flex-col justify-between shrink-0 shadow-inner">
                <div className="flex justify-between items-center">
                  <div className="w-2.5 h-2.5 rounded-full bg-blue-500"></div>
                  <div className="w-5 h-1.5 rounded bg-slate-500"></div>
                </div>
                <div className="flex gap-1.5">
                  <div className="w-5 h-5 rounded bg-red-500 border border-[#19D3F3]"></div>
                  <div className="w-5 h-5 rounded bg-blue-500"></div>
                  <div className="w-5 h-5 rounded bg-amber-400"></div>
                </div>
              </div>

              <div className="flex-1 min-w-0">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-sm text-slate-900 dark:text-white">
                    {lang === "es" ? "Negro sencillo" : "Basic Black"}
                  </span>
                  {theme === "dark" && (
                    <span className="w-5 h-5 rounded-full bg-[#19D3F3] text-slate-900 flex items-center justify-center shrink-0 shadow-sm">
                      <Check className="w-3.5 h-3.5" />
                    </span>
                  )}
                </div>
                <p className="text-xs text-slate-600 dark:text-slate-300 mt-1">
                  {lang === "es" ? "Tema oscuro oficial." : "Official dark theme."}
                </p>
              </div>
            </button>
          </div>
        </div>

        {/* Audio */}
        <div className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-6 shadow-md">
          <div className="flex items-center gap-3 mb-4">
            <Volume2 className="w-5 h-5 text-red-600 dark:text-red-400" />
            <h3 className="text-slate-900 dark:text-white font-bold text-base">
              {lang === "es" ? "Sonido del sistema" : "System Audio"}
            </h3>
          </div>
          <label className="flex items-center justify-between cursor-pointer">
            <span className="text-slate-700 dark:text-slate-200 text-xs font-medium">
              {lang === "es" ? "Efectos de sonido Web Audio" : "Web Audio UI sound effects"}
            </span>
            <input
              type="checkbox"
              checked={soundEnabled}
              onChange={(e) => {
                sounds.enabled = e.target.checked;
                setSoundEnabled(e.target.checked);
                if (e.target.checked) sounds.playClick();
              }}
              className="w-5 h-5 accent-[#00A8CC] cursor-pointer"
            />
          </label>
        </div>

        {/* Real Language Switcher */}
        <div className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-6 shadow-md">
          <div className="flex items-center gap-3 mb-4">
            <Globe className="w-5 h-5 text-red-600 dark:text-red-400" />
            <h3 className="text-slate-900 dark:text-white font-bold text-base">
              {lang === "es" ? "Idioma" : "Language"}
            </h3>
          </div>
          <select
            value={lang}
            onChange={(e) => {
              sounds.playClick();
              onSelectLang(e.target.value as SwitchLanguage);
            }}
            className="w-full bg-slate-100 dark:bg-[#2D2D2D] border border-slate-300 dark:border-[#4A4A4A] rounded-xl px-4 py-2.5 text-slate-900 dark:text-white text-xs font-medium focus:outline-none focus:border-[#00C2E0] shadow-sm cursor-pointer"
          >
            <option value="es">Español</option>
            <option value="en">English</option>
          </select>
        </div>

        {/* Real Storage & Data Stats */}
        <div className="md:col-span-2 bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-6 shadow-md">
          <div className="flex items-center justify-between gap-3 mb-4">
            <div className="flex items-center gap-3">
              <Shield className="w-5 h-5 text-red-600 dark:text-red-400" />
              <h3 className="text-slate-900 dark:text-white font-bold text-base">
                {lang === "es" ? "Gestión de datos reales" : "Real Storage Management"}
              </h3>
            </div>
            {saveCount > 0 && (
              <button
                onClick={() => {
                  sounds.playSnap();
                  onClearSaveStates();
                  refreshStorageStats();
                }}
                className="flex items-center gap-1.5 px-3 py-1.5 bg-red-600 hover:bg-red-500 text-white text-xs font-bold rounded-xl shadow-md cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
                <span>{lang === "es" ? "Borrar estados guardados" : "Clear Save States"}</span>
              </button>
            )}
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 text-xs text-slate-600 dark:text-slate-300">
            <div className="flex justify-between sm:flex-col sm:gap-1 p-3 rounded-xl bg-slate-100 dark:bg-[#2D2D2D] shadow-sm">
              <span>{lang === "es" ? "Uso real en navegador" : "Real browser usage"}</span>
              <strong className="text-slate-900 dark:text-white tabular-nums">{storageUsage}</strong>
            </div>
            <div className="flex justify-between sm:flex-col sm:gap-1 p-3 rounded-xl bg-slate-100 dark:bg-[#2D2D2D] shadow-sm">
              <span>{lang === "es" ? "Estados guardados" : "Save States"}</span>
              <strong className="text-[#00A8CC] dark:text-[#19D3F3] tabular-nums">{saveCount}</strong>
            </div>
            <div className="flex justify-between sm:flex-col sm:gap-1 p-3 rounded-xl bg-slate-100 dark:bg-[#2D2D2D] shadow-sm">
              <span>{lang === "es" ? "Títulos / Capturas" : "Titles / Captures"}</span>
              <strong className="text-slate-900 dark:text-white tabular-nums">
                {gamesCount} / {screenshotsCount}
              </strong>
            </div>
          </div>
        </div>

        {/* Native Android (Kotlin + C++ NDK) Export */}
        <div className="md:col-span-2 bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-6 shadow-md flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-xl bg-emerald-500/10 border border-emerald-400 flex items-center justify-center text-emerald-600 dark:text-emerald-400 shrink-0 shadow-sm">
              <Smartphone className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-slate-900 dark:text-white font-bold text-base">
                {lang === "es"
                  ? "Proyecto Android Studio (Kotlin + C++ NDK)"
                  : "Android Studio Project (Kotlin + C++ NDK)"}
              </h3>
              <p className="text-slate-600 dark:text-slate-300 text-xs">
                {lang === "es"
                  ? "Descarga el código nativo en Kotlin (Jetpack Compose) + motor CHIP-8 y analizador .NSP en C++17 listos para compilar."
                  : "Download the native Kotlin (Jetpack Compose) + C++17 CHIP-8 & .NSP parser project ready for Android Studio."}
              </p>
            </div>
          </div>

          <a
            href="/api/export-android"
            download="SwitchOS-Android-Kotlin-Cpp.zip"
            onClick={() => sounds.playSnap()}
            className="px-5 py-2.5 bg-emerald-600 hover:bg-emerald-500 text-white font-bold text-xs rounded-xl shadow-md hover:shadow-lg transition-all flex items-center gap-2 whitespace-nowrap active:scale-95"
          >
            <Download className="w-4 h-4" />
            <span>{lang === "es" ? "Descargar .ZIP" : "Download .ZIP"}</span>
          </a>
        </div>
      </div>
    </div>
  );
};
