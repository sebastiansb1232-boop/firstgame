package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import java.util.Random
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class Tree(val id: Long, val x: Float, val z: Float, val scale: Float, val kind: Int, val seed: Int) {
    var y = 0f
    /** 0 = vivo, 1 = ardiendo, 2 = quemado (solo tronco), 3 = destruido */
    var state = 0
    var burnT = 0f
    val height get() = (if (kind == 0) 8f else 6.5f) * scale
    val radius get() = (if (kind == 0) 0.32f else 0.44f) * scale
}

class Collider(val x: Float, val z: Float, val r: Float, val h: Float, val tree: Tree? = null)

/** Deformacion del jugador en un vertice de la rejilla global de 2 m. */
class Vtx(var dh: Float = 0f, var scorch: Float = 0f, var wet: Float = 0f)

class Chunk(val cx: Int, val cz: Int) {
    var lod = -1
    var res = 0
    var heights = FloatArray(0)
    var ground: Mesh? = null
    var water: Mesh? = null
    var bark: Mesh? = null
    var leaf: Mesh? = null
    var card: Mesh? = null
    var grass: Mesh? = null
    var grassStamp = -99f
    var dirty = false
    var treesDirty = false
    var lastBuild = -10f
    var minY = 0f
    var maxY = 0f
    var hasTrees = false
    var hasBoulders = false
    val boulders = ArrayList<ModelInstance>()
    val colliders = ArrayList<Collider>()

    fun disposeMeshes() {
        ground?.dispose(); ground = null
        water?.dispose(); water = null
        bark?.dispose(); bark = null
        leaf?.dispose(); leaf = null
        card?.dispose(); card = null
        grass?.dispose(); grass = null
    }
}

/**
 * Terreno infinito por chunks de 64 m con 3 niveles de detalle (2 m, 8 m y 16 m), faldones para evitar
 * grietas, sombras de montañas/arboles horneadas, lagos con agua animada y deformacion permanente
 * (crateres, muros de tierra, quemaduras, humedad).
 */
class Terrain(private val tex: TextureBank, private val rockModel: Model) : Disposable {

    companion object {
        const val SIZE = 64f
        const val G = 2f
        const val WATER = WorldGen.WATER
        val LAKE_CENTER: Vector2 = WorldGen.LAKE_CENTER
        private val CELLS = intArrayOf(32, 8, 4)
        private val SKIRT = floatArrayOf(2.5f, 7f, 12f)
        private val T0: Float get() = Quality.t0
        private const val T1 = 7.5f
        private const val T2 = 11.5f
        const val MAX_RIPPLES = 6
    }

    val chunks = HashMap<Long, Chunk>()
    private val deform = HashMap<Long, Vtx>()
    private val treeStates = HashMap<Long, Int>()
    private val treeCache = HashMap<Long, ArrayList<Tree>>()
    private val groundShader = Lighting.compile(GROUND_VS, GROUND_FS)
    private val treeShader = Lighting.compile(TREE_VS, TREE_FS)
    private val waterShader = Lighting.compile(WATER_VS, WATER_FS)
    var treeListener: ((Tree) -> Unit)? = null
    private var time = 0f
    private val jobs = ArrayList<Chunk>()
    private val sunXZ = Vector2(-0.62f, 0.40f).nor()
    var wetTimer = 0f
    var chunksBuilt = 0

    private fun key(a: Int, b: Int) = (a.toLong() shl 32) or (b.toLong() and 0xffffffffL)

    // ------------------------------------------------------------------ alturas

    private fun dhAt(ix: Int, iz: Int) = deform[key(ix, iz)]?.dh ?: 0f
    private fun gridHeight(ix: Int, iz: Int) = WorldGen.base(ix * G, iz * G) + dhAt(ix, iz)

    /** Altura exacta (base + deformacion) interpolada con la misma triangulacion de la malla. */
    fun groundExact(x: Float, z: Float): Float {
        val fx = x / G; val fz = z / G
        val ix = floor(fx).toInt(); val iz = floor(fz).toInt()
        val tx = fx - ix; val tz = fz - iz
        val a = gridHeight(ix, iz); val b = gridHeight(ix + 1, iz)
        val c = gridHeight(ix, iz + 1); val d = gridHeight(ix + 1, iz + 1)
        return if (tx + tz <= 1f) a + (b - a) * tx + (c - a) * tz else d + (c - d) * (1f - tx) + (b - d) * (1f - tz)
    }

    fun heightAt(x: Float, z: Float): Float {
        val cx = floor(x / SIZE).toInt(); val cz = floor(z / SIZE).toInt()
        val c = chunks[key(cx, cz)]
        if (c != null && c.lod == 0 && !c.dirty) {
            val fx = (x - cx * SIZE) / G; val fz = (z - cz * SIZE) / G
            val i = min(floor(fx).toInt(), 31); val j = min(floor(fz).toInt(), 31)
            val tx = fx - i; val tz = fz - j
            val r = 33
            val a = c.heights[j * r + i]; val b = c.heights[j * r + i + 1]
            val cc = c.heights[(j + 1) * r + i]; val d = c.heights[(j + 1) * r + i + 1]
            return if (tx + tz <= 1f) a + (b - a) * tx + (cc - a) * tz else d + (cc - d) * (1f - tx) + (b - d) * (1f - tz)
        }
        return groundExact(x, z)
    }

    fun groundAt(x: Float, z: Float) = heightAt(x, z)

    fun normalAt(x: Float, z: Float, out: Vector3): Vector3 {
        val e = 1f
        return out.set(heightAt(x - e, z) - heightAt(x + e, z), 2f * e, heightAt(x, z - e) - heightAt(x, z + e)).nor()
    }

    fun scorchAt(x: Float, z: Float) = deform[key(Math.round(x / G), Math.round(z / G))]?.scorch ?: 0f
    fun wetAt(x: Float, z: Float) = deform[key(Math.round(x / G), Math.round(z / G))]?.wet ?: 0f

    // ------------------------------------------------------------------ deformacion

