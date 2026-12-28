package net.liuhui.ai.hud;

import net.liuhui.ai.hud.imgui.AiImGuiRuntime;
import net.liuhui.ai.hud.imgui.AiImGuiStudio;
import net.minecraft.class_1109;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_3417;
import net.minecraft.class_437;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * V4.0 coordinator shell for the Muse + Antigravity + Codex Workspace HUD (Protocol v1.4).
 * Uses isolated Dear ImGui 1.92.7.1 Desktop Studio by default, with automatic zero-crash
 * fallback to the Classic Minecraft Screen renderer when disabled or unavailable.
 */
public final class HarnessDrawerScreen extends class_437 {

    private static final long SLIDE_DURATION_MS = 200L;

    private final List<HudLayoutMetrics.HitBox> baseHitBoxes = new ArrayList<>();
    private final List<HudLayoutMetrics.HitBox> overlayDrawerHitBoxes = new ArrayList<>();
    private final List<HudLayoutMetrics.HitBox> popoverHitBoxes = new ArrayList<>();
    private final HudFeedAndComposerRenderer workspaceRenderer = new HudFeedAndComposerRenderer();
    private final HudPopoversRenderer popoversRenderer = new HudPopoversRenderer();
    private final long openedAtMs = System.currentTimeMillis();

    private HudLayoutMetrics lastLayout;
    private boolean draggingSlider = false;
    private boolean composerFocused = false;

    public HarnessDrawerScreen() {
        super(class_2561.method_43470("ChunkHelm HUD v5.7.5"));
    }

    private boolean isImGuiActive() {
        long now = System.currentTimeMillis();
        return HarnessHudState.get().isUseImGui()
                && AiImGuiRuntime.get().isAvailable()
                && ((now - openedAtMs) < 1200L || HarnessHudState.get().isImGuiMixinActive(now));
    }

    @Override
    public boolean method_25421() {
        return false; // Never pause MC world
    }

    @Override
    public void method_25420(class_332 ctx, int mouseX, int mouseY, float delta) {
        // Keep live MC world crisp with zero vanilla blur or double dim
    }

    @Override
    protected void method_25426() {
        HarnessHudState st = HarnessHudState.get();
        st.setDrawerOpen(true);
        playClick(1.05f);
        if (!st.isConnected()) {
            HarnessNetworking.sendHello();
        } else {
            HarnessNetworking.sendRefreshOverview();
            if (st.supportsV13()) {
                HarnessNetworking.sendAgentList();
            }
        }
        AiImGuiStudio.requestFocusComposer();
    }

    @Override
    public void method_25419() {
        HarnessHudState st = HarnessHudState.get();
        st.getThinkingSliderSync().onDragReleased(System.currentTimeMillis(), HarnessNetworking::sendSetModelThinking);
        st.setDrawerOpen(false);
        draggingSlider = false;
        AiImGuiStudio.closeAllPopups();
        AiImGuiStudio.setAltPeekHeld(false);
        AiImGuiRuntime.get().clearInputKeys();
        AiImGuiRuntime.get().resetCaptureFlags();
        playClick(0.90f);
        super.method_25419();
    }

    @Override
    public void method_25432() {
        HarnessHudState st = HarnessHudState.get();
        st.getThinkingSliderSync().onDragReleased(System.currentTimeMillis(), HarnessNetworking::sendSetModelThinking);
        st.setDrawerOpen(false);
        draggingSlider = false;
        AiImGuiStudio.closeAllPopups();
        AiImGuiStudio.setAltPeekHeld(false);
        AiImGuiRuntime.get().clearInputKeys();
        AiImGuiRuntime.get().resetCaptureFlags();
        super.method_25432();
    }

