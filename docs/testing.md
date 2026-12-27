# Testing the game by playing it

Unit tests say whether rules hold. This says whether the game is any good: play it, look, reason, improve, play again.

## Which tool for what

| Question | Tool |
|---|---|
| Does a rule hold? | JUnit, `scripts/check.sh` |
| Is it too hard, too empty, too short? | `scripts/bench.sh 31 4 "msn.haul 1 0"`: the bot plays whole contracts without a window and reports deaths, damage by cause, kills by kind, enemies in view and the longest calm. Compare the same seeds before and after. A condition may follow: `"msn.haul 1 0 cond.hunted"`. Each line also has the pace: seconds of the first ore, the first kill and every level-up, glimmer picked up of all that fell, and the lowest health. More words: `fit.bolts` puts a fitting on its weapon, `packed` lets the bot load packed magazines when seven or more are in view, `unpacked` takes none along; `StandSiege` knows `packed` too |
| How does a prepared situation look? | `scripts/capture.sh --scenario NAME --screenshot FILE` |
| What happens when I do this? Is it clear, fair, fun? | `scripts/play.py step` |
| Do real keys, mouse, window and graphics card work? Is it fast? | `scripts/play.py live` |
| How does it sound together? | `RunTape` in the client tests: records a run of the bot as WAV, mixed like the game, and lists which sounds take the most room |
| What is a load or a fitting worth? | `GunBench` in the core tests: seconds for a crowd, a lodeback and a rimeback, per weapon: `java -cp core/build/classes/java/main:core/build/classes/java/test io.worxbend.lodeember.core.player.GunBench 2 6 1 rivet` (hazard, worlds, Forge level, weapons) |
| Is it repeatable? Did my change alter an old session? | `scripts/play.py replay` |
| Is the harness itself in order? | `scripts/play.py selftest` |

`play.py` needs only Python and the X11 libraries. It opens a hidden desktop with `sway` and `Xwayland`, drawing on the
real graphics card; without them it falls back to `Xvfb` and software drawing (`--screen soft`). `--screen desktop` shows
the window to a person. Everything runs on 4 cores at low priority (`LODE_LIMIT`), and the game closes itself after 15
minutes without orders. Always `stop` a session you started.

`scripts/readme-picture.sh` makes the moving picture at the top of the README (`docs/images/dig.gif`) from the scenario `readme`, a
prepared cave and a script of keys:
twenty seconds of work for the machine, 7.6 seconds of play, one blast. Look at it before committing it, and keep it below 2.5 MB.

`scripts/site-films.py` records the films of the website (`site/media`) in the real game: a scenario, a seed, orders
and the bot, 300 kB each at most. After a change of the rules the same orders give another film, so watch it to its end.

## Playing

    scripts/play.py -s NAME start --scenario tier1 --seed 3
    scripts/play.py -s NAME step 180 --hold RMB,D --aim 40,20 --sheet 6
    scripts/play.py -s NAME stop

- Pick your own session name: several can run side by side.
- Time stands still between orders. 60 ticks are one second. `--stop LevelUp,PlayerHurt` ends a step early.
- `--aim` is in world px from the player's middle, y down. `--pointer` is in canvas px (480x270) for menus.
- `step 3600 --bot` lets the miner bot play on with the normal keys, on the contract of the running expedition. It ends at the
  summary or any screen it cannot handle. It is clumsy: use it to reach the late parts of a run, not to judge difficulty.
- `--sheet 6` puts six moments of the step on one picture: the way to judge movement, effects and readability.
- `map` prints the surroundings as text: `#` rock, `$` ore, `~` liquid, `!` hot, `:` gas, `,` powder, `E` enemy, `G` gate,
  `o` object. Use it to find the way.
- `state --full` prints everything. Lines starting with `PROBLEM` are always bugs.
- Starting without `--scenario` opens the title. After choosing a contract, `wait PlayScreen` sits out the loading.
- `command` skips the interface. Use it to reach a situation, never to judge whether a player can do something.
- Saves go to the session folder, never to the player's own. `start --keep` keeps them, to test a second start.

