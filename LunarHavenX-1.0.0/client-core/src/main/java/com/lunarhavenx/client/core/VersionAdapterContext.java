package com.lunarhavenx.client.core;

import java.util.Objects;

/** Dependências neutras fornecidas pelo runtime ao adaptador específico da versão. */
public record VersionAdapterContext(PvpMetrics metrics, ClientSettings settings) {
    public VersionAdapterContext {
        Objects.requireNonNull(metrics, "metrics");
        Objects.requireNonNull(settings, "settings");
    }
}
