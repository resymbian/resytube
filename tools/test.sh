#!/usr/bin/env bash
# Desktop tests: parser and the speaker filter. Needs only a JDK.
set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CP="$ROOT/sdk/microemu-cldc-2.0.4.jar:$ROOT/sdk/microemu-midp-2.0.4.jar"
OUT="$ROOT/build/test-classes"
rm -rf "$OUT"; mkdir -p "$OUT"
javac -nowarn -encoding UTF-8 -cp "$CP" -d "$OUT" \
  $(find "$ROOT/src/rt/model" "$ROOT/src/rt/net" -name '*.java') \
  "$ROOT/src/rt/media/Bits.java" "$ROOT/src/rt/media/Mp3Voicing.java" "$ROOT/src/rt/media/Mp3Filter.java" \
  "$ROOT/test/rttest/AllTests.java" 2>&1 | grep -v '^Note' || true
java -cp "$OUT:$CP" rttest.AllTests "$ROOT/test/fixtures" "$ROOT/test/res/selftest.mp3" "$ROOT/src" "$ROOT/test/res/vbr.mp3"
