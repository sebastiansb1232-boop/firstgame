package com.elementos.juego.lwjgl3

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.elementos.juego.ElementosGame

/** Lanzador de PC: util para probar rapido. Controles: WASD = pies, flechas = manos, 1-4 = elemento, Q/E = camara. */
fun main() {
    val config = Lwjgl3ApplicationConfiguration().apply {
        setTitle("Maestro de los Elementos")
        setWindowedMode(1280, 720)
        setBackBufferConfig(8, 8, 8, 8, 24, 0, 4)
        useVsync(true)
        setForegroundFPS(60)
    }
    Lwjgl3Application(ElementosGame(), config)
}
