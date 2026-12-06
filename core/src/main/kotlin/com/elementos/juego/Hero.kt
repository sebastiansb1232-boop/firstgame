package com.elementos.juego

import com.badlogic.gdx.Gdx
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
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Resorte amortiguado: da inercia y "follow-through" a las animaciones. */
class Spr(var x: Float = 0f, var v: Float = 0f) {
    fun step(target: Float, dt: Float, freq: Float, damp: Float) {
        val a = freq * freq * (target - x) - 2f * damp * freq * v
        v += a * dt
        x += v * dt
    }
}

class Spr3 {
    val x = Spr(); val y = Spr(); val z = Spr()
    fun set(a: Float, b: Float, c: Float) { x.x = a; y.x = b; z.x = c; x.v = 0f; y.v = 0f; z.v = 0f }
    fun step(tx: Float, ty: Float, tz: Float, dt: Float, f: Float, d: Float) {
        x.step(tx, dt, f, d); y.step(ty, dt, f, d); z.step(tz, dt, f, d)
    }
}

/** Pose clave de un lanzamiento. Manos en coordenadas del torso (x+ = izquierda, z+ = adelante). */
class CP(val hl: FloatArray, val hr: FloatArray, val lean: Float, val twist: Float, val crouch: Float, val lunge: Float, val stomp: Float)

private fun cp(hlx: Float, hly: Float, hlz: Float, hrx: Float, hry: Float, hrz: Float,
               lean: Float = 0f, twist: Float = 0f, crouch: Float = 0f, lunge: Float = 0f, stomp: Float = 0f) =
    CP(floatArrayOf(hlx, hly, hlz), floatArrayOf(hrx, hry, hrz), lean, twist, crouch, lunge, stomp)

/** [anticipacion, golpe, seguimiento] para cada elemento y tipo de ataque. */
fun castKeys(e: Element, c: Combo): Array<CP> = when (c) {
    Combo.DISPARO -> when (e) {
        Element.FUEGO -> arrayOf(cp(0.25f, 0f, 0.15f, -0.25f, 0.35f, -0.25f, -0.1f, -0.55f, 0.1f),
            cp(0.3f, -0.1f, 0.2f, -0.1f, 0.25f, 0.8f, 0.25f, 0.4f, 0.1f, 0.5f),
            cp(0.3f, -0.15f, 0.1f, -0.15f, 0.1f, 0.6f, 0.15f, 0.25f, 0.05f, 0.4f))
        Element.AIRE -> arrayOf(cp(0.2f, 0.1f, 0.1f, -0.55f, 0.2f, 0.05f, 0f, -0.7f, 0.05f),
            cp(0.25f, 0.1f, 0.15f, 0.35f, 0.15f, 0.6f, 0.1f, 0.55f, 0.05f, 0.3f),
            cp(0.3f, 0f, 0.1f, 0.55f, 0.1f, 0.35f, 0.05f, 0.4f, 0f, 0.2f))
        Element.TIERRA -> arrayOf(cp(0.32f, -0.1f, -0.1f, -0.32f, -0.1f, -0.1f, -0.1f, 0f, 0.28f, 0f, 1f),
            cp(0.16f, -0.2f, 0.65f, -0.16f, -0.2f, 0.65f, 0.3f, 0f, 0.4f, 0.7f, 0f),
            cp(0.2f, -0.2f, 0.45f, -0.2f, -0.2f, 0.45f, 0.2f, 0f, 0.25f, 0.5f, 0f))
        Element.AGUA -> arrayOf(cp(-0.1f, -0.15f, 0.1f, -0.3f, -0.15f, 0.05f, 0f, -0.45f, 0.12f),
            cp(0.06f, 0.15f, 0.75f, -0.06f, 0.1f, 0.8f, 0.2f, 0.3f, 0.08f, 0.4f),
            cp(0.1f, 0.1f, 0.55f, -0.1f, 0.05f, 0.6f, 0.1f, 0.2f, 0.05f, 0.3f))
    }
    Combo.POTENTE -> when (e) {
        Element.FUEGO -> arrayOf(cp(-0.1f, -0.1f, 0f, -0.3f, -0.1f, -0.1f, 0f, -0.55f, 0.18f),
            cp(0.12f, 0.2f, 0.8f, -0.12f, 0.2f, 0.8f, 0.3f, 0.15f, 0.15f, 1f),
            cp(0.14f, 0.2f, 0.8f, -0.14f, 0.2f, 0.8f, 0.3f, 0.1f, 0.15f, 1f))
        Element.AIRE -> arrayOf(cp(0.4f, 0.65f, 0f, -0.4f, 0.65f, 0f, -0.2f, 0f, 0f),
            cp(0.3f, 0f, 0.65f, -0.3f, 0f, 0.65f, 0.15f, 0.65f, 0.12f, 0.6f),
            cp(0.4f, 0.1f, 0.4f, -0.4f, 0.1f, 0.4f, 0.1f, 0.4f, 0.05f, 0.3f))
        Element.TIERRA -> arrayOf(cp(0.3f, -0.4f, 0.2f, -0.3f, -0.4f, 0.2f, 0.05f, 0f, 0.38f, 0f, 0f),
            cp(0.2f, 0.45f, 0.55f, -0.2f, 0.45f, 0.55f, 0.15f, 0f, 0.02f, 0.7f),
            cp(0.2f, 0.4f, 0.5f, -0.2f, 0.4f, 0.5f, 0.1f, 0f, 0.05f, 0.5f))
        Element.AGUA -> arrayOf(cp(-0.2f, 0f, -0.2f, -0.35f, 0f, -0.25f, 0f, -0.75f, 0.22f),
            cp(0.38f, 0.15f, 0.62f, -0.38f, 0.15f, 0.62f, 0.12f, 0.55f, 0.1f, 1f),
            cp(0.45f, 0.1f, 0.4f, -0.45f, 0.1f, 0.4f, 0.1f, 0.35f, 0.05f, 0.6f))
    }
    Combo.AREA -> when (e) {
        Element.FUEGO -> arrayOf(cp(-0.15f, 0.1f, 0.25f, 0.15f, 0.1f, 0.25f, 0.1f, 0f, 0.32f),
            cp(0.72f, 0.15f, 0.1f, -0.72f, 0.15f, 0.1f, -0.15f, 0f, 0f),
            cp(0.65f, 0.1f, 0.1f, -0.65f, 0.1f, 0.1f, -0.1f, 0f, 0f))
        Element.AIRE -> arrayOf(cp(0.15f, 0.7f, 0.1f, -0.15f, 0.7f, 0.1f, -0.2f, -0.4f, 0f),
            cp(0.68f, 0.1f, 0.2f, -0.68f, 0.1f, 0.2f, 0.05f, 1.0f, 0.05f),
            cp(0.6f, 0.05f, 0.2f, -0.6f, 0.05f, 0.2f, 0f, 1.4f, 0f))
        Element.TIERRA -> arrayOf(cp(0.25f, 0.75f, 0f, -0.25f, 0.75f, 0f, -0.3f, 0f, 0f),
            cp(0.22f, -0.45f, 0.42f, -0.22f, -0.45f, 0.42f, 0.42f, 0f, 0.48f, 0.3f),
            cp(0.25f, -0.4f, 0.35f, -0.25f, -0.4f, 0.35f, 0.35f, 0f, 0.4f, 0.2f))
        Element.AGUA -> arrayOf(cp(0.3f, -0.3f, 0.15f, -0.3f, -0.3f, 0.15f, 0.1f, 0f, 0.32f),
            cp(0.58f, 0.7f, 0.1f, -0.58f, 0.7f, 0.1f, -0.15f, 0f, 0f),
            cp(0.5f, 0.6f, 0.1f, -0.5f, 0.6f, 0.1f, -0.1f, 0f, 0f))
    }
    Combo.IMPULSO -> arrayOf(cp(0.38f, -0.1f, -0.35f, -0.38f, -0.1f, -0.35f, 0.15f, 0f, 0.1f),
        cp(0.4f, 0f, -0.45f, -0.4f, 0f, -0.45f, 0.55f, 0f, 0.15f, 0.5f),
        cp(0.35f, -0.1f, -0.25f, -0.35f, -0.1f, -0.25f, 0.3f, 0f, 0.05f, 0.2f))
}

