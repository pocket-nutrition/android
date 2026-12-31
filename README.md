# Pocket Nutrition Android

Native Android client for Pocket Nutrition. Kotlin + Jetpack Compose.

- API: <https://api.pocketnutrition.org>
- Organisation: <https://github.com/pocket-nutrition>

## Why not cross-platform

Two native apps, deliberately. What this product shares between clients is its *data* and its
*behaviour*, not its widgets — and those are shared through `pocket-nutrition/contracts` as JSON, which
a Kotlin app and a Swift app can both assert against without a shared runtime. A cross-platform layer
would couple the two apps' release cycles and UI idioms to buy sharing we already have.

## Stack

| Concern | Choice |
|---|---|
| Language | Kotlin 2.4 |
| UI | Compose (BOM 2026.06) + Material 3 |
| Min / target SDK | 26 / 37 |
| Build | Gradle 9.6 + AGP 9.3, version catalogue in `gradle/libs.versions.toml` |
| CI | GitHub Actions — see "CI" below |

`minSdk 26` is chosen so `java.time` is available without desugaring: the diary is date-keyed, and date
arithmetic is not somewhere to accept a shim.

## Layout

```
.ci/Dockerfile            # the CI build image: JDK 21 + pinned Android SDK
contract/                 # VENDORED from pocket-nutrition/contracts — never edit by hand
  kotlin/Tokens.kt        #   generated design tokens, compiled into :app
  data/vectors/*.json     #   the shared behavioural corpus, a test resource
  kotlin/Strings.kt       #   every text of the app, generated from the copy deck, compiled into :app
  data/strings/test/      #   the shared cases of the copy deck, a test resource
CONTRACTS_VERSION         # the pinned contracts version
scripts/sync-contracts.sh # --update / --verify
app/                      # the single module, for now
```

## The contract layer

Three things come from `pocket-nutrition/contracts` rather than being written here, because writing them
here is how the Android and iOS apps drift apart:

**Design tokens** are generated Kotlin (`PnColor`, `PnRole`, `PnCooking`, `PnConfidence`). A stale or
wrong token is a compile error rather than a slightly-off colour.

