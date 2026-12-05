package com.lunarhavenx.legacy;

/**
 * Decide quando recomendar ajustes visuais com base em estabilidade sustentada.
 * Não altera GameSettings: a aplicação será feita por um adaptador no thread do jogo.
 */
public final class AdaptivePerformanceAdvisor {
    public enum Recommendation { NORMAL, REDUCE_VISUALS }

    private static final long EVALUATION_INTERVAL_NS = 1000000000L;
    private static final long DEGRADE_HOLD_NS = 5000000000L;
    private static final long RECOVERY_HOLD_NS = 15000000000L;
    private static final long TRANSITION_COOLDOWN_NS = 10000000000L;
    private static final long DEGRADED_P95_TENTHS_MS = 250L;
    private static final long HEALTHY_P95_TENTHS_MS = 200L;

    private Recommendation recommendation = Recommendation.NORMAL;
    private long lastEvaluationNs;
    private long unhealthySinceNs;
    private long healthySinceNs;
    private long lastTransitionNs;

    public Recommendation update(long nowNs, int sampleCount, long p95TenthsMs, int slowFramePercent) {
        if (nowNs <= 0L || (lastEvaluationNs != 0L && nowNs - lastEvaluationNs < EVALUATION_INTERVAL_NS))
            return recommendation;
        lastEvaluationNs = nowNs;

        if (sampleCount < 30) {
            unhealthySinceNs = 0L;
            healthySinceNs = 0L;
            return recommendation;
        }

        boolean degraded = p95TenthsMs >= DEGRADED_P95_TENTHS_MS || slowFramePercent >= 15;
        boolean healthy = p95TenthsMs <= HEALTHY_P95_TENTHS_MS && slowFramePercent <= 5;

        if (recommendation == Recommendation.NORMAL) {
            healthySinceNs = 0L;
            if (!degraded) {
                unhealthySinceNs = 0L;
                return recommendation;
            }
            if (unhealthySinceNs == 0L) unhealthySinceNs = nowNs;
            if (nowNs - unhealthySinceNs >= DEGRADE_HOLD_NS && cooldownElapsed(nowNs)) {
                recommendation = Recommendation.REDUCE_VISUALS;
                lastTransitionNs = nowNs;
                unhealthySinceNs = 0L;
            }
        } else {
            unhealthySinceNs = 0L;
            if (!healthy) {
                healthySinceNs = 0L;
                return recommendation;
            }
            if (healthySinceNs == 0L) healthySinceNs = nowNs;
            if (nowNs - healthySinceNs >= RECOVERY_HOLD_NS && cooldownElapsed(nowNs)) {
                recommendation = Recommendation.NORMAL;
                lastTransitionNs = nowNs;
                healthySinceNs = 0L;
            }
        }
        return recommendation;
    }

    private boolean cooldownElapsed(long nowNs) {
        return lastTransitionNs == 0L || nowNs - lastTransitionNs >= TRANSITION_COOLDOWN_NS;
    }

    public Recommendation getRecommendation() { return recommendation; }
}
