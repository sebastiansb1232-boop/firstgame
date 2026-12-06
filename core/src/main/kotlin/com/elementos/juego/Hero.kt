package com.elementos.juego

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable

/** Postura del personaje: angulos (radianes) de brazos, piernas y torso. */
class Pose {
    var aLP = 0f; var aLR = 0.12f; var aLE = 0.15f   // brazo izq: adelante, apertura, codo
    var aRP = 0f; var aRR = 0.12f; var aRE = 0.15f   // brazo der
    var lLP = 0f; var lLR = 0f; var lLK = 0f          // pierna izq: adelante, apertura, rodilla
    var lRP = 0f; var lRR = 0f; var lRK = 0f          // pierna der
    var tYaw = 0f; var tPitch = 0f; var crouch = 0f

    fun set(o: Pose): Pose {
        aLP = o.aLP; aLR = o.aLR; aLE = o.aLE; aRP = o.aRP; aRR = o.aRR; aRE = o.aRE
        lLP = o.lLP; lLR = o.lLR; lLK = o.lLK; lRP = o.lRP; lRR = o.lRR; lRK = o.lRK
        tYaw = o.tYaw; tPitch = o.tPitch; crouch = o.crouch
        return this
    }

    fun lerp(o: Pose, a: Float) {
        aLP = lerp(aLP, o.aLP, a); aLR = lerp(aLR, o.aLR, a); aLE = lerp(aLE, o.aLE, a)
        aRP = lerp(aRP, o.aRP, a); aRR = lerp(aRR, o.aRR, a); aRE = lerp(aRE, o.aRE, a)
        lLP = lerp(lLP, o.lLP, a); lLR = lerp(lLR, o.lLR, a); lLK = lerp(lLK, o.lLK, a)
        lRP = lerp(lRP, o.lRP, a); lRR = lerp(lRR, o.lRR, a); lRK = lerp(lRK, o.lRK, a)
        tYaw = lerp(tYaw, o.tYaw, a); tPitch = lerp(tPitch, o.tPitch, a); crouch = lerp(crouch, o.crouch, a)
    }

    fun arms(p: Float, r: Float, e: Float) { aLP = p; aRP = p; aLR = r; aRR = r; aLE = e; aRE = e }
    fun reset() = set(IDLE)

    companion object { private val IDLE = Pose() }
}

/**
 * Personaje 3D articulado construido con primitivas (capsulas, esferas, cajas).
 * Cada extremidad tiene hombro/codo o cadera/rodilla, asi los "movimientos de manos y pies"
 * se ven en pantalla. Se puede reemplazar por un modelo .g3db/.gltf mas adelante.
 */
class Hero(private val terrain: Terrain) : Disposable {
    val pos = Vector3()
    var heading = 0f
    val handL = Vector3()
    val handR = Vector3()
    val forward get() = tmpF.set(MathUtils.sin(heading), 0f, MathUtils.cos(heading))

    var charging = false
    var stance = Combo.DISPARO
    var stanceSide = 0f
    var element = Element.FUEGO
        set(v) { field = v; applyTunic() }

    private var attackTimer = 0f
    private val attackPose = Pose()
    private val pose = Pose()
    private val target = Pose()
    private var walkPhase = 0f
    private var walkAmount = 0f
    private var time = 0f

    private val tmpF = Vector3()
    private val root = Matrix4(); private val pel = Matrix4(); private val tor = Matrix4()
    private val j1 = Matrix4(); private val j2 = Matrix4()
    private val models = ArrayList<Model>()
    private val instances = ArrayList<ModelInstance>()
    private val tunicParts = ArrayList<ModelInstance>()

    private val pelvis: ModelInstance; private val torso: ModelInstance
    private val head: ModelInstance; private val hair: ModelInstance
    private val uArmL: ModelInstance; private val fArmL: ModelInstance; private val hL: ModelInstance
    private val uArmR: ModelInstance; private val fArmR: ModelInstance; private val hR: ModelInstance
    private val thighL: ModelInstance; private val shinL: ModelInstance; private val footL: ModelInstance
    private val thighR: ModelInstance; private val shinR: ModelInstance; private val footR: ModelInstance
    private val belt: ModelInstance

