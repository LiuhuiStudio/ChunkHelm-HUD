package net.liuhui.ai.hud;

import net.minecraft.class_327;
import net.minecraft.class_332;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Renders all floating popovers & modals into a strictly isolated {@code popoverHitBoxes} list
 * so clicks can NEVER bleed through to underlying workspace elements.
 */
public final class HudPopoversRenderer {

    private record ModelListEntry(boolean isHeader, String groupTitle, HarnessHudState.AvailableModelItem model) {}

    public int popoverX, popoverY, popoverW, popoverH;
    public boolean hasActivePopover;

    public int sliderX, sliderY, sliderW, sliderH;
    public boolean sliderVisible;

    public boolean modelListOpen;
    public int modelListScroll;
    public int modelListMaxScroll;
    private boolean pendingAutoScrollModel;

    public boolean presetPickerOpen;
    public int presetPickerScroll;
    public int presetPickerMaxScroll;
    private boolean presetPickerWasOpen;

    public void resetFrame() {
        hasActivePopover = false;
        sliderVisible = false;
        modelListOpen = false;
        presetPickerOpen = false;
    }

    public void markModelListOpened() {
        pendingAutoScrollModel = true;
    }

    public HudLayoutMetrics.Rect getPopoverBounds() {
        return hasActivePopover
                ? new HudLayoutMetrics.Rect(popoverX, popoverY, popoverW, popoverH)
                : HudLayoutMetrics.Rect.EMPTY;
    }

    public void renderActivePopover(
            class_332 ctx,
            class_327 tr,
            HudLayoutMetrics layout,
            int anchorX,
            int anchorY,
            int mouseX,
            int mouseY,
            long now,
            HarnessHudState st,
            List<HudLayoutMetrics.HitBox> popoverHitBoxes,
            Consumer<Float> playClick,
            Runnable startSliderDrag
    ) {
        HarnessHudState.PopoverMode mode = st.getPopoverMode();
        if (mode != HarnessHudState.PopoverMode.PRESET_PICKER) {
            presetPickerWasOpen = false;
        }
        if (mode == HarnessHudState.PopoverMode.NONE) return;
        hasActivePopover = true;

        switch (mode) {
            case THINKING_SLIDER -> renderThinkingSliderPopover(
                    ctx, tr, layout, anchorX, anchorY, mouseX, mouseY, st, popoverHitBoxes, playClick, startSliderDrag);
            case MODEL_LIST -> renderGroupedModelListPopover(
                    ctx, tr, layout, anchorX, anchorY, mouseX, mouseY, st, popoverHitBoxes, playClick);
            case PRESET_PICKER -> renderPresetPickerModal(
                    ctx, tr, layout, mouseX, mouseY, st, popoverHitBoxes, playClick);
            case PLUS_MENU -> renderPlusMenuPopover(
                    ctx, tr, layout, anchorY, mouseX, mouseY, st, popoverHitBoxes, playClick);
            case CREATE_BOT -> renderCreateBotModal(
                    ctx, tr, layout, mouseX, mouseY, now, st, popoverHitBoxes, playClick);
            case SETTINGS -> renderSettingsPopover(
                    ctx, tr, layout, anchorX, anchorY, mouseX, mouseY, st, popoverHitBoxes, playClick);
            default -> hasActivePopover = false;
        }
    }

