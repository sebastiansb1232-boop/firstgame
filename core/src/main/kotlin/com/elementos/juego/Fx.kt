package com.elementos.juego

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3

/** Recetas de particulas para cada elemento. */
class Fx(val p: Particles) {
    private val v = Vector3()

    companion object {
        val FIRE0 = Color(1f, 0.85f, 0.35f, 1f)
        val FIRE1 = Color(0.9f, 0.12f, 0.0f, 0f)
        val EMBER0 = Color(1f, 0.6f, 0.2f, 1f)
        val EMBER1 = Color(1f, 0.2f, 0f, 0f)
        val SMOKE0 = Color(0.22f, 0.21f, 0.2f, 0.45f)
        val SMOKE1 = Color(0.45f, 0.45f, 0.45f, 0f)
        val AIR0 = Color(0.92f, 0.97f, 1f, 0.38f)
        val AIR1 = Color(0.75f, 0.88f, 1f, 0f)
        val DUST0 = Color(0.52f, 0.43f, 0.31f, 0.75f)
        val DUST1 = Color(0.62f, 0.55f, 0.43f, 0f)
        val DEBRIS0 = Color(0.30f, 0.25f, 0.2f, 1f)
        val DEBRIS1 = Color(0.35f, 0.3f, 0.25f, 0.6f)
        val WATER0 = Color(0.65f, 0.88f, 1f, 0.9f)
        val WATER1 = Color(0.15f, 0.45f, 0.85f, 0f)
        val FOAM0 = Color(0.95f, 0.98f, 1f, 0.9f)
        val FOAM1 = Color(0.8f, 0.9f, 1f, 0f)
        val STEAM0 = Color(0.9f, 0.9f, 0.92f, 0.5f)
        val STEAM1 = Color(1f, 1f, 1f, 0f)
    }

    fun fire(x: Float, y: Float, z: Float, n: Int = 4, spread: Float = 0.3f, up: Float = 2.5f, size: Float = 1f) {
        repeat(n) {
            v.randomInSphere(spread)
            p.emit(x + v.x, y + v.y, z + v.z, v.x * 2f, up + rnd(0f, 1.5f), v.z * 2f,
                rnd(0.35f, 0.7f), 0.9f * size, 0.2f * size, FIRE0, FIRE1, -1.5f, 1f)
        }
        if (MathUtils.random() < 0.25f) smoke(x, y + 0.5f, z, size)
    }

    fun smoke(x: Float, y: Float, z: Float, size: Float = 1f) {
        p.emit(x, y, z, rnd(-0.5f, 0.5f), rnd(1f, 2f), rnd(-0.5f, 0.5f), rnd(1f, 1.8f),
            0.8f * size, 2.5f * size, SMOKE0, SMOKE1, -0.3f, 0.5f, additive = false)
    }

    fun explosion(c: Vector3, scale: Float = 1f) {
        repeat((45 * scale).toInt()) {
            v.randomInSphere(9f * scale)
            p.emit(c.x, c.y, c.z, v.x, v.y + 2f, v.z, rnd(0.3f, 0.7f), 1.6f * scale, 0.3f, FIRE0, FIRE1, 2f, 3f)
        }
        repeat((20 * scale).toInt()) {
            v.randomInSphere(14f * scale)
            p.emit(c.x, c.y, c.z, v.x, v.y + 5f, v.z, rnd(0.5f, 1.1f), 0.25f, 0.1f, EMBER0, EMBER1, 12f, 0.5f)
        }
        repeat((10 * scale).toInt()) { smoke(c.x + rnd(-1f, 1f), c.y, c.z + rnd(-1f, 1f), 1.5f * scale) }
    }

    fun air(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, size: Float = 1f, life: Float = 0.6f) {
        p.emit(x, y, z, vx, vy, vz, life * rnd(0.7f, 1.2f), 0.6f * size, 1.8f * size, AIR0, AIR1, 0f, 1.5f, additive = false)
    }

    fun airBurst(c: Vector3, scale: Float = 1f) {
        repeat((40 * scale).toInt()) {
            v.randomInSphere(1f).nor().scl(rnd(6f, 12f) * scale)
            air(c.x, c.y, c.z, v.x, v.y * 0.5f, v.z, 1.2f * scale, 0.5f)
        }
    }

    fun dust(x: Float, y: Float, z: Float, n: Int = 6, size: Float = 1f) {
        repeat(n) {
            p.emit(x + rnd(-0.6f, 0.6f), y + rnd(0f, 0.4f), z + rnd(-0.6f, 0.6f),
                rnd(-2f, 2f), rnd(0.5f, 2.5f), rnd(-2f, 2f), rnd(0.8f, 1.5f),
                1.2f * size, 3.2f * size, DUST0, DUST1, -0.2f, 1.2f, additive = false)
        }
    }

    fun debris(c: Vector3, n: Int = 12, force: Float = 7f) {
        repeat(n) {
            v.randomInSphere(force)
            p.emit(c.x, c.y, c.z, v.x, kotlin.math.abs(v.y) + 4f, v.z, rnd(0.7f, 1.3f), 0.35f, 0.3f,
                DEBRIS0, DEBRIS1, 18f, 0.2f, additive = false)
        }
    }

