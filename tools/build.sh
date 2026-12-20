#!/usr/bin/env bash
# Build ResyTube for MIDP 2.0 / CLDC 1.1.
#
#   ./tools/build.sh            -> dist/ResyTube-<version>.jar and .jad
#
set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
VERSION="0.3.1"
[ "${1:-}" = "test" ] && VERSION="${RT_TEST_VERSION:-0.1.1}"
NAME="ResyTube"
MIDLET="rt.app.ResyTube"
ARTIFACT="$NAME-$VERSION"

# JDK 8 is needed for -source 1.3; the sibling projects ship one.
JDK=""
for d in "${JDK8_HOME:-}" "$ROOT/../resygram/.tools/jdk8"; do
  if [ -n "$d" ] && [ -x "$d/bin/javac" ]; then JDK="$d"; break; fi
done
if [ -z "$JDK" ]; then echo "JDK 8 not found (set JDK8_HOME)" >&2; exit 1; fi
SDK="$ROOT/sdk"
[ -f "$SDK/microemu-cldc-2.0.4.jar" ] || SDK="$ROOT/../resygram/sdk"
PG="$SDK/proguard-7.4.2/lib/proguard.jar"
[ -f "$PG" ] || PG="$ROOT/../resygram/sdk/proguard-7.4.2/lib/proguard.jar"
BOOT="$SDK/microemu-cldc-2.0.4.jar:$SDK/microemu-midp-2.0.4.jar:$JDK/jre/lib/rt.jar"

BUILD="$ROOT/build"; CLASSES="$BUILD/classes"; PREVER="$BUILD/preverified"; DIST="$ROOT/dist"
rm -rf "$CLASSES" "$PREVER"; mkdir -p "$CLASSES" "$PREVER" "$DIST"
find "$ROOT/src" -name '*.java' | sort > "$BUILD/sources.txt"
echo "==> compiling $(wc -l < "$BUILD/sources.txt") files"
"$JDK/bin/javac" -source 1.3 -target 1.1 -nowarn -encoding UTF-8 -bootclasspath "$BOOT" -d "$CLASSES" @"$BUILD/sources.txt" 2>&1 | grep -v "^Note\|warning: \[options\]\|^1 warning\|^[0-9]* warnings" || true
[ -n "$(find "$CLASSES" -name '*.class' | head -1)" ] || { echo "compile failed" >&2; exit 1; }

echo "==> preverifying"
"$JDK/bin/java" -jar "$PG" -injars "$CLASSES" -outjars "$PREVER" -microedition \
  -dontshrink -dontoptimize -dontobfuscate -dontwarn \
  -libraryjars "$SDK/microemu-cldc-2.0.4.jar" -libraryjars "$SDK/microemu-midp-2.0.4.jar" -libraryjars "$JDK/jre/lib/rt.jar" \
  -keep "class $MIDLET { public <init>(); }" > "$BUILD/proguard.log" 2>&1 || { cat "$BUILD/proguard.log" >&2; exit 1; }
cp -R "$ROOT/res/." "$PREVER/"
# Test builds carry a short song so the player can be tried with no network: ./tools/build.sh test
if [ "${1:-}" = "test" ]; then cp "$ROOT/test/res/selftest.mp3" "$PREVER/"; ARTIFACT="$ARTIFACT-test"; fi

PERM="javax.microedition.io.Connector.http, javax.microedition.io.Connector.socket, javax.microedition.io.Connector.file.read, javax.microedition.io.Connector.file.write"
cat > "$BUILD/MANIFEST.MF" <<EOF
Manifest-Version: 1.0
MIDlet-1: $NAME, /icon.png, $MIDLET
MIDlet-Name: $NAME
MIDlet-Version: $VERSION
MIDlet-Vendor: resymbian
MIDlet-Icon: /icon.png
MIDlet-Permissions-Opt: $PERM
MicroEdition-Configuration: CLDC-1.1
MicroEdition-Profile: MIDP-2.0
EOF
"$JDK/bin/jar" cfm "$DIST/$ARTIFACT.jar" "$BUILD/MANIFEST.MF" -C "$PREVER" .
SIZE=$(wc -c < "$DIST/$ARTIFACT.jar" | tr -d ' ')
cat > "$DIST/$ARTIFACT.jad" <<EOF
MIDlet-1: $NAME, /icon.png, $MIDLET
MIDlet-Name: $NAME
MIDlet-Version: $VERSION
MIDlet-Vendor: resymbian
MIDlet-Icon: /icon.png
MIDlet-Permissions-Opt: $PERM
MIDlet-Jar-URL: $ARTIFACT.jar
MIDlet-Jar-Size: $SIZE
MicroEdition-Configuration: CLDC-1.1
MicroEdition-Profile: MIDP-2.0
EOF
echo "==> $DIST/$ARTIFACT.jar ($SIZE bytes)"
