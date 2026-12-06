package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.utils.Disposable
import kotlin.math.sqrt

/**
 * Carga las texturas del paisaje.
 *
 * Si existe assets/textures/<nombre>.jpg (o .png) se usa ese archivo: ahi van las texturas
 * fotorrealistas CC0 (ver ASSETS_CC0.md). Si no existe, se genera una textura procedural
 * para que el juego funcione desde el primer momento.
 */
class TextureBank : Disposable {
    private val all = ArrayList<Texture>()

    /** Cuantas texturas se cargaron desde archivo (texturas realistas instaladas). */
    var loadedFromFiles = 0
        private set

    val grass = load("grass", 256) { u, v, c -> grass(u, v, c) }
    val rock = load("rock", 256) { u, v, c -> rock(u, v, c) }
    val snow = load("snow", 128) { u, v, c -> snow(u, v, c) }
    val sand = load("sand", 256) { u, v, c -> sand(u, v, c) }
    val bark = load("bark", 128) { u, v, c -> bark(u, v, c) }
    val leaves = load("leaves", 128) { u, v, c -> leaves(u, v, c) }
    /** Atlas RGBA de hojas / agujas / pasto / hojarasca (assets/textures/cards.png). */
    val cards: Texture = run {
        val f = Gdx.files.internal("textures/cards.png")
        val t = if (f.exists()) Texture(f, true) else Texture(Pixmap(4, 4, Pixmap.Format.RGBA8888).also { it.setColor(0f, 0f, 0f, 0f); it.fill() }, true)
        setup(t); t
    }
    val grassN = loadN("grass_n")
    val rockN = loadN("rock_n")
    val litter = load("litter", 128) { u, v, c -> leaves(u, v, c) }
    val dirt = load("dirt", 128) { u, v, c -> rock(u, v, c); c.mul(0.5f) }
    val waterN = loadN("water_n", "png")
    val particle: Texture = makeAtlas()

    /** Mapa de normales (opcional). Si falta, una normal plana: el relieve queda desactivado. */
    private fun loadN(name: String, ext: String = "jpg"): Texture {
        val f = Gdx.files.internal("textures/$name.$ext")
        if (f.exists()) return Texture(f, true).also { setup(it) }
        val pm = Pixmap(4, 4, Pixmap.Format.RGBA8888)
        pm.setColor(Color(0.5f, 0.5f, 1f, 1f)); pm.fill()
        val t = Texture(pm, true); pm.dispose(); setup(t); return t
    }

    private fun load(name: String, size: Int, gen: (Float, Float, Color) -> Unit): Texture {
        for (ext in listOf("jpg", "png")) {
            val f = Gdx.files.internal("textures/$name.$ext")
            if (f.exists()) {
                loadedFromFiles++
                return Texture(f, true).also { setup(it) }
            }
        }
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        val c = Color()
        for (y in 0 until size) for (x in 0 until size) {
            gen(x / size.toFloat(), y / size.toFloat(), c)
            c.clamp()
            c.a = 1f
            pm.drawPixel(x, y, Color.rgba8888(c))
        }
        val t = Texture(pm, true)
        pm.dispose()
        setup(t)
        return t
    }

