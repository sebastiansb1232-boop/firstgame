package com.elementos.juego

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.ConeShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.SphereShapeBuilder
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.sqrt

private const val ATTRS = (Usage.Position or Usage.Normal or Usage.TextureCoordinates).toLong()

/** Roca low-poly (sombreado plano) de diametro ~1, usada para peñascos y ataques de tierra. */
fun buildRockModel(texture: Texture, seed: Int = 0): Model {
    val mb = ModelBuilder()
    mb.begin()
    val mat = Material(TextureAttribute.createDiffuse(texture), ColorAttribute.createDiffuse(0.85f, 0.82f, 0.78f, 1f))
    val part = mb.part("rock", GL20.GL_TRIANGLES, ATTRS, mat)
    val lat = 6
    val lon = 9
    val pts = Array(lat + 1) { arrayOfNulls<Vector3>(lon + 1) }
    for (i in 0..lat) {
        val th = MathUtils.PI * i / lat
        for (j in 0..lon) {
            val ph = MathUtils.PI2 * (j % lon) / lon
            val x = MathUtils.sin(th) * MathUtils.cos(ph)
            val y = MathUtils.cos(th)
            val z = MathUtils.sin(th) * MathUtils.sin(ph)
            val n = Noise.value(x * 2.1f + 5f + seed, z * 2.1f + y * 1.7f, 77 + seed)
            val r = 0.5f * (0.78f + 0.4f * n)
            pts[i][j] = Vector3(x * r, y * r * 0.8f, z * r)
        }
    }
    val n = Vector3()
    val e1 = Vector3()
    val e2 = Vector3()
    val uv = Vector2()
    fun tri(a: Vector3, b: Vector3, c: Vector3) {
        e1.set(b).sub(a); e2.set(c).sub(a)
        n.set(e1).crs(e2).nor()
        if (n.dot(a) < 0f) { n.scl(-1f); emit(part, a, c, b, n, uv); return }
        emit(part, a, b, c, n, uv)
    }
    for (i in 0 until lat) for (j in 0 until lon) {
        val a = pts[i][j]!!; val b = pts[i][j + 1]!!; val c = pts[i + 1][j]!!; val d = pts[i + 1][j + 1]!!
        if (i != 0) tri(a, b, c)
        if (i != lat - 1) tri(b, d, c)
    }
    return mb.end()
}

private fun emit(part: MeshPartBuilder, a: Vector3, b: Vector3, c: Vector3, n: Vector3, uv: Vector2) {
    val i1 = part.vertex(a, n, null, uv.set(a.x * 2f + a.y, a.z * 2f + a.y))
    val i2 = part.vertex(b, n, null, uv.set(b.x * 2f + b.y, b.z * 2f + b.y))
    val i3 = part.vertex(c, n, null, uv.set(c.x * 2f + c.y, c.z * 2f + c.y))
    part.triangle(i1, i2, i3)
}

/** Bosque: pinos y arboles frondosos combinados en un unico modelo (pocas llamadas de dibujo). */
class Forest(terrain: Terrain, tex: TextureBank) : Disposable {
    val model: Model
    val instance: ModelInstance
    val rockModel = buildRockModel(tex.rock, 1)
    val boulders = ArrayList<ModelInstance>()
    /** Posiciones de troncos para colisiones simples (x, z, radio). */
    val trunks = ArrayList<Vector3>()

