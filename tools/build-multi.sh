#!/usr/bin/env bash
# Builds PK Client for Minecraft 1.21.x versions, one jar per version.
# Usage: ./tools/build-multi.sh                # all versions in the matrix
#        ./tools/build-multi.sh 1.21.8 1.21.4  # just these
set -u
cd "$(dirname "$0")/.."

LOADER=0.16.14
OUT=build/multi
mkdir -p "$OUT"

# Latest yarn mappings + latest fabric-api per Minecraft version (checked 2026-11-22)
declare -A YARN=(
  [1.21]=1.21+build.9            [1.21.1]=1.21.1+build.3
  [1.21.2]=1.21.2+build.1        [1.21.3]=1.21.3+build.2
  [1.21.4]=1.21.4+build.8        [1.21.5]=1.21.5+build.1
  [1.21.6]=1.21.6+build.1        [1.21.7]=1.21.7+build.8
  [1.21.8]=1.21.8+build.1        [1.21.9]=1.21.9+build.1
  [1.21.10]=1.21.10+build.3      [1.21.11]=1.21.11+build.6
)
declare -A FABRIC=(
  [1.21]=0.102.0+1.21            [1.21.1]=0.116.18+1.21.1
  [1.21.2]=0.106.1+1.21.2        [1.21.3]=0.114.1+1.21.3
  [1.21.4]=0.119.4+1.21.4        [1.21.5]=0.128.2+1.21.5
  [1.21.6]=0.128.2+1.21.6        [1.21.7]=0.129.0+1.21.7
  [1.21.8]=0.136.1+1.21.8        [1.21.9]=0.134.1+1.21.9
  [1.21.10]=0.138.4+1.21.10      [1.21.11]=0.141.6+1.21.11
)

# 1.21.9+ builds are scaffolded (src/main/java129) but still fail on the input-API rewrite
# (Screen.keyPressed(KeyInput), KeyBinding.Category, authlib 7) - see docs/VERSIONS.md.
VERSIONS=(1.21.4 1.21.1 1.21.8 1.21 1.21.2 1.21.3 1.21.5 1.21.6 1.21.7)
if [ "$#" -gt 0 ]; then VERSIONS=("$@"); fi

RESULT=()
for v in "${VERSIONS[@]}"; do
  y=${YARN[$v]:-}; f=${FABRIC[$v]:-}
  if [ -z "$y" ] || [ -z "$f" ]; then echo "== $v: unknown version, skipped =="; RESULT+=("$v SKIP"); continue; fi
  echo "== $v (yarn $y, fabric $f) =="
  if JAVA_HOME=/home/z/my-project/tools/jdk-21.0.13.1+2 ./gradlew \
      -Pminecraft_version="$v" -Pyarn_mappings="$y" -Ploader_version="$LOADER" -Pfabric_version="$f" \
      build -x test --console=plain >"/tmp/multi-$v.log" 2>&1; then
    jar=$(ls build/libs/pk-client-*mc"$v".jar 2>/dev/null | head -1)
    if [ -n "$jar" ]; then cp "$jar" "$OUT/"; echo "OK  $v -> $OUT/$(basename "$jar")"; RESULT+=("$v OK"); continue; fi
  fi
  echo "FAIL $v (see /tmp/multi-$v.log)"
  RESULT+=("$v FAIL")
done

echo; echo "================= RESULTS ================="
for r in "${RESULT[@]}"; do echo "$r"; done
