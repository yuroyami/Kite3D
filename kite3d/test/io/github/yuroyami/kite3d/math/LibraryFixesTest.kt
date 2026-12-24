/*
 * Copyright (c) 2026 yuroyami - MIT.
 *
 * One test for each bug that was in Kite3D itself, not in three.js. Each one fails
 * without its fix.
 */
package io.github.yuroyami.kite3d.math

import io.github.yuroyami.kite3d.math.interpolants.LinearInterpolant
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LibraryFixesTest {

    /** An attribute that has only [itemSize] components and refuses to read any other. */
    private class StrictAttribute(private val itemSize: Int, private val array: DoubleArray) : AttributeLike {
        private fun read(index: Int, component: Int): Double {
            require(component < itemSize) { "component $component of an attribute with $itemSize" }
            return array[index * itemSize + component]
        }

        override fun getX(index: Int): Double = read(index, 0)
        override fun getY(index: Int): Double = read(index, 1)
        override fun getZ(index: Int): Double = read(index, 2)
        override fun getW(index: Int): Double = read(index, 3)
    }

    // --- MathUtils ---

    @Test
    fun randIntStaysInsideAWideInterval() {
        repeat(10_000) { assertTrue(MathUtils.randInt(0, Int.MAX_VALUE) >= 0) }
        val wide = List(1000) { MathUtils.randInt(Int.MIN_VALUE, Int.MAX_VALUE) }
        assertTrue(wide.any { it < 0 } && wide.any { it > 0 }, "the whole Int range is used")
    }

    @Test
    fun randIntCoversTheClosedInterval() {
        assertEquals((1..6).toSet(), List(2000) { MathUtils.randInt(1, 6) }.toSet())
        assertEquals((-3..-1).toSet(), List(2000) { MathUtils.randInt(-3, -1) }.toSet())
    }

    @Test
    fun jsRoundMatchesMathRound() {
        // Each expected value is what Math.round prints in JavaScript.
        assertEquals(0.0, MathUtils.jsRound(0.49999999999999994))
        assertEquals(4503599627370497.0, MathUtils.jsRound(4503599627370497.0))
        assertEquals(-4503599627370497.0, MathUtils.jsRound(-4503599627370497.0))
        assertEquals(3.0, MathUtils.jsRound(2.5))
        assertEquals(-2.0, MathUtils.jsRound(-2.5))
        assertEquals(-3.0, MathUtils.jsRound(-2.6))
        assertEquals(Double.NEGATIVE_INFINITY, 1.0 / MathUtils.jsRound(-0.2), "-0.2 rounds to -0.0")
        assertEquals(Double.NEGATIVE_INFINITY, 1.0 / MathUtils.jsRound(-0.5), "-0.5 rounds to -0.0")
        assertEquals(Double.NEGATIVE_INFINITY, 1.0 / MathUtils.jsRound(-0.0), "-0.0 stays -0.0")
        assertEquals(Double.POSITIVE_INFINITY, MathUtils.jsRound(Double.POSITIVE_INFINITY))
        assertEquals(Double.NEGATIVE_INFINITY, MathUtils.jsRound(Double.NEGATIVE_INFINITY))
        assertTrue(MathUtils.jsRound(Double.NaN).isNaN())
    }

    // --- Triangle.getInterpolatedAttribute ---

    private val weights = Vector3(0.25, 0.25, 0.5)

    @Test
    fun interpolatesAThreeComponentAttribute() {
        val normals = StrictAttribute(3, doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0))
        val target = Vector3(9.0, 9.0, 9.0)
        assertSame(target, Triangle.getInterpolatedAttribute(normals, 0, 1, 2, weights, target))
        assertEquals(Vector3(0.25, 0.25, 0.5), target)
        Triangle.getInterpolatedAttribute(normals, 2, 0, 1, weights, target)
        assertEquals(Vector3(0.25, 0.5, 0.25), target, "the indices choose the vertices")
    }

    @Test
    fun interpolatesATwoComponentAttribute() {
        val uv = StrictAttribute(2, doubleArrayOf(0.0, 0.0, 1.0, 0.0, 1.0, 1.0))
        assertEquals(Vector2(0.75, 0.5), Triangle.getInterpolatedAttribute(uv, 0, 1, 2, weights, Vector2(9.0, 9.0)))
    }

    @Test
    fun interpolatesAFourComponentAttribute() {
        val tangents = StrictAttribute(4, doubleArrayOf(1.0, 0.0, 0.0, 1.0, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 1.0, -1.0))
        val out = Triangle.getInterpolatedAttribute(tangents, 0, 1, 2, weights, Vector4(9.0, 9.0, 9.0, 9.0))
        assertEquals(Vector4(0.25, 0.25, 0.5, 0.0), out)
    }

    // --- Euler.fromArray ---

    @Test
    fun eulerFromArrayTakesAnyNumber() {
        val euler = Euler().fromArray(listOf(1, 2.5f, 3L, EulerOrder.ZYX))
        assertEquals(Euler(1.0, 2.5, 3.0, EulerOrder.ZYX), euler)
    }

    @Test
    fun eulerFromArrayChangesNothingWhenItThrows() {
        val euler = Euler(1.0, 2.0, 3.0, EulerOrder.YXZ)
        assertFailsWith<IndexOutOfBoundsException> { euler.fromArray(listOf(9.0, 9.0)) }
        assertEquals(Euler(1.0, 2.0, 3.0, EulerOrder.YXZ), euler)
    }

    // --- HSL ---

    @Test
    fun hslIsAValueType() {
        assertEquals(HSL(0.1, 0.2, 0.3), HSL(0.1, 0.2, 0.3))
        assertEquals(HSL(0.1, 0.2, 0.3).hashCode(), HSL(0.1, 0.2, 0.3).hashCode())
        assertNotEquals(HSL(0.1, 0.2, 0.3), HSL(0.9, 0.2, 0.3))
        assertNotEquals(HSL(0.1, 0.2, 0.3), HSL(0.1, 0.9, 0.3))
        assertNotEquals(HSL(0.1, 0.2, 0.3), HSL(0.1, 0.2, 0.9))
        assertEquals(HSL(0.0, 0.0, 0.0), HSL(-0.0, -0.0, -0.0))
        assertEquals(HSL(0.0, 0.0, 0.0).hashCode(), HSL(-0.0, -0.0, -0.0).hashCode())
        assertTrue(HSL(0.25, 0.5, 0.75).toString().startsWith("HSL(h=0.25"))
    }

    // --- ColorManagement.getMatrix ---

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
    @Suppress("DEPRECATION")
    fun deprecatedAliasesStillConvert() {
        val c = Color(0.5, 0.25, 0.125)
        assertEquals(
            ColorManagement.workingToColorSpace(c.clone(), ColorSpace.SRGB),
            ColorManagement.fromWorkingColorSpace(c.clone(), ColorSpace.SRGB),
        )
        assertEquals(
            ColorManagement.colorSpaceToWorking(c.clone(), ColorSpace.SRGB),
            ColorManagement.toWorkingColorSpace(c.clone(), ColorSpace.SRGB),
        )
    }

    // --- Interpolant.resultBuffer, Vector4.copy, Vector3.addScaledVector ---

    @Test
    fun theResultBufferCanBeReplaced() {
        val track = LinearInterpolant(doubleArrayOf(0.0, 1.0), doubleArrayOf(0.0, 10.0), 1)
        val old = track.evaluate(0.5)
        val mine = DoubleArray(1)
        track.resultBuffer = mine
        assertSame(mine, track.evaluate(0.25))
        assertContentEquals(doubleArrayOf(2.5), mine)
        assertContentEquals(doubleArrayOf(5.0), old, "the old buffer is left alone")
    }

    @Test
    fun vector4CopiesAVector3WithWOne() {
        assertEquals(Vector4(1.0, 2.0, 3.0, 1.0), Vector4(9.0, 9.0, 9.0, 9.0).copy(Vector3(1.0, 2.0, 3.0)))
    }

    @Test
    fun vector3AddsAScaledVector4() {
        assertEquals(Vector3(3.0, 5.0, 7.0), Vector3(1.0, 1.0, 1.0).addScaledVector(Vector4(1.0, 2.0, 3.0, 99.0), 2.0))
    }
}
