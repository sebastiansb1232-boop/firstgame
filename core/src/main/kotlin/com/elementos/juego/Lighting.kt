package com.elementos.juego

import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Vector3

/** Parametros de luz/cielo/niebla compartidos por todos los shaders. */
class Lighting {
    /** Direccion HACIA el sol. */
    val sunDir: Vector3 = Vector3(0.55f, 0.50f, -0.45f).nor()
    val sunColor = Vector3(1.05f, 0.95f, 0.82f)
    val skyAmbient = Vector3(0.42f, 0.50f, 0.62f)
    val groundAmbient = Vector3(0.22f, 0.21f, 0.17f)
    val skyTop = Vector3(0.24f, 0.45f, 0.78f)
    val skyHorizon = Vector3(0.72f, 0.81f, 0.90f)
    val fogColor get() = skyHorizon

    val environment = Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight, 0.45f, 0.47f, 0.52f, 1f))
        add(DirectionalLight().set(Color(1.0f, 0.93f, 0.80f, 1f), Vector3(sunDir).scl(-1f)))
        set(ColorAttribute(ColorAttribute.Fog, skyHorizon.x, skyHorizon.y, skyHorizon.z, 1f))
    }

    /** Igual que la niebla del DefaultShader de libGDX: f = d^2 * 1.1881 / far^2 */
    fun fogK(cam: Camera) = 1.1881f / (cam.far * cam.far)

    fun apply(s: ShaderProgram, cam: Camera) {
        s.setUniformf("u_sunDir", sunDir)
        s.setUniformf("u_sunColor", sunColor)
        s.setUniformf("u_skyAmb", skyAmbient)
        s.setUniformf("u_groundAmb", groundAmbient)
        s.setUniformf("u_skyTop", skyTop)
        s.setUniformf("u_skyHorizon", skyHorizon)
        s.setUniformf("u_fogColor", fogColor)
        s.setUniformf("u_fogK", fogK(cam))
        s.setUniformf("u_camPos", cam.position)
    }

    companion object {
        const val PRECISION = """
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
"""

        fun compile(vs: String, fs: String): ShaderProgram {
            val p = ShaderProgram(vs, PRECISION + fs)
            require(p.isCompiled) { "Error compilando shader:\n" + p.log }
            return p
        }
    }
}
