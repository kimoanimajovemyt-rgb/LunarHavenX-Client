package com.lunarhavenx.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MinecraftSessionRepositoryTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store by lazy { AndroidSecureSessionStore(context) }
    private val repository by lazy { MinecraftSessionRepository(context) }

    @Before
    fun clearVault() {
        store.clear()
    }

    @After
    fun cleanupVault() {
        store.clear()
    }

    @Test
    fun readsOnlyNonSecretProfileSummary() {
        store.save(validPayload().toByteArray(Charsets.UTF_8))

        val summary = repository.readSummary(nowEpochMs = NOW)

        assertNotNull(summary)
        assertEquals("PlayerOne", summary?.profileName)
        assertEquals("0123456789abcdef", summary?.profileId)
        assertNull("The summary type must not expose an access token.", summary?.let {
            it::class.java.declaredFields.firstOrNull { field -> field.name.contains("token", ignoreCase = true) }
        })
    }

    @Test
    fun returnsTokenOnlyWhileSessionIsValid() {
        store.save(validPayload().toByteArray(Charsets.UTF_8))

        assertEquals("unit-test-token", repository.getValidMinecraftAccessToken(nowEpochMs = NOW))
        assertNull(repository.getValidMinecraftAccessToken(nowEpochMs = NOW + 10 * 60 * 1000L))
        assertNull(store.read())
    }

    @Test
    fun rejectsTamperedEncryptedSessionAndClearsIt() {
        store.save(validPayload().toByteArray(Charsets.UTF_8))
        val encryptedFile = java.io.File(context.noBackupFilesDir, "lhx-auth/session-v1.bin")
        val corrupted = encryptedFile.readBytes()
        corrupted[corrupted.lastIndex] = (corrupted.last().toInt() xor 0x01).toByte()
        encryptedFile.writeBytes(corrupted)

        assertNull(repository.readSummary(nowEpochMs = NOW))
        assertNull(store.read())
    }

    @Test
    fun rejectsSessionWithoutJavaEntitlement() {
        val invalid = JSONObject(validPayload())
            .put("java_entitlement_verified", false)
        store.save(invalid.toString().toByteArray(Charsets.UTF_8))

        assertNull(repository.readSummary(nowEpochMs = NOW))
        assertNull(store.read())
    }

    private fun validPayload(): String = JSONObject()
        .put("provider", "microsoft")
        .put("minecraft_access_token", "unit-test-token")
        .put("expires_at_epoch_ms", NOW + 5 * 60 * 1000L)
        .put("profile_id", "0123456789abcdef")
        .put("profile_name", "PlayerOne")
        .put("java_entitlement_verified", true)
        .toString()

    private companion object {
        const val NOW = 1_800_000_000_000L
    }
}
