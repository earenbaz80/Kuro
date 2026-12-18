// Real CHIP-8 Virtual Machine CPU (64x32 monochrome display, 16-key keypad, 4KB RAM, 35 opcodes)
const FONT_SET = new Uint8Array([
  0xf0, 0x90, 0x90, 0x90, 0xf0, // 0
  0x20, 0x60, 0x20, 0x20, 0x70, // 1
  0xf0, 0x10, 0xf0, 0x80, 0xf0, // 2
  0xf0, 0x10, 0xf0, 0x10, 0xf0, // 3
  0x90, 0x90, 0xf0, 0x10, 0x10, // 4
  0xf0, 0x80, 0xf0, 0x10, 0xf0, // 5
  0xf0, 0x80, 0xf0, 0x90, 0xf0, // 6
  0xf0, 0x10, 0x20, 0x40, 0x40, // 7
  0xf0, 0x90, 0xf0, 0x90, 0xf0, // 8
  0xf0, 0x90, 0xf0, 0x10, 0xf0, // 9
  0xf0, 0x90, 0xf0, 0x90, 0x90, // A
  0xe0, 0x90, 0xe0, 0x90, 0xe0, // B
  0xf0, 0x80, 0x80, 0x80, 0xf0, // C
  0xe0, 0x90, 0x90, 0x90, 0xe0, // D
  0xf0, 0x80, 0xf0, 0x80, 0xf0, // E
  0xf0, 0x80, 0xf0, 0x80, 0x80, // F
]);

export interface Chip8Snapshot {
  memory: number[];
  v: number[];
  i: number;
  pc: number;
  stack: number[];
  sp: number;
  delayTimer: number;
  soundTimer: number;
  display: number[];
}

export class Chip8CPU {
  public memory = new Uint8Array(4096);
  public v = new Uint8Array(16);
  public i = 0;
  public pc = 0x200;
  public stack = new Uint16Array(16);
  public sp = 0;
  public delayTimer = 0;
  public soundTimer = 0;
  public display = new Uint8Array(64 * 32);
  public keys = new Uint8Array(16);
  public waitingForKeyReg: number | null = null;

  constructor() {
    this.reset();
  }

  reset() {
    this.memory.fill(0);
    this.v.fill(0);
    this.i = 0;
    this.pc = 0x200;
    this.stack.fill(0);
    this.sp = 0;
    this.delayTimer = 0;
    this.soundTimer = 0;
    this.display.fill(0);
    this.keys.fill(0);
    this.waitingForKeyReg = null;
    this.memory.set(FONT_SET, 0x50);
  }

  loadProgram(program: Uint8Array) {
    this.reset();
    for (let idx = 0; idx < program.length && 0x200 + idx < 4096; idx++) {
      this.memory[0x200 + idx] = program[idx];
    }
  }

  exportSnapshot(): Chip8Snapshot {
    return {
      memory: Array.from(this.memory),
      v: Array.from(this.v),
      i: this.i,
      pc: this.pc,
      stack: Array.from(this.stack),
      sp: this.sp,
      delayTimer: this.delayTimer,
      soundTimer: this.soundTimer,
      display: Array.from(this.display),
    };
  }

  importSnapshot(snap: Chip8Snapshot) {
    this.memory.set(snap.memory);
    this.v.set(snap.v);
    this.i = snap.i;
    this.pc = snap.pc;
    this.stack.set(snap.stack);
    this.sp = snap.sp;
    this.delayTimer = snap.delayTimer;
    this.soundTimer = snap.soundTimer;
    this.display.set(snap.display);
    this.waitingForKeyReg = null;
  }

  tickTimers() {
    if (this.delayTimer > 0) this.delayTimer--;
    if (this.soundTimer > 0) this.soundTimer--;
  }

