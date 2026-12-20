#!/usr/bin/env bash
# Download pinned SDK toolchain dependencies into sdk/
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="$ROOT/sdk"
mkdir -p "$SDK"

BASE_MAVEN="https://repo1.maven.org/maven2"

if [ ! -f "$SDK/microemu-cldc-2.0.4.jar" ]; then
    echo "==> Downloading microemu-cldc-2.0.4.jar..."
    curl -fsSL "$BASE_MAVEN/org/microemu/microemu-cldc/2.0.4/microemu-cldc-2.0.4.jar" -o "$SDK/microemu-cldc-2.0.4.jar"
fi

if [ ! -f "$SDK/microemu-midp-2.0.4.jar" ]; then
    echo "==> Downloading microemu-midp-2.0.4.jar..."
    curl -fsSL "$BASE_MAVEN/org/microemu/microemu-midp/2.0.4/microemu-midp-2.0.4.jar" -o "$SDK/microemu-midp-2.0.4.jar"
fi

if [ ! -f "$SDK/proguard-7.4.2/lib/proguard.jar" ]; then
    echo "==> Downloading ProGuard 7.4.2..."
    curl -fsSL "https://github.com/Guardsquare/proguard/releases/download/v7.4.2/proguard-7.4.2.zip" -o "$SDK/proguard-7.4.2.zip"
    unzip -q -o "$SDK/proguard-7.4.2.zip" -d "$SDK"
    rm -f "$SDK/proguard-7.4.2.zip"
fi

echo "==> SDK bootstrap complete."
