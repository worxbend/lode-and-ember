// The mountain at the top of the page: a small falling-sand world in the game's own colours. Every cell is simulated.
// It is written for this page; the game itself has a far richer one in Java (core/src/main/java/.../cell).

const ramp = (s) => s.split(" ").map((h) => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4), 16)]);
const R = {
  slate: ramp("10141f 1a2230 273345 3a4a5e 566a7c 7f94a0 b4c4c6"),
  loam: ramp("120b0d 24151a 3c2422 57362a 775036 9c7048"),
  sand: ramp("2b1d1c 4d3427 79543a a87c50 cfa56c eccf98"),
  water: ramp("081426 0e2744 164468 23698c 3f97ae 86cfd0 d8f6ec"),
  ember: ramp("2a0a12 5a1414 9c2a14 d9480f f97a1c ffb340 ffe28a fff8dc"),
  brass: ramp("24140f 4a2a16 7a4a1e b0762a dba545 f6d57c fff3c0"),
  steel: ramp("12151d 232a36 3b4654 5b6a78 8798a2 b9c8cc e8f0ee"),
  blast: ramp("22081c 4a0f36 86195a c93480 ff6aa0 ffc0d0"),
  moss: ramp("0d1613 182b20 2a482c 47703a 75a04c b4cf74"),
  ink: ramp("07070c 0d0e16 151824 20243a 2f3650"),
  basalt: ramp("0f0b10 1b1319 2b1d24 402b30 5d3f3f"),
  gas: ramp("3b3a44 5a5a66 8798a2 b9c8cc"),
};

const AIR = 0, STONE = 1, LOAM = 2, SAND = 3, GRAVEL = 4, WATER = 5, LAVA = 6, GOLD = 7, IRON = 8, BLAST = 9, TITLE = 10,
  CRACK = 11, STEAM = 12, SMOKE = 13, FIRE = 14, OBSIDIAN = 15, GRASS = 16, COAL = 17, GLOWCOAL = 18, FUSE = 19, DIRT = 20;
const POWDER = new Set([SAND, GRAVEL, DIRT]);
const isPowder = new Uint8Array(32), isGas = new Uint8Array(32), isSolid = new Uint8Array(32);
for (const m of POWDER) isPowder[m] = 1;
for (const m of [AIR, STEAM, SMOKE, FIRE]) isGas[m] = 1;
for (const m of [STONE, LOAM, GOLD, IRON, BLAST, TITLE, CRACK, OBSIDIAN, GRASS, COAL, GLOWCOAL, FUSE]) isSolid[m] = 1;
const rubble = { [STONE]: GRAVEL, [TITLE]: GRAVEL, [OBSIDIAN]: GRAVEL, [LOAM]: DIRT, [GRASS]: DIRT, [COAL]: DIRT, [CRACK]: FIRE };

function noise(seed) {
  const hash = (x, y) => {
    let h = (x * 374761393 + y * 668265263 + seed * 144665) | 0;
    h = Math.imul(h ^ (h >>> 13), 1274126177);
    return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
  };
  const at = (x, y) => {
    const ix = Math.floor(x), iy = Math.floor(y), fx = x - ix, fy = y - iy;
    const u = fx * fx * (3 - 2 * fx), v = fy * fy * (3 - 2 * fy);
    const a = hash(ix, iy) * (1 - u) + hash(ix + 1, iy) * u;
    const b = hash(ix, iy + 1) * (1 - u) + hash(ix + 1, iy + 1) * u;
    return a * (1 - v) + b * v;
  };
  return { hash, at };
}

/** Boulders: how far a point is from the crack between two stones, and light from the upper left. `wrap` makes a tile. */
export function boulders(size, seed, wrap = 0) {
  const { hash } = noise(seed);
  const wrapped = (c) => (wrap ? ((c % wrap) + wrap) % wrap : c);
  return (x, y) => {
    const cx = Math.floor(x / size), cy = Math.floor(y / size);
    let d1 = 1e9, d2 = 1e9, dx = 0, dy = 0, id = 0;
    for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) {
      const a = wrapped(cx + i), b = wrapped(cy + j);
      const px = (cx + i + 0.15 + 0.7 * hash(a, b)) * size - x, py = (cy + j + 0.15 + 0.7 * hash(a + 91, b)) * size - y;
      const d = Math.sqrt(px * px + py * py * 1.5);
      if (d < d1) { d2 = d1; d1 = d; dx = px; dy = py; id = hash(a, b + 57); } else if (d < d2) d2 = d;
    }
    return { edge: d2 - d1, light: (dx + dy) / size, id };
  };
}

