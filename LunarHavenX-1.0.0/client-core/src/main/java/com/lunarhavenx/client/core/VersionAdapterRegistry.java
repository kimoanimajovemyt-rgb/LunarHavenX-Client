package com.lunarhavenx.client.core;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registro determinístico de adaptadores, independente das APIs específicas do jogo. */
public final class VersionAdapterRegistry {
    private final Map<String, VersionAdapterDescriptor> byVersion = new LinkedHashMap<>();
    private final Map<String, VersionAdapterDescriptor> byId = new LinkedHashMap<>();

    public synchronized void register(VersionAdapterDescriptor descriptor) {
        if (descriptor == null) throw new IllegalArgumentException("Adaptador obrigatório");
        if (byVersion.containsKey(descriptor.minecraftVersion())) {
            throw new IllegalArgumentException("Já existe adaptador para " + descriptor.minecraftVersion());
        }
        if (byId.containsKey(descriptor.adapterId())) {
            throw new IllegalArgumentException("ID de adaptador duplicado: " + descriptor.adapterId());
        }
        byVersion.put(descriptor.minecraftVersion(), descriptor);
        byId.put(descriptor.adapterId(), descriptor);
    }

    public synchronized Optional<VersionAdapterDescriptor> findVersion(String minecraftVersion) {
        return Optional.ofNullable(byVersion.get(minecraftVersion));
    }

    public synchronized Optional<VersionAdapterDescriptor> findId(String adapterId) {
        return Optional.ofNullable(byId.get(adapterId));
    }

    public synchronized Collection<VersionAdapterDescriptor> all() {
        return Collections.unmodifiableList(java.util.List.copyOf(byVersion.values()));
    }

    public synchronized int size() {
        return byVersion.size();
    }
}
