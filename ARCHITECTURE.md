# Khmer Keyboard — Architecture Proposal

Status: **draft for review**. Decisions still open are listed at the end (§9).

---

## 1. Big picture

```
┌──────────────────────── iOS / iPadOS ───────────────────────┐   ┌──────────────────── Android 8+ ────────────────────┐
│ Container app (SwiftUI)        Keyboard extension (UIKit)    │   │ Container app (Compose)    InputMethodService      │
│  onboarding, themes, dict mgr   UIInputViewController        │   │  onboarding, themes, ...    custom Canvas KeyboardView│
│         │                              │                     │   │         │                         │                │
│         └──── App Group container ─────┤                     │   │         └── same app process / DataStore ──┤      │
│               (settings, themes,       │                     │   │                                     │      │
│                user dict .sqlite)      │                     │   │                                     │      │
│                                        ▼                     │   │                                     ▼      │
│                       KhmerCore.xcframework (KMP/Native)     │   │                 :core (KMP/JVM, plain jar)  │
└────────────────────────────────────────┬─────────────────────┘   └─────────────────────────────┬──────────────┘
                                         └─────────────── ONE shared engine ───────────────────────┘
                     layouts · cluster rules · composer · segmenter · dictionary · speller · themes model
```

* **Shared engine = Kotlin Multiplatform (`core/`)** — pure Kotlin, no platform deps in `commonMain`.
  * Android consumes it as a normal Gradle module (zero bridging cost).
  * iOS consumes it as a static `KhmerCore.xcframework` built by Gradle on macOS.
  * Everything that decides *what text gets written* lives here, so both keyboards behave identically and the
    golden tests run once.
* **Platform layers are thin:** draw keys, read touches/gestures, call the engine, apply the returned edit to the
  host text field (`textDocumentProxy` / `InputConnection`), haptics, sound.
* **Fully offline.** No network permission on Android (manifest has no `INTERNET`), no networking code in the iOS
  extension, Full Access optional (only needed for haptics on some iOS versions and for sharing the user dictionary
  written by the keyboard back to the app — see §6).

### Why KMP over Rust/C++
| | KMP | Rust + UniFFI |
|---|---|---|
| Android integration | native, no JNI | JNI + .so per ABI (~+1–2 MB) |
| iOS integration | xcframework, Swift-callable | xcframework, Swift-callable |
| Memory in iOS extension | K/N runtime ≈ 3–6 MB | smallest |
| Team skill fit | Kotlin is already required for Android | extra language |
Rust wins only on raw size; both fit comfortably under the 40 MB budget, so KMP is the default.

---

## 2. Engine modules (`core/src/commonMain/kotlin/org/khmerkb/core/…`)

