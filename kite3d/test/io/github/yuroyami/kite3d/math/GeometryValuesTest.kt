/*
 * Copyright (c) 2026 yuroyami - MIT.
 * The tests ported from three.js use inputs that a wrong transform, a missing frustum
 * plane or a method that does nothing can also pass. These use inputs that cannot.
 */
package io.github.yuroyami.kite3d.math

import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeometryValuesTest {

    private fun v(x: Double, y: Double, z: Double) = Vector3(x, y, z)

    // --- Box3 ---

    @Test
    fun box3AppliesRotationAndScale() {
        val box = Box3(v(-1.0, -2.0, -3.0), v(1.0, 2.5, 4.0))

        val scaled = box.clone().applyMatrix4(Matrix4().makeScale(2.0, 3.0, -1.0))
        assertEquals(Box3(v(-2.0, -6.0, -4.0), v(2.0, 7.5, 3.0)), scaled)

        // A quarter turn about z sends x to y and y to -x.
        val turned = box.clone().applyMatrix4(Matrix4().makeRotationZ(PI / 2))
        assertNear(listOf(-2.5, -1.0, -3.0, 2.0, 1.0, 4.0), turned.min.toArray() + turned.max.toArray())

        // Printed by three.js r184.
        val all = box.clone().applyMatrix4(
            Matrix4().compose(v(1.0, 2.0, 3.0), Quaternion().setFromEuler(Euler(0.3, -0.4, 0.5)), v(2.0, 3.0, 0.5)),
        )
        assertNear(
            listOf(
                -4.707302041694659, -4.6197800063506245, 0.2578801165329798,
                5.8502226258346, 9.824023051793535, 6.3035587157643285,
            ),
            all.min.toArray() + all.max.toArray(),
        )
    }

    @Test
    fun boxIntersectAndUnionUseBothBoxes() {
        val small = Box3(v(0.0, 0.0, 0.0), v(1.0, 1.0, 1.0))
        val large = Box3(v(-1.0, -1.0, -1.0), v(1.0, 1.0, 1.0))
        assertEquals(small, large.clone().intersect(small))
        assertEquals(large, large.clone().union(small))
        val shifted = Box3(v(0.5, -3.0, 0.25), v(4.0, 0.75, 0.5))
        assertEquals(Box3(v(0.5, 0.0, 0.25), v(1.0, 0.75, 0.5)), small.clone().intersect(shifted))
        assertEquals(Box3(v(0.0, -3.0, 0.0), v(4.0, 1.0, 1.0)), small.clone().union(shifted))

        val small2 = Box2(Vector2(0.0, 0.0), Vector2(1.0, 1.0))
        val large2 = Box2(Vector2(-1.0, -1.0), Vector2(1.0, 1.0))
        assertEquals(small2, large2.clone().intersect(small2))
        assertEquals(large2, large2.clone().union(small2))
    }

    @Test
    fun box3IntersectsPlanesOnEveryDiagonal() {
        // The plane with normal n and this constant passes through the corner of the
        // box farthest along n, or just misses it.
        val box = Box3(v(-1.0, -2.0, -3.0), v(1.5, 2.5, 3.5))
        for (sx in listOf(1.0, -1.0)) for (sy in listOf(1.0, -1.0)) for (sz in listOf(1.0, -1.0)) {
            val normal = v(sx, sy, sz).normalize()
            val corner = v(
                if (sx > 0) box.max.x else box.min.x,
                if (sy > 0) box.max.y else box.min.y,
                if (sz > 0) box.max.z else box.min.z,
            )
            val reach = normal.dot(corner)
            assertTrue(box.intersectsPlane(Plane(normal.clone(), -(reach - 0.01))), "$normal just inside")
            assertFalse(box.intersectsPlane(Plane(normal.clone(), -(reach + 0.01))), "$normal just outside")
        }
    }

    /**
     * Each triangle misses the box -1..1, and only one of the nine edge-cross-edge axes
     * shows it: their bounding boxes overlap, and the triangle's plane cuts the box.
     */
    @Test
    fun trianglesSeparatedByOneEdgeAxisOnly() {
        val box = Box3(v(-1.0, -1.0, -1.0), v(1.0, 1.0, 1.0))
        val triangles = listOf(
            Triangle(v(0.0, -3.5, -0.5), v(-1.0, 3.0, -2.0), v(-4.0, -3.0, -1.0)),
            Triangle(v(-0.5, 4.0, -3.5), v(0.5, 1.0, -2.5), v(1.0, 2.0, 0.5)),
            Triangle(v(-3.0, -4.0, 3.0), v(-2.0, -1.0, 2.5), v(0.0, 3.0, 0.5)),
            Triangle(v(-1.0, -0.5, -3.5), v(-1.5, 1.0, 0.5), v(-4.0, 0.5, -3.5)),
            Triangle(v(2.0, -0.5, 2.0), v(0.5, 0.5, 2.0), v(4.0, -2.5, -2.0)),
            Triangle(v(0.5, -0.5, 2.0), v(2.0, -1.0, 3.5), v(2.0, 0.0, -0.5)),
            Triangle(v(-3.0, 0.5, 1.0), v(0.5, -2.5, 0.0), v(-1.0, -3.0, 1.5)),
            Triangle(v(-2.0, -2.5, -0.5), v(-3.5, 0.0, 0.5), v(3.0, -3.0, -1.5)),
            Triangle(v(1.0, -1.5, 0.5), v(4.0, 1.5, 0.0), v(3.0, 3.5, -3.5)),
        )
        for (t in triangles) {
            assertTrue(box.intersectsBox(Box3().setFromPoints(listOf(t.a, t.b, t.c))), "the bounds of $t overlap")
            assertTrue(box.intersectsPlane(t.getPlane(Plane())), "the plane of $t cuts the box")
            assertFalse(box.intersectsTriangle(t), "$t misses the box")
            assertFalse(t.intersectsBox(box), "$t misses the box")
        }
        assertTrue(box.intersectsTriangle(Triangle(v(0.0, -3.5, -0.5), v(-1.0, 3.0, -1.0), v(4.0, -3.0, -1.0))))
    }

    // --- Frustum ---

    @Test
    fun everyFrustumPlaneIsThere() {
        // Not symmetric: left -1, right 2, bottom -1.5, top 3 on the near plane at 0.5.
        val m = Matrix4().makePerspective(-1.0, 2.0, 3.0, -1.5, 0.5, 20.0)
        val frustum = Frustum().setFromProjectionMatrix(m)
        // At distance 5 the edges are ten times as far out. Each pair leaves by one plane only.
        val pairs = listOf(
            v(-9.9, 0.0, -5.0) to v(-10.1, 0.0, -5.0),
            v(19.9, 0.0, -5.0) to v(20.1, 0.0, -5.0),
            v(0.0, -14.9, -5.0) to v(0.0, -15.1, -5.0),
            v(0.0, 29.9, -5.0) to v(0.0, 30.1, -5.0),
            v(0.0, 0.0, -0.51) to v(0.0, 0.0, -0.49),
            v(0.0, 0.0, -19.9) to v(0.0, 0.0, -20.1),
        )
        for ((inside, outside) in pairs) {
            assertTrue(frustum.containsPoint(inside), "$inside")
            assertFalse(frustum.containsPoint(outside), "$outside")
            assertTrue(frustum.intersectsSphere(Sphere(inside, 0.0)), "$inside")
            assertFalse(frustum.intersectsSphere(Sphere(outside, 0.001)), "$outside")
            assertTrue(frustum.intersectsBox(Box3(inside, inside)), "$inside")
            assertFalse(frustum.intersectsBox(Box3(outside, outside)), "$outside")
        }
    }

    @Test
    fun frustumIntersectsBoxLooksAtTheNearestCorner() {
        val frustum = Frustum().setFromProjectionMatrix(Matrix4().makeOrthographic(-1.0, 1.0, 1.0, -1.0, 1.0, 10.0))
        val centres = listOf(v(3.0, 0.0, -5.0), v(-3.0, 0.0, -5.0), v(0.0, 3.0, -5.0), v(0.0, -3.0, -5.0), v(0.0, 0.0, 1.0), v(0.0, 0.0, -12.0))
        for (c in centres) {
            assertTrue(frustum.intersectsBox(Box3().setFromCenterAndSize(c, v(4.2, 4.2, 4.2))), "$c reaches in")
            assertFalse(frustum.intersectsBox(Box3().setFromCenterAndSize(c, v(3.8, 3.8, 3.8))), "$c stays out")
        }
    }

    // --- Triangle ---

    @Test
    fun closestPointInEveryRegion() {
        // Printed by three.js r184: inside, three corners, three edges.
        val t = Triangle(v(0.0, 0.0, 0.0), v(4.0, 0.0, 0.0), v(0.0, 3.0, 0.0))
        val expected = mapOf(
            v(1.0, 1.0, 5.0) to v(1.0, 1.0, 0.0),
            v(-1.0, -1.0, 0.0) to v(0.0, 0.0, 0.0),
            v(6.0, -1.0, 0.0) to v(4.0, 0.0, 0.0),
            v(-1.0, 9.0, 0.0) to v(0.0, 3.0, 0.0),
            v(2.0, -3.0, 1.0) to v(2.0, 0.0, 0.0),
            v(-1.0, 1.5, 2.0) to v(0.0, 1.5, 0.0),
            v(4.0, 3.0, 1.0) to v(2.56, 1.08, 0.0),
        )
        for ((point, closest) in expected) {
            assertNear(closest.toArray(), t.closestPointToPoint(point, Vector3()).toArray(), message = "$point")
        }
    }

    @Test
    fun isFrontFacingLooksAlongTheDirection() {
        val t = Triangle(v(0.0, 0.0, 0.0), v(1.0, 0.0, 0.0), v(0.0, 1.0, 0.0)) // normal +z
        assertTrue(t.isFrontFacing(v(0.0, 0.0, -1.0)))
        assertFalse(t.isFrontFacing(v(0.0, 0.0, 1.0)))
    }

    // --- Plane ---

    @Test
    fun planeIntersectsLineOnlyWhenItCrosses() {
        val plane = Plane(v(0.0, 0.0, 1.0), -2.0) // z = 2
        assertTrue(plane.intersectsLine(Line3(v(0.0, 0.0, 0.0), v(1.0, 1.0, 3.0))))
        assertTrue(plane.intersectsLine(Line3(v(1.0, 1.0, 3.0), v(0.0, 0.0, 0.0))))
        assertFalse(plane.intersectsLine(Line3(v(0.0, 0.0, 0.0), v(1.0, 1.0, 1.9))))
        assertFalse(plane.intersectsLine(Line3(v(0.0, 0.0, 2.1), v(1.0, 1.0, 9.0))))
    }

    // --- methods that a stub returning this would pass ---

    @Test
    fun matrixTranslationsFromAVector() {
        val t = Matrix4().makeRotationX(1.0).makeTranslation(v(1.0, 2.0, 3.0))
        assertEquals(Matrix4().makeTranslation(1.0, 2.0, 3.0), t)
        assertEquals(v(1.0, 2.0, 3.0), Vector3().applyMatrix4(t))
        val t2 = Matrix3().makeRotation(1.0).makeTranslation(Vector2(4.0, 5.0))
        assertEquals(Vector2(4.0, 5.0), Vector2().applyMatrix3(t2))
        assertEquals(Vector2(5.0, 5.0), Vector2(1.0, 0.0).applyMatrix3(t2), "no rotation is left over")
    }

    @Test
    fun vector4MinAndMaxUseBothVectors() {
        val a = Vector4(1.0, 8.0, 3.0, 6.0); val b = Vector4(5.0, 2.0, 7.0, 4.0)
        assertEquals(Vector4(5.0, 8.0, 7.0, 6.0), a.clone().max(b))
        assertEquals(Vector4(1.0, 2.0, 3.0, 4.0), a.clone().min(b))
    }

    /** Changes a clone and checks that the original does not follow. */
    private fun <T : Any> assertIndependent(original: T, clone: T, change: (T) -> Unit) {
        assertNotSame(original, clone)
        assertEquals(original, clone)
        change(clone)
        assertNotEquals(original, clone)
    }

    @Test
    fun clonesAreIndependent() {
        val a = v(1.0, 2.0, 3.0); val b = v(4.0, 5.0, 6.0); val c = v(7.0, 8.0, 10.0)
        Color(0.1, 0.2, 0.3).let { o -> assertIndependent(o, o.clone()) { it.r = 1.0 } }
        Euler(0.1, 0.2, 0.3, EulerOrder.ZYX).let { o -> assertIndependent(o, o.clone()) { it.x = 1.0 } }
        Quaternion(0.1, 0.2, 0.3, 0.4).let { o -> assertIndependent(o, o.clone()) { it.x = 1.0 } }
        Plane(a.clone(), 2.0).let { o -> assertIndependent(o, o.clone()) { it.normal.x = 9.0 } }
        Sphere(a.clone(), 2.0).let { o -> assertIndependent(o, o.clone()) { it.center.x = 9.0 } }
        Box3(a.clone(), b.clone()).let { o -> assertIndependent(o, o.clone()) { it.max.x = 9.0 } }
        Box2(Vector2(1.0, 2.0), Vector2(3.0, 4.0)).let { o -> assertIndependent(o, o.clone()) { it.max.x = 9.0 } }
        Ray(a.clone(), b.clone()).let { o -> assertIndependent(o, o.clone()) { it.direction.x = 9.0 } }
        Line3(a.clone(), b.clone()).let { o -> assertIndependent(o, o.clone()) { it.end.x = 9.0 } }
        Triangle(a.clone(), b.clone(), c.clone()).let { o -> assertIndependent(o, o.clone()) { it.c.x = 9.0 } }
        Matrix3().let { o -> assertIndependent(o, o.clone()) { it.elements[3] = 9.0 } }
        Matrix4().let { o -> assertIndependent(o, o.clone()) { it.elements[3] = 9.0 } }
        Vector2(1.0, 2.0).let { o -> assertIndependent(o, o.clone()) { it.x = 9.0 } }
        a.let { o -> assertIndependent(o, o.clone()) { it.x = 9.0 } }
        Vector4(1.0, 2.0, 3.0, 4.0).let { o -> assertIndependent(o, o.clone()) { it.x = 9.0 } }

        val frustum = Frustum().setFromProjectionMatrix(Matrix4().makePerspective(-1.0, 1.0, 1.0, -1.0, 1.0, 9.0))
        val copy = frustum.clone()
        assertNotSame(frustum, copy)
        val before = frustum.planes[2].clone()
        assertEquals(before, copy.planes[2])
        copy.planes[2].normal.x = 9.0
        assertEquals(before, frustum.planes[2])
    }

    @Test
    fun sphereHitsAreOnTheSurface() {
        val ray = Ray(v(0.0, 0.0, 5.0), v(0.0, 0.0, -1.0))
        assertEquals(v(0.0, 0.0, 2.0), ray.intersectSphere(Sphere(v(0.0, 0.0, 0.0), 2.0), Vector3()))
        val inside = Ray(v(0.0, 0.0, 0.0), v(1.0, 1.0, 0.0).normalize())
        val exit = inside.intersectSphere(Sphere(v(0.0, 0.0, 0.0), 2.0), Vector3())!!
        assertNear(listOf(sqrt(2.0), sqrt(2.0), 0.0), exit.toArray())
    }

    // --- branches that no other test reaches ---

    /** Compares with a dense search, which covers all seven regions of the algorithm. */
    @Test
    fun distanceFromARayToASegmentIsTheSmallest() {
        val random = Random(3)
        fun next() = random.nextDouble() * 8 - 4
        repeat(300) { round ->
            val ray = Ray(v(next(), next(), next()), v(next(), next(), next()).normalize())
            val from = v(next(), next(), next())
            // Every tenth segment is parallel to the ray.
            val to = if (round % 10 == 0) from.clone().addScaledVector(ray.direction, next()) else v(next(), next(), next())
            val onRay = Vector3(); val onSegment = Vector3()
            val squared = ray.distanceSqToSegment(from, to, onRay, onSegment)

            var smallest = Double.POSITIVE_INFINITY
            for (i in 0..200) smallest = minOf(smallest, ray.distanceSqToPoint(from.clone().lerp(to, i / 200.0)))
            assertTrue(squared <= smallest + 1e-9, "round $round: $squared, but a point at $smallest exists")
            assertTrue(squared >= smallest - 0.05, "round $round: $squared is too small, the best point is at $smallest")
            assertNear(listOf(squared), listOf(onRay.distanceToSquared(onSegment)), 1e-9, "round $round: the two points")
            assertTrue(onRay.clone().sub(ray.origin).dot(ray.direction) >= -1e-9, "round $round: not behind the origin")
        }
    }

    @Test
    fun distanceFromAPointToASegment() {
        val point = Line3(v(1.0, 5.0, 0.0), v(1.0, 5.0, 0.0))
        val segment = Line3(v(0.0, 0.0, 0.0), v(4.0, 0.0, 0.0))
        for ((a, b) in listOf(point to segment, segment to point)) {
            val c1 = Vector3(); val c2 = Vector3()
            assertEquals(25.0, a.distanceSqToLine3(b, c1, c2))
            assertEquals(if (a === point) v(1.0, 5.0, 0.0) else v(1.0, 0.0, 0.0), c1)
            assertEquals(if (a === point) v(1.0, 0.0, 0.0) else v(1.0, 5.0, 0.0), c2)
        }
    }

    @Test
    fun emptySpheresGrowFromNothing() {
        assertEquals(Sphere(v(1.0, 2.0, 3.0), 0.0), Sphere().expandByPoint(v(1.0, 2.0, 3.0)))
        val s = Sphere(v(1.0, 2.0, 3.0), 4.0)
        assertEquals(s, Sphere().union(s))
        assertEquals(s, s.clone().union(Sphere()))
        assertEquals(Sphere(v(1.0, 2.0, 3.0), 4.0), s.clone().expandByPoint(v(1.0, 2.0, 3.0)), "a point inside")
    }

    @Test
    fun aLineParallelToAPlane() {
        val plane = Plane(v(0.0, 0.0, 1.0), -2.0) // z = 2
        assertNull(plane.intersectLine(Line3(v(0.0, 0.0, 0.0), v(1.0, 1.0, 0.0)), Vector3()))
        assertEquals(v(3.0, 4.0, 2.0), plane.intersectLine(Line3(v(3.0, 4.0, 2.0), v(5.0, 5.0, 2.0)), Vector3()))
    }

    @Test
    fun rotationsBetweenOppositeVectors() {
        for (from in listOf(v(1.0, 0.0, 0.0), v(0.0, 1.0, 0.0), v(0.0, 0.0, 1.0), v(0.6, 0.0, -0.8), v(0.8, 0.6, 0.0))) {
            val to = from.clone().negate()
            val q = Quaternion().setFromUnitVectors(from, to)
            assertNear(listOf(1.0), listOf(q.length()), message = "$from")
            assertNear(to.toArray(), from.clone().applyQuaternion(q).toArray(), message = "$from")
        }
    }

    @Test
    fun slerpBetweenAlmostEqualRotations() {
        // The angle is so small that slerp interpolates in a straight line. The right answer is known.
        val axis = v(0.0, 0.6, 0.8)
        val from = Quaternion().setFromAxisAngle(axis, 0.5)
        val to = Quaternion().setFromAxisAngle(axis, 0.51)
        val expected = Quaternion().setFromAxisAngle(axis, 0.5025).toArray()
        assertNear(expected, from.clone().slerp(to, 0.25).toArray(), 1e-7)

        val flat = DoubleArray(5)
        Quaternion.slerpFlat(flat, 1, from.toArray().toDoubleArray(), 0, to.toArray().toDoubleArray(), 0, 0.25)
        assertNear(expected, flat.drop(1), 1e-7)
        assertEquals(0.0, flat[0])
    }
}
