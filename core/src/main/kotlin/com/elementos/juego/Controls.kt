package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Vector2

/** Joystick virtual en pantalla. value: x derecha, y arriba, longitud 0..1. */
class VirtualJoystick {
    val center = Vector2()
    var radius = 100f
    var pointer = -1
        private set
    val value = Vector2()
    /** Ultima direccion "fuerte" (> 0.5) mientras estaba presionado. */
    val strongDir = Vector2()
    var wasStrong = false
        private set

    val active get() = pointer != -1

    fun inZone(x: Float, y: Float) = center.dst(x, y) < radius * 1.7f

    fun start(x: Float, y: Float, p: Int) {
        pointer = p
        wasStrong = false
        drag(x, y)
    }

    fun drag(x: Float, y: Float) {
        value.set(x - center.x, y - center.y).scl(1f / radius)
        if (value.len() > 1f) value.nor()
        if (value.len() > 0.5f) { strongDir.set(value); wasStrong = true }
    }

    fun release() {
        pointer = -1
        value.setZero()
    }
}

/**
 * Entrada tactil (multitouch) y de teclado.
 * - Joystick izquierdo = PIES (caminar / postura)
 * - Joystick derecho  = MANOS (apuntar y lanzar al soltar)
 * - Arrastrar en el resto de la pantalla = girar camara
 * - Botones superiores = elegir elemento
 */
class Controls(private val hud: Hud) : InputAdapter() {
    val left = VirtualJoystick()
    val right = VirtualJoystick()

    var camDX = 0f
    var camDY = 0f
    private var camPointer = -1
    private var lastX = 0f
    private var lastY = 0f

    /** Elemento elegido con un toque (o -1). Se consume en el juego. */
    var tappedElement = -1
    var jump = false

    /** Se activa al soltar las MANOS tras un gesto fuerte. Se consume en el juego. */
    var released = false
    val releasedAim = Vector2()

    // Teclado (PC)
    private val keyRight = Vector2()
    private var keyRightStrong = false
    private val keyStrongDir = Vector2()
    val keyLeft = Vector2()
    val demoFeet = Vector2()
    val demoHands = Vector2()
    private var demoWasHands = false

    private fun gy(screenY: Int) = Gdx.graphics.height - screenY.toFloat()

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        val x = screenX.toFloat()
        val y = gy(screenY)
        val b = hud.buttonAt(x, y)
        if (b == 4) { jump = true; return true }
        if (b >= 0) { tappedElement = b; return true }
        if (!left.active && left.inZone(x, y)) { left.start(x, y, pointer); return true }
        if (!right.active && right.inZone(x, y)) { right.start(x, y, pointer); return true }
        if (camPointer == -1) { camPointer = pointer; lastX = x; lastY = y }
        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        val x = screenX.toFloat()
        val y = gy(screenY)
        when (pointer) {
            left.pointer -> left.drag(x, y)
            right.pointer -> right.drag(x, y)
            camPointer -> { camDX += x - lastX; camDY += y - lastY; lastX = x; lastY = y }
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        when (pointer) {
            left.pointer -> left.release()
            right.pointer -> {
                if (right.wasStrong) { released = true; releasedAim.set(right.strongDir) }
                right.release()
            }
            camPointer -> camPointer = -1
        }
        return true
    }

    /** Lee teclado: WASD = pies, flechas = manos, 1-4 = elemento, Q/E = camara. */
    fun pollKeyboard(dt: Float) {
        val i = Gdx.input
        keyLeft.set(0f, 0f)
        if (i.isKeyPressed(Input.Keys.W)) keyLeft.y += 1f
        if (i.isKeyPressed(Input.Keys.S)) keyLeft.y -= 1f
        if (i.isKeyPressed(Input.Keys.A)) keyLeft.x -= 1f
        if (i.isKeyPressed(Input.Keys.D)) keyLeft.x += 1f
        if (keyLeft.len() > 1f) keyLeft.nor()

        keyRight.set(0f, 0f)
        if (i.isKeyPressed(Input.Keys.UP)) keyRight.y += 1f
        if (i.isKeyPressed(Input.Keys.DOWN)) keyRight.y -= 1f
        if (i.isKeyPressed(Input.Keys.LEFT)) keyRight.x -= 1f
        if (i.isKeyPressed(Input.Keys.RIGHT)) keyRight.x += 1f
        if (!keyRight.isZero) { keyRight.nor(); keyStrongDir.set(keyRight); keyRightStrong = true }
        else if (keyRightStrong) { keyRightStrong = false; released = true; releasedAim.set(keyStrongDir) }

        if (!demoHands.isZero) { demoWasHands = true; releasedAim.set(demoHands) } else if (demoWasHands) { demoWasHands = false; released = true }
        for (k in 0..3) if (i.isKeyJustPressed(Input.Keys.NUM_1 + k)) tappedElement = k
        if (i.isKeyJustPressed(Input.Keys.SPACE)) jump = true
        if (i.isKeyPressed(Input.Keys.Q)) camDX -= 300f * dt
        if (i.isKeyPressed(Input.Keys.E)) camDX += 300f * dt
    }

    /** Vector de PIES combinado (tactil o teclado). */
    fun feet(out: Vector2): Vector2 = if (left.active) out.set(left.value) else if (!demoFeet.isZero) out.set(demoFeet) else out.set(keyLeft)

    /** true mientras las MANOS estan haciendo un gesto (tactil o teclado). */
    val handsActive get() = right.active || !keyRight.isZero || !demoHands.isZero
    fun hands(out: Vector2): Vector2 = if (right.active) out.set(right.value) else if (!demoHands.isZero) out.set(demoHands) else out.set(keyRight)
}
