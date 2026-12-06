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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

interface Effect {
    /** Devuelve false cuando el efecto termino. */
    fun update(dt: Float): Boolean
}

/** Fuego en el suelo: arde un rato, quema el terreno y prende los arboles cercanos. */
class Fire(val x: Float, val y: Float, val z: Float, val radius: Float, var life: Float) { var tick = 0f }

/** Cristal de entrenamiento flotante. */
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
    private var placed = false

    fun place(around: Vector3) {
        val t = world.terrain
        for (i in 0 until 40) {
            val a = rnd(0f, MathUtils.PI2)
            val r = rnd(26f, 95f)
            val x = around.x + MathUtils.cos(a) * r
            val z = around.z + MathUtils.sin(a) * r
            val h = t.heightAt(x, z)
            if (h < 1.2f || h > 40f) continue
            var free = true
            t.forColliders(x, z, 2f) { free = false }
            if (!free) continue
            base.set(x, h, z)
            placed = true
            break
        }
        pedestal.transform.setToTranslation(base.x, base.y + 0.25f, base.z).scale(1.6f, 1.2f, 1.6f)
        hp = 100f; alive = true; offset.setZero(); offVel.setZero()
    }

    fun hit(dmg: Float, knock: Vector3, e: Element) {
        if (!alive) return
        hp -= dmg
        flash = 0.15f
        offVel.add(knock)
        if (hp <= 0f) {
            alive = false
            respawn = 5f
            world.fx.sparkle(center, Color(0.75f, 0.55f, 1f, 1f), 50, 10f)
            world.fx.burst(e, center, 1f)
            world.light.addLight(center.x, center.y, center.z, 0.7f, 0.5f, 1f, 12f)
            world.score++
            world.shake(0.25f)
        }
    }

    fun update(dt: Float, time: Float, hero: Vector3) {
        if (!alive) {
            respawn -= dt
            if (respawn <= 0f) place(hero)
            return
        }
        val dx = base.x - hero.x; val dz = base.z - hero.z
        if (dx * dx + dz * dz > 150f * 150f || !placed) { place(hero); return }
        offVel.mulAdd(offset, -30f * dt)
        offVel.scl(1f / (1f + 4f * dt))
        offset.mulAdd(offVel, dt)
        offset.clamp(0f, 5f)
        flash -= dt
        spin += dt * 60f
        center.set(base).add(offset).add(0f, 2.3f + MathUtils.sin(time * 2f + base.x) * 0.2f, 0f)
        crystal.transform.setToTranslation(center).rotate(Vector3.Y, spin)
        val c = crystal.materials.first().get(ColorAttribute::class.java, ColorAttribute.Diffuse)
        if (flash > 0f) c.color.set(1f, 1f, 1f, 1f) else c.color.set(0.55f, 0.3f, 0.95f, 1f)
        if (MathUtils.random() < 0.15f)
            world.fx.p.emit(center.x, center.y, center.z, rnd(-0.5f, 0.5f), rnd(0.2f, 1f), rnd(-0.5f, 0.5f),
                0.9f, 0.4f, 0.05f, Fx.GLOW0, Fx.GLOW1, tile = Particles.PUFF)
        world.light.addLight(center.x, center.y, center.z, 0.35f, 0.2f, 0.6f, 7f)
    }

    fun render(batch: ModelBatch, env: Environment) {
        batch.render(pedestal, env)
        if (alive) batch.render(crystal, env)
    }
}

/**
 * Contiene todo lo dinamico: efectos de ataques, fisica de rocas/escombros, fuegos, arboles ardiendo,
 * olas en el lago, dianas y temblor de camara.
 */
