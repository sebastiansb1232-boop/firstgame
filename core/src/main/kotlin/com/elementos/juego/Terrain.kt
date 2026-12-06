package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.sqrt

/**
 * Terreno procedural: valle central con colinas, anillo de montañas con nieve
 * y un lago cerca del punto de inicio. Las texturas (pasto, roca, nieve, arena)
 * se mezclan en el shader segun altura y pendiente.
 */
class Terrain(private val tex: TextureBank) : Disposable {

    companion object {
        const val SIZE = 520f
        const val RES = 161
        const val WATER = 0f
        const val LAKE_R = 34f
        val LAKE_CENTER = Vector2(38f, -42f)
        const val PLAY_RADIUS = 150f
    }

    private val step = SIZE / (RES - 1)
    private val half = SIZE / 2f
    val heights = FloatArray(RES * RES)
    private val mesh: Mesh
    private val shader = Lighting.compile(VS, FS)

    init {
        for (j in 0 until RES) for (i in 0 until RES) {
            heights[j * RES + i] = computeHeight(-half + i * step, -half + j * step)
        }
        val verts = FloatArray(RES * RES * 6)
        val n = Vector3()
        for (j in 0 until RES) for (i in 0 until RES) {
            val k = (j * RES + i) * 6
            val hl = h(i - 1, j); val hr = h(i + 1, j)
            val hd = h(i, j - 1); val hu = h(i, j + 1)
            n.set(hl - hr, 2f * step, hd - hu).nor()
            verts[k] = -half + i * step
            verts[k + 1] = h(i, j)
            verts[k + 2] = -half + j * step
            verts[k + 3] = n.x; verts[k + 4] = n.y; verts[k + 5] = n.z
        }
        val idx = ShortArray((RES - 1) * (RES - 1) * 6)
        var p = 0
        for (j in 0 until RES - 1) for (i in 0 until RES - 1) {
            val a = j * RES + i
            val b = a + 1
            val c = a + RES
            val d = c + 1
            idx[p++] = a.toShort(); idx[p++] = c.toShort(); idx[p++] = b.toShort()
            idx[p++] = b.toShort(); idx[p++] = c.toShort(); idx[p++] = d.toShort()
        }
        mesh = Mesh(true, RES * RES, idx.size, VertexAttribute.Position(), VertexAttribute.Normal())
        mesh.setVertices(verts)
        mesh.setIndices(idx)
    }

    private fun h(i: Int, j: Int): Float =
        heights[MathUtils.clamp(j, 0, RES - 1) * RES + MathUtils.clamp(i, 0, RES - 1)]

    private fun computeHeight(x: Float, z: Float): Float {
        val d = sqrt(x * x + z * z)
        var h = 2.5f + (Noise.fbm(x * 0.012f, z * 0.012f, 4, 1) - 0.5f) * 9f
        h += (Noise.fbm(x * 0.004f + 10f, z * 0.004f, 3, 2) - 0.5f) * 14f
        // Anillo de montañas
        val m = smooth(90f, 205f, d)
        val ridge = Noise.ridged(x * 0.0075f, z * 0.0075f, 5, 3)
        h += m * (20f + ridge * 105f)
        // Zona de inicio mas plana
        h = lerp(h, 2.5f, smooth(20f, 4f, d) * 0.85f)
        // Lago
        var ld = Vector2.dst(x, z, LAKE_CENTER.x, LAKE_CENTER.y)
        ld += (Noise.fbm(x * 0.03f, z * 0.03f, 3, 4) - 0.5f) * 14f
        val lw = smooth(LAKE_R * 1.35f, LAKE_R * 0.5f, ld)
        h = lerp(h, -5.5f, lw)
        return h
    }

