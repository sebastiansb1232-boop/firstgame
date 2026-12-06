package com.elementos.juego

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3

/**
 * Maestro de los Elementos - juego principal.
 *
 * Controles (tactil):
 *  - Joystick IZQUIERDO (pies): caminar. Mientras las manos hacen un gesto, define la postura de pies.
 *  - Joystick DERECHO (manos): apunta; al SOLTAR lanza el ataque. La combinacion con los pies decide el tipo:
 *      pies quietos   + manos -> Disparo (bola de fuego, cuchilla de viento, roca, esfera de agua)
 *      pie adelante   + manos -> Ataque potente (llamarada, tornado, muro de picos, ola)
 *      pie atras      + manos -> Ataque de area (anillo de fuego, onda expansiva, terremoto, geiser)
 *      pie al costado + manos -> Impulso (esquiva rapida envuelta en el elemento)
 *  - Botones arriba a la derecha: elegir elemento.  Arrastrar en el resto de la pantalla: girar camara.
 */
class ElementosGame : ApplicationAdapter() {
    private lateinit var cam: PerspectiveCamera
    private lateinit var light: Lighting
    private lateinit var textures: TextureBank
    private lateinit var terrain: Terrain
    private lateinit var water: Water
    private lateinit var sky: Sky
    private lateinit var forest: Forest
    private lateinit var hero: Hero
    private lateinit var particles: Particles
    private lateinit var fx: Fx
    private lateinit var world: World
    private lateinit var combat: Combat
    private lateinit var modelBatch: ModelBatch
    private lateinit var hud: Hud
    private lateinit var controls: Controls

    private var camYaw = 0f
    private var camPitch = 0.32f
    private var camDist = 7.5f
    private var smoothDist = 7.5f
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

    override fun create() {
        ShaderProgram.pedantic = false
        cam = PerspectiveCamera(60f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat()).apply {
            near = 0.3f; far = 700f
        }
        light = Lighting()
        textures = TextureBank()
        terrain = Terrain(textures)
        water = Water(terrain)
        sky = Sky()
        forest = Forest(terrain, textures)
        hero = Hero(terrain)
        particles = Particles(cam, textures.particle)
        fx = Fx(particles)
        world = World(terrain, fx, forest.rockModel, forest.trunks)
        combat = Combat(world, hero)
        modelBatch = ModelBatch()
        hud = Hud()
        controls = Controls(hud)
        hud.controls = controls
        hud.resize(Gdx.graphics.width, Gdx.graphics.height)
        Gdx.input.inputProcessor = controls

        // Mirar hacia el lago y las montañas al empezar
        camYaw = MathUtils.atan2(Terrain.LAKE_CENTER.x, Terrain.LAKE_CENTER.y)
        hero.heading = camYaw
    }

    override fun resize(width: Int, height: Int) {
        cam.viewportWidth = width.toFloat()
        cam.viewportHeight = height.toFloat()
        cam.update()
        hud.resize(width, height)
    }

    /** Convierte un vector de joystick (x derecha, y arriba) a una direccion en el mundo relativa a la camara. */
    private fun toWorld(v: Vector2, out: Vector3): Vector3 {
        val fx = MathUtils.sin(camYaw)
        val fz = MathUtils.cos(camYaw)
        // derecha = (-fz, 0, fx)
        return out.set(fx * v.y - fz * v.x, 0f, fz * v.y + fx * v.x)
    }

    private fun stanceOf(f: Vector2): Combo = when {
        f.len() < 0.35f -> Combo.DISPARO
        f.y > kotlin.math.abs(f.x) -> Combo.POTENTE
        f.y < -kotlin.math.abs(f.x) -> Combo.AREA
        else -> Combo.IMPULSO
    }