    private void playClick(float pitch) {
        try {
            if (this.field_22787 != null && this.field_22787.method_1483() != null) {
                this.field_22787.method_1483().method_4873(class_1109.method_47978(class_3417.field_15015, pitch));
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        HarnessHudState st = HarnessHudState.get();
        st.checkAdmissionTimeout(now);
        st.getThinkingSliderSync().tickPendingTailSend(now, HarnessNetworking::sendSetModelThinking);

        // When Dear ImGui Desktop Studio is active, render happens crisply in GameRendererAiImGuiMixin!
        if (isImGuiActive()) {
            AiImGuiRuntime.get().feedMousePosFromMc(mouseX, mouseY);
            return;
        }

        baseHitBoxes.clear();
        overlayDrawerHitBoxes.clear();
        popoverHitBoxes.clear();
        popoversRenderer.resetFrame();
        workspaceRenderer.resetTooltip();

        class_327 tr = this.field_22793;
        int screenW = this.field_22789;
        int screenH = this.field_22790;

        boolean full = st.isFullscreenMode();
        float rawT = Math.min(1.0f, Math.max(0.0f, (now - openedAtMs) / (float) SLIDE_DURATION_MS));
        float eased = 1.0f - (float) Math.pow(1.0 - rawT, 3);
        float uiScale = Math.min(1.30f, st.getUiScale());

        HudLayoutMetrics baseProbe = HudLayoutMetrics.compute(
                screenW, screenH, full, st.isRightRailOpen(), st.isHistoryDrawerOpen(),
                st.getUiMode(), eased, uiScale, 1, st.isBusy());
        int draftLines = workspaceRenderer.countComposerLines(tr, st.getInputDraft(), baseProbe.contentW(), uiScale);
        HudLayoutMetrics layout = HudLayoutMetrics.compute(
                screenW, screenH, full, st.isRightRailOpen(), st.isHistoryDrawerOpen(),
                st.getUiMode(), eased, uiScale, draftLines, st.isBusy());
        this.lastLayout = layout;

        HudLayoutMetrics.Rect ws = layout.workspaceRect();
        if (full) {
            ctx.method_25294(0, 0, screenW, screenH, CodexChromeRenderer.COL_CANVAS);
        } else {
            ctx.method_25294(ws.x() - 6, 0, ws.x(), screenH, 0x18000000);
            ctx.method_25294(ws.x() - 2, 0, ws.x(), screenH, 0x3A000000);
            ctx.method_25294(ws.x(), 0, ws.right(), screenH, CodexChromeRenderer.COL_CANVAS_SIDEBAR);
            ctx.method_25294(ws.x(), 0, ws.x() + 1, screenH, CodexChromeRenderer.COL_DIVIDER);
        }

        boolean hasFloatingPop = st.getPopoverMode() != HarnessHudState.PopoverMode.NONE
                && st.getPopoverMode() != HarnessHudState.PopoverMode.AGENT_CREATE_TASK;
        boolean showOverlayDrawer = st.isRightDrawerOverlayMode(layout) && st.isCompactRightDrawerOpen();
        int baseMX = (hasFloatingPop || showOverlayDrawer) ? -9999 : mouseX;
        int baseMY = (hasFloatingPop || showOverlayDrawer) ? -9999 : mouseY;

        if (layout.showIconRail()) {
            workspaceRenderer.renderIconRail(ctx, tr, this.field_22787,
                    layout, baseMX, baseMY, st, baseHitBoxes, this::playClick);
        }
        if (layout.showHistoryDrawer()) {
            workspaceRenderer.renderHistoryDrawer(ctx, tr,
                    layout, baseMX, baseMY, now, st, baseHitBoxes, this::playClick);
        }
        if (layout.showRightRail()) {
            workspaceRenderer.renderRightRail(ctx, tr,
                    layout, baseMX, baseMY, now, st, baseHitBoxes, this::playClick);
        }

        workspaceRenderer.renderTopBar(ctx, tr, layout, baseMX, baseMY, st, baseHitBoxes, this::playClick, this::method_25419);
        workspaceRenderer.renderFeed(ctx, tr, layout, baseMX, baseMY, now, st, baseHitBoxes, this::playClick);
        workspaceRenderer.renderBusyBarAndMentions(ctx, tr, layout, now, st, baseHitBoxes, this::playClick);
        workspaceRenderer.renderComposer(ctx, tr, layout, baseMX, baseMY, now, st,
                composerFocused, baseHitBoxes, this::playClick, this::submitDraft);

        if (showOverlayDrawer) {
            HudLayoutMetrics.Rect ovRect = HudLayoutMetrics.computeCompactRightDrawerRect(screenW, screenH, uiScale);
            ctx.method_25294(0, 0, screenW, screenH, 0x55000000);
            int ovMX = hasFloatingPop ? -9999 : mouseX;
            int ovMY = hasFloatingPop ? -9999 : mouseY;
            workspaceRenderer.renderRightRailOverlay(ctx, tr, ovRect, ovMX, ovMY, now, st, overlayDrawerHitBoxes, this::playClick);
        }

        // Draw statusNotice ABOVE overlay scrim so validation feedback is never hidden!
        String activeNotice = st.getStatusNotice(now);
        if (showOverlayDrawer && !activeNotice.isEmpty()) {
            int nw = Math.min(screenW - 24, tr.method_1727(activeNotice) + 22);
            int nx = (screenW - nw) / 2;
            int ny = 8;
            CodexChromeRenderer.drawBorderedBox(ctx, nx, ny, nw, 18, 0xF522222A, CodexChromeRenderer.COL_AMBER);
            ctx.method_25303(tr, HudFeedAndComposerRenderer.trim(tr, "ⓘ " + activeNotice, nw - 12),
                    nx + 6, ny + 5, CodexChromeRenderer.COL_AMBER);
        }

        if (!hasFloatingPop) {
            workspaceRenderer.renderPendingTooltip(ctx, tr, screenW, screenH);
        }

        if (hasFloatingPop) {
            popoversRenderer.renderActivePopover(
                    ctx, tr, layout,
                    workspaceRenderer.popoverAnchorX,
                    workspaceRenderer.popoverAnchorY,
                    mouseX, mouseY, now, st,
                    popoverHitBoxes,
                    this::playClick,
                    () -> {
                        draggingSlider = true;
                        popoversRenderer.applySliderPosition(mouseX, this::playClick);
                    }
            );
        }
    }

    private void submitDraft() {
        HarnessHudState st = HarnessHudState.get();
        String q = st.getInputDraft().trim();
        if (q.isEmpty() || st.isBusy()) return;
        st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
        if (HarnessNetworking.sendAsk(q)) {
            st.clearInput();
            playClick(1.25f);
        } else {
            playClick(0.8f);
        }
    }

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        double mx = click.comp_4798();
        double my = click.comp_4799();
        int btn = click.method_74245();
        if (isImGuiActive()) {
            AiImGuiRuntime.get().feedMousePosFromMc(mx, my);
            AiImGuiRuntime.get().feedMouseButton(btn, true);
            return true;
        }
        // HUD P1-16: Classic Screen normal clicks ONLY accept LEFT mouse button (0)
        if (btn != 0) {
            return true;
        }
        HarnessHudState st = HarnessHudState.get();

        if (popoversRenderer.hasActivePopover) {
            HudLayoutMetrics.ClickOutcome outcome = HudLayoutMetrics.dispatchClick(
                    mx, my, true, popoversRenderer.getPopoverBounds(), popoverHitBoxes, baseHitBoxes,
                    () -> st.setPopoverMode(HarnessHudState.PopoverMode.NONE));
            return outcome != HudLayoutMetrics.ClickOutcome.MISS;
        }

        if (lastLayout != null && st.isRightDrawerOverlayMode(lastLayout) && st.isCompactRightDrawerOpen()) {
            HudLayoutMetrics.Rect ovRect = HudLayoutMetrics.computeCompactRightDrawerRect(
                    lastLayout.screenW(), lastLayout.screenH(), lastLayout.uiScale());
            HudLayoutMetrics.ClickOutcome ovOutcome = HudLayoutMetrics.dispatchClick(
                    mx, my, true, ovRect, overlayDrawerHitBoxes, List.of(),
                    () -> st.setCompactRightDrawerOpen(false));
            if (ovOutcome != HudLayoutMetrics.ClickOutcome.MISS) return true;
        }

        HudLayoutMetrics.ClickOutcome outcome = HudLayoutMetrics.dispatchClick(
                mx, my, false, HudLayoutMetrics.Rect.EMPTY, List.of(), baseHitBoxes, null);
        if (outcome == HudLayoutMetrics.ClickOutcome.BASE_HIT) return true;

        if (lastLayout != null && lastLayout.composerRect().contains(mx, my)) {
            st.exitAgentCreateToTasks();
            composerFocused = true;
            int caretIdx = workspaceRenderer.resolveCaretIndexAtMouse(this.field_22793, st.getInputDraft(), mx, my);
            st.setCursorPos(caretIdx);
            return true;
        }
        composerFocused = false;
        return lastLayout != null && lastLayout.workspaceRect().contains(mx, my);
    }

    @Override
    public boolean method_25403(class_11909 click, double deltaX, double deltaY) {
        if (isImGuiActive()) {
            AiImGuiRuntime.get().feedMousePosFromMc(click.comp_4798(), click.comp_4799());
            return true;
        }
        if (draggingSlider && popoversRenderer.sliderVisible) {
            popoversRenderer.applySliderPosition(click.comp_4798(), this::playClick);
            return true;
        }
        return super.method_25403(click, deltaX, deltaY);
    }

    @Override
    public boolean method_25406(class_11909 click) {
        if (isImGuiActive()) {
            AiImGuiRuntime.get().feedMousePosFromMc(click.comp_4798(), click.comp_4799());
            AiImGuiRuntime.get().feedMouseButton(click.method_74245(), false);
            return true;
        }
        if (draggingSlider) {
            draggingSlider = false;
            HarnessHudState.get().getThinkingSliderSync().onDragReleased(
                    System.currentTimeMillis(), HarnessNetworking::sendSetModelThinking);
            return true;
        }
        return super.method_25406(click);
    }

    @Override
    public boolean method_25401(double mouseX, double mouseY, double hAmt, double vAmt) {
        if (isImGuiActive()) {
            AiImGuiRuntime.get().feedMousePosFromMc(mouseX, mouseY);
            AiImGuiRuntime.get().feedMouseScroll(hAmt, vAmt);
            return true;
        }
        if (popoversRenderer.modelListOpen && popoversRenderer.getPopoverBounds().contains(mouseX, mouseY)) {
            int dir = vAmt > 0 ? -1 : (vAmt < 0 ? 1 : 0);
            if (dir != 0) {
                popoversRenderer.modelListScroll = Math.max(0,
                        Math.min(popoversRenderer.modelListMaxScroll, popoversRenderer.modelListScroll + dir));
            }
            return true;
        }
        if (popoversRenderer.presetPickerOpen && popoversRenderer.getPopoverBounds().contains(mouseX, mouseY)) {
            int dir = vAmt > 0 ? -1 : (vAmt < 0 ? 1 : 0);
            if (dir != 0) {
                popoversRenderer.presetPickerScroll = Math.max(0,
                        Math.min(popoversRenderer.presetPickerMaxScroll, popoversRenderer.presetPickerScroll + dir));
            }
            return true;
        }
        if (popoversRenderer.hasActivePopover) return true;
        HarnessHudState st = HarnessHudState.get();
        if (lastLayout != null && st.isRightDrawerOverlayMode(lastLayout) && st.isCompactRightDrawerOpen()) {
            HudLayoutMetrics.Rect ovRect = HudLayoutMetrics.computeCompactRightDrawerRect(
                    lastLayout.screenW(), lastLayout.screenH(), lastLayout.uiScale());
            if (ovRect.contains(mouseX, mouseY)) {
                st.scrollRightRailBy(vAmt > 0 ? -24 : (vAmt < 0 ? 24 : 0));
            }
            return true;
        }
        if (lastLayout != null && lastLayout.showRightRail() && lastLayout.rightRailRect().contains(mouseX, mouseY)) {
            st.scrollRightRailBy(vAmt > 0 ? -24 : (vAmt < 0 ? 24 : 0));
            return true;
        }
        if (lastLayout != null && lastLayout.centerRect().contains(mouseX, mouseY)) {
            st.scrollBy((int) (vAmt * 26));
            return true;
        }
        return false;
    }

    @Override
    public boolean method_25404(class_11908 keyInput) {
        int key = keyInput.comp_4795();
        boolean ctrl = keyInput.method_74240();
        boolean shift = (keyInput.comp_4797() & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (keyInput.comp_4797() & GLFW.GLFW_MOD_ALT) != 0;
        HarnessHudState st = HarnessHudState.get();

        // Global Ctrl+- / Ctrl+= vector zoom works EVERYWHERE (even with Settings open!)
        if (ctrl && (key == GLFW.GLFW_KEY_EQUAL || key == GLFW.GLFW_KEY_KP_ADD)) {
            st.stepUiScale(1);
            LiuhuiAiHudClient.savePreferences();
            return true;
        }
        if (ctrl && (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_KP_SUBTRACT)) {
            st.stepUiScale(-1);
            LiuhuiAiHudClient.savePreferences();
            return true;
        }

        if (isImGuiActive()) {
            // V5.0: Ctrl+K Global Command Palette & Ctrl+P Pin Mini-Inspector HUD
            if (ctrl && key == GLFW.GLFW_KEY_K) {
                st.toggleCommandPaletteOpen();
                return true;
            }
            if (ctrl && key == GLFW.GLFW_KEY_P) {
                st.togglePinnedMiniHud();
                st.setStatusNotice(st.isPinnedMiniHud()
                        ? HudI18n.t("Mini monitor pinned (visible when HUD is closed)")
                        : HudI18n.t("Mini monitor unpinned"), 2_500L);
                LiuhuiAiHudClient.savePreferences();
                return true;
            }
            // V5.0: Track Left Alt hold for Hold-to-Peek (18% alpha when input isn't focused)
            if (key == GLFW.GLFW_KEY_LEFT_ALT) {
                AiImGuiStudio.setAltPeekHeld(true);
            }
            // HUD P1-17: Escape dismisses command palette / popups / overlay / @ mentions before closing HUD
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                if (AiImGuiStudio.handleEscapeKey(st)) {
                    return true;
                }
                if (st.isCompactRightDrawerOpen()) {
                    st.setCompactRightDrawerOpen(false);
                    return true;
                }
                this.method_25419();
                return true;
            }
            // Real key-down forwarding (paired with real key-up in method_16803!)
            AiImGuiRuntime.get().feedKey(key, true, ctrl, shift, alt);
            return true;
        }

        boolean rightDrawerVisible = st.isRightDrawerActuallyVisible(lastLayout);
        if (st.getPopoverMode() == HarnessHudState.PopoverMode.CREATE_BOT) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { st.setPopoverMode(HarnessHudState.PopoverMode.NONE); return true; }
            if (key == GLFW.GLFW_KEY_TAB) { st.setCreateBotFocusField(st.getCreateBotFocusField() == 0 ? 1 : 0); return true; }
            if (key == GLFW.GLFW_KEY_BACKSPACE) { st.backspaceCreateBotInput(); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (!st.getCreateBotName().trim().isEmpty() && st.getCreateBotStyle().trim().length() >= 4) {
                    playClick(1.25f);
                    HarnessNetworking.sendCreateBot(st.getCreateBotName(), st.getCreateBotStyle());
                    st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
                }
                return true;
            }
            if (ctrl && key == GLFW.GLFW_KEY_V && this.field_22787 != null) {
                String clip = this.field_22787.field_1774.method_1460();
                if (clip != null) st.appendCreateBotInput(clip.replace("\r", "").replace("\n", " "));
                return true;
            }
            return true;
        }

        if (st.getPopoverMode() != HarnessHudState.PopoverMode.NONE
                && st.getPopoverMode() != HarnessHudState.PopoverMode.AGENT_CREATE_TASK) {
            st.routeNonCreateBotKey(key == GLFW.GLFW_KEY_ESCAPE);
            return true;
        }

        if (st.isAgentCreateFocused(rightDrawerVisible)) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { st.exitAgentCreateToTasks(); return true; }
            if (key == GLFW.GLFW_KEY_TAB) {
                int maxField = "ON_LOGIN".equals(st.getTaskTriggerType()) ? 1 : 2;
                st.setTaskFocusField((st.getTaskFocusField() + 1) % (maxField + 1));
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) { st.backspaceTaskInput(); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                playClick(HudFeedAndComposerRenderer.submitCreateAgentTask(st) ? 1.25f : 0.8f);
                return true;
            }
            if (ctrl && key == GLFW.GLFW_KEY_V && this.field_22787 != null) {
                String clip = this.field_22787.field_1774.method_1460();
                if (clip != null) st.appendTaskInput(clip.replace("\r", "").replace("\n", " "));
                return true;
            }
            return true;
        }

