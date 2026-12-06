package com.elementos.juego

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3

/** smoothstep que tambien acepta bordes invertidos (e0 > e1). */
fun smooth(e0: Float, e1: Float, x: Float): Float {
    val t = MathUtils.clamp((x - e0) / (e1 - e0), 0f, 1f)
    return t * t * (3f - 2f * t)
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

fun rnd(a: Float, b: Float) = MathUtils.random(a, b)

/** Vector aleatorio dentro de una esfera de radio r. */
fun Vector3.randomInSphere(r: Float): Vector3 {
    do {
        set(rnd(-1f, 1f), rnd(-1f, 1f), rnd(-1f, 1f))
    } while (len2() > 1f)
    return scl(r)
}
