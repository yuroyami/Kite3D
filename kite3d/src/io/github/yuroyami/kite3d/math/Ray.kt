/*
 * Copyright (c) 2026 yuroyami - MIT.
 * Ported to Kotlin for Kite3D from three.js r184 src/math/Ray.js (MIT).
 * Original three.js (c) 2010-2026 three.js authors.
 */
package io.github.yuroyami.kite3d.math

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * A ray that starts at an origin and goes in one direction. Use it for picking,
 * for example to find which objects are under the mouse pointer.
 *
 * The ray is **mutable** and **not thread-safe**. Use each instance from one
 * thread only.
 *
 * The constructor stores the given vectors **by reference** (it does not copy
 * them); sharing a vector with another object means later mutations are visible
 * through every alias. Use [set] or [clone] when you need independent storage.
 */
public class Ray(
    /** The origin of the ray. */
    public val origin: Vector3 = Vector3(),
    /** The (normalized) direction of the ray. */
    public val direction: Vector3 = Vector3(0.0, 0.0, -1.0),
) {

    /**
     * Copies the given [origin] and [direction] into this ray.
     *
     * @return A reference to this ray.
     */
    public fun set(origin: Vector3, direction: Vector3): Ray {
        this.origin.copy(origin)
        this.direction.copy(direction)

        return this
    }

    /**
     * Copies the values of [ray] into this instance.
     *
     * @return A reference to this ray.
     */
    public fun copy(ray: Ray): Ray {
        origin.copy(ray.origin)
        direction.copy(ray.direction)

        return this
    }

    /**
     * Writes the point located distance [t] along this ray into [target].
     *
     * @return [target].
     */
    public fun at(t: Double, target: Vector3): Vector3 =
        target.copy(origin).addScaledVector(direction, t)

    /**
     * Points this ray's direction at [v] in world space.
     *
     * @return A reference to this ray.
     */
    public fun lookAt(v: Vector3): Ray {
        direction.copy(v).sub(origin).normalize()

        return this
    }

    /**
     * Shifts the origin of this ray along its direction by distance [t].
     *
     * @return A reference to this ray.
     */
    public fun recast(t: Double): Ray {
        val vector = Vector3()
        origin.copy(at(t, vector))

        return this
    }

    /**
     * Writes the point on this ray closest to [point] into [target].
     *
     * @return [target].
     */
    public fun closestPointToPoint(point: Vector3, target: Vector3): Vector3 {
        target.subVectors(point, origin)

        val directionDistance = target.dot(direction)

        if (directionDistance < 0) {
            return target.copy(origin)
        }

        return target.copy(origin).addScaledVector(direction, directionDistance)
    }

    /**
     * Returns the distance of closest approach between this ray and [point].
     *
     * @return The distance.
     */
    public fun distanceToPoint(point: Vector3): Double =
        sqrt(distanceSqToPoint(point))

    /**
     * Returns the squared distance of closest approach between this ray and [point].
     *
     * @return The squared distance.
     */
    public fun distanceSqToPoint(point: Vector3): Double {
        val vector = Vector3()
        val directionDistance = vector.subVectors(point, origin).dot(direction)

        // point behind the ray

        if (directionDistance < 0) {
            return origin.distanceToSquared(point)
        }

        vector.copy(origin).addScaledVector(direction, directionDistance)

        return vector.distanceToSquared(point)
    }

    /**
     * Returns the squared distance between this ray and the line segment `[v0, v1]`.
     *
     * When provided, [optionalPointOnRay] receives the point on this ray closest to
     * the segment, and [optionalPointOnSegment] receives the point on the segment
     * closest to this ray.
     *
     * @param v0 The start point of the line segment.
     * @param v1 The end point of the line segment.
     * @return The squared distance, never below `0`.
     */
    public fun distanceSqToSegment(
        v0: Vector3,
        v1: Vector3,
        optionalPointOnRay: Vector3? = null,
        optionalPointOnSegment: Vector3? = null,
    ): Double {
        // from https://github.com/pmjoniak/GeometricTools/blob/master/GTEngine/Include/Mathematics/GteDistRaySegment.h

        val segCenter = Vector3()
        val segDir = Vector3()
        val diff = Vector3()

        segCenter.copy(v0).add(v1).multiplyScalar(0.5)
        segDir.copy(v1).sub(v0).normalize()
        diff.copy(origin).sub(segCenter)

        val segExtent = v0.distanceTo(v1) * 0.5
        val a01 = -direction.dot(segDir)
        val b0 = diff.dot(direction)
        val b1 = -diff.dot(segDir)
        val c = diff.lengthSq()
        val det = abs(1 - a01 * a01)
        var s0: Double
        var s1: Double
        var sqrDist: Double
        val extDet: Double

        // three.js tests det > 0. For a parallel segment, rounding leaves det at up to about
        // 1e-15 instead of 0, and the division by it below then gives a point far away.
        if (det > 1e-14) {
            // The ray and segment are not parallel.

            s0 = a01 * b1 - b0
            s1 = a01 * b0 - b1
            extDet = segExtent * det

            if (s0 >= 0) {
                if (s1 >= -extDet) {
                    if (s1 <= extDet) {
                        // region 0
                        // Minimum at interior points of ray and segment.

                        val invDet = 1 / det
                        s0 *= invDet
                        s1 *= invDet
                        sqrDist = s0 * (s0 + a01 * s1 + 2 * b0) + s1 * (a01 * s0 + s1 + 2 * b1) + c
                    } else {
                        // region 1

                        s1 = segExtent
                        s0 = maxOf(0.0, -(a01 * s1 + b0))
                        sqrDist = -s0 * s0 + s1 * (s1 + 2 * b1) + c
                    }
                } else {
                    // region 5

                    s1 = -segExtent
                    s0 = maxOf(0.0, -(a01 * s1 + b0))
                    sqrDist = -s0 * s0 + s1 * (s1 + 2 * b1) + c
                }
            } else {
                if (s1 <= -extDet) {
                    // region 4

                    s0 = maxOf(0.0, -(-a01 * segExtent + b0))
                    s1 = if (s0 > 0) -segExtent else minOf(maxOf(-segExtent, -b1), segExtent)
                    sqrDist = -s0 * s0 + s1 * (s1 + 2 * b1) + c
                } else if (s1 <= extDet) {
                    // region 3

                    s0 = 0.0
                    s1 = minOf(maxOf(-segExtent, -b1), segExtent)
                    sqrDist = s1 * (s1 + 2 * b1) + c
                } else {
                    // region 2

                    s0 = maxOf(0.0, -(a01 * segExtent + b0))
                    s1 = if (s0 > 0) segExtent else minOf(maxOf(-segExtent, -b1), segExtent)
                    sqrDist = -s0 * s0 + s1 * (s1 + 2 * b1) + c
                }
            }
        } else {
            // Ray and segment are parallel.

            s1 = if (a01 > 0) -segExtent else segExtent
            s0 = maxOf(0.0, -(a01 * s1 + b0))
            sqrDist = -s0 * s0 + s1 * (s1 + 2 * b1) + c
        }

        if (optionalPointOnRay != null) {
            optionalPointOnRay.copy(origin).addScaledVector(direction, s0)
        }

        if (optionalPointOnSegment != null) {
            optionalPointOnSegment.copy(segCenter).addScaledVector(segDir, s1)
        }

        // Rounding can take the sum just below 0 when the two touch, and its square root
        // would then be NaN. three.js returns the negative number.
        return maxOf(0.0, sqrDist)
    }

    /**
     * Intersects this ray with [sphere], writing the intersection point into
     * [target]. An empty sphere is never hit.
     *
     * @return [target] on a hit, or `null` if there is no intersection.
     */
    public fun intersectSphere(sphere: Sphere, target: Vector3): Vector3? {
        // From three.js r186: squaring hides a negative radius.
        if (sphere.radius < 0) return null

        val vector = Vector3()
        vector.subVectors(sphere.center, origin)
        val tca = vector.dot(direction)
        val d2 = vector.dot(vector) - tca * tca
        val radius2 = sphere.radius * sphere.radius

        if (d2 > radius2) return null

        val thc = sqrt(radius2 - d2)

        // t0 = first intersect point - entrance on front of sphere
        val t0 = tca - thc

        // t1 = second intersect point - exit point on back of sphere
        val t1 = tca + thc

        // test to see if t1 is behind the ray - if so, return null
        if (t1 < 0) return null

        // t0 behind the ray means the origin is inside the sphere: return the exit point.
        if (t0 < 0) return at(t1, target)

        // else t0 is in front of the ray, so return the first collision point scaled by t0
        return at(t0, target)
    }

    /**
     * Returns `true` if this ray intersects [sphere].
     *
     * @return Whether this ray intersects with the given sphere or not.
     */
    public fun intersectsSphere(sphere: Sphere): Boolean {
        if (sphere.radius < 0) return false // an empty sphere never intersects

        return distanceSqToPoint(sphere.center) <= (sphere.radius * sphere.radius)
    }

    /**
     * Returns the distance from this ray's origin to [plane], or `null` if the ray
     * does not intersect the plane.
     *
     * @return The distance, or `null` if there is no intersection.
     */
    public fun distanceToPlane(plane: Plane): Double? {
        val denominator = plane.normal.dot(direction)

        if (denominator == 0.0) {
            // The ray is parallel. If its origin lies in the plane, the distance is 0.
            if (plane.distanceToPoint(origin) == 0.0) {
                return 0.0
            }

            // Parallel and off the plane: no intersection.

            return null
        }

        val t = -(origin.dot(plane.normal) + plane.constant) / denominator

        // Return if the ray never intersects the plane

        return if (t >= 0) t else null
    }

    /**
     * Intersects this ray with [plane], writing the intersection point into
     * [target].
     *
     * @return [target] on a hit, or `null` if there is no intersection.
     */
    public fun intersectPlane(plane: Plane, target: Vector3): Vector3? {
        val t = distanceToPlane(plane)

        if (t == null) {
            return null
        }

        return at(t, target)
    }

    /**
     * Returns `true` if this ray intersects [plane].
     *
     * @return Whether this ray intersects with the given plane or not.
     */
    public fun intersectsPlane(plane: Plane): Boolean {
        // check if the ray lies on the plane first

        val distToPoint = plane.distanceToPoint(origin)

        if (distToPoint == 0.0) {
            return true
        }

        val denominator = plane.normal.dot(direction)

        if (denominator * distToPoint < 0) {
            return true
        }

        // ray origin is behind the plane (and is pointing behind it)

        return false
    }

    /**
     * Intersects this ray with the bounding box [box], writing the intersection
     * point into [target].
     *
     * @return [target] on a hit, or `null` if there is no intersection.
     */
    public fun intersectBox(box: Box3, target: Vector3): Vector3? {
        var tMin: Double
        var tMax: Double
        val tymin: Double
        val tymax: Double
        val tzmin: Double
        val tzmax: Double

        val invdirx = 1 / direction.x
        val invdiry = 1 / direction.y
        val invdirz = 1 / direction.z

        val origin = this.origin

        if (invdirx >= 0) {
            tMin = (box.min.x - origin.x) * invdirx
            tMax = (box.max.x - origin.x) * invdirx
        } else {
            tMin = (box.max.x - origin.x) * invdirx
            tMax = (box.min.x - origin.x) * invdirx
        }

        if (invdiry >= 0) {
            tymin = (box.min.y - origin.y) * invdiry
            tymax = (box.max.y - origin.y) * invdiry
        } else {
            tymin = (box.max.y - origin.y) * invdiry
            tymax = (box.min.y - origin.y) * invdiry
        }

        if ((tMin > tymax) || (tymin > tMax)) return null

        if (tymin > tMin || tMin.isNaN()) tMin = tymin

        if (tymax < tMax || tMax.isNaN()) tMax = tymax

        if (invdirz >= 0) {
            tzmin = (box.min.z - origin.z) * invdirz
            tzmax = (box.max.z - origin.z) * invdirz
        } else {
            tzmin = (box.max.z - origin.z) * invdirz
            tzmax = (box.min.z - origin.z) * invdirz
        }

        if ((tMin > tzmax) || (tzmin > tMax)) return null

        if (tzmin > tMin || tMin.isNaN()) tMin = tzmin

        if (tzmax < tMax || tMax.isNaN()) tMax = tzmax

        // return point closest to the ray (positive side)

        if (tMax < 0) return null

        return at(if (tMin >= 0) tMin else tMax, target)
    }

    /**
     * Returns `true` if this ray intersects [box].
     *
     * @return Whether this ray intersects with the given box or not.
     */
    public fun intersectsBox(box: Box3): Boolean {
        val vector = Vector3()
        return intersectBox(box, vector) != null
    }

    /**
     * Intersects this ray with the triangle `(a, b, c)`, writing the intersection
     * point into [target].
     *
     * No ray passes between two triangles that meet at an edge, or through a closed
     * surface at a corner. A ray that only grazes an outer edge can still miss.
     *
     * A zero [direction] and a triangle with two equal corners give no hit. When the
     * three corners are on one line, or the ray lies in the triangle's plane, the result
     * can be `null` or a point, and that point can be off the triangle. `NaN` in the
     * input can give a hit at `NaN`.
     *
     * @param backfaceCulling if `true`, backfacing triangles are not intersected.
     * @param a The first vertex of the triangle.
     * @param b The second vertex of the triangle.
     * @param c The third vertex of the triangle.
     * @return [target] on a hit, or `null` if there is no intersection.
     */
    public fun intersectTriangle(
        a: Vector3,
        b: Vector3,
        c: Vector3,
        backfaceCulling: Boolean,
        target: Vector3,
    ): Vector3? {
        // This is the algorithm of three.js r188. The one in r184 could let a ray pass
        // between two triangles that share an edge.

        // Watertight ray/triangle intersection. Reference: Woop, Benthin, Wald,
        // "Watertight Ray/Triangle Intersection", JCGT vol. 2 no. 1 (2013), Appendix A.
        // https://jcgt.org/published/0002/01/05/

        val origin = this.origin
        val direction = this.direction

        val dx = direction.x
        val dy = direction.y
        val dz = direction.z

        // triangle vertices relative to the ray origin

        val aox = a.x - origin.x; val aoy = a.y - origin.y; val aoz = a.z - origin.z
        val box = b.x - origin.x; val boy = b.y - origin.y; val boz = b.z - origin.z
        val cox = c.x - origin.x; val coy = c.y - origin.y; val coz = c.z - origin.z

        // Use the dimension where the ray direction is maximal as the projection
        // axis (kz) and read every component already permuted into (kx, ky, kz).
        // kx and ky are swapped when the direction's kz component is negative, to
        // preserve the winding order of triangles.

        val adx = abs(dx); val ady = abs(dy); val adz = abs(dz)

        val dkx: Double; val dky: Double; val dkz: Double
        val akx: Double; val aky: Double; val akz: Double
        val bkx: Double; val bky: Double; val bkz: Double
        val ckx: Double; val cky: Double; val ckz: Double

        if (adx >= ady && adx >= adz) {
            dkz = dx; akz = aox; bkz = box; ckz = cox

            if (dx >= 0) {
                dkx = dy; dky = dz
                akx = aoy; aky = aoz; bkx = boy; bky = boz; ckx = coy; cky = coz
            } else {
                dkx = dz; dky = dy
                akx = aoz; aky = aoy; bkx = boz; bky = boy; ckx = coz; cky = coy
            }
        } else if (ady >= adz) {
            dkz = dy; akz = aoy; bkz = boy; ckz = coy

            if (dy >= 0) {
                dkx = dz; dky = dx
                akx = aoz; aky = aox; bkx = boz; bky = box; ckx = coz; cky = cox
            } else {
                dkx = dx; dky = dz
                akx = aox; aky = aoz; bkx = box; bky = boz; ckx = cox; cky = coz
            }
        } else {
            dkz = dz; akz = aoz; bkz = boz; ckz = coz

            if (dz >= 0) {
                dkx = dx; dky = dy
                akx = aox; aky = aoy; bkx = box; bky = boy; ckx = cox; cky = coy
            } else {
                dkx = dy; dky = dx
                akx = aoy; aky = aox; bkx = boy; bky = box; ckx = coy; cky = cox
            }
        }

        // a zero direction has no maximal axis and cannot intersect

        if (dkz == 0.0) return null

        // shear constants that align the ray with the +kz axis

        val sx = dkx / dkz; val sy = dky / dkz; val sz = 1 / dkz

        // sheared and scaled vertices

        val ax = akx - sx * akz; val ay = aky - sy * akz
        val bx = bkx - sx * bkz; val by = bky - sy * bkz
        val cx = ckx - sx * ckz; val cy = cky - sy * ckz

        // scaled barycentric coordinates (signed edge functions); the shear makes a
        // shared edge evaluate identically for both adjacent triangles, so the ray
        // can never fall between them

        val u = cx * by - cy * bx
        val v = ax * cy - ay * cx
        val w = bx * ay - by * ax

        if (backfaceCulling) {
            if (u < 0 || v < 0 || w < 0) return null
        } else {
            if ((u < 0 || v < 0 || w < 0) && (u > 0 || v > 0 || w > 0)) return null
        }

        val det = u + v + w

        // ray is co-planar with the triangle

        if (det == 0.0) return null

        // scaled hit distance; t = tScaled / det must lie in front of the origin

        val tScaled = sz * (u * akz + v * bkz + w * ckz)

        if (if (det > 0) tScaled < 0 else tScaled > 0) return null

        return at(tScaled / det, target)
    }

    /**
     * Transforms this ray by the 4x4 matrix [matrix4].
     *
     * @return A reference to this ray.
     */
    public fun applyMatrix4(matrix4: Matrix4): Ray {
        origin.applyMatrix4(matrix4)
        direction.transformDirection(matrix4)

        return this
    }

    /**
     * Returns a new ray with copied values from this instance.
     *
     * @return A clone of this instance.
     */
    public fun clone(): Ray = Ray().copy(this)

    /**
     * Structural equality: `true` when [other] is a [Ray] with equal origin and
     * direction.
     */
    override fun equals(other: Any?): Boolean =
        other is Ray && other.origin == origin && other.direction == direction

    override fun hashCode(): Int = 31 * origin.hashCode() + direction.hashCode()

    override fun toString(): String = "Ray(origin=$origin, direction=$direction)"
}
