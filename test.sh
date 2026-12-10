#!/bin/sh
set -eu
rm -rf out-test
mkdir out-test
javac -encoding UTF-8 -d out-test src/*.java test/*.java
java -cp out-test CommandOsTest
