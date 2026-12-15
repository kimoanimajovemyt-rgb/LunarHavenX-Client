package com.lunarhavenx.android

import android.content.pm.ActivityInfo
import org.libsdl.app.SDLActivity

/** SDL3 Android host. SDLActivity resolves SDL_main from the final library. */
class LunarHavenXSdlActivity : SDLActivity() {
    override fun getLibraries(): Array<String> = arrayOf("SDL3", "lunarhavenx_engine")
    override fun getArguments(): Array<String> = arrayOf("--lunarhavenx-sdl-host")

    /**
     * O SDL pede uma orientação nova sempre que cria uma janela (inclusive retrato, conforme a
     * proporção da janela ou o hint). O LunarHavenX só funciona deitado, então a decisão do SDL é ignorada.
     */
    override fun setOrientationBis(w: Int, h: Int, resizable: Boolean, hint: String?) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }
}
