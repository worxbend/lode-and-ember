# Lode & Ember: Game Design

Status: the rules as they are on `main`. Everything here is built. Numbers are tuned by play and by the bot; where one was measured, the text says how. Ids are stable and must not be renamed once used in a save file.

**Pitch.** You are a lone prospector with a jetpack, a drill and a base on the surface of a mountain that wants to burn. Every pixel is material. Dig down, exploit how each ore reacts, wire up teleporters, carry the loot home, build the base up, and get out before the Deep floods.

## 0. Conventions

- 1 cell = 1 px. Distances in px, time in seconds, speeds in px/s. Tick is 60 Hz. World is 2048 x 6144; **y grows downward** in this document, y = 0 is the top of the sky.
- **Dig energy (E)**: every solid cell has a cost in E. Tools and hits spend E, nearest cells first. There are no tool-tier locks: a weak drill is slow, never blocked. Only bedrock never gives way; it answers with sparks, a dull clang and, at most every 12 s, words.
- **Units**: 16 ore cells = 1 unit of resource. Remainders accumulate per resource, so no ore is lost to rounding.
- Percent bonuses of the same stat add together, then multiply the base value.
- "Biome tier" T1 to T4 is the depth layer, top to bottom.
- Resource abbreviations: Fe iron, Co coal, Au gold, Bs blastspar, Rg rimeglass, Em ember, Hs heartstone.

## 1. Loops

| Loop | What the player does | What drives it |
|---|---|---|
| **30 seconds** | Spot a glint, dig or fly to it, decide *how* to take it (drill, soak, melt, blast), fight what the noise brought, sweep up nuggets and glimmer | Material reactions; the bag filling; the swarm horn |
| **10 minutes** (one expedition; the test bot, which goes straight for the goal, wins in 4 to 12) | Pick a contract, descend, power a gate, fill the bag, hop home, bank and upgrade, go deeper, finish the objective, outrun the ember tide, hold the pad | "One more vein" against a rising threat clock and an unbanked bag |
| **10 hours** (about 40 expeditions) | Raise the Hearth from 1 to 5, open deeper contracts, unlock 6 weapons, 4 tools and 6 structures, kill the Mother Furnace, then climb Hazard levels | Each base level needs ore from a deeper biome, and each deeper biome is more reactive |

### What makes it distinct

1. **Every ore is a small physics puzzle with a greedy answer.** The safe method always works; the clever method is faster or pays more; the careless one costs you the ore or your skin (section 4).
2. **The builder pays off inside the run.** Structures are placed into a live simulation: a bulwark dams lava, a smelter pours gold into a pit you dug, a bore rig works while you fight.
3. **The base is a place, not a menu.** It stands on the surface of every new world, visibly grows, and is where the final siege happens.
4. **The end is a disaster you trigger yourself.** Finishing the objective wakes the Deep. You choose when, with how much in the bag, and how close to a gate.

## 2. Player

### 2.1 Movement

| Stat | Value | Note |
|---|---|---|
| Hitbox | 8 x 16 | sprite about 12 x 18 |
| Walk speed | 92 | |
| Ground accel / decel | 900 / 1100 px/s2 | about 0.1 s to full speed |
| Air accel | 600 px/s2 | full steering in air |
| Gravity / max fall | 520 px/s2 / 280 | no fall damage, ever |
| Jump velocity | 165 | about 26 px high, 0.32 s to apex; releasing early halves upward speed |
| Coyote time / jump buffer | 0.10 / 0.10 | |
| Auto step | up 4, down 4 | rubble must never snag the player |
| Jetpack thrust | 860 px/s2 (net 340 upward) | starts when Space is held in air, after jump apex or on a second press |
| Jetpack max rise | 125 | |
| Jetpack fuel | 1.6 s | a full tank climbs about 190 px |
| Fuel regen | starts 0.25 s after release; 1.6 s of fuel per s on ground, 0.35 in air | never zero, so no pit is a trap |
| In liquid | gravity x0.35, max speed x0.6, jetpack works | |
| Recoil | none on movement, except `wpn.scattergun` and `wpn.mortar` | |

Feel rules: input acts on the next tick; loose powder up to 6 px deep is walked through and pushed aside; if the hitbox ends up inside solids the player is moved to the nearest free spot within 12 px, otherwise the overlapping cells are removed (no damage, no yield; bedrock and built metal excepted, where the player is moved to the last free position).

### 2.2 Vitals and senses

| Stat | Value |
|---|---|
| Health | 100. Second wind: after 4 s without damage it comes back at 4 per second, up to half of the maximum |
| Worst blast | one explosion takes at most 30% of maximum health |
| Hurt invulnerability | 0.75 s against hits; damage from materials ignores it |
| Air | 8 s with the head cell in liquid, powder, smoke or methane, then 8 damage/s; refills in 1.5 s |
| Pickup radius | 28 for nuggets, twice that for glimmer; in the siege glimmer comes from 400 px |
| Headlamp | radius 130 full light, fades out by 200; explored cells stay dimly visible |
| Bag | 100 units (all resources weigh 1, except Em 2 and Hs 0) |
| Healing | base (section 9), glow-cap plants (+20 each, 14 placed per biome), upgrades |

### 2.3 Status effects

| Id | Cause | Effect | Ends |
|---|---|---|---|
| `fx.burning` | fire, lava, ember | 6 damage/s, ignites flammable cells touched | 3 s, or at once in water; the player takes 60% of it (45% of the doubled rate while oiled), and after 3 s without a break only 40% of that: a fire on the player burns down |
| `fx.oiled` | touching oil | burning lasts and hurts x2 | 8 s, or water |
| `fx.wet` | water | fire immunity for 1 s; arc damage taken and dealt x1.5 | 5 s |
| `fx.chilled` | cryo, rimeglass burst, cold water in T3 | speed -35%, fuel regen -50% | 3 s, or near fire |
| `fx.corroded` | acid | 10 damage/s while touching; the player takes 40% of it | 0.5 s after contact |
| `fx.frozen` | enemies only, chilled for 2 s in total | cannot act, takes x1.5 damage | 2 s |

Effects apply to player and enemies alike unless stated.

### 2.4 Controls

A/D walk, Space jump and jetpack, S drop through platforms, mouse aim, LMB fire, RMB drill, wheel, Q or 1/2 swap weapon, R reload, C load ore (11.1), F use utility (`tool.satchel` or `tool.siphon`), G swap utility, B build mode (T rotates), E interact, Tab map, H (hold) emergency recall, Esc pause. All are rebindable. The simulation pauses in every menu, in level-up choice and while a base building panel is open.

## 3. Materials

Each entry is behaviour the simulation must provide. The technical design owns representation and tick rates.

| Id | Phase | Dig E | Behaviour that matters |
|---|---|---|---|
| `mat.air` | empty | 0 | |
| `mat.loam` | solid | 1 | soft; skitterlings chew it |
| `mat.clay` | solid | 1.5 | water-tight |
| `mat.sand` | powder | 0.5 | falls, buries, smothers fire; lava turns touching sand into `mat.quartz` slowly |
| `mat.gravel` | powder | 0.8 | rubble from broken stone (30% of broken stone, basalt cells) |
| `mat.stone` | solid | 3 | |
| `mat.sandstone` | solid | 2 | crumbles to sand when blasted |
| `mat.basalt` | solid | 5 | what lava becomes when cooled |
| `mat.quartz` | solid | 6 | hosts gold; immune to heat |
| `mat.obsidian` | solid | 9 | lava quenched by cryo; immune to acid |
| `mat.root` | solid | 2 | flammable, burns 3 s per cell |
| `mat.moss` | solid | 0.5 | flammable, burns 0.5 s: a fuse |
| `mat.snow` | powder | 0.3 | melts to water |
| `mat.ice` | solid | 1.5 | melts to water near heat; low friction (decel x0.25) |
| `mat.ash` | powder | 0.2 | burnt remains; light |
| `mat.water` | liquid | - | douses fire; meets lava: basalt + steam; conducts arc |
| `mat.oil` | liquid | - | floats on water; burns 2 s per cell and spreads fast |
| `mat.acid` | liquid | - | eats solids except obsidian, quartz, bedrock and built metal; 1 acid cell removes about 2 cells; dries up within seconds on bedrock and built metal |
| `mat.lava` | liquid | - | slow; ignites, melts ice and gold; 40 damage/s on contact, 24 to the player |
| `mat.cryo` | liquid | - | freezes water to ice and lava to obsidian; boils off in 6 s |
| `mat.molten_gold` | liquid | - | flows at half water speed; 20 damage/s; sets to `mat.gold` after 12 s away from heat |
| `mat.ichor` | liquid | - | enemy blood; harmless, stains, dries in 20 s |
| `mat.steam` | gas | - | rises; condenses to water at ceilings; 4 damage/s |
| `mat.smoke` | gas | - | rises, chokes, fades in 6 s |
| `mat.methane` | gas | - | rises, pools under ceilings, explodes on any flame or arc |
| `mat.fire` | energy | - | needs fuel or lives 0.5 s |
| `mat.iron` | ore | 6 | conducts arc along the whole vein |
| `mat.coal` | ore | 4 | see section 4 |
| `mat.gold` | ore | 8 | see section 4 |
| `mat.blastspar` | ore | 4 | see section 4 |
| `mat.rimeglass` | ore | 5 | see section 4 |
| `mat.ember` | ore | 12 | see section 4 |
| `mat.ember_quenched` | ore | 6 | ember touched by water or cryo; stays quenched |
| `mat.built_metal` | solid | 12 | player structures, crucible, boilers; enemies can damage it |
| `mat.platform` | solid | 1 | cells of `str.platform`; one-way floor |
| `mat.bedrock` | solid | never | world border (16 px sides, y of 6000 and more), gate plinths, base foundations |

**Explosions** have a radius and power in E per cell at the centre, falling linearly to 20% at the edge; damage falls the same way. They ignite flammables in the outer third.

## 4. Ores: the core puzzle

Yield is the share of the vein's units recovered as nuggets. Nuggets are entities: they fall, float on liquids, are immune to fire, and never despawn. With 400 lumps lying about, new loot joins a lump of its kind within 60 px, or else the two closest of a kind become one.

| Ore | Safe method | Greedy method | Careless result |
|---|---|---|---|
| `mat.iron` | drill, 100% | fire `wpn.arc_coil` into a vein: everything touching that vein is shocked | none; the teaching ore |
| `mat.coal` | drill, 100% | light it on purpose: a vein burns for 20 to 40 s, spreading, and is a free furnace that melts nearby gold and ice | burnt cells yield 0% and fill the tunnel with smoke |
| `mat.gold` in `mat.quartz` | drill through quartz, 100%, slow | melt it (smelter, burning coal, lava, flamer), let it run into a pit, siphon it: **200%**. The clever way must pay: at 150% it was hardly worth the smelter | molten gold leaks down cracks, burns you, sets elsewhere (recoverable) |
| `mat.blastspar` | soak with water first: inert for 10 s, then drill, 100% | light one edge from afar: the vein chain-detonates, opens a cavern and kills the swarm, 35% | dry drilling heats it: 1.2 s of continuous drilling starts a 0.6 s fizz, then it blows. Pulsing the drill is the skilled dry method |
| `mat.rimeglass` | drill, 100%; each 16 cells broken release a cold burst (radius 10) that chills you and freezes liquids | blast it: it shatters cleanly, **100%** instantly, and the cold bridges a whole lava lake | any fire or lava turns it to water: 0% |
| `mat.ember` | quench with water or cryo, then drill, 100% | break the wall of a lake above it and let physics do the quenching for the whole vein | dry drilling yields 40%, and every 8 cells spill 4 lava cells |

Blastspar explosion: radius = min(40, 4 + 1.2 x sqrt(connected cells)), 90 damage at the centre, 30 E per cell. Any other ore hit by an explosion yields 50%. Ore destroyed by enemies or by the ember tide yields 0%.

These also interlock across depths: T2 blastspar opens T3 quartz, T3 rimeglass and water quench T4 ember. Liquids can be carried down by siphon.

## 5. World and biomes

| Tier | Id | y range | Host rock | Look |
|---|---|---|---|---|
| - | `biome.surface` | 0 to 448 | loam, stone | dusk sky, pines, the base at x = 1024 on ground level y = 384, the shaft mouth beside it at x = 1290 |
| T1 | `biome.rootloam` | 448 to 1600 | loam, clay, stone | warm brown, hanging roots, glow caps |
| T2 | `biome.tar_hollows` | 1600 to 3000 | sandstone, stone, sand | ochre and black, dripping oil, dead machinery |
| T3 | `biome.rimevault` | 3000 to 4400 | ice, stone, quartz | blue-white, huge halls, still lakes |
| T4 | `biome.emberdeep` | 4400 to 6000 | basalt, obsidian | black and orange, lava falls, embers in the air |

| Tier | Open cave share | Hazards | Veins (count x mean cells) |
|---|---|---|---|
| T1 | 30% | shallow water, small methane pockets under ceilings, sand falls, burning roots | iron 26 x 420, coal 20 x 520 |
| T2 | 34% | oil pools, large methane domes, acid seeps, collapsing sand | iron 18 x 420, coal 10 x 520, blastspar 18 x 360, gold 16 x 300 |
| T3 | 42% | chilling water, slick ice, icicles that fall when shot or shaken (15 damage), deep drops | iron 16 x 420, gold 14 x 300, blastspar 8 x 360, rimeglass 20 x 400 |
| T4 | 36% | lava lakes and falls, ambient fire, ember veins that ignite the player on touch | iron 14 x 420, gold 14 x 300, ember 20 x 320 |

**Changed layers.** A layer is not always its usual self. Drawn from the seed of the contract alone (`Variants.of`), so the contract card, the map and the loading world agree: the contract's own layer is changed with 70%, every other with 50%, and none on the first expedition. Depths, rooms, ore, gates and enemies stay the same.

