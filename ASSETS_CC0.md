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
