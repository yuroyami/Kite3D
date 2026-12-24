#!/usr/bin/env python3
"""Run the tvosSimulatorArm64 and watchosSimulatorArm64 tests on a Mac.

`./kotlin test` starts these two binaries on the Mac itself instead of in a simulator, and they
stop with "DYLD_ROOT_PATH not set for simulator program". This script links them with the
toolchain and runs them with `xcrun simctl spawn`, as the toolchain does for iosSimulatorArm64.
"""
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[3]
MODULE = "kite3d"
# Platform: the name of its runtime in the output of simctl.
PLATFORMS = {"tvosSimulatorArm64": "tvOS", "watchosSimulatorArm64": "watchOS"}


def simulator(runtime_name):
    """The id of an available simulator with the newest runtime of that name."""
    listing = subprocess.run(["xcrun", "simctl", "list", "devices", "available", "--json"],
                             check=True, text=True, stdout=subprocess.PIPE).stdout
    found = []
    for runtime, devices in json.loads(listing)["devices"].items():
        match = re.search(rf"\.{runtime_name}-([\d-]+)$", runtime)
        if match:
            version = [int(part) for part in match.group(1).split("-")]
            found += [(version, device["name"], device["udid"]) for device in devices]
    if not found:
        raise RuntimeError(f"No {runtime_name} simulator is installed")
    version, name, udid = max(found)
    print(f"Using {name}, {runtime_name} {'.'.join(map(str, version))}", flush=True)
    return udid


def test(platform, runtime_name):
    task = f"link{platform[0].upper()}{platform[1:]}TestDebug"
    subprocess.run([str(ROOT / "kotlin"), "task", f":{MODULE}:{task}"], cwd=ROOT, check=True)
    binary = ROOT / f"build/tasks/_{MODULE}_{task}/{MODULE}_test.kexe"
    # --standalone runs the binary without booting the simulator first.
    command = ["xcrun", "simctl", "spawn", "--standalone", simulator(runtime_name), str(binary)]
    result = subprocess.run(command, text=True, timeout=600, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    passed = re.search(r"^\[  PASSED  \] (\d+) tests?", result.stdout, re.MULTILINE)
    if result.returncode != 0 or not passed or int(passed.group(1)) == 0:
        print(result.stdout[-8000:], flush=True)
        raise RuntimeError(f"{platform} tests failed with exit code {result.returncode}")
    print(f"{MODULE} {platform}: {passed.group(1)} passed", flush=True)


def main():
    failures = []
    for platform, runtime_name in PLATFORMS.items():
        try:
            test(platform, runtime_name)
        except (subprocess.SubprocessError, RuntimeError, OSError) as error:
            failures.append(str(error))
    if failures:
        sys.exit("\n".join(failures))


if __name__ == "__main__":
    main()