interface HeroListener {
    fun footstep(x: Float, y: Float, z: Float, inWater: Boolean)
    fun landed(x: Float, y: Float, z: Float, impact: Float, inWater: Boolean)
    fun waterMotion(x: Float, z: Float, speed: Float)
}

fun lerpAngle(a: Float, b: Float, t: Float): Float {
    var d = (b - a) % MathUtils.PI2
    if (d > MathUtils.PI) d -= MathUtils.PI2
    if (d < -MathUtils.PI) d += MathUtils.PI2
    return a + d * t
}

/**
 * Personaje articulado: controlador fisico (gravedad, salto, nado, resbalar en pendientes) y animacion
 * procedural con cinematica inversa: los pies se plantan sobre el terreno, las manos alcanzan puntos objetivo
 * y los resortes dan inercia. La capa es una tela simulada.
 */
class Hero(private val terrain: Terrain) : Disposable {
    val pos = Vector3()
    val vel = Vector3()
    var heading = 0f
    val handL = Vector3()
    val handR = Vector3()
    var onGround = true
        private set
    var swimming = false
        private set
    var depth = 0f
        private set

    var charging = false
    var stance = Combo.DISPARO
    var stanceSide = 0f
    var chargeAmount = 0f
    var element = Element.FUEGO
        set(v) { field = v; applyColors() }
    var listener: HeroListener? = null
    var moveX = 0f
    var moveZ = 0f
    var jumpQueued = false
    var moveLock = 0f
    var dashT = 0f
    private var dashVx = 0f
    private var dashVz = 0f
    val dashing get() = dashT > 0f
    val cape = Cape(terrain)
    private val body: HumanBody? = try { HumanBody() } catch (e: Throwable) { Gdx.app.error("Hero", "sin cuerpo humano: " + e); null }
    private val liftArr = FloatArray(2)

    // Estado de ataque
    private var castT = 99f
    private var castDur = 0.7f
    private var castK: Array<CP> = castKeys(Element.FUEGO, Combo.DISPARO)
    val isBusy get() = castT < castDur
    private var castCombo = Combo.DISPARO

    // Animacion
    private val crouch = Spr(); private val lean = Spr(); private val twist = Spr(); private val roll = Spr()
    private val pelvisOff = Spr()
    private val hlS = Spr3(); private val hrS = Spr3()
    private val footLz = Spr(); private val footRz = Spr(); private val footLx = Spr(); private val footRx = Spr()
    private val liftLS = Spr()
    private var phase = 0f
    private var runAmt = 0f
    private var time = 0f
    private var liftedL = false
    private var liftedR = false
    private var airT = 0f

    // Geometria
    private val models = ArrayList<Model>()
    private val tunic = ArrayList<ModelInstance>()
    private lateinit var eyeMats: List<Material>
    private val parts = ArrayList<ModelInstance>()
    private val ball: Model
    private val tube: Model
    private val box: Model
    private val chestI: ModelInstance; private val waistI: ModelInstance; private val pelvisI: ModelInstance
    private val headI: ModelInstance; private val hairI: ModelInstance; private val buniI: ModelInstance
    private val eyeL: ModelInstance; private val eyeR: ModelInstance; private val neckI: ModelInstance
    private val upArm = Array(2) { ModelInstance(tubeDummy()) }
    private val foreArm = Array(2) { ModelInstance(tubeDummy()) }
    private val elbow = Array(2) { ModelInstance(tubeDummy()) }
    private val handI = Array(2) { ModelInstance(tubeDummy()) }
    private val shoulderI = Array(2) { ModelInstance(tubeDummy()) }
    private val thigh = Array(2) { ModelInstance(tubeDummy()) }
    private val shin = Array(2) { ModelInstance(tubeDummy()) }
    private val knee = Array(2) { ModelInstance(tubeDummy()) }
    private val footI = Array(2) { ModelInstance(tubeDummy()) }
    private val beltI: ModelInstance
    private val eyeWL: ModelInstance; private val eyeWR: ModelInstance
    private val browL: ModelInstance; private val browR: ModelInstance
    private val noseI: ModelInstance; private val mouthI: ModelInstance
    private val earL: ModelInstance; private val earR: ModelInstance; private val napeI: ModelInstance
    private val collarI: ModelInstance
    private val bootShaft = Array(2) { ModelInstance(tubeDummy()) }
    private val bracer = Array(2) { ModelInstance(tubeDummy()) }

