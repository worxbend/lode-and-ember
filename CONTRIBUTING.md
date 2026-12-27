# Contributing

Bug reports, balance notes and code are welcome. How a fight feels in the hand is what the tests here can say least about, so
"tier 2 was dull until the boilers" is a useful issue.

## Set up

You need Linux on amd64 or arm64, a graphics driver with OpenGL 3.2 and a Java 25 JDK. Gradle comes with the repository.

    ./gradlew :desktop:run                                   # play
    ./gradlew :core:test --tests '*GateTest'                 # one test class
    scripts/capture.sh --scenario tier2 --screenshot captures/x.png    # a picture, without a window (needs xvfb-run)
    scripts/check.sh                                         # everything a pull request has to pass

The scripts keep to four cores at low priority. `LODE_LIMIT= scripts/check.sh` lifts that.

## Where to look

- [The map of the code](docs/design/modules.md): packages, where to start reading, where a new thing goes.
- [Recipes](.claude/skills/lode-and-ember-gamedev/reference/recipes.md): step by step for a weapon, a card, a creature, a
  contract, with the steps that are easily forgotten.
- [Testing by playing](docs/testing.md): the bot, captures, and playing the real game from the command line.
- [The rules of the game](docs/design/game-design.md) with every number, [the engine](docs/design/engine.md),
  [look and sound](docs/design/art-audio.md).

## Rules that hold

1. **Same seed, same run.** Nothing in `core` may use the clock, `Math.random` or the order of a hash map. State that decides
   the future goes into the hash of the run.
2. **No new libraries, no downloaded assets.** Pictures and sounds are made in code.
3. **Never rename an id that a save can hold.** Saves of every released version must load.
4. **One commit for a rule and its words.** A change of the rules updates `docs/design/game-design.md`; whatever a player notices
   gets a line under *Unreleased* in [CHANGELOG.md](CHANGELOG.md).
5. **No unfair deaths.** What is dangerous is announced, and the settings for flashes, motion, captions and large text are obeyed.

## A pull request

- One subject. Say what you measured or played, and what you did not check.
- A test for each rule. One that takes more than about 15 s gets `@Tag("slow")`; GitHub runs those after the merge.
- A picture of everything visible, also with large text (most `ui-*` scenarios exist as `ui-*-large` too).
- Text in the game: sentence case, plain words, keys as `{ACTION}`.

Contributions are under the [MIT licence](LICENSE).
