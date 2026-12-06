package com.elementos.juego

import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Ejecuta un trozo de codigo tras un retraso (para sincronizar el ataque con el golpe de la animacion). */
class Delayed(private var t: Float, private val fn: () -> Unit) : Effect {
    override fun update(dt: Float): Boolean { t -= dt; if (t <= 0f) { fn(); return false }; return true }
}

/** Crea el ataque correcto segun elemento + combo (postura de pies). */
class Combat(private val world: World, private val hero: Hero) {
    private val tmp = Vector3()

    fun duration(c: Combo) = when (c) { Combo.DISPARO -> 0.75f; Combo.POTENTE -> 1.2f; Combo.AREA -> 1.05f; Combo.IMPULSO -> 0.6f }

    fun cast(e: Element, c: Combo, aimIn: Vector3, sideDirIn: Vector3, power: Float) {
        val aim = Vector3(aimIn).nor()
        val side = Vector3(sideDirIn)
        val dur = duration(c)
        hero.playAttack(e, c, dur)
        hero.moveLock = dur * 0.8f
        val delay = dur * 0.36f
        if (c == Combo.IMPULSO) {
            world.effects += Delayed(delay) { world.effects += Dash(world, hero, e, side, power) }
            return
        }
        world.effects += Delayed(delay) { spawn(e, c, aim, power) }
    }

    private fun muzzle(aim: Vector3): Vector3 =
        Vector3(hero.handL).add(hero.handR).scl(0.5f).mulAdd(aim, 0.35f)

    private fun spawn(e: Element, c: Combo, aim: Vector3, power: Float) {
        val w = world
        val m = muzzle(aim)
        w.shake(0.12f)
        when (c) {
            Combo.DISPARO -> when (e) {
                Element.FUEGO -> w.effects += Shot(w, e, m, Vector3(aim).scl(34f).add(0f, 1.5f, 0f), 2.5f, power)
                Element.AIRE -> w.effects += Shot(w, e, m, Vector3(aim).scl(52f), 0f, power)
                Element.AGUA -> w.effects += Shot(w, e, m, Vector3(aim).scl(32f).add(0f, 3f, 0f), 9f, power)
                Element.TIERRA -> throwRock(aim, power)
            }
            Combo.POTENTE -> when (e) {
                Element.FUEGO -> w.effects += FlameStream(w, hero, aim, power)
                Element.AIRE -> w.effects += Tornado(w, Vector3(hero.pos).mulAdd(aim, 3f), aim, power)
                Element.TIERRA -> w.effects += SpikeWall(w, Vector3(hero.pos).mulAdd(aim, 2f), aim, power)
                Element.AGUA -> w.effects += Wave(w, Vector3(hero.pos).mulAdd(aim, 2f), aim, power)
            }
            Combo.AREA -> {
                w.effects += Ring(w, e, Vector3(hero.pos), 12f + 5f * power, if (e == Element.TIERRA) 1.3f else 1.0f, power)
                if (e == Element.TIERRA) w.shake(1.0f) else w.shake(0.3f)
            }
            Combo.IMPULSO -> {}
        }
    }

    private fun throwRock(aim: Vector3, power: Float) {
        val w = world
        val start = Vector3(hero.pos).mulAdd(aim, 1.2f).add(0f, 1.3f, 0f)
        w.fx.dust(hero.pos.x + aim.x * 1.4f, hero.pos.y, hero.pos.z + aim.z * 1.4f, 10, 1.2f)
        w.fx.debris(Vector3(hero.pos.x + aim.x * 1.4f, hero.pos.y + 0.2f, hero.pos.z + aim.z * 1.4f), 8, 4f)
        val size = 0.9f + 0.5f * power
        val b = w.spawnRock(start, Vector3(aim).scl(30f).add(0f, 5.5f, 0f), size, 7f * size)
        b.radius = 0.5f
        var used = false
        b.onImpact = { body, impact, _ ->
            if (!used && impact > 7f) {
                used = true
                val p = Vector3(body.pos)
                w.crater(p.x, p.z, 2.4f * size, 1.3f * size)
                w.fx.burst(Element.TIERRA, p, 1.3f)
                w.spawnDebris(p, 7, 9f, 0.35f)
                w.physics.push(p.x, p.y, p.z, 7f, 12f, 0.6f)
                w.damage(p, 4.2f, 60f * power, 11f, Element.TIERRA)
                w.terrain.destroyTreesIn(p.x, p.z, 2f * size)
                w.shake(0.55f)
            }
        }
    }
}