`live` runs on the clock with real key and mouse events. `workMs` is what a frame costs, graphics card included; at 60
frames a second it must stay below 16.7. On 4 shared cores at low priority it reads high, so compare before and after under
the same load, and repeat with `LODE_LIMIT=` on an idle machine before drawing conclusions. There is no sound.

Files are in `captures/play/NAME`: `shots/`, `orders.jsonl` (what replay repeats), `game.log`, `desktop.log`.

### Reference

December 2026, ore loads, fittings and packed magazines merged, no aid, seeds 701 to 703, never used before; version 0.2.0 on the same worlds in brackets.
The bot packs magazines, loads ore into crowds and changes guns; it carries no fitting here.

| Contract | Won of 3 | Minutes | Damage taken, all three |
|---|---|---|---|
| first contract | 3 | 2.5 to 2.8 | 24 |
| tier 1 boilers, haul | 3, 3 | 4.1 to 6.6 | 211, 244 |
| tier 2 boilers | 3 (3) | 5.3 to 6.8 (5.3 to 9.9) | 761 (770) |
| tier 2 crucible | 3 (3) | 5.1 to 6.8 (4.4 to 6.3) | 764 (585) |
| tier 2 haul | 3 (2) | 5.8 to 7.2 (3.8 to 13.2) | 520 (1305) |
| tier 3 boilers | 2 (3) | 5.2 to 9.0 (5.4 to 9.2) | 741 (626) |
| tier 3 haul | 3 (3) | 4.4 to 5.2 (4.8 to 5.5) | 507 (650) |
| tier 4 haul | 3 (3) | 9.9 to 12.2 (8.5 to 12.2) | 2201 (1981) |
| queen | 2 (2) | 8.1 to 12.8 (4.6 to 18.8) | 2302 (2073) |

- So the new things do not make the bot stronger or weaker that three seeds could show. Tiers 2 and 3 are above the goal of 60 to 90%, as before.
- Tier 3 haul, seeds 704 to 706, each weapon beside the Rivet Gun, plain and fitted (`MinerBench msn.haul 3 704 1 0 wpn.mortar fit.air_fuse`), 24 runs, all won but one
  with the Raw Nozzle (seed 704). Damage taken by the three, plain / fitted: Scattergun 948 / 770, mortar 1505 / 976, Cinder Sprayer 1038 / 1013 (one of them
  lost early), Arc Coil 900 / 1035. Through Bolts on the Rivet Gun, with the Cryo Lance on the back: plain 844, fitted 734.
- Frame work with `live 6`, 0.2.0 against this one in turn, two runs each: `tier2` median 6.6 and 6.9 against 6.7 and 6.7 ms, p95 8.9 and 9.1 against 9.3 and 8.5;
  `swarm` 7.1 and 7.4 against 7.3 and 7.4, p95 9.7 and 9.5 against 10.1 and 9.7. With real shots, `swarm_loads` plain 7.6 and 8.0, with blastspar 7.5 and 7.0, p95
  10.4 to 11.1; four fittings and the fed sprayer in their scenes 6.4 to 6.9, p95 9.4 to 10.3. Single frames of 14 to 27 ms come in all of them.

The round before:

December 2026, everything of the fifth round merged (slower lava at the heels, vents without a siphon trick, a queen who only cracks when hurt), no
aid, seeds 231 to 234, never used before. Compare with this one.

