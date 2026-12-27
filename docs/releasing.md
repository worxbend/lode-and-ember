# Releasing

`main` is always the next version. A release is a tag on it, and everything after the tag is automatic.

## The cycle

1. **While working:** whoever changes something a player notices adds a line under *Unreleased* in
   [CHANGELOG.md](../CHANGELOG.md).
2. **When it is worth playing:** pick the number (below), then on an up-to-date, clean `main`:

       scripts/release.sh 0.2.0

   It dates the changelog section, writes the version into `build.gradle.kts`, pushes that to `main`, waits for CI, which
   on `main` includes the slow tests, and pushes the tag `v0.2.0` only when CI passed.
3. **GitHub does the rest** (`.github/workflows/release.yml`): all tests once more, packages for amd64 and
   arm64, a trial start of every package on a machine of its kind, and then the release page, with the changelog section
   and `SHA256SUMS`. Then the website is told to offer the new version. If anything fails, nothing is published.

4. **Afterwards, on the website:** as soon as the release page is up, delete the line `<p class="soon">` and the comment above it in
   `site/index.html` and push that. It says that the films show more than the download has, which is then no longer true.
   In the same change, name the vents in the list "One expedition" of that page: "restart dead boilers, choke lava vents, or go for
   the Furnace". They are left out there because 0.1.0 does not have them.
   (Not before: the site goes online with every push to `main`, while its downloads stay the last release.) When `main` again
   shows something on the site that the last release lacks, put the line back.

## Numbers

| Change | Example | When |
|---|---|---|
| Patch | 0.1.0 → 0.1.1 | fixes and balance only |
| Minor | 0.1.1 → 0.2.0 | new content or features |
| Major | 0.9.0 → 1.0.0 | the game is considered finished; after that, when old saves stop working |
| Trial | 0.2.0-rc.1 | shown as a pre-release, never as the latest version |

A trial version needs its own text under *Unreleased*, like any other. `v0.0.1`, `v0.0.2`, `v1.0.2` and `v1.0.3` belong to
fluxion, the project that used to live here, and cannot be used again.

The list of tests is made in one place, `.github/workflows/tests.yml`: the fast ones, and every class with `@Tag("slow")` on
its own machine. A new slow test needs no entry anywhere.

`.github/dependabot.yml` asks once a month for newer actions and libraries, in one pull request each. LWJGL is left out: it
stays with the release line of libGDX (`docs/design/engine.md` 14).

## When something goes wrong

- **CI fails before the tag:** rerun it or push a fix, then start the script again with the same number.
- **The release workflow fails for an outside reason**, such as a download: `gh run rerun RUN --failed`.
- **It fails because of the game, or a published version is broken:** fix it on `main` and release the next patch number. Do
  not move a tag or replace files: people may have them already.

A manual run of the workflow (`gh workflow run release.yml`) tests and builds everything without publishing.
