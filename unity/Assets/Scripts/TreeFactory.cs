using System.Collections.Generic;
using UnityEngine;

/// <summary>Crea arboles (pino y frondoso) como una malla con tronco + cuadros de hojas/agujas, para el sistema de arboles del terreno.</summary>
public static class TreeFactory
{
    static Material bark, leaf, needle;

    static void Mats()
    {
        if (bark != null) return;
        var std = Shader.Find("Standard");
        bark = new Material(std); bark.mainTexture = Resources.Load<Texture2D>("Textures/bark"); bark.SetFloat("_Glossiness", 0.04f);
        bark.mainTextureScale = new Vector2(2f, 3f);
        var fol = Shader.Find("Maestro/Foliage");
        leaf = new Material(fol); leaf.mainTexture = Resources.Load<Texture2D>("Textures/leafcard"); leaf.SetColor("_Tint", new Color(0.95f, 1f, 0.9f));
        needle = new Material(fol); needle.mainTexture = Resources.Load<Texture2D>("Textures/pinecard"); needle.SetColor("_Tint", new Color(0.9f, 1f, 0.9f));
    }

    class B
    {
        public List<Vector3> v = new List<Vector3>(), n = new List<Vector3>();
        public List<Vector2> uv = new List<Vector2>();
        public List<int> trunk = new List<int>(), cards = new List<int>();
    }

    static void Tube(B b, float y0, float y1, float r0, float r1, int segs, int rows, float bend)
    {
        int start = b.v.Count;
        for (int row = 0; row <= rows; row++)
        {
            float t = row / (float)rows, y = Mathf.Lerp(y0, y1, t), r = Mathf.Lerp(r0, r1, t);
            for (int s = 0; s <= segs; s++)
            {
                float a = s / (float)segs * Mathf.PI * 2f;
                float c = Mathf.Cos(a), sn = Mathf.Sin(a);
                b.v.Add(new Vector3(c * r + bend * t * t, y, sn * r));
                b.n.Add(new Vector3(c, 0.15f, sn).normalized);
                b.uv.Add(new Vector2(s / (float)segs, y * 0.3f));
            }
        }
        for (int row = 0; row < rows; row++)
            for (int s = 0; s < segs; s++)
            {
                int a = start + row * (segs + 1) + s, c = a + segs + 1;
                b.trunk.Add(a); b.trunk.Add(a + 1); b.trunk.Add(c);
                b.trunk.Add(a + 1); b.trunk.Add(c + 1); b.trunk.Add(c);
            }
    }

    static void Card(B b, Vector3 o, Vector3 u, Vector3 v, Vector3 nrm)
    {
        int i = b.v.Count;
        b.v.Add(o - u * 0.5f); b.v.Add(o + u * 0.5f); b.v.Add(o - u * 0.5f + v); b.v.Add(o + u * 0.5f + v);
        for (int k = 0; k < 4; k++) b.n.Add(nrm);
        b.uv.Add(new Vector2(0, 0)); b.uv.Add(new Vector2(1, 0)); b.uv.Add(new Vector2(0, 1)); b.uv.Add(new Vector2(1, 1));
        b.cards.Add(i); b.cards.Add(i + 1); b.cards.Add(i + 2);
        b.cards.Add(i + 1); b.cards.Add(i + 3); b.cards.Add(i + 2);
    }

    public static GameObject Make(bool pine)
    {
        Mats();
        var rnd = new System.Random(pine ? 7 : 3);
        float F() => (float)rnd.NextDouble();
        var b = new B();
        if (pine)
        {
            Tube(b, -0.3f, 5.2f, 0.30f, 0.09f, 8, 3, 0f);
            for (int k = 0; k < 7; k++)
            {
                float yb = 1.3f + k * 0.95f;
                float rr = 2.7f * (1f - k * 0.125f);
                int m = k == 6 ? 4 : 8;
                for (int j = 0; j < m; j++)
                {
                    float a = (j + F() * 0.6f) * Mathf.PI * 2f / m + k * 0.7f;
                    float ca = Mathf.Cos(a), sa = Mathf.Sin(a);
                    float len = rr * (0.85f + 0.3f * F());
                    Vector3 u = new Vector3(-sa, 0f, ca) * (len * 0.8f);
                    Vector3 v = new Vector3(ca * len, -0.55f - 0.2f * F(), sa * len);
                    Card(b, new Vector3(ca * 0.3f, yb + 0.15f, sa * 0.3f), u, v, new Vector3(ca * 0.5f, 0.85f, sa * 0.5f).normalized);
                }
            }
        }
        else
        {
            Tube(b, -0.3f, 3.8f, 0.42f, 0.19f, 8, 3, 0.2f);
            Vector3 c0 = new Vector3(0.2f, 4.4f, 0f);
            for (int i = 0; i < 40; i++)
            {
                Vector3 d = new Vector3(F() * 2f - 1f, (F() * 2f - 1f) * 0.6f, F() * 2f - 1f).normalized;
                Vector3 p = c0 + d * (2.7f * (0.5f + 0.5f * F()));
                Vector3 vv = new Vector3(F() * 2f - 1f, F() * 1.2f - 0.3f, F() * 2f - 1f).normalized;
                float s = 2.3f * (0.8f + 0.5f * F());
                Vector3 uu = Vector3.Cross(Vector3.up, vv).normalized * s;
                Card(b, p - vv * s * 0.4f, uu, vv * s, (d * 0.7f + Vector3.up * 0.5f).normalized);
            }
        }
        var mesh = new Mesh { name = pine ? "Pino" : "Frondoso" };
        mesh.SetVertices(b.v); mesh.SetNormals(b.n); mesh.SetUVs(0, b.uv);
        mesh.subMeshCount = 2;
        mesh.SetTriangles(b.trunk, 0); mesh.SetTriangles(b.cards, 1);
        mesh.RecalculateBounds();

        var go = new GameObject(pine ? "ArbolPino" : "ArbolFrondoso");
        go.transform.position = new Vector3(0f, -3000f, 0f);
        go.AddComponent<MeshFilter>().sharedMesh = mesh;
        go.AddComponent<MeshRenderer>().sharedMaterials = new[] { bark, pine ? needle : leaf };
        var cap = go.AddComponent<CapsuleCollider>();
        cap.radius = 0.35f; cap.height = 5f; cap.center = new Vector3(0f, 2.5f, 0f);
        Object.DontDestroyOnLoad(go);
        return go;
    }
}