class World(val terrain: Terrain, val fx: Fx, val light: Lighting, val rockModel: Model) : PhysicsEvents, Disposable {
    val crystalModel: Model = ModelBuilder().createSphere(0.9f, 1.6f, 0.9f, 4, 2,
        Material(ColorAttribute.createDiffuse(0.55f, 0.3f, 0.95f, 1f), ColorAttribute.createEmissive(0.25f, 0.1f, 0.45f, 1f),
            ColorAttribute.createSpecular(0.9f, 0.9f, 0.9f, 1f)),
        (Usage.Position or Usage.Normal).toLong())
    private val woodModel: Model = ModelBuilder().createBox(1f, 1f, 1f,
        Material(ColorAttribute.createDiffuse(0.33f, 0.22f, 0.13f, 1f)), (Usage.Position or Usage.Normal).toLong())
    val physics = Physics(terrain, this)
    val effects = ArrayList<Effect>()
    val targets = ArrayList<Target>()
    val fires = ArrayList<Fire>()
    private val burning = ArrayList<Tree>()
    val ripples = FloatArray(Terrain.MAX_RIPPLES * 4)
    private var ripI = 0
    var score = 0
    var shakeAmount = 0f
        private set
    var time = 0f
        private set
    private val tmp = Vector3()
    private val tmp2 = Vector3()
    private var igniteTimer = 0f

    init {
        repeat(9) { targets += Target(this) }
        terrain.treeListener = { t -> spawnLogs(t) }
    }

    fun shake(a: Float) { shakeAmount = max(shakeAmount, a) }

    // ------------------------------------------------------------ eventos de fisica

    override fun splash(x: Float, z: Float, strength: Float) {
        tmp.set(x, WorldGen.WATER, z)
        fx.splash(tmp, strength.coerceIn(0.3f, 2f))
        addRipple(x, z, strength.coerceIn(0.3f, 2f))
    }

    override fun impactDust(x: Float, y: Float, z: Float, strength: Float) {
        fx.dust(x, y, z, (strength * 0.4f).toInt().coerceIn(1, 6), 0.5f + strength * 0.05f)
    }

    fun addRipple(x: Float, z: Float, strength: Float) {
        val i = ripI * 4
        ripples[i] = x; ripples[i + 1] = z; ripples[i + 2] = light.time; ripples[i + 3] = strength
        ripI = (ripI + 1) % Terrain.MAX_RIPPLES
    }

    // ------------------------------------------------------------ objetos fisicos

    fun spawnRock(pos: Vector3, vel: Vector3, size: Float, mass: Float): Body {
        val b = Body(ModelInstance(rockModel), 0.5f, mass)
        b.scale = size
        b.pos.set(pos); b.vel.set(vel)
        b.ang.set(rnd(-6f, 6f), rnd(-6f, 6f), rnd(-6f, 6f))
        b.rot.setEulerAngles(rnd(0f, 360f), rnd(0f, 360f), rnd(0f, 360f))
        b.restitution = 0.3f
        b.life = 25f
        physics.add(b)
        return b
    }

    fun spawnDebris(c: Vector3, n: Int, force: Float, size: Float = 0.3f) {
        repeat(n) {
            tmp.set(rnd(-1f, 1f), rnd(0.4f, 1.2f), rnd(-1f, 1f)).nor().scl(force * rnd(0.5f, 1f))
            val b = spawnRock(tmp2.set(c).add(rnd(-0.5f, 0.5f), 0.3f, rnd(-0.5f, 0.5f)), tmp, size * rnd(0.6f, 1.3f), 0.8f)
            b.life = 8f
        }
    }

