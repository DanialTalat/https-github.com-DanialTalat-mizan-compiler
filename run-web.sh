#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PORT="${1:-8080}"
if [[ ! -f "$ROOT/build/classes/mizan/web/MizanWebServer.class" ]]; then
  bash "$ROOT/build.sh"
fi
java -cp "$ROOT/build/classes:$ROOT/lib/java-cup-11b-runtime.jar" mizan.web.MizanWebServer "$PORT"
