package com.elementos.juego

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs

/** Recetas de particulas realistas por elemento: capas de nucleo, llama, chispas y humo. */
class Fx(val p: Particles) {
    private val v = Vector3()

    companion object {
        val CORE0 = Color(1f, 0.95f, 0.75f, 0.95f)
        val CORE1 = Color(1f, 0.7f, 0.25f, 0f)
        val FIRE0 = Color(1f, 0.62f, 0.18f, 0.9f)
        val FIRE1 = Color(0.85f, 0.10f, 0.0f, 0f)
        val EMBER0 = Color(1f, 0.75f, 0.3f, 1f)
        val EMBER1 = Color(1f, 0.25f, 0f, 0f)
        val SMOKE0 = Color(0.16f, 0.15f, 0.15f, 0.55f)
        val SMOKE1 = Color(0.42f, 0.42f, 0.42f, 0f)
        val GREY0 = Color(0.75f, 0.75f, 0.78f, 0.5f)
        val GREY1 = Color(0.9f, 0.9f, 0.92f, 0f)
        val AIR0 = Color(0.95f, 0.98f, 1f, 0.55f)
        val AIR1 = Color(0.8f, 0.9f, 1f, 0f)
        val DUST0 = Color(0.50f, 0.42f, 0.31f, 0.7f)
        val DUST1 = Color(0.62f, 0.55f, 0.43f, 0f)
        val DEBRIS0 = Color(0.26f, 0.21f, 0.16f, 1f)
        val DEBRIS1 = Color(0.30f, 0.25f, 0.2f, 0.7f)
        val LEAF0 = Color(0.35f, 0.5f, 0.15f, 1f)
        val LEAF1 = Color(0.45f, 0.35f, 0.1f, 0f)
        val WATER0 = Color(0.72f, 0.90f, 1f, 0.85f)
        val WATER1 = Color(0.25f, 0.55f, 0.95f, 0f)
        val MIST0 = Color(0.85f, 0.93f, 1f, 0.35f)
        val MIST1 = Color(0.9f, 0.96f, 1f, 0f)
        val FOAM0 = Color(0.97f, 0.99f, 1f, 0.9f)
        val FOAM1 = Color(0.85f, 0.93f, 1f, 0f)
        val STEAM0 = Color(0.92f, 0.92f, 0.94f, 0.5f)
        val STEAM1 = Color(1f, 1f, 1f, 0f)
        val FLASH0 = Color(1f, 0.9f, 0.6f, 0.9f)
        val FLASH1 = Color(1f, 0.5f, 0.1f, 0f)
        val GLOW0 = Color(0.8f, 0.6f, 1f, 0.9f)
        val GLOW1 = Color(0.5f, 0.3f, 1f, 0f)
    }

    // ------------------------------------------------------------ fuego

    /** Una lengua de fuego con nucleo brillante, llama y de vez en cuando chispas y humo. */
    fun fire(x: Float, y: Float, z: Float, n: Int = 3, spread: Float = 0.3f, up: Float = 2.5f, size: Float = 1f) {
        repeat(n) {
            v.randomInSphere(spread)
            p.emit(x + v.x, y + v.y * 0.5f, z + v.z, v.x * 1.5f, up * rnd(0.7f, 1.3f), v.z * 1.5f,
                rnd(0.45f, 0.85f), 1.1f * size, 0.25f * size, FIRE0, FIRE1, -1.2f, 1.2f,
                tile = Particles.FLAME, rot = rnd(-0.25f, 0.25f), rotVel = rnd(-0.6f, 0.6f))
            if (MathUtils.random() < 0.6f)
                p.emit(x + v.x * 0.5f, y, z + v.z * 0.5f, v.x, up * 0.6f, v.z, rnd(0.25f, 0.45f), 0.6f * size, 0.1f, CORE0, CORE1, -0.8f, 1.5f,
                    tile = Particles.FLAME)
        }
        if (MathUtils.random() < 0.18f * n) ember(x, y + 0.4f, z, 1, 2.5f)
        if (MathUtils.random() < 0.2f) smoke(x, y + 0.8f * size, z, size)
    }

