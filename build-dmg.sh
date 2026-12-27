#!/bin/zsh
set -e
cd "${0:a:h}"
APP=$(./build-app.sh | tail -1)
STAGE=$(mktemp -d)
ditto "$APP" "$STAGE/Bifrost.app"
ln -s /Applications "$STAGE/Applications"
mkdir -p dist
hdiutil create -quiet -ov -volname Bifrost -srcfolder "$STAGE" -format UDZO dist/Bifrost-1.0.0.dmg
rm -r "$STAGE" "$APP"
hdiutil verify -quiet dist/Bifrost-1.0.0.dmg
echo "$PWD/dist/Bifrost-1.0.0.dmg"
