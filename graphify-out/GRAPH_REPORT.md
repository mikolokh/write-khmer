# Graph Report - Khmer Keyboard  (2026-11-28)

## Corpus Check
- 80 files · ~49,894 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 20 file(s) not represented in the graph (top: .xml 12, .properties 2, .xcprivacy 2)

## Summary
- 1283 nodes · 2871 edges · 82 communities (48 shown, 34 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 151 edges (avg confidence: 0.85)
- Token cost: 62,020 input · 0 output

## Community Hubs (Navigation)
- Keyboard View Rendering
- Cluster Segmentation
- IME Service
- Layout.kt
- Composer & Normalizer Config
- Word History Learning
- Khmer Engine Design Docs
- Theme
- Platform Architecture Docs
- Color & Contrast
- Theme Codec & Sharing
- BuiltIn
- Container App Screens
- English QWERTY Layout
- Khmer NiDA Layout
- Settings Store
- Keyboard Settings Model
- Symbols Layout
- Touch Gesture Modes
- Localized Text
- Main Activity
- App Tabs
- Press Animations
- KeyboardSession
- KeyboardSessionTest
- Background Types
- Android App Build
- Build Order & Budgets
- Repo Structure & Fonts
- Graphify Rules
- Settings Package
- KeyboardViewController
- with
- KeyboardSurface
- AppModel
- SharedStore
- ProxyTextHost
- LayoutRepository
- Test
- Test
- .t
- SettingsEditor
- View
- base
- properties
- ThemeCodec
- AppBridge.kt
- KhmerCore
- KeyType
- .check
- ShareSheet
- project.yml
- WriteKhmerKeyboard
- WriteKhmer
- .boxes
- WriteKhmer
- NSExtensionAttributes
- Composable
- RootView
- ThemeCatalog
- ThemeMode
- LocalizedText
- Mode
- Strings
- Write Khmer for iPhone and iPad
- ClickInputView
- sources
- LearnedWordsView
- UIColor

## God Nodes (most connected - your core abstractions)
1. `KeyboardSession` - 75 edges
2. `Theme` - 53 edges
3. `KhmerImeService` - 48 edges
4. `WordHistory` - 46 edges
5. `KeyboardView` - 42 edges
6. `KeyboardSurface` - 33 edges
7. `KeyboardSettings` - 32 edges
8. `AppModel` - 27 edges
9. `KeyboardSessionTest` - 26 edges
10. `KhmerComposer` - 26 edges

## Surprising Connections (you probably didn't know these)
- `Write Khmer for iPhone and iPad` --references--> `KeyboardSession`  [INFERRED]
  ios/README.md → core/src/commonMain/kotlin/org/khmerkb/core/session/KeyboardSession.kt
- `khmer_dict_2022.csv Schema (headword, pos, frequency)` --semantically_similar_to--> `khmer_dict_2022.csv (licensed NCKL dictionary export)`  [INFERRED] [semantically similar]
  data/licensed/README.md → ARCHITECTURE.md
- `SettingsScreen()` --references--> `KeyboardSettings`  [EXTRACTED]
  android/app/src/main/kotlin/org/khmerkb/android/MainActivity.kt → core/src/commonMain/kotlin/org/khmerkb/core/settings/KeyboardSettings.kt
- `ThemesScreen()` --references--> `KeyboardSettings`  [EXTRACTED]
  android/app/src/main/kotlin/org/khmerkb/android/MainActivity.kt → core/src/commonMain/kotlin/org/khmerkb/core/settings/KeyboardSettings.kt
- `ThemeCard()` --references--> `Theme`  [EXTRACTED]
  android/app/src/main/kotlin/org/khmerkb/android/MainActivity.kt → core/src/commonMain/kotlin/org/khmerkb/core/theme/Theme.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Dictionary build flow: CSV to .kdict to runtime reader** — architecture_khmer_dict_2022_csv, architecture_sample_words_csv, architecture_build_dict_py, architecture_kdict_format, architecture_mmap_dictionary_reader, architecture_dict_package [EXTRACTED 1.00]
- **Shared engine packages in core/commonMain** — architecture_shared_engine_kmp, architecture_unicode_khmerchar, architecture_clustersegmenter, architecture_clusternormalizer, architecture_composer, architecture_layout_package, architecture_dict_package, architecture_segment_package, architecture_suggest_package, architecture_spell_package, architecture_theme_package, architecture_settings_package [EXTRACTED 1.00]
- **Composer Khmer text rules** — architecture_composer, architecture_cluster_grammar, architecture_coeng_pending, architecture_cluster_backspace, architecture_zwsp [INFERRED 0.85]

## Communities (82 total, 34 thin omitted)

### Community 0 - "Keyboard View Rendering"
Cohesion: 0.05
Nodes (18): KeyboardView, Mode, CANCELLED, CURSOR, REPEAT, TAP, VARIANTS, Pointer (+10 more)

### Community 1 - "Cluster Segmentation"
Cohesion: 0.05
Nodes (25): ClusterNormalizer, ClusterSegmenter, KhmerCluster, Step, Ok, Reject, Khmer, KhmerCategory (+17 more)

### Community 2 - "IME Service"
Cohesion: 0.06
Nodes (4): KhmerImeService, Listener, EmojiMap, EmojiMapTest

### Community 3 - "Layout.kt"
Cohesion: 0.19
Nodes (10): DigitStyle, ARABIC, KHMER, KeyboardLayout, KeyboardPage, KeyRow, RowMode, FIVE_ROW (+2 more)

### Community 4 - "Composer & Normalizer Config"
Cohesion: 0.08
Nodes (17): NormalizerConfig, ShifterPosition, AFTER_SUBSCRIPT, BEFORE_SUBSCRIPT, ComposerConfig, EditResult, Apply, Native (+9 more)

### Community 5 - "Word History Learning"
Cohesion: 0.08
Nodes (9): LearnedWords, WordHistory, Entry, NextWords, Suggester, WordList, NextWordTest, WordHistoryTest (+1 more)

### Community 7 - "Khmer Engine Design Docs"
Cohesion: 0.19
Nodes (10): Backspace by Cluster, Khmer Cluster Grammar, ClusterNormalizer, ClusterSegmenter, Coeng-pending State, Composer, Open Decisions (Q1-Q4), unicode package / KhmerChar category table (+2 more)

### Community 8 - "Theme"
Cohesion: 0.13
Nodes (23): Appearance, DARK, LIGHT, Background, BackgroundType, GRADIENT, IMAGE, SOLID (+15 more)

### Community 10 - "Platform Architecture Docs"
Cohesion: 0.20
Nodes (11): Android Container App (Compose), Android InputMethodService with Canvas KeyboardView, Golden Tests (ស្ត្រី, ព្រះរាជាណាចក្រកម្ពុជា, ...), iOS Keyboard Extension (UIKit UIInputViewController), Khmer Keyboard Architecture Proposal, KhmerCore.xcframework, Rust + UniFFI (alternative engine tech), Shared Engine (Kotlin Multiplatform core/) (+3 more)

### Community 11 - "Color & Contrast"
Cohesion: 0.12
Nodes (5): Color, KeyPalette, SpacebarStyle, Colors, SpacebarStyleTest

### Community 12 - "Theme Codec & Sharing"
Cohesion: 0.16
Nodes (4): font_bytes(), instance(), num(), shaped_path()

### Community 14 - "Container App Screens"
Cohesion: 0.28
Nodes (6): AboutScreen(), BuildConfigCompat, keyboardStatus(), loadDonationQr(), SetupScreen(), shareDonationQr()

### Community 15 - "English QWERTY Layout"
Cohesion: 0.17
Nodes (11): digits, id, import, language, name, en, km, pages (+3 more)

### Community 16 - "Khmer NiDA Layout"
Cohesion: 0.17
Nodes (11): digits, id, import, language, name, en, km, pages (+3 more)

### Community 17 - "Settings Store"
Cohesion: 0.20
Nodes (4): SettingsStore, App(), LearnedWordsScreen(), ThemesScreen()

### Community 18 - "Keyboard Settings Model"
Cohesion: 0.14
Nodes (10): BackspaceMode, CLUSTER, CODE_POINT, AutoCorrectMode, ASK, AUTO_REPLACE, OFF, SUGGEST_ONLY (+2 more)

### Community 19 - "Symbols Layout"
Cohesion: 0.22
Nodes (8): id, language, name, en, km, pages, $schema, version

### Community 20 - "Touch Gesture Modes"
Cohesion: 0.29
Nodes (8): Keyboard Gestures (swipe-down secondary, long-press variants, spacebar trackpad, two-finger row toggle), layout package (Layout JSON model, NiDA layouts), layout.schema.json, NiDA Layouts (4-row, 5-row, symbols, QWERTY), theme package (themes, WCAG checker, share-code), theme.schema.json, Built-in Layouts and Themes JSON (core/src/commonMain/builtin, :core:generateBuiltIns), Project Status Table

### Community 21 - "Localized Text"
Cohesion: 0.43
Nodes (7): tools/dictbuild/build_dict.py, Dictionary Pipeline, khmer_dict_2022.csv (licensed NCKL dictionary export), NCKL / Royal Academy of Cambodia, data/sample/sample_words.csv, khmer_dict_2022.csv Schema (headword, pos, frequency), Licensed Dictionary Data Placeholder

### Community 23 - "App Tabs"
Cohesion: 0.33
Nodes (6): Tab, ABOUT, SETTINGS, SETUP, TEST, THEMES

### Community 24 - "Press Animations"
Cohesion: 0.29
Nodes (7): dict package (compiled dictionary + user dictionary), .kdict Compiled Dictionary Format, mmap Dictionary Reader (expect/actual), segment package (Viterbi word segmentation), spell package (Khmer-aware Damerau-Levenshtein), suggest package (completion, next-word, emoji), ZWSP Insertion

### Community 25 - "KeyboardSession"
Cohesion: 0.05
Nodes (15): KeySpec, ShiftBehavior, SWAP_SUB, UPPERCASE, Variant, KeyLabels, KeyboardSession, Pointer (+7 more)

### Community 26 - "KeyboardSessionTest"
Cohesion: 0.21
Nodes (4): AutoCaps, FieldInfo, KeyCell, KeyboardSessionTest

### Community 27 - "Background Types"
Cohesion: 0.67
Nodes (3): App Group Container, iOS Full Access (optional), iOS Container App (SwiftUI)

### Community 39 - "with"
Cohesion: 0.09
Nodes (21): runs-on, steps, timeout-minutes, jobs, build, name, on, pull_request (+13 more)

### Community 40 - "KeyboardSurface"
Cohesion: 0.14
Nodes (5): KeyboardSurface, .accessibilityElements, .isPad, KeyElement, .stripHeight

### Community 41 - "AppModel"
Cohesion: 0.23
Nodes (5): AppModel, .keyboardEnabled, .language, .themeMode, .body

### Community 42 - "SharedStore"
Cohesion: 0.12
Nodes (7): .fullAccess, SharedStore, .group, .groupContainer, .groupHistoryURL, .localHistoryURL, .wordsChangedAt

### Community 44 - "LayoutRepository"
Cohesion: 0.17
Nodes (3): LayoutCodec, LayoutFormatException, LayoutRepository

### Community 48 - ".t"
Cohesion: 0.21
Nodes (7): TryView, .body, SetupView, .body, ThemesView, .body, .body

### Community 50 - "View"
Cohesion: 0.38
Nodes (3): ThemePreview, .background, .body

### Community 51 - "base"
Cohesion: 0.17
Nodes (12): APPLICATION_EXTENSION_API_ONLY, ASSETCATALOG_COMPILER_APPICON_NAME, ASSETCATALOG_COMPILER_GLOBAL_ACCENT_COLOR_NAME, CODE_SIGN_STYLE, CURRENT_PROJECT_VERSION, DEAD_CODE_STRIPPING, DEVELOPMENT_TEAM, MARKETING_VERSION (+4 more)

### Community 52 - "properties"
Cohesion: 0.18
Nodes (12): path, properties, CFBundleDisplayName, ITSAppUsesNonExemptEncryption, LSRequiresIPhoneOS, UIApplicationSceneManifest, UILaunchScreen, UISupportedInterfaceOrientations (+4 more)

### Community 55 - "KhmerCore"
Cohesion: 0.27
Nodes (4): SettingsView, KhmerCore, SwiftUI, UIKit

### Community 56 - "KeyType"
Cohesion: 0.20
Nodes (10): KeyType, BACKSPACE, CHAR, EMOJI, ENTER, LANGUAGE, PAGE, SHIFT (+2 more)

### Community 57 - ".check"
Cohesion: 0.29
Nodes (4): ContrastChecker, ContrastIssue, ThemeValidator, ThemeImport

### Community 58 - "ShareSheet"
Cohesion: 0.27
Nodes (3): AboutView, .body, ShareSheet

### Community 59 - "project.yml"
Cohesion: 0.20
Nodes (9): iOS, name, options, bundleIdPrefix, createIntermediateGroups, deploymentTarget, developmentLanguage, settings (+1 more)

### Community 60 - "WriteKhmerKeyboard"
Cohesion: 0.25
Nodes (9): embed, framework, target, WriteKhmerKeyboard, dependencies, dependencies, platform, settings (+1 more)

### Community 61 - "WriteKhmer"
Cohesion: 0.25
Nodes (9): path, properties, com.apple.security.application-groups, WriteKhmer, entitlements, platform, settings, type (+1 more)

### Community 64 - "WriteKhmer"
Cohesion: 0.25
Nodes (8): config, targets, config, schemes, WriteKhmer, archive, build, run

### Community 65 - "NSExtensionAttributes"
Cohesion: 0.25
Nodes (8): NSExtensionAttributes, NSExtensionPointIdentifier, NSExtensionPrincipalClass, IsASCIICapable, PrefersRightToLeft, PrimaryLanguage, RequestsOpenAccess, NSExtension

### Community 66 - "Composable"
Cohesion: 0.38
Nodes (5): PreviewKey(), SettingsScreen(), TestScreen(), ThemeCard(), Toggle()

### Community 67 - "RootView"
Cohesion: 0.33
Nodes (3): RootView, WriteKhmerApp, .body

### Community 69 - "ThemeMode"
Cohesion: 0.29
Nodes (6): ThemeMode, DARK, FIXED, LIGHT, SYSTEM, ThemeSelection

### Community 71 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CANCELLED, CURSOR, REPEAT, TAP, VARIANTS

### Community 73 - "Write Khmer for iPhone and iPad"
Cohesion: 0.33
Nodes (5): App Store notes, Build on a Mac, Build without a Mac (GitHub), How iOS differs from Android, Write Khmer for iPhone and iPad

### Community 75 - "sources"
Cohesion: 0.60
Nodes (5): buildPhase, excludes, path, sources, sources

## Knowledge Gaps
- **112 isolated node(s):** `SETUP`, `SETTINGS`, `THEMES`, `TEST`, `ABOUT` (+107 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 377 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **34 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `KeyboardSession` connect `KeyboardSession` to `Keyboard View Rendering`, `IME Service`, `Layout.kt`, `Composer & Normalizer Config`, `Word History Learning`, `Mode`, `Theme`, `Write Khmer for iPhone and iPad`, `Color & Contrast`, `Keyboard Settings Model`, `KeyboardSessionTest`?**
  _High betweenness centrality (0.100) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `KeyboardSession` (e.g. with `KeyboardSessionTest` and `.learnedWordsAreSavedOnFlush()`) actually correct?**
  _`KeyboardSession` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `SETUP`, `SETTINGS`, `THEMES` to the rest of the system?**
  _112 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Keyboard View Rendering` be split into smaller, more focused modules?**
  _Cohesion score 0.052947052947052944 - nodes in this community are weakly interconnected._
- **Why does `Theme` connect `Theme` to `Keyboard View Rendering`, `IME Service`, `Composable`, `ThemeCatalog`, `ThemeMode`, `Compose UI Toolkit`, `LocalizedText`, `Color & Contrast`, `BuiltIn`, `Test`, `Settings Store`, `ThemeCodec`, `AppBridge.kt`, `KeyboardSession`, `.check`?**
  _High betweenness centrality (0.078) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Theme` (e.g. with `.lowContrastCustomThemeIsFlagged()` and `.shareCodeDropsPhoto()`) actually correct?**
  _`Theme` has 4 INFERRED edges - model-reasoned connections that need verification._
- **Should `Cluster Segmentation` be split into smaller, more focused modules?**
  _Cohesion score 0.05473684210526316 - nodes in this community are weakly interconnected._