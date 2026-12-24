/*
 * Copyright © 2026 yuroyami. MIT.
 * The maths methods keep no shared scratch state, so threads can use separate instances
 * at the same time. If shared state comes back in a method that `compute` calls, threads
 * corrupt each other and this fails in most runs. JVM only, because common code cannot start threads.
 */
package io.github.yuroyami.kite3d.math

import io.github.yuroyami.kite3d.math.interpolants.CubicInterpolant
import io.github.yuroyami.kite3d.math.interpolants.QuaternionLinearInterpolant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class ConcurrencyTest {

    /**
     * Calls most of the methods whose three.js versions share a scratch object, on instances of
     * its own. Most values depend on [seed], so a mix-up with another thread changes the result.
     */
    private fun compute(seed: Int): List<Double> {
        val s = seed + 1.0
        val out = ArrayList<Double>()
        fun add(v: Vector3?) { if (v == null) out.add(-1.0) else { out.add(v.x); out.add(v.y); out.add(v.z) } }

        val a = Vector3(s, 1.0, -s); val b = Vector3(s + 4.0, 2.0, 0.5); val c = Vector3(s, 6.0, s * 0.1)
        val euler = Euler(0.1 * s, 0.2, 0.3)
        val rotation = Quaternion().setFromEuler(euler)

        val box2 = Box2().setFromCenterAndSize(Vector2(s, s), Vector2(2.0, 4.0))
        out.add(box2.distanceToPoint(Vector2(s + 10.0, s - 10.0)))

        val m = Matrix4().compose(a, rotation, Vector3(1.0, 2.0, 3.0))
        out.addAll(m.elements.toList())
        val position = Vector3(); val scale = Vector3(); val decomposed = Quaternion()
        m.decompose(position, decomposed, scale)
        add(position); add(scale); out.addAll(decomposed.toArray())
        out.addAll(Matrix4().extractRotation(m).elements.toList())
        out.addAll(Matrix4().lookAt(a, b, Vector3(0.0, 1.0, 0.0)).elements.toList())
        out.addAll(Matrix3().getNormalMatrix(m).elements.toList())
        out.addAll(Matrix3().makeTranslation(s, 2.0).scale(s, 3.0).rotate(0.1 * s).translate(1.0, s).elements.toList())

        val turned = Euler().setFromQuaternion(rotation, EulerOrder.ZYX)
        turned.reorder(EulerOrder.YXZ)
        add(Vector3(turned.x, turned.y, turned.z))
        add(Vector3(1.0, s, 2.0).applyEuler(euler))
        add(Vector3(1.0, s, 2.0).applyAxisAngle(Vector3(0.0, 1.0, 0.0), 0.1 * s))
        add(Vector3(1.0, s, 2.0).projectOnPlane(Vector3(0.0, 0.6, 0.8)))
        add(Vector3(1.0, s, 2.0).reflect(Vector3(0.0, 0.6, 0.8)))

        val box = Box3().setFromPoints(listOf(a, b, c)).expandByPoint(Vector3(-s, 0.0, 0.0))
        out.add(box.distanceToPoint(Vector3(s * 3, 20.0, -9.0)))
        val moved = Box3().setFromCenterAndSize(b, Vector3(s, 2.0, 3.0)).applyMatrix4(m)
        add(moved.min); add(moved.max)
        val sphere = box.getBoundingSphere(Sphere())
        add(sphere.center); out.add(sphere.radius)
        sphere.expandByPoint(Vector3(s * 9, 0.0, 0.0)).union(Sphere(Vector3(0.0, s * 9, 0.0), 1.0))
        add(sphere.center); out.add(sphere.radius)
        out.add(if (box.intersectsSphere(Sphere(Vector3(s, s, s), 1.0))) 1.0 else 0.0)

        val triangle = Triangle(a, b, c)
        out.add(if (box.intersectsTriangle(triangle)) 1.0 else 0.0)
        out.add(triangle.getArea())
        add(triangle.getNormal(Vector3()))
        add(triangle.closestPointToPoint(Vector3(s, 3.0, 5.0), Vector3()))
        add(triangle.getBarycoord(Vector3(s + 1.0, 3.0, 0.0), Vector3()))
        add(triangle.getInterpolation(Vector3(s + 1.0, 3.0, 0.0), a, b, c, Vector3()))
        val plane = triangle.getPlane(Plane()).applyMatrix4(m)
        add(plane.normal); out.add(plane.constant)

        val centroid = triangle.getMidpoint(Vector3())
        val ray = Ray(Vector3(s, 4.0, 20.0), centroid.clone().sub(Vector3(s, 4.0, 20.0)).normalize())
        add(ray.intersectTriangle(a, b, c, false, Vector3()))
        add(ray.intersectSphere(Sphere(centroid, 1.0), Vector3()))
        add(ray.intersectBox(box, Vector3()))
        out.add(ray.distanceSqToPoint(a))
        out.add(ray.distanceSqToSegment(b, c))

        out.add(if (ray.intersectsBox(box)) 1.0 else 0.0)
        add(ray.clone().recast(s).origin)
        // How many of these points lie inside depends on the seed.
        out.add((0..40).count { triangle.containsPoint(a.clone().lerp(centroid, it / (10.0 + s))) }.toDouble())
        out.add(if (triangle.isFrontFacing(ray.direction)) 1.0 else 0.0)
        add(triangle.getPlane(Plane()).intersectLine(Line3(ray.origin, ray.at(100.0, Vector3())), Vector3()))
        val around = Sphere().setFromPoints(listOf(a, b, c))
        add(around.center); out.add(around.radius)
        add(Box3().setFromArray(doubleArrayOf(s, 1.0, 2.0, 3.0, -s, 4.0)).max)

        val line = Line3(a, b)
        add(line.closestPointToPoint(c, true, Vector3()))
        out.add(line.distanceSqToLine3(Line3(c, Vector3(s, s, s))))

        val frustum = Frustum().setFromProjectionMatrix(Matrix4().makePerspective(-s, s, 1.0, -1.0, 1.0, 100.0))
        out.add(if (frustum.intersectsBox(Box3().setFromCenterAndSize(Vector3(0.0, 0.0, -s), Vector3(1.0, 1.0, 1.0)))) 1.0 else 0.0)
        // How many of these boxes the frustum meets depends on its width, so on the seed.
        out.add((0..40).count { frustum.intersectsBox(Box3().setFromCenterAndSize(Vector3(it * 2.0, 0.0, -2.0), Vector3(1.0, 1.0, 1.0))) }.toDouble())
        out.add(frustum.planes[0].normal.x)
        val camera = Camera().setPerspectiveFov(40.0 + s, 1.5, 0.1, 100.0).lookAt(Vector3(s, 4.0, 20.0), b, Vector3(0.0, 1.0, 0.0))
        add(camera.updateMatrices().project(c, Vector3()))

        val colour = Color(0.01 * s, 0.4, 0.6).lerpHSL(Color(0.9, 0.01 * s, 0.2), 0.3)
        out.add(colour.r); out.add(colour.g); out.add(colour.b); out.add(colour.getHex().toDouble())

        val srgb = colour.getRGB(Color(), ColorSpace.SRGB)
        out.add(srgb.r); out.add(srgb.g); out.add(srgb.b)

        val times = doubleArrayOf(0.0, 1.0, 2.0)
        out.addAll(CubicInterpolant(times, doubleArrayOf(s, 2.0, s * 2), 1).evaluate(0.7).toList())
        val rotations = (Quaternion().toArray() + rotation.toArray() + Quaternion(0.6, 0.0, 0.0, 0.8).toArray()).toDoubleArray()
        out.addAll(QuaternionLinearInterpolant(times, rotations, 4).evaluate(1.3).toList())
        return out
    }

    @Test
    fun mathMethodsHaveNoSharedMutableState() {
        val workers = 32
        val baseline = List(workers) { compute(it) }
        assertEquals(workers, baseline.toSet().size, "every worker computes something different")

        val start = CountDownLatch(1)
        val wrong = AtomicInteger()
        val firstWrong = AtomicReference<String>()
        (0 until workers).map { i ->
            thread {
                try {
                    start.await()
                    // Compare every result. A collision usually spoils only a few of them.
                    repeat(500) {
                        val result = compute(i)
                        if (result != baseline[i]) {
                            wrong.incrementAndGet()
                            val at = result.indices.first { result[it] != baseline[i].getOrNull(it) }
                            firstWrong.compareAndSet(null, "worker $i, value $at: ${baseline[i].getOrNull(at)} became ${result[at]}")
                        }
                    }
                } catch (e: Throwable) {
                    wrong.incrementAndGet()
                    firstWrong.compareAndSet(null, "worker $i threw $e")
                }
            }
        }.also { start.countDown() }.forEach { it.join() }

        assertEquals(
            0,
            wrong.get(),
            "results changed when threads ran together, so a shared mutable temp was reintroduced. First: ${firstWrong.get()}",
        )
    }
}