    // Temporales
    private val root = Matrix4(); private val pelvisM = Matrix4(); private val torsoM = Matrix4()
    private val v1 = Vector3(); private val v2 = Vector3(); private val v3 = Vector3(); private val v4 = Vector3()
    private val q1 = Quaternion(); private val sc = Vector3()
    private val shoulderW = Array(2) { Vector3() }
    private val elbowW = Array(2) { Vector3() }
    private val hipW = Array(2) { Vector3() }
    private val kneeW = Array(2) { Vector3() }
    private val ankleW = Array(2) { Vector3() }
    private val tgt = Vector3()
    private val handPts = arrayOf(Vector3(), Vector3())
    private val endW = Vector3()
    private val yawM = Matrix4()
    private val footLoc = arrayOf(Vector3(), Vector3())
    private val offs = FloatArray(2)
    private val pole = Vector3()
    private val capeL = Vector3(); private val capeR = Vector3()
    val footWorldL = Vector3(); val footWorldR = Vector3()

    private val dummyModels = ArrayList<Model>()
    private fun tubeDummy(): Model = dummyModel

    companion object {
        private val dummyModel: Model by lazy { ModelBuilder().createBox(1f, 1f, 1f, Material(), Usage.Position.toLong()) }
        const val THIGH = 0.42f
        const val SHIN = 0.44f
        const val UPARM = 0.27f
        const val FOREARM = 0.27f
        const val STAND = 0.86f
    }

