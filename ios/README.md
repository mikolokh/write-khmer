# Write Khmer for iPhone and iPad

The iOS app has two parts:

- **The keyboard (`Keyboard/`):** a UIKit keyboard extension.
- **The companion app (`App/`):** a SwiftUI app with Setup, Settings with learned words, Themes, Try it and About.

Both use the shared Kotlin engine in `../core`, built as `KhmerCore.xcframework`. The Android keyboard uses
the same engine, so on both platforms:

- the typing rules work the same way: Khmer clusters, the two-step spacebar, one-character backspace, hold ⌫ or
  swipe it left to delete a word, swipe-down letters, long-press variants, and the two-finger 4/5-row switch;
- the suggestions and word learning are the same;
- the layouts and themes are the same.

Most of the keyboard's behaviour lives in `KeyboardSession` (`core/.../session/`), which is unit-tested. The
Swift code only draws keys and passes text to iOS.

```
ios/
  project.yml            XcodeGen definition of the Xcode project (iPhone + iPad, iOS 15+)
  App/                   companion app (SwiftUI) + Assets (icon, logo, donation QR)
  Keyboard/              keyboard extension (UIInputViewController + Core Graphics drawing)
  Shared/                App Group storage used by both
```

## Build without a Mac (GitHub)

The workflow at `.github/workflows/ios.yml` runs on a free GitHub macOS machine. To use it, push the project
to a GitHub repository. On every push it:

1. runs the engine tests on the iOS simulator;
2. builds the XCFramework;
3. compiles the app and keyboard for iPhone and iPad.

You can follow it on the repository's **Actions** tab. It checks that everything compiles but doesn't sign
the app. To put the app on a real device or on the App Store, you still need Xcode and an Apple Developer
account, as described in the next section.

## Build on a Mac

You need:
- Xcode 16 or later;
- JDK 17 (`brew install --cask temurin@17`);
- XcodeGen (`brew install xcodegen`).

```sh
./gradlew :core:assembleKhmerCoreReleaseXCFramework   # from the repository root
cd ios
xcodegen generate
open WriteKhmer.xcodeproj
```

1. In Xcode, select each target (**WriteKhmer** and **WriteKhmerKeyboard**). Under **Signing & Capabilities**,
   choose your team. Automatic signing creates the App Group `group.com.writekhmer.keyboard`.
2. Run the **WriteKhmer** scheme on your iPhone or iPad.
3. On the device, go to Settings → Write Khmer → Keyboards and turn on **Write Khmer**. "Allow Full Access" is
   optional.
4. Rebuild the XCFramework (step 1 of the commands above) whenever `core/` changes.

## How iOS differs from Android

- **Password fields:** iOS always shows its own keyboard there.
- **Full Access** is optional. The keyboard works without it, but:
  - it can't vibrate;
  - it can't share learned words with the app, so they stay inside the keyboard;
  - settings changed in the app reach the keyboard only with Full Access.

  The keyboard has no network code either way.
- **The 🌐 key:** a tap switches Khmer ⇄ English. Touch and hold it to switch to another keyboard; iOS
  requires a way to do that.
- **App language:** iOS has no Khmer system language, so the app has its own ខ្មែរ / English switch on the
  Setup tab.
- **Custom photo themes** aren't on iOS yet. All built-in themes are.

## App Store notes

- **Bundle IDs:**
  - app: `com.writekhmer.keyboard` (the same as the Android package);
  - keyboard: `com.writekhmer.keyboard.keyboard`.

  An App Store bundle ID can't be changed after the first upload.
- **Donation QR:** App Review may reject donations to the developer made outside in-app purchase (guideline
  3.1.1). If that happens, set `AppModel.showDonation = false` in `App/AppModel.swift`.
- **Privacy:**
  - privacy manifests are included (`PrivacyInfo.xcprivacy`);
  - for App Privacy, answer "Data Not Collected";
  - you still need a privacy policy URL.
- **Screenshots:** App Store Connect needs iPhone 6.9" and iPad 13" screenshots.