    private fun markDirty(x0: Float, z0: Float, x1: Float, z1: Float) {
        val cx0 = floor((x0 - 3f) / SIZE).toInt(); val cx1 = floor((x1 + 3f) / SIZE).toInt()
        val cz0 = floor((z0 - 3f) / SIZE).toInt(); val cz1 = floor((z1 + 3f) / SIZE).toInt()
        for (cz in cz0..cz1) for (cx in cx0..cx1) chunks[key(cx, cz)]?.dirty = true
    }

    /** op(vertice, falloff 0..1, distancia, wx, wz) para cada vertice de la rejilla dentro del radio. */
    inline fun modify(x: Float, z: Float, radius: Float, op: (Vtx, Float, Float) -> Unit) {
        val i0 = Math.floor(((x - radius) / G).toDouble()).toInt(); val i1 = Math.ceil(((x + radius) / G).toDouble()).toInt()
        val j0 = Math.floor(((z - radius) / G).toDouble()).toInt(); val j1 = Math.ceil(((z + radius) / G).toDouble()).toInt()
        for (j in j0..j1) for (i in i0..i1) {
            val dx = i * G - x; val dz = j * G - z
            val d = sqrt(dx * dx + dz * dz)
            if (d > radius) continue
            op(vtxAt(i, j), 1f - d / radius, d)
        }
        dirtyRect(x - radius, z - radius, x + radius, z + radius)
    }

    fun vtxAt(i: Int, j: Int): Vtx = deform.getOrPut(key(i, j)) { Vtx() }
    fun dirtyRect(x0: Float, z0: Float, x1: Float, z1: Float) = markDirty(x0, z0, x1, z1)

    /** Crater de impacto: hunde el terreno, levanta un borde, quema y destruye arboles. */
    fun crater(x: Float, z: Float, radius: Float, depth: Float, scorch: Float = 0f) {
        val rim = depth * 0.28f
        modify(x, z, radius * 1.45f) { v, _, d ->
            val t = d / radius
            if (t < 1f) v.dh -= depth * (1f - t * t) * (1f - t * t)
            val rimW = kotlin.math.exp(-((t - 1.15f) * (t - 1.15f)) * 9f)
            v.dh += rim * rimW
            if (scorch > 0f && t < 1.5f) v.scorch = max(v.scorch, scorch * (1.2f - t * 0.6f))
            v.dh = v.dh.coerceIn(-14f, 14f)
        }
        destroyTreesIn(x, z, radius * 0.9f)
    }

    /** Levanta (o hunde) el terreno con un perfil suave: muros, colinas, grietas. */
    fun bump(x: Float, z: Float, radius: Float, height: Float) {
        modify(x, z, radius) { v, f, _ ->
            val s = f * f * (3f - 2f * f)
            val nd = v.dh + height * s
            v.dh = if (height > 0f) min(nd, max(v.dh, 4.5f)) else max(nd, -9f)
        }
        if (height > 0f) destroyTreesIn(x, z, radius * 0.6f)
    }

    fun scorch(x: Float, z: Float, radius: Float, amount: Float) {
        modify(x, z, radius) { v, f, _ -> v.scorch = min(1f, v.scorch + amount * f) ; v.wet = max(0f, v.wet - amount * f) }
    }

    fun soak(x: Float, z: Float, radius: Float, amount: Float) {
        modify(x, z, radius) { v, f, _ -> v.wet = min(1f, v.wet + amount * f); v.scorch = max(0f, v.scorch - amount * f * 0.5f) }
    }

    // ------------------------------------------------------------------ arboles

    private fun treesOf(cx: Int, cz: Int): ArrayList<Tree> = treeCache.getOrPut(key(cx, cz)) {
        val list = ArrayList<Tree>()
        val rng = Random((cx * 73856093L) xor (cz * 19349663L) xor 0x5bd1e995L)
        val ox = cx * SIZE; val oz = cz * SIZE
        for (i in 0 until 52) {
            val x = ox + rng.nextFloat() * SIZE; val z = oz + rng.nextFloat() * SIZE
            val sc = 0.8f + rng.nextFloat() * 0.8f
            var kind = if (rng.nextFloat() < 0.6f) 0 else 1
            val seed = rng.nextInt()
            val roll = rng.nextFloat()
            if (x * x + z * z < 12f * 12f) continue
            val h = WorldGen.base(x, z)
            if (h < 1.2f || h > 52f) continue
            val f = WorldGen.forest(x, z)
            if (roll > 0.10f + 0.9f * f) continue
            val nx = WorldGen.base(x - 1.5f, z) - WorldGen.base(x + 1.5f, z)
            val nz = WorldGen.base(x, z - 1.5f) - WorldGen.base(x, z + 1.5f)
            if (3f / sqrt(nx * nx + nz * nz + 9f) < 0.86f) continue
            if (h > 26f) kind = 0
            val id = key(cx, cz) * 131L + i
            val t = Tree(id, x, z, sc, kind, seed)
            treeStates[id]?.let { t.state = it }
            list += t
        }
        list
    }

    fun setTreeState(t: Tree, st: Int) {
        if (t.state == st) return
        t.state = st
        treeStates[t.id] = st
        chunks[key(floor(t.x / SIZE).toInt(), floor(t.z / SIZE).toInt())]?.treesDirty = true
    }

    fun destroyTreesIn(x: Float, z: Float, r: Float) {
        forTrees(x, z, r) { t ->
            if (t.state != 3) { treeListener?.invoke(t); setTreeState(t, 3) }
        }
    }

    inline fun forTrees(x: Float, z: Float, r: Float, fn: (Tree) -> Unit) {
        val cx0 = floor((x - r) / SIZE).toInt(); val cx1 = floor((x + r) / SIZE).toInt()
        val cz0 = floor((z - r) / SIZE).toInt(); val cz1 = floor((z + r) / SIZE).toInt()
        for (cz in cz0..cz1) for (cx in cx0..cx1) {
            val list = treesPublic(cx, cz)
            for (t in list) {
                val dx = t.x - x; val dz = t.z - z
                if (dx * dx + dz * dz <= r * r) fn(t)
            }
        }
    }

