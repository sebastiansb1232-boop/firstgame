# Maestro de los Elementos (Android · libGDX · Kotlin)

Juego 3D para un jugador: controlas a un personaje que domina **fuego, aire, tierra y agua** en un valle
con montañas nevadas, bosque y un lago. Los poderes se lanzan combinando los **pies** (joystick izquierdo)
con las **manos** (joystick derecho).

## Por qué libGDX
- Es un proyecto Gradle normal: **se abre directamente en Android Studio** y se ejecuta con el botón ▶.
- Todo el código está en Kotlin (no hace falta otro editor como Unity).
- Tiene 3D, shaders y partículas, es liviano y funciona en teléfonos modestos (OpenGL ES 2.0).
- Incluye un lanzador de PC para probar sin emulador.

## Cómo abrirlo y ejecutarlo
1. Abre Android Studio → **File › Open** → elige la carpeta `ElementosGame` (la que tiene `settings.gradle.kts`).
2. Espera a que termine el *Gradle Sync* (la primera vez descarga libGDX y Gradle; necesita internet).
   - Si te pide instalar el **Android SDK 35** o actualizar el plugin, acepta.
   - JDK: usa el que trae Android Studio (17 o 21).
3. Arriba elige la configuración **android** y tu teléfono (con *Depuración USB*) o un emulador, y pulsa ▶.
4. (Opcional, PC) En la terminal de Android Studio: `gradlew lwjgl3:run` (Windows: `.\gradlew.bat lwjgl3:run`).

## Controles
| Acción | Táctil | Teclado (PC) |
|---|---|---|
| Caminar (PIES) | Joystick izquierdo | W A S D |
| Apuntar / cargar (MANOS) | Joystick derecho (mantén para cargar) | Flechas |
| Lanzar ataque | **Soltar** el joystick derecho | Soltar las flechas |
| Elegir elemento | Botones arriba a la derecha | 1 2 3 4 |
| Girar cámara | Arrastrar en cualquier otra parte | Q / E |

Mientras las MANOS hacen el gesto, el personaje planta los pies y el joystick izquierdo pasa a ser la **postura**.
El ataque depende de la postura al soltar:

| PIES + MANOS | Fuego | Aire | Tierra | Agua |
|---|---|---|---|---|
| Pies quietos | Bola de fuego | Cuchilla de viento | Roca lanzada (patada) | Esfera de agua |
| Pie adelante | Llamarada (chorro) | Tornado | Muro de picos | Ola |
| Pie atrás | Anillo de fuego | Onda expansiva | Terremoto | Géiser |
| Pie al costado | Impulso ígneo | Ráfaga | Deslizamiento | Corriente |

Mientras más tiempo mantienes las MANOS, más potente sale el ataque (el arco alrededor del joystick muestra la carga).
Rompe los cristales morados para sumar puntos.

## Estructura
```
core/      → todo el juego (común)
  ElementosGame.kt  bucle principal, cámara y lógica de combos
  Terrain.kt        terreno procedural + shader (pasto/roca/nieve/arena por altura y pendiente)
  Water.kt          lago: olas, reflejo del cielo, brillo del sol, espuma
  Sky.kt            cielo con sol y nubes
  Props.kt          bosque (pinos y árboles frondosos) y rocas
  Hero.kt           personaje articulado (hombro/codo, cadera/rodilla) y animaciones
  Combat.kt         los 16 ataques (proyectiles, llamarada, tornado, picos, ola, anillos, impulsos)
  Fx.kt/Particles.kt partículas de cada elemento
  Controls.kt/Hud.kt joysticks, botones e interfaz
android/   → lanzador Android
lwjgl3/    → lanzador de PC
assets/textures/ → aquí van las texturas realistas (ver ASSETS_CC0.md)
```

## Texturas realistas
El juego funciona sin descargar nada: si falta una textura, la genera por código. Para el aspecto fotorrealista
copia texturas CC0 a `assets/textures/` con estos nombres exactos:
`grass.jpg`, `rock.jpg`, `snow.jpg`, `sand.jpg`, `bark.jpg`, `leaves.jpg`. Se detectan solas. Detalles en **ASSETS_CC0.md**.

## Próximos pasos sugeridos
- Cambiar el personaje de primitivas por un modelo animado (glTF con la librería `gdx-gltf`).
- Enemigos con IA, vida del jugador, sonidos y música, menú principal.
- Sombras dinámicas y normal maps en el terreno.
