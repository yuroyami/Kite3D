/*
 * Copyright (c) 2026 yuroyami - MIT.
 * The tests ported from three.js only construct each interpolant. These check what they
 * compute. Every expected number was printed by three.js r184.
 */
package io.github.yuroyami.kite3d.math.interpolants

import io.github.yuroyami.kite3d.math.Interpolant
import io.github.yuroyami.kite3d.math.InterpolantEnding
import io.github.yuroyami.kite3d.math.InterpolantSettings
import io.github.yuroyami.kite3d.math.assertNear
import kotlin.test.Test

class InterpolantValuesTest {

    private val times = doubleArrayOf(0.0, 1.0, 3.0, 4.0)
    private val values = doubleArrayOf(0.0, 10.0, 2.0, 8.0, 6.0, -4.0, 5.0, 1.0)

    /** Samples every interval, and goes back to an earlier one at the end. */
    private fun sample(track: Interpolant): List<Double> =
        listOf(0.25, 1.5, 3.0, 3.9, 3.0).flatMap { track.evaluate(it).toList() }

    @Test
    fun linear() = assertNear(
        listOf(0.5, 9.5, 3.0, 5.0, 6.0, -4.0, 5.1000000000000005, 0.49999999999999956, 6.0, -4.0),
        sample(LinearInterpolant(times, values, 2)),
    )

    @Test
    fun discrete() = assertNear(
        listOf(0.0, 10.0, 2.0, 8.0, 6.0, -4.0, 6.0, -4.0, 6.0, -4.0),
        sample(DiscreteInterpolant(times, values, 2)),
    )

    @Test
    fun timesOutsideTheTrackGiveTheFirstOrLastValue() {
        for (track in listOf(
            LinearInterpolant(times, values, 2),
            DiscreteInterpolant(times, values, 2),
            CubicInterpolant(times, values, 2),
            BezierInterpolant(times, values, 2),
        )) {
            assertNear(listOf(0.0, 10.0), track.evaluate(-5.0).toList(), message = "$track")
            assertNear(listOf(5.0, 1.0), track.evaluate(99.0).toList(), message = "$track")
        }
    }

    private fun cubic(ending: InterpolantEnding?): List<Double> {
        val track = CubicInterpolant(times, values, 2)
        if (ending != null) track.settings = InterpolantSettings(endingStart = ending, endingEnd = ending)
        return sample(track)
    }

    private val zeroCurvature =
        listOf(0.5, 9.59375, 3.140625, 5.046875, 6.0, -4.0, 5.1135, 0.4504999999999997, 6.0, -4.0)

    @Test
    fun cubicWithZeroCurvatureEndings() {
        assertNear(zeroCurvature, cubic(InterpolantEnding.ZeroCurvature))
        assertNear(zeroCurvature, cubic(null), message = "the default")
    }

    @Test
    fun cubicWithZeroSlopeEndings() = assertNear(
        listOf(0.21875, 9.875, 3.140625, 5.046875, 6.0, -4.0, 5.072999999999999, 0.6529999999999998, 6.0, -4.0),
        cubic(InterpolantEnding.ZeroSlope),
    )

    @Test
    fun cubicWithWrapAroundEndings() = assertNear(
        listOf(-0.0625, 10.71875, 3.140625, 5.046875, 6.0, -4.0, 5.194499999999999, 0.3694999999999995, 6.0, -4.0),
        cubic(InterpolantEnding.WrapAround),
    )

    @Test
    fun quaternionLinear() {
        val h = 0.7071067811865476
        val rotations = doubleArrayOf(
            0.0, 0.0, 0.0, 1.0,
            0.0, h, 0.0, h,
            -0.5, -0.5, -0.5, -0.5,
            0.5, -0.5, 0.5, 0.5,
        )
        assertNear(
            listOf(
                0.0, 0.19509032201612828, 0.0, 0.9807852804032305,
                0.1379496896414715, 0.6935199226610738, 0.1379496896414715, 0.6935199226610738,
                -0.5, -0.5, -0.5, -0.5,
                -0.5274357158869155, 0.40673664307580015, -0.5274357158869155, -0.5274357158869155,
                -0.5, -0.5, -0.5, -0.5,
            ),
            sample(QuaternionLinearInterpolant(times, rotations, 4)),
        )
    }

    @Test
    fun bezier() {
        val track = BezierInterpolant(times, values, 2)
        track.settings = InterpolantSettings(
            inTangents = doubleArrayOf(
                -0.3, 1.0, -0.3, 11.0,
                0.7, 3.0, 0.7, 9.0,
                2.7, 7.0, 2.7, -3.0,
                3.7, 6.0, 3.7, 2.0,
            ),
            outTangents = doubleArrayOf(
                0.4, -2.0, 0.4, 8.0,
                1.4, 0.0, 1.4, 6.0,
                3.4, 4.0, 3.4, -6.0,
                4.4, 3.0, 4.4, -1.0,
            ),
        )
        assertNear(
            listOf(
                -0.44270140178379486, 9.063753337814171, 2.0501861509884765, 5.0403874588118125, 6.0, -4.0,
                5.231633117918101, 1.026411183265288, 6.0, -4.0,
            ),
            sample(track),
        )
    }

    @Test
    fun bezierWithoutTangentsIsLinear() =
        assertNear(sample(LinearInterpolant(times, values, 2)), sample(BezierInterpolant(times, values, 2)))
}