    fun treesPublic(cx: Int, cz: Int): List<Tree> = treesOf(cx, cz)

    /** Llama fn para cada colisionador (arbol o roca) cerca de (x,z). */
    inline fun forColliders(x: Float, z: Float, r: Float, fn: (Collider) -> Unit) {
        val cx0 = floor((x - r) / SIZE).toInt(); val cx1 = floor((x + r) / SIZE).toInt()
        val cz0 = floor((z - r) / SIZE).toInt(); val cz1 = floor((z + r) / SIZE).toInt()
        for (cz in cz0..cz1) for (cx in cx0..cx1) {
            val c = chunkAt(cx, cz) ?: continue
            for (col in c.colliders) {
                if (col.tree != null && col.tree.state == 3) continue
                val dx = col.x - x; val dz = col.z - z; val rr = col.r + r
                if (dx * dx + dz * dz < rr * rr) fn(col)
            }
        }
    }

    fun chunkAt(cx: Int, cz: Int): Chunk? = chunks[key(cx, cz)]

    // ------------------------------------------------------------------ construccion de chunks

    private fun wantLod(dc: Float, cur: Int): Int = when {
        dc < T0 + (if (cur == 0) 0.5f else 0f) -> 0
        dc < T1 + (if (cur in 0..1) 0.5f else 0f) -> 1
        dc < T2 + (if (cur in 0..2) 0.5f else 0f) -> 2
        else -> -1
    }

    /** Actualiza que chunks existen y su nivel de detalle. budgetMs limita el trabajo por frame. */
    fun update(px: Float, pz: Float, dt: Float, budgetMs: Float, maxDc: Float = 99f) {
        time += dt
        val pcx = floor(px / SIZE).toInt(); val pcz = floor(pz / SIZE).toInt()
        val R = 12
        jobs.clear()
        for (dz in -R..R) for (dx in -R..R) {
            val cx = pcx + dx; val cz = pcz + dz
            val dc = max(abs(px / SIZE - (cx + 0.5f)), abs(pz / SIZE - (cz + 0.5f)))
            val k = key(cx, cz)
            val c = chunks[k]
            val want = wantLod(dc, c?.lod ?: -1)
            if (want < 0) continue
            if (dc > maxDc) continue
            if (c == null) {
                val nc = Chunk(cx, cz); nc.lod = -2; chunks[k] = nc; nc.lastBuild = -99f
                jobs += nc
            } else if (c.lod == -2 || c.lod != want || c.dirty || c.treesDirty || (want == 0 && !c.hasTrees)) {
                if ((c.dirty || c.treesDirty) && time - c.lastBuild < 0.12f && c.lod >= 0 && c.lod == want) continue
                jobs += c
            }
        }
        val it = chunks.entries.iterator()
        while (it.hasNext()) {
            val c = it.next().value
            val dc = max(abs(px / SIZE - (c.cx + 0.5f)), abs(pz / SIZE - (c.cz + 0.5f)))
            if (dc > T2 + 2f) { c.disposeMeshes(); it.remove() }
        }
        if (treeCache.size > 700) {
            val ti = treeCache.keys.iterator()
            while (ti.hasNext()) {
                val k = ti.next()
                if (!chunks.containsKey(k)) ti.remove()
            }
        }
        jobs.sortBy { c -> max(abs(px / SIZE - (c.cx + 0.5f)), abs(pz / SIZE - (c.cz + 0.5f))) }
        val t0 = System.nanoTime()
        for (c in jobs) {
            val dc = max(abs(px / SIZE - (c.cx + 0.5f)), abs(pz / SIZE - (c.cz + 0.5f)))
            val want = wantLod(dc, if (c.lod >= 0) c.lod else -1)
            if (want < 0) continue
            if (c.lod != want || c.dirty || c.lod == -2) buildGround(c, want)
            if (want == 0 && (c.treesDirty || !c.hasTrees || c.lod == 0)) { if (c.treesDirty || !c.hasTrees) buildTrees(c) }
            else if (want != 0 && c.hasTrees) clearTrees(c)
            c.lastBuild = time
            if ((System.nanoTime() - t0) / 1e6f > budgetMs) break
        }
        // La humedad se evapora lentamente
        wetTimer += dt
        if (wetTimer > 5f) { wetTimer = 0f; evaporate() }
    }

    private fun evaporate() {
        val it = deform.entries.iterator()
        var minX = Float.MAX_VALUE; var minZ = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        var any = false
        while (it.hasNext()) {
            val e = it.next(); val v = e.value
            if (v.wet > 0f) {
                v.wet = max(0f, v.wet - 0.08f); any = true
                val ix = (e.key shr 32).toInt(); val iz = e.key.toInt()
                minX = min(minX, ix * G); maxX = max(maxX, ix * G); minZ = min(minZ, iz * G); maxZ = max(maxZ, iz * G)
            }
        }
        if (any) markDirty(minX, minZ, maxX, maxZ)
    }

    private fun clearTrees(c: Chunk) {
        c.bark?.dispose(); c.bark = null
        c.leaf?.dispose(); c.leaf = null
        c.card?.dispose(); c.card = null
        c.boulders.clear(); c.colliders.clear()
        c.hasTrees = false; c.hasBoulders = false
    }

    private val tmpShadow = FloatArray(0)

