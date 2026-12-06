package com.elementos.juego

import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Cuerpo rigido esferico: rocas, escombros, troncos. Rueda, rebota, flota o se hunde en el agua. */
class Body(var model: ModelInstance?, var radius: Float, var mass: Float) {
    val pos = Vector3()
    val vel = Vector3()
    val rot = Quaternion()
    val ang = Vector3()
    var scale = 1f
    var stretch = Vector3(1f, 1f, 1f)
    var restitution = 0.35f
    var friction = 0.7f
    var buoyancy = 0.5f
    var life = 30f
    var sleeping = false
    var sleepT = 0f
    var removed = false
    var hot = 0f
    var onGround = false
    var wasInWater = false
    var onImpact: ((Body, Float, Vector3) -> Unit)? = null
    var tag = 0

    fun wake() { sleeping = false; sleepT = 0f }
    fun speed() = vel.len()
}

interface PhysicsEvents {
    fun splash(x: Float, z: Float, strength: Float)
    fun impactDust(x: Float, y: Float, z: Float, strength: Float)
}

class Physics(private val terrain: Terrain, private val events: PhysicsEvents) {
    val bodies = ArrayList<Body>()
    private val tmpN = Vector3()
    private val tmpV = Vector3()
    private val tmpQ = Quaternion()
    private val tmpS = Vector3()
    private val tmpD = Vector3()
    companion object { const val GRAVITY = 24f; const val MAX = 90 }

    fun add(b: Body): Body {
        bodies += b
        if (bodies.size > MAX) {
            val o = bodies.removeAt(0)
            o.removed = true
        }
        return b
    }

    /** Empuja los cuerpos cercanos en una direccion (olas, rafagas). */
    fun pushDir(x: Float, z: Float, radius: Float, dx: Float, dz: Float, strength: Float, up: Float = 0.2f) {
        for (b in bodies) {
            val ex = b.pos.x - x; val ez = b.pos.z - z
            val d2 = ex * ex + ez * ez
            if (d2 > radius * radius) continue
            b.wake()
            val f = (1f - sqrt(d2) / radius) * strength / max(b.mass, 0.2f)
            b.vel.add(dx * f, up * f, dz * f)
        }
    }

    fun wakeAround(x: Float, z: Float, r: Float) {
        for (b in bodies) if (b.sleeping) {
            val dx = b.pos.x - x; val dz = b.pos.z - z
            if (dx * dx + dz * dz < r * r) b.wake()
        }
    }

    fun push(x: Float, y: Float, z: Float, radius: Float, strength: Float, up: Float = 0.3f) {
        for (b in bodies) {
            tmpD.set(b.pos.x - x, b.pos.y - y, b.pos.z - z)
            val d = tmpD.len()
            if (d > radius) continue
            b.wake()
            val f = (1f - d / radius) * strength / max(b.mass, 0.2f)
            tmpD.nor().add(0f, up, 0f).nor().scl(f)
            b.vel.add(tmpD)
        }
    }

    fun step(dt: Float) {
        val sub = if (dt > 0.02f) 2 else 1
        val h = dt / sub
        repeat(sub) { integrate(h) }
        // colisiones entre cuerpos
        val n = bodies.size
        for (i in 0 until n) {
            val a = bodies[i]
            for (j in i + 1 until n) {
                val b = bodies[j]
                if (a.sleeping && b.sleeping) continue
                tmpD.set(a.pos).sub(b.pos)
                val rr = a.radius * a.scale + b.radius * b.scale
                val d2 = tmpD.len2()
                if (d2 >= rr * rr || d2 < 1e-6f) continue
                val d = sqrt(d2)
                tmpD.scl(1f / d)
                val pen = rr - d
                val ia = 1f / a.mass; val ib = 1f / b.mass
                a.pos.mulAdd(tmpD, pen * ia / (ia + ib))
                b.pos.mulAdd(tmpD, -pen * ib / (ia + ib))
                tmpV.set(a.vel).sub(b.vel)
                val vn = tmpV.dot(tmpD)
                if (vn < 0f) {
                    val e = min(a.restitution, b.restitution)
                    val jn = -(1f + e) * vn / (ia + ib)
                    a.vel.mulAdd(tmpD, jn * ia)
                    b.vel.mulAdd(tmpD, -jn * ib)
                    a.wake(); b.wake()
                    if (-vn > 3f) events.impactDust((a.pos.x + b.pos.x) / 2f, (a.pos.y + b.pos.y) / 2f, (a.pos.z + b.pos.z) / 2f, -vn)
                }
            }
        }
        val it = bodies.iterator()
        while (it.hasNext()) {
            val b = it.next()
            if (b.removed) it.remove()
        }
    }

