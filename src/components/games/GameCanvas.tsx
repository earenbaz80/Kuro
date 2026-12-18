import React, { useEffect, useRef, useState } from "react";
import { Game, GyroCalibration } from "../../types";
import { sounds } from "../../utils/audio";
import { Chip8CPU } from "../../utils/chip8";
import { loadRomBytes } from "../../utils/romStorage";
import { RomInspectorView } from "./RomInspectorView";
import { Camera, Volume2, VolumeX, RotateCcw, Home, Gamepad2, Save, FolderOpen } from "lucide-react";

interface GameCanvasProps {
  game: Game;
  gyroCalibration: GyroCalibration;
  onPlaytimeTick: (gameId: string, deltaSeconds: number) => void;
  onExit: () => void;
  onCapture: (dataUrl: string) => void;
}

const TETROMINOS = [
  { shape: [[1, 1, 1, 1]], color: "#06b6d4" }, // I
  { shape: [[1, 1], [1, 1]], color: "#eab308" }, // O
  { shape: [[0, 1, 0], [1, 1, 1]], color: "#a855f7" }, // T
  { shape: [[0, 1, 1], [1, 1, 0]], color: "#22c55e" }, // S
  { shape: [[1, 1, 0], [0, 1, 1]], color: "#ef4444" }, // Z
  { shape: [[1, 0, 0], [1, 1, 1]], color: "#3b82f6" }, // J
  { shape: [[0, 0, 1], [1, 1, 1]], color: "#f97316" }, // L
];

const CHIP8_KEYMAP: Record<string, number> = {
  Digit1: 0x1, Digit2: 0x2, Digit3: 0x3, Digit4: 0xc,
  KeyQ: 0x4, KeyW: 0x5, KeyE: 0x6, KeyR: 0xd,
  KeyA: 0x7, KeyS: 0x8, KeyD: 0x9, KeyF: 0xe,
  KeyZ: 0xa, KeyX: 0x0, KeyC: 0xb, KeyV: 0xf,
  ArrowUp: 0x5, ArrowDown: 0x8, ArrowLeft: 0x7, ArrowRight: 0x9, Space: 0x6,
};

export const GameCanvas: React.FC<GameCanvasProps> = (props) => {
  if (props.game.gameType === "rom-inspector") {
    return <RomInspectorView game={props.game} onExit={props.onExit} />;
  }
  return <GameSession {...props} />;
};

