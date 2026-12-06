package com.elementos.juego

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Maestro de los Elementos - juego principal.
 *
 * Controles (tactil):
 *  - Joystick IZQUIERDO (pies): caminar. Mientras las manos hacen un gesto, define la postura de pies.
 *  - Joystick DERECHO (manos): apunta; al SOLTAR lanza el ataque. La combinacion con los pies decide el tipo:
 *      pies quietos   + manos -> Disparo
 *      pie adelante   + manos -> Ataque potente
 *      pie atras      + manos -> Ataque de area
 *      pie al costado + manos -> Impulso (esquiva rapida)
 *  - Boton SALTO, botones de elemento arriba a la derecha, arrastrar en el resto de la pantalla gira la camara.
 */
class ElementosGame : ApplicationAdapter(), HeroListener {
    private lateinit var cam: PerspectiveCamera
    private lateinit var light: Lighting
    private lateinit var textures: TextureBank
    private lateinit var terrain: Terrain
    private lateinit var rockModel: Model
    private lateinit var sky: Sky
    private lateinit var hero: Hero
    private lateinit var particles: Particles
    private lateinit var fx: Fx
    private lateinit var world: World
    private lateinit var combat: Combat
    private lateinit var modelBatch: ModelBatch
    private lateinit var hud: Hud
    private lateinit var controls: Controls

    private var camYaw = 0f
    private var camPitch = 0.30f
    private var camDist = 7.8f
    private var smoothDist = 7.8f
    private var fov = 62f
    private var charge = 0f
    private val cooldowns = FloatArray(Combo.entries.size)
    private var hint = ""
    private var hintTimer = 0f
    private val feet = Vector2()
    private val hands = Vector2()
    private val tmp = Vector3()
    private val aim = Vector3()
    private val sideDir = Vector3()
    private val camTarget = Vector3()
    private val demo = DemoDriver()

    override fun create() {
        ShaderProgram.pedantic = false
        cam = PerspectiveCamera(fov, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat()).apply { near = 0.3f; far = 760f }
        light = Lighting()
        textures = TextureBank()
        rockModel = buildRockModel(textures.rock, 1)
        terrain = Terrain(textures, rockModel)
        sky = Sky()
        hero = Hero(terrain)
        particles = Particles(cam, textures.particle)
        fx = Fx(particles)
        world = World(terrain, fx, light, rockModel)
        combat = Combat(world, hero)
        val cfg = DefaultShader.Config().apply { numPointLights = 3; numDirectionalLights = 1; numBones = 32 }
        modelBatch = ModelBatch(DefaultShaderProvider(cfg))
        hud = Hud()
        controls = Controls(hud)
        hud.controls = controls
        hud.resize(Gdx.graphics.width, Gdx.graphics.height)
        Gdx.input.inputProcessor = controls
        hero.listener = this

        Quality.set(1)
        var sx = 0f; var sz = 0f
        try { System.getenv("ELEM_START")?.split(",")?.let { sx = it[0].toFloat(); sz = it[1].toFloat() } } catch (e: Throwable) {}
        terrain.update(sx, sz, 0f, 1e9f, 1.6f)
        hero.pos.set(sx, terrain.heightAt(sx, sz), sz)
        camYaw = MathUtils.atan2(WorldGen.LAKE_CENTER.x, WorldGen.LAKE_CENTER.y)
        hero.heading = camYaw
        try { System.getenv("ELEM_CAM")?.split(",")?.let { camDist = it[0].toFloat(); camYaw += it[1].toFloat() * MathUtils.degreesToRadians; camPitch = it[2].toFloat() } } catch (e: Throwable) {}
    }

    override fun resize(width: Int, height: Int) {
        cam.viewportWidth = width.toFloat(); cam.viewportHeight = height.toFloat()
        cam.update()
        hud.resize(width, height)
    }

    // ---- eventos del personaje
    override fun footstep(x: Float, y: Float, z: Float, inWater: Boolean) {
        if (inWater) { tmp.set(x, WorldGen.WATER, z); fx.splash(tmp, 0.25f); world.addRipple(x, z, 0.5f) }
        else {
            fx.dust(x, y, z, 1, 0.45f)
            if (terrain.wetAt(x, z) > 0.4f) fx.water(x, y + 0.05f, z, rnd(-1f, 1f), rnd(1f, 2.5f), rnd(-1f, 1f), 0.5f, 9f)
        }
    }

    override fun landed(x: Float, y: Float, z: Float, impact: Float, inWater: Boolean) {
        world.shake(min(0.4f, impact * 0.025f))
        if (inWater) { tmp.set(x, WorldGen.WATER, z); fx.splash(tmp, min(1.2f, impact * 0.1f)); world.addRipple(x, z, 1.2f) }
        else { fx.dust(x, y, z, (impact * 0.6f).toInt().coerceIn(2, 10), 1.2f); world.physics.push(x, y, z, 3.5f, impact * 0.5f, 0.6f) }
    }

