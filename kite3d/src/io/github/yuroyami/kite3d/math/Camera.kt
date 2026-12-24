/*
 * Copyright (c) 2026 yuroyami - MIT.
 */
package io.github.yuroyami.kite3d.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.tan

/**
 * A view matrix and a projection matrix, used to project world points to the screen.
 *
 * Set the projection with one of the `set` functions, place the camera with [lookAt], then call
 * [updateMatrices]. Call it again after any change. [project] allocates nothing, because it only
 * reads the combined matrix.
 *
 * Results are normalised device coordinates with y up. A point is in view when x, y and z are
 * all from minus one to one, so check z too before drawing at x and y:
 *
 * - A point behind a perspective camera comes back mirrored, often with x and y that are on
 *   the screen. Its z is above one.
 * - A point beside the eye, in the plane the camera stands in, gives a huge number, infinity or
 *   `NaN`. Its x and y can look normal, but its z is out of range.
 *
 * The camera looks down its own negative z, the three.js convention, so a point in front of a camera
 * at z = 10 has a smaller z than 10.
 *
 * The camera is **mutable** and **not thread-safe**. Use each instance from one thread only.
 */
public class Camera {
    public val position: Vector3 = Vector3(0.0, 0.0, 1.0)
    public val target: Vector3 = Vector3()
    public val up: Vector3 = Vector3(0.0, 1.0, 0.0)
    public val projectionMatrix: Matrix4 = Matrix4()
    public val viewMatrix: Matrix4 = Matrix4()
    public val viewProjectionMatrix: Matrix4 = Matrix4()
    private val world: Matrix4 = Matrix4()

    public fun setPerspective(
        left: Double,
        right: Double,
        top: Double,
        bottom: Double,
        near: Double,
        far: Double,
    ): Camera {
        projectionMatrix.makePerspective(left, right, top, bottom, near, far)
        return this
    }

    /** Vertical field of view in degrees; [aspect] is width over height. */
    public fun setPerspectiveFov(fovDegrees: Double, aspect: Double, near: Double, far: Double): Camera {
        val top = near * tan(fovDegrees * 0.5 * PI / 180.0)
        val right = top * aspect
        return setPerspective(-right, right, top, -top, near, far)
    }

    public fun setOrthographic(
        left: Double,
        right: Double,
        top: Double,
        bottom: Double,
        near: Double,
        far: Double,
    ): Camera {
        projectionMatrix.makeOrthographic(left, right, top, bottom, near, far)
        return this
    }

    /**
     * Places the camera at [eye], looking at [target], with [up] pointing up on the screen. The
     * three vectors are copied, and can be this camera's own. Takes effect at the next
     * [updateMatrices].
     *
     * [up] can have any length above zero. A zero [up] gives `NaN` for every point. An [up] along
     * the line of sight leaves the roll undefined, and the camera picks one.
     */
    public fun lookAt(eye: Vector3, target: Vector3, up: Vector3): Camera {
        // Read every argument first: a caller may pass this camera's own vectors.
        val tx = target.x; val ty = target.y; val tz = target.z
        val ux = up.x; val uy = up.y; val uz = up.z
        this.position.copy(eye)
        this.target.set(tx, ty, tz)
        this.up.set(ux, uy, uz)
        return this
    }

    /** Rebuilds the view and the combined matrix from [position], [target], [up], and the projection. */
    public fun updateMatrices(): Camera {
        world.identity()
        world.lookAt(position, target, usableUp())
        world.setPosition(position)
        viewMatrix.copy(world).invert()
        viewProjectionMatrix.multiplyMatrices(projectionMatrix, viewMatrix)
        return this
    }

    /**
     * [up], or a unit vector that [Matrix4.lookAt] can work with when [up] is no use as it is.
     *
     * lookAt handles an up along the line of sight only when their cross product is exactly 0 and,
     * on the z axis, only when up has length 1. Rounding is enough to miss either one, and then it
     * gives `NaN` or a skewed matrix. So this never hands it an up along the line of sight.
     */
    private fun usableUp(): Vector3 {
        val largest = maxOf(abs(up.x), abs(up.y), abs(up.z))
        if (largest == 0.0 || !largest.isFinite()) return up

        // Scaling first keeps the squares in range for a very short or very long up.
        val unitUp = Vector3(up.x / largest, up.y / largest, up.z / largest).normalize()

        val back = Vector3().subVectors(position, target)
        if (back.lengthSq() == 0.0) back.z = 1.0
        back.normalize()

        // The limit is an angle of 1e-8. Spherical.makeSafe stays 1e-6 away from the poles, and a
        // camera there must keep its roll.
        if (Vector3().crossVectors(unitUp, back).lengthSq() < 1e-16) {
            // An axis across the line of sight. On the x, y and z axes it gives the roll of lookAt.
            val side = if (unitUp.dot(back) < 0) 1.0 else -1.0
            // Chosen by up, which does not carry the rounding of a moving eye.
            return if (abs(unitUp.z) > 0.9) Vector3(side, 0.0, 0.0) else Vector3(0.0, 0.0, side)
        }
        return if (largest in 1e-100..1e100) up else unitUp
    }

    /** [point] in world space to normalised device coordinates, written into [target]. */
    public fun project(point: Vector3, target: Vector3): Vector3 =
        target.copy(point).applyMatrix4(viewProjectionMatrix)

    /**
     * The same projection for callers that draw in floats. Writes x, y, z into [target] from
     * [offset]. Nothing is allocated, so it can run once per vertex per frame.
     *
     * A z just outside the range can round to one, so a far point behind the camera can pass a
     * check on z when near is tiny. The [Vector3] overload does not have this problem.
     */
    public fun project(x: Float, y: Float, z: Float, target: FloatArray, offset: Int = 0) {
        val e = viewProjectionMatrix.elements
        val px = x.toDouble()
        val py = y.toDouble()
        val pz = z.toDouble()
        val w = 1.0 / (e[3] * px + e[7] * py + e[11] * pz + e[15])
        target[offset] = ((e[0] * px + e[4] * py + e[8] * pz + e[12]) * w).toFloat()
        target[offset + 1] = ((e[1] * px + e[5] * py + e[9] * pz + e[13]) * w).toFloat()
        target[offset + 2] = ((e[2] * px + e[6] * py + e[10] * pz + e[14]) * w).toFloat()
    }
}
