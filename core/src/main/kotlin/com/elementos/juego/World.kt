package com.elementos.juego

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable

/** Diana de entrenamiento: un cristal flotante sobre un pedestal de roca. */
class Target(private val world: World) {
    val base = Vector3()
    val offset = Vector3()
    private val offVel = Vector3()
    var hp = 100f
    var alive = true
    private var respawn = 0f
    private var flash = 0f
    private var spin = rnd(0f, 360f)
    val crystal = ModelInstance(world.crystalModel)
    val pedestal = ModelInstance(world.rockModel)
    val center = Vector3()

    init { place() }

    fun place() {
        val t = world.terrain
        for (i in 0 until 200) {
            val a = rnd(0f, MathUtils.PI2)
            val r = rnd(16f, 75f)
            val x = MathUtils.cos(a) * r
            val z = MathUtils.sin(a) * r
            val h = t.heightAt(x, z)
            if (h > 1f && h < 25f) { base.set(x, h, z); break }
        }
        pedestal.transform.setToTranslation(base.x, base.y + 0.25f, base.z).scale(1.6f, 1.2f, 1.6f)
        hp = 100f; alive = true; offset.setZero(); offVel.setZero()
    }

    fun hit(dmg: Float, knock: Vector3, e: Element) {
        if (!alive) return
        hp -= dmg
        flash = 0.15f
        offVel.mulAdd(knock, 1f)
        if (hp <= 0f) {
            alive = false
            respawn = 4f
            world.fx.sparkle(center, Color(0.75f, 0.55f, 1f, 1f), 50, 10f)
            world.fx.burst(e, center, 1f)
            world.score++
            world.shake(0.25f)
        }
    }

    fun update(dt: Float, time: Float) {
        if (!alive) {
            respawn -= dt
            if (respawn <= 0f) place()
            return
        }
        // Muelle que devuelve el cristal a su sitio tras un empujon
        offVel.mulAdd(offset, -30f * dt)
        offVel.scl(1f / (1f + 4f * dt))
        offset.mulAdd(offVel, dt)
        offset.clamp(0f, 4f)
        flash -= dt
        spin += dt * 60f
        center.set(base).add(offset).add(0f, 2.3f + MathUtils.sin(time * 2f + base.x) * 0.2f, 0f)
        crystal.transform.setToTranslation(center).rotate(Vector3.Y, spin)
        val c = crystal.materials.first().get(ColorAttribute::class.java, ColorAttribute.Diffuse)
        if (flash > 0f) c.color.set(1f, 1f, 1f, 1f) else c.color.set(0.55f, 0.3f, 0.95f, 1f)
        if (MathUtils.random() < 0.1f)
            world.fx.p.emit(center.x, center.y, center.z, rnd(-0.5f, 0.5f), rnd(0.2f, 1f), rnd(-0.5f, 0.5f),
                0.8f, 0.35f, 0.05f, GLOW0, GLOW1)
    }

    fun render(batch: ModelBatch, env: Environment) {
        batch.render(pedestal, env)
        if (alive) batch.render(crystal, env)
    }

    companion object {
        val GLOW0 = Color(0.8f, 0.6f, 1f, 0.9f)
        val GLOW1 = Color(0.5f, 0.3f, 1f, 0f)
    }
}

/** Contiene todo lo dinamico del mundo: efectos de ataques, rocas animadas, dianas, temblor de camara. */
class World(val terrain: Terrain, val fx: Fx, val rockModel: Model, private val trunks: List<Vector3>) : Disposable {
    val crystalModel: Model = ModelBuilder().createSphere(0.9f, 1.6f, 0.9f, 4, 2,
        Material(ColorAttribute.createDiffuse(0.55f, 0.3f, 0.95f, 1f), ColorAttribute.createEmissive(0.25f, 0.1f, 0.45f, 1f),
            ColorAttribute.createSpecular(0.9f, 0.9f, 0.9f, 1f)),
        (Usage.Position or Usage.Normal).toLong())
    val effects = ArrayList<Effect>()
    val rocks = ArrayList<ModelInstance>()
    val targets = ArrayList<Target>()
    var score = 0
    var shakeAmount = 0f
        private set
    private var time = 0f
    private val tmp = Vector3()
    private val tmpN = Vector3()

    init { repeat(10) { targets += Target(this) } }

    fun shake(a: Float) { shakeAmount = kotlin.math.max(shakeAmount, a) }

    /** true si (x,z) no es transitable: agua profunda, borde del mapa o tronco. */
    fun blocked(x: Float, z: Float): Boolean {
        if (x * x + z * z > Terrain.PLAY_RADIUS * Terrain.PLAY_RADIUS) return true
        val h = terrain.heightAt(x, z)
        if (h < -1.2f || h > 45f) return true
        if (terrain.normalAt(x, z, tmpN).y < 0.62f) return true
        for (t in trunks) {
            val dx = t.x - x
            val dz = t.y - z
            if (dx * dx + dz * dz < (t.z + 0.4f) * (t.z + 0.4f)) return true
        }
        return false
    }

    /**
     * Aplica daño en una esfera. Si [once] no es null, cada diana solo recibe daño una vez por ataque.
     * Devuelve cuantas dianas fueron golpeadas.
     */
    fun damage(c: Vector3, radius: Float, dmg: Float, knock: Float, e: Element,
               once: MutableSet<Target>? = null, up: Float = 0.3f): Int {
        var hits = 0
        for (t in targets) {
            if (!t.alive) continue
            if (t.center.dst2(c) > (radius + 0.8f) * (radius + 0.8f)) continue
            if (once != null && !once.add(t)) continue
            tmp.set(t.center).sub(c); tmp.y = 0f
            if (tmp.isZero(0.001f)) tmp.set(0f, 0f, 1f)
            tmp.nor().scl(knock); tmp.y = knock * up
            t.hit(dmg, tmp, e)
            hits++
        }
        return hits
    }

    fun update(dt: Float) {
        time += dt
        shakeAmount = kotlin.math.max(0f, shakeAmount - dt * 1.5f)
        var i = 0
        while (i < effects.size) {
            if (!effects[i].update(dt)) {
                effects[i] = effects[effects.size - 1]
                effects.removeAt(effects.size - 1)
            } else i++
        }
        for (t in targets) t.update(dt, time)
    }

    fun render(batch: ModelBatch, env: Environment) {
        for (r in rocks) batch.render(r, env)
        for (t in targets) t.render(batch, env)
    }

    override fun dispose() = crystalModel.dispose()
}
