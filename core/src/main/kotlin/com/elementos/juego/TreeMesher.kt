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

    /** Cuadro de hojas/agujas. o = origen, (ux,uy,uz) = ancho, (vx,vy,vz) = alto (hacia la punta). cell: 0 hoja, 1 pino, 2 pasto, 3 hojarasca */
    fun card(b: MeshBuf, ox_: Float, oy_: Float, oz_: Float, ux: Float, uy: Float, uz: Float, vx: Float, vy: Float, vz: Float,
             nx: Float, ny: Float, nz: Float, cell: Int, sway: Float, ao0: Float, ao1: Float) {
        val u0 = (cell and 1) * 0.5f + 0.004f; val u1 = u0 + 0.492f
        val v0 = (cell shr 1) * 0.5f + 0.004f; val v1 = v0 + 0.492f
        val a = vtx(b, ox_ - ux * 0.5f, oy_ - uy * 0.5f, oz_ - uz * 0.5f, nx, ny, nz, u0, v1, sway * 0.25f, ao0)
        val bb = vtx(b, ox_ + ux * 0.5f, oy_ + uy * 0.5f, oz_ + uz * 0.5f, nx, ny, nz, u1, v1, sway * 0.25f, ao0)
        val c = vtx(b, ox_ - ux * 0.5f + vx, oy_ - uy * 0.5f + vy, oz_ - uz * 0.5f + vz, nx, ny, nz, u0, v0, sway, ao1)
        val d = vtx(b, ox_ + ux * 0.5f + vx, oy_ + uy * 0.5f + vy, oz_ + uz * 0.5f + vz, nx, ny, nz, u1, v0, sway, ao1)
        b.tri(a, bb, c); b.tri(bb, d, c)
    }

    /** Mata de pasto en coordenadas del mundo (dos cuadros cruzados). */
    fun tuft(b: MeshBuf, x: Float, y: Float, z: Float, w: Float, h: Float, yaw: Float, hueV: Float, seed: Int) {
        ox = 0f; oy = 0f; oz = 0f; sc = 1f; cy = 1f; sy = 0f; charred = 0f; hue = hueV
        val c = MathUtils.cos(yaw); val s = MathUtils.sin(yaw)
        for (k in 0..1) {
            val ca = if (k == 0) c else -s; val sa = if (k == 0) s else c
            card(b, x, y - 0.04f, z, ca * w, 0f, sa * w, 0f, h, 0f, 0f, 1f, 0f, 2, 1f, 0.5f, 1f)
        }
    }

    private fun rndDir(r: Random, out: FloatArray) {
        var x = r.nextFloat() * 2f - 1f; var y = (r.nextFloat() * 2f - 1f) * 0.6f; var z = r.nextFloat() * 2f - 1f
        val l = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(0.001f)
        out[0] = x / l; out[1] = y / l; out[2] = z / l
    }

    /** Follaje de hojas sueltas dentro de una copa esferica. */
    private fun leafCards(card: MeshBuf, cx: Float, cyy: Float, cz: Float, rad: Float, n: Int, rnd: Random, size: Float) {
        val d = FloatArray(3)
        for (i in 0 until n) {
            rndDir(rnd, d)
            val rr = rad * (0.55f + 0.5f * rnd.nextFloat())
            val px = cx + d[0] * rr; val py = cyy + d[1] * rr * 0.85f; val pz = cz + d[2] * rr
            // orientacion al azar
            val vx = rnd.nextFloat() * 2f - 1f; val vy = rnd.nextFloat() * 1.2f - 0.3f; val vz = rnd.nextFloat() * 2f - 1f
            val vl = kotlin.math.sqrt(vx * vx + vy * vy + vz * vz).coerceAtLeast(0.001f)
            val s = size * (0.8f + 0.5f * rnd.nextFloat())
            val vxn = vx / vl; val vyn = vy / vl; val vzn = vz / vl
            // ancho: perpendicular a v y al eje vertical
            var uxx = -vzn; var uzz = vxn
            val ul = kotlin.math.sqrt(uxx * uxx + uzz * uzz).coerceAtLeast(0.001f)
            uxx /= ul; uzz /= ul
            val ao = (0.45f + 0.55f * (d[1] * 0.5f + 0.5f)) * (0.7f + 0.3f * (py / treeH).coerceIn(0f, 1f))
            card(card, px - vxn * s * 0.4f, py - vyn * s * 0.4f, pz - vzn * s * 0.4f, uxx * s, 0f, uzz * s, vxn * s, vyn * s, vzn * s,
                d[0] * 0.7f, 0.6f + d[1] * 0.3f, d[2] * 0.7f, 0, (py / treeH).coerceIn(0f, 1f), ao * 0.9f, ao)
        }
    }

    fun add(bark: MeshBuf, leaf: MeshBuf, cards: MeshBuf, t: Tree) {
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
            // ramas con agujas
            for (k in 0..5) {
                val yb = 1.3f + k * 0.95f
                val rr = 2.6f * (1f - k * 0.15f)
                val m = if (k == 5) 5 else 9
                for (j in 0 until m) {
                    val a = (j + rnd.nextFloat() * 0.6f) * MathUtils.PI2 / m + k * 0.7f
                    val ca = MathUtils.cos(a); val sa = MathUtils.sin(a)
                    val len = rr * (0.85f + 0.3f * rnd.nextFloat())
                    val wd = len * 0.8f
                    val ao = 0.55f + 0.4f * (yb / treeH)
                    card(cards, ca * 0.35f, yb + 0.15f, sa * 0.35f, -sa * wd, 0f, ca * wd, ca * len, -0.55f - 0.2f * rnd.nextFloat(), sa * len,
                        ca * 0.5f, 0.85f, sa * 0.5f, 1, (yb / treeH).coerceIn(0f, 1f), ao * 0.85f, ao)
                }
            }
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
            leafCards(cards, bx, 3.9f, 0f, 2.7f, 46, rnd, 1.9f)
            for (k in 0..2) {
                val a = rnd.nextFloat() * MathUtils.PI2
                leafCards(cards, bx + MathUtils.cos(a) * 1.5f, 3.6f + rnd.nextFloat() * 1.0f, MathUtils.sin(a) * 1.5f, 1.9f, 14, rnd, 1.7f)
            }
        }
    }
}
