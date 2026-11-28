#!/bin/bash
# Builds Write Khmer and installs it on every iPhone/iPad connected to this Mac, signed with a FREE Apple ID.
#
# Before the first run (once):
#   1. Install Xcode from the App Store, open it once and let it install its components.
#   2. Xcode → Settings → Accounts → + → Apple ID: sign in (creates your free "Personal Team").
#   3. Connect the iPhone/iPad by USB, unlock it, tap "Trust". On iOS 16+ turn on
#      Settings → Privacy & Security → Developer Mode (the phone restarts).
#
# Usage, from the repository root:   ios/scripts/install-free.sh            (team found automatically)
#                                    TEAM_ID=ABCDE12345 ios/scripts/install-free.sh
#
# Free-account limits: the app works for 7 days, then run this again. No App Group, so the keyboard keeps its
# settings and learned words to itself. Test bundle IDs end in ".dev" so the real App Store IDs stay free.
# Nothing here needs an administrator password: Java and XcodeGen are downloaded into ~/.writekhmer if missing.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
TOOLS="$HOME/.writekhmer"
mkdir -p "$TOOLS"
cd "$ROOT"

# --- Xcode ------------------------------------------------------------------------------------------------
if [ -z "${DEVELOPER_DIR:-}" ]; then
    for x in /Applications/Xcode.app /Applications/Xcode-*.app; do
        if [ -d "$x/Contents/Developer" ]; then export DEVELOPER_DIR="$x/Contents/Developer"; break; fi
    done
fi
if [ -z "${DEVELOPER_DIR:-}" ]; then echo "✗ Xcode not found in /Applications. Install it from the App Store."; exit 1; fi
echo "• Xcode: $(xcodebuild -version | head -1)"

# --- Java 17 (for Gradle / Kotlin) ------------------------------------------------------------------------
if ! /usr/libexec/java_home -v 17 >/dev/null 2>&1 && [ ! -d "$TOOLS/jdk17" ]; then
    echo "• Downloading Java 17 (Temurin) into $TOOLS …"
    arch=$(uname -m); [ "$arch" = "arm64" ] && a=aarch64 || a=x64
    curl -fsSL "https://api.adoptium.net/v3/binary/latest/17/ga/mac/$a/jdk/hotspot/normal/eclipse" -o "$TOOLS/jdk.tar.gz"
    mkdir -p "$TOOLS/jdk17" && tar -xzf "$TOOLS/jdk.tar.gz" -C "$TOOLS/jdk17" --strip-components=1 && rm "$TOOLS/jdk.tar.gz"
fi
if [ -d "$TOOLS/jdk17/Contents/Home" ]; then export JAVA_HOME="$TOOLS/jdk17/Contents/Home"
else export JAVA_HOME="$(/usr/libexec/java_home -v 17)"; fi
echo "• Java: $("$JAVA_HOME/bin/java" -version 2>&1 | head -1)"

# --- XcodeGen ---------------------------------------------------------------------------------------------
XCODEGEN="$(command -v xcodegen || true)"
if [ -z "$XCODEGEN" ]; then
    XCODEGEN="$TOOLS/xcodegen/bin/xcodegen"
    if [ ! -x "$XCODEGEN" ]; then
        echo "• Downloading XcodeGen into $TOOLS …"
        curl -fsSL "https://github.com/yonaskolb/XcodeGen/releases/latest/download/xcodegen.zip" -o "$TOOLS/xcodegen.zip"
        rm -rf "$TOOLS/xcodegen" && unzip -q "$TOOLS/xcodegen.zip" -d "$TOOLS" && rm "$TOOLS/xcodegen.zip"
    fi
fi

# --- Team (the free "Personal Team" of the Apple ID signed in to Xcode) -------------------------------------
TEAM="${TEAM_ID:-}"
if [ -z "$TEAM" ]; then
    TEAM=$(defaults read com.apple.dt.Xcode IDEProvisioningTeamByIdentifier 2>/dev/null \
        | grep -E 'teamID = ' | head -1 | sed -E 's/.*teamID = "?([A-Z0-9]+)"?;.*/\1/' || true)
fi
if [ -z "$TEAM" ]; then
    TEAM=$(security find-certificate -a -c "Apple Development" -p 2>/dev/null \
        | openssl x509 -noout -subject 2>/dev/null | sed -nE 's/.*OU ?= ?([A-Z0-9]{10}).*/\1/p' | head -1 || true)
fi
if [ -z "$TEAM" ]; then
    echo "✗ No Apple ID team found. In Xcode → Settings → Accounts, add your Apple ID, then run this again"
    echo "  (or pass TEAM_ID=… — shown in Xcode → Settings → Accounts → your team)."
    exit 1
fi
echo "• Signing team: $TEAM"

# --- Devices ----------------------------------------------------------------------------------------------
DEVICES=$(xcrun devicectl list devices --hide-default-columns --columns Identifier --columns State 2>/dev/null \
    | awk '/connected|available/ && $1 ~ /-/ {print $1}' || true)
if [ -z "$DEVICES" ]; then
    echo "✗ No iPhone or iPad connected. Plug it in, unlock it, tap Trust, turn on Developer Mode, try again."
    xcrun devicectl list devices || true
    exit 1
fi

# --- Engine + project -------------------------------------------------------------------------------------
echo "• Building the shared engine (KhmerCore.xcframework) …"
./gradlew --console=plain -q :core:assembleKhmerCoreReleaseXCFramework
(cd ios && "$XCODEGEN" generate --quiet)

# --- Build, sign and install on each device ---------------------------------------------------------------
for UDID in $DEVICES; do
    echo "• Building for device $UDID …"
    xcodebuild -project ios/WriteKhmer.xcodeproj -scheme WriteKhmer -configuration Release \
        -destination "id=$UDID" -derivedDataPath ios/build \
        -allowProvisioningUpdates -allowProvisioningDeviceRegistration \
        DEVELOPMENT_TEAM="$TEAM" WK_ID_SUFFIX=".dev" CODE_SIGN_ENTITLEMENTS="" \
        build -quiet
    echo "• Installing on $UDID …"
    xcrun devicectl device install app --device "$UDID" ios/build/Build/Products/Release-iphoneos/WriteKhmer.app
done

cat <<'EOF'

✓ Installed. On each iPhone/iPad:
  1. Settings → General → VPN & Device Management → your Apple ID → Trust.
  2. Open Write Khmer and follow Setup: Settings → Write Khmer → Keyboards → turn on Write Khmer.
  3. In any app, touch and hold 🌐 and choose Write Khmer.
  With a free Apple ID the app stops opening after 7 days: run this script again to renew it.
EOF
