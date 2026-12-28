package net.liuhui.ai.hud.imgui;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiChildFlags;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiMouseButton;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import net.liuhui.ai.hud.HarnessHudState;
import net.liuhui.ai.hud.HarnessNetworking;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * V5.0 Structured Cards, Engineering Artifacts, Collapsible Tool Timeline,
 * Muse Agent Right Drawer, and Antigravity Harness Right Inspector.
 * V5.1 Elevated Cards + Crisp 1px Structural Borders + Native ImDrawList Components.
 */
public final class AiImGuiCards {

    private static final String[] PIPELINE_STAGES = {"PLAN", "OBSERVE", "DIFF", "GATE", "EXECUTE", "VERIFY", "AUDIT"};
    private static final String[] PIPELINE_LABELS_ZH = {net.liuhui.ai.hud.HudI18n.t("Plan", "规划"), net.liuhui.ai.hud.HudI18n.t("Observe", "观测"), net.liuhui.ai.hud.HudI18n.t("Diff", "差异"), net.liuhui.ai.hud.HudI18n.t("Gate", "审批"), net.liuhui.ai.hud.HudI18n.t("Run", "执行"), net.liuhui.ai.hud.HudI18n.t("Verify", "核验"), net.liuhui.ai.hud.HudI18n.t("Audit", "审计")};
    private static final String[] PIPELINE_LABELS_EN = {"Plan", "Observe", "Diff", "Gate", "Run", "Verify", "Audit"};

    private static String pipelineLabel(int i) {
        return net.liuhui.ai.hud.HudI18n.t(PIPELINE_LABELS_EN[i], PIPELINE_LABELS_ZH[i]);
    }

    private static final ImString taskTitleBuf = new ImString(256);
    private static final ImString taskMsgBuf = new ImString(1024);
    private static final ImString taskValBuf = new ImString(64);
    private static final ImString taskSustainBuf = new ImString(32);
    private static String lastSyncedTaskFormKey = "";

    // Hold-to-Approve state (0.8s progress fill on HIGH risk proposals)
    private static String activeHoldId = "";
    private static long activeHoldStartMs = 0L;
    private static boolean holdCompletedThisPress = false;

    // Animated toggle switches for Agent tasks (smooth sliding interpolation)
    private static final Map<String, Float> taskToggleAnim = new HashMap<>();

    private AiImGuiCards() {}

    static void resetHoldState() {
        activeHoldId = "";
        activeHoldStartMs = 0L;
        holdCompletedThisPress = false;
    }

    /** H05: Clear static ImString buffers on disconnect/rejoin so task forms never leak across sessions! */
    public static void resetTaskFormBuffers() {
        taskTitleBuf.set("");
        taskMsgBuf.set("");
        taskValBuf.set("");
        taskSustainBuf.set("");
        lastSyncedTaskFormKey = "";
        taskToggleAnim.clear();
        resetHoldState();
    }

    // =========================================================================
    // 1. Dynamic Morphing Thinking Ticker + Smooth Accordion Step Timeline
    // =========================================================================

    /**
     * Pure-Java selector: picks the latest RUNNING step if any exists, otherwise the last step.
     * Returns -1 when steps is null or empty.
     */
    public static int selectActiveThinkingStepIndex(List<HarnessHudState.StageStepItem> steps) {
        if (steps == null || steps.isEmpty()) return -1;
        for (int i = steps.size() - 1; i >= 0; i--) {
            HarnessHudState.StageStepItem sp = steps.get(i);
            if (sp != null && sp.isRunning()) return i;
        }
        return steps.size() - 1;
    }

    /**
     * Pure-Java helper returning the active thinking step for the live morphing ticker bar.
     */
    public static HarnessHudState.StageStepItem selectActiveThinkingStep(List<HarnessHudState.StageStepItem> steps) {
        int idx = selectActiveThinkingStepIndex(steps);
        return idx < 0 ? null : steps.get(idx);
    }

    public static String categoryLabelCn(String category) {
        if (category == null) return net.liuhui.ai.hud.HudI18n.t("Tool", "工具");
        return switch (category.trim().toUpperCase(Locale.ROOT)) {
            case "THINKING", "THINK", "REASON", "PLAN" -> net.liuhui.ai.hud.HudI18n.t("Thinking", "思考");
            case "SEARCH", "READ", "OBSERVE", "LOOKUP" -> net.liuhui.ai.hud.HudI18n.t("Search", "检索");
            case "SUBAGENT", "AGENT", "DELEGATE" -> net.liuhui.ai.hud.HudI18n.t("Sub-Agent", "子代理");
            default -> net.liuhui.ai.hud.HudI18n.t("Tool", "工具");
        };
    }

    private static int categoryAccentColor(String category) {
        if (category == null) return AiImGuiTheme.ACCENT_HARNESS;
        return switch (category.trim().toUpperCase(Locale.ROOT)) {
            case "THINKING", "THINK", "REASON", "PLAN" -> AiImGuiTheme.ACCENT_AGENT;
            case "SEARCH", "READ", "OBSERVE", "LOOKUP" -> AiImGuiTheme.ACCENT_CHAT;
            case "SUBAGENT", "AGENT", "DELEGATE" -> AiImGuiTheme.ACCENT_GOLD_GATE;
            default -> AiImGuiTheme.ACCENT_HARNESS;
        };
    }

    private static String formatStepSeconds(long ms) {
        if (ms <= 0L) return "";
        if (ms < 100L) return ms + "ms";
        return String.format(Locale.US, "%.1fs", ms / 1000.0);
    }

    static void renderCollapsibleStepTimeline(
            String keyId, List<HarnessHudState.StageStepItem> steps,
            boolean isLive, boolean defaultExpanded, float contentW, float s, long now,
            boolean expandedState, Runnable onToggle
    ) {
        renderCollapsibleStepTimeline(keyId, steps, isLive, defaultExpanded, contentW, s, now,
                expandedState, onToggle, ImGui.getIO().getDeltaTime());
    }

    static void renderCollapsibleStepTimeline(
            String keyId, List<HarnessHudState.StageStepItem> steps,
            boolean isLive, boolean defaultExpanded, float contentW, float s, long now,
            boolean expandedState, Runnable onToggle, float dt
    ) {
        if (steps == null || steps.isEmpty()) return;
        float cardW = Math.max(140.0f, contentW);
        int totalSteps = steps.size();
        int doneCnt = 0;
        long totalMs = 0L;
        boolean anyFailed = false;
        for (HarnessHudState.StageStepItem sp : steps) {
            if (sp.isDone()) doneCnt++;
            if (sp.isFailed()) anyFailed = true;
            totalMs = Math.max(totalMs, sp.elapsedMs());
        }

        int activeIdx = selectActiveThinkingStepIndex(steps);
        HarnessHudState.StageStepItem activeStep = activeIdx >= 0 ? steps.get(activeIdx) : steps.get(totalSteps - 1);
        int displayStepNum = Math.min(totalSteps, Math.max(1, activeStep.isRunning() ? activeIdx + 1 : doneCnt));
        if (displayStepNum <= 0) displayStepNum = activeIdx + 1;

        ImDrawList dl = ImGui.getWindowDrawList();
        float headerH = Math.round(34.0f * s);
        float rounding = 10.0f * s;
        ImVec2 hp = ImGui.getCursorScreenPos();
        float padX = 12.0f * s;

        ImGui.pushID("tl_" + keyId);
        boolean clicked = ImGui.invisibleButton("##tl_hdr", cardW, headerH);
        boolean hov = ImGui.isItemHovered();
        if (clicked && onToggle != null) onToggle.run();

        int bgCol = hov ? AiImGuiTheme.SURF_3_CARD_ALT : AiImGuiTheme.SURF_3_CARD;
        int hdrBorder = isLive
                ? AiImGuiTheme.lerpColor(AiImGuiTheme.CARD_BORDER, AiImGuiTheme.ACCENT_HARNESS, 0.35f)
                : AiImGuiTheme.CARD_BORDER;
        AiImGuiTheme.drawCardSurface(dl, hp.x, hp.y, cardW, headerH, rounding, bgCol, hdrBorder, true);

        // Live traveling shimmer sheen across active thinking ticker bar
        if (isLive) {
            AiImGuiTheme.drawShimmerSweep(dl, hp.x, hp.y, cardW, headerH, rounding,
                    categoryAccentColor(activeStep.category()), now);
        }

        // Left orbital spark icon (rotating/pulsing when live, calm star when complete)
        float iconCx = hp.x + padX + 7.0f * s;
        float iconCy = hp.y + headerH * 0.5f;
        int sparkCol = anyFailed ? AiImGuiTheme.STATE_ERR
                : (isLive ? categoryAccentColor(activeStep.category()) : AiImGuiTheme.TEXT_MUTED);
        if (isLive) {
            float orbitAng = (float) (now * 0.0045);
            float pulse = 0.60f + 0.40f * (float) Math.sin(now * 0.007);
            dl.addCircle(iconCx, iconCy, 7.2f * s, AiImGuiTheme.withAlpha(sparkCol, Math.round(pulse * 85)), 18, 1.1f);
            float ox = iconCx + (float) Math.cos(orbitAng) * 7.2f * s;
            float oy = iconCy + (float) Math.sin(orbitAng) * 7.2f * s;
            dl.addCircleFilled(ox, oy, Math.max(1.5f, 1.9f * s), sparkCol, 10);
            AiImGuiTheme.drawIconAgentSpark(dl, iconCx, iconCy, 5.2f * s,
                    AiImGuiTheme.lerpColor(sparkCol, 0xFFFFFFFF, 0.35f));
        } else {
            AiImGuiTheme.drawIconAgentSpark(dl, iconCx, iconCy, 5.0f * s,
                    anyFailed ? AiImGuiTheme.STATE_ERR : AiImGuiTheme.ACCENT_AGENT);
        }

        // Right side: live elapsed counter + progress badge + clickable chevron
        AiImGuiRuntime.get().pushCaptionFont();
        float chevX = hp.x + cardW - 15.0f * s;
        float badgeRightX = chevX - 14.0f * s;
        float labelStartX = iconCx + 15.0f * s;
        float rightUsedW = 28.0f * s;

        if (isLive) {
            String stepBadge = net.liuhui.ai.hud.HudI18n.t("Step ", "第 ") + displayStepNum + "/" + totalSteps + net.liuhui.ai.hud.HudI18n.t(" steps", " 步");
            ImVec2 bs = ImGui.calcTextSize(stepBadge);
            float bw = bs.x + 12.0f * s;
            float bh = Math.round(20.0f * s);
            float bx = badgeRightX - bw;
            float by = hp.y + (headerH - bh) * 0.5f;
            dl.addRectFilled(bx, by, bx + bw, by + bh,
                    AiImGuiTheme.withAlpha(sparkCol, 34), bh * 0.5f);
            dl.addRect(bx, by, bx + bw, by + bh,
                    AiImGuiTheme.withAlpha(sparkCol, 90), bh * 0.5f, 0, 1.0f);
            dl.addText(bx + 6.0f * s, by + (bh - bs.y) * 0.5f,
                    AiImGuiTheme.TEXT_PRIMARY, stepBadge);

            String elapsedTxt = String.format(Locale.US, "%.1fs", Math.max(0.0, totalMs / 1000.0));
            ImVec2 es = ImGui.calcTextSize(elapsedTxt);
            float ex = bx - es.x - 10.0f * s;
            if (ex > labelStartX + 40.0f * s) {
                dl.addText(ex, hp.y + (headerH - es.y) * 0.5f, AiImGuiTheme.TEXT_MUTED, elapsedTxt);
                rightUsedW = (hp.x + cardW) - ex + 10.0f * s;
            } else {
                rightUsedW = (hp.x + cardW) - bx + 10.0f * s;
            }
        }

        // Clipped header text area (dynamic vertical slide-in + cross-fade while live!)
        float clipRight = hp.x + cardW - rightUsedW;
        dl.pushClipRect(labelStartX, hp.y + 2.0f * s, Math.max(labelStartX + 10.0f, clipRight), hp.y + headerH - 2.0f * s, true);
        if (isLive) {
            String activeLbl = AiImGuiStudio.displayText(activeStep.label().isEmpty() ? net.liuhui.ai.hud.HudI18n.t("Thinking...", "正在思考...") : activeStep.label());
            AiMotionEngine.StepTickerSample sample = AiMotionEngine.get().stepTicker(keyId, activeStep.stepId(), activeLbl, now);
            float eased = AiMotionEngine.easeOutCubic(sample.progress());
            float slideDist = 11.0f * s;

            if (sample.progress() < 0.999f && !sample.prevLabel().isEmpty() && !sample.prevLabel().equals(sample.activeLabel())) {
                String oldTxt = AiImGuiStudio.clipTextToWidth(sample.prevLabel(), Math.max(40.0f, clipRight - labelStartX - 4.0f));
                ImVec2 os = ImGui.calcTextSize(oldTxt);
                int oldCol = AiImGuiTheme.scaleAlpha(AiImGuiTheme.TEXT_SECONDARY, 1.0f - eased);
                dl.addText(labelStartX, hp.y + (headerH - os.y) * 0.5f - eased * slideDist, oldCol, oldTxt);
            }
            String curTxt = AiImGuiStudio.clipTextToWidth(sample.activeLabel(), Math.max(40.0f, clipRight - labelStartX - 4.0f));
            ImVec2 cs = ImGui.calcTextSize(curTxt);
            int curCol = anyFailed ? AiImGuiTheme.DIFF_DEL_TXT
                    : AiImGuiTheme.scaleAlpha(AiImGuiTheme.TEXT_PRIMARY, sample.progress() < 0.999f ? eased : 1.0f);
            dl.addText(labelStartX, hp.y + (headerH - cs.y) * 0.5f + (1.0f - eased) * slideDist, curCol, curTxt);
        } else {
            double secs = Math.max(0.0, totalMs / 1000.0);
            String hdrText = String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("Thought %.1fs · Completed in %d steps", "已思考 %.1fs · 完成 %d 个步骤"), secs, totalSteps);
            ImVec2 ts = ImGui.calcTextSize(hdrText);
            dl.addText(labelStartX, hp.y + (headerH - ts.y) * 0.5f,
                    anyFailed ? AiImGuiTheme.DIFF_DEL_TXT : AiImGuiTheme.TEXT_SECONDARY, hdrText);
        }
        dl.popClipRect();