/** Proyectil: bola de fuego, cuchilla de viento o esfera de agua. */
class Shot(private val world: World, private val e: Element, start: Vector3, private val vel: Vector3,
           private val gravity: Float, private val power: Float) : Effect {
    private val pos = Vector3(start)
    private var life = 2.4f
    private val tmp = Vector3()

    override fun update(dt: Float): Boolean {
        life -= dt
        vel.y -= gravity * dt
        val steps = max(1, ceil(vel.len() * dt / 0.6f).toInt())
        val h = dt / steps
        for (s in 0 until steps) {
            pos.mulAdd(vel, h)
            if (collides()) { impact(); return false }
        }
        val fx = world.fx
        when (e) {
            Element.FUEGO -> {
                fx.fire(pos.x, pos.y, pos.z, 4, 0.2f, 0.5f, 1.5f)
                fx.p.emit(pos.x, pos.y, pos.z, 0f, 0f, 0f, 0.14f, 1.6f, 0.9f, Fx.CORE0, Fx.CORE1, tile = Particles.PUFF)
                world.light.addLight(pos.x, pos.y, pos.z, 2.6f, 1.25f, 0.45f, 17f)
            }
            Element.AIRE -> {
                repeat(2) { tmp.randomInSphere(0.5f); fx.air(pos.x + tmp.x, pos.y + tmp.y, pos.z + tmp.z, -vel.x * 0.1f + tmp.x, tmp.y, -vel.z * 0.1f + tmp.z, 1f, 0.35f) }
                world.gust(pos.x, pos.y, pos.z, 4f, 3f)
            }
            Element.AGUA -> {
                fx.trail(e, pos, 1.1f)
                world.light.addLight(pos.x, pos.y, pos.z, 0.2f, 0.45f, 0.8f, 7f)
            }
            else -> {}
        }
        return life > 0f
    }

    private fun collides(): Boolean {
        if (life <= 0f) return true
        val g = world.terrain.heightAt(pos.x, pos.z)
        if (pos.y < g + 0.15f) return true
        if (pos.y < WorldGen.WATER + 0.05f && g < WorldGen.WATER) return true
        var hit = false
        world.terrain.forColliders(pos.x, pos.z, 0.4f) { c -> if (pos.y < world.terrain.heightAt(c.x, c.z) + c.h) hit = true }
        if (hit) return true
        for (t in world.targets) if (t.alive && t.center.dst2(pos) < 1.4f * 1.4f) return true
        return false
    }

    private fun impact() {
        val w = world
        val p = Vector3(pos)
        val g = w.terrain.heightAt(p.x, p.z)
        val onWater = g < WorldGen.WATER + 0.1f
        when (e) {
            Element.FUEGO -> {
                if (onWater) { p.y = WorldGen.WATER; w.fx.steam(p, 18); w.addRipple(p.x, p.z, 1.4f); w.fx.splash(p, 0.8f) }
                else {
                    w.crater(p.x, p.z, 2.1f * power, 0.9f * power, 1f)
                    w.terrain.scorch(p.x, p.z, 5.5f, 0.7f)
                    repeat(4) { w.addFire(p.x + rnd(-2.5f, 2.5f), p.z + rnd(-2.5f, 2.5f), 1.3f, rnd(3f, 6f)) }
                    w.igniteTrees(p.x, p.z, 8f, 0.9f)
                }
                w.fx.explosion(p, 0.9f + 0.4f * power)
                w.flash(p.x, p.y + 1f, p.z, 3.5f, 2f, 0.8f, 28f, 0.45f)
                w.physics.push(p.x, p.y, p.z, 8f, 16f, 0.5f)
                w.damage(p, 4.6f, 52f * power, 9f, e)
                w.shake(0.4f)
            }
            Element.AIRE -> {
                w.fx.airBurst(p, 1f)
                w.gust(p.x, p.y, p.z, 8f, 18f)
                w.terrain.destroyTreesIn(p.x, p.z, 1.8f)
                w.damage(p, 4.2f, 30f * power, 13f, e)
                if (onWater) { w.addRipple(p.x, p.z, 1f); p.y = WorldGen.WATER; w.fx.splash(p, 0.6f) }
            }
            Element.AGUA -> {
                if (onWater) { p.y = WorldGen.WATER; w.addRipple(p.x, p.z, 1.5f) }
                w.fx.splash(p, 1.1f)
                w.terrain.soak(p.x, p.z, 5.5f, 0.9f)
                w.extinguish(p.x, p.z, 7f)
                w.physics.push(p.x, p.y, p.z, 7f, 15f, 0.4f)
                w.damage(p, 4.4f, 38f * power, 12f, e)
                w.shake(0.15f)
            }
            else -> {}
        }
    }
}