| Package | Responsibility |
|---|---|
| `unicode` | `KhmerChar` category table for U+1780–17FF, U+19E0–19FF (consonant, indep. vowel, dep. vowel, shifter, robat, coeng, sign, digit, punct, symbol). |
| `cluster` | **`ClusterSegmenter`** – Khmer orthographic syllable segmentation (UAX #29 grapheme clusters are *wrong* for Khmer: `ស្ត្រី` would split into 3 pieces, so we implement our own). **`ClusterNormalizer`** – reorders marks into canonical order, dedupes, drops illegal marks. |
| `compose` | **`Composer`** – pure function `(textBeforeCursor, KeyAction) → Edit(deleteBefore: Int, insert: String)`. Handles coeng-pending state, auto-reorder of out-of-order marks, blocking orphan dependent vowels, ZWSP insertion, backspace by cluster or code point, undo of auto-correct. |
| `layout` | Layout JSON model (+ schema), NiDA default layouts (4-row, 5-row, symbols, QWERTY), swipe/long-press variants. |
| `dict` | Read-only compiled dictionary (`.kdict`, see §5) + mutable user dictionary interface. |
| `segment` | Word segmentation around the cursor: dictionary maximal matching solved as a Viterbi/DP over unigram + bigram costs. |
| `suggest` | Completion (prefix walk), next-word (bigram), emoji map, ranking that merges user dict. |
| `spell` | Khmer-aware weighted Damerau-Levenshtein, trie-guided search with a cost bound, confusion tables (ត/ដ, ប/ព, ស/ឝ/ឞ, ា/ះ, ្ត/្ដ, cluster-order swap = ~0). Auto-correct policy (off / suggest / ask / replace). |
| `theme` | Theme model + JSON (de)serialisation, WCAG contrast checker, 20+ built-in themes, share-code (base64url of compact JSON). |
| `settings` | Typed settings model shared by both apps. |

Platform-specific `expect/actual` is limited to: reading the dictionary bytes (mmap on iOS via `NSData` *dataWithContentsOfFile:options:mappedIfSafe*, `MappedByteBuffer` on Android) and a monotonic clock for perf logging.

### Edit-based contract
The host text field is the source of truth; the engine never holds the document. On every key:

```
before = proxy.documentContextBeforeInput (last ~64 chars)
edit   = engine.onKey(before, action)
proxy.deleteBackward() × edit.deleteBefore ; proxy.insertText(edit.insert)
```
This keeps the engine stateless across apps/fields and makes it trivially unit-testable.

---

## 3. Khmer text rules (engine)

Cluster grammar (configurable order, see §9-Q3):

```
Cluster := Base [Shifter|Robat] (Coeng Cons){0,2} [DepVowel] [Sign]*     ← order requested in the brief
Base    := Consonant | IndependentVowel | (U+25CC / NBSP placeholder)
```
* Typing a mark that belongs *earlier* than marks already in the current cluster → the engine deletes the cluster
  tail and re-inserts it in canonical order (silent fix).
* Typing a dependent vowel / sign with no base → ignored (light haptic "error"), never emitted.
* `្` key sets *coeng-pending*; the next consonant is appended as `U+17D2 + C`; the key preview shows the subscript
  glyph (`◌្ក`) while pending.
* Backspace default = delete one cluster (`ស្ត្រី` → one press). Option = delete one code point.
* ZWSP: dedicated key + optional auto-insert at word boundaries detected by the segmenter.

---

## 4. Keyboard UX (platform layers)

* Key = main glyph centre + secondary glyph top-right. Tap → main, swipe-down (threshold 20–30 pt, default 24) →
  secondary with live preview bubble, long-press → variants popup.
* Spacebar: swipe L/R switches Khmer ⇄ QWERTY, long-press = cursor trackpad.
* Two-finger vertical swipe toggles 4-row ⇄ 5-row.
* **iOS:** UIKit `UIView` + `CALayer` key grid (SwiftUI in extensions costs ~10 MB and adds latency); SwiftUI for
  the container app. iPad full-width layout with larger keys; floating/split follow the system; hardware keyboard:
  extension hides itself correctly (`needsInputModeSwitchKey`, `hasFullAccess` checks).
* **Android:** single custom `View` drawing with `Canvas` (fast cold start, no Compose recomposition per key);
  Compose for the container app. Relayout on `onConfigurationChanged` / window-size class for tablets & foldables.

---

## 5. Dictionary pipeline

```
data/licensed/  (git-ignored — put the licensed វចនានុក្រមខ្មែរ ២០២២ export here)
   khmer_dict_2022.csv   headword,pos,frequency
        │
tools/dictbuild/build_dict.py   (Python 3, no deps)
   1. NFC + ClusterNormalizer rules (same as engine, golden-tested against it)
   2. dedupe, validate every headword parses as legal clusters
   3. frequency → cost (−log p); missing freq → POS-based prior
   4. optional bigram counts from a licensed corpus
   5. emit .kdict: header | code-point table | LOUDS/double-array trie | costs | bigram table
        │
core/src/commonMain/resources/  ← ships  khmer.kdict   (target < 4 MB for ~80k words)
```
A tiny **hand-authored sample list** (`data/sample/sample_words.csv`) lets everything build and test before the
licensed data arrives. Attribution to NCKL / Royal Academy of Cambodia appears on the About screen and in README.
No scraping of nckl.rac.gov.kh or its app.

---

## 6. Data sharing & privacy

| Data | iOS | Android |
|---|---|---|
| Settings, themes | App Group `UserDefaults` + JSON files | DataStore (same process) |
| User dictionary | SQLite in App Group container | Room/SQLite |
| Learned words | written by extension → requires *Full Access* to write to the shared container; **without Full Access, learning stays local to the extension** and the keyboard still works | no restriction |

Privacy answers: *Data Not Collected* (App Store); Play Store IME declaration: no data leaves the device, no
`INTERNET` permission.

---

## 7. Proposed repository structure

```
khmer-keyboard/
├─ README.md                    build, test, store submission, privacy answers
├─ ARCHITECTURE.md              this file
├─ settings.gradle.kts / build.gradle.kts / gradle/libs.versions.toml
├─ core/                        Kotlin Multiplatform shared engine
│  ├─ build.gradle.kts          targets: jvm (Android), iosArm64, iosSimulatorArm64, iosX64
│  └─ src/
│     ├─ commonMain/kotlin/org/khmerkb/core/{unicode,cluster,compose,layout,dict,segment,suggest,spell,theme,settings}
│     ├─ commonMain/resources/  layouts/*.json, themes/*.json, emoji_km.json, khmer.kdict
│     ├─ commonTest/kotlin/…    golden tests (ស្ត្រី, ព្រះរាជាណាចក្រកម្ពុជា, ក្សត្រ, សួស្តី, ឆ្នាំ២០២២ …)
│     ├─ androidMain|jvmMain/   mmap dictionary reader
│     └─ iosMain/               NSData mmap reader
├─ android/
│  ├─ app/                      container app (Compose) + IME service in the same APK
│  │  └─ src/main/kotlin/org/khmerkb/android/{ime,keyboardview,settings,onboarding,themes,dict}
│  └─ build.gradle.kts
├─ ios/
│  ├─ WriteKhmer.xcodeproj     (generated by XcodeGen from project.yml)
│  ├─ project.yml
│  ├─ App/                      SwiftUI container app
│  ├─ Keyboard/                 UIInputViewController + Core Graphics key surface
│  └─ Shared/                   App Group storage (settings JSON, learned words)
├─ schemas/
│  ├─ layout.schema.json
│  └─ theme.schema.json
├─ tools/
│  └─ dictbuild/                build_dict.py, kdict format spec, tests
├─ data/
│  ├─ sample/                   small hand-made word list (committed)
│  └─ licensed/                 PLACEHOLDER — licensed NCKL data, git-ignored
├─ fonts/                       Noto Sans Khmer, Kantumruy Pro (OFL, with licence files)
└─ docs/                        onboarding screenshots, store listing text (km/en)
```

---

## 8. Build order

1. `core`: unicode tables → cluster segmenter/normaliser → composer → tests (golden strings). ← **start here**
2. layout JSON schema + NiDA layouts; theme schema + built-in themes + contrast checker.
3. dictbuild script + `.kdict` reader + segmenter + suggestions + speller (+ perf benchmarks).
4. Android IME + container app.
5. iOS extension + container app: keyboard behaviour shared as `core/.../session/KeyboardSession` (touch handling, editing, suggestions; unit-tested), Swift only draws and talks to `UITextDocumentProxy`. Compiled on GitHub macOS runners (`.github/workflows/ios.yml`).
6. Accessibility pass, perf pass (16 ms key / 50 ms suggest / 300 ms cold start), store docs.

---

## 9. Open decisions

* **Q1 Engine technology** — KMP (proposed) vs Rust.
* **Q2 Build machine** — this Windows PC currently has no JDK, Android SDK or git; iOS needs a Mac with Xcode.
* **Q3 Canonical order of register shifter vs subscript.** The brief specifies
  `Base → Shifter/Robat → Coeng+Sub → Vowel → Signs`. Much existing Khmer text (and the newer Khmer encoding-structure
  proposals discussed at Unicode) puts the subscript *before* the shifter (`Base → Coeng+Sub → Shifter → Vowel`).
  Search only works well if the keyboard matches the order of the text people search. The normaliser will support
  both; we need to pick the default.
* **Q4 Dictionary data** — is a licensed NCKL word list already available, or do we start with the sample list?
