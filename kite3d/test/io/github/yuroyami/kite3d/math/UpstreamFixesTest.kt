/*
 * Copyright (c) 2026 yuroyami - MIT.
 *
 * The places where Kite3D does not do what three.js r184 does. Most are fixes that
 * three.js made in a later release; CHANGELOG.md lists them all.
 */
package io.github.yuroyami.kite3d.math

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpstreamFixesTest {

    private fun near(expected: Vector3, actual: Vector3?, tolerance: Double = 1e-9) {
        assertNotNull(actual, "expected $expected, got no result")
        assertTrue(actual.distanceTo(expected) <= tolerance, "expected $expected, got $actual")
    }

    // --- three.js r185: the affine determinant ---

    @Test
    fun decomposeIgnoresTheBottomRow() {
        val m = Matrix4().makeScale(2.0, 3.0, 4.0)
        m.elements[15] = -1.0
        val scale = Vector3()
        m.decompose(Vector3(), Quaternion(), scale)
        assertEquals(Vector3(2.0, 3.0, 4.0), scale, "r184 gives (-2, 3, 4)")

        m.elements[15] = 0.0
        m.decompose(Vector3(), Quaternion(), scale)
        assertEquals(Vector3(2.0, 3.0, 4.0), scale, "r184 gives (1, 1, 1)")
        val x = Vector3(); val y = Vector3(); val z = Vector3()
        m.extractBasis(x, y, z)
        assertEquals(Vector3(2.0, 0.0, 0.0), x)
        assertEquals(Vector3(0.0, 3.0, 0.0), y)
        assertEquals(Vector3(0.0, 0.0, 4.0), z)
    }

    @Test
    fun extractRotationIgnoresTheBottomRow() {
        val rotation = Matrix4().makeRotationFromEuler(Euler(0.3, -0.4, 0.5))
        val m = rotation.clone().scale(Vector3(2.0, 3.0, 4.0))
        m.elements[15] = 0.0
        // r184 gives the identity.
        assertNear(rotation.elements.toList(), Matrix4().extractRotation(m).elements.toList())
    }

    @Test
    fun aZeroScaleCannotBeDecomposed() {
        val m = Matrix4().compose(
            Vector3(1.0, 2.0, 3.0),
            Quaternion().setFromAxisAngle(Vector3(0.0, 1.0, 0.0), 1.0),
            Vector3(2.0, 0.0, 2.0),
        )
        val position = Vector3(); val rotation = Quaternion(0.5, 0.5, 0.5, 0.5); val scale = Vector3()
        m.decompose(position, rotation, scale)
        assertEquals(Vector3(1.0, 2.0, 3.0), position)
        assertEquals(Quaternion(), rotation)
        assertEquals(Vector3(1.0, 1.0, 1.0), scale)
        assertEquals(Matrix4(), Matrix4().extractRotation(m))
        val x = Vector3(); val y = Vector3(); val z = Vector3()
        m.extractBasis(x, y, z)
        assertEquals(Vector3(1.0, 0.0, 0.0), x)
        assertEquals(Vector3(0.0, 1.0, 0.0), y)
        assertEquals(Vector3(0.0, 0.0, 1.0), z)
    }

    // --- three.js r186: watertight triangles, empty spheres ---

    @Test
    fun aRayThroughASharedEdgeHits() {
        val m = Matrix4().makeRotationFromEuler(Euler(0.3, 0.4, 0.5))
        val a = Vector3(-0.5, 0.5, 0.0).applyMatrix4(m)
        val b = Vector3(-0.5, -0.5, 0.0).applyMatrix4(m)
        val c = Vector3(0.5, -0.5, 0.0).applyMatrix4(m)
        val d = Vector3(0.5, 0.5, 0.0).applyMatrix4(m)
        val eye = Vector3(1.0, 4.0, 5.0)
        val ray = Ray(eye, eye.clone().negate().normalize())
        val hit = ray.intersectTriangle(a, b, d, false, Vector3()) ?: ray.intersectTriangle(b, c, d, false, Vector3())
        near(Vector3(), hit)
    }

    @Test
    fun noRayPassesThroughAQuad() {
        val random = Random(1)
        fun next() = random.nextDouble() * 2 - 1
        repeat(5000) {
            val m = Matrix4().makeRotationFromEuler(Euler(next() * 3, next() * 1.5, next() * 3))
            val a = Vector3(-0.5, 0.5, 0.0).applyMatrix4(m)
            val b = Vector3(-0.5, -0.5, 0.0).applyMatrix4(m)
            val c = Vector3(0.5, -0.5, 0.0).applyMatrix4(m)
            val d = Vector3(0.5, 0.5, 0.0).applyMatrix4(m)
            val normal = Vector3(0.0, 0.0, 1.0).applyMatrix4(m)
            val eye = Vector3(next(), next(), next()).normalize().multiplyScalar(5.0)
            if (abs(eye.dot(normal)) > 0.5) {
                // On the diagonal b-d, never on a corner.
                val aim = b.clone().lerp(d, 0.1 + 0.8 * random.nextDouble())
                val ray = Ray(eye, aim.clone().sub(eye).normalize())
                val hit = ray.intersectTriangle(a, b, d, false, Vector3())
                    ?: ray.intersectTriangle(b, c, d, false, Vector3())
                near(aim, hit, 1e-12)
            }
        }
    }

    @Test
    fun trianglesAreHitAlongEveryAxisAndFromBothSides() {
        // One triangle in front of the ray for each of the six main directions.
        for (axis in 0 until 3) for (sign in listOf(1.0, -1.0)) {
            val direction = Vector3().setComponent(axis, sign).setComponent((axis + 1) % 3, 0.25).normalize()
            val centre = direction.clone().multiplyScalar(4.0)
            // u x v points along the ray, so (centre, u, v) turned this way is a back face.
            val u = Vector3(0.3, 0.7, -0.6).cross(direction).normalize()
            val v = direction.clone().cross(u)
            val p0 = centre.clone().addScaledVector(u, -1.0).addScaledVector(v, -1.0)
            val p1 = centre.clone().addScaledVector(u, 2.0).addScaledVector(v, -1.0)
            val p2 = centre.clone().addScaledVector(u, -1.0).addScaledVector(v, 2.0)
            val ray = Ray(Vector3(), direction)

            near(centre, ray.intersectTriangle(p0, p2, p1, true, Vector3()))
            near(centre, ray.intersectTriangle(p0, p2, p1, false, Vector3()))
            assertNull(ray.intersectTriangle(p0, p1, p2, true, Vector3()), "a culled back face")
            near(centre, ray.intersectTriangle(p0, p1, p2, false, Vector3()))

            val away = Ray(Vector3(), direction.clone().negate())
            assertNull(away.intersectTriangle(p0, p2, p1, false, Vector3()), "the triangle is behind")
            assertNull(away.intersectTriangle(p0, p1, p2, false, Vector3()), "the triangle is behind")

            val beside = Ray(u.clone().multiplyScalar(3.0), direction)
            assertNull(beside.intersectTriangle(p0, p2, p1, false, Vector3()), "the ray passes beside it")
        }
    }

    @Test
    fun degenerateTrianglesAndRaysDoNotHit() {
        val a = Vector3(-1.0, 0.0, 0.0); val b = Vector3(1.0, 0.0, 0.0); val c = Vector3(0.0, 1.0, 0.0)
        val ray = Ray(Vector3(0.0, 0.5, 3.0), Vector3(0.0, 0.0, -1.0))
        assertNotNull(ray.intersectTriangle(a, b, c, true, Vector3()))
        assertNull(ray.intersectTriangle(a, a, c, false, Vector3()), "a triangle with no area")
        assertNull(Ray(Vector3(-3.0, 0.5, 0.0), Vector3(1.0, 0.0, 0.0)).intersectTriangle(a, b, c, false, Vector3()), "in its plane")
        assertNull(Ray(Vector3(0.0, 0.5, 3.0), Vector3()).intersectTriangle(a, b, c, false, Vector3()), "no direction")
    }

    @Test
    fun nothingHitsAnEmptySphere() {
        val ray = Ray(Vector3(0.0, 0.0, 5.0), Vector3(0.0, 0.0, -1.0))
        assertNull(ray.intersectSphere(Sphere(), Vector3()))
        assertFalse(ray.intersectsSphere(Sphere()))
        assertEquals(Vector3(), ray.intersectSphere(Sphere(Vector3(), 0.0), Vector3()), "radius 0 is a point")
    }

    // --- three.js r187: coinciding points ---

    @Test
    fun theClosestPointOnADegenerateTriangleIsANumber() {
        val a = Vector3(); val c = Vector3(2.0, 0.0, 0.0); val p = Vector3(1.0, 1.0, 0.0)
        val expected = Vector3(1.0, 0.0, 0.0)
        assertEquals(expected, Triangle(a, a.clone(), c).closestPointToPoint(p, Vector3()))
        assertEquals(expected, Triangle(c, a, a.clone()).closestPointToPoint(p, Vector3()))
        assertEquals(expected, Triangle(a, c, a.clone()).closestPointToPoint(p, Vector3()))
        assertEquals(a, Triangle(a, a.clone(), a.clone()).closestPointToPoint(p, Vector3()))
    }

    @Test
    fun twoPointSegmentsKeepTheirClosestPoints() {
        val a = Line3(Vector3(1.0, 2.0, 3.0), Vector3(1.0, 2.0, 3.0))
        val b = Line3(Vector3(4.0, 6.0, 3.0), Vector3(4.0, 6.0, 3.0))
        val c1 = Vector3(); val c2 = Vector3()
        assertEquals(25.0, a.distanceSqToLine3(b, c1, c2))
        assertEquals(Vector3(1.0, 2.0, 3.0), c1)
        assertEquals(Vector3(4.0, 6.0, 3.0), c2)
    }

    // --- three.js r188: empty spheres, axis and angle ---

    @Test
    fun anEmptySphereContainsAndIntersectsNothing() {
        val unit = Sphere(Vector3(), 1.0)
        assertFalse(Sphere().containsPoint(Vector3()))
        assertFalse(Sphere().intersectsSphere(Sphere()))
        assertFalse(Sphere().intersectsSphere(unit))
        assertFalse(Sphere(Vector3(), -1.0).intersectsSphere(Sphere(Vector3(), 9.0)))
        assertFalse(Sphere(Vector3(), 9.0).intersectsSphere(Sphere(Vector3(), -1.0)))
        val box = Box3(Vector3(-1.0, -1.0, -1.0), Vector3(1.0, 1.0, 1.0))
        assertFalse(box.intersectsSphere(Sphere()))
        assertFalse(Sphere().intersectsBox(box))

        val point = Sphere(Vector3(), 0.0)
        assertTrue(point.containsPoint(Vector3()), "a sphere with radius 0 is a point, not empty")
        assertTrue(point.intersectsSphere(unit))
        assertTrue(box.intersectsSphere(point))
    }

    @Test
    fun anAxisAngleIsANumberWhenRoundingLeavesWAboveOne() {
        val before = Quaternion(1.0, 1.0, 1.0, 0.0).normalize()
        val delta = before.clone().multiply(before.clone().invert())
        assertTrue(delta.w > 1.0, "this input rounds to just above 1")
        assertEquals(Vector4(1.0, 0.0, 0.0, 0.0), Vector4().setAxisAngleFromQuaternion(delta))
        val opposite = Vector4().setAxisAngleFromQuaternion(Quaternion(0.0, 0.0, 0.0, -1.0000000000000002))
        assertEquals(Vector4(1.0, 0.0, 0.0, 2 * kotlin.math.PI), opposite)
    }

    // --- Kite3D only ---

    @Test
    fun aSquaredDistanceIsNeverNegative() {
        val ray = Ray(Vector3(3.0, 2.0, 1.0), Vector3(1.0, 1.0, 1.0).normalize())
        val p = ray.at(4.2, Vector3())
        val d = ray.distanceSqToSegment(Vector3(p.x, p.y, p.z - 1.0), Vector3(p.x, p.y, p.z + 1.0))
        assertEquals(0.0, d, "three.js gives -1.0658141036401503E-14")
        assertEquals(0.0, sqrt(d))
    }

    @Test
    fun aSegmentAtASmallAngleIsNotParallel() {
        // It crosses the ray at (400, 0, 0).
        val ray = Ray(Vector3(), Vector3(1.0, 0.0, 0.0))
        assertEquals(0.0, ray.distanceSqToSegment(Vector3(200.0, -5.0, 0.0), Vector3(600.0, 5.0, 0.0)), 1e-9)
        assertEquals(0.0, ray.distanceSqToSegment(Vector3(200.0, -0.05, 0.0), Vector3(600.0, 0.05, 0.0)), 1e-5)
    }

    @Test
    fun aParallelSegmentHasTheRightDistance() {
        // three.js r184 gives 357.9 for the first of these. The nearest end is at 94.8.
        val o = Vector3(2.8828998111944237, -3.8027220808356272, 1.9389213476592353)
        val direction = Vector3(0.5102245064221718, -0.6489547173037962, 0.5643834936773054)
        val from = Vector3(-2.423391370643685, 2.5573541791339327, -3.1823425533363245)
        val to = Vector3(-3.635210109519809, 4.098666831137557, -4.522792659009283)
        assertEquals(94.83464008272152, Ray(o, direction).distanceSqToSegment(from, to), 1e-9)

        val random = Random(2)
        fun next() = random.nextDouble() * 8 - 4
        repeat(2000) {
            val ray = Ray(Vector3(next(), next(), next()), Vector3(next(), next(), next()).normalize())
            val a = Vector3(next(), next(), next())
            val b = a.clone().addScaledVector(ray.direction, next())
            val expected = minOf(ray.distanceSqToPoint(a), ray.distanceSqToPoint(b))
            assertEquals(expected, ray.distanceSqToSegment(a, b), 1e-9, "$ray, $a, $b")
        }
    }

    // --- three.js r186 to r188: colours and powers of two ---

    @Test
    fun getMatrixAgreesWithConvert() {
        // Linear Display-P3, with the matrices three.js uses in its ColorSpaces.js.
        val p3 = ColorSpaceDefinition(
            primaries = doubleArrayOf(0.680, 0.320, 0.265, 0.690, 0.150, 0.060),
            whitePoint = doubleArrayOf(0.3127, 0.3290),
            transfer = ColorTransfer.Linear,
            toXYZ = Matrix3().set(
                0.4865709, 0.2656677, 0.1982173,
                0.2289746, 0.6917385, 0.0792869,
                0.0000000, 0.0451134, 1.0439444,
            ),
            fromXYZ = Matrix3().set(
                2.4934969, -0.9313836, -0.4027108,
                -0.8294890, 1.7626641, 0.0236247,
                0.0358458, -0.0761724, 0.9568845,
            ),
            luminanceCoefficients = doubleArrayOf(0.2289, 0.6917, 0.0793),
        )
        ColorManagement.define(mapOf(ColorSpace.LinearDisplayP3 to p3))
        try {
            val matrix = ColorManagement.getMatrix(Matrix3(), ColorSpace.LinearSRGB, ColorSpace.LinearDisplayP3)
            for (c in listOf(Color(1.0, 0.0, 0.0), Color(0.0, 1.0, 0.0), Color(0.2, 0.4, 0.9))) {
                val converted = ColorManagement.convert(c.clone(), ColorSpace.LinearSRGB, ColorSpace.LinearDisplayP3)
                val multiplied = c.clone().applyMatrix3(matrix)
                assertTrue(
                    abs(converted.r - multiplied.r) < 1e-12 &&
                        abs(converted.g - multiplied.g) < 1e-12 &&
                        abs(converted.b - multiplied.b) < 1e-12,
                    "convert gave $converted, the matrix gave $multiplied",
                )
            }
        } finally {
            ColorManagement.spaces.remove(ColorSpace.LinearDisplayP3)
        }
    }

    @Test
    fun aGreyTakesTheHueOfTheOtherColor() {
        fun parts(c: Color) = listOf(c.r, c.g, c.b)
        // Printed by three.js r188. r184 gives green, (0.625, 0.875, 0.625), for the first.
        assertNear(listOf(0.625, 0.625, 0.875), parts(Color(1.0, 1.0, 1.0).lerpHSL(Color(0.0, 0.0, 1.0), 0.5)))
        assertNear(listOf(0.625, 0.625, 0.875), parts(Color(0.0, 0.0, 1.0).lerpHSL(Color(1.0, 1.0, 1.0), 0.5)))
        assertNear(listOf(0.5, 0.5, 0.5), parts(Color(0.0, 0.0, 0.0).lerpHSL(Color(1.0, 1.0, 1.0), 0.5)))
    }

    @Test
    fun powersOfTwoAreExact() {
        var power = 2.2250738585072014e-308 // 2^-1022
        for (exponent in -1022..1023) {
            assertEquals(power, MathUtils.ceilPowerOfTwo(power), "2^$exponent")
            assertEquals(power, MathUtils.floorPowerOfTwo(power), "2^$exponent")
            if (exponent in 2..52) {
                assertEquals(power, MathUtils.ceilPowerOfTwo(power - 1), "just below 2^$exponent")
                assertEquals(power / 2, MathUtils.floorPowerOfTwo(power - 1), "just below 2^$exponent")
                assertEquals(power * 2, MathUtils.ceilPowerOfTwo(power + 1), "just above 2^$exponent")
                assertEquals(power, MathUtils.floorPowerOfTwo(power + 1), "just above 2^$exponent")
            }
            power *= 2
        }
        assertEquals(0.25, MathUtils.ceilPowerOfTwo(0.2))
        assertEquals(0.125, MathUtils.floorPowerOfTwo(0.2))
    }

    @Test
    fun theSmallestIntIsNotAPowerOfTwo() {
        assertFalse(MathUtils.isPowerOfTwo(Int.MIN_VALUE))
        assertFalse(MathUtils.isPowerOfTwo(-4))
        for (shift in 0..30) assertTrue(MathUtils.isPowerOfTwo(1 shl shift))
    }

    @Test
    fun nanGivesAHitAtNaN() {
        // As in three.js since r186. r184 gives null.
        val a = Vector3(-1.0, 0.0, 0.0); val b = Vector3(1.0, 0.0, 0.0); val c = Vector3(0.0, 1.0, Double.NaN)
        val hit = Ray(Vector3(0.0, 0.5, 3.0), Vector3(0.0, 0.0, -1.0)).intersectTriangle(a, b, c, false, Vector3())
        assertTrue(hit != null && hit.x.isNaN())
    }
}
