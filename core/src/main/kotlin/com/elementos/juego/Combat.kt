package com.elementos.juego

import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3

interface Effect {
    /** Devuelve false cuando el efecto termino. */
    fun update(dt: Float): Boolean
}

/** Crea el ataque correcto segun elemento + combo (postura de pies). */
class Combat(private val world: World, private val hero: Hero) {

    fun cast(e: Element, c: Combo, aim: Vector3, sideDir: Vector3, power: Float) {
        val hand = Vector3(hero.handL).add(hero.handR).scl(0.5f).mulAdd(aim, 0.4f)
        val fx = world.fx
        when (c) {
            Combo.DISPARO -> when (e) {
                Element.FUEGO -> world.effects += Projectile(world, e, hand, Vector3(aim).scl(32f), 0f, 0.6f * power, 30f * power, 6f)
                Element.AIRE -> world.effects += Projectile(world, e, hand, Vector3(aim).scl(48f), 0f, 0.7f * power, 18f * power, 16f)
                Element.AGUA -> world.effects += Projectile(world, e, hand, Vector3(aim).scl(30f).add(0f, 2f, 0f), 5f, 0.6f * power, 24f * power, 9f)
                Element.TIERRA -> {
                    val start = Vector3(hero.pos).mulAdd(aim, 1.6f).add(0f, 0.9f, 0f)
                    fx.dust(start.x, hero.pos.y, start.z, 10, 1.2f)
                    fx.debris(Vector3(start.x, hero.pos.y + 0.2f, start.z), 8, 4f)
                    val rock = ModelInstance(world.rockModel)
                    world.rocks += rock
                    world.effects += Projectile(world, e, start, Vector3(aim).scl(30f).add(0f, 4.5f, 0f), 9f,
                        0.8f * power, 36f * power, 9f, rock, 0.9f + power * 0.4f)
                }
            }
            Combo.POTENTE -> when (e) {
                Element.FUEGO -> world.effects += FlameStream(world, hero, aim, power)
                Element.AIRE -> world.effects += Traveler(world, e, Vector3(hero.pos).mulAdd(aim, 2.5f), aim, 9f, 3.2f, power)
                Element.TIERRA -> world.effects += Traveler(world, e, Vector3(hero.pos).mulAdd(aim, 2f), aim, 20f, 1.15f, power)
                Element.AGUA -> world.effects += Traveler(world, e, Vector3(hero.pos).mulAdd(aim, 1.5f), aim, 15f, 1.6f, power)
            }
            Combo.AREA -> {
                world.effects += Ring(world, e, Vector3(hero.pos), 11f + 4f * power, 0.9f, power)
                if (e == Element.TIERRA) world.shake(0.9f) else world.shake(0.25f)
            }
            Combo.IMPULSO -> world.effects += Dash(world, hero, e, sideDir, power)
        }
    }
}

/** Proyectil generico (bola de fuego, cuchilla de aire, esfera de agua, roca). */
class Projectile(
    private val world: World, private val e: Element,
    start: Vector3, private val vel: Vector3, private val gravity: Float,
    private val radius: Float, private val dmg: Float, private val knock: Float,
    private val rock: ModelInstance? = null, private val rockScale: Float = 1f,
) : Effect {
    private val pos = Vector3(start)
    private var life = 2.5f
    private var spin = 0f

    override fun update(dt: Float): Boolean {
        life -= dt
        vel.y -= gravity * dt
        pos.mulAdd(vel, dt)
        spin += dt * 400f
        world.fx.trail(e, pos, 1f + radius * 0.5f)
        if (e == Element.FUEGO) world.fx.fire(pos.x, pos.y, pos.z, 3, 0.15f, 0.5f, 1.4f)
        rock?.transform?.setToTranslation(pos)?.rotate(Vector3.X, spin)?.rotate(Vector3.Y, spin * 0.7f)?.scale(rockScale, rockScale, rockScale)

        val ground = world.terrain.heightAt(pos.x, pos.z)
        val inWater = pos.y < Terrain.WATER && ground < Terrain.WATER
        var hitSomething = world.damage(pos, radius, 0f, 0f, e) > 0
        if (pos.y < ground + 0.1f || inWater || life <= 0f) hitSomething = true
        if (!hitSomething) return true

        // Impacto
        if (inWater) {
            if (e == Element.FUEGO) world.fx.steam(pos, 16) else world.fx.splash(Vector3(pos.x, Terrain.WATER, pos.z), 0.8f)
        }
        world.fx.burst(e, pos, 0.8f + radius * 0.4f)
        world.damage(pos, radius + 2.8f, dmg, knock, e)
        if (e == Element.TIERRA || e == Element.FUEGO) world.shake(0.2f)
        rock?.let { world.rocks.remove(it) }
        return false
    }
}

/** Llamarada: chorro continuo de fuego desde las manos. */
class FlameStream(private val world: World, private val hero: Hero, aim: Vector3, private val power: Float) : Effect {
    private val dir = Vector3(aim)
    private var t = 1.1f
    private val o = Vector3()
    private val tmp = Vector3()