    init {
        val mb = ModelBuilder()
        val attrs = (Usage.Position or Usage.Normal).toLong()
        fun mat(c: Color) = Material(ColorAttribute.createDiffuse(c), ColorAttribute.createSpecular(0.08f, 0.08f, 0.08f, 1f))
        val skin = Color(0.86f, 0.66f, 0.52f, 1f)
        val pants = Color(0.22f, 0.2f, 0.24f, 1f)
        val boots = Color(0.25f, 0.16f, 0.1f, 1f)
        val hairC = Color(0.12f, 0.08f, 0.06f, 1f)
        val tunic = Color.WHITE
        fun keep(m: Model) = m.also { models += it }

        val mTorso = keep(mb.createBox(0.62f, 0.74f, 0.34f, mat(tunic), attrs))
        val mPelvis = keep(mb.createBox(0.5f, 0.24f, 0.3f, mat(pants), attrs))
        val mBelt = keep(mb.createBox(0.64f, 0.08f, 0.36f, mat(Color(0.35f, 0.24f, 0.12f, 1f)), attrs))
        val mHead = keep(mb.createSphere(0.40f, 0.46f, 0.42f, 18, 14, mat(skin), attrs))
        val mHair = keep(mb.createSphere(0.44f, 0.30f, 0.46f, 18, 10, mat(hairC), attrs))
        val mUArm = keep(mb.createCapsule(0.1f, 0.42f, 10, mat(tunic), attrs))
        val mFArm = keep(mb.createCapsule(0.085f, 0.38f, 10, mat(skin), attrs))
        val mHand = keep(mb.createSphere(0.16f, 0.16f, 0.16f, 10, 8, mat(skin), attrs))
        val mThigh = keep(mb.createCapsule(0.13f, 0.52f, 10, mat(pants), attrs))
        val mShin = keep(mb.createCapsule(0.11f, 0.5f, 10, mat(pants), attrs))
        val mFoot = keep(mb.createBox(0.17f, 0.11f, 0.32f, mat(boots), attrs))

        fun inst(m: Model, isTunic: Boolean = false) = ModelInstance(m).also {
            instances += it
            if (isTunic) tunicParts += it
        }
        pelvis = inst(mPelvis); torso = inst(mTorso, true); belt = inst(mBelt)
        head = inst(mHead); hair = inst(mHair)
        uArmL = inst(mUArm, true); fArmL = inst(mFArm); hL = inst(mHand)
        uArmR = inst(mUArm, true); fArmR = inst(mFArm); hR = inst(mHand)
        thighL = inst(mThigh); shinL = inst(mShin); footL = inst(mFoot)
        thighR = inst(mThigh); shinR = inst(mShin); footR = inst(mFoot)
        applyTunic()
        pos.y = terrain.heightAt(0f, 0f)
        updateTransforms()
    }

    private fun applyTunic() {
        for (i in tunicParts) i.materials.first().set(ColorAttribute.createDiffuse(element.tunic))
    }

    val isBusy get() = attackTimer > 0f

    /** Mueve al personaje con una direccion en el mundo (longitud 0..1). */
    fun move(dt: Float, dirX: Float, dirZ: Float, speed: Float, blocked: (Float, Float) -> Boolean) {
        val len = kotlin.math.sqrt(dirX * dirX + dirZ * dirZ)
        if (len > 0.05f) {
            val nx = pos.x + dirX * speed * dt
            val nz = pos.z + dirZ * speed * dt
            if (!blocked(nx, nz)) { pos.x = nx; pos.z = nz }
            else if (!blocked(nx, pos.z)) pos.x = nx
            else if (!blocked(pos.x, nz)) pos.z = nz
            val want = MathUtils.atan2(dirX, dirZ)
            heading = lerpAngle(heading, want, (12f * dt).coerceAtMost(1f))
        }
        walkAmount = lerp(walkAmount, if (len > 0.05f) len else 0f, (10f * dt).coerceAtMost(1f))
        walkPhase += dt * (4f + 6f * walkAmount) * (if (len > 0.05f) 1f else 0f)
    }

    fun face(dirX: Float, dirZ: Float) { heading = MathUtils.atan2(dirX, dirZ) }