    private void renderThinkingSliderPopover(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int anchorX, int anchorY, int mouseX, int mouseY,
            HarnessHudState st, List<HudLayoutMetrics.HitBox> hits,
            Consumer<Float> playClick, Runnable startSliderDrag
    ) {
        boolean adjustable = st.isThinkingAdjustable();
        List<String> supStops = st.getActiveSupportedThinking();
        boolean anyTierLocked = false;
        if (adjustable) {
            for (String lv : supStops) {
                if (!st.isThinkingLevelAllowedForUser(lv)) {
                    anyTierLocked = true;
                    break;
                }
            }
        }
        int desiredW = 216;
        int desiredH = adjustable ? (anyTierLocked ? 98 : 84) : 68;
        HudLayoutMetrics.Rect r = HudLayoutMetrics.clampPopover(
                anchorX, anchorY - desiredH, desiredW, desiredH, layout.screenW(), layout.screenH());
        popoverX = r.x();
        popoverY = r.y();
        popoverW = r.w();
        popoverH = r.h();
        CodexChromeRenderer.drawPopoverCard(ctx, popoverX, popoverY, popoverW, popoverH);

        ctx.method_25303(tr, "⚡", popoverX + 12, popoverY + 12, CodexChromeRenderer.COL_MUTED);

        String levelText = adjustable ? HarnessHudState.thinkingLabelCn(st.getSelectedThinking()) : net.liuhui.ai.hud.HudI18n.t("Fixed", "固定推理");
        int lw = tr.method_1727(levelText);
        ctx.method_25303(tr, levelText, popoverX + (popoverW - lw) / 2, popoverY + 10,
                adjustable ? CodexChromeRenderer.COL_BLUE_TEXT : CodexChromeRenderer.COL_MUTED);

        String modelBtn = HudFeedAndComposerRenderer.trim(tr, st.getSelectedModelDisplayLabel(), popoverW - 76) + " >";
        int mbw = Math.min(popoverW - 60, tr.method_1727(modelBtn) + 10);
        int rstX = popoverX + popoverW - 26;
        int mbx = Math.max(popoverX + 26, Math.min(rstX - mbw - 4, popoverX + (popoverW - mbw) / 2));
        boolean mbHov = r.contains(mouseX, mouseY) && inRect(mouseX, mouseY, mbx, popoverY + 22, mbw, 15);
        if (mbHov) CodexChromeRenderer.drawHoverPill(ctx, mbx, popoverY + 22, mbw, 15);
        ctx.method_25303(tr, modelBtn, mbx + 5, popoverY + 25, mbHov ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED);
        hits.add(new HudLayoutMetrics.HitBox(mbx, popoverY + 22, mbw, 15, () -> {
            playClick.accept(1.15f);
            pendingAutoScrollModel = true;
            st.setPopoverMode(HarnessHudState.PopoverMode.MODEL_LIST);
        }));

        boolean rstHov = inRect(mouseX, mouseY, rstX, popoverY + 9, 18, 18);
        if (rstHov) CodexChromeRenderer.drawHoverPill(ctx, rstX, popoverY + 9, 18, 18);
        ctx.method_25303(tr, "↻", rstX + 5, popoverY + 13, rstHov ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED);
        hits.add(new HudLayoutMetrics.HitBox(rstX, popoverY + 9, 18, 18, () -> {
            playClick.accept(1.1f);
            st.resetModelThinkingLocally();
            if (HarnessNetworking.sendSetModelThinking("auto", "low")) {
                st.getThinkingSliderSync().recordExternalSend("auto", "low", System.currentTimeMillis());
            }
        }));

        if (!adjustable) {
            sliderVisible = false;
            String fixedNote = net.liuhui.ai.hud.HudI18n.t("Fixed thinking depth for this model", "当前模型固定推理（不可调档）");
            int fnw = tr.method_1727(fixedNote);
            ctx.method_25303(tr, fixedNote, popoverX + (popoverW - fnw) / 2, popoverY + 47, CodexChromeRenderer.COL_DIM);
            return;
        }

        sliderX = popoverX + 14;
        sliderY = popoverY + 46;
        sliderW = Math.max(80, popoverW - 28);
        sliderH = 18;
        sliderVisible = true;

        int stopCount = supStops.size();
        int selPos = 0;
        for (int i = 0; i < stopCount; i++) {
            if (supStops.get(i).equalsIgnoreCase(st.getSelectedThinking())) {
                selPos = i;
                break;
            }
        }

        CodexChromeRenderer.drawTrackPill(ctx, sliderX, sliderY, sliderW, sliderH);

        int pad = 11;
        int usableW = Math.max(10, sliderW - pad * 2);
        double denom = Math.max(1.0, stopCount - 1.0);
        int thumbCenterX = sliderX + pad + (int) Math.round((selPos / denom) * usableW);

        int fillW = Math.min(sliderW, Math.max(sliderH, (thumbCenterX - sliderX) + 8));
        CodexChromeRenderer.drawBluePill(ctx, sliderX, sliderY, fillW, sliderH);

        for (int i = 0; i < stopCount; i++) {
            String lv = supStops.get(i);
            int cx = sliderX + pad + (int) Math.round((i / denom) * usableW);
            int cy = sliderY + sliderH / 2;
            boolean unlocked = st.isThinkingLevelAllowedForUser(lv);
            if (i != selPos) {
                int dotCol = (i < selPos) ? 0xAA93C5FD : (unlocked ? 0xFF71717A : 0xFF45454A);
                ctx.method_25294(cx - 1, cy - 1, cx + 2, cy + 2, dotCol);
            }
            String slbl = HarnessHudState.thinkingLabelCn(lv) + (unlocked ? "" : "🔒");
            int sw = tr.method_1727(slbl);
            ctx.method_25303(tr, slbl, cx - sw / 2, sliderY + 21,
                    i == selPos ? CodexChromeRenderer.COL_BLUE_TEXT : (unlocked ? CodexChromeRenderer.COL_DIM : 0xFF4A4A52));
        }

        int thumbSize = 20;
        CodexChromeRenderer.drawSliderThumb(ctx, thumbCenterX - thumbSize / 2, sliderY - 1, thumbSize);

        if (anyTierLocked) {
            String hint = net.liuhui.ai.hud.HudI18n.t("🔒 Higher tiers require Builder/Admin permission", "🔒 更高档位需建筑师/管理权限");
            int hw = tr.method_1727(hint);
            ctx.method_25303(tr, hint, popoverX + (popoverW - hw) / 2, sliderY + 35, CodexChromeRenderer.COL_DIM);
        }

        hits.add(new HudLayoutMetrics.HitBox(sliderX - 4, sliderY - 4, sliderW + 8, sliderH + 14, startSliderDrag));
    }

    public void applySliderPosition(double mx, Consumer<Float> playClick) {
        HarnessHudState st = HarnessHudState.get();
        if (!sliderVisible || sliderW <= 0 || !st.isThinkingAdjustable()) return;
        List<String> supStops = st.getActiveSupportedThinking();
        int stopCount = supStops.size();
        if (stopCount <= 1) return;
        int pad = 11;
        int usableW = Math.max(1, sliderW - pad * 2);
        double norm = Math.max(0.0, Math.min(1.0, (mx - (sliderX + pad)) / usableW));
        int listIdx = (int) Math.round(norm * (stopCount - 1.0));
        String prev = st.getSelectedThinking();
        st.selectSupportedStopByIndex(listIdx);
        if (!prev.equals(st.getSelectedThinking())) {
            playClick.accept(1.05f + HarnessHudState.thinkingToStopIndex(st.getSelectedThinking()) * 0.08f);
            st.getThinkingSliderSync().onDragChanged(
                    st.getSelectedModel(), st.getSelectedThinking(), System.currentTimeMillis(),
                    HarnessNetworking::sendSetModelThinking);
        }
    }

