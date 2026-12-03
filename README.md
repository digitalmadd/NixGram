<p align="center">
  <img src="docs/icon.png" width="112" alt="SnowGram">
</p>

<h1 align="center">SnowGram</h1>

<p align="center">
  An exteraGram fork for Android with some new cool features (which ideas was taken from plugins), like
  custom fonts, custom snow and in-app notifications.
</p>

<p align="center">
  <a href="https://github.com/digitalmadd/SnowGram/actions/workflows/build.yml"><img src="https://github.com/digitalmadd/SnowGram/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <a href="https://github.com/digitalmadd/SnowGram/releases/latest"><img src="https://img.shields.io/github/v/release/digitalmadd/SnowGram?label=release" alt="Release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-orange" alt="License"></a>
</p>

<p align="center">
  <a href="https://t.me/exteraGram"><img src="https://img.shields.io/badge/Channel-Telegram-blue.svg" alt="Channel"></a>
  <a href="https://t.me/exteraChat"><img src="https://img.shields.io/badge/Chat-Telegram-blue.svg" alt="Chat"></a>
  <a href="https://crowdin.com/project/exteralocales"><img src="https://img.shields.io/badge/Translate-Crowdin-green.svg" alt="Crowdin"></a>
</p>

## What it is

SnowGram is built on the [exteraGram](https://github.com/exteraSquad/exteraGram) sources, which are
themselves built on the official [Telegram for Android](https://github.com/DrKLO/Telegram) client.
Everything exteraGram can do, SnowGram can do too: Python plugins with the plugin SDK, Material You
themes, icon packs, the long list of chat and interface settings, and the same translations.

On top of that, SnowGram carries the features that used to live in the separate
`extera-snow` build:

- **Own snow engine** — particles are drawn by the app itself instead of the exteraGram effect.
  Speed, size, rotation, wind and the cycle speed are configurable.
- **Ghost mode** — hides your online status, last seen, typing and read receipts. Every part can be
  toggled separately, per account.
- **Custom fonts** — pick any font file from the system file picker and the whole interface uses it,
  including a real bold face when the file provides one.
- **In-app notifications** — a banner over the current screen instead of a system notification, with
  a reply/read action, transparency, liquid glass, per-chat sources and forum topic support.
- **GitHub updates** — the update check reads
  [GitHub Releases](https://github.com/digitalmadd/SnowGram/releases) instead of a Telegram channel,
  so every build can be verified and downloaded from the repository.

## Download

The signed APKs are attached to [GitHub Releases](https://github.com/digitalmadd/SnowGram/releases).
SnowGram is not on Google Play and never will be; install the APK manually.

Each release contains an arm64 build. The app checks for a newer tag on its own and offers the APK
from the latest release.

## Editions

| Flavor | What is inside                                              | ABIs                                        |
|--------|-------------------------------------------------------------|---------------------------------------------|
| `full` | Everything, including the Python runtime and plugins        | `armeabi-v7a`, `arm64-v8a`                  |
| `lite` | The same client without Python, plugins and method hooking  | `armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64` |

The second flavor dimension picks the ABI: `armv7`, `arm64`, `x86`, `x64`, or `afat` for a universal
ARM build. `beta` is a universal ARM build with beta naming.

## Building

### Requirements

- Android Studio with support for Android Gradle Plugin 9.1, or JDK 17 and the command line
- Android SDK 36 and NDK 29.0.14206865
- Python 3.11 for the `full` flavor, on `PATH` as `python3.11` or set as `python.build` in
  `local.properties`

### Steps

1. Clone the repository with its submodules:
   ```bash
   git clone --recursive --shallow-submodules https://github.com/digitalmadd/SnowGram.git
   ```
   If you cloned without `--recursive`:
   ```bash
   git submodule update --init --recursive --depth=1
   ```
2. `API_KEYS` in the repository root already contains the public Telegram `APP_ID`, `APP_HASH` and
   the Maps key used by the project. For your own builds replace them with your own values from
   <https://core.telegram.org/api/obtaining_api_id> and the
   [Google Cloud console](https://console.cloud.google.com/google/maps-apis/credentials).
3. Generate a signing key and describe it in `local.properties` in the repository root
   (the file is ignored by git):
   ```properties
   SIGNING_KEY_STORE=/absolute/path/to/snowgram-release.jks
   SIGNING_KEY_STORE_PASSWORD=keystore-password
   SIGNING_KEY_ALIAS=snowgram
   SIGNING_KEY_PASSWORD=key-password
   ```
   Without these values debug builds use the standard debug key, and release builds cannot be
   signed.
4. Build:
   ```bash
   ./gradlew :TMessagesProj:assembleFullArm64Debug
   ```
   The APK appears in `TMessagesProj/build/outputs/apk/`. Other variants follow the same pattern:
   `assembleLiteArm64Release`, `assembleFullAfatRelease`, `assembleFullBetaDebug`.

A `full` build compiles the plugins SDK from `plugins-pysdk/` and downloads a prebuilt plugin
analyzer from GitHub; the analyzer is cached in `Tools/temp` for offline builds.

### CI

`.github/workflows/build.yml` builds a debug APK on every push to `main`. Release tags (`v*-snowgram`) run
`.github/workflows/release.yml`, which builds the signed `full` and `lite` arm64 APKs and publishes
them to GitHub Releases. The signing key is stored in the repository Actions secrets
(`SIGNING_KEY_STORE_BASE64`, `SIGNING_KEY_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`,
`SIGNING_KEY_PASSWORD`) and is never committed.

### Releasing

1. Bump `APP_VERSION_NAME` and `APP_VERSION_CODE` in `gradle.properties`. A fork-only update adds a
   fourth number to the version name (`13.2.2.1`).
2. Commit, then tag and push:
   ```bash
   git tag -a v13.2.2.1-snowgram -m "SnowGram 13.2.2.1"
   git push origin main --follow-tags
   ```
3. The `Release` workflow builds, signs and publishes the APKs. The in-app updater picks up the
   latest release by its tag.

## Community and upstream

SnowGram is a fork, not a replacement. The exteraGram community, its channel and its translations
stay the upstream home of the code:

- Telegram channel: [@exteraGram](https://t.me/exteraGram)
- Telegram chat: [@exteraChat](https://t.me/exteraChat)
- Translations: [Crowdin](https://crowdin.com/project/exteralocales)

Bug reports that also reproduce in exteraGram should go upstream. Reports about the SnowGram-only
features (snow, ghost mode, fonts, in-app notifications, the updater) belong in
[this repository's issues](https://github.com/digitalmadd/SnowGram/issues).

## Thanks

- [Telegram for Android](https://github.com/DrKLO/Telegram)
- [exteraGram](https://github.com/exteraSquad/exteraGram)
- [Catogram](https://github.com/Catogram/Catogram)
- [Nekogram](https://gitlab.com/Nekogram/Nekogram)
- [OwlGram](https://github.com/OwlGramDev/OwlGram)

## License

[GNU General Public License v3.0 or later](LICENSE), with [additional terms](ADDITIONAL_TERMS.md)
about attribution and the use of the exteraGram name and logo. SnowGram is an independent fork and
is not affiliated with the exteraGram team or Telegram.
