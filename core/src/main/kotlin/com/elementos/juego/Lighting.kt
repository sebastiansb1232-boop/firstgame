package com.elementos.juego

import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.PointLightsAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.environment.PointLight
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Vector3

/** Luz del sol, cielo, niebla, viento y luces dinamicas (fuego) compartidos por todos los shaders. */
class Lighting {
    /** Direccion HACIA el sol. Sol bajo = sombras largas de las montañas. */
    val sunDir: Vector3 = Vector3(0.62f, 0.46f, -0.40f).nor()
    val sunColor = Vector3(1.10f, 0.96f, 0.80f)
    val skyAmbient = Vector3(0.40f, 0.48f, 0.60f)
    val groundAmbient = Vector3(0.22f, 0.20f, 0.16f)
    val skyTop = Vector3(0.22f, 0.43f, 0.76f)
    val skyHorizon = Vector3(0.72f, 0.80f, 0.90f)
    val fogColor get() = skyHorizon

    // Viento global y rafaga local (por ejemplo un tornado)
    var time = 0f
    val wind = floatArrayOf(0.6f, 0.25f)
    val gust = floatArrayOf(0f, 0f, 1f, 0f)

    private class L(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f, var r: Float = 0f,
                    var g: Float = 0f, var b: Float = 0f, var radius: Float = 1f, var score: Float = 0f)

    private val pending = ArrayList<L>()
    private val pool = ArrayList<L>()
    private val plPos = FloatArray(16)
    private val plCol = FloatArray(12)
    private val sel = ArrayList<L>()

    val environment = Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight, 0.46f, 0.48f, 0.54f, 1f))
        add(DirectionalLight().set(Color(1.0f, 0.93f, 0.80f, 1f), Vector3(sunDir).scl(-1f)))
        set(ColorAttribute(ColorAttribute.Fog, skyHorizon.x, skyHorizon.y, skyHorizon.z, 1f))
    }
    private val gdxLights = Array(3) { PointLight().set(0f, 0f, 0f, 0f, 0f, 0f, 1f) }

    init { gdxLights.forEach { environment.add(it) } }

    fun beginFrame(dt: Float) {
        time += dt
        pool.addAll(pending); pending.clear()
        gust[3] = 0f
    }

    /** Anade una luz puntual para este frame (color en rgb, radio en metros). */
    fun addLight(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, radius: Float) {
        val l = if (pool.isEmpty()) L() else pool.removeAt(pool.size - 1)
        l.x = x; l.y = y; l.z = z; l.r = r; l.g = g; l.b = b; l.radius = radius
        pending += l
    }

    fun setGust(x: Float, z: Float, radius: Float, strength: Float) {
        if (strength > gust[3]) { gust[0] = x; gust[1] = z; gust[2] = radius; gust[3] = strength }
    }

    /** Elige las 4 luces mas importantes para la camara y las sube a los arreglos de uniforms. */
    fun finalizeLights(cam: Camera) {
        for (l in pending) {
            val dx = l.x - cam.position.x; val dy = l.y - cam.position.y; val dz = l.z - cam.position.z
            l.score = (l.r + l.g + l.b) * l.radius / (1f + (dx * dx + dy * dy + dz * dz) * 0.002f)
        }
        sel.clear()
        sel.addAll(pending)
        sel.sortByDescending { it.score }
        for (i in 0 until 4) {
            if (i < sel.size) {
                val l = sel[i]
                plPos[i * 4] = l.x; plPos[i * 4 + 1] = l.y; plPos[i * 4 + 2] = l.z; plPos[i * 4 + 3] = l.radius
                plCol[i * 3] = l.r; plCol[i * 3 + 1] = l.g; plCol[i * 3 + 2] = l.b
            } else {
                plPos[i * 4] = 0f; plPos[i * 4 + 1] = 0f; plPos[i * 4 + 2] = 0f; plPos[i * 4 + 3] = 1f
                plCol[i * 3] = 0f; plCol[i * 3 + 1] = 0f; plCol[i * 3 + 2] = 0f
            }
        }
        for (i in 0 until 3) {
            val p = gdxLights[i]
            if (i < sel.size) {
                val l = sel[i]
                p.position.set(l.x, l.y, l.z)
                val k = l.radius * 0.9f
                p.color.set(l.r, l.g, l.b, 1f)
                p.intensity = k * k * 0.35f
            } else {
                p.intensity = 0f
                p.color.set(0f, 0f, 0f, 1f)
            }
        }
    }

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
        s.setUniformf("u_time", time)
        if (s.hasUniform("u_pl")) {
            s.setUniform4fv("u_pl", plPos, 0, 16)
            s.setUniform3fv("u_plc", plCol, 0, 12)
        }
    }

    fun applyWind(s: ShaderProgram) {
        s.setUniformf("u_wind", wind[0], wind[1])
        s.setUniformf("u_gust", gust[0], gust[1], gust[2], gust[3])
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

        /** Funciones GLSL comunes: luces puntuales y niebla con brillo del sol. */
        const val COMMON_FS = """
uniform vec3 u_sunDir;
uniform vec3 u_sunColor;
uniform vec3 u_skyAmb;
uniform vec3 u_groundAmb;
uniform vec3 u_skyTop;
uniform vec3 u_skyHorizon;
uniform vec3 u_fogColor;
uniform vec3 u_camPos;
uniform float u_fogK;
uniform float u_time;
uniform vec4 u_pl[4];
uniform vec3 u_plc[4];

vec3 plights(vec3 p, vec3 n) {
    vec3 s = vec3(0.0);
    for (int i = 0; i < 4; i++) {
        vec3 d = u_pl[i].xyz - p;
        float dist = length(d);
        float a = clamp(1.0 - dist / u_pl[i].w, 0.0, 1.0);
        a *= a;
        float nl = max(dot(n, d / max(dist, 0.001)), 0.0) * 0.75 + 0.25;
        s += u_plc[i] * (a * nl);
    }
    return s;
}

vec3 applyFog(vec3 col, vec3 p) {
    vec3 d = p - u_camPos;
    float f = clamp(dot(d, d) * u_fogK, 0.0, 1.0);
    vec3 v = normalize(d);
    float sunAmt = pow(max(dot(v, u_sunDir), 0.0), 6.0);
    vec3 fc = u_fogColor + u_sunColor * (sunAmt * 0.16);
    return mix(col, fc, f);
}
"""

        fun compile(vs: String, fs: String): ShaderProgram {
            val p = ShaderProgram(vs, PRECISION + COMMON_FS + fs)
            require(p.isCompiled) { "Error compilando shader:\n" + p.log }
            return p
        }
    }
}
