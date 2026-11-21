#!/bin/sh
# Copies the freshly built jar to download/ so README's download link always serves the newest build.
# Run after ./gradlew build, before committing.
set -e
cp build/libs/pk-client-*-mc1.21.4.jar download/pk-client-latest-mc1.21.4.jar
