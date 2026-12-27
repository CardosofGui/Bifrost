#!/bin/zsh
set -e
cd "${0:a:h}"
./gradlew --no-daemon createDistributable -q
APP=$PWD/app/build/compose/binaries/main/app/Bifrost.app
ID=$(security find-identity -v -p codesigning | grep 'Apple Development' | head -1 | awk '{print $2}')
codesign --force --deep --sign "$ID" "$APP" 2>/dev/null
codesign --verify --deep "$APP"
echo "$APP"