| Tier | Changed layer | Rock | Pools and the rest | Look |
|---|---|---|---|---|
| T1 | Dust Galleries | sandstone and stone, about 17% loose sand and gravel behind a 3 px crust, 40 px off the route and away from rooms; no roots | as usual | pale ochre |
| T2 | Blackdamp Works | mostly stone | 11 oil and 11 gas pools (7 and 5), water in place of acid, up to 7 more coal veins | grey-green |
| T3 | Drowned Halls | stone with more quartz, no ice but in the landing and the foundry, no falling icicles | 28 scattered waters (14) | deep teal |
| T4 | Glass Deep | obsidian from noise 0.35 (0.52): nearly twice as much | 11 scattered lavas (22), 10 small waters | violet black |

The first step into a changed layer says what it is.

**Two ways down.** Below its first gate the main route of every layer swings far out and back. A short way goes straight on, at least a fifth
shorter (on average about a third), through a hall of 200 x 100 px with the danger of the layer. It is open and at rest; whoever knows it passes without a scratch.

| Layer | In the hall | Set off by | Then |
|---|---|---|---|
| T1 | a hopper of about 1000 loose sand cells over 3 px of earth | a shot or the drill at the ceiling | sand runs out until a heap closes the hole; the wider the hole, the higher the heap in the way |
| T2 | a trough of oil 110 px long under a dome of methane, two wooden gutters with oil between them | any spark in the gas, any fire on the oil | flash, burning gutters, 8 s of fire in the trough; burnt out it is safe |
| T3 | a basin of water, the ceiling reaches 12 px below its surface | - | a dive of about 2 s, chilled in this layer |
| T4 | a pit of lava 120 px wide with a rock in its middle | - | one flight, or two hops |

- The changed layers keep the danger of their tier: loose roof, gas, water and lava are what they are about. With `cond.flooded` the short way of the contract's layer is
  under water, whichever layer that is.
- One vein of the layer's best ore (iron, gold, rimeglass, ember) stands beside the way on either side of the hall, out of the layer's usual count.
- A post with a picture (falling grains, flame, drop, bubbling waves) stands at both ends, and what has been seen of the way is a dashed line on the map in the same colour.
- On the first expedition T1 has no short way.
- None of the guarantees below may use a short way: the checks see its hall as solid rock. Enemies use both; what cannot cross takes the main route.

**Old Works.** One puzzle room of 200 x 114 px in each layer holds both halves of an ore puzzle. Its door is 32 px or more beside the main route
(farther only where the rock is full), on a straight level way, with a lamp and a picture inside the door and a ledge to look from. At rest until somebody touches it, the same in
changed layers. Not in T1 of the first expedition.

| Layer | Room | Safe answer | Greedy answer |
|---|---|---|---|
| T1 | Sunken Store: a chest under 28 px of water over a clay floor, an empty sump below that holds it all | cut the clay, the store runs dry | dive for the chest |
| T2 | Powder Magazine: about 330 gold in 700 blastspar at the bottom of a pit, a clay tank of 1000 water over it | cut the tank from the edge of the pit, then drill the wet spar | light it from the ledge: the blast tears the gold out, at half its yield |
| T3 | Frozen Foundry: about 450 gold on 640 coal, 500 water behind a wall of ice | drill the gold, 100% | light the coal where the seam comes up in front: it melts more than half of the gold for a siphon (200%); once the ice gives way the water sets the rest |
| T4 | The Dam: a chest on an island in 1500 lava, a closed pocket of 1500 water in the ceiling | cut the ceiling over the ledge: a crust of basalt to walk on, the chest and the glimmer | fly across for the chest alone; the glimmer waits until the lava is cold |

- The chests offer the same three things as a cache. The first solve pays 6 + 2 x tier glimmer, once per room. Solved is an opened chest (in the Dam with a crust on two fifths of its lava, before or after), or gold in and around the pit down to 30%
  while the player is within 220 px, whatever did it.
- The gold and blastspar are extra veins on top of the usual count and count as supply for a contract.

**Landings.** The main route enters T2, T3 and T4 through a hall of 260 x 110 px whose floor is 124 px below the border: in through the ceiling at one end, out through
the broken floor at the other. A great wheel on chains, a bell of ice between quartz needles, or a face with lava in its eyes hangs over it. A lectern stands in the middle. E opens it, nothing opens by itself, and
leaving without a choice keeps it. It tells one of three things about its layer, once:

- *Old finds*: the nearest shut cache and the shrine.
- *Rich veins*: the three largest veins of the contract's ore, or of the layer's cache ore if the contract's is not found there.
- *Second gate*: it counts as found and is half cranked.

What it told stands on the map until the player comes within 60 px; the nearest has a small arrow while there is no other find to point at. Reading makes 8 points of noise.
A page with nothing new (every cache and shrine used, the veins gone, the gate cranked, awake or drowned) says so and leaves the choice open.

Generation guarantees (checked by tests over many seeds):

- One open main route from the shaft mouth (x = 1290, 26 px wide, just outside the base) to the bottom of T4, at least 20 px wide, never blocked by liquid deeper than 60 px in T1 to T3. In T4 it may cross lava but always with a dry line reachable by a full jetpack tank.
- Within 250 px of the shaft mouth: one iron and one coal vein.
- Each biome boundary is a 40 px band of mixed rock, not a wall. Nothing needs unlocking to go deeper.
- Each of T1 to T3 holds at least two lakes of 1500 or more cells; T4 holds two sealed water pockets of 1200 cells near its top.
- Points of interest: 3 per biome of `poi.cache` and 1 of `poi.shrine`.
  - **Cache**: a chest that gives one of three things, the player's choice: the best ore of the layer (45 Fe, 30 Au, 30 Rg, 20 Em by tier), one card choice, or full health and 25 glimmer. Opening it makes 8 points of noise. Going away without choosing leaves it shut.
  - **Shrine**: one free choice among three cards that are rare or better. It does nothing while a living `enm.lodeback` is within 100 px, so its guardian has to be killed or led away. Where no guardian found room, it is free.

## 6. Resources and economy

| Id | Name | Found in | Main use |
|---|---|---|---|
| `res.iron` | Iron | all | everything; in-run structures |
| `res.coal` | Coal | T1, T2 | early base; gate fuel; smelters |
| `res.gold` | Gold | T2, T3, T4 | all level 3+ upgrades |
| `res.blastspar` | Blastspar | T2, T3 | level 3 to 4, explosives |
| `res.rimeglass` | Rimeglass | T3 | level 4 to 5 |
| `res.ember` | Ember | T4 | level 5 |
| `res.heartstone` | Heartstone | boss | Hearth level 5 |
| `res.seal` | Guild Seal | completed contracts | **threshold, never spent**: gates Hearth levels |
| `res.glimmer` | Glimmer | kills, mining | in-run XP only |

**Carried or banked.** Mined loot goes to the bag. Stepping on the Vault pad banks the whole bag instantly and writes the save. Banked loot is safe whatever happens next. Base costs are paid from the bank; in-run structures and gate fuel are paid from the bag, then from the bank only while at the base; build mode counts both. A full bag leaves nuggets on the ground.

**Expected net income of a typical completed expedition**, contract reward included, structures already deducted:

| Contract tier | Fe | Co | Au | Bs | Rg | Em |
|---|---|---|---|---|---|---|
| T1 | 190 | 100 | 0 | 0 | 0 | 0 |
| T2 | 170 | 60 | 60 | 45 | 0 | 0 |
| T3 | 180 | 30 | 90 | 35 | 75 | 0 |
| T4 | 190 | 20 | 100 | 20 | 50 | 65 |

Counted around the bot later (hazard 1, two or three seeds each, all won, everything that enters the Vault): it brings home far more iron and coal than this table says. Hauls: T1 620 to 700 Fe, 168 to 205 Co; T2 340 to 430 Fe, 142 to 186 Co; T3 390 to 531 Fe, 160 to 221 Co; T4 515 to 689 Fe, 190 to 230 Co. Boilers and crucible of T1 and T2 240 to 282 Fe, 91 to 131 Co. Gold, blastspar and rimeglass are the brakes, so new prices should be iron and coal first.

A failed run is assumed to bank half of this. At a 75% success rate, the pacing target is: Hearth 2 after 2 to 4 runs, Hearth 3 after 7 to 11, Hearth 4 after 17 to 20, Hearth 5 after 28 to 32, everything bought by about 40. (Checked with a simple purchase simulation against the cost tables below; the income table itself is an estimate until playtests replace it.)

## 7. Contracts (missions)

The board at the Hearth shows 3 contracts, rerolled after every expedition. Highest tier offered = Hearth level (maximum 4). One of the three is always at the highest tier and at least one is `msn.haul`. Every contract gives its resource reward and **Seals: T1 1, T2 1, T3 2, T4 2, boss 3**, plus 1 per Hazard level above 1.

| Id | Name | Objective | Tiers | Typical time |
|---|---|---|---|---|
| `msn.haul` | Ore Quota | hold (bag + banked this run) the quota of one named ore | T1 to T4 | 10 to 14 min |
| `msn.crucible` | The Pour | fill a sealed ancient crucible with molten gold | T2 to T4 | 12 to 16 min |
| `msn.boilers` | Cold Boilers | restart 3 dead boilers with coal and water, defend each | T1 to T4 | 12 to 16 min |
| `msn.vents` | Choke the Vents | put out 3 bowls of lava, by water, cold or a hole in the bottom | T2 to T4 | not measured with people |
| `msn.queen` | Quench the Mother | kill `boss.mother_furnace` | T4 | 14 to 18 min |

| Parameter | T1 | T2 | T3 | T4 |
|---|---|---|---|---|
| Haul: ore and quota (pick one) | 300 Fe or 220 Co | 190 Bs or 180 Au | 220 Rg or 190 Au | 120 Em or 170 Au |
| Haul: guaranteed supply in the biome | 3x quota | 3x | 3x | 3x |
| Crucible: molten gold cells needed | - | 900 | 1200 | 1400 |
| Crucible: guaranteed gold cells in the biome | - | 2.5x | 2.5x | 2.5x |
| Boilers: coal each / water cells each / hold time | 8 / 200 / 20 s | 12 / 300 / 24 s | 12 / 300 / 26 s | 14 / 350 / 30 s |
| Vents: cells of lava in each bowl, about | - | 700 | 900 | 1100 |
| Reward | 40 Fe, 20 Co | 40 Fe, 25 Au, 15 Bs | 50 Fe, 30 Au, 25 Rg | 60 Fe, 30 Au, 25 Em |

The table is what a haul pays, whose ore the player keeps. The contracts that take something and are held under attack pay more: **boilers x2.5, The Pour x2.0, the vents x2.0, the queen x3.5** of the table (measured with the bot, boilers at tier 3 were lost three times in four, hauls at tier 2 once in four). The vents pay what The Pour pays because the bot needs about as long for them: 4 to 7 min against 4 to 5 at tier 2, 4 to 10 min against 5 to 7 at tier 3 (three to eight seeds each); no person has measured them yet. A haul pays the table: its ore stays with the player. The queen paid no more than that at first, for the longest and most dangerous work there is. The card shows the final numbers.

**Conditions.** Once one contract has been completed, others may differ in one thing (`Conditions`). At most two of the three cards have one, never the same twice, never the queen. They are drawn from streams of their own, so the rest of the board stays what it was.

| Id | Name | Tiers | What is different | Pay | Director budget |
|---|---|---|---|---|---|
| `cond.gassy` | Gassy | 1, 2 | 3 more domes of methane in the contract's layer | x1.25 | x1 |
| `cond.flooded` | Flooded | 1 to 3 | the short way of the layer is under water (section 5), and up to 3 more lakes | x1.15 | x1 |
| `cond.rich` | Rich veins | all | veins of the layer hold 40% more ore | x1 | x1.2 |
| `cond.quiet` | Quiet mountain | all | no side job | x0.8 | x0.75 |
| `cond.broken_gates` | Broken network | all | gates take no fuel, see section 14 | x1.4 | x1 |
| `cond.hunted` | Hunted | all | lodebacks at minutes 1.5, 3, 5, 7 and 9 instead of 4, 8 and 12 | x1.25 | x1 |
| `cond.brittle` | Brittle rock | all | every blast digs twice as wide (at most 64 px), the player's, the swarm's and those of the rock; whom it hurts stays the same | x1.2 | x1 |
| `cond.lights_out` | Lights out | all | the lamp reaches half as far and only 40% of the light that is everywhere is left, ore within 220 px glows; creatures, lava and lamps keep their own light; Prospector's Eye is not offered | x1.2 | x1 |
| `cond.heavy_bag` | Heavy ore | all | a full bag slows by a third, in proportion; the Vault adds a quarter to every bag banked | x1 | x1 |
| `cond.restless` | Restless | all | cycle of 4, 22 and 18 s instead of 35, 30 and 25, with as many points a minute; no counterweight sticks. No lull is long enough for a scout, and only every second wave has a second kind | x1.2 | x1 |

The share of Heavy ore counts for no quota and does not cover the mission crate. Only walking gets slower, never the jetpack, so no way is closed by it.

The extra rooms are placed last and shrink or are left out where a layer is full, so a condition never makes a mountain impossible (`ConditionSweep`, 50 seeds for each tier).

