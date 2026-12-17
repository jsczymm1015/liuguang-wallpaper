#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set ANDROID_HOME or ANDROID_SDK_ROOT}}"
bt="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
adb="${ADB:-$sdk/platform-tools/adb}"
mkdir -p build/device
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar:$bt/core-lambda-stubs.jar" \
 -cp 'deps/*' -d build/device tests/{DeviceTest,CoreTest,CreativeTest,ServiceTest}.java app/src/main/java/cn/shijing/wallpaper/{Plan,Album,Transport,Nodes,Diagnostics,KeyMask,WallpaperPolicy,Creative,Creations,Inspiration,ServiceProfile,ModelApi}.java
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --lib "$jar" --min-api 29 --output build/device-tests.jar build/device/cn/shijing/wallpaper/*.class
apk=$("$adb" shell pm path cn.shijing.wallpaper | tr -d '\r' | sed -n 's/^package://p' | head -1)
[[ "$apk" == /data/app/*/base.apk ]] || exit 1
remote=$("$adb" shell mktemp -d /data/local/tmp/liuguang-check.XXXXXX | tr -d '\r')
[[ "$remote" == /data/local/tmp/liuguang-check.?????? ]] || exit 1
trap '"$adb" shell "rm -f $remote/tests.jar $remote/build/local-proxy/cache.db; rmdir $remote/build/local-proxy $remote/build $remote"' EXIT
"$adb" push build/device-tests.jar "$remote/tests.jar"
"$adb" shell "cd $remote && chmod 444 tests.jar && CLASSPATH=$remote/tests.jar:$apk app_process /system/bin cn.shijing.wallpaper.DeviceTest ${apk%/base.apk}/lib/arm64/libmihomo.so"