const GameSession: React.FC<GameCanvasProps> = ({
  game,
  gyroCalibration,
  onPlaytimeTick,
  onExit,
  onCapture,
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const [score, setScore] = useState(0);
  const [lives, setLives] = useState(3);
  const [hudExtra, setHudExtra] = useState("");
  const [gameOver, setGameOver] = useState(false);
  const [gameWon, setGameWon] = useState(false);
  const [soundOn, setSoundOn] = useState(true);
  const [gamepadConnected, setGamepadConnected] = useState(false);
  const [toastMessage, setToastMessage] = useState<string | null>(null);
  const [restartSeed, setRestartSeed] = useState(0);

  const gyroTiltRef = useRef(0);
  const gyroCalibrationRef = useRef(gyroCalibration);
  const soundOnRef = useRef(soundOn);
  const gameOverRef = useRef(false);
  const gameWonRef = useRef(false);
  const chip8Ref = useRef<Chip8CPU | null>(null);
  const engineStateRef = useRef<any>({});
  const scoreRef = useRef(0);
  const livesRef = useRef(3);

  useEffect(() => {
    gyroCalibrationRef.current = gyroCalibration;
  }, [gyroCalibration]);

  useEffect(() => {
    soundOnRef.current = soundOn;
  }, [soundOn]);

  const setGameOverState = (value: boolean) => {
    gameOverRef.current = value;
    setGameOver(value);
  };

  const setGameWonState = (value: boolean) => {
    gameWonRef.current = value;
    setGameWon(value);
  };

  const showToast = (msg: string) => {
    setToastMessage(msg);
    setTimeout(() => setToastMessage(null), 2400);
  };

  // Track real playtime every 5 seconds while game is open
  useEffect(() => {
    const timer = setInterval(() => {
      onPlaytimeTick(game.id, 5);
    }, 5000);
    return () => clearInterval(timer);
  }, [game.id, onPlaytimeTick]);

  const handleSaveState = () => {
    sounds.playSnap();
    try {
      const payload =
        game.gameType === "chip8" && chip8Ref.current
          ? { type: "chip8", snapshot: chip8Ref.current.exportSnapshot() }
          : {
              type: game.gameType,
              state: engineStateRef.current,
              score: scoreRef.current,
              lives: livesRef.current,
            };
      localStorage.setItem(`switchjs_save_${game.id}`, JSON.stringify(payload));
      showToast("Estado guardado en almacenamiento local");
    } catch {
      showToast("Error al guardar el estado");
    }
  };

  const handleLoadState = () => {
    sounds.playSnap();
    const raw = localStorage.getItem(`switchjs_save_${game.id}`);
    if (!raw) {
      showToast("No hay ningún estado guardado para este juego");
      return;
    }
    try {
      const parsed = JSON.parse(raw);
      if (parsed.type === "chip8" && chip8Ref.current && parsed.snapshot) {
        chip8Ref.current.importSnapshot(parsed.snapshot);
        setGameOverState(false);
        setGameWonState(false);
        showToast("Estado de CPU CHIP-8 cargado");
        return;
      }
      if (parsed.type === game.gameType && parsed.state) {
        engineStateRef.current = parsed.state;
        scoreRef.current = parsed.score ?? 0;
        livesRef.current = parsed.lives ?? 3;
        setScore(scoreRef.current);
        setLives(livesRef.current);
        setGameOverState(false);
        setGameWonState(false);
        showToast("Estado de partida cargado");
      }
    } catch {
      showToast("El archivo de guardado está corrupto");
    }
  };

  useEffect(() => {
    sounds.playStartGame();
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const keys: Record<string, boolean> = {};
    const prevKeys: Record<string, boolean> = {};
    let gpPrevJump = false;
    let gpPrevAction = false;
    let animationId = 0;
    let active = true;

    const updateScore = (val: number) => {
      scoreRef.current = val;
      setScore(val);
    };
    const updateLives = (val: number) => {
      livesRef.current = val;
      setLives(val);
    };

    const setFreshState = () => {
      updateScore(0);
      updateLives(3);
      setGameOverState(false);
      setGameWonState(false);
      setHudExtra("");

      if (game.gameType === "platformer") {
        engineStateRef.current = {
          player: { x: 50, y: 260, vx: 0, vy: 0, w: 30, h: 34, grounded: false, dir: 1, cooldown: 0 },
          bullets: [] as any[],
          platforms: [
            { x: 0, y: 390, w: 2400, h: 60, type: "ground" },
            { x: 260, y: 300, w: 130, h: 18 },
            { x: 470, y: 230, w: 140, h: 18 },
            { x: 700, y: 290, w: 150, h: 18 },
            { x: 960, y: 210, w: 160, h: 18 },
            { x: 1240, y: 270, w: 170, h: 18 },
            { x: 1540, y: 210, w: 150, h: 18 },
            { x: 1820, y: 290, w: 180, h: 18 },
          ],
          coins: [
            { x: 310, y: 265, collected: false },
            { x: 530, y: 195, collected: false },
            { x: 770, y: 255, collected: false },
            { x: 1030, y: 175, collected: false },
            { x: 1320, y: 235, collected: false },
            { x: 1610, y: 175, collected: false },
            { x: 1900, y: 255, collected: false },
          ],
          enemies: [
            { x: 430, y: 358, vx: -1.6, w: 30, h: 32, minX: 280, maxX: 620, hp: 2 },
            { x: 850, y: 358, vx: 2.0, w: 30, h: 32, minX: 700, maxX: 1080, hp: 2 },
            { x: 1400, y: 358, vx: -2.2, w: 30, h: 32, minX: 1240, maxX: 1660, hp: 3 },
          ],
          cameraX: 0,
          goalX: 2180,
        };
      } else if (game.gameType === "racing") {
        engineStateRef.current = {
          kart: { x: 400, y: 365, angle: 0, speed: 0, lap: 1, checkpoint: false, boost: 0 },
          rivals: [
            { x: 360, y: 350, angle: 0, speed: 3.1, color: "#22c55e", t: 0.02 },
            { x: 360, y: 382, angle: 0, speed: 2.85, color: "#eab308", t: 0.98 },
          ],
        };
      } else if (game.gameType === "puzzle") {
        const board = Array.from({ length: 20 }, () => Array(10).fill(""));
        const first = TETROMINOS[Math.floor(Math.random() * TETROMINOS.length)];
        const next = TETROMINOS[Math.floor(Math.random() * TETROMINOS.length)];
        engineStateRef.current = {
          board,
          piece: { x: 3, y: 0, shape: first.shape, color: first.color },
          next,
          lines: 0,
          dropCounter: 0,
          lastTime: performance.now(),
        };
      } else if (game.gameType === "fighting") {
        engineStateRef.current = {
          p1: { x: 170, y: 310, vx: 0, vy: 0, hp: 100, dir: 1, attacking: 0, blocking: false, hitFlash: 0 },
          cpu: { x: 580, y: 310, vx: 0, vy: 0, hp: 100, dir: -1, attacking: 0, cooldown: 35, hitFlash: 0 },
          projectiles: [] as any[],
        };
      } else if (game.gameType === "adventure") {
        engineStateRef.current = {
          hero: { x: 100, y: 225, dirX: 1, dirY: 0, swing: 0, invuln: 0 },
          hasKey: false,
          keyPos: { x: 670, y: 100 },
          doorPos: { x: 730, y: 205, w: 30, h: 60 },
          gems: [
            { x: 240, y: 95, collected: false },
            { x: 430, y: 340, collected: false },
            { x: 600, y: 230, collected: false },
          ],
          walls: [
            { x: 180, y: 80, w: 30, h: 160 },
            { x: 350, y: 200, w: 30, h: 180 },
            { x: 510, y: 60, w: 30, h: 180 },
          ],
          monsters: [
            { x: 270, y: 130, vx: 0, vy: 1.8, alive: true },
            { x: 440, y: 120, vx: 1.8, vy: 0, alive: true },
            { x: 610, y: 320, vx: -1.6, vy: 1.2, alive: true },
          ],
        };
      }
    };

    // Load saved state if present on initial open (unless restarting after win/gameover)
    const savedRaw = restartSeed === 0 ? localStorage.getItem(`switchjs_save_${game.id}`) : null;
    if (game.gameType === "chip8") {
      const cpu = new Chip8CPU();
      chip8Ref.current = cpu;
      (async () => {
        if (game.romId) {
          const bytes = await loadRomBytes(game.romId);
          if (bytes && active) {
            cpu.loadProgram(bytes);
            if (savedRaw) {
              try {
                const parsed = JSON.parse(savedRaw);
                if (parsed.type === "chip8" && parsed.snapshot) {
                  cpu.importSnapshot(parsed.snapshot);
                }
              } catch {}
            }
          }
        }
      })();
    } else if (savedRaw) {
      try {
        const parsed = JSON.parse(savedRaw);
        if (parsed.type === game.gameType && parsed.state) {
          engineStateRef.current = parsed.state;
          updateScore(parsed.score ?? 0);
          updateLives(parsed.lives ?? 3);
        } else {
          setFreshState();
        }
      } catch {
        setFreshState();
      }
    } else {
      setFreshState();
    }

    const handleKeyDown = (e: KeyboardEvent) => {
      keys[e.code] = true;
      if (["Space", "ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight"].includes(e.code)) {
        e.preventDefault();
      }
      if (game.gameType === "chip8" && chip8Ref.current && e.code in CHIP8_KEYMAP) {
        chip8Ref.current.keys[CHIP8_KEYMAP[e.code]] = 1;
      }
    };

    const handleKeyUp = (e: KeyboardEvent) => {
      keys[e.code] = false;
      if (game.gameType === "chip8" && chip8Ref.current && e.code in CHIP8_KEYMAP) {
        chip8Ref.current.keys[CHIP8_KEYMAP[e.code]] = 0;
      }
    };

    const handleOrientation = (e: DeviceOrientationEvent) => {
      if (e.gamma !== null) {
        gyroTiltRef.current = e.gamma - gyroCalibrationRef.current.gamma;
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    window.addEventListener("keyup", handleKeyUp);
    window.addEventListener("deviceorientation", handleOrientation);

    const justPressed = (code: string) => keys[code] && !prevKeys[code];

    const pollGamepad = () => {
      const gps = navigator.getGamepads ? navigator.getGamepads() : [];
      let axisX = 0;
      let axisY = 0;
      let jump = false;
      let action = false;
      let connected = false;

      for (const gp of gps) {
        if (!gp) continue;
        connected = true;
        if (Math.abs(gp.axes[0] ?? 0) > 0.25) axisX = gp.axes[0];
        if (Math.abs(gp.axes[1] ?? 0) > 0.25) axisY = gp.axes[1];
        if (gp.buttons[14]?.pressed) axisX = -1;
        if (gp.buttons[15]?.pressed) axisX = 1;
        if (gp.buttons[12]?.pressed) axisY = -1;
        if (gp.buttons[13]?.pressed) axisY = 1;
        if (gp.buttons[0]?.pressed || gp.buttons[1]?.pressed) jump = true;
        if (gp.buttons[2]?.pressed || gp.buttons[3]?.pressed) action = true;
      }
      setGamepadConnected(connected);

      const jumpOnce = jump && !gpPrevJump;
      const actionOnce = action && !gpPrevAction;
      gpPrevJump = jump;
      gpPrevAction = action;

      return { axisX, axisY, jump, action, jumpOnce, actionOnce };
    };

    const loop = () => {
      if (!active) return;
      const gp = pollGamepad();
      const gyroSteer = Math.abs(gyroTiltRef.current) > 8 ? Math.max(-1, Math.min(1, gyroTiltRef.current / 35)) : 0;

      if (!gameOverRef.current && !gameWonRef.current) {
        if (game.gameType === "platformer") {
          const st = engineStateRef.current;
          const p = st.player;
          const moveLeft = keys["ArrowLeft"] || keys["KeyA"] || gp.axisX < -0.25 || gyroSteer < -0.25;
          const moveRight = keys["ArrowRight"] || keys["KeyD"] || gp.axisX > 0.25 || gyroSteer > 0.25;

          if (moveLeft) {
            p.vx = -4.2;
            p.dir = -1;
          } else if (moveRight) {
            p.vx = 4.2;
            p.dir = 1;
          } else {
            p.vx = 0;
          }

          if ((keys["ArrowUp"] || keys["KeyW"] || keys["Space"] || gp.jump) && p.grounded) {
            p.vy = -11;
            p.grounded = false;
            if (soundOnRef.current) sounds.playClick();
          }

          if (p.cooldown > 0) p.cooldown--;
          if ((keys["KeyX"] || keys["KeyS"] || gp.actionOnce) && p.cooldown === 0) {
            st.bullets.push({ x: p.x + (p.dir > 0 ? p.w : -8), y: p.y + 12, vx: p.dir * 8 });
            p.cooldown = 16;
            if (soundOnRef.current) sounds.playClick();
          }

          p.vy += 0.5;
          p.x = Math.max(0, p.x + p.vx);
          p.y += p.vy;

          p.grounded = false;
          for (const plat of st.platforms) {
            if (p.x + p.w > plat.x && p.x < plat.x + plat.w && p.y + p.h >= plat.y && p.y + p.h - p.vy <= plat.y + 12 && p.vy >= 0) {
              p.y = plat.y - p.h;
              p.vy = 0;
              p.grounded = true;
            }
          }

          if (p.x >= st.goalX) {
            setGameWonState(true);
          }

          st.bullets = st.bullets.filter((b: any) => {
            b.x += b.vx;
            let hit = false;
            st.enemies.forEach((en: any) => {
              if (en.hp > 0 && b.x < en.x + en.w && b.x + 8 > en.x && b.y < en.y + en.h && b.y + 6 > en.y) {
                en.hp--;
                hit = true;
                if (en.hp <= 0) {
                  en.x = -1000;
                  updateScore(scoreRef.current + 250);
                }
              }
            });
            return !hit && b.x > st.cameraX - 40 && b.x < st.cameraX + 840;
          });

          st.coins.forEach((c: any) => {
            if (!c.collected && Math.abs(p.x + 15 - c.x) < 22 && Math.abs(p.y + 15 - c.y) < 22) {
              c.collected = true;
              updateScore(scoreRef.current + 100);
              if (soundOnRef.current) sounds.playClick();
            }
          });

          st.enemies.forEach((en: any) => {
            if (en.hp <= 0) return;
            en.x += en.vx;
            if (en.x < en.minX || en.x > en.maxX) en.vx *= -1;
            if (p.x < en.x + en.w && p.x + p.w > en.x && p.y < en.y + en.h && p.y + p.h > en.y) {
              if (p.vy > 0 && p.y + p.h - p.vy <= en.y + 12) {
                en.hp = 0;
                en.x = -1000;
                p.vy = -8;
                updateScore(scoreRef.current + 200);
              } else {
                const nextLives = livesRef.current - 1;
                updateLives(nextLives);
                if (nextLives <= 0) setGameOverState(true);
                p.x = Math.max(20, p.x - 60);
                p.vy = -6;
              }
            }
          });

          st.cameraX = Math.max(0, Math.min(p.x - 320, 2400 - 800));
        } else if (game.gameType === "racing") {
          const st = engineStateRef.current;
          const k = st.kart;
          const steer = (keys["ArrowLeft"] || keys["KeyA"] ? -1 : 0) + (keys["ArrowRight"] || keys["KeyD"] ? 1 : 0) || gp.axisX || gyroSteer;
          const accel = keys["ArrowUp"] || keys["KeyW"] || gp.jump;
          const brake = keys["ArrowDown"] || keys["KeyS"];

          if ((keys["Space"] || gp.actionOnce) && k.boost === 0) {
            k.boost = 35;
            if (soundOnRef.current) sounds.playSnap();
          }
          if (k.boost > 0) k.boost--;

          const maxSpeed = k.boost > 0 ? 7.2 : 5.0;
          if (accel) k.speed = Math.min(maxSpeed, k.speed + 0.16);
          else if (brake) k.speed = Math.max(-2.0, k.speed - 0.18);
          else k.speed *= 0.97;

          if (Math.abs(k.speed) > 0.2) {
            k.angle += steer * 0.055 * (k.speed >= 0 ? 1 : -1);
          }

          k.x = Math.max(40, Math.min(760, k.x + Math.cos(k.angle) * k.speed));
          k.y = Math.max(40, Math.min(410, k.y + Math.sin(k.angle) * k.speed));

          // Check off-road grass slowdown (center island or outer grass)
          const dx = (k.x - 400) / 220;
          const dy = (k.y - 225) / 100;
          const distSq = dx * dx + dy * dy;
          if (distSq < 0.85 || distSq > 2.35) {
            k.speed *= 0.92;
          }

          // Checkpoint & Lap counter (Start line at x=400, y>300)
          if (k.y < 140 && k.x > 350 && k.x < 450) k.checkpoint = true;
          if (k.checkpoint && k.y > 310 && k.x >= 395 && k.x <= 430) {
            k.checkpoint = false;
            k.lap += 1;
            updateScore(scoreRef.current + 500);
            if (soundOnRef.current) sounds.playSnap();
            if (k.lap > 3) {
              setGameWonState(true);
            }
          }

          // Move AI rivals along elliptical track
          st.rivals.forEach((r: any) => {
            r.t = (r.t + r.speed * 0.0025) % 1;
            const theta = r.t * Math.PI * 2;
            r.x = 400 + Math.cos(theta) * 280;
            r.y = 225 + Math.sin(theta) * 145;
            r.angle = theta + Math.PI / 2;
          });

          setHudExtra(`Vuelta ${Math.min(k.lap, 3)} / 3`);
        } else if (game.gameType === "puzzle") {
          const st = engineStateRef.current;
          const now = performance.now();
          const delta = now - st.lastTime;
          st.lastTime = now;
          const speedMs = Math.max(150, 650 - Math.floor(st.lines / 3) * 60);
          st.dropCounter += delta;

          const collides = (px: number, py: number, shape: number[][]) => {
            for (let r = 0; r < shape.length; r++) {
              for (let c = 0; c < shape[r].length; c++) {
                if (!shape[r][c]) continue;
                const nx = px + c;
                const ny = py + r;
                if (nx < 0 || nx >= 10 || ny >= 20) return true;
                if (ny >= 0 && st.board[ny][nx]) return true;
              }
            }
            return false;
          };

          const mergeAndNext = () => {
            const p = st.piece;
            for (let r = 0; r < p.shape.length; r++) {
              for (let c = 0; c < p.shape[r].length; c++) {
                if (p.shape[r][c] && p.y + r >= 0) {
                  st.board[p.y + r][p.x + c] = p.color;
                }
              }
            }
            let cleared = 0;
            for (let r = 19; r >= 0; r--) {
              if (st.board[r].every((cell: string) => cell !== "")) {
                st.board.splice(r, 1);
                st.board.unshift(Array(10).fill(""));
                cleared++;
                r++;
              }
            }
            if (cleared > 0) {
              st.lines += cleared;
              updateScore(scoreRef.current + cleared * cleared * 100);
              if (soundOnRef.current) sounds.playSnap();
            }
            const nextPiece = st.next;
            st.piece = { x: 3, y: 0, shape: nextPiece.shape, color: nextPiece.color };
            st.next = TETROMINOS[Math.floor(Math.random() * TETROMINOS.length)];
            if (collides(st.piece.x, st.piece.y, st.piece.shape)) {
              setGameOverState(true);
            }
          };

          if (justPressed("ArrowLeft") || justPressed("KeyA")) {
            if (!collides(st.piece.x - 1, st.piece.y, st.piece.shape)) st.piece.x--;
          }
          if (justPressed("ArrowRight") || justPressed("KeyD")) {
            if (!collides(st.piece.x + 1, st.piece.y, st.piece.shape)) st.piece.x++;
          }
          if (justPressed("ArrowUp") || justPressed("KeyW") || gp.jumpOnce) {
            const rotated = st.piece.shape[0].map((_: any, i: number) =>
              st.piece.shape.map((row: any) => row[i]).reverse()
            );
            if (!collides(st.piece.x, st.piece.y, rotated)) st.piece.shape = rotated;
          }
          if (justPressed("Space") || gp.actionOnce) {
            while (!collides(st.piece.x, st.piece.y + 1, st.piece.shape)) st.piece.y++;
            mergeAndNext();
            st.dropCounter = 0;
          } else if (keys["ArrowDown"] || keys["KeyS"] || st.dropCounter > speedMs) {
            if (!collides(st.piece.x, st.piece.y + 1, st.piece.shape)) {
              st.piece.y++;
            } else {
              mergeAndNext();
            }
            st.dropCounter = 0;
          }
          setHudExtra(`Líneas: ${st.lines}`);
        } else if (game.gameType === "fighting") {
          const st = engineStateRef.current;
          const p1 = st.p1;
          const cpu = st.cpu;

          p1.blocking = Boolean(keys["ArrowDown"] || keys["KeyS"]);
          if (!p1.blocking) {
            if (keys["ArrowLeft"] || keys["KeyA"] || gp.axisX < -0.25) p1.x = Math.max(40, p1.x - 4);
            if (keys["ArrowRight"] || keys["KeyD"] || gp.axisX > 0.25) p1.x = Math.min(720, p1.x + 4);
          }
          p1.dir = cpu.x >= p1.x ? 1 : -1;
          cpu.dir = p1.x >= cpu.x ? 1 : -1;

          if ((keys["ArrowUp"] || keys["KeyW"] || gp.jumpOnce) && p1.y >= 310) {
            p1.vy = -12;
          }
          p1.vy += 0.6;
          p1.y = Math.min(310, p1.y + p1.vy);
          if (p1.y >= 310) p1.vy = 0;

          if (p1.attacking > 0) p1.attacking--;
          if (p1.hitFlash > 0) p1.hitFlash--;
          if (cpu.hitFlash > 0) cpu.hitFlash--;

          if ((justPressed("KeyZ") || justPressed("Space") || gp.actionOnce) && p1.attacking === 0) {
            p1.attacking = 14;
            if (Math.abs(p1.x - cpu.x) < 75 && Math.abs(p1.y - cpu.y) < 60) {
              cpu.hp = Math.max(0, cpu.hp - 12);
              cpu.hitFlash = 10;
              updateScore(scoreRef.current + 120);
              if (soundOnRef.current) sounds.playSnap();
            }
          }

          if (justPressed("KeyX") && st.projectiles.filter((pr: any) => pr.owner === "p1").length < 2) {
            st.projectiles.push({ x: p1.x + p1.dir * 30, y: p1.y + 30, vx: p1.dir * 7, owner: "p1" });
            if (soundOnRef.current) sounds.playClick();
          }

          // CPU Fighter AI
          const dist = Math.abs(cpu.x - p1.x);
          if (dist > 65) {
            cpu.x += cpu.dir * 2.1;
          } else if (cpu.cooldown === 0) {
            cpu.attacking = 14;
            cpu.cooldown = 45;
            const dmg = p1.blocking ? 3 : 10;
            p1.hp = Math.max(0, p1.hp - dmg);
            p1.hitFlash = 8;
            if (soundOnRef.current) sounds.playClick();
          }
          if (cpu.cooldown > 0) cpu.cooldown--;
          if (cpu.attacking > 0) cpu.attacking--;

          st.projectiles = st.projectiles.filter((pr: any) => {
            pr.x += pr.vx;
            if (pr.owner === "p1" && Math.abs(pr.x - cpu.x) < 30 && Math.abs(pr.y - (cpu.y + 40)) < 45) {
              cpu.hp = Math.max(0, cpu.hp - 15);
              cpu.hitFlash = 10;
              updateScore(scoreRef.current + 150);
              return false;
            }
            return pr.x > 0 && pr.x < 800;
          });

          setHudExtra(`P1 ${p1.hp}% vs CPU ${cpu.hp}%`);
          if (cpu.hp <= 0) setGameWonState(true);
          else if (p1.hp <= 0) setGameOverState(true);
        } else if (game.gameType === "adventure") {
          const st = engineStateRef.current;
          const h = st.hero;
          let mx = 0;
          let my = 0;
          if (keys["ArrowLeft"] || keys["KeyA"] || gp.axisX < -0.25) mx = -3.4;
          if (keys["ArrowRight"] || keys["KeyD"] || gp.axisX > 0.25) mx = 3.4;
          if (keys["ArrowUp"] || keys["KeyW"] || gp.axisY < -0.25) my = -3.4;
          if (keys["ArrowDown"] || keys["KeyS"] || gp.axisY > 0.25) my = 3.4;

          if (mx !== 0 || my !== 0) {
            h.dirX = mx === 0 ? 0 : Math.sign(mx);
            h.dirY = my === 0 ? 0 : Math.sign(my);
          }

          const tryMove = (nx: number, ny: number) => {
            if (nx < 30 || nx > 740 || ny < 30 || ny > 395) return false;
            for (const w of st.walls) {
              if (nx < w.x + w.w && nx + 26 > w.x && ny < w.y + w.h && ny + 26 > w.y) return false;
            }
            return true;
          };

          if (tryMove(h.x + mx, h.y)) h.x += mx;
          if (tryMove(h.x, h.y + my)) h.y += my;

          if (h.swing > 0) h.swing--;
          if (h.invuln > 0) h.invuln--;

          if (justPressed("Space") || justPressed("KeyZ") || gp.jumpOnce || gp.actionOnce) {
            h.swing = 14;
            if (soundOnRef.current) sounds.playClick();
          }

          if (!st.hasKey && Math.hypot(h.x - st.keyPos.x, h.y - st.keyPos.y) < 28) {
            st.hasKey = true;
            updateScore(scoreRef.current + 300);
            if (soundOnRef.current) sounds.playSnap();
          }

          st.gems.forEach((g: any) => {
            if (!g.collected && Math.hypot(h.x - g.x, h.y - g.y) < 26) {
              g.collected = true;
              updateScore(scoreRef.current + 150);
              if (soundOnRef.current) sounds.playClick();
            }
          });

          st.monsters.forEach((m: any) => {
            if (!m.alive) return;
            m.x += m.vx;
            m.y += m.vy;
            if (m.x < 40 || m.x > 720) m.vx *= -1;
            if (m.y < 40 || m.y > 390) m.vy *= -1;
            for (const w of st.walls) {
              if (m.x < w.x + w.w && m.x + 26 > w.x && m.y < w.y + w.h && m.y + 26 > w.y) {
                m.vx *= -1;
                m.vy *= -1;
              }
            }

            if (h.swing > 0) {
              const sx = h.x + h.dirX * 26;
              const sy = h.y + h.dirY * 26;
              if (Math.hypot(sx - m.x, sy - m.y) < 34) {
                m.alive = false;
                updateScore(scoreRef.current + 250);
                if (soundOnRef.current) sounds.playSnap();
              }
            }

            if (m.alive && h.invuln === 0 && Math.hypot(h.x - m.x, h.y - m.y) < 24) {
              h.invuln = 45;
              const nextLives = livesRef.current - 1;
              updateLives(nextLives);
              if (nextLives <= 0) setGameOverState(true);
            }
          });

          if (st.hasKey && h.x + 26 > st.doorPos.x && h.y < st.doorPos.y + st.doorPos.h && h.y + 26 > st.doorPos.y) {
            setGameWonState(true);
          }

          setHudExtra(st.hasKey ? "Llave obtenida" : "Busca la llave");
        } else if (game.gameType === "chip8" && chip8Ref.current) {
          const cpu = chip8Ref.current;
          for (let i = 0; i < 10; i++) cpu.cycle();
          cpu.tickTimers();
          if (cpu.soundTimer > 0 && soundOnRef.current) sounds.playClick();
        }
      }

      // RENDERING
      ctx.clearRect(0, 0, canvas.width, canvas.height);

      if (game.gameType === "platformer") {
        const st = engineStateRef.current;
        const grad = ctx.createLinearGradient(0, 0, 0, 450);
        grad.addColorStop(0, "#0f172a");
        grad.addColorStop(1, "#1e293b");
        ctx.fillStyle = grad;
        ctx.fillRect(0, 0, 800, 450);

        ctx.save();
        ctx.translate(-st.cameraX, 0);
        st.platforms.forEach((pl: any) => {
          ctx.fillStyle = pl.type === "ground" ? "#15803d" : "#b45309";
          ctx.fillRect(pl.x, pl.y, pl.w, pl.h);
          ctx.fillStyle = pl.type === "ground" ? "#22c55e" : "#f59e0b";
          ctx.fillRect(pl.x, pl.y, pl.w, 5);
        });
        ctx.fillStyle = "#38bdf8";
        ctx.fillRect(st.goalX, 290, 12, 100);
        ctx.fillStyle = "#ef4444";
        ctx.fillRect(st.goalX + 12, 290, 32, 24);

        st.coins.forEach((c: any) => {
          if (!c.collected) {
            ctx.fillStyle = "#fbbf24";
            ctx.beginPath();
            ctx.arc(c.x, c.y, 10, 0, Math.PI * 2);
            ctx.fill();
          }
        });
        st.enemies.forEach((en: any) => {
          if (en.hp > 0) {
            ctx.fillStyle = "#ef4444";
            ctx.fillRect(en.x, en.y, en.w, en.h);
            ctx.fillStyle = "#fff";
            ctx.fillRect(en.x + 5, en.y + 7, 5, 5);
            ctx.fillRect(en.x + 19, en.y + 7, 5, 5);
          }
        });
        ctx.fillStyle = "#38bdf8";
        st.bullets.forEach((b: any) => ctx.fillRect(b.x, b.y, 10, 5));

        const p = st.player;
        ctx.fillStyle = "#22d3ee";
        ctx.fillRect(p.x, p.y, p.w, p.h);
        ctx.fillStyle = "#0f172a";
        ctx.fillRect(p.dir > 0 ? p.x + 18 : p.x + 4, p.y + 8, 8, 6);
        ctx.restore();
      } else if (game.gameType === "racing") {
        const st = engineStateRef.current;
        ctx.fillStyle = "#166534";
        ctx.fillRect(0, 0, 800, 450);

        // Track outer & inner
        ctx.fillStyle = "#334155";
        ctx.beginPath();
        ctx.ellipse(400, 225, 340, 180, 0, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = "#15803d";
        ctx.beginPath();
        ctx.ellipse(400, 225, 200, 92, 0, 0, Math.PI * 2);
        ctx.fill();

        // Start/Finish line
        ctx.fillStyle = "#ffffff";
        ctx.fillRect(398, 317, 10, 88);

        st.rivals.forEach((r: any) => {
          ctx.save();
          ctx.translate(r.x, r.y);
          ctx.rotate(r.angle);
          ctx.fillStyle = r.color;
          ctx.fillRect(-14, -9, 28, 18);
          ctx.restore();
        });

        const k = st.kart;
        ctx.save();
        ctx.translate(k.x, k.y);
        ctx.rotate(k.angle);
        ctx.fillStyle = k.boost > 0 ? "#38bdf8" : "#ef4444";
        ctx.fillRect(-16, -10, 32, 20);
        ctx.fillStyle = "#fff";
        ctx.fillRect(4, -7, 8, 14);
        ctx.restore();
      } else if (game.gameType === "puzzle") {
        const st = engineStateRef.current;
        ctx.fillStyle = "#0f172a";
        ctx.fillRect(0, 0, 800, 450);
        const offsetX = 290;
        const offsetY = 25;
        const cell = 20;
        ctx.strokeStyle = "#334155";
        ctx.strokeRect(offsetX, offsetY, 200, 400);

        for (let r = 0; r < 20; r++) {
          for (let c = 0; c < 10; c++) {
            if (st.board[r][c]) {
              ctx.fillStyle = st.board[r][c];
              ctx.fillRect(offsetX + c * cell + 1, offsetY + r * cell + 1, cell - 2, cell - 2);
            }
          }
        }
        const p = st.piece;
        ctx.fillStyle = p.color;
        for (let r = 0; r < p.shape.length; r++) {
          for (let c = 0; c < p.shape[r].length; c++) {
            if (p.shape[r][c]) {
              ctx.fillRect(offsetX + (p.x + c) * cell + 1, offsetY + (p.y + r) * cell + 1, cell - 2, cell - 2);
            }
          }
        }
        // Next piece preview
        ctx.fillStyle = "#94a3b8";
        ctx.font = "bold 12px sans-serif";
        ctx.fillText("SIGUIENTE", 530, 50);
        ctx.fillStyle = st.next.color;
        st.next.shape.forEach((row: number[], r: number) =>
          row.forEach((val: number, c: number) => {
            if (val) ctx.fillRect(530 + c * 18, 65 + r * 18, 16, 16);
          })
        );
      } else if (game.gameType === "fighting") {
        const st = engineStateRef.current;
        ctx.fillStyle = "#1e1b4b";
        ctx.fillRect(0, 0, 800, 450);
        ctx.fillStyle = "#312e81";
        ctx.fillRect(0, 380, 800, 70);

        // Health Bars
        ctx.fillStyle = "#334155";
        ctx.fillRect(40, 24, 300, 20);
        ctx.fillRect(460, 24, 300, 20);
        ctx.fillStyle = "#22c55e";
        ctx.fillRect(40, 24, st.p1.hp * 3, 20);
        ctx.fillStyle = "#ef4444";
        ctx.fillRect(460 + (100 - st.cpu.hp) * 3, 24, st.cpu.hp * 3, 20);

        const drawFighter = (f: any, baseColor: string) => {
          ctx.fillStyle = f.hitFlash > 0 ? "#ffffff" : baseColor;
          const h = f.blocking ? 50 : 70;
          const y = f.y + (70 - h);
          ctx.fillRect(f.x, y, 36, h);
          if (f.attacking > 0) {
            ctx.fillStyle = "#fbbf24";
            ctx.fillRect(f.x + (f.dir > 0 ? 36 : -28), y + 16, 28, 14);
          }
        };
        drawFighter(st.p1, "#38bdf8");
        drawFighter(st.cpu, "#f43f5e");

        ctx.fillStyle = "#facc15";
        st.projectiles.forEach((pr: any) => {
          ctx.beginPath();
          ctx.arc(pr.x, pr.y, 10, 0, Math.PI * 2);
          ctx.fill();
        });
      } else if (game.gameType === "adventure") {
        const st = engineStateRef.current;
        ctx.fillStyle = "#064e3b";
        ctx.fillRect(0, 0, 800, 450);
        ctx.strokeStyle = "#10b981";
        ctx.lineWidth = 12;
        ctx.strokeRect(18, 18, 764, 414);

        ctx.fillStyle = "#047857";
        st.walls.forEach((w: any) => ctx.fillRect(w.x, w.y, w.w, w.h));

        // Locked/Unlocked Door
        ctx.fillStyle = st.hasKey ? "#22c55e" : "#991b1b";
        ctx.fillRect(st.doorPos.x, st.doorPos.y, st.doorPos.w, st.doorPos.h);

        if (!st.hasKey) {
          ctx.fillStyle = "#fbbf24";
          ctx.fillRect(st.keyPos.x, st.keyPos.y, 14, 14);
        }

        ctx.fillStyle = "#38bdf8";
        st.gems.forEach((g: any) => {
          if (!g.collected) ctx.fillRect(g.x - 7, g.y - 7, 14, 14);
        });

        ctx.fillStyle = "#ef4444";
        st.monsters.forEach((m: any) => {
          if (m.alive) ctx.fillRect(m.x, m.y, 26, 26);
        });

        const h = st.hero;
        ctx.fillStyle = h.invuln % 6 > 2 ? "#fff" : "#34d399";
        ctx.fillRect(h.x, h.y, 26, 26);
        if (h.swing > 0) {
          ctx.fillStyle = "#e2e8f0";
          ctx.fillRect(h.x + h.dirX * 26, h.y + h.dirY * 26, 20, 20);
        }
      } else if (game.gameType === "chip8" && chip8Ref.current) {
        const cpu = chip8Ref.current;
        ctx.fillStyle = "#09090b";
        ctx.fillRect(0, 0, 800, 450);
        const scaleX = 800 / 64;
        const scaleY = 450 / 32;
        ctx.fillStyle = "#22d3ee";
        for (let y = 0; y < 32; y++) {
          for (let x = 0; x < 64; x++) {
            if (cpu.display[y * 64 + x]) {
              ctx.fillRect(x * scaleX, y * scaleY, Math.ceil(scaleX), Math.ceil(scaleY));
            }
          }
        }
      }

      Object.keys(keys).forEach((k) => {
        prevKeys[k] = keys[k];
      });
      animationId = requestAnimationFrame(loop);
    };

    animationId = requestAnimationFrame(loop);

    return () => {
      active = false;
      cancelAnimationFrame(animationId);
      window.removeEventListener("keydown", handleKeyDown);
      window.removeEventListener("keyup", handleKeyUp);
      window.removeEventListener("deviceorientation", handleOrientation);
    };
  }, [game.id, game.gameType, game.romId, restartSeed]);

  const handleCaptureScreenshot = () => {
    sounds.playScreenshot();
    const canvas = canvasRef.current;
    if (!canvas) return;
    const dataUrl = canvas.toDataURL("image/png");
    onCapture(dataUrl);
    showToast("Captura guardada en el Álbum");
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-950/90 backdrop-blur-md flex flex-col items-center justify-center p-4">
      {toastMessage && (
        <div className="absolute top-6 z-50 bg-slate-900/95 border border-cyan-500 text-cyan-300 px-6 py-3 rounded-2xl shadow-2xl font-bold text-sm">
          {toastMessage}
        </div>
      )}

      {/* Top Console Bar */}
      <div className="w-full max-w-4xl flex flex-wrap items-center justify-between gap-2 bg-slate-900 px-6 py-3 rounded-t-2xl border-b border-slate-800 text-white shadow-lg">
        <div className="flex items-center gap-3">
          <span className="font-bold tracking-tight text-lg">{game.title}</span>
          {gamepadConnected && (
            <span className="flex items-center gap-1 text-[11px] bg-cyan-950 text-cyan-300 border border-cyan-500/40 px-2 py-0.5 rounded-full shadow-sm">
              <Gamepad2 className="w-3.5 h-3.5" />
              <span>Mando conectado</span>
            </span>
          )}
        </div>
        <div className="flex items-center gap-3">
          {hudExtra && <div className="text-xs font-mono text-cyan-300">{hudExtra}</div>}
          {game.gameType !== "chip8" && (
            <div className="text-sm font-mono text-amber-400 tabular-nums">PTS: {score}</div>
          )}
          {(game.gameType === "platformer" || game.gameType === "adventure") && (
            <div className="text-sm font-mono text-rose-400 tabular-nums">VIDAS: {lives}</div>
          )}

          <button
            onClick={handleSaveState}
            className="flex items-center gap-1 px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-medium rounded-lg transition-colors shadow-md cursor-pointer"
            title="Guardar Estado"
          >
            <Save className="w-4 h-4" />
            <span>Guardar</span>
          </button>

          <button
            onClick={handleLoadState}
            className="flex items-center gap-1 px-3 py-1.5 bg-amber-600 hover:bg-amber-500 text-white text-xs font-medium rounded-lg transition-colors shadow-md cursor-pointer"
            title="Cargar Estado"
          >
            <FolderOpen className="w-4 h-4" />
            <span>Cargar</span>
          </button>

          <button
            onClick={() => {
              const next = !soundOn;
              soundOnRef.current = next;
              setSoundOn(next);
            }}
            className="p-2 hover:bg-slate-800 rounded-lg text-slate-300 transition-colors shadow-md cursor-pointer"
          >
            {soundOn ? <Volume2 className="w-5 h-5" /> : <VolumeX className="w-5 h-5" />}
          </button>
          <button
            onClick={handleCaptureScreenshot}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-blue-600 hover:bg-blue-500 text-white text-xs font-medium rounded-lg transition-colors shadow-md cursor-pointer"
          >
            <Camera className="w-4 h-4" />
            <span>Captura</span>
          </button>
          <button
            onClick={onExit}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-white text-xs font-medium rounded-lg transition-colors shadow-md cursor-pointer"
          >
            <Home className="w-4 h-4" />
            <span>Home</span>
          </button>
        </div>
      </div>

      {/* Canvas Viewport */}
      <div className="relative w-full max-w-4xl aspect-[16/9] bg-slate-900 border-x border-b border-slate-800 shadow-2xl overflow-hidden flex items-center justify-center">
        <canvas ref={canvasRef} width={800} height={450} className="w-full h-full object-contain bg-black" />

        {gameOver && (
          <div className="absolute inset-0 bg-black/85 backdrop-blur-sm flex flex-col items-center justify-center text-white">
            <h2 className="text-4xl font-extrabold text-red-500 mb-2">FIN DE LA PARTIDA</h2>
            <p className="text-slate-300 mb-6 font-mono">Puntuación: {score}</p>
            <div className="flex gap-4">
              <button
                onClick={() => setRestartSeed((s) => s + 1)}
                className="flex items-center gap-2 px-6 py-3 bg-red-600 hover:bg-red-500 rounded-xl font-bold shadow-lg cursor-pointer"
              >
                <RotateCcw className="w-5 h-5" />
                <span>Reintentar</span>
              </button>
              <button
                onClick={onExit}
                className="px-6 py-3 bg-slate-800 hover:bg-slate-700 rounded-xl font-bold shadow-lg cursor-pointer"
              >
                Volver al menú
              </button>
            </div>
          </div>
        )}

        {gameWon && (
          <div className="absolute inset-0 bg-emerald-950/90 backdrop-blur-sm flex flex-col items-center justify-center text-white">
            <h2 className="text-4xl font-extrabold text-emerald-400 mb-2">¡VICTORIA!</h2>
            <p className="text-slate-200 mb-6 font-mono">Puntuación final: {score}</p>
            <div className="flex gap-4">
              <button
                onClick={() => setRestartSeed((s) => s + 1)}
                className="px-6 py-3 bg-emerald-600 hover:bg-emerald-500 rounded-xl font-bold shadow-lg cursor-pointer"
              >
                Jugar de nuevo
              </button>
              <button
                onClick={onExit}
                className="px-6 py-3 bg-slate-800 hover:bg-slate-700 rounded-xl font-bold shadow-lg cursor-pointer"
              >
                Volver al menú
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Bottom Controls Helper Bar */}
      <div className="w-full max-w-4xl bg-slate-900 px-6 py-3 rounded-b-2xl border-t border-slate-800 flex items-center justify-between text-xs text-slate-400 shadow-lg">
        <div>Controles: <span className="text-white font-mono">{game.controls}</span></div>
        <div>Soporte activo: teclado, mando inalámbrico y giroscopio</div>
      </div>
    </div>
  );
};
