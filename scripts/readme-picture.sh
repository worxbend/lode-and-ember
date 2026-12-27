#!/usr/bin/env bash
# Makes docs/images/dig.gif, the moving picture at the top of README.md, from the scenario "readme". Needs xvfb-run and ffmpeg.
#   scripts/readme-picture.sh [FILE.gif]
# Every new version stays in the history of the repository, so replace it only when the look of the game has changed.
# Limited to 4 cores at low priority; set LODE_LIMIT= (empty) to lift that.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
limit=${LODE_LIMIT-taskset -c 0-3 nice -n 19 ionice -c3}
out=$(realpath -m "${1:-$root/docs/images/dig.gif}")
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

"$root/scripts/capture.sh" --scenario readme --frames 468 --every 4 --screenshot "$tmp/all.png" >/dev/null
# From the first gold on. The part of the picture without bars and panels.
for ((f = 16, n = 0; f <= 468; f += 4, n++)); do
    mv "$tmp/all-$f.png" "$tmp/$(printf %03d $n).png"
done
$limit ffmpeg -v error -y -framerate 15 -i "$tmp/%03d.png" -loop 0 -filter_complex \
    "crop=640:264:230:192,split[a][b];[a]palettegen=max_colors=64[p];[b][p]paletteuse=dither=none:diff_mode=rectangle" "$out"
stat -c "%n: %s bytes" "$out"
