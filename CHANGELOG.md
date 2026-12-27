# Changelog

What a player notices, newest first. Write under *Unreleased* as you go; `scripts/release.sh` turns that section into the
next version, and the release page on GitHub shows it.

## Unreleased

- A Relay Gate built after the Deep has woken starts dark, like every other gate, and has to be cranked. Cranking your own
  takes half as long as an old one, so place it early or hold the spot. A relay without power now looks dark.
- Taking a structure back returns half to where it was paid from. The Vault's share goes straight back to the Vault and no
  longer counts towards a quota.
- Build mode at the base counts the ore in the Vault, and says when the Vault pays.
- A new feat no longer covers the keys of build mode.
- With very much loot lying about, new loot stays where it fell instead of joining a pile far away.
- The title shows the version. When the game stops with an error, the note it leaves names version, package, graphics driver
  and contract, but not you, and says where to report it.
- A save that was damaged and set aside is now mentioned on the title, as it always should have been.

## 0.1.0 (2026-12-26)

The first release of Lode & Ember, a pixel-art mining game for Linux on amd64 and arm64.

- A mountain where every cell is simulated: sand slides, water runs, gold melts, coal burns and blastspar explodes.
- Four layers, each with a second face that turns up now and then, and a new mountain every time.
- Four kinds of contract over four tiers: haul ore, fill a crucible, restart boilers, quench the Mother Furnace. Later ones
  may come with a condition.
- A base to build up with the ore you bring home, old gates to jump between the depths and the surface, and a swarm that
  grows by the minute.
- Level-up cards, some of which change how a weapon works, and tools for blasting, burning, flooding and freezing.
- Overtime: ring the bell after the last siege for more shifts and more pay, or lose that pay with your life.
- Side jobs, short tasks, guild commissions and 35 feats, some of them secret.
- A guided first shift, changeable keys, large text, less motion, fewer flashes, captions, outlines and free assists.

Known limits: balance has mostly been tuned with a test player that hardly dodges, so the first tier may be easy and the
Mother Furnace hard.
