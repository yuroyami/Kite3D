# Changelog

All notable changes to Kite3D are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project follows
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.3.0] - 2026-12-25

### Added

- `Triangle.getInterpolatedAttribute` also takes a `Vector2` target, for attributes with two
  components such as texture coordinates, and a `Vector4` target, for attributes with four.
- `Vector4.copy(Vector3)`, which sets `w` to 1, and `Vector3.addScaledVector(Vector4, Double)`.
  three.js accepts both.
- `HSL` has `equals`, `hashCode` and `toString`, like the other value types.

### Changed

- `Interpolant.resultBuffer` is a `var`, as in three.js.
- `Euler.fromArray` accepts any `Number`, and changes nothing when the array is too short or holds
  a wrong type.
- The deprecated `ColorManagement.fromWorkingColorSpace` and `toWorkingColorSpace` no longer print
  to the console on every call.

### Fixed

- `MathUtils.randInt` returned values outside the interval when it was wider than `Int.MAX_VALUE`.
- `Camera` gave `NaN` for every point when it looked along the z axis, `up` was on the same axis,
  and the length of `up` was not 1. With `up` along any other line of sight, the picture could come
  out skewed. The camera picks a direction for up now.
- `Camera.lookAt` read a vector it had already overwritten when it was given the camera's own
  `position` or `target`.
- `round()` on the vectors, and the other functions that round as JavaScript does, returned 1 for
  0.49999999999999994 and were off by one for odd numbers above 2^52.
- `Triangle.getInterpolatedAttribute` read a fourth component, so it threw for an attribute with
  three.

Fixes that three.js made after r184:

- `Ray.intersectTriangle` could let a ray pass between two triangles that share an edge. It uses
  the watertight algorithm of r186 now. A hit point can differ from r184's in the last digits. A
  ray in the plane of the triangle, a triangle whose corners are on one line, and `NaN` in the
  input usually gave `null` before, and can give a point now, as in r186.
- `Ray.intersectSphere` (r186), `Sphere.containsPoint`, `Sphere.intersectsSphere` and
  `Box3.intersectsSphere` (r188) squared the negative radius of an empty sphere, so it could
  contain points, intersect and be hit.
- `Triangle.closestPointToPoint` gave `NaN` when `a` and `b` were the same point (r187).
- `Line3.distanceSqToLine3` wrote a wrong point into `c1` when both segments were points (r187).
- `Vector4.setAxisAngleFromQuaternion` gave `NaN` when rounding left `w` just outside -1 to 1
  (r188).
- `ColorManagement.getMatrix` multiplied its two matrices in the wrong order (r187). The result now
  matches what `convert` does.
- `Color.lerpHSL` went through the hues between red and the other colour when one of the two was a
  grey (r188).
- `MathUtils.ceilPowerOfTwo` and `floorPowerOfTwo` were wrong by a factor of two for some exact
  powers, such as 2^29 (r188), and `isPowerOfTwo(Int.MIN_VALUE)` was `true` (r186).

### Differences from three.js r184

- The fixes listed above, from three.js r186 to r188.
- `Matrix4.decompose`, `extractRotation` and `extractBasis` test the determinant of the upper-left
  3x3 only, as three.js does since r185. The result differs from r184 only when the bottom row is
  not `0 0 0 1`. This is not new: 0.1.0 already did it.
- `Ray.distanceSqToSegment` never returns a negative number, and is right for a segment parallel to
  the ray. In three.js, rounding can take the result just below 0, and for about one parallel
  segment in eight it gives a distance that is far too large.
- `MathUtils.seededRandom` keeps its seed in 32 bits. three.js lets it grow past 2^53, so the two
  sequences part after some 4.9 million draws. This is not new either.
- `Camera` is not three.js's `Camera`. It has no counterpart there.

### Build

- The project builds with the Kotlin Toolchain 0.15.0 (`./kotlin`) instead of Gradle, on
  Kotlin 2.5.0. The published artifacts keep their coordinates and klib names.
- The `macosX64` and `watchosArm32` targets are gone, because Kotlin 2.5.0 no longer builds
  them. The other macOS and watchOS targets stay.
- The klibs for Apple, Linux, Windows, Android Native, JS and Wasm now have ABI version 2.5.0, so
  a project that uses them needs Kotlin 2.5.0 or newer. The JVM artifact still works with
  Kotlin 2.4.
- The Wasm artifacts are `kite3d-wasm-js` and `kite3d-wasm-wasi`, the names that the Gradle build
  of 0.2.0 used. Gradle finds them through the module metadata.
- The javadoc jars are empty placeholders, because the toolchain cannot fill them. The documentation
  is at https://yuroyami.github.io/Kite3D/api/ and in the sources jars. It now includes the two
  protected methods for subclasses of `Interpolant`.
- The JVM jar contains the licence, and the POM names the three.js authors.

## [0.2.0] - 2026-09-12

### Added

- `Camera`: a perspective or orthographic projection and a view matrix. Place it
  with `lookAt`, call `updateMatrices()`, then `project` maps a point to
  normalised device coordinates. One `project` takes a `Vector3`. The other
  takes three floats and writes into a `FloatArray`, with no allocation.

## [0.1.0] - 2026-07-25

The first release.

### Added

- The three.js maths types, from release r184, in common Kotlin: `Vector2`,
  `Vector3`, `Vector4`, `Matrix2`, `Matrix3`, `Matrix4`, `Quaternion`, `Euler`,
  `Box2`, `Box3`, `Sphere`, `Plane`, `Ray`, `Line3`, `Triangle`, `Frustum`,
  `FrustumArray`, `Spherical`, `Cylindrical`, `SphericalHarmonics3`, `Color`,
  `ColorManagement`, `MathUtils`, and `Interpolant` with its five keyframe
  subclasses.
- `AttributeLike`, a small interface for vertex data, read by methods such as
  `fromBufferAttribute`.
- 452 tests in common code, run on the JVM, JavaScript, Wasm and native
  targets, and one JVM test that runs the shared types on 32 threads.
- A committed ABI dump for the JVM and all 21 klib targets. The build fails when
  the public API changes and the dump does not.

Differences from three.js:

- `Sphere.toJSON()` and `Sphere.fromJSON()` use a `DoubleArray`, in the same
  shape as `Box3`'s.
- `Interpolant.copySampleValue_` is `open`, so a subclass such as a glTF
  cubic-spline interpolant can override it.
- Some methods are missing, because they need scene types that Kite3D does not
  have: `Vector3.project` and `unproject`, `Box3.setFromObject` and
  `expandByObject`, `Frustum.intersectsObject` and `intersectsSprite`, the
  intersection methods of `FrustumArray`, and the CSS-string methods of `Color`
  (`setStyle`, `setColorName`, `getStyle`, `Color.NAMES`).