    init { hero.playAttack(Element.FUEGO, Combo.POTENTE, t) }

    override fun update(dt: Float): Boolean {
        t -= dt
        o.set(hero.handL).add(hero.handR).scl(0.5f).mulAdd(dir, 0.3f)
        repeat(14) {
            tmp.randomInSphere(3.5f)
            val sp = rnd(18f, 26f)
            world.fx.p.emit(o.x, o.y, o.z, dir.x * sp + tmp.x, dir.y * sp + tmp.y + 1f, dir.z * sp + tmp.z,
                rnd(0.4f, 0.6f), 0.35f, 2.4f * (0.8f + power * 0.4f), Fx.FIRE0, Fx.FIRE1, -2f, 1.2f)
        }
        if (MathUtils.random() < 0.5f) world.fx.smoke(o.x + dir.x * 8f, o.y + 1f, o.z + dir.z * 8f, 1.5f)
        // Daño en cono
        for (tg in world.targets) {
            if (!tg.alive) continue
            tmp.set(tg.center).sub(hero.pos); tmp.y = 0f
            val d = tmp.len()
            if (d < 13f && d > 0.1f && tmp.scl(1f / d).dot(dir) > 0.88f)
                tg.hit(48f * power * dt, tmp.set(dir).scl(2f * dt * 60f), Element.FUEGO)
        }
        return t > 0f
    }
}

/** Efectos que avanzan por el suelo: Tornado (aire), Muro de picos (tierra), Ola (agua). */
class Traveler(
    private val world: World, private val e: Element, start: Vector3, aim: Vector3,
    private val speed: Float, private var life: Float, private val power: Float,
) : Effect {
    private val pos = Vector3(start)
    private val dir = Vector3(aim.x, 0f, aim.z).nor()
    private val side = Vector3(-dir.z, 0f, dir.x)
    private val hit = HashSet<Target>()
    private var tick = 0f
    private var lastSpike = -10f
    private var traveled = 0f
    private var t = 0f
    private val tmp = Vector3()

    override fun update(dt: Float): Boolean {
        life -= dt
        t += dt
        val step = speed * dt
        pos.mulAdd(dir, step)
        traveled += step
        if (e == Element.AIRE) pos.mulAdd(side, MathUtils.sin(t * 3f) * 2f * dt)
        val g = world.terrain.heightAt(pos.x, pos.z).coerceAtLeast(Terrain.WATER)
        pos.y = g
        val fx = world.fx
        when (e) {
            Element.AIRE -> {
                repeat(26) {
                    val th = rnd(0f, MathUtils.PI2) + t * 8f
                    val hh = rnd(0f, 7f * (0.8f + power * 0.3f))
                    val r = 0.4f + hh * 0.38f
                    val c = MathUtils.cos(th); val s = MathUtils.sin(th)
                    fx.air(pos.x + c * r, g + hh, pos.z + s * r, -s * r * 6f, 2.5f, c * r * 6f, 0.6f + hh * 0.12f, 0.45f)
                }
                if (MathUtils.random() < 0.4f) fx.dust(pos.x, g, pos.z, 1, 1f)
                tick -= dt
                if (tick <= 0f) {
                    tick = 0.25f
                    tmp.set(pos).add(0f, 2f, 0f)
                    world.damage(tmp, 3f, 9f * power, 3f, e, null, 2.5f)
                }
            }
            Element.TIERRA -> {
                if (traveled - lastSpike > 1.4f) {
                    lastSpike = traveled
                    val sx = pos.x + side.x * rnd(-0.6f, 0.6f)
                    val sz = pos.z + side.z * rnd(-0.6f, 0.6f)
                    world.effects += Spike(world, sx, sz, rnd(2.4f, 3.4f) * (0.8f + power * 0.3f))
                    fx.dust(sx, g, sz, 5, 1.2f)
                    fx.debris(tmp.set(sx, g + 0.3f, sz), 6, 5f)
                    world.shake(0.12f)
                }
                tmp.set(pos).add(0f, 1.5f, 0f)
                world.damage(tmp, 2.4f, 36f * power, 6f, e, hit, 1.5f)
            }
            Element.AGUA -> {
                val w = 7f * (0.8f + power * 0.3f)
                repeat(40) {
                    val u = rnd(-1f, 1f)
                    val hh = 2.8f * (1f - u * u) * (0.8f + power * 0.3f)
                    val x = pos.x + side.x * u * w * 0.5f
                    val z = pos.z + side.z * u * w * 0.5f
                    val y = g + rnd(0f, hh)
                    fx.water(x, y, z, dir.x * speed * 0.9f, rnd(0.5f, 3f), dir.z * speed * 0.9f, 1.4f, 8f)
                }
                tmp.set(pos).add(0f, 1.5f, 0f)
                world.damage(tmp, w * 0.5f, 30f * power, 11f, e, hit, 0.4f)
            }
            Element.FUEGO -> {}
        }
        return life > 0f
    }
}

