package com.elementos.juego

import kotlin.math.abs
import kotlin.math.floor

/**
 * Ruido de valor 2D con soporte de periodo (para texturas que se repiten sin costuras)
 * y fBm / ruido "ridged" para montañas.
 */
object Noise {
    private fun hash(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0x7fffffff) / 2147483647f
    }

    fun value(x: Float, y: Float, seed: Int = 0, px: Int = 0, py: Int = px): Float {
        val xf = floor(x)
        val yf = floor(y)
        val xi = xf.toInt()
        val yi = yf.toInt()
        val fx = x - xf
        val fy = y - yf
        val u = fx * fx * (3f - 2f * fx)
        val v = fy * fy * (3f - 2f * fy)
        fun h(ix: Int, iy: Int): Float {
            val a = if (px > 0) Math.floorMod(ix, px) else ix
            val b = if (py > 0) Math.floorMod(iy, py) else iy
            return hash(a, b, seed)
        }
        val a = h(xi, yi)
        val b = h(xi + 1, yi)
        val c = h(xi, yi + 1)
        val d = h(xi + 1, yi + 1)
        return lerp(lerp(a, b, u), lerp(c, d, u), v)
    }

    /** fBm en rango aproximado 0..1. Si px/py > 0 la señal es periodica (tileable). */
    fun fbm(x: Float, y: Float, octaves: Int, seed: Int = 0, px: Int = 0, py: Int = px): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        var ppx = px
        var ppy = py
        for (i in 0 until octaves) {
            sum += value(x * freq, y * freq, seed + i * 31, ppx, ppy) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2f
            ppx *= 2
            ppy *= 2
        }
        return sum / norm
    }

    /** Ruido "ridged" (crestas afiladas), rango 0..1. */
    fun ridged(x: Float, y: Float, octaves: Int, seed: Int = 0, px: Int = 0, py: Int = px): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        var prev = 1f
        var ppx = px
        var ppy = py
        for (i in 0 until octaves) {
            var n = 1f - abs(value(x * freq, y * freq, seed + i * 17, ppx, ppy) * 2f - 1f)
            n *= n
            sum += n * amp * prev
            prev = n
            norm += amp
            amp *= 0.5f
            freq *= 2f
            ppx *= 2
            ppy *= 2
        }
        return sum / norm
    }
}