| Contract | Won | Minutes | Level at the end | Largest causes of damage |
|---|---|---|---|---|
| first contract | 4 of 4 | 2.3 to 3.5 | 7 to 8 | melee, fire; never below 77% health |
| tier 1 boilers | 4 of 4 | 4.5 to 5.4 | 11 to 12 | melee, drowning |
| tier 1 haul | 4 of 4 | 6.4 to 7.1 | 13 to 14 | melee |
| tier 2 boilers | 4 of 4 | 5.7 to 11.7 | 12 to 18 | acid, melee |
| tier 2 crucible | 3 of 4 | 4.6 to 8.5 | 11 to 15 | fire, melee |
| tier 2 haul | 4 of 4 | 5.1 to 9.0 | 13 to 16 | melee, blasts |
| tier 3 boilers | 4 of 4 | 6.2 to 10.9 | 13 to 18 | melee, acid |
| tier 3 haul | 4 of 4 | 7.6 to 11.7 | 14 to 19 | melee, acid |
| tier 4 haul | 3 of 4 | 7.8 to 12.1 | 14 to 19 | fire, melee |
| queen | 3 of 4 | 5.4 to 14.0 | 12 to 21 | fire, melee |

- More seeds of the same code: tier 3 boilers and haul, 235 to 238, 3 of 4 each; tier 2 crucible, 235 to 238, 4 of 4; tier 4 haul 235 to 237
  3 of 3, queen 235 to 237 2 of 3 (one after 22 minutes). All in all tier 2 15 of 16 and tier 3 14 of 16.
- Choke the Vents: tier 2 seeds 235 and 236 2 of 2, tier 3 seeds 235 to 240 4 of 6, tier 4 seeds 235 and 236 2 of 2; 3.1 to 8.2 minutes.
- By hand in `vents`, seed 5: a tunnel into the side of the sump, two seconds of drilling at the grate and out again put a vent out in 25 s for 22 of
  100 health. By hand in `works4`, seed 3: over the lava to the chest unhurt, then the floor of the pool drilled through, and the glimmer came.
- Conditions, seeds 235 and 236: lights out (tier 2 haul), heavy ore, brittle rock and restless (tier 3 haul) 2 of 2 each.
- Frame work with `live 6`, version 0.1.0 against this one in turn on the same four cores, two runs each: `tier2` median 6.2 and 6.4 ms against
  6.8 and 6.5, p95 10.3 and 10.0 against 9.7 and 10.3; `swarm` 6.8 and 7.7 against 6.6 and 6.4, p95 10.0 and 11.2 against 10.4 and 10.5. Single
  frames of 48 to 85 ms come in both.

The round before, seeds 211 to 214 (old works, landings, vents, embershards, new conditions, scouts, mixed waves), wins of 4: first contract 4; tier 1
boilers 4, haul 4; tier 2 boilers 4, crucible 3, haul 4; tier 3 boilers 2, haul 4; tier 4 haul 3, queen 3. About those seeds:

- More seeds of the same code: tier 3 boilers 215 to 220 6 of 6, tier 3 haul 215 to 218 3 of 4, tier 4 haul 215 to 217 2 of 3. All in all
  tier 2 11 of 12 and tier 3 15 of 18.
- Choke the Vents: tier 2 seeds 221 and 222 2 of 2, tier 3 seeds 221 to 226 5 of 6, tier 4 seeds 221 and 222 1 of 2; 4.3 to 9 minutes.
- Conditions, seeds 221 and 222: brittle rock 2 of 2 and lights out 1 of 2 (tier 2 haul), restless 4 of 4 (tier 3 haul and vents).
- Heavy ore, seeds 221 and 222: tier 2 haul 1 of 2, tier 3 haul 2 of 2.
- Two bot runs were lost on the way up with the lava at their heels for minutes (boilers of tier 3 on seed 214 with three shards
  on the back, vents of tier 4 on seed 221): the bot digs its way out at less than the 10 px a second at which the lava always climbed.

After the fair escape (lava 4 px/s close by and 2 at the heels, fast only from 480 px on; the queen cracks only when hurt), the same bot, no aid:

- `SurgeBench`, 14 flights: boilers T3 seed 214, vents T4 seed 221, and seeds 801 to 803 of boilers T3, haul T3, haul T4 and vents T4. Before 4 were
  caught, in all 1024 s under 300 px, 74 s in the median; after 1 caught, 717 s, 42 s. The one (vents T4, seed 802) is the bot, which gives up
  a flight at 40% of its tank and tries the same open shaft for 40 s. Two won with the lava touching their feet (-7 and -35 px).
