package com.lunarhavenx.client.core;

/** Contrato independente de renderizador para um módulo visual do HUD. */
public interface HudModule {
    String id();
    String displayName();
    default boolean enabledByDefault() { return true; }
}
