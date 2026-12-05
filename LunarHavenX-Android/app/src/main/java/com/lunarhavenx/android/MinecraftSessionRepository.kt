package com.lunarhavenx.android

import android.content.Context
import org.json.JSONObject

/**
 * Safe access layer between the encrypted vault and the rest of the launcher.
 *
 * Access tokens are returned only to trusted in-process launch code and are
 * never included in UI summaries, logs, or exception messages.
 */
internal class MinecraftSessionRepository(context: Context) {
    private val store = AndroidSecureSessionStore(context.applicationContext)

    data class SessionSummary(
        val profileId: String,
        val profileName: String,
        val expiresAtEpochMs: Long,
        val javaEntitlementVerified: Boolean
    )

    @Synchronized
    fun readSummary(nowEpochMs: Long = System.currentTimeMillis()): SessionSummary? {
        val json = readPayloadOrClear() ?: return null
        val expiresAt = json.optLong("expires_at_epoch_ms", 0L)
        val profileId = json.optString("profile_id")
        val profileName = json.optString("profile_name")
        val entitlement = json.optBoolean("java_entitlement_verified", false)
        if (expiresAt <= nowEpochMs || profileId.isBlank() || profileName.isBlank() || !entitlement) {
            store.clear()
            return null
        }
        return SessionSummary(profileId, profileName, expiresAt, entitlement)
    }

    /**
     * Intended for the future game process bootstrap only. Callers must keep
     * the returned token in memory and must never log or persist it elsewhere.
     */
    @Synchronized
    fun getValidMinecraftAccessToken(nowEpochMs: Long = System.currentTimeMillis()): String? {
        val json = readPayloadOrClear() ?: return null
        val expiresAt = json.optLong("expires_at_epoch_ms", 0L)
        val token = json.optString("minecraft_access_token")
        val entitlement = json.optBoolean("java_entitlement_verified", false)
        if (expiresAt <= nowEpochMs + TOKEN_EXPIRY_SAFETY_WINDOW_MS ||
            token.isBlank() || token == "null" || !entitlement
        ) {
            store.clear()
            return null
        }
        return token
    }

    @Synchronized
    fun clearMinecraftSession() {
        store.clear()
    }

    private fun readPayloadOrClear(): JSONObject? {
        val bytes = try {
            store.read()
        } catch (_: AndroidSecureSessionStore.SecureSessionException) {
            store.clear()
            return null
        } ?: return null

        return try {
            JSONObject(bytes.toString(Charsets.UTF_8)).takeIf {
                it.optString("provider") == "microsoft"
            } ?: run {
                store.clear()
                null
            }
        } catch (_: Exception) {
            store.clear()
            null
        } finally {
            bytes.fill(0)
        }
    }

    private companion object {
        const val TOKEN_EXPIRY_SAFETY_WINDOW_MS = 60_000L
    }
}
