using System.IO;
using UnityEditor;
using UnityEngine;

/// <summary>Ajusta solas las texturas de Resources/Textures: mapas de normales, transparencia y compresion ASTC para Android.</summary>
public class TexturePost : AssetPostprocessor
{
    void OnPreprocessTexture()
    {
        if (!assetPath.Contains("/Resources/Textures/")) return;
        var ti = (TextureImporter)assetImporter;
        string n = Path.GetFileNameWithoutExtension(assetPath);
        bool water = n == "water_n";
        if (n.EndsWith("_n") && !water) ti.textureType = TextureImporterType.NormalMap;
        if (water) ti.sRGBTexture = false;
        ti.mipmapEnabled = true;
        ti.anisoLevel = 8;
        ti.maxTextureSize = 1024;
        if (n == "leafcard" || n == "pinecard" || n == "tuft") { ti.alphaIsTransparency = true; ti.wrapMode = TextureWrapMode.Clamp; }
        var ps = new TextureImporterPlatformSettings { name = "Android", overridden = true, maxTextureSize = 1024, format = TextureImporterFormat.ASTC_6x6 };
        ti.SetPlatformTextureSettings(ps);
    }
}
