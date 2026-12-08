using System.Linq;
using UnityEngine;

/// <summary>Personaje humano (glTF) con control en tercera persona, camara orbital, salto, nado y animaciones.</summary>
public class HeroController : MonoBehaviour
{
    CharacterController cc;
    Transform model;
    Animation anim;
    Camera cam;
    float yaw = 40f, pitch = 16f, vy, heading, speedSmooth;
    const float Run = 7.5f;
    string current = "";

    void Start()
    {
        cam = new GameObject("Camara", typeof(Camera), typeof(AudioListener)).GetComponent<Camera>();
        cam.tag = "MainCamera";
        cam.nearClipPlane = 0.2f; cam.farClipPlane = 1500f; cam.fieldOfView = 60f;
        cam.clearFlags = CameraClearFlags.Skybox;
        cam.allowMSAA = false;

        var hero = new GameObject("Heroe");
        float h = World.Base(0f, 0f);
        hero.transform.position = new Vector3(0f, h + 1.2f, 0f);
        cc = hero.AddComponent<CharacterController>();
        cc.height = 1.8f; cc.radius = 0.3f; cc.center = new Vector3(0f, 0.9f, 0f); cc.stepOffset = 0.4f; cc.slopeLimit = 55f;
        transform.SetParent(null);
        BuildModel(hero.transform);
        heading = 0f;
        this.hero = hero.transform;
    }

    Transform hero;

    void BuildModel(Transform root)
    {
        var prefab = Resources.Load<GameObject>("Character/hero");
        if (prefab == null)
        {
            var cap = GameObject.CreatePrimitive(PrimitiveType.Capsule);
            Destroy(cap.GetComponent<Collider>());
            cap.transform.SetParent(root, false); cap.transform.localPosition = new Vector3(0, 0.9f, 0);
            model = cap.transform; Debug.LogWarning("No se encontro Character/hero (se usa una capsula)."); return;
        }
        model = Instantiate(prefab, root).transform;
        model.localPosition = Vector3.zero; model.localRotation = Quaternion.identity;

        // orientar la malla: la cara (ojos) debe mirar hacia delante
        var eyes = model.GetComponentsInChildren<Renderer>().FirstOrDefault(r => r.name.ToLower().Contains("eyes"));
        var head = model.GetComponentsInChildren<Transform>().FirstOrDefault(t => t.name == "Head");
        if (eyes != null && head != null)
        {
            Vector3 d = eyes.bounds.center - head.position; d.y = 0f;
            if (d.sqrMagnitude > 1e-6f) model.rotation = Quaternion.FromToRotation(d.normalized, root.forward) * model.rotation;
        }

        // animaciones del paquete de clips (mismo esqueleto)
        anim = model.GetComponent<Animation>();
        if (anim == null) anim = model.gameObject.AddComponent<Animation>();
        var src = Resources.Load<GameObject>("Character/anims");
        if (src != null)
        {
            var sa = src.GetComponentInChildren<Animation>(true);
            if (sa != null)
                foreach (AnimationState st in sa)
                {
                    st.clip.legacy = true;
                    anim.AddClip(st.clip, st.name);
                }
        }
        foreach (AnimationState st in anim) st.wrapMode = WrapMode.Loop;
        Play("Idle_Loop");
    }

    void Play(string n)
    {
        if (anim == null || n == current || anim[n] == null) return;
        anim.CrossFade(n, 0.2f); current = n;
    }

    void Update()
    {
        if (cc == null) return;
        // camara con el joystick derecho
        yaw += TouchUI.Look.x * 140f * Time.deltaTime;
        pitch = Mathf.Clamp(pitch - TouchUI.Look.y * 90f * Time.deltaTime, -5f, 70f);

        Vector3 fwd = Quaternion.Euler(0, yaw, 0) * Vector3.forward, right = Quaternion.Euler(0, yaw, 0) * Vector3.right;
        Vector2 m = TouchUI.Move;
        Vector3 wish = (fwd * m.y + right * m.x);
        if (wish.sqrMagnitude > 1f) wish.Normalize();

        float depth = World.WaterY - hero.position.y;
        bool swim = depth > 1.1f;
        float sp = Run * (swim ? 0.5f : 1f);
        Vector3 vel = wish * sp;

        if (swim)
        {
            vy = Mathf.Lerp(vy, (World.WaterY - 1.2f - hero.position.y) * 4f, 0.2f);
            if (TouchUI.JumpPressed) vy = 6.5f;
        }
        else if (cc.isGrounded)
        {
            vy = -2f;
            if (TouchUI.JumpPressed) vy = 9f;
        }
        else vy -= 26f * Time.deltaTime;
        TouchUI.JumpPressed = false;
        vel.y = vy;
        cc.Move(vel * Time.deltaTime);

        if (wish.sqrMagnitude > 0.01f)
        {
            float target = Mathf.Atan2(wish.x, wish.z) * Mathf.Rad2Deg;
            heading = Mathf.LerpAngle(heading, target, 1f - Mathf.Exp(-12f * Time.deltaTime));
            hero.rotation = Quaternion.Euler(0, heading, 0);
        }

        float flat = new Vector2(cc.velocity.x, cc.velocity.z).magnitude;
        speedSmooth = Mathf.Lerp(speedSmooth, flat, 0.2f);
        if (speedSmooth < 0.4f) Play("Idle_Loop");
        else if (speedSmooth < 4.2f) Play("Walk_Loop");
        else Play("Jog_Fwd_Loop");
        if (anim != null && current != "Idle_Loop" && anim[current] != null) anim[current].speed = Mathf.Clamp(speedSmooth / (current == "Walk_Loop" ? 1.6f : 4.2f), 0.6f, 1.6f);
    }

    void LateUpdate()
    {
        if (hero == null) return;
        Vector3 target = hero.position + Vector3.up * 1.55f;
        Quaternion q = Quaternion.Euler(pitch, yaw, 0f);
        float dist = 5.5f;
        Vector3 dir = q * Vector3.back;
        if (Physics.SphereCast(target, 0.25f, dir, out var hit, dist, ~0, QueryTriggerInteraction.Ignore)) dist = Mathf.Max(1.2f, hit.distance - 0.1f);
        cam.transform.position = target + dir * dist;
        cam.transform.rotation = q;
    }
}