/** Llamarada: chorro continuo que quema el suelo y prende los arboles. */
class FlameStream(private val world: World, private val hero: Hero, aim: Vector3, private val power: Float) : Effect {
    private val dir = Vector3(aim)
    private var t = 1.15f
    private var tick = 0f
    private val o = Vector3()
    private val tmp = Vector3()

    override fun update(dt: Float): Boolean {
        t -= dt
        val fx = world.fx
        o.set(hero.handL).add(hero.handR).scl(0.5f).mulAdd(dir, 0.3f)
        repeat(12) {
            tmp.randomInSphere(3.2f)
            val sp = rnd(17f, 26f)
            fx.p.emit(o.x, o.y, o.z, dir.x * sp + tmp.x, dir.y * sp + tmp.y + 1f, dir.z * sp + tmp.z,
                rnd(0.4f, 0.65f), 0.5f, 2.8f * (0.8f + power * 0.4f), Fx.FIRE0, Fx.FIRE1, -2f, 1.2f,
                tile = Particles.FLAME, rot = rnd(-0.3f, 0.3f), rotVel = rnd(-1f, 1f))
        }
        repeat(4) {
            tmp.randomInSphere(1.2f)
            fx.p.emit(o.x, o.y, o.z, dir.x * 22f + tmp.x, dir.y * 22f + tmp.y, dir.z * 22f + tmp.z, 0.3f, 0.5f, 1.2f, Fx.CORE0, Fx.CORE1, 0f, 1f, tile = Particles.FLAME)
        }
        if (MathUtils.random() < 0.5f) fx.ember(o.x + dir.x * 5f, o.y, o.z + dir.z * 5f, 2, 3f)
        if (MathUtils.random() < 0.4f) fx.smoke(o.x + dir.x * 9f, o.y + 1f, o.z + dir.z * 9f, 1.6f)
        world.light.addLight(o.x + dir.x * 6f, o.y, o.z + dir.z * 6f, 3.4f, 1.6f, 0.5f, 24f)
        tick -= dt
        if (tick <= 0f) {
            tick = 0.07f
            var d = 3f
            while (d <= 13f) {
                val x = hero.pos.x + dir.x * d; val z = hero.pos.z + dir.z * d
                val g = world.terrain.heightAt(x, z)
                if (g < WorldGen.WATER + 0.1f) {
                    tmp.set(x, WorldGen.WATER, z)
                    if (MathUtils.random() < 0.5f) world.fx.steam(tmp, 2)
                } else {
                    world.terrain.scorch(x, z, 2.2f, 0.10f)
                    world.igniteTrees(x, z, 2.6f, 0.2f)
                    if (MathUtils.random() < 0.04f) world.addFire(x, z, 1.2f, rnd(2.5f, 5f))
                }
                d += 3.5f
            }
        }
        // dano en cono y empuje
        for (tg in world.targets) {
            if (!tg.alive) continue
            tmp.set(tg.center).sub(hero.pos); tmp.y = 0f
            val d = tmp.len()
            if (d < 14f && d > 0.1f && tmp.scl(1f / d).dot(dir) > 0.86f)
                tg.hit(46f * power * dt, tmp.set(dir).scl(2.5f * dt * 60f), Element.FUEGO)
        }
        world.physics.pushDir(hero.pos.x + dir.x * 6f, hero.pos.z + dir.z * 6f, 6f, dir.x, dir.z, 6f * dt * 60f * 0.1f, 0.1f)
        world.shake(0.06f)
        return t > 0f
    }
}