    fun smoke(x: Float, y: Float, z: Float, size: Float = 1f) {
        p.emit(x, y, z, rnd(-0.5f, 0.5f), rnd(1.2f, 2.4f), rnd(-0.5f, 0.5f), rnd(1.4f, 2.4f),
            0.9f * size, 3.2f * size, SMOKE0, SMOKE1, -0.4f, 0.5f, additive = false,
            tile = Particles.PUFF, rot = rnd(0f, 6.28f), rotVel = rnd(-0.5f, 0.5f))
    }

    fun ember(x: Float, y: Float, z: Float, n: Int = 4, force: Float = 4f) {
        repeat(n) {
            v.randomInSphere(force)
            p.emit(x, y, z, v.x, abs(v.y) + 1.5f, v.z, rnd(0.7f, 1.6f), 0.16f, 0.06f, EMBER0, EMBER1, 3f, 0.8f,
                tile = Particles.SPARK, aspect = 2.2f, align = true)
        }
    }

    fun explosion(c: Vector3, scale: Float = 1f) {
        // destello
        p.emit(c.x, c.y + 0.5f, c.z, 0f, 0f, 0f, 0.22f, 2f * scale, 9f * scale, FLASH0, FLASH1, tile = Particles.PUFF)
        // bola de fuego
        repeat((26 * scale).toInt()) {
            v.randomInSphere(7f * scale)
            p.emit(c.x, c.y + 0.4f, c.z, v.x, v.y + 3f, v.z, rnd(0.4f, 0.9f), 1.8f * scale, 0.5f * scale, FIRE0, FIRE1, -2f, 2.6f,
                tile = Particles.FLAME, rot = rnd(-0.4f, 0.4f), rotVel = rnd(-1f, 1f))
        }
        repeat((18 * scale).toInt()) {
            v.randomInSphere(9f * scale)
            p.emit(c.x, c.y + 0.3f, c.z, v.x, v.y + 2f, v.z, rnd(0.3f, 0.6f), 1.4f * scale, 0.3f * scale, CORE0, CORE1, -1f, 3f, tile = Particles.PUFF)
        }
        // chispas con estela
        repeat((34 * scale).toInt()) {
            v.randomInSphere(1f).nor().scl(rnd(8f, 19f) * scale)
            p.emit(c.x, c.y + 0.4f, c.z, v.x, abs(v.y) + 3f, v.z, rnd(0.5f, 1.2f), 0.22f, 0.08f, EMBER0, EMBER1, 12f, 0.6f,
                tile = Particles.SPARK, aspect = 3.5f, align = true)
        }
        // onda de polvo y columna de humo
        repeat((14 * scale).toInt()) {
            val a = rnd(0f, MathUtils.PI2); val sp = rnd(7f, 12f) * scale
            p.emit(c.x, c.y + 0.2f, c.z, MathUtils.cos(a) * sp, rnd(0f, 1.2f), MathUtils.sin(a) * sp, rnd(0.8f, 1.5f),
                1.6f * scale, 4.5f * scale, DUST0, DUST1, 0f, 3.2f, additive = false, tile = Particles.PUFF, rot = rnd(0f, 6f))
        }
        repeat((12 * scale).toInt()) { smoke(c.x + rnd(-1.2f, 1.2f), c.y + rnd(0.5f, 2.5f), c.z + rnd(-1.2f, 1.2f), 1.9f * scale) }
    }

    /** Resplandor suave en un punto (para brazas, impactos, manos). */
    fun glow(x: Float, y: Float, z: Float, size: Float, c0: Color, c1: Color, life: Float = 0.25f) {
        p.emit(x, y, z, 0f, 0f, 0f, life, size, size * 0.4f, c0, c1, tile = Particles.PUFF)
    }

    // ------------------------------------------------------------ aire

    fun air(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, size: Float = 1f, life: Float = 0.6f) {
        p.emit(x, y, z, vx, vy, vz, life * rnd(0.7f, 1.2f), 1.2f * size, 2.2f * size, AIR0, AIR1, 0f, 1.2f, additive = false,
            tile = Particles.WISP, aspect = 2.6f, align = true)
        if (MathUtils.random() < 0.3f)
            p.emit(x, y, z, vx * 0.4f, vy * 0.4f, vz * 0.4f, life * 1.2f, 0.7f * size, 2.2f * size, MIST0, MIST1, 0f, 1f, additive = false,
                tile = Particles.PUFF, rot = rnd(0f, 6f))
    }

