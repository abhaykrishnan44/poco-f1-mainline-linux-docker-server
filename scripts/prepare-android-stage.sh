#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
original=${1:?Usage: prepare-android-stage.sh /path/to/android-boot.img}
[ "$(shasum -a 256 "$original" | awk '{print $1}')" = <your-android-boot-sha256> ]
[ -f local/selector.img ]
[ ! -e local/android-stage ] || { echo 'Stage already exists' >&2; exit 1; }
mkdir -m 700 local/android-stage
cp "$original" local/android-stage/android.img
cp local/selector.img local/android-stage/selector.img
cp scripts/{rearm-template.sh,install-android.sh} local/android-stage/
