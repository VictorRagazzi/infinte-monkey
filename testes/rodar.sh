#!/bin/sh
# Uso: sh testes/rodar.sh <pasta do repositório Mojang/brigadier>
set -e
cd "$(dirname "$0")/.."
rm -rf out && mkdir -p out/brig out/fake out/mod out/teste
javac -nowarn -encoding UTF-8 -d out/brig $(find "$1/src/main/java" -name '*.java')
javac -encoding UTF-8 -cp out/brig -d out/fake $(find testes/fake -name '*.java')
javac -encoding UTF-8 --release 21 -Xlint:all -cp out/brig:out/fake -d out/mod $(find src/main/java -name '*.java' ! -name MedirNoFim.java)
javac -encoding UTF-8 -cp out/brig:out/fake:out/mod -d out/teste testes/*.java
java -Dstdout.encoding=UTF-8 -cp out/mod:out/teste macaco.TesteMotor
java -Dstdout.encoding=UTF-8 -cp out/brig:out/fake:out/mod:out/teste macaco.TesteMod
