package com.lunarhavenx.launcher.core.auth;

import com.lunarhavenx.launcher.core.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.Map;

/** Guarda tokens e identidades vinculadas; nunca guarda senhas. */
public final class AccountStore {
    private final Path file;

    public AccountStore(Path root) { this.file = root.resolve("account.json"); }

    public Account load() {
        try {
            if (!Files.exists(file)) return null;
            Map<String, Object> m = Json.obj(Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
            if (m == null) return null;
            Account a = new Account();
            a.type = m.get("type") == null ? Account.MICROSOFT : Json.str(m, "type");
            a.name = Json.str(m, "name");
            a.uuid = Json.str(m, "uuid");
            a.accessToken = Json.str(m, "accessToken");
            a.accessExpiresAt = Json.num(m, 0, "accessExpiresAt");
            a.msRefreshToken = Json.str(m, "msRefreshToken");
            a.clientToken = Json.str(m, "clientToken");
            a.authServer = Json.str(m, "authServer");
            a.xboxXuid = Json.str(m, "xboxXuid");
            a.bedrockGamertag = Json.str(m, "bedrockGamertag");
            a.lunarHavenXId = Json.str(m, "lunarHavenXId");
            if (a.name == null || a.uuid == null) return null;
            // Versões anteriores gravavam tokens em texto simples. Não os reutilize:
            // apague o arquivo legado e exija novo login em memória.
            if (!a.isOffline()) {
                Files.deleteIfExists(file);
                return null;
            }
            if (!a.isOffline() && (a.accessToken == null || a.accessToken.isEmpty())) return null;
            if (a.isMicrosoft() && (a.msRefreshToken == null || a.msRefreshToken.isEmpty())) return null;
            return a;
        } catch (Exception e) {
            return null;
        }
    }

    public void save(Account a) throws IOException {
        if (a == null) throw new IOException("Conta ausente.");
        if (!a.isOffline()) {
            // Sem DPAPI/Windows Credential Manager (ou cofre nativo equivalente),
            // tokens de provedores online nunca devem ser persistidos em JSON.
            Files.deleteIfExists(file);
            return;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", a.type == null ? Account.MICROSOFT : a.type);
        m.put("name", a.name);
        m.put("uuid", a.uuid);
        m.put("accessToken", a.accessToken);
        m.put("accessExpiresAt", a.accessExpiresAt);
        m.put("msRefreshToken", a.msRefreshToken);
        m.put("clientToken", a.clientToken);
        m.put("authServer", a.authServer);
        m.put("xboxXuid", a.xboxXuid);
        m.put("bedrockGamertag", a.bedrockGamertag);
        m.put("lunarHavenXId", a.lunarHavenXId);
        Files.createDirectories(file.getParent());
        Files.write(file, Json.write(m).getBytes(StandardCharsets.UTF_8));
        try { Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------")); } catch (Exception ignored) { }
    }

    public void delete() throws IOException { Files.deleteIfExists(file); }
}