    fun airBurst(c: Vector3, scale: Float = 1f) {
        repeat((34 * scale).toInt()) {
            v.randomInSphere(1f).nor().scl(rnd(6f, 13f) * scale)
            air(c.x, c.y, c.z, v.x, v.y * 0.5f, v.z, 1.2f * scale, 0.5f)
        }
        dust(c.x, c.y - 0.2f, c.z, (6 * scale).toInt(), 1.2f * scale)
        leaves(c, (10 * scale).toInt())
    }

    fun leaves(c: Vector3, n: Int) {
        repeat(n) {
            v.randomInSphere(5f)
            p.emit(c.x, c.y, c.z, v.x * 1.5f, abs(v.y) + 2.5f, v.z * 1.5f, rnd(1.2f, 2.2f), 0.2f, 0.17f, LEAF0, LEAF1, 3f, 0.8f, additive = false,
                tile = Particles.SPARK, rot = rnd(0f, 6f), rotVel = rnd(-8f, 8f), aspect = 1.6f)
        }
    }

    // ------------------------------------------------------------ tierra

    fun dust(x: Float, y: Float, z: Float, n: Int = 6, size: Float = 1f) {
        repeat(n) {
            p.emit(x + rnd(-0.6f, 0.6f), y + rnd(0f, 0.4f), z + rnd(-0.6f, 0.6f),
                rnd(-2f, 2f), rnd(0.5f, 2.6f), rnd(-2f, 2f), rnd(0.9f, 1.7f),
                1.2f * size, 3.4f * size, DUST0, DUST1, -0.2f, 1.2f, additive = false,
                tile = Particles.PUFF, rot = rnd(0f, 6f), rotVel = rnd(-0.4f, 0.4f))
        }
    }

    fun debris(c: Vector3, n: Int = 12, force: Float = 7f) {
        repeat(n) {
            v.randomInSphere(force)
            p.emit(c.x, c.y, c.z, v.x, abs(v.y) + 4f, v.z, rnd(0.7f, 1.3f), 0.32f, 0.28f,
                DEBRIS0, DEBRIS1, 18f, 0.2f, additive = false, tile = Particles.SPARK, rot = rnd(0f, 6f), rotVel = rnd(-10f, 10f))
        }
    }

    // ------------------------------------------------------------ agua

    fun water(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, size: Float = 1f, grav: Float = 9f) {
        p.emit(x, y, z, vx, vy, vz, rnd(0.5f, 1.0f), 0.55f * size, 0.22f * size, WATER0, WATER1, grav, 0.2f, additive = false,
            tile = Particles.SPARK, aspect = 2.4f, align = true)
        if (MathUtils.random() < 0.25f)
            p.emit(x, y, z, vx * 0.6f, vy * 0.6f, vz * 0.6f, rnd(0.6f, 1.1f), 0.9f * size, 2.0f * size, MIST0, MIST1, grav * 0.2f, 0.8f, additive = false,
                tile = Particles.PUFF, rot = rnd(0f, 6f))
    }

    fun splash(c: Vector3, scale: Float = 1f) {
        repeat((36 * scale).toInt()) {
            val a = rnd(0f, MathUtils.PI2)
            val sp = rnd(1.5f, 6f) * scale
            water(c.x, c.y, c.z, MathUtils.cos(a) * sp, rnd(4f, 11f) * scale, MathUtils.sin(a) * sp, 1.2f * scale, 15f)
        }
        repeat((6 * scale).toInt()) {
            val a = rnd(0f, MathUtils.PI2); val sp = rnd(1.5f, 4f) * scale
            p.emit(c.x, c.y + 0.2f, c.z, MathUtils.cos(a) * sp, rnd(0.6f, 2f), MathUtils.sin(a) * sp, rnd(0.8f, 1.5f), 1.2f * scale, 3.4f * scale,
                FOAM0, FOAM1, 0f, 1.5f, additive = false, tile = Particles.PUFF, rot = rnd(0f, 6f))
        }
    }

