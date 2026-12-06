package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.utils.Disposable

/** Superficie del lago: olas animadas, reflejo del cielo (Fresnel), brillo del sol y espuma en la orilla. */
class Water(terrain: Terrain) : Disposable {
    private val mesh: Mesh
    private val shader = Lighting.compile(VS, FS)
    private var time = 0f

    init {
        val n = 56
        val ext = Terrain.LAKE_R * 1.7f
        val cx = Terrain.LAKE_CENTER.x
        val cz = Terrain.LAKE_CENTER.y
        val verts = FloatArray(n * n * 4)
        for (j in 0 until n) for (i in 0 until n) {
            val x = cx - ext + 2f * ext * i / (n - 1)
            val z = cz - ext + 2f * ext * j / (n - 1)
            val k = (j * n + i) * 4
            verts[k] = x; verts[k + 1] = Terrain.WATER; verts[k + 2] = z
            verts[k + 3] = Terrain.WATER - terrain.heightAt(x, z)
        }
        val idx = ShortArray((n - 1) * (n - 1) * 6)
        var p = 0
        for (j in 0 until n - 1) for (i in 0 until n - 1) {
            val a = j * n + i; val b = a + 1; val c = a + n; val d = c + 1
            idx[p++] = a.toShort(); idx[p++] = c.toShort(); idx[p++] = b.toShort()
            idx[p++] = b.toShort(); idx[p++] = c.toShort(); idx[p++] = d.toShort()
        }
        mesh = Mesh(true, n * n, idx.size, VertexAttribute.Position(),
            VertexAttribute(VertexAttributes.Usage.Generic, 1, "a_depth"))
        mesh.setVertices(verts)
        mesh.setIndices(idx)
    }

    fun render(cam: Camera, light: Lighting, dt: Float) {
        time += dt
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shader.bind()
        shader.setUniformMatrix("u_projView", cam.combined)
        shader.setUniformf("u_time", time)
        light.apply(shader, cam)
        mesh.render(shader, GL20.GL_TRIANGLES)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    override fun dispose() {
        mesh.dispose()
        shader.dispose()
    }
}

private const val VS = """
attribute vec3 a_position;
attribute float a_depth;
uniform mat4 u_projView;
varying vec3 v_pos;
varying float v_depth;
void main() {
    v_pos = a_position;
    v_depth = a_depth;
    gl_Position = u_projView * vec4(a_position, 1.0);
}
"""

private const val FS = """
uniform float u_time;
uniform vec3 u_camPos;
uniform vec3 u_sunDir;
uniform vec3 u_sunColor;
uniform vec3 u_skyTop;
uniform vec3 u_skyHorizon;
uniform vec3 u_fogColor;
uniform float u_fogK;
varying vec3 v_pos;
varying float v_depth;

vec2 wave(vec2 p, vec2 dir, float freq, float speed, float amp) {
    return dir * cos(dot(p, dir) * freq + u_time * speed) * amp;
}

void main() {
    vec2 p = v_pos.xz;
    vec2 g = vec2(0.0);
    g += wave(p, vec2(0.8, 0.6), 0.9, 1.6, 0.10);
    g += wave(p, vec2(-0.5, 0.85), 1.7, 2.1, 0.06);
    g += wave(p, vec2(0.3, -0.95), 3.1, 2.9, 0.035);
    g += wave(p, vec2(-0.9, -0.4), 5.3, 3.7, 0.02);
    g += wave(p, vec2(0.6, -0.8), 9.1, 5.1, 0.012);
    vec3 n = normalize(vec3(-g.x, 1.0, -g.y));

    vec3 v = normalize(u_camPos - v_pos);
    float fres = 0.02 + 0.98 * pow(1.0 - max(dot(n, v), 0.0), 5.0);
    vec3 r = reflect(-v, n);
    vec3 sky = mix(u_skyHorizon, u_skyTop, clamp(r.y * 1.6, 0.0, 1.0));

    float dep = clamp(v_depth / 5.0, 0.0, 1.0);
    vec3 shallow = vec3(0.10, 0.30, 0.28);
    vec3 deep = vec3(0.02, 0.09, 0.13);
    vec3 body = mix(shallow, deep, dep) * (0.5 + 0.5 * max(u_sunDir.y, 0.0));
    vec3 col = mix(body, sky, fres);
    float spec = pow(max(dot(r, u_sunDir), 0.0), 220.0) * 2.5;
    col += u_sunColor * spec;

    float alpha = clamp(0.30 + dep * 0.65 + fres * 0.4, 0.0, 0.96);
    float foam = (1.0 - smoothstep(0.0, 0.4, v_depth)) * (0.55 + 0.45 * sin(u_time * 2.0 + p.x * 0.7 + p.y * 0.5));
    col = mix(col, vec3(0.92, 0.95, 0.97), foam * 0.55);
    alpha = max(alpha, foam * 0.7);

    vec3 d = v_pos - u_camPos;
    float f = clamp(dot(d, d) * u_fogK, 0.0, 1.0);
    col = mix(col, u_fogColor, f);
    gl_FragColor = vec4(col, alpha);
}
"""
