#!/usr/bin/env bash
# Builds the macOS version of the GradeFlow desktop app: GradeFlow.app with its own Java
# runtime (no Java install needed), packed in a .dmg (open it, drag GradeFlow to Applications).
#
# Run on a Mac with JDK 17+ (it includes jpackage) and Maven, from the project folder:
#   bash packaging/build-macos.sh [version] [label]
#     version  defaults to the version in pom.xml
#     label    used in the file name, e.g. apple-silicon or intel (default: this Mac's chip)
#   SKIP_BUILD=1 reuses an existing target/gradeflow-<version>-all.jar.
#
# Output: dist/GradeFlow-<version>-macos-<label>.dmg (and the app in dist/mac-app/).
#
# The app gets a free "ad-hoc" signature, not an Apple Developer ID (that needs a paid
# account), so the first time it is opened macOS asks the user to allow it:
# System Settings > Privacy & Security > Open Anyway. The release notes explain this.
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-$(sed -n 's:^    <version>\(.*\)</version>$:\1:p' pom.xml | head -n 1)}"
case "$(uname -m)" in
    arm64)  DEFAULT_LABEL=apple-silicon ;;
    x86_64) DEFAULT_LABEL=intel ;;
    *)      DEFAULT_LABEL="$(uname -m)" ;;
esac
LABEL="${2:-$DEFAULT_LABEL}"
DMG="dist/GradeFlow-$VERSION-macos-$LABEL.dmg"

if [ "${SKIP_BUILD:-0}" != "1" ]; then
    echo "Building and testing the desktop app (mvn clean package)..."
    mvn -q -B clean package
fi
JAR="target/gradeflow-$VERSION-all.jar"
[ -f "$JAR" ] || { echo "Not found: $JAR (run without SKIP_BUILD)" >&2; exit 1; }

rm -rf dist/mac-input dist/mac-app dist/mac-dmg "$DMG"
mkdir -p dist/mac-input dist/mac-app dist/mac-dmg
cp "$JAR" dist/mac-input/gradeflow.jar

echo "Creating GradeFlow.app with its own Java runtime (jpackage)..."
# Modules from: jdeps --print-module-deps --ignore-missing-deps --multi-release 17 <jar>
jpackage --type app-image --name GradeFlow --app-version "$VERSION" \
    --vendor GradeFlow --description "GradeFlow - Semester Grade Management" \
    --icon packaging/macos/GradeFlow.icns \
    --mac-package-identifier com.gradeflow.desktop --mac-package-name GradeFlow \
    --input dist/mac-input --main-jar gradeflow.jar --main-class com.gradeflow.Main \
    --add-modules java.base,java.compiler,java.desktop,java.sql \
    --jlink-options "--strip-debug --strip-native-commands --no-man-pages --no-header-files --compress=2" \
    --dest dist/mac-app
APP="dist/mac-app/GradeFlow.app"

echo "Signing (ad-hoc, free) so the app can run on Apple Silicon..."
codesign --force --deep --sign - "$APP"
codesign --verify --deep --strict --verbose=2 "$APP"

echo "Creating the disk image..."
ditto "$APP" dist/mac-dmg/GradeFlow.app
ln -s /Applications dist/mac-dmg/Applications
cat > "dist/mac-dmg/How to open GradeFlow.txt" <<EOF
GradeFlow $VERSION - Semester Grade Management (macOS)

1. Drag GradeFlow onto the Applications folder in this window.
2. Open Applications and double-click GradeFlow.

THE FIRST TIME ONLY, macOS blocks it, because GradeFlow is not registered with Apple
(that needs a paid Apple Developer account). To allow it:
  - Click "Done" (not "Move to Trash") on the message.
  - Open System Settings > Privacy & Security, scroll down to
    "GradeFlow was blocked to protect your Mac" and click "Open Anyway".
  - Enter your Mac password if asked, then click "Open Anyway" again.
  On macOS 14 or older you can instead Control-click GradeFlow > Open > Open.

If macOS says "GradeFlow is damaged and can't be opened", open Terminal and run:
  xattr -dr com.apple.quarantine /Applications/GradeFlow.app
then open GradeFlow again.

No Java needed: it is included. Your data is saved on this Mac in
~/Library/Application Support/GradeFlow and works fully offline.
EOF
hdiutil create -volname "GradeFlow $VERSION" -srcfolder dist/mac-dmg -ov -format UDZO "$DMG"
rm -rf dist/mac-input dist/mac-dmg

echo
echo "Done: $DMG ($(du -h "$DMG" | cut -f1))"