    private fun spawnLogs(t: Tree) {
        val h = t.height
        fx.leaves(tmp.set(t.x, t.y + h * 0.6f, t.z), if (t.kind == 1) 22 else 14)
        fx.dust(t.x, t.y, t.z, 4, 1.2f)
        for (i in 0 until 3) {
            val b = Body(ModelInstance(woodModel), 0.42f, 3f)
            b.scale = 0.5f; b.stretch.set(0.55f, 0.55f, 2.2f)
            b.pos.set(t.x + rnd(-0.3f, 0.3f), t.y + 0.6f + i * 1.3f, t.z + rnd(-0.3f, 0.3f))
            b.vel.set(rnd(-3f, 3f), rnd(2f, 6f), rnd(-3f, 3f))
            b.ang.set(rnd(-5f, 5f), rnd(-5f, 5f), rnd(-5f, 5f))
            b.rot.setEulerAngles(rnd(0f, 360f), rnd(0f, 360f), 0f)
            b.buoyancy = 1.3f; b.life = 22f; b.restitution = 0.25f
            physics.add(b)
        }
    }

    // ------------------------------------------------------------ terreno y fuego

    fun flash(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, radius: Float, dur: Float) {
        effects += object : Effect {
            var t = dur
            override fun update(dt: Float): Boolean {
                t -= dt
                val k = (t / dur).coerceIn(0f, 1f)
                light.addLight(x, y, z, r * k, g * k, b * k, radius)
                return t > 0f
            }
        }
    }

    fun crater(x: Float, z: Float, radius: Float, depth: Float, scorch: Float = 0f) {
        terrain.crater(x, z, radius, depth, scorch)
        physics.wakeAround(x, z, radius * 3f)
    }

    fun ignite(t: Tree) {
        if (t.state != 0) return
        t.state = 1; t.burnT = 0f
        burning += t
    }

    fun igniteTrees(x: Float, z: Float, r: Float, chance: Float) {
        terrain.forTrees(x, z, r) { t -> if (t.state == 0 && MathUtils.random() < chance) ignite(t) }
    }

    fun addFire(x: Float, z: Float, radius: Float, life: Float) {
        val g = terrain.heightAt(x, z)
        if (g < WorldGen.WATER + 0.1f) return
        if (fires.size > 60) fires.removeAt(0)
        fires += Fire(x, g, z, radius, life)
    }

    fun extinguish(x: Float, z: Float, r: Float) {
        for (f in fires) {
            val dx = f.x - x; val dz = f.z - z
            if (dx * dx + dz * dz < r * r) { f.life = 0f; fx.steam(tmp.set(f.x, f.y + 0.3f, f.z), 3) }
        }
        val it = burning.iterator()
        while (it.hasNext()) {
            val t = it.next()
            val dx = t.x - x; val dz = t.z - z
            if (dx * dx + dz * dz < r * r) {
                terrain.setTreeState(t, 2); it.remove()
                fx.steam(tmp.set(t.x, t.y + t.height * 0.5f, t.z), 8)
            }
        }
    }

    /** Rafaga de viento: empuja cuerpos y hace oscilar los arboles. */
    fun gust(x: Float, y: Float, z: Float, radius: Float, strength: Float) {
        physics.push(x, y, z, radius, strength, 0.4f)
        light.setGust(x, z, radius * 1.6f, (strength / 14f).coerceAtMost(2f))
    }

    // ------------------------------------------------------------ dano

    /** Aplica daño en una esfera. Si [once] no es null, cada diana solo recibe daño una vez por ataque. */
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

    // ------------------------------------------------------------ actualizacion

    private var ensureT = 0f

    fun update(dt: Float, hero: Vector3) {
        time += dt
        shakeAmount = max(0f, shakeAmount - dt * 1.5f)
        var i = 0
        while (i < effects.size) {
            if (!effects[i].update(dt)) {
                effects[i] = effects[effects.size - 1]
                effects.removeAt(effects.size - 1)
            } else i++
        }
        physics.step(dt)
        // cuerpos calientes y golpes contra dianas
        for (b in physics.bodies) {
            if (b.hot > 0f) {
                b.hot -= dt
                fx.fire(b.pos.x, b.pos.y, b.pos.z, 1, 0.2f, 0.4f, 0.8f)
                light.addLight(b.pos.x, b.pos.y, b.pos.z, 1.6f, 0.8f, 0.3f, 8f)
            }
            if (!b.sleeping && b.speed() > 5f) {
                for (t in targets) {
                    if (!t.alive) continue
                    if (t.center.dst2(b.pos) < (b.radius * b.scale + 1f) * (b.radius * b.scale + 1f)) {
                        tmp.set(b.vel).scl(0.4f)
                        t.hit(min(80f, b.speed() * b.mass * 1.3f), tmp, Element.TIERRA)
                        b.vel.scl(0.6f)
                    }
                }
            }
        }
        updateFires(dt)
        updateBurning(dt)
        igniteTimer += dt
        for (t in targets) t.update(dt, time, hero)
    }