    private fun integrate(dt: Float) {
        var bi = 0
        while (bi < bodies.size) {
            val b = bodies[bi++]
            if (b.removed) continue
            b.life -= dt
            if (b.life < 0f) {
                b.scale -= dt * 1.2f
                if (b.scale <= 0.05f) { b.removed = true; continue }
            }
            if (b.sleeping) { updateModel(b); continue }
            val r = b.radius * b.scale
            b.vel.y -= GRAVITY * dt
            // Agua: flotacion y arrastre
            val bottom = b.pos.y - r
            val sub = ((WorldGen.WATER - bottom) / (2f * r)).coerceIn(0f, 1f)
            val ground0 = terrain.heightAt(b.pos.x, b.pos.z)
            val overWater = ground0 < WorldGen.WATER
            if (sub > 0f && overWater) {
                b.vel.y += GRAVITY * b.buoyancy * sub * 1.6f * dt
                val drag = 1f / (1f + 3.2f * sub * dt)
                b.vel.scl(drag)
                b.ang.scl(drag)
                if (!b.wasInWater && b.vel.y < -2f) events.splash(b.pos.x, b.pos.z, min(-b.vel.y / 10f, 1.5f) * min(r, 1.5f))
                b.wasInWater = true
            } else b.wasInWater = false

            b.pos.mulAdd(b.vel, dt)

            // Terreno
            val g = terrain.heightAt(b.pos.x, b.pos.z)
            b.onGround = false
            if (b.pos.y - r < g) {
                terrain.normalAt(b.pos.x, b.pos.z, tmpN)
                val depth = g - (b.pos.y - r)
                b.pos.y += depth
                b.pos.x += tmpN.x * depth * 0.5f; b.pos.z += tmpN.z * depth * 0.5f
                val vn = b.vel.dot(tmpN)
                if (vn < 0f) {
                    val impact = -vn
                    b.vel.mulAdd(tmpN, -vn * (1f + b.restitution))
                    if (impact > 3f) {
                        events.impactDust(b.pos.x, g, b.pos.z, impact)
                        b.onImpact?.invoke(b, impact, tmpN)
                    }
                    if (impact < 1.5f) b.vel.mulAdd(tmpN, -b.vel.dot(tmpN))
                }
                // friccion y rodadura
                tmpV.set(b.vel).mulAdd(tmpN, -b.vel.dot(tmpN))
                val k = 1f / (1f + b.friction * 3f * dt)
                b.vel.mulAdd(tmpV, k - 1f)
                // eje de giro = n x v
                tmpD.set(tmpN).crs(tmpV).scl(1f / max(r, 0.05f))
                b.ang.lerp(tmpD, min(1f, 6f * dt))
                b.onGround = true
            }

            // Arboles y rocas del mundo
            terrain.forColliders(b.pos.x, b.pos.z, r) { c ->
                val top = terrain.heightAt(c.x, c.z) + c.h
                if (b.pos.y - r < top) {
                    tmpD.set(b.pos.x - c.x, 0f, b.pos.z - c.z)
                    val d = tmpD.len()
                    val rr = c.r + r
                    if (d < rr && d > 1e-4f) {
                        tmpD.scl(1f / d)
                        b.pos.x = c.x + tmpD.x * rr; b.pos.z = c.z + tmpD.z * rr
                        val vn = b.vel.x * tmpD.x + b.vel.z * tmpD.z
                        if (vn < 0f) {
                            b.vel.x -= tmpD.x * vn * (1.3f); b.vel.z -= tmpD.z * vn * 1.3f
                            if (-vn > 4f) events.impactDust(b.pos.x, b.pos.y, b.pos.z, -vn * 0.6f)
                        }
                        b.wake()
                    }
                }
            }

            if (b.onGround && b.vel.len2() < 0.25f && b.ang.len2() < 0.4f) {
                b.sleepT += dt
                if (b.sleepT > 0.8f) { b.sleeping = true; b.vel.setZero(); b.ang.setZero() }
            } else b.sleepT = 0f

            // Rotacion
            val w = b.ang.len()
            if (w > 1e-3f) {
                tmpQ.setFromAxisRad(tmpV.set(b.ang).scl(1f / w), w * dt)
                b.rot.mulLeft(tmpQ).nor()
            }
            updateModel(b)
        }
    }

    private fun updateModel(b: Body) {
        val m = b.model ?: return
        m.transform.set(b.pos, b.rot, tmpS.set(b.scale * b.stretch.x, b.scale * b.stretch.y, b.scale * b.stretch.z))
    }
}
