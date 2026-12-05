package com.lunarhavenx.launcher.core.auth;

 /** Sessão de jogo e identidades vinculadas; tokens nunca devem ser exibidos em logs. */
public final class Account {
    public static final String MICROSOFT = "microsoft";
    public static final String OFFLINE = "offline";
    public static final String ELY_BY = "elyby";
    public static final String LUNARHAVENX = "lunarhavenx";

    public String type = MICROSOFT;
    public String name;
    public String uuid;
    public String accessToken;
    public long accessExpiresAt;
    public String msRefreshToken;
    public String clientToken;
    public String authServer;

    // Identidade Xbox/Bedrock vinculada à mesma autorização Microsoft.
    // Não substitui o UUID Java nem concede acesso a servidores Java.
    public String xboxXuid;
    public String bedrockGamertag;

    // ID opaco emitido pelo serviço LunarHavenX.
    public String lunarHavenXId;

    public boolean isOffline() { return OFFLINE.equals(type); }
    public boolean isElyBy() { return ELY_BY.equals(type); }
    public boolean isMicrosoft() { return type == null || MICROSOFT.equals(type); }
    public boolean isLunarHavenX() { return LUNARHAVENX.equals(type); }

    public boolean hasJavaProfile() { return name != null && !name.isEmpty() && uuid != null && !uuid.isEmpty(); }
    public boolean hasBedrockIdentity() { return xboxXuid != null && !xboxXuid.isEmpty(); }

    public boolean accessValid() {
        return isOffline() || (accessToken != null && System.currentTimeMillis() / 1000 < accessExpiresAt - 60);
    }
}
