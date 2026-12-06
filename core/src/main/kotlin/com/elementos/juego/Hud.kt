package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable

/** Interfaz: dos joysticks, botones de elemento, guia de combos y puntaje. */
class Hud : Disposable {
    private val shapes = ShapeRenderer()
    private val batch = SpriteBatch()
    private val font = BitmapFont().apply {
        region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
    }
    private val layout = GlyphLayout()
    private val proj = Matrix4()
    private var w = 1f
    private var h = 1f
    private var btnR = 40f
    private val btnPos = Array(4) { Vector2() }
    private val jumpPos = Vector2()
    lateinit var controls: Controls

    fun resize(width: Int, height: Int) {
        w = width.toFloat(); h = height.toFloat()
        proj.setToOrtho2D(0f, 0f, w, h)
        val r = h * 0.12f
        controls.left.radius = r
        controls.right.radius = r
        controls.left.center.set(r * 1.7f, r * 1.7f)
        controls.right.center.set(w - r * 1.7f, r * 1.7f)
        btnR = h * 0.055f
        for (i in 0..3) btnPos[i].set(w - btnR * 1.4f - (3 - i) * btnR * 2.5f, h - btnR * 1.5f)
        jumpPos.set(w - r * 1.7f, controls.right.center.y + r * 2.5f)
        font.data.setScale((h / 720f * 1.35f).coerceAtLeast(1f))
    }

    fun buttonAt(x: Float, y: Float): Int {
        if (jumpPos.dst(x, y) < btnR * 1.5f) return 4
        for (i in 0..3) if (btnPos[i].dst(x, y) < btnR * 1.25f) return i
        return -1
    }

    fun render(element: Element, hint: String, charge: Float, score: Int, cooldown: Float, info: String) {
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.projectionMatrix = proj
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        joystick(controls.left, Color(1f, 1f, 1f, 0.18f))
        joystick(controls.right, Color(element.color.r, element.color.g, element.color.b, 0.22f))
        for (i in 0..3) {
            val e = Element.entries[i]
            val p = btnPos[i]
            if (e == element) { shapes.color = Color(1f, 1f, 1f, 0.85f); shapes.circle(p.x, p.y, btnR * 1.15f, 32) }
            shapes.color = Color(e.color.r * 0.8f, e.color.g * 0.8f, e.color.b * 0.8f, 0.9f)
            shapes.circle(p.x, p.y, btnR, 32)
        }
        shapes.color = Color(1f, 1f, 1f, 0.28f)
        shapes.circle(jumpPos.x, jumpPos.y, btnR * 1.3f, 32)
        // Carga de las manos
        if (charge > 0f) {
            val c = controls.right.center
            shapes.color = Color(element.color.r, element.color.g, element.color.b, 0.75f)
            shapes.arc(c.x, c.y, controls.right.radius * 1.15f, 90f, -360f * charge, 40)
            shapes.color = Color(0f, 0f, 0f, 0f)
        }
        shapes.end()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.color = Color(1f, 1f, 1f, 0.5f)
        shapes.circle(controls.left.center.x, controls.left.center.y, controls.left.radius, 48)
        shapes.circle(controls.right.center.x, controls.right.center.y, controls.right.radius, 48)
        shapes.end()

        batch.projectionMatrix = proj
        batch.begin()
        val lh = font.lineHeight
        font.color = Color.WHITE
        for (i in 0..3) {
            val e = Element.entries[i]
            layout.setText(font, e.nombre, Color.WHITE, 0f, Align.center, false)
            font.draw(batch, layout, btnPos[i].x, btnPos[i].y - btnR - lh * 0.3f)
        }
        font.draw(batch, "Puntos: $score", lh, h - lh)
        font.color = Color(1f, 1f, 1f, 0.85f)
        font.draw(batch, info, lh, h - lh * 2.4f)
        font.color = Color.WHITE
        font.draw(batch, "PIES", controls.left.center.x - controls.left.radius, controls.left.center.y - controls.left.radius * 1.2f)
        font.draw(batch, "MANOS", controls.right.center.x - controls.right.radius, controls.right.center.y - controls.right.radius * 1.2f)
        layout.setText(font, "SALTO", Color.WHITE, 0f, Align.center, false)
        font.draw(batch, layout, jumpPos.x, jumpPos.y + lh * 0.4f)
        if (hint.isNotEmpty()) {
            val o = font.lineHeight * 0.08f
            layout.setText(font, hint, Color(0f, 0f, 0f, 0.8f), 0f, Align.center, false)
            font.draw(batch, layout, w / 2f + o, h * 0.22f - o)
            val c = Color(element.color).lerp(Color.WHITE, 0.35f)
            layout.setText(font, hint, c, 0f, Align.center, false)
            font.draw(batch, layout, w / 2f, h * 0.22f)
        }
        if (cooldown > 0f) {
            font.color = Color(1f, 1f, 1f, 0.6f)
            layout.setText(font, "Recargando...", font.color, 0f, Align.center, false)
            font.draw(batch, layout, w / 2f, h * 0.22f - lh * 1.3f)
        }
        batch.end()
        font.color = Color.WHITE
    }

    private fun joystick(j: VirtualJoystick, c: Color) {
        shapes.color = c
        shapes.circle(j.center.x, j.center.y, j.radius, 48)
        shapes.color = Color(1f, 1f, 1f, if (j.active) 0.7f else 0.4f)
        shapes.circle(j.center.x + j.value.x * j.radius, j.center.y + j.value.y * j.radius, j.radius * 0.42f, 32)
    }

    override fun dispose() {
        shapes.dispose(); batch.dispose(); font.dispose()
    }
}