/** Tornado: gira, levanta rocas y escombros, desarraiga arboles y hace oscilar el bosque. */
class Tornado(private val world: World, start: Vector3, aim: Vector3, private val power: Float) : Effect {
    private val pos = Vector3(start)
    private val dir = Vector3(aim.x, 0f, aim.z).nor()
    private val side = Vector3(-dir.z, 0f, dir.x)
    private var life = 3.6f
    private var t = 0f
    private var tick = 0f
    private var debrisT = 0f
    private val hit = HashSet<Target>()
    private val tmp = Vector3()

    override fun update(dt: Float): Boolean {
        life -= dt; t += dt
        pos.mulAdd(dir, 8.5f * dt)
        pos.mulAdd(side, MathUtils.sin(t * 2.6f) * 3.2f * dt)
        val g = world.terrain.heightAt(pos.x, pos.z)
        val over = g < WorldGen.WATER
        pos.y = max(g, WorldGen.WATER)
        val fx = world.fx
        val hMax = 9f * (0.85f + power * 0.3f)
        repeat(26) {
            val th = rnd(0f, MathUtils.PI2) + t * 7f
            val hh = rnd(0f, hMax)
            val r = 0.5f + hh * 0.42f
            val c = MathUtils.cos(th); val s = MathUtils.sin(th)
            fx.air(pos.x + c * r, pos.y + hh, pos.z + s * r, -s * (6f + r * 1.5f), 2.2f, c * (6f + r * 1.5f), 0.9f + hh * 0.09f, 0.5f)
        }
        if (MathUtils.random() < 0.6f) {
            if (over) { tmp.set(pos.x, WorldGen.WATER, pos.z); fx.splash(tmp, 0.35f) } else fx.dust(pos.x, pos.y, pos.z, 2, 1.8f)
        }
        if (over && MathUtils.random() < 0.25f) world.addRipple(pos.x, pos.z, 1.2f)
        world.light.setGust(pos.x, pos.z, 22f, 1.6f)
        // fuerzas sobre cuerpos: atraer, girar y levantar
        for (b in world.physics.bodies) {
            val dx = b.pos.x - pos.x; val dz = b.pos.z - pos.z
            val d = sqrt(dx * dx + dz * dz)
            if (d > 7.5f || d < 0.01f) continue
            b.wake()
            val k = (1f - d / 7.5f) / (0.6f + b.mass * 0.18f)
            val up = if (b.pos.y - pos.y < hMax) 1f else 0f
            b.vel.x += (-dx / d * 14f + -dz / d * 22f) * k * dt
            b.vel.z += (-dz / d * 14f + dx / d * 22f) * k * dt
            b.vel.y += (30f * up - 4f) * k * dt
        }
        debrisT -= dt
        if (debrisT <= 0f && !over) {
            debrisT = 0.22f
            tmp.set(pos.x + rnd(-2f, 2f), pos.y + 0.3f, pos.z + rnd(-2f, 2f))
            val b = world.spawnRock(tmp, Vector3(rnd(-2f, 2f), 4f, rnd(-2f, 2f)), rnd(0.18f, 0.35f), 0.6f)
            b.life = 7f
        }
        tick -= dt
        if (tick <= 0f) {
            tick = 0.2f
            tmp.set(pos.x, pos.y + 3f, pos.z)
            world.damage(tmp, 4f, 10f * power, 4f, Element.AIRE, null, 3f)
            world.terrain.forTrees(pos.x, pos.z, 2.2f) { tr -> if (tr.state != 3 && MathUtils.random() < 0.55f) world.terrain.destroyTreesIn(tr.x, tr.z, 0.3f) }
        }
        return life > 0f
    }
}

