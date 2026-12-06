package com.elementos.juego

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.Renderable
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader
import com.badlogic.gdx.graphics.g3d.model.Node
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.JsonReader

/**
 * Cuerpo humano con malla y esqueleto reales (MakeHuman + esqueleto UAL, CC0, ver ASSETS_CC0.md).
 * La pose NO viene de clips: se toma del esqueleto procedural con IK de [Hero] y se vuelca sobre los huesos
 * (cada hueso apunta a la articulacion que calculo la IK). Asi caminar, saltar, nadar y todos los ataques
 * funcionan igual que antes pero con un cuerpo humano de verdad.
 */
class HumanBody : Disposable {
    private val model: Model = G3dModelLoader(JsonReader()).loadModel(Gdx.files.internal("character/hero.g3dj"))
    val inst = ModelInstance(model)

    private class B(val node: Node, val parent: Int) {
        val restLocalPos = Vector3(); val restLocalRot = Quaternion()
        val restWorldPos = Vector3(); val restWorldRot = Quaternion()
        val wr = Quaternion(); val wp = Vector3()
    }

    private val bones = ArrayList<B>()
    private val index = HashMap<String, Int>()
    private val garmentMats = ArrayList<Material>()
    val scale: Float

    private fun add(n: Node, parent: Int) {
        val i = bones.size
        val b = B(n, parent)
        b.restLocalPos.set(n.translation); b.restLocalRot.set(n.rotation)
        if (parent >= 0) {
            val p = bones[parent]
            b.restWorldRot.set(p.restWorldRot).mul(b.restLocalRot)
            b.restWorldPos.set(b.restLocalPos).mul(p.restWorldRot).add(p.restWorldPos)
        } else { b.restWorldRot.set(b.restLocalRot); b.restWorldPos.set(b.restLocalPos) }
        bones += b; index[n.id] = i
        for (c in n.children) add(c, i)
    }

    init {
        for (n in inst.nodes) if (n.id == "root") add(n, -1)
        // materiales: recorte alfa para pelo/cejas/dientes, sin culling en pelo y cejas
        for (m in inst.materials) {
            when (m.id) {
                "mat_hair", "mat_brows" -> { m.set(FloatAttribute(FloatAttribute.AlphaTest, 0.4f)); m.set(IntAttribute.createCullFace(0)) }
                "mat_teeth" -> m.set(FloatAttribute(FloatAttribute.AlphaTest, 0.4f))
            }
            if (m.id == "mat_garment_male_casualsuit02") garmentMats += m
        }
        val s = hipToAnkle()
        scale = (Hero.THIGH + Hero.SHIN) / s
        val sc = scale
        inst.transform.idt().scale(sc, sc, sc)
        inst.calculateTransforms()
    }

    private fun hipToAnkle(): Float {
        val th = bones[index["thigh_l"]!!]; val ca = bones[index["calf_l"]!!]; val ft = bones[index["foot_l"]!!]
        return th.restWorldPos.dst(ca.restWorldPos) + ca.restWorldPos.dst(ft.restWorldPos)
    }

    fun tint(c: Color) {
        for (m in garmentMats) m.set(ColorAttribute.createDiffuse(0.55f + 0.45f * c.r * 1.4f, 0.55f + 0.45f * c.g * 1.4f, 0.55f + 0.45f * c.b * 1.4f, 1f))
    }

    private val q1 = Quaternion(); private val q2 = Quaternion(); private val q3 = Quaternion()
    private val v1 = Vector3(); private val v2 = Vector3(); private val v3 = Vector3()
    private val frameP = Quaternion(); private val frameT = Quaternion()
    private val fwd = Quaternion()

    private fun b(n: String) = bones[index[n]!!]

    /** Pone [dst] = rotacion minima que lleva cur -> des, aplicada sobre base (des y cur normalizados). */
    private fun aim(base: Quaternion, cur: Vector3, des: Vector3, out: Quaternion) {
        q3.setFromCross(cur, des)
        out.set(q3).mul(base)
    }

