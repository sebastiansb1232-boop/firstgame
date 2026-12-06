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
    val mat = Material(TextureAttribute.createDiffuse(texture), ColorAttribute.createDiffuse(1.25f, 1.2f, 1.14f, 1f))
    val part = mb.part("rock", GL20.GL_TRIANGLES, ATTRS, mat)
    val lat = 9
    val lon = 14
    val pts = Array(lat + 1) { arrayOfNulls<Vector3>(lon + 1) }
    for (i in 0..lat) {
        val th = MathUtils.PI * i / lat
        for (j in 0..lon) {
            val ph = MathUtils.PI2 * (j % lon) / lon
            val x = MathUtils.sin(th) * MathUtils.cos(ph)
            val y = MathUtils.cos(th)
            val z = MathUtils.sin(th) * MathUtils.sin(ph)
            val n = Noise.value(x * 2.1f + 5f + seed, z * 2.1f + y * 1.7f, 77 + seed)
            val n2 = Noise.value(x * 5.3f + 11f + seed, z * 5.3f + y * 4.1f, 91 + seed)
            val r = 0.5f * (0.76f + 0.36f * n + 0.10f * n2)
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

