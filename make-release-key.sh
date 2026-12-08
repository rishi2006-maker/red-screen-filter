#!/usr/bin/env bash
# Creates a release signing key and keystore.properties for RED.
# Keep release.jks and keystore.properties private and backed up: you need the
# same key to install future updates over an existing installation.
set -euo pipefail
cd "$(dirname "$0")"

if [ -f release.jks ]; then
  echo "release.jks already exists; refusing to overwrite it." >&2
  exit 1
fi

read -r -s -p "Choose a keystore password (min 6 chars): " PASS; echo
keytool -genkeypair -v \
  -keystore release.jks -storetype PKCS12 \
  -alias red -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=RED"

cat > keystore.properties <<PROPS
storeFile=release.jks
storePassword=$PASS
keyAlias=red
keyPassword=$PASS
PROPS
chmod 600 keystore.properties release.jks
echo "Done. Now run: ./gradlew assembleRelease"
