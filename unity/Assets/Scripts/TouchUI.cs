using UnityEngine;
using UnityEngine.EventSystems;
using UnityEngine.UI;

/// <summary>Joysticks tactiles (izquierdo = pies/mover, derecho = manos/camara por ahora), boton de salto y contador de fps.</summary>
public class TouchUI : MonoBehaviour
{
    public static Vector2 Move, Look;
    public static bool JumpPressed;
    static Sprite circle;

    class Stick : MonoBehaviour, IPointerDownHandler, IDragHandler, IPointerUpHandler
    {
        public RectTransform area, bg, knob;
        public bool left;
        const float R = 110f;
        Vector2 home;
        int id = -99;
        public void OnPointerDown(PointerEventData e)
        {
            id = e.pointerId;
            RectTransformUtility.ScreenPointToLocalPointInRectangle(area, e.position, null, out var lp);
            bg.anchoredPosition = lp; Apply(e);
        }
        public void OnDrag(PointerEventData e) { if (e.pointerId == id) Apply(e); }
        public void OnPointerUp(PointerEventData e)
        {
            if (e.pointerId != id) return;
            id = -99; bg.anchoredPosition = home; knob.anchoredPosition = Vector2.zero; Set(Vector2.zero);
        }
        void Apply(PointerEventData e)
        {
            RectTransformUtility.ScreenPointToLocalPointInRectangle(bg, e.position, null, out var lp);
            Vector2 d = Vector2.ClampMagnitude(lp, R);
            knob.anchoredPosition = d; Set(d / R);
        }
        void Set(Vector2 v) { if (left) Move = v; else Look = v; }
        public void Init() { home = bg.anchoredPosition; }
    }

    class Btn : MonoBehaviour, IPointerDownHandler { public void OnPointerDown(PointerEventData e) { JumpPressed = true; } }

    static Sprite Circle()
    {
        if (circle != null) return circle;
        const int N = 128;
        var t = new Texture2D(N, N, TextureFormat.RGBA32, false);
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            float d = Vector2.Distance(new Vector2(x, y), new Vector2(N / 2f, N / 2f)) / (N / 2f);
            float a = Mathf.Clamp01((1f - d) * 24f);
            t.SetPixel(x, y, new Color(1, 1, 1, a));
        }
        t.Apply();
        circle = Sprite.Create(t, new Rect(0, 0, N, N), new Vector2(0.5f, 0.5f));
        return circle;
    }

    static Image Img(Transform parent, string name, Vector2 size, Color c, bool ring = false)
    {
        var go = new GameObject(name, typeof(RectTransform), typeof(Image));
        go.transform.SetParent(parent, false);
        var i = go.GetComponent<Image>();
        i.sprite = Circle(); i.color = c;
        i.rectTransform.sizeDelta = size;
        return i;
    }

    Text fps;
    float acc; int frames;

    void Awake()
    {
        if (FindFirstObjectByType<EventSystem>() == null) new GameObject("EventSystem", typeof(EventSystem), typeof(StandaloneInputModule));
        var cv = new GameObject("UI", typeof(Canvas), typeof(CanvasScaler), typeof(GraphicRaycaster)).GetComponent<Canvas>();
        cv.renderMode = RenderMode.ScreenSpaceOverlay;
        var sc = cv.GetComponent<CanvasScaler>();
        sc.uiScaleMode = CanvasScaler.ScaleMode.ScaleWithScreenSize; sc.referenceResolution = new Vector2(1920, 1080); sc.matchWidthOrHeight = 0.5f;

        MakeStick(cv.transform, true);
        MakeStick(cv.transform, false);

        var j = Img(cv.transform, "Salto", new Vector2(150, 150), new Color(1, 1, 1, 0.28f));
        j.rectTransform.anchorMin = j.rectTransform.anchorMax = new Vector2(1, 0.5f);
        j.rectTransform.anchoredPosition = new Vector2(-190, 20);
        j.gameObject.AddComponent<Btn>();

        var font = Resources.GetBuiltinResource<Font>("LegacyRuntime.ttf");
        fps = new GameObject("FPS", typeof(RectTransform), typeof(Text)).GetComponent<Text>();
        fps.transform.SetParent(cv.transform, false);
        fps.font = font; fps.fontSize = 30; fps.color = Color.white;
        fps.rectTransform.anchorMin = fps.rectTransform.anchorMax = new Vector2(0, 1);
        fps.rectTransform.pivot = new Vector2(0, 1);
        fps.rectTransform.anchoredPosition = new Vector2(20, -20);
        fps.rectTransform.sizeDelta = new Vector2(500, 50);
    }

    void MakeStick(Transform cv, bool left)
    {
        var area = new GameObject(left ? "AreaPies" : "AreaManos", typeof(RectTransform), typeof(Image)).GetComponent<Image>();
        area.transform.SetParent(cv, false);
        area.color = new Color(0, 0, 0, 0.001f);
        var rt = area.rectTransform;
        rt.anchorMin = left ? new Vector2(0, 0) : new Vector2(0.5f, 0);
        rt.anchorMax = left ? new Vector2(0.5f, 0.7f) : new Vector2(1, 0.7f);
        rt.offsetMin = rt.offsetMax = Vector2.zero;
        var bg = Img(rt, "Fondo", new Vector2(240, 240), new Color(1, 1, 1, 0.18f));
        var kn = Img(bg.transform, "Pomo", new Vector2(110, 110), new Color(1, 1, 1, 0.45f));
        bg.rectTransform.anchorMin = bg.rectTransform.anchorMax = new Vector2(0.5f, 0.5f);
        bg.rectTransform.anchoredPosition = new Vector2(left ? -130 : 130, -40);
        var s = area.gameObject.AddComponent<Stick>();
        s.area = rt; s.bg = bg.rectTransform; s.knob = kn.rectTransform; s.left = left; s.Init();
    }

    void Update()
    {
        acc += Time.unscaledDeltaTime; frames++;
        if (acc >= 0.5f) { fps.text = Mathf.RoundToInt(frames / acc) + " fps"; acc = 0; frames = 0; }
        // teclado para probar en el editor
        var kb = new Vector2(Input.GetAxisRaw("Horizontal"), Input.GetAxisRaw("Vertical"));
        if (kb.sqrMagnitude > 0.01f) Move = kb.normalized;
        if (Input.GetKeyDown(KeyCode.Space)) JumpPressed = true;
        if (Input.GetMouseButton(1)) Look = new Vector2(Input.GetAxis("Mouse X"), Input.GetAxis("Mouse Y")) * 3f;
    }
}
