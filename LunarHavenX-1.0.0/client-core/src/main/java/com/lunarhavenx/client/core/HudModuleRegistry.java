package com.lunarhavenx.client.core;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Registro determinístico de módulos nativos do cliente; não é um carregador de mods. */
public final class HudModuleRegistry {
    private final Map<String, HudModule> modules = new LinkedHashMap<>();

    public synchronized void register(HudModule module) {
        Objects.requireNonNull(module, "module");
        String id = normalizeId(module.id());
        if (modules.putIfAbsent(id, module) != null) {
            throw new IllegalArgumentException("Módulo HUD já registrado: " + id);
        }
    }

    public synchronized HudModule get(String id) {
        return modules.get(normalizeId(id));
    }

    public synchronized Collection<HudModule> all() {
        return Collections.unmodifiableList(modules.values().stream().toList());
    }

    public synchronized int size() {
        return modules.size();
    }

    private static String normalizeId(String id) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9._-]{1,63}")) {
            throw new IllegalArgumentException("ID de módulo inválido");
        }
        return id;
    }
}
