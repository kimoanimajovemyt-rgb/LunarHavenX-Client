package com.lunarhavenx.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

/**
 * Microsoft authorization-code flow for a public Android client.
 * AppAuth creates the browser authorization request; PKCE S256 is explicit.
 * This class does not claim Minecraft/Xbox authentication or entitlement.
 */
class MicrosoftOAuthClient(context: Context) {
    private val appContext = context.applicationContext
    private val authorizationService = AuthorizationService(context)
    private val sessionStore = AndroidSecureSessionStore(appContext)

    fun createAuthorizationIntent(): Intent {
        check(isConfigured) { "Microsoft public client ID is not configured." }
        val verifier = randomUrlSafe(32)
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val config = AuthorizationServiceConfiguration(
            Uri.parse(AUTHORIZATION_ENDPOINT),
            Uri.parse(TOKEN_ENDPOINT)
        )
        val request = AuthorizationRequest.Builder(
            config,
            BuildConfig.MICROSOFT_CLIENT_ID,
            ResponseTypeValues.CODE,
            REDIRECT_URI
        )
            .setScope(SCOPES)
            .setCodeVerifier(verifier, challenge, "S256")
            .setNonce(randomUrlSafe(24))
            .build()
        return authorizationService.getAuthorizationRequestIntent(request)
    }

    fun exchange(
        response: AuthorizationResponse,
        callback: (success: Boolean, message: String) -> Unit
    ) {
        authorizationService.performTokenRequest(response.createTokenExchangeRequest()) { tokenResponse, exception ->
            if (tokenResponse == null || tokenResponse.accessToken.isNullOrBlank()) {
                callback(false, "A Microsoft não retornou um token válido. Tente novamente.")
                return@performTokenRequest
            }
            Thread({
                runCatching {
                    val payload = JSONObject(tokenResponse.jsonSerializeString())
                    require(payload.has("access_token")) { "Token response is incomplete." }
                    sessionStore.save(payload.toString().toByteArray(Charsets.UTF_8))
                }.onSuccess {
                    callback(true, "Token Microsoft recebido e protegido pelo Android Keystore. A validação Minecraft ainda não foi concluída.")
                }.onFailure {
                    callback(false, "Não foi possível proteger a sessão neste aparelho. Nenhuma sessão foi mantida.")
                }
            }, "LunarHavenX-SessionStore").start()
        }
    }

    fun dispose() {
        authorizationService.dispose()
    }

    companion object {
        const val REDIRECT_URI = "com.lunarhavenx.android://oauth2redirect"
        const val SCOPES = "openid profile offline_access XboxLive.signin"
        private const val AUTHORIZATION_ENDPOINT = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize"
        private const val TOKEN_ENDPOINT = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token"
        val isConfigured: Boolean
            get() = BuildConfig.MICROSOFT_CLIENT_ID.isNotBlank()

        private fun randomUrlSafe(bytes: Int): String {
            val value = ByteArray(bytes)
            SecureRandom().nextBytes(value)
            return Base64.encodeToString(
                value,
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
        }
    }
}
