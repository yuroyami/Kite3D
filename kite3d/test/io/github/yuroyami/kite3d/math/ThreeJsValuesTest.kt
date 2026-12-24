/*
 * Copyright (c) 2026 yuroyami - MIT.
 * Checks functions that the tests ported from three.js never call. Unless a comment
 * says otherwise, every expected number was printed by three.js r184.
 */
package io.github.yuroyami.kite3d.math

import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThreeJsValuesTest {

    // --- projections ---

    private fun perspective(system: CoordinateSystem, reversed: Boolean) =
        Matrix4().makePerspective(-1.0, 2.0, 3.0, -1.5, 0.5, 20.0, system, reversed)

    private fun orthographic(system: CoordinateSystem, reversed: Boolean) =
        Matrix4().makeOrthographic(-1.0, 2.0, 3.0, -1.5, 0.5, 20.0, system, reversed)

    private val systems = listOf(CoordinateSystem.WebGL, CoordinateSystem.WebGPU)
    private val depths = listOf(false, true)

    @Test
    fun makePerspective() {
        // Elements 10 and 14, the only two that depend on the depth convention.
        val depth = mapOf(
            (CoordinateSystem.WebGL to false) to listOf(-1.0512820512820513, -1.0256410256410255),
            (CoordinateSystem.WebGPU to false) to listOf(-1.0256410256410255, -0.5128205128205128),
            (CoordinateSystem.WebGL to true) to listOf(0.02564102564102564, 0.5128205128205128),
            (CoordinateSystem.WebGPU to true) to listOf(0.02564102564102564, 0.5128205128205128),
        )
        for ((key, d) in depth) {
            val third = 0.3333333333333333
            assertNear(
                listOf(
                    third, 0.0, 0.0, 0.0,
                    0.0, 0.2222222222222222, 0.0, 0.0,
                    third, third, d[0], -1.0,
                    0.0, 0.0, d[1], 0.0,
                ),
                perspective(key.first, key.second).elements.toList(),
                message = "$key",
            )
        }
    }

    @Test
    fun makeOrthographic() {
        val depth = mapOf(
            (CoordinateSystem.WebGL to false) to listOf(-0.10256410256410256, -1.0512820512820513),
            (CoordinateSystem.WebGPU to false) to listOf(-0.05128205128205128, -0.02564102564102564),
            (CoordinateSystem.WebGL to true) to listOf(0.05128205128205128, 1.0256410256410255),
            (CoordinateSystem.WebGPU to true) to listOf(0.05128205128205128, 1.0256410256410255),
        )
        for ((key, d) in depth) {
            val third = 0.3333333333333333
            assertNear(
                listOf(
                    0.6666666666666666, 0.0, 0.0, 0.0,
                    0.0, 0.4444444444444444, 0.0, 0.0,
                    0.0, 0.0, d[0], 0.0,
                    -third, -third, d[1], 1.0,
                ),
                orthographic(key.first, key.second).elements.toList(),
                message = "$key",
            )
        }
    }

    /** The table in the documentation: what the near and the far plane map to. */
    @Test
    fun nearAndFarMapToTheDocumentedDepths() {
        for (system in systems) for (reversed in depths) {
            val near = if (reversed) 1.0 else if (system == CoordinateSystem.WebGL) -1.0 else 0.0
            val far = if (reversed) 0.0 else 1.0
            for (m in listOf(perspective(system, reversed), orthographic(system, reversed))) {
                val z = listOf(-0.5, -20.0).map { Vector3(0.0, 0.0, it).applyMatrix4(m).z }
                assertNear(listOf(near, far), z, message = "$system, reversed $reversed")
            }
        }
    }

    @Test
    fun frustumPlanesInEveryDepthConvention() {
        for (system in systems) for (reversed in depths) for (m in listOf(perspective(system, reversed), orthographic(system, reversed))) {
            val planes = Frustum().setFromProjectionMatrix(m, system, reversed).planes
            val label = "$system, reversed $reversed"
            fun check(i: Int, z: Double, constant: Double) = assertNear(
                listOf(0.0, 0.0, z, constant),
                planes[i].normal.toArray() + planes[i].constant,
                message = "$label, plane $i",
            )
            check(4, 1.0, 20.0)
            check(5, -1.0, -0.5)
        }
    }

    // --- interpolating and converting vectors ---

    @Test
    fun roundingFunctions() {
        // Math.floor, ceil, round and trunc of each component. Halves tell round() from the rest.
        val v = listOf(-2.5, 2.5, -0.4, 1.6)
        val floor = listOf(-3.0, 2.0, -1.0, 1.0)
        val ceil = listOf(-2.0, 3.0, 0.0, 2.0)
        val round = listOf(-2.0, 3.0, 0.0, 2.0)
        val zero = listOf(-2.0, 2.0, 0.0, 1.0)
        fun v3() = Vector3(v[0], v[1], v[2])
        fun v4() = Vector4(v[0], v[1], v[2], v[3])
        assertNear(floor.take(3), v3().floor().toArray())
        assertNear(ceil.take(3), v3().ceil().toArray())
        assertNear(round.take(3), v3().round().toArray())
        assertNear(zero.take(3), v3().roundToZero().toArray())
        assertNear(floor, v4().floor().toArray())
        assertNear(ceil, v4().ceil().toArray())
        assertNear(round, v4().round().toArray())
        assertNear(zero, v4().roundToZero().toArray())
    }

    @Test
    fun lerpVectors() {
        assertEquals(Vector2(2.0, 5.0), Vector2().lerpVectors(Vector2(1.0, 2.0), Vector2(5.0, 14.0), 0.25))
        assertEquals(Vector3(2.0, 5.0, 2.0), Vector3().lerpVectors(Vector3(1.0, 2.0, 3.0), Vector3(5.0, 14.0, -1.0), 0.25))
        assertEquals(
            Vector4(2.0, 5.0, 2.0, 10.0),
            Vector4().lerpVectors(Vector4(1.0, 2.0, 3.0, 8.0), Vector4(5.0, 14.0, -1.0, 16.0), 0.25),
        )
    }

    @Test
    fun clampLength() {
        assertNear(listOf(6.0, 8.0), Vector2(3.0, 4.0).clampLength(10.0, 20.0).toArray())
        assertNear(listOf(0.6, 0.8), Vector2(3.0, 4.0).clampLength(0.5, 1.0).toArray())
        assertNear(listOf(2.0, 4.0, 4.0), Vector3(1.0, 2.0, 2.0).clampLength(6.0, 9.0).toArray())
        assertNear(listOf(1.0, 2.0, 2.0), Vector3(1.0, 2.0, 2.0).clampLength(1.0, 9.0).toArray())
        assertNear(listOf(2.0, 2.0, 2.0, 2.0), Vector4(1.0, 1.0, 1.0, 1.0).clampLength(4.0, 9.0).toArray())
        assertNear(listOf(0.5, 0.5, 0.5, 0.5), Vector4(1.0, 1.0, 1.0, 1.0).clampLength(0.0, 1.0).toArray())
    }

    @Test
    fun zeroVectorsHaveNoDirection() {
        // The KDoc of each function describes these.
        assertEquals(Vector2(), Vector2().clampLength(1.0, 2.0))
        assertEquals(Vector3(), Vector3().clampLength(1.0, 2.0))
        assertEquals(0.0, Vector4(0.0, 0.0, 0.0, 0.0).clampLength(1.0, 2.0).length())
        assertEquals(Vector3(), Vector3().setLength(3.0))
        assertEquals(PI / 2, Vector2(1.0, 0.0).angleTo(Vector2()))
        assertEquals(PI / 2, Vector3().angleTo(Vector3(1.0, 0.0, 0.0)))
        assertEquals(Vector3(), Vector3(1.0, 2.0, 3.0).projectOnVector(Vector3()))
    }

    @Test
    fun manhattanDistance() {
        assertEquals(8.0, Vector2(1.0, -2.0).manhattanDistanceTo(Vector2(-4.0, 1.0)))
        assertEquals(15.0, Vector3(1.0, -2.0, 3.0).manhattanDistanceTo(Vector3(-4.0, 1.0, 10.0)))
    }

    @Test
    fun vector2Angles() {
        assertNear(
            listOf(0.7853981633974483, 2.0344439357957027, 4.2487413713838835, 5.695182703632019),
            listOf(Vector2(1.0, 1.0), Vector2(-1.0, 2.0), Vector2(-1.0, -2.0), Vector2(3.0, -2.0)).map { it.angle() },
        )
        assertEquals(0.0, Vector2(1.0, 0.0).angle())
        assertEquals(2 * PI, Vector2(1.0, -0.0).angle(), "the end of the documented range")
        assertNear(
            listOf(-0.6914040616194781, 4.112646310897825),
            Vector2(3.0, 4.0).rotateAround(Vector2(1.0, -1.0), 0.7).toArray(),
        )
    }

    @Test
    fun applyMatrix3IgnoresTheBottomRow() {
        val m = Matrix3().set(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0)
        assertEquals(Vector2(8.0, 20.0), Vector2(1.0, 2.0).applyMatrix3(m))
    }

    @Test
    fun vector3FromOtherTypes() {
        assertEquals(Vector3(0.1, 0.2, 0.3), Vector3().setFromEuler(Euler(0.1, 0.2, 0.3, EulerOrder.ZYX)))
        val m = Matrix3().set(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0)
        assertEquals(Vector3(2.0, 5.0, 8.0), Vector3().setFromMatrix3Column(m, 1))
        val x = Vector3(); val y = Vector3(); val z = Vector3()
        m.extractBasis(x, y, z)
        assertEquals(listOf(Vector3(1.0, 4.0, 7.0), Vector3(2.0, 5.0, 8.0), Vector3(3.0, 6.0, 9.0)), listOf(x, y, z))
    }

    private val transform = Matrix4().compose(
        Vector3(1.0, 2.0, 3.0),
        Quaternion().setFromEuler(Euler(0.3, -0.4, 0.5)),
        Vector3(2.0, 3.0, 0.5),
    )

    @Test
    fun applyNormalMatrix() = assertNear(
        listOf(-0.27039939602683527, -0.3384758504535524, 0.9012870049479617),
        Vector3(1.0, -2.0, 3.0).applyNormalMatrix(Matrix3().getNormalMatrix(transform)).toArray(),
    )

    @Test
    fun randomVectorsFillTheirRange() {
        val samples = List(500) { Vector2().random().toArray() + Vector3().random().toArray() + Vector4().random().toArray() }
        for (i in 0 until 9) {
            val component = samples.map { it[i] }
            assertTrue(component.all { it >= 0 && it < 1 }, "component $i is in [0, 1)")
            assertTrue(component.any { it < 0.2 } && component.any { it > 0.8 }, "component $i varies")
        }
    }

    // --- axis and angle ---

    @Test
    fun axisAngleFromQuaternion() = assertNear(
        listOf(0.2885658566570642, -0.7006932500025541, 0.652501889478206, 0.6585264597095682),
        Vector4().setAxisAngleFromQuaternion(Quaternion().setFromEuler(Euler(0.3, -0.4, 0.5))).toArray(),
    )

    @Test
    fun axisAngleFromRotationMatrix() {
        assertNear(
            listOf(0.28856585665706475, -0.7006932500025557, 0.6525018894782072, 0.6585264597095672),
            Vector4().setAxisAngleFromRotationMatrix(Matrix4().makeRotationFromEuler(Euler(0.3, -0.4, 0.5))).toArray(),
        )
        val h = 0.7071067811865476
        for (axis in listOf(Vector3(1.0, 0.0, 0.0), Vector3(0.0, 1.0, 0.0), Vector3(0.0, 0.0, 1.0), Vector3(h, h, 0.0))) {
            val half = Vector4().setAxisAngleFromRotationMatrix(Matrix4().makeRotationAxis(axis, PI))
            assertNear(axis.toArray() + PI, half.toArray(), message = "half a turn about $axis")
        }
        val small = Vector4().setAxisAngleFromRotationMatrix(Matrix4().makeRotationZ(0.00499))
        assertEquals(Vector4(1.0, 0.0, 0.0, 0.0), small, "a small angle counts as none, as the KDoc says")
    }

    @Test
    fun vector4Multiply() =
        assertEquals(Vector4(5.0, 12.0, 21.0, 32.0), Vector4(1.0, 2.0, 3.0, 4.0).multiply(Vector4(5.0, 6.0, 7.0, 8.0)))

    // --- Euler and Quaternion ---

    @Test
    fun gimbalLock() {
        // The middle angle is a quarter turn, so the other two act on the same axis and one becomes 0.
        val q = PI / 2
        val expected = mapOf(
            EulerOrder.XYZ to listOf(listOf(0.7999999999999999, q, 0.0), listOf(-0.19999999999999993, -q, 0.0)),
            EulerOrder.YXZ to listOf(listOf(q, -0.09999999999999999, 0.0), listOf(-q, 0.9, 0.0)),
            EulerOrder.ZXY to listOf(listOf(q, 0.0, 0.9), listOf(-q, 0.0, 0.09999999999999999)),
            EulerOrder.ZYX to listOf(listOf(0.0, q, 0.19999999999999993), listOf(0.0, -q, 0.7999999999999999)),
            EulerOrder.YZX to listOf(listOf(0.0, 0.7, q), listOf(0.0, 0.10000000000000006, -q)),
            EulerOrder.XZY to listOf(listOf(-0.10000000000000006, 0.0, q), listOf(0.7, 0.0, -q)),
        )
        val middle = mapOf(
            EulerOrder.XYZ to 1, EulerOrder.ZYX to 1, EulerOrder.YXZ to 0,
            EulerOrder.ZXY to 0, EulerOrder.YZX to 2, EulerOrder.XZY to 2,
        )
        for (order in EulerOrder.entries) for ((i, sign) in listOf(1.0, -1.0).withIndex()) {
            val angles = doubleArrayOf(0.3, 0.4, 0.5)
            angles[middle.getValue(order)] = sign * q
            val m = Matrix4().makeRotationFromEuler(Euler(angles[0], angles[1], angles[2], order))
            val e = Euler().setFromRotationMatrix(m, order)
            assertNear(expected.getValue(order)[i], listOf(e.x, e.y, e.z), 1e-7, "$order, sign $sign")
            assertEquals(order, e.order)
        }
    }

    @Test
    fun eulerSetters() {
        val e = Euler().set(1.0, 2.0, 3.0, EulerOrder.YZX)
        assertEquals(Euler(1.0, 2.0, 3.0, EulerOrder.YZX), e)
        assertEquals(Euler(4.0, 5.0, 6.0, EulerOrder.YZX), e.set(4.0, 5.0, 6.0), "keeps the order")
        assertEquals(Euler(7.0, 8.0, 9.0, EulerOrder.YZX), e.setFromVector3(Vector3(7.0, 8.0, 9.0)), "keeps the order")
        assertEquals(Euler(7.0, 8.0, 9.0, EulerOrder.ZXY), e.setFromVector3(Vector3(7.0, 8.0, 9.0), EulerOrder.ZXY))
    }

    @Test
    fun reorderKeepsTheRotation() {
        val e = Euler(0.3, -0.4, 0.5, EulerOrder.XYZ)
        val before = Quaternion().setFromEuler(e)
        e.reorder(EulerOrder.ZYX)
        assertEquals(EulerOrder.ZYX, e.order)
        assertNear(listOf(0.09177769322086145, -0.48721081505626357, 0.4159203171724505), listOf(e.x, e.y, e.z))
        assertNear(before.toArray(), Quaternion().setFromEuler(e).toArray())
    }

    @Test
    fun invertUndoesARotation() {
        val q = Quaternion().setFromEuler(Euler(0.3, -0.4, 0.5))
        assertNear(listOf(0.0, 0.0, 0.0, 1.0), q.clone().invert().multiply(q).toArray())
        assertNear(listOf(-q.x, -q.y, -q.z, q.w), q.clone().invert().toArray())
    }

    @Test
    fun multiplyQuaternionsFlat() {
        val dst = doubleArrayOf(9.0, 0.0, 0.0, 0.0, 0.0)
        val a = doubleArrayOf(0.0, 1.0, 2.0, 3.0, 4.0)
        val b = doubleArrayOf(5.0, 6.0, 7.0, 8.0)
        Quaternion.multiplyQuaternionsFlat(dst, 1, a, 1, b, 0)
        assertContentEquals(doubleArrayOf(9.0, 24.0, 48.0, 48.0, -6.0), dst)
        val product = Quaternion(1.0, 2.0, 3.0, 4.0).multiply(Quaternion(5.0, 6.0, 7.0, 8.0))
        assertEquals(product.toArray(), dst.drop(1))
    }

    private fun quaternion(x: Double, y: Double, z: Double, angle: Double) =
        Quaternion().setFromAxisAngle(Vector3(x, y, z).normalize(), angle)

    @Test
    fun slerpTakesTheShortWay() {
        // -q is the same rotation as q, and slerp must notice that.
        val far = quaternion(1.0, 2.0, 3.0, 2.5).let { Quaternion(-it.x, -it.y, -it.z, -it.w) }
        assertNear(
            listOf(0.09392083537179488, 0.34468405916114997, 0.2817625061153846, 0.8904951803299302),
            quaternion(0.0, 1.0, 0.0, 0.4).slerp(far, 0.3).toArray(),
        )
        assertNear(
            listOf(0.014510854542287328, 0.28526139247127313, 0.0, 0.9583399047654243),
            quaternion(0.0, 1.0, 0.0, 0.4).slerp(quaternion(0.1, 1.0, 0.0, 1.0), 0.3).toArray(),
        )
    }

    @Test
    fun unitVectorsNearlyOppositeAreNotTreatedAsOpposite() {
        val from = Vector3(1.0, 2.0, 3.0).normalize()
        val to = from.clone().applyQuaternion(quaternion(3.0, 0.0, -1.0, 2.8))
        assertNear(
            listOf(0.9348796999084408, -1.6329965393322828E-16, -0.3116265666361468, 0.16996714290024112),
            Quaternion().setFromUnitVectors(from, to).toArray(),
        )
    }

    @Test
    fun setFromEulerCanSkipTheCallback() {
        var calls = 0
        val q = Quaternion().onChange { calls++ }
        q.setFromEuler(Euler(1.0, 2.0, 3.0), update = false)
        assertEquals(0, calls)
        q.setFromEuler(Euler(1.0, 2.0, 3.0))
        assertEquals(1, calls)
    }

    @Test
    fun equalQuaternionsHashTheSame() {
        val zero = Quaternion(0.0, 0.0, 0.0, 1.0)
        val negativeZero = Quaternion(-0.0, -0.0, -0.0, 1.0)
        assertEquals(zero, negativeZero)
        assertEquals(zero.hashCode(), negativeZero.hashCode())
    }

    @Test
    fun setQuaternionFromProperEuler() {
        val a = 0.6051605165247341; val b = 0.31582979537632794; val c = 0.1335306957605727; val w = 0.7184718803695529
        val expected = mapOf(
            ProperEulerOrder.XYX to listOf(a, b, -c, w),
            ProperEulerOrder.XZX to listOf(a, c, b, w),
            ProperEulerOrder.YXY to listOf(b, a, c, w),
            ProperEulerOrder.YZY to listOf(-c, a, b, w),
            ProperEulerOrder.ZXZ to listOf(b, -c, a, w),
            ProperEulerOrder.ZYZ to listOf(c, b, a, w),
        )
        for (order in ProperEulerOrder.entries) {
            val q = Quaternion()
            MathUtils.setQuaternionFromProperEuler(q, 0.3, 0.7, 1.1, order)
            assertNear(expected.getValue(order), q.toArray(), message = "$order")
        }
    }

    // --- MathUtils ---

    @Test
    fun seededRandomSequence() = assertNear(
        listOf(0.6011037519201636, 0.44829055899754167, 0.8524657934904099),
        listOf(MathUtils.seededRandom(42), MathUtils.seededRandom(), MathUtils.seededRandom()),
    )

    @Test
    fun normalizeAndDenormalize() {
        // normalize(-1), normalize(0.5), denormalize(-2147483648), denormalize(100)
        val expected = mapOf(
            ComponentType.Float32 to listOf(-1.0, 0.5, -2147483648.0, 100.0),
            ComponentType.Uint32 to listOf(-4294967295.0, 2147483648.0, -0.5000000001164153, 2.3283064370807974E-8),
            ComponentType.Uint16 to listOf(-65535.0, 32768.0, -32768.50000762951, 0.0015259021896696422),
            ComponentType.Uint8 to listOf(-255.0, 128.0, -8421504.501960784, 0.39215686274509803),
            ComponentType.Int32 to listOf(-2147483647.0, 1073741824.0, -1.0, 4.656612875245797E-8),
            ComponentType.Int16 to listOf(-32767.0, 16384.0, -1.0, 0.0030518509475997192),
            ComponentType.Int8 to listOf(-127.0, 64.0, -1.0, 0.7874015748031497),
        )
        for (type in ComponentType.entries) {
            assertNear(
                expected.getValue(type),
                listOf(
                    MathUtils.normalize(-1.0, type),
                    MathUtils.normalize(0.5, type),
                    MathUtils.denormalize(-2147483648.0, type),
                    MathUtils.denormalize(100.0, type),
                ),
                message = "$type",
            )
        }
    }

    // --- SphericalHarmonics3 ---

    private val harmonics = SphericalHarmonics3().fromArray(DoubleArray(27) { it + 1.0 })
    private val normal = Vector3(2.0 / 3, 1.0 / 3, 2.0 / 3)

    private fun multiples(s: Double) = List(27) { s * (it + 1) }

    @Test
    fun sphericalHarmonicsBasis() {
        val basis = DoubleArray(9)
        SphericalHarmonics3.getBasisAt(normal, basis)
        assertNear(
            listOf(
                0.282095, 0.16286766666666666, 0.3257353333333333, 0.3257353333333333, 0.24278844444444442,
                0.24278844444444442, 0.10513066666666665, 0.48557688888888884, 0.18209133333333333,
            ),
            basis.toList(),
        )
    }

    @Test
    fun sphericalHarmonicsSamples() {
        assertNear(
            listOf(30.74438877777778, 33.09919788888889, 35.454007),
            harmonics.getAt(normal, Vector3()).toArray(),
        )
        assertNear(
            listOf(32.91262755555555, 36.49272844444444, 40.07282933333333),
            harmonics.getIrradianceAt(normal, Vector3()).toArray(),
        )
    }

    @Test
    fun sphericalHarmonicsArithmetic() {
        assertNear(multiples(1.0), harmonics.toArray().toList())
        assertNear(multiples(2.0), harmonics.clone().add(harmonics).toArray().toList())
        assertNear(multiples(1.25), harmonics.clone().addScaledSH(harmonics, 0.25).toArray().toList())
        assertNear(multiples(3.0), harmonics.clone().scale(3.0).toArray().toList())
        assertNear(multiples(0.75), harmonics.clone().lerp(SphericalHarmonics3(), 0.25).toArray().toList())
        assertNear(multiples(0.0), harmonics.clone().zero().toArray().toList())
        assertNear(multiples(1.0), harmonics.toArray().toList(), message = "the clones are independent")
    }

    @Test
    fun sphericalHarmonicsCopies() {
        val copy = SphericalHarmonics3().copy(harmonics)
        assertEquals(harmonics, copy)
        assertEquals(harmonics.hashCode(), copy.hashCode())
        copy.coefficients[4].x = 0.0
        assertNotEquals(harmonics, copy)
        assertEquals(harmonics, SphericalHarmonics3().set(harmonics.coefficients))
        assertNear(
            multiples(1.0),
            SphericalHarmonics3().fromArray(DoubleArray(29) { it - 1.0 }, 2).toArray().toList(),
            message = "fromArray with an offset",
        )
    }

    // --- Color and ColorManagement ---

    @Test
    fun colorInterpolation() {
        fun parts(c: Color) = listOf(c.r, c.g, c.b)
        assertNear(
            listOf(0.2, 0.35000000000000003, 0.25),
            parts(Color().lerpColors(Color(0.1, 0.2, 0.3), Color(0.5, 0.8, 0.1), 0.25)),
        )
        assertNear(
            listOf(0.7924441964285719, 0.8247916666666667, 0.10020833333333334),
            parts(Color(0.8, 0.2, 0.1).lerpHSL(Color(0.1, 0.3, 0.9), 0.25)),
        )
        val m = Matrix3().set(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0)
        assertNear(listOf(1.4, 3.1999999999999997, 5.0), parts(Color(0.1, 0.2, 0.3).applyMatrix3(m)))
        assertEquals(Color(0.1, 0.2, 0.3), Color().setFromVector3(Vector3(0.1, 0.2, 0.3)))
        val attribute = TestBufferAttribute(doubleArrayOf(9.0, 9.0, 9.0, 0.1, 0.2, 0.3), 3)
        assertEquals(Color(0.1, 0.2, 0.3), Color().fromBufferAttribute(attribute, 1))
    }

    @Test
    fun colorSpaceData() {
        assertEquals(Vector3(0.2126, 0.7152, 0.0722), ColorManagement.getLuminanceCoefficients(Vector3()))
        assertContentEquals(
            doubleArrayOf(0.640, 0.330, 0.300, 0.600, 0.150, 0.060),
            ColorManagement.getPrimaries(ColorSpace.SRGB),
        )
    }

    // --- the smallest types ---

    @Test
    fun matrix2() {
        val m = Matrix2()
        assertContentEquals(doubleArrayOf(1.0, 0.0, 0.0, 1.0), m.elements)
        m.set(1.0, 2.0, 3.0, 4.0)
        assertContentEquals(doubleArrayOf(1.0, 3.0, 2.0, 4.0), m.elements, "arguments in rows, storage in columns")
        assertEquals(m, Matrix2().fromArray(doubleArrayOf(9.0, 1.0, 3.0, 2.0, 4.0), 1))
        assertEquals(m.hashCode(), Matrix2().set(1.0, 2.0, 3.0, 4.0).hashCode())
        assertNotEquals(m, Matrix2())
        assertEquals(Matrix2(), m.identity())
    }

    @Test
    fun frustumArrayCloneResetsTheCoordinateSystem() {
        val a = FrustumArray()
        assertEquals(CoordinateSystem.WebGL, a.coordinateSystem)
        a.coordinateSystem = CoordinateSystem.WebGPU
        assertEquals(CoordinateSystem.WebGL, a.clone().coordinateSystem)
        assertEquals(CoordinateSystem.WebGPU, a.coordinateSystem)
    }

    // --- Triangle interpolation ---

    @Test
    fun getInterpolation() {
        val t = Triangle(Vector3(), Vector3(4.0, 0.0, 0.0), Vector3(0.0, 3.0, 0.0))
        val v1 = Vector3(1.0, 0.0, 0.0); val v2 = Vector3(0.0, 2.0, 0.0); val v3 = Vector3(0.0, 0.0, 4.0)
        val point = Vector3(1.0, 1.0, 0.0)
        val expected = listOf(0.41666666666666674, 0.5, 1.3333333333333333)
        assertNear(expected, t.getInterpolation(point, v1, v2, v3, Vector3())!!.toArray())
        assertNear(expected, Triangle.getInterpolation(point, t.a, t.b, t.c, v1, v2, v3, Vector3())!!.toArray())
        val target = Vector3(9.0, 9.0, 9.0)
        assertNull(Triangle(v1, v1, v1).getInterpolation(point, v1, v2, v3, target), "a triangle with no area")
        assertEquals(Vector3(), target)
    }
}
