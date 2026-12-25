# Contributing to Kite3D

Kite3D follows the three.js maths API, release `r184`. A change either fixes
something or brings more of three.js's maths over to Kotlin. Every change lands
with its tests.

## Build and test

The project builds with the [Kotlin Toolchain](https://github.com/JetBrains/kotlin-toolchain):
the `./kotlin` script in the repository root (`kotlin.bat` on Windows). It downloads
the JDK and Kotlin/Native. Install Node.js 24.15 or newer yourself: the WASI tests
do not start on an older one.

```bash
./kotlin build -p jvm                          # fast compile check
./kotlin test -p jvm                           # JVM
./kotlin test -p macosArm64                    # native, on Apple silicon
python3 .github/scripts/web-tests/run.py       # JavaScript, Wasm and WASI, in Node
```

`./kotlin test` cannot run the JavaScript and WASI tests, and it runs the Wasm
tests only in a browser. The script links the three test builds with the
toolchain and runs them in Node. Add `--platform js` to run only one of them.

It cannot run the tvOS and watchOS tests either. On a Mac with those simulators,
`python3 .github/scripts/simulator-tests/run.py` runs both.

Before you open a pull request, run the tests on the JVM, one native target and
JavaScript. Each one computes `sin`, `cos` and `exp` slightly differently, so a
tolerance that passes on the JVM can still fail on native.

JDK 25 builds the project. The JVM bytecode level is 11, so the library runs on
JDK 11 and on Android.

## Public API changes

The public API is recorded in `kite3d/api/`. CI fails when the code no longer
matches that record:

```bash
./kotlin check abi       # the JVM record
./kotlin check klibAbi   # the native, JavaScript and Wasm record
```

The klib check reads the compiled klibs of all 19 platforms, so compile them first.
This works on Linux too:

```bash
.github/scripts/compile-klibs.sh
```

When you change the public API on purpose, compile the klibs again, update the
record and commit it with the change:

```bash
./kotlin do updateAbi
./kotlin do updateKlibAbi
```

`updateKlibAbi` stops with an error when a klib is missing. It cannot notice an
old one, so do not skip the compile step.

## Adding code from three.js

Read [PORTING.md](PORTING.md) first. It has the rules for turning three.js
JavaScript into Kotlin, and the language differences that change results
without an error.

Keep a copy of three.js beside your work. The `three.js-ref/` folder is ignored
by git:

```bash
git clone --depth 1 --branch r184 https://github.com/mrdoob/three.js.git three.js-ref
```

The maths sources are in `three.js-ref/src/math/`, and their tests are in
`three.js-ref/test/unit/src/math/`. Bring the tests over with the code.

## Local publishing

This command puts a build into `~/.m2`, for tests in other projects:

```bash
./kotlin publish mavenLocal -m kite3d
```

It needs no signing key. A release does. A release starts when a version tag is
pushed; `.github/workflows/release.yml` describes the steps.

## Style

The compiler runs with `explicitApi: strict`. Give every public declaration an explicit visibility and
return type, and match the code around it. `Vector2.kt`, `Box2.kt` and
`MathUtils.kt` are good examples.
