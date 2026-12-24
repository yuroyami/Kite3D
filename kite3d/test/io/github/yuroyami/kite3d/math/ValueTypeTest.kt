/*
 * Copyright (c) 2026 yuroyami - MIT.
 * equals, hashCode and toString, which rule 11 in PORTING.md asks of every value type,
 * and the properties and constructors that no other test uses.
 */
package io.github.yuroyami.kite3d.math

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ValueTypeTest {

    /** Builds one value of each type; [zero] is `0.0` or `-0.0`, [one] sets another component. */
    private fun values(zero: Double, one: Double = 1.0): Map<String, Any> {
        fun v() = Vector3(zero, one, 2.0)
        return mapOf(
            "Vector2" to Vector2(zero, one),
            "Vector3" to v(),
            "Vector4" to Vector4(zero, one, 2.0, 3.0),
            "Quaternion" to Quaternion(zero, one, 2.0, 3.0),
            "Euler" to Euler(zero, one, 2.0, EulerOrder.ZYX),
            "Color" to Color(zero, one, 0.5),
            "HSL" to HSL(zero, one, 0.5),
            "Box2" to Box2(Vector2(zero, one), Vector2(5.0, 6.0)),
            "Box3" to Box3(v(), Vector3(5.0, 6.0, 7.0)),
            "Sphere" to Sphere(v(), 4.0),
            "Plane" to Plane(v(), 4.0),
            "Ray" to Ray(v(), Vector3(0.0, 0.0, 1.0)),
            "Line3" to Line3(v(), Vector3(5.0, 6.0, 7.0)),
            "Triangle" to Triangle(v(), Vector3(5.0, 6.0, 7.0), Vector3(8.0, 9.0, 1.0)),
            "Spherical" to Spherical(one, zero, 2.0),
            "Cylindrical" to Cylindrical(one, zero, 2.0),
        )
    }

    @Test
    fun equalValuesHashTheSame() {
        val a = values(0.0); val b = values(-0.0); val other = values(0.0, 1.5)
        for (name in a.keys) {
            assertEquals(a.getValue(name), b.getValue(name), "$name: -0.0 equals 0.0")
            assertEquals(a.getValue(name).hashCode(), b.getValue(name).hashCode(), "$name: equal values, equal hash codes")
            assertNotEquals(a.getValue(name), other.getValue(name), name)
            assertNotEquals(a.getValue(name).hashCode(), other.getValue(name).hashCode(), "$name: the hash uses the values")
            assertNotEquals(a.getValue(name), Any(), name)
        }
    }

    @Test
    fun matricesCompareTheirElements() {
        assertEquals(Matrix3().hashCode(), Matrix3().hashCode())
        assertEquals(Matrix4().hashCode(), Matrix4().hashCode())
        assertNotEquals(Matrix4().hashCode(), Matrix4().makeScale(2.0, 1.0, 1.0).hashCode())
        assertNotEquals(Matrix4(), Matrix4().makeScale(2.0, 1.0, 1.0))
    }

    @Test
    fun toStringNamesTheTypeAndItsValues() {
        val all = values(0.25, 1.5) + mapOf(
            "Matrix2" to Matrix2().set(0.25, 1.5, 0.0, 0.0),
            "Matrix3" to Matrix3().set(0.25, 1.5, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
            "Matrix4" to Matrix4().makeTranslation(0.25, 1.5, 0.0),
            "SphericalHarmonics3" to SphericalHarmonics3().fromArray(DoubleArray(27) { 0.25 + it * 1.25 }),
        )
        for ((name, value) in all) {
            val text = value.toString()
            assertTrue(text.startsWith("$name("), text)
            assertTrue("0.25" in text && "1.5" in text, text)
        }
    }

    @Test
    fun componentsCanBeAssigned() {
        val v = Vector4(1.0, 2.0, 3.0, 4.0)
        assertEquals(3.0, v.width)
        assertEquals(4.0, v.height)
        v.width = 7.0
        v.height = 8.0
        assertEquals(Vector4(1.0, 2.0, 7.0, 8.0), v)

        val s = Spherical(1.0, 2.0, 3.0)
        s.phi = 0.5
        s.theta = 0.25
        assertEquals(Spherical(1.0, 0.5, 0.25), s)

        val c = Cylindrical(1.0, 2.0, 3.0)
        c.theta = 0.5
        c.y = 0.25
        assertEquals(Cylindrical(1.0, 0.5, 0.25), c)
    }

    @Test
    fun colorCopyConstructor() {
        val original = Color(0.1, 0.2, 0.3)
        val copy = Color(original)
        assertEquals(original, copy)
        copy.r = 1.0
        assertEquals(0.1, original.r)
    }

    @Test
    fun theWorkingColorSpaceDecidesHowAHexIsStored() {
        val before = ColorManagement.workingColorSpace
        try {
            ColorManagement.workingColorSpace = ColorSpace.SRGB
            val c = Color(0x804020)
            assertNear(listOf(128 / 255.0, 64 / 255.0, 32 / 255.0), listOf(c.r, c.g, c.b))
            assertEquals(0x804020, c.getHex())
        } finally {
            ColorManagement.workingColorSpace = before
        }
        assertEquals(0x804020, Color(0x804020).getHex())
    }
}