    private void renderGroupedModelListPopover(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int anchorX, int anchorY, int mouseX, int mouseY,
            HarnessHudState st, List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        List<HarnessHudState.AvailableModelItem> rawModels = st.getAvailableModels();
        boolean legacyFallback = false;
        if (rawModels.isEmpty() && st.shouldUseLegacyModelFallback()) {
            legacyFallback = true;
            rawModels = List.of(
                    new HarnessHudState.AvailableModelItem("auto", net.liuhui.ai.hud.HudI18n.t("Auto (Legacy)", "自动 (旧版兼容)"), net.liuhui.ai.hud.HudI18n.t("Legacy protocol default", "旧协议兼容默认"), st.getMaxThinking(),
                            List.of("low", "medium", "high"), 128_000, "Auto", "OK", 0, -1)
            );
        }

        if (rawModels.isEmpty()) {
            int desiredW = Math.min(244, layout.screenW() - 12);
            int desiredH = 82;
            HudLayoutMetrics.Rect r = HudLayoutMetrics.clampPopover(
                    anchorX - 16, anchorY - desiredH, desiredW, desiredH, layout.screenW(), layout.screenH());
            popoverX = r.x();
            popoverY = r.y();
            popoverW = r.w();
            popoverH = r.h();
            modelListOpen = false;
            modelListScroll = 0;
            modelListMaxScroll = 0;
            CodexChromeRenderer.drawPopoverCard(ctx, popoverX, popoverY, popoverW, popoverH);

            boolean backHov = inRect(mouseX, mouseY, popoverX + 6, popoverY + 6, 46, 16);
            if (backHov) CodexChromeRenderer.drawHoverPill(ctx, popoverX + 6, popoverY + 6, 46, 16);
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("‹ Thinking", "‹ 思考"), popoverX + 10, popoverY + 10, CodexChromeRenderer.COL_MUTED);
            hits.add(new HudLayoutMetrics.HitBox(popoverX + 6, popoverY + 6, 46, 16, () -> {
                playClick.accept(1.1f);
                st.setPopoverMode(HarnessHudState.PopoverMode.THINKING_SLIDER);
            }));
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Select Model (0)", "选择模型 (0)"), popoverX + 58, popoverY + 10, CodexChromeRenderer.COL_TEXT);
            ctx.method_25294(popoverX + 10, popoverY + 26, popoverX + popoverW - 10, popoverY + 27, CodexChromeRenderer.COL_DIVIDER);

            String emptyTitle = net.liuhui.ai.hud.HudI18n.t("No models available on server", "当前服务端暂无可用模型");
            int ew = tr.method_1727(emptyTitle);
            ctx.method_25303(tr, emptyTitle, popoverX + (popoverW - ew) / 2, popoverY + 40, CodexChromeRenderer.COL_MUTED);
            String emptyHint = net.liuhui.ai.hud.HudI18n.t("Check server provider config or contact an admin", "请检查服务端模型配置或联系管理员");
            int hw = tr.method_1727(emptyHint);
            ctx.method_25303(tr, emptyHint, popoverX + (popoverW - hw) / 2, popoverY + 55, CodexChromeRenderer.COL_DIM);
            return;
        }

        // Group models cleanly in canonical providerGroup order
        Map<String, List<HarnessHudState.AvailableModelItem>> grouped = new LinkedHashMap<>();
        for (String g : HarnessHudState.PROVIDER_GROUP_ORDER) {
            grouped.put(g, new ArrayList<>());
        }
        for (HarnessHudState.AvailableModelItem m : rawModels) {
            grouped.computeIfAbsent(m.providerGroup(), k -> new ArrayList<>()).add(m);
        }

        List<ModelListEntry> rows = new ArrayList<>();
        int selectedRowIdx = -1;
        String activeId = st.getSelectedModel();
        for (Map.Entry<String, List<HarnessHudState.AvailableModelItem>> e : grouped.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            rows.add(new ModelListEntry(true, e.getKey(), null));
            for (HarnessHudState.AvailableModelItem m : e.getValue()) {
                if (m.id().equalsIgnoreCase(activeId)) {
                    selectedRowIdx = rows.size();
                }
                rows.add(new ModelListEntry(false, e.getKey(), m));
            }
        }

        int rowH = 20;
        int headerH = 28;
        int maxAllowedH = Math.max(100, layout.screenH() - 48);
        int maxVisibleRows = Math.max(3, (maxAllowedH - headerH - 18) / rowH);
        int visibleRows = Math.min(rows.size(), maxVisibleRows);
        boolean scrollable = rows.size() > visibleRows;
        modelListMaxScroll = Math.max(0, rows.size() - visibleRows);

        if (pendingAutoScrollModel) {
            pendingAutoScrollModel = false;
            if (selectedRowIdx >= 0) {
                int target = Math.max(0, selectedRowIdx - Math.max(1, visibleRows / 2));
                modelListScroll = Math.max(0, Math.min(modelListMaxScroll, target));
            } else {
                modelListScroll = 0;
            }
        }
        modelListScroll = Math.max(0, Math.min(modelListMaxScroll, modelListScroll));
        modelListOpen = true;

        int footerH = scrollable ? 16 : 6;
        int desiredW = Math.min(268, layout.screenW() - 12);
        int desiredH = headerH + visibleRows * rowH + footerH;
        HudLayoutMetrics.Rect r = HudLayoutMetrics.clampPopover(
                anchorX - 24, anchorY - desiredH, desiredW, desiredH, layout.screenW(), layout.screenH());
        popoverX = r.x();
        popoverY = r.y();
        popoverW = r.w();
        popoverH = r.h();

        CodexChromeRenderer.drawPopoverCard(ctx, popoverX, popoverY, popoverW, popoverH);

