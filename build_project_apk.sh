#!/usr/bin/env bash
set -euo pipefail

# Build a debug APK from a saved .qmania.zip project (local path or Google Drive URL)
# and save the resulting APK into the projects/ directory.
#
# Usage:
#   ./build_project_apk.sh <path-to-project.qmania.zip | google-drive-url>

if [ $# -lt 1 ]; then
  echo "Usage: ./build_project_apk.sh <path-to-project.qmania.zip | google-drive-url>"
  exit 1
fi

SOURCE="$1"
ROOT_DIR="$(pwd)"
PROJECTS_DIR="$ROOT_DIR/projects"
TMP_DIR="$(mktemp -d)"
ZIP_PATH="$TMP_DIR/project.qmania.zip"
IMPORT_ASSET_DIR="$ROOT_DIR/app/src/main/assets/imported_project"

cleanup() {
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

mkdir -p "$PROJECTS_DIR"

if [[ "$SOURCE" =~ ^https?:// ]]; then
  echo "Downloading project archive from URL..."
  DOWNLOAD_URL="$SOURCE"
  if [[ "$SOURCE" =~ drive\.google\.com/file/d/([^/]+) ]]; then
    FILE_ID="${BASH_REMATCH[1]}"
    DOWNLOAD_URL="https://drive.google.com/uc?export=download&id=${FILE_ID}"
  elif [[ "$SOURCE" =~ drive\.google\.com.*[?&]id=([^&]+) ]]; then
    FILE_ID="${BASH_REMATCH[1]}"
    DOWNLOAD_URL="https://drive.google.com/uc?export=download&id=${FILE_ID}"
  fi
  curl -fL "$DOWNLOAD_URL" -o "$ZIP_PATH"
else
  if [ ! -f "$SOURCE" ]; then
    echo "ERROR: File not found: $SOURCE"
    exit 1
  fi
  cp "$SOURCE" "$ZIP_PATH"
fi

if [ ! -s "$ZIP_PATH" ]; then
  echo "ERROR: Downloaded/copied archive is empty."
  exit 1
fi

echo "Extracting project archive into $IMPORT_ASSET_DIR..."
rm -rf "$IMPORT_ASSET_DIR"
mkdir -p "$IMPORT_ASSET_DIR"
unzip -oq "$ZIP_PATH" -d "$IMPORT_ASSET_DIR"

if [ ! -f "$IMPORT_ASSET_DIR/story.json" ]; then
  echo "ERROR: story.json not found in archive!"
  exit 1
fi

RAW_BASE="$(basename "$SOURCE" | cut -d'?' -f1)"
SLUG="$(echo "${RAW_BASE%.zip}" | sed 's/\.qmania$//' | tr '[:upper:]' '[:lower:]' | sed 's/[^a-z0-9_-]/_/g')"
if [ -z "$SLUG" ]; then
  SLUG="project_$(date +%Y%m%d_%H%M%S)"
fi

echo "Building debug APK with exact Gradle command..."
gradle :app:assembleDebug --stacktrace --no-daemon

APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
if [ ! -f "$APK_PATH" ] || [ ! -s "$APK_PATH" ]; then
  echo "ERROR: Expected debug APK missing or empty at $APK_PATH"
  if [ -d "app/build/outputs/apk" ]; then
    find app/build/outputs/apk -type f -name "*.apk"
  fi
  exit 1
fi

OUT_APK="$PROJECTS_DIR/${SLUG}-debug.apk"
cp "$APK_PATH" "$OUT_APK"
echo "SUCCESS: Saved project APK to $OUT_APK"
ls -lh "$OUT_APK"
