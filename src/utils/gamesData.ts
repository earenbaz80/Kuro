import { Game, UserProfile, SwitchLanguage } from "../types";

export const INITIAL_GAMES: Game[] = [
  {
    id: "blaster-master",
    title: "Blaster Master Zero",
    description: "Plataformas de acción lateral con disparos, plataformas móviles y enemigos.",
    category: "Action",
    developer: "Inti Creates",
    bannerColor: "from-blue-700 to-indigo-900",
    playtimeSeconds: 0,
    lastPlayedAt: null,
    gameType: "platformer",
    controls: "Flechas/WASD: Mover | Espacio/A: Saltar | X/S: Disparar",
  },
  {
    id: "mario-kart-8",
    title: "Mario Kart 8 Deluxe",
    description: "Carreras arcade por circuito con derrapes, rivales, vueltas y control por giroscopio.",
    category: "Racing",
    developer: "Nintendo EPD",
    bannerColor: "from-red-600 to-blue-600",
    playtimeSeconds: 0,
    lastPlayedAt: null,
    gameType: "racing",
    controls: "Izquierda/Derecha o Giroscopio: Girar | Arriba/W: Acelerar | Espacio: Turbo",
  },
  {
    id: "puyo-puyo-tetris",
    title: "Puyo Puyo Tetris",
    description: "Puzzle clásico de bloques con rotación, limpieza de líneas y velocidad progresiva.",
    category: "Puzzle",
    developer: "Sega",
    bannerColor: "from-yellow-500 to-green-600",
    playtimeSeconds: 0,
    lastPlayedAt: null,
    gameType: "puzzle",
    controls: "Izquierda/Derecha: Mover | Arriba: Rotar | Abajo: Bajar | Espacio: Caída rápida",
  },
  {
    id: "street-fighter-2",
    title: "Ultra Street Fighter II",
    description: "Combate arcade 1v1 en arena con puñetazos, patadas, bloqueo y ataques especiales.",
    category: "Fighting",
    developer: "Capcom",
    bannerColor: "from-red-500 to-amber-600",
    playtimeSeconds: 0,
    lastPlayedAt: null,
    gameType: "fighting",
    controls: "Izq/Der: Mover | Arriba: Saltar | Z/S: Golpe | X/D: Especial | Abajo: Cubrirse",
  },
  {
    id: "zelda-botw",
    title: "The Legend of Zelda",
    description: "Exploración de mazmorra en vista cenital con espada, llaves, cofres y enemigos.",
    category: "Adventure",
    developer: "Nintendo EPD",
    bannerColor: "from-emerald-600 to-teal-800",
    playtimeSeconds: 0,
    lastPlayedAt: null,
    gameType: "adventure",
    controls: "Flechas/WASD: Mover | Espacio/Z: Espada | Recoge la llave para abrir la puerta",
  },
];

export const DEFAULT_USER: UserProfile = {
  name: "Jugador",
  iconBg: "bg-blue-500",
};

export function formatPlaytime(seconds: number, lang: SwitchLanguage = "es"): string {
  if (!seconds || seconds < 5) {
    return lang === "es" ? "Sin jugar aún" : "Not played yet";
  }
  if (seconds < 60) {
    return `${seconds} s`;
  }
  const mins = Math.floor(seconds / 60);
  if (mins < 60) {
    return lang === "es" ? `${mins} min jugados` : `${mins} min played`;
  }
  const hrs = (seconds / 3600).toFixed(1);
  return lang === "es" ? `${hrs} h jugadas` : `${hrs} hrs played`;
}
