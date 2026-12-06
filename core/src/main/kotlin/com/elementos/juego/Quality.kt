package com.elementos.juego

/** Hooks de plataforma (Android fija la resolucion de render; en PC es null). */
interface PlatformHooks { fun setRenderHeight(h: Int) }

/**
 * Calidad adaptativa: empieza en nivel medio y baja sola si los fps son bajos (y sube si sobran).
 * 0 = baja, 1 = media, 2 = alta.
 */
object Quality {
    var platform: PlatformHooks? = null
    var level = 1
        private set
    var maxLevel = 2
    var t0 = 2.5f          // chunks (de 64 m) con detalle maximo y arboles
    var grassR = 40f       // radio del pasto 3D (0 = sin pasto)
    var grassN = 1500
    var cardsR = 55f       // radio de las hojas sueltas de los arboles
    var detail = true      // capas extra del suelo y olas finas

    private var acc = 0f; private var frames = 0
    private var cool = 3f
    private var good = 0f

    fun set(l: Int) {
        level = l.coerceIn(0, 2)
        when (level) {
            0 -> { t0 = 1.6f; grassR = 0f; grassN = 0; cardsR = 0f; detail = false; platform?.setRenderHeight(540) }
            1 -> { t0 = 2.4f; grassR = 38f; grassN = 1400; cardsR = 50f; detail = true; platform?.setRenderHeight(720) }
            else -> { t0 = 3.2f; grassR = 65f; grassN = 2400; cardsR = 90f; detail = true; platform?.setRenderHeight(1080) }
        }
    }

    /** Llamar cada frame con el delta real. */
    fun frame(dtReal: Float) {
        acc += dtReal; frames++; cool -= dtReal
        if (acc < 1.5f) return
        val fps = frames / acc
        acc = 0f; frames = 0
        if (cool > 0f) return
        if (fps < 26f && level > 0) { if (good > 0f) maxLevel = level; set(level - 1); cool = 3.5f; good = 0f }
        else if (fps > 56f && level < maxLevel) { good += 1.5f; if (good >= 9f) { set(level + 1); cool = 3.5f; good = 0f } }
        else if (fps <= 56f) good = 0f
    }
}