const GLYPHS = {
  L: "#... #... #... #... #... #... ####", E: "#### #... #... ###. #... #... ####",
  "&": ".##.. #..#. #..#. .##.. #..## #..#. .##.#", o: ".... .... .##. #..# #..# #..# .##.",
  d: "...# ...# .### #..# #..# #..# .###", e: ".... .... .##. #..# #### #... .###",
  m: "..... ..... ##.#. #.#.# #.#.# #.#.# #.#.#", b: "#... #... ###. #..# #..# #..# ###.",
  r: "... ... #.# ##. #.. #.. #..", " ": "... ... ... ... ... ... ...",
};

/** The word as a grid of booleans, its corners rounded twice (the Scale2x rule). */
function word(text) {
  let grid = Array.from({ length: 9 }, () => [false]);
  for (const c of text) GLYPHS[c].split(" ").forEach((row, y) => { for (const p of row + ".") grid[y + 1].push(p === "#"); });
  const wide = Math.max(...grid.map((r) => r.length));
  grid = grid.map((r) => Array.from({ length: wide }, (_, i) => !!r[i]));
  for (let n = 0; n < 2; n++) {
    const get = (x, y) => !!(grid[y] && grid[y][x]);
    const out = Array.from({ length: grid.length * 2 }, () => new Array(grid[0].length * 2));
    grid.forEach((row, y) => row.forEach((p, x) => {
      const a = get(x, y - 1), b = get(x + 1, y), c = get(x - 1, y), d = get(x, y + 1);
      out[2 * y][2 * x] = c === a && c !== d && a !== b ? a : p;
      out[2 * y][2 * x + 1] = a === b && a !== c && b !== d ? b : p;
      out[2 * y + 1][2 * x] = d === c && d !== b && c !== a ? c : p;
      out[2 * y + 1][2 * x + 1] = b === d && b !== a && d !== c ? d : p;
    }));
    grid = out;
  }
  return grid;
}

export class Mountain {
  constructor(canvas, { onHaul = () => {}, calm = false } = {}) {
    this.canvas = canvas;
    this.ctx = canvas.getContext("2d", { alpha: false });
    this.onHaul = onHaul;
    this.calm = calm;
    this.tool = "drill";
    this.pointer = { x: -99, y: -99, lastX: 0, lastY: 0, down: false, inside: false };
  }

  /** `covered` is the height at the bottom that lies under the buttons: nothing interesting goes there. */
  resize(cssWidth, cssHeight, scale, covered = 0) {
    this.floor = Math.round(covered / scale);
    this.scale = scale;
    this.W = Math.ceil(cssWidth / scale);
    this.H = Math.ceil(cssHeight / scale);
    this.canvas.width = this.W;
    this.canvas.height = this.H;
    this.canvas.style.width = this.W * scale + "px";
    this.canvas.style.height = this.H * scale + "px";
    this.image = this.ctx.createImageData(this.W, this.H);
    this.build((Math.random() * 1e6) | 0);
  }

  build(seed) {
    const { W, H } = this, n = noise(seed), N = W * H;
    this.mat = new Uint8Array(N);
    this.life = new Uint8Array(N);
    this.stamp = new Uint8Array(N);
    this.tex = new Uint8Array(N); // 0 to 255, dark to light, fixed to the place
    this.grain = new Uint8Array(N);
    this.back = new Uint8Array(N * 3); // what is seen through air
    this.open = new Uint8Array(N); // 1 where the sky is behind
    this.lw = Math.ceil(W / 4) + 1;
    this.lh = Math.ceil(H / 4) + 1;
    this.light = new Float32Array(this.lw * this.lh * 3);
    this.bits = [];
    this.flashes = [];
    this.tick = 0;
    this.shake = 0;
    this.touched = false;
    this.ground = Math.round(H * (W > 260 ? 0.6 : 0.52));
    const g = this.ground, small = boulders(10, seed), big = boulders(26, seed + 5);

    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      const i = y * W + x, b = small(x, y);
      this.grain[i] = n.hash(x, y) * 255;
      let t = 0.5 + b.light * 0.35 + (b.id - 0.5) * 0.25 + (n.hash(x, y) - 0.5) * 0.12;
      if (b.edge < 1.6) t *= 0.45;
      this.tex[i] = Math.max(0, Math.min(255, t * 255));
    }

