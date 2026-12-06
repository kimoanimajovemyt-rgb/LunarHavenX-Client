package com.lunarhavenx.legacy;

/**
 * Aplica um conjunto conservador de opções visuais e devolve apenas as opções
 * que ainda estão com o valor aplicado pelo adaptador. Acesso ao GameSettings
 * é injetado pelo runtime; esta classe não presume nomes obfuscados.
 */
public final class LegacyPerformanceSettingsAdapter {
    public interface SettingsAccess {
        int getRenderDistanceChunks();
        void setRenderDistanceChunks(int value);
        boolean isFancyGraphics();
        void setFancyGraphics(boolean value);
        int getClouds();
        void setClouds(int value);
        int getParticleSetting();
        void setParticleSetting(int value);
        int getAmbientOcclusion();
        void setAmbientOcclusion(int value);
    }

    public enum ApplyResult { APPLIED, NO_CHANGE, ALREADY_ACTIVE }

    private boolean active;
    private boolean changedRenderDistance;
    private boolean changedFancyGraphics;
    private boolean changedClouds;
    private boolean changedParticles;
    private boolean changedAmbientOcclusion;

    private int originalRenderDistance;
    private int appliedRenderDistance;
    private boolean originalFancyGraphics;
    private boolean appliedFancyGraphics;
    private int originalClouds;
    private int appliedClouds;
    private int originalParticles;
    private int appliedParticles;
    private int originalAmbientOcclusion;
    private int appliedAmbientOcclusion;

    public synchronized ApplyResult applyReduction(SettingsAccess settings) {
        if (settings == null) throw new IllegalArgumentException("SettingsAccess obrigatório");
        if (active) return ApplyResult.ALREADY_ACTIVE;

        originalRenderDistance = settings.getRenderDistanceChunks();
        originalFancyGraphics = settings.isFancyGraphics();
        originalClouds = settings.getClouds();
        originalParticles = settings.getParticleSetting();
        originalAmbientOcclusion = settings.getAmbientOcclusion();

        try {
            if (originalRenderDistance > 6) {
                appliedRenderDistance = 6;
                settings.setRenderDistanceChunks(appliedRenderDistance);
                changedRenderDistance = true;
            }
            if (originalFancyGraphics) {
                appliedFancyGraphics = false;
                settings.setFancyGraphics(appliedFancyGraphics);
                changedFancyGraphics = true;
            }
            if (originalClouds > 0) {
                appliedClouds = 0;
                settings.setClouds(appliedClouds);
                changedClouds = true;
            }
            if (originalParticles < 1) {
                appliedParticles = 1;
                settings.setParticleSetting(appliedParticles);
                changedParticles = true;
            }
            if (originalAmbientOcclusion > 0) {
                appliedAmbientOcclusion = 0;
                settings.setAmbientOcclusion(appliedAmbientOcclusion);
                changedAmbientOcclusion = true;
            }
        } catch (RuntimeException failure) {
            restoreOriginal(settings);
            throw failure;
        }

        active = changedRenderDistance || changedFancyGraphics || changedClouds
                || changedParticles || changedAmbientOcclusion;
        return active ? ApplyResult.APPLIED : ApplyResult.NO_CHANGE;
    }

    /**
     * Restaura somente valores que ainda correspondem ao valor definido por
     * este adaptador. Se o jogador mudou uma opção enquanto o modo estava ativo,
     * a alteração dele é preservada.
     */
    public synchronized int restoreOriginal(SettingsAccess settings) {
        if (settings == null) throw new IllegalArgumentException("SettingsAccess obrigatório");
        if (!active && !hasPendingChanges()) return 0;
        int restored = 0;

        if (changedRenderDistance && settings.getRenderDistanceChunks() == appliedRenderDistance) {
            settings.setRenderDistanceChunks(originalRenderDistance);
            restored++;
        }
        if (changedFancyGraphics && settings.isFancyGraphics() == appliedFancyGraphics) {
            settings.setFancyGraphics(originalFancyGraphics);
            restored++;
        }
        if (changedClouds && settings.getClouds() == appliedClouds) {
            settings.setClouds(originalClouds);
            restored++;
        }
        if (changedParticles && settings.getParticleSetting() == appliedParticles) {
            settings.setParticleSetting(originalParticles);
            restored++;
        }
        if (changedAmbientOcclusion && settings.getAmbientOcclusion() == appliedAmbientOcclusion) {
            settings.setAmbientOcclusion(originalAmbientOcclusion);
            restored++;
        }

        clearOwnership();
        return restored;
    }

    private boolean hasPendingChanges() {
        return changedRenderDistance || changedFancyGraphics || changedClouds
                || changedParticles || changedAmbientOcclusion;
    }

    private void clearOwnership() {
        active = false;
        changedRenderDistance = false;
        changedFancyGraphics = false;
        changedClouds = false;
        changedParticles = false;
        changedAmbientOcclusion = false;
    }

    public synchronized boolean isActive() { return active; }
}
