export type GameType =
  | "platformer"
  | "adventure"
  | "racing"
  | "puzzle"
  | "fighting"
  | "chip8"
  | "rom-inspector";

export interface RomMetadata {
  fileName: string;
  extension: string;
  sizeBytes: number;
  sha256: string;
  formatLabel: string;
  validHeader: boolean;
  headerSummary: string;
  entries?: { name: string; size: number; offset: number }[];
  details: { label: string; value: string }[];
  hexPreview: string[];
}

export interface Game {
  id: string;
  title: string;
  description: string;
  category: string;
  developer: string;
  bannerColor: string;
  playtimeSeconds: number;
  lastPlayedAt: string | null;
  gameType: GameType;
  controls: string;
  romId?: string;
  romMetadata?: RomMetadata;
}

export interface Screenshot {
  id: string;
  gameId: string;
  gameTitle: string;
  dataUrl: string;
  timestamp: string;
}

export interface UserProfile {
  name: string;
  iconBg: string;
}

export interface GyroCalibration {
  alpha: number;
  beta: number;
  gamma: number;
}

export type ActiveTab = "home" | "activity" | "eshop" | "album" | "controllers" | "settings" | "profile";

export type SwitchTheme = "light" | "dark";

export type SwitchLanguage = "es" | "en";
