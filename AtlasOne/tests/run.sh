#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
if command -v javac >/dev/null; then compiler=(javac); else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
"${compiler[@]}" -encoding UTF-8 -d "$temp" app/src/main/java/ro/atlasone/demo/Rules.java app/src/main/java/ro/atlasone/demo/CandleReader.java tests/RulesTest.java
java -cp "$temp" ro.atlasone.demo.RulesTest
