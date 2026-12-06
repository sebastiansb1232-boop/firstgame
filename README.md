# Maestro de los Elementos (Android · libGDX · Kotlin)

Juego 3D para un jugador: controlas a un personaje que domina **fuego, aire, tierra y agua** en un mundo
abierto que se **genera infinito conforme avanzas**: llanuras, bosques, lagos y cordilleras nevadas.

## Novedades de la versión 2
- **Mundo infinito por chunks** (64 m, 3 niveles de detalle, vista de ~700 m) con montañas, lagos naturales,
  bosques densos, rocas y sombras de montañas y árboles.
- **Física**: gravedad, salto, nado en lagos, resbalar en pendientes empinadas, rocas y troncos como cuerpos rígidos
  que ruedan, rebotan, flotan o se hunden.
- **Personaje con cinemática inversa**: los pies se plantan en el terreno, las manos alcanzan sus puntos de ataque,
  16 animaciones de ataque con anticipación, golpe y seguimiento, y una **capa de tela simulada**.
- **Elementos más reales**: luz dinámica del fuego, partículas con llamas, chispas, humo, polvo, espuma y vapor, olas en el lago.
- **Los elementos alteran el mapa de forma permanente**:
  - Fuego: quema el suelo y los árboles (el incendio se propaga), el agua lo apaga y levanta vapor.
  - Tierra: cráteres, muros de picos que levantan el terreno, grietas del terremoto, árboles desarraigados.
  - Agua: empapa el suelo (oscuro, brilla), erosiona cauces, géiseres, ondas en el lago.
  - Aire: tornado que levanta rocas y escombros, ráfagas que mecen el bosque, cuchilla que corta árboles.

## Cómo abrirlo y ejecutarlo
1. Android Studio → **File › Open** → carpeta del proyecto (la que tiene `settings.gradle.kts`).
2. Espera el *Gradle Sync* (la primera vez descarga libGDX; necesita internet). Acepta instalar el **Android SDK 36** si lo pide.
3. Elige la configuración **android** y tu teléfono/tablet o emulador, y pulsa ▶.
4. (PC, opcional) `gradlew lwjgl3:run` (Windows: `.\gradlew.bat lwjgl3:run`).

También hay un APK de prueba en la pestaña **Releases** del repositorio (se recompila con cada cambio).

## Controles
| Acción | Táctil | Teclado (PC) |
|---|---|---|
| Caminar (PIES) | Joystick izquierdo | W A S D |
| Apuntar / cargar (MANOS) | Joystick derecho (mantén para cargar) | Flechas |
| Lanzar ataque | **Soltar** el joystick derecho | Soltar las flechas |
| Saltar | Botón SALTO | Espacio |
| Elegir elemento | Botones arriba a la derecha | 1 2 3 4 |
| Girar cámara | Arrastrar en cualquier otra parte | Q / E |

Mientras las MANOS hacen el gesto, el personaje planta los pies y el joystick izquierdo pasa a ser la **postura**:

| PIES + MANOS | Fuego | Aire | Tierra | Agua |
|---|---|---|---|---|
| Pies quietos | Bola de fuego | Cuchilla de viento | Roca lanzada | Esfera de agua |
| Pie adelante | Llamarada | Tornado | Muro de picos | Ola |
| Pie atrás | Anillo de fuego | Onda expansiva | Terremoto | Géiser |
| Pie al costado | Impulso ígneo | Ráfaga | Deslizamiento | Corriente |

Rompe los cristales morados para sumar puntos; reaparecen cerca de ti mientras exploras.

## Estructura
```
core/      → todo el juego (común)
  ElementosGame.kt  bucle principal, cámara, combos
  WorldGen.kt       generador infinito (altura, lagos, montañas, bosque)
  Terrain.kt        chunks, LOD, sombras, agua, árboles, deformación del terreno
  TreeMesher.kt     pinos, árboles frondosos y troncos quemados como malla
  Physics.kt        cuerpos rígidos (rocas, troncos)
  Hero.kt / Cloth.kt personaje con IK, controlador físico y capa
  Combat.kt         los 16 ataques y su efecto en el mapa
  World.kt          fuego, árboles ardiendo, dianas, ondas del agua
  Fx.kt/Particles.kt partículas · Lighting.kt luz y niebla · Sky.kt cielo
  Controls.kt/Hud.kt joysticks e interfaz
android/   → lanzador Android        lwjgl3/ → lanzador de PC
assets/textures/ → texturas realistas opcionales (ver ASSETS_CC0.md)
```

## Texturas realistas
Funciona sin descargar nada (genera texturas por código). Para más realismo copia texturas CC0 **cuadradas de
potencia de 2 (1024×1024)** a `assets/textures/` con estos nombres: `grass.jpg`, `rock.jpg`, `snow.jpg`, `sand.jpg`,
`bark.jpg`, `leaves.jpg`. Detalles en **ASSETS_CC0.md**.

## Ideas para seguir
- Modelo del personaje animado con huesos (glTF + `gdx-gltf`), enemigos con IA, vida, sonido y música.
- Generar el terreno en un hilo aparte para evitar tirones en teléfonos lentos.