  cycle() {
    if (this.waitingForKeyReg !== null) {
      for (let k = 0; k < 16; k++) {
        if (this.keys[k]) {
          this.v[this.waitingForKeyReg] = k;
          this.waitingForKeyReg = null;
          break;
        }
      }
      return;
    }

    if (this.pc + 1 >= 4096) return;

    const opcode = (this.memory[this.pc] << 8) | this.memory[this.pc + 1];
    this.pc += 2;

    const nnn = opcode & 0x0fff;
    const n = opcode & 0x000f;
    const x = (opcode & 0x0f00) >> 8;
    const y = (opcode & 0x00f0) >> 4;
    const kk = opcode & 0x00ff;

    switch (opcode & 0xf000) {
      case 0x0000:
        if (opcode === 0x00e0) {
          this.display.fill(0);
        } else if (opcode === 0x00ee && this.sp > 0) {
          this.sp--;
          this.pc = this.stack[this.sp];
        }
        break;
      case 0x1000:
        this.pc = nnn;
        break;
      case 0x2000:
        if (this.sp < 16) {
          this.stack[this.sp] = this.pc;
          this.sp++;
          this.pc = nnn;
        }
        break;
      case 0x3000:
        if (this.v[x] === kk) this.pc += 2;
        break;
      case 0x4000:
        if (this.v[x] !== kk) this.pc += 2;
        break;
      case 0x5000:
        if (n === 0 && this.v[x] === this.v[y]) this.pc += 2;
        break;
      case 0x6000:
        this.v[x] = kk;
        break;
      case 0x7000:
        this.v[x] = (this.v[x] + kk) & 0xff;
        break;
      case 0x8000:
        switch (n) {
          case 0x0:
            this.v[x] = this.v[y];
            break;
          case 0x1:
            this.v[x] |= this.v[y];
            break;
          case 0x2:
            this.v[x] &= this.v[y];
            break;
          case 0x3:
            this.v[x] ^= this.v[y];
            break;
          case 0x4: {
            const sum = this.v[x] + this.v[y];
            this.v[0xf] = sum > 0xff ? 1 : 0;
            this.v[x] = sum & 0xff;
            break;
          }
          case 0x5: {
            const notBorrow = this.v[x] >= this.v[y] ? 1 : 0;
            this.v[x] = (this.v[x] - this.v[y]) & 0xff;
            this.v[0xf] = notBorrow;
            break;
          }
          case 0x6: {
            const lsb = this.v[x] & 0x1;
            this.v[x] >>= 1;
            this.v[0xf] = lsb;
            break;
          }
          case 0x7: {
            const notBorrow = this.v[y] >= this.v[x] ? 1 : 0;
            this.v[x] = (this.v[y] - this.v[x]) & 0xff;
            this.v[0xf] = notBorrow;
            break;
          }
          case 0xe: {
            const msb = (this.v[x] & 0x80) >> 7;
            this.v[x] = (this.v[x] << 1) & 0xff;
            this.v[0xf] = msb;
            break;
          }
        }
        break;
      case 0x9000:
        if (n === 0 && this.v[x] !== this.v[y]) this.pc += 2;
        break;
      case 0xa000:
        this.i = nnn;
        break;
      case 0xb000:
        this.pc = nnn + this.v[0];
        break;
      case 0xc000:
        this.v[x] = Math.floor(Math.random() * 256) & kk;
        break;
      case 0xd000: {
        const vx = this.v[x] % 64;
        const vy = this.v[y] % 32;
        this.v[0xf] = 0;
        for (let row = 0; row < n; row++) {
          const spriteByte = this.memory[this.i + row];
          const py = vy + row;
          if (py >= 32) continue;
          for (let col = 0; col < 8; col++) {
            const px = vx + col;
            if (px >= 64) continue;
            if ((spriteByte & (0x80 >> col)) !== 0) {
              const idx = py * 64 + px;
              if (this.display[idx] === 1) this.v[0xf] = 1;
              this.display[idx] ^= 1;
            }
          }
        }
        break;
      }
      case 0xe000:
        if (kk === 0x9e && this.keys[this.v[x] & 0xf]) this.pc += 2;
        else if (kk === 0xa1 && !this.keys[this.v[x] & 0xf]) this.pc += 2;
        break;
      case 0xf000:
        switch (kk) {
          case 0x07:
            this.v[x] = this.delayTimer;
            break;
          case 0x0a:
            this.waitingForKeyReg = x;
            break;
          case 0x15:
            this.delayTimer = this.v[x];
            break;
          case 0x18:
            this.soundTimer = this.v[x];
            break;
          case 0x1e:
            this.i = (this.i + this.v[x]) & 0xfff;
            break;
          case 0x29:
            this.i = 0x50 + (this.v[x] & 0xf) * 5;
            break;
          case 0x33:
            this.memory[this.i] = Math.floor(this.v[x] / 100);
            this.memory[this.i + 1] = Math.floor((this.v[x] % 100) / 10);
            this.memory[this.i + 2] = this.v[x] % 10;
            break;
          case 0x55:
            for (let idx = 0; idx <= x; idx++) {
              this.memory[this.i + idx] = this.v[idx];
            }
            break;
          case 0x65:
            for (let idx = 0; idx <= x; idx++) {
              this.v[idx] = this.memory[this.i + idx];
            }
            break;
        }
        break;
    }
  }
}