    /** Altura interpolada del terreno en (x, z). */
    fun heightAt(x: Float, z: Float): Float {
        val fx = MathUtils.clamp((x + half) / step, 0f, RES - 1.001f)
        val fz = MathUtils.clamp((z + half) / step, 0f, RES - 1.001f)
        val i = fx.toInt()
        val j = fz.toInt()
        val tx = fx - i
        val tz = fz - j
        return lerp(lerp(h(i, j), h(i + 1, j), tx), lerp(h(i, j + 1), h(i + 1, j + 1), tx), tz)
    }

    fun normalAt(x: Float, z: Float, out: Vector3): Vector3 {
        val e = step
        return out.set(heightAt(x - e, z) - heightAt(x + e, z), 2f * e, heightAt(x, z - e) - heightAt(x, z + e)).nor()
    }

    /** Altura de pie: sobre el agua poco profunda el personaje camina por el fondo. */
    fun groundAt(x: Float, z: Float) = heightAt(x, z)

    fun render(cam: Camera, light: Lighting) {
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        tex.grass.bind(1); tex.rock.bind(2); tex.snow.bind(3); tex.sand.bind(4)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
        shader.bind()
        shader.setUniformMatrix("u_projView", cam.combined)
        shader.setUniformi("u_grass", 1)
        shader.setUniformi("u_rock", 2)
        shader.setUniformi("u_snow", 3)
        shader.setUniformi("u_sand", 4)
        light.apply(shader, cam)
        mesh.render(shader, GL20.GL_TRIANGLES)
    }

    override fun dispose() {
        mesh.dispose()
        shader.dispose()
    }
}

private const val VS = """
attribute vec3 a_position;
attribute vec3 a_normal;
uniform mat4 u_projView;
varying vec3 v_pos;
varying vec3 v_normal;
void main() {
    v_pos = a_position;
    v_normal = a_normal;
    gl_Position = u_projView * vec4(a_position, 1.0);
}
"""

private const val FS = """
uniform sampler2D u_grass;
uniform sampler2D u_rock;
uniform sampler2D u_snow;
uniform sampler2D u_sand;
uniform vec3 u_sunDir;
uniform vec3 u_sunColor;
uniform vec3 u_skyAmb;
uniform vec3 u_groundAmb;
uniform vec3 u_fogColor;
uniform vec3 u_camPos;
uniform float u_fogK;
varying vec3 v_pos;
varying vec3 v_normal;

// Dos escalas de muestreo para disimular la repeticion de la textura
vec3 tex2(sampler2D t, vec2 p) {
    return mix(texture2D(t, p * 0.20).rgb, texture2D(t, p * 0.033).rgb, 0.35);
}

void main() {
    vec3 n = normalize(v_normal);
    float slope = 1.0 - n.y;
    float h = v_pos.y;
    vec2 p = v_pos.xz;

    vec3 g  = tex2(u_grass, p);
    vec3 r  = tex2(u_rock, p * 0.6);
    vec3 s  = tex2(u_snow, p);
    vec3 sa = tex2(u_sand, p);

    float rockW = smoothstep(0.16, 0.36, slope) + smoothstep(55.0, 80.0, h) * 0.5;
    float snowW = smoothstep(52.0, 72.0, h + (r.r - 0.5) * 14.0) * (1.0 - smoothstep(0.42, 0.68, slope));
    float sandW = 1.0 - smoothstep(0.4, 2.0, h + (sa.r - 0.4) * 1.5);

    vec3 c = mix(g, sa, sandW);
    c = mix(c, r, clamp(rockW, 0.0, 1.0));
    c = mix(c, s, snowW);
    // Fondo del lago mas oscuro (mojado)
    c *= mix(0.55, 1.0, smoothstep(-1.5, 0.3, h));

    float diff = max(dot(n, u_sunDir), 0.0);
    vec3 amb = mix(u_groundAmb, u_skyAmb, n.y * 0.5 + 0.5);
    vec3 col = c * (amb + u_sunColor * diff);

    vec3 d = v_pos - u_camPos;
    float f = clamp(dot(d, d) * u_fogK, 0.0, 1.0);
    col = mix(col, u_fogColor, f);
    gl_FragColor = vec4(col, 1.0);
}
"""
