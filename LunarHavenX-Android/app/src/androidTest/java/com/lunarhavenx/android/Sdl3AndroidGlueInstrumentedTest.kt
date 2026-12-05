package com.lunarhavenx.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Sdl3AndroidGlueInstrumentedTest {
    @Test
    fun officialSdlActivityClassIsPackagedWithoutStartingTheEngine() {
        val loader = InstrumentationRegistry.getInstrumentation().targetContext.classLoader
        val activityClass = Class.forName("org.libsdl.app.SDLActivity", false, loader)
        assertNotNull(activityClass)
    }
}
