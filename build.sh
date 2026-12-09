#!/usr/bin/env sh
# Builds Simple Poker with a plain JDK 21+ (no Maven/Gradle needed).
#   ./build.sh            compile, run tests, create build/SimplePoker.jar
#   ./build.sh --run      ...and start the game
#   ./build.sh --skip-tests
set -e
cd "$(dirname "$0")"

SEP=':'
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=';' ;; esac

rm -rf build
mkdir -p build/classes build/test-classes

javac --release 21 -encoding UTF-8 -Xlint:all -Xlint:-serial -d build/classes $(find src/main/java -name '*.java')
cp -r src/main/resources/. build/classes/

if [ "$1" != "--skip-tests" ] && [ "$2" != "--skip-tests" ]; then
  javac --release 21 -encoding UTF-8 -cp build/classes -d build/test-classes $(find src/test/java -name '*.java')
  java -cp "build/classes${SEP}build/test-classes" simplepoker.AllTests
fi

jar --create --file build/SimplePoker.jar --main-class simplepoker.Main -C build/classes .
echo "Built build/SimplePoker.jar"

if [ "$1" = "--run" ] || [ "$2" = "--run" ]; then
  java -jar build/SimplePoker.jar
fi
