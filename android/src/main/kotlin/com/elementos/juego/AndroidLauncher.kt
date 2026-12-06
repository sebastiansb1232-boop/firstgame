package com.elementos.juego

import android.os.Bundle
import android.view.SurfaceView
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.badlogic.gdx.backends.android.AndroidGraphics

class AndroidLauncher : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Resolucion de render adaptable: en tablets de pantalla muy grande se dibuja a menor resolucion y el
        // sistema la escala. La calidad (ver Quality) baja o sube sola segun los fps.
        Quality.platform = object : PlatformHooks {
            override fun setRenderHeight(h: Int) {
                runOnUiThread {
                    try {
                        val dm = resources.displayMetrics
                        val real = minOf(dm.widthPixels, dm.heightPixels)
                        val view = (graphics as AndroidGraphics).view as SurfaceView
                        if (h >= real) view.holder.setFixedSize(0, 0)
                        else {
                            val aspect = maxOf(dm.widthPixels, dm.heightPixels).toFloat() / real
                            val w = (h * aspect).toInt()
                            if (dm.widthPixels >= dm.heightPixels) view.holder.setFixedSize(w, h) else view.holder.setFixedSize(h, w)
                        }
                    } catch (e: Throwable) { }
                }
            }
        }
        val config = AndroidApplicationConfiguration().apply {
            useImmersiveMode = true
            useAccelerometer = false
            useCompass = false
            depth = 24
            numSamples = 0
        }
        initialize(ElementosGame(), config)
    }
}