    private fun buildGround(c: Chunk, lod: Int) {
        val cells = CELLS[lod]
        val step = SIZE / cells
        val res = cells + 1
        val m = res + 2
        val ox = c.cx * SIZE; val oz = c.cz * SIZE
        val hm = FloatArray(m * m)
        val g = G
        for (j in -1..cells + 1) for (i in -1..cells + 1) {
            val wx = ox + i * step; val wz = oz + j * step
            hm[(j + 1) * m + i + 1] = WorldGen.base(wx, wz) + dhAt(Math.round(wx / g), Math.round(wz / g))
        }
        // Sombras de montañas: se calculan en una rejilla gruesa y se interpolan
        val sCells = if (lod == 0) 8 else cells
        val sRes = sCells + 1
        val sh = FloatArray(sRes * sRes)
        val sdx = sunXZ.x; val sdz = sunXZ.y
        val sunY = 0.46f / sqrt(0.62f * 0.62f + 0.40f * 0.40f)
        val dists = floatArrayOf(5f, 11f, 19f, 30f, 46f, 68f, 98f, 140f)
        for (j in 0..sCells) for (i in 0..sCells) {
            val wx = ox + i * SIZE / sCells; val wz = oz + j * SIZE / sCells
            val h0 = WorldGen.base(wx, wz)
            var vis = 1f
            for (d in dists) {
                val hy = WorldGen.base(wx - sdx * d, wz - sdz * d)
                val rayY = h0 + d * sunY + 1.5f
                vis = min(vis, smooth(-6f - d * 0.05f, 2f + d * 0.05f, rayY - hy))
                if (vis < 0.02f) break
            }
            sh[j * sRes + i] = vis
        }
        val trees = if (lod == 0) {
            val l = ArrayList<Tree>()
            for (dz in -1..1) for (dx in -1..1) l.addAll(treesOf(c.cx + dx, c.cz + dz))
            l
        } else null
        val skirt = SKIRT[lod]
        val nBorder = 4 * (res - 1)
        val verts = FloatArray((res * res + nBorder) * 10)
        val nrm = Vector3()
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        val heights = FloatArray(res * res)
        fun put(k: Int, i: Int, j: Int, drop: Float) {
            val wx = ox + i * step; val wz = oz + j * step
            val hc = hm[(j + 1) * m + i + 1]
            val hl = hm[(j + 1) * m + i]; val hr = hm[(j + 1) * m + i + 2]
            val hd = hm[j * m + i + 1]; val hu = hm[(j + 2) * m + i + 1]
            nrm.set(hl - hr, 2f * step, hd - hu).nor()
            val o = k * 10
            verts[o] = wx; verts[o + 1] = hc - drop; verts[o + 2] = wz
            verts[o + 3] = nrm.x; verts[o + 4] = nrm.y; verts[o + 5] = nrm.z
            val v = deform[key(Math.round(wx / g), Math.round(wz / g))]
            verts[o + 6] = v?.scorch ?: 0f
            verts[o + 7] = v?.wet ?: 0f
            verts[o + 8] = WorldGen.forest(wx, wz)
            // sombra interpolada
            val fx = i * sCells / cells.toFloat(); val fz = j * sCells / cells.toFloat()
            val si = min(fx.toInt(), sCells - 1); val sj = min(fz.toInt(), sCells - 1)
            val tx = fx - si; val tz = fz - sj
            var s = lerp(lerp(sh[sj * sRes + si], sh[sj * sRes + si + 1], tx), lerp(sh[(sj + 1) * sRes + si], sh[(sj + 1) * sRes + si + 1], tx), tz)
            if (trees != null) {
                for (t in trees) {
                    if (t.state == 3) continue
                    val dx = wx - t.x; val dz = wz - t.z
                    val len = t.height / sunY * 0.55f
                    if (dx * dx + dz * dz > (len + 6f) * (len + 6f)) continue
                    // coordenadas en el eje de la sombra
                    val along = dx * sdx + dz * sdz
                    val across = -dx * sdz + dz * sdx
                    val a = (along - len * 0.5f) / (len * 0.55f + 1f)
                    val b = across / (t.scale * 1.7f)
                    s *= 1f - 0.55f * max(0f, 1f - (a * a + b * b))
                }
            }
            verts[o + 9] = s
        }
        var k = 0
        for (j in 0 until res) for (i in 0 until res) {
            put(k++, i, j, 0f)
            val h = hm[(j + 1) * m + i + 1]
            heights[j * res + i] = h
            if (h < minY) minY = h
            if (h > maxY) maxY = h
        }
        // Faldones en los 4 bordes
        val borderStart = k
        val skirtIdx = IntArray(nBorder)
        var bi = 0
        for (i in 0 until res - 1) { put(k, i, 0, skirt); skirtIdx[bi++] = k++ }
        for (j in 0 until res - 1) { put(k, res - 1, j, skirt); skirtIdx[bi++] = k++ }
        for (i in res - 1 downTo 1) { put(k, i, res - 1, skirt); skirtIdx[bi++] = k++ }
        for (j in res - 1 downTo 1) { put(k, 0, j, skirt); skirtIdx[bi++] = k++ }
        val idx = ShortArray((cells * cells * 6) + nBorder * 6)
        var p = 0
        for (j in 0 until cells) for (i in 0 until cells) {
            val a = j * res + i; val b = a + 1; val cc = a + res; val d = cc + 1
            idx[p++] = a.toShort(); idx[p++] = cc.toShort(); idx[p++] = b.toShort()
            idx[p++] = b.toShort(); idx[p++] = cc.toShort(); idx[p++] = d.toShort()
        }
        // vertices de borde en el mismo orden que los faldones
        val edge = IntArray(nBorder)
        var e = 0
        for (i in 0 until res - 1) edge[e++] = i
        for (j in 0 until res - 1) edge[e++] = j * res + (res - 1)
        for (i in res - 1 downTo 1) edge[e++] = (res - 1) * res + i
        for (j in res - 1 downTo 1) edge[e++] = j * res
        for (q in 0 until nBorder) {
            val n = (q + 1) % nBorder
            val a = edge[q]; val b = edge[n]; val sa = skirtIdx[q]; val sb = skirtIdx[n]
            idx[p++] = a.toShort(); idx[p++] = sa.toShort(); idx[p++] = b.toShort()
            idx[p++] = b.toShort(); idx[p++] = sa.toShort(); idx[p++] = sb.toShort()
        }
        c.ground?.dispose()
        val mesh = Mesh(true, res * res + nBorder, idx.size, VertexAttribute.Position(), VertexAttribute.Normal(),
            VertexAttribute(VertexAttributes.Usage.Generic, 4, "a_tint"))
        mesh.setVertices(verts)
        mesh.setIndices(idx)
        c.ground = mesh
        c.heights = heights
        c.res = res
        c.minY = minY; c.maxY = maxY
        c.lod = lod
        c.dirty = false
        chunksBuilt++

        // Agua del lago/rio
        c.water?.dispose(); c.water = null
        if (minY < 0.6f) {
            val wv = FloatArray(res * res * 4)
            for (j in 0 until res) for (i in 0 until res) {
                val o = (j * res + i) * 4
                wv[o] = ox + i * step; wv[o + 1] = WATER; wv[o + 2] = oz + j * step
                wv[o + 3] = WATER - heights[j * res + i]
            }
            val wi = ShortArray(cells * cells * 6)
            var wp = 0
            for (j in 0 until cells) for (i in 0 until cells) {
                val a = j * res + i; val b = a + 1; val cc = a + res; val d = cc + 1
                if (heights[a] > 0.5f && heights[b] > 0.5f && heights[cc] > 0.5f && heights[d] > 0.5f) continue
                wi[wp++] = a.toShort(); wi[wp++] = cc.toShort(); wi[wp++] = b.toShort()
                wi[wp++] = b.toShort(); wi[wp++] = cc.toShort(); wi[wp++] = d.toShort()
            }
            if (wp > 0) {
                val wm = Mesh(true, res * res, wp, VertexAttribute.Position(), VertexAttribute(VertexAttributes.Usage.Generic, 1, "a_depth"))
                wm.setVertices(wv)
                wm.setIndices(wi, 0, wp)
                c.water = wm
            }
        }
    }