    override fun waterMotion(x: Float, z: Float, speed: Float) {
        if (MathUtils.random() < 0.18f) world.addRipple(x, z, min(0.9f, speed * 0.1f))
        if (speed > 4f && MathUtils.random() < 0.5f) { tmp.set(x, WorldGen.WATER, z); fx.water(x, WorldGen.WATER, z, rnd(-1.5f, 1.5f), rnd(2f, 4f), rnd(-1.5f, 1.5f), 0.7f, 10f) }
    }

    /** Convierte un vector de joystick (x derecha, y arriba) a una direccion del mundo relativa a la camara. */
    private fun toWorld(v: Vector2, out: Vector3): Vector3 {
        val fx = MathUtils.sin(camYaw); val fz = MathUtils.cos(camYaw)
        return out.set(fx * v.y - fz * v.x, 0f, fz * v.y + fx * v.x)
    }

    private fun stanceOf(f: Vector2): Combo = when {
        f.len() < 0.35f -> Combo.DISPARO
        f.y > abs(f.x) -> Combo.POTENTE
        f.y < -abs(f.x) -> Combo.AREA
        else -> Combo.IMPULSO
    }

    private fun update(dt: Float) {
        controls.pollKeyboard(dt)
        demo.update(dt, controls, hero)
        if (controls.tappedElement >= 0) {
            hero.element = Element.entries[controls.tappedElement]
            controls.tappedElement = -1
            hint = "Elemento: ${hero.element.nombre}"; hintTimer = 1.2f
        }
        if (controls.jump) { controls.jump = false; hero.jumpQueued = true }
        for (i in cooldowns.indices) cooldowns[i] = (cooldowns[i] - dt).coerceAtLeast(0f)

        controls.feet(feet)
        val handsOn = controls.handsActive
        hero.charging = handsOn
        hero.chargeAmount = charge
        light.beginFrame(dt)
        if (handsOn) {
            charge = (charge + dt * 1.2f).coerceAtMost(1f)
            hero.stance = stanceOf(feet)
            hero.stanceSide = if (feet.x >= 0f) 1f else -1f
            controls.hands(hands)
            if (hands.len() > 0.3f && !hero.isBusy) { toWorld(hands, aim).nor(); hero.face(aim.x, aim.z) }
            fx.handGlow(hero.element, hero.handL, charge)
            fx.handGlow(hero.element, hero.handR, charge)
            val ec = hero.element.color
            light.addLight(hero.handL.x, hero.handL.y, hero.handL.z, ec.r * 0.5f * charge, ec.g * 0.5f * charge, ec.b * 0.5f * charge, 6f)
            hint = "${hero.stance.pies} + manos = ${attackName(hero.element, hero.stance)}"
            hintTimer = 0.1f
            hero.moveX = 0f; hero.moveZ = 0f
        } else if (!hero.isBusy) {
            toWorld(feet, tmp)
            hero.moveX = tmp.x; hero.moveZ = tmp.z
        } else { hero.moveX = 0f; hero.moveZ = 0f }

        if (controls.released) {
            controls.released = false
            val combo = stanceOf(feet)
            toWorld(controls.releasedAim, aim).nor()
            toWorld(feet, sideDir)
            if (sideDir.isZero(0.01f)) sideDir.set(aim)
            if (cooldowns[combo.ordinal] <= 0f && !hero.isBusy) {
                hero.face(aim.x, aim.z)
                combat.cast(hero.element, combo, aim, sideDir, 0.6f + 0.6f * charge)
                cooldowns[combo.ordinal] = cooldownOf(combo)
                hint = attackName(hero.element, combo) + "!"
                hintTimer = 1f
                fov += 5f
            }
            charge = 0f
        }
        if (!handsOn && !controls.released) charge = (charge - dt * 2f).coerceAtLeast(0f)

        hero.update(dt)
        // el terreno se genera conforme avanzas
        terrain.update(hero.pos.x, hero.pos.z, dt, 5f)
        world.update(dt, hero.pos)
        particles.update(dt)
        world.shake(0f)

        // Camara en tercera persona
        camYaw -= controls.camDX * 0.006f
        camPitch = MathUtils.clamp(camPitch - controls.camDY * 0.004f, 0.05f, 1.15f)
        controls.camDX = 0f; controls.camDY = 0f
        camTarget.set(hero.pos).add(0f, if (hero.swimming) 1.4f else 1.6f, 0f)
        var dist = camDist
        var k = 0.15f
        while (k <= 1f) {
            val d = camDist * k
            val px = camTarget.x - MathUtils.sin(camYaw) * MathUtils.cos(camPitch) * d
            val pz = camTarget.z - MathUtils.cos(camYaw) * MathUtils.cos(camPitch) * d
            val py = camTarget.y + MathUtils.sin(camPitch) * d
            var blocked = terrain.heightAt(px, pz) + 0.5f > py
            if (!blocked) terrain.forColliders(px, pz, 0.9f) { c -> if (py < terrain.heightAt(c.x, c.z) + c.h) blocked = true }
            if (blocked) { dist = (d - camDist * 0.1f).coerceAtLeast(1.5f); break }
            k += 0.1f
        }
        smoothDist = lerp(smoothDist, dist, (if (dist < smoothDist) 12f else 3f) * dt)
        val fxz = MathUtils.cos(camPitch) * smoothDist
        cam.position.set(
            camTarget.x - MathUtils.sin(camYaw) * fxz,
            camTarget.y + MathUtils.sin(camPitch) * smoothDist,
            camTarget.z - MathUtils.cos(camYaw) * fxz,
        )
        val minY = max(terrain.heightAt(cam.position.x, cam.position.z), WorldGen.WATER) + 0.6f
        if (cam.position.y < minY) cam.position.y = minY
        val s = world.shakeAmount
        if (s > 0f) cam.position.add(rnd(-s, s) * 0.3f, rnd(-s, s) * 0.3f, rnd(-s, s) * 0.3f)
        fov = lerp(fov, 62f + (if (hero.dashing) 10f else 0f), min(1f, 6f * dt))
        cam.fieldOfView = fov
        cam.up.set(Vector3.Y)
        cam.lookAt(camTarget)
        cam.update()

        if (hintTimer > 0f) hintTimer -= dt else hint = ""
    }

