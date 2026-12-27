#!/bin/zsh
set -e
cd "${0:a:h}"
APP=$(./build-app.sh | tail -1)
VERSION=$(plutil -extract CFBundleShortVersionString raw "$APP/Contents/Info.plist")
STAGE=$(mktemp -d)
ditto "$APP" "$STAGE/Bifrost.app"
ln -s /Applications "$STAGE/Applications"
mkdir -p dist
hdiutil create -quiet -ov -volname Bifrost -srcfolder "$STAGE" -format UDZO dist/Bifrost-$VERSION.dmg
rm -r "$STAGE" "$APP"
hdiutil verify -quiet dist/Bifrost-$VERSION.dmg
echo "$PWD/dist/Bifrost-$VERSION.dmg"