    private fun buildGrass(c: Chunk): Mesh? {
        val buf = MeshBuf()
        val rng = Random((c.cx * 73856093L) xor (c.cz * 19349663L) xor 0x5bd1e995L)
        val n = Quality.grassN
        for (i in 0 until n) {
            val x = c.cx * SIZE + rng.nextFloat() * SIZE; val z = c.cz * SIZE + rng.nextFloat() * SIZE
            val r1 = rng.nextFloat(); val r2 = rng.nextFloat(); val r3 = rng.nextFloat(); val r4 = rng.nextFloat()
            val y = groundExact(x, z)
            if (y < 0.9f || y > 52f) continue
            if (scorchAt(x, z) > 0.25f || wetAt(x, z) > 0.5f) continue
            val e = 0.8f
            val nx = groundExact(x - e, z) - groundExact(x + e, z); val nz = groundExact(x, z - e) - groundExact(x, z + e)
            val ny = 2f * e
            val nl = Math.sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat()
            if (ny / nl < 0.86f) continue
            if (y < 2.0f && r1 < (2.0f - y) * 0.9f) continue
            // no dentro de troncos
            var blocked = false
            for (cl in c.colliders) { val ddx = x - cl.x; val ddz = z - cl.z; if (ddx * ddx + ddz * ddz < (cl.r + 0.1f) * (cl.r + 0.1f)) { blocked = true; break } }
            if (blocked) continue
            val w = 0.7f + r2 * 0.6f
            val h = 0.4f + r3 * 0.35f
            TreeMesher.tuft(buf, x, y, z, w, h, r4 * 6.2831f, 0.35f + rng.nextFloat() * 0.3f, i)
        }
        return buf.toMesh()
    }

    private fun buildTrees(c: Chunk) {
        c.bark?.dispose(); c.leaf?.dispose(); c.card?.dispose()
        c.colliders.clear()
        val bark = MeshBuf(); val leaf = MeshBuf(); val cards = MeshBuf()
        for (t in treesOf(c.cx, c.cz)) {
            if (t.state == 3) continue
            t.y = groundExact(t.x, t.z) - 0.2f
            TreeMesher.add(bark, leaf, cards, t)
            c.colliders += Collider(t.x, t.z, t.radius + 0.1f, t.height, t)
        }
        if (!c.hasBoulders) {
            c.boulders.clear()
            val rng = Random((c.cx * 92837111L) xor (c.cz * 689287499L) xor 0x2545F491L)
            val n = rng.nextInt(4)
            for (i in 0 until n) {
                val x = c.cx * SIZE + rng.nextFloat() * SIZE; val z = c.cz * SIZE + rng.nextFloat() * SIZE
                val s = 1.2f + rng.nextFloat() * 2.8f
                val yaw = rng.nextFloat() * 360f; val sx = 0.9f + rng.nextFloat() * 0.5f; val sz = 0.9f + rng.nextFloat() * 0.5f
                if (x * x + z * z < 14f * 14f) continue
                val h = WorldGen.base(x, z)
                if (h < 0.3f) continue
                val inst = ModelInstance(rockModel)
                inst.transform.setToTranslation(x, groundExact(x, z) + s * 0.12f, z).rotate(Vector3.Y, yaw).scale(s * sx, s, s * sz)
                c.boulders += inst
                c.colliders += Collider(x, z, s * 0.52f * max(sx, sz), s * 0.8f)
            }
            c.hasBoulders = true
        }
        c.bark = bark.toMesh()
        c.leaf = leaf.toMesh()
        c.card = cards.toMesh()
        c.hasTrees = true
        c.treesDirty = false
    }

    // ------------------------------------------------------------------ dibujo

    private fun visible(cam: Camera, c: Chunk): Boolean {
        val hx = SIZE / 2f
        val cy = (c.minY + c.maxY) / 2f
        return cam.frustum.boundsInFrustum(c.cx * SIZE + hx, cy, c.cz * SIZE + hx, hx, (c.maxY - c.minY) / 2f + 14f, hx)
    }