- **Haul.** The quota is more than a bag holds, so it takes a trip home or two (measured: the first quotas of 45 to 90 units were met within a minute). On reaching the quota, that amount is sealed into a mission crate in the bag: weightless, cannot be spent, lost only by death. Once the siege is over it goes into the Vault by itself ("The crate is safe in the Vault"), so that whoever rings the bell risks the pay and not the work; until then only leaving early from the base saves it. The guild pays for the work and lets you keep the ore. Anything already banked counts, and is not taken from the bank.
- **Crucible.** A 48 x 36 vessel with an open top, placed in the lower half of the biome in a hall at least 160 wide, with 2 gold veins within 300 px. It keeps gold molten within 40 px. A loaner siphon is issued if the player has none. Carried solid gold may be thrown in at 8 cells per unit (half value), so it is always finishable, but pays nothing extra. Every cell that arrives molten does: up to +50% of the pay, in proportion to its share of the goal, before the side job is added. The task line shows the bonus as it grows. It is fixed once the crucible is full.
- **Boilers.** Three sites, 350 to 900 px apart, each with a water pocket of at least 900 cells within 120 px. The three pockets of a contract lie in three different ways, in an order drawn anew: **beside** the hall and 24 px higher (cut the wall, it runs down), **above** it over a shaft of sand (break the crust in the ceiling and step aside: first the sand comes, then the water), and **below** the floor (dig down, bring it up with the siphon). Any water reaching the tank counts. A loaner siphon is issued as in The Pour. A press puts in coal and nothing else. If coal is still missing, the prompt then offers twice as much of another ore by name, the cheapest first (iron, blastspar, rimeglass, gold, ember), and the next press burns that one. When only water is missing the prompt says how much. While the player is within 60 px the boiler also condenses 4 cells/s by itself, 10 when too little water is left around it, and 1 cell/s wherever else the player is. A boiler that holds heals 20 and drops 10 glimmer. During the hold the director runs a surge (section 10) and the player must stay within 100 px; leaving pauses progress, never resets it. The boiler has 300 health and loses the melee damage of every enemy that touches it; at 0 it stalls and needs 3 s of drill contact to repair.
- **Vents.** Three halls, 350 to 900 px apart, each with a bowl of lava 86 px wide in its floor, a metal grate in the bottom of the bowl and an empty sump below that holds all of it. A closed pocket with at least as much water as there is lava lies above, 40 to 140 px to the side, drawn anew for each. A vent is choked when less than 20% of its lava has been left in the bowl for 5 s; then the rest turns to black glass, and it stays choked whatever flows in later. It heals 20 and drops 10 glimmer. All ways count: breach the pocket, spray water with the siphon (a loaner is issued), freeze it, or cut the grate from the sump. The melt in the bowl is too thick for the siphon, which says so, also in a notch dug beside the bowl (66 px from its middle): a vent is put out, not carried off. What has run into the sump can be taken up. Basalt that forms on the lava sinks in it (20 px/s), so that no lid keeps the rest hot, and falls through a broken grate. Lava that runs in from elsewhere sets as it arrives, so a vent never gets hotter again. Steam comes down again as water, so half as much water as lava is often enough. While the player is within 110 px to the side and 80 px in height the air drips 2 cells/s of water into the bowl, 5 when fewer than 300 cells of water are left within 150 px: about 75 s at T2. While open, a vent breathes every 4 s, and with the player within 300 px it spits a cindertick every 25 s onto the ledge away from them, at most 4 alive for each vent, announced 1.5 s before by a swelling column, a sound and a caption. The task line and ten lamps under the bowl say how much lava is left.
- **Queen.** See section 8.2. Drops 1 Hs and 40 Em.

**Side job.** Every contract but the first also names a little of another ore of its layer (T1 90 Fe or 60 Co; T2 110 Fe, 50 Au or 50 Bs; T3 60 Au, 60 Rg or 120 Fe; T4 60 Au or 35 Em). Carried and banked both count; it adds 75% of the reward table of the tier (times Hazard, whatever the contract itself or its condition pays), only on extraction. It exists so that the length of a run is the player's choice: whoever is strong stays longer.

**First expedition** is fixed: `msn.haul`, 120 Fe, T1, gentle director (budget x0.6), seed with the first gate within 300 px of the shaft. The director waits until 15 units are in the bag, 120 s at most. The Vault holds 20 Co from the start, so that the first bag of iron pays for the Medbay. Until a contract has been completed, this one stays the first card on the board.

**Hazard levels** (chosen on the board): Hazard 1 always; 2 opens at Hearth 3; 3 opens on the first boss kill. Enemy health x1 / 1.3 / 1.6, director budget x1 / 1.25 / 1.5, resource rewards x1 / 1.4 / 1.8. Beating the boss at Hazard 3 shows the ending card; play continues.

## 8. Enemies

Final health = base x (1 + 0.05 x threat minute) x tier factor (1 / 1.2 / 1.3 / 1.4) x Hazard factor. Damage = base x (1 / 1.25 / 1.3 / 1.35) by tier. They were lower until chains, veins, tasks and feats brought more level-ups: the bot then won 27 of 28 contracts in tiers 1 to 3. These follow what the Forge and the Medbay give by then; steeper factors (measured: 1.25 / 1.5 / 1.8) made an upgraded player weaker than a new one. Cost is the director price, and also the glimmer dropped.

### 8.1 Roster

| Id | Name | Tiers | Health | Speed | Damage | Cost | Size |
|---|---|---|---|---|---|---|---|
| `enm.skitterling` | Skitterling | T1 to T4 | 14 | 80 | 4 bite, every 0.8 s | 1 | 8 x 6 |
| `enm.borer` | Borer | T1 to T4 | 45 | 55 (30 in rock) | 11 lunge | 3 | 12 x 10 |
| `enm.cindertick` | Cindertick | T1, T2, T4 | 20 | 95 | 18 blast, radius 14 | 2 | 8 x 7 |
| `enm.gasbag` | Gasbag | T1, T2 | 30 | 28, flies | 0 | 2 | 14 x 14 |
| `enm.spitter` | Sludge Spitter | T2, T3 | 40 | 45 | 10 + acid | 5 | 12 x 12 |
| `enm.rimeback` | Rimeback | T3 | 100 | 40 | 16 slam | 8 | 20 x 14 |
| `enm.magmaw` | Magmaw | T4 | 90 | 70, 130 in lava | 14 + burning | 8 | 24 x 10 |
| `enm.lodeback` | Lodeback (elite) | T1 to T4 | 240 | 35 | 18 charge | 15 | 28 x 22 |
| `enm.nest` | Slag Nest (sieges only) | T1 to T4 | 60 | does not move | none | 3 | 16 x 13 |
| `enm.glutton` | Glutton (a prize) | T1 to T4 | 90 | 72, on the run | none | 0 | 14 x 12 |

| Id | Behaviour | Terrain interaction | Counterplay |
|---|---|---|---|
| `enm.skitterling` | runs on walls and ceilings, hops the last 24 px | chews soft cells (E 1.5 or less) at 40 E/s when no path exists | choke tunnels, fire, water |
| `enm.borer` | travels through rock to the player, telegraphs 0.7 s with shaking cells, lunges | digs a 10 px tunnel, leaves gravel; its tunnels become swarm routes. Cannot pass built metal, quartz or obsidian | stand on quartz or platforms; bait it through a vein you want exposed |
| `enm.cindertick` | sprints, 0.5 s flash, bursts into 30 fire cells; also bursts when killed | lights coal, oil, gas and moss; sets off blastspar | shoot it near its friends; water makes it a dud |
| `enm.gasbag` | drifts to a point 50 px above the player, leaks 20 methane cells/s | turns any room into a bomb; when lit, explodes: 35 damage, radius 24 | drill a chimney; ignite it early |
| `enm.spitter` | keeps 90 to 160 px away, lobs a blob every 2.2 s | each blob is 30 acid cells that eat floors, bridges and structures (15 damage/s) | break line of sight; quartz cover; freeze it |
| `enm.rimeback` | front armour takes 30% damage, slams at 20 px | freezes water within 16 px and walks over lakes; heat removes its armour for 6 s | fire; attack from behind; drop the ceiling on it |
| `enm.magmaw` | swims in lava, leaps out in arcs, burrows only through basalt | drips 12 lava cells/s and leaves 14 when it dies; on the floor of the base only 4 flames each, because lava would lie on the bedrock for good (measured: 156 and 214 health lost to it in two lost sieges); when touched by water or cryo it hardens: speed x0.3, takes x2 damage for 4 s | cold or water: hardened it takes double damage and leaves no lava |
| `enm.lodeback` | wanders to the nearest ore vein and eats it at 60 cells/s; ignores the player until shot or within 60 px | carries what it eats and drops all of it plus 10 units of local ore. +1 health per 4 cells eaten, up to +200 | hunt it early, or let it do the mining |
| `enm.nest` | falls on the roofs of the base in the nest act and hatches a skitterling every 4 s, swelling for 1 s before | none | break it or burn it (fire x2). At most 24 hatch in an act, only the first 8 bring glimmer, and each is paid from the purse of the director, so a nest cannot be farmed |
| `enm.glutton` | chews for up to 6 s, until hurt, or until the player is within 60 px; then runs away from him, pants 1.2 s every 4 s, and digs itself in after 28 s, or once it made less than 30 px in 2 s. Never hurts | every 15 damage shake out 2 units of the best ore of the layer; it holds 18 more (12 in tier 4), loses one of them every 1.5 s while it flees and leaves the rest when it dies, with 15 glimmer. Burning: half of that rest, double the glimmer, and in the Tar Hollows 60 cells of molten gold | follow it and shoot while it pants; fire for cards, bullets for ore |

**In a siege** two of them have an errand. *Sappers* are cinderticks that come in pairs and run for the nearest wall, turret or bulwark, trailing sparks; without one they run for the player. *Balloons* are gasbags that sail in lines of four, 90 px above the ground, sink over the base, flash for 0.9 s and burst. They never go off together: 0.6 s lie between two blasts, one that is shot sooner only loses its gas, and a blast takes at most 30% of the health the player can have.

**Coats** (`Coat`). From layer 2 on, 40% of the skitterlings that come by themselves (stream `coats`) wear what the layer gives them; in the siege it is the coat of the contract's layer, for what hatches from nests too. None in layer 1 and on the first expedition. Told once per expedition, when the first one is in sight within 130 px.

| Coat | Where | Rule |
|---|---|---|
| tarred | layer 2 | burning on hurts it twice as much. Its death spills 8 cells of oil, or 6 of burning oil if it dies burning |
| gassed | layer 2, Blackdamp Works | its death leaves 8 cells of methane: one is a puff of flame, a pack of them a pocket that explodes |
| rimed | layer 3 | 8 more health (x 22 / 14). Its death chills everybody within 14 px for 1.5 s, the player too, without damage, and freezes water within 8 px, at most 100 cells and none within 3 px of the player |
| finned | layer 3, Drowned Halls | swims as fast as it runs |
| slagged | layer 4 | takes 35% damage until it is wet, chilled, frozen or hit by a blast; then its crust is broken for 3 s and it takes double. A blast or a cave-in itself does its full damage |

All coats together leave at most 200 cells in one tick; within the base a death spills at most 3 cells of oil or gas, because nothing drains from its bedrock. `EnemyView.variant`: 1 tarred, 2 rimed, 3 slagged, 4 gassed, 5 finned, 6 slagged and broken.

Movement fallback: any enemy that makes less than 16 px of progress towards the player in 6 s burrows (0.8 s) and re-emerges at a valid spawn point; more than 700 px away it is removed and its cost refunded to the director. A falling solid or powder mass of 30 or more cells deals 20 damage and buries any walker. Enemies also damage each other through materials.

### 8.2 Boss: `boss.mother_furnace`, the Mother Furnace

A brood engine of slag, 64 x 48, 4800 health (tier factor included; +0% per minute; Hazard factor applies). Arena: a 380 x 200 dome centred near y = 5700, lava floor pools, 6 ice reservoirs of 500 cells above the ceiling, 4 basalt pillars. **The ice is meant to be used:** when she wakes, the rock under each block turns to ice, 22 px wide, down to the ceiling. Whoever knocks 8 cells out of a block (the first rifle does it from the floor) brings all of it down as water, about 900 cells, enough to quench her if it falls on her. Her own slag can do it too, now and then; her stomps leave the ice alone. (They shook up to three blocks down 6 s into the fight, before anybody had aimed. Before that, 20 px of basalt lay under the ice; 30 s of rifle fire did nothing, and drilled ice does not turn into water.) While her plates are hot the blocks drip, and the one nearest to the player is marked for 6 s when the fight begins and after each vent; the first two times it is said in words. The door seals with slag that can still be drilled, so the player can always leave; she heals 0.2%/s once the player is more than 400 px away, never above the last phase border she has crossed.

Her touch does 15 damage, at most twice in 3 s: after two she walks away from the player for 1.5 s without attacking, at most once in 6 s, so nobody is ground down at a wall. **Breaking a phase** (65%, 30%; notches on her bar) stops her for 1.2 s, in which she takes 150%, drops 25 glimmer and heals the player for 40.

**Core rule.** Hot plates take 35% damage. 200 cells of water or 3 s of cryo in total **quenches** her for 8 s: plates crack, she takes 150%. A 12 s immunity to quenching follows. Without liquids she still vents every 22 s and is exposed for 7 s, so any loadout can win. **Cracks stay:** after every vent and every quenching that cost her 2% of her health or more, the hot plates let 10 points more through, from 35% up to 100% after seven, and she mends less by the same measure, so that a long fight ends. Left in peace she gets no new crack, and a line says so until she has them all: waiting beside her wins nothing (her own steam comes down as water and quenches her, too). While the player is in her arena or within 400 px of her, the director earns half its points: the fight is about her. Obsidian in her way, which quenched lava leaves behind, turns to basalt at her touch, so a splinter cannot hold her. (Measured, same bot, seeds 161 to 166: with 6000 health, 5 s every 25 s and the whole swarm 2 wins in runs of 7 to 29 minutes; now 3 wins in 4 to 12 minutes. The bot hardly dodges.)

| Phase | Health | Moves |
|---|---|---|
| 1 Stoke | 100 to 65% | slag lob (3 blobs, 18 damage, 40 lava cells each) every 4 s; stomp shakes loose ceiling material |
| 2 Brood | 65 to 30% | adds 6 cinderticks every 15 s; bellows: 2 s inhale that pulls gas and loose powder, then a flame cone, 30 damage |
| 3 Meltdown | 30 to 0% | arena lava rises 1 px/s up to 60 px; charges through pillars; quench lasts 10 s |

Expected fight: about 2 minutes with regular quenching and 3 without, assuming 100 damage/s and 60% uptime. On death she turns to basalt, drops the heartstone, and the surge starts.

## 9. The base

