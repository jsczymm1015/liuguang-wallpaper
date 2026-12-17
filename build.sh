#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set ANDROID_HOME or ANDROID_SDK_ROOT}}"
bt="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
src=app/src/main
mkdir -p .local dist build
shasum -a 256 -c checksums.txt
tmp=$(mktemp -d build/compile.XXXXXX)
mkdir -p "$tmp"/{gen,classes,dex,lib/arm64-v8a,assets/licenses}
cp deps/*LICENSE "$tmp/assets/licenses/"
cp NOTICE.md "$tmp/assets/licenses/"
libraries=(deps/{kotlin-stdlib,okhttp,okio-jvm,snakeyaml}-*.jar)
"$bt/aapt2" compile --dir "$src/res" -o "$tmp/res.zip"
"$bt/aapt2" link -o "$tmp/base.apk" -I "$jar" --manifest "$src/AndroidManifest.xml" -A "$tmp/assets" \
  --java "$tmp/gen" --version-code 11 --version-name 1.6.1 "$tmp/res.zip"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar:$bt/core-lambda-stubs.jar" \
  -classpath "$(IFS=:;echo "${libraries[*]}")" -d "$tmp/classes" "$src/java/cn/shijing/wallpaper/"*.java "$tmp/gen/cn/shijing/wallpaper/R.java"
find "$tmp/classes" -name '*.class' > "$tmp/in.txt"
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --lib "$jar" --min-api 29 --output "$tmp/dex" @"$tmp/in.txt" "${libraries[@]}"
gzip -cd deps/android-arm64-v8.gz > "$tmp/lib/arm64-v8a/libmihomo.so"
(cd "$tmp" && zip -q -j base.apk dex/*.dex && zip -q base.apk lib/arm64-v8a/libmihomo.so)
"$bt/zipalign" -f -P 16 4 "$tmp/base.apk" "$tmp/aligned.apk"
umask 077
if [[ ! -e .local/sign.p12 ]]; then
    openssl rand -hex 32 > .local/pass
    keytool -genkeypair -keystore .local/sign.p12 -storepass:file .local/pass -alias shijing -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Shijing"
fi
out=dist/流光壁纸-1.6.1-arm64.apk
"$bt/apksigner" sign --ks .local/sign.p12 --ks-pass file:.local/pass --out "$out" "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose "$out"
"$bt/aapt2" dump badging "$out" | head -35
shasum -a 256 "$out" | tee dist/SHA256SUMS.txt
