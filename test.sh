#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/tests
javac -encoding UTF-8 -cp 'deps/*' -d build/tests app/src/main/java/cn/shijing/wallpaper/{Plan,Nodes,Transport,Diagnostics,KeyMask,WallpaperPolicy,Creative,Creations,Inspiration,ServiceProfile,ModelApi}.java tests/{CoreTest,CreativeTest,ServiceTest}.java
java -ea -cp 'deps/*:build/tests' cn.shijing.wallpaper.CoreTest "$@"