    init {
        val mb = ModelBuilder()
        val attrs = (Usage.Position or Usage.Normal).toLong()
        fun mat(c: Color, shine: Float = 0.08f) = Material(ColorAttribute.createDiffuse(c), ColorAttribute.createSpecular(shine, shine, shine, 1f))
        ball = mb.createSphere(1f, 1f, 1f, 16, 12, mat(Color.WHITE), attrs)
        tube = mb.createCylinder(1f, 1f, 1f, 14, mat(Color.WHITE), attrs)
        box = mb.createBox(1f, 1f, 1f, mat(Color.WHITE), attrs)
        models += ball; models += tube; models += box

        fun mk(m: Model, c: Color, isTunic: Boolean = false, shine: Float = 0.08f): ModelInstance {
            val i = ModelInstance(m)
            i.materials.first().set(ColorAttribute.createDiffuse(c), ColorAttribute.createSpecular(shine, shine, shine, 1f))
            parts += i
            if (isTunic) tunic += i
            return i
        }
        val skin = Color(0.87f, 0.67f, 0.53f, 1f)
        val pants = Color(0.20f, 0.20f, 0.24f, 1f)
        val boots = Color(0.24f, 0.15f, 0.09f, 1f)
        val hairC = Color(0.10f, 0.07f, 0.05f, 1f)
        val leather = Color(0.34f, 0.23f, 0.12f, 1f)
        // ---- mallas suaves del cuerpo (ver BodyMesh)
        fun white() = mat(Color.WHITE, 0.06f)
        fun keep(m: Model): Model { models += m; return m }
        /** Extremidad unitaria: eje Y de -0.5 a 0.5, radio maximo 0.5. pr = pares (t 0..1, radio relativo). */
        fun unitLimb(vararg pr: Float): Model {
            val b = BodyMesh()
            val secs = ArrayList<Sec>()
            val r0 = pr[1]; val rn = pr[pr.size - 1]
            secs += Sec(-0.5f, 0f, 0f); secs += Sec(-0.5f + 0.015f, r0 * 0.30f, r0 * 0.30f); secs += Sec(-0.5f + 0.04f, r0 * 0.46f, r0 * 0.46f)
            var i = 0
            while (i < pr.size) { secs += Sec(pr[i] - 0.5f, pr[i + 1] * 0.5f, pr[i + 1] * 0.5f); i += 2 }
            secs += Sec(0.5f - 0.04f, rn * 0.46f, rn * 0.46f); secs += Sec(0.5f - 0.015f, rn * 0.30f, rn * 0.30f); secs += Sec(0.5f, 0f, 0f)
            return keep(b.loft(secs, 16).toModel(white()))
        }
        val mThigh = unitLimb(0.07f, 0.86f, 0.22f, 1.0f, 0.5f, 0.88f, 0.85f, 0.70f, 0.93f, 0.66f)
        val mShin = unitLimb(0.07f, 0.66f, 0.28f, 1.0f, 0.7f, 0.60f, 0.93f, 0.50f)
        val mUpArm = unitLimb(0.07f, 0.88f, 0.28f, 1.0f, 0.62f, 0.84f, 0.93f, 0.72f)
        val mFore = unitLimb(0.07f, 0.90f, 0.28f, 1.0f, 0.72f, 0.70f, 0.93f, 0.58f)
        val mNeck = unitLimb(0.07f, 0.95f, 0.5f, 0.82f, 0.93f, 0.9f)
        val mBracer = unitLimb(0.07f, 1.0f, 0.93f, 0.82f)
        val mBoot = unitLimb(0.07f, 0.80f, 0.93f, 1.0f)
        // torso (en el sistema del torso: y=0 cintura)
        val mTorso = keep(BodyMesh().loft(listOf(
            Sec(-0.03f, 0f, 0f), Sec(-0.02f, 0.11f, 0.08f), Sec(0.0f, 0.145f, 0.098f), Sec(0.08f, 0.150f, 0.104f),
            Sec(0.20f, 0.172f, 0.118f, 0.004f), Sec(0.32f, 0.200f, 0.136f, 0.010f), Sec(0.41f, 0.218f, 0.138f, 0.008f),
            Sec(0.47f, 0.214f, 0.118f, 0.0f), Sec(0.51f, 0.17f, 0.098f), Sec(0.535f, 0.10f, 0.074f), Sec(0.55f, 0.06f, 0.05f), Sec(0.56f, 0f, 0f)), 28).toModel(white()))
        val mPelvis = keep(BodyMesh().loft(listOf(
            Sec(-0.15f, 0f, 0f), Sec(-0.14f, 0.09f, 0.07f), Sec(-0.10f, 0.150f, 0.105f), Sec(-0.04f, 0.176f, 0.122f, -0.004f),
            Sec(0.04f, 0.170f, 0.120f), Sec(0.11f, 0.152f, 0.108f), Sec(0.16f, 0.10f, 0.07f), Sec(0.17f, 0f, 0f)), 24).toModel(white()))
        val mCollar = keep(BodyMesh().loft(listOf(
            Sec(0.0f, 0.0f, 0.0f), Sec(0.005f, 0.08f, 0.066f), Sec(0.03f, 0.074f, 0.062f), Sec(0.055f, 0.066f, 0.056f), Sec(0.06f, 0f, 0f)), 20).toModel(white()))
        // cabeza: ovalo con mandibula, en el sistema de la cabeza (centro del craneo)
        val mHead = keep(BodyMesh().loft(listOf(
            Sec(-0.140f, 0f, 0f), Sec(-0.134f, 0.030f, 0.034f, 0.045f), Sec(-0.118f, 0.058f, 0.062f, 0.030f), Sec(-0.090f, 0.082f, 0.088f, 0.014f),
            Sec(-0.050f, 0.097f, 0.103f, 0.004f), Sec(0.000f, 0.103f, 0.108f, 0.0f), Sec(0.050f, 0.103f, 0.108f, -0.003f),
            Sec(0.100f, 0.096f, 0.104f, -0.006f), Sec(0.145f, 0.078f, 0.088f, -0.008f), Sec(0.178f, 0.047f, 0.056f, -0.008f), Sec(0.195f, 0f, 0f, -0.008f)), 28).toModel(white()))
        val mHair = keep(BodyMesh().loft(listOf(
            Sec(0.040f, 0.112f, 0.117f, -0.010f), Sec(0.085f, 0.113f, 0.121f, -0.012f), Sec(0.130f, 0.098f, 0.108f, -0.014f),
            Sec(0.168f, 0.068f, 0.078f, -0.013f), Sec(0.192f, 0.030f, 0.036f, -0.012f), Sec(0.203f, 0f, 0f, -0.012f)), 28).toModel(white()))
        // mano: palma + dedos ligeramente curvados + pulgar (eje Y = dedos, +Z = palma). side=-1 mano derecha (espejo).
        fun handMesh(side: Float): Model {
            val b = BodyMesh()
            val m = Matrix4()
            b.ellipsoid(0f, 0.044f, 0f, 0.034f, 0.046f, 0.015f)
            b.ellipsoid(side * 0.002f, 0.010f, 0f, 0.028f, 0.020f, 0.016f)
            val xs = floatArrayOf(-0.0245f, -0.0085f, 0.0085f, 0.0245f)
            val ls = floatArrayOf(0.040f, 0.046f, 0.043f, 0.034f)
            for (i in 0..3) {
                val fx = xs[i] * side
                val l1 = ls[i]; val l2 = ls[i] * 0.75f
                m.setToTranslation(fx, 0.083f, 0.002f).rotate(Vector3.X, 22f).translate(0f, l1 / 2f, 0f)
                b.ellipsoid(0f, 0f, 0f, 0.0085f - i * 0.0004f, l1 / 2f, 0.0085f, Matrix4(m), 8, 6)
                m.setToTranslation(fx, 0.083f, 0.002f).rotate(Vector3.X, 22f).translate(0f, l1, 0f).rotate(Vector3.X, 38f).translate(0f, l2 / 2f, 0f)
                b.ellipsoid(0f, 0f, 0f, 0.0072f - i * 0.0003f, l2 / 2f, 0.0072f, Matrix4(m), 8, 6)
            }
            m.setToTranslation(side * 0.026f, 0.024f, 0.006f).rotate(Vector3.Z, -side * 38f).rotate(Vector3.X, 18f).translate(0f, 0.024f, 0f)
            b.ellipsoid(0f, 0f, 0f, 0.0105f, 0.026f, 0.0105f, Matrix4(m), 8, 6)
            m.setToTranslation(side * 0.026f, 0.024f, 0.006f).rotate(Vector3.Z, -side * 38f).rotate(Vector3.X, 18f).translate(0f, 0.048f, 0f).rotate(Vector3.X, 25f).translate(0f, 0.017f, 0f)
            b.ellipsoid(0f, 0f, 0f, 0.0088f, 0.018f, 0.0088f, Matrix4(m), 8, 6)
            return keep(b.toModel(white()))
        }
        val mHandL = handMesh(1f); val mHandR = handMesh(-1f)
        // bota: loft a lo largo de Z (centro = tobillo-0.045 en Y)
        val mFoot = keep(BodyMesh().loft(listOf(
            Sec(-0.155f, 0f, 0f), Sec(-0.148f, 0.030f, 0.030f), Sec(-0.115f, 0.050f, 0.044f), Sec(-0.03f, 0.057f, 0.047f),
            Sec(0.06f, 0.057f, 0.042f), Sec(0.13f, 0.050f, 0.032f, -0.002f), Sec(0.172f, 0.034f, 0.022f, -0.006f), Sec(0.185f, 0f, 0f, -0.006f)), 20,
            Matrix4().setToRotation(Vector3.X, 90f)).toModel(white()))
        fun mkm(m: Model, c: Color, isTunic: Boolean = false, shine: Float = 0.08f): ModelInstance = mk(m, c, isTunic, shine)
        val skin2 = Color(0.84f, 0.64f, 0.50f, 1f)
        val tunicBase = Color.WHITE
        pelvisI = mkm(mPelvis, pants); waistI = mk(tube, pants); chestI = mkm(mTorso, tunicBase, true)
        neckI = mkm(mNeck, skin, false, 0.12f); headI = mkm(mHead, skin, false, 0.12f); hairI = mkm(mHair, hairC, false, 0.18f); buniI = mk(ball, hairC, false, 0.18f)
        napeI = mk(ball, hairC, false, 0.18f)
        collarI = mkm(mCollar, leather)
        beltI = mk(tube, leather, false, 0.2f)
        eyeL = mk(ball, Color(0.16f, 0.09f, 0.05f, 1f)); eyeR = mk(ball, Color(0.16f, 0.09f, 0.05f, 1f))
        eyeMats = listOf(eyeL.materials.first(), eyeR.materials.first())
        eyeWL = mk(ball, Color(0.93f, 0.92f, 0.90f, 1f), false, 0.4f); eyeWR = mk(ball, Color(0.93f, 0.92f, 0.90f, 1f), false, 0.4f)
        browL = mk(ball, Color(0.08f, 0.055f, 0.04f, 1f)); browR = mk(ball, Color(0.08f, 0.055f, 0.04f, 1f))
        noseI = mk(ball, Color(0.82f, 0.60f, 0.47f, 1f), false, 0.1f)
        mouthI = mk(ball, Color(0.55f, 0.24f, 0.22f, 1f), false, 0.3f)
        earL = mk(ball, skin2); earR = mk(ball, skin2)
        for (s in 0..1) {
            shoulderI[s] = mk(ball, Color.WHITE, true, 0.06f)
            upArm[s] = mkm(mUpArm, Color.WHITE, true); foreArm[s] = mkm(mFore, skin, false, 0.12f); elbow[s] = mk(ball, skin, false, 0.12f)
            handI[s] = mkm(if (s == 0) mHandL else mHandR, skin, false, 0.12f)
            bracer[s] = mkm(mBracer, leather, false, 0.2f)
            thigh[s] = mkm(mThigh, pants); shin[s] = mkm(mShin, pants); knee[s] = mk(ball, pants)
            bootShaft[s] = mkm(mBoot, boots, false, 0.15f)
            footI[s] = mkm(mFoot, boots, false, 0.18f)
        }
        applyColors()
        pos.y = terrain.heightAt(0f, 0f)
    }