        List<HarnessHudState.PersonaItem> suggestions = st.getMentionSuggestions();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            // HUD P1-17: Escape dismisses @ mentions before closing HUD
            if (!suggestions.isEmpty() && st.getPopoverMode() == HarnessHudState.PopoverMode.NONE) {
                int at = st.findActiveMentionStart();
                if (at >= 0) st.setInputDraft(st.getInputDraft().substring(0, at));
                return true;
            }
            if (st.isRightDrawerOverlayMode(lastLayout) && st.isCompactRightDrawerOpen()) {
                st.setCompactRightDrawerOpen(false);
                return true;
            }
            if (st.getPopoverMode() != HarnessHudState.PopoverMode.NONE) {
                st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
                return true;
            }
            this.method_25419();
            return true;
        }

        if (!suggestions.isEmpty() && st.getPopoverMode() == HarnessHudState.PopoverMode.NONE) {
            if (key == GLFW.GLFW_KEY_UP) { st.moveMentionSelection(-1); return true; }
            if (key == GLFW.GLFW_KEY_DOWN) { st.moveMentionSelection(1); return true; }
            if (key == GLFW.GLFW_KEY_TAB || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                int idx = st.getClampedMentionSelectedIdx(suggestions.size());
                st.applyMentionSuggestion(suggestions.get(idx));
                playClick(1.15f);
                return true;
            }
        }

        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (shift) { composerFocused = true; st.appendInput("\n"); }
            else submitDraft();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) { st.backspaceInput(); return true; }
        if (key == GLFW.GLFW_KEY_DELETE) { st.deleteForwardInput(); return true; }
        if (key == GLFW.GLFW_KEY_LEFT) { st.moveCursor(-1); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT) { st.moveCursor(1); return true; }
        if (key == GLFW.GLFW_KEY_HOME) { st.moveCursorHome(); return true; }
        if (key == GLFW.GLFW_KEY_END) { st.moveCursorEnd(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_A) { st.selectAllInput(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_C && this.field_22787 != null) {
            String draft = st.getInputDraft();
            if (!draft.isEmpty()) this.field_22787.field_1774.method_1455(draft);
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_V && this.field_22787 != null) {
            composerFocused = true;
            String clip = this.field_22787.field_1774.method_1460();
            if (clip != null) st.appendInput(clip);
            return true;
        }
        return super.method_25404(keyInput);
    }

    @Override
    public boolean method_16803(class_11908 keyInput) {
        if (isImGuiActive()) {
            int key = keyInput.comp_4795();
            boolean ctrl = keyInput.method_74240();
            boolean shift = (keyInput.comp_4797() & GLFW.GLFW_MOD_SHIFT) != 0;
            boolean alt = (keyInput.comp_4797() & GLFW.GLFW_MOD_ALT) != 0;
            if (key == GLFW.GLFW_KEY_LEFT_ALT) {
                AiImGuiStudio.setAltPeekHeld(false);
            }
            // Forward real key-up event (fixes Shift getting stuck when toggling Sogou/Windows IME!)
            AiImGuiRuntime.get().feedKey(key, false, ctrl, shift, alt);
            return true;
        }
        return super.method_16803(keyInput);
    }

    @Override
    public boolean method_25400(class_11905 charInput) {
        if (charInput.method_74227()) {
            String ch = HarnessHudState.stripVariationSelectors(charInput.method_74226());
            if (isImGuiActive()) {
                AiImGuiRuntime.get().feedChar(ch);
                return true;
            }
            HarnessHudState st = HarnessHudState.get();
            boolean rightDrawerVisible = st.isRightDrawerActuallyVisible(lastLayout);
            if (st.getPopoverMode() == HarnessHudState.PopoverMode.CREATE_BOT) {
                st.appendCreateBotInput(ch);
            } else if (st.getPopoverMode() != HarnessHudState.PopoverMode.NONE
                    && st.getPopoverMode() != HarnessHudState.PopoverMode.AGENT_CREATE_TASK) {
                return true;
            } else if (st.isAgentCreateFocused(rightDrawerVisible)) {
                st.appendTaskInput(ch);
            } else if (st.appendInputIfNoPopover(ch, rightDrawerVisible)) {
                composerFocused = true;
            }
            return true;
        }
        return false;
    }
}
