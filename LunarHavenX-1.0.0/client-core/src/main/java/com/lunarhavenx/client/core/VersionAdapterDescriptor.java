package com.lunarhavenx.client.core;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Metadados neutros de um adaptador; não depende de classes internas do Minecraft. */
public record VersionAdapterDescriptor(
        String adapterId,
        String minecraftVersion,
        String gameGeneration,
        Set<VersionCapability> capabilities,
        boolean experimental) {

    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9-]{1,47}");
    private static final Pattern VERSION = Pattern.compile("[0-9]+\\.[0-9]+\\.[0-9]+");

    public VersionAdapterDescriptor {
        if (adapterId == null || !ID.matcher(adapterId).matches()) {
            throw new IllegalArgumentException("ID de adaptador inválido");
        }
        if (minecraftVersion == null || !VERSION.matcher(minecraftVersion).matches()) {
            throw new IllegalArgumentException("Versão Minecraft inválida");
        }
        if (gameGeneration == null || gameGeneration.isBlank()) {
            throw new IllegalArgumentException("Geração do jogo obrigatória");
        }
        EnumSet<VersionCapability> copy = capabilities == null || capabilities.isEmpty()
                ? EnumSet.noneOf(VersionCapability.class)
                : EnumSet.copyOf(capabilities);
        capabilities = Collections.unmodifiableSet(copy);
    }

    public boolean supports(VersionCapability capability) {
        return capabilities.contains(capability);
    }
}
