package com.elementos.juego

import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Seccion de un volumen: altura (eje del loft), semiejes x/z y desplazamiento en z. */
class Sec(val t: Float, val rx: Float, val rz: Float, val cz: Float = 0f, val cx: Float = 0f)

/**
 * Constructor de mallas suaves para el cuerpo: volumenes por secciones (loft), elipsoides y
 * piezas orientadas, todo en una sola malla con normales suaves. Asi el personaje deja de ser
 * un conjunto de cilindros y esferas y pasa a tener musculos, hombros, mano con dedos, cara, etc.
 */
class BodyMesh {
    private val v = ArrayList<Float>()
    private val idx = ArrayList<Short>()
    private val tmp = Vector3()

    private fun addVertex(m: Matrix4?, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
        tmp.set(x, y, z); if (m != null) tmp.mul(m)
        v += tmp.x; v += tmp.y; v += tmp.z
        tmp.set(nx, ny, nz)
        if (m != null) { tmp.rot(m) }
        tmp.nor()
        v += tmp.x; v += tmp.y; v += tmp.z
    }

    /** Volumen lofteado a lo largo de Y. Los extremos con radio ~0 quedan cerrados. */
    fun loft(secs: List<Sec>, seg: Int = 20, m: Matrix4? = null): BodyMesh {
        val base = v.size / 6
        val n = secs.size
        for (i in 0 until n) {
            val s = secs[i]
            val p = secs[(i - 1).coerceAtLeast(0)]
            val q = secs[(i + 1).coerceAtMost(n - 1)]
            val dt = q.t - p.t
            val drx = (q.rx - p.rx) / dt; val drz = (q.rz - p.rz) / dt
            val dcz = (q.cz - p.cz) / dt; val dcx = (q.cx - p.cx) / dt
            for (k in 0..seg) {
                val a = k.toFloat() / seg * 6.2831855f
                val ca = cos(a); val sa = sin(a)
                val px = s.cx + s.rx * ca; val pz = s.cz + s.rz * sa
                // tangente del anillo x tangente a lo largo del eje
                val ax = -s.rx * sa; val az = s.rz * ca
                val bx = drx * ca + dcx; val by = 1f; val bz = drz * sa + dcz
                // n = a x b   (a.y = 0)
                var nx = (0f * bz - az * by); var ny = (az * bx - ax * bz); var nz = (ax * by - 0f * bx)
                if (s.rx < 1e-4f || s.rz < 1e-4f) { nx = 0f; ny = if (i == 0) -1f else 1f; nz = 0f }
                else {
                    // asegurar que apunta hacia fuera
                    if (nx * ca / s.rx + nz * sa / s.rz < 0f) { nx = -nx; ny = -ny; nz = -nz }
                }
                addVertex(m, px, s.t, pz, nx, ny, nz)
            }
        }
        for (i in 0 until n - 1) for (k in 0 until seg) {
            val a = base + i * (seg + 1) + k
            val b = a + 1
            val c = a + seg + 1
            val d = c + 1
            idx += a.toShort(); idx += c.toShort(); idx += b.toShort()
            idx += b.toShort(); idx += c.toShort(); idx += d.toShort()
        }
        return this
    }

    /** Elipsoide centrado en (cx,cy,cz). */
    fun ellipsoid(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, m: Matrix4? = null, seg: Int = 14, rings: Int = 10): BodyMesh {
        val secs = ArrayList<Sec>()
        for (i in 0..rings) {
            val a = Math.PI.toFloat() * i / rings
            val y = -cos(a); val r = sin(a)
            secs += Sec(cy + y * ry, (rx * r).coerceAtLeast(if (i == 0 || i == rings) 0f else 1e-3f), (rz * r).coerceAtLeast(if (i == 0 || i == rings) 0f else 1e-3f), cz, cx)
        }
        return loft(secs, seg, m)
    }

    /** Pieza lofteada de longitud len en direccion (dir) desde el punto from. */
    fun limb(from: Vector3, dir: Vector3, secs: List<Sec>, seg: Int = 12, m: Matrix4? = null): BodyMesh {
        val mm = Matrix4()
        val q = com.badlogic.gdx.math.Quaternion()
        val d = Vector3(dir).nor()
        if (d.y < -0.9999f) q.setFromAxis(1f, 0f, 0f, 180f) else q.setFromCross(Vector3.Y, d)
        mm.set(from, q)
        if (m != null) mm.mulLeft(m)
        return loft(secs, seg, mm)
    }

    fun toModel(mat: Material): Model {
        val vs = FloatArray(v.size) { v[it] }
        val ix = ShortArray(idx.size) { idx[it] }
        val mesh = Mesh(true, vs.size / 6, ix.size, VertexAttributes(VertexAttribute.Position(), VertexAttribute.Normal()))
        mesh.setVertices(vs); mesh.setIndices(ix)
        val mb = ModelBuilder()
        mb.begin()
        mb.part("b", mesh, GL20.GL_TRIANGLES, mat)
        return mb.end()
    }

    companion object {
        fun profile(vararg t: Float): List<Sec> {
            // t: grupos de (t, rx, rz)
            val out = ArrayList<Sec>()
            var i = 0
            while (i < t.size) { out += Sec(t[i], t[i + 1], t[i + 2]); i += 3 }
            return out
        }
    }
}