- `ClimbBench`, 36 climbs of 900 px on foot, nobody fighting, seeds 811 to 814 of tiers 2 to 4: starting tank 8.0 to 33.4 px/s, less the 15% that three
  shards take 9.5 to 28.2, Heavy ore with a full bag 3.9 to 22.6. The two climbs below 8 are the bot in one shaft of tier 2.
- Tier 3, fresh seeds: haul 821 to 828 8 of 8, boilers 821 to 830 7 of 10, haul with Heavy ore 829 and 830 2 of 2. The rules at the lava's heels and
  the queen's cracks changed a little on the way, so not all of these runs had exactly the last numbers.
- Queen with the last rules, seeds 181, 602 and the fresh 904 and 905: 3 of 4, she was dead 9.7, 12.2 and 14.0 minutes after the start of the run,
  most of which is gathering ore: the fights that were looked at took 3 (602) and 5 minutes (181). Seed 904 was lost after 4.6 minutes, before the
  surge. Seeds 901 to 903, shortly before: 3 of 3.
- `SurgeBench` on seeds 951 to 953, never used before (boilers T3, haul T3, vents T4): 7 of 9 flights reached the siege, 18 to 65 s under 300 px, 42 s in the
  median. Boilers 951 died of the swarm with the lava never nearer than 122 px. Haul 951 was caught: the bot paced for 50 s in a hall whose way up,
  100 px higher to the right, is open. On queen T4 seed 951 the bot had not reached the queen after 22 minutes: it stood in layers 2 and 3
  with a half full bag. On the merged code the same seed is won after 16.2 minutes; again
  the bot paced a hall at the top of layer 3 for three minutes, fighting, and then went on.
- A vent in the test yard: with the siphon 8 s before, now 67 s, no quicker than standing beside it.
- Haul T3 seed 714, a bot lost for 21 minutes: it stood 200 px from a gate that had power, on ground that had been blown away around the gate's
  plinth. The rim beside it is level with the gate and the floor 160 px below, less than a tank lifts: no trap for a person, who can also place a platform or
  hold H. The bot now recalls after 100 s on the way to the bank.

Frame work with `live 6`, version 0.1.0 against this one in turn on the same four cores, three runs each: `tier2` median 6.2 to 6.6 ms
against 6.3 to 7.4, p95 7.8 to 11.3 against 7.9 to 11.5; `swarm` 7.0 to 7.7 against 6.8 to 8.0, p95 8.0 to 11.1 against 8.8 to 13.7. The new places
(`works2`, `works4`, `landing4`): median 6.8 to 7.2, p95 9.5 to 11.3.

The round before, seeds 181 to 184 (counterweights, siege acts, short ways, coats, pair cards), wins of 4: first contract 4; tier 1 boilers 4,
haul 4; tier 2 boilers 3, crucible 4, haul 4; tier 3 boilers 4, haul 4; tier 4 haul 4, queen 2. About those seeds:

- These worlds are mild: version 0.1.0 on the same seeds won 20 of 20 in tiers 2 and 3, tier 4 haul 4 of 4, queen 2 of 4. Every
  seed is another mountain since the short ways, so the same number is not the same world.
- More seeds of the same code. Tiers 2 and 3, seeds 185 to 188: 15 of 16; seeds 141 to 144: 18 of 20 (the round before: 16 of
  20). All in all tier 2 29 of 32 and tier 3 23 of 24: above the goal of 60 to 90%, as before. A person should say whether tier 3 is soft.
- The queen was run again after rivets stopped adding up on her, and the table shows that: seeds 181 to 186 4 of 6, seeds 191 to
  194 3 of 4. With them it was 5 of 6 on the first six.
