package com.lunarhavenx.launcher.core.auth;

import com.lunarhavenx.launcher.core.Http;
import com.lunarhavenx.launcher.core.Json;
import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Login e renovação de sessões no serviço próprio LunarHavenX via Yggdrasil. */
public final class LunarHavenXAuth {
    public Account login(String apiRoot, String usernameOrEmail, char[] password) throws IOException {
        String root = normalizeRoot(apiRoot);
        if (usernameOrEmail == null || usernameOrEmail.trim().isEmpty() || password == null || password.length == 0) {
            throw new IOException("Informe o usuário/e-mail e a senha da conta LunarHavenX.");
        }
        Map<String,Object> agent = new LinkedHashMap<>();
        agent.put("name", "Minecraft");
        agent.put("version", 1);
        Map<String,Object> request = new LinkedHashMap<>();
        request.put("agent", agent);
        request.put("username", usernameOrEmail.trim());
        request.put("password", new String(password));
        request.put("clientToken", java.util.UUID.randomUUID().toString().replace("-", ""));
        request.put("requestUser", Boolean.TRUE);
        Http.Response response = Http.postJson(root + "authserver/authenticate", request);
        if (!response.ok()) throw new IOException(errorMessage(response.body, response.code));
        Object json = Json.parse(response.body);
        Map<String,Object> profile = Json.obj(Json.path(json, "selectedProfile"));
        if (profile == null) {
            List<Object> profiles = Json.list(Json.path(json, "availableProfiles"));
            if (profiles != null && profiles.size() == 1) profile = Json.obj(profiles.get(0));
        }
        if (profile == null) throw new IOException("O serviço não retornou um perfil selecionável.");
        Account a = new Account();
        a.type = Account.LUNARHAVENX;
        a.name = Json.str(profile, "name");
        a.uuid = Json.str(profile, "id");
        a.accessToken = Json.str(json, "accessToken");
        a.clientToken = Json.str(json, "clientToken");
        a.authServer = root;
        a.accessExpiresAt = System.currentTimeMillis()/1000L + 86400L;
        if (a.name == null || a.uuid == null || a.accessToken == null) throw new IOException("Resposta incompleta do serviço LunarHavenX.");
        return a;
    }

    public void register(String apiRoot, String username, String email, char[] password) throws IOException {
        String root = normalizeRoot(apiRoot);
        if (password == null || password.length < 12 || password.length > 128) throw new IOException("A senha deve ter entre 12 e 128 caracteres.");
        Map<String,Object> request = new LinkedHashMap<>();
        request.put("username", username == null ? "" : username.trim());
        request.put("email", email == null ? "" : email.trim());
        request.put("password", new String(password));
        String origin = URI.create(root).getScheme() + "://" + URI.create(root).getAuthority();
        Http.Response response = Http.postJson(origin + "/account/register", request);
        if (!response.ok()) throw new IOException(errorMessage(response.body, response.code));
    }


    /** Envia uma skin PNG validada para a conta LunarHavenX autenticada. */
    public void uploadSkin(Account account, byte[] png) throws IOException {
        if (account == null || !account.isLunarHavenX() || account.accessToken == null || account.authServer == null) {
            throw new IOException("Entre em uma conta LunarHavenX antes de enviar uma skin.");
        }
        if (png == null || png.length == 0 || png.length > 1_000_000) {
            throw new IOException("A skin deve ter até 1 MB.");
        }
        Map<String,Object> request = new LinkedHashMap<>();
        request.put("skinBase64", java.util.Base64.getEncoder().encodeToString(png));
        URI root = URI.create(normalizeRoot(account.authServer));
        String origin = root.getScheme() + "://" + root.getAuthority();
        Http.Response response = Http.post(origin + "/account/skin", "application/json",
                Json.write(request), Http.bearer(account.accessToken));
        if (!response.ok()) throw new IOException(errorMessage(response.body, response.code));
    }

    public Account refresh(Account account) throws IOException {
        if (account == null || !account.isLunarHavenX() || account.authServer == null) throw new IOException("Sessão LunarHavenX inválida.");
        Map<String,Object> request = new LinkedHashMap<>();
        request.put("accessToken", account.accessToken);
        request.put("clientToken", account.clientToken);
        request.put("selectedProfile", Map.of("id", account.uuid, "name", account.name));
        Http.Response response = Http.postJson(normalizeRoot(account.authServer) + "authserver/refresh", request);
        if (!response.ok()) throw new IOException(errorMessage(response.body, response.code));
        Object json = Json.parse(response.body);
        String token = Json.str(json, "accessToken");
        if (token == null) throw new IOException("O serviço não retornou um token renovado.");
        account.accessToken = token;
        account.clientToken = Json.str(json, "clientToken");
        account.accessExpiresAt = System.currentTimeMillis()/1000L + 86400L;
        return account;
    }

    public static String normalizeRoot(String value) throws IOException {
        try {
            String s = value == null ? "" : value.trim();
            URI uri = URI.create(s);
            if (!("https".equalsIgnoreCase(uri.getScheme()) ||
                    ("http".equalsIgnoreCase(uri.getScheme()) && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()))))) {
                throw new IOException("A API de contas deve usar HTTPS. HTTP só é permitido em localhost para testes.");
            }
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) throw new IOException("Endereço da API inválido.");
            return s.endsWith("/") ? s : s + "/";
        } catch (IllegalArgumentException e) {
            throw new IOException("Informe um endereço válido para a API LunarHavenX.", e);
        }
    }

    private static String errorMessage(String body, int code) {
        try {
            String message = Json.str(Json.parse(body), "errorMessage");
            if (message != null) return message;
        } catch (Exception ignored) { }
        return "O serviço LunarHavenX respondeu HTTP " + code + ".";
    }
}
