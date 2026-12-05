package com.lunarhavenx.android

import org.libsdl.app.SDLActivity

/** SDL3 Android host. SDLActivity resolves SDL_main from the final library. */
class LunarHavenXSdlActivity : SDLActivity() {
    override fun getLibraries(): Array<String> = arrayOf("SDL3", "lunarhavenx_engine")
    override fun getArguments(): Array<String> = arrayOf("--lunarhavenx-sdl-host")
}