Built on bedrock foundations, 420 px wide (x 814 to 1234), centred on x = 1024. The buildings fill that width, so the shaft opens beside the base, not in it: stepping out to the shaft starts the threat clock. Safe zone: enemies do not spawn or path into it until the siege. The threat clock keeps running outside of menus. The Hearth heals 5 health/s from the start. Buildings cannot be damaged for good.

Every building's level is capped by the Hearth level. Upgrades apply immediately, also in the middle of an expedition. Each level adds visible pixels to the building.

| Id | Building | Starts at | Effect by level (1 / 2 / 3 / 4 / 5) |
|---|---|---|---|
| `bld.hearth` | Hearth | 1 | base level; contract tier T1 / T2 / T3 / T4 / T4; level-up rerolls per run 1 / 1 / 2 / 2 / 3 |
| `bld.vault` | Vault | 1 | bag 100 / 140 / 180 / 220 / 260; pickup radius 28 / 32 / 36 / 40 / 48 |
| `bld.forge` | Forge | 1 | weapon damage +0 / 10 / 20 / 35 / 50%; unlocks weapon recipes and fittings (11.2); pockets for packed magazines 0 / 1 / 2 / 2 / 3 (11.3) |
| `bld.workshop` | Workshop | 1 | drill 1100 / 1450 / 1850 / 2350 / 3000 E/s; unlocks tool recipes |
| `bld.medbay` | Medbay | 0 | max health 110 / 120 / 135 / 150 / 170; base healing 10 / 15 / 20 / 30 / 40 per s. Level 3: one revive per run at 40% health. Damage from heat -0 / 15 / 30 / 40 / 50%; with cards it never falls below 20% |
| `bld.gatehouse` | Gatehouse | 1 | gate fuel 20 / 16 / 12 / 8 / 4 units; crank time 20 / 18 / 15 / 12 / 9 s. Level 2: gates show on the map within 600 px. Level 4: recall loses 25% instead of 50% |
| `bld.drafting` | Drafting Hall | 0 | unlocks structures; structure cost -0 / 0 / 10 / 20 / 30% |
| `bld.ramparts` | Ramparts | 0 | siege defences: 1 / 2 / 3 / 4 / 4 auto turrets on the pad, with x1 / 1 / 1.3 / 1.6 / 2.2 turret damage; walls 200 / 300 / 450 / 650 / 900 health |
| `bld.ascender` | Ascender | fixed | extraction pad; not upgradable |

### 9.1 Building costs

| Building | Level 1 | Level 2 | Level 3 | Level 4 | Level 5 |
|---|---|---|---|---|---|
| `bld.hearth` | start | 120 Fe, 60 Co | 240 Fe, 100 Co, 80 Au, 60 Bs | 360 Fe, 120 Co, 160 Au, 100 Bs, 120 Rg | 480 Fe, 140 Co, 240 Au, 120 Bs, 180 Rg, 160 Em, 1 Hs |
| `bld.vault` | start | 80 Fe, 30 Co | 130 Fe, 50 Au | 180 Fe, 80 Au, 50 Rg | 240 Fe, 120 Au, 60 Em |
| `bld.forge` | start | 90 Fe, 50 Co | 150 Fe, 50 Co, 50 Au, 40 Bs | 200 Fe, 80 Au, 50 Bs, 60 Rg | 260 Fe, 120 Au, 80 Rg, 80 Em |
| `bld.workshop` | start | 90 Fe, 40 Co | 150 Fe, 50 Au, 40 Bs | 200 Fe, 80 Au, 60 Rg | 260 Fe, 110 Au, 70 Rg, 70 Em |
| `bld.medbay` | 40 Fe, 20 Co | 70 Fe, 40 Co | 120 Fe, 40 Au, 30 Bs | 160 Fe, 60 Au, 50 Rg | 210 Fe, 90 Au, 50 Em |
| `bld.gatehouse` | start | 70 Fe, 50 Co | 120 Fe, 50 Au, 30 Bs | 170 Fe, 80 Au, 50 Rg | 220 Fe, 110 Au, 60 Em |
| `bld.drafting` | 30 Fe, 10 Co | 70 Fe, 40 Co | 120 Fe, 40 Au, 30 Bs | 160 Fe, 60 Au, 50 Rg | 210 Fe, 90 Au, 60 Em |
| `bld.ramparts` | 50 Fe, 20 Co | 80 Fe, 40 Co | 130 Fe, 40 Au, 40 Bs | 180 Fe, 70 Au, 50 Rg | 240 Fe, 100 Au, 60 Em |

Hearth also needs total Seals earned: **level 2: 2, level 3: 6, level 4: 12, level 5: 22**.

## 10. Threat clock and swarm director

The threat clock starts when the player first leaves the safe zone and runs until the end, paused only by menus.

