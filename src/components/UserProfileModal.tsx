import React, { useState } from "react";
import { UserProfile, Game, SwitchLanguage } from "../types";
import { sounds } from "../utils/audio";
import { formatPlaytime } from "../utils/gamesData";
import { ArrowLeft, Clock, Gamepad2, Camera, Check } from "lucide-react";

interface UserProfileModalProps {
  user: UserProfile;
  games: Game[];
  screenshotsCount: number;
  lang: SwitchLanguage;
  onUpdateUser: (user: UserProfile) => void;
  onBack: () => void;
}

const AVATAR_COLORS = ["bg-blue-500", "bg-red-500", "bg-emerald-500", "bg-amber-500", "bg-purple-600"];

export const UserProfileModal: React.FC<UserProfileModalProps> = ({
  user,
  games,
  screenshotsCount,
  lang,
  onUpdateUser,
  onBack,
}) => {
  const [nameInput, setNameInput] = useState(user.name);
  const [savedNotice, setSavedNotice] = useState(false);

  const totalSeconds = games.reduce((sum, g) => sum + (g.playtimeSeconds || 0), 0);

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = nameInput.trim();
    if (!trimmed) return;
    sounds.playSnap();
    onUpdateUser({ ...user, name: trimmed });
    setSavedNotice(true);
    setTimeout(() => setSavedNotice(false), 2000);
  };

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
              {lang === "es" ? "Página de usuario" : "User Page"}
            </h1>
            <p className="text-slate-600 dark:text-slate-300 text-xs">
              {lang === "es" ? "Edita tu perfil y consulta estadísticas reales de uso." : "Edit your profile and view real tracked usage."}
            </p>
          </div>
        </div>
      </div>

      <div className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-8 flex flex-col md:flex-row items-center gap-8 shadow-md">
        <div className="flex flex-col items-center gap-4">
          <div className={`w-32 h-32 rounded-full ${user.iconBg} flex items-center justify-center text-white font-extrabold text-5xl shadow-xl border-4 border-white dark:border-[#4A4A4A]`}>
            {user.name.charAt(0).toUpperCase()}
          </div>
          <div className="flex gap-2">
            {AVATAR_COLORS.map((bg) => (
              <button
                key={bg}
                type="button"
                onClick={() => {
                  sounds.playClick();
                  onUpdateUser({ ...user, iconBg: bg });
                }}
                className={`w-6 h-6 rounded-full ${bg} shadow-md cursor-pointer ${
                  user.iconBg === bg ? "ring-2 ring-offset-2 ring-[#00C2E0]" : ""
                }`}
                aria-label={`Color ${bg}`}
              />
            ))}
          </div>
        </div>

        <div className="flex-1 space-y-5 text-center md:text-left w-full">
          <form onSubmit={handleSave} className="flex flex-wrap items-center justify-center md:justify-start gap-3">
            <input
              type="text"
              value={nameInput}
              maxLength={20}
              onChange={(e) => setNameInput(e.target.value)}
              className="bg-slate-100 dark:bg-[#2D2D2D] border border-slate-300 dark:border-[#4A4A4A] rounded-xl px-4 py-2 text-lg font-bold text-slate-900 dark:text-white focus:outline-none focus:border-[#00C2E0] shadow-sm"
            />
            <button
              type="submit"
              className="px-4 py-2.5 bg-[#00A8CC] hover:bg-[#0092B2] text-white font-bold text-xs rounded-xl shadow-md hover:shadow-lg flex items-center gap-1.5 cursor-pointer"
            >
              <Check className="w-4 h-4" />
              <span>{savedNotice ? (lang === "es" ? "Guardado" : "Saved") : (lang === "es" ? "Guardar nombre" : "Save name")}</span>
            </button>
          </form>

          <div className="flex flex-wrap items-center justify-center md:justify-start gap-3 text-xs text-slate-700 dark:text-slate-200">
            <div className="flex items-center gap-1.5 bg-slate-100 dark:bg-[#2D2D2D] border border-slate-200 dark:border-[#4A4A4A] px-3 py-1.5 rounded-lg shadow-sm">
              <Clock className="w-4 h-4 text-amber-500" />
              <span>
                {lang === "es" ? "Tiempo real jugado:" : "Real playtime:"} {formatPlaytime(totalSeconds, lang)}
              </span>
            </div>
            <div className="flex items-center gap-1.5 bg-slate-100 dark:bg-[#2D2D2D] border border-slate-200 dark:border-[#4A4A4A] px-3 py-1.5 rounded-lg shadow-sm tabular-nums">
              <Gamepad2 className="w-4 h-4 text-[#00A8CC]" />
              <span>{games.length} {lang === "es" ? "títulos en consola" : "titles installed"}</span>
            </div>
            <div className="flex items-center gap-1.5 bg-slate-100 dark:bg-[#2D2D2D] border border-slate-200 dark:border-[#4A4A4A] px-3 py-1.5 rounded-lg shadow-sm tabular-nums">
              <Camera className="w-4 h-4 text-blue-500" />
              <span>{screenshotsCount} {lang === "es" ? "capturas" : "screenshots"}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