        AiImGuiTheme.drawIconChevron(dl, chevX, iconCy,
                4.3f * s, expandedState ? 0 : 1, AiImGuiTheme.TEXT_MUTED, Math.max(1.2f, 1.3f * s));
        AiImGuiRuntime.get().popFontSafe();

        // Smooth accordion height animation (works BOTH while thinking AND after completion!)
        AiImGuiRuntime.get().pushCaptionFont();
        float lineH = ImGui.getTextLineHeight();
        float targetContentH = 16.0f * s;
        for (int i = 0; i < totalSteps; i++) {
            HarnessHudState.StageStepItem sp = steps.get(i);
            targetContentH += Math.max(20.0f * s, lineH + 8.0f * s);
            if (!sp.detail().isEmpty()) {
                targetContentH += lineH + 3.0f * s;
            }
            if (i + 1 < totalSteps) {
                targetContentH += 5.0f * s;
            }
        }
        AiImGuiRuntime.get().popFontSafe();

        float animH = AiMotionEngine.get().stepAccordionHeight(keyId, expandedState ? targetContentH : 0.0f, dt);
        if (animH > 1.5f) {
            ImGui.dummy(0.0f, 3.0f * s);
            ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_CODE_BG);
            ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, rounding);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 12.0f * s, 8.0f * s);
            ImGui.beginChild("##tl_body_" + keyId, cardW, animH,
                    ImGuiChildFlags.AlwaysUseWindowPadding,
                    ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);

            ImDrawList bdl = ImGui.getWindowDrawList();
            float winX = ImGui.getWindowPosX();
            float spineX = winX + 19.0f * s;
            float spineTop = ImGui.getCursorScreenPosY() + 9.0f * s;
            float lastDotY = spineTop;

            AiImGuiRuntime.get().pushCaptionFont();
            float innerLineH = ImGui.getTextLineHeight();
            float rowRightX = winX + cardW - 12.0f * s;

            // Pre-compute spine line behind dots
            float probeY = spineTop;
            if (totalSteps > 1) {
                for (int i = 0; i < totalSteps - 1; i++) {
                    HarnessHudState.StageStepItem sp = steps.get(i);
                    probeY += Math.max(20.0f * s, innerLineH + 8.0f * s);
                    if (!sp.detail().isEmpty()) probeY += innerLineH + 3.0f * s;
                    probeY += 5.0f * s;
                }
                bdl.addLine(spineX, spineTop, spineX, probeY,
                        AiImGuiTheme.withAlpha(isLive ? AiImGuiTheme.ACCENT_HARNESS : AiImGuiTheme.TEXT_MUTED, 70),
                        Math.max(1.0f, 1.3f * s));
            }

            for (int i = 0; i < totalSteps; i++) {
                HarnessHudState.StageStepItem sp = steps.get(i);
                ImVec2 rp = ImGui.getCursorScreenPos();
                float rowH = Math.max(20.0f * s, innerLineH + 8.0f * s);
                float dotY = rp.y + rowH * 0.5f;
                lastDotY = dotY;

                int sCol = sp.isFailed() ? AiImGuiTheme.STATE_ERR
                        : (sp.isDone() ? AiImGuiTheme.STATE_OK : AiImGuiTheme.ACCENT_HARNESS);
                bdl.addCircleFilled(spineX, dotY, 6.6f * s, AiImGuiTheme.SURF_CODE_BG, 14);
                if (sp.isDone()) {
                    bdl.addCircleFilled(spineX, dotY, 5.8f * s, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_OK, 38), 14);
                    AiImGuiTheme.drawIconCheck(bdl, spineX, dotY, 3.8f * s, AiImGuiTheme.STATE_OK, Math.max(1.1f, 1.35f * s));
                } else if (sp.isFailed()) {
                    bdl.addCircleFilled(spineX, dotY, 5.8f * s, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_ERR, 40), 14);
                    AiImGuiTheme.drawIconClose(bdl, spineX, dotY, 3.5f * s, AiImGuiTheme.STATE_ERR, Math.max(1.1f, 1.35f * s));
                } else {
                    float spin = (float) (now * 0.008 + i);
                    bdl.pathClear();
                    bdl.pathArcTo(spineX, dotY, 5.2f * s, spin, spin + (float) (Math.PI * 1.35), 14);
                    bdl.pathStroke(sCol, 0, Math.max(1.2f, 1.5f * s));
                    bdl.addCircleFilled(spineX, dotY, 2.0f * s, sCol, 10);
                }

                // Category pill (思考 / 检索 / 工具 / 子代理)
                String catLbl = categoryLabelCn(sp.category());
                int catCol = categoryAccentColor(sp.category());
                ImVec2 catSz = ImGui.calcTextSize(catLbl);
                float pillW = catSz.x + 10.0f * s;
                float pillH = Math.max(15.0f * s, innerLineH + 2.0f * s);
                float pillX = winX + 33.0f * s;
                float pillY = dotY - pillH * 0.5f;
                bdl.addRectFilled(pillX, pillY, pillX + pillW, pillY + pillH,
                        AiImGuiTheme.withAlpha(catCol, 32), 5.0f * s);
                bdl.addText(pillX + 5.0f * s, pillY + (pillH - catSz.y) * 0.5f, catCol, catLbl);

                // Right-aligned elapsed time ("0.3s")
                String elapsed = formatStepSeconds(sp.elapsedMs());
                float lblRightBound = rowRightX;
                if (!elapsed.isEmpty()) {
                    ImVec2 es = ImGui.calcTextSize(elapsed);
                    float ex = rowRightX - es.x;
                    bdl.addText(ex, dotY - es.y * 0.5f, AiImGuiTheme.TEXT_MUTED, elapsed);
                    lblRightBound = ex - 10.0f * s;
                }

                // Step label
                float textX = pillX + pillW + 8.0f * s;
                String lbl = AiImGuiStudio.clipTextToWidth(
                        AiImGuiStudio.displayText(sp.label()),
                        Math.max(40.0f, lblRightBound - textX));
                int txtCol = sp.isFailed() ? AiImGuiTheme.DIFF_DEL_TXT
                        : (sp.isRunning() ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_SECONDARY);
                bdl.addText(textX, dotY - innerLineH * 0.5f, txtCol, lbl);

                ImGui.dummy(cardW - 24.0f * s, rowH);
                if (!sp.detail().isEmpty()) {
                    String det = AiImGuiStudio.clipTextToWidth(
                            AiImGuiStudio.displayText(sp.detail()),
                            Math.max(40.0f, rowRightX - textX));
                    bdl.addText(textX, rp.y + rowH + 1.0f * s, AiImGuiTheme.TEXT_MUTED, det);
                    ImGui.dummy(cardW - 24.0f * s, innerLineH + 3.0f * s);
                }
                if (i + 1 < totalSteps) {
                    ImGui.dummy(0.0f, 5.0f * s);
                }
            }
            AiImGuiRuntime.get().popFontSafe();
            ImGui.endChild();
            float bodyAlpha = AiMotionEngine.clamp01(animH / Math.max(12.0f, targetContentH));
            ImGui.getWindowDrawList().addRect(
                    ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                    ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                    AiImGuiTheme.scaleAlpha(AiImGuiTheme.CARD_BORDER, bodyAlpha), rounding, 0, 1.0f);
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(1);
        }
        ImGui.popID();
    }

    // =========================================================================
    // 2. Four Structured Engineering Artifact Cards
    // =========================================================================

    static void renderArtifactCard(
            HarnessHudState st, HarnessHudState.ArtifactItem art, int idx, float contentW, float s, long now, float dt
    ) {
        if (art == null) return;
        ImGui.pushID("art_" + idx + "_" + art.type());
        switch (art.type()) {
            case "SERVER_DIAGNOSTIC" -> renderServerDiagnosticCard(art, contentW, s);
            case "SELECTION_PREFLIGHT" -> renderSelectionPreflightCard(art, contentW, s);
            case "DIFF_APPROVAL" -> renderDiffApprovalCard(st, art, contentW, s, now);
            case "AUDIT_ROLLBACK" -> renderAuditRollbackCard(st, art, contentW, s);
            default -> renderGenericArtifactCard(art, contentW, s);
        }
        ImGui.popID();
    }

    private static void renderServerDiagnosticCard(HarnessHudState.ArtifactItem art, float contentW, float s) {
        float cardW = Math.max(180.0f, contentW);
        ImVec2 start = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##diag_" + art.auditId(), cardW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);

        AiImGuiTheme.drawSpecularTopEdge(dl, start.x, start.y, cardW, 14.0f * s, AiImGuiTheme.SPECULAR_TOP_EDGE);

        // Header
        AiImGuiRuntime.get().pushBoldFont();
        AiImGuiStudio.textColoredSafe(
                AiImGuiTheme.redF(AiImGuiTheme.ACCENT_HARNESS),
                AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_HARNESS),
                AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_HARNESS),
                1.0f, art.title().isEmpty() ? net.liuhui.ai.hud.HudI18n.t("Server Health & Hotspots", "服务器健康与热点诊断") : AiImGuiStudio.displayText(art.title()));
        AiImGuiRuntime.get().popFontSafe();

        // Key metrics row
        double tps = art.tps1m();
        double p50 = art.msptP50();
        double p95 = art.msptP95();
        if (tps >= 0.0 || p50 >= 0.0) {
            ImGui.dummy(0, 4.0f * s);
            AiImGuiRuntime.get().pushTitleFont();
            int tpsCol = tps >= 18.5 ? AiImGuiTheme.STATE_OK : (tps >= 15.0 ? AiImGuiTheme.ACCENT_GOLD_GATE : AiImGuiTheme.STATE_ERR);
            AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(tpsCol), AiImGuiTheme.greenF(tpsCol), AiImGuiTheme.blueF(tpsCol), 1.0f,
                    tps >= 0.0 ? String.format(Locale.US, "%.1f TPS", tps) : "— TPS");
            AiImGuiRuntime.get().popFontSafe();
            ImGui.sameLine(0, 18.0f * s);
            AiImGuiRuntime.get().pushCaptionFont();
            AiImGuiStudio.textDisabledSafe(String.format(Locale.US, "MSPT P50 %.1fms  ·  P95 %.1fms",
                    Math.max(0.0, p50), Math.max(0.0, p95)));
            AiImGuiRuntime.get().popFontSafe();

            // 3-color MSPT health bar (<=35 emerald, 35..48 gold, >48 rose)
            float barW = Math.max(80.0f, ImGui.getContentRegionAvailX());
            float barH = Math.max(5.0f, 7.0f * s);
            ImVec2 bp = ImGui.getCursorScreenPos();
            ImDrawList cdl = ImGui.getWindowDrawList();
            cdl.addRectFilled(bp.x, bp.y, bp.x + barW, bp.y + barH, AiImGuiTheme.SURF_CODE_BG, barH * 0.5f);
            float fillRatio = AiImGuiTheme.clamp((float) (Math.max(0.0, p50) / 60.0), 0.04f, 1.0f);
            int barCol = p50 <= 35.0 ? AiImGuiTheme.STATE_OK : (p50 <= 48.0 ? AiImGuiTheme.ACCENT_GOLD_GATE : AiImGuiTheme.STATE_ERR);
            cdl.addRectFilled(bp.x, bp.y, bp.x + barW * fillRatio, bp.y + barH, barCol, barH * 0.5f);
            // 35ms and 48ms markers
            cdl.addLine(bp.x + barW * (35.0f / 60.0f), bp.y - 1.0f, bp.x + barW * (35.0f / 60.0f), bp.y + barH + 1.0f,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.TEXT_MUTED, 140), 1.0f);
            cdl.addLine(bp.x + barW * (48.0f / 60.0f), bp.y - 1.0f, bp.x + barW * (48.0f / 60.0f), bp.y + barH + 1.0f,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.TEXT_MUTED, 140), 1.0f);
            ImGui.dummy(barW, barH + 6.0f * s);
        }

        if (!art.summary().isEmpty()) {
            AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(art.summary()));
        }
        if (!art.hotspots().isEmpty()) {
            ImGui.dummy(0, 4.0f * s);
            AiImGuiRuntime.get().pushCaptionFont();
            AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Top Hotspots", "Top 热点"));
            for (String h : art.hotspots()) {
                AiImGuiStudio.textColoredSafe(
                        AiImGuiTheme.redF(AiImGuiTheme.TEXT_SECONDARY),
                        AiImGuiTheme.greenF(AiImGuiTheme.TEXT_SECONDARY),
                        AiImGuiTheme.blueF(AiImGuiTheme.TEXT_SECONDARY),
                        1.0f, "• " + AiImGuiStudio.displayText(h));
            }
            AiImGuiRuntime.get().popFontSafe();
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    private static void renderSelectionPreflightCard(HarnessHudState.ArtifactItem art, float contentW, float s) {
        float cardW = Math.max(180.0f, contentW);
        ImVec2 start = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##pref_" + art.title(), cardW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);
        AiImGuiTheme.drawSpecularTopEdge(dl, start.x, start.y, cardW, 14.0f * s, AiImGuiTheme.SPECULAR_TOP_EDGE);

        AiImGuiRuntime.get().pushBoldFont();
        AiImGuiStudio.textColoredSafe(
                AiImGuiTheme.redF(AiImGuiTheme.ACCENT_CHAT),
                AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_CHAT),
                AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_CHAT),
                1.0f, art.title().isEmpty() ? net.liuhui.ai.hud.HudI18n.t("Selection Preflight Stats", "建筑选区预检统计") : AiImGuiStudio.displayText(art.title()));
        AiImGuiRuntime.get().popFontSafe();

        AiImGuiRuntime.get().pushCaptionFont();
        String meta = (art.selectionBounds().isEmpty() ? "" : art.selectionBounds() + "  ·  ")
                + String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("%,d blocks", "%,d 方块"), art.selectionVolume());
        AiImGuiStudio.textDisabledSafe(AiImGuiStudio.displayText(meta));
        AiImGuiRuntime.get().popFontSafe();

        if (!art.summary().isEmpty()) {
            AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(art.summary()));
        }

        // Top-6 proportional stacked block color bar
        List<HarnessHudState.BlockShareItem> shares = art.blockShares();
        if (!shares.isEmpty()) {
            int maxShow = Math.min(6, shares.size());
            double sum = 0.0;
            for (int i = 0; i < maxShow; i++) sum += Math.max(0.1, shares.get(i).percent());
            float barW = Math.max(100.0f, ImGui.getContentRegionAvailX());
            float barH = Math.max(8.0f, 10.0f * s);
            ImVec2 bp = ImGui.getCursorScreenPos();
            ImDrawList cdl = ImGui.getWindowDrawList();
            cdl.addRectFilled(bp.x, bp.y, bp.x + barW, bp.y + barH, AiImGuiTheme.SURF_CODE_BG, barH * 0.5f);
            float curX = bp.x;
            for (int i = 0; i < maxShow; i++) {
                HarnessHudState.BlockShareItem bs = shares.get(i);
                float segW = (float) (barW * (Math.max(0.1, bs.percent()) / Math.max(0.1, sum)));
                float endX = (i == maxShow - 1) ? (bp.x + barW) : Math.min(bp.x + barW, curX + segW);
                cdl.addRectFilled(curX, bp.y, Math.max(curX + 2.0f, endX - 1.5f), bp.y + barH, bs.colorAbgr(), 2.0f * s);
                curX = endX;
            }
            ImGui.dummy(barW, barH + 8.0f * s);

            AiImGuiRuntime.get().pushCaptionFont();
            for (int i = 0; i < maxShow; i++) {
                HarnessHudState.BlockShareItem bs = shares.get(i);
                ImVec2 lp = ImGui.getCursorScreenPos();
                cdl.addCircleFilled(lp.x + 5.0f * s, lp.y + 7.0f * s, 3.5f * s, bs.colorAbgr(), 10);
                ImGui.setCursorPosX(ImGui.getCursorPosX() + 14.0f * s);
                AiImGuiStudio.textDisabledSafe(String.format(Locale.US, "%s  %.1f%%", AiImGuiStudio.displayText(bs.blockName()), bs.percent()));
            }
            AiImGuiRuntime.get().popFontSafe();
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    private static void renderDiffApprovalCard(
            HarnessHudState st, HarnessHudState.ArtifactItem art, float contentW, float s, long now
    ) {
        float cardW = Math.max(180.0f, contentW);
        boolean highRisk = art.isHighRisk();
        boolean truncated = art.truncated();
        long turnId = art.turnId();
        if (turnId > 0L) st.notePlanDisplayed(turnId, now);
        boolean spawnGuarded = turnId > 0L && st.isPlanSpawnGuarded(turnId, now);

        int badgeCol = highRisk ? AiImGuiTheme.ACCENT_GOLD_GATE : AiImGuiTheme.ACCENT_HARNESS;
        ImVec2 start = ImGui.getCursorScreenPos();
        ImDrawList outerDl = ImGui.getWindowDrawList();

        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##diff_" + art.proposalId() + "_" + turnId, cardW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);
        AiImGuiTheme.drawSpecularTopEdge(outerDl, start.x, start.y, cardW, 14.0f * s,
                AiImGuiTheme.withAlpha(badgeCol, 70));

        // Risk header
        AiImGuiRuntime.get().pushBoldFont();
        AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(badgeCol), AiImGuiTheme.greenF(badgeCol), AiImGuiTheme.blueF(badgeCol), 1.0f,
                (highRisk ? net.liuhui.ai.hud.HudI18n.t("High-Risk Proposal · ", "高风险变更提案 · ") : net.liuhui.ai.hud.HudI18n.t("Change Proposal · ", "变更审批提案 · "))
                        + (art.title().isEmpty() ? net.liuhui.ai.hud.HudI18n.t("Pending Review", "待核准") : AiImGuiStudio.displayText(art.title())));
        AiImGuiRuntime.get().popFontSafe();

        if (!art.summary().isEmpty()) {
            AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(art.summary()));
        }

        if (truncated) {
            AiImGuiRuntime.get().pushCaptionFont();
            AiImGuiStudio.textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.STATE_ERR),
                    AiImGuiTheme.greenF(AiImGuiTheme.STATE_ERR),
                    AiImGuiTheme.blueF(AiImGuiTheme.STATE_ERR),
                    1.0f, net.liuhui.ai.hud.HudI18n.t("Diff was truncated; approval locked for safety", "差异内容不完整（已截断），为防误操作已锁定批准按钮"));
            AiImGuiRuntime.get().popFontSafe();
        }

        // Red/Green Diff block
        if (!art.diffRemoved().isEmpty() || !art.diffAdded().isEmpty()) {
            ImGui.dummy(0, 4.0f * s);
            ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_CODE_BG);
            ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 10.0f * s);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10.0f * s, 8.0f * s);
            ImGui.beginChild("##diff_lines_" + turnId, 0.0f, 0.0f,
                    ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                    ImGuiWindowFlags.NoScrollbar);
            // V5.4.4 Dot P1-13: Wrap long DIFF_APPROVAL commands across lines so narrow viewports never clip parameters!
            float dw = Math.max(80.0f, ImGui.getContentRegionAvailX());
            AiImGuiRuntime.get().pushCaptionFont();
            ImGui.pushTextWrapPos(ImGui.getCursorPosX() + dw - 6.0f * s);
            for (String rm : art.diffRemoved()) {
                AiImGuiStudio.textColoredSafe(
                        AiImGuiTheme.redF(AiImGuiTheme.DIFF_DEL_TXT),
                        AiImGuiTheme.greenF(AiImGuiTheme.DIFF_DEL_TXT),
                        AiImGuiTheme.blueF(AiImGuiTheme.DIFF_DEL_TXT),
                        1.0f, "- " + AiImGuiStudio.displayText(rm));
            }
            for (String ad : art.diffAdded()) {
                AiImGuiStudio.textColoredSafe(
                        AiImGuiTheme.redF(AiImGuiTheme.DIFF_ADD_TXT),
                        AiImGuiTheme.greenF(AiImGuiTheme.DIFF_ADD_TXT),
                        AiImGuiTheme.blueF(AiImGuiTheme.DIFF_ADD_TXT),
                        1.0f, "+ " + AiImGuiStudio.displayText(ad));
            }
            ImGui.popTextWrapPos();
            AiImGuiRuntime.get().popFontSafe();
            ImGui.endChild();
            ImGui.getWindowDrawList().addRect(
                    ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                    ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                    AiImGuiTheme.CARD_BORDER, 10.0f * s, 0, 1.0f);
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(1);
        }

        ImGui.dummy(0, 6.0f * s);
        String decision = turnId > 0L ? st.getPlanDecisionState(turnId) : "";
        boolean escalated = art.escalated() || (!art.proposalId().isEmpty() && st.isProposalEscalated(art.proposalId()));
        if (!decision.isEmpty()) {
            AiImGuiRuntime.get().pushCaptionFont();
            int c = "APPROVED".equals(decision) ? AiImGuiTheme.STATE_OK : AiImGuiTheme.TEXT_MUTED;
            AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(c), AiImGuiTheme.greenF(c), AiImGuiTheme.blueF(c), 1.0f,
                    "APPROVED".equals(decision) ? net.liuhui.ai.hud.HudI18n.t("Approved — waiting for server execution", "已提交批准，等待服务端执行与核验") : net.liuhui.ai.hud.HudI18n.t("Proposal discarded", "已放弃此提案"));
            AiImGuiRuntime.get().popFontSafe();
        } else if (st.isHarnessRestricted()) {
            // BUILDER_SENIOR read-only preview + forward to online ADMIN
            if (escalated) {
                AiImGuiRuntime.get().pushCaptionFont();
                AiImGuiStudio.textColoredSafe(
                        AiImGuiTheme.redF(AiImGuiTheme.STATE_OK),
                        AiImGuiTheme.greenF(AiImGuiTheme.STATE_OK),
                        AiImGuiTheme.blueF(AiImGuiTheme.STATE_OK),
                        1.0f, net.liuhui.ai.hud.HudI18n.t("Escalated to online admins", "已提交给在线管理员审批"));
                AiImGuiRuntime.get().popFontSafe();
            } else {
                ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_GOLD_GATE, 56));
                ImGui.pushStyleColor(ImGuiCol.ButtonHovered, AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_GOLD_GATE, 96));
                if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Escalate to Admin##esc_", "提交给在线管理员##esc_") + art.proposalId())) {
                    HarnessNetworking.sendEscalateProposal(art.proposalId(), turnId, art.sessionId(), art.generation());
                }
                ImGui.popStyleColor(2);
            }
        } else {
            // V5.4.3 Dot P1-1: ADMIN approval bar refuses when truncated OR empty visible diff lines; 400ms spawn guard; 0.8s Hold on HIGH risk!
            boolean hasVisibleSteps = !art.diffAdded().isEmpty() || !art.diffRemoved().isEmpty();
            boolean canApprove = !truncated && hasVisibleSteps && !spawnGuarded && turnId > 0L;
            if (highRisk) {
                String holdKey = "diff_" + turnId + "_" + art.proposalId();
                float bw = Math.round(188.0f * s);
                float bh = Math.round(32.0f * s);
                ImVec2 bp = ImGui.getCursorScreenPos();
                ImDrawList bdl = ImGui.getWindowDrawList();
                ImGui.beginDisabled(!canApprove);
                ImGui.invisibleButton("##hold_" + holdKey, bw, bh);
                boolean active = ImGui.isItemActive();
                boolean hov = ImGui.isItemHovered();
                if (!ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                    holdCompletedThisPress = false;
                    if (holdKey.equals(activeHoldId)) {
                        activeHoldId = "";
                    }
                }
                float progress = 0.0f;
                if (canApprove && active && !holdCompletedThisPress) {
                    if (!holdKey.equals(activeHoldId)) {
                        activeHoldId = holdKey;
                        activeHoldStartMs = now;
                    }
                    progress = AiImGuiTheme.clamp((now - activeHoldStartMs) / (float) HarnessHudState.HIGH_RISK_HOLD_MS, 0.0f, 1.0f);
                    if (progress >= 1.0f) {
                        holdCompletedThisPress = true;
                        activeHoldId = "";
                        if (st.markPlanDecisionSubmitted(turnId, "APPROVED")) {
                            HarnessNetworking.sendApprovePlan(turnId, art.sessionId(), art.generation(), art.proposalHash());
                        }
                    }
                } else if (holdKey.equals(activeHoldId) && !active) {
                    activeHoldId = "";
                }
                int baseBg = !canApprove ? AiImGuiTheme.SURF_HOVER_PILL
                        : (hov ? AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_GOLD_GATE, 90)
                        : AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_GOLD_GATE, 54));
                bdl.addRectFilled(bp.x, bp.y, bp.x + bw, bp.y + bh, baseBg, bh * 0.5f);
                if (progress > 0.01f) {
                    bdl.addRectFilled(bp.x, bp.y, bp.x + bw * progress, bp.y + bh,
                            AiImGuiTheme.ACCENT_GOLD_GATE, bh * 0.5f);
                }
                AiImGuiRuntime.get().pushCaptionFont();
                String lbl = truncated ? net.liuhui.ai.hud.HudI18n.t("Truncated (Locked)", "差异不完整已锁定")
                        : (!hasVisibleSteps ? net.liuhui.ai.hud.HudI18n.t("No Steps (Locked)", "缺少步骤明细禁批")
                        : (spawnGuarded ? net.liuhui.ai.hud.HudI18n.t("Anti-misclick guard...", "防误触保护中...")
                        : (progress > 0.02f ? net.liuhui.ai.hud.HudI18n.t("Keep holding to approve...", "继续按住以批准...") : net.liuhui.ai.hud.HudI18n.t("Hold 0.8s to Approve", "长按 0.8s 批准执行"))));
                ImVec2 ls = ImGui.calcTextSize(lbl);
                bdl.addText(bp.x + (bw - ls.x) * 0.5f, bp.y + (bh - ls.y) * 0.5f,
                        progress > 0.45f ? 0xFF0A0F18 : AiImGuiTheme.TEXT_PRIMARY, lbl);
                AiImGuiRuntime.get().popFontSafe();
                ImGui.endDisabled();
            } else {
                ImGui.beginDisabled(!canApprove);
                ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.ACCENT_CODEX_BLUE);
                if (ImGui.button(truncated ? net.liuhui.ai.hud.HudI18n.t("Diff Truncated", "差异不完整") : (!hasVisibleSteps ? net.liuhui.ai.hud.HudI18n.t("Missing Steps", "缺少步骤明细") : net.liuhui.ai.hud.HudI18n.t("Approve & Run", "批准并执行")))) {
                    if (st.markPlanDecisionSubmitted(turnId, "APPROVED")) {
                        HarnessNetworking.sendApprovePlan(turnId, art.sessionId(), art.generation(), art.proposalHash());
                    }
                }
                ImGui.popStyleColor(1);
                ImGui.endDisabled();
            }
            ImGui.sameLine(0, 10.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Discard", "放弃提案")) && turnId > 0L) {
                if (st.markPlanDecisionSubmitted(turnId, "CANCELLED")) {
                    HarnessNetworking.sendCancelPlan(turnId, art.sessionId(), art.generation());
                }
            }
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                highRisk ? AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_WARN, 115) : AiImGuiTheme.CARD_BORDER,
                14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    private static void renderAuditRollbackCard(
            HarnessHudState st, HarnessHudState.ArtifactItem art, float contentW, float s
    ) {
        float cardW = Math.max(180.0f, contentW);
        ImVec2 start = ImGui.getCursorScreenPos();
        ImDrawList outerDl = ImGui.getWindowDrawList();
        boolean ok = "VERIFIED".equals(art.status()) || "OK".equals(art.status()) || "ROLLED_BACK".equals(art.status());
        int accent = ok ? AiImGuiTheme.STATE_OK : AiImGuiTheme.ACCENT_GOLD_GATE;

        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##aud_" + art.auditId() + "_" + art.undoToken(), cardW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);
        AiImGuiTheme.drawSpecularTopEdge(outerDl, start.x, start.y, cardW, 14.0f * s, AiImGuiTheme.SPECULAR_TOP_EDGE);

        AiImGuiRuntime.get().pushBoldFont();
        AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(accent), AiImGuiTheme.greenF(accent), AiImGuiTheme.blueF(accent), 1.0f,
                (art.title().isEmpty() ? net.liuhui.ai.hud.HudI18n.t("Execution Audit", "执行核验审计") : AiImGuiStudio.displayText(art.title()))
                        + (art.auditId().isEmpty() ? "" : "  #" + art.auditId()));
        AiImGuiRuntime.get().popFontSafe();

        if (!art.verifyMessage().isEmpty()) {
            AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(art.verifyMessage()));
        } else if (!art.summary().isEmpty()) {
            AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(art.summary()));
        }

        if (!art.undoToken().isEmpty()) {
            ImGui.dummy(0, 4.0f * s);
            boolean reverted = st.isUndoTokenReverted(art.undoToken());
            if (reverted) {
                AiImGuiRuntime.get().pushCaptionFont();
                AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Rollback requested", "已发起回滚请求"));
                AiImGuiRuntime.get().popFontSafe();
            } else if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Rollback##undo_", "一键回滚##undo_") + art.undoToken())) {
                HarnessNetworking.sendUndoAudit(art.undoToken());
            }
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    private static void renderGenericArtifactCard(HarnessHudState.ArtifactItem art, float contentW, float s) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##artg_" + art.type(), Math.max(120.0f, contentW), 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);
        AiImGuiRuntime.get().pushBoldFont();
        ImGui.textUnformatted(AiImGuiStudio.displayText(art.title().isEmpty() ? art.type() : art.title()));
        AiImGuiRuntime.get().popFontSafe();
        if (!art.summary().isEmpty()) AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(art.summary()));
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    // =========================================================================
    // 3. Pending Plan Card (with 400ms spawn guard + truncated lock)
    // =========================================================================

    static void renderPendingPlanCard(
            HarnessHudState st, HarnessHudState.PendingPlanItem plan, float contentW, float s, long now
    ) {
        long turnId = plan.turnId();
        st.notePlanDisplayed(turnId, now);
        boolean spawnGuarded = st.isPlanSpawnGuarded(turnId, now);
        float cardW = Math.max(140.0f, contentW);
        ImVec2 sp = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##plan_" + turnId, cardW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);
        AiImGuiTheme.drawSpecularTopEdge(dl, sp.x, sp.y, cardW, 14.0f * s,
                AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_GOLD_GATE, 85));

        AiImGuiRuntime.get().pushBoldFont();
        AiImGuiStudio.textColoredSafe(
                AiImGuiTheme.redF(AiImGuiTheme.ACCENT_GOLD_GATE),
                AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_GOLD_GATE),
                AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_GOLD_GATE),
                1.0f, net.liuhui.ai.hud.HudI18n.t("Pending Execution Plan", "待批准执行计划"));
        AiImGuiRuntime.get().popFontSafe();
        AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(plan.summary()));
        AiImGuiRuntime.get().pushCaptionFont();
        for (int i = 0; i < plan.steps().size(); i++) {
            AiImGuiStudio.textDisabledSafe((i + 1) + ". " + AiImGuiStudio.displayText(plan.steps().get(i)));
        }
        AiImGuiRuntime.get().popFontSafe();

        if (plan.truncated()) {
            AiImGuiStudio.textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.STATE_ERR),
                    AiImGuiTheme.greenF(AiImGuiTheme.STATE_ERR),
                    AiImGuiTheme.blueF(AiImGuiTheme.STATE_ERR),
                    1.0f, net.liuhui.ai.hud.HudI18n.t("Plan steps were truncated; approval locked", "计划步骤不完整（已截断），禁止批准"));
        }
        String decision = st.getPlanDecisionState(turnId);
        if (!decision.isEmpty()) {
            int c = "APPROVED".equals(decision) ? AiImGuiTheme.STATE_OK : AiImGuiTheme.TEXT_MUTED;
            AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(c), AiImGuiTheme.greenF(c), AiImGuiTheme.blueF(c), 1.0f,
                    "APPROVED".equals(decision) ? net.liuhui.ai.hud.HudI18n.t("Approved — awaiting confirmation", "已提交批准，等待服务端确认") : net.liuhui.ai.hud.HudI18n.t("Cancellation submitted", "已提交取消"));
        } else {
            boolean canApprove = !plan.truncated() && !spawnGuarded;
            ImGui.beginDisabled(!canApprove);
            ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.ACCENT_CODEX_BLUE);
            if (ImGui.button(plan.truncated() ? net.liuhui.ai.hud.HudI18n.t("Steps Truncated", "步骤不完整") : (spawnGuarded ? net.liuhui.ai.hud.HudI18n.t("Guarded...", "保护中...") : net.liuhui.ai.hud.HudI18n.t("Approve Plan", "批准执行计划")))) {
                if (st.markPlanDecisionSubmitted(turnId, "APPROVED")) {
                    HarnessNetworking.sendApprovePlan(turnId, plan.sessionId(), plan.generation(), plan.proposalHash());
                }
            }
            ImGui.popStyleColor(1);
            ImGui.endDisabled();
            ImGui.sameLine(0, 10.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Cancel Plan", "取消计划"))) {
                if (st.markPlanDecisionSubmitted(turnId, "CANCELLED")) {
                    HarnessNetworking.sendCancelPlan(turnId, plan.sessionId(), plan.generation());
                }
            }
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_GOLD_GATE, 95), 14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    // =========================================================================
    // 4. Handoff Offer Card (HONEST Pending Receipt until HANDOFF_RESULT!)
    // =========================================================================

    static void renderHandoffOfferCard(
            HarnessHudState st, HarnessHudState.HandoffOfferItem offer, float contentW, float s
    ) {
        float cardW = Math.max(140.0f, contentW);
        ImVec2 sp = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##ho_" + offer.id(), cardW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);
        AiImGuiTheme.drawSpecularTopEdge(dl, sp.x, sp.y, cardW, 14.0f * s,
                AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 85));

        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textColoredSafe(
                AiImGuiTheme.redF(AiImGuiTheme.ACCENT_AGENT),
                AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_AGENT),
                AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_AGENT),
                1.0f, net.liuhui.ai.hud.HudI18n.t("Handoff  ", "跨系统转交  ") + offer.sourceMode() + " → " + offer.targetMode());
        AiImGuiRuntime.get().popFontSafe();

        AiImGuiRuntime.get().pushBoldFont();
        ImGui.textUnformatted(AiImGuiStudio.displayText(offer.title()));
        AiImGuiRuntime.get().popFontSafe();

        if (!offer.summary().isEmpty()) {
            AiImGuiStudio.textDisabledSafe(AiImGuiStudio.displayText(offer.summary()));
        }
        if (!offer.displayedFields().isEmpty()) {
            AiImGuiRuntime.get().pushCaptionFont();
            for (String f : offer.displayedFields()) {
                AiImGuiStudio.textDisabledSafe("• " + AiImGuiStudio.displayText(f));
            }
            AiImGuiRuntime.get().popFontSafe();
        }

        // Honest receipt: NEVER say "已生效" until HANDOFF_RESULT confirms!
        HarnessHudState.HandoffResultItem receipt = st.getHandoffResult(offer.id());
        String dec = st.getHandoffDecisionState(offer.id());
        if (receipt != null) {
            int col = receipt.isApplied() ? AiImGuiTheme.STATE_OK
                    : ("DECLINED".equals(receipt.status()) ? AiImGuiTheme.TEXT_MUTED : AiImGuiTheme.STATE_ERR);
            String txt = receipt.message().isEmpty() ? receipt.status() : receipt.message();
            AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(col), AiImGuiTheme.greenF(col), AiImGuiTheme.blueF(col), 1.0f,
                    (receipt.isApplied() ? "✓ " : "") + AiImGuiStudio.displayText(txt));
        } else if (!dec.isEmpty()) {
            int col = "APPROVED".equals(dec) ? AiImGuiTheme.ACCENT_HARNESS : AiImGuiTheme.TEXT_MUTED;
            AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(col), AiImGuiTheme.greenF(col), AiImGuiTheme.blueF(col), 1.0f,
                    "APPROVED".equals(dec) ? net.liuhui.ai.hud.HudI18n.t("Awaiting server...", "待服务端确认...") : net.liuhui.ai.hud.HudI18n.t("Handoff declined", "已拒绝转交"));
        } else {
            ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.ACCENT_AGENT);
            if (ImGui.button(AiImGuiStudio.safeImGuiLabel(offer.actionLabel()) + "##ho_ok_" + offer.id())) {
                if (st.markHandoffDecisionSubmitted(offer.id(), "APPROVED")) {
                    HarnessNetworking.sendApproveHandoff(offer.id(), offer.payloadSha256());
                }
            }
            ImGui.popStyleColor(1);
            ImGui.sameLine(0, 10.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Decline##ho_no_", "拒绝##ho_no_") + offer.id())) {
                if (st.markHandoffDecisionSubmitted(offer.id(), "CANCELLED")) {
                    HarnessNetworking.sendCancelHandoff(offer.id());
                }
            }
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 90), 14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    // =========================================================================
    // 5. Agent Muse Decision Inbox Card
    // =========================================================================

    static void renderAgentInboxCard(
            HarnessHudState st, HarnessHudState.AgentInboxItem item, float contentW, float s
    ) {
        ImGui.pushID("inb_" + item.id());
        float cardW = Math.max(140.0f, contentW);
        ImVec2 sp = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        ImGui.pushStyleColor(ImGuiCol.ChildBg, item.isUnread() ? AiImGuiTheme.SURF_3_CARD_ALT : AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16.0f * s, 14.0f * s);
        ImGui.beginChild("##inb_box_" + item.id(), cardW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar);
        AiImGuiTheme.drawSpecularTopEdge(dl, sp.x, sp.y, cardW, 14.0f * s, AiImGuiTheme.SPECULAR_TOP_EDGE);
        if (item.isUnread()) {
            dl.addRectFilled(sp.x, sp.y + 10.0f * s, sp.x + 3.0f * s, sp.y + 32.0f * s,
                    AiImGuiTheme.ACCENT_AGENT, 2.0f * s);
        }

        AiImGuiRuntime.get().pushBoldFont();
        int tc = item.isUnread() ? AiImGuiTheme.ACCENT_AGENT : AiImGuiTheme.TEXT_PRIMARY;
        AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(tc), AiImGuiTheme.greenF(tc), AiImGuiTheme.blueF(tc), 1.0f,
                AiImGuiStudio.displayText(item.title()));
        AiImGuiRuntime.get().popFontSafe();
        ImGui.sameLine(0, 8.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe(item.isUnread() ? net.liuhui.ai.hud.HudI18n.t("Unread", "未读") : (item.isSnoozed() ? net.liuhui.ai.hud.HudI18n.t("Snoozed", "已延后") : net.liuhui.ai.hud.HudI18n.t("Handled", "已处理")));
        AiImGuiRuntime.get().popFontSafe();

        AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(item.message()));

        if (item.isUnread() || item.isSnoozed()) {
            ImGui.dummy(0, 4.0f * s);
            List<HarnessHudState.AgentActionOption> opts = item.actions();
            if (opts.isEmpty()) {
                if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Dismiss", "知道了"))) HarnessNetworking.sendAgentDecision(item.id(), "ACK");
                ImGui.sameLine(0, 8.0f * s);
                if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Snooze 10m", "10分钟后"))) HarnessNetworking.sendAgentDecision(item.id(), "SNOOZE_10M");
                ImGui.sameLine(0, 8.0f * s);
                if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Pause Task", "暂停任务"))) HarnessNetworking.sendAgentDecision(item.id(), "PAUSE_TASK");
            } else {
                for (int i = 0; i < opts.size(); i++) {
                    HarnessHudState.AgentActionOption opt = opts.get(i);
                    if (i > 0) ImGui.sameLine(0, 8.0f * s);
                    if (i == 0) {
                        ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 70));
                    }
                    if (ImGui.button(AiImGuiStudio.safeImGuiLabel(opt.label()) + "##opt_" + i)) {
                        HarnessNetworking.sendAgentDecision(item.id(), opt.id());
                    }
                    if (i == 0) ImGui.popStyleColor(1);
                }
            }
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                item.isUnread() ? AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 105) : AiImGuiTheme.CARD_BORDER,
                14.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
        ImGui.popID();
    }

    // =========================================================================
    // 6. Agent Muse Right Drawer (300dp: 52dp avatar, countdown arcs, toggle switch, WATCHDOG)
    // =========================================================================

    static void renderAgentRightDrawer(
            HarnessHudState st, float w, float h, float s, long now, float dt, boolean isOverlay
    ) {
        // 52dp circular avatar header
        float avSz = Math.round(52.0f * s);
        ImVec2 hp = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();
        int texId = AiImGuiRuntime.get().getAvatarTextureId(st.getActivePersonaId());
        if (texId > 0) {
            dl.addImageRounded(texId, hp.x, hp.y, hp.x + avSz, hp.y + avSz, 0, 0, 1, 1, 0xFFFFFFFF, avSz * 0.5f);
        } else {
            dl.addCircleFilled(hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.5f, AiImGuiTheme.SURF_3_CARD_ALT, 24);
            AiImGuiTheme.drawIconAgentSpark(dl, hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.28f, AiImGuiTheme.ACCENT_AGENT);
        }
        dl.addCircle(hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.5f,
                AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 120), 28, Math.max(1.2f, 1.5f * s));
        int statusDot = st.isAgentConnected() ? AiImGuiTheme.STATE_OK : AiImGuiTheme.TEXT_MUTED;
        dl.addCircleFilled(hp.x + avSz - 5.0f * s, hp.y + avSz - 5.0f * s, 6.0f * s, AiImGuiTheme.SURF_1_SIDEBAR, 14);
        dl.addCircleFilled(hp.x + avSz - 5.0f * s, hp.y + avSz - 5.0f * s, 4.0f * s, statusDot, 14);

        ImGui.setCursorPosX(ImGui.getCursorPosX() + avSz + 12.0f * s);
        ImGui.setCursorPosY(ImGui.getCursorPosY() + 6.0f * s);
        AiImGuiRuntime.get().pushBoldFont();
        ImGui.textUnformatted(AiImGuiStudio.displayText(st.getAgentName()));
        AiImGuiRuntime.get().popFontSafe();
        ImGui.setCursorPosX(ImGui.getCursorPosX() + avSz + 12.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe((st.isAgentConnected() ? net.liuhui.ai.hud.HudI18n.t("Online", "在线") : net.liuhui.ai.hud.HudI18n.t("Disconnected", "未连接"))
                + "  ·  " + st.getAgentTasks().size() + "/" + st.getMaxUserTasks() + net.liuhui.ai.hud.HudI18n.t(" tasks", " 任务"));
        AiImGuiRuntime.get().popFontSafe();
        ImGui.setCursorPosY(Math.max(ImGui.getCursorPosY(), (hp.y - ImGui.getWindowPosY()) + avSz + 10.0f * s));

        if (isOverlay) {
            ImGui.sameLine(w - 40.0f * s);
            if (AiImGuiStudio.ghostIconButton("##close_ag_ov", 24.0f * s,
                    (cx, cy, r, col) -> AiImGuiTheme.drawIconClose(dl, cx, cy, r, col, Math.max(1.3f, 1.5f * s)))) {
                st.setCompactRightDrawerOpen(false);
            }
        }

        // Sleek capsule tab switcher
        HarnessHudState.AgentDrawerTab curTab = st.getAgentDrawerTab();
        String createLabel = st.isEditingAgentTask() ? net.liuhui.ai.hud.HudI18n.t("Edit", "编辑") : net.liuhui.ai.hud.HudI18n.t("New", "新建");
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 12.0f * s);
        renderTabPill(net.liuhui.ai.hud.HudI18n.t("Overview", "概览"), curTab == HarnessHudState.AgentDrawerTab.OVERVIEW, AiImGuiTheme.ACCENT_AGENT, () -> {
            st.cancelEditAgentTask();
            st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.OVERVIEW);
        });
        ImGui.sameLine(0, 6.0f * s);
        renderTabPill(net.liuhui.ai.hud.HudI18n.t("Tasks ", "任务 ") + st.getAgentTasks().size(), curTab == HarnessHudState.AgentDrawerTab.TASKS, AiImGuiTheme.ACCENT_AGENT, () -> {
            st.cancelEditAgentTask();
            st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.TASKS);
        });
        ImGui.sameLine(0, 6.0f * s);
        renderTabPill(createLabel, curTab == HarnessHudState.AgentDrawerTab.CREATE, AiImGuiTheme.ACCENT_AGENT,
                () -> st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.CREATE));
        ImGui.popStyleVar(1);

        ImGui.dummy(0, 6.0f * s);
        long serverNow = st.getServerNowMs(now);

        ImGui.beginChild("##AgentDrawerScroll", 0.0f, 0.0f, false);
        if (curTab == HarnessHudState.AgentDrawerTab.OVERVIEW) {
            renderAgentOverviewTab(st, s);
        } else if (curTab == HarnessHudState.AgentDrawerTab.TASKS) {
            renderAgentTasksTab(st, s, serverNow, now, dt);
        } else {
            renderAgentCreateEditForm(st, s);
        }
        ImGui.endChild();
    }

    private static void renderAgentOverviewTab(HarnessHudState st, float s) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 12.0f * s);
        ImGui.beginChild("##ag_ov_stats", 0.0f, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.NoScrollbar);
        AiImGuiRuntime.get().pushTitleFont();
        AiImGuiStudio.textColoredSafe(
                AiImGuiTheme.redF(AiImGuiTheme.ACCENT_AGENT),
                AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_AGENT),
                AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_AGENT),
                1.0f, st.getAgentUnreadCount() + net.liuhui.ai.hud.HudI18n.t(" pending", " 条待处理"));
        AiImGuiRuntime.get().popFontSafe();
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Private to you · deterministic zero-LLM scheduler", "仅你本人可见 · 确定性调度零模型耗费"));
        AiImGuiRuntime.get().popFontSafe();
        ImGui.dummy(0, 6.0f * s);
        if (st.getAgentUnreadCount() > 0 && ImGui.button(net.liuhui.ai.hud.HudI18n.t("Mark All Read", "全部标记已读"))) {
            HarnessNetworking.sendAgentMarkRead();
        }
        if (st.getAgentUnreadCount() > 0) ImGui.sameLine(0, 8.0f * s);
        if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Refresh", "刷新同步"))) {
            HarnessNetworking.sendAgentList();
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 12.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);

        // Today's timeline preview from inbox
        ImGui.dummy(0, 10.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Today's Feed", "今日动态时间线"));
        List<HarnessHudState.AgentInboxItem> inbox = st.getAgentInbox();
        if (inbox.isEmpty()) {
            AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("No alerts yet", "暂无触发记录"));
        } else {
            int max = Math.min(6, inbox.size());
            for (int i = 0; i < max; i++) {
                HarnessHudState.AgentInboxItem inb = inbox.get(i);
                String age = HarnessHudState.formatRelativeAge(inb.createdAtMs(), System.currentTimeMillis());
                AiImGuiStudio.textColoredSafe(
                        AiImGuiTheme.redF(inb.isUnread() ? AiImGuiTheme.ACCENT_AGENT : AiImGuiTheme.TEXT_SECONDARY),
                        AiImGuiTheme.greenF(inb.isUnread() ? AiImGuiTheme.ACCENT_AGENT : AiImGuiTheme.TEXT_SECONDARY),
                        AiImGuiTheme.blueF(inb.isUnread() ? AiImGuiTheme.ACCENT_AGENT : AiImGuiTheme.TEXT_SECONDARY),
                        1.0f, "• " + AiImGuiStudio.displayText(inb.title()) + (age.isEmpty() ? "" : "  " + age));
            }
        }
        AiImGuiRuntime.get().popFontSafe();
    }

    private static void renderAgentTasksTab(
            HarnessHudState st, float s, long serverNow, long now, float dt
    ) {
        List<HarnessHudState.AgentTaskItem> tasks = st.getAgentTasks();
        if (tasks.isEmpty()) {
            AiImGuiRuntime.get().pushCaptionFont();
            AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("No scheduled tasks yet. Click New to add one.", "暂无预定任务或哨兵，点击「新建」添加。"));
            AiImGuiRuntime.get().popFontSafe();
            return;
        }
        for (HarnessHudState.AgentTaskItem t : tasks) {
            ImGui.pushID("task_" + t.id());
            ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
            ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f * s);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 12.0f * s, 10.0f * s);
            ImGui.beginChild("##tbox_" + t.id(), 0.0f, 0.0f,
                    ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                    ImGuiWindowFlags.NoScrollbar);

            ImDrawList dl = ImGui.getWindowDrawList();
            ImVec2 rp = ImGui.getCursorScreenPos();
            float avail = Math.max(100.0f, ImGui.getContentRegionAvailX());

            // Left circular countdown arc
            float arcR = Math.round(13.0f * s);
            float rem = t.computeRemainingSec(serverNow);
            float prog = !t.enabled() ? 0.0f
                    : (t.isWatchdog() ? 1.0f : (rem > 0 ? AiImGuiTheme.clamp(1.0f - (rem % 3600.0f) / 3600.0f, 0.08f, 1.0f) : 1.0f));
            int arcCol = !t.enabled() ? AiImGuiTheme.TEXT_PLACEHOLDER
                    : (t.isWatchdog() ? AiImGuiTheme.ACCENT_HARNESS : AiImGuiTheme.ACCENT_AGENT);
            AiImGuiTheme.drawCircularCountdownArc(dl, rp.x + arcR, rp.y + arcR + 2.0f * s, arcR - 1.5f,
                    prog, AiImGuiTheme.SURF_HOVER_PILL, arcCol, Math.max(2.0f, 2.2f * s));
            if (t.isWatchdog()) {
                AiImGuiTheme.drawIconHarnessBolt(dl, rp.x + arcR, rp.y + arcR + 2.0f * s, 5.5f * s, arcCol);
            } else {
                AiImGuiTheme.drawIconClockArc(dl, rp.x + arcR, rp.y + arcR + 2.0f * s, 5.5f * s, arcCol, Math.max(1.0f, 1.2f * s));
            }

            // Right sliding Toggle Switch
            float swW = Math.round(32.0f * s);
            float swH = Math.round(18.0f * s);
            float swX = rp.x + avail - swW;
            float swY = rp.y + 4.0f * s;
            float curAnim = taskToggleAnim.getOrDefault(t.id(), t.enabled() ? 1.0f : 0.0f);
            float nextAnim = AiImGuiTheme.lerpExp(curAnim, t.enabled() ? 1.0f : 0.0f, 16.0f, dt);
            taskToggleAnim.put(t.id(), nextAnim);
            AiImGuiTheme.drawToggleSwitch(dl, swX, swY, swW, swH, nextAnim,
                    t.isWatchdog() ? AiImGuiTheme.ACCENT_HARNESS : AiImGuiTheme.ACCENT_AGENT);

            ImGui.setCursorScreenPos(swX, swY);
            if (ImGui.invisibleButton("##sw_" + t.id(), swW, swH)) {
                HarnessNetworking.sendAgentToggleTask(t.id(), !t.enabled());
            }

            // Title & countdown
            ImGui.setCursorScreenPos(rp.x + arcR * 2.0f + 10.0f * s, rp.y);
            AiImGuiRuntime.get().pushBoldFont();
            ImGui.textUnformatted(AiImGuiStudio.displayText(t.title()));
            AiImGuiRuntime.get().popFontSafe();
            ImGui.setCursorScreenPos(rp.x + arcR * 2.0f + 10.0f * s, rp.y + ImGui.getTextLineHeight() + 2.0f * s);
            AiImGuiRuntime.get().pushCaptionFont();
            AiImGuiStudio.textDisabledSafe(AiImGuiStudio.displayText(t.formatCountdown(serverNow)));
            AiImGuiRuntime.get().popFontSafe();

            ImGui.dummy(0, 6.0f * s);
            if (!t.message().isEmpty()) {
                AiImGuiRuntime.get().pushCaptionFont();
                AiImGuiStudio.textWrappedSafe(AiImGuiStudio.displayText(t.message()));
                AiImGuiRuntime.get().popFontSafe();
            }
            ImGui.dummy(0, 2.0f * s);
            AiImGuiRuntime.get().pushCaptionFont();
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Edit##ed_", "编辑##ed_") + t.id())) {
                st.startEditAgentTask(t);
                lastSyncedTaskFormKey = "";
            }
            ImGui.sameLine(0, 6.0f * s);
            boolean armed = st.isPendingDeleteSession("task:" + t.id(), now);
            if (armed) ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_ERR, 160));
            if (ImGui.button(armed ? net.liuhui.ai.hud.HudI18n.t("Confirm?", "确认删?") : net.liuhui.ai.hud.HudI18n.t("Delete", "删除"))) {
                if (st.requestDeleteSessionConfirm("task:" + t.id(), now)) {
                    HarnessNetworking.sendAgentDeleteTask(t.id());
                }
            }
            if (armed) ImGui.popStyleColor(1);
            AiImGuiRuntime.get().popFontSafe();

            ImGui.endChild();
            ImGui.getWindowDrawList().addRect(
                    ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                    ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                    AiImGuiTheme.CARD_BORDER, 12.0f * s, 0, 1.0f);
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(1);
            ImGui.dummy(0, 6.0f * s);
            ImGui.popID();
        }
    }

    private static void renderAgentCreateEditForm(HarnessHudState st, float s) {
        String formKey = (st.isEditingAgentTask() ? st.getEditingTaskId() : "NEW") + ":" + st.getTaskTriggerType();
        if (!formKey.equals(lastSyncedTaskFormKey)) {
            taskTitleBuf.set(st.getTaskTitle());
            taskMsgBuf.set(st.getTaskMessage());
            taskValBuf.set("WATCHDOG_TPS_LT".equals(st.getTaskTriggerType())
                    ? String.format(Locale.US, "%.1f", st.getTaskThreshold())
                    : st.getTaskValueInput());
            taskSustainBuf.set(String.valueOf(st.getTaskSustainSec()));
            lastSyncedTaskFormKey = formKey;
        }

        AiImGuiRuntime.get().pushBoldFont();
        ImGui.textUnformatted(st.isEditingAgentTask() ? net.liuhui.ai.hud.HudI18n.t("Edit Task / Watchdog", "编辑驻守任务 / 哨兵") : net.liuhui.ai.hud.HudI18n.t("New Task / Watchdog", "新建驻守任务 / 哨兵"));
        AiImGuiRuntime.get().popFontSafe();
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Title (<=32 chars)", "标题 (<=32字)"));
        ImGui.setNextItemWidth(-1.0f);
        if (ImGui.inputText("##t_title", taskTitleBuf)) st.setTaskTitleDirect(taskTitleBuf.get());

        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Message (<=200 chars)", "提醒内容 (<=200字)"));
        ImGui.inputTextMultiline("##t_msg", taskMsgBuf, -1.0f, 58.0f * s);
        st.setTaskMessageDirect(taskMsgBuf.get());

        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Trigger", "触发方式"));
        boolean allowWatchdog = st.canUseHarness();
        if (!allowWatchdog && "WATCHDOG_TPS_LT".equals(st.getTaskTriggerType())) {
            st.setTaskTriggerType("INTERVAL");
        }
        String[] triggers = allowWatchdog
                ? new String[]{"INTERVAL", "ONCE_DELAY", "DAILY_TIME", "ON_LOGIN", "WATCHDOG_TPS_LT"}
                : new String[]{"INTERVAL", "ONCE_DELAY", "DAILY_TIME", "ON_LOGIN"};
        String[] trigLabels = allowWatchdog
                ? new String[]{net.liuhui.ai.hud.HudI18n.t("Interval", "周期"), net.liuhui.ai.hud.HudI18n.t("Once", "单次"), net.liuhui.ai.hud.HudI18n.t("Daily", "每日"), net.liuhui.ai.hud.HudI18n.t("On Login", "上线"), net.liuhui.ai.hud.HudI18n.t("TPS Watchdog", "TPS哨兵")}
                : new String[]{net.liuhui.ai.hud.HudI18n.t("Interval", "周期"), net.liuhui.ai.hud.HudI18n.t("Once", "单次"), net.liuhui.ai.hud.HudI18n.t("Daily", "每日"), net.liuhui.ai.hud.HudI18n.t("On Login", "上线")};
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 10.0f * s);
        for (int i = 0; i < triggers.length; i++) {
            if (i > 0 && i != 4) ImGui.sameLine(0, 4.0f * s);
            final String trigId = triggers[i];
            boolean act = trigId.equals(st.getTaskTriggerType());
            int col = "WATCHDOG_TPS_LT".equals(trigId) ? AiImGuiTheme.ACCENT_HARNESS : AiImGuiTheme.ACCENT_AGENT;
            renderTabPill(trigLabels[i], act, col, () -> {
                st.setTaskTriggerType(trigId);
                taskValBuf.set("WATCHDOG_TPS_LT".equals(trigId)
                        ? String.format(Locale.US, "%.1f", st.getTaskThreshold())
                        : st.getTaskValueInput());
                lastSyncedTaskFormKey = "";
            });
        }
        ImGui.popStyleVar(1);

        String trig = st.getTaskTriggerType();
        if ("WATCHDOG_TPS_LT".equals(trig)) {
            AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("TPS Threshold (e.g. 18.0)", "TPS 阈值 (低于此值触发，如 18.0)"));
            ImGui.setNextItemWidth(-1.0f);
            if (ImGui.inputText("##t_thr", taskValBuf)) {
                try { st.setTaskThreshold(Double.parseDouble(taskValBuf.get().trim())); } catch (NumberFormatException ignored) {}
            }
            AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Sustain seconds (e.g. 15)", "持续秒数 (sustainSec，如 15)"));
            ImGui.setNextItemWidth(-1.0f);
            if (ImGui.inputText("##t_sus", taskSustainBuf)) {
                try { st.setTaskSustainSec(Integer.parseInt(taskSustainBuf.get().trim())); } catch (NumberFormatException ignored) {}
            }
        } else if (!"ON_LOGIN".equals(trig)) {
            String valLbl = "DAILY_TIME".equals(trig) ? net.liuhui.ai.hud.HudI18n.t("Time (HH:mm)", "时间 (HH:mm)")
                    : ("ONCE_DELAY".equals(trig) ? net.liuhui.ai.hud.HudI18n.t("Delay (e.g. 30s / 10m)", "延迟 (如 30s / 10m)") : net.liuhui.ai.hud.HudI18n.t("Interval (e.g. 30m / 60s)", "间隔 (如 30m / 60s)"));
            AiImGuiStudio.textDisabledSafe(valLbl);
            ImGui.setNextItemWidth(-1.0f);
            if (ImGui.inputText("##t_val", taskValBuf)) st.setTaskValueInputDirect(taskValBuf.get());
        }

        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Notify Via", "提醒方式"));
        String[] nModes = {"TOAST", "CHAT", "SILENT"};
        String[] nLabels = {net.liuhui.ai.hud.HudI18n.t("Toast", "弹窗"), net.liuhui.ai.hud.HudI18n.t("Chat", "对话"), net.liuhui.ai.hud.HudI18n.t("Silent", "静默")};
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 10.0f * s);
        for (int i = 0; i < nModes.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4.0f * s);
            String m = nModes[i];
            renderTabPill(nLabels[i], m.equals(st.getTaskNotifyMode()), AiImGuiTheme.ACCENT_AGENT,
                    () -> st.setTaskNotifyMode(m));
        }
        ImGui.popStyleVar(1);

        ImGui.dummy(0, 6.0f * s);
        boolean pending = st.isPendingAgentTaskCreate();
        ImGui.beginDisabled(pending);
        ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.ACCENT_AGENT);
        if (ImGui.button(pending ? net.liuhui.ai.hud.HudI18n.t("Submitting...", "提交中...") : (st.isEditingAgentTask() ? net.liuhui.ai.hud.HudI18n.t("Save Changes", "保存修改") : net.liuhui.ai.hud.HudI18n.t("Create Task", "创建任务")))) {
            String title = st.getTaskTitle().trim();
            String msg = st.getTaskMessage().trim();
            if (title.isEmpty() || msg.isEmpty()) {
                st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Please enter both title and message", "请填写标题与提醒内容"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            } else {
                int intervalSec = 0;
                String daily = "";
                boolean valid = true;
                double thr = st.getTaskThreshold();
                int sus = st.getTaskSustainSec();
                if ("DAILY_TIME".equals(trig)) {
                    daily = st.getTaskValueInput().trim();
                    if (!HarnessHudState.validateDailyHHMM(daily)) {
                        st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Time format must be HH:mm (e.g. 20:00)", "时间格式须为 HH:mm (如 20:00)"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                        valid = false;
                    }
                } else if ("INTERVAL".equals(trig) || "ONCE_DELAY".equals(trig)) {
                    intervalSec = HarnessHudState.parseTaskIntervalSeconds(trig, st.getTaskValueInput());
                    if (intervalSec < 0) {
                        st.setStatusNotice("ONCE_DELAY".equals(trig)
                                ? net.liuhui.ai.hud.HudI18n.t("Delay must be 10s..24h (e.g. 30s or 10m)", "延迟范围 10s..24h（如 30s 或 10m）")
                                : net.liuhui.ai.hud.HudI18n.t("Interval must be 60s..24h (e.g. 30m or 60s)", "间隔范围 60s..24h（如 30m 或 60s）"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                        valid = false;
                    }
                }
                if (valid) {
                    boolean sent = st.isEditingAgentTask()
                            ? HarnessNetworking.sendAgentEditTask(st.getEditingTaskId(), title, msg, trig, intervalSec, daily, thr, sus, st.getTaskNotifyMode())
                            : HarnessNetworking.sendAgentCreateTask(title, msg, trig, intervalSec, daily, thr, sus, st.getTaskNotifyMode());
                    if (sent) st.markPendingAgentTaskCreate(true);
                }
            }
        }
        ImGui.popStyleColor(1);
        ImGui.endDisabled();
        ImGui.sameLine(0, 8.0f * s);
        if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Cancel", "取消"))) {
            st.cancelEditAgentTask();
            lastSyncedTaskFormKey = "";
        }
        AiImGuiRuntime.get().popFontSafe();
    }

    // =========================================================================
    // 7. Harness Right Inspector (320dp: TPS/MSPT + 60s sparkline, spatial anchor, 7-stage, Undo stack)
    // =========================================================================

    static void renderHarnessInspector(
            HarnessHudState st, float w, float h, float s, long now, boolean isOverlay
    ) {
        ImDrawList hdrDl = ImGui.getWindowDrawList();
        AiImGuiRuntime.get().pushBoldFont();
        AiImGuiStudio.textColoredSafe(
                AiImGuiTheme.redF(AiImGuiTheme.ACCENT_HARNESS),
                AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_HARNESS),
                AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_HARNESS),
                1.0f, net.liuhui.ai.hud.HudI18n.t("Ops Inspector", "工程检查器"));
        AiImGuiRuntime.get().popFontSafe();
        ImGui.sameLine(w - (isOverlay ? 68.0f : 38.0f) * s);
        if (AiImGuiStudio.ghostIconButton("##insp_ref", 24.0f * s,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconRefresh(hdrDl, cx, cy, r, col, Math.max(1.2f, 1.4f * s)))) {
            HarnessNetworking.sendRefreshOverview();
        }
        if (isOverlay) {
            ImGui.sameLine(0, 4.0f * s);
            if (AiImGuiStudio.ghostIconButton("##insp_close", 24.0f * s,
                    (cx, cy, r, col) -> AiImGuiTheme.drawIconClose(hdrDl, cx, cy, r, col, Math.max(1.3f, 1.5f * s)))) {
                st.setCompactRightDrawerOpen(false);
            }
        }
        ImGui.dummy(0, 4.0f * s);

        ImGui.beginChild("##InspectorScroll", 0.0f, 0.0f, false);
        HarnessHudState.TelemetrySnapshot tel = st.getTelemetry();
        HarnessHudState.OverviewData ov = st.getOverview();
        long serverNow = st.getServerNowMs(now);

        // A. Live TPS / MSPT + 60s Sparkline Polyline
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 12.0f * s);
        ImGui.beginChild("##insp_tel", 0.0f, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.NoScrollbar);

        AiImGuiRuntime.get().pushCaptionFont();
        boolean stale = tel.hasValidSample() && tel.isStale(serverNow, 30_000L);
        AiImGuiStudio.textDisabledSafe(!tel.hasValidSample() ? net.liuhui.ai.hud.HudI18n.t("Live Pulse (No Data)", "实时脉搏（未采样）") : (stale ? net.liuhui.ai.hud.HudI18n.t("Live Pulse (Stale)", "实时脉搏（数据已过期）") : net.liuhui.ai.hud.HudI18n.t("Live Pulse · 60s", "实时脉搏 · 60s")));
        AiImGuiRuntime.get().popFontSafe();

        AiImGuiRuntime.get().pushTitleFont();
        int tpsCol = !tel.hasValidSample() ? AiImGuiTheme.TEXT_MUTED
                : (tel.tps1m() >= 18.5 ? AiImGuiTheme.STATE_OK
                : (tel.tps1m() >= 15.0 ? AiImGuiTheme.ACCENT_GOLD_GATE : AiImGuiTheme.STATE_ERR));
        AiImGuiStudio.textColoredSafe(AiImGuiTheme.redF(tpsCol), AiImGuiTheme.greenF(tpsCol), AiImGuiTheme.blueF(tpsCol), 1.0f,
                tel.hasValidSample() && tel.tps1m() >= 0.0 ? String.format(Locale.US, "%.1f TPS", tel.tps1m()) : "— TPS");
        AiImGuiRuntime.get().popFontSafe();

        AiImGuiRuntime.get().pushCaptionFont();
        String msptTxt = tel.hasValidSample() && tel.msptP50() >= 0.0
                ? String.format(Locale.US, "P50 %.1fms · P95 %.1fms", tel.msptP50(), Math.max(0.0, tel.msptP95()))
                : "P50 — ms · P95 — ms";
        AiImGuiStudio.textDisabledSafe(msptTxt);

        // 60s MSPT Sparkline polyline
        float spW = Math.max(100.0f, ImGui.getContentRegionAvailX());
        float spH = Math.round(44.0f * s);
        ImVec2 spPos = ImGui.getCursorScreenPos();
        ImDrawList sdl = ImGui.getWindowDrawList();
        sdl.addRectFilled(spPos.x, spPos.y, spPos.x + spW, spPos.y + spH, AiImGuiTheme.SURF_CODE_BG, 8.0f * s);
        sdl.addRect(spPos.x, spPos.y, spPos.x + spW, spPos.y + spH, AiImGuiTheme.CARD_BORDER, 8.0f * s, 0, 1.0f);
        List<Double> hist = tel.msptHistory();
        if (hist.size() >= 2) {
            double maxV = 50.0;
            for (double v : hist) if (v > maxV) maxV = v * 1.1;
            sdl.pathClear();
            for (int i = 0; i < hist.size(); i++) {
                float px = spPos.x + 6.0f * s + (i / (float) (hist.size() - 1)) * (spW - 12.0f * s);
                float norm = (float) Math.max(0.0, Math.min(1.0, hist.get(i) / maxV));
                float py = spPos.y + spH - 5.0f * s - norm * (spH - 10.0f * s);
                sdl.pathLineTo(px, py);
            }
            int lineCol = tel.msptP50() <= 35.0 ? AiImGuiTheme.ACCENT_HARNESS
                    : (tel.msptP50() <= 48.0 ? AiImGuiTheme.ACCENT_GOLD_GATE : AiImGuiTheme.STATE_ERR);
            sdl.pathStroke(lineCol, 0, Math.max(1.5f, 1.8f * s));
        } else {
            String empty = net.liuhui.ai.hud.HudI18n.t("Waiting for telemetry samples...", "等待服务端采样波形...");
            ImVec2 es = ImGui.calcTextSize(empty);
            sdl.addText(spPos.x + (spW - es.x) * 0.5f, spPos.y + (spH - es.y) * 0.5f, AiImGuiTheme.TEXT_PLACEHOLDER, empty);
        }
        ImGui.dummy(spW, spH + 4.0f * s);
        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Online ", "在线 ") + (tel.hasValidSample() ? tel.onlinePlayers() : ov.onlinePlayers())
                + net.liuhui.ai.hud.HudI18n.t("  ·  Trains ", "  ·  列车 ") + (tel.hasValidSample() ? tel.activeTrains() : ov.activeTrains()));
        AiImGuiRuntime.get().popFontSafe();
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 12.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);

        ImGui.dummy(0, 8.0f * s);

        // B. Spatial Anchor Card (+1-click attach to Composer Context Chips!)
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 12.0f * s);
        ImGui.beginChild("##insp_spatial", 0.0f, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.NoScrollbar);
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Spatial Context", "空间锚点"));
        String worldName = !tel.world().isEmpty() ? tel.world() : ov.world();
        ImGui.textUnformatted(AiImGuiStudio.displayText(worldName.isEmpty() ? net.liuhui.ai.hud.HudI18n.t("Unknown World", "未知世界") : worldName)
                + (tel.hasValidSample() ? String.format(Locale.US, "  [%d, %d]", tel.chunkX(), tel.chunkZ()) : ""));
        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Region: ", "保护区: ") + AiImGuiStudio.displayText(tel.plotOrRes()));
        AiImGuiStudio.textDisabledSafe(tel.selectionVolume() > 0
                ? String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("FAWE Selection: %,d blocks", "FAWE 选区: %,d 方块"), tel.selectionVolume())
                : net.liuhui.ai.hud.HudI18n.t("FAWE Selection: None", "FAWE 选区: 未选定"));
        ImGui.dummy(0, 4.0f * s);
        renderChipToggleButton(net.liuhui.ai.hud.HudI18n.t("Attach @Chunk", "挂载 @脚下区块"), HarnessHudState.CHIP_CURRENT_CHUNK, st, s);
        ImGui.sameLine(0, 4.0f * s);
        renderChipToggleButton(net.liuhui.ai.hud.HudI18n.t("Attach @FAWE", "挂载 @FAWE"), HarnessHudState.CHIP_FAWE_SELECTION, st, s);
        AiImGuiRuntime.get().popFontSafe();
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 12.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);

        ImGui.dummy(0, 8.0f * s);

        // C. 7-Stage Pipeline Tracker
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 12.0f * s);
        ImGui.beginChild("##insp_pipe", 0.0f, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.NoScrollbar);
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe(st.isBusy()
                ? String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("7-Stage Pipeline · %.1fs", "7 阶段管线 · %.1fs"), st.getLiveElapsedMs(now) / 1000.0)
                : (st.getLastCompletedElapsedMs() > 0L
                ? String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("7-Stage Pipeline · Last %.1fs", "7 阶段管线 · 上次 %.1fs"), st.getLastCompletedElapsedMs() / 1000.0)
                : net.liuhui.ai.hud.HudI18n.t("7-Stage Pipeline · Idle", "7 阶段管线 · 待命")));
        int activeIdx = resolvePipelineStageIndex(st);
        ImDrawList pdl = ImGui.getWindowDrawList();
        float pw = Math.max(100.0f, ImGui.getContentRegionAvailX());
        float stepW = pw / PIPELINE_STAGES.length;
        ImVec2 pp = ImGui.getCursorScreenPos();
        for (int i = 0; i < PIPELINE_STAGES.length; i++) {
            float cx = pp.x + stepW * (i + 0.5f);
            float cy = pp.y + 10.0f * s;
            boolean reached = activeIdx >= 0 && i <= activeIdx;
            boolean isCur = activeIdx == i && st.isBusy();
            int dc = isCur ? AiImGuiTheme.ACCENT_HARNESS : (reached ? AiImGuiTheme.STATE_OK : AiImGuiTheme.SURF_HOVER_PILL);
            if (i + 1 < PIPELINE_STAGES.length) {
                float nx = pp.x + stepW * (i + 1.5f);
                pdl.addLine(cx, cy, nx, cy, reached && i < activeIdx ? AiImGuiTheme.STATE_OK : AiImGuiTheme.SURF_HOVER_PILL, Math.max(1.2f, 1.5f * s));
            }
            pdl.addCircleFilled(cx, cy, isCur ? 5.0f * s : 3.5f * s, dc, 12);
            String pLbl = pipelineLabel(i);
            ImVec2 ls = ImGui.calcTextSize(pLbl);
            pdl.addText(cx - ls.x * 0.5f, cy + 8.0f * s, reached ? AiImGuiTheme.TEXT_SECONDARY : AiImGuiTheme.TEXT_PLACEHOLDER, pLbl);
        }
        ImGui.dummy(pw, 30.0f * s);
        AiImGuiRuntime.get().popFontSafe();
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 12.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);

        ImGui.dummy(0, 8.0f * s);

        // D. Session Undo Stack
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 12.0f * s);
        ImGui.beginChild("##insp_undo", 0.0f, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.NoScrollbar);
        AiImGuiRuntime.get().pushCaptionFont();
        AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Rollback Audit Stack", "可回滚审计栈"));
        List<HarnessHudState.UndoStackEntry> stack = st.getUndoStack();
        if (stack.isEmpty()) {
            AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("No rollback entries in this session", "本会话暂无可回滚变更"));
        } else {
            for (HarnessHudState.UndoStackEntry u : stack) {
                ImGui.textUnformatted(AiImGuiStudio.displayText(u.summary().isEmpty() ? u.auditId() : u.summary()));
                ImGui.sameLine(Math.max(80.0f, ImGui.getContentRegionAvailX() - 42.0f * s));
                if (u.reverted()) {
                    AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Rolled Back", "已回滚"));
                } else if (st.isUndoTokenPending(u.undoToken())) {
                    AiImGuiStudio.textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Requesting rollback...", "回滚请求中..."));
                } else if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Undo##ust_", "回滚##ust_") + u.undoToken())) {
                    HarnessNetworking.sendUndoAudit(u.undoToken());
                }
            }
        }
        AiImGuiRuntime.get().popFontSafe();
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 12.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);

        ImGui.endChild();
    }

    private static void renderChipToggleButton(String label, String chipId, HarnessHudState st, float s) {
        boolean on = st.isContextChipAttached(chipId);
        int bg = on ? AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_HARNESS, 64) : AiImGuiTheme.SURF_4_COMPOSER;
        ImGui.pushStyleColor(ImGuiCol.Button, bg);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, AiImGuiTheme.SURF_HOVER_PILL);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 10.0f * s);
        if (ImGui.button((on ? "✓ " : "+ ") + label)) {
            st.toggleContextChip(chipId);
        }
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(2);
    }

    private static int resolvePipelineStageIndex(HarnessHudState st) {
        if (!st.isBusy() && st.getLastCompletedElapsedMs() <= 0L) return -1;
        if (!st.isBusy()) return PIPELINE_STAGES.length - 1;
        String stage = st.getStageText() == null ? "" : st.getStageText().toUpperCase(Locale.ROOT);
        for (int i = 0; i < PIPELINE_STAGES.length; i++) {
            if (stage.contains(PIPELINE_STAGES[i]) || stage.contains(PIPELINE_LABELS_ZH[i]) || stage.contains(PIPELINE_LABELS_EN[i])) return i;
        }
        float p = st.getStageProgress();
        return Math.max(0, Math.min(PIPELINE_STAGES.length - 1, (int) (p * PIPELINE_STAGES.length)));
    }

    private static void renderTabPill(String label, boolean active, int accentCol, Runnable onClick) {
        if (active) {
            ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(accentCol, 64));
            ImGui.pushStyleColor(ImGuiCol.Text, accentCol);
        } else {
            ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.SURF_3_CARD);
            ImGui.pushStyleColor(ImGuiCol.Text, AiImGuiTheme.TEXT_MUTED);
        }
        if (ImGui.button(label)) onClick.run();
        ImGui.popStyleColor(2);
    }
}