/** Rocas que emergen del suelo: el terreno se queda levantado de forma permanente. */
class SpikeRise(private val world: World, private val x: Float, private val z: Float, private val height: Float, private val mound: Float) : Effect, Renderable3D {
    private val inst = ModelInstance(world.rockModel)
    private val ground = world.terrain.heightAt(x, z)
    private var t = 0f
    private val tiltX = rnd(-12f, 12f); private val tiltZ = rnd(-12f, 12f); private val yaw = rnd(0f, 360f)
    private val w = rnd(0.9f, 1.3f)
    private var raised = 0f
    private val tmp = Vector3()

    init {
        world.physics.push(x, ground, z, 3.2f, 11f, 1.4f)
        world.fx.dust(x, ground, z, 6, 1.3f)
        world.fx.debris(tmp.set(x, ground + 0.3f, z), 6, 5f)
        world.damage(tmp.set(x, ground + 1f, z), 2.4f, 34f, 8f, Element.TIERRA, null, 1.6f)
    }

    override fun update(dt: Float): Boolean {
        t += dt
        if (raised < mound) {
            val inc = min(mound - raised, mound * dt / 0.22f)
            world.terrain.bump(x, z, 2.1f, inc)
            raised += inc
        }
        val k = when {
            t < 0.12f -> t / 0.12f
            t < 2.2f -> 1f
            t < 3.0f -> 1f - (t - 2.2f) / 0.8f
            else -> return false
        }
        val y = ground - height * 0.45f + height * 0.8f * k
        inst.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw).rotate(Vector3.X, tiltX).rotate(Vector3.Z, tiltZ).scale(w, height, w)
        return true
    }

    override fun render(batch: ModelBatch, env: Environment) { batch.render(inst, env) }
}

/** Muro de picos: una linea de rocas que levanta el terreno a su paso. */
class SpikeWall(private val world: World, start: Vector3, aim: Vector3, private val power: Float) : Effect {
    private val pos = Vector3(start)
    private val dir = Vector3(aim.x, 0f, aim.z).nor()
    private val side = Vector3(-dir.z, 0f, dir.x)
    private var traveled = 0f
    private var last = -10f
    private var life = 0.95f

    override fun update(dt: Float): Boolean {
        life -= dt
        val step = 19f * dt
        pos.mulAdd(dir, step); traveled += step
        if (traveled - last > 1.25f) {
            last = traveled
            val g = world.terrain.heightAt(pos.x, pos.z)
            if (g > WorldGen.WATER - 0.3f) {
                for (o in floatArrayOf(-1.5f, 0f, 1.5f)) {
                    val sx = pos.x + side.x * o + rnd(-0.3f, 0.3f); val sz = pos.z + side.z * o + rnd(-0.3f, 0.3f)
                    world.effects += SpikeRise(world, sx, sz, rnd(2.6f, 3.6f) * (0.8f + power * 0.3f), if (o == 0f) 1.7f else 1.0f)
                }
                world.terrain.destroyTreesIn(pos.x, pos.z, 2.2f)
                world.shake(0.15f)
            } else {
                world.addRipple(pos.x, pos.z, 1f)
                world.fx.splash(pos.also { it.y = WorldGen.WATER }, 0.5f)
            }
        }
        return life > 0f
    }
}

/** Ola: avanza empujando todo, empapa y erosiona un cauce permanente. */
class Wave(private val world: World, start: Vector3, aim: Vector3, private val power: Float) : Effect {
    private val pos = Vector3(start)
    private val dir = Vector3(aim.x, 0f, aim.z).nor()
    private val side = Vector3(-dir.z, 0f, dir.x)
    private var life = 1.7f
    private var t = 0f
    private val hit = HashSet<Target>()
    private val tmp = Vector3()

