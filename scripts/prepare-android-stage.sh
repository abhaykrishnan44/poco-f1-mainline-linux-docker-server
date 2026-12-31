#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
original=${1:?Usage: prepare-android-stage.sh /path/to/android-boot.img}
ANDROID_SHA=${ANDROID_BOOT_SHA256:?Set ANDROID_BOOT_SHA256 to your original 64 MiB Android boot.img SHA-256}
[ "$(shasum -a 256 "$original" | awk '{print $1}')" = "$ANDROID_SHA" ]
[ -f local/selector.img ]
[ ! -e local/android-stage ] || { echo 'Stage already exists' >&2; exit 1; }
mkdir -m 700 local/android-stage
cp "$original" local/android-stage/android.img
cp local/selector.img local/android-stage/selector.img
cp scripts/{rearm-template.sh,install-android.sh} local/android-stage/
