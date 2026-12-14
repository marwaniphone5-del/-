#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work="$(mktemp -d)"
cleanup() {
  if [[ -n "${pid:-}" ]]; then
    kill "$pid" 2>/dev/null || true
    wait "$pid" 2>/dev/null || true
  fi
  rm -rf "$work"
}
trap cleanup EXIT
jar="$work/firestore.jar"
curl -fsSL --retry 2 --max-time 180 \
  https://storage.googleapis.com/firebase-preview-drop/emulator/cloud-firestore-emulator-v1.19.8.jar \
  -o "$jar"
echo "9d43599ed6151199e8d604dc87fac51218e49e5f3a48519b1ae560bbe5e3382d  $jar" | sha256sum -c -
java -jar "$jar" --host 127.0.0.1 --port 8389 --rules firestore.rules \
  --project_id demo-taseerah >"$work/server.log" 2>&1 &
pid=$!
for attempt in {1..30}; do
  if ! kill -0 "$pid" 2>/dev/null; then break; fi
  if grep -q 'Dev App Server is now running' "$work/server.log"; then
    python3 tests/firestore/test_rules.py -v
    exit 0
  fi
  sleep 1
done
cat "$work/server.log" >&2
exit 1
