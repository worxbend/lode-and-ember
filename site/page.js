import { Mountain, boulders } from "./mountain.js";

const $ = (s, from = document) => from.querySelector(s), $$ = (s, from = document) => [...from.querySelectorAll(s)];
const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;

// ---- the mountain ----------------------------------------------------------------------------------------------------

const header = $(".mountain"), canvas = $("#mountain"), say = $(".say"), bag = $(".bag b");
const FULL = 300;
let haul = 0;
const mountain = new Mountain(canvas, {
  calm,
  onHaul() {
    if (haul >= FULL) return;
    haul++;
    bag.textContent = `${haul}/${FULL}`;
    if (haul === FULL) say.innerHTML = 'Bag full. In the game, this is when they hear you. <a href="#download">Get it</a>';
  },
});
let size = "";
function fit() {
  const w = header.clientWidth, h = header.clientHeight, scale = w < 800 ? 2 : Math.max(4, Math.round(w / 480));
  // Phones change the height while scrolling, as their address bar comes and goes: only a new width is a new mountain.
  if (size === `${w}` && h <= mountain.H * mountain.scale) return;
  size = `${w}`;
  mountain.resize(w, h, scale, h - say.offsetTop - $(".bench").offsetTop + 10);
  $(".pitch").style.top = `${mountain.titleEnd * scale + 22}px`;
}
$(".bench").hidden = false;
fit();
addEventListener("resize", fit);

const p = mountain.pointer;
const move = (e) => {
  const box = header.getBoundingClientRect();
  p.x = (e.clientX - box.left) / mountain.scale;
  p.y = (e.clientY - box.top) / mountain.scale;
  p.inside = true;
};
canvas.addEventListener("pointerdown", (e) => {
  if (e.button) return;
  move(e);
  p.lastX = p.x; p.lastY = p.y;
  p.down = true;
  if (mountain.tool === "blast") mountain.blast(p.x, p.y);
  if (e.pointerType === "mouse") canvas.setPointerCapture(e.pointerId);
});
canvas.addEventListener("pointermove", move);
for (const end of ["pointerup", "pointercancel"]) addEventListener(end, (e) => { p.down = false; if (e.pointerType !== "mouse") p.inside = false; });
canvas.addEventListener("pointerleave", () => { p.inside = false; });

const words = {
  drill: "Drill the ore. The pink one bites.", blast: "Click or tap to blast.", water: "Pour water on the lava.",
  lava: "Pour lava on anything.", sand: "Sand finds its way down.",
};
for (const button of $$("[data-tool]")) button.addEventListener("click", () => {
  mountain.tool = button.dataset.tool;
  for (const b of $$("[data-tool]")) b.setAttribute("aria-pressed", b === button);
  say.textContent = words[mountain.tool];
});
$(".new").addEventListener("click", () => {
  mountain.build((Math.random() * 1e6) | 0);
  mountain.touched = true;
  haul = 0;
  bag.textContent = `0/${FULL}`;
});

let seen = true, before = 0, owed = 0;
new IntersectionObserver(([e]) => { seen = e.isIntersecting; }).observe(header);
function frame(now) {
  requestAnimationFrame(frame);
  const past = Math.min(50, now - before);
  before = now;
  if (!seen) return;
  owed += past;
  let steps = 0;
  while (owed >= 1000 / 60 - 1 && steps < 2) { mountain.step(); owed -= 1000 / 60; steps++; }
  if (steps === 2) owed = 0;
  if (steps) mountain.draw();
}
requestAnimationFrame(frame);

// ---- rock behind the sections, and ragged seams between them -----------------------------------------------------------

const rocks = {
  slate: ["#0b0d14", "#10141f", "#151b28"], loam: ["#120b0d", "#1b1013", "#24151a"], ochre: ["#1a1110", "#251710", "#33201a"],
  ice: ["#0d1326", "#131a33", "#1a2747"], basalt: ["#0f0b10", "#1b1319", "#2a0a12"],
};
const rgb = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
const tile = (name) => {
  const c = document.createElement("canvas"), n = 128, at = boulders(16, name.length * 7, 8), shades = rocks[name].map(rgb);
  c.width = c.height = n;
  const ctx = c.getContext("2d"), image = ctx.createImageData(n, n);
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
    const b = at(x, y), t = b.edge < 1.6 ? 0 : b.light * 0.9 + (b.id - 0.5) * 0.7 > 0.35 ? 2 : 1;
    image.data.set([...shades[t], 255], (y * n + x) * 4);
  }
  ctx.putImageData(image, 0, 0);
  return c;
};
const tiles = Object.fromEntries(Object.keys(rocks).map((k) => [k, tile(k)]));
for (const section of $$("section[data-rock]:not(.furnace)")) {
  const rock = tiles[section.dataset.rock];
  section.style.setProperty("--rock", `url(${rock.toDataURL()})`);
  section.style.setProperty("--deep", rocks[section.dataset.rock][1]);
  if (section.classList.contains("cells")) continue; // the mountain ends in a straight line of its own
  const seam = document.createElement("canvas"), w = 640, h = 16;
  seam.className = "seam";
  seam.width = w; seam.height = h;
  const ctx = seam.getContext("2d");
  ctx.fillStyle = ctx.createPattern(rock, "repeat");
  let y = 8;
  for (let x = 0; x < w; x += 2) {
    y = Math.max(2, Math.min(h - 3, y + Math.round((Math.random() - 0.5) * 3)));
    ctx.fillRect(x, y, 2, h);
  }
  section.prepend(seam);
}

// ---- films play while they are on screen ------------------------------------------------------------------------------

const films = new IntersectionObserver((all) => {
  for (const e of all) e.isIntersecting ? e.target.play().catch(() => { e.target.controls = true; }) : e.target.pause();
}, { rootMargin: "80px" });
for (const v of $$("video")) calm ? (v.controls = true) : films.observe(v);

// ---- how deep are we --------------------------------------------------------------------------------------------------

const stops = $$("[data-depth]"), metres = $(".depth b"), place = $(".depth span");
let asked = false;
function sound() {
  asked = false;
  const middle = scrollY + innerHeight / 2;
  let i = stops.findLastIndex((s) => s.offsetTop <= middle);
  if (i < 0) i = 0;
  const here = stops[i], next = stops[i + 1], part = (middle - here.offsetTop) / here.offsetHeight;
  const from = +here.dataset.depth, to = next && !("hold" in here.dataset) ? +next.dataset.depth : from;
  metres.textContent = `${Math.round(i === 0 ? 0 : from + (to - from) * part)} m`;
  place.textContent = here.dataset.place;
}
addEventListener("scroll", () => { if (!asked) { asked = true; requestAnimationFrame(sound); } }, { passive: true });
sound();
