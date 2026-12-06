package com.elementos.juego

import com.badlogic.gdx.math.Vector2
import kotlin.math.sqrt

/**
 * Generador procedural infinito. Todo es una funcion pura de (x, z): el mundo se puede
 * generar por pedazos (chunks) en cualquier orden y siempre sale igual.
 */
object WorldGen {
    const val WATER = 0f
    val LAKE_CENTER = Vector2(38f, -42f)
    const val LAKE_R = 34f

    /** 0 = llanura/colinas, 1 = zona de montañas. */
    fun mountainMask(x: Float, z: Float): Float =
        smooth(0.50f, 0.70f, Noise.fbm(x * 0.0016f + 31f, z * 0.0016f - 17f, 3, 11))

    /** Altura base del terreno (sin deformaciones del jugador). */
    fun base(x: Float, z: Float): Float {
        val d = sqrt(x * x + z * z)
        val mm = mountainMask(x, z)
        var h = 3f + (Noise.fbm(x * 0.010f, z * 0.010f, 4, 1) - 0.5f) * 10f +
            (Noise.fbm(x * 0.0035f + 10f, z * 0.0035f, 3, 2) - 0.5f) * 16f
        if (mm > 0.001f) {
            val ridge = Noise.ridged(x * 0.0065f, z * 0.0065f, 5, 3)
            h += mm * (15f + ridge * 115f)
        }
        // Cuencas de lagos naturales (no dentro de montañas)
        val lm = smooth(0.58f, 0.70f, Noise.fbm(x * 0.0030f - 50f, z * 0.0030f + 90f, 3, 21)) * (1f - mm)
        h -= lm * (h + 7f)
        // Zona de inicio plana
        h = lerp(h, 2.5f, smooth(34f, 6f, d) * 0.9f)
        // Lago cercano al inicio
        var ld = Vector2.dst(x, z, LAKE_CENTER.x, LAKE_CENTER.y)
        ld += (Noise.fbm(x * 0.03f, z * 0.03f, 3, 4) - 0.5f) * 14f
        val lw = smooth(LAKE_R * 1.35f, LAKE_R * 0.5f, ld)
        h = lerp(h, -5.5f, lw)
        return h
    }

    /** Densidad de bosque 0..1. */
    fun forest(x: Float, z: Float): Float =
        smooth(0.40f, 0.55f, Noise.fbm(x * 0.012f, z * 0.012f, 3, 99))
}
