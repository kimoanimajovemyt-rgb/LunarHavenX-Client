package com.lunarhavenx.legacy;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Faz a ponte entre recomendações que podem surgir em qualquer thread e
 * alterações de GameSettings executadas exclusivamente no callback do HUD,
 * chamado pelo loop de renderização do cliente 1.8.9.
 *
 * O runtime precisa registrar um SettingsResolver compatível com seu ambiente
 * de mapeamento. Sem resolver, o controlador falha fechado e não modifica nada.
 */
public final class LegacyPerformanceController {
    public interface SettingsResolver {
        LegacyPerformanceSettingsAdapter.SettingsAccess resolve(Object minecraft) throws Exception;
    }

    public enum ProcessResult {
        IDLE, WAITING_FOR_SETTINGS, APPLIED, RESTORED, NO_CHANGE, NOT_GAME_THREAD, FAILED
    }

    private static final class Request {
        final long id;
        final AdaptivePerformanceAdvisor.Recommendation recommendation;
        Request(long id, AdaptivePerformanceAdvisor.Recommendation recommendation) {
            this.id = id;
            this.recommendation = recommendation;
        }
    }

    private final AtomicLong sequence = new AtomicLong();
    private final AtomicReference<Request> pending = new AtomicReference<Request>();
    private final AtomicReference<AdaptivePerformanceAdvisor.Recommendation> desired =
            new AtomicReference<AdaptivePerformanceAdvisor.Recommendation>();
    private final LegacyPerformanceSettingsAdapter adapter = new LegacyPerformanceSettingsAdapter();
    private volatile SettingsResolver resolver;
    private volatile Thread gameThread;

    public void setSettingsResolver(SettingsResolver resolver) {
        this.resolver = resolver;
    }

    /** Pode ser chamado por qualquer thread; apenas agenda a alteração. */
    public void request(AdaptivePerformanceAdvisor.Recommendation recommendation) {
        if (recommendation == null) throw new IllegalArgumentException("Recomendação obrigatória");
        AdaptivePerformanceAdvisor.Recommendation previous = desired.getAndSet(recommendation);
        if (previous != recommendation) {
            pending.set(new Request(sequence.incrementAndGet(), recommendation));
        }
    }

    /**
     * Deve ser chamado pelo hook GuiIngame.renderGameOverlay, no loop do cliente.
     * O primeiro callback fixa a thread proprietária; chamadas em outras threads
     * são recusadas sem tocar em GameSettings.
     */
    public ProcessResult processOnGameThread(Object minecraft) {
        if (minecraft == null) return ProcessResult.WAITING_FOR_SETTINGS;
        Thread current = Thread.currentThread();
        synchronized (this) {
            if (gameThread == null) gameThread = current;
            else if (gameThread != current) return ProcessResult.NOT_GAME_THREAD;
        }

        Request request = pending.get();
        if (request == null) return ProcessResult.IDLE;
        SettingsResolver currentResolver = resolver;
        if (currentResolver == null) return ProcessResult.WAITING_FOR_SETTINGS;

        try {
            LegacyPerformanceSettingsAdapter.SettingsAccess settings = currentResolver.resolve(minecraft);
            if (settings == null) return ProcessResult.WAITING_FOR_SETTINGS;

            ProcessResult result;
            if (request.recommendation == AdaptivePerformanceAdvisor.Recommendation.REDUCE_VISUALS) {
                LegacyPerformanceSettingsAdapter.ApplyResult applied = adapter.applyReduction(settings);
                result = applied == LegacyPerformanceSettingsAdapter.ApplyResult.APPLIED
                        ? ProcessResult.APPLIED : ProcessResult.NO_CHANGE;
            } else {
                int restored = adapter.restoreOriginal(settings);
                result = restored > 0 ? ProcessResult.RESTORED : ProcessResult.NO_CHANGE;
            }
            pending.compareAndSet(request, null);
            return result;
        } catch (Exception failure) {
            // Mantém a solicitação pendente para uma tentativa posterior; exceções
            // de reflexão não podem derrubar o loop de renderização.
            return ProcessResult.FAILED;
        }
    }

    public boolean isPending() { return pending.get() != null; }
    public boolean isReductionActive() { return adapter.isActive(); }
    public Thread getGameThread() { return gameThread; }
}
