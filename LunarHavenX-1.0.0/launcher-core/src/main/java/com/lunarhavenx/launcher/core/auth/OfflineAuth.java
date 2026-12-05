package com.lunarhavenx.launcher.core.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

/** Cria sessão local sem autenticação remota. Não concede acesso a servidores online-mode. */
public final class OfflineAuth {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private OfflineAuth() { }

    public static Account login(String username) {
        if (username == null || !NAME.matcher(username.trim()).matches()) {
            throw new IllegalArgumentException("Use um nome de 3 a 16 caracteres: letras, números ou _.");
        }
        String name = username.trim();
        UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        Account a = new Account();
        a.type = Account.OFFLINE;
        a.name = name;
        a.uuid = id.toString().replace("-", "");
        a.accessToken = "0";
        a.accessExpiresAt = Long.MAX_VALUE;
        a.clientToken = "offline";
        return a;
    }
}
