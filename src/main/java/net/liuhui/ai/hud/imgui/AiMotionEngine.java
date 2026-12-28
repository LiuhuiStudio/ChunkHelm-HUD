package net.liuhui.ai.hud.imgui;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure-Java 2nd-order Spring Physics & Motion State Engine for LiuhuiAI Studio V5.2.
 *
 * Intentionally holds ZERO Minecraft, LWJGL, OpenGL, or Dear ImGui imports so every
 * spring curve, clamping rule, accordion interpolation, and ticker transition is
 * 100% deterministic and unit-testable on stock Temurin JRE 21.
 */
public final class AiMotionEngine {

    private static final int MAX_ACCORDION_ENTRIES = 128;
    private static final int MAX_ENTRY_APPEAR = 128;
    private static final int MAX_TICKER_ENTRIES = 64;

    private static final float POPUP_DURATION_MS = 140.0f;
    private static final float ENTRY_APPEAR_DURATION_SEC = 0.22f;
    private static final float TICKER_TRANSITION_MS = 200.0f;

    private static final AiMotionEngine INSTANCE = new AiMotionEngine();

    public static final class SpringState {
        public float pos;
        public float vel;

        public SpringState(float initialPos) {
            this.pos = Float.isFinite(initialPos) ? initialPos : 0.0f;
            this.vel = 0.0f;
        }

        public void snap(float value) {
            this.pos = Float.isFinite(value) ? value : 0.0f;
            this.vel = 0.0f;
        }

        public float step(float target, float stiffness, float damping, float rawDt) {
            float safeTarget = Float.isFinite(target) ? target : 0.0f;
            if (!Float.isFinite(this.pos) || !Float.isFinite(this.vel)) {
                this.pos = safeTarget;
                this.vel = 0.0f;
                return this.pos;
            }
            float safeStiffness = (Float.isFinite(stiffness) && stiffness > 0.0f) ? stiffness : 280.0f;
            float safeDamping = (Float.isFinite(damping) && damping >= 0.0f) ? damping : 26.0f;
            float dt = clamp(Float.isFinite(rawDt) ? rawDt : (1.0f / 60.0f), 0.0001f, 0.05f);

            int substeps = dt > 0.016f ? 3 : 1;
            float subDt = dt / substeps;
            for (int i = 0; i < substeps; i++) {
                float force = safeStiffness * (safeTarget - this.pos) - safeDamping * this.vel;
                this.vel += force * subDt;
                this.pos += this.vel * subDt;
            }

            if (!Float.isFinite(this.pos) || !Float.isFinite(this.vel)) {
                this.pos = safeTarget;
                this.vel = 0.0f;
                return this.pos;
            }
            if (Math.abs(this.pos - safeTarget) < 0.002f && Math.abs(this.vel) < 0.01f) {
                this.pos = safeTarget;
                this.vel = 0.0f;
            }
            return this.pos;
        }
    }

    public record StepTickerSample(float progress, boolean switched, String prevLabel, String activeLabel) {}

    private static final class TickerEntry {
        String activeStepId;
        String activeLabel;
        String prevLabel;
        long switchMs;
    }

    // Persistent HUD motion states
    private final SpringState railIndicatorY = new SpringState(-1.0f);
    private int railIndicatorAccent = 0;

    private final SpringState historyDrawerW = new SpringState(0.0f);
    private final SpringState rightDrawerW = new SpringState(0.0f);

    private String trackedPopupId = "";
    private long popupOpenStartMs = 0L;
    private float popupAnimProgress = 0.0f;

    private final Map<String, SpringState> accordionStates = new LinkedHashMap<>();
    private final Map<Long, Float> entryAppear = new LinkedHashMap<>();
    private final Map<String, TickerEntry> stepTickerTransition = new LinkedHashMap<>();

    public AiMotionEngine() {}

    public static AiMotionEngine get() {
        return INSTANCE;
    }

    public void reset() {
        railIndicatorY.snap(-1.0f);
        railIndicatorAccent = 0;
        historyDrawerW.snap(0.0f);
        rightDrawerW.snap(0.0f);
        trackedPopupId = "";
        popupOpenStartMs = 0L;
        popupAnimProgress = 0.0f;
        accordionStates.clear();
        entryAppear.clear();
        stepTickerTransition.clear();
    }

    // =========================================================================
    // Pure Easing & Color Helpers
    // =========================================================================

    public static float clamp(float v, float lo, float hi) {
        if (!Float.isFinite(v)) return lo;
        return Math.max(lo, Math.min(hi, v));
    }

