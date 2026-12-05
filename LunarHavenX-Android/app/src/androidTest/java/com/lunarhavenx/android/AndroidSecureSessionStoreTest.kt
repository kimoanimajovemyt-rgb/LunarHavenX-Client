package com.lunarhavenx.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidSecureSessionStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store by lazy { AndroidSecureSessionStore(context) }

    @Before
    fun clearPreviousSession() {
        store.clear()
    }

    @After
    fun removeTestSession() {
        store.clear()
    }

    @Test
    fun encryptsAndRestoresSessionPayload() {
        val payload = """{"provider":"microsoft","access_token":"test-token-not-real"}"""
            .toByteArray(Charsets.UTF_8)

        assertArrayEquals(payload, run {
            store.save(payload)
            store.read()!!
        })
        val encryptedFile = java.io.File(context.noBackupFilesDir, "lhx-auth/session-v1.bin")
        assertTrueFileExists(encryptedFile)
        val storedBytes = encryptedFile.readBytes()
        assertFalse(storedBytes.toString(Charsets.ISO_8859_1).contains("test-token-not-real"))
    }

    @Test
    fun clearRemovesStoredSession() {
        store.save("test-session".toByteArray())
        assertNotNull(store.read())
        store.clear()
        assertNull(store.read())
    }

    private fun assertTrueFileExists(file: java.io.File) {
        org.junit.Assert.assertTrue(file.isFile)
    }
}
