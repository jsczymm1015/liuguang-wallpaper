#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
./test.sh
tmp=$(mktemp -d build/https.XXXXXX)
export TEST_STORE_PASSWORD="$(openssl rand -hex 24)"
keytool -genkeypair -storetype PKCS12 -keystore "$tmp/test.p12" -storepass:env TEST_STORE_PASSWORD -alias localhost -keyalg RSA -keysize 2048 -validity 1 -dname "CN=localhost" -ext SAN=ip:127.0.0.1,dns:api.openai.com,dns:text.example.org,dns:image.example.org,dns:cdn.example.org
javac -cp 'deps/*:build/tests' -d build/tests tests/TlsTest.java
java -cp 'deps/*:build/tests' cn.shijing.wallpaper.TlsTest "$tmp/test.p12" "$@"
