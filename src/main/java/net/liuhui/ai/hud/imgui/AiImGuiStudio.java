package net.liuhui.ai.hud.imgui;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiChildFlags;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiMouseButton;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import net.liuhui.ai.hud.HarnessHudState;
import net.liuhui.ai.hud.HarnessNetworking;
import net.liuhui.ai.hud.HudPreferencesStore;
import net.liuhui.ai.hud.LiuhuiAiHudClient;
import net.minecraft.class_310;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * V5.0 Desktop-Grade Dear ImGui 1.92.7.1 Studio — Antigravity × Muse × Codex.
 *
 * Core guarantees:
 * - 4-layer borderless deep slate-navy elevation palette (zero 1px grey box soup, zero AlwaysVerticalScrollbar).
 * - Multi-size baked vector typography (fontBody / fontBold / fontTitle / fontCaption).
 * - Unified floating R20 capsule composer with transparent auto-growing InputTextMultiline (ImString 8192).
 * - NEVER mutates user draft inside displayText()! Only strips non-BMP emoji strictly for rendering.
 * - True 3-domain differentiation (Chat 780dp single-col / Agent Muse double-col / Harness Antigravity IDE 840dp).
 * - Left Alt Hold-to-Peek (18% alpha), Ctrl+P Pin Mini-Inspector HUD, Ctrl+K Global Command Palette.
 * - Non-disruptive reading scroll with floating "" pill.
 */
public final class AiImGuiStudio {

    @FunctionalInterface
    interface VectorIconDrawer {
        void draw(float cx, float cy, float r, int color);
    }

    // Input buffers — 8192 bytes comfortably fits 2,400 3-byte CJK chars in HARNESS mode!
    private static final ImString composerBuf = new ImString(8192);
    private static String lastSyncedDraft = "";
    private static HarnessHudState.UiMode lastSyncedMode = HarnessHudState.UiMode.HARNESS;
    private static boolean focusComposerNextFrame = false;

    private static final ImString renameBuf = new ImString(160);
    private static String renamingSessionId = "";
    private static boolean openRenamePopupNextFrame = false;

    private static String confirmSessionActionKind = ""; // "" | "DELETE" | "CLEAR"
    private static String confirmSessionId = "";
    private static String confirmSessionTitle = "";

    private static final ImString botNameBuf = new ImString(96);
    private static final ImString botStyleBuf = new ImString(1024);

    private static final ImString modelSearchBuf = new ImString(96);
    private static final ImString cmdPaletteBuf = new ImString(128);
    private static boolean focusCmdPaletteNextFrame = false;
    private static boolean showMoreModels = true;
    private static int lastModelPickerVisibleCount = 0;

    private static final float[] sliderScaleTmp = new float[1];
    private static boolean wasDraggingThinking = false;
    private static float animThinkingThumbX = -1.0f;
    private static float animInputH = 38.0f;
    private static int composerGen = 0;
    private static float composerFocusedAnim = 0.0f;
    private static float hudAlphaAnim = 1.0f;
    private static volatile boolean altPeekHeld = false;

    private static boolean historyOverlayOpen = false;
    private static boolean scrollFeedToBottomNextFrame = false;
    private static int lastFeedSize = -1;
    private static String lastFeedModeKey = "";

    private static final float[] thinkingAnchor = new float[2];
    private static final float[] modelAnchor = new float[2];
    private static final float[] plusAnchor = new float[2];
    private static final float[] settingsAnchor = new float[2];
    private static final float[] profileAnchor = new float[2];
    private static String activeImGuiPopup = ""; // "" | "MODEL" | "PROFILE" | "PLUS" | "SETTINGS" | "CREATE_BOT" | "RENAME" | "CONFIRM_SESSION_ACTION" | "CONFIRM_EXEC_CMD" | "PRIVACY_CONSENT"
    private static String confirmExecCmd = "";
    private static final ImString customAvatarPathBuf = new ImString(512);
    private static boolean customAvatarBufSynced = false;
    private static float lastUiScale = 1.0f;
    private static float animThinkingKnobScale = 1.0f;
    private static final List<Integer> composerSoftBreakOffsets = new ArrayList<>();
    private static String mentionDismissedDraft = "";

    private static long copiedEntryId = -1L;
    private static long copiedExpireMs = 0L;
    private static long lastFrameNs = 0L;

    public static void resetComposerState() {
        composerSoftBreakOffsets.clear();
        composerBuf.set("");
        lastSyncedDraft = "";
        mentionDismissedDraft = "";
        activeImGuiPopup = "";
        renamingSessionId = "";
        openRenamePopupNextFrame = false;
        confirmSessionActionKind = "";
        confirmSessionId = "";
        confirmSessionTitle = "";
        confirmExecCmd = "";
        customAvatarBufSynced = false;
        historyOverlayOpen = false;
        composerGen++;
    }

    /** P1-08: Escape Dear ImGui '##' / '###' ID separators in dynamic user/model/server labels. */
    public static String safeImGuiLabel(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String out = displayText(raw);
        while (out.contains("##")) {
            out = out.replace("##", "# #");
        }
        return out;
    }

    private AiImGuiStudio() {}