    private fun setup(t: Texture) {
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        t.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat)
        try { t.setAnisotropicFilter(8f) } catch (e: Throwable) {}
        all += t
    }

    /** Atlas de efectos 2x2: 0 humo/polvo, 1 llama, 2 chispa, 3 estela de viento. */
    private fun makeAtlas(): Texture {
        val s = 256
        val pm = Pixmap(s * 2, s * 2, Pixmap.Format.RGBA8888)
        for (ty in 0..1) for (tx in 0..1) for (py in 0 until s) for (px in 0 until s) {
            val u = (px + 0.5f) / s * 2f - 1f
            val v = 1f - (py + 0.5f) / s * 2f
            val r = sqrt(u * u + v * v)
            val a = when (ty * 2 + tx) {
                0 -> smooth(1f, 0.15f, r + (Noise.fbm(u * 2.2f + 5f, v * 2.2f + 5f, 4, 60) - 0.5f) * 0.8f)
                1 -> {
                    val t = (v + 1f) / 2f
                    val w = 0.72f * kotlin.math.sin(Math.PI.toFloat() * Math.pow(t.toDouble(), 0.45).toFloat()) * (1f - 0.3f * t)
                    val n = Noise.fbm(u * 3f + t * 2f, t * 4f, 3, 61)
                    val d = kotlin.math.abs(u) + (n - 0.5f) * 0.4f * t
                    if (w < 0.01f) 0f else smooth(w + 0.08f, w * 0.35f, d) * smooth(0f, 0.06f, t)
                }
                2 -> kotlin.math.exp(-r * r * 9f) * smooth(1f, 0.75f, r)
                else -> smooth(1f, 0.55f, kotlin.math.abs(u)) * kotlin.math.exp(-v * v * 55f) * (0.55f + 0.45f * Noise.value(u * 6f + 9f, 3f, 62))
            }
            pm.drawPixel(tx * s + px, ty * s + py, Color.rgba8888(1f, 1f, 1f, a.coerceIn(0f, 1f)))
        }
        val t = Texture(pm, true)
        pm.dispose()
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        all += t
        return t
    }

    // ---------- Generadores procedurales (tileables) ----------

    private fun grass(u: Float, v: Float, c: Color) {
        val n1 = Noise.fbm(u * 8, v * 8, 5, 1, 8)
        val n2 = Noise.value(u * 128, v * 128, 2, 128)
        val n3 = Noise.fbm(u * 4, v * 4, 3, 5, 4)
        val n4 = Noise.value(u * 64, v * 64, 9, 64)
        c.set(lerp(0.13f, 0.36f, n1), lerp(0.24f, 0.50f, n1), lerp(0.06f, 0.15f, n1), 1f)
        val dry = smooth(0.55f, 0.75f, n3)
        c.r = lerp(c.r, 0.52f, dry * 0.6f); c.g = lerp(c.g, 0.48f, dry * 0.6f); c.b = lerp(c.b, 0.22f, dry * 0.6f)
        val k = 0.72f + 0.45f * n2 * n4 + 0.1f * n4
        c.r *= k; c.g *= k; c.b *= k
    }

    private fun rock(u: Float, v: Float, c: Color) {
        val n1 = Noise.fbm(u * 6, v * 6, 5, 10, 6)
        val r = Noise.ridged(u * 8, v * 8, 4, 11, 8)
        val g = Noise.value(u * 128, v * 128, 12, 128)
        var gray = 0.30f + 0.38f * n1 + 0.12f * (g - 0.5f)
        gray *= 1f - smooth(0.75f, 0.95f, r) * 0.55f
        val warm = Noise.fbm(u * 3, v * 3, 2, 13, 3)
        c.set(gray * (1.0f + warm * 0.12f), gray * 0.96f, gray * (0.88f - warm * 0.08f), 1f)
    }

    private fun snow(u: Float, v: Float, c: Color) {
        val n = Noise.fbm(u * 4, v * 4, 4, 20, 4)
        val g = Noise.value(u * 64, v * 64, 21, 64)
        val k = 0.84f + 0.1f * n + 0.05f * g
        c.set(k * 0.95f, k * 0.97f, k, 1f)
    }

    private fun sand(u: Float, v: Float, c: Color) {
        val n = Noise.fbm(u * 6, v * 6, 4, 30, 6)
        val g = Noise.value(u * 128, v * 128, 31, 128)
        val pebbles = smooth(0.7f, 0.8f, Noise.value(u * 32, v * 32, 32, 32))
        val k = 0.78f + 0.3f * n + 0.12f * (g - 0.5f)
        c.set(0.58f * k, 0.50f * k, 0.36f * k, 1f)
        c.r = lerp(c.r, 0.42f, pebbles * 0.6f); c.g = lerp(c.g, 0.40f, pebbles * 0.6f); c.b = lerp(c.b, 0.38f, pebbles * 0.6f)
    }

    private fun bark(u: Float, v: Float, c: Color) {
        val n = Noise.fbm(u * 16, v * 2, 4, 40, 16, 2)
        val cr = smooth(0.55f, 0.75f, Noise.ridged(u * 12, v * 3, 3, 41, 12, 3))
        val k = 0.6f + 0.6f * n - cr * 0.35f
        c.set(0.36f * k, 0.25f * k, 0.16f * k, 1f)
    }

    private fun leaves(u: Float, v: Float, c: Color) {
        val n = Noise.fbm(u * 8, v * 8, 4, 50, 8)
        val s = Noise.value(u * 64, v * 64, 51, 64)
        val k = 0.55f + 0.7f * n * (0.6f + 0.6f * s)
        c.set(0.16f * k, 0.32f * k, 0.10f * k, 1f)
    }

    override fun dispose() {
        all.forEach { it.dispose() }
    }
}
