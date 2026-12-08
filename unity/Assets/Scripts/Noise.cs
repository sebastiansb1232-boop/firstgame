using UnityEngine;

public static class Noise
{
    /// <summary>Ruido fractal 0..1 (suma de octavas de Perlin).</summary>
    public static float Fbm(float x, float z, int oct)
    {
        float a = 0.5f, f = 1f, s = 0f, n = 0f;
        for (int i = 0; i < oct; i++)
        {
            s += a * Mathf.PerlinNoise(x * f + 31.7f * i, z * f - 17.3f * i);
            n += a; a *= 0.5f; f *= 2f;
        }
        return s / n;
    }
}
