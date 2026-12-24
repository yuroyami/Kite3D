/*
 * Copyright (c) 2026 yuroyami - MIT.
 * Shared by the tests that compare with numbers printed by three.js.
 */
package io.github.yuroyami.kite3d.math

import kotlin.math.abs
import kotlin.math.max
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Fails unless every number is within [tolerance] (relative above 1). `NaN` always fails. */
internal fun assertNear(expected: List<Double>, actual: List<Double>, tolerance: Double = 1e-12, message: String = "") {
    assertEquals(expected.size, actual.size, "$message: number of values")
    for (i in expected.indices) {
        assertTrue(
            abs(expected[i] - actual[i]) <= tolerance * max(1.0, abs(expected[i])),
            "$message [$i]: expected ${expected[i]}, got ${actual[i]}; all: $actual",
        )
    }
}