    fun renderGround(cam: Camera, light: Lighting) {
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        tex.grass.bind(1); tex.rock.bind(2); tex.snow.bind(3); tex.sand.bind(4); tex.grassN.bind(6); tex.rockN.bind(7); tex.litter.bind(5); tex.dirt.bind(8)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
        groundShader.bind()
        groundShader.setUniformMatrix("u_projView", cam.combined)
        groundShader.setUniformi("u_grass", 1)
        groundShader.setUniformi("u_rock", 2)
        groundShader.setUniformi("u_snow", 3)
        groundShader.setUniformi("u_sand", 4)
        groundShader.setUniformi("u_grassN", 6)
        groundShader.setUniformi("u_rockN", 7)
        groundShader.setUniformi("u_litter", 5)
        groundShader.setUniformi("u_dirt", 8)
        groundShader.setUniformf("u_q", if (Quality.detail) 1f else 0f)
        light.apply(groundShader, cam)
        for (c in chunks.values) {
            val m = c.ground ?: continue
            if (!visible(cam, c)) continue
            m.render(groundShader, GL20.GL_TRIANGLES)
        }
    }

    fun renderTrees(cam: Camera, light: Lighting) {
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        treeShader.bind()
        treeShader.setUniformMatrix("u_projView", cam.combined)
        light.apply(treeShader, cam)
        light.applyWind(treeShader)
        tex.bark.bind(5)
        treeShader.setUniformi("u_tex", 5)
        treeShader.setUniformf("u_leaf", 0f)
        treeShader.setUniformf("u_card", 0f)
        for (c in chunks.values) { val m = c.bark ?: continue; if (visible(cam, c)) m.render(treeShader, GL20.GL_TRIANGLES) }
        tex.leaves.bind(5)
        treeShader.setUniformf("u_leaf", 1f)
        for (c in chunks.values) { val m = c.leaf ?: continue; if (visible(cam, c)) m.render(treeShader, GL20.GL_TRIANGLES) }
        tex.cards.bind(5)
        treeShader.setUniformf("u_card", 1f)
        val cr = Quality.cardsR + 45f
        if (Quality.cardsR > 0f) for (c in chunks.values) {
            val m = c.card ?: continue
            val dx = c.cx * SIZE + SIZE / 2f - cam.position.x; val dz = c.cz * SIZE + SIZE / 2f - cam.position.z
            if (dx * dx + dz * dz < cr * cr && visible(cam, c)) m.render(treeShader, GL20.GL_TRIANGLES)
        }
        // pasto cercano
        var built = 0
        for (c in chunks.values) {
            val ccx = c.cx * SIZE + SIZE / 2f; val ccz = c.cz * SIZE + SIZE / 2f
            val dx = ccx - cam.position.x; val dz = ccz - cam.position.z
            val gr = Quality.grassR
            if (gr <= 0f || dx * dx + dz * dz > gr * gr) { if (c.grass != null) { c.grass?.dispose(); c.grass = null }; continue }
            if ((c.grass == null || c.grassStamp != c.lastBuild) && built < 1 && c.lod == 0 && !c.dirty) {
                c.grass?.dispose(); c.grass = buildGrass(c); c.grassStamp = c.lastBuild; built++
            }
            val m = c.grass ?: continue
            if (visible(cam, c)) m.render(treeShader, GL20.GL_TRIANGLES)
        }
        treeShader.setUniformf("u_card", 0f)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
    }

    fun renderBoulders(batch: ModelBatch, env: Environment, cam: Camera) {
        for (c in chunks.values) {
            if (!c.hasBoulders || c.boulders.isEmpty() || !visible(cam, c)) continue
            for (b in c.boulders) batch.render(b, env)
        }
    }

