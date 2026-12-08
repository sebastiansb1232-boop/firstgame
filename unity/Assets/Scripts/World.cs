using UnityEngine;

/// <summary>Mundo: terreno con montañas y lago, agua, arboles, pasto, cielo y luz.</summary>
public class World : MonoBehaviour
{
    public const float Size = 1400f;
    public const float Height = 380f;
    public const float WaterY = 6f;
    const int Res = 513;
    static readonly Vector2 LakeC = new Vector2(150f, 210f);

    public static Terrain Ground;

    public static float Base(float x, float z)
    {
        float r = Mathf.Sqrt(x * x + z * z);
        float mount = Mathf.SmoothStep(0f, 1f, (r - 260f) / 380f);
        float n = Noise.Fbm(x * 0.0035f + 100f, z * 0.0035f + 100f, 5);
        float ridge = 1f - Mathf.Abs(Noise.Fbm(x * 0.004f + 7f, z * 0.004f + 9f, 4) * 2f - 1f);
        float hills = Noise.Fbm(x * 0.012f, z * 0.012f, 4) * 14f;
        float h = 9f + hills * (1f - mount * 0.5f) + mount * (35f + ridge * ridge * 150f + n * 30f);
        float edge = Mathf.SmoothStep(0f, 1f, (Mathf.Max(Mathf.Abs(x), Mathf.Abs(z)) - 540f) / 150f);
        h += edge * 110f;
        float d = Vector2.Distance(new Vector2(x, z), LakeC);
        float lake = 1f - Mathf.SmoothStep(0f, 1f, (d - 70f) / 70f);
        float floor = WaterY - 5f * Mathf.Clamp01(1f - d / 90f) - 0.4f;
        return Mathf.Lerp(h, floor, lake);
    }

    void Awake()
    {
        BuildLight();
        BuildTerrain();
        BuildWater();
    }

    void BuildLight()
    {
        var lg = new GameObject("Sol").AddComponent<Light>();
        lg.type = LightType.Directional;
        lg.color = new Color(1f, 0.94f, 0.80f);
        lg.intensity = 1.25f;
        lg.shadows = LightShadows.Soft;
        lg.shadowStrength = 0.85f;
        lg.transform.rotation = Quaternion.Euler(48f, -38f, 0f);
        RenderSettings.sun = lg;

        var sky = Shader.Find("Skybox/Procedural");
        if (sky != null)
        {
            var m = new Material(sky);
            m.SetFloat("_SunSize", 0.04f);
            m.SetFloat("_AtmosphereThickness", 1.05f);
            m.SetColor("_SkyTint", new Color(0.5f, 0.6f, 0.8f));
            RenderSettings.skybox = m;
        }
        RenderSettings.ambientMode = UnityEngine.Rendering.AmbientMode.Trilight;
        RenderSettings.ambientSkyColor = new Color(0.50f, 0.60f, 0.78f);
        RenderSettings.ambientEquatorColor = new Color(0.42f, 0.46f, 0.42f);
        RenderSettings.ambientGroundColor = new Color(0.22f, 0.20f, 0.15f);
        RenderSettings.fog = true;
        RenderSettings.fogMode = FogMode.ExponentialSquared;
        RenderSettings.fogDensity = 0.0011f;
        RenderSettings.fogColor = new Color(0.72f, 0.80f, 0.90f);
        DynamicGI.UpdateEnvironment();
    }

    void BuildTerrain()
    {
        var td = new TerrainData();
        td.heightmapResolution = Res;
        td.size = new Vector3(Size, Height, Size);
        var hm = new float[Res, Res];
        for (int y = 0; y < Res; y++)
            for (int x = 0; x < Res; x++)
            {
                float wx = (x / (Res - 1f) - 0.5f) * Size, wz = (y / (Res - 1f) - 0.5f) * Size;
                hm[y, x] = Mathf.Clamp01(Base(wx, wz) / Height);
            }
        td.SetHeights(0, 0, hm);

        td.terrainLayers = new[]
        {
            Layer("grass", "grass_n", 7f), Layer("rock", "rock_n", 11f), Layer("snow", null, 9f), Layer("sand", null, 7f)
        };
        PaintSplat(td);
        PlantGrass(td);
        PlantTrees(td);

        var go = Terrain.CreateTerrainGameObject(td);
        go.name = "Terreno";
        go.transform.position = new Vector3(-Size / 2f, 0f, -Size / 2f);
        var t = go.GetComponent<Terrain>();
        t.heightmapPixelError = 6f;
        t.basemapDistance = 220f;
        t.drawInstanced = true;
        t.treeDistance = 420f;
        t.treeBillboardDistance = 420f;
        t.detailObjectDistance = 75f;
        t.detailObjectDensity = 1f;
        t.shadowCastingMode = UnityEngine.Rendering.ShadowCastingMode.On;
        Ground = t;
    }

    static TerrainLayer Layer(string diff, string nor, float tile)
    {
        var l = new TerrainLayer();
        l.diffuseTexture = Resources.Load<Texture2D>("Textures/" + diff);
        if (nor != null) { l.normalMapTexture = Resources.Load<Texture2D>("Textures/" + nor); l.normalScale = 1f; }
        l.tileSize = new Vector2(tile, tile);
        l.smoothness = 0.1f;
        return l;
    }

