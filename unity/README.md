# Maestro de los Elementos - version Unity (etapa 1)

Etapa 1: mundo (terreno con montanas y lago, agua, arboles, pasto, cielo), personaje humano con animaciones y joysticks.
Los ataques de los elementos vienen en la etapa 2.

## Como abrirlo (en tu PC)
1. Instala **Unity Hub** y la version **Unity 6 LTS (6000.0.x)** con el modulo **Android Build Support** (incluye OpenJDK y SDK/NDK).
2. En Unity Hub: *Add project from disk* y elige esta carpeta `unity/`. La primera vez tarda varios minutos en importar.
3. Menu **Maestro > 1 - Preparar proyecto** (crea la escena y los ajustes para Android).
4. Abre `Assets/Main.unity` y pulsa **Play**. En el editor: WASD = mover, espacio = saltar, clic derecho + raton = camara.
5. Para el APK: **Maestro > 2 - Construir APK**. Sale en `Build/MaestroElementos.apk`; pasalo a la tablet.

## Si algo falla
- Errores rojos en la consola al abrir: copialos y mandamelos.
- Si el personaje mira hacia atras o no se anima, dime y lo ajusto (depende de como importe el glTF).
- El personaje usa el paquete `com.unity.cloud.gltfast` (se instala solo desde Packages/manifest.json).

Creditos de texturas y modelos: ver `../ASSETS_CC0.md`.