    fun water(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, size: Float = 1f, grav: Float = 9f) {
        p.emit(x, y, z, vx, vy, vz, rnd(0.45f, 0.9f), 0.7f * size, 0.25f * size, WATER0, WATER1, grav, 0.3f, additive = false)
        if (MathUtils.random() < 0.3f)
            p.emit(x, y, z, vx * 0.8f, vy * 0.8f, vz * 0.8f, rnd(0.3f, 0.6f), 0.5f * size, 0.1f, FOAM0, FOAM1, grav, 0.3f)
    }

    fun splash(c: Vector3, scale: Float = 1f) {
        repeat((40 * scale).toInt()) {
            val a = rnd(0f, MathUtils.PI2)
            val sp = rnd(2f, 7f) * scale
            water(c.x, c.y, c.z, MathUtils.cos(a) * sp, rnd(4f, 10f) * scale, MathUtils.sin(a) * sp, 1.2f * scale, 14f)
        }
    }

    fun steam(c: Vector3, n: Int = 10) {
        repeat(n) {
            p.emit(c.x + rnd(-1f, 1f), c.y, c.z + rnd(-1f, 1f), rnd(-0.6f, 0.6f), rnd(1.5f, 3f), rnd(-0.6f, 0.6f),
                rnd(1f, 2f), 1f, 3.5f, STEAM0, STEAM1, -0.3f, 0.4f, additive = false)
        }
    }

    fun sparkle(c: Vector3, color: Color, n: Int = 30, force: Float = 8f) {
        val end = Color(color).also { it.a = 0f }
        repeat(n) {
            v.randomInSphere(force)
            p.emit(c.x, c.y, c.z, v.x, v.y + 3f, v.z, rnd(0.5f, 1f), 0.5f, 0.1f, color, end, 9f, 0.5f)
        }
    }

    /** Brillo en las manos mientras se "carga" un ataque. */
    fun handGlow(e: Element, h: Vector3, power: Float) {
        val s = 0.4f + power * 0.5f
        when (e) {
            Element.FUEGO -> p.emit(h.x, h.y, h.z, rnd(-0.3f, 0.3f), rnd(0.8f, 1.8f), rnd(-0.3f, 0.3f),
                rnd(0.25f, 0.45f), 0.55f * s * 2f, 0.1f, FIRE0, FIRE1, -1f)
            Element.AIRE -> {
                val a = rnd(0f, MathUtils.PI2)
                p.emit(h.x + MathUtils.cos(a) * 0.4f, h.y, h.z + MathUtils.sin(a) * 0.4f,
                    -MathUtils.sin(a) * 2f, 0.5f, MathUtils.cos(a) * 2f, 0.4f, 0.4f * s * 2f, 0.9f * s, AIR0, AIR1)
            }
            Element.TIERRA -> {
                if (MathUtils.random() < 0.5f)
                    p.emit(h.x + rnd(-0.3f, 0.3f), h.y - 0.2f, h.z + rnd(-0.3f, 0.3f), 0f, rnd(0.5f, 1.2f), 0f,
                        0.5f, 0.22f, 0.15f, DEBRIS0, DEBRIS1, -0.5f, 0f, additive = false)
                else p.emit(h.x, h.y, h.z, rnd(-0.3f, 0.3f), 0.4f, rnd(-0.3f, 0.3f), 0.6f, 0.5f * s, 1f * s,
                    DUST0, DUST1, 0f, 1f, additive = false)
            }
            Element.AGUA -> {
                val a = rnd(0f, MathUtils.PI2)
                p.emit(h.x + MathUtils.cos(a) * 0.35f, h.y + rnd(-0.1f, 0.2f), h.z + MathUtils.sin(a) * 0.35f,
                    -MathUtils.sin(a) * 1.5f, 0.3f, MathUtils.cos(a) * 1.5f, 0.45f, 0.4f * s * 1.5f, 0.15f,
                    WATER0, WATER1, 0f, 0f, additive = false)
            }
        }
    }

    /** Estela que deja un proyectil o un impulso. */
    fun trail(e: Element, c: Vector3, size: Float = 1f) {
        when (e) {
            Element.FUEGO -> fire(c.x, c.y, c.z, 4, 0.25f * size, 0.8f, 1.2f * size)
            Element.AIRE -> repeat(3) {
                v.randomInSphere(0.4f * size)
                air(c.x + v.x, c.y + v.y, c.z + v.z, v.x * 3f, v.y * 3f, v.z * 3f, 0.7f * size, 0.35f)
            }
            Element.TIERRA -> if (MathUtils.random() < 0.6f) dust(c.x, c.y - 0.3f, c.z, 1, 0.6f * size)
            Element.AGUA -> repeat(4) {
                v.randomInSphere(0.35f * size)
                water(c.x + v.x, c.y + v.y, c.z + v.z, v.x, v.y, v.z, 1.1f * size, 2f)
            }
        }
    }

    fun burst(e: Element, c: Vector3, scale: Float = 1f) {
        when (e) {
            Element.FUEGO -> explosion(c, scale)
            Element.AIRE -> airBurst(c, scale)
            Element.TIERRA -> { dust(c.x, c.y, c.z, (14 * scale).toInt(), 1.4f * scale); debris(c, (16 * scale).toInt()) }
            Element.AGUA -> splash(c, scale)
        }
    }
}