/** Pico de roca que emerge del suelo, se mantiene y se hunde. */
class Spike(private val world: World, private val x: Float, private val z: Float, private val height: Float) : Effect {
    private val inst = ModelInstance(world.rockModel).also { world.rocks += it }
    private val ground = world.terrain.heightAt(x, z)
    private var t = 0f
    private val tiltX = rnd(-12f, 12f)
    private val tiltZ = rnd(-12f, 12f)
    private val yaw = rnd(0f, 360f)
    private val w = rnd(0.8f, 1.2f)

    override fun update(dt: Float): Boolean {
        t += dt
        val k = when {
            t < 0.12f -> t / 0.12f
            t < 1.6f -> 1f
            t < 2.2f -> 1f - (t - 1.6f) / 0.6f
            else -> { world.rocks.remove(inst); return false }
        }
        val y = ground - height * 0.5f + height * 0.85f * k
        inst.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw).rotate(Vector3.X, tiltX).rotate(Vector3.Z, tiltZ)
            .scale(w, height, w)
        return true
    }
}

/** Ataque de area: anillo que se expande alrededor del personaje. */
class Ring(
    private val world: World, private val e: Element, private val center: Vector3,
    private val maxR: Float, private val duration: Float, private val power: Float,
) : Effect {
    private var t = 0f
    private val hit = HashSet<Target>()
    private val tmp = Vector3()
    private var spikeTimer = 0f

    override fun update(dt: Float): Boolean {
        t += dt
        val k = (t / duration).coerceAtMost(1f)
        val r = maxR * (1f - (1f - k) * (1f - k))
        val fx = world.fx
        val n = 28
        repeat(n) {
            val a = rnd(0f, MathUtils.PI2)
            val c = MathUtils.cos(a); val s = MathUtils.sin(a)
            val x = center.x + c * r
            val z = center.z + s * r
            val g = world.terrain.heightAt(x, z).coerceAtLeast(Terrain.WATER)
            when (e) {
                Element.FUEGO -> fx.p.emit(x, g + 0.2f, z, c * 1.5f, rnd(3f, 6f), s * 1.5f, rnd(0.4f, 0.7f),
                    1.5f, 0.3f, Fx.FIRE0, Fx.FIRE1, -1f, 1f)
                Element.AIRE -> fx.air(x, g + rnd(0.3f, 2f), z, c * 8f - s * 4f, rnd(0f, 1f), s * 8f + c * 4f, 1.4f, 0.5f)
                Element.TIERRA -> if (it % 3 == 0) fx.dust(x, g, z, 1, 1.5f)
                Element.AGUA -> if (it % 2 == 0) fx.water(x, g + 0.2f, z, c * 1.5f, rnd(6f, 12f), s * 1.5f, 1.3f, 14f)
            }
        }
        if (e == Element.TIERRA) {
            spikeTimer -= dt
            if (spikeTimer <= 0f && k < 1f) {
                spikeTimer = 0.05f
                repeat(2) {
                    val a = rnd(0f, MathUtils.PI2)
                    world.effects += Spike(world, center.x + MathUtils.cos(a) * r, center.z + MathUtils.sin(a) * r, rnd(1f, 2f))
                }
            }
        }
        // Golpea a las dianas cuando el anillo las alcanza
        for (tg in world.targets) {
            if (!tg.alive || tg in hit) continue
            tmp.set(tg.center).sub(center); tmp.y = 0f
            val d = tmp.len()
            if (kotlin.math.abs(d - r) < 2f || d < r) {
                hit += tg
                val knock = when (e) { Element.AIRE -> 18f; Element.AGUA -> 10f; else -> 6f }
                val up = if (e == Element.AGUA || e == Element.TIERRA) 1.5f else 0.3f
                tmp.nor().scl(knock); tmp.y = knock * up
                tg.hit(40f * power, tmp, e)
            }
        }
        return t < duration + 0.1f
    }
}

/** Impulso lateral rapido envuelto en el elemento. */
class Dash(private val world: World, private val hero: Hero, private val e: Element, dir: Vector3, private val power: Float) : Effect {
    private val d = Vector3(dir).nor()
    private var t = 0.24f
    private val hit = HashSet<Target>()
    private val tmp = Vector3()

    override fun update(dt: Float): Boolean {
        t -= dt
        val sp = 26f + power * 8f
        val nx = hero.pos.x + d.x * sp * dt
        val nz = hero.pos.z + d.z * sp * dt
        if (!world.blocked(nx, nz)) { hero.pos.x = nx; hero.pos.z = nz }
        hero.pos.y = world.terrain.heightAt(hero.pos.x, hero.pos.z)
        tmp.set(hero.pos).add(0f, 1f, 0f)
        repeat(2) { world.fx.trail(e, tmp, 1.6f) }
        world.damage(tmp, 2f, 15f * power, 8f, e, hit)
        return t > 0f
    }
}