    fun steam(c: Vector3, n: Int = 10) {
        repeat(n) {
            p.emit(c.x + rnd(-1f, 1f), c.y, c.z + rnd(-1f, 1f), rnd(-0.6f, 0.6f), rnd(1.5f, 3.2f), rnd(-0.6f, 0.6f),
                rnd(1.1f, 2.2f), 1f, 3.8f, STEAM0, STEAM1, -0.3f, 0.4f, additive = false, tile = Particles.PUFF, rot = rnd(0f, 6f), rotVel = rnd(-0.4f, 0.4f))
        }
    }

    fun sparkle(c: Vector3, color: Color, n: Int = 30, force: Float = 8f) {
        val end = Color(color).also { it.a = 0f }
        repeat(n) {
            v.randomInSphere(force)
            p.emit(c.x, c.y, c.z, v.x, v.y + 3f, v.z, rnd(0.5f, 1f), 0.4f, 0.1f, color, end, 9f, 0.5f,
                tile = Particles.SPARK, aspect = 2.5f, align = true)
        }
    }

    // ------------------------------------------------------------ comunes

    /** Brillo y particulas en las manos mientras se "carga" un ataque. */
    fun handGlow(e: Element, h: Vector3, power: Float) {
        val s = 0.5f + power * 0.7f
        when (e) {
            Element.FUEGO -> {
                p.emit(h.x, h.y, h.z, rnd(-0.3f, 0.3f), rnd(0.8f, 1.8f), rnd(-0.3f, 0.3f), rnd(0.25f, 0.45f), 0.75f * s, 0.1f, FIRE0, FIRE1, -1f, 1f, tile = Particles.FLAME)
                glow(h.x, h.y, h.z, 0.7f * s, CORE0, CORE1, 0.12f)
            }
            Element.AIRE -> {
                val a = rnd(0f, MathUtils.PI2)
                p.emit(h.x + MathUtils.cos(a) * 0.4f, h.y, h.z + MathUtils.sin(a) * 0.4f,
                    -MathUtils.sin(a) * 3f, 0.5f, MathUtils.cos(a) * 3f, 0.4f, 0.5f * s, 0.9f * s, AIR0, AIR1, 0f, 0f, additive = false,
                    tile = Particles.WISP, aspect = 2.6f, align = true)
            }
            Element.TIERRA -> {
                if (MathUtils.random() < 0.5f)
                    p.emit(h.x + rnd(-0.3f, 0.3f), h.y - 0.2f, h.z + rnd(-0.3f, 0.3f), 0f, rnd(0.5f, 1.4f), 0f,
                        0.55f, 0.16f, 0.12f, DEBRIS0, DEBRIS1, -0.5f, 0f, additive = false, tile = Particles.SPARK, rot = rnd(0f, 6f), rotVel = 6f)
                else p.emit(h.x, h.y, h.z, rnd(-0.3f, 0.3f), 0.4f, rnd(-0.3f, 0.3f), 0.7f, 0.5f * s, 1.1f * s,
                    DUST0, DUST1, 0f, 1f, additive = false, tile = Particles.PUFF, rot = rnd(0f, 6f))
            }
            Element.AGUA -> {
                val a = rnd(0f, MathUtils.PI2)
                p.emit(h.x + MathUtils.cos(a) * 0.35f, h.y + rnd(-0.1f, 0.2f), h.z + MathUtils.sin(a) * 0.35f,
                    -MathUtils.sin(a) * 2f, 0.3f, MathUtils.cos(a) * 2f, 0.5f, 0.3f * s, 0.1f, WATER0, WATER1, 0f, 0f, additive = false,
                    tile = Particles.SPARK, aspect = 1.8f, align = true)
            }
        }
    }

    fun trail(e: Element, c: Vector3, size: Float = 1f) {
        when (e) {
            Element.FUEGO -> fire(c.x, c.y, c.z, 3, 0.2f * size, 0.6f, 1.1f * size)
            Element.AIRE -> repeat(2) {
                v.randomInSphere(0.4f * size)
                air(c.x + v.x, c.y + v.y, c.z + v.z, v.x * 3f, v.y * 3f, v.z * 3f, 0.7f * size, 0.35f)
            }
            Element.TIERRA -> if (MathUtils.random() < 0.6f) dust(c.x, c.y - 0.3f, c.z, 1, 0.6f * size)
            Element.AGUA -> repeat(3) {
                v.randomInSphere(0.35f * size)
                water(c.x + v.x, c.y + v.y, c.z + v.z, v.x, v.y, v.z, 1f * size, 3f)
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