    override fun render() {
        Quality.frame(Gdx.graphics.deltaTime)
        val dt = Gdx.graphics.deltaTime.coerceAtMost(1f / 30f)
        update(dt)
        light.finalizeLights(cam)

        Gdx.gl.glViewport(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight)
        val f = light.fogColor
        Gdx.gl.glClearColor(f.x, f.y, f.z, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)

        sky.render(cam, light, dt)
        terrain.renderGround(cam, light)
        terrain.renderTrees(cam, light)
        modelBatch.begin(cam)
        terrain.renderBoulders(modelBatch, light.environment, cam)
        world.renderObjects(modelBatch, light.environment)
        hero.render(modelBatch, light.environment)
        modelBatch.end()
        hero.cape.render(cam, light)

        terrain.renderWater(cam, light, world.ripples, Terrain.MAX_RIPPLES)
        particles.render()

        val info = "Suelta MANOS con PIES: quietos=Disparo  adelante=Potente  atras=Area  costado=Impulso"
        hud.render(hero.element, hint, if (controls.handsActive) charge else 0f, world.score,
            if (controls.handsActive) cooldowns[hero.stance.ordinal] else 0f, info)
    }

    override fun dispose() {
        modelBatch.dispose(); hud.dispose(); particles.dispose(); world.dispose(); hero.dispose()
        rockModel.dispose(); sky.dispose(); terrain.dispose(); textures.dispose()
    }
}

/**
 * Piloto automatico de pruebas: solo se activa si existe la variable de entorno ELEM_DEMO (en PC).
 * Recorre los elementos y tipos de ataque para verificar el juego sin tocar nada.
 */
class DemoDriver {
    private val mode: String? = try { System.getenv("ELEM_DEMO") } catch (e: Throwable) { null }
    private var t = 0f
    private var step = -1
    private var holdT = 0f
    private var walking = 0f

    fun update(dt: Float, c: Controls, h: Hero) {
        if (mode == null) return
        t += dt
        if (holdT > 0f) {
            holdT -= dt
            if (holdT <= 0f) { c.demoHands.set(0f, 0f); c.demoFeet.set(0f, 0f) }
            return
        }
        if (walking > 0f) { walking -= dt; if (walking <= 0f) c.demoFeet.set(0f, 0f); return }
        step++
        val combos = arrayOf(floatArrayOf(0f, 0f), floatArrayOf(0f, 1f), floatArrayOf(0f, -1f), floatArrayOf(1f, 0f))
        val total = 16
        val idx = step % (total + 2)
        if (mode == "walk" || idx >= total) { c.demoFeet.set(0f, 1f); walking = 3f; if (idx == total + 1) c.jump = true; return }
        val elem = (idx / 4 + (mode.toIntOrNull() ?: 0)) % 4
        h.element = Element.entries[elem]
        val cb = combos[idx % 4]
        c.demoFeet.set(cb[0], cb[1])
        c.demoHands.set(0.15f, 1f)
        holdT = 0.9f
    }
}
