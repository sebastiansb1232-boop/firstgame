package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Capa del personaje: tela simulada con integracion de Verlet (viento, gravedad y colision con el cuerpo). */
class Cape(private val terrain: Terrain) : Disposable {
    private val cols = 4
    private val rows = 7
    private val n = cols * rows
    private val px = FloatArray(n * 3)
    private val pp = FloatArray(n * 3)
    private val verts = FloatArray(n * 8)
    private val mesh: Mesh
    private val shader = Lighting.compile(VS, FS)
    private var init = false
    private val vRest = 0.125f
    var colorA = Color(0.7f, 0.1f, 0.05f, 1f)
    var colorB = Color(1f, 0.5f, 0.1f, 1f)
    private val tmp = Vector3()
    private val inv = Matrix4()
    private val a0 = Vector3()
    private val a1 = Vector3()

    init {
        val idx = ShortArray((cols - 1) * (rows - 1) * 6)
        var p = 0
        for (j in 0 until rows - 1) for (i in 0 until cols - 1) {
            val a = j * cols + i; val b = a + 1; val c = a + cols; val d = c + 1
            idx[p++] = a.toShort(); idx[p++] = c.toShort(); idx[p++] = b.toShort()
            idx[p++] = b.toShort(); idx[p++] = c.toShort(); idx[p++] = d.toShort()
        }
        mesh = Mesh(false, n, idx.size, VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.TexCoords(0))
        mesh.setIndices(idx)
    }

    /** left/right: anclajes en hombros (mundo). chest: matriz del torso. wind: viento + movimiento. */
    fun update(dt: Float, left: Vector3, right: Vector3, chest: Matrix4, windX: Float, windZ: Float, gustX: Float, gustZ: Float) {
        if (dt <= 0f) return
        val h = dt.coerceAtMost(1f / 30f)
        // fila 0 anclada
        for (i in 0 until cols) {
            val t = i / (cols - 1f)
            val x = lerp(left.x, right.x, t); val y = lerp(left.y, right.y, t); val z = lerp(left.z, right.z, t)
            if (!init) {
                for (j in 0 until rows) {
                    val k = (j * cols + i) * 3
                    px[k] = x; px[k + 1] = y - j * vRest; px[k + 2] = z
                    pp[k] = px[k]; pp[k + 1] = px[k + 1]; pp[k + 2] = px[k + 2]
                }
            } else {
                val k = i * 3
                px[k] = x; px[k + 1] = y; px[k + 2] = z
                pp[k] = x; pp[k + 1] = y; pp[k + 2] = z
            }
        }
        init = true
        inv.set(chest).inv()
        val flutter = (Gdx.graphics.frameId % 1000) * 0.01f
        for (j in 1 until rows) for (i in 0 until cols) {
            val k = (j * cols + i) * 3
            val vx = (px[k] - pp[k]) * 0.985f; val vy = (px[k + 1] - pp[k + 1]) * 0.985f; val vz = (px[k + 2] - pp[k + 2]) * 0.985f
            pp[k] = px[k]; pp[k + 1] = px[k + 1]; pp[k + 2] = px[k + 2]
            val turb = 0.6f + 0.4f * kotlin.math.sin(flutter * 6f + j * 1.3f + i * 0.9f)
            px[k] += vx + (windX * turb + gustX) * h * h * 3f
            px[k + 1] += vy - 9f * h * h
            px[k + 2] += vz + (windZ * turb + gustZ) * h * h * 3f
        }
        repeat(5) {
            for (j in 0 until rows) for (i in 0 until cols) {
                val k = (j * cols + i) * 3
                if (i + 1 < cols) link(k, k + 3, 0.2f, j == 0, j == 0)
                if (j + 1 < rows) link(k, k + cols * 3, vRest, j == 0, false)
            }
            // colision con el cuerpo y el suelo
            for (j in 1 until rows) for (i in 0 until cols) {
                val k = (j * cols + i) * 3
                tmp.set(px[k], px[k + 1], px[k + 2]).mul(inv)
                if (kotlin.math.abs(tmp.x) < 0.34f && tmp.y > -0.9f && tmp.y < 0.4f && tmp.z > -0.16f) {
                    tmp.z = -0.16f
                    tmp.mul(chest)
                    px[k] = tmp.x; px[k + 1] = tmp.y; px[k + 2] = tmp.z
                }
                val g = terrain.heightAt(px[k], px[k + 2]) + 0.06f
                if (px[k + 1] < g) px[k + 1] = g
            }
        }
        // malla
        for (j in 0 until rows) for (i in 0 until cols) {
            val k = j * cols + i
            val o = k * 8
            verts[o] = px[k * 3]; verts[o + 1] = px[k * 3 + 1]; verts[o + 2] = px[k * 3 + 2]
            val iu = if (i + 1 < cols) k + 1 else k - 1
            val jv = if (j + 1 < rows) k + cols else k - cols
            a0.set(px[iu * 3] - px[k * 3], px[iu * 3 + 1] - px[k * 3 + 1], px[iu * 3 + 2] - px[k * 3 + 2])
            a1.set(px[jv * 3] - px[k * 3], px[jv * 3 + 1] - px[k * 3 + 1], px[jv * 3 + 2] - px[k * 3 + 2])
            if (i + 1 >= cols) a0.scl(-1f)
            if (j + 1 >= rows) a1.scl(-1f)
            tmp.set(a1).crs(a0).nor()
            verts[o + 3] = tmp.x; verts[o + 4] = tmp.y; verts[o + 5] = tmp.z
            verts[o + 6] = i / (cols - 1f); verts[o + 7] = j / (rows - 1f)
        }
        mesh.setVertices(verts)
    }

