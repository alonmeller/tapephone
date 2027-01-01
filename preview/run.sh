#!/bin/bash
# usage: run.sh ClassName  (draw package is compiled against the desktop stand-in)
cd "$(dirname "$0")" && rm -rf out/cls && mkdir -p out/cls && javac -nowarn -encoding UTF-8 -cp out/shim -d out/cls $(find ../app/src/com/alonmeller/tapephone/draw -name "*.java") src/P2.java src/$1.java 2>&1 | grep -v -i "picked up"
java -cp out/shim:out/cls $1 2>&1 | grep -v -i "picked up" | grep -v Fontconfig | head -40
