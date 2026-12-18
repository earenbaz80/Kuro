import React, { useState, useEffect, useRef } from "react";
import { GyroCalibration, SwitchLanguage } from "../types";
import { sounds } from "../utils/audio";
import { ArrowLeft, Gamepad2, RefreshCw, Compass, Radio, CheckCircle2 } from "lucide-react";

interface ControllersModalProps {
  lang: SwitchLanguage;
  gyroCalibration: GyroCalibration;
  onCalibrateGyro: (offset: GyroCalibration) => void;
  onBack: () => void;
}

interface GamepadSnapshot {
  index: number;
  id: string;
  axes: number[];
  pressedButtons: number[];
  totalButtons: number;
  hasVibration: boolean;
}

export const ControllersModal: React.FC<ControllersModalProps> = ({
  lang,
  gyroCalibration,
  onCalibrateGyro,
  onBack,
}) => {
  const [gamepads, setGamepads] = useState<GamepadSnapshot[]>([]);
  const [rawGyro, setRawGyro] = useState<{ alpha: number; beta: number; gamma: number } | null>(null);
  const [sensorStatus, setSensorStatus] = useState<string>("");
  const [rumbleStatus, setRumbleStatus] = useState<string>("");
  const rawGyroRef = useRef<{ alpha: number; beta: number; gamma: number } | null>(null);

  useEffect(() => {
    const updateGamepads = () => {
      const gps = navigator.getGamepads ? Array.from(navigator.getGamepads()).filter(Boolean) as Gamepad[] : [];
      setGamepads(
        gps.map((gp) => ({
          index: gp.index,
          id: gp.id,
          axes: Array.from(gp.axes),
          pressedButtons: gp.buttons
            .map((b, idx) => (b.pressed ? idx : -1))
            .filter((idx) => idx !== -1),
          totalButtons: gp.buttons.length,
          hasVibration: Boolean(gp.vibrationActuator),
        }))
      );
    };

    const onConnected = () => {
      sounds.playSnap();
      updateGamepads();
    };
    const onDisconnected = () => updateGamepads();

    window.addEventListener("gamepadconnected", onConnected);
    window.addEventListener("gamepaddisconnected", onDisconnected);
    const interval = setInterval(updateGamepads, 60);

    const handleOrientation = (e: DeviceOrientationEvent) => {
      if (e.alpha === null && e.beta === null && e.gamma === null) return;
      const sample = {
        alpha: e.alpha ?? 0,
        beta: e.beta ?? 0,
        gamma: e.gamma ?? 0,
      };
      rawGyroRef.current = sample;
      setRawGyro(sample);
    };

    window.addEventListener("deviceorientation", handleOrientation);

    return () => {
      window.removeEventListener("gamepadconnected", onConnected);
      window.removeEventListener("gamepaddisconnected", onDisconnected);
      window.removeEventListener("deviceorientation", handleOrientation);
      clearInterval(interval);
    };
  }, []);

  const requestGyroPermission = async () => {
    sounds.playClick();
    if (typeof (DeviceOrientationEvent as any).requestPermission === "function") {
      try {
        const response = await (DeviceOrientationEvent as any).requestPermission();
        setSensorStatus(
          response === "granted"
            ? "Permiso de giroscopio concedido."
            : "Permiso de giroscopio denegado."
        );
      } catch {
        setSensorStatus("No se pudo solicitar permiso al sensor.");
      }
    }
  };

  const handleCalibrate = () => {
    sounds.playSnap();
    if (!rawGyroRef.current) {
      setSensorStatus("No se han recibido lecturas de giroscopio en este dispositivo.");
      return;
    }
    onCalibrateGyro({ ...rawGyroRef.current });
    setSensorStatus("Punto cero del giroscopio calibrado con las lecturas actuales.");
  };

  const handleRumble = async () => {
    sounds.playSnap();
    let triggered = false;
    if (navigator.vibrate) {
      triggered = navigator.vibrate([120, 40, 120]);
    }
    const gps = navigator.getGamepads ? navigator.getGamepads() : [];
    for (const gp of gps) {
      if (gp?.vibrationActuator) {
        try {
          await gp.vibrationActuator.playEffect("dual-rumble", {
            startDelay: 0,
            duration: 300,
            weakMagnitude: 1.0,
            strongMagnitude: 1.0,
          });
          triggered = true;
        } catch {}
      }
    }
    setRumbleStatus(
      triggered
        ? "Señal de vibración enviada al hardware conectado."
        : "Este dispositivo o navegador no reportó actuadores de vibración activos."
    );
  };

  const calibratedGyro = rawGyro
    ? {
        alpha: Math.round(rawGyro.alpha - gyroCalibration.alpha),
        beta: Math.round(rawGyro.beta - gyroCalibration.beta),
        gamma: Math.round(rawGyro.gamma - gyroCalibration.gamma),
      }
    : null;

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
              {lang === "es" ? "Mandos y Giroscopio Real" : "Controllers & Live Gyroscope"}
            </h1>
            <p className="text-slate-600 dark:text-slate-300 text-xs">
              Lectura directa de Web Gamepad API (Joy-Con, Pro Controller, Xbox, PS) y DeviceOrientationEvent.
            </p>
          </div>
        </div>
      </div>

      {/* Real Detected Gamepads Only */}
      <div className="mb-8">
        <h2 className="text-lg font-bold text-slate-900 dark:text-white mb-3 flex items-center gap-2">
          <Radio className="w-5 h-5 text-[#00A8CC] dark:text-[#19D3F3]" />
          <span>Mandos detectados ({gamepads.length})</span>
        </h2>

        {gamepads.length === 0 ? (
          <div className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-6 text-center text-slate-600 dark:text-slate-300 shadow-md">
            <p className="text-sm font-semibold text-slate-800 dark:text-white mb-1">
              No hay ningún mando físico conectado en este momento.
            </p>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Empareja tu Joy-Con o Pro Controller por Bluetooth/USB y pulsa cualquier botón para que el navegador lo active.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {gamepads.map((gp) => (
              <div key={gp.index} className="bg-white dark:bg-[#383838] border-2 border-[#00C2E0] dark:border-[#19D3F3] rounded-2xl p-5 shadow-md space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-sm text-slate-900 dark:text-white truncate">{gp.id}</span>
                  <span className="text-xs text-emerald-700 dark:text-emerald-400 font-semibold flex items-center gap-1 shrink-0">
                    <CheckCircle2 className="w-4 h-4" />
                    Puerto #{gp.index + 1}
                  </span>
                </div>
                <div className="text-xs text-slate-600 dark:text-slate-300 space-y-1 font-mono tabular-nums">
                  <div>Ejes analógicos: {gp.axes.map((a) => a.toFixed(2)).join(" | ")}</div>
                  <div>
                    Botones activos ({gp.totalButtons} totales):{" "}
                    {gp.pressedButtons.length > 0 ? gp.pressedButtons.map((b) => `#${b}`).join(", ") : "Ninguno pulsado"}
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Real Gyroscope / Motion Sensor Monitor */}
      <div className="bg-white dark:bg-[#383838] border border-slate-300 dark:border-[#4A4A4A] rounded-2xl p-6 mb-6 shadow-md">
        <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
          <div className="flex items-center gap-3">
            <Compass className="w-6 h-6 text-[#00A8CC] dark:text-[#19D3F3]" />
            <div>
              <h3 className="text-slate-900 dark:text-white font-bold text-base">Sensor de Giroscopio</h3>
              <p className="text-slate-600 dark:text-slate-300 text-xs">
                {calibratedGyro
                  ? "Recibiendo orientación real del hardware en tiempo real."
                  : "Esperando eventos reales de orientación del hardware (requiere dispositivo con sensor)."}
              </p>
            </div>
          </div>
          {typeof (DeviceOrientationEvent as any).requestPermission === "function" && (
            <button
              onClick={requestGyroPermission}
              className="px-4 py-2 bg-[#00A8CC] hover:bg-[#0092B2] text-white font-bold text-xs rounded-xl shadow-md cursor-pointer"
            >
              Permitir sensor
            </button>
          )}
        </div>

        <div className="grid grid-cols-3 gap-4 text-center">
          <div className="p-4 bg-slate-100 dark:bg-[#2D2D2D] rounded-xl border border-slate-200 dark:border-[#4A4A4A] shadow-sm">
            <span className="text-xs text-slate-500 dark:text-slate-400 block mb-1">Alfa (Yaw)</span>
            <span className="text-xl font-mono font-bold text-slate-900 dark:text-white tabular-nums">
              {calibratedGyro ? `${calibratedGyro.alpha}°` : "Sin señal"}
            </span>
          </div>
          <div className="p-4 bg-slate-100 dark:bg-[#2D2D2D] rounded-xl border border-slate-200 dark:border-[#4A4A4A] shadow-sm">
            <span className="text-xs text-slate-500 dark:text-slate-400 block mb-1">Beta (Pitch)</span>
            <span className="text-xl font-mono font-bold text-slate-900 dark:text-white tabular-nums">
              {calibratedGyro ? `${calibratedGyro.beta}°` : "Sin señal"}
            </span>
          </div>
          <div className="p-4 bg-slate-100 dark:bg-[#2D2D2D] rounded-xl border border-slate-200 dark:border-[#4A4A4A] shadow-sm">
            <span className="text-xs text-slate-500 dark:text-slate-400 block mb-1">Gamma (Roll)</span>
            <span className="text-xl font-mono font-bold text-slate-900 dark:text-white tabular-nums">
              {calibratedGyro ? `${calibratedGyro.gamma}°` : "Sin señal"}
            </span>
          </div>
        </div>

        <div className="mt-6 h-32 bg-slate-100 dark:bg-[#252525] rounded-xl border border-slate-300 dark:border-[#4D4D4D] flex items-center justify-center relative overflow-hidden shadow-inner">
          <div
            className="w-20 h-20 rounded-xl bg-gradient-to-br from-cyan-500 to-blue-600 shadow-2xl flex items-center justify-center text-white font-bold text-xs transition-transform duration-75"
            style={{
              transform: `perspective(400px) rotateX(${calibratedGyro?.beta ?? 0}deg) rotateY(${calibratedGyro?.gamma ?? 0}deg) rotateZ(${calibratedGyro?.alpha ?? 0}deg)`,
            }}
          >
            Sensor 3D
          </div>
        </div>

        {sensorStatus && <p className="text-xs text-[#00A8CC] dark:text-[#19D3F3] mt-3 font-medium">{sensorStatus}</p>}
        {rumbleStatus && <p className="text-xs text-slate-600 dark:text-slate-300 mt-2 font-medium">{rumbleStatus}</p>}
      </div>

      <div className="flex flex-wrap gap-4 justify-center">
        <button
          onClick={handleRumble}
          className="px-6 py-3 bg-red-600 hover:bg-red-500 text-white font-bold rounded-xl shadow-lg hover:shadow-xl transition-transform active:scale-95 flex items-center gap-2 cursor-pointer"
        >
          <Gamepad2 className="w-5 h-5" />
          <span>Probar vibración real</span>
        </button>
        <button
          onClick={handleCalibrate}
          className="px-6 py-3 bg-white dark:bg-[#3A3A3A] hover:bg-slate-200 dark:hover:bg-[#4A4A4A] border border-slate-300 dark:border-[#4D4D4D] text-slate-900 dark:text-white font-bold rounded-xl shadow-md hover:shadow-lg transition-transform active:scale-95 flex items-center gap-2 cursor-pointer"
        >
          <RefreshCw className="w-5 h-5" />
          <span>Calibrar punto cero</span>
        </button>
      </div>
    </div>
  );
};