    private fun applyColors() {
        for (i in tunic) i.materials.first().set(ColorAttribute.createDiffuse(element.tunic))
        body?.tint(element.tunic)
        cape.colorA.set(element.tunic).mul(0.9f); cape.colorA.a = 1f
        cape.colorB.set(element.color).lerp(Color.WHITE, 0.15f); cape.colorB.a = 1f
    }

    // ---------------------------------------------------------------- control

    fun playAttack(e: Element, c: Combo, duration: Float = 0.7f) {
        castK = castKeys(e, c); castCombo = c
        castT = 0f; castDur = duration
    }

    fun dash(dx: Float, dz: Float, speed: Float, dur: Float) {
        val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
        dashVx = dx / l * speed; dashVz = dz / l * speed; dashT = dur
    }

    fun face(dx: Float, dz: Float) { heading = MathUtils.atan2(dx, dz) }

    fun knock(x: Float, y: Float, z: Float) { vel.add(x, y, z); onGround = false }

    // ---------------------------------------------------------------- fisica

    private val nrm = Vector3()

    private fun physics(dt: Float) {
        val ground = terrain.heightAt(pos.x, pos.z)
        depth = WorldGen.WATER - ground
        val wasSwim = swimming
        swimming = depth > 1.15f
        terrain.normalAt(pos.x, pos.z, nrm)
        val mag = min(1f, sqrt(moveX * moveX + moveZ * moveZ))
        var speed = 7.5f
        if (swimming) speed *= 0.5f else if (depth > 0.2f) speed *= (1f - 0.45f * min(1f, depth / 1.15f))
        if (moveLock > 0f) { speed = 0f; moveLock -= dt }
        var dx = moveX * speed; var dz = moveZ * speed
        // No se puede subir pendientes demasiado empinadas
        val steep = onGround && nrm.y < 0.66f
        if (steep) {
            val hl = sqrt(nrm.x * nrm.x + nrm.z * nrm.z).coerceAtLeast(0.001f)
            val dirx = nrm.x / hl; val dirz = nrm.z / hl
            val up = -(dx * dirx + dz * dirz)
            if (up > 0f) { dx += dirx * up; dz += dirz * up }
        }
        val accel = if (onGround || swimming) 42f else 7f
        if (dashT > 0f) {
            dashT -= dt
            vel.x = dashVx; vel.z = dashVz
        } else {
            val ex = dx - vel.x; val ez = dz - vel.z
            val el = sqrt(ex * ex + ez * ez)
            val mc = accel * dt
            if (el <= mc || el < 1e-5f) { vel.x = dx; vel.z = dz } else { vel.x += ex / el * mc; vel.z += ez / el * mc }
        }

        if (jumpQueued) {
            jumpQueued = false
            if (onGround || swimming) {
                vel.y = if (swimming) 6.5f else 9.2f
                onGround = false
                if (swimming) listener?.landed(pos.x, WorldGen.WATER, pos.z, 6f, true)
            }
        }
        if (!onGround && !swimming) vel.y -= 26f * dt
        if (steep) {
            // gravedad tangente: resbalar
            val gy = -26f
            val gn = gy * nrm.y
            vel.x += (0f - nrm.x * gn) * dt * 0.9f
            vel.z += (0f - nrm.z * gn) * dt * 0.9f
            vel.y += (gy - nrm.y * gn) * dt * 0.0f
        }
        pos.x += vel.x * dt; pos.z += vel.z * dt; pos.y += vel.y * dt

        // Arboles y rocas
        terrain.forColliders(pos.x, pos.z, 0.38f) { c ->
            val top = terrain.heightAt(c.x, c.z) + c.h
            if (pos.y < top) {
                v1.set(pos.x - c.x, 0f, pos.z - c.z)
                val d = v1.len(); val rr = c.r + 0.38f
                if (d < rr) {
                    if (d < 1e-4f) v1.set(1f, 0f, 0f) else v1.scl(1f / d)
                    pos.x = c.x + v1.x * rr; pos.z = c.z + v1.z * rr
                    val vn = vel.x * v1.x + vel.z * v1.z
                    if (vn < 0f) { vel.x -= v1.x * vn; vel.z -= v1.z * vn }
                }
            }
        }

        val g = terrain.heightAt(pos.x, pos.z)
        depth = WorldGen.WATER - g
        swimming = depth > 1.15f
        if (swimming) {
            val target = WorldGen.WATER - 1.0f
            pos.y += (target - pos.y) * min(1f, 8f * dt)
            vel.y *= 0.9f
            if (vel.y > 0f) pos.y += vel.y * dt
            onGround = false
            if (!wasSwim) listener?.landed(pos.x, WorldGen.WATER, pos.z, max(2f, -vel.y), true)
        } else if (pos.y <= g + 0.02f || (onGround && vel.y <= 0f && pos.y - g < 0.5f)) {
            if (!onGround && vel.y < -6f) {
                val imp = -vel.y
                listener?.landed(pos.x, g, pos.z, imp, depth > 0.2f)
                crouch.x += min(0.38f, imp * 0.022f)
                lean.x += min(0.3f, imp * 0.012f)
            }
            pos.y = g
            vel.y = 0f
            onGround = true
        } else onGround = false
        if (onGround || swimming) airT = 0f else airT += dt
        if (depth > 0.15f && (abs(vel.x) + abs(vel.z)) > 1f) listener?.waterMotion(pos.x, pos.z, sqrt(vel.x * vel.x + vel.z * vel.z))
        if (mag > 0.1f && moveLock <= 0f && !charging && !isBusy) {
            val want = MathUtils.atan2(moveX, moveZ)
            heading = lerpAngle(heading, want, min(1f, 14f * dt))
        }
    }

    // ---------------------------------------------------------------- animacion