    override fun update(dt: Float): Boolean {
        life -= dt; t += dt
        pos.mulAdd(dir, 15f * dt)
        val g = world.terrain.heightAt(pos.x, pos.z)
        val over = g < WorldGen.WATER
        val y0 = max(g, WorldGen.WATER)
        val fx = world.fx
        val w = 7.5f * (0.8f + power * 0.3f)
        val hMax = 3.2f * (0.8f + power * 0.3f)
        repeat(44) {
            val u = rnd(-1f, 1f)
            val hh = hMax * (1f - u * u) * rnd(0.1f, 1f)
            val x = pos.x + side.x * u * w * 0.5f; val z = pos.z + side.z * u * w * 0.5f
            fx.water(x, y0 + hh, z, dir.x * 14f + rnd(-1f, 1f), rnd(0.3f, 3.5f), dir.z * 14f + rnd(-1f, 1f), 1.5f, 8f)
        }
        repeat(4) {
            val u = rnd(-1f, 1f)
            fx.p.emit(pos.x + side.x * u * w * 0.5f, y0 + 0.2f, pos.z + side.z * u * w * 0.5f, dir.x * 6f, 0.6f, dir.z * 6f, 1.2f, 1.5f, 3.5f,
                Fx.FOAM0, Fx.FOAM1, 0f, 1f, additive = false, tile = Particles.PUFF, rot = rnd(0f, 6f))
        }
        if (over) { world.addRipple(pos.x, pos.z, 1.3f) }
        else {
            world.terrain.soak(pos.x, pos.z, 5f, 0.6f)
            world.terrain.bump(pos.x, pos.z, 3.2f, -0.03f)
        }
        world.extinguish(pos.x, pos.z, 6f)
        world.physics.pushDir(pos.x, pos.z, 6f, dir.x, dir.z, 26f * dt * 60f * 0.1f, 0.35f)
        tmp.set(pos.x, y0 + 1.2f, pos.z)
        world.damage(tmp, w * 0.5f, 32f * power, 12f, Element.AGUA, hit, 0.4f)
        world.shake(0.05f)
        return life > 0f
    }
}

/** Chorro de agua del geiser. */
class Geyser(private val world: World, private val x: Float, private val z: Float, private val power: Float, private var life: Float = 0.9f) : Effect {
    private val tmp = Vector3()
    private val ground = max(world.terrain.heightAt(x, z), WorldGen.WATER)
    private var first = true

    override fun update(dt: Float): Boolean {
        life -= dt
        val fx = world.fx
        if (first) {
            first = false
            tmp.set(x, ground, z)
            fx.splash(tmp, 0.9f)
            if (world.terrain.heightAt(x, z) < WorldGen.WATER) world.addRipple(x, z, 1.3f)
            else world.terrain.soak(x, z, 4.5f, 0.8f)
            world.extinguish(x, z, 5f)
        }
        repeat(14) {
            val a = rnd(0f, MathUtils.PI2); val r = rnd(0f, 0.7f)
            fx.water(x + MathUtils.cos(a) * r, ground + 0.2f, z + MathUtils.sin(a) * r, MathUtils.cos(a) * rnd(0.3f, 2f), rnd(13f, 20f) * (0.8f + power * 0.3f), MathUtils.sin(a) * rnd(0.3f, 2f), 1.5f, 11f)
        }
        world.physics.push(x, ground, z, 3.2f, 20f * dt * 60f * 0.1f, 1.6f)
        tmp.set(x, ground + 2f, z)
        world.damage(tmp, 2f, 18f * power * dt * 2f, 6f * dt * 20f, Element.AGUA, null, 3f)
        world.light.addLight(x, ground + 2f, z, 0.2f, 0.4f, 0.7f, 8f)
        return life > 0f
    }
}

