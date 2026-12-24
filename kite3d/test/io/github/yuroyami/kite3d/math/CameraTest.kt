/*
 * Copyright (c) 2026 yuroyami - MIT.
 */
package io.github.yuroyami.kite3d.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CameraTest {

    private fun near(a: Double, b: Double, tolerance: Double = 1e-6) =
        assertTrue(abs(a - b) < tolerance, "expected $b, got $a")

    /** A viewer 1600 in front of a 1000 wide plane, level with its front edge. */
    private fun stageCamera(): Camera = Camera()
        .setPerspective(-500.0, 500.0, 500.0, -500.0, 1600.0, 100_000.0)
        .lookAt(Vector3(0.0, 0.0, 1600.0), Vector3(0.0, 0.0, 0.0), Vector3(0.0, 1.0, 0.0))
        .updateMatrices()

    @Test
    fun aPointOnTheNearPlaneKeepsItsPlace() {
        val out = Vector3()
        stageCamera().project(Vector3(250.0, 0.0, 0.0), out)
        near(out.x, 0.5)
        near(out.y, 0.0)
    }

    @Test
    fun aPointFurtherAwayPullsTowardTheCentre() {
        val out = Vector3()
        stageCamera().project(Vector3(250.0, 0.0, -1600.0), out)
        // Twice the distance, half the size.
        near(out.x, 0.25)
    }

    @Test
    fun upIsUp() {
        val out = Vector3()
        stageCamera().project(Vector3(0.0, 100.0, 0.0), out)
        near(out.y, 0.2)
    }

    @Test
    fun theFloatOverloadAgreesWithTheDoubleOne() {
        val camera = stageCamera()
        val doubles = Vector3()
        val floats = FloatArray(5)
        camera.project(Vector3(123.0, 45.0, -678.0), doubles)
        camera.project(123f, 45f, -678f, floats, offset = 2)
        near(floats[2].toDouble(), doubles.x, 1e-4)
        near(floats[3].toDouble(), doubles.y, 1e-4)
        near(floats[4].toDouble(), doubles.z, 1e-4)
    }

    @Test
    fun orthographicIgnoresDepth() {
        val camera = Camera()
            .setOrthographic(-500.0, 500.0, 500.0, -500.0, 1.0, 10_000.0)
            .lookAt(Vector3(0.0, 0.0, 1600.0), Vector3(0.0, 0.0, 0.0), Vector3(0.0, 1.0, 0.0))
            .updateMatrices()
        val nearOut = Vector3()
        val farOut = Vector3()
        camera.project(Vector3(250.0, 0.0, 0.0), nearOut)
        camera.project(Vector3(250.0, 0.0, -3000.0), farOut)
        near(nearOut.x, farOut.x)
    }

    @Test
    fun theFieldOfViewFormMatchesTheEdgeForm() {
        // 90 degrees at near 1 is edges of plus and minus 1.
        val byFov = Camera().setPerspectiveFov(90.0, 1.0, 1.0, 100.0)
        val byEdges = Camera().setPerspective(-1.0, 1.0, 1.0, -1.0, 1.0, 100.0)
        for (i in 0 until 16) near(byFov.projectionMatrix.elements[i], byEdges.projectionMatrix.elements[i], 1e-9)
    }

    @Test
    fun updateMatricesIsRepeatable() {
        val camera = stageCamera()
        val first = camera.viewProjectionMatrix.clone()
        camera.updateMatrices()
        assertEquals(first.elements.toList(), camera.viewProjectionMatrix.elements.toList())
    }

    // --- a turned camera; every number below was printed by three.js r184 ---

    /** Turned about all three axes, and not looking along an axis. */
    private fun Camera.turned(): Camera =
        lookAt(eye = Vector3(3.0, 4.0, 5.0), target = Vector3(1.0, 0.0, -1.0), up = Vector3(0.1, 1.0, 0.2)).updateMatrices()

    private fun assertProjects(camera: Camera, x: Double, y: Double, z: Double) {
        val out = camera.project(Vector3(0.5, 1.0, -2.0), Vector3())
        near(out.x, x, 1e-12)
        near(out.y, y, 1e-12)
        near(out.z, z, 1e-12)

        // These inputs are exact as floats, so only rounding the result to a float is left.
        val floats = FloatArray(3)
        camera.project(0.5f, 1f, -2f, floats)
        near(floats[0].toDouble(), x, 1e-7)
        near(floats[1].toDouble(), y, 1e-7)
        near(floats[2].toDouble(), z, 1e-7)
    }

    @Test
    fun aTurnedPerspectiveCameraMatchesThreeJs() = assertProjects(
        Camera().setPerspectiveFov(60.0, 16.0 / 9.0, 0.1, 100.0).turned(),
        -0.027237503709305378, 0.3138285864846637, 0.9766094407168258,
    )

    @Test
    fun aTurnedOrthographicCameraMatchesThreeJs() = assertProjects(
        Camera().setOrthographic(-4.0, 6.0, 3.0, -2.0, 0.1, 50.0).turned(),
        -0.24408310150223872, 0.37141266605972995, -0.6880077500434261,
    )

    // --- lookAt ---

    @Test
    fun anUpAlongZOfAnyLengthGivesAView() {
        val unit = Camera().setPerspectiveFov(50.0, 1.0, 0.1, 100.0)
            .lookAt(Vector3(0.0, 0.0, 10.0), Vector3(), Vector3(0.0, 0.0, 1.0))
            .updateMatrices()
            .project(Vector3(1.0, 0.0, 0.0), Vector3())
        for (length in listOf(2.0, 0.5, 0.9999999999999999, 1e-300)) for (sign in listOf(1.0, -1.0)) {
            val out = Camera().setPerspectiveFov(50.0, 1.0, 0.1, 100.0)
                .lookAt(Vector3(0.0, 0.0, 10.0), Vector3(), Vector3(0.0, 0.0, length * sign))
                .updateMatrices()
                .project(Vector3(1.0, 0.0, 0.0), Vector3())
            assertTrue(out.x.isFinite() && out.y.isFinite() && out.z.isFinite(), "up.z=${length * sign} gave $out")
            if (sign > 0) assertEquals(unit, out, "the length of up does not matter")
        }
    }

    @Test
    fun aCameraStraightAboveItsTargetHasAView() {
        // Rounding puts the unit line of sight at 0.9999999999999999 for many of these heights.
        val random = Random(5)
        for (i in 1..2000) for (sign in listOf(1.0, -1.0)) {
            val target = if (i % 2 == 0) Vector3() else Vector3(random.nextDouble(), random.nextDouble(), random.nextDouble())
            val eye = target.clone().add(Vector3(0.0, 0.0, i / 100.0))
            val m = Camera().lookAt(eye, target, Vector3(0.0, 0.0, sign)).updateMatrices().viewMatrix
            // Right is +y for an up of +z, as in Matrix4.lookAt with exact numbers.
            val right = listOf(m.elements[0], m.elements[4], m.elements[8])
            assertNear(listOf(0.0, sign, 0.0), right, 1e-9, "height ${i / 100.0}, up $sign")
            assertNear(listOf(1.0), listOf(m.determinantAffine()), 1e-9, "height ${i / 100.0}, up $sign")
        }
    }

    @Test
    fun anUpAlongAnAxisOfSightGivesTheRollOfThreeJs() {
        val expected = mapOf(
            Vector3(1.0, 0.0, 0.0) to Vector3(0.0, -1.0, 0.0),
            Vector3(0.0, 1.0, 0.0) to Vector3(1.0, 0.0, 0.0),
            Vector3(0.0, 0.0, 1.0) to Vector3(0.0, 1.0, 0.0),
        )
        for ((axis, right) in expected) for (side in listOf(1.0, -1.0)) for (sign in listOf(1.0, -1.0)) {
            val eye = axis.clone().multiplyScalar(3.71 * side)
            val m = Camera().lookAt(eye, Vector3(), axis.clone().multiplyScalar(sign)).updateMatrices().viewMatrix
            val wanted = right.clone().multiplyScalar(sign)
            assertNear(wanted.toArray(), listOf(m.elements[0], m.elements[4], m.elements[8]), 1e-9, "eye $eye, up $sign")
        }
    }

    @Test
    fun anOrbitCameraKeepsItsRollAtThePoles() {
        for (theta in listOf(0.0, 1.0, 2.0, 3.0, -2.5)) for (phi in listOf(0.0, PI)) {
            val eye = Vector3().setFromSpherical(Spherical(10.0, phi, theta).makeSafe())
            val m = Camera().lookAt(eye, Vector3(), Vector3(0.0, 1.0, 0.0)).updateMatrices().viewMatrix
            val right = listOf(m.elements[0], m.elements[4], m.elements[8])
            assertNear(listOf(cos(theta), 0.0, -sin(theta)), right, 1e-6, "theta $theta, phi $phi")
        }
    }

    @Test
    fun updateMatricesLeavesUpAlone() {
        val camera = Camera().lookAt(Vector3(0.0, 0.0, 10.0), Vector3(), Vector3(0.0, 0.0, 2.0)).updateMatrices()
        assertEquals(Vector3(0.0, 0.0, 2.0), camera.up)
    }

    @Test
    fun lookAtAcceptsTheCamerasOwnVectors() {
        val camera = Camera().lookAt(Vector3(0.0, 2.0, 8.0), Vector3(1.0, 1.0, 1.0), Vector3(0.0, 1.0, 0.0))
        camera.lookAt(camera.target, camera.position, camera.up)
        assertEquals(Vector3(1.0, 1.0, 1.0), camera.position)
        assertEquals(Vector3(0.0, 2.0, 8.0), camera.target)
        assertEquals(Vector3(0.0, 1.0, 0.0), camera.up)

        camera.lookAt(eye = Vector3(5.0, 5.0, 5.0), target = camera.up, up = camera.target)
        assertEquals(Vector3(0.0, 1.0, 0.0), camera.target)
        assertEquals(Vector3(0.0, 2.0, 8.0), camera.up)
    }

    @Test
    fun anUpAlongAnyLineOfSightGivesAnUndistortedView() {
        val random = Random(4)
        fun next() = random.nextDouble() * 8 - 4
        val directions = List(2000) { Vector3(next(), next(), next()) } +
            listOf(Vector3(1.0, 3.0, 5.0), Vector3(0.0, 4.0, 0.0), Vector3(3.0, 0.0, 0.0), Vector3(1e-7, 0.0, 1.0))
        for (d in directions) for (length in listOf(1.0, -1.0, 0.3, 1e-170, 1e170)) {
            val up = d.clone().multiplyScalar(length)
            val target = Vector3(next(), next(), next())
            val m = Camera().lookAt(target.clone().add(d), target, up).updateMatrices().viewMatrix
            assertNear(listOf(1.0), listOf(m.determinantAffine()), 1e-9, "looking along $d, up $up")
            val out = target.clone().applyMatrix4(m)
            near(out.x, 0.0, 1e-3)
            near(out.y, 0.0, 1e-3)
            near(out.z, -d.length(), 1e-3)
        }
    }

    @Test
    fun anUpAcrossTheViewIsUsedAsItIs() {
        val expected = Camera().turned().viewMatrix
        for (length in listOf(1e-170, 1e-3, 40.0, 1e170)) {
            val camera = Camera().turned()
            camera.up.multiplyScalar(length)
            assertNear(expected.elements.toList(), camera.updateMatrices().viewMatrix.elements.toList(), 1e-12, "$length")
        }
    }

    // --- what the KDoc says about points out of view ---

    @Test
    fun aPointBehindTheCameraHasZAboveOne() {
        val camera = Camera().setPerspectiveFov(50.0, 16.0 / 9.0, 0.1, 100.0)
            .lookAt(Vector3(0.0, 2.0, 8.0), Vector3(), Vector3(0.0, 1.0, 0.0))
            .updateMatrices()
        val behind = camera.project(Vector3(1.0, 6.0, 20.0), Vector3())
        assertTrue(behind.x > -1 && behind.x < 0, "mirrored: the point is on the right, x is ${behind.x}")
        assertTrue(behind.z > 1)
        assertTrue(camera.project(Vector3(1.0, 0.0, 0.0), Vector3()).z < 1)
    }
}
