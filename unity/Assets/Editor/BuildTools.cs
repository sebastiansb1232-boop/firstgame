using System.IO;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.SceneManagement;
using UnityEngine;
using UnityEngine.Rendering;

/// <summary>Menu Maestro: prepara el proyecto para Android y construye el APK.</summary>
public static class BuildTools
{
    static readonly string[] Shaders = {
        "Standard", "Skybox/Procedural", "Maestro/Water", "Maestro/Foliage", "Transparent/Diffuse", "Transparent/Cutout/VertexLit",
        "Nature/Terrain/Standard", "Nature/Terrain/Diffuse",
        "Hidden/TerrainEngine/Splatmap/Standard-Base", "Hidden/TerrainEngine/Splatmap/Standard-AddPass",
        "Hidden/TerrainEngine/Details/BillboardWavingDoublePass", "Hidden/TerrainEngine/Details/Vertexlit", "Hidden/TerrainEngine/Details/WavingDoublePass",
        "Hidden/TerrainEngine/BillboardTree", "Hidden/TerrainEngine/CameraFacingBillboardTree", "Hidden/TerrainEngine/BillboardTree",
        "Hidden/Internal-DepthNormalsTexture", "Sprites/Default", "UI/Default"
    };

    [MenuItem("Maestro/1 - Preparar proyecto")]
    public static void Prepare()
    {
        // Shaders que se crean en tiempo de ejecucion: hay que incluirlos siempre en el APK
        var gs = AssetDatabase.LoadAssetAtPath<GraphicsSettings>("ProjectSettings/GraphicsSettings.asset");
        var so = new SerializedObject(gs);
        var arr = so.FindProperty("m_AlwaysIncludedShaders");
        foreach (var name in Shaders)
        {
            var sh = Shader.Find(name);
            if (sh == null) { Debug.LogWarning("Shader no encontrado (se ignora): " + name); continue; }
            bool have = false;
            for (int i = 0; i < arr.arraySize; i++) if (arr.GetArrayElementAtIndex(i).objectReferenceValue == sh) have = true;
            if (have) continue;
            arr.InsertArrayElementAtIndex(arr.arraySize);
            arr.GetArrayElementAtIndex(arr.arraySize - 1).objectReferenceValue = sh;
        }
        so.ApplyModifiedProperties();

        PlayerSettings.companyName = "Elementos";
        PlayerSettings.productName = "Maestro de los Elementos";
        PlayerSettings.SetApplicationIdentifier(NamedBuildTarget.Android, "com.elementos.juego.unity");
        PlayerSettings.Android.minSdkVersion = AndroidSdkVersions.AndroidApiLevel24;
        PlayerSettings.SetScriptingBackend(NamedBuildTarget.Android, ScriptingImplementation.IL2CPP);
        PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
        PlayerSettings.defaultInterfaceOrientation = UIOrientation.AutoRotation;
        PlayerSettings.allowedAutorotateToPortrait = false;
        PlayerSettings.allowedAutorotateToPortraitUpsideDown = false;
        PlayerSettings.SetUseDefaultGraphicsAPIs(BuildTarget.Android, false);
        PlayerSettings.SetGraphicsAPIs(BuildTarget.Android, new[] { GraphicsDeviceType.OpenGLES3 });
        PlayerSettings.colorSpace = ColorSpace.Linear;

        var scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
        EditorSceneManager.SaveScene(scene, "Assets/Main.unity");
        EditorBuildSettings.scenes = new[] { new EditorBuildSettingsScene("Assets/Main.unity", true) };
        AssetDatabase.SaveAssets();
        Debug.Log("Proyecto preparado. Ahora pulsa Play para probar o Maestro > 2 - Construir APK.");
    }

    [MenuItem("Maestro/2 - Construir APK")]
    public static void BuildApk()
    {
        Prepare();
        Directory.CreateDirectory("Build");
        var opts = new BuildPlayerOptions
        {
            scenes = new[] { "Assets/Main.unity" },
            locationPathName = "Build/MaestroElementos.apk",
            target = BuildTarget.Android,
            options = BuildOptions.None
        };
        var report = BuildPipeline.BuildPlayer(opts);
        Debug.Log("APK: " + report.summary.result + "  ->  " + Path.GetFullPath("Build/MaestroElementos.apk"));
    }
}
