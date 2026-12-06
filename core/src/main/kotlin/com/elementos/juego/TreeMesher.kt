package com.elementos.juego

import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.FloatArray as GdxFloats
import com.badlogic.gdx.utils.ShortArray as GdxShorts
import java.util.Random

/** Buffer de malla con formato de arbol: pos3 normal3 uv2 + a_p(sway, ao, quemado, matiz). */
class MeshBuf {
    val v = GdxFloats(8192)
    val i = GdxShorts(8192)
    var count = 0
    fun tri(a: Int, b: Int, c: Int) { i.add(a.toShort()); i.add(b.toShort()); i.add(c.toShort()) }
    fun toMesh(): Mesh? {
        if (count == 0) return null
        val m = Mesh(true, count, i.size,
            VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.TexCoords(0),
            VertexAttribute(VertexAttributes.Usage.Generic, 4, "a_p"))
        m.setVertices(v.items, 0, v.size)
        m.setIndices(i.items, 0, i.size)
        return m
    }
}

/** Genera pinos, arboles frondosos y troncos quemados como malla (varios arboles por chunk en una sola malla). */
object TreeMesher {
    private var ox = 0f; private var oy = 0f; private var oz = 0f
    private var sc = 1f; private var cy = 1f; private var sy = 0f
    private var treeH = 8f; private var charred = 0f; private var hue = 0f

    private fun vtx(b: MeshBuf, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float,
                    u: Float, v: Float, sway: Float, ao: Float): Int {
        val lx = x * sc; val ly = y * sc; val lz = z * sc
        val a = b.v
        a.add(ox + lx * cy + lz * sy); a.add(oy + ly); a.add(oz - lx * sy + lz * cy)
        a.add(nx * cy + nz * sy); a.add(ny); a.add(-nx * sy + nz * cy)
        a.add(u); a.add(v)
        a.add(sway); a.add(ao); a.add(charred); a.add(hue)
        return b.count++
    }

    private fun tube(b: MeshBuf, y0: Float, y1: Float, r0: Float, r1: Float, segs: Int, rows: Int, bx: Float, bz: Float) {
        val base = b.count
        for (row in 0..rows) {
            val t = row / rows.toFloat()
            val y = lerp(y0, y1, t); val r = lerp(r0, r1, t)
            val xo = bx * t * t; val zo = bz * t * t
            for (s in 0..segs) {
                val a = s / segs.toFloat() * MathUtils.PI2
                val c = MathUtils.cos(a); val sn = MathUtils.sin(a)
                vtx(b, xo + c * r, y, zo + sn * r, c, 0.15f, sn, s / segs.toFloat() * 2f, y * 0.45f,
                    (y / treeH).coerceIn(0f, 1f) * 0.5f, 0.55f + 0.45f * t)
            }
        }
        for (row in 0 until rows) for (s in 0 until segs) {
            val a = base + row * (segs + 1) + s
            b.tri(a, a + segs + 1, a + 1); b.tri(a + 1, a + segs + 1, a + segs + 2)
        }
    }

    private fun cone(b: MeshBuf, yBase: Float, h: Float, r: Float, segs: Int, rnd: Random) {
        val noise = FloatArray(segs) { rnd.nextFloat() }
        val ring = IntArray(segs + 1)
        for (s in 0..segs) {
            val ss = s % segs
            val a = ss * MathUtils.PI2 / segs
            val rr = r * (0.82f + 0.36f * noise[ss])
            val c = MathUtils.cos(a); val sn = MathUtils.sin(a)
            val x = c * rr; val z = sn * rr
            val y = yBase - 0.25f * noise[ss]
            val nl = 1f / kotlin.math.sqrt(h * h + rr * rr)
            ring[s] = vtx(b, x, y, z, c * h * nl, rr * nl, sn * h * nl, x * 0.28f + y * 0.1f, z * 0.28f + y * 0.1f,
                (y / treeH).coerceIn(0f, 1f), 0.5f * (0.6f + 0.4f * y / treeH))
        }
        for (s in 0 until segs) {
            val a = (s + 0.5f) * MathUtils.PI2 / segs
            val nl = 1f / kotlin.math.sqrt(h * h + r * r)
            val apex = vtx(b, 0f, yBase + h, 0f, MathUtils.cos(a) * h * nl, r * nl, MathUtils.sin(a) * h * nl,
                0.3f + yBase * 0.1f, 0.3f + yBase * 0.1f, ((yBase + h) / treeH).coerceIn(0f, 1f), 0.6f + 0.4f * (yBase + h) / treeH)
            b.tri(ring[s], ring[s + 1], apex)
        }
    }