    private fun update(dt: Float) {
        controls.pollKeyboard(dt)
        if (controls.tappedElement >= 0) {
            hero.element = Element.entries[controls.tappedElement]
            controls.tappedElement = -1
            hint = "Elemento: ${hero.element.nombre}"; hintTimer = 1.2f
        }
        for (i in cooldowns.indices) cooldowns[i] = (cooldowns[i] - dt).coerceAtLeast(0f)

        controls.feet(feet)
        val handsOn = controls.handsActive
        hero.charging = handsOn
        if (handsOn) {
            // Las MANOS estan haciendo un gesto: los pies se plantan y definen la postura
            charge = (charge + dt * 1.2f).coerceAtMost(1f)
            hero.stance = stanceOf(feet)
            hero.stanceSide = if (feet.x >= 0f) 1f else -1f
            controls.hands(hands)
            if (hands.len() > 0.3f && !hero.isBusy) { toWorld(hands, aim).nor(); hero.face(aim.x, aim.z) }
            fx.handGlow(hero.element, hero.handL, charge)
            fx.handGlow(hero.element, hero.handR, charge)
            hint = "${hero.stance.pies} + manos = ${attackName(hero.element, hero.stance)}"
            hintTimer = 0.1f
            hero.move(dt, 0f, 0f, 0f, world::blocked)
        } else if (!hero.isBusy) {
            toWorld(feet, tmp)
            hero.move(dt, tmp.x, tmp.z, 7.5f, world::blocked)
        } else {
            hero.move(dt, 0f, 0f, 0f, world::blocked)
        }

        if (controls.released) {
            controls.released = false
            val combo = stanceOf(feet)
            toWorld(controls.releasedAim, aim).nor()
            toWorld(feet, sideDir)
            if (sideDir.isZero(0.01f)) sideDir.set(aim)
            if (cooldowns[combo.ordinal] <= 0f && !hero.isBusy) {
                hero.face(aim.x, aim.z)
                hero.playAttack(hero.element, combo)
                combat.cast(hero.element, combo, aim, sideDir, 0.6f + 0.6f * charge)
                cooldowns[combo.ordinal] = cooldownOf(combo)
                hint = attackName(hero.element, combo) + "!"
                hintTimer = 1f
            }
            charge = 0f
        }
        if (!handsOn && !controls.released) charge = (charge - dt * 2f).coerceAtLeast(0f)

        hero.update(dt)
        world.update(dt)
        particles.update(dt)

        // Camara en tercera persona
        camYaw -= controls.camDX * 0.006f
        camPitch = MathUtils.clamp(camPitch - controls.camDY * 0.004f, 0.05f, 1.1f)
        controls.camDX = 0f; controls.camDY = 0f
        camTarget.set(hero.pos).add(0f, 1.6f, 0f)
        var dist = camDist
        var k = 0.15f
        while (k <= 1f) {
            val d = camDist * k
            val px = camTarget.x - MathUtils.sin(camYaw) * MathUtils.cos(camPitch) * d
            val pz = camTarget.z - MathUtils.cos(camYaw) * MathUtils.cos(camPitch) * d
            val py = camTarget.y + MathUtils.sin(camPitch) * d
            if (terrain.heightAt(px, pz) + 0.5f > py) { dist = (d - camDist * 0.1f).coerceAtLeast(1.5f); break }
            k += 0.1f
        }
        smoothDist = lerp(smoothDist, dist, (if (dist < smoothDist) 12f else 3f) * dt)
        val fxz = MathUtils.cos(camPitch) * smoothDist
        cam.position.set(
            camTarget.x - MathUtils.sin(camYaw) * fxz,
            camTarget.y + MathUtils.sin(camPitch) * smoothDist,
            camTarget.z - MathUtils.cos(camYaw) * fxz,
        )
        val minY = terrain.heightAt(cam.position.x, cam.position.z).coerceAtLeast(Terrain.WATER) + 0.6f
        if (cam.position.y < minY) cam.position.y = minY
        val s = world.shakeAmount
        if (s > 0f) cam.position.add(rnd(-s, s) * 0.3f, rnd(-s, s) * 0.3f, rnd(-s, s) * 0.3f)
        cam.up.set(Vector3.Y)
        cam.lookAt(camTarget)
        cam.update()

        if (hintTimer > 0f) hintTimer -= dt else hint = ""
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime.coerceAtMost(1f / 30f)
        update(dt)

        Gdx.gl.glViewport(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight)
        val f = light.fogColor
        Gdx.gl.glClearColor(f.x, f.y, f.z, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)

        sky.render(cam, light, dt)
        terrain.render(cam, light)

        modelBatch.begin(cam)
        modelBatch.render(forest.instance, light.environment)
        for (b in forest.boulders) modelBatch.render(b, light.environment)
        world.render(modelBatch, light.environment)
        hero.render(modelBatch, light.environment)
        modelBatch.end()

        water.render(cam, light, dt)
        particles.render()

        val info = "Suelta MANOS con PIES: quietos=Disparo  adelante=Potente  atras=Area  costado=Impulso"
        hud.render(hero.element, hint, if (controls.handsActive) charge else 0f, world.score,
            if (controls.handsActive) cooldowns[hero.stance.ordinal] else 0f, info)
    }

    override fun dispose() {
        modelBatch.dispose(); hud.dispose(); particles.dispose(); world.dispose(); hero.dispose()
        forest.dispose(); sky.dispose(); water.dispose(); terrain.dispose(); textures.dispose()
    }
}