- Conditions and other contracts, seeds 185 and 186: flooded (hauls of tiers 2, 3 and 4), hunted and broken network (tier 2), gassy
  (tier 1), crucible of tiers 3 and 4, boilers of tier 4: 2 of 2 each.

Frame work with `live 8`, version 0.1.0 against this one, two runs each on the same four cores: medians 6 to 8 ms and p95 8 to 9.5 ms
in `tier2`, `swarm` and `siege` for both; no measurable difference.

Ore loads: the bot now loads spare ore against a crowd and changes guns while one reloads or does not reach. No aid; the code before
(64f71c3) in brackets. All 72 runs were won, before and after:

| Contract, seeds | Won | Damage taken, sum | Minutes, sum | Loaded magazines |
|---|---|---|---|---|
| first, tier 1, 201 to 204 and 1201 to 1204 | 8 of 8 (8 of 8), the same runs | 58 (58) | 22 (22) | none: no loads there |
| haul, tier 2, 201 to 204 | 4 of 4 (4 of 4) | 430 (549) | 19.8 (22.9) | 2 gold |
| haul, tier 2, 1201 to 1204, fresh | 4 of 4 (4 of 4) | 606 (732) | 24.4 (27.8) | none |
| haul, tier 3, 201 to 204 | 4 of 4 (4 of 4) | 815 (815) | 29.4 (29.4) | 1 coal |
| haul, tier 3, 1201 to 1204, fresh | 4 of 4 (4 of 4) | 757 (757) | 25.5 (25.5) | none |

- Seeds 1101 to 1104 served for tuning: tier 2 611 (655) with 3 gold, tier 3 833 (908) with 2 gold. A first version changed guns without
  looking at the reach and took more damage in tier 2 (1455 against 1204 over eight seeds): it stood there with a Scattergun.
- The bot loaded 8 magazines in 24 hauls. It says that loads break nothing, not what they are worth: for that there is `GunBench`.
  What little changed in tier 2 comes mostly from changing guns.
- `swarm_loads` is the scene for the clock, a Scattergun and 60 enemies: `step 2 --hold C:1`, `step 100`, then `live 8 --real "LMB+ wait:3.4 C"`,
  and the same without C. Four pairs in turn, other programs keeping the four cores at a load of 13 to 16: median plain 12.3 to 17.4 ms,
  Burst 9.4 to 15.0; p95 plain 21.9 to 29.8, Burst 21.7 to 26.8. Three more pairs at a load of 6 to 8, in order:
  median plain 7.6, 19.4, 10.1, Burst 7.7, 8.2, 9.0; p95 plain 11.8, 45.5, 21.9, Burst 12.4, 15.5, 17.0. Burst costs no more than plain, and
  the quietest pair stays below 16 ms; the rest says how busy the machine was. `live` does not run the script of a scene, and a first contract has no loads.
- `loads_rivet_gun`, `loads_mortar` and so on put every weapon before a crowd with ore and two packed magazines.

After scouts, mixed waves and faster lulls (tiers 2 and 3), the bot, no aid, the code before in brackets. Few runs, on a crowded machine:

- Tier 3 haul, seeds 641 to 644 (fresh): 4 of 4 (4 of 4); damage taken 70, 146, 275, 286 (47, 159, 284, 280), 131, 121, 166 and 112
  kills (107, 134, 158, 96). So the pressure hardly rose for the bot: it digs for two to three minutes, which is one or two waves.
- Tier 3 boilers, seeds 641 and 643: 1 of 2 (2 of 2). Tier 2 haul, seeds 601 to 604, before lulls got faster: 3 of 4 (4 of 4).
- The code before, seeds 601 to 606: first contract 6 of 6; tier 2 haul, boilers and crucible 18 of 18; tier 3 haul 6 of 6, boilers 4
  of 6. Seeds 641 to 644: tier 2 haul 4 of 4. Whether tier 3 is soft for a person is still open.

