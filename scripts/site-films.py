#!/usr/bin/env python3
"""Records the films of the website in the real game and writes them to site/media, each with its poster.

  scripts/site-films.py              every film below; without a name it takes a few minutes
  scripts/site-films.py siege vents  only these

Needs what scripts/play.py needs, a built game (./gradlew :desktop:installDist) and ffmpeg. A film is a scenario, a seed
and orders, so it can be made again when the look of the game has changed; look at it before committing it, because another
version of the rules is another run. The four strips below "Every cell is simulated" are older and not made here.
"""
import json, subprocess, sys
from pathlib import Path

sys.dont_write_bytecode = True
from play import LIMIT, ROOT, Session, Trouble

MEDIA = ROOT / "site/media"
LARGEST = 300_000  # bytes; the page has twelve films
EVERY = 4  # ticks: 15 pictures a second

# name: scenario, seed, ticks the bot plays before the camera runs, then what is filmed; poster: which second
FILMS = {
    "rootloam": ("fork1", 4, 1700, [dict(ticks=480, bot=True)], 4),
    "tar-hollows": ("fork2", 6, 2200, [dict(ticks=480, bot=True)], 4),
    "rimevault": ("fork3", 2, 1800, [dict(ticks=480, bot=True)], 4),
    "emberdeep": ("fork4", 2, 3380, [dict(ticks=480, bot=True)], 4),
    # A shot lights the gas under the dome, the gas lights the oil, and once it has burnt out the way is safe.
    "way": ("fork2", 6, 0, [dict(ticks=30, hold={"D": 8}, aim=[90, -50]), dict(ticks=26, hold={"LMB": 26}, aim=[90, -50]),
                            dict(ticks=344, aim=[90, 0]), dict(ticks=140, hold={"D": 140}, aim=[90, 0])], 0.8),
    # Drills the ceiling over the ledge; the water runs onto the lava, and he walks over the crust to the chest.
    "works": ("works4", 1, 0, [dict(ticks=14, hold={"D": 14}, aim=[60, 0]), dict(ticks=120, hold={"Space": 120, "RMB": 120}, aim=[16, -40]),
                               dict(ticks=60, hold={"A": 40}, aim=[60, 0]), dict(ticks=130, aim=[60, 0]),
                               dict(ticks=130, hold={"D": 130}, aim=[60, 0]), dict(ticks=30, aim=[60, 0])], 2),
    "vents": ("play_vents", 1, 1560, [dict(ticks=490, bot=True)], 1),
    "siege": ("fork2", 6, 4390, [dict(ticks=480, bot=True)], 3),
}


def film(name):
    scenario, seed, before, orders, poster = FILMS[name]
    s = Session("site-" + name)
    settings = s.dir / "data/share/lode-and-ember/settings.json"
    settings.parent.mkdir(parents=True, exist_ok=True)
    settings.write_text(json.dumps({"format": "lode-ember-settings", "version": 1, "settings": {"hints": False}}))
    shots = []
    try:
        s.start(scenario, seed, "auto", "960x540", True)
        if before:
            s.order("step", ticks=before, bot=True)
        for i, order in enumerate(orders):
            shots += s.order("step", every=EVERY, prefix=str(s.dir / "shots" / str(i)), **order)["shots"]
    finally:
        s.stop()
    links = s.dir / "film"
    links.mkdir()
    for i, shot in enumerate(shots):
        (links / f"{i:04d}.png").symlink_to(shot)
    out = MEDIA / f"{name}.mp4"
    for crf in range(24, 42):
        subprocess.run([*LIMIT, "ffmpeg", "-v", "error", "-y", "-framerate", str(60 // EVERY), "-i", links / "%04d.png", "-an", "-c:v", "libx264",
                        "-preset", "slow", "-crf", str(crf), "-pix_fmt", "yuv420p", "-movflags", "+faststart", out], check=True)
        if out.stat().st_size <= LARGEST:
            break
    else:
        raise Trouble(f"{out} stays above {LARGEST} bytes")
    subprocess.run([*LIMIT, "magick", shots[int(poster * 60 / EVERY)], "-quality", "80", MEDIA / f"{name}.webp"], check=True)
    print(f"{name}: {len(shots)} pictures, {out.stat().st_size} bytes at crf {crf}", flush=True)


if __name__ == "__main__":
    names = sys.argv[1:] or list(FILMS)
    if any(n.startswith("-") for n in names):
        sys.exit(__doc__)
    if unknown := [n for n in names if n not in FILMS]:
        sys.exit(f"No such film: {', '.join(unknown)}. There are: {', '.join(FILMS)}")
    try:
        for n in names:
            film(n)
    except Trouble as e:
        sys.exit(str(e))
