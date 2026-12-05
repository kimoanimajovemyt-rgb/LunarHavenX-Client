package com.lunarhavenx.client.core;

import java.util.List;

/** Módulos de HUD nativos que o LHX Client Core disponibiliza aos adaptadores de versão. */
public final class BuiltinHudModules {
    private BuiltinHudModules() {}

    public static HudModuleRegistry createRegistry() {
        HudModuleRegistry registry = new HudModuleRegistry();
        for (HudModule module : modules()) registry.register(module);
        return registry;
    }

    public static List<HudModule> modules() {
        return List.of(
            module("fps", "FPS"),
            module("ping", "Ping"),
            module("cps", "CPS"),
            module("keystrokes", "Teclas"),
            module("coordinates", "Coordenadas"),
            module("armor", "Armadura"),
            module("effects", "Efeitos"),
            module("session", "Informações da sessão")
        );
    }

    private static HudModule module(String id, String name) {
        return new HudModule() {
            @Override public String id() { return id; }
            @Override public String displayName() { return name; }
        };
    }
}
