package com.lunarhavenx.legacy;

/**
 * Snapshot neutro de PvP para o lado Java 8 do Minecraft 1.8.9.
 * Mantido sem dependências do Client Core moderno para compatibilidade binária.
 */
public final class LegacyPvpSnapshot {
    public static final int KEY_FORWARD = 1;
    public static final int KEY_LEFT = 1 << 1;
    public static final int KEY_BACK = 1 << 2;
    public static final int KEY_RIGHT = 1 << 3;
    public static final int KEY_JUMP = 1 << 4;
    public static final int KEY_SNEAK = 1 << 5;
    public static final int KEY_SPRINT = 1 << 6;

    private final int fps;
    private final int pingMs;
    private final int leftCps;
    private final int rightCps;
    private final int pressedKeys;
    private final double x;
    private final double y;
    private final double z;
    private final float health;
    private final int armor;
    private final int activeEffects;
    private final long sessionMillis;

    public LegacyPvpSnapshot(int fps, int pingMs, int leftCps, int rightCps,
            int pressedKeys, double x, double y, double z, float health,
            int armor, int activeEffects, long sessionMillis) {
        if (fps < 0 || fps > 2000) throw new IllegalArgumentException("FPS fora do intervalo");
        if (pingMs < -1 || pingMs > 60000) throw new IllegalArgumentException("Ping inválido");
        if (leftCps < 0 || leftCps > 100 || rightCps < 0 || rightCps > 100)
            throw new IllegalArgumentException("CPS inválido");
        if ((pressedKeys & ~127) != 0) throw new IllegalArgumentException("Máscara de teclas inválida");
        if (Double.isNaN(x) || Double.isInfinite(x) || Double.isNaN(y) || Double.isInfinite(y)
                || Double.isNaN(z) || Double.isInfinite(z))
            throw new IllegalArgumentException("Coordenadas inválidas");
        if (Float.isNaN(health) || Float.isInfinite(health) || health < 0 || health > 2048)
            throw new IllegalArgumentException("Vida inválida");
        if (armor < 0 || armor > 30 || activeEffects < 0 || activeEffects > 256 || sessionMillis < 0)
            throw new IllegalArgumentException("Estado do jogador inválido");
        this.fps = fps;
        this.pingMs = pingMs;
        this.leftCps = leftCps;
        this.rightCps = rightCps;
        this.pressedKeys = pressedKeys;
        this.x = x;
        this.y = y;
        this.z = z;
        this.health = health;
        this.armor = armor;
        this.activeEffects = activeEffects;
        this.sessionMillis = sessionMillis;
    }

    public int getFps() { return fps; }
    public int getPingMs() { return pingMs; }
    public int getLeftCps() { return leftCps; }
    public int getRightCps() { return rightCps; }
    public int getPressedKeys() { return pressedKeys; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public float getHealth() { return health; }
    public int getArmor() { return armor; }
    public int getActiveEffects() { return activeEffects; }
    public long getSessionMillis() { return sessionMillis; }
}