**Themes** are generated too (`PnTheme`): what differs between two looks is a role of the theme (the ground,
the header band, a card's edge and shadow, the soft surfaces, the text, the action colour), read from
`LocalPnTheme`. There are three, White and green, Cream and Dark; the choice is made in Settings and kept on
the device (`ThemeSettings`), and the phone's own light or dark setting is never read. A screen names a role
(`theme.foreground`, `pnTheme.cardBackground`) and never asks which theme is on: cards go through
`Modifier.pnCard`, headers through `PnHeader`, sheets through `PnBottomSheet` (`ui/PnCard.kt`,
`ui/PnHeader.kt`, `ui/PnBottomSheet.kt`). A `PnColor` token stays only where the colour is the same in every
theme (the progress green, the warning amber, the red band behind a swiped row, the scanner). Material3
components left to their defaults get a colour scheme built from the theme's roles (`ui/Theme.kt`), a dark
one when the theme says it is dark.

**Behavioural vectors** are the same JSON the sandbox and iOS assert against. `roundHalfUp` is the first
function ported and is asserted against the `rounding` suite; `CorpusIntegrityTest` decodes every other
suite so a malformed or half-vendored corpus fails now rather than when someone finally ports it.

**The FR copy deck** is vendored but not yet wired into resources. That lands with the first real screen,
so the mapping is reviewed alongside the UI that uses it.

```bash
./scripts/sync-contracts.sh --verify   # CI runs this; fails on drift
./scripts/sync-contracts.sh --update   # after bumping CONTRACTS_VERSION
```

Vendored rather than a submodule on purpose: a stale submodule pointer is silent, whereas a vendored file
shows up in the diff and `--verify` turns going stale into a build failure.

### The one rule to read before writing any arithmetic

`roundHalfUp` — `floor(x + 0.5)`. **Not `kotlin.math.round`**, which breaks ties towards even and would
make this app disagree with the web client and iOS on values a user can produce by tapping "Demi".
`app/src/main/kotlin/org/pocketnutrition/core/Rounding.kt` explains it; the corpus enforces it.

## Building

```bash
./gradlew testDebugUnitTest   # unit tests, including the corpus
./gradlew assembleDebug       # debug APK
./gradlew lintDebug           # lint; warnings are errors
```

Kotlin `allWarningsAsErrors` and lint `warningsAsErrors` are both on. A warning nobody has to act on is a
warning everybody ignores.

`.ci/Dockerfile` pins a known-good JDK + Android SDK combination, useful for reproducing a build in a
clean environment regardless of what's installed locally:

```bash
docker build -f .ci/Dockerfile -t pn-ci-android:local .
docker run --rm -v "$PWD":/w -w /w pn-ci-android:local ./gradlew testDebugUnitTest
```

## Release signing

**The keystore is not in this repository and must never be.** `*.jks`, `*.keystore` and `key.properties`
are gitignored from the first commit.

Signing is opt-in: when `key.properties` is absent — every fresh clone, every CI run without the secret —
the release build produces an **unsigned** APK instead of failing. That keeps the build useful without the
secret; run `apksigner verify` yourself to confirm which one you got, so "signed" is never assumed.

To sign locally, create `key.properties` at the repo root (gitignored):

```properties
storeFile=release.jks
storePassword=…
keyAlias=pocket-nutrition
keyPassword=…
```

The Release workflow reads the same values from secrets in the `release` environment:

| Secret | Contents |
|---|---|
| `ANDROID_KEYSTORE_B64` | the keystore, base64-encoded |
| `ANDROID_KEYSTORE_PASSWORD` | store password |
| `ANDROID_KEY_ALIAS` | key alias |
| `ANDROID_KEY_PASSWORD` | key password |
| `RELEASE_APP_PRIVATE_KEY` | private key of the GitHub App allowed to push the release commit to `main` |

and from two repository variables: `RELEASE_APP_ID` (that app's ID) and `RELEASE_CERT_SHA256` (the expected
signing certificate digest; the release fails if the APK was signed with anything else).

> **Generate the keystore yourself and keep the only copies.** Lose it and this app can never be updated
> under the same identity again — there is no recovery path, on any distribution channel. Take three
> independent backups before pushing a signed build.

## Distribution

MPL-2.0, the client tier — see [Licence](#licence). The licence no longer constrains any channel
below; what remains are ordinary packaging requirements.

### Store screenshots

The listing lives in `fastlane/metadata/android/<en-US|fr-FR>/`. Its six phone screenshots per language
are taken by hand, from a release build on an emulator, at 1080 × 2160:

1. Build `./gradlew assembleRelease`, sign a **copy** of `app-release-unsigned.apk` with the SDK's debug
   key (`apksigner sign --ks ~/.android/debug.keystore`) and install it on an emulator started
   `-read-only`. Never use the release key for this.
2. `adb shell wm size 1080x2160`, clear the notifications, then turn on the status bar's demo mode:
   `adb shell settings put global sysui_demo_allowed 1`, then
   `adb shell am broadcast -a com.android.systemui.demo -e command <…>` with `enter`,
   `clock -e hhmm 0941`, `notifications -e visible false`, `network -e wifi show -e level 4`,
   `network -e mobile hide` and `battery -e level 100 -e plugged false`.
3. Enter the demo day in the app, in the language of the listing (names are kept as typed, so the day
   is entered once per language): a breakfast of bread, jam, yogurt and butter; a lunch from the one
   search `rice chicken breast broccoli`; the dishes Ratatouille (eggplant, zucchini, tomato, bell
   pepper, olive oil, 4 portions), Lentil salad and Porridge; one portion of Ratatouille at dinner; and
   fibre, iron and vitamin C ticked in Settings → Nutrients shown. No vault account.
4. Take with `adb exec-out screencap -p`: `1` Today, `2` the lunch search with the keyboard closed,
   `3` the rice sheet opened from the lunch page, `4` Today scrolled to the day summary, `5` Nutrients
   shown, `6` My dishes.

## CI

`.github/workflows/ci.yml` runs on every pull request and every push to `main`:

- **Contract pin**: `./scripts/sync-contracts.sh --verify`
- **Unit tests**: `./gradlew testDebugUnitTest`
- **Build and lint**: `assembleDebug`, `lintDebug`, and `bundleRelease` (exercises R8, unsigned)
- **ci-success**: the single required status check; it fails if any gate above failed

Pull requests from forks run with a read-only token and no secrets, and wait for a maintainer to approve
the run. Nothing is published on a push to `main`: the debug APK of each run is kept as the `apk-debug`
artifact for 14 days.

## Releases

Stable releases are cut on demand: **Actions → Release → Run workflow** (`.github/workflows/release.yml`).
The workflow computes the next CalVer version `vYYYY.M.N` (N restarts at 1 each month; `versionCode` is
`YYYYMMNN`), writes it to `version.properties` with an F-Droid changelog in a `chore(release): vX` commit,
builds and signs the APK from that commit, checks the certificate, then pushes the commit and the tag
atomically and publishes the GitHub release. Nothing is pushed if the signed build fails.

`version.properties` is the only source of the version: no build passes it on the command line, so a local
build, CI and F-Droid's rebuild of a tag all produce the same APK. Do not edit it by hand.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for the build/test commands, how `contract/` relates to
`pocket-nutrition/contracts`, and the branch/PR workflow. Bug reports and feature requests have
templates under `.github/ISSUE_TEMPLATE/`. `AGENTS.md` is the reference for anyone (human or agent)
making a change — read it before anything that touches signing, `contract/`, or the toolchain.

## Acknowledgments

This app was inspired by the excellent [OpenNutriTracker](https://github.com/simonoppowa/OpenNutriTracker).
Trying to improve on its interface and
support ingredients we curate ourselves is what led to building a dedicated API and backend for
this app, rather than tracking nutrition entirely on-device.

## Licence

MPL-2.0 — see `LICENSE`.

Pocket Nutrition uses two tiers: the backend (`api`, `ml`, `ingest`, `community`, `data`,
`knowledge`) is AGPL-3.0-or-later; the client chain (`contracts`, **this repo**, `ios`) is
MPL-2.0, because AGPL's terms conflict with the App Store's distribution terms and MPL-2.0's don't.

Use `SPDX-License-Identifier: MPL-2.0` (Exhibit A) on new files. **Never Exhibit B**
("Incompatible With Secondary Licenses") — it would make this code un-combinable with the AGPL
backend repos.