    private val pDir = Vector3(); private val pMid = Vector3()
    private fun place(inst: ModelInstance, a: Vector3, b: Vector3, r: Float) {
        pDir.set(b).sub(a)
        val len = pDir.len()
        if (len < 1e-4f) { inst.transform.idt().scale(0f, 0f, 0f); return }
        pDir.scl(1f / len)
        if (pDir.y < -0.9999f) q1.setFromAxis(1f, 0f, 0f, 180f) else q1.setFromCross(Vector3.Y, pDir)
        pMid.set(a).add(b).scl(0.5f)
        inst.transform.set(pMid, q1, sc.set(r * 2f, len, r * 2f))
    }

    private fun put(inst: ModelInstance, p: Vector3, m: Matrix4) {
        inst.transform.set(m).setTranslation(p)
    }

    private val headC = Vector3(0f, 0.775f, 0.025f)
    private val hx = Vector3(); private val hy = Vector3(); private val hz = Vector3()
    /** Orienta la mano: dedos a lo largo del antebrazo y palma hacia el cuerpo. */
    private fun orientHand(inst: ModelInstance, wrist: Vector3, dir: Vector3, sx: Float) {
        hy.set(dir).nor()
        hz.set(-sx, 0f, 0f).rot(torsoM)
        hz.mulAdd(hy, -hz.dot(hy))
        if (hz.len2() < 1e-4f) hz.set(0f, 0f, 1f).rot(torsoM).mulAdd(hy, 0f)
        hz.nor()
        hx.set(hy).crs(hz).nor()
        inst.transform.set(hx.scl(1.3f), hy.scl(1.3f), hz.scl(1.3f), wrist)
    }

    private fun blob(inst: ModelInstance, p: Vector3, rx: Float, ry: Float, rz: Float, m: Matrix4? = null) {
        if (m == null) inst.transform.setToTranslation(p).scale(rx * 2f, ry * 2f, rz * 2f)
        else inst.transform.set(m).setTranslation(p).scale(rx * 2f, ry * 2f, rz * 2f)
    }

    /** Cinematica inversa de 2 huesos. Devuelve la articulacion media en [mid]. */
    private fun ik(root: Vector3, target: Vector3, l1: Float, l2: Float, pole: Vector3, mid: Vector3, end: Vector3) {
        v3.set(target).sub(root)
        var d = v3.len()
        val maxD = (l1 + l2) * 0.999f
        val minD = abs(l1 - l2) + 0.02f
        if (d > maxD) d = maxD
        if (d < minD) d = minD
        if (v3.len() > 1e-5f) v3.nor() else v3.set(0f, -1f, 0f)
        val a = (l1 * l1 - l2 * l2 + d * d) / (2f * d)
        val h = sqrt(max(l1 * l1 - a * a, 0f))
        v4.set(pole).mulAdd(v3, -pole.dot(v3))
        if (v4.len2() < 1e-6f) v4.set(0f, 0f, 1f)
        v4.nor()
        mid.set(root).mulAdd(v3, a).mulAdd(v4, h)
        end.set(root).mulAdd(v3, d)
    }

    private fun guard(e: Element, out: FloatArray) {
        val t = time
        when (e) {
            Element.FUEGO -> { out[0] = 0.14f; out[1] = 0.0f; out[2] = 0.42f; out[3] = -0.14f; out[4] = 0.0f; out[5] = 0.42f; out[6] = 0.05f; out[7] = 0f; out[8] = 0.1f; out[9] = 0f }
            Element.AIRE -> { val s = MathUtils.sin(t * 5f) * 0.08f
                out[0] = 0.5f; out[1] = 0.15f + s; out[2] = 0.3f; out[3] = -0.5f; out[4] = 0.15f - s; out[5] = 0.3f; out[6] = -0.05f; out[7] = 0f; out[8] = 0.05f; out[9] = 0f }
            Element.TIERRA -> { out[0] = 0.32f; out[1] = -0.12f; out[2] = 0.28f; out[3] = -0.32f; out[4] = -0.12f; out[5] = 0.28f; out[6] = 0.1f; out[7] = 0f; out[8] = 0.28f; out[9] = 0f }
            Element.AGUA -> { val s = MathUtils.sin(t * 3.5f)
                out[0] = 0.3f + s * 0.06f; out[1] = 0.28f; out[2] = 0.42f; out[3] = -0.15f; out[4] = -0.12f - s * 0.05f; out[5] = 0.46f; out[6] = 0.05f; out[7] = s * 0.12f; out[8] = 0.12f; out[9] = 0f }
        }
    }

    private val gk = FloatArray(10)

