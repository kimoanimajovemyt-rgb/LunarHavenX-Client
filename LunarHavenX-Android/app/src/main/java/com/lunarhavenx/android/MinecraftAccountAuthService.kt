package com.lunarhavenx.android

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Exchanges an in-memory Microsoft access token for a Minecraft Java session.
 * Xbox user and XSTS tokens remain transient and are never written to disk.
 */
internal class MinecraftAccountAuthService(
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) {
    data class AuthenticatedAccount(
        val minecraftAccessToken: String,
        val expiresAtEpochMs: Long,
        val profileId: String,
        val profileName: String,
        val ownsJavaEdition: Boolean
    )

    fun authenticate(microsoftAccessToken: String): AuthenticatedAccount {
        require(microsoftAccessToken.isNotBlank()) { "Microsoft access token is missing." }

        val xboxUser = postJson(
            "https://user.auth.xboxlive.com/user/authenticate",
            "x-xbl-contract-version" to "1",
            body = JSONObject()
                .put("Properties", JSONObject()
                    .put("AuthMethod", "RPS")
                    .put("SiteName", "user.auth.xboxlive.com")
                    .put("RpsTicket", "d=$microsoftAccessToken"))
                .put("RelyingParty", "http://auth.xboxlive.com")
                .put("TokenType", "JWT")
        )
        val xboxUserToken = requiredString(xboxUser, "Token")
        val userHash = xboxUser.optJSONObject("DisplayClaims")
            ?.optJSONArray("xui")
            ?.optJSONObject(0)
            ?.optString("uhs")
            ?.takeIf { it.isNotBlank() }
            ?: throw AuthenticationFlowException("Xbox não retornou o identificador de usuário.")

        val xsts = postJson(
            "https://xsts.auth.xboxlive.com/xsts/authorize",
            "x-xbl-contract-version" to "1",
            body = JSONObject()
                .put("Properties", JSONObject()
                    .put("SandboxId", "RETAIL")
                    .put("UserTokens", org.json.JSONArray().put(xboxUserToken)))
                .put("RelyingParty", "rp://api.minecraftservices.com/")
                .put("TokenType", "JWT")
        )
        val xstsToken = requiredString(xsts, "Token")
        val minecraft = postJson(
            "https://api.minecraftservices.com/authentication/login_with_xbox",
            body = JSONObject()
                .put("identityToken", "XBL3.0 x=$userHash;$xstsToken")
        )
        val minecraftToken = requiredString(minecraft, "access_token")
        val expiresInSeconds = minecraft.optLong("expires_in", 0L)
        if (expiresInSeconds <= 0L) {
            throw AuthenticationFlowException("Minecraft retornou um prazo de sessão inválido.")
        }

        val entitlements = getJson(
            "https://api.minecraftservices.com/entitlements/mcstore",
            minecraftToken
        )
        val ownsJava = hasMinecraftJavaEntitlement(entitlements)
        if (!ownsJava) {
            throw AuthenticationFlowException("A conta autenticou, mas a API não confirmou uma licença Minecraft Java.")
        }

        val profile = getJson(
            "https://api.minecraftservices.com/minecraft/profile",
            minecraftToken
        )
        val profileId = requiredString(profile, "id")
        val profileName = requiredString(profile, "name")

        return AuthenticatedAccount(
            minecraftAccessToken = minecraftToken,
            expiresAtEpochMs = System.currentTimeMillis() + expiresInSeconds * 1000L,
            profileId = profileId,
            profileName = profileName,
            ownsJavaEdition = true
        )
    }

    private fun postJson(
        endpoint: String,
        vararg headers: Pair<String, String>,
        body: JSONObject
    ): JSONObject {
        val url = URL(endpoint)
        require(url.protocol == "https") { "Authentication endpoints must use HTTPS." }
        val connection = connectionFactory(url)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            return readJsonResponse(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun getJson(endpoint: String, bearerToken: String): JSONObject {
        val url = URL(endpoint)
        require(url.protocol == "https") { "Authentication endpoints must use HTTPS." }
        val connection = connectionFactory(url)
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $bearerToken")
            return readJsonResponse(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun readJsonResponse(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val bytes = stream?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_RESPONSE_BYTES) {
                    throw AuthenticationFlowException("Resposta de autenticação excedeu o limite permitido.")
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: ByteArray(0)

        if (status !in 200..299) {
            // Do not surface response bodies: identity providers may include sensitive diagnostics.
            throw AuthenticationFlowException(
                when (status) {
                    401, 403 -> "A conta não foi autorizada pelo serviço de autenticação (HTTP $status)."
                    429 -> "O serviço de autenticação está temporariamente limitando solicitações. Tente mais tarde."
                    in 500..599 -> "O serviço de autenticação está indisponível no momento."
                    else -> "A etapa de autenticação foi recusada (HTTP $status)."
                }
            )
        }
        return runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }
            .getOrElse { throw AuthenticationFlowException("O serviço retornou uma resposta inválida.") }
    }

    private fun requiredString(json: JSONObject, key: String): String =
        json.optString(key).takeIf { it.isNotBlank() && it != "null" }
            ?: throw AuthenticationFlowException("Resposta de autenticação incompleta ($key).")

    class AuthenticationFlowException(message: String) : Exception(message)

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_RESPONSE_BYTES = 1024 * 1024
    }
}


/** Only recognized Java product entitlement identifiers count as ownership proof. */
internal fun hasMinecraftJavaEntitlement(response: JSONObject): Boolean {
    val items = response.optJSONArray("items") ?: return false
    val recognized = setOf("game_minecraft", "product_minecraft")
    return (0 until items.length()).any { index ->
        val item = items.optJSONObject(index) ?: return@any false
        item.optString("name") in recognized
    }
}
