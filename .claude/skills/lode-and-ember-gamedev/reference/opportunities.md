# Weak spots and ideas

Checked against the code in December 2026, after 0.1.0. **Check each again before acting; delete what is done.** "Read" means
seen in the code, "measured" means a run, "idea" is a judgement. The last measured table of wins is in `docs/testing.md`.

## Balance

- **The Mother Furnace** is a coin toss for the bot at best (see `docs/testing.md`), mostly fire and touch. It hardly dodges, so
  a person must play her before her numbers move again.
- **Overtime pays well**: six paid shifts bring about 3.4 reward tables. What that does to the building prices is not measured, and in
  one world of tier 1 the enemies of late shifts hardly reached the player (`docs/design/game-design.md` 15).
- **Skitterlings at the first gate** (seen once, up to 18 of them): each bite breaks the 1.5 s jump home, except on the first expedition.
- **A relay gate in the surge** now has to be cranked, in half the time. Whether that makes tier 4 too hard for late players was
  not judged by a person.
- **Picks are frequent** (measured, seeds 121 to 134): level 9 on the first contract, 10 to 15 on later ones, since chains,
  veins, tasks and first kills pay glimmer. Any new source of glimmer needs a look at the strength of the enemies again.

- **Siege acts** (measured for the bot only): five kinds, coats and counterweights together were won about as often as the old
  siege. Whether walking to a weight is fun, and whether nests and balloons read well in a crowd, needs a person.
- **Slagged skitterlings** stop most of the Rivet Gun and the Arc Coil in layer 4. The answers are water, cold and blasts:
  watch whether a player without them finds the fight fair.
- **The loose roof** of the short way in layer 1 is the mildest hazard: a small heap that hurt nobody in play.

- **Choke the Vents** can be done lazily: with the siphon a vent is out in 12 to 24 s, and standing beside it lets water condense
  until it is out in about 75 s (measured in the test yard). Whether twice the pay fits needs a person.
- **The lava in tiers 3 and 4** now comes close: 31 to 360 px in ten flights of the bot, and it caught it twice in the last reference.
  Whether that is a chase or a punishment for shards needs a person. `Tide.DEEP_SPEED` and `Tide.WANTED` are the numbers.
- **The queen's cracks** (`MotherFurnace.WEAR`) come after every vent, also if nobody hurt her: waiting out seven of them may be the lazy way (read).
- **Lights out** darkens the rock near the player by only 5 to 15% (measured in one scene) and still pays a fifth more.
- **The dam**, the old work of layer 4: flying across is easy and pays the same as the careful answer.

## Reading the picture

- Tar Hollows is brown on brown, with loud strata lines on solid rock that compete with creatures. The rims of the creatures solve
  the worst of it; the strata are still loud.
- With an embershard on the back the corner of the screen holds seven lines on the way out (seen, film `rimevault` of the website).
- Death by one's own fire, blast or acid is the main complaint about Noita. The summary names it; the reticle does not show
  how far the own blast reaches (idea).
- Hints linger 4 s after their reason (read, `Hints.LINGER`), so a falling player reads about a gate already out of sight.
  Scenario profiles have no hints done, so a tier 3 scene teaches walking: judge hints on a real first run.
- Rare (brass) and epic (ember) frames look nearly alike; corners and the word help. Let the whole card differ.

## Pace and content

- **Late content comes too late** (measured for the bot, which hurries): rimebacks and magmaws from minute 5, elites
  at minutes 4, 8 and 12, while contracts of the first two tiers end after 3 to 8 minutes. People will be slower; measure
  with a person, or tie elites to progress as well as to time.
- Calm of 30 s and more still happens on the way down. Short ways, old works and landings put decisions there; whether people
  stop for them is not known, for the bot walks past.

## Settings and platforms

- No gamepad (read). libGDX needs an extra library for it, which the rules exclude for now: say so openly, or solve it with
  what LWJGL's GLFW already offers.
- No high-contrast mode; text grows by 1.5, guidelines ask for 2.

## Do not "fix"

- Fuel that never strands, free platforms, the vein guard and cranking look redundant. They are the soft-lock rules.
- Drilling blastspar dry explodes on purpose. Tell it better, do not remove it.
- The bot loses sieges at tier 3 partly because it hardly dodges. A person must judge them before they are weakened.
