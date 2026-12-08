# Texturas y recursos libres (CC0) recomendados

CC0 = dominio público: puedes usarlos en tu juego, incluso para venderlo en Play Store, sin atribución.

## 1. Texturas del paisaje (las más importantes)
Descarga la versión **1K JPG** (1024×1024, tamaño potencia de 2; en Android otros tamaños pueden fallar) y copia solo el mapa de color (*Diffuse / Color / Albedo*) en
`assets/textures/` con el nombre indicado. Usa imágenes cuadradas (1024×1024 va perfecto).

| Archivo en `assets/textures/` | Poly Haven (sugerido) | Alternativa en ambientCG |
|---|---|---|
| `grass.jpg` | https://polyhaven.com/a/aerial_grass_rock | https://ambientcg.com/list?q=grass |
| `rock.jpg`  | https://polyhaven.com/a/rock_face | https://ambientcg.com/list?q=rock |
| `snow.jpg`  | https://polyhaven.com/a/snow_02 | https://ambientcg.com/list?q=snow |
| `sand.jpg`  | https://polyhaven.com/a/coast_sand_01 | https://ambientcg.com/list?q=ground |
| `bark.jpg`  | https://polyhaven.com/a/bark_willow | https://ambientcg.com/list?q=bark |
| `leaves.jpg`| https://polyhaven.com/a/brown_mud_leaves_01 (o cualquier textura de hojas verdes) | https://ambientcg.com/list?q=leaves |

Catálogos completos: https://polyhaven.com/textures y https://ambientcg.com (todo CC0).
Si un enlace cambió, busca el mismo nombre en el sitio; cualquier textura similar sirve.

Consejos:
- En Poly Haven elige "1K" y "JPG", y descarga el archivo **diff** (color).
- Renómbralo exactamente como en la tabla (minúsculas, `.jpg`).
- Si el pasto se ve muy claro u oscuro, prueba otra textura: el shader no corrige colores.

## 2. Personaje 3D (para reemplazar el de primitivas)
- **Quaternius** – personajes low-poly animados, CC0: https://quaternius.com (packs "Ultimate Animated Character", "Universal Animation Library").
- **Kenney** – modelos CC0: https://kenney.nl/assets
- Formato recomendado: glTF/GLB, cargado con la librería `com.github.mgsx-dev.gdx-gltf:gltf`.
- (Mixamo es gratis pero **no** es CC0; revisa su licencia si lo usas.)

## 3. Cielo (opcional)
- HDRIs/cielos CC0: https://polyhaven.com/hdris (categoría "skies").

## 4. Sonidos y música (para más adelante)
- Kenney Audio (CC0): https://kenney.nl/assets/category:Audio
- Freesound, filtrando por licencia *Creative Commons 0*: https://freesound.org
- OpenGameArt, filtrando por CC0: https://opengameart.org

## Texturas incluidas en la V3 (assets/textures)
Texturas fotograficas 1024x1024 de Poly Haven (licencia CC0, sin atribucion obligatoria), copiadas desde
los espejos de github.com/zuujis-cc0: `leafy_grass` (pasto), `rock_face` (roca), `snow_01` (nieve),
`coast_sand_01` (arena), `forest_leaves_02` (hojas), `pine_bark` (corteza). Se ajusto su color y se
guardaron como JPG. Los `*_n.jpg` son mapas de normales (relieve) de pasto, roca y arena.

## Personaje humano (V4) - assets/character
Cuerpo humano, ropa, pelo y calzado de MakeHuman (CC0), con el esqueleto de 65 huesos del
Universal Animation Library de Quaternius (CC0). Ensamblado con "Dramatis" de Tonio Loewald
(github.com/tonioloewald/dramatis3d, codigo Apache-2.0, datos CC0). Convertido con `tools/glb2g3dj.py`
(dobla los dedos y reduce a 23 huesos). El tono de piel usa la escala
*Monk Skin Tone Scale* de Dr. Ellis Monk y Google (https://skintone.google), licencia CC BY 4.0.

## Hojas, agujas y pasto (V5)
`assets/textures/cards.png` lo genera `tools/make_cards.py` (dibujo procedural propio, sin licencias).

## Texturas extra (V6, Poly Haven CC0)
`bark_brown_02` (corteza), `leaves_forest_ground` (hojarasca), `mud_forest` (tierra), con color ajustado.
`water_n.png` (normales de olas) lo genera un script propio. El suelo mezcla pasto, tierra y hojarasca
con variacion a gran escala para evitar el patron repetido.

## Version Unity (carpeta unity/)
Reutiliza las mismas texturas y el mismo personaje (hero.glb y anims.glb: MakeHuman + esqueleto y clips
Idle/Walk/Jog de Quaternius, CC0). Ver unity/README.md.
