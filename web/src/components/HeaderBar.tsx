import React, { useEffect, useState } from "react";
import { UserProfile, ActiveTab, SwitchTheme, SwitchLanguage } from "../types";
import { sounds } from "../utils/audio";
import { Wifi, WifiOff, Battery, BatteryCharging, Sun, Moon } from "lucide-react";

interface HeaderBarProps {
  user: UserProfile;
  activeTab: ActiveTab;
  onSelectTab: (tab: ActiveTab) => void;
  theme: SwitchTheme;
  onToggleTheme: () => void;
  lang: SwitchLanguage;
}

export const HeaderBar: React.FC<HeaderBarProps> = ({
  user,
  onSelectTab,
  theme,
  onToggleTheme,
  lang,
}) => {
  const [timeStr, setTimeStr] = useState("");
  const [isOnline, setIsOnline] = useState<boolean>(typeof navigator !== "undefined" ? navigator.onLine : true);
  const [batteryInfo, setBatteryInfo] = useState<{ level: number; charging: boolean } | null>(null);

  useEffect(() => {
    const updateTime = () => {
      const now = new Date();
      setTimeStr(now.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }));
    };
    updateTime();
    const interval = setInterval(updateTime, 1000);
    return () => clearInterval(interval);
  }, []);

  useEffect(() => {
    const onOnline = () => setIsOnline(true);
    const onOffline = () => setIsOnline(false);
    window.addEventListener("online", onOnline);
    window.addEventListener("offline", onOffline);
    return () => {
      window.removeEventListener("online", onOnline);
      window.removeEventListener("offline", onOffline);
    };
  }, []);

  useEffect(() => {
    let batteryObj: any = null;
    const updateBattery = () => {
      if (!batteryObj) return;
      setBatteryInfo({
        level: Math.round(batteryObj.level * 100),
        charging: Boolean(batteryObj.charging),
      });
    };

    const nav = navigator as any;
    if (typeof nav.getBattery === "function") {
      nav.getBattery().then((bat: any) => {
        batteryObj = bat;
        updateBattery();
        bat.addEventListener("levelchange", updateBattery);
        bat.addEventListener("chargingchange", updateBattery);
      }).catch(() => {});
    }

    return () => {
      if (batteryObj) {
        batteryObj.removeEventListener("levelchange", updateBattery);
        batteryObj.removeEventListener("chargingchange", updateBattery);
      }
    };
  }, []);

  return (
    <header className="w-full flex items-center justify-between px-8 py-4 select-none bg-[#EBECEE] dark:bg-[#2D2D2D] transition-colors duration-200">
      {/* User Profile Avatar */}
      <button
        onClick={() => {
          sounds.playClick();
          onSelectTab("profile");
        }}
        className="flex items-center gap-3 group focus:outline-none focus-visible:ring-2 focus-visible:ring-[#00C2E0] rounded-full shadow-md hover:shadow-lg transition-all cursor-pointer"
        title={user.name}
      >
        <div
          className={`w-12 h-12 rounded-full ${user.iconBg} flex items-center justify-center text-white font-bold text-xl shadow-md group-hover:scale-105 transition-transform border-2 border-white dark:border-[#4A4A4A]`}
        >
          {user.name.charAt(0).toUpperCase()}
        </div>
      </button>

      {/* Right Status Indicators: Theme Toggle, Time, Real Network, Real Battery */}
      <div className="flex items-center gap-5 text-slate-800 dark:text-slate-100">
        <button
          onClick={() => {
            sounds.playClick();
            onToggleTheme();
          }}
          className="flex items-center gap-2 px-3.5 py-2 rounded-full bg-white dark:bg-[#3A3A3A] border border-slate-300 dark:border-[#4D4D4D] text-slate-800 dark:text-slate-100 text-xs font-semibold shadow-md hover:shadow-lg hover:border-[#00C2E0] dark:hover:border-[#19D3F3] transition-all cursor-pointer whitespace-nowrap shrink-0"
          aria-label="Cambiar tema de consola"
        >
          {theme === "light" ? (
            <>
              <Moon className="w-3.5 h-3.5 text-slate-700" />
              <span>{lang === "es" ? "Negro sencillo" : "Basic Black"}</span>
            </>
          ) : (
            <>
              <Sun className="w-3.5 h-3.5 text-amber-400" />
              <span>{lang === "es" ? "Blanco sencillo" : "Basic White"}</span>
            </>
          )}
        </button>

        <div className="text-slate-900 dark:text-white font-mono font-bold text-lg tracking-wide tabular-nums">
          {timeStr}
        </div>

        <div
          className="flex items-center gap-1.5"
          title={isOnline ? (lang === "es" ? "En línea" : "Online") : (lang === "es" ? "Sin conexión" : "Offline")}
        >
          {isOnline ? (
            <Wifi className="w-5 h-5 text-slate-800 dark:text-white" />
          ) : (
            <WifiOff className="w-5 h-5 text-red-600 dark:text-red-400" />
          )}
        </div>

        {batteryInfo && (
          <div
            className="flex items-center gap-1 font-mono text-xs font-bold tabular-nums"
            title={`${batteryInfo.level}%${batteryInfo.charging ? " (Cargando)" : ""}`}
          >
            {batteryInfo.charging ? (
              <BatteryCharging className="w-6 h-6 text-emerald-600 dark:text-emerald-400" />
            ) : (
              <Battery className="w-6 h-6 text-slate-800 dark:text-white" />
            )}
            <span>{batteryInfo.level}%</span>
          </div>
        )}
      </div>
    </header>
  );
};