    /**
     * Rendering-only sanitizer: strips variation selectors U+FE00..U+FE0F, ZWJ, and non-BMP
     * supplementary codepoints (cp >= 0x10000) so ImGui's 16-bit atlas never renders "??".
     * Also maps unsupported warning symbol U+26A0 (⚠) to crisp CJK "[]" so legacy notices never show "?".
     * NEVER call this on composerBuf or outgoing ASK payloads!
     */
    static String displayText(String s) {
        if (s == null || s.isEmpty()) return "";
        String noVs = HarnessHudState.stripVariationSelectors(s);
        StringBuilder sb = new StringBuilder(noVs.length());
        for (int i = 0; i < noVs.length(); ) {
            int cp = noVs.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0x26A0) {
                sb.append(net.liuhui.ai.hud.HudI18n.t("[Notice]"));
                continue;
            }
            if (cp >= 0x10000 || cp == 0x200D) continue;
            sb.append((char) cp);
        }
        String out = sb.toString();
        if (out.startsWith(" ") && !noVs.startsWith(" ")) {
            out = out.stripLeading();
        }
        return out;
    }

    /**
     * printf-safe wrappers around Dear ImGui 1.92.7.1 JNI text/tooltip calls!
     * Upstream imgui-java passes raw Strings to C++ vsnprintf() in textColored/textDisabled/textWrapped/setTooltip,
     * which crashes the JVM (0xC0000005 / 0xC0000374) on any "%" token in AI replies, telemetry, or tooltips.
     * These helpers route strictly through ImGui.textUnformatted().
     */
    static void textColoredSafe(float r, float g, float b, float a, String text) {
        if (text == null) return;
        ImGui.pushStyleColor(ImGuiCol.Text, r, g, b, a);
        ImGui.textUnformatted(text);
        ImGui.popStyleColor(1);
    }

    static void textDisabledSafe(String text) {
        if (text == null) return;
        ImGui.pushStyleColor(ImGuiCol.Text, AiImGuiTheme.TEXT_MUTED);
        ImGui.textUnformatted(text);
        ImGui.popStyleColor(1);
    }

    private static float lastProbeWrappedMaxX = 0.0f;

    static void textWrappedSafe(String text) {
        if (text == null) return;
        float curX = ImGui.getCursorPosX();
        float avail = Math.max(80.0f, ImGui.getContentRegionAvailX());
        ImGui.pushTextWrapPos(curX + avail);
        ImGui.textUnformatted(text);
        lastProbeWrappedMaxX = Math.max(lastProbeWrappedMaxX, ImGui.getItemRectMaxX());
        ImGui.popTextWrapPos();
    }

    /**
     * V5.7.5: Width-bounded text wrap that NEVER overrides a narrower outer centered-column wrap boundary
     * (unlike pushTextWrapPos(0.0f) which wraps all the way to the viewport/window right edge!).
     */
    static void textWrappedAtWidthSafe(String text, float maxWidthPx) {
        if (text == null) return;
        float curX = ImGui.getCursorPosX();
        float avail = Math.max(80.0f, ImGui.getContentRegionAvailX());
        float effW = maxWidthPx > 1.0f ? Math.min(maxWidthPx, avail) : avail;
        ImGui.pushTextWrapPos(curX + Math.max(80.0f, effW));
        ImGui.textUnformatted(text);
        lastProbeWrappedMaxX = Math.max(lastProbeWrappedMaxX, ImGui.getItemRectMaxX());
        ImGui.popTextWrapPos();
    }

    static void textColoredWrappedAtWidthSafe(float r, float g, float b, float a, String text, float maxWidthPx) {
        if (text == null) return;
        ImGui.pushStyleColor(ImGuiCol.Text, r, g, b, a);
        textWrappedAtWidthSafe(text, maxWidthPx);
        ImGui.popStyleColor(1);
    }

    /** V5.7.5 JNI probe: renders markdown inside a centered column and returns the max right-edge X of any wrapped text item. */
    public static float renderMarkdownWrapProbe(String text, float winPosX, float winW, float sidePad, float contentW) {
        lastProbeWrappedMaxX = 0.0f;
        ImGui.setNextWindowPos(winPosX, 20.0f);
        ImGui.setNextWindowSize(winW, 600.0f);
        if (ImGui.begin("##v575_wrap_probe", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize)) {
            ImGui.setCursorPosX(sidePad);
            ImGui.pushTextWrapPos(sidePad + contentW);
            renderMarkdownLight(text, contentW, 1.0f, false, true);
            ImGui.popTextWrapPos();
        }
        ImGui.end();
        return lastProbeWrappedMaxX;
    }

    static void setTooltipSafe(String text) {
        if (text == null || text.isEmpty()) return;
        float sc = Math.max(0.75f, lastUiScale);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10.0f * sc, 6.0f * sc);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8.0f * sc);
        ImGui.pushStyleVar(ImGuiStyleVar.PopupBorderSize, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.PopupBg, AiImGuiTheme.SURF_POPOVER);
        ImGui.pushStyleColor(ImGuiCol.Border, AiImGuiTheme.POPUP_BORDER_COL);
        ImGui.beginTooltip();
        ImGui.pushTextWrapPos(ImGui.getFontSize() * 32.0f);
        ImGui.textUnformatted(text);
        ImGui.popTextWrapPos();
        ImGui.endTooltip();
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(3);
    }

    public static void setAltPeekHeld(boolean held) {
        altPeekHeld = held;
    }

    public static void requestFocusComposer() {
        focusComposerNextFrame = true;
    }

    public static void closeAllPopups() {
        activeImGuiPopup = "";
        renamingSessionId = "";
        openRenamePopupNextFrame = false;
        confirmSessionActionKind = "";
        confirmSessionId = "";
        confirmSessionTitle = "";
        confirmExecCmd = "";
        AiImGuiCards.resetHoldState();
        HarnessHudState.get().setCommandPaletteOpen(false);
    }

    public static boolean hasOpenPopup() {
        return !activeImGuiPopup.isEmpty() || historyOverlayOpen || HarnessHudState.get().isCommandPaletteOpen();
    }

    public static boolean handleEscapeKey(HarnessHudState st) {
        if (st.isCommandPaletteOpen()) {
            st.setCommandPaletteOpen(false);
            return true;
        }
        if (!activeImGuiPopup.isEmpty()) {
            activeImGuiPopup = "";
            renamingSessionId = "";
            confirmSessionActionKind = "";
            confirmSessionId = "";
            confirmSessionTitle = "";
            return true;
        }
        if (historyOverlayOpen) {
            historyOverlayOpen = false;
            return true;
        }
        if (!st.getMentionSuggestions().isEmpty() && !st.getInputDraft().equals(mentionDismissedDraft)) {
            // H08: Dismiss @mention popup WITHOUT truncating or deleting user's typed text!
            mentionDismissedDraft = st.getInputDraft();
            return true;
        }
        return false;
    }

    public static void onGameRendererFrameEnd() {
        HarnessHudState st = HarnessHudState.get();
        long now = System.currentTimeMillis();
        if (!st.isUseImGui() || !AiImGuiRuntime.get().isAvailable()) return;
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return;
        // V5.4.1 Dot H03 + V5.7.5 R2: Mark ImGui frame active BEFORE F1 hide-HUD early return so classic fallback never double-renders!
        boolean hudHidden = client.field_1690 != null && client.field_1690.field_1842;
        st.markImGuiFrameRendered(now);
        if (hudHidden && !st.isDrawerOpen()) return;
        long ns = System.nanoTime();
        float dt = lastFrameNs > 0L ? (float) ((ns - lastFrameNs) * 1e-9) : (1.0f / 60.0f);
        lastFrameNs = ns;
        final float safeDt = Math.max(0.0001f, Math.min(0.05f, dt));

        if (st.isDrawerOpen()) {
            AiImGuiRuntime.get().renderIsolatedFrame(client, st.getUiScale(),
                    () -> renderStudioFrame(client, st, now, safeDt));
            st.markImGuiFrameRendered(now);
        } else {
            boolean hasToast = st.getActiveToast(now) != null;
            boolean hasPill = st.shouldShowFloatingMiniPill();
            boolean hasPinned = st.isPinnedMiniHud();
            if (hasToast || hasPill || hasPinned) {
                AiImGuiRuntime.get().renderIsolatedFrame(client, st.getUiScale(),
                        () -> renderClosedHudOverlays(st, now));
            }
            st.markImGuiFrameRendered(now);
        }
    }

    // =========================================================================
    // 1. Closed-HUD Overlays: Toast + Live Pill + Ctrl+P Pinned Mini-Inspector
    // =========================================================================

    private static void renderClosedHudOverlays(HarnessHudState st, long now) {
        float fbW = ImGui.getIO().getDisplaySizeX();
        float s = AiImGuiRuntime.get().getAppliedUiScale();
        float pad = 16.0f * s;
        float topY = pad;
        String keyName = displayText(LiuhuiAiHudClient.getToggleKeyDisplayName());
        ImDrawList dl = ImGui.getForegroundDrawList();

        // Queued Agent Toast
        HarnessHudState.ToastNotification toast = st.getActiveToast(now);
        if (toast != null) {
            float alpha = st.getToastAlpha(now);
            int aBg = Math.max(0, Math.min(242, Math.round(alpha * 242)));
            int aFull = Math.max(0, Math.min(255, Math.round(alpha * 255)));
            if (aBg > 10) {
                float tw = Math.min(372.0f * s, fbW - pad * 2.0f);
                float th = 68.0f * s;
                float slide = (1.0f - Math.min(1.0f, alpha * 1.4f)) * 14.0f * s;
                float tx = fbW - tw - pad;
                float ty = topY - slide;

                AiImGuiTheme.drawSoftDropShadow(dl, tx, ty, tw, th, 14.0f * s, 0x3A000000, 2, s);
                dl.addRectFilled(tx, ty, tx + tw, ty + th, AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_3_CARD, aBg), 14.0f * s);
                dl.addRectFilled(tx, ty + 12.0f * s, tx + 3.5f * s, ty + th - 12.0f * s,
                        AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, aFull), 2.0f * s);

                AiImGuiRuntime.get().pushCaptionFont();
                String hint = net.liuhui.ai.hud.HudI18n.t("Press ") + keyName + net.liuhui.ai.hud.HudI18n.t(" to open");
                float hintW = ImGui.calcTextSize(hint).x;
                int queued = st.getQueuedToastCount();
                String titleTxt = displayText("Agent · " + toast.title()) + (queued > 0 ? " (+" + queued + ")" : "");
                dl.addText(tx + 14.0f * s, ty + 12.0f * s, AiImGuiTheme.withAlpha(AiImGuiTheme.TEXT_PRIMARY, aFull),
                        clipTextToWidth(titleTxt, tw - hintW - 28.0f * s));
                dl.addText(tx + tw - hintW - 14.0f * s, ty + 12.0f * s, AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, aFull), hint);
                dl.addText(tx + 14.0f * s, ty + 36.0f * s, AiImGuiTheme.withAlpha(AiImGuiTheme.TEXT_MUTED, aFull),
                        clipTextToWidth(displayText(toast.message()), tw - 28.0f * s));
                AiImGuiRuntime.get().popFontSafe();
                topY += th + 8.0f * s;
            }
        }

        // Ctrl+P Pinned Mini-Inspector HUD (sleek 276dp translucent telemetry + active task card)
        if (st.isPinnedMiniHud()) {
            float mw = Math.min(276.0f * s, fbW - pad * 2.0f);
            float mh = 96.0f * s;
            float mx = fbW - mw - pad;
            float my = topY;
            HarnessHudState.TelemetrySnapshot tel = st.getTelemetry();

            dl.addRectFilled(mx, my, mx + mw, my + mh, AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_1_SIDEBAR, 224), 14.0f * s);
            AiImGuiTheme.drawSpecularTopEdge(dl, mx, my, mw, 14.0f * s, AiImGuiTheme.SPECULAR_TOP_EDGE);
            AiImGuiTheme.drawIconHarnessBolt(dl, mx + 18.0f * s, my + 18.0f * s, 6.0f * s, AiImGuiTheme.ACCENT_HARNESS);

            AiImGuiRuntime.get().pushCaptionFont();
            String tpsStr = tel.hasValidSample() && tel.tps1m() >= 0.0
                    ? String.format(Locale.US, "%.1f TPS  ·  MSPT %.1fms", tel.tps1m(), Math.max(0.0, tel.msptP50()))
                    : "TPS —  ·  MSPT —";
            dl.addText(mx + 30.0f * s, my + 11.0f * s, AiImGuiTheme.TEXT_PRIMARY, tpsStr);

            String taskLine = st.isBusy()
                    ? String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("Running %.1fs · %s"), st.getLiveElapsedMs(now) / 1000.0, displayText(st.getStageText()))
                    : (st.getAgentUnreadCount() > 0 ? st.getAgentUnreadCount() + net.liuhui.ai.hud.HudI18n.t(" unread alerts") : net.liuhui.ai.hud.HudI18n.t("Idle · Ctrl+P to unpin"));
            dl.addText(mx + 14.0f * s, my + 34.0f * s, AiImGuiTheme.TEXT_MUTED, clipTextToWidth(taskLine, mw - 28.0f * s));
            AiImGuiRuntime.get().popFontSafe();

            // Compact mini sparkline
            List<Double> hist = tel.msptHistory();
            float spX = mx + 14.0f * s;
            float spY = my + 56.0f * s;
            float spW = mw - 28.0f * s;
            float spH = 28.0f * s;
            dl.addRectFilled(spX, spY, spX + spW, spY + spH, AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_CODE_BG, 190), 6.0f * s);
            if (hist.size() >= 2) {
                double maxV = 50.0;
                for (double v : hist) if (v > maxV) maxV = v * 1.1;
                dl.pathClear();
                for (int i = 0; i < hist.size(); i++) {
                    float px = spX + 4.0f * s + (i / (float) (hist.size() - 1)) * (spW - 8.0f * s);
                    float py = spY + spH - 3.0f * s - (float) Math.max(0.0, Math.min(1.0, hist.get(i) / maxV)) * (spH - 6.0f * s);
                    dl.pathLineTo(px, py);
                }
                dl.pathStroke(AiImGuiTheme.ACCENT_HARNESS, 0, Math.max(1.2f, 1.5f * s));
            }
            topY += mh + 8.0f * s;
        }

        // Live Thinking / Unread Mini Pill
        if (st.shouldShowFloatingMiniPill()) {
            String label;
            int dotCol;
            if (st.isBusy()) {
                label = String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("[%s] Thinking %.1fs"), keyName, st.getLiveElapsedMs(now) / 1000.0);
                dotCol = AiImGuiTheme.ACCENT_HARNESS;
            } else if (st.getAgentUnreadCount() > 0) {
                label = "[" + keyName + "] " + st.getAgentUnreadCount() + net.liuhui.ai.hud.HudI18n.t(" alerts");
                dotCol = AiImGuiTheme.ACCENT_AGENT;
            } else {
                label = "[" + keyName + "] " + st.getUnreadCount() + net.liuhui.ai.hud.HudI18n.t(" new replies");
                dotCol = AiImGuiTheme.ACCENT_CODEX_BLUE;
            }
            AiImGuiRuntime.get().pushCaptionFont();
            ImVec2 sz = ImGui.calcTextSize(label);
            float pw = sz.x + 30.0f * s;
            float ph = Math.max(28.0f * s, sz.y + 12.0f * s);
            float px = fbW - pw - pad;
            dl.addRectFilled(px, topY, px + pw, topY + ph, AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_3_CARD, 232), ph * 0.5f);
            dl.addCircleFilled(px + 13.0f * s, topY + ph * 0.5f, 3.8f * s, dotCol, 12);
            dl.addText(px + 22.0f * s, topY + (ph - sz.y) * 0.5f, AiImGuiTheme.TEXT_PRIMARY, label);
            AiImGuiRuntime.get().popFontSafe();
        }
    }

    // =========================================================================
    // 2. Full Desktop Studio Frame (4-Layer Borderless Elevation)
    // =========================================================================

    private static void renderStudioFrame(class_310 client, HarnessHudState st, long now, float dt) {
        float fbW = ImGui.getIO().getDisplaySizeX();
        float fbH = ImGui.getIO().getDisplaySizeY();
        float s = AiImGuiRuntime.get().getAppliedUiScale();

        if (!st.canUseHarness() && st.getUiMode() == HarnessHudState.UiMode.HARNESS) {
            st.setUiMode(HarnessHudState.UiMode.CHAT);
        }
        if (!st.canUseAgent() && st.getUiMode() == HarnessHudState.UiMode.AGENT) {
            st.setUiMode(HarnessHudState.UiMode.CHAT);
        }

        // Sync composer draft cleanly on domain switch or external update (NEVER mutate!)
        String curDraft = st.getInputDraft();
        if (st.getUiMode() != lastSyncedMode || !curDraft.equals(lastSyncedDraft)) {
            composerBuf.set(curDraft);
            if (curDraft.isEmpty() && !lastSyncedDraft.isEmpty()) {
                composerGen++;
            }
            lastSyncedDraft = curDraft;
            lastSyncedMode = st.getUiMode();
        }

        // Left Alt Hold-to-Peek (18% alpha when input isn't focused so builders see their world!)
        boolean peekActive = altPeekHeld && !AiImGuiRuntime.get().wantTextInput();
        hudAlphaAnim = AiImGuiTheme.lerpExp(hudAlphaAnim, peekActive ? 0.18f : 1.0f, 16.0f, dt);

        boolean full = st.isFullscreenMode();
        float wsW = full ? fbW : Math.min(fbW, Math.max(480.0f * s, fbW * 0.64f));
        float wsX = full ? 0.0f : (fbW - wsW);
        float wsH = fbH;

        AiMotionEngine motion = AiMotionEngine.get();
        float railW = Math.round(54.0f * s);
        boolean canDockHistory = wsW >= 720.0f * s;
        boolean showInlineHistory = st.isHistoryDrawerOpen() && canDockHistory;
        float targetHistW = showInlineHistory ? Math.round(Math.min(248.0f * s, wsW * 0.24f)) : 0.0f;
        float histW = motion.stepHistoryDrawerW(targetHistW, dt);
        if (!canDockHistory) {
            histW = 0.0f;
            motion.snapHistoryDrawerW(0.0f);
        }
        boolean renderInlineHistory = canDockHistory && histW > 4.0f;

        boolean hasRightDomain = st.getUiMode() != HarnessHudState.UiMode.CHAT;
        boolean canDockRight = hasRightDomain && (wsW - railW - targetHistW) >= 680.0f * s;
        boolean showInlineRight = hasRightDomain && st.isRightRailOpen() && canDockRight;
        float targetRightDp = st.getUiMode() == HarnessHudState.UiMode.AGENT ? 300.0f : 320.0f;
        float targetRightW = showInlineRight ? Math.round(Math.min(targetRightDp * s, (wsW - railW - targetHistW) * 0.34f)) : 0.0f;
        float rightW = motion.stepRightDrawerW(targetRightW, dt);
        if (!canDockRight) {
            rightW = 0.0f;
            motion.snapRightDrawerW(0.0f);
        }
        boolean renderInlineRight = canDockRight && rightW > 4.0f;

        ImGui.setNextWindowPos(wsX, 0.0f);
        ImGui.setNextWindowSize(wsW, wsH);
        ImGui.pushStyleVar(ImGuiStyleVar.Alpha, hudAlphaAnim);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 0.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 0.0f);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, AiImGuiTheme.SURF_2_CANVAS);

        int rootFlags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize
                | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoCollapse
                | ImGuiWindowFlags.NoBringToFrontOnFocus | ImGuiWindowFlags.NoScrollbar
                | ImGuiWindowFlags.NoScrollWithMouse;

        if (ImGui.begin("##LiuhuiAiStudioRoot", rootFlags)) {
            if (!full) {
                ImDrawList dl = ImGui.getForegroundDrawList();
                dl.addLine(wsX, 0.0f, wsX, wsH, AiImGuiTheme.withAlpha(AiImGuiTheme.PANE_BORDER, Math.round(255 * hudAlphaAnim)), 1.0f);
            }

            // 1. Far-Left Slim 54dp Muse Icon Rail (SURF_0_ABYSS)
            ImGui.setCursorPos(0.0f, 0.0f);
            renderIconRail(client, st, railW, wsH, s, dt, canDockHistory);

            // 2. Inline History Sidebar (Spring slide + live Kawase frosted glass)
            float curX = railW;
            if (renderInlineHistory) {
                ImGui.setCursorPos(curX, 0.0f);
                renderHistoryDrawer(st, histW, wsH, s, now, false);
                curX += histW;
            }

            // 3. Center Workspace Canvas (SURF_2_CANVAS)
            float centerW = Math.max(240.0f * s, wsW - curX - rightW);
            ImGui.setCursorPos(curX, 0.0f);
            renderCenterWorkspace(client, st, centerW, wsH, s, now, dt, canDockRight, showInlineRight);

            // 4. Right Drawer (AGENT Muse 300dp | HARNESS Inspector 320dp, spring slide + frosted glass)
            if (renderInlineRight) {
                ImGui.setCursorPos(curX + centerW, 0.0f);
                renderRightDrawer(st, rightW, wsH, s, now, dt, false);
            }

            // Soft drop shadow behind active floating popover (drawn inside root so it sits cleanly behind popover!)
            if (!activeImGuiPopup.isEmpty()) {
                renderActivePopoverShadow(st, fbW, fbH, s, now);
            }
        }
        ImGui.end();
        ImGui.popStyleColor(1);
        ImGui.popStyleVar(4);

        // 5. Narrow-screen Floating History Overlay Drawer (frosted glass)
        if (!canDockHistory && historyOverlayOpen) {
            float ovW = Math.min(276.0f * s, wsW - railW - 16.0f * s);
            ImGui.setNextWindowPos(wsX + railW + 6.0f * s, 10.0f * s);
            ImGui.setNextWindowSize(ovW, wsH - 20.0f * s);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 14.0f * s);
            ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
            if (ImGui.begin("##HistoryOverlay", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
                renderHistoryDrawer(st, ovW, wsH - 20.0f * s, s, now, true);
            }
            ImGui.end();
            ImGui.popStyleColor(1);
            ImGui.popStyleVar(2);
        }

        // 6. Narrow-screen Floating Right Overlay Drawer (frosted glass)
        if (hasRightDomain && !canDockRight && st.isCompactRightDrawerOpen()) {
            float ovW = Math.min(340.0f * s, wsW - railW - 16.0f * s);
            ImGui.setNextWindowPos(wsX + wsW - ovW - 10.0f * s, 10.0f * s);
            ImGui.setNextWindowSize(ovW, wsH - 20.0f * s);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 14.0f * s);
            ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
            if (ImGui.begin("##RightOverlay", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
                renderRightDrawer(st, ovW, wsH - 20.0f * s, s, now, dt, true);
            }
            ImGui.end();
            ImGui.popStyleColor(1);
            ImGui.popStyleVar(2);
        }

        // 7. Floating Popovers (Codex Model Picker / Thinking Slider / Plus / Settings / Create Bot / Rename)
        renderActiveFloatingPopover(client, st, fbW, fbH, s, now, dt);

        // 8. Ctrl+K Global Command Palette
        if (st.isCommandPaletteOpen()) {
            renderCommandPalette(st, fbW, fbH, s);
        }
    }

    // =========================================================================
    // 3. Far-Left Slim 54dp Muse Icon Rail (SURF_0_ABYSS, geometric vector icons)
    // =========================================================================

    private static void renderIconRail(
            class_310 client, HarnessHudState st, float rw, float rh, float s, float dt, boolean canDockHistory
    ) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_0_ABYSS);
        ImGui.beginChild("##IconRail", rw, rh, false, ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);

        ImDrawList dl = ImGui.getWindowDrawList();
        float winX = ImGui.getWindowPosX();
        float winY = ImGui.getWindowPosY();
        float btnSz = Math.round(36.0f * s);
        float bx = (rw - btnSz) * 0.5f;
        float gap = Math.round(8.0f * s);
        float startY = Math.round(12.0f * s);
        float y = startY;

        float agentY = startY;
        float chatY = st.canUseAgent() ? (agentY + btnSz + gap) : startY;
        float harnessY = chatY + btnSz + gap;
        float ephemeralY = (st.canUseHarness() ? (harnessY + btnSz + gap) : (chatY + btnSz + gap));
        float targetIndY = switch (st.getUiMode()) {
            case AGENT -> st.canUseAgent() ? agentY : chatY;
            case CHAT -> chatY;
            case HARNESS -> st.canUseHarness() ? harnessY : chatY;
            case EPHEMERAL -> st.isEphemeralEnabled() ? ephemeralY : chatY;
        };
        float glideY = AiMotionEngine.get().stepRailIndicator(targetIndY, dt);
        int glideCol = AiMotionEngine.get().stepRailAccent(domainAccent(st.getUiMode()), dt);
        // Spring-gliding iOS TabBar-style domain indicator pill with soft glow
        dl.addRectFilled(winX + bx - 7.0f * s, winY + glideY + 7.0f * s,
                winX + bx - 2.0f * s, winY + glideY + btnSz - 7.0f * s,
                AiImGuiTheme.withAlpha(glideCol, 60), 2.5f * s);
        dl.addRectFilled(winX + bx - 6.0f * s, winY + glideY + 8.0f * s,
                winX + bx - 3.0f * s, winY + glideY + btnSz - 8.0f * s,
                glideCol, 2.0f * s);

        // Domain #1: Agent (Muse Indigo, server-driven via canUseAgent — hidden on FREE servers!)
        if (st.canUseAgent()) {
            y = railIconButton("##rail_agent", bx, y, btnSz, net.liuhui.ai.hud.HudI18n.t("Personal Agent"),
                    st.getUiMode() == HarnessHudState.UiMode.AGENT, true, AiImGuiTheme.ACCENT_AGENT, st.getAgentUnreadCount(), s,
                    (cx, cy, r, col) -> AiImGuiTheme.drawIconAgentSpark(dl, cx, cy, r, col),
                    () -> {
                        closeAllPopups();
                        HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.AGENT);
                        if (st.supportsV13()) HarnessNetworking.sendAgentList();
                        LiuhuiAiHudClient.savePreferences();
                    });
            y += gap;
        }

        // Domain #2: Chat (Mint Teal)
        y = railIconButton("##rail_chat", bx, y, btnSz, net.liuhui.ai.hud.HudI18n.t("Chat"),
                st.getUiMode() == HarnessHudState.UiMode.CHAT, true, AiImGuiTheme.ACCENT_CHAT, 0, s,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconChatCircle(dl, cx, cy, r, col, Math.max(1.3f, 1.6f * s)),
                () -> {
                    closeAllPopups();
                    HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.CHAT);
                    LiuhuiAiHudClient.savePreferences();
                });
        y += gap;

        // Domain #3: Harness (Electric Cyan, hidden when !canUseHarness)
        if (st.canUseHarness()) {
            y = railIconButton("##rail_harness", bx, y, btnSz,
                    st.isHarnessRestricted() ? net.liuhui.ai.hud.HudI18n.t("Ops Harness (Restricted Architect View)") : net.liuhui.ai.hud.HudI18n.t("Ops Harness"),
                    st.getUiMode() == HarnessHudState.UiMode.HARNESS, true, AiImGuiTheme.ACCENT_HARNESS, 0, s,
                    (cx, cy, r, col) -> AiImGuiTheme.drawIconHarnessBolt(dl, cx, cy, r, col),
                    () -> {
                        closeAllPopups();
                        HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.HARNESS);
                        LiuhuiAiHudClient.savePreferences();
                    });
            y += gap;
        }

        // Domain #4 (V5.7.0 Track B): Ephemeral Creative Mode — ONLY visible when server advertises ephemeralEnabled=true!
        if (st.isEphemeralEnabled()) {
            String ttlHint = st.getEphemeralTtlHours() == 0
                    ? net.liuhui.ai.hud.HudI18n.t("Ephemeral mode (memory-only · no export)")
                    : (net.liuhui.ai.hud.HudI18n.t("Ephemeral mode (") + st.getEphemeralTtlHours() + net.liuhui.ai.hud.HudI18n.t("h auto-purge · export disabled)"));
            y = railIconButton("##rail_ephemeral", bx, y, btnSz, ttlHint,
                    st.getUiMode() == HarnessHudState.UiMode.EPHEMERAL, true, AiImGuiTheme.ACCENT_GOLD_GATE, 0, s,
                    (cx, cy, r, col) -> {
                        dl.addQuad(cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy, col, Math.max(1.3f, 1.6f * s));
                        dl.addCircleFilled(cx, cy, Math.max(1.5f, r * 0.28f), col, 10);
                    },
                    () -> {
                        closeAllPopups();
                        HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.EPHEMERAL);
                    });
            y += gap;
        }

        // Subtle spacer line
        dl.addLine(winX + 14.0f * s, winY + y + 2.0f * s, winX + rw - 14.0f * s, winY + y + 2.0f * s,
                AiImGuiTheme.HAIRLINE_DIVIDER, 1.0f);
        y += Math.round(12.0f * s);

        boolean histActive = canDockHistory ? st.isHistoryDrawerOpen() : historyOverlayOpen;
        y = railIconButton("##rail_hist", bx, y, btnSz, histActive ? net.liuhui.ai.hud.HudI18n.t("Hide History") : net.liuhui.ai.hud.HudI18n.t("History & Personas"),
                histActive, false, AiImGuiTheme.TEXT_PRIMARY, 0, s,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconHistory(dl, cx, cy, r, col, Math.max(1.3f, 1.6f * s)),
                () -> {
                    if (canDockHistory) {
                        st.toggleHistoryDrawer();
                        LiuhuiAiHudClient.savePreferences();
                    } else {
                        historyOverlayOpen = !historyOverlayOpen;
                    }
                });
        y += gap;

        String newBtnTip = st.isEphemeralSessionActive() ? net.liuhui.ai.hud.HudI18n.t("Reset Ephemeral Chat") : net.liuhui.ai.hud.HudI18n.t("New Chat");
        y = railIconButton("##rail_new", bx, y, btnSz, newBtnTip,
                false, false, AiImGuiTheme.TEXT_PRIMARY, 0, s,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconPlus(dl, cx, cy, r, col, Math.max(1.3f, 1.6f * s)),
                () -> {
                    HarnessNetworking.sendNewChat(st.getActivePersonaId(), st.getUiMode());
                    focusComposerNextFrame = true;
                });
        y += gap;

        // Command Palette button (Ctrl+K)
        railIconButton("##rail_cmd", bx, y, btnSz, net.liuhui.ai.hud.HudI18n.t("Command Palette (Ctrl+K)"),
                st.isCommandPaletteOpen(), false, AiImGuiTheme.ACCENT_HARNESS, 0, s,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconSearch(dl, cx, cy, r, col, Math.max(1.3f, 1.5f * s)),
                () -> {
                    st.toggleCommandPaletteOpen();
                    if (st.isCommandPaletteOpen()) focusCmdPaletteNextFrame = true;
                });

        // Bottom: Avatar + Settings sliders icon
        float gearY = rh - btnSz - Math.round(12.0f * s);
        settingsAnchor[0] = winX + rw + 8.0f * s;
        settingsAnchor[1] = winY + gearY + btnSz;
        railIconButton("##rail_set", bx, gearY, btnSz, net.liuhui.ai.hud.HudI18n.t("Settings & Scale"),
                "SETTINGS".equals(activeImGuiPopup), false, AiImGuiTheme.TEXT_PRIMARY, 0, s,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconSliders(dl, cx, cy, r, col, Math.max(1.2f, 1.5f * s)),
                () -> activeImGuiPopup = "SETTINGS".equals(activeImGuiPopup) ? "" : "SETTINGS");

        float avSz = Math.round(28.0f * s);
        float avX = (rw - avSz) * 0.5f;
        float avY = gearY - avSz - Math.round(12.0f * s);
        profileAnchor[0] = winX + rw + 8.0f * s;
        profileAnchor[1] = winY + avY + avSz;
        if (avY > y + btnSz + 12.0f * s) {
            ImGui.setCursorPos(avX, avY);
            boolean avClick = ImGui.invisibleButton("##rail_av_tip", Math.max(1.0f, avSz), Math.max(1.0f, avSz));
            boolean avHov = ImGui.isItemHovered();
            boolean profOpen = "PROFILE".equals(activeImGuiPopup);
            drawPlayerSkinHead(dl, winX + avX, winY + avY, avSz, s, avHov || profOpen);
            int dotCol = st.isConnected() ? AiImGuiTheme.STATE_OK : AiImGuiTheme.ACCENT_GOLD_GATE;
            dl.addCircleFilled(winX + avX + avSz - 1.5f * s, winY + avY + avSz - 1.5f * s, 4.2f * s, AiImGuiTheme.SURF_0_ABYSS, 12);
            dl.addCircleFilled(winX + avX + avSz - 1.5f * s, winY + avY + avSz - 1.5f * s, 2.8f * s, dotCol, 12);
            if (avClick) {
                activeImGuiPopup = profOpen ? "" : "PROFILE";
            }
            if (avHov) {
                String pName = resolveProfilePlayerName(st);
                setTooltipSafe(displayText(st.isConnected()
                        ? (pName + net.liuhui.ai.hud.HudI18n.t(" · Click to view profile"))
                        : net.liuhui.ai.hud.HudI18n.t("Disconnected · Click for details")));
            }
        }
        // Crisp 1px vertical right structural border
        dl.addLine(winX + rw - 0.5f, winY, winX + rw - 0.5f, winY + rh, AiImGuiTheme.PANE_BORDER, 1.0f);
        ImGui.endChild();
        ImGui.popStyleColor(1);
    }

    private static float railIconButton(
            String id, float x, float y, float sz, String tooltip,
            boolean active, boolean isDomain, int accentCol, int badge, float s, VectorIconDrawer icon, Runnable onClick
    ) {
        ImGui.setCursorPos(x, y);
        boolean clicked = ImGui.invisibleButton(id, Math.max(1.0f, sz), Math.max(1.0f, sz));
        boolean hov = ImGui.isItemHovered();

        ImDrawList dl = ImGui.getWindowDrawList();
        float rx = ImGui.getItemRectMinX();
        float ry = ImGui.getItemRectMinY();
        if (active) {
            int bgCol = isDomain ? AiImGuiTheme.withAlpha(accentCol, 34) : AiImGuiTheme.SURF_HOVER_PILL;
            dl.addRectFilled(rx, ry, rx + sz, ry + sz, bgCol, 10.0f * s);
        } else if (hov) {
            dl.addRectFilled(rx, ry, rx + sz, ry + sz, AiImGuiTheme.SURF_HOVER_PILL, 10.0f * s);
        }
        int col = active ? accentCol : (hov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_MUTED);
        icon.draw(rx + sz * 0.5f, ry + sz * 0.5f, sz * 0.25f, col);

        if (badge > 0) {
            AiImGuiRuntime.get().pushCaptionFont();
            String bt = badge > 9 ? "9+" : String.valueOf(badge);
            ImVec2 bs = ImGui.calcTextSize(bt);
            float bw = Math.max(15.0f * s, bs.x + 6.0f * s);
            float bh = Math.max(14.0f * s, bs.y + 2.0f * s);
            dl.addRectFilled(rx + sz - bw + 3.0f * s, ry - 3.0f * s, rx + sz + 3.0f * s, ry - 3.0f * s + bh,
                    AiImGuiTheme.ACCENT_AGENT, bh * 0.5f);
            dl.addText(rx + sz - bw + 3.0f * s + (bw - bs.x) * 0.5f, ry - 3.0f * s + (bh - bs.y) * 0.5f, 0xFFFFFFFF, bt);
            AiImGuiRuntime.get().popFontSafe();
        }
        if (hov) setTooltipSafe(displayText(tooltip));
        if (clicked && onClick != null) onClick.run();
        return y + sz;
    }

    // =========================================================================
    // 4. Gemini-Style Borderless History Sidebar (SURF_1_SIDEBAR)
    // =========================================================================

    private static void renderHistoryDrawer(
            HarnessHudState st, float w, float h, float s, long now, boolean isOverlay
    ) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 14.0f * s);
        ImGui.beginChild("##HistoryDrawer", w, h, ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);

        ImDrawList dl = ImGui.getWindowDrawList();
        float hWinX0 = ImGui.getWindowPosX();
        float hWinY0 = ImGui.getWindowPosY();
        AiImGuiTheme.drawFrostedSurface(dl, hWinX0, hWinY0, w, h, isOverlay ? 14.0f * s : 0.0f,
                AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_1_SIDEBAR, 0xD8), 0,
                ImGui.getIO().getDisplaySizeX(), ImGui.getIO().getDisplaySizeY(), isOverlay);
        String domainLabel = st.getUiMode() == HarnessHudState.UiMode.HARNESS ? net.liuhui.ai.hud.HudI18n.t("Harness Sessions")
                : (st.getUiMode() == HarnessHudState.UiMode.AGENT ? net.liuhui.ai.hud.HudI18n.t("Agent History") : net.liuhui.ai.hud.HudI18n.t("Chat History"));
        AiImGuiRuntime.get().pushBoldFont();
        ImGui.textUnformatted(domainLabel);
        AiImGuiRuntime.get().popFontSafe();
        ImGui.sameLine(w - (isOverlay ? 76.0f : 48.0f) * s);
        if (ghostIconButton("##hist_new", 24.0f * s,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconPlus(dl, cx, cy, r, col, Math.max(1.3f, 1.5f * s)))) {
            HarnessNetworking.sendNewChat(st.getActivePersonaId(), st.getUiMode());
            focusComposerNextFrame = true;
            if (isOverlay) historyOverlayOpen = false;
        }
        if (isOverlay) {
            ImGui.sameLine(0, 4.0f * s);
            if (ghostIconButton("##hist_close", 24.0f * s,
                    (cx, cy, r, col) -> AiImGuiTheme.drawIconClose(dl, cx, cy, r, col, Math.max(1.3f, 1.5f * s)))) {
                historyOverlayOpen = false;
            }
        }
        ImGui.dummy(0, 6.0f * s);

        boolean showPersonas = st.getUiMode() == HarnessHudState.UiMode.CHAT;
        float styleAreaH = showPersonas ? Math.max(150.0f * s, Math.min(260.0f * s, h * 0.34f)) : 0.0f;
        float sessionsH = Math.max(80.0f * s, h - styleAreaH - 64.0f * s);

        ImGui.beginChild("##HistorySessionsList", 0.0f, sessionsH, false);
        List<HarnessHudState.SessionItem> modeSessions = st.getSessionsForCurrentMode();
        if (modeSessions.isEmpty() && !st.supportsV14()) {
            modeSessions = st.getSessions();
        }
        List<HarnessHudState.SessionItem> pinned = new ArrayList<>();
        List<HarnessHudState.SessionItem> recent = new ArrayList<>();
        for (HarnessHudState.SessionItem sess : modeSessions) {
            if (sess.pinned()) pinned.add(sess);
            else recent.add(sess);
        }
        boolean allowDelete = modeSessions.size() > 1;

        if (!pinned.isEmpty()) {
            AiImGuiRuntime.get().pushCaptionFont();
            textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Pinned"));
            AiImGuiRuntime.get().popFontSafe();
            for (HarnessHudState.SessionItem sess : pinned) {
                renderSessionRow(st, sess, allowDelete, now, s, isOverlay);
            }
            ImGui.dummy(0, 8.0f * s);
        }
        AiImGuiRuntime.get().pushCaptionFont();
        textDisabledSafe(recent.isEmpty() && pinned.isEmpty() ? net.liuhui.ai.hud.HudI18n.t("No sessions yet") : net.liuhui.ai.hud.HudI18n.t("Recent"));
        AiImGuiRuntime.get().popFontSafe();
        for (HarnessHudState.SessionItem sess : recent) {
            renderSessionRow(st, sess, allowDelete, now, s, isOverlay);
        }
        ImGui.endChild();

        // Persona style selector (shown in Chat domain only — Harness stays focused SRE/Architect!)
        if (showPersonas) {
            ImGui.dummy(0, 4.0f * s);
            AiImGuiRuntime.get().pushCaptionFont();
            textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Personas"));
            ImGui.sameLine(Math.max(80.0f, w - 74.0f * s));
            ImGui.beginDisabled(!st.canCreateCustomBot());
            if (ghostTextPill(net.liuhui.ai.hud.HudI18n.t("+ New"), false, AiImGuiTheme.ACCENT_CHAT, s)) {
                botNameBuf.set("");
                botStyleBuf.set("");
                activeImGuiPopup = "CREATE_BOT";
            }
            ImGui.endDisabled();
            AiImGuiRuntime.get().popFontSafe();

            ImGui.beginChild("##StyleList", 0.0f, 0.0f, false);
            for (HarnessHudState.PersonaItem p : st.getAllPersonas()) {
                boolean active = p.id().equalsIgnoreCase(st.getActivePersonaId());
                ImGui.pushID("persona_" + p.id());
                int texId = AiImGuiRuntime.get().getAvatarTextureId(p.id());
                float avSz = 20.0f * s;
                ImVec2 rp = ImGui.getCursorScreenPos();
                if (texId > 0) {
                    ImGui.getWindowDrawList().addImageRounded(texId, rp.x + 2.0f * s, rp.y + 3.0f * s,
                            rp.x + 2.0f * s + avSz, rp.y + 3.0f * s + avSz, 0, 0, 1, 1, 0xFFFFFFFF, avSz * 0.5f);
                }
                ImGui.setCursorPosX(ImGui.getCursorPosX() + avSz + 8.0f * s);
                String pLabel = safeImGuiLabel(p.name()) + (p.custom() ? net.liuhui.ai.hud.HudI18n.t(" · Custom") : "");
                float selW = Math.max(40.0f, ImGui.getContentRegionAvailX() - (p.custom() ? 38.0f * s : 0.0f));
                if (active) ImGui.pushStyleColor(ImGuiCol.Header, AiImGuiTheme.SURF_HOVER_PILL);
                if (ImGui.selectable(pLabel, active, 0, selW, avSz + 6.0f * s)) {
                    HarnessNetworking.sendSwitchPersona(p);
                    if (isOverlay) historyOverlayOpen = false;
                }
                if (active) ImGui.popStyleColor(1);
                if (p.custom()) {
                    ImGui.sameLine(0, 4.0f * s);
                    boolean armed = st.isPendingDeleteBot(p.id(), now);
                    if (armed) ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_ERR, 160));
                    if (ImGui.button(armed ? net.liuhui.ai.hud.HudI18n.t("Confirm") : net.liuhui.ai.hud.HudI18n.t("Del"))) {
                        if (st.requestDeleteBotConfirm(p.id(), now)) HarnessNetworking.sendDeleteBot(p.id());
                    }
                    if (armed) ImGui.popStyleColor(1);
                }
                ImGui.popID();
            }
            ImGui.endChild();
        }

        // Crisp 1px vertical right structural border (or rounded rim when overlay)
        float hWinX = ImGui.getWindowPosX();
        float hWinY = ImGui.getWindowPosY();
        if (isOverlay) {
            dl.addRect(hWinX + 0.5f, hWinY + 0.5f, hWinX + w - 0.5f, hWinY + h - 0.5f,
                    AiImGuiTheme.POPUP_BORDER_COL, 14.0f * s, 0, 1.0f);
        } else {
            dl.addLine(hWinX + w - 0.5f, hWinY, hWinX + w - 0.5f, hWinY + h, AiImGuiTheme.PANE_BORDER, 1.0f);
        }

        ImGui.endChild();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    private static void renderSessionRow(
            HarnessHudState st, HarnessHudState.SessionItem sess,
            boolean allowDelete, long now, float s, boolean isOverlay
    ) {
        ImGui.pushID("sess_" + sess.id());
        String rawTitle = (sess.title() == null || sess.title().isBlank()) ? net.liuhui.ai.hud.HudI18n.t("New Chat") : displayText(sess.title());
        if (st.getUiMode() == HarnessHudState.UiMode.HARNESS && rawTitle.endsWith(net.liuhui.ai.hud.HudI18n.t("· New Chat"))) {
            rawTitle = net.liuhui.ai.hud.HudI18n.t("Ops Harness · New");
        }
        ImDrawList dl = ImGui.getWindowDrawList();
        ImVec2 rp = ImGui.getCursorScreenPos();
        float avail = Math.max(60.0f, ImGui.getContentRegionAvailX());
        float rowH = Math.round(30.0f * s);

        if (ImGui.invisibleButton("##srow", avail - 24.0f * s, rowH)) {
            HarnessNetworking.sendSwitchSession(sess.id());
            if (isOverlay) historyOverlayOpen = false;
        }
        if (ImGui.isItemClicked(ImGuiMouseButton.Right)) {
            ImGui.openPopup("ctx_" + sess.id());
        }
        boolean hov = ImGui.isItemHovered();
        if (sess.active() || hov) {
            dl.addRectFilled(rp.x, rp.y, rp.x + avail, rp.y + rowH,
                    sess.active() ? AiImGuiTheme.SURF_HOVER_PILL : AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_HOVER_PILL, 120),
                    8.0f * s);
        }
        if (sess.active()) {
            dl.addRectFilled(rp.x, rp.y + 7.0f * s, rp.x + 2.5f * s, rp.y + rowH - 7.0f * s, domainAccent(st.getUiMode()), 2.0f * s);
        }
        float txtX = rp.x + (sess.pinned() ? 22.0f * s : 10.0f * s);
        if (sess.pinned()) {
            AiImGuiTheme.drawIconPin(dl, rp.x + 12.0f * s, rp.y + rowH * 0.5f, 4.8f * s, true,
                    AiImGuiTheme.ACCENT_GOLD_GATE, 1.3f);
        }

        // ··· menu trigger on right side (shown on hover/active; otherwise Muse-style relative age!)
        ImGui.setCursorScreenPos(rp.x + avail - 22.0f * s, rp.y + (rowH - 20.0f * s) * 0.5f);
        if (ImGui.invisibleButton("##smore", 20.0f * s, 20.0f * s)) {
            ImGui.openPopup("ctx_" + sess.id());
        }
        boolean moreHov = ImGui.isItemHovered();
        boolean showMore = hov || moreHov || sess.active();
        float rightReserved = 26.0f * s;
        if (showMore) {
            AiImGuiTheme.drawIconMoreDots(dl, rp.x + avail - 12.0f * s, rp.y + rowH * 0.5f, 5.5f * s,
                    moreHov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_MUTED);
        } else if (sess.updatedAt() > 0L) {
            String age = HarnessHudState.formatRelativeAge(sess.updatedAt(), now);
            if (!age.isEmpty()) {
                AiImGuiRuntime.get().pushCaptionFont();
                ImVec2 as = ImGui.calcTextSize(age);
                dl.addText(rp.x + avail - as.x - 8.0f * s, rp.y + (rowH - as.y) * 0.5f, AiImGuiTheme.TEXT_PLACEHOLDER, age);
                rightReserved = as.x + 16.0f * s;
                AiImGuiRuntime.get().popFontSafe();
            }
        }

        ImVec2 ts = ImGui.calcTextSize(rawTitle);
        dl.addText(txtX, rp.y + (rowH - ts.y) * 0.5f,
                sess.active() ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_SECONDARY,
                clipTextToWidth(rawTitle, Math.max(32.0f * s, avail - (txtX - rp.x) - rightReserved)));

        if (ImGui.beginPopup("ctx_" + sess.id())) {
            if (ImGui.menuItem(sess.pinned() ? net.liuhui.ai.hud.HudI18n.t("Unpin") : net.liuhui.ai.hud.HudI18n.t("Pin to Top"))) {
                HarnessNetworking.sendPinSession(sess.id(), !sess.pinned());
            }
            if (ImGui.menuItem(net.liuhui.ai.hud.HudI18n.t("Rename..."))) {
                renamingSessionId = sess.id();
                renameBuf.set(rawTitle);
                activeImGuiPopup = "RENAME";
                openRenamePopupNextFrame = true;
            }
            if (ImGui.menuItem(net.liuhui.ai.hud.HudI18n.t("Clear Session..."))) {
                confirmSessionActionKind = "CLEAR";
                confirmSessionId = sess.id();
                confirmSessionTitle = rawTitle;
                activeImGuiPopup = "CONFIRM_SESSION_ACTION";
            }
            ImGui.separator();
            ImGui.beginDisabled(!allowDelete);
            if (ImGui.menuItem(net.liuhui.ai.hud.HudI18n.t("Delete Session..."))) {
                confirmSessionActionKind = "DELETE";
                confirmSessionId = sess.id();
                confirmSessionTitle = rawTitle;
                activeImGuiPopup = "CONFIRM_SESSION_ACTION";
            }
            ImGui.endDisabled();
            ImGui.endPopup();
        }
        ImGui.popID();
    }

    // =========================================================================
    // 5. Center Workspace (TopBar + Non-Disruptive Feed + Floating Capsule Composer)
    // =========================================================================

    private static void renderCenterWorkspace(
            class_310 client, HarnessHudState st, float cw, float ch, float s, long now, float dt,
            boolean canDockRight, boolean showInlineRight
    ) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_2_CANVAS);
        ImGui.beginChild("##CenterWorkspace", cw, ch, false, ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);

        float topH = Math.round(48.0f * s);
        renderTopBar(st, cw, topH, s, canDockRight, showInlineRight);

        float statusNoticeH = st.getStatusNotice(now).isEmpty() ? 0.0f : (26.0f * s);
        List<HarnessHudState.PersonaItem> mentions = st.getInputDraft().equals(mentionDismissedDraft)
                ? List.of() : st.getMentionSuggestions();
        float mentionH = (!mentions.isEmpty() && activeImGuiPopup.isEmpty())
                ? Math.min(180.0f * s, mentions.size() * 30.0f * s + 14.0f * s) : 0.0f;

        lastUiScale = s;
        float chipRowH = (st.getUiMode() == HarnessHudState.UiMode.HARNESS && st.hasAttachedContextChips()) ? 26.0f * s : 0.0f;
        float estimatedComposerH = animInputH + 34.0f * s + chipRowH + 22.0f * s + 10.0f * s;
        float feedH = Math.max(80.0f * s, ch - topH - estimatedComposerH - statusNoticeH - mentionH - 2.0f * s);

        renderFeed(client, st, cw, feedH, s, now, dt);

        if (statusNoticeH > 0.0f) renderStatusNoticeBar(st, cw, s, now);
        if (mentionH > 0.0f) renderMentionPopup(st, mentions, cw, mentionH, s);

        renderUnifiedCapsuleComposer(st, cw, s, now, dt);

        ImGui.endChild();
        ImGui.popStyleColor(1);
    }

    private static void renderTopBar(
            HarnessHudState st, float cw, float th, float s, boolean canDockRight, boolean showInlineRight
    ) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 20.0f * s, 10.0f * s);
        ImGui.beginChild("##TopBar", cw, th, ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);

        ImDrawList dl = ImGui.getWindowDrawList();
        int accent = domainAccent(st.getUiMode());
        ImVec2 lp = ImGui.getCursorScreenPos();
        float iconY = lp.y + 11.0f * s;
        if (st.getUiMode() == HarnessHudState.UiMode.AGENT) {
            AiImGuiTheme.drawIconAgentSpark(dl, lp.x + 8.0f * s, iconY, 7.0f * s, accent);
        } else if (st.getUiMode() == HarnessHudState.UiMode.CHAT) {
            AiImGuiTheme.drawIconChatCircle(dl, lp.x + 8.0f * s, iconY, 7.0f * s, accent, Math.max(1.3f, 1.6f * s));
        } else if (st.getUiMode() == HarnessHudState.UiMode.EPHEMERAL) {
            float cx = lp.x + 8.0f * s;
            float r = 6.5f * s;
            dl.addQuad(cx, iconY - r, cx + r, iconY, cx, iconY + r, cx - r, iconY, accent, Math.max(1.3f, 1.6f * s));
        } else {
            AiImGuiTheme.drawIconHarnessBolt(dl, lp.x + 8.0f * s, iconY, 7.0f * s, accent);
        }

        ImGui.setCursorPosX(ImGui.getCursorPosX() + 24.0f * s);
        AiImGuiRuntime.get().pushBoldFont();
        ImGui.textUnformatted(st.getUiMode().label());
        AiImGuiRuntime.get().popFontSafe();
        ImGui.sameLine(0, 8.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        String sub = st.getUiMode() == HarnessHudState.UiMode.HARNESS
                ? (st.isHarnessRestricted() ? net.liuhui.ai.hud.HudI18n.t("Restricted Harness · Read-Only & Proposals") : net.liuhui.ai.hud.HudI18n.t("Ops & Diagnostics"))
                : (st.getUiMode() == HarnessHudState.UiMode.AGENT ? net.liuhui.ai.hud.HudI18n.t("Personal Agent")
                : (st.getUiMode() == HarnessHudState.UiMode.EPHEMERAL
                    ? (st.getEphemeralTtlHours() == 0 ? net.liuhui.ai.hud.HudI18n.t("Ephemeral · Memory-Only") : (net.liuhui.ai.hud.HudI18n.t("Ephemeral · ") + st.getEphemeralTtlHours() + net.liuhui.ai.hud.HudI18n.t("h auto-purge")))
                    : displayText(st.getActivePersonaNameOnly())));
        textDisabledSafe(sub);
        if (!st.isConnected()) {
            ImGui.sameLine(0, 10.0f * s);
            textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.STATE_ERR),
                    AiImGuiTheme.greenF(AiImGuiTheme.STATE_ERR),
                    AiImGuiTheme.blueF(AiImGuiTheme.STATE_ERR),
                    1.0f, net.liuhui.ai.hud.HudI18n.t("Disconnected"));
        }
        AiImGuiRuntime.get().popFontSafe();

        // Right-aligned Export pill (V5.7.0 Track A: enabled for standard sessions, hard-disabled for Ephemeral!) + ghost icon controls
        float btnSz = Math.round(28.0f * s);
        boolean hasRightRailBtn = (st.getUiMode() != HarnessHudState.UiMode.CHAT && st.getUiMode() != HarnessHudState.UiMode.EPHEMERAL);
        float ctrlCount = hasRightRailBtn ? 4 : 3;
        float exportBtnW = Math.round(68.0f * s);
        float rightX = Math.max(180.0f * s, cw - (exportBtnW + 8.0f * s + ctrlCount * (btnSz + 4.0f * s) + 16.0f * s));
        ImGui.sameLine(rightX);
        boolean canExport = st.canExportCurrentSession();
        AiImGuiRuntime.get().pushCaptionFont();
        if (!canExport) ImGui.beginDisabled(true);
        if (ghostTextPill(net.liuhui.ai.hud.HudI18n.t("Export .md##tb_export"), false, accent, s) && canExport) {
            String activeSid = st.getActiveSessionId();
            String title = "";
            if (activeSid != null && !activeSid.isBlank()) {
                for (HarnessHudState.SessionItem si : st.getSessions()) {
                    if (activeSid.equals(si.id()) && si.title() != null && !si.title().isBlank()) {
                        title = si.title();
                        break;
                    }
                }
            }
            if (title.isBlank()) {
                title = "ChunkHelm Session";
            }
            var res = net.liuhui.ai.hud.HudChatExporter.exportSessionMarkdown(
                    LiuhuiAiHudClient.resolveGameRunDir(), title, st.getFeed(),
                    st.isEphemeralSessionActive(), System.currentTimeMillis());
            st.setStatusNotice(res.message(), 4_000L);
        }
        if (!canExport) ImGui.endDisabled();
        if (ImGui.isItemHovered(imgui.flag.ImGuiHoveredFlags.AllowWhenDisabled)) {
            setTooltipSafe(canExport
                    ? net.liuhui.ai.hud.HudI18n.t("Export this session to local Markdown (liuhui-ai-exports/)")
                    : net.liuhui.ai.hud.HudI18n.t("Export is disabled in Ephemeral mode"));
        }
        AiImGuiRuntime.get().popFontSafe();

        ImGui.sameLine(0, 6.0f * s);
        if (ghostIconButton("##tb_pin", btnSz,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconPin(dl, cx, cy, r, st.isPinnedMiniHud(),
                        st.isPinnedMiniHud() ? AiImGuiTheme.ACCENT_HARNESS : col, Math.max(1.2f, 1.4f * s)))) {
            st.togglePinnedMiniHud();
            LiuhuiAiHudClient.savePreferences();
            st.setStatusNotice(st.isPinnedMiniHud() ? net.liuhui.ai.hud.HudI18n.t("Mini monitor pinned (Ctrl+P)") : net.liuhui.ai.hud.HudI18n.t("Mini monitor unpinned"), 2_000L);
        }
        if (ImGui.isItemHovered()) setTooltipSafe(net.liuhui.ai.hud.HudI18n.t("Pin Mini Monitor (Ctrl+P)"));

        if (hasRightRailBtn) {
            ImGui.sameLine(0, 4.0f * s);
            boolean open = canDockRight ? st.isRightRailOpen() : st.isCompactRightDrawerOpen();
            if (ghostIconButton("##tb_panel", btnSz,
                    (cx, cy, r, col) -> AiImGuiTheme.drawIconSidebarToggle(dl, cx, cy, r,
                            open ? accent : col, Math.max(1.2f, 1.4f * s)))) {
                if (canDockRight) {
                    st.toggleRightRailOpen();
                    LiuhuiAiHudClient.savePreferences();
                } else {
                    st.toggleCompactRightDrawerOpen();
                }
            }
            if (ImGui.isItemHovered()) setTooltipSafe(open ? net.liuhui.ai.hud.HudI18n.t("Hide Inspector") : net.liuhui.ai.hud.HudI18n.t("Open Inspector"));
        }
        ImGui.sameLine(0, 4.0f * s);
        if (ghostIconButton("##tb_full", btnSz,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconFullscreen(dl, cx, cy, r, st.isFullscreenMode(), col, Math.max(1.2f, 1.4f * s)))) {
            st.toggleFullscreenMode();
            LiuhuiAiHudClient.savePreferences();
        }
        if (ImGui.isItemHovered()) setTooltipSafe(st.isFullscreenMode() ? net.liuhui.ai.hud.HudI18n.t("Dock Side Panel") : net.liuhui.ai.hud.HudI18n.t("Fullscreen"));
        ImGui.sameLine(0, 4.0f * s);
        if (ghostIconButton("##tb_close", btnSz,
                (cx, cy, r, col) -> AiImGuiTheme.drawIconClose(dl, cx, cy, r, col, Math.max(1.3f, 1.6f * s)))) {
            class_310 c = class_310.method_1551();
            if (c != null) c.method_1507(null);
        }
        if (ImGui.isItemHovered()) setTooltipSafe(net.liuhui.ai.hud.HudI18n.t("Close (Esc)"));

        // Crisp 1px bottom structural hairline directly under TopBar
        float tbX = ImGui.getWindowPosX();
        float tbY = ImGui.getWindowPosY();
        dl.addLine(tbX, tbY + th - 0.5f, tbX + cw, tbY + th - 0.5f, AiImGuiTheme.PANE_BORDER, 1.0f);

        ImGui.endChild();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    private static void renderFeed(
            class_310 client, HarnessHudState st, float cw, float fh, float s, long now, float dt
    ) {
        float colMaxDp = st.getUiMode() == HarnessHudState.UiMode.HARNESS ? 840.0f : 780.0f;
        float contentW = Math.max(200.0f * s, Math.min(cw - 40.0f * s, colMaxDp * s));
        float sidePad = Math.max(18.0f * s, (cw - contentW) * 0.5f);

        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0x00000000);
        // NO AlwaysVerticalScrollbar — scrollbar appears only when content overflows!
        ImGui.beginChild("##FeedScroll", cw, fh, false, ImGuiWindowFlags.None);

        // V5.7.0 Track B: Anti-leak tiled background watermark ONLY in Ephemeral Creative mode (NEVER in standard CHAT/AGENT/HARNESS!)
        if (st.isEphemeralSessionActive()) {
            String wmText = st.getEphemeralWatermarkText();
            if (wmText != null && !wmText.isBlank()) {
                renderEphemeralViewportWatermark(
                        ImGui.getWindowDrawList(),
                        ImGui.getWindowPosX(), ImGui.getWindowPosY(), cw, fh,
                        wmText, s);
            }
        }

        float scrollY = ImGui.getScrollY();
        float maxScrollY = ImGui.getScrollMaxY();
        boolean nearBottom = (maxScrollY <= 24.0f * s) || (scrollY >= maxScrollY - 48.0f * s);
        st.setPinnedBottomForMode(st.getUiMode(), nearBottom);

        String modeKey = st.getUiMode().wire() + ":" + st.getActiveSessionId();
        boolean modeChanged = !modeKey.equals(lastFeedModeKey);
        if (modeChanged) {
            lastFeedModeKey = modeKey;
            scrollFeedToBottomNextFrame = true;
            lastFeedSize = -1;
        }

        ImGui.setCursorPosY(ImGui.getCursorPosY() + 14.0f * s);
        // True centered reading column: indent + wrap pos keep EVERY line, markdown block, and card aligned!
        ImGui.indent(sidePad);
        ImGui.pushTextWrapPos(sidePad + contentW);

        if (st.getUiMode() == HarnessHudState.UiMode.AGENT) {
            renderAgentMainFeed(st, contentW, sidePad, s, now, dt);
        } else {
            List<HarnessHudState.FeedEntry> feed = st.getFeed();
            if (feed.isEmpty() && !st.isBusy()) {
                renderDomainEmptyState(st, contentW, sidePad, fh, s);
            } else {
                for (HarnessHudState.FeedEntry entry : feed) {
                    float appear = AiMotionEngine.get().stepEntryAppear(entry.id(), dt);
                    boolean animating = appear < 0.999f;
                    float slideY = animating ? (1.0f - appear) * 10.0f * s : 0.0f;
                    if (animating) {
                        ImGui.setCursorPosY(ImGui.getCursorPosY() + slideY);
                        ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.05f, appear));
                    }
                    if (entry.isUser()) {
                        renderUserBubble(client, entry, contentW, s, now);
                    } else {
                        renderAssistantEntry(client, st, entry, contentW, s, now, dt);
                    }
                    if (animating) {
                        ImGui.popStyleVar(1);
                    }
                    ImGui.dummy(0, Math.max(2.0f * s, 20.0f * s - slideY));
                }
            }

            // H05: Live STREAM_DELTA streaming bubble scoped strictly to active mode & session!
            if (st.isStreamingVisibleForCurrentView()) {
                renderLiveStreamingBlock(st, contentW, s, now, dt);
                ImGui.dummy(0, 14.0f * s);
            }
        }

        // V5.7.5 R2: Auto-scroll across ALL domains (including AGENT mode!) when new feed items arrive
        List<HarnessHudState.FeedEntry> curFeed = st.getFeed();
        if (curFeed.size() != lastFeedSize) {
            if (nearBottom || lastFeedSize < 0) scrollFeedToBottomNextFrame = true;
            lastFeedSize = curFeed.size();
        }

        ImGui.popTextWrapPos();
        ImGui.unindent(sidePad);

        // Non-disruptive scroll: ONLY jump to bottom when pinned or explicitly clicked
        if (scrollFeedToBottomNextFrame) {
            ImGui.setScrollHereY(1.0f);
            scrollFeedToBottomNextFrame = false;
        }
        ImGui.dummy(0, 12.0f * s);
        ImGui.endChild();
        ImGui.popStyleColor(1);

        // V5.4 UX Fix: Render floating "↓ " pill inside its OWN borderless top-level ImGui window
        // so ##FeedScroll never intercepts clicks (fixes "" bug)!
        if (!nearBottom && !hasOpenPopup()) {
            ImVec2 feedBottomLeft = ImGui.getCursorScreenPos();
            int cnt = st.getUnseenCountForMode(st.getUiMode());
            String pillLbl = cnt > 0 ? ("↓ " + cnt + net.liuhui.ai.hud.HudI18n.t(" new items")) : net.liuhui.ai.hud.HudI18n.t("↓ Back to Latest");
            AiImGuiRuntime.get().pushCaptionFont();
            float pw = ImGui.calcTextSize(pillLbl).x + 28.0f * s;
            float ph = 28.0f * s;
            float px = ImGui.getWindowPosX() + (cw - pw) * 0.5f;
            float py = feedBottomLeft.y - ph - 12.0f * s;
            ImGui.setNextWindowPos(px, py, imgui.flag.ImGuiCond.Always);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 0.0f);
            int ovFlags = ImGuiWindowFlags.NoDecoration | ImGuiWindowFlags.NoSavedSettings
                    | ImGuiWindowFlags.NoFocusOnAppearing | ImGuiWindowFlags.AlwaysAutoResize
                    | ImGuiWindowFlags.NoBackground | ImGuiWindowFlags.NoMove;
            if (ImGui.begin("##JumpBottomOverlay", ovFlags)) {
                ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.SURF_4_COMPOSER);
                ImGui.pushStyleColor(ImGuiCol.ButtonHovered, AiImGuiTheme.SURF_HOVER_PILL);
                ImGui.pushStyleColor(ImGuiCol.ButtonActive, AiImGuiTheme.ACCENT_CODEX_BLUE);
                ImGui.pushStyleColor(ImGuiCol.Border, AiImGuiTheme.COMPOSER_BORDER);
                ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, ph * 0.5f);
                ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.0f);
                if (ImGui.button(pillLbl + "##jump_bot", pw, ph)) {
                    scrollFeedToBottomNextFrame = true;
                    st.setPinnedBottomForMode(st.getUiMode(), true);
                }
                ImGui.popStyleVar(2);
                ImGui.popStyleColor(4);
            }
            ImGui.end();
            ImGui.popStyleVar(2);
            AiImGuiRuntime.get().popFontSafe();
        }
    }

    private static void renderDomainEmptyState(
            HarnessHudState st, float contentW, float sidePad, float fh, float s
    ) {
        float topOffset = Math.max(28.0f * s, (fh - 220.0f * s) * 0.40f);
        ImGui.setCursorPosY(ImGui.getCursorPosY() + topOffset);

        int accent = domainAccent(st.getUiMode());
        ImDrawList dl = ImGui.getWindowDrawList();
        ImVec2 bp = ImGui.getCursorScreenPos();
        float badgeSz = Math.round(34.0f * s);
        dl.addRectFilled(bp.x, bp.y, bp.x + badgeSz, bp.y + badgeSz, AiImGuiTheme.withAlpha(accent, 34), 10.0f * s);
        dl.addRect(bp.x, bp.y, bp.x + badgeSz, bp.y + badgeSz, AiImGuiTheme.withAlpha(accent, 90), 10.0f * s, 0, 1.0f);
        if (st.getUiMode() == HarnessHudState.UiMode.HARNESS) {
            AiImGuiTheme.drawIconHarnessBolt(dl, bp.x + badgeSz * 0.5f, bp.y + badgeSz * 0.5f, badgeSz * 0.28f, accent);
        } else {
            AiImGuiTheme.drawIconChatCircle(dl, bp.x + badgeSz * 0.5f, bp.y + badgeSz * 0.5f, badgeSz * 0.28f, accent, Math.max(1.4f, 1.7f * s));
        }

        ImGui.setCursorPosX(ImGui.getCursorPosX() + badgeSz + 12.0f * s);
        ImGui.setCursorPosY(ImGui.getCursorPosY() + 3.0f * s);
        AiImGuiRuntime.get().pushTitleFont();
        String hero = st.getUiMode() == HarnessHudState.UiMode.HARNESS
                ? net.liuhui.ai.hud.HudI18n.t("ChunkHelm Ops & Architecture Studio")
                : (net.liuhui.ai.hud.HudI18n.t("Hello, ") + displayText(st.getActivePersonaNameOnly()));
        ImGui.textUnformatted(hero);
        AiImGuiRuntime.get().popFontSafe();

        ImGui.dummy(0, 4.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        textDisabledSafe(st.getUiMode() == HarnessHudState.UiMode.HARNESS
                ? net.liuhui.ai.hud.HudI18n.t("Read-only diagnostics, FAWE preflight, diff approval cards, and rollback audit")
                : net.liuhui.ai.hud.HudI18n.t("Ask anything or pick a quick starter below"));
        AiImGuiRuntime.get().popFontSafe();

        ImGui.dummy(0, 18.0f * s);
        String[][] cards = st.getUiMode() == HarnessHudState.UiMode.HARNESS
                ? new String[][]{
                        {net.liuhui.ai.hud.HudI18n.t("Server TPS & Lag Hotspots"), net.liuhui.ai.hud.HudI18n.t("Inspect MSPT and overloaded chunks"), net.liuhui.ai.hud.HudI18n.t("Check Server TPS & Hotspots")},
                        {net.liuhui.ai.hud.HudI18n.t("Inspect FAWE Selection"), net.liuhui.ai.hud.HudI18n.t("Analyze block composition, entities & safety limits"), net.liuhui.ai.hud.HudI18n.t("Inspect current FAWE selection")},
                        {net.liuhui.ai.hud.HudI18n.t("Recent Plugin Errors"), net.liuhui.ai.hud.HudI18n.t("Summarize recent console exceptions & root causes"), net.liuhui.ai.hud.HudI18n.t("Recent Plugin Errors")},
                        {net.liuhui.ai.hud.HudI18n.t("Scan Nearby Chunk Entities"), net.liuhui.ai.hud.HudI18n.t("Scan nearby dense mobs, armor stands & displays"), net.liuhui.ai.hud.HudI18n.t("Inspect entities in nearby chunks")}
                }
                : new String[][]{
                        {net.liuhui.ai.hud.HudI18n.t("Nearby Warps & Landmarks"), net.liuhui.ai.hud.HudI18n.t("Recommend nearby warps and landmarks"), net.liuhui.ai.hud.HudI18n.t("What public warps or landmarks are available nearby?")},
                        {net.liuhui.ai.hud.HudI18n.t("Building & Plot Tips"), net.liuhui.ai.hud.HudI18n.t("Explore server tips, warps, and builder guides"), net.liuhui.ai.hud.HudI18n.t("How do I claim a plot and start building?")},
                        {net.liuhui.ai.hud.HudI18n.t("Server Rules & Commands"), net.liuhui.ai.hud.HudI18n.t("Quick overview of server rules, spawn & warps"), net.liuhui.ai.hud.HudI18n.t("What are the server rules and basic commands?")},
                        {net.liuhui.ai.hud.HudI18n.t("Set Daily 20:00 Reminder"), net.liuhui.ai.hud.HudI18n.t("Create a zero-LLM scheduled reminder"), net.liuhui.ai.hud.HudI18n.t("Schedule a daily 20:00 reminder for me")}
                };

        float gap = 10.0f * s;
        boolean twoCols = contentW >= 420.0f * s;
        float cardW = twoCols ? (contentW - gap) * 0.5f : contentW;
        float cardH = Math.round(62.0f * s);
        for (int i = 0; i < cards.length; i++) {
            if (twoCols && i % 2 == 1) {
                ImGui.sameLine(0, gap);
            } else if (i > 0) {
                ImGui.dummy(0, gap - 4.0f * s);
            }
            ImVec2 cp = ImGui.getCursorScreenPos();
            boolean clicked = ImGui.invisibleButton("##ec_" + i, cardW, cardH);
            boolean hov = ImGui.isItemHovered();
            dl.addRectFilled(cp.x, cp.y, cp.x + cardW, cp.y + cardH,
                    hov ? AiImGuiTheme.SURF_HOVER_PILL : AiImGuiTheme.SURF_3_CARD, 12.0f * s);
            dl.addRect(cp.x, cp.y, cp.x + cardW, cp.y + cardH,
                    hov ? AiImGuiTheme.withAlpha(accent, 110) : AiImGuiTheme.COMPOSER_BORDER, 12.0f * s, 0, 1.0f);
            float padX = 14.0f * s;
            AiImGuiRuntime.get().pushBoldFont();
            dl.addText(cp.x + padX, cp.y + 12.0f * s, AiImGuiTheme.TEXT_PRIMARY,
                    clipTextToWidth(cards[i][0], cardW - padX * 2.0f));
            AiImGuiRuntime.get().popFontSafe();
            AiImGuiRuntime.get().pushCaptionFont();
            dl.addText(cp.x + padX, cp.y + 34.0f * s, AiImGuiTheme.TEXT_MUTED,
                    clipTextToWidth(cards[i][1], cardW - padX * 2.0f));
            AiImGuiRuntime.get().popFontSafe();
            if (clicked) {
                String prompt = cards[i][2];
                st.setInputDraft(prompt);
                lastSyncedDraft = prompt;
                composerBuf.set(prompt);
                composerGen++;
                focusComposerNextFrame = true;
            }
        }
    }

    private static void renderAgentMainFeed(
            HarnessHudState st, float contentW, float sidePad, float s, long now, float dt
    ) {
        String playerName = displayText(resolveLocalPlayerName());
        String timeGreeting = resolveTimeOfDayGreeting(LocalTime.now().getHour());
        int unread = st.getAgentUnreadCount();
        int taskCount = st.getAgentTasks().size();
        String warmMsg = unread > 0
                ? (net.liuhui.ai.hud.HudI18n.t("Just noticed ") + unread + net.liuhui.ai.hud.HudI18n.t(" unread updates, plus ") + taskCount + net.liuhui.ai.hud.HudI18n.t(" scheduled tasks are running quietly. Take a look?"))
                : (taskCount > 0
                ? (net.liuhui.ai.hud.HudI18n.t("Everything is on track — your ") + taskCount + net.liuhui.ai.hud.HudI18n.t(" reminders are running smoothly. Need anything else?"))
                : net.liuhui.ai.hud.HudI18n.t("All quiet today with no active tasks yet. Want me to set up a daily reminder or plan your session?"));

        // Warm Proactive Agent Welcome & Briefing Card (SURF_3_CARD + 1px CARD_BORDER + 3px left indigo accent bar)
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_3_CARD);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 14.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 20.0f * s, 16.0f * s);
        ImGui.beginChild("##ag_banner", contentW, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.NoScrollbar);
        ImDrawList bdl = ImGui.getWindowDrawList();

        // Header row: Custom Agent Avatar (or Spark fallback) + "" + live green status pill " · "
        ImVec2 hp = ImGui.getCursorScreenPos();
        float badgeSz = Math.round(28.0f * s);
        int customBannerAv = AiImGuiRuntime.get().getCustomAgentAvatarTextureId(st.getCustomAgentAvatarPath());
        if (customBannerAv > 0) {
            bdl.addImageRounded(customBannerAv, hp.x, hp.y, hp.x + badgeSz, hp.y + badgeSz,
                    0, 0, 1, 1, 0xFFFFFFFF, 8.0f * s);
            bdl.addRect(hp.x, hp.y, hp.x + badgeSz, hp.y + badgeSz,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 130), 8.0f * s, 0, 1.0f);
        } else {
            bdl.addRectFilled(hp.x, hp.y, hp.x + badgeSz, hp.y + badgeSz,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 42), 8.0f * s);
            bdl.addRect(hp.x, hp.y, hp.x + badgeSz, hp.y + badgeSz,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 100), 8.0f * s, 0, 1.0f);
            AiImGuiTheme.drawIconAgentSpark(bdl, hp.x + badgeSz * 0.5f, hp.y + badgeSz * 0.5f, badgeSz * 0.30f, AiImGuiTheme.ACCENT_AGENT);
        }

        float nameX = hp.x + badgeSz + 10.0f * s;
        AiImGuiRuntime.get().pushBoldFont();
        ImVec2 nameSz = ImGui.calcTextSize(net.liuhui.ai.hud.HudI18n.t("ChunkHelm Agent"));
        bdl.addText(nameX, hp.y + (badgeSz - nameSz.y) * 0.5f, AiImGuiTheme.TEXT_PRIMARY, net.liuhui.ai.hud.HudI18n.t("ChunkHelm Agent"));
        AiImGuiRuntime.get().popFontSafe();

        // Online green status pill
        AiImGuiRuntime.get().pushCaptionFont();
        String statusTxt = net.liuhui.ai.hud.HudI18n.t("Online · Zero-LLM Ready");
        ImVec2 stSz = ImGui.calcTextSize(statusTxt);
        float pillW = stSz.x + 24.0f * s;
        float pillH = Math.max(20.0f * s, stSz.y + 6.0f * s);
        float pillX = nameX + nameSz.x + 12.0f * s;
        float pillY = hp.y + (badgeSz - pillH) * 0.5f;
        if (pillX + pillW < hp.x + contentW - 24.0f * s) {
            bdl.addRectFilled(pillX, pillY, pillX + pillW, pillY + pillH,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_EMERALD, 28), pillH * 0.5f);
            bdl.addRect(pillX, pillY, pillX + pillW, pillY + pillH,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_EMERALD, 90), pillH * 0.5f, 0, 1.0f);
            bdl.addCircleFilled(pillX + 9.0f * s, pillY + pillH * 0.5f, 3.0f * s, AiImGuiTheme.STATE_EMERALD, 12);
            bdl.addText(pillX + 16.0f * s, pillY + (pillH - stSz.y) * 0.5f, AiImGuiTheme.STATE_EMERALD, statusTxt);
        }
        AiImGuiRuntime.get().popFontSafe();

        ImGui.dummy(contentW - 40.0f * s, badgeSz + 6.0f * s);

        // Proactive greeting headline (V5.6.0: server dynamic personalized greeting when available!)
        AiImGuiRuntime.get().pushTitleFont();
        ImGui.textUnformatted(timeGreeting + net.liuhui.ai.hud.HudI18n.t(", ") + playerName + net.liuhui.ai.hud.HudI18n.t("!"));
        AiImGuiRuntime.get().popFontSafe();

        ImGui.dummy(0, 4.0f * s);
        String dynamicAgentGreet = st.getAgentGreeting();
        String shownWarmMsg = (dynamicAgentGreet != null && !dynamicAgentGreet.isBlank()) ? dynamicAgentGreet : warmMsg;
        textColoredWrappedAtWidthSafe(
                AiImGuiTheme.redF(AiImGuiTheme.TEXT_SECONDARY),
                AiImGuiTheme.greenF(AiImGuiTheme.TEXT_SECONDARY),
                AiImGuiTheme.blueF(AiImGuiTheme.TEXT_SECONDARY),
                1.0f, displayText(shownWarmMsg), Math.max(80.0f, contentW - 40.0f * s));
        ImGui.endChild();
        ImDrawList outerDl = ImGui.getWindowDrawList();
        float x0 = ImGui.getItemRectMinX();
        float y0 = ImGui.getItemRectMinY();
        float x1 = ImGui.getItemRectMaxX();
        float y1 = ImGui.getItemRectMaxY();
        outerDl.addRect(x0, y0, x1, y1, AiImGuiTheme.CARD_BORDER, 14.0f * s, 0, 1.0f);
        AiImGuiTheme.drawSpecularTopEdge(outerDl, x0, y0, x1 - x0, 14.0f * s, AiImGuiTheme.SPECULAR_TOP_EDGE);
        outerDl.addRectFilled(x0 + 1.0f, y0 + 12.0f * s, x0 + 4.0f * s, y1 - 12.0f * s,
                AiImGuiTheme.ACCENT_AGENT, 2.0f * s);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
        ImGui.dummy(0, 14.0f * s);

        List<HarnessHudState.AgentInboxItem> inbox = st.getAgentInbox();
        if (!inbox.isEmpty()) {
            for (HarnessHudState.AgentInboxItem item : inbox) {
                AiImGuiCards.renderAgentInboxCard(st, item, contentW, s);
                ImGui.dummy(0, 12.0f * s);
            }
        }
        List<HarnessHudState.FeedEntry> feed = st.getFeed();
        if (feed.isEmpty()) {
            // 2x2 Clickable Quick-Starter Action Cards right below welcome card
            String[][] starters = {
                    {net.liuhui.ai.hud.HudI18n.t("Set Daily 20:00 Reminder"), net.liuhui.ai.hud.HudI18n.t("Zero-LLM scheduled reminders delivered right on time"), net.liuhui.ai.hud.HudI18n.t("Remind me every day at 20:00")},
                    {net.liuhui.ai.hud.HudI18n.t("Server Status"), net.liuhui.ai.hud.HudI18n.t("Check online players, TPS, and server health"), net.liuhui.ai.hud.HudI18n.t("Check current server status")},
                    {net.liuhui.ai.hud.HudI18n.t("Save a quick to-do note"), net.liuhui.ai.hud.HudI18n.t("Jot down a build plan or personal to-do"), net.liuhui.ai.hud.HudI18n.t("Remember this to-do note: ")},
                    {net.liuhui.ai.hud.HudI18n.t("What warps or places should I visit?"), net.liuhui.ai.hud.HudI18n.t("Find nearby warps and points of interest"), net.liuhui.ai.hud.HudI18n.t("What warps or places should I visit?")}
            };
            float gap = 10.0f * s;
            boolean twoCols = contentW >= 420.0f * s;
            float cw = twoCols ? (contentW - gap) * 0.5f : contentW;
            float ch = Math.round(62.0f * s);
            for (int i = 0; i < starters.length; i++) {
                if (twoCols && i % 2 == 1) {
                    ImGui.sameLine(0, gap);
                } else if (i > 0) {
                    ImGui.dummy(0, gap - 4.0f * s);
                }
                ImVec2 cp = ImGui.getCursorScreenPos();
                boolean clicked = ImGui.invisibleButton("##ag_qs_" + i, cw, ch);
                boolean hov = ImGui.isItemHovered();
                outerDl.addRectFilled(cp.x, cp.y, cp.x + cw, cp.y + ch,
                        hov ? AiImGuiTheme.SURF_HOVER_PILL : AiImGuiTheme.SURF_3_CARD, 12.0f * s);
                outerDl.addRect(cp.x, cp.y, cp.x + cw, cp.y + ch,
                        hov ? AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 130) : AiImGuiTheme.CARD_BORDER,
                        12.0f * s, 0, 1.0f);
                float padX = 14.0f * s;
                AiImGuiRuntime.get().pushBoldFont();
                outerDl.addText(cp.x + padX, cp.y + 12.0f * s, AiImGuiTheme.TEXT_PRIMARY,
                        clipTextToWidth(starters[i][0], cw - padX * 2.0f));
                AiImGuiRuntime.get().popFontSafe();
                AiImGuiRuntime.get().pushCaptionFont();
                outerDl.addText(cp.x + padX, cp.y + 34.0f * s, AiImGuiTheme.TEXT_MUTED,
                        clipTextToWidth(starters[i][1], cw - padX * 2.0f));
                AiImGuiRuntime.get().popFontSafe();
                if (clicked) {
                    String prompt = starters[i][2];
                    st.setInputDraft(prompt);
                    lastSyncedDraft = prompt;
                    composerBuf.set(prompt);
                    composerGen++;
                    focusComposerNextFrame = true;
                }
            }
            ImGui.dummy(0, 14.0f * s);
        } else {
            for (HarnessHudState.FeedEntry entry : feed) {
                if (entry.isUser()) renderUserBubble(class_310.method_1551(), entry, contentW, s, now);
                else renderAssistantEntry(class_310.method_1551(), st, entry, contentW, s, now, dt);
                ImGui.dummy(0, 16.0f * s);
            }
        }
        if (st.isStreamingVisibleForCurrentView()) {
            renderLiveStreamingBlock(st, contentW, s, now, dt);
        }
    }

    private static String resolveLocalPlayerName() {
        try {
            class_310 client = class_310.method_1551();
            if (client != null) {
                if (client.field_1724 != null) {
                    String n = client.field_1724.method_5477().getString();
                    if (n != null && !n.isBlank()) return n;
                }
                if (client.method_1548() != null) {
                    String n = client.method_1548().method_1676();
                    if (n != null && !n.isBlank()) return n;
                }
            }
        } catch (Throwable ignored) {}
        return net.liuhui.ai.hud.HudI18n.t("Companion");
    }

    private static String resolveTimeOfDayGreeting(int hour) {
        if (hour >= 5 && hour <= 10) return net.liuhui.ai.hud.HudI18n.t("Good morning");
        if (hour >= 11 && hour <= 13) return net.liuhui.ai.hud.HudI18n.t("Good midday");
        if (hour >= 14 && hour <= 17) return net.liuhui.ai.hud.HudI18n.t("Good afternoon");
        if (hour >= 18 && hour <= 22) return net.liuhui.ai.hud.HudI18n.t("Good evening");
        return net.liuhui.ai.hud.HudI18n.t("Good evening");
    }

    private static void renderUserBubble(
            class_310 client, HarnessHudState.FeedEntry entry, float contentW, float s, long now
    ) {
        String txt = displayText(entry.text());
        float startX = ImGui.getCursorPosX();
        float maxBw = contentW * 0.72f;
        float hPad = 28.0f * s;
        float wrapSlack = 12.0f * s;
        float tw = Math.min(maxBw - hPad - wrapSlack, (float) Math.ceil(ImGui.calcTextSize(txt, maxBw - hPad - wrapSlack).x));
        float bw = Math.min(maxBw, Math.max(76.0f * s, tw + hPad + wrapSlack));
        ImGui.setCursorPosX(startX + Math.max(0.0f, contentW - bw));

        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_USER_BUBBLE);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 16.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 10.0f * s);
        ImGui.beginChild("##u_" + entry.id(), bw, 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.NoScrollbar);
        textWrappedAtWidthSafe(txt, Math.max(60.0f, bw - hPad));
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.BUBBLE_BORDER, 16.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);

        // V5.4.5: Right-aligned subtle copy pill under user's own prompt bubble!
        ImGui.dummy(0, 4.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        boolean copied = (copiedEntryId == entry.id() && now < copiedExpireMs);
        String copyVisible = copied ? net.liuhui.ai.hud.HudI18n.t("✓ Copied") : net.liuhui.ai.hud.HudI18n.t("Copy");
        float pillW = ImGui.calcTextSize(copyVisible).x + 18.0f * s;
        ImGui.setCursorPosX(startX + Math.max(0.0f, contentW - pillW));
        if (ghostTextPill(copyVisible + "##ucp_" + entry.id(), copied, AiImGuiTheme.STATE_OK, s)) {
            copyToClipboard(client, entry.text());
            copiedEntryId = entry.id();
            copiedExpireMs = now + 2_000L;
        }
        AiImGuiRuntime.get().popFontSafe();
    }

    private static void renderAssistantEntry(
            class_310 client, HarnessHudState st, HarnessHudState.FeedEntry entry,
            float contentW, float s, long now, float dt
    ) {
        ImGui.pushID("ai_" + entry.id());
        // Strict Domain Identity Isolation: Harness NEVER leaks Chat persona; Agent uses Agent spark!
        boolean isHarnessDomain = st.getUiMode() == HarnessHudState.UiMode.HARNESS;
        boolean isAgentDomain = st.getUiMode() == HarnessHudState.UiMode.AGENT;
        float avSz = Math.round(24.0f * s);
        ImVec2 hp = ImGui.getCursorScreenPos();
        ImDrawList hdl = ImGui.getWindowDrawList();
        String senderLabel;
        if (isHarnessDomain) {
            hdl.addCircleFilled(hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.5f,
                    AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_HARNESS, 36), 20);
            AiImGuiTheme.drawIconHarnessBolt(hdl, hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.30f, AiImGuiTheme.ACCENT_HARNESS);
            senderLabel = net.liuhui.ai.hud.HudI18n.t("ChunkHelm Studio");
        } else if (isAgentDomain) {
            int customAv = AiImGuiRuntime.get().getCustomAgentAvatarTextureId(st.getCustomAgentAvatarPath());
            if (customAv > 0) {
                hdl.addImageRounded(customAv, hp.x, hp.y, hp.x + avSz, hp.y + avSz,
                        0, 0, 1, 1, 0xFFFFFFFF, avSz * 0.5f);
            } else {
                hdl.addCircleFilled(hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.5f,
                        AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_AGENT, 36), 20);
                AiImGuiTheme.drawIconAgentSpark(hdl, hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.30f, AiImGuiTheme.ACCENT_AGENT);
            }
            senderLabel = net.liuhui.ai.hud.HudI18n.t("ChunkHelm Agent");
        } else {
            int texId = AiImGuiRuntime.get().getAvatarTextureId(entry.personaId());
            if (texId > 0) {
                hdl.addImageRounded(texId, hp.x, hp.y, hp.x + avSz, hp.y + avSz,
                        0, 0, 1, 1, 0xFFFFFFFF, avSz * 0.5f);
            } else {
                hdl.addCircleFilled(hp.x + avSz * 0.5f, hp.y + avSz * 0.5f, avSz * 0.5f, AiImGuiTheme.SURF_3_CARD_ALT, 20);
            }
            senderLabel = displayText(net.liuhui.ai.hud.HudI18n.localizePersonaBadge(entry.personaBadge()));
        }
        ImGui.setCursorPosX(ImGui.getCursorPosX() + avSz + 10.0f * s);
        ImGui.setCursorPosY(ImGui.getCursorPosY() + 2.0f * s);
        AiImGuiRuntime.get().pushBoldFont();
        int nameCol = entry.isError() ? AiImGuiTheme.STATE_ERR : AiImGuiTheme.TEXT_PRIMARY;
        textColoredSafe(AiImGuiTheme.redF(nameCol), AiImGuiTheme.greenF(nameCol), AiImGuiTheme.blueF(nameCol), 1.0f, senderLabel);
        AiImGuiRuntime.get().popFontSafe();

        // Collapsible left-spine tool trace timeline (auto-collapsed once FINAL_CARD arrives)
        if (!entry.steps().isEmpty()) {
            ImGui.dummy(0, 6.0f * s);
            AiImGuiCards.renderCollapsibleStepTimeline(
                    String.valueOf(entry.id()), entry.steps(), false, false,
                    contentW, s, now, st.isStepsExpanded(entry.id()),
                    () -> st.toggleStepsExpanded(entry.id()), dt);
        }

        // Lightweight Markdown body cleanly aligned to the centered reading column
        boolean isEphemeralDomain = st.getUiMode() == HarnessHudState.UiMode.EPHEMERAL;
        ImGui.dummy(0, 6.0f * s);
        renderMarkdownLight(entry.text(), contentW, s, entry.isError(), !isEphemeralDomain);

        // Fallback notice if degraded
        if (!entry.fallbackNotice().isEmpty()) {
            ImGui.dummy(0, 4.0f * s);
            AiImGuiRuntime.get().pushCaptionFont();
            textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.ACCENT_GOLD_GATE),
                    AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_GOLD_GATE),
                    AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_GOLD_GATE),
                    1.0f, displayText(entry.fallbackNotice()));
            AiImGuiRuntime.get().popFontSafe();
        }

        // Server Action Pills (V5.4.1 NEW-P1-R2 + V5.7.0: hide in AGENT & EPHEMERAL; in CHAT hide privileged & state-mutating actions!)
        ImGui.dummy(0, 8.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        boolean hasPrefix = false;
        if (!isAgentDomain && !isEphemeralDomain && entry.actions() != null && !entry.actions().isEmpty()) {
            int actAccent = domainAccent(st.getUiMode());
            for (int i = 0; i < entry.actions().size(); i++) {
                HarnessHudState.ActionItem a = entry.actions().get(i);
                String tUp = a.type() == null ? "" : a.type().toUpperCase(Locale.ROOT);
                if (!isHarnessDomain && (tUp.startsWith("ADMIN_") || tUp.startsWith("BUILDER_")
                        || "OPEN_3D_MAP".equals(tUp) || tUp.startsWith("PLOT_")
                        || tUp.startsWith("STOCK_") || "SETHOME".equals(tUp) || "PLAY_ZMUSIC_ALL".equals(tUp))) {
                    continue;
                }
                if (hasPrefix) ImGui.sameLine(0, 6.0f * s);
                String lbl = safeImGuiLabel(a.label() == null || a.label().isBlank() ? a.target() : a.label());
                if (ghostTextPill(lbl + "##act_" + i, true, actAccent, s)) {
                    if ("SUGGEST_CMD".equals(tUp) && a.target() != null && !a.target().isBlank()) {
                        String rawCmd = a.target().trim();
                        confirmExecCmd = rawCmd.startsWith("/") ? rawCmd : ("/" + rawCmd);
                        activeImGuiPopup = "CONFIRM_EXEC_CMD";
                    } else {
                        HarnessNetworking.sendAction(a.type(), a.target());
                    }
                }
                hasPrefix = true;
            }
        }
        if (hasPrefix) ImGui.sameLine(0, 8.0f * s);
        boolean copied = (copiedEntryId == entry.id() && now < copiedExpireMs);
        if (ghostTextPill(copied ? net.liuhui.ai.hud.HudI18n.t("✓ Copied") : net.liuhui.ai.hud.HudI18n.t("Copy"), copied, AiImGuiTheme.STATE_OK, s)) {
            copyToClipboard(client, entry.text());
            copiedEntryId = entry.id();
            copiedExpireMs = now + 2_000L;
        }
        String meta = "";
        if (entry.elapsedMs() > 0L) meta += String.format(Locale.US, "%.1fs", entry.elapsedMs() / 1000.0);
        if (entry.tokPerSec() > 0.0) meta += (meta.isEmpty() ? "" : " · ") + HarnessHudState.formatCardSpeed(entry.tokPerSec());
        if (!meta.isEmpty()) {
            ImGui.sameLine(0, 10.0f * s);
            ImGui.setCursorPosY(ImGui.getCursorPosY() + 4.0f * s);
            textDisabledSafe(meta);
        }
        AiImGuiRuntime.get().popFontSafe();

        // P0-07 + V5.4.1 Dot H01: Engineering Artifact Cards render ONLY in HARNESS;
        // if a DIFF_APPROVAL artifact is already present, do NOT render a duplicate weaker PendingPlanCard!
        boolean hasDiffApprovalCard = false;
        if (isHarnessDomain && !entry.artifacts().isEmpty()) {
            for (int i = 0; i < entry.artifacts().size(); i++) {
                HarnessHudState.ArtifactItem art = entry.artifacts().get(i);
                if (art != null && "DIFF_APPROVAL".equalsIgnoreCase(art.type())) {
                    hasDiffApprovalCard = true;
                }
                ImGui.dummy(0, 8.0f * s);
                AiImGuiCards.renderArtifactCard(st, art, i, contentW, s, now, dt);
            }
        }

        if (isHarnessDomain && !hasDiffApprovalCard && entry.pendingPlan() != null && entry.pendingPlan().isValid()) {
            ImGui.dummy(0, 8.0f * s);
            AiImGuiCards.renderPendingPlanCard(st, entry.pendingPlan(), contentW, s, now);
        }

        // Handoff Offer card (honest pending receipt!)
        if (entry.handoffOffer() != null && entry.handoffOffer().isValid()) {
            ImGui.dummy(0, 8.0f * s);
            AiImGuiCards.renderHandoffOfferCard(st, entry.handoffOffer(), contentW, s);
        }

        // Error card retry chips (P0-07: enforce HarnessHudState.resolveRetryReadOnly!)
        if (entry.isError() && !entry.retryQuestion().isEmpty()) {
            ImGui.dummy(0, 6.0f * s);
            boolean retryRo = HarnessHudState.resolveRetryReadOnly(st.getUiMode(), st.isApprovalMode(), entry.readOnly());
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Retry##retry_") + entry.id())) {
                HarnessNetworking.sendAskWithOverride(entry.retryQuestion(), retryRo, "", entry.sessionId());
            }
            for (int si = 0; si < entry.suggestedModels().size(); si++) {
                HarnessHudState.SuggestedModelItem sm = entry.suggestedModels().get(si);
                ImGui.sameLine(0, 6.0f * s);
                if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Retry with ") + safeImGuiLabel(sm.label()) + "##sm_" + entry.id() + "_" + si)) {
                    HarnessNetworking.sendAskWithOverride(entry.retryQuestion(), retryRo, sm.id(), entry.sessionId());
                }
            }
        }
        ImGui.popID();
    }

    private static void renderLiveStreamingBlock(HarnessHudState st, float contentW, float s, long now, float dt) {
        List<HarnessHudState.StageStepItem> steps = st.getActiveSteps();
        if (!steps.isEmpty()) {
            AiImGuiCards.renderCollapsibleStepTimeline(
                    "live", steps, true, false, contentW, s, now,
                    st.isStepsExpanded(-1L), () -> st.toggleStepsExpanded(-1L), dt);
            ImGui.dummy(0, 6.0f * s);
        }
        String liveText = st.getStreamingText();
        if (!liveText.isEmpty()) {
            renderMarkdownLight(liveText, contentW, s, false);
        } else {
            AiImGuiRuntime.get().pushCaptionFont();
            double secs = st.getLiveElapsedMs(now) / 1000.0;
            String lbl = String.format(Locale.US, "%.1fs · %s", secs,
                    displayText(st.getStageText().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Thinking...") : st.getStageText()));
            ImDrawList dl = ImGui.getWindowDrawList();
            ImVec2 p = ImGui.getCursorScreenPos();
            float pulse = 0.45f + 0.55f * (float) Math.sin(now * 0.008);
            dl.addCircleFilled(p.x + 6.0f * s, p.y + 8.0f * s, 3.6f * s,
                    AiImGuiTheme.withAlpha(domainAccent(st.getUiMode()), Math.round(pulse * 255)), 12);
            ImGui.setCursorPosX(ImGui.getCursorPosX() + 18.0f * s);
            textDisabledSafe(lbl);
            AiImGuiRuntime.get().popFontSafe();
        }
    }

    /** Inline Markdown span style: 0=normal, 1=bold, 2=inline code, 3=http/https link, 4=clickable /command. */
    record InlineSpan(String text, int style, String target) {
        InlineSpan(String text, int style) {
            this(text, style, "");
        }
    }

    /** Pure deterministic parser for **bold**, `inline code`, [label](https://...), bare http(s) URLs, and /commands. */
    static List<InlineSpan> parseInlineMarkdown(String line) {
        List<InlineSpan> out = new ArrayList<>();
        if (line == null || line.isEmpty()) return out;
        StringBuilder normal = new StringBuilder();
        int n = line.length();
        int i = 0;
        while (i < n) {
            // 1. Markdown hyperlink: [label](https://...)
            if (line.charAt(i) == '[') {
                int mid = line.indexOf("](", i + 1);
                if (mid > i + 1 && mid + 2 < n) {
                    int close = line.indexOf(')', mid + 2);
                    if (close > mid + 2) {
                        String url = line.substring(mid + 2, close).trim();
                        if (isSafeHttpUrl(url)) {
                            if (normal.length() > 0) {
                                out.add(new InlineSpan(normal.toString(), 0));
                                normal.setLength(0);
                            }
                            String label = line.substring(i + 1, mid);
                            out.add(new InlineSpan(label.isBlank() ? url : label, 3, url));
                            i = close + 1;
                            continue;
                        }
                    }
                }
            }
            // 2. Bare http:// or https:// URL
            if ((line.startsWith("https://", i) || line.startsWith("http://", i))) {
                int end = i;
                while (end < n) {
                    char c = line.charAt(end);
                    if (Character.isWhitespace(c) || c == '<' || c == '>' || c == '"' || c == '\''
                            || c == '`' || c == ')' || c == ']' || c == '\uFF0C' || c == '\u3002' || c == '\uFF1B'
                            || c == '\uFF01' || c == '\uFF1F' || c == '\uFF09' || c == '\u3011' || c == '\u300B') {
                        break;
                    }
                    end++;
                }
                while (end > i + 8 && (line.charAt(end - 1) == '.' || line.charAt(end - 1) == ',' || line.charAt(end - 1) == ';')) {
                    end--;
                }
                String url = line.substring(i, end);
                if (isSafeHttpUrl(url)) {
                    if (normal.length() > 0) {
                        out.add(new InlineSpan(normal.toString(), 0));
                        normal.setLength(0);
                    }
                    out.add(new InlineSpan(url, 3, url));
                    i = end;
                    continue;
                }
            }
            // 3. **bold**
            if (i + 1 < n && line.charAt(i) == '*' && line.charAt(i + 1) == '*') {
                int close = line.indexOf("**", i + 2);
                if (close > i + 2) {
                    if (normal.length() > 0) {
                        out.add(new InlineSpan(normal.toString(), 0));
                        normal.setLength(0);
                    }
                    out.add(new InlineSpan(line.substring(i + 2, close), 1));
                    i = close + 2;
                    continue;
                }
            }
            // 4. `inline code` (if it starts with /cmd, make it a clickable copy/prefill command!)
            if (line.charAt(i) == '`') {
                int close = line.indexOf('`', i + 1);
                if (close > i + 1) {
                    if (normal.length() > 0) {
                        out.add(new InlineSpan(normal.toString(), 0));
                        normal.setLength(0);
                    }
                    String code = line.substring(i + 1, close);
                    if (isClickableCommandToken(code)) {
                        out.add(new InlineSpan(code, 4, code.trim()));
                    } else {
                        out.add(new InlineSpan(code, 2));
                    }
                    i = close + 1;
                    continue;
                }
            }
            // 5. Bare /command at word boundary (e.g. " /minecraft:kill @e[type=spider]")
            if (line.charAt(i) == '/' && isCommandBoundaryBefore(line, i) && i + 1 < n && isCommandHeadChar(line.charAt(i + 1))) {
                int end = scanBareCommandEnd(line, i);
                if (end > i + 1) {
                    String cmd = line.substring(i, end).trim();
                    if (isClickableCommandToken(cmd)) {
                        if (normal.length() > 0) {
                            out.add(new InlineSpan(normal.toString(), 0));
                            normal.setLength(0);
                        }
                        out.add(new InlineSpan(cmd, 4, cmd));
                        i = end;
                        continue;
                    }
                }
            }
            normal.append(line.charAt(i));
            i++;
        }
        if (normal.length() > 0) {
            out.add(new InlineSpan(normal.toString(), 0));
        }
        return out;
    }

    static boolean isSafeHttpUrl(String url) {
        if (url == null || url.length() < 10 || url.length() > 512) return false;
        String low = url.toLowerCase(Locale.ROOT);
        if (!low.startsWith("https://") && !low.startsWith("http://")) return false;
        for (int i = 0; i < url.length(); i++) {
            char c = url.charAt(i);
            if (c <= 0x20 || c == '"' || c == '\'' || c == '<' || c == '>' || c == '`') return false;
        }
        try {
            java.net.URI u = java.net.URI.create(url);
            return u.getHost() != null && !u.getHost().isBlank();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isCommandBoundaryBefore(String line, int idx) {
        if (idx <= 0) return true;
        char prev = line.charAt(idx - 1);
        return Character.isWhitespace(prev) || prev == '\uFF1A' || prev == ':' || prev == '\uFF08' || prev == '('
                || prev == '\u300C' || prev == '“' || prev == '\u3001' || prev == '\uFF0C';
    }

    private static boolean isCommandHeadChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '/';
    }

    private static int scanBareCommandEnd(String line, int start) {
        int n = line.length();
        int i = start + 1;
        if (i < n && line.charAt(i) == '/') i++; // allow //undo, //wand
        int headEnd = i;
        while (headEnd < n) {
            char c = line.charAt(headEnd);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '-' || c == ':') {
                headEnd++;
            } else {
                break;
            }
        }
        if (headEnd <= i) return start;
        int cur = headEnd;
        int args = 0;
        while (cur < n && args < 5) {
            if (line.charAt(cur) != ' ') break;
            int tokStart = cur + 1;
            int tokEnd = tokStart;
            int bracketDepth = 0;
            while (tokEnd < n) {
                char c = line.charAt(tokEnd);
                if (c == '[' || c == '{') bracketDepth++;
                else if (c == ']' || c == '}') bracketDepth = Math.max(0, bracketDepth - 1);
                if (bracketDepth == 0 && (Character.isWhitespace(c) || c == '\uFF0C' || c == '\u3002'
                        || c == '\uFF1B' || c == '\uFF01' || c == '\uFF1F' || c == '\uFF09' || c == ')' || c == '\u300D'
                        || c == '”' || c == '`' || c == ',')) {
                    break;
                }
                tokEnd++;
            }
            if (tokEnd <= tokStart) break;
            String tok = line.substring(tokStart, tokEnd);
            // Stop before CJK prose words
            boolean hasCjk = false;
            for (int k = 0; k < tok.length(); k++) {
                if (tok.charAt(k) > 0x7F) { hasCjk = true; break; }
            }
            if (hasCjk) break;
            cur = tokEnd;
            args++;
        }
        while (cur > headEnd && (line.charAt(cur - 1) == '.' || line.charAt(cur - 1) == ';' || line.charAt(cur - 1) == ':')) {
            cur--;
        }
        return cur;
    }

    private static boolean isClickableCommandToken(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.length() < 2 || s.length() > 140 || !s.startsWith("/")) return false;
        if (s.contains("\n") || s.contains("\r")) return false;
        char c1 = s.charAt(1);
        return isCommandHeadChar(c1);
    }

    private static void openSafeHttpUrl(String url) {
        if (!isSafeHttpUrl(url)) return;
        try {
            java.net.URI uri = java.net.URI.create(url);
            if (java.awt.Desktop.isDesktopSupported()
                    && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(uri);
                return;
            }
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", uri.toASCIIString()).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", uri.toASCIIString()).start();
            } else {
                new ProcessBuilder("xdg-open", uri.toASCIIString()).start();
            }
        } catch (Throwable ignored) {}
    }

    /** Lightweight Markdown renderer: ### headings, **bold**, `code`, clickable links/commands, fenced ``` blocks & notices. */
    private static void renderMarkdownLight(String raw, float contentW, float s, boolean isError) {
        renderMarkdownLight(raw, contentW, s, isError, true);
    }

    private static void renderMarkdownLight(String raw, float contentW, float s, boolean isError, boolean allowCommandLinks) {
        if (raw == null || raw.isEmpty()) return;
        String text = displayText(raw);
        String[] lines = text.split("\n", -1);
        boolean inCode = false;
        int codeBlockIdx = 0;
        StringBuilder codeBuf = new StringBuilder();

        for (String line : lines) {
            if (line.startsWith("```")) {
                if (inCode) {
                    renderCodeBlock(codeBuf.toString(), codeBlockIdx++, contentW, s);
                    codeBuf.setLength(0);
                    inCode = false;
                } else {
                    inCode = true;
                }
                continue;
            }
            if (inCode) {
                if (codeBuf.length() > 0) codeBuf.append('\n');
                codeBuf.append(line);
                continue;
            }
            if (line.startsWith("### ") || line.startsWith("## ") || line.startsWith("# ")) {
                String hdr = line.replaceFirst("^#{1,3}\\s+", "").replace("**", "");
                ImGui.dummy(0, 4.0f * s);
                AiImGuiRuntime.get().pushBoldFont();
                textWrappedAtWidthSafe(hdr, contentW);
                AiImGuiRuntime.get().popFontSafe();
            } else if (line.startsWith(net.liuhui.ai.hud.HudI18n.t("[Fallback]")) || line.startsWith(net.liuhui.ai.hud.HudI18n.t("[Notice]")) || line.contains(net.liuhui.ai.hud.HudI18n.t("[Blocked by Guardrail]"))) {
                AiImGuiRuntime.get().pushCaptionFont();
                int bannerCol = line.contains(net.liuhui.ai.hud.HudI18n.t("[Blocked by Guardrail]")) ? AiImGuiTheme.ACCENT_GOLD_GATE : AiImGuiTheme.STATE_WARN;
                textColoredWrappedAtWidthSafe(
                        AiImGuiTheme.redF(bannerCol),
                        AiImGuiTheme.greenF(bannerCol),
                        AiImGuiTheme.blueF(bannerCol),
                        1.0f, line, contentW);
                AiImGuiRuntime.get().popFontSafe();
            } else if (line.startsWith("- ") || line.startsWith("* ")) {
                renderInlineRichLine("• " + line.substring(2), contentW, s,
                        isError ? AiImGuiTheme.DIFF_DEL_TXT : AiImGuiTheme.TEXT_PRIMARY, allowCommandLinks);
            } else if (isError) {
                textColoredWrappedAtWidthSafe(
                        AiImGuiTheme.redF(AiImGuiTheme.DIFF_DEL_TXT),
                        AiImGuiTheme.greenF(AiImGuiTheme.DIFF_DEL_TXT),
                        AiImGuiTheme.blueF(AiImGuiTheme.DIFF_DEL_TXT),
                        1.0f, line, contentW);
            } else if (line.isBlank()) {
                ImGui.dummy(0, 5.0f * s);
            } else {
                renderInlineRichLine(line, contentW, s, AiImGuiTheme.TEXT_PRIMARY, allowCommandLinks);
            }
        }
        if (inCode && codeBuf.length() > 0) {
            renderCodeBlock(codeBuf.toString(), codeBlockIdx, contentW, s);
        }
    }

    private static void renderInlineRichLine(String line, float contentW, float s, int defaultCol, boolean allowCommandLinks) {
        if (!line.contains("**") && !line.contains("`") && !line.contains("http://")
                && !line.contains("https://") && !line.contains("/")) {
            if (defaultCol != AiImGuiTheme.TEXT_PRIMARY) {
                textColoredWrappedAtWidthSafe(
                        AiImGuiTheme.redF(defaultCol),
                        AiImGuiTheme.greenF(defaultCol),
                        AiImGuiTheme.blueF(defaultCol),
                        1.0f, line, contentW);
            } else {
                textWrappedAtWidthSafe(line, contentW);
            }
            return;
        }
        List<InlineSpan> spans = parseInlineMarkdown(line);
        if (spans.isEmpty()) return;
        float maxW = Math.max(80.0f, contentW > 1.0f ? contentW : ImGui.getContentRegionAvailX());
        float lineX = 0.0f;
        boolean lineHasOutput = false;
        ImDrawList dl = ImGui.getWindowDrawList();
        for (InlineSpan sp : spans) {
            if (sp.text().isEmpty()) continue;
            int effStyle = (!allowCommandLinks && sp.style() == 4) ? 0 : sp.style();
            if (effStyle == 1) {
                AiImGuiRuntime.get().pushBoldFont();
            }
            int col = switch (effStyle) {
                case 1 -> 0xFFFFFFFF;
                case 2 -> AiImGuiTheme.ACCENT_HARNESS;
                case 3 -> AiImGuiTheme.ACCENT_CODEX_BLUE;
                case 4 -> AiImGuiTheme.ACCENT_HARNESS;
                default -> defaultCol;
            };
            String rem = sp.text();
            while (!rem.isEmpty()) {
                float avail = lineHasOutput ? Math.max(0.0f, maxW - lineX) : Math.max(24.0f, maxW);
                float fullW = ImGui.calcTextSize(rem).x;
                String piece;
                if (fullW <= avail) {
                    piece = rem;
                    rem = "";
                } else {
                    int cut = findPrefixFitIndex(rem, avail);
                    if (cut <= 0) {
                        if (lineHasOutput) {
                            lineX = 0.0f;
                            lineHasOutput = false;
                            continue;
                        }
                        cut = Math.min(rem.length(), Character.charCount(rem.codePointAt(0)));
                    }
                    piece = rem.substring(0, cut);
                    rem = rem.substring(cut);
                }
                if (lineHasOutput) {
                    ImGui.sameLine(0.0f, 0.0f);
                }
                ImGui.pushStyleColor(ImGuiCol.Text, col);
                ImGui.textUnformatted(piece);
                ImGui.popStyleColor(1);
                lastProbeWrappedMaxX = Math.max(lastProbeWrappedMaxX, ImGui.getItemRectMaxX());

                if (effStyle == 3 || effStyle == 4) {
                    float x0 = ImGui.getItemRectMinX();
                    float x1 = ImGui.getItemRectMaxX();
                    float y1 = ImGui.getItemRectMaxY();
                    boolean hov = ImGui.isItemHovered();
                    int ulCol = hov ? 0xFFFFFFFF : AiImGuiTheme.withAlpha(col, 175);
                    dl.addLine(x0, y1 - 1.0f, x1, y1 - 1.0f, ulCol, hov ? 1.4f : 1.0f);
                    if (hov) {
                        ImGui.setMouseCursor(imgui.flag.ImGuiMouseCursor.Hand);
                        setTooltipSafe(effStyle == 3
                                ? (net.liuhui.ai.hud.HudI18n.t("Click to open in browser: ") + sp.target())
                                : (net.liuhui.ai.hud.HudI18n.t("Click to inspect & confirm command: ") + sp.target()));
                        if (ImGui.isItemClicked(ImGuiMouseButton.Left)) {
                            if (effStyle == 3) {
                                openSafeHttpUrl(sp.target());
                                HarnessHudState.get().setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Opened link in browser"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                            } else {
                                // V5.6.0 Deliverable 3: Open explicit confirmation modal before EXEC_CONFIRMED_CMD!
                                String rawCmd = sp.target() == null ? "" : sp.target().trim();
                                if (!rawCmd.isEmpty()) {
                                    confirmExecCmd = rawCmd.startsWith("/") ? rawCmd : ("/" + rawCmd);
                                    activeImGuiPopup = "CONFIRM_EXEC_CMD";
                                }
                            }
                        }
                    }
                }

                lineX += ImGui.calcTextSize(piece).x;
                lineHasOutput = true;
                if (!rem.isEmpty()) {
                    lineX = 0.0f;
                    lineHasOutput = false;
                }
            }
            if (effStyle == 1) {
                AiImGuiRuntime.get().popFontSafe();
            }
        }
    }

    /** O(log N) binary search over codepoint offsets for prefix fitting within maxPx. */
    private static int findPrefixFitIndex(String s, float maxPx) {
        if (s == null || s.isEmpty() || maxPx <= 0.0f) return 0;
        int len = s.length();
        // Build codepoint end offsets
        int[] offsets = new int[len];
        int count = 0;
        for (int i = 0; i < len; ) {
            int next = i + Character.charCount(s.codePointAt(i));
            offsets[count++] = next;
            i = next;
        }
        int lo = 0, hi = count - 1, bestIdx = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            float w = ImGui.calcTextSize(s.substring(0, offsets[mid])).x;
            if (w <= maxPx) {
                bestIdx = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        if (bestIdx < 0) return 0;
        int lastGood = offsets[bestIdx];
        int scanFloor = Math.max(0, bestIdx - 10);
        for (int k = bestIdx; k >= scanFloor; k--) {
            int pos = offsets[k];
            if (pos < lastGood / 2) break;
            char ch = s.charAt(pos - 1);
            if (ch == ' ' || ch == ',' || ch == '.' || ch == '\uFF0C' || ch == '\u3002' || ch == '\u3001' || ch == '\uFF1A' || ch == ';' || ch == '\uFF1B') {
                return pos;
            }
        }
        return lastGood;
    }

    private static void renderCodeBlock(String code, int idx, float contentW, float s) {
        ImGui.dummy(0, 4.0f * s);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_CODE_BG);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 10.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 12.0f * s, 9.0f * s);
        ImGui.beginChild("##cb_" + idx + "_" + code.hashCode(), Math.max(100.0f, contentW), 0.0f,
                ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.HorizontalScrollbar);
        AiImGuiRuntime.get().pushCaptionFont();
        textColoredSafe(
                AiImGuiTheme.redF(AiImGuiTheme.TEXT_SECONDARY),
                AiImGuiTheme.greenF(AiImGuiTheme.TEXT_SECONDARY),
                AiImGuiTheme.blueF(AiImGuiTheme.TEXT_SECONDARY),
                1.0f, code);
        AiImGuiRuntime.get().popFontSafe();
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.CARD_BORDER, 10.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
        ImGui.dummy(0, 4.0f * s);
    }

    private static void renderStatusNoticeBar(HarnessHudState st, float cw, float s, long now) {
        String notice = displayText(st.getStatusNotice(now));
        if (notice.isEmpty()) return;
        float colMaxDp = st.getUiMode() == HarnessHudState.UiMode.HARNESS ? 840.0f : 780.0f;
        float podW = Math.max(220.0f * s, Math.min(cw - 36.0f * s, colMaxDp * s));
        float podX = (cw - podW) * 0.5f;
        AiImGuiRuntime.get().pushCaptionFont();
        ImGui.setCursorPosX(podX + 10.0f * s);
        int col = st.isServerNoticeError() ? AiImGuiTheme.STATE_ERR : AiImGuiTheme.ACCENT_GOLD_GATE;
        textColoredSafe(AiImGuiTheme.redF(col), AiImGuiTheme.greenF(col), AiImGuiTheme.blueF(col), 1.0f, notice);
        AiImGuiRuntime.get().popFontSafe();
    }

    private static void renderMentionPopup(
            HarnessHudState st, List<HarnessHudState.PersonaItem> mentions, float cw, float mh, float s
    ) {
        float colMaxDp = st.getUiMode() == HarnessHudState.UiMode.HARNESS ? 840.0f : 780.0f;
        float podW = Math.max(220.0f * s, Math.min(cw - 36.0f * s, colMaxDp * s));
        float podX = (cw - podW) * 0.5f;
        ImGui.setCursorPosX(podX);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_POPOVER);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10.0f * s, 8.0f * s);
        ImGui.beginChild("##MentionPop", Math.min(340.0f * s, cw - 36.0f * s), mh, ImGuiChildFlags.AlwaysUseWindowPadding);
        int sel = st.getClampedMentionSelectedIdx(mentions.size());
        for (int i = 0; i < mentions.size(); i++) {
            HarnessHudState.PersonaItem p = mentions.get(i);
            if (ImGui.selectable("@" + safeImGuiLabel(p.name()) + " · " + safeImGuiLabel(p.id()) + "##ment_" + i, i == sel)) {
                st.applyMentionSuggestion(p);
                lastSyncedDraft = st.getInputDraft();
                mentionDismissedDraft = "";
                composerBuf.set(lastSyncedDraft);
                composerGen++;
                focusComposerNextFrame = true;
            }
        }
        ImGui.endChild();
        ImGui.getWindowDrawList().addRect(
                ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
                ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY(),
                AiImGuiTheme.POPUP_BORDER_COL, 12.0f * s, 0, 1.0f);
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    // =========================================================================
    // 6. Unified Antigravity Obsidian Recessed Capsule Composer (V5.1)
    // =========================================================================

    static boolean shouldSubmitOnPlainEnter(boolean isFocused, boolean shiftDown, boolean ctrlDown, boolean enterPressed) {
        return isFocused && !shiftDown && !ctrlDown && enterPressed;
    }

    static String stripTrailingNewline(String text) {
        if (text == null || text.isEmpty()) return "";
        if (text.endsWith("\r\n")) return text.substring(0, text.length() - 2);
        if (text.endsWith("\n")) return text.substring(0, text.length() - 1);
        return text;
    }

    static String softWrapToPixelWidth(
            String raw, float maxLinePx, java.util.function.ToDoubleFunction<String> measurePx, List<Integer> outSoftBreaks
    ) {
        if (outSoftBreaks != null) outSoftBreaks.clear();
        if (raw == null || raw.isEmpty() || maxLinePx <= 24.0f) return raw == null ? "" : raw;
        StringBuilder out = new StringBuilder(raw.length() + 16);
        String[] hardLines = raw.split("\n", -1);
        for (int li = 0; li < hardLines.length; li++) {
            if (li > 0) out.append('\n');
            String line = hardLines[li];
            if (line.isEmpty() || measurePx.applyAsDouble(line) <= maxLinePx) {
                out.append(line);
                continue;
            }
            int pos = 0;
            int len = line.length();
            while (pos < len) {
                String rem = line.substring(pos);
                if (measurePx.applyAsDouble(rem) <= maxLinePx) {
                    out.append(rem);
                    break;
                }
                int lastGood = pos;
                int lastBreak = -1;
                for (int i = pos; i < len; ) {
                    int next = i + Character.charCount(line.codePointAt(i));
                    if (measurePx.applyAsDouble(line.substring(pos, next)) > maxLinePx) break;
                    lastGood = next;
                    char ch = line.charAt(next - 1);
                    if (ch == ' ' || ch == ',' || ch == '.' || ch == '\uFF0C' || ch == '\u3002' || ch == '\u3001' || ch == '\uFF1B' || ch == ';') {
                        lastBreak = next;
                    }
                    i = next;
                }
                if (lastGood <= pos) {
                    lastGood = Math.min(len, pos + Character.charCount(line.codePointAt(pos)));
                }
                int cut = (lastBreak > pos && lastGood - lastBreak <= 10 && (lastBreak - pos) >= (lastGood - pos) / 2)
                        ? lastBreak : lastGood;
                out.append(line, pos, cut);
                pos = cut;
                if (pos < len) {
                    if (outSoftBreaks != null) outSoftBreaks.add(out.length());
                    out.append('\n');
                }
            }
        }
        return out.toString();
    }

    static String unwrapSoftBreaks(String wrapped, List<Integer> softBreaks) {
        if (wrapped == null || wrapped.isEmpty() || softBreaks == null || softBreaks.isEmpty()) {
            return wrapped == null ? "" : wrapped;
        }
        java.util.Set<Integer> idxSet = new java.util.HashSet<>(softBreaks);
        StringBuilder sb = new StringBuilder(wrapped.length());
        for (int i = 0; i < wrapped.length(); i++) {
            char ch = wrapped.charAt(i);
            if (ch == '\n' && idxSet.contains(i)) continue;
            sb.append(ch);
        }
        return sb.toString();
    }

    private static boolean anyLineExceedsWidth(String text, float maxLinePx) {
        if (text == null || text.isEmpty() || maxLinePx <= 24.0f) return false;
        int start = 0;
        int len = text.length();
        while (start <= len) {
            int nl = text.indexOf('\n', start);
            String seg = nl < 0 ? text.substring(start) : text.substring(start, nl);
            if (!seg.isEmpty() && ImGui.calcTextSize(seg).x > maxLinePx) return true;
            if (nl < 0) break;
            start = nl + 1;
        }
        return false;
    }

    private static void renderUnifiedCapsuleComposer(
            HarnessHudState st, float cw, float s, long now, float dt
    ) {
        float colMaxDp = st.getUiMode() == HarnessHudState.UiMode.HARNESS ? 840.0f : 780.0f;
        float podW = Math.max(220.0f * s, Math.min(cw - 36.0f * s, colMaxDp * s));
        float podX = (cw - podW) * 0.5f;
        float radius = 20.0f * s;

        // Smooth 1..6 line elastic height calculation (grounded, zero top-heavy dead space)
        float lineH = ImGui.getTextLineHeight();
        int lines = estimateWrappedLines(composerBuf.get(), podW - 40.0f * s);
        float targetInputH = AiImGuiTheme.clamp(lines * (lineH + 3.0f * s) + 6.0f * s, 26.0f * s, 144.0f * s);
        animInputH = AiImGuiTheme.lerpExp(animInputH, targetInputH, 18.0f, dt);

        boolean showChipRow = st.getUiMode() == HarnessHudState.UiMode.HARNESS && st.hasAttachedContextChips();
        float chipRowH = showChipRow ? 26.0f * s : 0.0f;
        float toolbarH = 34.0f * s;
        float podH = animInputH + toolbarH + chipRowH + 22.0f * s;

        ImGui.setCursorPosX(ImGui.getCursorPosX() + podX);
        ImVec2 podPos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        // Live Dual-Kawase frosted obsidian glass + soft drop shadow + crisp 1px rim + model-brand synced 44-seg glow
        AiImGuiTheme.drawSoftDropShadow(dl, podPos.x, podPos.y, podW, podH, radius, 0x62000000, 3, s);
        AiImGuiTheme.drawFrostedSurface(
                dl, podPos.x, podPos.y, podW, podH, radius,
                AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_4_COMPOSER, 0xDC),
                AiImGuiTheme.COMPOSER_BORDER,
                ImGui.getIO().getDisplaySizeX(), ImGui.getIO().getDisplaySizeY(), true);
        float rimTarget = st.isBusy() ? 0.96f : composerFocusedAnim;
        if (rimTarget > 0.01f) {
            AiImGuiTheme.drawComposerAccentRim(
                    dl, podPos.x, podPos.y, podW, podH, radius,
                    rimTarget, domainAccent(st.getUiMode()), s, now, st.isBusy(),
                    st.getSelectedModel(), activeModelProviderGroup(st));
        }

        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 18.0f * s, 13.0f * s);
        ImGui.beginChild("##CapsulePod", podW, podH, ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);

        // Optional attached Spatial Context Chips row (Harness)
        if (showChipRow) {
            AiImGuiRuntime.get().pushCaptionFont();
            List<String> chips = st.getAttachedContextChips();
            for (int i = 0; i < chips.size(); i++) {
                String chip = chips.get(i);
                if (i > 0) ImGui.sameLine(0, 6.0f * s);
                if (ghostTextPill("@" + chipLabel(chip) + " ×", true, AiImGuiTheme.ACCENT_HARNESS, s)) {
                    st.removeContextChip(chip);
                }
            }
            AiImGuiRuntime.get().popFontSafe();
            ImGui.dummy(0, 2.0f * s);
        }

        // Transparent InputTextMultiline (P0 FIX: constant None flags + explicit plain-Enter check + auto soft-wrap!)
        if (focusComposerNextFrame) {
            ImGui.setKeyboardFocusHere();
            focusComposerNextFrame = false;
        }
        ImGui.pushStyleColor(ImGuiCol.FrameBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0.0f, 1.0f * s);
        ImVec2 inPos = ImGui.getCursorScreenPos();
        float inputFieldW = podW - 36.0f * s;
        ImGui.inputTextMultiline("##clean_input_" + composerGen, composerBuf,
                inputFieldW, animInputH, ImGuiInputTextFlags.None);
        boolean isFocused = ImGui.isItemActive();
        composerFocusedAnim = AiImGuiTheme.lerpExp(composerFocusedAnim, isFocused ? 1.0f : 0.0f, 14.0f, dt);

        if (composerBuf.get().isEmpty() && !isFocused) {
            ImGui.getWindowDrawList().addText(inPos.x, inPos.y + 1.0f * s, AiImGuiTheme.TEXT_PLACEHOLDER,
                    placeholderForMode(st.getUiMode()));
        }
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);

        boolean shiftDown = ImGui.getIO().getKeyShift();
        boolean ctrlDown = ImGui.getIO().getKeyCtrl();
        boolean enterPressed = ImGui.isKeyPressed(ImGuiKey.Enter, false) || ImGui.isKeyPressed(ImGuiKey.KeypadEnter, false);
        boolean plainEnter = shouldSubmitOnPlainEnter(isFocused, shiftDown, ctrlDown, enterPressed);

        if (plainEnter) {
            String stripped = stripTrailingNewline(composerBuf.get());
            st.setInputDraft(stripped);
            lastSyncedDraft = st.getInputDraft();
            mentionDismissedDraft = "";
            composerBuf.set(lastSyncedDraft);
            if (!st.isBusy()) {
                if (lastSyncedDraft.trim().isEmpty()) {
                    st.clearInput();
                    lastSyncedDraft = "";
                    composerBuf.set("");
                    composerGen++;
                    focusComposerNextFrame = true;
                } else {
                    submitComposer(st);
                }
            }
        } else {
            // V5.4 P0-06 Fix: NEVER mutate composerBuf or increment composerGen mid-typing!
            // Keeping the ImGui widget ID constant preserves cursor selection, Shift+Enter newlines, and Windows CJK IME!
            String rawInput = composerBuf.get();
            if (!rawInput.equals(lastSyncedDraft)) {
                st.setInputDraft(rawInput);
                lastSyncedDraft = rawInput;
                if (!rawInput.equals(mentionDismissedDraft)) {
                    mentionDismissedDraft = "";
                }
            }
        }

        // Antigravity Frameless Inline Toolbar (grounded cleanly near bottom rim)
        ImDrawList tbDl = ImGui.getWindowDrawList();
        AiImGuiRuntime.get().pushCaptionFont();

        float sendSz = Math.round(32.0f * s);
        float tbY = podPos.y + podH - 7.0f * s - sendSz;
        float tbCy = tbY + sendSz * 0.5f;
        float itemH = Math.round(26.0f * s);
        float itemY = tbCy - itemH * 0.5f;

        // Right-anchored circular Send ↑ / Spinning Rose-Red Stop ■ button
        float sx = podPos.x + podW - 14.0f * s - sendSz;
        float rightEdgeX = sx - 8.0f * s;

        // Right inline group (anchored immediately left of Send/Stop button)
        if (st.getUiMode() == HarnessHudState.UiMode.HARNESS) {
            boolean appr = st.isApprovalMode();
            String shieldLbl = appr ? net.liuhui.ai.hud.HudI18n.t("Approval") : net.liuhui.ai.hud.HudI18n.t("Read-Only");
            ImVec2 shTs = ImGui.calcTextSize(shieldLbl);
            float shW = 18.0f * s + shTs.x + 20.0f * s;
            float shX = rightEdgeX - shW;
            ImGui.setCursorScreenPos(shX, itemY);
            boolean shClick = ImGui.invisibleButton("##inline_mode_shield", shW, itemH);
            boolean shHov = ImGui.isItemHovered();
            if (shHov) {
                tbDl.addRectFilled(shX, itemY, shX + shW, itemY + itemH, AiImGuiTheme.SURF_HOVER_PILL, itemH * 0.5f);
            }
            int shCol = appr ? AiImGuiTheme.STATE_WARN : (shHov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_MUTED);
            AiImGuiTheme.drawIconShield(tbDl, shX + 11.0f * s, tbCy, 5.8f * s, shCol, Math.max(1.1f, 1.3f * s));
            tbDl.addText(shX + 21.0f * s, tbCy - shTs.y * 0.5f, shCol, shieldLbl);
            AiImGuiTheme.drawIconChevron(tbDl, shX + shW - 9.0f * s, tbCy, 3.2f * s, 0,
                    shCol, Math.max(1.0f, 1.2f * s));
            if (shHov) setTooltipSafe(appr ? net.liuhui.ai.hud.HudI18n.t("Mode: Plan Approval (click for Read-Only)") : net.liuhui.ai.hud.HudI18n.t("Mode: Read-Only (click for Plan Approval)"));
            if (shClick) st.toggleApprovalMode();
            rightEdgeX = shX - 8.0f * s;
        } else {
            int cpLen = HarnessHudState.codePointLength(st.getInputDraft());
            if (cpLen > 0) {
                String cntTxt = cpLen + "/" + st.getEffectiveMaxQuestionCodepoints();
                ImVec2 cts = ImGui.calcTextSize(cntTxt);
                float cxPos = rightEdgeX - cts.x - 4.0f * s;
                tbDl.addText(cxPos, tbCy - cts.y * 0.5f, AiImGuiTheme.TEXT_MUTED, cntTxt);
                rightEdgeX = cxPos - 10.0f * s;
            }
        }

        // Left inline group (frameless transparent at rest, #232732 hover pill ONLY on hover/open)
        float curX = podPos.x + 12.0f * s;

        // 1. "+" frameless icon button
        float plusSz = itemH;
        plusAnchor[0] = curX;
        plusAnchor[1] = itemY;
        ImGui.setCursorScreenPos(curX, itemY);
        boolean plusClick = ImGui.invisibleButton("##btn_plus", plusSz, plusSz);
        boolean plusHov = ImGui.isItemHovered();
        boolean plusOpen = "PLUS".equals(activeImGuiPopup);
        if (plusHov || plusOpen) {
            tbDl.addRectFilled(curX, itemY, curX + plusSz, itemY + plusSz, AiImGuiTheme.SURF_HOVER_PILL, plusSz * 0.5f);
        }
        AiImGuiTheme.drawIconPlus(tbDl, curX + plusSz * 0.5f, tbCy, 6.2f * s,
                plusHov || plusOpen ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_MUTED, Math.max(1.2f, 1.45f * s));
        if (plusHov) setTooltipSafe(net.liuhui.ai.hud.HudI18n.t("Context & Quick Actions"));
        if (plusClick) activeImGuiPopup = plusOpen ? "" : "PLUS";
        curX += plusSz + 4.0f * s;

        // 2. Unified Single-Click Model & Thinking Selector: [BrandIcon] [ModelLabel] [· Level] [∨]
        // Zero blind split-hitboxes: entire pill opens the unified Model + Precision Thinking Slider popover.
        String mLblRaw = displayText(st.getSelectedModelDisplayLabel());
        String maxLblWStr = clipTextToWidth(mLblRaw, Math.max(60.0f * s, Math.min(148.0f * s, rightEdgeX - curX - 70.0f * s)));
        ImVec2 mTs = ImGui.calcTextSize(maxLblWStr);
        boolean showThinkBadge = st.canAdjustThinking() && st.isThinkingAdjustable() && st.getActiveSupportedThinking().size() >= 2;
        String thinkShort = showThinkBadge ? HarnessHudState.thinkingLabelCn(st.getSelectedThinking()) : "";
        ImVec2 tTs = showThinkBadge ? ImGui.calcTextSize("· " + thinkShort) : new ImVec2(0, 0);

        float iconPad = 24.0f * s;
        float thinkSegW = showThinkBadge ? (tTs.x + 8.0f * s) : 0.0f;
        float chevW = 16.0f * s;
        float combW = Math.min(iconPad + mTs.x + 4.0f * s + thinkSegW + chevW, Math.max(68.0f * s, rightEdgeX - curX));

        modelAnchor[0] = curX;
        modelAnchor[1] = itemY;
        boolean modelOpen = "MODEL".equals(activeImGuiPopup);

        ImGui.setCursorScreenPos(curX, itemY);
        boolean modelClick = ImGui.invisibleButton("##btn_model_inline", combW, itemH);
        boolean anyModelHov = ImGui.isItemHovered() || modelOpen;
        if (anyModelHov) {
            tbDl.addRectFilled(curX, itemY, curX + combW, itemY + itemH,
                    AiImGuiTheme.SURF_HOVER_PILL, 8.0f * s);
        }

        AiImGuiTheme.drawIconModelBrand(tbDl, curX + 12.0f * s, tbCy, 6.4f * s,
                st.getSelectedModel(), activeModelProviderGroup(st));
        tbDl.addText(curX + iconPad, tbCy - mTs.y * 0.5f,
                anyModelHov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_LIST, maxLblWStr);
        if (showThinkBadge && (curX + iconPad + mTs.x + 6.0f * s + tTs.x) <= (curX + combW - chevW + 2.0f)) {
            tbDl.addText(curX + iconPad + mTs.x + 6.0f * s, tbCy - tTs.y * 0.5f,
                    modelOpen ? AiImGuiTheme.ACCENT_HARNESS : AiImGuiTheme.TEXT_MUTED, "· " + thinkShort);
        }
        AiImGuiTheme.drawIconChevron(tbDl, curX + combW - 9.0f * s, tbCy, 3.2f * s, 0,
                anyModelHov ? AiImGuiTheme.TEXT_SECONDARY : AiImGuiTheme.TEXT_MUTED, Math.max(1.0f, 1.2f * s));

        if (ImGui.isItemHovered()) {
            setTooltipSafe(showThinkBadge
                    ? (net.liuhui.ai.hud.HudI18n.t("Model & Thinking (") + mLblRaw + " · " + thinkShort + ")")
                    : (net.liuhui.ai.hud.HudI18n.t("Models (") + mLblRaw + ")"));
        }
        if (modelClick) activeImGuiPopup = modelOpen ? "" : "MODEL";

        curX += combW + 10.0f * s;

        // 3. Live Context Usage Ring (○ 18%)
        int ctxUsed = st.getContextUsedTokens();
        int ctxMax = st.getEffectiveContextMaxTokens();
        int ctxPct = (ctxMax > 0 && ctxUsed > 0) ? Math.max(1, Math.min(100, Math.round(ctxUsed * 100.0f / ctxMax))) : 0;
        float ctxRatio = ctxMax > 0 && ctxUsed > 0 ? AiImGuiTheme.clamp(ctxUsed / (float) ctxMax, 0.0f, 1.0f) : 0.0f;
        int ctxCol = ctxPct == 0 ? AiImGuiTheme.TEXT_MUTED
                : (ctxPct < 60 ? AiImGuiTheme.STATE_EMERALD
                : (ctxPct <= 85 ? AiImGuiTheme.STATE_WARN : AiImGuiTheme.STATE_ERR));
        String ctxTxt = ctxPct + "%";
        ImVec2 ctxTs = ImGui.calcTextSize(ctxTxt);
        float ctxW = 16.0f * s + ctxTs.x + 6.0f * s;
        if (curX + ctxW < rightEdgeX) {
            ImGui.setCursorScreenPos(curX, itemY);
            ImGui.invisibleButton("##ctx_ring_tip", ctxW, itemH);
            boolean ctxHov = ImGui.isItemHovered();
            AiImGuiTheme.drawCircularCountdownArc(tbDl, curX + 7.5f * s, tbCy, 6.2f * s,
                    ctxRatio, AiImGuiTheme.withAlpha(AiImGuiTheme.TEXT_MUTED, 65), ctxCol, Math.max(1.4f, 1.7f * s));
            tbDl.addText(curX + 18.0f * s, tbCy - ctxTs.y * 0.5f,
                    ctxPct == 0 ? AiImGuiTheme.TEXT_MUTED : AiImGuiTheme.TEXT_SECONDARY, ctxTxt);
            if (ctxHov) {
                String tip = ctxMax > 0
                        ? String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t("Context: %,d / %,d tokens (%d%%)"), ctxUsed, ctxMax, ctxPct)
                        : net.liuhui.ai.hud.HudI18n.t("Context: 0%");
                setTooltipSafe(tip);
            }
            curX += ctxW + 10.0f * s;
        }

        // 4. Live Speed Gauge (⚡ 142.5 tok/s) when > 0.1
        double tokSec = st.getLastTokPerSec();
        if (tokSec > 0.1) {
            String spdTxt = String.format(Locale.US, "%.1f tok/s", tokSec);
            ImVec2 spdTs = ImGui.calcTextSize(spdTxt);
            float spdW = 16.0f * s + spdTs.x + 4.0f * s;
            if (curX + spdW < rightEdgeX) {
                AiImGuiTheme.drawIconSpeedGauge(tbDl, curX + 6.5f * s, tbCy, 5.8f * s,
                        AiImGuiTheme.STATE_EMERALD, Math.max(1.1f, 1.35f * s));
                tbDl.addText(curX + 16.0f * s, tbCy - spdTs.y * 0.5f, AiImGuiTheme.STATE_EMERALD, spdTxt);
            }
        }

        // Render circular Send / Spinning Rose-Red Stop button
        float sy = tbY;
        float scx = sx + sendSz * 0.5f;
        float scy = sy + sendSz * 0.5f;
        ImGui.setCursorScreenPos(sx, sy);
        boolean sendClicked = ImGui.invisibleButton("##circle_send", sendSz, sendSz);
        boolean sendHov = ImGui.isItemHovered();
        if (st.isBusy()) {
            tbDl.addCircleFilled(scx, scy, sendSz * 0.5f,
                    sendHov ? AiImGuiTheme.lerpColor(AiImGuiTheme.STATE_ERR, 0xFFFFFFFF, 0.14f) : AiImGuiTheme.STATE_ERR, 28);
            float ang = (float) ((now * 0.004) % (Math.PI * 2.0));
            tbDl.pathClear();
            tbDl.pathArcTo(scx, scy, sendSz * 0.5f + 2.5f * s, ang, ang + 1.85f, 18);
            tbDl.pathStroke(AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_ERR, 190), 0, Math.max(1.5f, 2.0f * s));
            AiImGuiTheme.drawIconStopSquare(tbDl, scx, scy, sendSz * 0.28f, 0xFFFFFFFF);
            if (sendClicked) HarnessNetworking.sendCancelRequest(st.getActiveRequestId());
        } else {
            boolean canSend = !st.getInputDraft().trim().isEmpty();
            if (canSend) {
                int bg = sendHov
                        ? AiImGuiTheme.lerpColor(AiImGuiTheme.ACCENT_CODEX_BLUE, 0xFFFFFFFF, 0.12f)
                        : AiImGuiTheme.ACCENT_CODEX_BLUE;
                tbDl.addCircleFilled(scx, scy, sendSz * 0.5f, bg, 28);
                AiImGuiTheme.drawIconSendArrow(tbDl, scx, scy, sendSz * 0.28f, 0xFFFFFFFF, Math.max(1.6f, 2.0f * s));
            } else {
                tbDl.addCircleFilled(scx, scy, sendSz * 0.5f, AiImGuiTheme.SURF_SEND_IDLE, 28);
                tbDl.addCircle(scx, scy, sendSz * 0.5f, AiImGuiTheme.COMPOSER_BORDER, 28, 1.0f);
                AiImGuiTheme.drawIconSendArrow(tbDl, scx, scy, sendSz * 0.28f, AiImGuiTheme.TEXT_MUTED, Math.max(1.5f, 1.8f * s));
            }
            if (sendClicked && canSend) submitComposer(st);
        }

        AiImGuiRuntime.get().popFontSafe();
        ImGui.endChild();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
        ImGui.dummy(0, 8.0f * s);
    }

    private static void submitComposer(HarnessHudState st) {
        String q = st.getInputDraft().trim();
        if (q.isEmpty() || st.isBusy()) return;
        // V5.6.0 Gate A: Require first-use privacy consent acceptance before sending first LLM request!
        if (st.isPrivacyConsentRequired()) {
            activeImGuiPopup = "PRIVACY_CONSENT";
            return;
        }
        activeImGuiPopup = "";
        if (HarnessNetworking.sendAsk(q)) {
            st.clearInput();
            composerSoftBreakOffsets.clear();
            lastSyncedDraft = "";
            composerBuf.set("");
            composerGen++;
            scrollFeedToBottomNextFrame = true;
            focusComposerNextFrame = true;
        }
    }

    // =========================================================================
    // 7. Right Drawer Dispatch (AGENT Muse | HARNESS Antigravity)
    // =========================================================================

    private static void renderRightDrawer(
            HarnessHudState st, float w, float h, float s, long now, float dt, boolean isOverlay
    ) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 14.0f * s, 14.0f * s);
        ImGui.beginChild("##RightDrawer", w, h, ImGuiChildFlags.AlwaysUseWindowPadding,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);
        ImDrawList rdlBg = ImGui.getWindowDrawList();
        float rWinX0 = ImGui.getWindowPosX();
        float rWinY0 = ImGui.getWindowPosY();
        AiImGuiTheme.drawFrostedSurface(rdlBg, rWinX0, rWinY0, w, h, isOverlay ? 14.0f * s : 0.0f,
                AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_1_SIDEBAR, 0xD8), 0,
                ImGui.getIO().getDisplaySizeX(), ImGui.getIO().getDisplaySizeY(), isOverlay);
        if (st.getUiMode() == HarnessHudState.UiMode.AGENT) {
            AiImGuiCards.renderAgentRightDrawer(st, w, h, s, now, dt, isOverlay);
        } else {
            AiImGuiCards.renderHarnessInspector(st, w, h, s, now, isOverlay);
        }
        // Crisp 1px vertical left structural border (or rounded rim when overlay)
        ImDrawList rdl = ImGui.getWindowDrawList();
        float rWinX = ImGui.getWindowPosX();
        float rWinY = ImGui.getWindowPosY();
        if (isOverlay) {
            rdl.addRect(rWinX + 0.5f, rWinY + 0.5f, rWinX + w - 0.5f, rWinY + h - 0.5f,
                    AiImGuiTheme.POPUP_BORDER_COL, 14.0f * s, 0, 1.0f);
        } else {
            rdl.addLine(rWinX + 0.5f, rWinY, rWinX + 0.5f, rWinY + h, AiImGuiTheme.PANE_BORDER, 1.0f);
        }
        ImGui.endChild();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    // =========================================================================
    // 8. Floating Popovers (Antigravity Model Picker + Spring Thinking Slider)
    // =========================================================================

    private static float[] computeModelPickerRect(float fbW, float fbH, float s) {
        float pw = Math.round(380.0f * s);
        float ph = Math.round(Math.min(548.0f * s, fbH - 32.0f * s));
        boolean hasAnchor = modelAnchor[0] > 1.0f || modelAnchor[1] > 1.0f;
        float px = hasAnchor
                ? AiImGuiTheme.clamp(modelAnchor[0], 12.0f, fbW - pw - 12.0f)
                : AiImGuiTheme.clamp((fbW - pw) * 0.5f, 12.0f, fbW - pw - 12.0f);
        float py = hasAnchor
                ? AiImGuiTheme.clamp(modelAnchor[1] - ph - 8.0f * s, 12.0f, fbH - ph - 12.0f)
                : AiImGuiTheme.clamp((fbH - ph) * 0.5f, 12.0f, fbH - ph - 12.0f);
        return new float[]{px, py, pw, ph};
    }

    private static float[] computeProfileRect(float fbW, float fbH, float s) {
        float pw = Math.round(284.0f * s);
        float ph = Math.round(212.0f * s);
        float px = AiImGuiTheme.clamp(profileAnchor[0], 12.0f, fbW - pw - 12.0f);
        float py = AiImGuiTheme.clamp(profileAnchor[1] - ph, 12.0f, fbH - ph - 12.0f);
        return new float[]{px, py, pw, ph};
    }

    private static void renderActivePopoverShadow(HarnessHudState st, float fbW, float fbH, float s, long now) {
        float popP = AiMotionEngine.get().stepPopupAnim(activeImGuiPopup, now);
        float popAlpha = AiMotionEngine.popupAlpha(popP);
        float popSlideY = AiMotionEngine.popupSlideY(popP, s);
        float popScale = AiMotionEngine.popupScale(popP);
        float[] rect = switch (activeImGuiPopup) {
            case "MODEL" -> computeModelPickerRect(fbW, fbH, s);
            case "PROFILE" -> computeProfileRect(fbW, fbH, s);
            case "PLUS" -> {
                boolean isHarness = st.getUiMode() == HarnessHudState.UiMode.HARNESS;
                float pw = Math.round(212.0f * s);
                float ph = Math.round((isHarness ? 210.0f : 112.0f) * s);
                yield new float[]{
                        AiImGuiTheme.clamp(plusAnchor[0], 12.0f, fbW - pw - 12.0f),
                        AiImGuiTheme.clamp(plusAnchor[1] - ph - 8.0f * s, 12.0f, fbH - ph - 12.0f),
                        pw, ph
                };
            }
            case "SETTINGS" -> {
                float pw = Math.round(320.0f * s);
                float ph = Math.round(410.0f * s);
                yield new float[]{
                        AiImGuiTheme.clamp(settingsAnchor[0], 12.0f, fbW - pw - 12.0f),
                        AiImGuiTheme.clamp(settingsAnchor[1] - ph, 12.0f, fbH - ph - 12.0f),
                        pw, ph
                };
            }
            case "RENAME" -> {
                float pw = Math.round(310.0f * s);
                float ph = Math.round(126.0f * s);
                yield new float[]{(fbW - pw) * 0.5f, (fbH - ph) * 0.5f, pw, ph};
            }
            case "CONFIRM_SESSION_ACTION" -> {
                float pw = Math.round(364.0f * s);
                float ph = Math.round(164.0f * s);
                yield new float[]{(fbW - pw) * 0.5f, (fbH - ph) * 0.5f, pw, ph};
            }
            case "CONFIRM_EXEC_CMD" -> {
                float pw = Math.round(420.0f * s);
                float ph = Math.round(218.0f * s);
                yield new float[]{(fbW - pw) * 0.5f, (fbH - ph) * 0.5f, pw, ph};
            }
            case "PRIVACY_CONSENT" -> {
                float pw = Math.round(456.0f * s);
                float ph = Math.round(272.0f * s);
                yield new float[]{(fbW - pw) * 0.5f, (fbH - ph) * 0.5f, pw, ph};
            }
            default -> null;
        };
        if (rect != null && popAlpha > 0.01f) {
            float sw = rect[2] * popScale;
            float sh = rect[3] * popScale;
            float sx = rect[0] + (rect[2] - sw) * 0.5f;
            float sy = rect[1] + (rect[3] - sh) * 0.5f + popSlideY;
            AiImGuiTheme.drawSoftDropShadow(
                    ImGui.getWindowDrawList(), sx, sy, sw, sh, 14.0f * s,
                    AiImGuiTheme.scaleAlpha(0x6A000000, popAlpha), 3, s);
        }
    }

    private static void renderActiveFloatingPopover(
            class_310 client, HarnessHudState st, float fbW, float fbH, float s, long now, float dt
    ) {
        if (activeImGuiPopup.isEmpty()) {
            AiMotionEngine.get().stepPopupAnim("", now);
            return;
        }
        float popP = AiMotionEngine.get().stepPopupAnim(activeImGuiPopup, now);
        float popAlpha = AiMotionEngine.popupAlpha(popP);
        float popSlideY = AiMotionEngine.popupSlideY(popP, s);
        float popScale = AiMotionEngine.popupScale(popP);
        ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.02f, popAlpha));
        switch (activeImGuiPopup) {
            case "MODEL" -> renderModelPickerPopover(st, fbW, fbH, s, now, dt, popSlideY, popScale);
            case "PROFILE" -> renderProfilePopover(st, fbW, fbH, s, popSlideY, popScale);
            case "PLUS" -> renderPlusMenuPopover(st, fbW, fbH, s, popSlideY, popScale);
            case "SETTINGS" -> renderSettingsPopover(st, fbW, fbH, s, popSlideY, popScale);
            case "CREATE_BOT" -> renderCreateBotModal(st, fbW, fbH, s, popSlideY, popScale);
            case "RENAME" -> renderRenameModal(st, fbW, fbH, s, popSlideY, popScale);
            case "CONFIRM_SESSION_ACTION" -> renderConfirmSessionActionModal(st, fbW, fbH, s, popSlideY, popScale);
            case "CONFIRM_EXEC_CMD" -> renderConfirmExecCmdModal(client, st, fbW, fbH, s, popSlideY, popScale);
            case "PRIVACY_CONSENT" -> renderPrivacyConsentModal(st, fbW, fbH, s, popSlideY, popScale);
            default -> activeImGuiPopup = "";
        }
        ImGui.popStyleVar(1);
    }

    private static void drawFrostedPopoverBackdrop(
            ImDrawList dl, float px, float py, float pw, float ph,
            float rounding, float fbW, float fbH, float popScale
    ) {
        float bw = pw * popScale;
        float bh = ph * popScale;
        float bx = px + (pw - bw) * 0.5f;
        float by = py + (ph - bh) * 0.5f;
        AiImGuiTheme.drawFrostedSurface(
                dl, bx, by, bw, bh, rounding,
                AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_POPOVER, 0xE2),
                AiImGuiTheme.POPUP_BORDER_COL, fbW, fbH, true);
    }

    /** V5.7.4 JNI probe helper: renders the live model picker popover with all provider groups and returns visible model count. */
    public static int renderModelPickerForProbe(HarnessHudState st, float fbW, float fbH, float s, String searchQuery) {
        modelSearchBuf.set(searchQuery == null ? "" : searchQuery);
        renderModelPickerPopover(st, fbW, fbH, s, System.currentTimeMillis(), 0.016f, 0.0f, 1.0f);
        modelSearchBuf.set("");
        return lastModelPickerVisibleCount;
    }

    private static void renderModelPickerPopover(
            HarnessHudState st, float fbW, float fbH, float s, long now, float dt, float popSlideY, float popScale
    ) {
        float[] r = computeModelPickerRect(fbW, fbH, s);
        float px = r[0], py = r[1] + popSlideY, pw = r[2], ph = r[3];
        float rounding = 14.0f * s;

        List<String> sup = st.getActiveSupportedThinking();
        boolean hasSlider = st.canAdjustThinking() && st.isThinkingAdjustable() && sup.size() >= 2;
        float footerH = st.canAdjustThinking()
                ? Math.round((hasSlider ? 110.0f : 44.0f) * s)
                : Math.round(40.0f * s);

        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, rounding);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
        if (ImGui.begin("##ModelPicker", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize
                | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse)) {
            ImDrawList dl = ImGui.getWindowDrawList();
            drawFrostedPopoverBackdrop(dl, px, py, pw, ph, rounding, fbW, fbH, popScale);
            float headerH = Math.round(42.0f * s);
            float searchH = Math.round(32.0f * s);
            float searchBlockH = searchH + 18.0f * s;

            // Header: bold title + live total model count (left) + refresh & close buttons (right) + 1px divider
            AiImGuiRuntime.get().pushBoldFont();
            int totalModelsCount = st.getAvailableModels().size();
            String baseHdr = st.canAdjustThinking() ? net.liuhui.ai.hud.HudI18n.t("Model & Thinking") : net.liuhui.ai.hud.HudI18n.t("Select Model");
            String hdrTitle = totalModelsCount > 0 ? (baseHdr + " (" + totalModelsCount + ")") : baseHdr;
            ImVec2 titleSz = ImGui.calcTextSize(hdrTitle);
            dl.addText(px + 16.0f * s, py + (headerH - titleSz.y) * 0.5f, AiImGuiTheme.TEXT_PRIMARY, hdrTitle);
            AiImGuiRuntime.get().popFontSafe();

            float btnSz = Math.round(24.0f * s);
            float btnY = py + (headerH - btnSz) * 0.5f;
            ImGui.setCursorScreenPos(px + pw - btnSz * 2.0f - 16.0f * s, btnY);
            if (ghostIconButton("##mp_refresh", btnSz,
                    (cx, cy, rad, col) -> AiImGuiTheme.drawIconRefresh(dl, cx, cy, rad, col, Math.max(1.2f, 1.35f * s)))) {
                HarnessNetworking.sendRefreshOverview();
            }
            if (ImGui.isItemHovered()) setTooltipSafe(net.liuhui.ai.hud.HudI18n.t("Refresh Models"));
            ImGui.setCursorScreenPos(px + pw - btnSz - 12.0f * s, btnY);
            if (ghostIconButton("##mp_close", btnSz,
                    (cx, cy, rad, col) -> AiImGuiTheme.drawIconClose(dl, cx, cy, rad, col, Math.max(1.2f, 1.4f * s)))) {
                activeImGuiPopup = "";
            }
            dl.addLine(px, py + headerH - 0.5f, px + pw, py + headerH - 0.5f, AiImGuiTheme.PANE_BORDER, 1.0f);

            // Compact Search Box (#171A22 + 1px #2A303D border)
            float sbx = px + 14.0f * s;
            float sby = py + headerH + 9.0f * s;
            float sbw = pw - 28.0f * s;
            dl.addRectFilled(sbx, sby, sbx + sbw, sby + searchH, AiImGuiTheme.SURF_SEARCH_BG, 8.0f * s);
            dl.addRect(sbx, sby, sbx + sbw, sby + searchH, AiImGuiTheme.SEARCH_BORDER, 8.0f * s, 0, 1.0f);
            AiImGuiTheme.drawIconSearch(dl, sbx + 14.0f * s, sby + searchH * 0.5f, 5.5f * s,
                    AiImGuiTheme.TEXT_MUTED, Math.max(1.1f, 1.3f * s));

            ImGui.setCursorScreenPos(sbx + 26.0f * s, sby + Math.max(0.0f, (searchH - ImGui.getTextLineHeight()) * 0.5f - 2.0f * s));
            ImGui.pushStyleColor(ImGuiCol.FrameBg, 0x00000000);
            ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, 0x00000000);
            ImGui.pushStyleColor(ImGuiCol.FrameBgActive, 0x00000000);
            ImGui.setNextItemWidth(Math.max(40.0f, sbw - 34.0f * s));
            ImGui.inputTextWithHint("##m_search", net.liuhui.ai.hud.HudI18n.t("Search models..."), modelSearchBuf);
            ImGui.popStyleColor(3);

            // Gather filtered models & build provider-disambiguation duplicate counter
            String q = modelSearchBuf.get().trim().toLowerCase(Locale.ROOT);
            boolean staff = st.canUseHarness();
            List<HarnessHudState.AvailableModelItem> visibleAll = new ArrayList<>();
            Map<String, List<HarnessHudState.AvailableModelItem>> tiers = new LinkedHashMap<>();
            tiers.put("AUTO", new ArrayList<>());
            tiers.put("FEATURED", new ArrayList<>());
            if (staff) tiers.put("ENGINEERING", new ArrayList<>());
            tiers.put("MORE", new ArrayList<>());

            for (HarnessHudState.AvailableModelItem m : st.getAvailableModels()) {
                if (!q.isEmpty() && !m.label().toLowerCase(Locale.ROOT).contains(q)
                        && !m.id().toLowerCase(Locale.ROOT).contains(q)
                        && !m.providerGroup().toLowerCase(Locale.ROOT).contains(q)) continue;
                String tier = m.tierGroup();
                if ("ENGINEERING".equals(tier) && !staff) continue;
                tiers.computeIfAbsent(tier, k -> new ArrayList<>()).add(m);
                visibleAll.add(m);
            }

            Map<String, Integer> normLabelCounts = new HashMap<>();
            for (HarnessHudState.AvailableModelItem m : visibleAll) {
                String key = normalizeModelLabelKey(m.label());
                normLabelCounts.put(key, normLabelCounts.getOrDefault(key, 0) + 1);
            }

            lastModelPickerVisibleCount = visibleAll.size();

            // Scrollable 100% custom ImDrawList model list (visible vertical scrollbar when >6 models)
            float listTopY = py + headerH + searchBlockH;
            float listH = Math.max(40.0f * s, ph - headerH - searchBlockH - footerH);
            ImGui.setCursorScreenPos(px, listTopY);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10.0f * s, 2.0f * s);
            int listFlags = visibleAll.size() > 6 ? ImGuiWindowFlags.AlwaysVerticalScrollbar : ImGuiWindowFlags.None;
            ImGui.beginChild("##ModelGroups", pw, listH, ImGuiChildFlags.AlwaysUseWindowPadding, listFlags);
            float rowW = Math.max(120.0f, ImGui.getContentRegionAvailX());

            renderModelTierSection(st, net.liuhui.ai.hud.HudI18n.t("Auto Routing"), tiers.get("AUTO"), normLabelCounts, rowW, s);
            renderModelTierSection(st, net.liuhui.ai.hud.HudI18n.t("Featured"), tiers.get("FEATURED"), normLabelCounts, rowW, s);
            if (staff) renderModelTierSection(st, net.liuhui.ai.hud.HudI18n.t("Engineering"), tiers.get("ENGINEERING"), normLabelCounts, rowW, s);

            List<HarnessHudState.AvailableModelItem> moreList = tiers.get("MORE");
            if (moreList != null && !moreList.isEmpty()) {
                boolean expanded = showMoreModels || !q.isEmpty();
                ImVec2 tp = ImGui.getCursorScreenPos();
                float th = Math.round(28.0f * s);
                boolean tClick = ImGui.invisibleButton("##more_models_toggle", rowW, th);
                boolean tHov = ImGui.isItemHovered();
                ImDrawList ldl = ImGui.getWindowDrawList();
                if (tHov) {
                    ldl.addRectFilled(tp.x, tp.y, tp.x + rowW, tp.y + th, AiImGuiTheme.SURF_HOVER_PILL, 7.0f * s);
                }
                AiImGuiTheme.drawIconChevron(ldl, tp.x + 12.0f * s, tp.y + th * 0.5f, 3.6f * s,
                        expanded ? 0 : 1, AiImGuiTheme.TEXT_MUTED, Math.max(1.1f, 1.3f * s));
                AiImGuiRuntime.get().pushCaptionFont();
                String toggleTxt = net.liuhui.ai.hud.HudI18n.t("More Models (") + moreList.size() + ")";
                ImVec2 tsz = ImGui.calcTextSize(toggleTxt);
                ldl.addText(tp.x + 24.0f * s, tp.y + (th - tsz.y) * 0.5f,
                        tHov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_MUTED, toggleTxt);
                AiImGuiRuntime.get().popFontSafe();
                if (tClick) showMoreModels = !showMoreModels;
                if (expanded) {
                    ImGui.dummy(0, 2.0f * s);
                    // V5.7.4: Group extra-provider models clearly by configured providerGroup with count indicator
                    Map<String, List<HarnessHudState.AvailableModelItem>> byProvider = new LinkedHashMap<>();
                    for (HarnessHudState.AvailableModelItem m : moreList) {
                        String pg = (m.providerGroup() == null || m.providerGroup().isBlank())
                                ? "Models" : m.providerGroup().trim();
                        byProvider.computeIfAbsent(pg, k -> new ArrayList<>()).add(m);
                    }
                    if (byProvider.size() <= 1) {
                        renderModelTierSection(st, null, moreList, normLabelCounts, rowW, s);
                    } else {
                        for (Map.Entry<String, List<HarnessHudState.AvailableModelItem>> pe : byProvider.entrySet()) {
                            String pgHdr = pe.getKey() + " (" + pe.getValue().size() + ")";
                            renderModelTierSection(st, pgHdr, pe.getValue(), normLabelCounts, rowW, s);
                        }
                    }
                }
            }
            if (visibleAll.isEmpty()) {
                ImGui.dummy(0, 12.0f * s);
                AiImGuiRuntime.get().pushCaptionFont();
                ImGui.setCursorPosX(12.0f * s);
                textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("No matching models"));
                AiImGuiRuntime.get().popFontSafe();
            }
            ImGui.dummy(0, 10.0f * s);
            ImGui.endChild();
            ImGui.popStyleVar(1);

            // Built-in Precision Thinking Slider Footer (1px divider, strictly symmetric 16dp horizontal padding)
            float fy = py + ph - footerH;
            dl.addLine(px, fy + 0.5f, px + pw, fy + 0.5f, AiImGuiTheme.PANE_BORDER, 1.0f);
            float padX = 16.0f * s;
            if (st.canAdjustThinking()) {
                if (!hasSlider) {
                    AiImGuiRuntime.get().pushCaptionFont();
                    String fixedMsg = net.liuhui.ai.hud.HudI18n.t("Fixed thinking · this model does not expose a thinking slider");
                    ImVec2 fms = ImGui.calcTextSize(fixedMsg);
                    dl.addText(px + padX, fy + (footerH - fms.y) * 0.5f, AiImGuiTheme.TEXT_MUTED, fixedMsg);
                    AiImGuiRuntime.get().popFontSafe();
                } else {
                    int stopCount = sup.size();
                    int curIdx = 0;
                    for (int i = 0; i < stopCount; i++) {
                        if (sup.get(i).equalsIgnoreCase(st.getSelectedThinking())) { curIdx = i; break; }
                    }
                    int[] brandPal = AiImGuiTheme.resolveModelRimPalette(
                            st.getSelectedModel(), activeModelProviderGroup(st), AiImGuiTheme.ACCENT_CODEX_BLUE);
                    int sliderAccent = brandPal[0];

                    // Row 1: "" left + crisp active stop pill right (both aligned strictly to padX)
                    float row1Y = fy + 11.0f * s;
                    AiImGuiRuntime.get().pushCaptionFont();
                    dl.addText(px + padX, row1Y, AiImGuiTheme.TEXT_SECONDARY, net.liuhui.ai.hud.HudI18n.t("Thinking"));
                    String curLbl = HarnessHudState.thinkingLabelCn(st.getSelectedThinking());
                    ImVec2 clSz = ImGui.calcTextSize(curLbl);
                    float pillW = clSz.x + 14.0f * s;
                    float pillH = Math.max(18.0f * s, clSz.y + 4.0f * s);
                    float pillX = px + pw - padX - pillW;
                    float pillY = row1Y + (clSz.y - pillH) * 0.5f;
                    dl.addRectFilled(pillX, pillY, pillX + pillW, pillY + pillH,
                            AiImGuiTheme.withAlpha(sliderAccent, 36), pillH * 0.5f);
                    dl.addRect(pillX, pillY, pillX + pillW, pillY + pillH,
                            AiImGuiTheme.withAlpha(sliderAccent, 110), pillH * 0.5f, 0, 1.0f);
                    dl.addText(pillX + 7.0f * s, pillY + (pillH - clSz.y) * 0.5f, sliderAccent, curLbl);

                    // Row 2: Strictly symmetric 4dp recessed groove + ZERO left blue stub + clickable labels
                    float knobR = 6.5f * s;
                    float trackX0 = px + padX + knobR;
                    float trackX1 = px + pw - padX - knobR;
                    float usable = Math.max(20.0f, trackX1 - trackX0);
                    float cy = fy + 46.0f * s;
                    float hitTop = cy - 13.0f * s;
                    float hitH = 38.0f * s; // covers BOTH track AND stop labels below!

                    ImGui.setCursorScreenPos(px + padX, hitTop);
                    ImGui.invisibleButton("##think_slider_inline", pw - padX * 2.0f, hitH);
                    boolean active = ImGui.isItemActive();
                    boolean hovered = ImGui.isItemHovered();
                    if (active) {
                        float rel = AiImGuiTheme.clamp((ImGui.getIO().getMousePosX() - trackX0) / usable, 0.0f, 1.0f);
                        int idx = Math.round(rel * (stopCount - 1));
                        st.selectSupportedStopByIndex(idx);
                        st.getThinkingSliderSync().onDragChanged(
                                st.getSelectedModel(), st.getSelectedThinking(), now, HarnessNetworking::sendSetModelThinking);
                        wasDraggingThinking = true;
                    } else if (wasDraggingThinking) {
                        wasDraggingThinking = false;
                        st.getThinkingSliderSync().onDragReleased(now, HarnessNetworking::sendSetModelThinking);
                    }

                    float targetThumbX = trackX0 + (curIdx / (float) (stopCount - 1)) * usable;
                    if (animThinkingThumbX < trackX0 - 4.0f || animThinkingThumbX > trackX1 + 4.0f) {
                        animThinkingThumbX = targetThumbX;
                    } else {
                        animThinkingThumbX = AiImGuiTheme.lerpExp(animThinkingThumbX, targetThumbX, 24.0f, dt);
                    }
                    animThinkingKnobScale = AiImGuiTheme.lerpExp(
                            animThinkingKnobScale, (active ? 1.15f : (hovered ? 1.08f : 1.0f)), 20.0f, dt);

                    float grooveHalf = 2.0f * s;
                    // Recessed 4dp rounded groove spanning strictly [trackX0 - 2dp, trackX1 + 2dp]
                    dl.addRectFilled(trackX0 - grooveHalf, cy - grooveHalf, trackX1 + grooveHalf, cy + grooveHalf,
                            AiImGuiTheme.SURF_3_CARD_ALT, grooveHalf);
                    // Active filled segment ONLY when thumb is past trackX0 (ZERO left overflow at stop 0!)
                    if (animThinkingThumbX > trackX0 + 1.0f) {
                        float fillRight = Math.min(trackX1, animThinkingThumbX);
                        dl.addRectFilled(trackX0 - grooveHalf, cy - grooveHalf, fillRight, cy + grooveHalf,
                                sliderAccent, grooveHalf);
                    }

                    // Precision stop dots & centered clickable labels
                    float lblY = cy + 12.0f * s;
                    for (int i = 0; i < stopCount; i++) {
                        float dx = trackX0 + (i / (float) (stopCount - 1)) * usable;
                        boolean allowed = st.isThinkingLevelAllowedForUser(sup.get(i));
                        int dotCol = i < curIdx ? 0xFFFFFFFF
                                : (i == curIdx ? sliderAccent : (allowed ? AiImGuiTheme.TEXT_MUTED : AiImGuiTheme.TEXT_PLACEHOLDER));
                        dl.addCircleFilled(dx, cy, 2.3f * s, dotCol, 12);

                        String lbl = HarnessHudState.thinkingLabelCn(sup.get(i));
                        ImVec2 ls = ImGui.calcTextSize(lbl);
                        float lx = AiImGuiTheme.clamp(dx - ls.x * 0.5f, px + padX, px + pw - padX - ls.x);
                        dl.addText(lx, lblY, i == curIdx ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_MUTED, lbl);
                    }

                    // Precision Apple/Codex thumb: soft layered shadow + crisp white core + 1.5dp accent ring
                    float effR = knobR * animThinkingKnobScale;
                    dl.addCircleFilled(animThinkingThumbX, cy + 1.4f * s, effR + 2.2f * s, 0x44000000, 24);
                    dl.addCircleFilled(animThinkingThumbX, cy, effR, 0xFFFFFFFF, 24);
                    dl.addCircle(animThinkingThumbX, cy, effR, sliderAccent, 24, Math.max(1.3f, 1.5f * s));

                    // Row 3: Compact 1-line description strictly aligned to padX
                    String sub = switch (st.getSelectedThinking()) {
                        case "low" -> net.liuhui.ai.hud.HudI18n.t("Fast response · everyday Q&A and lookups");
                        case "medium" -> net.liuhui.ai.hud.HudI18n.t("Balanced reasoning · analysis & structured answers");
                        case "high" -> net.liuhui.ai.hud.HudI18n.t("Deep reasoning · planning and diagnostics");
                        default -> net.liuhui.ai.hud.HudI18n.t("Maximum reasoning · complex root-cause analysis");
                    };
                    dl.addText(px + padX, fy + footerH - 22.0f * s, AiImGuiTheme.TEXT_MUTED, sub);
                    AiImGuiRuntime.get().popFontSafe();
                }
            } else {
                AiImGuiRuntime.get().pushCaptionFont();
                String cntStr = net.liuhui.ai.hud.HudI18n.t("Connected ") + st.getAvailableModels().size() + net.liuhui.ai.hud.HudI18n.t(" models");
                ImVec2 cs = ImGui.calcTextSize(cntStr);
                dl.addText(px + padX, fy + (footerH - cs.y) * 0.5f, AiImGuiTheme.TEXT_MUTED, cntStr);
                AiImGuiRuntime.get().popFontSafe();
            }
        }
        ImGui.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    private static void renderModelTierSection(
            HarnessHudState st, String header, List<HarnessHudState.AvailableModelItem> list,
            Map<String, Integer> normLabelCounts, float rowW, float s
    ) {
        if (list == null || list.isEmpty()) return;
        ImDrawList dl = ImGui.getWindowDrawList();
        if (header != null) {
            AiImGuiRuntime.get().pushCaptionFont();
            ImVec2 hp = ImGui.getCursorScreenPos();
            dl.addText(hp.x + 8.0f * s, hp.y + 4.0f * s, AiImGuiTheme.TEXT_MUTED, header);
            ImGui.dummy(rowW, 20.0f * s);
            AiImGuiRuntime.get().popFontSafe();
        }
        float rowH = Math.round(34.0f * s);
        for (HarnessHudState.AvailableModelItem m : list) {
            boolean uncfg = "UNCONFIGURED".equals(m.healthStatus());
            boolean sel = m.id().equalsIgnoreCase(st.getSelectedModel());
            ImGui.pushID("m_" + m.id());
            ImVec2 rp = ImGui.getCursorScreenPos();
            boolean clicked = !uncfg && ImGui.invisibleButton("##mrow", rowW, rowH);
            boolean hov = !uncfg && ImGui.isItemHovered();
            if (uncfg) {
                ImGui.invisibleButton("##mrow_dis", rowW, rowH);
            }

            if (sel) {
                dl.addRectFilled(rp.x, rp.y, rp.x + rowW, rp.y + rowH,
                        AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_CODEX_BLUE, 30), 8.0f * s);
                dl.addRect(rp.x, rp.y, rp.x + rowW, rp.y + rowH,
                        AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_CODEX_BLUE, 68), 8.0f * s, 0, 1.0f);
            } else if (hov) {
                dl.addRectFilled(rp.x, rp.y, rp.x + rowW, rp.y + rowH, AiImGuiTheme.SURF_HOVER_PILL, 8.0f * s);
            }

            float cy = rp.y + rowH * 0.5f;
            float icx = rp.x + 17.0f * s;
            AiImGuiTheme.drawIconModelBrand(dl, icx, cy, 7.2f * s, m.id(), m.providerGroup());
            if ("COOLDOWN".equals(m.healthStatus()) || "ERROR".equals(m.healthStatus()) || uncfg) {
                int dotCol = "COOLDOWN".equals(m.healthStatus()) ? AiImGuiTheme.STATE_WARN
                        : (uncfg ? AiImGuiTheme.TEXT_PLACEHOLDER : AiImGuiTheme.STATE_ERR);
                dl.addCircleFilled(icx + 5.8f * s, cy + 5.8f * s, 3.8f * s, AiImGuiTheme.SURF_POPOVER, 10);
                dl.addCircleFilled(icx + 5.8f * s, cy + 5.8f * s, 2.6f * s, dotCol, 10);
            }

            // Right: ONLY crisp checkmark for selected row (ZERO misleading fake '>' chevrons!)
            float rightAnchorX = rp.x + rowW - 14.0f * s;
            if (sel) {
                AiImGuiTheme.drawIconCheck(dl, rightAnchorX, cy, 5.2f * s, AiImGuiTheme.ACCENT_CODEX_BLUE, Math.max(1.4f, 1.7f * s));
            }

            float cursorRight = rightAnchorX - (sel ? 16.0f * s : 4.0f * s);
            String badgeTxt = switch (m.tierGroup()) {
                case "AUTO" -> net.liuhui.ai.hud.HudI18n.t("Auto");
                case "FEATURED" -> net.liuhui.ai.hud.HudI18n.t("Primary");
                case "ENGINEERING" -> net.liuhui.ai.hud.HudI18n.t("Reasoning");
                default -> "";
            };
            if (!badgeTxt.isEmpty()) {
                AiImGuiRuntime.get().pushCaptionFont();
                ImVec2 bsz = ImGui.calcTextSize(badgeTxt);
                float bw = bsz.x + 12.0f * s;
                float bh = Math.max(17.0f * s, bsz.y + 4.0f * s);
                float bx = cursorRight - bw;
                float by = cy - bh * 0.5f;
                int bCol = "AUTO".equals(m.tierGroup()) ? AiImGuiTheme.ACCENT_CHAT
                        : ("ENGINEERING".equals(m.tierGroup()) ? AiImGuiTheme.ACCENT_AGENT : AiImGuiTheme.ACCENT_HARNESS);
                dl.addRectFilled(bx, by, bx + bw, by + bh, AiImGuiTheme.withAlpha(bCol, 28), bh * 0.5f);
                dl.addText(bx + 6.0f * s, by + (bh - bsz.y) * 0.5f, bCol, badgeTxt);
                AiImGuiRuntime.get().popFontSafe();
                cursorRight = bx - 8.0f * s;
            }

            // Honest capability/health tag: only show "" when genuinely multi-stop reasoning, otherwise ""
            boolean multiThink = m.supportedThinking() != null && m.supportedThinking().size() > 1;
            String meta = switch (m.healthStatus()) {
                case "COOLDOWN" -> net.liuhui.ai.hud.HudI18n.t("Cooldown") + m.cooldownSec() + "s";
                case "UNCONFIGURED" -> net.liuhui.ai.hud.HudI18n.t("Unconfigured");
                case "ERROR" -> net.liuhui.ai.hud.HudI18n.t("Error");
                default -> multiThink ? net.liuhui.ai.hud.HudI18n.t("Adjustable") : net.liuhui.ai.hud.HudI18n.t("Direct");
            };
            AiImGuiRuntime.get().pushCaptionFont();
            ImVec2 metaSz = ImGui.calcTextSize(meta);
            float metaX = cursorRight - metaSz.x;
            int metaCol = "COOLDOWN".equals(m.healthStatus()) ? AiImGuiTheme.STATE_WARN
                    : ("ERROR".equals(m.healthStatus()) ? AiImGuiTheme.STATE_ERR
                    : (multiThink ? AiImGuiTheme.TEXT_SECONDARY : AiImGuiTheme.TEXT_PLACEHOLDER));
            if (metaX > rp.x + 110.0f * s) {
                dl.addText(metaX, cy - metaSz.y * 0.5f, metaCol, meta);
                cursorRight = metaX - 8.0f * s;
            }
            AiImGuiRuntime.get().popFontSafe();

            float labelX = rp.x + 34.0f * s;
            float maxLabelW = Math.max(40.0f, cursorRight - labelX);
            String labelTxt = displayText(m.label());
            boolean dup = normLabelCounts.getOrDefault(normalizeModelLabelKey(m.label()), 0) > 1;
            String provTag = (dup && !m.providerGroup().isEmpty()) ? (" (" + m.providerGroup() + ")") : "";

            if (sel) AiImGuiRuntime.get().pushBoldFont();
            float provW = 0.0f;
            if (!provTag.isEmpty()) {
                AiImGuiRuntime.get().pushCaptionFont();
                provW = ImGui.calcTextSize(provTag).x;
                AiImGuiRuntime.get().popFontSafe();
            }
            String clippedLbl = clipTextToWidth(labelTxt, Math.max(30.0f, maxLabelW - provW));
            ImVec2 lblSz = ImGui.calcTextSize(clippedLbl);
            int lblCol = uncfg ? AiImGuiTheme.TEXT_PLACEHOLDER
                    : (sel ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_LIST);
            dl.addText(labelX, cy - lblSz.y * 0.5f, lblCol, clippedLbl);
            if (sel) AiImGuiRuntime.get().popFontSafe();

            if (!provTag.isEmpty() && labelX + lblSz.x + provW <= cursorRight + 2.0f) {
                AiImGuiRuntime.get().pushCaptionFont();
                ImVec2 psz = ImGui.calcTextSize(provTag);
                dl.addText(labelX + lblSz.x, cy - psz.y * 0.5f, AiImGuiTheme.TEXT_MUTED, provTag);
                AiImGuiRuntime.get().popFontSafe();
            }

            if (clicked) {
                st.selectModelLocally(m.id());
                if (HarnessNetworking.sendSetModelThinking(m.id(), st.getSelectedThinking())) {
                    st.getThinkingSliderSync().recordExternalSend(m.id(), st.getSelectedThinking(), System.currentTimeMillis());
                }
                // Keep unified panel open when user can adjust thinking so they can immediately drag the slider below!
                if (!st.canAdjustThinking() || !multiThink) {
                    activeImGuiPopup = "";
                }
            }
            if ((hov || (uncfg && ImGui.isItemHovered())) && !m.desc().isEmpty()) {
                setTooltipSafe(displayText(m.desc() + (m.latencyMs() > 0 ? "  (" + m.latencyMs() + "ms)" : "")));
            }
            ImGui.dummy(0, 2.0f * s);
            ImGui.popID();
        }
        ImGui.dummy(0, 6.0f * s);
    }

    private static String normalizeModelLabelKey(String label) {
        if (label == null) return "";
        return label.toLowerCase(Locale.ROOT).replaceAll("[\\s\\-_]+", "");
    }

    private static String activeModelProviderGroup(HarnessHudState st) {
        String sel = st.getSelectedModel();
        for (HarnessHudState.AvailableModelItem m : st.getAvailableModels()) {
            if (m.id().equalsIgnoreCase(sel)) return m.providerGroup();
        }
        return "";
    }

    private static String resolveProfilePlayerName(HarnessHudState st) {
        if (st != null && st.getOverview() != null && !st.getOverview().playerName().isBlank()) {
            return st.getOverview().playerName();
        }
        return resolveLocalPlayerName();
    }

    private static int resolveGroupBadgeColor(String rawGroup) {
        String g = rawGroup == null ? "" : rawGroup.trim().toLowerCase(Locale.ROOT);
        if (g.equals("owner") || g.equals(net.liuhui.ai.hud.HudI18n.t("Owner"))) return AiImGuiTheme.ACCENT_GOLD_GATE;
        if (g.equals("admin") || g.equals("op") || g.equals("administrator")) return AiImGuiTheme.ACCENT_AGENT;
        if (g.contains("senior") || g.contains("gaojian")) return AiImGuiTheme.ACCENT_HARNESS;
        if (g.contains("builder") || g.contains("jianzhu")) return AiImGuiTheme.STATE_EMERALD;
        return AiImGuiTheme.TEXT_SECONDARY;
    }

    private static void renderProfilePopover(
            HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        float[] r = computeProfileRect(fbW, fbH, s);
        float px = r[0], py = r[1] + popSlideY, pw = r[2], ph = r[3];
        float rounding = 14.0f * s;
        HarnessHudState.OverviewData ov = st.getOverview() != null ? st.getOverview() : HarnessHudState.OverviewData.EMPTY;

        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, rounding);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
        if (ImGui.begin("##ProfilePop", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize
                | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse)) {
            ImDrawList dl = ImGui.getWindowDrawList();
            drawFrostedPopoverBackdrop(dl, px, py, pw, ph, rounding, fbW, fbH, popScale);
            float pad = 16.0f * s;

            // Header: Live MC Player Skin Head (no circle ring) + green dot + Player IGN + LuckPerms Group Badge
            float avSz = Math.round(40.0f * s);
            float avX = px + pad;
            float avY = py + pad;
            drawPlayerSkinHead(dl, avX, avY, avSz, s, false);
            dl.addCircleFilled(avX + avSz - 2.0f * s, avY + avSz - 2.0f * s, 5.2f * s, AiImGuiTheme.SURF_POPOVER, 12);
            dl.addCircleFilled(avX + avSz - 2.0f * s, avY + avSz - 2.0f * s, 3.6f * s,
                    st.isConnected() ? AiImGuiTheme.STATE_OK : AiImGuiTheme.ACCENT_GOLD_GATE, 12);

            float infoX = avX + avSz + 12.0f * s;
            float infoMaxW = pw - (infoX - px) - pad;
            AiImGuiRuntime.get().pushBoldFont();
            String pName = displayText(resolveProfilePlayerName(st));
            dl.addText(infoX, avY + 1.0f * s, AiImGuiTheme.TEXT_PRIMARY, clipTextToWidth(pName, infoMaxW));
            AiImGuiRuntime.get().popFontSafe();

            String grpDisp = !ov.lpGroupDisplay().isBlank() ? ov.lpGroupDisplay()
                    : (!st.getRoleBadge().isBlank() ? net.liuhui.ai.hud.HudI18n.localizeRoleBadge(st.getRoleBadge()) : net.liuhui.ai.hud.HudI18n.t("Player"));
            String grpRaw = ov.lpGroupName();
            String grpLabel = (!grpRaw.isBlank() && !grpRaw.equalsIgnoreCase(grpDisp))
                    ? (grpDisp + " · " + grpRaw) : grpDisp;
            int grpCol = resolveGroupBadgeColor(!grpRaw.isBlank() ? grpRaw : grpDisp);
            AiImGuiRuntime.get().pushCaptionFont();
            String clippedGrp = clipTextToWidth(displayText(grpLabel), infoMaxW - 14.0f * s);
            ImVec2 gsz = ImGui.calcTextSize(clippedGrp);
            float gbw = gsz.x + 12.0f * s;
            float gbh = Math.max(18.0f * s, gsz.y + 4.0f * s);
            float gby = avY + 22.0f * s;
            dl.addRectFilled(infoX, gby, infoX + gbw, gby + gbh, AiImGuiTheme.withAlpha(grpCol, 34), gbh * 0.5f);
            dl.addRect(infoX, gby, infoX + gbw, gby + gbh, AiImGuiTheme.withAlpha(grpCol, 100), gbh * 0.5f, 0, 1.0f);
            dl.addText(infoX + 6.0f * s, gby + (gbh - gsz.y) * 0.5f, grpCol, clippedGrp);

            // Divider
            float divY = avY + avSz + 14.0f * s;
            dl.addLine(px + pad, divY, px + pw - pad, divY, AiImGuiTheme.PANE_BORDER, 1.0f);

            // 2 Metric Cards: Vault Cash Balance | Current World
            float cardY = divY + 12.0f * s;
            float gap = 10.0f * s;
            float cardW = (pw - pad * 2.0f - gap) * 0.5f;
            float cardH = Math.round(54.0f * s);

            // Left Card: Cash
            dl.addRectFilled(px + pad, cardY, px + pad + cardW, cardY + cardH, AiImGuiTheme.SURF_3_CARD, 10.0f * s);
            dl.addRect(px + pad, cardY, px + pad + cardW, cardY + cardH, AiImGuiTheme.CARD_BORDER, 10.0f * s, 0, 1.0f);
            dl.addText(px + pad + 10.0f * s, cardY + 8.0f * s, AiImGuiTheme.TEXT_MUTED, net.liuhui.ai.hud.HudI18n.t("Balance"));
            String balTxt = ov.balanceText().isBlank() ? "—" : ov.balanceText();
            AiImGuiRuntime.get().popFontSafe();
            AiImGuiRuntime.get().pushBoldFont();
            dl.addText(px + pad + 10.0f * s, cardY + 26.0f * s,
                    ov.balanceText().isBlank() ? AiImGuiTheme.TEXT_MUTED : AiImGuiTheme.STATE_EMERALD,
                    clipTextToWidth(balTxt, cardW - 20.0f * s));
            AiImGuiRuntime.get().popFontSafe();

            // Right Card: World
            float rCardX = px + pad + cardW + gap;
            dl.addRectFilled(rCardX, cardY, rCardX + cardW, cardY + cardH, AiImGuiTheme.SURF_3_CARD, 10.0f * s);
            dl.addRect(rCardX, cardY, rCardX + cardW, cardY + cardH, AiImGuiTheme.CARD_BORDER, 10.0f * s, 0, 1.0f);
            AiImGuiRuntime.get().pushCaptionFont();
            dl.addText(rCardX + 10.0f * s, cardY + 8.0f * s, AiImGuiTheme.TEXT_MUTED, net.liuhui.ai.hud.HudI18n.t("World"));
            AiImGuiRuntime.get().popFontSafe();
            AiImGuiRuntime.get().pushBoldFont();
            String worldTxt = displayText(net.liuhui.ai.hud.HudI18n.localizeWorldName(ov.world()));
            dl.addText(rCardX + 10.0f * s, cardY + 26.0f * s, AiImGuiTheme.TEXT_PRIMARY,
                    clipTextToWidth(worldTxt, cardW - 20.0f * s));
            AiImGuiRuntime.get().popFontSafe();

            // Meta line + Refresh button
            AiImGuiRuntime.get().pushCaptionFont();
            float metaY = cardY + cardH + 10.0f * s;
            String tierMeta = net.liuhui.ai.hud.HudI18n.t("Role: ") + displayText(net.liuhui.ai.hud.HudI18n.localizeRoleBadge(st.getRoleBadge()))
                    + (st.canAdjustThinking() ? (net.liuhui.ai.hud.HudI18n.t(" · Max Thinking ") + HarnessHudState.thinkingLabelCn(st.getUserMaxThinking())) : "");
            dl.addText(px + pad, metaY, AiImGuiTheme.TEXT_MUTED, clipTextToWidth(tierMeta, pw - pad * 2.0f));

            float btnH = Math.round(28.0f * s);
            float btnY = py + ph - pad - btnH;
            ImGui.setCursorScreenPos(px + pad, btnY);
            boolean refClick = ImGui.invisibleButton("##prof_refresh", pw - pad * 2.0f, btnH);
            boolean refHov = ImGui.isItemHovered();
            dl.addRectFilled(px + pad, btnY, px + pw - pad, btnY + btnH,
                    refHov ? AiImGuiTheme.SURF_HOVER_PILL : AiImGuiTheme.SURF_3_CARD, 8.0f * s);
            dl.addRect(px + pad, btnY, px + pw - pad, btnY + btnH, AiImGuiTheme.CARD_BORDER, 8.0f * s, 0, 1.0f);
            String refLbl = net.liuhui.ai.hud.HudI18n.t("Refresh Profile");
            ImVec2 rls = ImGui.calcTextSize(refLbl);
            dl.addText(px + (pw - rls.x) * 0.5f, btnY + (btnH - rls.y) * 0.5f,
                    refHov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_SECONDARY, refLbl);
            AiImGuiRuntime.get().popFontSafe();
            if (refClick) {
                HarnessNetworking.sendRefreshOverview();
            }
        }
        ImGui.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    private static void renderPlusMenuPopover(
            HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        boolean isHarness = st.getUiMode() == HarnessHudState.UiMode.HARNESS;
        float pw = Math.round(212.0f * s);
        float ph = Math.round((isHarness ? 210.0f : 112.0f) * s);
        float px = AiImGuiTheme.clamp(plusAnchor[0], 12.0f, fbW - pw - 12.0f);
        float py = AiImGuiTheme.clamp(plusAnchor[1] - ph - 8.0f * s, 12.0f, fbH - ph - 12.0f) + popSlideY;
        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 16.0f * s);
        if (ImGui.begin("##PlusMenu", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            drawFrostedPopoverBackdrop(ImGui.getWindowDrawList(), px, py, pw, ph, 16.0f * s, fbW, fbH, popScale);
            if (isHarness) {
                AiImGuiRuntime.get().pushCaptionFont();
                textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Attach Spatial Context"));
                AiImGuiRuntime.get().popFontSafe();
                String[] chipIds = {
                        HarnessHudState.CHIP_FAWE_SELECTION, HarnessHudState.CHIP_CURRENT_CHUNK,
                        HarnessHudState.CHIP_LOOKING_AT, HarnessHudState.CHIP_RECENT_ERRORS
                };
                for (String cid : chipIds) {
                    boolean on = st.isContextChipAttached(cid);
                    if (ImGui.menuItem((on ? "✓ " : "  ") + "@" + chipLabel(cid))) {
                        st.toggleContextChip(cid);
                    }
                }
                ImGui.separator();
            }
            if (ImGui.menuItem(net.liuhui.ai.hud.HudI18n.t("New Chat"))) {
                HarnessNetworking.sendNewChat(st.getActivePersonaId(), st.getUiMode());
                activeImGuiPopup = "";
                focusComposerNextFrame = true;
            }
            if (ImGui.menuItem(net.liuhui.ai.hud.HudI18n.t("Refresh Server Status"))) {
                HarnessNetworking.sendRefreshOverview();
                activeImGuiPopup = "";
            }
        }
        ImGui.end();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    private static void renderSettingsPopover(
            HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        float pw = Math.round(320.0f * s);
        float ph = Math.round(410.0f * s);
        float px = AiImGuiTheme.clamp(settingsAnchor[0], 12.0f, fbW - pw - 12.0f);
        float py = AiImGuiTheme.clamp(settingsAnchor[1] - ph, 12.0f, fbH - ph - 12.0f) + popSlideY;
        if (!customAvatarBufSynced) {
            customAvatarPathBuf.set(st.getCustomAgentAvatarPath());
            customAvatarBufSynced = true;
        }
        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 16.0f * s);
        if (ImGui.begin("##SettingsPop", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove)) {
            drawFrostedPopoverBackdrop(ImGui.getWindowDrawList(), px, py, pw, ph, 16.0f * s, fbW, fbH, popScale);
            AiImGuiRuntime.get().pushBoldFont();
            ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.t("Display & Preferences"));
            AiImGuiRuntime.get().popFontSafe();
            ImGui.dummy(0, 4.0f * s);

            if (Math.abs(sliderScaleTmp[0] - st.getUiScale()) > 0.005f && !ImGui.isAnyItemActive()) {
                sliderScaleTmp[0] = st.getUiScale();
            }
            ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.t("UI Scale: ") + Math.round(sliderScaleTmp[0] * 100.0f) + "%");
            ImGui.sameLine(pw - 76.0f * s);
            if (ImGui.button(" - ")) {
                st.stepUiScale(-1);
                sliderScaleTmp[0] = st.getUiScale();
                LiuhuiAiHudClient.savePreferences();
            }
            ImGui.sameLine(0, 4.0f * s);
            if (ImGui.button(" + ")) {
                st.stepUiScale(1);
                sliderScaleTmp[0] = st.getUiScale();
                LiuhuiAiHudClient.savePreferences();
            }
            ImGui.setNextItemWidth(-1.0f);
            ImGui.sliderFloat("##ui_scale_slider", sliderScaleTmp, 0.75f, 1.80f, "%.2fx");
            if (ImGui.isItemDeactivatedAfterEdit()) {
                st.setUiScale(sliderScaleTmp[0]);
                sliderScaleTmp[0] = st.getUiScale();
                LiuhuiAiHudClient.savePreferences();
            }
            ImGui.dummy(0, 6.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Sound Effects: ")
                    + (st.isSoundEnabled() ? net.liuhui.ai.hud.HudI18n.t("On") : net.liuhui.ai.hud.HudI18n.t("Off")), -1.0f, 0.0f)) {
                st.toggleSoundEnabled();
                LiuhuiAiHudClient.savePreferences();
            }
            ImGui.beginDisabled(!st.supportsV12());
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("429 Auto-Fallback: ")
                    + (st.supportsV12()
                    ? (st.isAutoFallback() ? net.liuhui.ai.hud.HudI18n.t("On") : net.liuhui.ai.hud.HudI18n.t("Off"))
                    : st.getUnsupportedReasonLabel(2)), -1.0f, 0.0f)) {
                boolean next = !st.isAutoFallback();
                if (HarnessNetworking.sendSetAutoFallback(next)) {
                    st.setAutoFallback(next);
                    LiuhuiAiHudClient.savePreferences();
                }
            }
            ImGui.endDisabled();
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("UI Engine: ")
                    + (st.isUseImGui() ? net.liuhui.ai.hud.HudI18n.t("ImGui Desktop Studio")
                    : net.liuhui.ai.hud.HudI18n.t("Classic Fallback")), -1.0f, 0.0f)) {
                st.setUseImGui(!st.isUseImGui());
                LiuhuiAiHudClient.savePreferences();
                activeImGuiPopup = "";
            }
            // 1-click 10-Language switcher (Auto + 10 bundled languages) persisted in HudPreferencesStore!
            ImGui.dummy(0, 4.0f * s);
            ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.tr("settings.language"));
            ImGui.dummy(0, 2.0f * s);
            net.liuhui.ai.hud.HudI18n.LangMode curLang = net.liuhui.ai.hud.HudI18n.getMode();
            net.liuhui.ai.hud.HudI18n.LangMode[] allLangs = net.liuhui.ai.hud.HudI18n.LangMode.values();
            for (int li = 0; li < allLangs.length; li++) {
                net.liuhui.ai.hud.HudI18n.LangMode lm = allLangs[li];
                boolean activeL = (curLang == lm);
                if (activeL) {
                    ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.ACCENT_CHAT);
                    ImGui.pushStyleColor(ImGuiCol.ButtonHovered, AiImGuiTheme.ACCENT_CHAT);
                }
                if (ImGui.button(net.liuhui.ai.hud.HudI18n.langToggleLabel(lm) + "##lang_" + lm.wire())) {
                    net.liuhui.ai.hud.HudI18n.setMode(lm);
                    LiuhuiAiHudClient.savePreferences();
                    HarnessNetworking.sendHello();
                }
                if (activeL) {
                    ImGui.popStyleColor(2);
                }
                if ((li + 1) % 4 != 0 && li + 1 < allLangs.length) {
                    ImGui.sameLine(0, 4.0f * s);
                }
            }
            ImGui.dummy(0, 6.0f * s);
            AiImGuiRuntime.get().pushCaptionFont();
            textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Custom Agent Avatar (.png/.jpg <=2MB):"));
            AiImGuiRuntime.get().popFontSafe();
            ImGui.setNextItemWidth(-1.0f);
            ImGui.inputText("##custom_agent_avatar", customAvatarPathBuf);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Apply Avatar"))) {
                String p = customAvatarPathBuf.get().trim();
                var res = net.liuhui.ai.hud.CustomAvatarLoader.loadLocalAvatar(p);
                if (res.ok()) {
                    st.setCustomAgentAvatarPath(p);
                    AiImGuiRuntime.get().uploadDecodedCustomAvatar(p, res);
                    LiuhuiAiHudClient.savePreferences();
                    st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("✓ Updated custom Agent avatar"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                } else {
                    st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("✖ Avatar load failed: ") + res.errorMessage(), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                }
            }
            ImGui.sameLine(0, 6.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Reset Avatar"))) {
                customAvatarPathBuf.set("");
                st.setCustomAgentAvatarPath("");
                AiImGuiRuntime.get().resetCustomAgentAvatar();
                LiuhuiAiHudClient.savePreferences();
                st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("✓ Restored default Agent avatar"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            }
            ImGui.dummy(0, 4.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Reset Scale"))) {
                st.setUiScale(HudPreferencesStore.DEFAULT_UI_SCALE);
                LiuhuiAiHudClient.savePreferences();
            }
            ImGui.sameLine(0, 8.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Close"))) {
                customAvatarBufSynced = false;
                activeImGuiPopup = "";
            }
        }
        ImGui.end();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    private static void renderCreateBotModal(
            HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        float pw = Math.round(350.0f * s);
        float ph = Math.round(220.0f * s);
        float px = (fbW - pw) * 0.5f;
        float py = (fbH - ph) * 0.5f + popSlideY;
        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 16.0f * s);
        if (ImGui.begin("##CreateBot", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize)) {
            drawFrostedPopoverBackdrop(ImGui.getWindowDrawList(), px, py, pw, ph, 16.0f * s, fbW, fbH, popScale);
            AiImGuiRuntime.get().pushBoldFont();
            ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.t("New Custom Persona"));
            AiImGuiRuntime.get().popFontSafe();
            textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Name (<=16 chars)"));
            ImGui.setNextItemWidth(-1.0f);
            ImGui.inputText("##bot_name", botNameBuf);
            textDisabledSafe(net.liuhui.ai.hud.HudI18n.t("Style Prompt (4..400 chars)"));
            ImGui.inputTextMultiline("##bot_style", botStyleBuf, -1.0f, 68.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Create"))) {
                String n = botNameBuf.get().trim();
                String desc = botStyleBuf.get().trim();
                if (!n.isEmpty() && desc.length() >= 4) {
                    HarnessNetworking.sendCreateBot(n, desc);
                    activeImGuiPopup = "";
                } else {
                    st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Name required and style must be >= 4 chars"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                }
            }
            ImGui.sameLine(0, 8.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Cancel"))) activeImGuiPopup = "";
        }
        ImGui.end();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    private static void renderRenameModal(
            HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        if (renamingSessionId.isEmpty()) {
            activeImGuiPopup = "";
            return;
        }
        float pw = Math.round(310.0f * s);
        float ph = Math.round(126.0f * s);
        float px = (fbW - pw) * 0.5f;
        float py = (fbH - ph) * 0.5f + popSlideY;
        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 16.0f * s);
        if (ImGui.begin("##RenameModal", ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize)) {
            drawFrostedPopoverBackdrop(ImGui.getWindowDrawList(), px, py, pw, ph, 16.0f * s, fbW, fbH, popScale);
            AiImGuiRuntime.get().pushBoldFont();
            ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.t("Rename Session"));
            AiImGuiRuntime.get().popFontSafe();
            if (openRenamePopupNextFrame) {
                ImGui.setKeyboardFocusHere();
                openRenamePopupNextFrame = false;
            }
            ImGui.setNextItemWidth(-1.0f);
            boolean enter = ImGui.inputText("##rename_input", renameBuf, ImGuiInputTextFlags.EnterReturnsTrue);
            if (enter || ImGui.button(net.liuhui.ai.hud.HudI18n.t("Save"))) {
                String next = renameBuf.get().trim();
                if (!next.isEmpty()) {
                    HarnessNetworking.sendRenameSession(renamingSessionId, next);
                    activeImGuiPopup = "";
                    renamingSessionId = "";
                }
            }
            ImGui.sameLine(0, 8.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Cancel"))) {
                activeImGuiPopup = "";
                renamingSessionId = "";
            }
        }
        ImGui.end();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);
    }

    private static void renderConfirmSessionActionModal(
            HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        if (confirmSessionId.isEmpty() || confirmSessionActionKind.isEmpty()) {
            activeImGuiPopup = "";
            return;
        }
        boolean isDelete = "DELETE".equals(confirmSessionActionKind);
        boolean canDeleteNow = !isDelete || st.getSessionsForCurrentMode().size() > 1;
        float pw = Math.round(364.0f * s);
        float ph = Math.round(164.0f * s);
        float px = (fbW - pw) * 0.5f;
        float py = (fbH - ph) * 0.5f + popSlideY;
        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 16.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 18.0f * s, 16.0f * s);
        if (ImGui.begin("##ConfirmSessionActionModal",
                ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                        | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse)) {
            drawFrostedPopoverBackdrop(ImGui.getWindowDrawList(), px, py, pw, ph, 16.0f * s, fbW, fbH, popScale);
            AiImGuiRuntime.get().pushBoldFont();
            ImGui.textUnformatted(isDelete ? net.liuhui.ai.hud.HudI18n.t("Delete this session?") : net.liuhui.ai.hud.HudI18n.t("Clear messages in this session?"));
            AiImGuiRuntime.get().popFontSafe();
            ImGui.dummy(0, 6.0f * s);

            // V5.5.1 Carbon P1-04: Measure & clip title under caption font AND wrap description safely inside modal!
            AiImGuiRuntime.get().pushCaptionFont();
            String targetLabel = confirmSessionTitle == null || confirmSessionTitle.isBlank()
                    ? net.liuhui.ai.hud.HudI18n.t("Untitled Chat") : clipTextToWidth(confirmSessionTitle, Math.min(180.0f * s, pw - 48.0f * s));
            String desc = isDelete
                    ? net.liuhui.ai.hud.HudI18n.tf("\"%s\" will be permanently deleted.", targetLabel)
                    : net.liuhui.ai.hud.HudI18n.tf("\"%s\" will be cleared (session kept).", targetLabel);
            ImGui.pushTextWrapPos(ImGui.getCursorPosX() + pw - 36.0f * s);
            textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.TEXT_SECONDARY),
                    AiImGuiTheme.greenF(AiImGuiTheme.TEXT_SECONDARY),
                    AiImGuiTheme.blueF(AiImGuiTheme.TEXT_SECONDARY),
                    1.0f, desc);
            ImGui.popTextWrapPos();
            AiImGuiRuntime.get().popFontSafe();

            ImGui.dummy(0, 14.0f * s);
            ImGui.beginDisabled(!canDeleteNow);
            ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_ERR, 215));
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_ERR, 245));
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, AiImGuiTheme.STATE_ERR);
            ImGui.pushStyleColor(ImGuiCol.Text, 0xFFFFFFFF);
            if (ImGui.button(isDelete ? net.liuhui.ai.hud.HudI18n.t("Delete") : net.liuhui.ai.hud.HudI18n.t("Clear"))) {
                if (isDelete) {
                    if (st.getSessionsForCurrentMode().size() > 1) {
                        HarnessNetworking.sendDeleteSession(confirmSessionId);
                    }
                } else {
                    HarnessNetworking.sendClearSession(confirmSessionId);
                }
                activeImGuiPopup = "";
                confirmSessionActionKind = "";
                confirmSessionId = "";
                confirmSessionTitle = "";
            }
            ImGui.popStyleColor(4);
            ImGui.endDisabled();
            ImGui.sameLine(0, 10.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Cancel"))) {
                activeImGuiPopup = "";
                confirmSessionActionKind = "";
                confirmSessionId = "";
                confirmSessionTitle = "";
            }
        }
        ImGui.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    /**
     * V5.6.0 Deliverable 3: Confirmation modal when clicking an AI-generated /command hyperlink.
     * NEVER executes on click; requires explicit user confirmation before sending EXEC_CONFIRMED_CMD.
     */
    private static void renderConfirmExecCmdModal(
            class_310 client, HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        if (confirmExecCmd == null || confirmExecCmd.isBlank()) {
            activeImGuiPopup = "";
            return;
        }
        float pw = Math.round(420.0f * s);
        float ph = Math.round(218.0f * s);
        float px = (fbW - pw) * 0.5f;
        float py = (fbH - ph) * 0.5f + popSlideY;
        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 16.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 18.0f * s, 16.0f * s);
        if (ImGui.begin("##ConfirmExecCmdModal",
                ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                        | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse)) {
            drawFrostedPopoverBackdrop(ImGui.getWindowDrawList(), px, py, pw, ph, 16.0f * s, fbW, fbH, popScale);
            AiImGuiRuntime.get().pushBoldFont();
            ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.t("Confirm Command"));
            AiImGuiRuntime.get().popFontSafe();
            ImGui.dummy(0, 6.0f * s);

            AiImGuiRuntime.get().pushCaptionFont();
            ImGui.pushTextWrapPos(ImGui.getCursorPosX() + pw - 36.0f * s);
            textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.ACCENT_GOLD_GATE),
                    AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_GOLD_GATE),
                    AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_GOLD_GATE),
                    1.0f, net.liuhui.ai.hud.HudI18n.t("Confirm running this AI-suggested command? Inspect carefully:"));
            ImGui.popTextWrapPos();
            AiImGuiRuntime.get().popFontSafe();

            ImGui.dummy(0, 8.0f * s);
            ImGui.pushStyleColor(ImGuiCol.ChildBg, AiImGuiTheme.SURF_CODE_BG);
            ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 8.0f * s);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10.0f * s, 8.0f * s);
            ImGui.beginChild("##ConfirmCmdPreview", pw - 36.0f * s, 44.0f * s,
                    ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.HorizontalScrollbar);
            textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.ACCENT_HARNESS),
                    AiImGuiTheme.greenF(AiImGuiTheme.ACCENT_HARNESS),
                    AiImGuiTheme.blueF(AiImGuiTheme.ACCENT_HARNESS),
                    1.0f, displayText(confirmExecCmd));
            ImGui.endChild();
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(1);

            ImGui.dummy(0, 12.0f * s);
            ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_EMERALD, 210));
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_EMERALD, 245));
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, AiImGuiTheme.STATE_EMERALD);
            ImGui.pushStyleColor(ImGuiCol.Text, 0xFF0A0F14);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Confirm & Run"))) {
                if (HarnessNetworking.sendExecConfirmedCmd(confirmExecCmd)) {
                    st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Submitted confirmed command: ") + confirmExecCmd, HarnessHudState.STATUS_NOTICE_DURATION_MS);
                } else {
                    st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("✖ Failed to send confirmation: disconnected"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                }
                activeImGuiPopup = "";
                confirmExecCmd = "";
            }
            ImGui.popStyleColor(4);
            ImGui.sameLine(0, 8.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Copy Only"))) {
                copyToClipboard(client, confirmExecCmd);
                st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Copied command: ") + confirmExecCmd, HarnessHudState.STATUS_NOTICE_DURATION_MS);
                activeImGuiPopup = "";
                confirmExecCmd = "";
            }
            ImGui.sameLine(0, 8.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Cancel"))) {
                activeImGuiPopup = "";
                confirmExecCmd = "";
            }
        }
        ImGui.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    /**
     * V5.6.0 Gate A: First-use Privacy Consent Modal (BYOK third-party LLM, local SQLite, /agent forget right).
     */
    private static void renderPrivacyConsentModal(
            HarnessHudState st, float fbW, float fbH, float s, float popSlideY, float popScale
    ) {
        float pw = Math.round(456.0f * s);
        float ph = Math.round(272.0f * s);
        float px = (fbW - pw) * 0.5f;
        float py = (fbH - ph) * 0.5f + popSlideY;
        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 16.0f * s);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 18.0f * s, 16.0f * s);
        if (ImGui.begin("##PrivacyConsentModal",
                ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                        | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse)) {
            drawFrostedPopoverBackdrop(ImGui.getWindowDrawList(), px, py, pw, ph, 16.0f * s, fbW, fbH, popScale);
            AiImGuiRuntime.get().pushBoldFont();
            ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.t("First-Use Privacy & Data Notice"));
            AiImGuiRuntime.get().popFontSafe();
            ImGui.dummy(0, 6.0f * s);

            AiImGuiRuntime.get().pushCaptionFont();
            ImGui.pushTextWrapPos(ImGui.getCursorPosX() + pw - 36.0f * s);
            textColoredSafe(
                    AiImGuiTheme.redF(AiImGuiTheme.TEXT_SECONDARY),
                    AiImGuiTheme.greenF(AiImGuiTheme.TEXT_SECONDARY),
                    AiImGuiTheme.blueF(AiImGuiTheme.TEXT_SECONDARY),
                    1.0f,
                    net.liuhui.ai.hud.HudI18n.t("1. BYOK AI Provider: Prompts are sent to the server's configured AI API. Never share passwords or secrets.\n\n")
                            + net.liuhui.ai.hud.HudI18n.t("2. Local SQLite Storage: Chat history, preferences, and reminders are stored locally on this server.\n\n")
                            + net.liuhui.ai.hud.HudI18n.t("3. Data Control: Run /agent forget or /ai privacy delete anytime to erase your data, or /ai privacy export to export it."));
            ImGui.popTextWrapPos();
            AiImGuiRuntime.get().popFontSafe();

            ImGui.dummy(0, 14.0f * s);
            ImGui.pushStyleColor(ImGuiCol.Button, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_EMERALD, 215));
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, AiImGuiTheme.withAlpha(AiImGuiTheme.STATE_EMERALD, 245));
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, AiImGuiTheme.STATE_EMERALD);
            ImGui.pushStyleColor(ImGuiCol.Text, 0xFF0A0F14);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Agree & Continue"))) {
                if (HarnessNetworking.sendAcceptPrivacyConsent(st.getPrivacyConsentVersion())) {
                    st.clearPrivacyConsentRequired();
                    st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("✓ Privacy notice accepted — ready to chat"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                }
                activeImGuiPopup = "";
            }
            ImGui.popStyleColor(4);
            ImGui.sameLine(0, 10.0f * s);
            if (ImGui.button(net.liuhui.ai.hud.HudI18n.t("Decline"))) {
                activeImGuiPopup = "";
            }
        }
        ImGui.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    // =========================================================================
    // 9. Ctrl+K Universal Spotlight Search Palette (Raycast × Antigravity Frosted)
    // =========================================================================

    private static void renderCommandPalette(HarnessHudState st, float fbW, float fbH, float s) {
        float pw = Math.min(560.0f * s, fbW - 36.0f * s);
        float ph = Math.min(448.0f * s, fbH - 64.0f * s);
        float px = (fbW - pw) * 0.5f;
        float py = Math.max(36.0f * s, (fbH - ph) * 0.24f);
        float rounding = 18.0f * s;
        float headerH = Math.round(52.0f * s);
        float footerH = Math.round(32.0f * s);

        // Subtle full-screen dim scrim behind palette (click outside to dismiss!)
        ImGui.setNextWindowPos(0.0f, 0.0f);
        ImGui.setNextWindowSize(fbW, fbH);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x5205080F);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
        if (ImGui.begin("##CmdPaletteScrim",
                ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                        | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse
                        | ImGuiWindowFlags.NoBringToFrontOnFocus)) {
            if (ImGui.invisibleButton("##cmd_scrim_btn", fbW, fbH)) {
                st.setCommandPaletteOpen(false);
            }
        }
        ImGui.end();
        ImGui.popStyleVar(1);
        ImGui.popStyleColor(1);

        ImGui.setNextWindowPos(px, py);
        ImGui.setNextWindowSize(pw, ph);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0x00000000);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, rounding);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0f, 0.0f);
        if (ImGui.begin("##CommandPalette",
                ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                        | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse)) {
            ImDrawList dl = ImGui.getWindowDrawList();
            AiImGuiTheme.drawSoftDropShadow(dl, px, py, pw, ph, rounding, 0x78000000, 4, s);
            drawFrostedPopoverBackdrop(dl, px, py, pw, ph, rounding, fbW, fbH, 1.0f);
            dl.addRect(px + 0.5f, py + 0.5f, px + pw - 0.5f, py + ph - 0.5f,
                    AiImGuiTheme.POPUP_BORDER_COL, rounding, 0, 1.0f);
            AiImGuiTheme.drawSpecularTopEdge(dl, px, py, pw, rounding, AiImGuiTheme.SPECULAR_TOP_EDGE);

            // Sleek integrated Spotlight search header
            int domAccent = domainAccent(st.getUiMode());
            AiImGuiTheme.drawIconSearch(dl, px + 24.0f * s, py + headerH * 0.5f, 6.8f * s,
                    domAccent, Math.max(1.3f, 1.5f * s));

            if (focusCmdPaletteNextFrame) {
                ImGui.setKeyboardFocusHere();
                cmdPaletteBuf.set("");
                focusCmdPaletteNextFrame = false;
            }
            float escBadgeW = 34.0f * s;
            float closeBtnSz = 24.0f * s;
            float inputX = px + 44.0f * s;
            float inputW = Math.max(80.0f, pw - 44.0f * s - escBadgeW - closeBtnSz - 28.0f * s);
            ImGui.setCursorScreenPos(inputX, py + Math.max(4.0f * s, (headerH - ImGui.getTextLineHeight()) * 0.5f - 2.0f * s));
            ImGui.pushStyleColor(ImGuiCol.FrameBg, 0x00000000);
            ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, 0x00000000);
            ImGui.pushStyleColor(ImGuiCol.FrameBgActive, 0x00000000);
            ImGui.setNextItemWidth(inputW);
            ImGui.inputTextWithHint("##cmd_search", net.liuhui.ai.hud.HudI18n.t("Search sessions, messages, models, personas, tasks, commands..."), cmdPaletteBuf);
            ImGui.popStyleColor(3);

            // Right ESC keycap badge + close icon
            float escX = px + pw - closeBtnSz - escBadgeW - 18.0f * s;
            float escY = py + (headerH - 20.0f * s) * 0.5f;
            dl.addRectFilled(escX, escY, escX + escBadgeW, escY + 20.0f * s, AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_HOVER_PILL, 150), 6.0f * s);
            dl.addRect(escX, escY, escX + escBadgeW, escY + 20.0f * s, AiImGuiTheme.PANE_BORDER, 6.0f * s, 0, 1.0f);
            AiImGuiRuntime.get().pushCaptionFont();
            ImVec2 escTs = ImGui.calcTextSize("ESC");
            dl.addText(escX + (escBadgeW - escTs.x) * 0.5f, escY + (20.0f * s - escTs.y) * 0.5f, AiImGuiTheme.TEXT_MUTED, "ESC");
            AiImGuiRuntime.get().popFontSafe();

            ImGui.setCursorScreenPos(px + pw - closeBtnSz - 12.0f * s, py + (headerH - closeBtnSz) * 0.5f);
            if (ghostIconButton("##cmd_x", closeBtnSz,
                    (cx, cy, r, col) -> AiImGuiTheme.drawIconClose(dl, cx, cy, r, col, Math.max(1.2f, 1.4f * s)))) {
                st.setCommandPaletteOpen(false);
            }

            // Hairline divider under header
            dl.addLine(px + 12.0f * s, py + headerH - 0.5f, px + pw - 12.0f * s, py + headerH - 0.5f,
                    AiImGuiTheme.PANE_BORDER, 1.0f);

            String rawQuery = cmdPaletteBuf.get().trim();
            String q = rawQuery.toLowerCase(Locale.ROOT);
            boolean staff = st.canUseHarness();
            int[] hitCount = new int[]{0};

            // Scrollable results area
            float listH = Math.max(80.0f * s, ph - headerH - footerH);
            ImGui.setCursorScreenPos(px, py + headerH);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 12.0f * s, 8.0f * s);
            ImGui.beginChild("##CmdList", pw, listH, ImGuiChildFlags.AlwaysUseWindowPadding, ImGuiWindowFlags.None);
            float rowW = Math.max(120.0f, ImGui.getContentRegionAvailX());

            // 1) Sessions across all authorized modes
            List<HarnessHudState.SessionItem> matchedSessions = new ArrayList<>();
            for (HarnessHudState.SessionItem sess : st.getSessions()) {
                HarnessHudState.UiMode sm = HarnessHudState.UiMode.fromWire(sess.mode());
                if (sm == HarnessHudState.UiMode.HARNESS && !staff) continue;
                String title = displayText(sess.title() == null || sess.title().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Untitled Chat") : sess.title());
                if (q.isEmpty() || title.toLowerCase(Locale.ROOT).contains(q)
                        || sess.id().toLowerCase(Locale.ROOT).contains(q)
                        || sess.mode().toLowerCase(Locale.ROOT).contains(q)) {
                    matchedSessions.add(sess);
                    if (q.isEmpty() && matchedSessions.size() >= 4) break;
                    if (matchedSessions.size() >= 8) break;
                }
            }
            if (!matchedSessions.isEmpty()) {
                paletteSectionHeader(q.isEmpty() ? net.liuhui.ai.hud.HudI18n.t("Recent Sessions") : net.liuhui.ai.hud.HudI18n.t("Matching Sessions"), s);
                for (HarnessHudState.SessionItem sess : matchedSessions) {
                    HarnessHudState.UiMode sm = HarnessHudState.UiMode.fromWire(sess.mode());
                    String title = displayText(sess.title() == null || sess.title().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Untitled Chat") : sess.title());
                    String sub = (sess.pinned() ? net.liuhui.ai.hud.HudI18n.t("Pinned · ") : "") + sess.turnCount() + net.liuhui.ai.hud.HudI18n.t(" turns");
                    String tag = sm == HarnessHudState.UiMode.CHAT ? "Chat"
                            : (sm == HarnessHudState.UiMode.AGENT ? "Agent" : "Harness");
                    hitCount[0]++;
                    if (paletteResultRow("ps_" + sess.id(), title, sub, tag, domainAccent(sm), rowW, s)) {
                        if (st.getUiMode() != sm) {
                            HarnessNetworking.sendSwitchMode(sm);
                        }
                        HarnessNetworking.sendSwitchSession(sess.id());
                        st.setCommandPaletteOpen(false);
                    }
                }
            }

            // 2) Full-text search across cached chat history messages (user prompts & AI answers!)
            if (!q.isEmpty()) {
                record MsgHit(String sessionId, String sessionTitle, HarnessHudState.UiMode mode, boolean isUser, String snippet, long entryId) {}
                List<MsgHit> msgHits = new ArrayList<>();
                java.util.Set<Long> seenEntryIds = new java.util.HashSet<>();
                Map<String, HarnessHudState.SessionItem> sessMap = new LinkedHashMap<>();
                for (HarnessHudState.SessionItem sess : st.getSessions()) {
                    sessMap.put(sess.id(), sess);
                }
                List<HarnessHudState.FeedEntry> activeFeed = st.getFeed();
                for (int i = activeFeed.size() - 1; i >= 0 && msgHits.size() < 8; i--) {
                    HarnessHudState.FeedEntry e = activeFeed.get(i);
                    if (!seenEntryIds.add(e.id())) continue;
                    String txt = e.text() == null ? "" : e.text();
                    if (txt.toLowerCase(Locale.ROOT).contains(q)) {
                        HarnessHudState.SessionItem si = sessMap.get(e.sessionId());
                        String stitle = si != null && si.title() != null && !si.title().isBlank() ? displayText(si.title()) : net.liuhui.ai.hud.HudI18n.t("Current Session");
                        HarnessHudState.UiMode sm = si != null ? HarnessHudState.UiMode.fromWire(si.mode()) : st.getUiMode();
                        msgHits.add(new MsgHit(e.sessionId(), stitle, sm, e.isUser(), buildSearchSnippet(txt, q), e.id()));
                    }
                }
                for (HarnessHudState.SessionItem sess : st.getSessions()) {
                    if (msgHits.size() >= 8) break;
                    HarnessHudState.UiMode sm = HarnessHudState.UiMode.fromWire(sess.mode());
                    if (sm == HarnessHudState.UiMode.HARNESS && !staff) continue;
                    List<HarnessHudState.FeedEntry> sFeed = st.getFeedForSession(sess.id());
                    for (int i = sFeed.size() - 1; i >= 0 && msgHits.size() < 8; i--) {
                        HarnessHudState.FeedEntry e = sFeed.get(i);
                        if (!seenEntryIds.add(e.id())) continue;
                        String txt = e.text() == null ? "" : e.text();
                        if (txt.toLowerCase(Locale.ROOT).contains(q)) {
                            String stitle = sess.title() == null || sess.title().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Untitled Chat") : displayText(sess.title());
                            msgHits.add(new MsgHit(sess.id(), stitle, sm, e.isUser(), buildSearchSnippet(txt, q), e.id()));
                        }
                    }
                }
                if (!msgHits.isEmpty()) {
                    paletteSectionHeader(net.liuhui.ai.hud.HudI18n.t("Message Matches"), s);
                    for (MsgHit mh : msgHits) {
                        hitCount[0]++;
                        String lead = (mh.isUser() ? net.liuhui.ai.hud.HudI18n.t("You: ") : net.liuhui.ai.hud.HudI18n.t("AI: ")) + mh.snippet();
                        String sub = net.liuhui.ai.hud.HudI18n.tf("From session \"%s\"", mh.sessionTitle());
                        if (paletteResultRow("pm_" + mh.entryId(), lead, sub, net.liuhui.ai.hud.HudI18n.t("History"), domainAccent(mh.mode()), rowW, s)) {
                            if (st.getUiMode() != mh.mode()) {
                                HarnessNetworking.sendSwitchMode(mh.mode());
                            }
                            if (mh.sessionId() != null && !mh.sessionId().isBlank()) {
                                HarnessNetworking.sendSwitchSession(mh.sessionId());
                            }
                            st.setCommandPaletteOpen(false);
                        }
                    }
                }
            }

            // 3) Available AI Models (when searching)
            if (!q.isEmpty()) {
                List<HarnessHudState.AvailableModelItem> matchedModels = new ArrayList<>();
                for (HarnessHudState.AvailableModelItem m : st.getAvailableModels()) {
                    if ("ENGINEERING".equals(m.tierGroup()) && !staff) continue;
                    if (m.label().toLowerCase(Locale.ROOT).contains(q)
                            || m.id().toLowerCase(Locale.ROOT).contains(q)
                            || m.providerGroup().toLowerCase(Locale.ROOT).contains(q)
                            || (m.desc() != null && m.desc().toLowerCase(Locale.ROOT).contains(q))) {
                        matchedModels.add(m);
                        if (matchedModels.size() >= 6) break;
                    }
                }
                if (!matchedModels.isEmpty()) {
                    paletteSectionHeader(net.liuhui.ai.hud.HudI18n.t("Switch Model"), s);
                    for (HarnessHudState.AvailableModelItem m : matchedModels) {
                        hitCount[0]++;
                        String sub = m.providerGroup() + (m.desc() != null && !m.desc().isBlank() ? (" · " + displayText(m.desc())) : "");
                        if (paletteResultRow("pmd_" + m.id(), displayText(m.label()), sub, net.liuhui.ai.hud.HudI18n.t("Model"), AiImGuiTheme.ACCENT_HARNESS, rowW, s)) {
                            HarnessNetworking.sendSetModelThinking(m.id(), st.getSelectedThinking());
                            st.setCommandPaletteOpen(false);
                        }
                    }
                }
            }

            // 4) AI Personas / Custom Companions (when searching)
            if (!q.isEmpty()) {
                List<HarnessHudState.PersonaItem> matchedPersonas = new ArrayList<>();
                for (HarnessHudState.PersonaItem p : st.getAllPersonas()) {
                    if (p.name().toLowerCase(Locale.ROOT).contains(q)
                            || p.id().toLowerCase(Locale.ROOT).contains(q)
                            || (p.desc() != null && p.desc().toLowerCase(Locale.ROOT).contains(q))) {
                        matchedPersonas.add(p);
                        if (matchedPersonas.size() >= 5) break;
                    }
                }
                if (!matchedPersonas.isEmpty()) {
                    paletteSectionHeader(net.liuhui.ai.hud.HudI18n.t("Switch Persona"), s);
                    for (HarnessHudState.PersonaItem p : matchedPersonas) {
                        hitCount[0]++;
                        String sub = p.desc() != null && !p.desc().isBlank() ? displayText(p.desc()) : (p.custom() ? net.liuhui.ai.hud.HudI18n.t("Custom Personas") : net.liuhui.ai.hud.HudI18n.t("Built-in Personas"));
                        if (paletteResultRow("pp_" + p.id(), displayText(p.name()), sub, net.liuhui.ai.hud.HudI18n.t("Persona"), AiImGuiTheme.ACCENT_CHAT, rowW, s)) {
                            if (st.getUiMode() != HarnessHudState.UiMode.CHAT) {
                                HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.CHAT);
                            }
                            HarnessNetworking.sendSwitchPersona(p);
                            st.setCommandPaletteOpen(false);
                        }
                    }
                }
            }

            // 5) Agent Scheduled Tasks & Watchdogs (when searching)
            if (!q.isEmpty()) {
                List<HarnessHudState.AgentTaskItem> matchedTasks = new ArrayList<>();
                for (HarnessHudState.AgentTaskItem t : st.getAgentTasks()) {
                    if (t.title().toLowerCase(Locale.ROOT).contains(q)
                            || t.message().toLowerCase(Locale.ROOT).contains(q)
                            || (t.scheduleDesc() != null && t.scheduleDesc().toLowerCase(Locale.ROOT).contains(q))) {
                        matchedTasks.add(t);
                        if (matchedTasks.size() >= 5) break;
                    }
                }
                if (!matchedTasks.isEmpty()) {
                    paletteSectionHeader(net.liuhui.ai.hud.HudI18n.t("Agent Tasks"), s);
                    for (HarnessHudState.AgentTaskItem t : matchedTasks) {
                        hitCount[0]++;
                        String sub = (t.enabled() ? net.liuhui.ai.hud.HudI18n.t("Running") : net.liuhui.ai.hud.HudI18n.t("Paused")) + " · " + displayText(t.scheduleDesc() == null ? t.triggerType() : t.scheduleDesc());
                        if (paletteResultRow("pt_" + t.id(), displayText(t.title()), sub, net.liuhui.ai.hud.HudI18n.t("Tasks"), AiImGuiTheme.ACCENT_AGENT, rowW, s)) {
                            HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.AGENT);
                            if (st.supportsV13()) HarnessNetworking.sendAgentList();
                            st.setCommandPaletteOpen(false);
                        }
                    }
                }
            }

            // 6) Workspace Domains, Runbooks & Quick Actions
            record CmdDef(String id, String title, String sub, String tag, int accent, String kw, Runnable run) {}
            List<CmdDef> cmds = new ArrayList<>();
            cmds.add(new CmdDef("c_chat", net.liuhui.ai.hud.HudI18n.t("Switch to Chat"), net.liuhui.ai.hud.HudI18n.t("Natural chat and everyday server Q&A"), net.liuhui.ai.hud.HudI18n.t("Workspace"), AiImGuiTheme.ACCENT_CHAT, net.liuhui.ai.hud.HudI18n.t("domain chat conversation"), () -> {
                HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.CHAT);
                st.setCommandPaletteOpen(false);
            }));
            cmds.add(new CmdDef("c_agent", net.liuhui.ai.hud.HudI18n.t("Switch to Personal Agent"), net.liuhui.ai.hud.HudI18n.t("Manage scheduled reminders, login alerts & TPS watchdogs"), net.liuhui.ai.hud.HudI18n.t("Workspace"), AiImGuiTheme.ACCENT_AGENT, net.liuhui.ai.hud.HudI18n.t("domain agent reminders tasks"), () -> {
                HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.AGENT);
                if (st.supportsV13()) HarnessNetworking.sendAgentList();
                st.setCommandPaletteOpen(false);
            }));
            if (staff) {
                cmds.add(new CmdDef("c_harness", net.liuhui.ai.hud.HudI18n.t("Switch to Ops Harness"), net.liuhui.ai.hud.HudI18n.t("Server diagnostics, builder tools & multi-step plan approval"), net.liuhui.ai.hud.HudI18n.t("Workspace"), AiImGuiTheme.ACCENT_HARNESS, net.liuhui.ai.hud.HudI18n.t("domain harness ops admin"), () -> {
                    HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.HARNESS);
                    st.setCommandPaletteOpen(false);
                }));
                cmds.add(new CmdDef("c_rb_tps", net.liuhui.ai.hud.HudI18n.t("Diagnose Server TPS & Lag Hotspots"), net.liuhui.ai.hud.HudI18n.t("Run read-only health probe to find lag sources"), "Runbook", AiImGuiTheme.ACCENT_GOLD_GATE, net.liuhui.ai.hud.HudI18n.t("runbook tps mspt lag health"), () -> {
                    HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.HARNESS);
                    HarnessNetworking.sendAsk(net.liuhui.ai.hud.HudI18n.t("Run a read-only server TPS/MSPT and lag hotspot check"));
                    st.setCommandPaletteOpen(false);
                }));
                cmds.add(new CmdDef("c_rb_fawe", net.liuhui.ai.hud.HudI18n.t("Inspect current FAWE selection"), net.liuhui.ai.hud.HudI18n.t("Attach selection context and inspect block counts"), "Runbook", AiImGuiTheme.ACCENT_GOLD_GATE, net.liuhui.ai.hud.HudI18n.t("runbook fawe selection build"), () -> {
                    HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.HARNESS);
                    if (!st.isContextChipAttached(HarnessHudState.CHIP_FAWE_SELECTION)) {
                        st.toggleContextChip(HarnessHudState.CHIP_FAWE_SELECTION);
                    }
                    HarnessNetworking.sendAsk(net.liuhui.ai.hud.HudI18n.t("Inspect my current FAWE selection and block composition"));
                    st.setCommandPaletteOpen(false);
                }));
                cmds.add(new CmdDef("c_rb_err", net.liuhui.ai.hud.HudI18n.t("Recent Plugin Errors"), net.liuhui.ai.hud.HudI18n.t("Summarize recent server warnings & stack traces"), "Runbook", AiImGuiTheme.ACCENT_GOLD_GATE, net.liuhui.ai.hud.HudI18n.t("runbook error log plugin"), () -> {
                    HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.HARNESS);
                    if (!st.isContextChipAttached(HarnessHudState.CHIP_RECENT_ERRORS)) {
                        st.toggleContextChip(HarnessHudState.CHIP_RECENT_ERRORS);
                    }
                    HarnessNetworking.sendAsk(net.liuhui.ai.hud.HudI18n.t("Summarize recent plugin errors from the server log"));
                    st.setCommandPaletteOpen(false);
                }));
            }
            cmds.add(new CmdDef("c_new", net.liuhui.ai.hud.HudI18n.t("New Session"), net.liuhui.ai.hud.HudI18n.t("Keep old chats and open a fresh session"), net.liuhui.ai.hud.HudI18n.t("Quick"), AiImGuiTheme.STATE_OK, net.liuhui.ai.hud.HudI18n.t("new chat session"), () -> {
                HarnessNetworking.sendNewChat(st.getActivePersonaId(), st.getUiMode());
                st.setCommandPaletteOpen(false);
                focusComposerNextFrame = true;
            }));
            cmds.add(new CmdDef("c_model", net.liuhui.ai.hud.HudI18n.t("Open Model & Thinking Picker"), net.liuhui.ai.hud.HudI18n.t("Browse all available models and adjust thinking depth"), net.liuhui.ai.hud.HudI18n.t("Quick"), AiImGuiTheme.ACCENT_HARNESS, net.liuhui.ai.hud.HudI18n.t("model picker thinking"), () -> {
                st.setCommandPaletteOpen(false);
                activeImGuiPopup = "MODEL";
            }));
            cmds.add(new CmdDef("c_pin", st.isPinnedMiniHud() ? net.liuhui.ai.hud.HudI18n.t("Unpin Mini Monitor") : net.liuhui.ai.hud.HudI18n.t("Pin Mini Monitor"), net.liuhui.ai.hud.HudI18n.t("Ctrl+P pins a compact live monitor overlay"), "Ctrl+P", AiImGuiTheme.TEXT_SECONDARY, net.liuhui.ai.hud.HudI18n.t("pin mini hud monitor"), () -> {
                st.togglePinnedMiniHud();
                LiuhuiAiHudClient.savePreferences();
                st.setCommandPaletteOpen(false);
            }));
            cmds.add(new CmdDef("c_settings", net.liuhui.ai.hud.HudI18n.t("Open Settings & Language"), net.liuhui.ai.hud.HudI18n.t("Adjust scale, language, auto-fallback, and sound"), net.liuhui.ai.hud.HudI18n.t("Settings"), AiImGuiTheme.TEXT_SECONDARY, net.liuhui.ai.hud.HudI18n.t("settings scale font language"), () -> {
                st.setCommandPaletteOpen(false);
                activeImGuiPopup = "SETTINGS";
            }));

            List<CmdDef> matchedCmds = new ArrayList<>();
            for (CmdDef c : cmds) {
                if (q.isEmpty()
                        || c.title().toLowerCase(Locale.ROOT).contains(q)
                        || c.sub().toLowerCase(Locale.ROOT).contains(q)
                        || c.kw().toLowerCase(Locale.ROOT).contains(q)) {
                    matchedCmds.add(c);
                }
            }
            if (!matchedCmds.isEmpty()) {
                paletteSectionHeader(net.liuhui.ai.hud.HudI18n.t("Workspace & Commands"), s);
                for (CmdDef c : matchedCmds) {
                    hitCount[0]++;
                    if (paletteResultRow(c.id(), c.title(), c.sub(), c.tag(), c.accent(), rowW, s)) {
                        c.run().run();
                    }
                }
            }

            // 7) Always offer instant direct ask when user typed something
            if (!rawQuery.isEmpty()) {
                paletteSectionHeader(net.liuhui.ai.hud.HudI18n.t("Ask Now"), s);
                hitCount[0]++;
                String clippedAsk = clipTextToWidth(rawQuery, rowW - 180.0f * s);
                if (paletteResultRow("c_direct_ask", net.liuhui.ai.hud.HudI18n.tf("Ask AI directly: \"%s\"", clippedAsk),
                        net.liuhui.ai.hud.HudI18n.t("Send this prompt in the current session"), net.liuhui.ai.hud.HudI18n.t("Send"), domAccent, rowW, s)) {
                    st.setCommandPaletteOpen(false);
                    HarnessNetworking.sendAsk(rawQuery);
                }
            }

            ImGui.endChild();
            ImGui.popStyleVar(1);

            // Sleek bottom status & hint footer
            float fy = py + ph - footerH;
            dl.addLine(px + 12.0f * s, fy, px + pw - 12.0f * s, fy, AiImGuiTheme.PANE_BORDER, 1.0f);
            AiImGuiRuntime.get().pushCaptionFont();
            String leftHint = net.liuhui.ai.hud.HudI18n.t("Search sessions · messages · models · personas · tasks · commands");
            String rightHint = net.liuhui.ai.hud.HudI18n.t("Total ") + hitCount[0] + net.liuhui.ai.hud.HudI18n.t(" items");
            float ty = fy + (footerH - ImGui.getTextLineHeight()) * 0.5f;
            dl.addText(px + 16.0f * s, ty, AiImGuiTheme.TEXT_PLACEHOLDER, leftHint);
            ImVec2 rts = ImGui.calcTextSize(rightHint);
            dl.addText(px + pw - rts.x - 16.0f * s, ty, AiImGuiTheme.TEXT_MUTED, rightHint);
            AiImGuiRuntime.get().popFontSafe();
        }
        ImGui.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(1);
    }

    private static void paletteSectionHeader(String title, float s) {
        ImGui.dummy(0, 4.0f * s);
        AiImGuiRuntime.get().pushCaptionFont();
        ImVec2 p = ImGui.getCursorScreenPos();
        ImGui.getWindowDrawList().addText(p.x + 8.0f * s, p.y, AiImGuiTheme.TEXT_PLACEHOLDER, title);
        ImGui.dummy(0, ImGui.getTextLineHeight() + 3.0f * s);
        AiImGuiRuntime.get().popFontSafe();
    }

    private static boolean paletteResultRow(
            String id, String title, String subtitle, String badge, int accentCol, float rowW, float s
    ) {
        boolean hasSub = subtitle != null && !subtitle.isBlank();
        float rowH = Math.round((hasSub ? 46.0f : 34.0f) * s);
        ImVec2 p = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton("##pr_" + id, rowW, rowH);
        boolean hov = ImGui.isItemHovered();
        ImDrawList dl = ImGui.getWindowDrawList();

        if (hov) {
            dl.addRectFilled(p.x, p.y, p.x + rowW, p.y + rowH, AiImGuiTheme.SURF_HOVER_PILL, 10.0f * s);
            dl.addRect(p.x + 0.5f, p.y + 0.5f, p.x + rowW - 0.5f, p.y + rowH - 0.5f,
                    AiImGuiTheme.withAlpha(accentCol, 90), 10.0f * s, 0, 1.0f);
        }

        // Left colored status/category dot
        float dotX = p.x + 15.0f * s;
        float dotY = p.y + rowH * 0.5f;
        dl.addCircleFilled(dotX, dotY, 4.2f * s, AiImGuiTheme.withAlpha(accentCol, hov ? 255 : 195), 14);

        // Right category pill badge
        float badgeW = 0.0f;
        if (badge != null && !badge.isBlank()) {
            AiImGuiRuntime.get().pushCaptionFont();
            ImVec2 bts = ImGui.calcTextSize(badge);
            badgeW = bts.x + 14.0f * s;
            float bh = Math.max(18.0f * s, bts.y + 4.0f * s);
            float bx = p.x + rowW - badgeW - 10.0f * s;
            float by = p.y + (rowH - bh) * 0.5f;
            dl.addRectFilled(bx, by, bx + badgeW, by + bh, AiImGuiTheme.withAlpha(accentCol, 34), bh * 0.5f);
            dl.addText(bx + 7.0f * s, by + (bh - bts.y) * 0.5f, accentCol, badge);
            AiImGuiRuntime.get().popFontSafe();
            badgeW += 18.0f * s;
        }

        // Title + optional subtitle
        float textX = p.x + 28.0f * s;
        float maxTextW = Math.max(40.0f, rowW - 32.0f * s - badgeW);
        String safeTitle = clipTextToWidth(displayText(title), maxTextW);
        if (hasSub) {
            float titleY = p.y + 6.0f * s;
            dl.addText(textX, titleY, hov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_SECONDARY, safeTitle);
            AiImGuiRuntime.get().pushCaptionFont();
            String safeSub = clipTextToWidth(displayText(subtitle), maxTextW);
            dl.addText(textX, titleY + ImGui.getTextLineHeight() + 4.0f * s, AiImGuiTheme.TEXT_MUTED, safeSub);
            AiImGuiRuntime.get().popFontSafe();
        } else {
            ImVec2 tts = ImGui.calcTextSize(safeTitle);
            dl.addText(textX, p.y + (rowH - tts.y) * 0.5f,
                    hov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_SECONDARY, safeTitle);
        }
        ImGui.dummy(0, 2.0f * s);
        return clicked;
    }

    private static void drawPlayerSkinHead(ImDrawList dl, float x, float y, float sz, float s, boolean highlighted) {
        float r = Math.max(3.0f, 4.0f * s);
        int skinTexId = AiImGuiRuntime.get().resolveLocalPlayerSkinGlId(class_310.method_1551());
        if (skinTexId > 0) {
            // Base 8x8 MC face (u: 8..16 / 64, v: 8..16 / 64)
            dl.addImageRounded(skinTexId, x, y, x + sz, y + sz,
                    8.0f / 64.0f, 8.0f / 64.0f, 16.0f / 64.0f, 16.0f / 64.0f, 0xFFFFFFFF, r);
            // Hat / 2nd layer overlay (u: 40..48 / 64, v: 8..16 / 64)
            float pad = Math.max(0.6f, 0.8f * s);
            dl.addImageRounded(skinTexId, x - pad, y - pad, x + sz + pad, y + sz + pad,
                    40.0f / 64.0f, 8.0f / 64.0f, 48.0f / 64.0f, 16.0f / 64.0f, 0xFFFFFFFF, r);
        } else {
            dl.addRectFilled(x, y, x + sz, y + sz, AiImGuiTheme.SURF_3_CARD_ALT, r);
            dl.addRect(x + 0.5f, y + 0.5f, x + sz - 0.5f, y + sz - 0.5f, AiImGuiTheme.PANE_BORDER, r, 0, 1.0f);
        }
        if (highlighted) {
            dl.addRect(x - 1.5f * s, y - 1.5f * s, x + sz + 1.5f * s, y + sz + 1.5f * s,
                    AiImGuiTheme.ACCENT_CODEX_BLUE, r + 1.5f * s, 0, Math.max(1.2f, 1.4f * s));
        }
    }

    private static String buildSearchSnippet(String rawText, String queryLower) {
        if (rawText == null || rawText.isBlank()) return "";
        String flat = displayText(rawText).replace('\r', ' ').replace('\n', ' ').replaceAll("\\s+", " ").trim();
        int idx = flat.toLowerCase(Locale.ROOT).indexOf(queryLower);
        if (idx < 0) return flat.length() > 48 ? flat.substring(0, 48) + "…" : flat;
        int start = Math.max(0, idx - 14);
        int end = Math.min(flat.length(), idx + queryLower.length() + 28);
        String prefix = start > 0 ? "…" : "";
        String suffix = end < flat.length() ? "…" : "";
        return prefix + flat.substring(start, end) + suffix;
    }

    // =========================================================================
    // Shared Custom Pill / Ghost Button Helpers
    // =========================================================================

    static boolean ghostIconButton(String id, float sz, VectorIconDrawer icon) {
        float safeSz = Math.max(12.0f, sz);
        boolean clicked = ImGui.invisibleButton(id, safeSz, safeSz);
        boolean hov = ImGui.isItemHovered();
        ImDrawList dl = ImGui.getWindowDrawList();
        float x = ImGui.getItemRectMinX();
        float y = ImGui.getItemRectMinY();
        if (hov) {
            dl.addRectFilled(x, y, x + safeSz, y + safeSz, AiImGuiTheme.SURF_HOVER_PILL, safeSz * 0.5f);
        }
        icon.draw(x + safeSz * 0.5f, y + safeSz * 0.5f, safeSz * 0.28f,
                hov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_MUTED);
        return clicked;
    }

    static boolean ghostTextPill(String label, boolean active, int accentCol, float s) {
        String safeRaw = label == null ? "" : label;
        int idSep = safeRaw.indexOf("##");
        String visible = idSep >= 0 ? safeRaw.substring(0, idSep) : safeRaw;
        ImVec2 ts = ImGui.calcTextSize(visible);
        float pw = ts.x + 18.0f * s;
        float ph = Math.max(24.0f * s, ts.y + 10.0f * s);
        ImVec2 p = ImGui.getCursorScreenPos();
        boolean clicked = ImGui.invisibleButton("##gp_" + safeRaw, pw, ph);
        boolean hov = ImGui.isItemHovered();
        ImDrawList dl = ImGui.getWindowDrawList();
        int bg = active ? AiImGuiTheme.withAlpha(accentCol, 52)
                : (hov ? AiImGuiTheme.SURF_HOVER_PILL : AiImGuiTheme.withAlpha(AiImGuiTheme.SURF_HOVER_PILL, 85));
        dl.addRectFilled(p.x, p.y, p.x + pw, p.y + ph, bg, ph * 0.5f);
        int tc = active ? accentCol : (hov ? AiImGuiTheme.TEXT_PRIMARY : AiImGuiTheme.TEXT_SECONDARY);
        dl.addText(p.x + 9.0f * s, p.y + (ph - ts.y) * 0.5f, tc, visible);
        return clicked;
    }

    /**
     * V5.7.0 Track B: Renders a tiled, low-opacity diagonal-staggered anti-leak background watermark
     * across the Ephemeral Creative chat viewport via ImGui DrawList (ZERO plugin/server name).
     * NEVER invoked for standard CHAT / AGENT / HARNESS sessions!
     */
    static int renderEphemeralViewportWatermark(
            ImDrawList dl, float x, float y, float w, float h, String rawWatermarkText, float s
    ) {
        if (dl == null || w <= 24.0f || h <= 24.0f || rawWatermarkText == null || rawWatermarkText.isBlank()) {
            return 0;
        }
        String text = displayText(rawWatermarkText).trim();
        if (text.isEmpty()) return 0;
        float safeScale = Math.max(0.75f, s);
        ImVec2 ts = ImGui.calcTextSize(text);
        float stepX = Math.max(180.0f * safeScale, ts.x + 84.0f * safeScale);
        float stepY = Math.max(82.0f * safeScale, ts.y + 58.0f * safeScale);
        int textCol = AiImGuiTheme.withAlpha(AiImGuiTheme.TEXT_PRIMARY, 24);
        int lineCol = AiImGuiTheme.withAlpha(AiImGuiTheme.ACCENT_GOLD_GATE, 12);

        dl.pushClipRect(x, y, x + w, y + h, true);
        int tiles = 0;
        int row = 0;
        for (float ty = y + 18.0f * safeScale; ty < y + h + stepY; ty += stepY) {
            float stagger = ((row & 1) == 1) ? (stepX * 0.5f) : 0.0f;
            float diagShift = (row * 22.0f * safeScale) % stepX;
            for (float tx = x - stepX + stagger + diagShift; tx < x + w + stepX; tx += stepX) {
                dl.addText(tx, ty, textCol, text);
                dl.addLine(tx - 6.0f * safeScale, ty + ts.y + 4.0f * safeScale,
                        tx + ts.x + 6.0f * safeScale, ty - 2.0f * safeScale, lineCol, 1.0f);
                tiles++;
            }
            row++;
            if (row > 64) break;
        }
        dl.popClipRect();
        return tiles;
    }

    private static int domainAccent(HarnessHudState.UiMode mode) {
        return switch (mode) {
            case AGENT -> AiImGuiTheme.ACCENT_AGENT;
            case CHAT -> AiImGuiTheme.ACCENT_CHAT;
            case HARNESS -> AiImGuiTheme.ACCENT_HARNESS;
            case EPHEMERAL -> AiImGuiTheme.ACCENT_GOLD_GATE;
        };
    }

    private static String chipLabel(String chipId) {
        return switch (chipId) {
            case HarnessHudState.CHIP_FAWE_SELECTION -> net.liuhui.ai.hud.HudI18n.t("FAWE Sel");
            case HarnessHudState.CHIP_CURRENT_CHUNK -> net.liuhui.ai.hud.HudI18n.t("Local Chunk");
            case HarnessHudState.CHIP_LOOKING_AT -> net.liuhui.ai.hud.HudI18n.t("Look Target");
            case HarnessHudState.CHIP_RECENT_ERRORS -> net.liuhui.ai.hud.HudI18n.t("Recent Errors");
            default -> chipId;
        };
    }

    private static String placeholderForMode(HarnessHudState.UiMode mode) {
        return switch (mode) {
            case AGENT -> net.liuhui.ai.hud.HudI18n.t("Ask your Personal Agent or schedule a reminder... (Enter to send · Shift+Enter for newline)");
            case CHAT -> net.liuhui.ai.hud.HudI18n.t("Ask anything... (Enter to send · Shift+Enter newline · @ persona)");
            case HARNESS -> net.liuhui.ai.hud.HudI18n.t("Describe an ops or building task, or paste logs... (Enter to send · Ctrl+K palette)");
            case EPHEMERAL -> net.liuhui.ai.hud.HudI18n.t("Ephemeral prompt (text-only · no memory · no export)... (Enter to send)");
        };
    }

    private static int estimateWrappedLines(String text, float availW) {
        if (text == null || text.isEmpty()) return 1;
        float safeW = Math.max(80.0f, availW);
        int total = 0;
        String[] parts = text.split("\n", -1);
        for (String line : parts) {
            float lw = ImGui.calcTextSize(line).x;
            total += Math.max(1, (int) Math.ceil((lw + 4.0f) / safeW));
        }
        return Math.max(1, Math.min(6, total));
    }

    private static void copyToClipboard(class_310 client, String text) {
        if (text == null) text = "";
        try { ImGui.setClipboardText(text); } catch (Throwable ignored) {}
        try {
            if (client != null && client.field_1774 != null) client.field_1774.method_1455(text);
        } catch (Throwable ignored) {}
    }

    static String clipTextToWidth(String text, float maxW) {
        if (text == null || text.isEmpty() || maxW <= 8.0f) return "";
        if (ImGui.calcTextSize(text).x <= maxW) return text;
        String ell = "…";
        float ellW = ImGui.calcTextSize(ell).x;
        int end = text.length();
        while (end > 0 && ImGui.calcTextSize(text.substring(0, end)).x + ellW > maxW) {
            end -= Character.charCount(text.codePointBefore(end));
        }
        return text.substring(0, Math.max(0, end)) + ell;
    }
}