    void PaintSplat(TerrainData td)
    {
        const int R = 512;
        td.alphamapResolution = R;
        var a = new float[R, R, 4];
        for (int y = 0; y < R; y++)
            for (int x = 0; x < R; x++)
            {
                float u = x / (R - 1f), v = y / (R - 1f);
                float h = td.GetInterpolatedHeight(u, v);
                float s = td.GetSteepness(u, v);
                float wx = (u - 0.5f) * Size, wz = (v - 0.5f) * Size;
                float mix = Noise.Fbm(wx * 0.02f, wz * 0.02f, 3);
                float rock = Mathf.Clamp01((s - 28f) / 10f) + Mathf.SmoothStep(0f, 1f, (h - 95f - mix * 20f) / 35f) * 0.6f;
                float snow = Mathf.SmoothStep(0f, 1f, (h - 150f - mix * 25f) / 25f) * (1f - Mathf.Clamp01((s - 38f) / 14f));
                float sand = 1f - Mathf.SmoothStep(0f, 1f, (h - (WaterY + 0.3f) - mix * 0.8f) / 1.6f);
                float grass = 1f;
                rock = Mathf.Clamp01(rock); snow = Mathf.Clamp01(snow); sand = Mathf.Clamp01(sand);
                float w0 = grass * (1f - rock) * (1f - snow) * (1f - sand);
                float w1 = rock * (1f - snow);
                float w2 = snow;
                float w3 = sand * (1f - rock) * (1f - snow);
                float sum = w0 + w1 + w2 + w3 + 1e-5f;
                a[y, x, 0] = w0 / sum; a[y, x, 1] = w1 / sum; a[y, x, 2] = w2 / sum; a[y, x, 3] = w3 / sum;
            }
        td.SetAlphamaps(0, 0, a);
    }

    void PlantGrass(TerrainData td)
    {
        var tex = Resources.Load<Texture2D>("Textures/tuft");
        var dp = new DetailPrototype
        {
            prototypeTexture = tex,
            renderMode = DetailRenderMode.GrassBillboard,
            usePrototypeMesh = false,
            minWidth = 1.0f, maxWidth = 1.7f, minHeight = 0.55f, maxHeight = 0.95f,
            noiseSpread = 0.35f,
            healthyColor = new Color(0.62f, 0.85f, 0.45f),
            dryColor = new Color(0.72f, 0.72f, 0.40f)
        };
        td.detailPrototypes = new[] { dp };
        const int D = 512;
        td.SetDetailResolution(D, 16);
        var d = new int[D, D];
        for (int y = 0; y < D; y++)
            for (int x = 0; x < D; x++)
            {
                float u = x / (D - 1f), v = y / (D - 1f);
                float h = td.GetInterpolatedHeight(u, v);
                if (h < WaterY + 1.6f || h > 110f) continue;
                if (td.GetSteepness(u, v) > 32f) continue;
                float wx = (u - 0.5f) * Size, wz = (v - 0.5f) * Size;
                float m = Noise.Fbm(wx * 0.03f + 5f, wz * 0.03f + 5f, 3);
                d[y, x] = m > 0.34f ? Mathf.RoundToInt(Mathf.Lerp(3f, 9f, m)) : 1;
            }
        td.SetDetailLayer(0, 0, 0, d);
    }

    void PlantTrees(TerrainData td)
    {
        var broad = TreeFactory.Make(false);
        var pine = TreeFactory.Make(true);
        td.treePrototypes = new[] { new TreePrototype { prefab = broad }, new TreePrototype { prefab = pine } };
        var rng = new System.Random(12345);
        var list = new System.Collections.Generic.List<TreeInstance>();
        for (int i = 0; i < 70000 && list.Count < 7000; i++)
        {
            float u = 0.02f + (float)rng.NextDouble() * 0.96f, v = 0.02f + (float)rng.NextDouble() * 0.96f;
            float wx = (u - 0.5f) * Size, wz = (v - 0.5f) * Size;
            if (wx * wx + wz * wz < 14f * 14f) continue;
            float h = td.GetInterpolatedHeight(u, v);
            if (h < WaterY + 1.4f || h > 100f) continue;
            if (td.GetSteepness(u, v) > 28f) continue;
            float f = Noise.Fbm(wx * 0.006f + 50f, wz * 0.006f + 50f, 4);
            float p = 0.06f + 0.9f * Mathf.SmoothStep(0.42f, 0.62f, f);
            if ((float)rng.NextDouble() > p) continue;
            bool isPine = h > 45f || rng.NextDouble() < 0.4;
            float s = 0.8f + (float)rng.NextDouble() * 0.7f;
            list.Add(new TreeInstance
            {
                prototypeIndex = isPine ? 1 : 0,
                position = new Vector3(u, h / Height, v),
                widthScale = s, heightScale = s * (0.9f + (float)rng.NextDouble() * 0.3f),
                rotation = (float)rng.NextDouble() * 6.283f,
                color = Color.white, lightmapColor = Color.white
            });
        }
        td.SetTreeInstances(list.ToArray(), true);
    }

    void BuildWater()
    {
        var w = GameObject.CreatePrimitive(PrimitiveType.Plane);
        w.name = "Agua";
        Destroy(w.GetComponent<Collider>());
        w.transform.position = new Vector3(0f, WaterY, 0f);
        w.transform.localScale = new Vector3(Size / 10f, 1f, Size / 10f);
        var sh = Shader.Find("Maestro/Water");
        var m = new Material(sh != null ? sh : Shader.Find("Standard"));
        m.SetTexture("_Normal", Resources.Load<Texture2D>("Textures/water_n"));
        w.GetComponent<Renderer>().sharedMaterial = m;
        w.GetComponent<Renderer>().shadowCastingMode = UnityEngine.Rendering.ShadowCastingMode.Off;
    }
}
