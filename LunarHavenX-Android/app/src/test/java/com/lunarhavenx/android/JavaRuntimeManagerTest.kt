package com.lunarhavenx.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JavaRuntimeManagerTest {
    @Test fun prefersArm64OnModernArmDevices() {
        assertEquals("arm64-v8a", JavaRuntimeManager.preferredAbi(listOf("armeabi-v7a", "arm64-v8a")))
    }

    @Test fun fallsBackToArm32WhenArm64IsUnavailable() {
        assertEquals("armeabi-v7a", JavaRuntimeManager.preferredAbi(listOf("armeabi-v7a")))
    }

    @Test fun selectsJavaMajorForMinecraftReleaseFamilies() {
        assertEquals(8, JavaRuntimeManager.requiredJavaMajor("1.16.5"))
        assertEquals(16, JavaRuntimeManager.requiredJavaMajor("1.17.1"))
        assertEquals(17, JavaRuntimeManager.requiredJavaMajor("1.20.4"))
        assertEquals(21, JavaRuntimeManager.requiredJavaMajor("1.21.11"))
        assertEquals(25, JavaRuntimeManager.requiredJavaMajor("26.1"))
    }

    @Test fun manifestJavaMajorOverridesFallbackForSnapshots() {
        assertEquals(25, JavaRuntimeManager.requiredJavaMajor("26w01a", manifestMajor = 25))
    }

    @Test fun parsesLegacyAndModernJavaVersions() {
        assertEquals(8, JavaRuntimeManager.parseJavaMajor("1.8.0_402"))
        assertEquals(17, JavaRuntimeManager.parseJavaMajor("17.0.12"))
        assertEquals(25, JavaRuntimeManager.parseJavaMajor("25.0.1"))
        assertNull(JavaRuntimeManager.parseJavaMajor("unknown"))
    }
}
