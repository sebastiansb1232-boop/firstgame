package com.elementos.juego

import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.g3d.decals.CameraGroupStrategy
import com.badlogic.gdx.graphics.g3d.decals.Decal
import com.badlogic.gdx.graphics.g3d.decals.DecalBatch
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable

/** Sistema de particulas billboard con atlas (humo, llama, chispa, estela), rotacion y alineacion con la velocidad. */
class Particles(private val cam: Camera, atlas: Texture) : Disposable {
    class P {
        val pos = Vector3(); val vel = Vector3()
        var life = 0f; var max = 1f
        var s0 = 1f; var s1 = 1f
        val c0 = Color(); val c1 = Color()
        var grav = 0f; var drag = 0f
        var tile = 0; var rot = 0f; var rotVel = 0f
        var aspect = 1f; var align = false
        lateinit var decal: Decal
    }

    companion object {
        const val MAX = 3600
        const val PUFF = 0; const val FLAME = 1; const val SPARK = 2; const val WISP = 3
    }

    private val regions = Array(4) { TextureRegion(atlas, (it % 2) * 256, (it / 2) * 256, 256, 256) }
    private val free = ArrayList<P>(MAX)
    private val alive = ArrayList<P>(MAX)
    private val batch = DecalBatch(MAX, CameraGroupStrategy(cam))
    private val camRight = Vector3()

    init { repeat(MAX) { free += P().apply { decal = Decal.newDecal(1f, 1f, regions[0], true) } } }

    val count get() = alive.size

    fun emit(
        x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float,
        life: Float, s0: Float, s1: Float, c0: Color, c1: Color,
        grav: Float = 0f, drag: Float = 0f, additive: Boolean = true,
        tile: Int = PUFF, rot: Float = 0f, rotVel: Float = 0f, aspect: Float = 1f, align: Boolean = false,
    ) {
        if (free.isEmpty()) return
        val p = free.removeAt(free.size - 1)
        p.pos.set(x, y, z); p.vel.set(vx, vy, vz)
        p.life = life; p.max = life
        p.s0 = s0; p.s1 = s1
        p.c0.set(c0); p.c1.set(c1)
        p.grav = grav; p.drag = drag
        p.tile = tile; p.rot = rot; p.rotVel = rotVel; p.aspect = aspect; p.align = align
        p.decal.textureRegion = regions[tile]
        if (additive) p.decal.setBlending(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        else p.decal.setBlending(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        alive += p
    }

    fun update(dt: Float) {
        var i = 0
        while (i < alive.size) {
            val p = alive[i]
            p.life -= dt
            if (p.life <= 0f) {
                alive[i] = alive[alive.size - 1]
                alive.removeAt(alive.size - 1)
                free += p
                continue
            }
            p.vel.y -= p.grav * dt
            if (p.drag > 0f) p.vel.scl(1f / (1f + p.drag * dt))
            p.pos.mulAdd(p.vel, dt)
            p.rot += p.rotVel * dt
            i++
        }
    }

    fun render() {
        camRight.set(cam.direction).crs(cam.up).nor()
        for (p in alive) {
            val t = 1f - p.life / p.max
            val s = lerp(p.s0, p.s1, t)
            val d = p.decal
            d.setPosition(p.pos)
            d.setDimensions(s * p.aspect, s)
            d.setColor(lerp(p.c0.r, p.c1.r, t), lerp(p.c0.g, p.c1.g, t), lerp(p.c0.b, p.c1.b, t), lerp(p.c0.a, p.c1.a, t))
            d.lookAt(cam.position, cam.up)
            if (p.align) {
                val vr = p.vel.dot(camRight); val vu = p.vel.dot(cam.up)
                d.rotateZ(MathUtils.atan2(vu, vr) * MathUtils.radiansToDegrees)
            } else if (p.rot != 0f) d.rotateZ(p.rot * MathUtils.radiansToDegrees)
            batch.add(d)
        }
        batch.flush()
    }

    override fun dispose() = batch.dispose()
}
