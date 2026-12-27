# Lode & Ember: map of the code

Where things are, where to start reading, and where a new thing goes. Paths are below `io.worxbend.lodeember` in
`src/main/java` of each module. How the parts work is in [engine.md](engine.md), the rules of the game are in
[game-design.md](game-design.md), look and sound in [art-audio.md](art-audio.md).

    core     no dependencies                  the whole game without a window; the same seed and input give the same run
    client   -> core, libGDX                  drawing, sound, screens, keys
    desktop  -> client, LWJGL backend         window, launcher, captures, remote control

`ArchitectureTest` fails when core uses libGDX, the clock or the wrong kind of randomness.

## Packages

| Package | What it does | Start reading at |
|---|---|---|
| `core.api` | What systems know of each other and what the client may read: views, events, stats, commands | `RunContext` (for systems), `RunView` and `Run` (for the client), `GameEvent` |
| `core.run` | An expedition: order of a tick, phases, contracts, loot, bank, levels, gates, base, tide, tasks, feats | `Expedition.tick`, then `PhaseSystem` |
| `core.cell` | The grid of cells, materials, reactions, heat; many threads, one result | `CellWorld`, `Materials`, `GridCellSim.step` |
| `core.phys` | Bodies against cells, digging, explosions, flying debris | `Body`, `Terrain`, `BlastQueue` |
| `core.gen` | Makes a world from a `RunSpec` in steps | `LayeredWorldGen`, then `Plan`; `Inspector` checks the result |
| `core.player` | Movement, health, weapons, drill, tools, level-ups that are rules | `Prospector.tick`, `Firing.shoot`, `Perks` |
| `core.combat` | Shots, status effects, lightning, icicles, hit maths | `ProjectileSystem`, `StatusSet`, `Sweep` |
| `core.build` | What the player builds, and the ramparts | `StructureSystem`, `Machines` |
| `core.enemy` | One class per creature, the way they find, and who comes when | `Swarm`, `SwarmDirector`, `Enemy`; `Cindertick` is the shortest creature |
| `core.meta` | Tables of content, the profile and its file, the contract board, prices | `Profile`, `SaveStores`, `ContractBoard`, `Purchases` |
| `core.scenario` | Prepared situations for tests and captures, and `Miner`, the bot | `Scenarios.all`, `Scenario` |
| `core.util` | `Registry` of content by id, `Rng` | |
| `client.app` | The loop, the stack of screens, settings and their file | `GameApp`, `Navigator`, `Services` |
| `client.screen` | Every screen, the HUD, hints, guide, handbook, all words | `PlayScreen`, `Hud`, `UiScreen`, `Texts` |
| `client.render` | Cells, light, creatures and effects as a picture | `GameRenderer.create`, `LitRenderer`, `Actors`, `Effects` |
| `client.sprite` | Sprites and icons as letters or code | `SpriteTables`, `IconTables`, `SpriteBook` |
| `client.audio` | Sounds made from recipes, music, mixing, captions | `SoundTable`, `RunAudio`, `AudioEngine` |
| `client.gfx` | Canvas, palette, font, shaders | `Canvas`, `Palette` |
| `client.input` | Actions, keys, what is pressed in this tick | `Action`, `Bindings`, `InputState` |
| `desktop` | Command line, window, crash note, captures, the socket of `scripts/play.py` | `DesktopLauncher`, `LaunchOptions`, `ControlApp` |

## Where to put a new X

Step by step, with what is easily forgotten: [recipes.md](../../.claude/skills/lode-and-ember-gamedev/reference/recipes.md).