    /** Lanza la animacion de ataque (postura de golpe) para el elemento/combo. */
    fun playAttack(e: Element, c: Combo, duration: Float = 0.45f) {
        attackTimer = duration
        val p = attackPose.reset()
        when (c) {
            Combo.IMPULSO -> { p.arms(-0.7f, 0.3f, 0.3f); p.tPitch = 0.35f; p.lLP = 0.8f; p.lLK = 0.6f; p.lRP = -0.6f; p.lRK = 0.3f }
            Combo.DISPARO -> when (e) {
                Element.FUEGO -> { p.aRP = 1.55f; p.aRE = 0f; p.aRR = 0f; p.aLP = 0.4f; p.aLE = 1.5f; p.tYaw = 0.45f; p.lLP = 0.4f; p.lRP = -0.3f }
                Element.AIRE -> { p.aRP = 1.3f; p.aRR = -0.5f; p.aRE = 0.1f; p.aLP = 0.2f; p.aLR = 0.6f; p.tYaw = -0.5f }
                Element.TIERRA -> { p.lRP = 1.3f; p.lRK = 0.1f; p.lLK = 0.3f; p.arms(0.5f, 0.6f, 0.8f); p.tPitch = -0.15f }
                Element.AGUA -> { p.aRP = 1.5f; p.aRE = 0.2f; p.aLP = 1.1f; p.aLE = 0.8f; p.tYaw = 0.25f; p.lLP = 0.3f }
            }
            Combo.POTENTE -> when (e) {
                Element.FUEGO -> { p.arms(1.5f, 0.05f, 0.05f); p.lLP = 0.55f; p.lLK = 0.4f; p.lRP = -0.4f; p.tPitch = 0.1f }
                Element.AIRE -> { p.arms(2.7f, 0.25f, 0.2f); p.lLR = 0.25f; p.lRR = 0.25f }
                Element.TIERRA -> { p.arms(1.0f, 0.3f, 0f); p.crouch = 0.3f; p.lLP = 0.7f; p.lLK = 0.9f; p.lRP = -0.4f; p.tPitch = 0.25f }
                Element.AGUA -> { p.arms(1.7f, 0.55f, 0.1f); p.lLP = 0.5f; p.lRP = -0.35f; p.tPitch = 0.1f }
            }
            Combo.AREA -> when (e) {
                Element.FUEGO -> { p.arms(0.15f, 1.45f, 0f); p.crouch = 0.15f; p.lLR = 0.3f; p.lRR = 0.3f }
                Element.AIRE -> { p.arms(0.3f, 1.5f, 0.1f); p.lLR = 0.35f; p.lRR = 0.35f; p.tYaw = 0.6f }
                Element.TIERRA -> { p.arms(-0.25f, 0.5f, 0.2f); p.crouch = 0.38f; p.lLR = 0.4f; p.lRR = 0.4f; p.lLK = 0.8f; p.lRK = 0.8f; p.tPitch = 0.3f }
                Element.AGUA -> { p.arms(2.9f, 0.35f, 0.3f); p.lLR = 0.25f; p.lRR = 0.25f }
            }
        }
    }

    fun update(dt: Float) {
        time += dt
        if (attackTimer > 0f) attackTimer -= dt
        pos.y = terrain.groundAt(pos.x, pos.z)

        val t = target.reset()
        if (attackTimer > 0f) {
            t.set(attackPose)
        } else if (charging) {
            // Postura de guardia de MANOS segun elemento
            when (element) {
                Element.FUEGO -> t.arms(1.15f, 0.2f, 1.5f)
                Element.AIRE -> t.arms(0.9f, 0.6f, 0.6f)
                Element.TIERRA -> { t.arms(0.45f, 0.5f, 1.6f); t.crouch = 0.12f }
                Element.AGUA -> { t.aLP = 1.0f; t.aRP = 0.5f; t.aLE = 0.9f; t.aRE = 0.9f; t.aLR = 0.3f; t.aRR = 0.3f }
            }
            t.aLP += MathUtils.sin(time * 6f) * 0.05f
            t.aRP += MathUtils.cos(time * 6f) * 0.05f
            // Postura de PIES segun el joystick izquierdo
            when (stance) {
                Combo.DISPARO -> {}
                Combo.POTENTE -> { t.lLP = 0.55f; t.lLK = 0.35f; t.lRP = -0.35f; t.tPitch = 0.12f }
                Combo.AREA -> { t.lLR = 0.35f; t.lRR = 0.35f; t.lLK = 0.4f; t.lRK = 0.4f; t.crouch += 0.15f }
                Combo.IMPULSO -> { t.tYaw = -0.4f * stanceSide; t.lLR = 0.2f; t.lRR = 0.2f; t.crouch += 0.08f }
            }
        } else {
            val s = MathUtils.sin(walkPhase)
            val c = MathUtils.cos(walkPhase)
            val w = walkAmount
            t.lLP = s * 0.7f * w; t.lRP = -s * 0.7f * w
            t.lLK = (0.15f + 0.85f * kotlin.math.max(0f, -c)) * w
            t.lRK = (0.15f + 0.85f * kotlin.math.max(0f, c)) * w
            t.aLP = -s * 0.55f * w; t.aRP = s * 0.55f * w
            t.aLE = 0.15f + 0.45f * w; t.aRE = 0.15f + 0.45f * w
            t.tPitch = 0.08f * w
            t.aLR = 0.12f + MathUtils.sin(time * 1.8f) * 0.02f
            t.aRR = 0.12f + MathUtils.sin(time * 1.8f) * 0.02f
        }
        val rate = if (attackTimer > 0f) 22f else 10f
        pose.lerp(t, (rate * dt).coerceAtMost(1f))
        updateTransforms()
    }

