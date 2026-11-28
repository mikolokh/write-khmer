# សរសេរខ្មែរ · Write Khmer

![logo](branding/logo-wordmark.png)

Offline Khmer Unicode keyboard for iOS, iPadOS and Android with one shared Kotlin Multiplatform engine.
See [ARCHITECTURE.md](ARCHITECTURE.md) for the design.

## Status
| Part | State |
|---|---|
| `core` – Khmer char table, cluster segmenter, normaliser, composer (typing + backspace) | ✅ with tests |
| `core` – layout model + NiDA 4/5-row, QWERTY, symbol & lunar pages ([schema](schemas/layout.schema.json)) | ✅ with tests |
| `core` – themes: 25 built-ins, WCAG AA checker, file + share-code import/export ([schema](schemas/theme.schema.json)) | ✅ with tests |
| `core` – shared settings model | ✅ |
| `core` – dictionary, segmentation, suggestions, spell correction | ⏳ next |
| `tools/dictbuild` | ⏳ |
| Android IME (Canvas keyboard, swipe/long-press/spacebar/two-finger gestures, TalkBack) + setup/settings/themes/test app | ✅ release build tested on a phone |
| Android: suggestion bar content, theme editor, bundled fonts, onboarding screenshots | ⏳ |
| iPhone + iPad app and keyboard extension (`ios/`, shared `KeyboardSession` engine) | 🧪 code written, not compiled yet (needs a Mac or the GitHub macOS workflow), not run on a device — see [ios/README.md](ios/README.md) |

## Build & test the engine
Requires JDK 17.

```powershell
.\gradlew.bat :core:jvmTest
```
On macOS, `./gradlew :core:assembleKhmerCoreReleaseXCFramework` builds the iOS framework and `./gradlew :core:iosSimulatorArm64Test` runs the same tests on the iOS simulator. Without a Mac, push to GitHub: `.github/workflows/ios.yml` does both and compiles the iOS app (see [ios/README.md](ios/README.md)).

## Build the Android app
Requires JDK 17 and the Android SDK (platform 35). `local.properties` must contain `sdk.dir=…` (not committed).

```powershell
.\gradlew.bat :android:app:assembleDebug          # android/app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat :android:app:testDebugUnitTest
.\gradlew.bat :android:app:assembleRelease        # minified (~1.2 MB), needs a signing config for the store
```
After installing: open the app → Setup → enable the keyboard → choose it.

## Donation QR (About tab)
The app's **About** tab has a "Support this project" section. To show your donation QR code:
1. Save the QR image from your banking app (for example ABA / ACLEDA KHQR) as
   `android/app/src/main/assets/donate_qr.png`. A square PNG of at least 600×600 px works best.
2. Optional: in `android/app/src/main/res/values/strings.xml` fill in `donate_account`
   (bank · account name · number, shown under the QR) and/or `donate_link` (a payment link; a button opens it).
3. Rebuild. Until the image exists the page shows "QR code coming soon"; nothing else needs changing.

The "Save / share QR" button lets people on the same phone send the image to their banking app or save it and
scan it from the gallery.

## Editing layouts and themes
Built-in layouts and themes are JSON under `core/src/commonMain/builtin/`. The build embeds them into the engine
(`:core:generateBuiltIns`), so edit the JSON and rebuild; no code changes needed. Tests decode them strictly, so a
misspelt field fails the build.

## Engine decisions
* Cluster order (default): `Base → ៉/៊/៌ → ្C (≤2) → vowel → ំ … ះ`. The alternative
  `Base → ្C → ៉/៊` is available via `ShifterPosition.AFTER_SUBSCRIPT`.
* Backspace deletes the last typed character (ស្ត្រី → ស្ត្រ); whole-cluster mode (ស្ត្រី in one press) is a setting. A dangling ្ is
  removed on its own; backspace right after a word break (ZWSP) removes only the break.
* Marks with no base are rejected (never written); ◌ can be used as a base.
* A second vowel in a cluster composes (េ+ា→ោ, េ+ី→ើ) or replaces the first one.
