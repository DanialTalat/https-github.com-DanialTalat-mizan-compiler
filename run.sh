#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [[ ! -f "$ROOT/build/classes/mizan/cli/MizanCLI.class" ]]; then
  bash "$ROOT/build.sh"
fi
java -cp "$ROOT/build/classes:$ROOT/lib/java-cup-11b-runtime.jar" mizan.cli.MizanCLI "$@"
