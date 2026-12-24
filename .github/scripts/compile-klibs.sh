#!/usr/bin/env bash
# Compiles the klib of every platform that `./kotlin check klibAbi` reads.
# `./kotlin build` skips the Apple platforms on Linux and Windows, but their compile tasks work on
# any host: only linking an Apple binary needs macOS.
set -euo pipefail
cd "$(dirname "$0")/../.."

platforms=$(sed -n 's/^ *klibPlatforms: \[\(.*\)\].*/\1/p' kite3d/module.yaml | tr -d ' ' | tr ',' ' ')
[ -n "$platforms" ] || { echo "No klibPlatforms in kite3d/module.yaml" >&2; exit 1; }

tasks=()
for platform in $platforms; do
  name="$(printf '%s' "${platform:0:1}" | tr '[:lower:]' '[:upper:]')${platform:1}"
  case "$platform" in
    js | wasmJs | wasmWasi) tasks+=(":kite3d:compile$name") ;;
    *) tasks+=(":kite3d:compile${name}Debug") ;;
  esac
done
./kotlin task "${tasks[@]}"
