#!/usr/bin/env python3
"""Run the JS, wasmJs and wasmWasi tests in Node.

`./kotlin test` cannot run the JS and wasmWasi tests, and it runs the wasmJs tests only in a browser.
This script links the tests with the toolchain, then runs them in Node: JS through runner.mjs, and wasmJs
and wasmWasi through the test entry point that the module exports.
"""
import argparse
import glob
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
MODULES = ("kite3d",)
PLATFORMS = ("js", "wasmJs", "wasmWasi")
ARTIFACTS = ROOT / "build/artifacts/CompiledWebArtifact"
CACHE = Path.home() / {
    "darwin": "Library/Caches/JetBrains/Kotlin",
    "win32": "AppData/Local/JetBrains/Kotlin",
}.get(sys.platform, ".cache/JetBrains/Kotlin")
# The wasmWasi module uses wasi.finalizeBindings and the final Wasm exception handling.
# Older versions stop with a TypeError or a CompileError before the first test.
WASI_NODE = (24, 15)


def node():
    """Node from PATH, else the one the Kotlin Toolchain downloaded."""
    found = shutil.which("node")
    if found:
        return found
    binary = "node.exe" if sys.platform == "win32" else "bin/node"
    downloaded = glob.glob(str(CACHE / "extract.cache/*node-v*" / binary))
    if downloaded:
        return max(downloaded, key=node_version)
    raise RuntimeError(f"No node executable on PATH or in {CACHE}")


def node_version(executable):
    text = subprocess.run([executable, "--version"], check=True, text=True, stdout=subprocess.PIPE).stdout
    return tuple(int(part) for part in re.findall(r"\d+", text)[:3])


def run(*args, capture=False, env=None):
    print("Running " + " ".join(str(a) for a in args[:3]) + (" ..." if len(args) > 3 else ""), flush=True)
    result = subprocess.run([str(a) for a in args], cwd=ROOT, text=True, check=not capture, env=env,
                            stdout=subprocess.PIPE if capture else None, stderr=subprocess.STDOUT if capture else None)
    return result


def kotlin(*args):
    run(ROOT / ("kotlin.bat" if sys.platform == "win32" else "kotlin"), *args)


def js_tests(module, executable):
    kotlin("task", f":{module}:linkJsTest")
    entry = ARTIFACTS / f"{module}jsTestrelease/kotlin-output/{module}_test.mjs"
    run(executable, HERE / "runner.mjs", entry)


def report(module, platform, output, exit_code):
    """Prints the result of a Wasm run and raises unless every test ran and passed.

    kotlin-test for Wasm reports in the TeamCity service message format, and Node exits with 0
    even when tests fail. In that format, a quote inside a value is written |'.
    """
    started = len(re.findall(r"##teamcity\[testStarted ", output))
    finished = len(re.findall(r"##teamcity\[testFinished ", output))
    failures = len(re.findall(r"##teamcity\[testFailed ", output))
    ignored = len(re.findall(r"##teamcity\[testIgnored ", output))
    value = r"'((?:[^'|]|\|.)*)'"
    for name, message in re.findall(rf"##teamcity\[testFailed name={value} message={value}", output):
        print(f"Failed {name}: {message}", flush=True)
    print(f"{module} {platform}: {finished - failures} passed, {failures} failed, {ignored} ignored", flush=True)
    if started != finished:
        print(f"{started} tests started, but only {finished} finished", flush=True)
    if exit_code != 0 or failures or finished == 0 or started != finished:
        print(output[-4000:], flush=True)
        raise RuntimeError(f"{platform} tests of {module} failed")


def wasm_tests(module, platform, executable):
    task = platform[0].upper() + platform[1:]
    kotlin("task", f":{module}:link{task}TestDebug")
    entry = ARTIFACTS / f"{module}{platform}Testdebug/kotlin-output/{module}_test.mjs"
    script = f"const tests = await import({entry.as_uri()!r}); tests.startUnitTests();"
    result = run(executable, "--input-type=module", "-e", script, capture=True)
    report(module, platform, result.stdout, result.returncode)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--platform", choices=PLATFORMS, action="append",
                        help="run one platform; repeat it for more (default: all three)")
    args = parser.parse_args()
    platforms = args.platform or PLATFORMS
    executable = node()
    version = node_version(executable)
    if "wasmWasi" in platforms and version < WASI_NODE:
        raise RuntimeError(
            f"The wasmWasi tests need Node {'.'.join(map(str, WASI_NODE))} or newer, but {executable} is "
            f"{'.'.join(map(str, version))}. Install a newer one, or leave wasmWasi out with --platform.")
    for module in MODULES:
        for platform in platforms:
            if platform == "js":
                js_tests(module, executable)
            else:
                wasm_tests(module, platform, executable)


if __name__ == "__main__":
    try:
        main()
    except (subprocess.CalledProcessError, RuntimeError, OSError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