- **Budget** per minute m (from 0): `28 + 3.5 x m` points up to minute 15, then x1.15 compounding per further minute. Multiplied by the Hazard factor.
- **Cycle of 90 s**: Lull 35 s (30% of the budget), Build 30 s (30%), **Surge** 25 s (40%, with a horn, screen-edge pulse and drums). In contracts of tier 2 a lull takes 29 s, in tier 3 25 s, with the same points (`SwarmDirector.PACE`). The first 20 s of a run are free of spawns. On the first expedition the clock starts with 15 ore in the bag, is quiet for 5 s, and then brings exactly one pack of 3 skitterlings: a first fight that can be won. (Measured: first kill at 40 to 53 s before, 22 to 32 s now.) (Measured with 30 + 8 x m: a player without luck met a wall at minute 4 to 5 in every tier. (Measured with the first values, 20 + 7 x m and 45 s: a first contract had 16 to 38 kills before the siege and nobody in view more than half of the time.)
- **Spawn mix** by the player's current biome, as weights:

| Tier | skitterling | borer | cindertick | gasbag | spitter | rimeback | magmaw |
|---|---|---|---|---|---|---|---|
| T1 | 70 | 12 | 12 | 6 | 0 | 0 | 0 |
| T2 | 38 | 16 | 18 | 12 | 16 | 0 | 0 |
| T3 | 38 | 20 | 0 | 0 | 18 | 24 | 0 |
| T4 | 38 | 18 | 22 | 0 | 0 | 0 | 22 |

- On the surface outside the safe zone the T1 mix applies.
- The weights are wishes, not kills: skitterlings come in packs of 1 to 3, in a wave of 3 to 6, all others alone. The size is rolled with the wish; if the purse cannot pay it within 8 s, a smaller pack has to do. (Measured with 52, 54 and 50 for skitterlings: 83 to 88% of all kills in tiers 2 and 3. With 38 it is 70 to 80%.) Spitters cost 5 and rimebacks and magmaws 8, not 4 and 6 as at first: once they came as often as they were meant to, the same points were worth more in tier 3.
- Borers from minute 2, gasbags and spitters from minute 3, rimebacks and magmaws from minute 5, **or** after 45 s in a layer they live in (in T1 not before minute 1). Their weight goes to skitterlings before that. On the first expedition only the minutes count.
- **Waves with a theme.** In contracts of tier 2 and more every wave from minute 1 on, in tier 1 the first after minute 2 and every second one from there, is about one kind, chosen by the layer the player is in: T1 three borers, or a flood of 18 skitterlings; T2 two spitters with 5 skitterlings, or four cinderticks; T3 two rimebacks with 4 skitterlings; T4 two magmaws, or five cinderticks. A line says so 5 s ahead, and nothing new comes in those 5 s. The theme is bought first and from the same points; what finds no room is left out, and a kind that has no room at all is never announced. Never on the first expedition, nor while the player is at home. If a boiler starts its own wave in between, the announced one is put off and announced again.
- **Two kinds in one wave.** From minute 2 on in contracts of tier 2 and 4, and from the first wave on in tier 3, a second and smaller kind comes with the first and is not paid for (`SwarmDirector.COMPANY`): T1 three cinderticks; T2 two borers or three cinderticks; T3 three borers or two spitters; T4 three borers or four cinderticks, never the kind the wave is about. A second line says so. Not in the fight against the queen.
- **A scout** (`Scout`). In contracts of tier 2 and more, 10 to 30 s into every lull but the first (sooner where lulls pass faster), one of the locals (T1 borer, T2 and T3 spitter, T4 magmaw) comes for free with three skitterlings, marked with a skull, a bar over its head and an arrow while out of sight. After 14 s within 230 px of the player it calls: the clock jumps to 7.5 s before the next wave, so that its line can be read before the wave is announced as usual, and the wave brings half of the points of the time that was skipped. Killed before that, it drops 8 glimmer and the lull goes on. Who leaves it behind for 40 s is rid of it too, its time does not run while the player is at home, and with 7.5 s left to the wave its mark goes. Never while the queen is near, at home, or on the first expedition.
- A `enm.lodeback` arrives outside the budget at minutes 4, 8 and 12, and guards each shrine.
- A `enm.glutton` comes twice, for free: once between minutes 1.5 and 3.5 (first expedition: 1.0 to 1.5) and once between 4 and 5.5 and at least 1.5 minutes after the first, only in a Lull or Build and not while the player is at home. It digs itself out of the ground 150 to 230 px away; if there is no such place for 8 s, it comes from outside the view. A line and its chewing tell of it. Nothing is said when it gets away.
- **Placement**: 40 to 120 px outside the view, in open cells connected to the player, or as a burrow emergence if none exist. Never within 140 px of the player.
- **Limits**: 60 living enemies; unspent budget carries over, at most 50 points.
- **Mercy**: below 25% health, spawning is halved for 10 s, at most once every 90 s. Not during the siege.
- **Noise**: explosions of radius 18 or more, and gate cranking, move 8 points from the next Lull to now.

| Minute | 0 | 3 | 6 | 9 | 12 | 15 | 18 |
|---|---|---|---|---|---|---|---|
| Points per minute | 28 | 38 | 49 | 60 | 70 | 80 | 122 |
| Intended feeling | explore | alert | busy | pressed | hunted | leave now | losing |

## 11. Weapons

The whole system in four sentences: **Plain rounds never run out. {C} packs ore from your bag into the next magazine: coal burns, gold leaps, blastspar bursts, rimeglass freezes. At the Forge, banked ore buys each weapon one fitting that changes how it shoots. And the Forge packs magazines at home, ready in half a second when it goes wrong below.** The fitting decides how a shot flies, the load what it carries, the packed magazines what you brought.

Two weapon slots, chosen at the Forge (also mid-run). Magazines reload by themselves when empty, both slots at once, and a half-empty plain one is topped up after 2.5 s without a shot; firing breaks that off at once, so it never costs a shot. Weapons differ by *what they do to material*, not only by damage.

| Id | Name | Damage | Rate /s | Magazine / reload | Reach | Dig E per hit | Material effect |
|---|---|---|---|---|---|---|---|
| `wpn.rivet_gun` | Rivet Gun | 9 | 6 | 24 / 1.1 s | 260, speed 520 | 4 | rivets stick in rock; sparks light gas |
| `wpn.scattergun` | Scattergun | 8 pellets x 7 | 1.5 | 6 / 1.4 s | 90 | 5 per pellet | blows loose powder and liquid away; pushes the player 60 px/s back |
| `wpn.mortar` | Blast Mortar | 60, radius 18 | 1.0 | 4 / 1.8 s | arc, speed 260 | 20 per cell | digs craters, sets off blastspar |
| `wpn.flamer` | Cinder Sprayer | 3 per tick of 0.1 s to the nearest three, 40% of it to the others; all catch fire | 10 | 60 / 1.6 s | 80 | 0 | sprays burning oil cells that flow and pool; melts gold and ice |
| `wpn.cryo_lance` | Cryo Lance | 4 per tick of 0.1 s | 10 | 60 / 1.6 s | 110 | 0 | freezes water and lava into bridges, quenches ember, chills |
| `wpn.arc_coil` | Arc Coil | 20, chains to 3 (x0.7 each) | 3 | 15 / 1.5 s | 120 | 0 | runs through water, built metal and iron veins (radius 100); lights methane |

| Weapon recipe | Forge level | Cost |
|---|---|---|
| `wpn.rivet_gun` | start | - |
| `wpn.scattergun` | 1 | 60 Fe, 30 Co |
| `wpn.mortar` | 2 | 100 Fe, 40 Au, 40 Bs |
| `wpn.flamer` | 2 | 100 Fe, 60 Co, 30 Au |
| `wpn.cryo_lance` | 3 | 120 Fe, 60 Au, 60 Rg |
| `wpn.arc_coil` | 4 | 160 Fe, 120 Au, 40 Rg |

**Rivets add up**: a body that carries 5 rivets takes 50% more from each further one, so the Rivet Gun is the answer to single large enemies. They show on the body, and glow from the fifth on. On the Mother Furnace they melt and do not add up: with them the bot won 5 of 6 contracts against her (seeds 181 to 186), without them 4 of 6.

Measured in the arena of `OverclockBench`, hazard 2, player mortal, 20 skitterlings and 3 borers, 12 worlds, seconds to clear, before and after: Cinder Sprayer 2.6 / 3.6, Cryo Lance 4.6 / 4.6, mortar 6.2 / 6.2, Arc Coil 6.4 / 6.4, Scattergun 11.8 / 11.8, Rivet Gun 16.3 / 15.8. One lodeback, 6 worlds: Rivet Gun 6.6 / 5.0, Cinder Sprayer 5.0 / 8.5; one rimeback: 6.8 / 6.1 and 2.2 / 3.2. The cap on bodies alone hardly changed the sprayer (2.8 s): burning does the rest, so its damage went from 5 to 3 as well.

Self-damage from the player's own explosions is 40%; from materials it is 100%.

### 11.1 Ore loads

| Id | Ore | Price | A hit | Taken by |
|---|---|---|---|---|
| `load.coal` Fire | coal | 8 | sets alight; every third round leaves a cell of burning oil. For crowds; lights gas, coal and blastspar, melts gold | all but the Cryo Lance |
| `load.gold` Jump | gold | 5 | leaps to the nearest other enemy in sight within 70 px, twice, x0.7 of the damage each time. No danger to oneself | Rivet Gun, Scattergun, mortar, Arc Coil |
| `load.blastspar` Burst | blastspar | 6 | explodes, radius 9, 6 E, own damage as ever 40%; sets off blastspar veins. Rounds do not stick, so nothing gets pinned | Rivet Gun, Scattergun (every third pellet), mortar |
| `load.rimeglass` Frost | rimeglass | 6 | chills and freezes for 1.5 s, leaves cryo that freezes water and lava and quenches ember. For single large ones; rimebacks and the queen do not feel it | all but the Cinder Sprayer |

Weapons that throw no single rounds use a load their own way. **Mortar**: 10 cells of burning oil; three bolts of 40% to the nearest within 70 px of the blast; radius +6 and 15% more damage; freezes in its radius and leaves 14 cells of cryo. The three shells of Cluster Shell share all that. **Arc Coil**: sets alight; two more jumps, all of them x0.75; chills. **Cinder Sprayer** with coal and **Cryo Lance** with rimeglass reach 40 px further.

- **One key, one magazine.** LOAD starts a reload, even of a full magazine, that ends in a loaded one. Each further press while it runs takes the next ore that the weapon takes and the bag can pay, in the order of the table, the contract's own ore last; after the last one plain rounds, then round again. The first press offers the load used last. The time already spent counts, and a reload never ends sooner than 0.3 s after a press.
- **The ore is paid when the magazine is in**, once, from the bag and never from the Vault. Looking is free. If the ore has gone meanwhile the magazine is plain and full.
- **A load lasts until it is shot.** The reload after it is plain: spending stays a deed. R does nothing while ore rounds are left, they are not topped up, and they stay in the gun when it goes on the back or into the rack. Another load replaces them; choosing nothing keeps them.
- **No soft lock**: plain rounds cost nothing, no load is ever taken without the key, and a reload always ends in a full magazine.
- From the second contract on (`Novelty.LOADS`), so nothing of it shows on the first.

Measured with `GunBench`, hazard 2, 6 worlds, one loaded magazine and then plain ones, seconds for the crowd of 20 skitterlings and 3 borers / one lodeback / one rimeback:

| | plain | Fire | Jump | Burst | Frost |
|---|---|---|---|---|---|
| Rivet Gun | 15.7 / 5.0 / 6.4 | 5.1 / 3.5 / 1.7 | 7.6 / 5.0 / 6.4 | 5.6 / 6.8 / 3.3 | 11.2 / 3.0 / 6.4 |
| Scattergun | 11.0 / 11.3 / 6.7 | 5.1 / 9.9 / 2.7 | 7.9 / 11.0 / 6.7 | 6.6 / 10.7 / 2.4 | 8.9 / 10.8 / 6.7 |
| Blast Mortar | 6.3 / 5.9 / 2.3 | 5.5 / 4.8 / 2.1 | 5.3 / 5.9 / 2.1 | 5.5 / 4.8 / 3.0 | 6.0 / 3.4 / 2.1 |
| Arc Coil | 6.7 / 6.2 / 8.2 | 6.1 / 4.7 / 2.0 | 4.7 / 6.2 / 8.2 | | 6.4 / 4.0 / 8.2 |
| Cinder Sprayer | 3.5 / 16.5 / 3.8 | 3.4 / 8.5 / 3.1 | | | |
| Cryo Lance | 4.7 / 5.8 / 12.3 | | | | 4.4 / 5.8 / 12.3 |

Rule for tuning, at hazard 2 and Forge 1: a loaded magazine clears the crowd in 4.5 to 10 s, and none but the streams beats the plain Cinder Sprayer (3.5 s). The streams are that quick without ore; theirs buys reach. Fence Rods with ore, set up before the fight, come to 3.4 s at Forge 2 (11.2). Frost in the Rivet Gun is slower (11.2 s), being meant for single large ones. Elsewhere everything shifts together (plain sprayer 2.8 s at hazard 1, 4.5 s at hazard 4, 2.1 s at hazard 1 with Forge 5), so compare with the sprayer of the same row. The coil's jumps carried x0.9 at first and cleared the crowd in 3.7 s. Change the spilled cells first: fire on the floor is what kills crowds.

### 11.2 Fittings

One place on every weapon, plain or with its fitting. Bought once at the Forge, where weapons are chosen, by whoever owns the weapon; changed for nothing at the base. A choice against the plain weapon, not a step up.

| Id | Weapon | Forge | Price | What it does | What it gives up |
|---|---|---|---|---|---|
| `fit.bolts` Through Bolts | Rivet Gun | 2 | 120 Fe, 60 Co | bolts of 18 damage and 10 E that pass through two bodies and stop in the third; each leaves one rivet | 2 rounds a shot, 3 shots a second, so half the rivets on a large one |
| `fit.double` Double Trigger | Scattergun | 2 | 120 Fe, 60 Co | both barrels, 14 pellets; the kick is 200 px/s instead of 60, so a shot at the floor is a leap; upward speed never above 320 | 2 rounds a shot, one shot in 1.33 s |
| `fit.air_fuse` Air Fuse | mortar | 2 | 150 Fe, 60 Co, 20 Au | bursts in the air, at the cursor or within 14 px of an enemy, radius 32, 60 damage, and never hurts its owner | breaks nothing solid, only blows loose ground about; does not set off blastspar |
| `fit.nozzle` Raw Nozzle | Cinder Sprayer | 3 | 160 Fe, 80 Co, 30 Au | pours unlit oil, 8 cells a tick of 0.1 s, reach 110; letting go or the last round throws a spark of 15 damage (4.5 after a mere click, which pours nothing) that lights the oil it passes and every oiled enemy within 60 px of where it lands | no damage while it pours, and the oil burns its owner too |
| `fit.icicle` Icicle Press | Cryo Lance | 3 | 180 Fe, 80 Co, 40 Rg | an icicle of 45 cold damage, speed 420, reach 260; chills 3 s, the second within that freezes for 1.5 s; on liquid it freezes a disc of radius 8 | 8 rounds a shot, 1.25 shots a second, no stream |
| `fit.fence` Fence Rods | Arc Coil | 4 | 220 Fe, 100 Co, 40 Rg | a shot at rock, with no enemy in its line, leaves a rod for 8 s, one a second and at most two; two within 120 px that see each other carry a current: 10 arc damage every 0.25 s to bodies between them, never to the player, lights methane | 2 shots a second instead of 3 |

With too few rounds left for a fitted shot the weapon fires a plain one.

**Ore and fitting together.** Loads work with every fitting, and each adds something the fitting does not do by itself:
- Icicle Press with rimeglass: the icicle goes through two bodies and stops in the third. It freezes the chilled without ore, so more frost alone gave nothing.
- Raw Nozzle with coal: 40 px further as ever, and the spark does twice the damage and throws 6 cells of flame, not 3.
- Fence Rods: the younger rod gives the fence its ore. Coal sets alight, rimeglass chills but never freezes (four strikes a second would hold a body for ever), gold sends the current on to two more bodies within 70 px outside the fence.
- Air Fuse: the shell spills its oil or cryo where it bursts, and Cluster Shell shares it out as with the plain mortar. Blastspar only makes it wider and harder: it still breaks no rock.
- Bolts, Double Trigger: as the plain weapon, but every other bolt and every third pellet leaves cells behind.

 Iron and coal carry the prices, because those pile up in the Vault; none asks for blastspar, the brake on Hearth 4.

Measured with `GunBench`, hazard 2, 6 worlds, seconds for the crowd / one lodeback / one rimeback. The nozzle lets go for 12 of every 45 ticks; the rods of the fence stand before the fight begins, so its numbers are the best case.

| | Forge 2 | Forge 5 |
|---|---|---|
| Rivet Gun / Through Bolts | 11.5, 3.7, 5.9 / 5.2, 4.8, 5.1 | 11.0, 2.8, 3.8 / 5.5, 3.0, 4.8 |
| Scattergun / Double Trigger | 10.9, 10.7, 6.1 / 10.0, 13.4, 6.3 | 7.4, 9.7, 5.4 / 8.8, 13.4, 5.2 |
| mortar / Air Fuse | 5.9, 4.8, 2.3 / 5.6, 4.8, 4.8 | 5.9, 3.1, 2.3 / 5.9, 3.0, 4.8 |
| Cinder Sprayer / Raw Nozzle | 3.5, 16.2, 3.6 / 5.4, 11.1, 4.8 | 3.0, 14.8, 3.0 / 5.2, 9.6, 4.1 |
| Cryo Lance / Icicle Press | 4.5, 5.4, 11.3 / 18.1, 3.4, 4.8 | 2.5, 4.1, 8.7 / 15.1, 2.6, 4.8 |
| Arc Coil / Fence Rods | 6.2, 4.7, 7.5 / 4.4, 4.4, 5.9 | 4.0, 3.3, 4.7 / 3.6, 3.4, 4.4 |

The same with one loaded magazine first, Forge 2:

| | no ore | Fire | Jump | Burst | Frost |
|---|---|---|---|---|---|
| Through Bolts | 5.2 / 4.8 / 5.1 | 4.8 / 3.7 / 2.0 | 5.2 / 4.8 / 5.1 | 5.5 / 5.8 / 2.5 | 4.9 / 2.8 / 5.1 |
| Double Trigger | 10.0 / 13.4 / 6.3 | 4.9 / 11.1 / 2.7 | 7.0 / 13.4 / 6.3 | 5.9 / 13.6 / 2.8 | 11.3 / 18.5 / 6.3 |
| Air Fuse | 5.6 / 4.8 / 4.8 | 5.2 / 4.8 / 2.1 | 5.4 / 4.8 / 4.8 | 5.9 / 4.8 / 5.8 | 5.8 / 3.4 / 4.8 |
| Raw Nozzle | 5.4 / 11.1 / 4.8 | 5.1 / 6.6 / 3.4 | | | |
| Icicle Press | 18.1 / 3.4 / 4.8 | | | | 9.3 / 3.4 / 4.8 |
| Fence Rods | 4.4 / 4.4 / 5.9 | 3.9 / 3.9 / 2.4 | 3.4 / 4.4 / 5.9 | | 3.4 / 3.8 / 5.9 |

Frost in the Double Trigger costs time in this arena, because the player there never takes a step: the body stands frozen where the first pellets caught it, near the end of the reach. What it buys is that the body does not come closer.

Rule for tuning: no fitting beats its plain weapon by more than a quarter in all three fights, and none loses all three.

Prices against the pace of section 6, in a purchase simulation with 75% won runs and the income counted around the bot: with every fitting bought as soon as possible Hearth 3 and 4 come at most 0.1 runs later; with 60% of that iron and coal up to 0.7 runs, with half of it up to 1.8 and 3.2. The older income table, which holds about a third of that iron, would give up to 3 and 10. So if people bring home much less than the bot, these prices are the first thing to lower, and `Goals` names a fitting only when no building can be bought.

A bought fitting stands in `Profile.unlocked`, the one in use in `Profile.loadout` under `fit.<weapon id>`. The save format is unchanged: 0.1.0 and 0.2.0 skip both.

### 11.3 Packed magazines

The Forge gives 0 / 1 / 2 / 2 / 3 pockets by level (`Stat.POCKETS`). On the first contract its panel names neither pockets nor fittings. At its panel a pocket takes a magazine with one of the loads, at the price of 11.1, **paid by the Vault**. A pocket belongs to no weapon: LOAD uses it before ore from the bag, and it goes in within 0.5 s.

- Emptying or changing a pocket at the base gives the price back in full. So does the end of a run at the base for what was not used. Neither counts as brought home, and a loaded magazine never turns back into ore, so banked ore cannot be carried in circles to fill a quota.
- Dead or lost below, the packed ones are lost like the bag.
- They can be packed again whenever one is home, also between two shifts of the siege; the Ascender is a good moment to think of it. During a shift the Forge is closed.
- In the panel each pocket is a tile: a press takes the next load the Vault can pay, in the order of 11.1, then none. It shows the price, and what comes back.

Measured with `StandSiege` on eight hauls that reached the siege (T2 seeds 211 to 214, T3 211, 212, 213 and 215), all pockets used in it: the bot and the script that only walks to the weights won 8 of 8 with and without them; the one that never moves its feet 5 without, 6 with. If they ever win more than one siege in eight more, lower the pockets to 0 / 1 / 1 / 2 / 2.

## 12. Tools and structures

### 12.1 Tools

| Id | Name | Stats | Unlock |
|---|---|---|---|
| `tool.drill` | Drill | reach 28, disc radius 9 swept from the body towards the aim point, so near rock goes first, 1100 E/s, 25 damage/s; no fuel. A 16 px tunnel advances about 69 px/s in loam, 23 in stone, 14 in basalt | start |
| `tool.fabricator` | Fabricator | places structures within 64 px; shows a pixel ghost; dismantling refunds 50% to where it was paid from: the bag's share drops as nuggets, the Vault's goes straight back to the Vault and never counts as brought home | start |
| `tool.satchel` | Satchel Charge | sticks; press again to detonate; 100 damage, radius 26, 40 E per cell; 3 charges, one returns every 20 s | Workshop 1: 50 Fe, 30 Co |
| `tool.siphon` | Siphon | sucks any liquid at 500 cells/s from 48 px, tank 400 cells of one liquid, sprays at 600 cells/s; molten gold can be stored straight into the bag at 4 units per 32 cells (the 200% yield) | Workshop 2: 80 Fe, 40 Co, 20 Au |

**Siphon control.** One key does both, decided when F is pressed and kept until it is released: if the aim point is within 6 px of liquid the tank can take (any liquid when empty, else the same one, and not full), it sucks; otherwise it sprays. Molten gold goes to the bag, except in `msn.crucible`, where it fills the tank first.

**Satchel control.** F throws a charge; while one is stuck, F detonates it instead.

### 12.2 Structures

Paid from the bag. They persist until the expedition ends. A bore rig drops what it holds as nuggets when the player comes within pickup radius.

| Id | Name | Cost | Size | Effect | Health | Limit | Drafting level |
|---|---|---|---|---|---|---|---|
| `str.platform` | Platform | 1 Fe | 24 x 2 | one-way floor; snaps to neighbours; free if the player has no Fe (one per 10 s) | 40 | 80 | start |
| `str.bulwark` | Bulwark | 4 Fe | 8 x 24, rotates | blocks enemies, lava and water; acid eats it slowly | 200 | 30 | 1 |
| `str.turret` | Rivet Turret | 12 Fe, 4 Co | 12 x 12 | 7 damage, 4/s, reach 130, needs line of sight | 100 | 4 | 1 |
| `str.smelter` | Smelter | 10 Fe, 6 Co | 16 x 12 | heats radius 40 for 90 s: melts gold and ice, lights coal | 100 | 3 | 2 |
| `str.bore_rig` | Bore Rig | 20 Fe, 8 Co | 16 x 16 | mines ore within 30 px at 40 cells/s, 100% yield, holds 40 units; soaks blastspar itself; draws the swarm | 150 | 2 | 3 |
| `str.relay_gate` | Relay Gate | 30 Fe, 10 Au, 10 Rg | 24 x 24 | a player-placed teleporter, powered at once, except while the Deep is awake (section 14) | 200 | 1 | 4 |

## 13. In-run level-ups

Glimmer needed for the next level:

| Level | 1 | 2 | 3 | 4 | 5 | n |
|---|---|---|---|---|---|---|
| Glimmer | 6 | 10 | 20 | 24 | 28 | `12 + 4 x (n - 1)` |

The first two are cheap, so that a card comes within seconds of the first ore. Every fifth level (5, 10, 15) deals rare or better. **Glimmer comes by itself, ore does not**: glimmer flies from twice the pickup radius, and in the siege from 400 px once it has lain for 40 ticks. Sweeping up ore stays a decision. (Measured before: 40 to 65 of 130 to 165 glimmer picked up on a first contract, now 95% and more; the bot ends it at level 7 or 8 instead of 3 or 4.) In the siege a further hand of cards opens 4 s after the last one at the earliest, so that cards do not chop up the fight; none is lost, and all that wait open when the siege is over. A level also heals 15. Kills give their cost; every 4 units mined give 1. (Measured with 14 + 5 x (n - 1): a run of the bot ended at level 4 to 12, too few choices for a build.)

The game pauses and offers 3 different upgrades. Rarity weights: common 60, rare 30, epic 10. Picks last until the expedition ends. If fewer than 3 are left, the gap is filled with `up.field_ration`.

- **No dead cards.** A card that builds on gear is offered only with one of its items equipped at that moment (`UpgradeDef.Needs`): Demolitionist and Clean Break with the mortar or the satchel, Combustor and Cold Snap with the rivet gun, scattergun, mortar or arc coil. Foreman needs a Drafting Hall or Ramparts.
- **Reroll**: once per run, more with the Hearth. It never shows the same three cards again while there are three others.
- **Skip**: takes none of them and heals 20.

| Id | Name | Rarity | Ranks | Effect per rank |
|---|---|---|---|---|
| `up.hot_loads` | Hot Loads | common | 3 | +15% weapon damage |
| `up.quick_hands` | Quick Hands | common | 3 | +12% fire rate, -15% reload time |
| `up.deep_mags` | Deep Magazines | common | 2 | +30% magazine |
| `up.diamond_bit` | Diamond Bit | common | 3 | +20% drill E/s |
| `up.wide_bore` | Wide Bore | rare | 2 | +2 drill radius, +15% E/s |
| `up.iron_lungs` | Iron Lungs | common | 1 | +8 s air, smoke and steam do nothing |
| `up.thick_hide` | Thick Hide | common | 3 | +20 max health, heals 20 |
| `up.light_boots` | Light Boots | common | 2 | +10% walk speed, +10% air accel |
| `up.big_tank` | Big Tank | common | 3 | +0.5 s jetpack fuel |
| `up.deep_pockets` | Deep Pockets | common | 2 | +30 bag |
| `up.magnet` | Lodestone | common | 2 | +20 pickup radius |
| `up.fireproof` | Asbestos Weave | rare | 2 | -40% damage from fire, lava and burning |
| `up.combustor` | Combustor | rare | 2 | hits have a 25% chance to ignite |
| `up.cold_snap` | Cold Snap | rare | 2 | hits have a 25% chance to chill for 1 s |
| `up.conductor` | Conductor | rare | 1 | kills arc 15 damage to 2 enemies within 60; what an arc kills arcs once more at half damage, then it ends; at most 6 arcs from one kill; wet enemies always take the full 15 |
| `up.demolitionist` | Demolitionist | rare | 2 | +25% explosion radius, -50% self-damage from explosions |
| `up.clean_break` | Clean Break | rare | 1 | explosions recover 85% of ore; blastspar 60% |
| `up.prospector` | Prospector's Eye | rare | 1 | ore veins within 220 px glow through rock |
| `up.rich_seam` | Rich Seam | rare | 2 | +12% ore yield |
| `up.foreman` | Foreman | rare | 2 | structures +40% health; turrets, rigs and smelters work 30% faster |
| `up.blood_iron` | Blood Iron | epic | 1 | every 10 units mined heal 2 |
| `up.ember_heart` | Ember Heart | epic | 1 | while burning: +40% damage, and burning cannot take you below 15 health |
| `up.exhaust_burn` | Exhaust Burn | epic | 1 | the jetpack fires flames downward: 40 damage/s, lights and melts |
| `up.rock_shield` | Rock Shield | epic | 1 | every 200 cells dug grant 1 shield point, up to 25 |

**Overclocks** change how one weapon works. Epic, one rank, offered only with that weapon equipped and from run level 3.

| Id | Name | Weapon | Rule |
|---|---|---|---|
| `up.oc_rivet` | Live Rivets | Rivet Gun | a rivet stuck in rock stays charged for 3 s and strikes the nearest enemy within 28 px for 8 arc every 0.5 s; at most 12 charged, the oldest goes out first; lights methane |
| `up.oc_scatter` | Shrapnel | Scattergun | one more pellet for every 20 cells of powder or liquid blown away, at most 6 |
| `up.oc_mortar` | Cluster Shell | Mortar | three shells 0.12 rad apart, each with radius 11 and 45% of the damage |
| `up.oc_flamer` | Slow Burn | Flamer | what dies burning spills 14 cells of burning oil, which splash 3 fire damage and set light to those within 20 px; at most 5 splashes from one kill |
| `up.oc_cryo` | Shatter | Cryo Lance | a frozen enemy that dies bursts: 40 cold damage and chill within 30 px; the next burst comes a tick later, at most 5 from one kill |
| `up.oc_arc` | Conductive | Arc Coil | chains to 6 instead of 3 and does not weaken on wet enemies |

Measured with `OverclockBench` (20 skitterlings and 3 borers in the arena, one in four wet, hazard 1 to 3, no other cards): how much faster the crowd is gone than with the same weapon alone. Live Rivets 50/34/24%, Shrapnel 22/14/14%, Cluster Shell -1/8/22%, Slow Burn 21/21/35%, Shatter 7/47/69%, Conductive 33/42/11%. A scripted player aims at the nearest enemy, so these are orders of magnitude, not a judgement of feel. Changing damage, radius and spread of Cluster Shell and Shatter by up to half hardly moved their numbers: at hazard 1 the mortar already kills the crowd as fast as it arrives, so this arena cannot tell what Cluster Shell is worth. Judge both by playing before changing them.

**Pairs**: two cards owned make a third. Epic, one rank. The next hand after the second half has the pair in its last place for certain, once; if it is left it is a card like others. While one half is owned, the other comes three times as often within its rarity. A half says on its card what it belongs with, but only if the other half is owned or can be dealt with the present gear (`Upgrades.pairsOf`).

| Id | Name | Halves | Rule |
|---|---|---|---|
| `up.steam_burst` | Steam Burst | Combustor, Cold Snap | fire on a chilled or frozen body, or cold on a burning one, ends both and bursts: 18 damage within 24 px, 20 cells of steam, at most once in 0.3 s. Any fire or cold that comes with a hit counts, a rimed one's death too |
| `up.live_water` | Live Water | Conductor, Cold Snap | the chilled conduct like the wet; whatever dies over water within 10 px, unless a card's effect killed it, puts the pool under current: 15 damage to all in it but the player, at most once in 0.5 s |
| `up.quarryman` | Quarryman | Wide Bore, Rock Shield | a rock shield that held 5 or more and breaks flies off as 12 stones of 12 damage. They strike no sparks, so they never light gas |
| `up.scorched_soles` | Scorched Soles | Exhaust Burn, Asbestos Weave | while the player touches flames, flames and burning do not hurt and fill the jetpack by 0.6 s a second. Lava and embers hurt as ever |
| `up.deep_charge` | Deep Charge | Demolitionist, Clean Break | every 20 units of ore won by blasts give back a satchel charge, or a mortar shell if none is missing |

Measured like the overclocks, hazard 2, 12 worlds, seconds without and with the pair but with both halves. Steam Burst: Rivet Gun 13.0 / 11.6, Scattergun 10.0 / 7.4, with two ranks of each half 11.2 / 7.8 and 10.5 / 6.3 (67% faster, the most of all; with 25 damage it was 91%). Live Water over a pool: 5.7 / 5.2 and 3.7 / 3.0, with two ranks of Cold Snap 4.0 / 2.9; without water next to nothing. Quarryman with a point of shield every quarter second: 15.8 / 14.2 and 11.8 / 10.3.

`up.field_ration` (filler, not counted in the 35): heals 30 and gives 10 Fe.

### Veins and chains

Two short goals that keep finishing. Both pay a little glimmer where it happened.

- **Kills in a row** (`KillChain`). Each kill within 2.5 s of the last adds one, else the chain ends without a word. The 5th, 10th, 20th, 35th and 50th pay 1, 2, 3, 4 and 5 glimmer, after that every 25th pays 3. Only if the player fired, drilled or used the tool within the last 2.5 s: idling behind turrets pays nothing.
- **Vein cleared** (`VeinTally`). A vein pays 2 + its tier, once, when at most 8% and at most 40 cells of its ore are left and the player won at least 60% of what is missing, by any method; gold that melted counts unless the lava front did it. What burnt, was eaten or drowned pays nothing. Veins with fewer than 60 cells do not count.

Measured with `PayoffBench`, bot, no aid. First contract, seeds 201 and 301 to 304: 10 to 21 glimmer from chains and 9 to 12 from 3 or 4 veins, together 22 to 33 (27 on average) of 56 to 107 picked up. Tier 2 haul, seeds 301 and 302: 54 of 242 and 56 of 264. Most of the chains come in the siege. Blows of three and more are rare with the rivet gun (none in four of the five).

## 14. Teleporters

- **Placement**: 2 gates per biome, 8 in all. `gate.t1_a` to `gate.t4_a` stand on the main route in the upper third of each biome; `gate.t1_b` to `gate.t4_b` lie off the route in the lower third, at least 500 px away horizontally. `gate.base` at the Gatehouse is always powered. Each has a bedrock plinth and a cleared 64 x 64 room (the ring is 58 px) that liquids are kept out of.
- **Finding**: gates hum and cast a teal light 160 px beyond their room; a compass arrow points to the nearest undiscovered gate once the player is in its biome.
- **Told by a lectern** (section 5): `gate.tN_b` counts as found and starts half cranked.
- **Powering**, either way: feed fuel (20 units, any ore, coal counts double) for instant power, or **crank** it by staying within 40 px for 20 s, which makes noise.
- **A relay gate** (`str.relay_gate`) has power as soon as it stands. The Deep puts it out like the others, and one built in the surge or the siege starts dark. It is the player's own and turns easily: cranking takes half the time. Building one before the contract is done, near the last vein, is the fast way out, if the player can hold the place.
- **The first one is free.** On the first expedition the guild pays for the first gate the player wakes: E powers it at once, with an empty bag too, and neither bag nor quota change. Cranking a gate uses the gift up, and in the surge nobody pays. For every later gate the panel shows what an ore takes from a haul: "Quota 122 > 102".
- **Use**: stand on it, press E, choose any powered gate on the map; 1.5 s channel, broken by damage except on the first expedition; 8 s cooldown. Enemies cannot use gates. Arrival pushes enemies within 40 px away and gives 1 s of invulnerability.
- **Broken network** (`cond.broken_gates`): no gate takes fuel, it has to be cranked. Once the Deep is awake a cranked gate leads only to the nearest living gate of the layer above (a layer without one is skipped), and from the first layer to the base; that gate is dark and has to be cranked in turn. The base gate and the recall stay as they are, and walking is always possible, so nobody is trapped.
- **Emergency recall** (`sys.recall`): hold H for 5 s anywhere, not while taking damage. Takes the player to the base and drops half of the carried loot for good (never the mission crate). Cooldown 180 s. Disabled during the surge.

## 15. Finale: surge, tide, siege

Run states: `BRIEF -> DEPLOY -> OBJECTIVE -> SURGE -> SIEGE -> EXTRACTED`, with `FAILED` and `ABANDONED` as the other ends. If the player is already in the safe zone when the objective completes, SURGE is skipped and the siege needs 100 s instead of 75.

1. **Warning.** At 80% of the objective the ground rumbles and the HUD says "Finishing this will wake the Deep". The player decides when to finish.
2. **Surge** (`evt.surge`). All gates lose power. They can be restarted only by cranking, with the Gatehouse crank time (half of it for a relay gate, also one built now). The director switches to permanent Build at x1.1.
3. **Ember tide** (`evt.ember_tide`). A lava front starts at y = min(6000, player y + 700). It waits max(10, 40 - gap / 22) seconds, where gap is its distance to the player, so the player always has at least 40 s where they stand. Then it rises 22 px/s (26 in contracts of tiers 3 and 4, and 4 more for every embershard on the back), slowing down to 4 px/s as it gets from 480 to 130 px behind the player and to 2 px/s at 40 px, and stops at y = 640. **Nobody drowns without a mistake:** the nearer it is, the slower it follows. A steady climb on foot with the starting tank, digging where that is the way, makes 14 px/s in the median and 8 in the slowest of 24 climbs (`ClimbBench`, tiers 2 to 4), and has half minutes that gain nothing: from 130 px such a half minute is survived. Three embershards on the back did not make that climb slower. With a full bag of Heavy ore the median is 15 px/s too, but 2 of 12 climbs, both in tier 2, made only 4 and 5.5. Submerged gates are dead. The front is drawn as a glow with falling ash well before it arrives. Contact counts as lava. A steady climb beats it on any route; whoever stops within 130 px of it is caught after about a minute.
   **Embershards** put a price on the nearest gate. After the waking the heat opens up to three beside the open way home: 220 to 460, 470 to 780 and 790 to 1150 px above the player, in the wall of a cave 48 to 190 px aside, or else in a pocket of 56 to 95 px that opens in the wall of the way. None within 200 px of a gate, in the hall of a short way, less than 330 px under the base or on the first expedition. Each place is checked: from it the way home needs no digging, on a tank that lifts 150 px. If there is no such place, there are fewer. One sits in a crust of soft clay (radius 6 px); once 65% of it is gone, whoever is within 28 px has it. Each carried shard takes 5% off the tank, brings 8 points of enemies at once and makes the far tide faster. It pays 25% of the reward table (times Hazard and condition) at boarding: all three 0.75 tables, between one shift of overtime (0.375) and two (0.875). Death pays nothing. The tide takes those it reaches, and whoever starts the Ascender leaves the rest behind. One sings every 2 s within 420 px.
4. **Siege** (`evt.siege`). At the base, start the Ascender with E. It charges for 75 s (60 s on the first expedition; otherwise 100 s for whoever was at home already and had no climb) while the safe zone is down. Leaving the 420 px base pauses the charge, and with it the acts. Director budget: 1.1x the current rate, at least 100 points in 75 s, using the tier factors of the contract's tier. It has **three acts**, a third of the charge each. The seed draws two different ones from the first five below, and the last is always "all"; the plan is announced when the Deep wakes and stays under the contract panel on the way home, so that it can be prepared for. The first expedition always has one side, heavy, all.
   - **One side**: everything comes from one side, drawn from the seed (rate x1.0, "They come from the left").
   - **Heavy**: the heavy ones of the contract's layer with a few skitterlings (x0.85, "Something heavy is coming": T1 borers and one lodeback, T2 spitters, T3 rimebacks, T4 magmaws; no lodeback on the first expedition; they come however early it is).
   - **Nests**: three Slag Nests land on the roofs, left, right and in the middle, with some skitterlings. Left alone they go on into the next act, until all 24 are out.
   - **Sappers**: four pairs, 5 s apart, from alternating sides, with skitterlings.
   - **Balloons**: two lines of four, 6 s apart, the second from the other side, with skitterlings.
   - **All**: the normal mix from both sides of the surface and from below (x1.0, "All of them now"; x1.15 would keep the sum exactly, but the bot lost more sieges in tier 3). Nests, sappers and balloons are paid from the same purse as everything else.

   Before the second and third act the horn sounds and nobody new comes for 4 s; the points earned meanwhile are kept. The player has to survive and stay, not clear the field. Ramparts and the player's own structures matter here; the bank may pay for structures.

   **Counterweights** make the player move. Two hang on posts, 150 px left and 104 px right of the middle of the base. Both are left of the Ascender (168 px right), so the texts call them the far and the near one. 4 s into each act one sticks: in the first the one on the side drawn from the seed, where "one side" comes from, in the second the other, in the last the one on the side with more enemies. Then the charge runs at half speed until the player has stood within 24 px of it for 3 s in all; leaving loses nothing. It then falls on whatever is within 28 px (30 damage and a push, never the player) and pulls the charge on by 3 s. Meanwhile the director earns 75%. Only one is stuck at a time. Ignoring them costs time and never the run by itself. The first expedition gets one, in its second act, with a line of the guide; overtime has them from the third shift on. (Measured with `StandSiege`, seeds 401 to 403 in tiers 1 to 3: a player who never moves needs 129 to 146 s instead of 75 s, or falls; one who walks to the weights 73 to 76 s.)
5. **Overtime.** When the charge is up, nobody new comes any more (the director is off), and the player may board or stay as long as they like. Not on the first expedition, a bell stands 34 px left of the Ascender: E starts a shift of 30 s, whose clock runs only while somebody is at the base. During a shift nobody can board. Shift n plays an act drawn from all six (from three before the third contract, 17.1), never the same twice in a row, at a rate x (1 + 0.18 n). Every finished shift adds to the pay at boarding (no Seals): 15% for the first, 20% for the second and 25% for each later one of 2.5 x the reward table of the tier, times Hazard and condition, the same for every contract and rounded once. The bell names the amounts. (It was 15% of the contract's own reward: 6 iron on a tier 2 haul, against 15 now.) The guild pays for six shifts, 3.4 tables in all (ten paid 5.9 in five minutes, more than most contracts); the bell can be rung after that, but says that there is no more pay. (Measured without healing after the siege, seeds 171 to 174 in each tier: 14 of 16 bases fell in shift 2 to 18, but 2 still stood after 25, which would have paid 15 tables in 13 minutes.) Every second one brings a free card, rare or better from the sixth on. Death loses the bag and all pay, the extra included; the mission crate is in the Vault since the end of the siege. (Measured with full healing, 3 worlds a tier: shift 1 brings about 50 enemies in 30 s against about 100 in the 100 s of the siege, shift 2, the heavy one, about 20, shift 4 about 60. The base of tier 4 holds puddles of lava by then, which do nearly all the damage there. Without healing after the siege a bot that never dodges fell in shift 4 to 10 in tier 1, 2 to 6 in tier 2 and 1 to 6 in tier 4, 4 worlds each, so nobody rings for ever.)
6. **Extraction.** Board (E). The bag is banked, the reward and Seals are paid, and the summary shows ore by method (drilled, melted, blasted, lost to fire), kills and the seed.

## 16. End states and soft-lock prevention

| End | Trigger | Kept | Lost |
|---|---|---|---|
| `EXTRACTED` | boarded the Ascender | everything, reward, Seals | - |
| `FAILED` | health 0 with no revive | bank, buildings, recipes | bag, mission crate (unless the siege is over), contract |
| `ABANDONED` | "Leave early" at the Ascender, or quitting mid-run (with a warning) | bank, buildings, recipes; bag too if at the base | contract; the bag if not at the base |

Expeditions cannot be resumed. The save is written on every banking, purchase and run end, so a crash counts as `ABANDONED`.

| Risk | Rule that prevents it |
|---|---|
| Out of ammunition | plain rounds are endless; ore loads and packed magazines come on top and are never taken by themselves |
| Stuck in a pit or sealed in | drill needs no fuel, jetpack always recharges, free platform every 10 s, recall |
| No fuel for a gate | cranking is always free |
| Mission ore burnt, eaten or flooded | `sys.vein_guard`: if ore of the target type left in the biome falls below 1.5x what is still needed, a new vein of 400 cells is placed in solid rock 200 to 500 px from the player, off screen, with a rumble and a map mark |
| Gold or water lost in other contracts | half-value solid gold in the crucible; boilers and vents condense water; vein guard also covers gold |
| Broken objective object | crucible cannot be destroyed; boilers stall and can be repaired; a vent under a lid goes cold all the same, one cell at a time, and once choked it stays so |
| Boss cannot be hurt without cold | the venting window every 22 s |
| Ember needs water the player lacks | dry drilling still yields 40% |
| Tide catches a stuck player | the tide pauses for 15 s, once, if the player is within 100 px of it and has not moved 40 px in 5 s |
| Bank empty and gear weak | T1 contracts are always playable with the starting gear, which never costs anything |
| Hearth blocked by Seals | the board always offers a `msn.haul`; Seals are never spent |
| Need a low-tier ore late | the tier of one board slot can be set by the player to any unlocked tier |
| Heartstone spent or missed | the queen contract is always on the board while Hearth is 4 or higher |
| Save damage | previous save is kept as a backup and loaded if the main one fails to parse |

## 17. Onboarding

### 17.1 The guide

On the first expedition a panel under the contract shows one step at a time, with a bar where progress can be counted and one arrow to where it is done; all other arrows are hidden, also at the base while a step has none. Steps: legs, shaft, drill, 40 ore, gate, bank, purchase, quota, flight, Ascender, siege, boarding. If the Vault can pay for something at the start (after a first death), the purchase comes first. "Defend yourself" interrupts them while an enemy is near and fewer than 3 have died (a glutton does not count); it gives way within 60 px of a gate, for good once a gate has power, and after 12 s. "Hold the base" counts the waves of the siege, a third of the charge each, with a bar. "A chest" does the same while a closed cache is within 200 px, until it is 260 px away, open, or enemies are near. The world of a first expedition has a cache within 330 px of its first gate (measured: 40 of 40 worlds, 10 of 40 before). The guide only looks on: steps that are already done, or no longer matter, are skipped, and doing a later step proves all before it (who has dug 150 cells or is 50 px down needs no word about walking). Hints about single ores wait until "Fill your pockets". Switching hints off switches it off. Before the first drop the loading screen shows four lines and waits for a key. After a loss the summary names the cause, what helps against it and what hurt most. Every wound carries its cause and direction (`GameEvent.PlayerHurt`), and the amounts add up to the health and shield lost. The handbook (`HandbookScreen`) is on the title and in the pause menu.

**One thing at a time.** What an expedition holds depends on the contracts brought home before it (`Novelty`, handed to the run as `RunSetup.practice`), so the same setup plays out the same. A lost run holds nothing new back and brings nothing new.

| Contracts done | New |
|---|---|
| 0 | the ground rules, one stuck weight in the siege |
| 1 | ore loads (11.1); short ways and old works in the first layer, the side job; a weight in every act |
| 2 | conditions on the board, Choke the Vents, coats, new acts of the siege and the plan that tells of them |
| 3 | embershards, scouts |

Until then the siege and overtime have the three acts of the first one. Scenarios, tests and the bench see everything unless they say otherwise. Landings, vents and scouts also need tier 2, so Hearth 2.

### 17.2 What to buy

`Goals` says it the same way everywhere, in a fixed order: Hearth, Medbay, Forge, Vault, Workshop, Drafting Hall, Gatehouse, Ramparts. In runs without the guide one line and one arrow lead there for 25 s of every stay at the base: "You can afford the Medbay: 10 more health". Buildings say in front of them "Forge: level 2 ready", or as a goal "Forge 2: after Hearth 2", "Forge 2: 40 iron and 20 coal to go". On the first expedition only what can be bought is offered; at any other building nothing shows for a second, then its name with a lock, "Look at the Forge", and not in the surge or the siege. Every won contract ends with the offer or the nearest goal: "1 more Seal and 9 coal: Hearth 2" (nearest: least ore missing, a Seal counting as 60). Fittings come last: one is named, "You can afford Through Bolts at the Forge", only when no building can be bought, the Medbay stands and its weapon is carried.

### 17.3 Hints

A hint has 15 s of screen time per run, then makes room for the next.

Hints about ore, drill, bag, building and satchel show only before the Deep wakes. Those about a single ore take at most 5 s at a time and come twice a run, at least 20 s apart, and never while an enemy is near.

News at the top stands on a dark strip between the panels, with large text below those at the left, two lines at most (`Notices`). Warnings of waves, siege and the waking come first and push praise out; of praise one line shows at a time and two may wait. What explains something new (a layer, an old work, a coat, the embershards) comes one line at a time and never beside a warning: it waits for up to 12 s, and one that a warning cut short in its first 75 ticks comes again.

Below the contract panel stand at most three lines, two with large text once the Deep is awake, one beside the guide; what finds no room is left out. The order is: the current step (for 10 s, for as long as it changes in boilers, crucible and vents, and in the siege), embershards with what they pay in all, the plan of the siege, the side job, short tasks. In the siege short tasks go before the side job. With large text no short task shows on the way out, and a feat waits until no news is on the screen.

One line at a time, bottom centre, never pausing. Each is shown until done, then never again. They can be turned off.

| Id | When | Text | Done when |
|---|---|---|---|
| `hint.move` | first spawn | A/D to walk, Space to jump, hold Space to fly | flew 40 px (the step of the guide: 24) |
| `hint.drill` | near the shaft | Hold right mouse to drill | 100 cells dug |
| `hint.fork` | a sign of a short way within 170 px | Two ways: the one with the sign is shorter, and dangerous | that sign left behind |
| `hint.ore` | iron within 80 px | Ore glints. Drill it, then walk over the nuggets | 5 units carried |
| `hint.shoot` | first enemy on screen | Left mouse to fire | first kill |
| `hint.swap` | magazine empty, an enemy close | Empty? Q takes the other gun | swapped twice |
| `hint.pocket` | a packed magazine along, an enemy near; from the second contract on | C loads a packed magazine at once | one used |
| `hint.load` | ore for a load in the bag, an enemy near; from the second contract on | C loads coal: the next magazine burns (or the ore at hand: leaps, bursts, freezes; a stream reaches further) | a loaded magazine is in |
| `hint.gate` | first gate found | Feed it ore, or stand by and crank it. Cranking is loud (in a broken network or once the Deep is awake: Stand by the gate to crank it. Cranking is loud) | gate powered |
| `hint.bag` | bag at 70% | Bag filling up. Loot is only safe at the Vault: take the gate home | loot banked |
| `hint.coal` | first coal within 80 px | Coal burns. One spark sets the vein alight | 5 Co carried or 40 coal cells burnt |
| `hint.build` | first structure recipe | B to build. Structures cost ore from your bag | first placement |
| `hint.gold` | first gold within 80 px | Gold melts. It pays double if you siphon it | 5 Au carried |
| `hint.blastspar` | first blastspar within 80 px | Heat sets it off. Wet it, or tap the drill | 5 Bs carried or first detonation |
| `hint.rimeglass` | first rimeglass within 80 px | Fire ruins it. Explosives do not | 5 Rg carried |
| `hint.ember` | first ember within 80 px | Too hot to drill. Quench it first | 5 Em carried |
| `hint.wake` | objective at 80%, first time | Finishing this will wake the Deep. Know your nearest gate | surge starts |
| `hint.siege` | first arrival at base in surge | Start the Ascender and hold the base | extraction |
| `hint.recall` | 40 s without 40 px of movement, outside the base; time near an unfinished boiler, crucible or vent, near enemies or at a crank does not count | Stuck? Hold H to recall. It costs half your bag (a quarter from Gatehouse 4) | recalled or moved |
| `hint.board` | siege over, outside the base | You have won. Board the Ascender to be paid | never: it is news |
| `hint.siphon` | siphon in hand, water or molten gold within 80 px | Hold F at water to fill the siphon, elsewhere to pour | poured something |
| `hint.boiler_coal` | boiler within 170 px without coal | A boiler wants coal first. E puts it in | coal is in |
| `hint.boiler_water` | boiler with coal, without water | Now water: pour it in, or dig it a channel | tank is full |
| `hint.boiler_hold` | boiler lit or stalled | Stay close until it holds. Drill it if it stalls | it holds |
| `hint.pour` | crucible within 170 px | Molten gold pays more here than thrown nuggets | poured from the siphon there |
| `hint.vent` | open vent within 170 px | Water or cold puts it out. Or cut the grate and stand clear | one is choked |
| `hint.satchel` | satchel in hand, outside the base | F throws a charge, once more sets it off | set one off |

### 17.4 Assists

A tab of the settings, with the line "Nothing is locked or lost by using these":

- **Damage taken**, 50 to 100% in steps of 10: a factor on everything that hurts the player. Part of `RunSetup`, so a run stays repeatable; a change counts from the next expedition.
- **Game speed**, 60 to 100% in steps of 10: the client leaves out ticks, evenly spread, and keeps the presses of those it left out (`Pace`). The simulation does not know. Scenarios, captures and the control mode always run at 100%.

The summary names them in small print: "Assist: damage 50%, speed 80%". They change no reward.

## 18. What must never go

The ore reactions of section 4, the gates, the tide, the siege, and every soft-lock rule of section 16. The rest of the game leans on them. Nothing else depends on shrines, Hazard levels, the relay gate, the Arc Coil running through iron, rimebacks freezing lakes, The Pour, short ways, old works, landings, embershards or scouts.

## 19. Guild commissions

Small goals besides the contracts, each done once (`Commissions`). Three are active: the first three unfinished ones of this order that the Hearth allows. Those active when an expedition starts are the ones it counts for. `CommissionTracker` judges them from events and state; it changes nothing in the run but the profile.

| Id | Name | Goal, within one expedition | From Hearth |
|---|---|---|---|
| `com.home` | Heavy load | 250 units brought home | 1 |
| `com.side_job` | The extra mile | a contract completed with its side job | 1 |
| `com.caches` | A nose for chests | 3 caches opened | 1 |
| `com.shrine` | Old faith | a shrine used | 1 |
| `com.unhurt` | Steady hands | a contract completed without ever being below 25% health | 1 |
| `com.melt_gold` | Clean pour | 40 units of gold molten, whoever collects it | 2 |
| `com.blast` | One good bang | 8 kills with one explosion | 1 |
| `com.fire` | Slow roast | 40 enemies killed while they burn | 1 |
| `com.quick` | Six minutes | a contract completed in less than 6 minutes | 1 |
| `com.on_foot` | On foot | a contract of tier 2 or more without a gate or the recall | 2 |
| `com.conditions` | All weathers | contracts under 3 different conditions, over any number of expeditions | 1 |
| `com.quench` | Three cold baths | the Mother Furnace quenched 3 times in one fight | 4 |

- Each pays 60 Fe and 30 Co into the Vault the moment it is done, from Hearth 3 also 30 Au. No Seals.
- **4 done**: one more reroll in every expedition. **8 done**: a free card when leaving the base, every time.
- The profile keeps them in `records`, together with the conditions won under (`won.*`) and the best time in seconds of every contract, tier and Hazard (`best.*`). The first expedition has no best time, because its quota is smaller. A save without records loads with none; the version stays 1.
- Shown on the contract board (a tab with the three active ones), in "Upgrades and records" (all of them, and best times), as a notice with `sfx.commission`, in the pause menu with how far they are, and on the summary.

## 20. Feats and tasks

There is always a small goal that is nearly done, and a career that grows after a lost run too. Nothing here is daily, counts in a row over days, runs out, or scolds.

### Feats

Earned once and kept for ever (`Feats`, 41 of them). `FeatTracker` counts from events and state and changes nothing but the profile and the Vault.

| Group | Id (`feat.`) | Name | For | Grade | Counted as |
|---|---|---|---|---|---|
| First steps | `dig` | Breaking ground | Dig 200 cells of rock | bronze | `sum.cells` |
| First steps | `bank` | Money in the Vault | Bank 40 units | bronze | `sum.banked` |
| First steps | `gate` | Let there be light | Bring power to a gate | bronze | `sum.gates` |
| First steps | `building` | Home improvement | Buy a building level | bronze | `levels` |
| First steps | `win` | Signed and sealed | Complete a contract | bronze | `wins` |
| First steps | `level` | Growing into it | Reach level 5 in one expedition | bronze | `top.level` |
| Miner | `cells` | Mole | Dig 100,000 cells in all | silver | `sum.cells` |
| Miner | `hoard` | Mountain mover | Bank 2,000 units in all | silver | `sum.banked` |
| Miner | `full_bag` | Not one pebble more | Bank a full bag | bronze | `sum.full_bags` |
| Miner | `veins` | Clean sweep | Clear 5 veins in one expedition | silver | `top.veins` |
| Miner | `ores` | The whole collection | Bank all six ores | gold | `ores` |
| Miner | `melt` | Liquid assets | Melt 200 units of gold in all | silver | `melted` |
| Fighter | `hundred` | Hundred | Kill 100 in one expedition | bronze | `top.kills` |
| Fighter | `exterminator` | Exterminator | Kill 2,500 in all | gold | `sum.kills` |
| Fighter | `lodebacks` | Big game | Kill 10 lodebacks in all | silver | `sum.lodebacks` |
| Fighter | `chain` | On a roll | Kill 20 in a row | silver | `top.chain` |
| Fighter | `multi` | Five at a stroke | Kill 5 at once | silver | `top.multi` |
| Fighter | `burnt` | Well done | Kill 40 burning enemies in all | bronze | `sum.burnt` |
| Fighter | `weight` | Dead weight | Drop a counterweight on 8 enemies at once | silver | `top.weight` |
| Fighter | `scouts` | Hush | Stop 3 scouts before they call | bronze | `sum.scouts` |
| Fighter | `clean` | Hardly a scratch | Complete tier 2 or deeper, losing 40 health at most | silver | `sum.clean` |
| Builder | `structures` | Master builder | Set up 30 structures in all | silver | `sum.built` |
| Builder | `turrets` | Crossfire | Have 4 of your turrets standing at once | silver | `top.turrets` |
| Builder | `hearth_3` | Warm home | Raise the Hearth to level 3 | silver | `hearth` |
| Builder | `hearth_5` | Heart of the mountain | Raise the Hearth to level 5 | gold | `hearth` |
| Builder | `base` | Nothing left to patch | Raise every building to level 3 | gold | `base` |
| Explorer | `layers` | All the way down | Set foot in all four layers | silver | `layers` |
| Explorer | `gates` | Lamplighter | Bring power to 5 gates in one expedition | silver | `top.gates` |
| Explorer | `chests` | Finders keepers | Open 15 caches in all | silver | `sum.chests` |
| Explorer | `shrines` | Pilgrim | Use 5 shrines in all | silver | `sum.shrines` |
| Explorer | `works` | The old masters | Solve the old works of all four layers | silver | `works` |
| Explorer | `cards` | Full hand | Pick 10 cards in one expedition | silver | `top.cards` |
| Master | `tiers` | Four floors | Complete a contract in every tier | gold | `tiers` |
| Master | `hazard` | Danger money | Complete a contract at Hazard 3 | gold | `sum.hazard_3` |
| Master | `queen` | The fire is out | Kill the Mother Furnace | gold | `sum.queens` |
| Master | `shards` | Hands full of embers | Bring 3 embershards through one siege | gold | `top.shards` |
| Master | `shifts` | Overtime | Work 5 overtime shifts in one expedition | gold | `top.shifts` |
| Secret | `close` | By a hair | Board the Ascender with less than 5 health | gold | `sum.close` |
| Secret | `pacifist` | Not a shot | Complete a contract without firing a weapon | gold | `sum.no_shots` |
| Secret | `short_way` | Against the arrow | Escape up a short way while the lava climbs | silver | `sum.short_ways` |
| Secret | `vents` | All three ways | Choke three vents: by water, by cold and by draining | gold | `sum.vents_all_ways` |

- **Pay**, into the Vault at once: bronze 20 Fe 10 Co, silver 40 Fe 20 Co, gold 60 Fe and from Hearth 3 also 20 Au. No Seals and no stats.
- **Records** live in the open map `records` of the profile, so the format of the save stays at version 1: `feat.*` = 1 once earned, `sum.*` for totals over all expeditions, `top.*` for the best single one, `seen.*` for kinds of enemies killed. During a run the profile holds the records of before and the tracker what came on top. Both are added up when the run ends, however it ends. The profile is written when a feat is earned and at the end.
- An older save is paid at its next start for what it already has: contracts completed, building levels, the Hearth.
- Structures and turrets of the Ramparts do not count, only what the player builds. A shot is a shot when the ammunition of a weapon goes down.
- A secret feat shows `???` and a clue until it is earned.
- The longest chain comes from `KillChain`: every kill in a row counts, up to the last one the player had a hand in. A gate counts once per expedition, also if the surge puts it out and it is cranked again.
- Old works are kept by layer (`sum.works.1` to `4`), at the moment one is solved. A short way counts from its lower end through its hall to its upper end, in the surge. A vent went out by draining if its grate has a hole, by cold if the cryo lance was pointed at its bowl for 2 s, else by water; all three have to be of one contract.
- Kills at once, veins cleared and overtime shifts are read from the cues `vfx.multi`, `vfx.vein_done` and `vfx.shift_done`; their strength is the number.
- **Shown** as a plate above the item slots (8 ticks to slide in, 150 to stay, one after another, no sliding with "Less motion", never under a banner) with `sfx.feat`, the commission bells and one more. After a win they go on showing beside the Ascender, 60 ticks each, those earned by winning first; the look at the win lasts 100 ticks, and up to 280 while there are plates left. Any key ends it. Also in a list opened from the title and the pause menu, the three nearest to done on top; and on the summary.

Measured, bot, first two expeditions, seeds 501 to 504: 6, 6, 7 and 8 feats. "Hardly a scratch" asks for tier 2 because the first contract gave it away. Those runs had no chains, veins or shifts to count.

### Short tasks

`TaskTypes` and `Tasks`. Two at a time while the contract is open, one on the first expedition, where they begin with the first ore banked. At most 6 come up in a run, not counting those that are called off because they can no longer be done, never the same twice in a row; the next one 8 s after one is done. Drawn from the stream `tasks`. No timer, and nothing happens to those left alone.

| Id (`task.`) | Text | Tier 1 / 2 / 3 / 4 | Drawn only |
|---|---|---|---|
| `ore` | Mine n ore | 30 / 35 / 40 / 45 | |
| `coal` | Mine n coal | 10 | in the first layer, where coal is plentiful, and from tier 2 on not within 300 px of its lower end; called off in the third, and in the second after 45 s without a further piece; never with Cold Boilers, which need the coal |
| `kills` | Kill n | 10 / 14 / 18 / 22 | also in surge and siege |
| `depth` | Go n m deeper | 100 | if that is not below the layer of the contract |
| `blast` | Blow something up | 1 | with a Satchel Charge or a mortar |
| `cache` | Open a cache | 1 | with an unopened one within 600 px |
| `vein` | Clear a vein | 1 | |
| `unhurt` | Fight n s unhurt | 30 | also in surge and siege; counts while an enemy is within 200 px, a hit starts it again |

One that is done drops 3 + tier glimmer at the player's feet with `sfx.task_done`, and shows a check mark for a second. Once the Deep is awake only fights are asked for; others leave without a word. The HUD lists them below the side job: two lines, one beside the guide or with large text.

### Bounties

- The first 2 lodebacks killed in an expedition each carry a hand of cards of at least rare. That is the reason to choose Hunted. Measured on tier 2 hauls, seeds 511 to 513: plain 0, 1 and 0 rare hands of 7, 12 and 10 cards; hunted 0, 1 and 1 of 3, 9 and 12. All six runs ended normally, plain 2 won, hunted 2.
- The first kill of each kind in a career drops 8 glimmer and names it: "First kill: Borer".

### Records on the summary

Best chain, veins cleared and overtime shifts are listed when there were any. A number above the record of all earlier expeditions gets the stamp "Best": kills, units brought home, chain, veins, shifts. Below the commissions stands what all feats of the run paid, and then each by name with its pay, the proudest first, so that what was brought, the reward and the feats add up to the Vault. What finds no room on the right goes below the table; only then the last line says how many more there were. Last comes the nearest unfinished feat that the run moved, from 60% on. Ore lost to fire and enemies is not told after the first expedition. The next purchase has a bar, after a defeat too. With large text the cause of death and the next purchase come first.

### Spending at once

- If a building level can be paid when the run ends, won or lost, the summary offers it beside "Next contract": hold 24 ticks, the price stands on the button, the numbers of the Vault fall, the title says "Medbay built", and the next one is offered. The focus starts on "Next contract", so nobody pays by accident.
- The base and the summary use one rule, `Purchases.building`. The summary pays from the saved profile.
- At the base the panel goes away for 90 ticks after a purchase: the building is seen with its dust and sparks, and a strip says what changed, "Health 100 > 110". Any key brings the panel back.
- While the siege or a shift is on, buildings have no prompt. They are back as soon as the charge is up.