    private fun animate(dt: Float) {
        time += dt
        val sp = sqrt(vel.x * vel.x + vel.z * vel.z)
        val spNorm = min(1f, sp / 7.5f)
        runAmt = lerp(runAmt, if (onGround && !charging) spNorm else 0f, min(1f, 10f * dt))
        if (onGround && !charging && !isBusy || swimming) {
            val amp = 0.35f + 0.45f * spNorm
            phase += dt * (sp / (0.64f * amp)).coerceAtMost(26f)
        }
        if (castT < castDur) castT += dt

        // objetivos base
        var crouchT = 0f; var leanT = 0.16f * runAmt; var twistT = 0f; var rollT = 0f
        var hl0 = 0.30f; var hl1 = -0.24f + 0.06f * runAmt; var hl2 = 0.04f
        var hr0 = -0.30f; var hr1 = hl1; var hr2 = 0.04f
        var lunge = 0f; var stomp = 0f; var wide = 0f
        var handF = 12f; var handD = 0.8f
        val amp = 0.35f + 0.45f * spNorm
        var lz = 0f; var rz = 0f
        var liftL = 0f; var liftR = 0f

        if (swimming) {
            leanT = 0.5f
            val s = MathUtils.sin(time * 6f)
            hl2 = 0.35f + 0.3f * s; hl1 = 0.08f + 0.2f * MathUtils.cos(time * 6f)
            hr2 = 0.35f - 0.3f * s; hr1 = 0.08f - 0.2f * MathUtils.cos(time * 6f)
            lz = 0.12f * s; rz = -0.12f * s
            liftL = 0.1f; liftR = 0.1f
        } else if (!onGround) {
            // en el aire: piernas recogidas y brazos arriba
            val up = if (vel.y > 0f) 1f else 0.3f
            liftL = 0.30f; liftR = 0.22f
            lz = 0.22f; rz = -0.12f
            hl0 = 0.42f; hr0 = -0.42f; hl1 = 0.1f + 0.3f * up; hr1 = hl1; hl2 = 0.0f; hr2 = 0.0f
            leanT = 0.1f
        } else {
            val pl = phase
            val pr = phase + MathUtils.PI
            lz = amp * MathUtils.cos(pl) * runAmt
            rz = amp * MathUtils.cos(pr) * runAmt
            liftL = max(0f, -MathUtils.sin(pl)) * (0.12f + 0.3f * spNorm) * runAmt
            liftR = max(0f, -MathUtils.sin(pr)) * (0.12f + 0.3f * spNorm) * runAmt
            hl2 = 0.04f - lz * 0.55f; hr2 = 0.04f - rz * 0.55f
            hl1 += 0.04f * runAmt; hr1 += 0.04f * runAmt
            // respiracion en reposo
            val br = MathUtils.sin(time * 1.9f) * 0.012f
            hl1 += br; hr1 += br
            crouchT = 0.015f * (1f - runAmt) * MathUtils.sin(time * 1.9f)
            rollT = -(moveX * cosH() - moveZ * sinH()) * 0.0f
        }

        if (charging && !isBusy) {
            guard(element, gk)
            hl0 = gk[0]; hl1 = gk[1]; hl2 = gk[2]; hr0 = gk[3]; hr1 = gk[4]; hr2 = gk[5]
            leanT = gk[6]; twistT = gk[7]; crouchT = gk[8]
            // la postura de PIES depende del joystick izquierdo
            when (stance) {
                Combo.DISPARO -> {}
                Combo.POTENTE -> { lunge = 0.9f; crouchT += 0.1f; leanT += 0.12f }
                Combo.AREA -> { wide = 0.7f; crouchT += 0.18f }
                Combo.IMPULSO -> { twistT += -0.4f * stanceSide; wide = 0.35f; crouchT += 0.08f; leanT += 0.1f; rollT = 0.12f * stanceSide }
            }
            handF = 14f
            val p = chargeAmount
            crouchT += 0.06f * p
        } else if (isBusy) {
            val t = (castT / castDur).coerceIn(0f, 1f)
            val k = castK
            val from: CP; val to: CP; val u: Float
            when {
                t < 0.30f -> { from = k[2]; to = k[0]; u = smooth(0f, 0.30f, t); handF = 16f; handD = 0.9f }
                t < 0.50f -> { from = k[0]; to = k[1]; u = smooth(0.30f, 0.50f, t); handF = 34f; handD = 0.55f }
                else -> { from = k[1]; to = k[2]; u = smooth(0.50f, 1f, t); handF = 12f; handD = 0.8f }
            }
            hl0 = lerp(from.hl[0], to.hl[0], u); hl1 = lerp(from.hl[1], to.hl[1], u); hl2 = lerp(from.hl[2], to.hl[2], u)
            hr0 = lerp(from.hr[0], to.hr[0], u); hr1 = lerp(from.hr[1], to.hr[1], u); hr2 = lerp(from.hr[2], to.hr[2], u)
            leanT = lerp(from.lean, to.lean, u); twistT = lerp(from.twist, to.twist, u)
            crouchT = lerp(from.crouch, to.crouch, u); lunge = lerp(from.lunge, to.lunge, u); stomp = lerp(from.stomp, to.stomp, u)
            if (castCombo == Combo.AREA) wide = 0.5f
        }

        // pies: ensanchar, adelantar, pisar fuerte
        lz += lunge * 0.42f; rz -= lunge * 0.34f
        if (isBusy && castCombo == Combo.DISPARO && stomp > 0f) liftL = max(liftL, 0.42f * stomp)

        val fq = 20f
        crouch.step(crouchT, dt, 14f, 0.75f); lean.step(leanT, dt, 12f, 0.7f)
        twist.step(twistT, dt, handF * 0.9f, handD); roll.step(rollT, dt, 10f, 0.8f)
        hlS.step(hl0, hl1, hl2, dt, handF, handD); hrS.step(hr0, hr1, hr2, dt, handF, handD)
        footLz.step(lz, dt, fq, 1f); footRz.step(rz, dt, fq, 1f)
        footLx.step(0.14f + wide * 0.22f, dt, 14f, 1f); footRx.step(0.14f + wide * 0.22f, dt, 14f, 1f)
        liftLS.step(liftL, dt, 24f, 0.9f)

        // ---- esqueleto
        root.setToTranslation(pos).rotateRad(Vector3.Y, heading)
        // posicion de pies en el mundo (para ajustar al terreno)
        footLoc[0].set(footLx.x, 0f, footLz.x)
        footLoc[1].set(-footRx.x, 0f, footRz.x)
        for (s in 0..1) {
            v1.set(footLoc[s]).mul(root)
            val gy = if (swimming) WorldGen.WATER - 1.0f else terrain.heightAt(v1.x, v1.z)
            offs[s] = gy - pos.y
            (if (s == 0) footWorldL else footWorldR).set(v1.x, gy, v1.z)
        }
        val lowOff = min(offs[0], offs[1])
        pelvisOff.step((lowOff * 0.85f).coerceIn(-0.45f, 0.1f), dt, 12f, 1f)
        val bob = if (onGround && runAmt > 0.05f) abs(MathUtils.sin(phase)) * 0.05f * runAmt else 0f
        val pelvisY = STAND - crouch.x + bob + pelvisOff.x
        pelvisM.set(root).translate(0f, pelvisY, 0f)
            .rotateRad(Vector3.Y, twist.x * 0.35f).rotateRad(Vector3.X, lean.x * 0.25f).rotateRad(Vector3.Z, roll.x * 0.4f)
        torsoM.set(pelvisM).translate(0f, 0.12f, 0f)
            .rotateRad(Vector3.Y, twist.x * 0.65f).rotateRad(Vector3.X, lean.x * 0.75f).rotateRad(Vector3.Z, roll.x * 0.6f)

        // ---- piernas
        for (s in 0..1) {
            val sx = if (s == 0) 1f else -1f
            hipW[s].set(sx * 0.13f, -0.02f, 0f).mul(pelvisM)
            val lift = if (s == 0) liftLS.x else liftR
            tgt.set(footLoc[s]).mul(root)
            val gy = if (swimming) WorldGen.WATER - 1.0f else terrain.heightAt(tgt.x, tgt.z)
            tgt.y = gy + 0.085f + lift
            yawM.idt().rotateRad(Vector3.Y, heading + twist.x * 0.35f)
            pole.set(sx * 0.12f, 0f, 1f).mul(yawM)
            ik(hipW[s], tgt, THIGH, SHIN, pole, kneeW[s], ankleW[s])
            place(thigh[s], hipW[s], kneeW[s], 0.098f)
            place(shin[s], kneeW[s], ankleW[s], 0.074f)
            blob(knee[s], kneeW[s], 0.060f, 0.060f, 0.060f)
            v2.set(ankleW[s]).add(0f, 0.17f, 0f).lerp(kneeW[s], 0.0f)
            v3.set(kneeW[s]).sub(ankleW[s]).nor().scl(0.19f).add(ankleW[s])
            place(bootShaft[s], ankleW[s], v3, 0.062f)
            // pie: caja orientada con el pelvis y apuntada hacia adelante
            v1.set(ankleW[s]).add(0f, -0.045f, 0f)
            footI[s].transform.idt().translate(v1).rotateRad(Vector3.Y, heading + twist.x * 0.35f)
                .translate(0f, 0f, 0.07f).rotateRad(Vector3.X, -lift * 0.7f)
            val lifted = lift > 0.05f
            if (s == 0) { if (liftedL && !lifted) listener?.footstep(footWorldL.x, footWorldL.y, footWorldL.z, depth > 0.2f); liftedL = lifted }
            else { if (liftedR && !lifted) listener?.footstep(footWorldR.x, footWorldR.y, footWorldR.z, depth > 0.2f); liftedR = lifted }
        }

        // ---- torso, cuello, cabeza
        v1.set(0f, 0.02f, 0f).mul(pelvisM); v2.set(0f, 0.20f, 0f).mul(torsoM)
        waistI.transform.idt().scale(0f, 0f, 0f)
        put(pelvisI, v1.set(0f, 0f, 0f).mul(pelvisM), pelvisM)
        put(chestI, v1.set(0f, 0f, 0f).mul(torsoM), torsoM)
        v1.set(0f, 0.09f, 0f).mul(torsoM); v2.set(0f, 0.12f, 0f).mul(torsoM)
        beltI.transform.set(torsoM).translate(0f, 0.035f, 0f).scale(0.322f, 0.06f, 0.226f)
        v1.set(0f, 0.50f, 0f).mul(torsoM); v2.set(0f, 0.65f, 0.02f).mul(torsoM)
        place(neckI, v1, v2, 0.047f)
        put(collarI, v1.set(0f, 0.505f, 0f).mul(torsoM), torsoM)
        // cabeza (centro del craneo) con ligera inercia al girar
        val hc = headC
        fun hp(x: Float, y: Float, z: Float): Vector3 = v2.set(hc.x + x, hc.y + y, hc.z + z).mul(torsoM)
        put(headI, hp(0f, 0f, 0f), torsoM)
        put(hairI, hp(0f, 0f, 0f), torsoM)
        blob(napeI, hp(0f, -0.025f, -0.082f), 0.092f, 0.105f, 0.052f, torsoM)
        blob(buniI, hp(0f, 0.125f, -0.135f), 0.05f, 0.05f, 0.05f, torsoM)
        blob(noseI, hp(0f, -0.022f, 0.106f), 0.014f, 0.022f, 0.019f, torsoM)
        blob(mouthI, hp(0f, -0.066f, 0.1005f), 0.026f, 0.0045f, 0.010f, torsoM)
        for (s in 0..1) {
            val sx = if (s == 0) 1f else -1f
            blob(if (s == 0) eyeWL else eyeWR, hp(sx * 0.040f, 0.012f, 0.097f), 0.0165f, 0.0125f, 0.0105f, torsoM)
            blob(if (s == 0) eyeL else eyeR, hp(sx * 0.040f, 0.012f, 0.1065f), 0.0085f, 0.0085f, 0.006f, torsoM)
            blob(if (s == 0) browL else browR, hp(sx * 0.042f, 0.041f, 0.1015f), 0.025f, 0.0045f, 0.009f, torsoM)
            blob(if (s == 0) earL else earR, hp(sx * 0.102f, -0.012f, -0.004f), 0.011f, 0.025f, 0.017f, torsoM)
        }
        val glow = if (charging || isBusy) 1f else 0f
        for (m in eyeMats) m.set(ColorAttribute.createEmissive(element.color.r * glow, element.color.g * glow, element.color.b * glow, 1f))

        // ---- brazos con cinematica inversa
        for (s in 0..1) {
            val sx = if (s == 0) 1f else -1f
            shoulderW[s].set(sx * 0.255f, 0.45f, 0f).mul(torsoM)
            val h = if (s == 0) hlS else hrS
            tgt.set(h.x.x, 0.30f + h.y.x, h.z.x).mul(torsoM)
            pole.set(sx * 0.7f, -1f, -0.5f).rot(torsoM)
            ik(shoulderW[s], tgt, UPARM, FOREARM, pole, elbowW[s], endW)
            (if (s == 0) handL else handR).set(endW); handPts[s].set(endW)
            blob(shoulderI[s], shoulderW[s], 0.074f, 0.066f, 0.072f)
            place(upArm[s], shoulderW[s], elbowW[s], 0.060f)
            place(foreArm[s], elbowW[s], endW, 0.050f)
            blob(elbow[s], elbowW[s], 0.046f, 0.046f, 0.046f)
            v3.set(endW).sub(elbowW[s]); v4.set(elbowW[s]).mulAdd(v3, 0.45f)
            v1.set(elbowW[s]).mulAdd(v3, 0.92f)
            place(bracer[s], v4, v1, 0.047f)
            orientHand(handI[s], endW, v3, sx)
        }

        body?.let {
            liftArr[0] = liftLS.x; liftArr[1] = liftR
            it.pose(pelvisM, torsoM, heading + twist.x * 0.35f, liftArr, 0.7f, hipW, kneeW, ankleW, elbowW, handPts, 0f)
        }

        // ---- capa
        capeL.set(0.2f, 0.47f, -0.14f).mul(torsoM)
        capeR.set(-0.2f, 0.47f, -0.14f).mul(torsoM)
        cape.update(dt, capeL, capeR, torsoM, wind.x * 2f - vel.x * 3.5f, wind.y * 2f - vel.z * 3.5f, 0f, 0f)
    }

    private val wind = com.badlogic.gdx.math.Vector2(0.6f, 0.25f)
    private fun cosH() = MathUtils.cos(heading)
    private fun sinH() = MathUtils.sin(heading)

    fun update(dt: Float) {
        val h = dt.coerceAtMost(1f / 30f)
        physics(h)
        animate(h)
    }

    fun render(batch: ModelBatch, env: Environment) {
        val b = body
        if (b != null) b.render(batch, env) else for (i in parts) batch.render(i, env)
    }

    override fun dispose() {
        models.forEach { it.dispose() }
        dummyModel.dispose()
        cape.dispose(); body?.dispose()
    }
}
