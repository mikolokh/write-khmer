# Graph Report - Khmer Keyboard  (2026-11-28)

## Corpus Check
- 71 files · ~49,832 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 1309 nodes · 2797 edges · 79 communities (49 shown, 30 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 138 edges (avg confidence: 0.85)
- Token cost: 68,421 input · 0 output

## Community Hubs (Navigation)
- Android IME Service
- Android Keyboard View
- Khmer Composer
- Layout Model
- Word History & Learning
- Built-ins & Core Tests
- Session Theme Catalog
- App Bridge & Settings Editor
- Color & Key Palette
- Theme Model
- iOS Text Proxy
- iOS CI Workflow
- iOS App Model
- Branding & Logo
- Keyboard Session
- iOS Keyboard Controller
- iOS Keyboard Surface
- iOS Learned Words
- iOS About & Sharing
- Khmer Cluster Parsing
- Android Settings Store
- Session Key Rendering
- iOS Key Drawing
- Khmer Character Categories
- iOS Theme Preview
- Cluster Segmenter
- iOS Architecture Docs
- Theme Tests
- Android App Screens
- Normalizer Tests
- English QWERTY Layout
- Khmer NiDA Layout
- Session Touch & Cursor
- Session Feedback & Long-press
- Xcode Build Settings
- Xcode Info.plist
- Composer Design Docs
- Cluster Normalizer
- Theme Codec
- Key Geometry
- Android Architecture Docs
- Build & Session Docs
- Built-in Loader & Word List
- Theme Contrast Checks
- iOS Source Files
- XcodeGen Project
- Symbols Layout
- Xcode Keyboard Target
- Xcode App Entitlements
- Android About Screen
- Xcode Schemes
- Keyboard Extension Plist
- Dictionary Pipeline Docs
- Privacy & App Store Docs
- Theme Selection
- iOS Input View
- App Tabs
- iOS App Entry
- iOS Shared Strings
- Press Animations
- Engine Modules Docs
- Touch Modes
- Xcode Sources
- Shift State
- Branding README
- Graphify Rules
- Repo Structure Doc

## God Nodes (most connected - your core abstractions)
1. `KeyboardSession` - 75 edges
2. `Theme` - 53 edges
3. `KhmerImeService` - 48 edges
4. `WordHistory` - 47 edges
5. `KeyboardView` - 42 edges
6. `KeyboardSurface` - 33 edges
7. `KeyboardSettings` - 32 edges
8. `AppModel` - 27 edges
9. `Field` - 26 edges
10. `KhmerComposerTest` - 26 edges

## Surprising Connections (you probably didn't know these)
- `Write Khmer for iPhone and iPad` --references--> `KeyboardSession`  [INFERRED]
  ios/README.md → core/src/commonMain/kotlin/org/khmerkb/core/session/KeyboardSession.kt
- `iOS Companion App (SwiftUI, App/)` --semantically_similar_to--> `iOS Container App (SwiftUI)`  [INFERRED] [semantically similar]
  ios/README.md → ARCHITECTURE.md
- `iOS Keyboard (UIKit extension, Keyboard/)` --semantically_similar_to--> `iOS Keyboard Extension (UIKit UIInputViewController)`  [INFERRED] [semantically similar]
  ios/README.md → ARCHITECTURE.md
- `Full Access optional (no vibration, no learned-word sharing)` --semantically_similar_to--> `iOS Full Access`  [INFERRED] [semantically similar]
  ios/README.md → ARCHITECTURE.md
- `iOS Keyboard (UIKit extension, Keyboard/)` --references--> `KeyboardSession (core session)`  [EXTRACTED]
  ios/README.md → ARCHITECTURE.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **KMP engine modules in commonMain** — architecture_khmerchar, architecture_clustersegmenter, architecture_clusternormalizer, architecture_composer, architecture_layout_package, architecture_dict_package, architecture_segment_package, architecture_suggest_package, architecture_spell_package, architecture_theme_package, architecture_settings_package [EXTRACTED 1.00]
- **Dictionary build pipeline flow** — architecture_nckl_dictionary_2022, architecture_sample_words, architecture_build_dict_py, architecture_kdict_format, architecture_dict_package [EXTRACTED 1.00]
- **iOS app/extension sharing via App Group** — ios_readme_keyboard_extension, ios_readme_companion_app, ios_readme_shared_app_group_storage, ios_readme_full_access_optional [INFERRED 0.85]

## Communities (79 total, 30 thin omitted)

### Community 1 - "Android Keyboard View"
Cohesion: 0.06
Nodes (14): KeyboardView, Mode, CANCELLED, CURSOR, REPEAT, TAP, VARIANTS, Pointer (+6 more)

### Community 2 - "Khmer Composer"
Cohesion: 0.09
Nodes (16): ComposerConfig, EditResult, Apply, Native, Rejected, KhmerComposer, AutoCorrection, Step (+8 more)

### Community 3 - "Layout Model"
Cohesion: 0.06
Nodes (31): DigitStyle, ARABIC, KHMER, KeyboardLayout, KeyboardPage, KeyRow, KeySpec, KeyType (+23 more)

### Community 4 - "Word History & Learning"
Cohesion: 0.09
Nodes (8): LearnedWords, WordHistory, Entry, NextWords, Suggester, WordList, NextWordTest, WordHistoryTest

### Community 6 - "Built-ins & Core Tests"
Cohesion: 0.06
Nodes (5): EmojiMap, Golden, KeyGeometryTest, LayoutTest, EmojiMapTest

### Community 7 - "Session Theme Catalog"
Cohesion: 0.10
Nodes (6): ThemeCatalog, FieldInfo, KeyCell, AppBridgeTest, FakeHost, KeyboardSessionTest

### Community 8 - "App Bridge & Settings Editor"
Cohesion: 0.09
Nodes (11): BackspaceMode, CLUSTER, CODE_POINT, SettingsEditor, AutoCorrectMode, ASK, AUTO_REPLACE, OFF (+3 more)

### Community 9 - "Color & Key Palette"
Cohesion: 0.12
Nodes (5): Color, KeyPalette, SpacebarStyle, Colors, SpacebarStyleTest

### Community 10 - "Theme Model"
Cohesion: 0.15
Nodes (18): Appearance, DARK, LIGHT, Background, BackgroundType, GRADIENT, IMAGE, SOLID (+10 more)

### Community 12 - "iOS CI Workflow"
Cohesion: 0.09
Nodes (21): runs-on, steps, timeout-minutes, jobs, build, name, on, pull_request (+13 more)

### Community 13 - "iOS App Model"
Cohesion: 0.21
Nodes (6): AppModel, .keyboardEnabled, .language, .themeMode, SettingsView, .body

### Community 14 - "Branding & Logo"
Cohesion: 0.13
Nodes (8): Android adaptive-icon foreground (ic_launcher_foreground.xml), Write Khmer Logo, Logo design (ស on gold pen stroke, indigo), Noto Sans Khmer (SIL OFL 1.1), font_bytes(), instance(), num(), shaped_path()

### Community 18 - "iOS Keyboard Surface"
Cohesion: 0.14
Nodes (5): KeyboardSurface, .accessibilityElements, .isPad, KeyElement, .stripHeight

### Community 19 - "iOS Learned Words"
Cohesion: 0.12
Nodes (9): .fullAccess, LearnedWordsView, .body, SharedStore, .group, .groupContainer, .groupHistoryURL, .localHistoryURL (+1 more)

### Community 20 - "iOS About & Sharing"
Cohesion: 0.14
Nodes (8): AboutView, .body, ShareSheet, TryView, .body, SetupView, .body, .body

### Community 21 - "Khmer Cluster Parsing"
Cohesion: 0.17
Nodes (3): KhmerCluster, Khmer, KhmerTest

### Community 22 - "Android Settings Store"
Cohesion: 0.16
Nodes (3): SettingsStore, LearnedWordsScreen(), MainActivity

### Community 23 - "Session Key Rendering"
Cohesion: 0.12
Nodes (3): AutoCaps, KeyboardUi, Overlay

### Community 25 - "Khmer Character Categories"
Cohesion: 0.12
Nodes (15): KhmerCategory, COENG, CONSONANT, CURRENCY, DEPENDENT_VOWEL, DIGIT, INDEPENDENT_VOWEL, INHERENT_VOWEL (+7 more)

### Community 26 - "iOS Theme Preview"
Cohesion: 0.27
Nodes (5): ThemePreview, .background, .body, ThemesView, .body

### Community 28 - "iOS Architecture Docs"
Cohesion: 0.19
Nodes (13): App Group Container, iOS Full Access, iOS Container App (SwiftUI), iOS Keyboard Extension (UIKit UIInputViewController), KhmerCore.xcframework, Build on a Mac, iOS Companion App (SwiftUI, App/), Globe key (Khmer/English switch, keyboard switch) (+5 more)

### Community 30 - "Android App Screens"
Cohesion: 0.28
Nodes (8): App(), PreviewKey(), SettingsScreen(), SetupScreen(), TestScreen(), ThemeCard(), ThemesScreen(), Toggle()

### Community 32 - "English QWERTY Layout"
Cohesion: 0.17
Nodes (11): digits, id, import, language, name, en, km, pages (+3 more)

### Community 33 - "Khmer NiDA Layout"
Cohesion: 0.17
Nodes (11): digits, id, import, language, name, en, km, pages (+3 more)

### Community 36 - "Xcode Build Settings"
Cohesion: 0.17
Nodes (12): APPLICATION_EXTENSION_API_ONLY, ASSETCATALOG_COMPILER_APPICON_NAME, ASSETCATALOG_COMPILER_GLOBAL_ACCENT_COLOR_NAME, CODE_SIGN_STYLE, CURRENT_PROJECT_VERSION, DEAD_CODE_STRIPPING, DEVELOPMENT_TEAM, MARKETING_VERSION (+4 more)

### Community 37 - "Xcode Info.plist"
Cohesion: 0.18
Nodes (12): path, properties, CFBundleDisplayName, ITSAppUsesNonExemptEncryption, LSRequiresIPhoneOS, UIApplicationSceneManifest, UILaunchScreen, UISupportedInterfaceOrientations (+4 more)

### Community 38 - "Composer Design Docs"
Cohesion: 0.22
Nodes (6): ClusterNormalizer, Coeng-pending state, Composer, Open Decisions (Q1-Q4), ShifterPosition.AFTER_SUBSCRIPT, Second-vowel composition (េ+ា→ោ)

### Community 39 - "Cluster Normalizer"
Cohesion: 0.24
Nodes (5): ClusterNormalizer, NormalizerConfig, ShifterPosition, AFTER_SUBSCRIPT, BEFORE_SUBSCRIPT

### Community 42 - "Android Architecture Docs"
Cohesion: 0.24
Nodes (10): Android Container App (Compose), Android InputMethodService with Canvas KeyboardView, ClusterSegmenter, Keyboard UX gestures (swipe-down, long-press, spacebar, two-finger), KhmerChar category table (unicode package), Layout JSON model (NiDA layouts), Shared Settings model, Shared Engine (Kotlin Multiplatform core/) (+2 more)

### Community 43 - "Build & Session Docs"
Cohesion: 0.20
Nodes (10): Build Order, GitHub iOS workflow (.github/workflows/ios.yml), KeyboardSession (core session), Khmer Keyboard Architecture Proposal, Performance budget (16 ms key / 50 ms suggest / 300 ms cold start), Build without a Mac (GitHub), Build the Android App (assembleDebug/Release), Build & Test the Engine (:core:jvmTest) (+2 more)

### Community 45 - "Theme Contrast Checks"
Cohesion: 0.27
Nodes (4): ContrastChecker, ContrastIssue, ThemeValidator, ThemeImport

### Community 46 - "iOS Source Files"
Cohesion: 0.31
Nodes (3): KhmerCore, SwiftUI, UIKit

### Community 47 - "XcodeGen Project"
Cohesion: 0.20
Nodes (9): iOS, name, options, bundleIdPrefix, createIntermediateGroups, deploymentTarget, developmentLanguage, settings (+1 more)

### Community 48 - "Symbols Layout"
Cohesion: 0.22
Nodes (8): id, language, name, en, km, pages, $schema, version

### Community 49 - "Xcode Keyboard Target"
Cohesion: 0.25
Nodes (9): embed, framework, target, WriteKhmerKeyboard, dependencies, dependencies, platform, settings (+1 more)

### Community 50 - "Xcode App Entitlements"
Cohesion: 0.25
Nodes (9): path, properties, com.apple.security.application-groups, WriteKhmer, entitlements, platform, settings, type (+1 more)

### Community 51 - "Android About Screen"
Cohesion: 0.32
Nodes (5): AboutScreen(), BuildConfigCompat, keyboardStatus(), loadDonationQr(), shareDonationQr()

### Community 53 - "Xcode Schemes"
Cohesion: 0.25
Nodes (8): config, targets, config, schemes, WriteKhmer, archive, build, run

### Community 54 - "Keyboard Extension Plist"
Cohesion: 0.25
Nodes (8): NSExtensionAttributes, NSExtensionPointIdentifier, NSExtensionPrincipalClass, IsASCIICapable, PrefersRightToLeft, PrimaryLanguage, RequestsOpenAccess, NSExtension

### Community 55 - "Dictionary Pipeline Docs"
Cohesion: 0.29
Nodes (7): tools/dictbuild/build_dict.py, Dictionary Pipeline, .kdict compiled dictionary format, Licensed NCKL Khmer Dictionary 2022, Sample word list (data/sample/sample_words.csv), khmer_dict_2022.csv Schema (headword, pos, frequency), Licensed Dictionary Data Placeholder

### Community 56 - "Privacy & App Store Docs"
Cohesion: 0.29
Nodes (5): App Store Notes, AppModel.showDonation, Bundle IDs (com.writekhmer.keyboard), Privacy manifest (PrivacyInfo.xcprivacy), Donation QR (About tab)

### Community 57 - "Theme Selection"
Cohesion: 0.29
Nodes (6): ThemeMode, DARK, FIXED, LIGHT, SYSTEM, ThemeSelection

### Community 59 - "App Tabs"
Cohesion: 0.33
Nodes (6): Tab, ABOUT, SETTINGS, SETUP, TEST, THEMES

### Community 60 - "iOS App Entry"
Cohesion: 0.40
Nodes (3): RootView, WriteKhmerApp, .body

### Community 61 - "iOS Shared Strings"
Cohesion: 0.33
Nodes (6): Dictionary module (.kdict + user dictionary), mmap dictionary reader (expect/actual), Word Segmentation (Viterbi/DP maximal matching), Khmer Speller (weighted Damerau-Levenshtein), Suggestions (completion, next-word, emoji), ZWSP word-break insertion

### Community 62 - "Press Animations"
Cohesion: 0.33
Nodes (6): Mode, CANCELLED, CURSOR, REPEAT, TAP, VARIANTS

### Community 64 - "Touch Modes"
Cohesion: 0.40
Nodes (5): PressAnimation, GLOW, NONE, RIPPLE, SCALE

### Community 65 - "Xcode Sources"
Cohesion: 0.60
Nodes (5): buildPhase, excludes, path, sources, sources

### Community 66 - "Shift State"
Cohesion: 0.50
Nodes (4): Shift, LOCKED, OFF, ON

## Knowledge Gaps
- **113 isolated node(s):** `COENG`, `CONSONANT`, `CURRENCY`, `DEPENDENT_VOWEL`, `DIGIT` (+108 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 374 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **30 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `KeyboardSession` connect `Keyboard Session` to `Android IME Service`, `Session Touch & Cursor`, `Session Feedback & Long-press`, `Word History & Learning`, `Shift State`, `Session Theme Catalog`, `App Bridge & Settings Editor`, `Key Geometry`, `Color & Key Palette`, `Theme Model`, `Session Editing`, `Session Key Rendering`, `iOS Architecture Docs`, `Press Animations`?**
  _High betweenness centrality (0.177) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `KeyboardSession` (e.g. with `KeyboardSessionTest` and `.learnedWordsAreSavedOnFlush()`) actually correct?**
  _`KeyboardSession` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `COENG`, `CONSONANT`, `CURRENCY` to the rest of the system?**
  _113 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Android IME Service` be split into smaller, more focused modules?**
  _Cohesion score 0.06455399061032864 - nodes in this community are weakly interconnected._
- **Why does `KeyboardSettings` connect `App Bridge & Settings Editor` to `Android IME Service`, `Android Keyboard View`, `Android App UI (Compose)`, `Built-ins & Core Tests`, `Session Theme Catalog`, `Theme Model`, `Keyboard Session`, `Android Settings Store`, `Session Key Rendering`, `Theme Selection`, `Theme Tests`, `Android App Screens`?**
  _High betweenness centrality (0.106) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Theme` (e.g. with `.lowContrastCustomThemeIsFlagged()` and `.shareCodeDropsPhoto()`) actually correct?**
  _`Theme` has 4 INFERRED edges - model-reasoned connections that need verification._
- **Should `Android Keyboard View` be split into smaller, more focused modules?**
  _Cohesion score 0.060528559249786874 - nodes in this community are weakly interconnected._