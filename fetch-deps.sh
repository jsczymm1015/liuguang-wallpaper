#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p deps
work=$(mktemp -d "${TMPDIR:-/tmp}/liuguang-deps.XXXXXXXX")
trap 'rm -f "$work"/download && rmdir "$work"' EXIT

# Refuse altered files and only install downloads matching the pinned checksums.
fetch() {
    local output="deps/$1" url="$2" checksum
    checksum=$(awk -v path="$output" '$2 == path {print $1}' checksums.txt)
    [[ "$checksum" =~ ^[0-9a-f]{64}$ ]] || { echo "Missing checksum: $output" >&2; exit 1; }
    if [[ -e "$output" ]]; then
        printf '%s  %s\n' "$checksum" "$output" | shasum -a 256 -c -
        return
    fi
    curl --proto '=https' --proto-redir '=https' --fail --location --silent --show-error \
        --connect-timeout 20 --max-time 240 --retry 2 -o "$work/download" "$url"
    printf '%s  %s\n' "$checksum" "$work/download" | shasum -a 256 -c -
    mv "$work/download" "$output"
}

maven=https://repo.maven.apache.org/maven2
fetch json-20250107.jar "$maven/org/json/json/20250107/json-20250107.jar"
fetch kotlin-stdlib-1.9.25.jar "$maven/org/jetbrains/kotlin/kotlin-stdlib/1.9.25/kotlin-stdlib-1.9.25.jar"
fetch okhttp-4.12.0.jar "$maven/com/squareup/okhttp3/okhttp/4.12.0/okhttp-4.12.0.jar"
fetch okio-jvm-3.6.0.jar "$maven/com/squareup/okio/okio-jvm/3.6.0/okio-jvm-3.6.0.jar"
fetch snakeyaml-2.6.jar "$maven/org/yaml/snakeyaml/2.6/snakeyaml-2.6.jar"
fetch android-arm64-v8.gz "https://github.com/MetaCubeX/mihomo/releases/download/v1.19.35/mihomo-android-arm64-v8-v1.19.35.gz"
shasum -a 256 -c checksums.txt