        // Header
        boolean backHov = inRect(mouseX, mouseY, popoverX + 6, popoverY + 6, 46, 16);
        if (backHov) CodexChromeRenderer.drawHoverPill(ctx, popoverX + 6, popoverY + 6, 46, 16);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("‹ Thinking", "‹ 思考"), popoverX + 10, popoverY + 10, CodexChromeRenderer.COL_MUTED);
        hits.add(new HudLayoutMetrics.HitBox(popoverX + 6, popoverY + 6, 46, 16, () -> {
            playClick.accept(1.1f);
            st.setPopoverMode(HarnessHudState.PopoverMode.THINKING_SLIDER);
        }));

        String hdrTitle = legacyFallback
                ? net.liuhui.ai.hud.HudI18n.t("Select Model (Legacy)", "选择模型 (兼容)")
                : (net.liuhui.ai.hud.HudI18n.t("Select Model (", "选择模型 (") + rawModels.size() + ")");
        ctx.method_25303(tr, hdrTitle, popoverX + 58, popoverY + 10, CodexChromeRenderer.COL_TEXT);

        if (scrollable) {
            int upX = popoverX + popoverW - 38;
            int dnX = popoverX + popoverW - 20;
            boolean canUp = modelListScroll > 0;
            boolean canDn = modelListScroll < modelListMaxScroll;
            if (canUp && inRect(mouseX, mouseY, upX, popoverY + 6, 16, 16)) {
                CodexChromeRenderer.drawHoverPill(ctx, upX, popoverY + 6, 16, 16);
            }
            if (canDn && inRect(mouseX, mouseY, dnX, popoverY + 6, 16, 16)) {
                CodexChromeRenderer.drawHoverPill(ctx, dnX, popoverY + 6, 16, 16);
            }
            ctx.method_25303(tr, "▲", upX + 4, popoverY + 10, canUp ? CodexChromeRenderer.COL_TEXT : 0xFF45454A);
            ctx.method_25303(tr, "▼", dnX + 4, popoverY + 10, canDn ? CodexChromeRenderer.COL_TEXT : 0xFF45454A);
            if (canUp) {
                hits.add(new HudLayoutMetrics.HitBox(upX, popoverY + 6, 16, 16, () -> {
                    playClick.accept(1.05f);
                    modelListScroll = Math.max(0, modelListScroll - 1);
                }));
            }
            if (canDn) {
                hits.add(new HudLayoutMetrics.HitBox(dnX, popoverY + 6, 16, 16, () -> {
                    playClick.accept(1.05f);
                    modelListScroll = Math.min(modelListMaxScroll, modelListScroll + 1);
                }));
            }
        }
        ctx.method_25294(popoverX + 10, popoverY + headerH - 2, popoverX + popoverW - 10, popoverY + headerH - 1, CodexChromeRenderer.COL_DIVIDER);

        int y = popoverY + headerH + 1;
        int rowRightPad = scrollable ? 14 : 10;
        for (int i = 0; i < visibleRows; i++) {
            int idx = modelListScroll + i;
            if (idx >= rows.size()) break;
            ModelListEntry entry = rows.get(idx);
            if (entry.isHeader()) {
                String hdr = "─ " + entry.groupTitle() + " ─";
                ctx.method_25303(tr, hdr, popoverX + 10, y + 6, CodexChromeRenderer.COL_DIM);
                ctx.method_25294(popoverX + 14 + tr.method_1727(hdr), y + 10,
                        popoverX + popoverW - rowRightPad - 4, y + 11, 0xFF2E2E32);
                y += rowH;
                continue;
            }
            HarnessHudState.AvailableModelItem m = entry.model();
            boolean active = m.id().equalsIgnoreCase(activeId);
            boolean hov = inRect(mouseX, mouseY, popoverX + 6, y, popoverW - rowRightPad - 2, rowH - 1);
            if (active || hov) {
                CodexChromeRenderer.drawHoverPill(ctx, popoverX + 6, y, popoverW - rowRightPad - 2, rowH - 1);
            }

            // Health status dot + compact badge
            int dotCol = switch (m.healthStatus()) {
                case "OK" -> CodexChromeRenderer.COL_EMERALD;
                case "COOLDOWN" -> CodexChromeRenderer.COL_AMBER;
                default -> CodexChromeRenderer.COL_RED;
            };
            ctx.method_25294(popoverX + 11, y + 7, popoverX + 16, y + 12, dotCol);

            String statusTag = switch (m.healthStatus()) {
                case "OK" -> m.latencyMs() > 0 ? (m.latencyMs() + "ms") : "";
                case "COOLDOWN" -> (m.cooldownSec() > 0 ? (net.liuhui.ai.hud.HudI18n.t("Cooldown", "冷却") + m.cooldownSec() + "s") : net.liuhui.ai.hud.HudI18n.t("Cooldown", "冷却中"));
                case "UNCONFIGURED" -> net.liuhui.ai.hud.HudI18n.t("Unconfigured", "未配置");
                default -> net.liuhui.ai.hud.HudI18n.t("Error", "异常");
            };
            int statusCol = switch (m.healthStatus()) {
                case "OK" -> CodexChromeRenderer.COL_DIM;
                case "COOLDOWN" -> CodexChromeRenderer.COL_AMBER;
                default -> CodexChromeRenderer.COL_RED;
            };
            String rightTag = !statusTag.isEmpty() ? statusTag
                    : ((m.supportedThinking().size() <= 1) ? net.liuhui.ai.hud.HudI18n.t("Fixed", "固定") : ("≤" + HarnessHudState.thinkingLabelCn(m.maxThinking())));
            int rw = tr.method_1727(rightTag);
            ctx.method_25303(tr, rightTag, popoverX + popoverW - rw - rowRightPad, y + 6, statusCol);

            int nameMaxW = Math.max(40, popoverW - rowRightPad - rw - 32);
            ctx.method_25303(tr, HudFeedAndComposerRenderer.trim(tr, m.label(), nameMaxW),
                    popoverX + 20, y + 6,
                    active ? CodexChromeRenderer.COL_BLUE_TEXT : CodexChromeRenderer.COL_TEXT);

            String targetId = m.id();
            hits.add(new HudLayoutMetrics.HitBox(popoverX + 6, y, popoverW - rowRightPad - 2, rowH - 1, () -> {
                playClick.accept(1.2f);
                st.selectModelLocally(targetId);
                if (HarnessNetworking.sendSetModelThinking(st.getSelectedModel(), st.getSelectedThinking())) {
                    st.getThinkingSliderSync().recordExternalSend(
                            st.getSelectedModel(), st.getSelectedThinking(), System.currentTimeMillis());
                }
                st.setPopoverMode(HarnessHudState.PopoverMode.THINKING_SLIDER);
            }));
            y += rowH;
        }

        if (scrollable) {
            int trackX = popoverX + popoverW - 6;
            int trackY = popoverY + headerH + 2;
            int trackH = visibleRows * rowH - 4;
            int thumbH = Math.max(16, Math.round(trackH * (visibleRows / (float) rows.size())));
            int thumbY = trackY + Math.round((trackH - thumbH) * (modelListScroll / (float) Math.max(1, modelListMaxScroll)));
            ctx.method_25294(trackX, thumbY, trackX + 2, thumbY + thumbH, 0x8893C5FD);

            String hint = net.liuhui.ai.hud.HudI18n.t("↕ Scroll · ", "↕ 滚轮翻页 · ") + (modelListScroll + 1) + "-" + Math.min(rows.size(), modelListScroll + visibleRows) + "/" + rows.size();
            int hw = tr.method_1727(hint);
            ctx.method_25303(tr, hint, popoverX + (popoverW - hw) / 2, popoverY + headerH + visibleRows * rowH + 3,
                    CodexChromeRenderer.COL_DIM);
        }
    }

    private void renderPresetPickerModal(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int mouseX, int mouseY, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        List<HarnessHudState.PersonaItem> builtins = st.getPersonas();
        if (!presetPickerWasOpen) {
            presetPickerWasOpen = true;
            presetPickerScroll = 0;
        }
        HudLayoutMetrics.PresetPickerLayout pl = HudLayoutMetrics.computePresetPickerLayout(
                layout.screenW(), layout.screenH(),
                layout.centerRect().x(), layout.centerRect().w(),
                builtins.size(), presetPickerScroll);
        HudLayoutMetrics.Rect r = pl.bounds();
        popoverX = r.x();
        popoverY = r.y();
        popoverW = r.w();
        popoverH = r.h();
        presetPickerOpen = true;
        presetPickerMaxScroll = pl.maxScroll();
        presetPickerScroll = pl.clampedScroll();
        boolean scrollable = pl.maxScroll() > 0;

        ctx.method_25294(0, 0, layout.screenW(), layout.screenH(), 0x55000000);
        CodexChromeRenderer.drawPopoverCard(ctx, popoverX, popoverY, popoverW, popoverH);

        int titleMaxW = scrollable ? (popoverW - 76) : (popoverW - 44);
        ctx.method_25303(tr, HudFeedAndComposerRenderer.trim(tr, net.liuhui.ai.hud.HudI18n.t("Built-in Personas", "选择官方预设"), titleMaxW), popoverX + 12, popoverY + 12, CodexChromeRenderer.COL_TEXT);

        if (scrollable) {
            int upX = popoverX + popoverW - 58;
            int dnX = popoverX + popoverW - 40;
            boolean canUp = presetPickerScroll > 0;
            boolean canDn = presetPickerScroll < presetPickerMaxScroll;
            if (canUp && inRect(mouseX, mouseY, upX, popoverY + 8, 16, 16)) {
                CodexChromeRenderer.drawHoverPill(ctx, upX, popoverY + 8, 16, 16);
            }
            if (canDn && inRect(mouseX, mouseY, dnX, popoverY + 8, 16, 16)) {
                CodexChromeRenderer.drawHoverPill(ctx, dnX, popoverY + 8, 16, 16);
            }
            ctx.method_25303(tr, "▲", upX + 4, popoverY + 12, canUp ? CodexChromeRenderer.COL_TEXT : 0xFF45454A);
            ctx.method_25303(tr, "▼", dnX + 4, popoverY + 12, canDn ? CodexChromeRenderer.COL_TEXT : 0xFF45454A);
            if (canUp) {
                hits.add(new HudLayoutMetrics.HitBox(upX, popoverY + 8, 16, 16, () -> {
                    playClick.accept(1.05f);
                    presetPickerScroll = Math.max(0, presetPickerScroll - 1);
                }));
            }
            if (canDn) {
                hits.add(new HudLayoutMetrics.HitBox(dnX, popoverY + 8, 16, 16, () -> {
                    playClick.accept(1.05f);
                    presetPickerScroll = Math.min(presetPickerMaxScroll, presetPickerScroll + 1);
                }));
            }
        }

        int cx = popoverX + popoverW - 22;
        boolean cHov = inRect(mouseX, mouseY, cx, popoverY + 8, 16, 16);
        if (cHov) CodexChromeRenderer.drawHoverPill(ctx, cx, popoverY + 8, 16, 16);
        ctx.method_25303(tr, "×", cx + 5, popoverY + 12, CodexChromeRenderer.COL_MUTED);
        hits.add(new HudLayoutMetrics.HitBox(cx, popoverY + 8, 16, 16, () -> st.setPopoverMode(HarnessHudState.PopoverMode.NONE)));
        ctx.method_25294(popoverX + 12, popoverY + 29, popoverX + popoverW - 12, popoverY + 30, CodexChromeRenderer.COL_DIVIDER);

        int cols = pl.cols();
        int cellW = pl.cellW();
        int rowStep = pl.rowH() + pl.rowGap();
        int startY = popoverY + pl.headerH();
        int startIdx = presetPickerScroll * cols;
        int endIdx = Math.min(builtins.size(), (presetPickerScroll + pl.visibleRows()) * cols);
        for (int i = startIdx; i < endIdx; i++) {
            HarnessHudState.PersonaItem p = builtins.get(i);
            int rel = i - startIdx;
            int col = rel % cols;
            int visRow = rel / cols;
            int bx = popoverX + 12 + col * (cellW + 6);
            int by = startY + visRow * rowStep;
            boolean active = p.id().equals(st.getActivePersonaId());
            boolean hov = inRect(mouseX, mouseY, bx, by, cellW, pl.rowH());
            if (active || hov) CodexChromeRenderer.drawHoverPill(ctx, bx, by, cellW, pl.rowH());
            else CodexChromeRenderer.drawSubtlePill(ctx, bx, by, cellW, pl.rowH());
            CodexChromeRenderer.drawAvatar(ctx, p.id(), bx + 6, by + 6, 18);
            ctx.method_25303(tr, HudFeedAndComposerRenderer.trim(tr, p.name(), cellW - 34), bx + 28, by + 5,
                    active ? CodexChromeRenderer.COL_BLUE_TEXT : CodexChromeRenderer.COL_TEXT);
            ctx.method_25303(tr, HudFeedAndComposerRenderer.trim(tr, p.desc(), cellW - 34), bx + 28, by + 17, CodexChromeRenderer.COL_DIM);
            HarnessHudState.PersonaItem chosen = p;
            hits.add(new HudLayoutMetrics.HitBox(bx, by, cellW, pl.rowH(), () -> {
                playClick.accept(1.2f);
                HarnessNetworking.sendSwitchPersona(chosen);
                st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
            }));
        }

        if (scrollable) {
            int trackX = popoverX + popoverW - 7;
            int trackY = startY;
            int trackH = Math.max(20, pl.visibleRows() * rowStep - pl.rowGap());
            int thumbH = Math.max(14, Math.round(trackH * (pl.visibleRows() / (float) pl.totalRows())));
            int thumbY = trackY + Math.round((trackH - thumbH) * (presetPickerScroll / (float) Math.max(1, presetPickerMaxScroll)));
            ctx.method_25294(trackX, trackY, trackX + 2, trackY + trackH, 0x33FFFFFF);
            ctx.method_25294(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xAA93C5FD);
        }

        int footY = popoverY + popoverH - 24;
        boolean canCreate = st.canCreateCustomBot();
        int curBots = st.getCustomPersonas().size();
        int botCap = st.getCustomPersonaCap();
        boolean newBotHov = canCreate && inRect(mouseX, mouseY, popoverX + 12, footY, popoverW - 24, 18);
        if (newBotHov) CodexChromeRenderer.drawHoverPill(ctx, popoverX + 12, footY, popoverW - 24, 18);
        String footLbl = canCreate
                ? (net.liuhui.ai.hud.HudI18n.t("＋ New Custom Persona (", "＋ 新建自定义风格 (") + curBots + "/" + botCap + ")")
                : (net.liuhui.ai.hud.HudI18n.t("Custom persona limit reached (", "自定义风格已达上限 (") + curBots + "/" + botCap + ")");
        int fw = tr.method_1727(footLbl);
        ctx.method_25303(tr, footLbl, popoverX + (popoverW - fw) / 2, footY + 5,
                canCreate ? CodexChromeRenderer.COL_BLUE_TEXT : CodexChromeRenderer.COL_DIM);
        if (canCreate) {
            hits.add(new HudLayoutMetrics.HitBox(popoverX + 12, footY, popoverW - 24, 18, () -> {
                playClick.accept(1.15f);
                st.resetCreateBotForm();
                st.setPopoverMode(HarnessHudState.PopoverMode.CREATE_BOT);
            }));
        }
    }

    private void renderPlusMenuPopover(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int anchorY, int mouseX, int mouseY, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int desiredW = 172;
        boolean showApprovalToggle = st.getUiMode() != HarnessHudState.UiMode.CHAT;
        int desiredH = showApprovalToggle ? 126 : 106;
        HudLayoutMetrics.Rect r = HudLayoutMetrics.clampPopover(
                layout.contentX() + 4, anchorY - desiredH, desiredW, desiredH, layout.screenW(), layout.screenH());
        popoverX = r.x();
        popoverY = r.y();
        popoverW = r.w();
        popoverH = r.h();
        CodexChromeRenderer.drawPopoverCard(ctx, popoverX, popoverY, popoverW, popoverH);

        int y = popoverY + 8;
        if (showApprovalToggle) {
            String modeToggleLbl = st.isApprovalMode() ? net.liuhui.ai.hud.HudI18n.t("🛡 Mode: Plan Approval", "🛡 权限：帮我批准") : net.liuhui.ai.hud.HudI18n.t("🔒 Mode: Read-Only", "🔒 权限：只读问答");
            y = drawMenuRow(ctx, tr, popoverX + 6, y, popoverW - 12, modeToggleLbl, mouseX, mouseY, hits, () -> {
                playClick.accept(1.1f);
                st.toggleApprovalMode();
                st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
            });
        }
        y = drawMenuRow(ctx, tr, popoverX + 6, y, popoverW - 12, net.liuhui.ai.hud.HudI18n.t("✎ New Chat", "✎ 开启新聊天"), mouseX, mouseY, hits, () -> {
            playClick.accept(1.15f);
            HarnessHudState.triggerNewChat(st, HarnessNetworking::sendNewChat);
            st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
        });
        y = drawMenuRow(ctx, tr, popoverX + 6, y, popoverW - 12, net.liuhui.ai.hud.HudI18n.t("✦ Switch Persona", "✦ 切换预设风格"), mouseX, mouseY, hits, () -> {
            playClick.accept(1.15f);
            st.setPopoverMode(HarnessHudState.PopoverMode.PRESET_PICKER);
        });
        y = drawMenuRow(ctx, tr, popoverX + 6, y, popoverW - 12, net.liuhui.ai.hud.HudI18n.t("＋ New Custom Persona", "＋ 新建自定义风格"), mouseX, mouseY, hits, () -> {
            playClick.accept(1.15f);
            st.resetCreateBotForm();
            st.setPopoverMode(HarnessHudState.PopoverMode.CREATE_BOT);
        });
        drawMenuRow(ctx, tr, popoverX + 6, y, popoverW - 12, net.liuhui.ai.hud.HudI18n.t("↻ Refresh Server Status", "↻ 刷新服务器状态"), mouseX, mouseY, hits, () -> {
            playClick.accept(1.15f);
            HarnessNetworking.sendRefreshOverview();
            st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
        });
    }

    private int drawMenuRow(
            class_332 ctx, class_327 tr, int x, int y, int w, String label,
            int mouseX, int mouseY, List<HudLayoutMetrics.HitBox> hits, Runnable onClick
    ) {
        if (inRect(mouseX, mouseY, x, y, w, 20)) {
            CodexChromeRenderer.drawHoverPill(ctx, x, y, w, 20);
        }
        ctx.method_25303(tr, label, x + 8, y + 6, CodexChromeRenderer.COL_TEXT);
        hits.add(new HudLayoutMetrics.HitBox(x, y, w, 20, onClick));
        return y + 22;
    }

    private void renderCreateBotModal(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int desiredW = Math.min(310, layout.screenW() - 20);
        int desiredH = 148;
        HudLayoutMetrics.Rect r = HudLayoutMetrics.clampPopover(
                (layout.screenW() - desiredW) / 2, (layout.screenH() - desiredH) / 2,
                desiredW, desiredH, layout.screenW(), layout.screenH());
        popoverX = r.x();
        popoverY = r.y();
        popoverW = r.w();
        popoverH = r.h();

        ctx.method_25294(0, 0, layout.screenW(), layout.screenH(), 0x66000000);
        CodexChromeRenderer.drawPopoverCard(ctx, popoverX, popoverY, popoverW, popoverH);

        ctx.method_25303(tr, HudI18n.t("New Custom Persona", "新建自定义风格"), popoverX + 14, popoverY + 12, CodexChromeRenderer.COL_TEXT);
        int cx = popoverX + popoverW - 24;
        hits.add(new HudLayoutMetrics.HitBox(cx, popoverY + 8, 16, 16, () -> st.setPopoverMode(HarnessHudState.PopoverMode.NONE)));
        ctx.method_25303(tr, "×", cx + 5, popoverY + 12, CodexChromeRenderer.COL_MUTED);

        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Name (max 16 chars)", "名称 (最多16字)"), popoverX + 14, popoverY + 32, CodexChromeRenderer.COL_MUTED);
        int f1Y = popoverY + 44;
        boolean f1Act = st.getCreateBotFocusField() == 0;
        CodexChromeRenderer.drawSubtlePill(ctx, popoverX + 14, f1Y, popoverW - 28, 20);
        if (f1Act) ctx.method_25294(popoverX + 16, f1Y + 19, popoverX + popoverW - 16, f1Y + 20, CodexChromeRenderer.COL_BLUE);
        String nText = st.getCreateBotName();
        String nShow = nText.isEmpty() ? net.liuhui.ai.hud.HudI18n.t("e.g. Medieval Architect", "例如：小猫建筑搭子") : nText + (f1Act && (now / 500L) % 2 == 0 ? "|" : "");
        ctx.method_25303(tr, HudFeedAndComposerRenderer.trim(tr, nShow, popoverW - 40), popoverX + 20, f1Y + 6,
                nText.isEmpty() ? CodexChromeRenderer.COL_DIM : CodexChromeRenderer.COL_TEXT);
        hits.add(new HudLayoutMetrics.HitBox(popoverX + 14, f1Y, popoverW - 28, 20, () -> st.setCreateBotFocusField(0)));

        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Style description (min 4 chars)", "语气与性格描述 (至少4字)"), popoverX + 14, popoverY + 72, CodexChromeRenderer.COL_MUTED);
        int f2Y = popoverY + 84;
        boolean f2Act = st.getCreateBotFocusField() == 1;
        CodexChromeRenderer.drawSubtlePill(ctx, popoverX + 14, f2Y, popoverW - 28, 24);
        if (f2Act) ctx.method_25294(popoverX + 16, f2Y + 23, popoverX + popoverW - 16, f2Y + 24, CodexChromeRenderer.COL_BLUE);
        String sText = st.getCreateBotStyle();
        String sShow = sText.isEmpty() ? net.liuhui.ai.hud.HudI18n.t("e.g. Concise builder focused on stone palettes and lighting", "例如：温柔细致，擅长古建配色与路网推荐") : sText + (f2Act && (now / 500L) % 2 == 0 ? "|" : "");
        ctx.method_25303(tr, HudFeedAndComposerRenderer.trimTail(tr, sShow, popoverW - 40), popoverX + 20, f2Y + 8,
                sText.isEmpty() ? CodexChromeRenderer.COL_DIM : CodexChromeRenderer.COL_TEXT);
        hits.add(new HudLayoutMetrics.HitBox(popoverX + 14, f2Y, popoverW - 28, 24, () -> st.setCreateBotFocusField(1)));

        int subW = 84;
        int subX = popoverX + popoverW - subW - 14;
        int subY = popoverY + 118;
        boolean ready = !nText.trim().isEmpty() && sText.trim().length() >= 4;
        if (ready) CodexChromeRenderer.drawBluePill(ctx, subX, subY, subW, 20);
        else CodexChromeRenderer.drawSubtlePill(ctx, subX, subY, subW, 20);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Create & Activate", "创建并启用"), subX + 12, subY + 6, ready ? 0xFFFFFFFF : CodexChromeRenderer.COL_DIM);
        hits.add(new HudLayoutMetrics.HitBox(subX, subY, subW, 20, () -> {
            if (ready) {
                playClick.accept(1.25f);
                HarnessNetworking.sendCreateBot(st.getCreateBotName(), st.getCreateBotStyle());
                st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
            }
        }));
    }

    private void renderSettingsPopover(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int anchorX, int anchorY, int mouseX, int mouseY,
            HarnessHudState st, List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int desiredW = 224;
        int desiredH = 176;
        int railRight = layout.iconRailRect().isEmpty() ? 10 : (layout.iconRailRect().right() + 6);
        HudLayoutMetrics.Rect r = HudLayoutMetrics.clampPopover(
                railRight, layout.screenH() - desiredH - 8, desiredW, desiredH, layout.screenW(), layout.screenH());
        popoverX = r.x();
        popoverY = r.y();
        popoverW = r.w();
        popoverH = r.h();
        CodexChromeRenderer.drawPopoverCard(ctx, popoverX, popoverY, popoverW, popoverH);

        // Header
        ctx.method_25303(tr, HudI18n.t("⚙ Settings", net.liuhui.ai.hud.HudI18n.t("⚙ Settings", "⚙ 界面设置")), popoverX + 12, popoverY + 10, CodexChromeRenderer.COL_TEXT);
        int cx = popoverX + popoverW - 22;
        if (inRect(mouseX, mouseY, cx, popoverY + 6, 16, 16)) CodexChromeRenderer.drawHoverPill(ctx, cx, popoverY + 6, 16, 16);
        ctx.method_25303(tr, "×", cx + 5, popoverY + 10, CodexChromeRenderer.COL_MUTED);
        hits.add(new HudLayoutMetrics.HitBox(cx, popoverY + 6, 16, 16, () -> st.setPopoverMode(HarnessHudState.PopoverMode.NONE)));
        ctx.method_25294(popoverX + 10, popoverY + 26, popoverX + popoverW - 10, popoverY + 27, CodexChromeRenderer.COL_DIVIDER);

        // Row 1: Global uiScale
        int r1Y = popoverY + 34;
        ctx.method_25303(tr, HudI18n.t("UI Scale ", net.liuhui.ai.hud.HudI18n.t("UI Scale ", "界面缩放 ")) + st.getUiScalePercent() + "%", popoverX + 12, r1Y + 4, CodexChromeRenderer.COL_MUTED);
        int plusX = popoverX + popoverW - 30;
        int minusX = plusX - 22;
        drawSettingsBtn(ctx, tr, minusX, r1Y, 18, 16, "-", mouseX, mouseY, CodexChromeRenderer.COL_TEXT, hits, () -> {
            playClick.accept(1.0f);
            st.stepUiScale(-1);
            LiuhuiAiHudClient.savePreferences();
        });
        drawSettingsBtn(ctx, tr, plusX, r1Y, 18, 16, "+", mouseX, mouseY, CodexChromeRenderer.COL_TEXT, hits, () -> {
            playClick.accept(1.15f);
            st.stepUiScale(1);
            LiuhuiAiHudClient.savePreferences();
        });

        // Row 2: Sound toggle
        int r2Y = popoverY + 56;
        boolean snd = st.isSoundEnabled();
        ctx.method_25303(tr, HudI18n.t("Sound", net.liuhui.ai.hud.HudI18n.t("Sound", "提示音效")), popoverX + 12, r2Y + 4, CodexChromeRenderer.COL_MUTED);
        drawSettingsBtn(ctx, tr, popoverX + popoverW - 44, r2Y, 32, 16, snd ? HudI18n.t("On", net.liuhui.ai.hud.HudI18n.t("On", "开")) : HudI18n.t("Off", net.liuhui.ai.hud.HudI18n.t("Off", "关")),
                mouseX, mouseY, snd ? CodexChromeRenderer.COL_EMERALD : CodexChromeRenderer.COL_DIM, hits, () -> {
                    boolean next = st.toggleSoundEnabled();
                    LiuhuiAiHudClient.savePreferences();
                    if (next) playClick.accept(1.15f);
                });

        // Row 3: 429 auto-fallback toggle
        int r3Y = popoverY + 78;
        boolean supportsV12 = st.supportsV12();
        boolean af = st.isAutoFallback();
        String afLbl = !supportsV12 ? "v1.2" : (af ? HudI18n.t("On", net.liuhui.ai.hud.HudI18n.t("On", "开")) : HudI18n.t("Off", net.liuhui.ai.hud.HudI18n.t("Off", "关")));
        ctx.method_25303(tr, HudI18n.t("429 Auto-Fallback", net.liuhui.ai.hud.HudI18n.t("429 Auto-Fallback", "429 自动切模")), popoverX + 12, r3Y + 4,
                supportsV12 ? CodexChromeRenderer.COL_MUTED : 0xFF52525B);
        drawSettingsBtn(ctx, tr, popoverX + popoverW - 44, r3Y, 32, 16, afLbl,
                mouseX, mouseY,
                !supportsV12 ? 0xFF52525B : (af ? CodexChromeRenderer.COL_BLUE_TEXT : CodexChromeRenderer.COL_DIM),
                hits, () -> {
                    if (!st.supportsV12()) {
                        playClick.accept(0.85f);
                        st.setStatusNotice(st.getUnsupportedReasonLabel(2) + HudI18n.t("; auto-fallback unsupported", net.liuhui.ai.hud.HudI18n.t("; auto-fallback unsupported", "，不支持自动切模")), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                        return;
                    }
                    boolean next = !st.isAutoFallback();
                    if (HarnessNetworking.sendSetAutoFallback(next)) {
                        st.setAutoFallback(next);
                        playClick.accept(next ? 1.15f : 0.95f);
                    } else {
                        playClick.accept(0.85f);
                        st.setStatusNotice(HudI18n.t("Setting not sent; check connection", net.liuhui.ai.hud.HudI18n.t("Setting not sent; check connection", "设置未发送，请检查连接")), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                    }
                });

        // Row 3b: Language toggle (Auto + 10 bundled languages)
        int rLangY = popoverY + 100;
        ctx.method_25303(tr, HudI18n.tr("settings.language_short"), popoverX + 12, rLangY + 4, CodexChromeRenderer.COL_MUTED);
        drawSettingsBtn(ctx, tr, popoverX + popoverW - 68, rLangY, 56, 16, HudI18n.langToggleLabel(HudI18n.getMode()),
                mouseX, mouseY, CodexChromeRenderer.COL_BLUE_TEXT, hits, () -> {
                    playClick.accept(1.1f);
                    HudI18n.setMode(HudI18n.getMode().next());
                    LiuhuiAiHudClient.savePreferences();
                });

        // Row 4: Switch back to V5 Desktop ImGui Studio
        int r4Y = popoverY + 123;
        int imBtnW = popoverW - 24;
        drawSettingsBtn(ctx, tr, popoverX + 12, r4Y, imBtnW, 18, HudI18n.t("✦ Switch to ImGui Studio", net.liuhui.ai.hud.HudI18n.t("✦ Switch to ImGui Studio", "✦ 切回桌面级 ImGui 工作室")), mouseX, mouseY,
                CodexChromeRenderer.COL_BLUE_TEXT, hits, () -> {
                    playClick.accept(1.2f);
                    st.setUseImGui(true);
                    st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
                    st.setStatusNotice(HudI18n.t("Switched to Desktop ImGui Studio", net.liuhui.ai.hud.HudI18n.t("Switched to ImGui Studio", "已切回桌面级 ImGui 工作室")), 2_500L);
                    LiuhuiAiHudClient.savePreferences();
                });

        // Row 5: Reset scale ONLY
        int r5Y = popoverY + 148;
        int rstW = 92;
        int rstX = popoverX + (popoverW - rstW) / 2;
        boolean isDefault = Math.abs(st.getUiScale() - HudPreferencesStore.DEFAULT_UI_SCALE) < 0.01f;
        drawSettingsBtn(ctx, tr, rstX, r5Y, rstW, 18, HudI18n.t("Reset Scale", net.liuhui.ai.hud.HudI18n.t("Reset Scale", "重置默认缩放")), mouseX, mouseY,
                isDefault ? CodexChromeRenderer.COL_DIM : CodexChromeRenderer.COL_MUTED, hits, () -> {
                    playClick.accept(1.1f);
                    st.setUiScale(HudPreferencesStore.DEFAULT_UI_SCALE);
                    st.setChatFontScale(1.00f);
                    LiuhuiAiHudClient.savePreferences();
                });
    }

    private void drawSettingsBtn(
            class_332 ctx, class_327 tr, int x, int y, int w, int h, String label,
            int mouseX, int mouseY, int color, List<HudLayoutMetrics.HitBox> hits, Runnable onClick
    ) {
        if (inRect(mouseX, mouseY, x, y, w, h)) CodexChromeRenderer.drawHoverPill(ctx, x, y, w, h);
        else CodexChromeRenderer.drawSubtlePill(ctx, x, y, w, h);
        int lw = tr.method_1727(label);
        ctx.method_25303(tr, label, x + Math.max(2, (w - lw) / 2), y + (h - 8) / 2, color);
        hits.add(new HudLayoutMetrics.HitBox(x, y, w, h, onClick));
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