    /** ripples: grupos de 4 floats (x, z, tiempo de inicio, fuerza). */
    fun renderWater(cam: Camera, light: Lighting, ripples: FloatArray, ripCount: Int) {
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        tex.waterN.bind(1)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
        waterShader.bind()
        waterShader.setUniformi("u_wn", 1)
        waterShader.setUniformf("u_q", if (Quality.detail) 1f else 0f)
        waterShader.setUniformMatrix("u_projView", cam.combined)
        light.apply(waterShader, cam)
        waterShader.setUniform4fv("u_ripple", ripples, 0, MAX_RIPPLES * 4)
        for (c in chunks.values) {
            val m = c.water ?: continue
            if (!visible(cam, c)) continue
            m.render(waterShader, GL20.GL_TRIANGLES)
        }
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    override fun dispose() {
        chunks.values.forEach { it.disposeMeshes() }
        chunks.clear()
        groundShader.dispose(); treeShader.dispose(); waterShader.dispose()
    }
}

// ====================================================================== shaders

private const val GROUND_VS = """
attribute vec3 a_position;
attribute vec3 a_normal;
attribute vec4 a_tint;
uniform mat4 u_projView;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec4 v_tint;
void main() {
    v_pos = a_position;
    v_normal = a_normal;
    v_tint = a_tint;
    gl_Position = u_projView * vec4(a_position, 1.0);
}
"""

private const val GROUND_FS = """
uniform sampler2D u_grass;
uniform sampler2D u_rock;
uniform sampler2D u_snow;
uniform sampler2D u_sand;
uniform sampler2D u_grassN;
uniform sampler2D u_rockN;
uniform float u_q;
uniform sampler2D u_litter;
uniform sampler2D u_dirt;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec4 v_tint;

vec2 nm2(sampler2D t, vec2 p) {
    vec2 a = texture2D(t, p * 0.20).xy * 2.0 - 1.0;
    vec2 b = texture2D(t, p * 0.037).xy * 2.0 - 1.0;
    return mix(a, b, 0.4);
}

vec3 tex2(sampler2D t, vec2 p) {
    return mix(texture2D(t, p * 0.20).rgb, texture2D(t, p * 0.037).rgb, 0.4);
}

void main() {
    vec3 n = normalize(v_normal);
    float slope = 1.0 - n.y;
    float h = v_pos.y;
    vec2 p = v_pos.xz;

    vec3 g = tex2(u_grass, p);
    // variacion a gran escala (rompe el patron repetido), parches de tierra y hojarasca
    if (u_q > 0.5) {
    float mac = texture2D(u_grass, p * 0.0043).g;
    float mac2 = texture2D(u_grass, p * 0.013 + 0.37).r;
    g *= 0.72 + 0.62 * mac;
    g = mix(g, g * vec3(1.18, 1.05, 0.62), smoothstep(0.55, 0.85, mac2) * 0.5);
    vec3 dirtC = mix(texture2D(u_dirt, p * 0.30).rgb, texture2D(u_dirt, p * 0.071).rgb, 0.45) * 1.5;
    float dirtM = smoothstep(0.50, 0.66, mac2 * 0.55 + mac * 0.6 - 0.14) * 0.9 + smoothstep(0.10, 0.24, 1.0 - n.y) * 0.45;
    g = mix(g, dirtC, clamp(dirtM, 0.0, 0.9));
    vec3 litC = mix(texture2D(u_litter, p * 0.34).rgb, texture2D(u_litter, p * 0.083).rgb, 0.4) * 1.1;
    float litM = smoothstep(0.25, 0.7, v_tint.z) * smoothstep(0.32, 0.55, mac2 + mac * 0.4) * (1.0 - smoothstep(35.0, 80.0, length(v_pos - u_camPos)) * 0.4);
    g = mix(g, litC * vec3(0.85, 0.85, 0.8), clamp(litM * 0.55, 0.0, 0.6));
    }
    vec3 sa = tex2(u_sand, p);
    vec3 sn = texture2D(u_snow, p * 0.12).rgb;
    vec3 w = pow(abs(n), vec3(4.0));
    w /= (w.x + w.y + w.z);
    vec3 r = texture2D(u_rock, v_pos.zy * 0.22).rgb * w.x
           + texture2D(u_rock, p * 0.22).rgb * w.y
           + texture2D(u_rock, v_pos.xy * 0.22).rgb * w.z;

    // relieve por mapas de normales (vista cercana)
    if (u_q > 0.5) {
    float nearK = 1.0 - smoothstep(25.0, 90.0, length(v_pos - u_camPos));
    vec2 nmG = nm2(u_grassN, p);
    vec3 rx = texture2D(u_rockN, v_pos.zy * 0.22).xyz * 2.0 - 1.0;
    vec3 ry = texture2D(u_rockN, p * 0.22).xyz * 2.0 - 1.0;
    vec3 rz = texture2D(u_rockN, v_pos.xy * 0.22).xyz * 2.0 - 1.0;
    vec3 nRock = vec3(ry.x * w.y + rz.x * w.z, rx.y * w.x + rz.y * w.z, rx.x * w.x + ry.y * w.y);
    float rockW0 = smoothstep(0.17, 0.38, slope) + smoothstep(55.0, 85.0, h) * 0.5;
    float rk = clamp(rockW0, 0.0, 1.0);
    vec3 bump = vec3(nmG.x, 0.0, nmG.y) * 0.55 * (1.0 - rk) + nRock * 0.9 * rk;
    n = normalize(n + bump * nearK);
    }
    float rockW = smoothstep(0.17, 0.38, slope) + smoothstep(55.0, 85.0, h) * 0.5;
    float snowLine = 62.0 + (r.r - 0.45) * 18.0;
    float snowW = smoothstep(snowLine, snowLine + 14.0, h) * (1.0 - smoothstep(0.38, 0.65, slope));
    float sandW = 1.0 - smoothstep(0.4, 2.2, h + (sa.r - 0.4) * 1.5);

    vec3 c = mix(g, sa, sandW);
    c = mix(c, r, clamp(rockW, 0.0, 1.0));
    c = mix(c, sn, snowW);

    float dist = length(v_pos - u_camPos);
    c = mix(c, c * vec3(0.50, 0.72, 0.45), v_tint.z * smoothstep(90.0, 260.0, dist) * (1.0 - clamp(rockW, 0.0, 1.0)) * (1.0 - snowW));

    float scorch = v_tint.x;
    float ash = 0.6 + r.g * 1.2;
    c = mix(c, vec3(0.075, 0.066, 0.058) * ash, clamp(scorch * 1.1, 0.0, 0.92));
    float wet = v_tint.y;
    c *= mix(1.0, 0.58, wet);
    c = mix(c, c * vec3(0.85, 0.72, 0.58), wet * 0.4);
    c *= mix(0.55, 1.0, smoothstep(-1.5, 0.3, h));

    float shadow = v_tint.w;
    float diff = max(dot(n, u_sunDir), 0.0) * shadow;
    vec3 amb = mix(u_groundAmb, u_skyAmb, n.y * 0.5 + 0.5) * (0.62 + 0.38 * shadow);
    vec3 col = c * (amb + u_sunColor * diff + plights(v_pos, n));
    vec3 v = normalize(u_camPos - v_pos);
    vec3 hh = normalize(u_sunDir + v);
    col += u_sunColor * pow(max(dot(n, hh), 0.0), 40.0) * wet * 0.35 * shadow;
    gl_FragColor = vec4(applyFog(col, v_pos), 1.0);
}
"""

private const val TREE_VS = """
attribute vec3 a_position;
attribute vec3 a_normal;
attribute vec2 a_texCoord0;
attribute vec4 a_p;
uniform mat4 u_projView;
uniform float u_time;
uniform vec2 u_wind;
uniform vec4 u_gust;
varying vec2 v_uv;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec4 v_p;
void main() {
    vec3 pos = a_position;
    float amp = a_p.x * a_p.x;
    float ph = pos.x * 0.21 + pos.z * 0.17;
    vec2 off = u_wind * (0.9 + 0.7 * sin(u_time * 1.6 + ph)) * amp * 0.5;
    off += vec2(sin(u_time * 5.1 + ph * 3.0), cos(u_time * 4.3 + ph * 2.0)) * 0.035 * a_p.x;
    vec2 gd = pos.xz - u_gust.xy;
    float gl = length(gd);
    float gf = u_gust.w * (1.0 - smoothstep(0.0, u_gust.z, gl));
    vec2 gdir = gd / max(gl, 0.001);
    off += (gdir * 0.8 + vec2(-gdir.y, gdir.x)) * gf * amp * 1.4;
    pos.xz += off;
    v_uv = a_texCoord0;
    v_pos = pos;
    v_normal = a_normal;
    v_p = a_p;
    gl_Position = u_projView * vec4(pos, 1.0);
}
"""

private const val TREE_FS = """
uniform sampler2D u_tex;
uniform float u_leaf;
uniform float u_card;
varying vec2 v_uv;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec4 v_p;
void main() {
    vec3 n = normalize(v_normal);
    if (!gl_FrontFacing) n = -n;
    vec4 tx = texture2D(u_tex, v_uv);
    if (u_card > 0.5 && tx.a < 0.45) discard;
    vec3 c = tx.rgb;
    if (u_leaf > 0.5) c *= mix(vec3(0.85, 1.0, 0.75), vec3(1.25, 1.02, 0.6), v_p.w);
    c = mix(c, vec3(0.03, 0.025, 0.02) * (0.5 + c.r), v_p.z);
    float ao = v_p.y;
    float ndl = dot(n, u_sunDir);
    float diff = max(ndl, 0.0) + u_leaf * (0.35 * max(-ndl, 0.0) + 0.12);
    vec3 amb = mix(u_groundAmb, u_skyAmb, n.y * 0.5 + 0.5) * (0.5 + 0.5 * ao) * 1.25;
    vec3 col = c * 1.12 * (amb + u_sunColor * diff * mix(1.0, ao, 0.5) + plights(v_pos, n));
    gl_FragColor = vec4(applyFog(col, v_pos), 1.0);
}
"""

private const val WATER_VS = """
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

private const val WATER_FS = """
uniform vec4 u_ripple[6];
uniform sampler2D u_wn;
uniform float u_q;
varying vec3 v_pos;
varying float v_depth;

vec2 wave(vec2 p, vec2 dir, float freq, float speed, float amp) {
    return dir * cos(dot(p, dir) * freq + u_time * speed) * amp;
}

void main() {
    vec2 p = v_pos.xz;
    vec2 g = vec2(0.0);
    g += wave(p, vec2(0.8, 0.6), 0.9, 1.6, 0.07);
    g += wave(p, vec2(-0.5, 0.85), 1.7, 2.1, 0.04);
    g += wave(p, vec2(0.3, -0.95), 3.1, 2.9, 0.02);
    g += wave(p, vec2(-0.9, -0.4), 5.3, 3.7, 0.01);
    g += wave(p, vec2(0.6, -0.8), 9.1, 5.1, 0.012);
    float dcam = length(v_pos - u_camPos);
    float nearW = 1.0 - smoothstep(25.0, 110.0, dcam);
    // olas finas reales: dos capas de normales desplazandose en direcciones distintas
    vec2 w1 = texture2D(u_wn, p * 0.083 + vec2(u_time * 0.021, u_time * 0.013)).xy * 2.0 - 1.0;
    g += w1 * 0.11;
    if (u_q > 0.5) {
    vec2 w2 = texture2D(u_wn, p * 0.31 + vec2(-u_time * 0.037, u_time * 0.029)).xy * 2.0 - 1.0;
    vec2 w3 = texture2D(u_wn, p * 1.13 + vec2(u_time * 0.05, -u_time * 0.04)).xy * 2.0 - 1.0;
    g += w2 * 0.07 * (0.35 + 0.65 * nearW) + w3 * 0.045 * nearW;
    }
    g += nearW * (wave(p, vec2(0.95, 0.3), 14.0, 6.3, 0.010) + wave(p, vec2(-0.3, 0.95), 19.0, 7.9, 0.008) + wave(p, vec2(0.7, -0.7), 27.0, 9.7, 0.006));
    for (int i = 0; i < 6; i++) {
        vec4 rp = u_ripple[i];
        float age = u_time - rp.z;
        if (rp.w > 0.0 && age > 0.0 && age < 6.0) {
            vec2 dd = p - rp.xy;
            float r = length(dd);
            float k = r - age * 5.0;
            float a = rp.w * exp(-age * 0.7) * exp(-k * k * 0.5);
            g += dd / max(r, 0.001) * (-k * a * 0.45 * cos(k * 3.0));
        }
    }
    vec3 n = normalize(vec3(-g.x, 1.0, -g.y));

    vec3 v = normalize(u_camPos - v_pos);
    float fres = 0.02 + 0.98 * pow(1.0 - max(dot(n, v), 0.0), 5.0);
    vec3 r = reflect(-v, n);
    vec3 sky = mix(u_skyHorizon, u_skyTop, clamp(r.y * 1.6, 0.0, 1.0));

    float dep = clamp(v_depth / 5.0, 0.0, 1.0);
    vec3 shallow = vec3(0.12, 0.36, 0.30);
    vec3 deep = vec3(0.012, 0.075, 0.11);
    vec3 body = mix(shallow, deep, dep) * (0.5 + 0.5 * max(u_sunDir.y, 0.0));
    vec3 col = mix(body, sky, fres);
    float spec = pow(max(dot(r, u_sunDir), 0.0), 220.0) * 2.5;
    col += u_sunColor * spec;
    float glit = pow(max(dot(r, u_sunDir), 0.0), 40.0) * 0.45 * (0.55 + 0.45 * sin(p.x * 9.0 + u_time * 3.1) * sin(p.y * 8.0 - u_time * 2.3));
    col += u_sunColor * glit * nearW;
    // luz que atraviesa las olas
    col += vec3(0.05, 0.16, 0.12) * pow(clamp(g.x * 4.0 + g.y * 3.0 + 0.5, 0.0, 1.0), 3.0) * (1.0 - dep) * 0.6;
    col += plights(v_pos, vec3(0.0, 1.0, 0.0)) * 0.6;

    float alpha = clamp(0.30 + dep * 0.65 + fres * 0.4, 0.0, 0.96);
    float foam = (1.0 - smoothstep(0.0, 0.45, v_depth)) * (0.55 + 0.45 * sin(u_time * 2.0 + p.x * 0.7 + p.y * 0.5));
    col = mix(col, vec3(0.92, 0.95, 0.97), foam * 0.55);
    alpha = max(alpha, foam * 0.7);
    alpha *= smoothstep(-0.15, 0.1, v_depth);
    gl_FragColor = vec4(applyFog(col, v_pos), alpha);
}
"""
