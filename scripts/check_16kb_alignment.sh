#!/usr/bin/env bash
set -euo pipefail

APK_PATH="${1:-app/build/outputs/apk/debug/app-debug.apk}"
if [[ ! -f "$APK_PATH" ]]; then
  echo "APK not found: $APK_PATH" >&2
  exit 1
fi

python3 - "$APK_PATH" <<'PY'
import os, subprocess, sys, tempfile, zipfile

apk_path = sys.argv[1]
failed = False

with zipfile.ZipFile(apk_path) as z:
    so_files = sorted(n for n in z.namelist() if n.endswith(".so"))
    if not so_files:
        print("No native .so libraries found.")
        sys.exit(0)
    with tempfile.TemporaryDirectory() as td:
        for name in so_files:
            target = os.path.join(td, os.path.basename(name))
            with open(target, "wb") as f:
                f.write(z.read(name))
            out = subprocess.check_output(["readelf", "-lW", target], text=True)
            aligns = [line.split()[-1] for line in out.splitlines() if line.strip().startswith("LOAD")]
            ok = all(int(a, 16) >= 0x4000 for a in aligns)
            status = "PASS" if ok else "FAIL"
            print(f"[{status}] {name} -> LOAD aligns={aligns}")
            if not ok:
                failed = True

if failed:
    print("One or more native libraries are NOT 16 KB page-size aligned.", file=sys.stderr)
    sys.exit(1)
print(f"All {len(so_files)} native libraries meet 16 KB ELF LOAD alignment.")
PY