    private fun updateFires(dt: Float) {
        val it = fires.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.life -= dt
            if (f.life <= 0f) { it.remove(); continue }
            val k = min(1f, f.life)
            val n = max(1, (f.radius * 1.5f * k).toInt())
            repeat(n) {
                val a = rnd(0f, MathUtils.PI2); val r = rnd(0f, f.radius)
                fx.fire(f.x + MathUtils.cos(a) * r, f.y + 0.1f, f.z + MathUtils.sin(a) * r, 1, 0.1f, 1.8f, 0.8f * k + 0.3f)
            }
            light.addLight(f.x, f.y + 1f, f.z, 1.6f * k, 0.75f * k, 0.25f * k, 9f + f.radius * 2f)
            f.tick += dt
            if (f.tick > 0.5f) {
                f.tick = 0f
                terrain.scorch(f.x, f.z, f.radius + 0.8f, 0.2f)
                igniteTrees(f.x, f.z, f.radius + 2.5f, 0.3f)
            }
        }
    }

    private fun updateBurning(dt: Float) {
        val it = burning.iterator()
        var spread = false
        if (igniteTimer > 0.6f) { igniteTimer = 0f; spread = true }
        while (it.hasNext()) {
            val t = it.next()
            if (t.state != 1) { it.remove(); continue }
            t.burnT += dt
            val h = t.height
            val k = if (t.burnT < 1.5f) t.burnT / 1.5f else 1f
            repeat(3) {
                val a = rnd(0f, MathUtils.PI2); val r = rnd(0f, 1.1f * t.scale)
                fx.fire(t.x + MathUtils.cos(a) * r, t.y + h * rnd(0.3f, 0.85f), t.z + MathUtils.sin(a) * r, 1, 0.2f, 2.8f, 1.5f * k * t.scale)
            }
            if (MathUtils.random() < 0.35f) fx.smoke(t.x, t.y + h * 0.9f, t.z, 2.4f)
            light.addLight(t.x, t.y + h * 0.6f, t.z, 2.0f * k, 0.95f * k, 0.3f * k, 16f + h)
            if (spread) igniteTreesNear(t)
            if (t.burnT > 7f) {
                terrain.setTreeState(t, 2)
                it.remove()
                terrain.scorch(t.x, t.z, 3.2f, 0.6f)
                fx.ember(t.x, t.y + h * 0.5f, t.z, 14, 6f)
                fx.smoke(t.x, t.y + h * 0.6f, t.z, 3f)
            }
        }
    }

    private fun igniteTreesNear(src: Tree) {
        terrain.forTrees(src.x, src.z, 5f) { t -> if (t.state == 0 && MathUtils.random() < 0.28f) ignite(t) }
    }

    fun renderObjects(batch: ModelBatch, env: Environment) {
        for (b in physics.bodies) b.model?.let { if (!b.removed) batch.render(it, env) }
        for (t in targets) t.render(batch, env)
        for (e in effects) if (e is Renderable3D) e.render(batch, env)
    }

    override fun dispose() { crystalModel.dispose(); woodModel.dispose() }
}

/** Efectos que dibujan modelos 3D (por ejemplo los picos de roca). */
interface Renderable3D { fun render(batch: ModelBatch, env: Environment) }
