package com.lunarhavenx.launcher.core.auth;

import com.lunarhavenx.launcher.core.Json;
import com.lunarhavenx.launcher.core.Platform;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persiste perfis offline em JSON e sessões online via DPAPI no Windows.
 * Em outras plataformas, sessões online permanecem somente em memória.
 */
public final class AccountStore {
    private static final byte[] DPAPI_MAGIC = "LHXDPAPI1".getBytes(StandardCharsets.US_ASCII);
    private static final String DPAPI_SCRIPT =
            "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; " +
            "$s=[Console]::In.ReadToEnd().Trim(); $b=[Convert]::FromBase64String($s); " +
            "$p=[System.Security.Cryptography.ProtectedData]::Protect($b,$null," +
            "[System.Security.Cryptography.DataProtectionScope]::CurrentUser); " +
            "[Console]::Out.Write([Convert]::ToBase64String($p))";
    private static final String UNPROTECT_SCRIPT =
            "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; " +
            "$s=[Console]::In.ReadToEnd().Trim(); $b=[Convert]::FromBase64String($s); " +
            "$p=[System.Security.Cryptography.ProtectedData]::Unprotect($b,$null," +
            "[System.Security.Cryptography.DataProtectionScope]::CurrentUser); " +
            "[Console]::Out.Write([Convert]::ToBase64String($p))";

    private final Path file;
    private final Path protectedFile;

    public AccountStore(Path root) {
        this.file = root.resolve("account.json");
        this.protectedFile = root.resolve("account.dpapi");
    }

    /** Informa se sessões online podem ser persistidas com proteção nativa nesta plataforma. */
    public boolean supportsOnlinePersistence() {
        return "windows".equals(Platform.osName());
    }

    public Account load() {
        if ("windows".equals(Platform.osName()) && Files.isRegularFile(protectedFile)) {
            try {
                byte[] stored = Files.readAllBytes(protectedFile);
                if (stored.length <= DPAPI_MAGIC.length || !startsWith(stored, DPAPI_MAGIC)) {
                    Files.deleteIfExists(protectedFile);
                    return null;
                }
                byte[] encrypted = new byte[stored.length - DPAPI_MAGIC.length];
                System.arraycopy(stored, DPAPI_MAGIC.length, encrypted, 0, encrypted.length);
                Account account = accountFromJson(new String(unprotect(encrypted), StandardCharsets.UTF_8));
                if (account == null || account.isOffline()) {
                    Files.deleteIfExists(protectedFile);
                    return null;
                }
                return account;
            } catch (Exception e) {
                // Falha de DPAPI (outro usuário/PC ou arquivo corrompido): nunca tente
                // interpretar o ciphertext como JSON nem registre o conteúdo em logs.
                try { Files.deleteIfExists(protectedFile); } catch (IOException ignored) { }
                return null;
            }
        }

        try {
            if (!Files.isRegularFile(file)) return null;
            Account account = accountFromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            if (account == null) return null;
            // Migra/descarte seguro de versões antigas que guardavam tokens online em texto simples.
            if (!account.isOffline()) {
                Files.deleteIfExists(file);
                return null;
            }
            return account;
        } catch (Exception e) {
            return null;
        }
    }

    public void save(Account account) throws IOException {
        if (account == null || !account.hasJavaProfile()) throw new IOException("Conta inválida ou sem perfil Java.");
        Files.createDirectories(file.getParent());
        if (account.isOffline()) {
            Files.deleteIfExists(protectedFile);
            writeAtomically(file, Json.write(toMap(account)).getBytes(StandardCharsets.UTF_8));
            try { Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------")); }
            catch (Exception ignored) { }
            return;
        }

        Files.deleteIfExists(file);
        if (!"windows".equals(Platform.osName())) {
            // Não há fallback de criptografia caseira: sem cofre nativo, não persistir tokens.
            Files.deleteIfExists(protectedFile);
            return;
        }
        byte[] encrypted = protect(Json.write(toMap(account)).getBytes(StandardCharsets.UTF_8));
        byte[] stored = new byte[DPAPI_MAGIC.length + encrypted.length];
        System.arraycopy(DPAPI_MAGIC, 0, stored, 0, DPAPI_MAGIC.length);
        System.arraycopy(encrypted, 0, stored, DPAPI_MAGIC.length, encrypted.length);
        writeAtomically(protectedFile, stored);
    }

    public void delete() throws IOException {
        Files.deleteIfExists(file);
        Files.deleteIfExists(protectedFile);
    }

    private static Account accountFromJson(String json) {
        Map<String, Object> values = Json.obj(Json.parse(json));
        if (values == null) return null;
        Account a = new Account();
        a.type = values.get("type") == null ? Account.MICROSOFT : Json.str(values, "type");
        a.name = Json.str(values, "name");
        a.uuid = Json.str(values, "uuid");
        a.accessToken = Json.str(values, "accessToken");
        a.accessExpiresAt = Json.num(values, 0, "accessExpiresAt");
        a.msRefreshToken = Json.str(values, "msRefreshToken");
        a.clientToken = Json.str(values, "clientToken");
        a.authServer = Json.str(values, "authServer");
        a.xboxXuid = Json.str(values, "xboxXuid");
        a.bedrockGamertag = Json.str(values, "bedrockGamertag");
        a.lunarHavenXId = Json.str(values, "lunarHavenXId");
        return a.hasJavaProfile() ? a : null;
    }

    private static Map<String, Object> toMap(Account a) {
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
        return m;
    }

    private static byte[] protect(byte[] clear) throws IOException { return runDpapi(DPAPI_SCRIPT, clear); }
    private static byte[] unprotect(byte[] encrypted) throws IOException { return runDpapi(UNPROTECT_SCRIPT, encrypted); }

    private static byte[] runDpapi(String script, byte[] input) throws IOException {
        Process process;
        try {
            process = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive",
                    "-Command", script).redirectErrorStream(true).start();
        } catch (IOException e) {
            throw new IOException("Não foi possível iniciar o serviço DPAPI do Windows.", e);
        }
        try {
            String encoded = Base64.getEncoder().encodeToString(input);
            try (java.io.OutputStream stdin = process.getOutputStream()) {
                stdin.write(encoded.getBytes(StandardCharsets.US_ASCII));
            }
            if (!process.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException("Tempo limite ao acessar o cofre protegido do Windows.");
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            try (java.io.InputStream stdout = process.getInputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = stdout.read(buffer)) != -1) output.write(buffer, 0, count);
            }
            String result = new String(output.toByteArray(), StandardCharsets.US_ASCII).trim();
            if (process.exitValue() != 0 || result.isEmpty()) {
                throw new IOException("O Windows não conseguiu proteger ou recuperar a sessão.");
            }
            try { return Base64.getDecoder().decode(result); }
            catch (IllegalArgumentException e) { throw new IOException("Resposta inválida do cofre do Windows."); }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new IOException("A operação do cofre do Windows foi interrompida.", e);
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private static void writeAtomically(Path target, byte[] data) throws IOException {
        Path temporary = target.resolveSibling(target.getFileName().toString() + ".tmp");
        Files.write(temporary, data);
        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (value[i] != prefix[i]) return false;
        return true;
    }
}