| New | Table or place | Behaviour |
|---|---|---|
| material, reaction | `Mat` (append only), `Materials` | `Reactions` |
| layer, face of a layer | `Biomes`, `Variants` | `Rock`, `Dressing` |
| room or place in the world | `Place.Type` (append only) | `Plan`, `Builder`; what it does: `core.run`, for example `Pois` |
| ore, currency | `Resources` | yields in `LootSystem` |
| weapon, tool | `Weapons`, `Tools` | `Firing`; `Satchel` and `Siphon` are tools |
| ore load, fitting | `Loads`, `Fittings` | `Arsenal` (key, magazines, payment), `Charge` (load on a shot), `Shellfire` (what a loaded shell leaves), `LoadInk`, `GunSigns` (its colours and signs), `Fitted` (shots of fittings), `Base` (buying, packing) |
| structure | `StructureTypes` | `Machines` |
| level-up card | `Upgrades`, with what it needs | a `Bonus` on a `Stat`, or a rule that asks `stats().rank(id)` |
| creature | `EnemyTypes` | a class in `core.enemy`, made in `Swarm.spawn` |
| contract, condition | `ContractTypes`, `Conditions` | a `Contract` in `core.run`, chosen in `MissionSystem` |
| building | `Buildings` | its numbers are `Stat`s; a panel comes from `BuildingScreen` |
| commission, feat, short task | `Commissions`, `Feats`, `TaskTypes` | `CommissionTracker`, `FeatTracker`, `Tasks` |
| decision of the player | `Command` | `Expedition.apply` |
| sprite, icon | `SpriteTables`, `IconTables`; drawn by code: `MachineArt`, `BaseArt`, `BossArt` | keyed by the id of the content |
| sound | `SoundTable` | `events().cue(id, x, y)` in core; a caption in `RunAudio` if it warns |
| line for the player | `Texts` | `run.notice(id)` in core; its rank in `Notices` |
| hint | `Hints` | |
| screen | a `UiScreen` | an entry in `UiScenarios`, so that it can be captured |
| setting | a field in `Settings` | a row in `SettingsScreen`, limits in `SettingsFile` |
| key | `Action` | read through `InputState` |
| prepared situation | the `*Scenarios` file of its area | |

Ids join core and client as plain strings: `enm.` `wpn.` `tool.` `str.` `up.` `bld.` `res.` `msn.` `cond.` for content,
`prop.` `poi.` for objects, `sfx.` `vfx.` `msg.` for what is heard, seen and said. An unknown sprite shows a framed box, an
unknown sound is silent, an unknown message is shown as its id. `IdsTest` finds most of them. **An id that a save can hold is
never renamed**, and `Mat` numbers are never reused.

## Who does what, where it is not obvious

| Thing | Where |
|---|---|
| Size of a blastspar or gas explosion; cold burst of blasted rimeglass | `BlastQueue` |
| Cold burst of drilled rimeglass, lava from dry ember, heat of the drill | `Drill` |
| Cave-ins | the player's in `Vitals`, those of enemies in `Enemy` |
| Relay gate | `StructureSystem` builds it, `GateSystem` runs it |
| Price of a structure, and who gets a refund | `Loot.charge` and `Loot.refund`; `RunView.payable` for the interface |
| Ghost, snapping and refusals of build mode | `StructureSystem.plan` works it out, `BuildMode` shows it |
| A boiler being lit calls a wave | `BoilersContract` asks for `Director.Mode.SURGE`, `SwarmDirector` sends it |
| Acts of the siege, and shifts after it | `PhaseSystem` sets them, `SwarmDirector` spends the points |
| Guardians of shrines, and the Mother Furnace in her arena | `Keepers` |
| New veins when the ore of a contract could run out | `VeinGuard`, with `VeinGrower` on the living world |
| Look of an enemy in a special state | the creature sets `EnemyView.variant`, `Actors` draws it |
| Version on the title and in crash notes | `build.gradle.kts`, by way of `client.app.Version` |

## Tools

`scripts/` holds what is run by hand; [testing.md](../testing.md) explains the ones for playing and measuring. Main classes in
the test sources measure or draw one thing each: `CellBench`, `SwarmBench`, `PaintBench`, `MinerBench` (by way of
`scripts/bench.sh`), `SurgeBench`, `StandSiege`, `PayoffBench`, `OverclockBench`, `SeedSweep`, `ConditionSweep`, `ShardSweep`,
`WorldPicture`, `SoundSheet`, `RunTape`.
