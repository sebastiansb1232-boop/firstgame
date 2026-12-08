using UnityEngine;

/// <summary>Punto de entrada: crea todo el juego por codigo al iniciar (no hace falta armar la escena a mano).</summary>
public static class Bootstrap
{
    [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
    static void Start()
    {
        Application.targetFrameRate = 60;
        QualitySettings.vSyncCount = 0;
        QualitySettings.antiAliasing = 0;
        QualitySettings.shadowDistance = 110f;
        QualitySettings.shadows = ShadowQuality.All;
        QualitySettings.shadowResolution = ShadowResolution.Medium;
        QualitySettings.anisotropicFiltering = AnisotropicFiltering.ForceEnable;
        Screen.sleepTimeout = SleepTimeout.NeverSleep;

        // quitar camara/luces de escenas de prueba
        foreach (var c in Object.FindObjectsByType<Camera>(FindObjectsSortMode.None)) Object.Destroy(c.gameObject);
        foreach (var l in Object.FindObjectsByType<Light>(FindObjectsSortMode.None)) Object.Destroy(l.gameObject);

        var go = new GameObject("Juego");
        go.AddComponent<World>();
        go.AddComponent<TouchUI>();
        go.AddComponent<HeroController>();
    }
}
