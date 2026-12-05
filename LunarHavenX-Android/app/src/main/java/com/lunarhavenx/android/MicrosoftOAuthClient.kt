package com.lunarhavenx.android

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.microsoft.identity.client.AcquireTokenParameters
import com.microsoft.identity.client.AuthenticationCallback
import com.microsoft.identity.client.IAuthenticationResult
import com.microsoft.identity.client.IMultipleAccountPublicClientApplication
import com.microsoft.identity.client.IPublicClientApplication
import com.microsoft.identity.client.PublicClientApplication
import com.microsoft.identity.client.exception.MsalException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Uses Microsoft's supported Android MSAL SDK. MSAL performs the browser-based
 * OAuth 2.0 authorization-code flow with PKCE and manages its own refresh cache.
 * The Android Keystore vault stores only the final Minecraft session after
 * the Xbox/XSTS/Minecraft Services exchange succeeds.
 */
class MicrosoftOAuthClient(context: Context) {
    private val appContext = context.applicationContext
    private val sessionStore = AndroidSecureSessionStore(appContext)

    fun signIn(
        activity: Activity,
        callback: (success: Boolean, message: String) -> Unit
    ) {
        if (!isConfigured) {
            callback(false, "O ID público do aplicativo Microsoft ainda não foi configurado.")
            return
        }

        val configFile = runCatching { createMsalConfigFile() }.getOrElse {
            callback(false, "Não foi possível preparar a configuração segura do login Microsoft.")
            return
        }

        PublicClientApplication.createMultipleAccountPublicClientApplication(
            appContext,
            configFile,
            object : IPublicClientApplication.IMultipleAccountApplicationCreatedListener {
                override fun onCreated(application: IMultipleAccountPublicClientApplication) {
                    val parameters = AcquireTokenParameters.Builder()
                        .startAuthorizationFromActivity(activity)
                        .withScopes(listOf(XBOX_SCOPE))
                        .withCallback(object : AuthenticationCallback {
                            override fun onSuccess(authenticationResult: IAuthenticationResult) {
                                val accessToken = authenticationResult.accessToken
                                if (accessToken.isNullOrBlank()) {
                                    callback(false, "A Microsoft não retornou um token de acesso válido.")
                                    return
                                }
                                Thread({
                                    runCatching {
                                        // Microsoft token is used only in memory for the Xbox exchange.
                                        // Only the final Minecraft session is persisted in the Keystore vault.
                                        val account = MinecraftAccountAuthService().authenticate(accessToken)
                                        val payload = JSONObject()
                                            .put("provider", "microsoft")
                                            .put("minecraft_access_token", account.minecraftAccessToken)
                                            .put("expires_at_epoch_ms", account.expiresAtEpochMs)
                                            .put("profile_id", account.profileId)
                                            .put("profile_name", account.profileName)
                                            .put("java_entitlement_verified", account.ownsJavaEdition)
                                        sessionStore.save(payload.toString().toByteArray(Charsets.UTF_8))
                                        account
                                    }.onSuccess { account ->
                                        callback(true, "Minecraft Java confirmado: ${account.profileName}. Sessão protegida pelo Android Keystore.")
                                    }.onFailure { error ->
                                        val message = (error as? MinecraftAccountAuthService.AuthenticationFlowException)?.message
                                            ?: "Não foi possível concluir a autenticação Minecraft. Nenhum token foi salvo."
                                        callback(false, message)
                                    }
                                }, "LunarHavenX-Minecraft-Auth").start()
                            }

                            override fun onError(exception: MsalException) {
                                callback(false, "A autenticação Microsoft falhou. Confira a configuração do aplicativo e tente novamente.")
                            }

                            override fun onCancel() {
                                callback(false, "Login Microsoft cancelado.")
                            }
                        })
                        .build()
                    application.acquireToken(parameters)
                }

                override fun onError(exception: MsalException) {
                    callback(false, "Não foi possível inicializar a autenticação Microsoft neste aparelho.")
                }
            }
        )
    }

    /** Non-secret profile metadata for the account screen. */
    internal fun getSavedMinecraftSession(): MinecraftSessionRepository.SessionSummary? =
        MinecraftSessionRepository(appContext).readSummary()

    /** Token access is restricted to the in-process game bootstrap. Never log this value. */
    internal fun getMinecraftAccessTokenForLaunch(): String? =
        MinecraftSessionRepository(appContext).getValidMinecraftAccessToken()

    /** Clears the encrypted Minecraft session from app-private storage. */
    internal fun clearMinecraftSession() {
        MinecraftSessionRepository(appContext).clearMinecraftSession()
    }

    private fun createMsalConfigFile(): File {
        // MSAL configuration requires the Base64 signature portion to be URL-encoded.
        // AndroidManifest uses a matching msauth scheme/host intent filter.
        val redirectUri = "msauth://${appContext.packageName}/${Uri.encode(getSigningCertificateHash())}"
        val authority = JSONObject()
            .put("type", "AAD")
            .put(
                "audience",
                JSONObject().put("type", "AzureADandPersonalMicrosoftAccount")
                    .put("tenant_id", "common")
            )
            .put("default", true)
        val config = JSONObject()
            .put("client_id", BuildConfig.MICROSOFT_CLIENT_ID)
            .put("redirect_uri", redirectUri)
            .put("broker_redirect_uri_registered", false)
            .put("authorities", JSONArray().put(authority))
            .put(
                "logging",
                JSONObject()
                    .put("pii_enabled", false)
                    .put("log_level", "ERROR")
                    .put("logcat_enabled", false)
            )

        return File(appContext.noBackupFilesDir, "msal-config.json").apply {
            writeText(config.toString(), Charsets.UTF_8)
        }
    }

    @Suppress("DEPRECATION")
    private fun getSigningCertificateHash(): String {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            appContext.packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } else {
            appContext.packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.GET_SIGNATURES
            )
        }
        val certificateBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            packageInfo.signatures?.firstOrNull()?.toByteArray()
        } ?: error("Signing certificate unavailable.")
        val digest = MessageDigest.getInstance("SHA").digest(certificateBytes)
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    companion object {
        private const val XBOX_SCOPE = "XboxLive.signin"
        val isConfigured: Boolean
            get() = BuildConfig.MICROSOFT_CLIENT_ID.matches(Regex("^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"))
    }
}