    public static float clamp01(float v) {
        return clamp(v, 0.0f, 1.0f);
    }

    public static float easeOutCubic(float rawT) {
        float t = clamp01(rawT);
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    public static float easeOutBack(float rawT) {
        float t = clamp01(rawT);
        float c1 = 1.70158f;
        float c3 = c1 + 1.0f;
        float tm1 = t - 1.0f;
        return 1.0f + c3 * tm1 * tm1 * tm1 + c1 * tm1 * tm1;
    }

    public static float shimmerOffset(long nowMs, long periodMs) {
        long p = periodMs <= 0L ? 1800L : periodMs;
        long phase = Math.floorMod(nowMs, p);
        return phase / (float) p;
    }

    public static int lerpColorAbgr(int a, int b, float rawT) {
        float k = clamp01(rawT);
        int ar = a & 0xFF, ag = (a >>> 8) & 0xFF, ab = (a >>> 16) & 0xFF, aa = (a >>> 24) & 0xFF;
        int br = b & 0xFF, bg = (b >>> 8) & 0xFF, bb = (b >>> 16) & 0xFF, ba = (b >>> 24) & 0xFF;
        int rr = Math.round(ar + (br - ar) * k);
        int rg = Math.round(ag + (bg - ag) * k);
        int rb = Math.round(ab + (bb - ab) * k);
        int ra = Math.round(aa + (ba - aa) * k);
        return (ra << 24) | (rb << 16) | (rg << 8) | rr;
    }

    // =========================================================================
    // Persistent HUD Spring Channels
    // =========================================================================

    /**
     * Glides the left Icon Rail domain indicator vertically with subtle iOS TabBar overshoot.
     */
    public float stepRailIndicator(float targetY, float dt) {
        float safeTarget = Float.isFinite(targetY) ? targetY : 0.0f;
        if (railIndicatorY.pos < 0.0f || !Float.isFinite(railIndicatorY.pos)) {
            railIndicatorY.snap(safeTarget);
            return safeTarget;
        }
        return railIndicatorY.step(safeTarget, 340.0f, 24.0f, dt);
    }

    public int stepRailAccent(int targetAccent, float dt) {
        if (railIndicatorAccent == 0) {
            railIndicatorAccent = targetAccent;
            return targetAccent;
        }
        float safeDt = clamp(Float.isFinite(dt) ? dt : (1.0f / 60.0f), 0.0001f, 0.05f);
        float k = 1.0f - (float) Math.exp(-14.0f * safeDt);
        railIndicatorAccent = lerpColorAbgr(railIndicatorAccent, targetAccent, k);
        return railIndicatorAccent;
    }

    public float stepHistoryDrawerW(float targetW, float dt) {
        float safeTarget = Math.max(0.0f, Float.isFinite(targetW) ? targetW : 0.0f);
        float val = historyDrawerW.step(safeTarget, 280.0f, 26.0f, dt);
        return val < 0.5f && safeTarget == 0.0f ? 0.0f : Math.max(0.0f, val);
    }

    public void snapHistoryDrawerW(float w) {
        historyDrawerW.snap(Math.max(0.0f, w));
    }

    public float stepRightDrawerW(float targetW, float dt) {
        float safeTarget = Math.max(0.0f, Float.isFinite(targetW) ? targetW : 0.0f);
        float val = rightDrawerW.step(safeTarget, 280.0f, 26.0f, dt);
        return val < 0.5f && safeTarget == 0.0f ? 0.0f : Math.max(0.0f, val);
    }

    public void snapRightDrawerW(float w) {
        rightDrawerW.snap(Math.max(0.0f, w));
    }

    /**
     * Tracks floating popover entrance progress (0..1 over 140ms) whenever activePopupId changes.
     */
    public float stepPopupAnim(String activePopupId, long nowMs) {
        String id = activePopupId == null ? "" : activePopupId;
        if (id.isEmpty()) {
            trackedPopupId = "";
            popupAnimProgress = 0.0f;
            return 0.0f;
        }
        if (!id.equals(trackedPopupId)) {
            trackedPopupId = id;
            popupOpenStartMs = nowMs;
            popupAnimProgress = 0.0f;
        }
        float elapsed = Math.max(0.0f, (float) (nowMs - popupOpenStartMs));
        popupAnimProgress = clamp01(elapsed / POPUP_DURATION_MS);
        return popupAnimProgress;
    }

    public float getPopupAnimProgress() {
        return popupAnimProgress;
    }

    public static float popupScale(float progress) {
        return 0.96f + 0.04f * easeOutCubic(progress);
    }

    public static float popupSlideY(float progress, float scale) {
        return (1.0f - easeOutCubic(progress)) * 8.0f * scale;
    }

    public static float popupAlpha(float progress) {
        return clamp01(easeOutCubic(progress));
    }

    /**
     * Smoothly interpolates thinking timeline accordion height (clamped >= 0, bounded LRU map).
     */
    public float stepAccordionHeight(String keyId, float targetH, float dt) {
        String key = keyId == null ? "" : keyId;
        float safeTarget = Math.max(0.0f, Float.isFinite(targetH) ? targetH : 0.0f);
        SpringState state = accordionStates.get(key);
        if (state == null) {
            if (accordionStates.size() >= MAX_ACCORDION_ENTRIES) {
                Iterator<String> it = accordionStates.keySet().iterator();
                if (it.hasNext()) {
                    it.next();
                    it.remove();
                }
            }
            state = new SpringState(0.0f);
            accordionStates.put(key, state);
        }
        float h = state.step(safeTarget, 300.0f, 34.0f, dt);
        if (h < 0.0f) {
            state.pos = 0.0f;
            state.vel = Math.max(0.0f, state.vel);
            return 0.0f;
        }
        if (safeTarget == 0.0f && h < 0.5f && Math.abs(state.vel) < 2.0f) {
            state.snap(0.0f);
            return 0.0f;
        }
        return h;
    }

    public float getAccordionHeight(String keyId) {
        SpringState s = accordionStates.get(keyId == null ? "" : keyId);
        return s == null ? 0.0f : Math.max(0.0f, s.pos);
    }

    /**
     * Floats newly arriving feed entries upward 10dp while fading alpha 0 -> 1.
     * Map size is strictly capped at 128 entries to prevent unbounded growth.
     */
    public float stepEntryAppear(long entryId, float dt) {
        Float prev = entryAppear.get(entryId);
        float safeDt = clamp(Float.isFinite(dt) ? dt : (1.0f / 60.0f), 0.0001f, 0.05f);
        if (prev == null) {
            while (entryAppear.size() >= MAX_ENTRY_APPEAR) {
                Iterator<Long> it = entryAppear.keySet().iterator();
                if (it.hasNext()) {
                    it.next();
                    it.remove();
                } else {
                    break;
                }
            }
            float initial = clamp01(safeDt / ENTRY_APPEAR_DURATION_SEC);
            entryAppear.put(entryId, initial);
            return easeOutCubic(initial);
        }
        float next = prev >= 1.0f ? 1.0f : clamp01(prev + safeDt / ENTRY_APPEAR_DURATION_SEC);
        entryAppear.put(entryId, next);
        return easeOutCubic(next);
    }

    public int getEntryAppearMapSize() {
        return entryAppear.size();
    }

    public int getAccordionMapSize() {
        return accordionStates.size();
    }

    /**
     * Tracks active thinking step switches for a crisp 200ms vertical slide-in + cross-fade.
     */
    public StepTickerSample stepTicker(String keyId, String stepId, String label, long nowMs) {
        String key = keyId == null ? "" : keyId;
        String safeId = (stepId == null || stepId.isEmpty()) ? (label == null ? "" : label) : stepId;
        String safeLabel = label == null ? "" : label;

        TickerEntry cur = stepTickerTransition.get(key);
        if (cur == null) {
            while (stepTickerTransition.size() >= MAX_TICKER_ENTRIES) {
                Iterator<String> it = stepTickerTransition.keySet().iterator();
                if (it.hasNext()) {
                    it.next();
                    it.remove();
                } else {
                    break;
                }
            }
            cur = new TickerEntry();
            cur.activeStepId = safeId;
            cur.activeLabel = safeLabel;
            cur.prevLabel = "";
            cur.switchMs = nowMs - (long) TICKER_TRANSITION_MS;
            stepTickerTransition.put(key, cur);
            return new StepTickerSample(1.0f, false, "", safeLabel);
        }

        boolean switched = false;
        if (!safeId.equals(cur.activeStepId)) {
            cur.prevLabel = cur.activeLabel;
            cur.activeStepId = safeId;
            cur.activeLabel = safeLabel;
            cur.switchMs = nowMs;
            switched = true;
        } else if (!safeLabel.equals(cur.activeLabel)) {
            cur.activeLabel = safeLabel;
        }

        float elapsed = Math.max(0.0f, (float) (nowMs - cur.switchMs));
        float progress = clamp01(elapsed / TICKER_TRANSITION_MS);
        return new StepTickerSample(progress, switched, cur.prevLabel, cur.activeLabel);
    }
}