- The final rules on seeds 711 to 716, never used before, the code before in brackets:

  | Contract | Won | Damage taken, median | Kills before the siege, median |
  |---|---|---|---|
  | first, tier 1 | 6 of 6 (6 of 6), the same runs to the number | 18 (18) | 28 (28) |
  | haul, tier 2 | 6 of 6 (6 of 6) | 152 (136) | 91 (82) |
  | haul, tier 3 | 5 of 6 (6 of 6) | 88 (101) | 78 (53) |
  | haul, tier 4 | 5 of 6 (5 of 6) | 385 (359) | 144 (186) |

  The one loss in tier 3 (seed 714) is a bot that was still down there after 21 minutes, not one that was overrun early.

- Queen, seed 602: won after 13.6 minutes (11.8), dead 50 seconds after she woke. Seed 181: she woke at 5.7 and was dead at 10.6;
  the bot was away for two and a half minutes of that, 400 px off, where she mends (from 74 to 88%). Half the run is the bot
  gathering ore before it dares. With cracks of 7 points and full mending, seeds 181, 183 and 184 took 17.0, 12.7 and 15.0
  minutes, and 182 was cut off after a quarter of an hour of computing.

### Lessons from the bench

- When steps run without drawing, whatever is timed in `draw` stands still: a plate that hung at the edge of every picture
  was only ever drawn in its first frame. Count time in `tick`.

- Judge on worlds that were not used for tuning. Seeds 31 to 34 gave 4 of 4 while fresh ones gave 2 of 6.
- Look at the end of failed runs (sixth argument of `MinerBench`) before changing numbers. The wall in tier 2 was acid that
  could not drain from the bedrock of the base, not the enemies.
- After the first-minute package, seeds 921 to 924 (not used for tuning), the build before it (9eba2c6) in brackets. First contract, seconds of the
  first card 9 to 12 (13 to 21), first kill 19 to 35 (38 to 47), second card 20 to 29 (53 to 86); wins 4 (4). Hauls: tier 2 4 (3),
  tier 3 3 (4), tier 4 4 (2). In tier 1 the bot is never below 82% health there: that tier is soft for whoever knows the game.
- In a unit test ore and kills can bring a level, and a run with open cards stands still: `Cave` and `Stage` skip the cards.
- After themed waves, the siege in three acts, overclocks and commissions, seeds 101 to 104, old game in brackets: first
  contract 4 (3); tier 1 boilers 4 (4), haul 3 (4); tier 2 boilers 3 (2), crucible 4 (4), haul 3 (4); tier 3 boilers 3 (2),
  haul 2 (2); tier 4 haul 1 (1), queen 0 (0). In all 27 of 40 against 26.
- Every condition, seeds 101 to 103, tier 2 haul (gassy: tier 1; broken network: tiers 2 and 3): 21 of 21. This shows that
  none locks a run, not that they are balanced.
- After chains, cleared veins, tasks, feats, changed layers, overtime and the Glutton, seeds 121 to 124, no aid: every
  contract of tiers 1 to 3 won 4 of 4 except haul 3 (3 of 4), tier 4 haul 4, queen 2. That is 27 of 28 below tier 4, so
  health and damage of tiers 2 to 4 went up (`Swarm.TIER_HEALTH`, `TIER_DAMAGE`). Afterwards on fresh seeds 131 to 134:
  tier 2 boilers 2, crucible 3, haul 4; tier 3 boilers 2, haul 3; tier 4 haul 4. The queen was not run again.
- The late game (queen 4800 health, vents 7 s every 22 s, half a swarm around her; themes in every wave from tier 2; acid that
  dries sooner), no aid. Queen, seeds 161 to 166: 3 of 6, she died in 4, 4 to 12 minutes; the rules before it with
  the same bot 2 of 6, 7 to 29 minutes. Most damage is still fire and touch. Tier 2 boilers 3 of 3 and tier 3 haul 3 of 3
  (seeds 161 to 163, 5 to 10 minutes); acid was still 40 to 60% of the little damage in those boilers (about 150 a run).