    private fun updateTransforms() {
        val bob = if (!charging && attackTimer <= 0f) kotlin.math.abs(MathUtils.sin(walkPhase)) * 0.06f * walkAmount else 0f
        root.setToTranslation(pos).rotateRad(Vector3.Y, heading)
        pel.set(root).translate(0f, 1.03f - pose.crouch + bob, 0f)
        pelvis.transform.set(pel)
        tor.set(pel).rotateRad(Vector3.Y, pose.tYaw).rotateRad(Vector3.X, pose.tPitch)
        torso.transform.set(tor).translate(0f, 0.47f, 0f)
        belt.transform.set(tor).translate(0f, 0.1f, 0f)
        head.transform.set(tor).translate(0f, 1.08f, 0.02f)
        hair.transform.set(tor).translate(0f, 1.19f, -0.03f)
        arm(1f, pose.aLP, pose.aLR, pose.aLE, uArmL, fArmL, hL, handL)
        arm(-1f, pose.aRP, pose.aRR, pose.aRE, uArmR, fArmR, hR, handR)
        leg(1f, pose.lLP, pose.lLR, pose.lLK, thighL, shinL, footL)
        leg(-1f, pose.lRP, pose.lRR, pose.lRK, thighR, shinR, footR)
    }

    private fun arm(s: Float, pitch: Float, roll: Float, elbow: Float,
                    upper: ModelInstance, fore: ModelInstance, hand: ModelInstance, out: Vector3) {
        j1.set(tor).translate(0.41f * s, 0.78f, 0f).rotateRad(Vector3.Z, roll * s).rotateRad(Vector3.X, -pitch)
        upper.transform.set(j1).translate(0f, -0.19f, 0f)
        j2.set(j1).translate(0f, -0.38f, 0f).rotateRad(Vector3.X, -elbow)
        fore.transform.set(j2).translate(0f, -0.18f, 0f)
        hand.transform.set(j2).translate(0f, -0.38f, 0f)
        hand.transform.getTranslation(out)
    }

    private fun leg(s: Float, pitch: Float, roll: Float, knee: Float,
                    thigh: ModelInstance, shin: ModelInstance, foot: ModelInstance) {
        j1.set(pel).translate(0.15f * s, -0.06f, 0f).rotateRad(Vector3.Z, roll * s).rotateRad(Vector3.X, -pitch)
        thigh.transform.set(j1).translate(0f, -0.24f, 0f)
        j2.set(j1).translate(0f, -0.48f, 0f).rotateRad(Vector3.X, knee)
        shin.transform.set(j2).translate(0f, -0.23f, 0f)
        foot.transform.set(j2).translate(0f, -0.46f, 0.07f)
    }

    fun render(batch: ModelBatch, env: Environment) {
        for (i in instances) batch.render(i, env)
    }

    override fun dispose() {
        models.forEach { it.dispose() }
    }
}

fun lerpAngle(a: Float, b: Float, t: Float): Float {
    var d = (b - a) % MathUtils.PI2
    if (d > MathUtils.PI) d -= MathUtils.PI2
    if (d < -MathUtils.PI) d += MathUtils.PI2
    return a + d * t
}