    init {
        MathUtils.random.setSeed(7)
        val mb = ModelBuilder()
        mb.begin()
        val barkMat = Material(TextureAttribute.createDiffuse(tex.bark), ColorAttribute.createDiffuse(Color.WHITE))
        val pineMat = Material(TextureAttribute.createDiffuse(tex.leaves), ColorAttribute.createDiffuse(0.75f, 0.85f, 0.8f, 1f))
        val oakMat = Material(TextureAttribute.createDiffuse(tex.leaves), ColorAttribute.createDiffuse(1.25f, 1.25f, 0.9f, 1f))
        lateinit var bark: MeshPartBuilder
        lateinit var pine: MeshPartBuilder
        lateinit var oak: MeshPartBuilder
        val m = Matrix4()
        var placed = 0
        var tries = 0
        val nrm = Vector3()
        while (placed < 420 && tries < 6000) {
            tries++
            val x = rnd(-170f, 170f)
            val z = rnd(-170f, 170f)
            val d = sqrt(x * x + z * z)
            if (d < 14f || d > 175f) continue
            val h = terrain.heightAt(x, z)
            if (h < 1.3f || h > 55f) continue
            if (terrain.normalAt(x, z, nrm).y < 0.83f) continue
            val mask = Noise.fbm(x * 0.02f, z * 0.02f, 3, 99)
            if (mask < 0.42f && MathUtils.random() > 0.15f) continue
            if (placed % 40 == 0) {
                val g = placed / 40
                mb.node()
                bark = mb.part("bark$g", GL20.GL_TRIANGLES, ATTRS, barkMat)
                pine = mb.part("pine$g", GL20.GL_TRIANGLES, ATTRS, pineMat)
                oak = mb.part("oak$g", GL20.GL_TRIANGLES, ATTRS, oakMat)
            }
            val s = rnd(0.8f, 1.5f)
            val yaw = rnd(0f, 360f)
            val broadleaf = h < 22f && MathUtils.random() < 0.4f
            if (!broadleaf) {
                m.setToTranslation(x, h + 1.0f * s, z).rotate(Vector3.Y, yaw)
                bark.setVertexTransform(m)
                CylinderShapeBuilder.build(bark, 0.35f * s, 2.2f * s, 0.35f * s, 7)
                val tiers = floatArrayOf(2.7f, 4.0f, 5.2f)
                val widths = floatArrayOf(3.4f, 2.6f, 1.7f)
                val heights = floatArrayOf(3.2f, 2.8f, 2.4f)
                for (t in 0..2) {
                    m.setToTranslation(x, h + tiers[t] * s, z).rotate(Vector3.Y, yaw + t * 20f)
                    pine.setVertexTransform(m)
                    ConeShapeBuilder.build(pine, widths[t] * s, heights[t] * s, widths[t] * s, 9)
                }
            } else {
                m.setToTranslation(x, h + 1.4f * s, z).rotate(Vector3.Y, yaw)
                bark.setVertexTransform(m)
                CylinderShapeBuilder.build(bark, 0.45f * s, 2.8f * s, 0.45f * s, 7)
                for (b in 0 until 4) {
                    val a = b * 90f + yaw
                    val r = if (b == 0) 0f else 0.9f * s
                    val ox = MathUtils.cosDeg(a) * r
                    val oz = MathUtils.sinDeg(a) * r
                    val sz = rnd(2.2f, 3.0f) * s
                    m.setToTranslation(x + ox, h + (3.6f + rnd(-0.3f, 0.6f)) * s, z + oz).rotate(Vector3.Y, a)
                    oak.setVertexTransform(m)
                    SphereShapeBuilder.build(oak, sz, sz * 0.85f, sz, 8, 6)
                }
            }
            trunks += Vector3(x, z, 0.5f * s)
            placed++
        }
        model = mb.end()
        instance = ModelInstance(model)

        // Peñascos dispersos
        var rocks = 0
        tries = 0
        while (rocks < 55 && tries < 2000) {
            tries++
            val x = rnd(-160f, 160f)
            val z = rnd(-160f, 160f)
            if (x * x + z * z < 30f * 30f) continue
            val h = terrain.heightAt(x, z)
            if (h < -1f || h > 70f) continue
            val s = rnd(1f, 4f)
            val inst = ModelInstance(rockModel)
            inst.transform.setToTranslation(x, h + s * 0.15f, z)
                .rotate(Vector3.Y, rnd(0f, 360f)).rotate(Vector3.X, rnd(-15f, 15f))
                .scale(s * rnd(0.9f, 1.4f), s, s * rnd(0.9f, 1.4f))
            boulders += inst
            trunks += Vector3(x, z, s * 0.6f)
            rocks++
        }
        MathUtils.random.setSeed(System.nanoTime())
    }

    override fun dispose() {
        model.dispose()
        rockModel.dispose()
    }
}