/** Ataque de area: anillo de fuego, onda expansiva, terremoto o geiseres. */
class Ring(
    private val world: World, private val e: Element, private val center: Vector3,
    private val maxR: Float, private val duration: Float, private val power: Float,
) : Effect {
    private var t = 0f
    private val hit = HashSet<Target>()
    private val tmp = Vector3()
    private var tick = 0f
    private var prevR = 0f
    private var first = true

    override fun update(dt: Float): Boolean {
        t += dt
        val k = (t / duration).coerceAtMost(1f)
        val r = maxR * (1f - (1f - k) * (1f - k))
        val fx = world.fx
        if (first) {
            first = false
            when (e) {
                Element.FUEGO -> { fx.explosion(center, 0.9f); world.flash(center.x, center.y + 1f, center.z, 3.2f, 1.7f, 0.6f, 30f, 0.7f) }
                Element.AIRE -> { fx.airBurst(center, 1.4f); world.shake(0.35f) }
                Element.TIERRA -> { fx.dust(center.x, center.y, center.z, 12, 2f); world.crater(center.x, center.z, 2.2f, 0.6f) }
                Element.AGUA -> world.effects += Geyser(world, center.x, center.z, power, 1.0f)
            }
        }
        val n = (40 * (0.5f + r / maxR)).toInt()
        repeat(n) {
            val a = rnd(0f, MathUtils.PI2)
            val c = MathUtils.cos(a); val s = MathUtils.sin(a)
            val x = center.x + c * r; val z = center.z + s * r
            val g = world.terrain.heightAt(x, z)
            val gy = max(g, WorldGen.WATER)
            when (e) {
                Element.FUEGO -> if (g > WorldGen.WATER) fx.p.emit(x, gy + 0.2f, z, c * 1.5f, rnd(3f, 6.5f), s * 1.5f, rnd(0.45f, 0.8f),
                    1.7f, 0.4f, Fx.FIRE0, Fx.FIRE1, -1f, 1f, tile = Particles.FLAME, rot = rnd(-0.3f, 0.3f), rotVel = rnd(-1f, 1f))
                Element.AIRE -> fx.air(x, gy + rnd(0.3f, 2.2f), z, c * 9f - s * 4f, rnd(0f, 1f), s * 9f + c * 4f, 1.6f, 0.5f)
                Element.TIERRA -> if (it % 3 == 0) fx.dust(x, gy, z, 1, 1.8f)
                Element.AGUA -> if (it % 2 == 0) fx.water(x, gy + 0.2f, z, c * 1.5f, rnd(6f, 13f), s * 1.5f, 1.4f, 14f)
            }
        }
        if (e == Element.FUEGO) world.light.addLight(center.x, center.y + 2f, center.z, 2.6f * (1f - k) + 0.3f, 1.2f * (1f - k), 0.4f * (1f - k), 26f)
        if (e == Element.AIRE) { world.light.setGust(center.x, center.z, r * 1.5f + 5f, 1.8f * (1f - k * 0.7f)) }
        if (e == Element.TIERRA) world.shake(0.5f * (1f - k) + 0.1f)

        tick -= dt
        if (tick <= 0f) {
            tick = 0.07f
            val steps = max(8, (r * 2.2f).toInt())
            for (i in 0 until steps) {
                val a = i * MathUtils.PI2 / steps + rnd(-0.05f, 0.05f)
                val x = center.x + MathUtils.cos(a) * r; val z = center.z + MathUtils.sin(a) * r
                when (e) {
                    Element.FUEGO -> {
                        world.terrain.scorch(x, z, 2.6f, 0.22f)
                        if (i % 3 == 0) world.igniteTrees(x, z, 3f, 0.25f)
                        if (MathUtils.random() < 0.05f) world.addFire(x, z, 1.2f, rnd(2f, 5f))
                    }
                    Element.TIERRA -> {
                        if (i % 2 == 0) world.terrain.bump(x, z, 2.6f, -0.14f)
                        world.physics.push(x, world.terrain.heightAt(x, z), z, 3.5f, 5f, 1.4f)
                        if (i % 4 == 0 && MathUtils.random() < 0.25f) world.effects += SpikeRise(world, x, z, rnd(1.2f, 2.2f), 0.4f)
                        if (i % 3 == 0) world.terrain.destroyTreesIn(x, z, 1.3f)
                        if (i % 5 == 0) world.fx.debris(tmp.set(x, world.terrain.heightAt(x, z) + 0.3f, z), 2, 4f)
                    }
                    Element.AIRE -> {
                        if (i % 2 == 0) world.physics.push(center.x, center.y + 0.5f, center.z, r + 4f, 2f, 0.5f)
                    }
                    Element.AGUA -> {
                        if (i % 7 == 0 && MathUtils.random() < 0.5f && k < 0.8f) world.effects += Geyser(world, x, z, power * 0.8f, 0.7f)
                        world.terrain.soak(x, z, 3f, 0.25f)
                    }
                }
            }
            if (e == Element.AIRE) world.physics.push(center.x, center.y + 0.3f, center.z, r + 3f, 9f, 0.55f)
            if (e == Element.FUEGO) world.physics.push(center.x, center.y, center.z, r + 2f, 3f, 0.3f)
        }
        for (tg in world.targets) {
            if (!tg.alive || tg in hit) continue
            tmp.set(tg.center).sub(center); tmp.y = 0f
            val d = tmp.len()
            if (abs(d - r) < 2.2f || d < r) {
                hit += tg
                val knock = when (e) { Element.AIRE -> 20f; Element.AGUA -> 11f; else -> 7f }
                val up = if (e == Element.AGUA || e == Element.TIERRA) 1.5f else 0.3f
                tmp.nor().scl(knock); tmp.y = knock * up
                tg.hit(40f * power, tmp, e)
            }
        }
        prevR = r
        return t < duration + 0.1f
    }
}