    private fun blob(b: MeshBuf, cx: Float, cyy: Float, cz: Float, r: Float, seed: Int) {
        val rings = 5; val segs = 9
        val base = b.count
        for (i in 0..rings) {
            val th = MathUtils.PI * i / rings
            for (j in 0..segs) {
                val ph = MathUtils.PI2 * j / segs
                val nx = MathUtils.sin(th) * MathUtils.cos(ph)
                val ny = MathUtils.cos(th)
                val nz = MathUtils.sin(th) * MathUtils.sin(ph)
                val d = 0.82f + 0.36f * Noise.value(nx * 2.3f + seed, nz * 2.3f + ny * 1.9f, seed)
                val x = cx + nx * r * d; val y = cyy + ny * r * d * 0.85f; val z = cz + nz * r * d
                vtx(b, x, y, z, nx, ny, nz, x * 0.3f + y * 0.12f, z * 0.3f + y * 0.12f,
                    (y / treeH).coerceIn(0f, 1f), (0.42f + 0.58f * (ny * 0.5f + 0.5f)) * (0.65f + 0.35f * y / treeH))
            }
        }
        for (i in 0 until rings) for (j in 0 until segs) {
            val a = base + i * (segs + 1) + j
            b.tri(a, a + segs + 1, a + 1); b.tri(a + 1, a + segs + 1, a + segs + 2)
        }
    }

    fun add(bark: MeshBuf, leaf: MeshBuf, t: Tree) {
        ox = t.x; oy = t.y; oz = t.z; sc = t.scale
        val yaw = (t.seed and 1023) / 1023f * MathUtils.PI2
        cy = MathUtils.cos(yaw); sy = MathUtils.sin(yaw)
        val rnd = Random(t.seed.toLong())
        hue = rnd.nextFloat()
        val burnt = t.state == 2
        charred = if (burnt) 1f else 0f
        if (t.kind == 0) {
            treeH = 8f
            val bend = (rnd.nextFloat() - 0.5f) * 0.3f
            if (burnt) { tube(bark, -0.3f, 3.4f, 0.32f, 0.12f, 7, 3, bend, 0f); return }
            tube(bark, -0.3f, 4.6f, 0.32f, 0.12f, 7, 3, bend, 0f)
            for (k in 0..4) cone(leaf, 1.6f + k * 1.05f, 2.1f - k * 0.13f, 2.5f * (1f - k * 0.17f), 10, rnd)
        } else {
            treeH = 6.5f
            val bx = (rnd.nextFloat() - 0.5f) * 0.6f
            if (burnt) { tube(bark, -0.3f, 3.0f, 0.42f, 0.16f, 7, 3, bx, 0f); return }
            tube(bark, -0.3f, 3.6f, 0.44f, 0.2f, 7, 3, bx, 0f)
            blob(leaf, bx, 3.9f, 0f, 2.3f, t.seed)
            for (k in 0..2) {
                val a = rnd.nextFloat() * MathUtils.PI2
                blob(leaf, bx + MathUtils.cos(a) * 1.4f, 3.4f + rnd.nextFloat() * 1.2f, MathUtils.sin(a) * 1.4f, 1.6f + rnd.nextFloat() * 0.4f, t.seed + k + 1)
            }
        }
    }
}