- Look at the world before blaming the numbers. Queen runs of 25 to 30 minutes were the bot, waiting 110 px away with rock in
  between while she healed, and the queen, held by a splinter of obsidian. With only the numbers changed seeds 161 to 163
  gave 0 of 3 after 23 to 26 minutes; with both mended 2 of 3 after 9 to 12. Queen results from before are not comparable.
- `ClimbBench` (test sources; arguments: tier, first seed, seeds, share of the tank taken away, condition) measures a steady climb on foot without enemies:
  the lava must be slower than that.
- `SurgeBench` (test sources; arguments: contract, tier, first seed, seeds) prints how near the tide came in the flight and the embershards the bot
  took; `ShardSweep` (first seed, seeds, tier) wakes the Deep at every gate of a layer and prints where they open and what the search costs.
- A bot run that never ends is usually the bot out of the besieged base, where the charge stands still, or a hand of
  cards nobody takes. `Miner.pickCards` hears every hand; use it for every new scripted run.
- `StandSiege` (test sources; arguments: tier, first seed, seeds) starts at the siege a bot has reached and plays it three ways:
  STILL never leaves the Ascender, WEIGHTS only walks to the stuck counterweights, BOT is the miner. Seeds 401 to 403, tiers
  1 to 3 (tier 2 of 402 dies on the way there): without counterweights every held siege took 75 s. With them STILL needed 129 to 146 s or fell (once), WEIGHTS
  73 to 76 s and BOT 73 to 76 s. None of the three aims or dodges like a person, so the numbers show time, not danger.
- The reference of the second round, seeds 141 to 144, wins of 4: first contract 4; tier 1 boilers 4, haul 4; tier 2 boilers 2, crucible
  4, haul 4; tier 3 boilers 3, haul 3; tier 4 haul 3, queen 0. The queen on seeds 161 to 166 and 171 to 173: 5 of 9.
- An older reference, December 2026, seeds 81 to 84 (not used for tuning), no aid, wins of 4: first contract 4; tier 1 boilers 3,
  haul 2; tier 2 boilers 4, crucible 4, haul 3; tier 3 boilers 3, haul 2; tier 4 haul 1, queen 0. The bot hardly dodges,
  wades through fire and stands inside the queen, so tier 4 needs a judgement by a person. Four worlds are few: a
  difference of one win means nothing.

## The improvement loop

1. **Ask one question**, for example: can a new player find the first ore vein within a minute?
2. **Play it** through the normal keys, at least three seeds. Write down ticks, health, loot, and what you saw.
3. **Judge** pictures and numbers against game-design.md and `docs/design/mock-scene.png`:
   - Can I tell player, enemies, loot, danger and way out apart within a second?
   - Did my action have a visible effect at once?
   - When I got hurt, could I see why, and could I have avoided it?
   - Is there always a next goal, and a real choice?
   - Was there a stretch of more than 20 seconds with nothing to decide?
4. **Name the cause** before changing anything, and change one thing.
5. **Repeat the same session** (`replay` for refactorings, the same steps by hand for changes in play) and compare.
6. Keep the change only if the numbers or pictures got better. Turn every bug into a unit test or scenario.

State plainly what a picture cannot tell: how it feels in the hand, and how it sounds, needs a person.

## Orders on the socket

`--control SOCKET` makes the game read one JSON object per line and answer with one line: `state`, `map` (columns, rows,
step), `step` (ticks, hold, aim, pointer, wheel, stop, every, prefix), `wait` (screen, seconds), `shot` (path), `command`
(name, args), `live` (seconds), `quit`. The socket is a private file; nothing listens on the network, and a normal start
has none of this. Code: `desktop` classes `ControlApp`, `ControlServer`, `Orders`, `Inspector`.

A new screen that plays a run overrides `Screen.run`, `worldLeft` and `worldTop`, and passes drained events to
`Navigator.report`.
