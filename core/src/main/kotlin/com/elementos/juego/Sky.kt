package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Disposable

/** Cupula de cielo con degradado, sol y nubes procedurales en movimiento. */
class Sky : Disposable {
    private val mesh: Mesh
    private val shader = Lighting.compile(VS, FS)
    private var time = 0f

    init {
        val lat = 16
        val lon = 32
        val r = 500f
        val verts = FloatArray((lat + 1) * (lon + 1) * 3)
        var k = 0
        for (i in 0..lat) {
            val th = MathUtils.PI * i / lat
            for (j in 0..lon) {
                val ph = MathUtils.PI2 * j / lon
                verts[k++] = r * MathUtils.sin(th) * MathUtils.cos(ph)
                verts[k++] = r * MathUtils.cos(th)
                verts[k++] = r * MathUtils.sin(th) * MathUtils.sin(ph)
            }
        }
        val idx = ShortArray(lat * lon * 6)
        var p = 0
        for (i in 0 until lat) for (j in 0 until lon) {
            val a = i * (lon + 1) + j; val b = a + 1; val c = a + lon + 1; val d = c + 1
            idx[p++] = a.toShort(); idx[p++] = c.toShort(); idx[p++] = b.toShort()
            idx[p++] = b.toShort(); idx[p++] = c.toShort(); idx[p++] = d.toShort()
        }
        mesh = Mesh(true, verts.size / 3, idx.size, VertexAttribute.Position())
        mesh.setVertices(verts)
        mesh.setIndices(idx)
    }

    fun render(cam: Camera, light: Lighting, dt: Float) {
        time += dt
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        shader.bind()
        shader.setUniformMatrix("u_projView", cam.combined)
        shader.setUniformf("u_time", time)
        light.apply(shader, cam)
        mesh.render(shader, GL20.GL_TRIANGLES)
        Gdx.gl.glDepthMask(true)
    }

    override fun dispose() {
        mesh.dispose()
        shader.dispose()
    }
}

private const val VS = """
attribute vec3 a_position;
uniform mat4 u_projView;
uniform vec3 u_camPos;
varying vec3 v_dir;
void main() {
    v_dir = a_position;
    gl_Position = u_projView * vec4(a_position + u_camPos, 1.0);
}
"""

private const val FS = """
uniform vec3 u_sunDir;
uniform vec3 u_sunColor;
uniform vec3 u_skyTop;
uniform vec3 u_skyHorizon;
uniform float u_time;
varying vec3 v_dir;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}
float fbm(vec2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) { s += noise(p) * a; p *= 2.03; a *= 0.5; }
    return s;
}

void main() {
    vec3 d = normalize(v_dir);
    float y = d.y;
    vec3 col = mix(u_skyHorizon, u_skyTop, pow(clamp(y, 0.0, 1.0), 0.55));
    col = mix(col, u_skyHorizon * 0.92, smoothstep(0.0, -0.2, y));

    float s = max(dot(d, u_sunDir), 0.0);
    col += u_sunColor * (pow(s, 900.0) * 6.0 + pow(s, 12.0) * 0.22);

    if (y > 0.0) {
        vec2 p = d.xz / (y + 0.12) * 1.3 + vec2(u_time * 0.012, u_time * 0.004);
        float c = fbm(p);
        float cl = smoothstep(0.48, 0.78, c) * smoothstep(0.0, 0.18, y);
        vec3 cloud = mix(vec3(0.78, 0.80, 0.84), vec3(1.0), smoothstep(0.5, 0.9, c)) + u_sunColor * pow(s, 6.0) * 0.3;
        col = mix(col, cloud, cl * 0.85);
    }
    gl_FragColor = vec4(col, 1.0);
}
"""