    // Ground: a skin of grass, some earth, then stone with caves.
    const top = Array.from({ length: W }, (_, x) => g + Math.round((n.at(x / 34, 3) - 0.5) * 9 + (n.at(x / 9, 7) - 0.5) * 2));
    this.top = top;
    for (let x = 0; x < W; x++) for (let y = top[x]; y < H; y++) {
      const deep = y - top[x], i = y * W + x;
      const earth = 11 + n.at(x / 16, 20) * 12;
      let m = deep < 2 ? GRASS : deep < earth ? LOAM : STONE;
      const cave = n.at(x / 30 + 40, y / 15) * 0.7 + n.at(x / 11, y / 8 + 9) * 0.3;
      if (deep > 14 && cave > 0.66) m = AIR;
      this.mat[i] = m;
    }
    this.sky(n, big);
    this.furnish(n);
    this.title(big);
  }

  /** Dusk, stars, peaks and pines; below the ground the dim back wall. */
  sky(n, big) {
    const { W, H, ground: g, top } = this;
    const bands = ramp("231f3d 2f2a4e 3a3358 54395f 743f60 97495a b8574f d06f52 e08d5e");
    const far = [92, 62, 104], near = [58, 44, 84], pine = [22, 22, 40];
    const peak = (x, f, s) => n.at(x / f, s) * 0.7 + n.at(x / (f / 3.1), s + 4) * 0.3;
    const pines = new Float32Array(W);
    for (let x = -6; x < W + 6; x += 4 + ((n.hash(x, 900) * 6) | 0)) {
      const tall = 9 + n.hash(x, 901) * 15;
      for (let k = -6; k <= 6; k++) if (x + k >= 0 && x + k < W) {
        const step = Math.max(0, tall - Math.abs(k) * 3.4 + ((Math.abs(k) % 2) * 1.6));
        pines[x + k] = Math.max(pines[x + k], step);
      }
    }
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      const i = y * W + x, o = i * 3;
      let c;
      if (y < top[x]) {
        this.open[i] = 1;
        const bayer = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5][(y & 3) * 4 + (x & 3)] / 16 - 0.5;
        const t = (y / g) * (bands.length - 1) * 1.02 + bayer * 0.35;
        c = bands[Math.max(0, Math.min(bands.length - 1, Math.round(t)))];
        if (n.hash(x, y + 77) > 0.9975 && y < g * 0.6) c = [236, 214, 190];
        if (y > g - 8 - peak(x, 90, 50) * H * 0.3) c = n.at(x / 5, y / 4) > 0.72 && y < g - peak(x, 90, 50) * H * 0.26 ? [122, 84, 122] : far;
        if (y > g - 4 - peak(x + 300, 60, 60) * H * 0.17) c = near;
        if (y > g - 2 - pines[x]) c = pine;
      } else {
        const b = big(x, y);
        const t = 1.35 + b.light * 0.7 + n.at(x / 5, y / 5) * 0.5 - (b.edge < 2 ? 0.8 : 0);
        c = R.basalt[Math.max(0, Math.min(3, Math.round(t)))];
      }
      this.back.set(c, o);
    }
  }

  /** A lake, a vein of blastspar that holds it back, and a hall with lava below: the page's opening scene. */
  furnish(n) {
    const { W, H, ground: g } = this, bed = H - Math.max(5, this.floor), deep = bed - g;
    const fill = (x0, x1, y0, y1, m, rough = 3) => {
      for (let y = Math.round(y0); y < y1; y++) for (let x = Math.round(x0); x < x1; x++) {
        const e = Math.min(x - x0, x1 - x, y - y0, y1 - y);
        if (e > n.at(x / 4, y / 4) * rough) this.put(x, y, m);
      }
    };
    const vein = (m, cx, cy, rx, ry, count, big) => {
      for (let k = 0; k < count; k++) {
        const a = Math.random() * 6.283, d = Math.sqrt(Math.random());
        const x = cx + Math.cos(a) * d * rx, y = cy + Math.sin(a) * d * ry, r = big * (0.6 + Math.random() * 0.6);
        for (let j = -3; j <= 3; j++) for (let i = -3; i <= 3; i++)
          if (i * i + j * j <= r * r && isSolid[this.get(x + i, y + j)]) this.put(x + i, y + j, m);
      }
    };
    const lakeR = W * 0.34, hallL = W * 0.47, hallR = W * 0.86, y0 = g + Math.max(14, deep * 0.26);
    fill(-9, lakeR + 7, y0 - 7, y0 + deep * 0.3 + 6, STONE, 0);
    fill(W * 0.05, lakeR, y0 - 3, y0 + deep * 0.3, AIR);
    fill(W * 0.05, lakeR, y0 + 2, y0 + deep * 0.3, WATER);
    fill(lakeR + 4, hallL, y0 - 6, H - 4, STONE, 0);
    fill(hallL - 3, hallR + 4, y0 - 6, H, STONE, 0);
    fill(hallL, hallR, y0 - 2, bed, AIR, 6);
    fill(hallL + 3, hallR - 3, bed - deep * 0.24, bed, LAVA, 2);
    for (let x = 0; x < W; x++) for (let y = H - 3; y < H; y++) this.put(x, y, STONE);
    this.vein = [];
    for (let x = lakeR + 2; x < hallL + 1; x += 5) {
      const y = y0 + deep * 0.22 + Math.sin(x) * 2;
      this.vein.push([x, y]);
      vein(BLAST, x, y, 2.5, 2.5, 5, 1.6);
    }
    const area = Math.max(1, W / 240);
    for (let k = 0; k < 3 * area; k++) vein(IRON, Math.random() * W, g + 8 + Math.random() * deep * 0.3, 9, 4, 11, 1.9);
    for (let k = 0; k < 3 * area; k++) vein(GOLD, Math.random() * W, g + deep * (0.35 + Math.random() * 0.6), 7, 5, 9, 1.8);
    for (let k = 0; k < 2 * area; k++) vein(COAL, Math.random() * W, g + deep * (0.2 + Math.random() * 0.7), 9, 5, 14, 2);
    vein(BLAST, W * 0.93, g + deep * 0.5, 6, 9, 14, 1.7);
    vein(BLAST, W * 0.16, g + deep * 0.85, 12, 4, 14, 1.7);
  }

  title(big) {
    const { W, H } = this, lines = W > 260 ? ["Lode & Ember"] : ["Lode", "& Ember"];
    const words = lines.map(word), widest = Math.max(...words.map((w) => w[0].length)) / 4;
    const size = Math.max(2, Math.min(9, Math.floor(Math.min((W * 0.86) / widest, (H * (lines.length > 1 ? 0.13 : 0.2)) / 7))));
    let y0 = Math.round(H * (lines.length > 1 ? 0.09 : 0.11));
    for (const grid of words) {
      const w = (grid[0].length / 4) * size, h = (grid.length / 4) * size, x0 = Math.round((W - w) / 2);
      const solid = (x, y) => { const row = grid[Math.floor((y / size) * 4)]; return !!(row && row[Math.floor((x / size) * 4)]); };
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) if (solid(x, y)) {
        const b = big((x + x0) * 2.3, (y + y0) * 2.3);
        this.put(x + x0, y + y0, b.edge < 2.4 && size > 3 ? CRACK : TITLE);
        const i = (y + y0) * W + x + x0;
        const rim = !solid(x + 1, y + 1) ? -70 : !solid(x - 1, y - 1) ? 75 : 0;
        this.tex[i] = Math.max(60, Math.min(255, 165 + b.light * 60 + (b.id - 0.5) * 50 + rim));
      }
      y0 += Math.round(h * 0.95);
    }
    this.titleEnd = y0;
  }

  get(x, y) {
    x |= 0; y |= 0;
    return x < 0 || y < 0 || x >= this.W || y >= this.H ? 255 : this.mat[y * this.W + x];
  }

  put(x, y, m, life = 0) {
    x |= 0; y |= 0;
    if (x < 0 || y < 0 || x >= this.W || y >= this.H) return;
    const i = y * this.W + x;
    this.mat[i] = m;
    this.life[i] = life;
  }

  // ---- what the visitor does ----------------------------------------------------------------------------------------

  use() {
    const p = this.pointer;
    if (!p.down) { p.lastX = p.x; p.lastY = p.y; return; }
    this.touched = true;
    const steps = Math.max(1, Math.ceil(Math.hypot(p.x - p.lastX, p.y - p.lastY) / 3));
    for (let s = 1; s <= steps; s++) {
      const x = p.lastX + ((p.x - p.lastX) * s) / steps, y = p.lastY + ((p.y - p.lastY) * s) / steps;
      if (this.tool === "drill") this.drill(x, y, 6);
      else if (this.tool !== "blast") this.pour(x, y, { water: WATER, lava: LAVA, sand: SAND }[this.tool]);
    }
    p.lastX = p.x; p.lastY = p.y;
  }

  blast(x, y) {
    this.touched = true;
    this.explode(x, y, 15);
  }

  pour(x, y, m) {
    for (let k = 0; k < 14; k++) {
      const a = Math.random() * 6.283, d = Math.random() * 4;
      const px = x + Math.cos(a) * d, py = y + Math.sin(a) * d;
      if (this.get(px, py) === AIR) this.put(px, py, m);
    }
  }

  drill(x, y, r) {
    for (let j = -r; j <= r; j++) for (let i = -r; i <= r; i++) {
      if (i * i + j * j > r * r + Math.random() * 6 - 3) continue;
      const m = this.get(x + i, y + j);
      if (m === 255 || !(isSolid[m] || isPowder[m])) continue;
      if (m === BLAST) { this.put(x + i, y + j, FUSE, 24 + Math.random() * 10); continue; }
      if (m === FUSE) continue;
      this.haul(m);
      this.put(x + i, y + j, AIR);
      if (Math.random() < 0.14) this.throwBit(x + i, y + j, m, (Math.random() - 0.5) * 2.4, -Math.random() * 2.2);
    }
  }

  haul(m) {
    if (m === GOLD || m === IRON || m === COAL) this.onHaul(m === GOLD ? "gold" : m === IRON ? "iron" : "coal");
  }

  throwBit(x, y, m, vx, vy) {
    if (this.bits.length < 1400) this.bits.push({ x, y, m, vx, vy, s: this.grain[(((y | 0) * this.W + (x | 0)) % this.grain.length + this.grain.length) % this.grain.length] });
  }

  explode(x, y, r) {
    x |= 0; y |= 0;
    for (let j = -r - 3; j <= r + 3; j++) for (let i = -r - 3; i <= r + 3; i++) {
      const d = Math.hypot(i, j), m = this.get(x + i, y + j);
      if (m === 255) continue;
      if (m === BLAST) { if (d < r * 1.25) this.put(x + i, y + j, FUSE, 3 + d + Math.random() * 5); continue; }
      if (m === COAL && d < r + 3) { this.put(x + i, y + j, GLOWCOAL, 90 + Math.random() * 100); continue; }
      if (d > r * (0.8 + 0.25 * Math.random()) || y + j >= this.H - 3) continue;
      if (m !== AIR && m !== STEAM && m !== SMOKE && Math.random() < 0.4) {
        const f = (1 - d / (r + 1)) * 3 + 0.8;
        this.throwBit(x + i, y + j, m, (i / (d + 1)) * f + Math.random() - 0.5, (j / (d + 1)) * f - Math.random() * 1.5);
      }
      if (m === GOLD || m === IRON) { if (Math.random() < 0.5) this.haul(m); }
      const fire = Math.random();
      this.put(x + i, y + j, fire < 0.12 ? FIRE : fire < 0.2 ? SMOKE : AIR, 12 + Math.random() * 26);
    }
    this.flashes.push({ x, y, r, t: 0 });
    if (!this.calm) this.shake = Math.min(7, this.shake + r * 0.3);
  }

  // ---- the rules of the mountain ------------------------------------------------------------------------------------

  swap(i, j) {
    const { mat, life, stamp } = this, m = mat[i], l = life[i];
    mat[i] = mat[j]; life[i] = life[j];
    mat[j] = m; life[j] = l;
    stamp[i] = stamp[j] = this.tick & 255;
  }

  step() {
    this.tick++;
    this.use();
    if (!this.touched && !this.calm && this.tick === 100) {
      const [x, y] = this.vein[this.vein.length - 1];
      for (let j = -3; j <= 3; j++) for (let i = -3; i <= 3; i++) if (this.get(x + i, y + j) === BLAST) this.put(x + i, y + j, FUSE, 25);
    }
    const { W, H, mat, life, stamp } = this, now = this.tick & 255;
    for (let y = H - 2; y > 0; y--) {
      const right = (this.tick + y) & 1;
      for (let k = 1; k < W - 1; k++) {
        const x = right ? k : W - 1 - k, i = y * W + x, m = mat[i];
        if (m === AIR || m === STONE || m === LOAM || m === TITLE || stamp[i] === now) continue;
        const side = Math.random() < 0.5 ? 1 : -1, below = i + W;
        if (isPowder[m]) {
          const falls = (j) => isGas[mat[j]] || (mat[j] === WATER && Math.random() < 0.5);
          if (falls(below)) this.swap(i, below);
          else if (falls(below + side) && isGas[mat[i + side]]) this.swap(i, below + side);
        } else if (m === WATER) {
          this.liquid(i, below, side, 16);
        } else if (m === LAVA) {
          for (const j of [i - 1, i + 1, i - W, below]) {
            const o = mat[j];
            if (o === WATER) { mat[j] = STEAM; life[j] = 90 + Math.random() * 120; mat[i] = OBSIDIAN; break; }
            if (o === COAL && Math.random() < 0.03) { mat[j] = GLOWCOAL; life[j] = 120 + Math.random() * 120; }
            if (o === BLAST) { mat[j] = FUSE; life[j] = 18; }
            if (o === GRASS) { mat[j] = FIRE; life[j] = 40; }
            if (o === SAND && Math.random() < 0.004) mat[j] = LAVA;
          }
          if (mat[i] === LAVA) {
            if (Math.random() < 0.45) this.liquid(i, below, side, 1);
            else if (mat[i - W] === AIR && Math.random() < 0.0012) this.throwBit(x, y - 1, FIRE, Math.random() - 0.5, -1.2 - Math.random());
          }
        } else if (m === STEAM || m === SMOKE) {
          if (Math.random() < 0.5) life[i]--;
          if (life[i] === 0 || y < 3) { mat[i] = m === STEAM && Math.random() < 0.12 && !this.open[i] ? WATER : AIR; continue; }
          const up = i - W;
          if (mat[up] === AIR || mat[up] === WATER) this.swap(i, up);
          else if (mat[up + side] === AIR) this.swap(i, up + side);
          else if (mat[i + side] === AIR) this.swap(i, i + side);
        } else if (m === FIRE) {
          this.heat(i, 0.12);
          if (life[i] <= 1) { mat[i] = Math.random() < 0.35 ? SMOKE : AIR; life[i] = 60; continue; }
          life[i]--;
          if (mat[i - W] === AIR && Math.random() < 0.5) this.swap(i, i - W);
        } else if (m === GLOWCOAL) {
          if (Math.random() < 0.4) life[i]--;
          this.heat(i, 0.012);
          if (mat[i - W] === AIR && Math.random() < 0.08) { mat[i - W] = FIRE; life[i - W] = 14 + Math.random() * 14; }
          if (life[i] === 0) { mat[i] = SMOKE; life[i] = 70; }
        } else if (m === FUSE) {
          if (life[i] > 0) life[i]--;
          else this.explode(x, y, 9);
        } else if (m === GRASS && Math.random() < 0.0004 && mat[i - W] === AIR && this.open[i - W]) {
          if (mat[below] !== GRASS && isGas[mat[below]]) mat[i] = DIRT;
        }
      }
    }
    this.fly();
    this.shake *= 0.86;
    for (const f of this.flashes) f.t++;
    this.flashes = this.flashes.filter((f) => f.t < 12);
  }

  heat(i, chance) {
    const { W, mat, life } = this;
    for (const j of [i - 1, i + 1, i - W, i + W]) {
      const o = mat[j];
      if (o === BLAST) { mat[j] = FUSE; life[j] = 14 + Math.random() * 10; }
      else if (o === COAL && Math.random() < chance) { mat[j] = GLOWCOAL; life[j] = 120 + Math.random() * 120; }
      else if (o === GRASS && Math.random() < chance * 0.4) { mat[j] = FIRE; life[j] = 20 + Math.random() * 20; }
      else if (o === WATER && mat[i] === FIRE) { mat[i] = STEAM; life[i] = 40; return; }
    }
  }

  liquid(i, below, side, reach) {
    const { mat } = this;
    if (isGas[mat[below]]) return this.swap(i, below);
    if (isGas[mat[below + side]] && isGas[mat[i + side]]) return this.swap(i, below + side);
    for (const s of [side, -side]) {
      let to = i;
      for (let k = 1; k <= reach; k++) {
        const j = i + s * k;
        if (j % this.W === 0 || j % this.W === this.W - 1 || !isGas[mat[j]]) break;
        to = j;
        if (isGas[mat[j + this.W]]) break;
      }
      if (to !== i) return this.swap(i, to);
    }
  }

  /** Loose bits in the air. They become cells again where they land. */
  fly() {
    const kept = [];
    for (const b of this.bits) {
      b.vy += 0.09;
      const n = Math.max(1, Math.ceil(Math.max(Math.abs(b.vx), Math.abs(b.vy))));
      let gone = false;
      for (let s = 0; s < n && !gone; s++) {
        const x = b.x + b.vx / n, y = b.y + b.vy / n, m = this.get(x, y);
        if (m === 255 && y >= 0) { gone = true; break; }
        if (m !== 255 && !isGas[m]) {
          if (b.m === WATER || b.m === LAVA) { if (isGas[this.get(b.x, b.y)]) this.put(b.x, b.y, b.m); }
          else if (rubble[b.m] || isPowder[b.m]) { if (isGas[this.get(b.x, b.y)] && Math.random() < 0.7) this.put(b.x, b.y, rubble[b.m] || b.m, 20); }
          gone = true;
          break;
        }
        b.x = x; b.y = y;
      }
      if (!gone) kept.push(b);
    }
    this.bits = kept;
  }

  // ---- light and colour ---------------------------------------------------------------------------------------------

  shine() {
    const { W, H, lw, lh, mat, open, light } = this;
    const old = light, L = (this.next ||= new Float32Array(old.length));
    if (L.length !== old.length) this.next = new Float32Array(old.length);
    const now = this.next, keep = (this.keep && this.keep.length === lw * lh) ? this.keep : (this.keep = new Float32Array(lw * lh));
    for (let ly = 0; ly < lh; ly++) for (let lx = 0; lx < lw; lx++) {
      let r = 0.3, g = 0.3, b = 0.36, solid = 0;
      for (let j = 1; j < 4; j += 2) for (let i = 1; i < 4; i += 2) {
        const x = Math.min(W - 1, lx * 4 + i), y = Math.min(H - 1, ly * 4 + j), c = y * W + x, m = mat[c];
        if (isGas[m] && open[c]) { r = Math.max(r, 1); g = Math.max(g, 0.94); b = Math.max(b, 0.98); }
        if (m === LAVA || m === FIRE || m === GLOWCOAL) { r = Math.max(r, 1.5); g = Math.max(g, 0.72); b = Math.max(b, 0.25); }
        else if (m === FUSE) { r = 1.6; g = Math.max(g, 0.5); b = Math.max(b, 0.9); }
        else if (m === BLAST) { r = Math.max(r, 0.42); b = Math.max(b, 0.32); }
        else if (m === CRACK) { r = Math.max(r, 0.9); }
        else if (m === WATER) { r = Math.max(r, 0.4); g = Math.max(g, 0.62); b = Math.max(b, 0.75); }
        if (!isGas[m] && m !== WATER && m !== LAVA) solid++;
      }
      const o = (ly * lw + lx) * 3;
      now[o] = r; now[o + 1] = g; now[o + 2] = b;
      keep[ly * lw + lx] = 0.92 - solid * 0.055;
    }
    const glow = (x, y, radius, r, g, b) => {
      const n = Math.ceil(radius / 4);
      for (let j = -n; j <= n; j++) for (let i = -n; i <= n; i++) {
        const lx = Math.round(x / 4) + i, ly = Math.round(y / 4) + j;
        if (lx < 0 || ly < 0 || lx >= lw || ly >= lh) continue;
        const f = Math.max(0, 1 - Math.hypot(i, j) / (n + 0.5)), o = (ly * lw + lx) * 3;
        now[o] = Math.max(now[o], r * f); now[o + 1] = Math.max(now[o + 1], g * f); now[o + 2] = Math.max(now[o + 2], b * f);
      }
    };
    if (this.pointer.inside) glow(this.pointer.x, this.pointer.y, 34, 1.25, 1.02, 0.75);
    for (const f of this.flashes) if (!this.calm) glow(f.x, f.y, f.r * 3, 2.2 - f.t * 0.17, 1.5 - f.t * 0.12, 0.8 - f.t * 0.06);
    // Light runs once down and once up through the grid; rock swallows more of it than air.
    const from = (o, p, k) => {
      const f = keep[p] * k; p *= 3;
      if (now[p] * f > now[o]) now[o] = now[p] * f;
      if (now[p + 1] * f > now[o + 1]) now[o + 1] = now[p + 1] * f;
      if (now[p + 2] * f > now[o + 2]) now[o + 2] = now[p + 2] * f;
    };
    for (let y = 1; y < lh; y++) for (let x = 1; x < lw - 1; x++) {
      const p = y * lw + x, o = p * 3;
      from(o, p - 1, 1); from(o, p - lw, 1); from(o, p - lw - 1, 0.95); from(o, p - lw + 1, 0.95);
    }
    for (let y = lh - 2; y >= 0; y--) for (let x = lw - 2; x > 0; x--) {
      const p = y * lw + x, o = p * 3;
      from(o, p + 1, 1); from(o, p + lw, 1); from(o, p + lw + 1, 0.95); from(o, p + lw - 1, 0.95);
    }
    for (let y = 0; y < lh; y++) for (let k = 0; k < 3; k++) { // the sweeps leave out the edges
      now[y * lw * 3 + k] = now[(y * lw + 1) * 3 + k];
      now[(y * lw + lw - 1) * 3 + k] = now[(y * lw + lw - 2) * 3 + k];
    }
    for (let i = 0; i < old.length; i++) old[i] += (now[i] - old[i]) * 0.4;
  }

  colour(m, i, x, y) {
    const t = this.tex[i] / 255, s = this.grain[i] / 255, at = (r, v) => r[Math.max(0, Math.min(r.length - 1, Math.round(v)))];
    const T = this.tick;
    switch (m) {
      case STONE: return at(R.slate, 0.4 + t * 5);
      case LOAM: return at(R.loam, 0.9 + t * 3 + (s > 0.86 ? 1 : 0));
      case GRASS: return at(R.moss, 2.2 + s * 2.4);
      case DIRT: return at(R.loam, 1.6 + s * 2.6);
      case SAND: return at(R.sand, 2.4 + s * 2.6);
      case GRAVEL: return at(R.slate, 1.8 + s * 3);
      case OBSIDIAN: return s > 0.93 ? [111, 74, 116] : at(R.ink, 1 + s * 2.6);
      case GOLD: return at(R.brass, 2.6 + s * 3.2);
      case IRON: return s > 0.84 ? [176, 82, 44] : at(R.steel, 2.9 + s * 2.4);
      case COAL: return s > 0.93 ? [74, 84, 112] : at(R.ink, s * 2);
      case BLAST: return at(R.blast, 1.8 + s * 2.6);
      case FUSE: return (T >> 2) & 1 && !this.calm ? [255, 240, 246] : R.blast[4];
      case TITLE: return at(R.slate, 1.2 + t * 5);
      case CRACK: return at(R.ember, 3.6 + Math.sin(T * 0.03 + x * 0.08 + y * 0.11) * 1.1 + s * 0.8);
      case GLOWCOAL: return at(R.ember, 1.6 + s * 2.2 + Math.sin(T * 0.12 + s * 40) * 1.1);
      case WATER: {
        const surface = isGas[this.mat[i - this.W]];
        return surface ? R.water[5] : at(R.water, 3.1 + Math.sin(x * 0.21 + T * 0.03 + Math.sin(y * 0.9) * 2) * 0.55 - (s > 0.8 ? 0.3 : 0));
      }
      case LAVA: {
        const surface = isGas[this.mat[i - this.W]];
        return surface ? R.ember[6] : at(R.ember, 4.1 + Math.sin(x * 0.17 + T * 0.021 + Math.sin(y * 0.7 + T * 0.01) * 2.2) * 1.2 + (s - 0.5) * 0.7);
      }
      case FIRE: return at(R.ember, 3 + Math.min(4, this.life[i] / 6) + s);
      default: return R.slate[3];
    }
  }

  draw() {
    this.shine();
    const { W, H, lw, mat, back, light, open } = this, out = this.image.data;
    for (let y = 0; y < H; y++) {
      const fy = Math.max(0, y / 4 - 0.4), ly = fy | 0, v = fy - ly;
      for (let x = 0; x < W; x++) {
        const i = y * W + x, m = mat[i], o = i * 4;
        const fx = Math.max(0, x / 4 - 0.4), lx = fx | 0, u = fx - lx, p = (ly * lw + lx) * 3, q = p + lw * 3;
        const wa = (1 - u) * (1 - v), wb = u * (1 - v), wc = (1 - u) * v, wd = u * v;
        let r = light[p] * wa + light[p + 3] * wb + light[q] * wc + light[q + 3] * wd;
        let g = light[p + 1] * wa + light[p + 4] * wb + light[q + 1] * wc + light[q + 4] * wd;
        let b = light[p + 2] * wa + light[p + 5] * wb + light[q + 2] * wc + light[q + 5] * wd;
        let cr = back[i * 3], cg = back[i * 3 + 1], cb = back[i * 3 + 2];
        if (m === STEAM || m === SMOKE) {
          const c = m === STEAM ? R.gas[3] : R.gas[0], a = ((x + y) & 1 ? 0.5 : 0.3) * Math.min(1, this.life[i] / 40);
          cr += (c[0] - cr) * a; cg += (c[1] - cg) * a; cb += (c[2] - cb) * a;
        } else if (m !== AIR) {
          const c = this.colour(m, i, x, y);
          cr = c[0]; cg = c[1]; cb = c[2];
          if (m === LAVA || m === FIRE || m === CRACK || m === GLOWCOAL || m === FUSE) { r = Math.max(r, 1); g = Math.max(g, 1); b = Math.max(b, 1); }
          else if (m === GOLD || m === IRON) { // ore can be found by looking
            const glint = ((this.tick >> 3) + this.grain[i]) % 251 === 0 ? 3 : 0;
            r = Math.max(r, 0.42) + glint; g = Math.max(g, 0.42) + glint; b = Math.max(b, 0.42) + glint;
          }
        } else if (open[i]) { r = Math.max(1, r); g = Math.max(1, g); b = Math.max(1, b); }
        out[o] = cr * r; out[o + 1] = cg * g; out[o + 2] = cb * b; out[o + 3] = 255;
      }
    }
    const dot = (x, y, c) => {
      x |= 0; y |= 0;
      if (x < 0 || y < 0 || x >= W || y >= H) return;
      const o = (y * W + x) * 4;
      out[o] = c[0]; out[o + 1] = c[1]; out[o + 2] = c[2];
    };
    for (const b of this.bits) {
      const r = { [WATER]: R.water, [LAVA]: R.ember, [FIRE]: R.ember, [CRACK]: R.ember, [GOLD]: R.brass, [LOAM]: R.loam, [DIRT]: R.loam, [SAND]: R.sand }[b.m] || R.slate;
      dot(b.x, b.y, r[Math.min(r.length - 1, 3 + ((b.s / 255) * 3) | 0)]);
    }
    for (const f of this.flashes) {
      const n = f.r * 7, rad = f.r * (0.7 + f.t * 0.09);
      for (let k = 0; k < n; k++) dot(f.x + Math.cos((k / n) * 6.283) * rad, f.y + Math.sin((k / n) * 6.283) * rad, R.ember[Math.max(3, 7 - (f.t >> 2))]);
    }
    if (this.pointer.inside) {
      const { x, y } = this.pointer;
      for (let k = 3; k < 6; k++) for (const [i, j] of [[k, 0], [-k, 0], [0, k], [0, -k]]) dot(x + i, y + j, [245, 240, 226]);
    }
    this.ctx.putImageData(this.image, 0, 0);
    const s = this.shake > 0.4 ? this.shake : 0;
    this.canvas.style.transform = s ? `translate(${Math.round((Math.random() - 0.5) * s) * 2}px,${Math.round((Math.random() - 0.5) * s) * 2}px)` : "";
  }
}
