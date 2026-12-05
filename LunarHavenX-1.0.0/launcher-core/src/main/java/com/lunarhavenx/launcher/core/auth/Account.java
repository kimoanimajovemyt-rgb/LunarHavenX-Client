package com.lunarhavenx.launcher.core.auth;

/** Sessão de jogo; tokens nunca devem ser exibidos em logs. */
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

    public boolean isOffline() { return OFFLINE.equals(type); }
    public boolean isElyBy() { return ELY_BY.equals(type); }
    public boolean isMicrosoft() { return type == null || MICROSOFT.equals(type); }
    public boolean isLunarHavenX() { return LUNARHAVENX.equals(type); }

    public boolean accessValid() {
        return isOffline() || (accessToken != null && System.currentTimeMillis() / 1000 < accessExpiresAt - 60);
    }
}