    private fun link(a: Int, b: Int, rest: Float, pinA: Boolean, pinB: Boolean) {
        if (pinA && pinB) return
        val dx = px[b] - px[a]; val dy = px[b + 1] - px[a + 1]; val dz = px[b + 2] - px[a + 2]
        val d = sqrt(dx * dx + dy * dy + dz * dz)
        if (d < 1e-5f) return
        val diff = (d - rest) / d
        val sa = if (pinA) 0f else if (pinB) 1f else 0.5f
        val sb = if (pinB) 0f else if (pinA) 1f else 0.5f
        px[a] += dx * diff * sa; px[a + 1] += dy * diff * sa; px[a + 2] += dz * diff * sa
        px[b] -= dx * diff * sb; px[b + 1] -= dy * diff * sb; px[b + 2] -= dz * diff * sb
    }

    fun render(cam: Camera, light: Lighting) {
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        shader.bind()
        shader.setUniformMatrix("u_projView", cam.combined)
        light.apply(shader, cam)
        shader.setUniformf("u_colA", colorA.r, colorA.g, colorA.b)
        shader.setUniformf("u_colB", colorB.r, colorB.g, colorB.b)
        mesh.render(shader, GL20.GL_TRIANGLES)
    }

    override fun dispose() { mesh.dispose(); shader.dispose() }
}

private const val VS = """
attribute vec3 a_position;
attribute vec3 a_normal;
attribute vec2 a_texCoord0;
uniform mat4 u_projView;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec2 v_uv;
void main() {
    v_pos = a_position;
    v_normal = a_normal;
    v_uv = a_texCoord0;
    gl_Position = u_projView * vec4(a_position, 1.0);
}
"""

private const val FS = """
uniform vec3 u_colA;
uniform vec3 u_colB;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec2 v_uv;
void main() {
    vec3 n = normalize(v_normal);
    if (!gl_FrontFacing) n = -n;
    float hem = smoothstep(0.82, 0.95, v_uv.y);
    float edge = smoothstep(0.0, 0.07, v_uv.x) * smoothstep(1.0, 0.93, v_uv.x);
    vec3 c = mix(u_colA, u_colB, max(hem, 1.0 - edge));
    c *= 0.9 + 0.1 * sin(v_uv.x * 40.0 + v_uv.y * 6.0);
    float diff = max(dot(n, u_sunDir), 0.0) + 0.35 * max(dot(-n, u_sunDir), 0.0);
    vec3 amb = mix(u_groundAmb, u_skyAmb, n.y * 0.5 + 0.5);
    vec3 col = c * (amb + u_sunColor * diff + plights(v_pos, n));
    gl_FragColor = vec4(applyFog(col, v_pos), 1.0);
}
"""