    fun pose(pelvisM: Matrix4, torsoM: Matrix4, yaw: Float, lift: FloatArray, pitch: Float,
             hipW: Array<Vector3>, kneeW: Array<Vector3>, ankleW: Array<Vector3>,
             elbowW: Array<Vector3>, handW: Array<Vector3>, lookPitch: Float) {
        pelvisM.getRotation(frameP).nor()
        torsoM.getRotation(frameT).nor()
        // posicion: la pelvis del hueso en el centro de las caderas
        v1.set(hipW[0]).add(hipW[1]).scl(0.5f)
        val pel = b("pelvis")
        // posicion de la pelvis con la malla en reposo = rootRot * local
        val root = bones[0]
        v2.set(pel.restLocalPos).mul(root.restWorldRot)   // sin escala
        inst.transform.idt().translate(v1.x - v2.x * scale, v1.y - v2.y * scale + 0.0f, v1.z - v2.z * scale).scale(scale, scale, scale)
        root.wr.set(root.restWorldRot); root.wp.set(v1.x - v2.x * scale, v1.y - v2.y * scale, v1.z - v2.z * scale)

        for (i in 1 until bones.size) {
            val bn = bones[i]; val p = bones[bn.parent]
            val name = bn.node.id
            bp.set(posOf(i, p))
            when (name) {
                "pelvis" -> bn.wr.set(frameP).mul(bn.restWorldRot)
                "spine_01" -> { q1.set(frameP).slerp(frameT, 0.33f); bn.wr.set(q1).mul(bn.restWorldRot) }
                "spine_02" -> { q1.set(frameP).slerp(frameT, 0.66f); bn.wr.set(q1).mul(bn.restWorldRot) }
                "spine_03", "clavicle_l", "clavicle_r" -> bn.wr.set(frameT).mul(bn.restWorldRot)
                "neck_01", "Head" -> { q1.set(Vector3.X, lookPitch * (if (name == "Head") 0.7f else 0.3f)); bn.wr.set(frameT).mul(q1).mul(bn.restWorldRot) }
                "upperarm_l", "upperarm_r", "lowerarm_l", "lowerarm_r" -> {
                    val s = if (name.endsWith("_l")) 0 else 1
                    val up = name.startsWith("upper")
                    val child = bones.first { c -> c.parent == i }
                    // direccion de reposo del hueso (mundo, espacio del modelo)
                    v1.set(child.restWorldPos).sub(bn.restWorldPos).nor()
                    if (up) {
                        q1.set(frameT).mul(bn.restWorldRot)                 // base
                        v2.set(v1).mul(frameT)                              // direccion actual
                        v3.set(elbowW[s]).sub(bp).nor()
                    } else {
                        // base: hereda la rotacion del padre
                        q1.set(p.wr).mul(q2.set(p.restWorldRot).conjugate()).mul(bn.restWorldRot)
                        v2.set(v1).mul(q2.set(p.wr).mul(q3.set(p.restWorldRot).conjugate()))
                        v3.set(handW[s]).sub(bp).nor()
                    }
                    aim(q1, v2.nor(), v3, bn.wr)
                }
                "thigh_l", "thigh_r", "calf_l", "calf_r" -> {
                    val s = if (name.endsWith("_l")) 0 else 1
                    val up = name.startsWith("thigh")
                    val child = bones.first { c -> c.parent == i }
                    v1.set(child.restWorldPos).sub(bn.restWorldPos).nor()
                    if (up) {
                        q1.set(frameP).mul(bn.restWorldRot)
                        v2.set(v1).mul(frameP)
                        v3.set(kneeW[s]).sub(bp).nor()
                    } else {
                        q1.set(p.wr).mul(q2.set(p.restWorldRot).conjugate()).mul(bn.restWorldRot)
                        v2.set(v1).mul(q2.set(p.wr).mul(q3.set(p.restWorldRot).conjugate()))
                        v3.set(ankleW[s]).sub(bp).nor()
                    }
                    aim(q1, v2.nor(), v3, bn.wr)
                }
                "foot_l", "foot_r" -> {
                    val s = if (name.endsWith("_l")) 0 else 1
                    q1.set(Vector3.Y, yaw * MathUtils.radiansToDegrees)
                    q2.set(Vector3.X, -lift[s] * pitch * MathUtils.radiansToDegrees)
                    bn.wr.set(q1).mul(q2).mul(bn.restWorldRot)
                }
                else -> bn.wr.set(p.wr).mul(bn.restLocalRot)
            }
            bn.wp.set(bp)
            // rotacion local = inv(padre) * mundo
            q1.set(p.wr).conjugate().mul(bn.wr)
            bn.node.rotation.set(q1)
        }
        // la raiz y el resto de nodos
        inst.calculateTransforms()
    }

    /** Posicion mundial del hueso i dado su padre ya calculado. */
    private fun posOf(i: Int, p: B): Vector3 {
        val bn = bones[i]
        v1.set(bn.restLocalPos).scl(scale).mul(p.wr).add(p.wp)
        return out.set(v1)
    }
    private val out = Vector3()
    private val bp = Vector3()

    fun render(batch: ModelBatch, env: Environment) { batch.render(inst, env) }

    override fun dispose() { model.dispose() }
}
