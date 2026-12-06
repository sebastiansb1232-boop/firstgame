package com.elementos.juego

import com.badlogic.gdx.graphics.Color

enum class Element(val nombre: String, val color: Color, val tunic: Color) {
    FUEGO("Fuego", Color(1f, 0.45f, 0.1f, 1f), Color(0.72f, 0.16f, 0.07f, 1f)),
    AIRE("Aire", Color(0.85f, 0.95f, 1f, 1f), Color(0.86f, 0.78f, 0.48f, 1f)),
    TIERRA("Tierra", Color(0.55f, 0.40f, 0.22f, 1f), Color(0.30f, 0.42f, 0.16f, 1f)),
    AGUA("Agua", Color(0.25f, 0.6f, 1f, 1f), Color(0.10f, 0.32f, 0.66f, 1f));
}

/** Tipo de ataque segun la postura de los PIES (joystick izquierdo) al soltar las MANOS (joystick derecho). */
enum class Combo(val pies: String) {
    DISPARO("pies quietos"),
    POTENTE("pie adelante"),
    AREA("pie atras"),
    IMPULSO("pie al costado");
}

fun attackName(e: Element, c: Combo): String = when (e) {
    Element.FUEGO -> when (c) {
        Combo.DISPARO -> "Bola de fuego"; Combo.POTENTE -> "Llamarada"
        Combo.AREA -> "Anillo de fuego"; Combo.IMPULSO -> "Impulso igneo"
    }
    Element.AIRE -> when (c) {
        Combo.DISPARO -> "Cuchilla de viento"; Combo.POTENTE -> "Tornado"
        Combo.AREA -> "Onda expansiva"; Combo.IMPULSO -> "Rafaga"
    }
    Element.TIERRA -> when (c) {
        Combo.DISPARO -> "Roca lanzada"; Combo.POTENTE -> "Muro de picos"
        Combo.AREA -> "Terremoto"; Combo.IMPULSO -> "Deslizamiento"
    }
    Element.AGUA -> when (c) {
        Combo.DISPARO -> "Esfera de agua"; Combo.POTENTE -> "Ola"
        Combo.AREA -> "Geiser"; Combo.IMPULSO -> "Corriente"
    }
}

fun cooldownOf(c: Combo) = when (c) {
    Combo.DISPARO -> 0.35f
    Combo.POTENTE -> 1.4f
    Combo.AREA -> 1.8f
    Combo.IMPULSO -> 0.8f
}
