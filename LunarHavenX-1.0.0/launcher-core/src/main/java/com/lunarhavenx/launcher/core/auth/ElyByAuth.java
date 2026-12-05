package com.lunarhavenx.launcher.core.auth;

import com.lunarhavenx.launcher.core.Http;
import com.lunarhavenx.launcher.core.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Login Ely.by via protocolo Yggdrasil e instalação verificada do authlib-injector oficial. */
public final class ElyByAuth {
    private static final String AUTH = "https://authserver.ely.by/auth/authenticate";
    private static final String INJECTOR_URL =
            "https://github.com/yushijinhun/authlib-injector/releases/download/v1.2.8/authlib-injector-1.2.8.jar";
    private static final String INJECTOR_SHA256 =
            "9c7f4343e6c82034958ffb48c14a2cb0c85928be7283103ce17da00c6d5a7b10";

    public Account login(String usernameOrEmail, char[] password, String twoFactorCode) throws IOException {
        if (usernameOrEmail == null || usernameOrEmail.trim().isEmpty() || password == null || password.length == 0) {
            throw new IOException("Informe seu usuário/e-mail e senha Ely.by.");
        }
        String secret = new String(password);
        if (twoFactorCode != null && !twoFactorCode.trim().isEmpty()) secret += ":" + twoFactorCode.trim();

        Map<String, Object> agent = new LinkedHashMap<>();
        agent.put("name", "Minecraft");
        agent.put("version", 1);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agent", agent);
        body.put("username", usernameOrEmail.trim());
        body.put("password", secret);
        body.put("clientToken", java.util.UUID.randomUUID().toString().replace("-", ""));
        body.put("requestUser", Boolean.TRUE);

        Http.Response response = Http.postJson(AUTH, body);
        if (!response.ok()) {
            String message;
            try { message = Json.str(Json.parse(response.body), "errorMessage"); }
            catch (Exception ignored) { message = null; }
            if (message == null) message = "Ely.by recusou o login (HTTP " + response.code + ").";
            throw new IOException(message);
        }

        Object json = Json.parse(response.body);
        Map<String, Object> profile = Json.obj(Json.path(json, "selectedProfile"));
        if (profile == null) {
            List<Object> profiles = Json.list(Json.path(json, "availableProfiles"));
            if (profiles != null && profiles.size() == 1) profile = Json.obj(profiles.get(0));
        }
        if (profile == null) throw new IOException("A conta Ely.by não retornou um perfil único selecionável.");

        Account account = new Account();
        account.type = Account.ELY_BY;
        account.name = Json.str(profile, "name");
        account.uuid = Json.str(profile, "id");
        account.accessToken = Json.str(json, "accessToken");
        account.clientToken = Json.str(json, "clientToken");
        account.authServer = "https://authserver.ely.by";
        account.accessExpiresAt = Long.MAX_VALUE;
        if (account.name == null || account.uuid == null || account.accessToken == null) {
            throw new IOException("Resposta Ely.by incompleta; nenhum token foi salvo.");
        }
        return account;
    }

    public Path ensureInjector(Path root) throws IOException {
        Path jar = root.resolve("authlib-injector").resolve("authlib-injector-1.2.8.jar");
        if (Files.exists(jar) && INJECTOR_SHA256.equalsIgnoreCase(sha256(jar))) return jar;
        Files.deleteIfExists(jar);
        Http.download(INJECTOR_URL, jar, null);
        if (!INJECTOR_SHA256.equalsIgnoreCase(sha256(jar))) {
            Files.deleteIfExists(jar);
            throw new IOException("A verificação SHA-256 do authlib-injector falhou; o arquivo foi descartado.");
        }
        return jar;
    }

    private static String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (java.io.InputStream in = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) digest.update(buffer, 0, n);
            }
            StringBuilder out = new StringBuilder();
            for (byte b : digest.digest()) out.append(String.format("%02x", b & 0xff));
            return out.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 indisponível nesta instalação Java.", e);
        }
    }
}
