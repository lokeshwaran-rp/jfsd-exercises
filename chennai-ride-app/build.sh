#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out
mkdir -p out
find src -name '*.java' > sources.txt
javac --release 17 -encoding UTF-8 -d out @sources.txt
rm -f sources.txt
echo "=== Running SelfCheck ==="
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out com.ridehailing.check.SelfCheck
echo "=== Running ChennaiRideApp ==="
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out com.ridehailing.app.ChennaiRideApp "$@"