/** Impulso lateral rapido envuelto en el elemento, con efecto sobre el terreno. */
class Dash(private val world: World, private val hero: Hero, private val e: Element, dir: Vector3, private val power: Float) : Effect {
    private val d = Vector3(dir.x, 0f, dir.z).nor()
    private var t = 0.3f
    private val hit = HashSet<Target>()
    private val tmp = Vector3()
    private var dist = 0f

    init {
        hero.dash(d.x, d.z, 25f + power * 8f, t)
        world.shake(0.15f)
        when (e) {
            Element.FUEGO -> world.flash(hero.pos.x, hero.pos.y + 1f, hero.pos.z, 2.4f, 1.1f, 0.4f, 16f, 0.4f)
            Element.AIRE -> world.fx.airBurst(tmp.set(hero.pos).add(0f, 1f, 0f), 0.5f)
            else -> {}
        }
    }

    override fun update(dt: Float): Boolean {
        t -= dt
        val sp = 25f + power * 8f
        dist += sp * dt
        val fx = world.fx
        tmp.set(hero.pos).add(0f, 1f, 0f)
        val g = world.terrain.heightAt(hero.pos.x, hero.pos.z)
        when (e) {
            Element.FUEGO -> {
                repeat(2) { fx.trail(e, tmp, 1.6f) }
                world.light.addLight(tmp.x, tmp.y, tmp.z, 2.2f, 1.0f, 0.35f, 15f)
                if (g > WorldGen.WATER) {
                    world.terrain.scorch(hero.pos.x, hero.pos.z, 1.8f, 0.2f)
                    if (MathUtils.random() < 0.15f) world.addFire(hero.pos.x, hero.pos.z, 1f, rnd(2f, 3.5f))
                }
                world.igniteTrees(hero.pos.x, hero.pos.z, 2.2f, 0.15f)
            }
            Element.AIRE -> {
                repeat(3) { fx.trail(e, tmp, 1.6f) }
                world.gust(hero.pos.x, hero.pos.y + 1f, hero.pos.z, 5f, 7f)
            }
            Element.TIERRA -> {
                fx.dust(hero.pos.x, g, hero.pos.z, 1, 1.2f)
                if (dist > 1.4f) { dist = 0f; world.terrain.bump(hero.pos.x - d.x * 1.4f, hero.pos.z - d.z * 1.4f, 1.8f, 0.35f) }
                world.physics.push(hero.pos.x, g, hero.pos.z, 2.6f, 6f, 1f)
            }
            Element.AGUA -> {
                repeat(3) { fx.trail(e, tmp, 1.4f) }
                if (g < WorldGen.WATER) { if (MathUtils.random() < 0.4f) world.addRipple(hero.pos.x, hero.pos.z, 0.9f) }
                else world.terrain.soak(hero.pos.x, hero.pos.z, 2.6f, 0.3f)
                world.extinguish(hero.pos.x, hero.pos.z, 3f)
            }
        }
        world.damage(tmp, 2.2f, 15f * power, 8f, e, hit)
        return t > 0f
    }
}
