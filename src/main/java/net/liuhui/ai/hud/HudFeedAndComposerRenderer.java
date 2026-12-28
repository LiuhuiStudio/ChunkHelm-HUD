package net.liuhui.ai.hud;

import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * V3.0 Muse + Antigravity + Codex renderer:
 *  - Ultra-slim far-left Muse icon rail (✦ Agent first slot + unread badge, Chat, Harness, History, New, Settings)
 *  - Collapsible History Drawer (collapsed by default, relative age, 2-click delete, Persona Style switcher)
 *  - Minimalist Top Bar (zero A-/A+/auto-fallback clutter)
 *  - Slimmed Center Feed: right-aligned dark user pills, open typography assistant replies,
 *    collapsible real-step thinking summary, live shimmer thinking card, and Agent inline decision pills
 *  - Mode-specific Right Drawer: Agent Profile & Schedule Drawer | Harness Inspector (3-point cohesive motion)
 *  - Bottom Composer with Codex Model & Thinking triggers + red ■ Stop button while busy
 */
public final class HudFeedAndComposerRenderer {

    public record WrappedLine(int startIdx, int endIdx, String text) {}

    // Cached multi-line composer layout for accurate mouse click-to-caret placement
    public List<WrappedLine> lastComposerVisibleLines = List.of();
    public int lastComposerTextX;
    public int lastComposerTextY;
    public int lastComposerLineStep = 10;
    public float lastComposerFontScale = 1.0f;

    // Popover anchor returned by composer render
    public int popoverAnchorX;
    public int popoverAnchorY;

    // Deferred crisp tooltip for far-left icon rail
    private String pendingTooltipText;
    private int pendingTooltipX;
    private int pendingTooltipY;

    public void resetTooltip() {
        pendingTooltipText = null;
    }

    public void renderPendingTooltip(class_332 ctx, class_327 tr, int screenW, int screenH) {
        if (pendingTooltipText == null || pendingTooltipText.isBlank()) return;
        int tw = tr.method_1727(pendingTooltipText) + 10;
        int th = 15;
        int tx = Math.max(4, Math.min(screenW - tw - 4, pendingTooltipX));
        int ty = Math.max(4, Math.min(screenH - th - 4, pendingTooltipY));
        CodexChromeRenderer.drawBorderedBox(ctx, tx, ty, tw, th, 0xF5202026, 0xFF3E3E48);
        ctx.method_25303(tr, pendingTooltipText, tx + 5, ty + 4, CodexChromeRenderer.COL_TEXT);
    }

    // =========================================================================
    // 1. Far-Left Ultra-Slim Muse Icon Rail
    // =========================================================================

    public void renderIconRail(
            class_332 ctx, class_327 tr, class_310 client,
            HudLayoutMetrics layout, int mouseX, int mouseY,
            HarnessHudState st, List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        HudLayoutMetrics.Rect r = layout.iconRailRect();
        if (r.isEmpty()) return;
        int rx = r.x(), rw = r.w(), sh = r.h();
        float s = layout.uiScale();
        int btnSz = Math.max(22, Math.min(rw - 8, Math.round(28 * s)));
        int bx = rx + (rw - btnSz) / 2;
        int gap = Math.max(4, Math.round(6 * s));

        ctx.method_25294(rx, 0, rx + rw, sh, CodexChromeRenderer.COL_RAIL);
        ctx.method_25294(rx + rw - 1, 0, rx + rw, sh, CodexChromeRenderer.COL_DIVIDER);

        int y = Math.max(6, Math.round(8 * s));

        // Slot 1 (TOP-LEFT FIRST): ✦ Agent (with live unread badge!)
        boolean agentAct = st.getUiMode() == HarnessHudState.UiMode.AGENT;
        y = drawIconRailBtn(ctx, tr, bx, y, btnSz, "✦", net.liuhui.ai.hud.HudI18n.t("Personal Agent", "私人代理"),
                agentAct, CodexChromeRenderer.COL_AGENT_ACCENT, st.getAgentUnreadCount(),
                mouseX, mouseY, rx + rw + 4, hits, () -> {
                    playClick.accept(1.15f);
                    HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.AGENT);
                    LiuhuiAiHudClient.savePreferences();
                    if (st.supportsV13()) {
                        HarnessNetworking.sendAgentList();
                        if (st.getAgentUnreadCount() > 0) HarnessNetworking.sendAgentMarkRead();
                    }
                });
        y += gap;

        // Slot 2: 💬 Chat (pure conversational mode)
        boolean chatAct = st.getUiMode() == HarnessHudState.UiMode.CHAT;
        y = drawIconRailBtn(ctx, tr, bx, y, btnSz, "○", net.liuhui.ai.hud.HudI18n.t("Chat", "对话"),
                chatAct, CodexChromeRenderer.COL_CHAT_ACCENT, 0,
                mouseX, mouseY, rx + rw + 4, hits, () -> {
                    playClick.accept(1.1f);
                    HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.CHAT);
                    LiuhuiAiHudClient.savePreferences();
                });
        y += gap;

        // Slot 3: ⚡ Harness (Antigravity engineering workbench — hidden when !canUseHarness!)
        if (st.canUseHarness()) {
            boolean harnessAct = st.getUiMode() == HarnessHudState.UiMode.HARNESS;
            y = drawIconRailBtn(ctx, tr, bx, y, btnSz, "⚡", net.liuhui.ai.hud.HudI18n.t("Ops Harness", "工程台"),
                    harnessAct, CodexChromeRenderer.COL_HARNESS_ACCENT, 0,
                    mouseX, mouseY, rx + rw + 4, hits, () -> {
                        playClick.accept(1.1f);
                        HarnessNetworking.sendSwitchMode(HarnessHudState.UiMode.HARNESS);
                        LiuhuiAiHudClient.savePreferences();
                    });
        }

        // Subtle divider
        y += Math.max(4, Math.round(6 * s));
        ctx.method_25294(rx + 8, y, rx + rw - 8, y + 1, CodexChromeRenderer.COL_DIVIDER);
        y += Math.max(5, Math.round(7 * s));

        // Slot 4: ≡ History drawer toggle
        boolean histAct = st.isHistoryDrawerOpen();
        y = drawIconRailBtn(ctx, tr, bx, y, btnSz, "≡", histAct ? net.liuhui.ai.hud.HudI18n.t("Hide History", "收起历史") : net.liuhui.ai.hud.HudI18n.t("History & Personas", "历史与风格"),
                histAct, CodexChromeRenderer.COL_BLUE_TEXT, 0,
                mouseX, mouseY, rx + rw + 4, hits, () -> {
                    playClick.accept(1.1f);
                    st.toggleHistoryDrawer();
                    LiuhuiAiHudClient.savePreferences();
                });
        y += gap;

        // Slot 5: + New Chat
        drawIconRailBtn(ctx, tr, bx, y, btnSz, "+", net.liuhui.ai.hud.HudI18n.t("New Chat", "新建对话"),
                false, CodexChromeRenderer.COL_TEXT, 0,
                mouseX, mouseY, rx + rw + 4, hits, () -> {
                    playClick.accept(1.2f);
                    HarnessHudState.triggerNewChat(st, HarnessNetworking::sendNewChat);
                });

        // Bottom: ⚙ Settings + Player Avatar
        int gearY = sh - btnSz - Math.max(6, Math.round(8 * s));
        boolean setAct = st.getPopoverMode() == HarnessHudState.PopoverMode.SETTINGS;
        drawIconRailBtn(ctx, tr, bx, gearY, btnSz, "⚙", net.liuhui.ai.hud.HudI18n.t("Settings & Scale", "设置与缩放"),
                setAct, CodexChromeRenderer.COL_BLUE_TEXT, 0,
                mouseX, mouseY, rx + rw + 4, hits, () -> {
                    playClick.accept(1.1f);
                    st.togglePopover(HarnessHudState.PopoverMode.SETTINGS);
                });

        int avSz = Math.max(16, Math.min(22, layout.avatarSize()));
        int avX = rx + (rw - avSz) / 2;
        int avY = gearY - avSz - Math.max(6, Math.round(8 * s));
        if (avY > y + btnSz + 8) {
            CodexChromeRenderer.drawPlayerSkinHead(ctx, client, avX, avY, avSz);
            int dotCol = st.isConnected() ? CodexChromeRenderer.COL_EMERALD : CodexChromeRenderer.COL_AMBER;
            ctx.method_25294(avX + avSz - 4, avY + avSz - 4, avX + avSz + 1, avY + avSz + 1, CodexChromeRenderer.COL_RAIL);
            ctx.method_25294(avX + avSz - 3, avY + avSz - 3, avX + avSz, avY + avSz, dotCol);
            if (inRect(mouseX, mouseY, avX, avY, avSz, avSz)) {
                pendingTooltipText = resolveLocalPlayerName(client) + (st.isConnected() ? net.liuhui.ai.hud.HudI18n.t(" · Connected", " · 已连接") : net.liuhui.ai.hud.HudI18n.t(" · Disconnected", " · 未连接"));
                pendingTooltipX = rx + rw + 4;
                pendingTooltipY = avY + 2;
            }
        }
    }

    private int drawIconRailBtn(
            class_332 ctx, class_327 tr, int x, int y, int sz,
            String glyph, String tooltip, boolean active, int accentCol, int badge,
            int mouseX, int mouseY, int tipX,
            List<HudLayoutMetrics.HitBox> hits, Runnable onClick
    ) {
        boolean hov = inRect(mouseX, mouseY, x, y, sz, sz);
        if (active) {
            int softBg = (0x26 << 24) | (accentCol & 0x00FFFFFF);
            CodexChromeRenderer.drawBorderedBox(ctx, x, y, sz, sz, softBg, (0x66 << 24) | (accentCol & 0x00FFFFFF));
            // Left active accent bar
            ctx.method_25294(x - 3, y + 4, x - 1, y + sz - 4, accentCol);
        } else if (hov) {
            CodexChromeRenderer.drawHoverPill(ctx, x, y, sz, sz);
        }
        int gw = tr.method_1727(glyph);
        ctx.method_25303(tr, glyph, x + (sz - gw) / 2, y + (sz - 8) / 2,
                active ? accentCol : (hov ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED));
        if (badge > 0) {
            int bx = x + sz - 6;
            int by = y - 1;
            ctx.method_25294(bx, by, bx + 8, by + 8, CodexChromeRenderer.COL_AGENT_ACCENT);
            String bt = badge > 9 ? "+" : String.valueOf(badge);
            int bw = tr.method_1727(bt);
            drawScaledText(ctx, tr, bt, bx + Math.max(1, (8 - bw) / 2) + (badge > 9 ? 0 : 1), by + 1, 0.72f, 0xFFFFFFFF);
        }
        if (hov) {
            pendingTooltipText = tooltip;
            pendingTooltipX = tipX;
            pendingTooltipY = y + (sz - 15) / 2;
        }
        hits.add(new HudLayoutMetrics.HitBox(x, y, sz, sz, onClick));
        return y + sz;
    }

    // =========================================================================
    // 2. Collapsible History Drawer (collapsed by default!)
    // =========================================================================

    public void renderHistoryDrawer(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int mouseX, int mouseY, long now,
            HarnessHudState st, List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        HudLayoutMetrics.Rect r = layout.historyDrawerRect();
        if (r.isEmpty()) return;
        int rx = r.x(), rw = r.w(), sh = r.h();
        float s = layout.uiScale();
        int rowH = Math.max(15, layout.rowHeight() - 1);

        ctx.method_25294(rx, 0, rx + rw, sh, CodexChromeRenderer.COL_DRAWER_BG);
        ctx.method_25294(rx + rw - 1, 0, rx + rw, sh, CodexChromeRenderer.COL_DIVIDER);

        int y = Math.max(7, Math.round(9 * s));
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("History", "历史对话"), rx + 10, y + 2, CodexChromeRenderer.COL_TEXT);
        int newW = tr.method_1727(net.liuhui.ai.hud.HudI18n.t("+ New", "+ 新建")) + 8;
        int newX = rx + rw - newW - 6;
        if (inRect(mouseX, mouseY, newX, y, newW, 14)) CodexChromeRenderer.drawHoverPill(ctx, newX, y, newW, 14);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("+ New", "+ 新建"), newX + 4, y + 3, CodexChromeRenderer.COL_BLUE_TEXT);
        hits.add(new HudLayoutMetrics.HitBox(newX, y, newW, 14, () -> {
            playClick.accept(1.15f);
            HarnessHudState.triggerNewChat(st, HarnessNetworking::sendNewChat);
        }));
        y += 22;

        // Reserve bottom space for Persona Style Switcher
        int styleSectionH = Math.min(118, Math.max(66, sh / 3));
        int listBottom = sh - styleSectionH - 8;

        List<HarnessHudState.SessionItem> sessions = st.getSessions();
        boolean allowDelete = sessions.size() > 1;
        if (!sessions.isEmpty()) {
            HarnessHudState.SessionItem pinned = sessions.get(0);
            for (HarnessHudState.SessionItem sess : sessions) {
                if (sess.active()) { pinned = sess; break; }
            }
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Pinned", "置顶"), rx + 10, y, CodexChromeRenderer.COL_DIM);
            y += 11;
            if (y + rowH <= listBottom) {
                y = drawHistorySessionRow(ctx, tr, rx + 6, y, rw - 12, rowH, pinned, allowDelete, mouseX, mouseY, now, st, hits, playClick);
            }
            if (y + 18 <= listBottom) {
                y += 4;
                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Recent", "最近"), rx + 10, y, CodexChromeRenderer.COL_DIM);
                y += 11;
                for (HarnessHudState.SessionItem sess : sessions) {
                    if (sess.id().equals(pinned.id())) continue;
                    if (y + rowH > listBottom) break;
                    y = drawHistorySessionRow(ctx, tr, rx + 6, y, rw - 12, rowH, sess, allowDelete, mouseX, mouseY, now, st, hits, playClick);
                }
            }
        } else {
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("No saved chats yet", "暂无历史对话"), rx + 10, y, CodexChromeRenderer.COL_DIM);
        }

        // Bottom: Compact Persona Style Switcher (NO longer called "私人 Bot"!)
        int sy = sh - styleSectionH;
        ctx.method_25294(rx + 8, sy, rx + rw - 8, sy + 1, CodexChromeRenderer.COL_DIVIDER);
        sy += 6;
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Personas", "对话风格"), rx + 10, sy + 1, CodexChromeRenderer.COL_DIM);
        boolean canCreate = st.canCreateCustomBot();
        String addStyleLbl = canCreate ? net.liuhui.ai.hud.HudI18n.t("+ New Persona", "+ 新建风格") : net.liuhui.ai.hud.HudI18n.t("Full", "已满");
        int addW = tr.method_1727(addStyleLbl) + 6;
        int addX = rx + rw - addW - 6;
        if (canCreate && inRect(mouseX, mouseY, addX, sy - 1, addW, 13)) {
            CodexChromeRenderer.drawHoverPill(ctx, addX, sy - 1, addW, 13);
        }
        ctx.method_25303(tr, addStyleLbl, addX + 3, sy + 1,
                canCreate ? CodexChromeRenderer.COL_BLUE_TEXT : CodexChromeRenderer.COL_DIM);
        if (canCreate) {
            hits.add(new HudLayoutMetrics.HitBox(addX, sy - 1, addW, 13, () -> {
                playClick.accept(1.15f);
                st.resetCreateBotForm();
                st.setPopoverMode(HarnessHudState.PopoverMode.CREATE_BOT);
            }));
        }
        sy += 15;

        List<HarnessHudState.PersonaItem> allStyles = new ArrayList<>();
        allStyles.addAll(st.getCustomPersonas());
        for (HarnessHudState.PersonaItem bp : st.getPersonas()) {
            if ("default".equals(bp.id()) || "architect".equals(bp.id())) {
                allStyles.add(bp);
            }
        }
        if (allStyles.isEmpty()) allStyles.addAll(st.getPersonas());
        for (HarnessHudState.PersonaItem p : allStyles) {
            if (sy + 18 > sh - 18) break;
            sy = drawStyleRow(ctx, tr, rx + 6, sy, rw - 12, p, p.id().equals(st.getActivePersonaId()),
                    mouseX, mouseY, now, st, hits, playClick);
        }

        // More styles trigger
        if (sy + 14 <= sh - 2) {
            boolean mHov = inRect(mouseX, mouseY, rx + 6, sy, rw - 12, 14);
            if (mHov) CodexChromeRenderer.drawHoverPill(ctx, rx + 6, sy, rw - 12, 14);
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("⋯ All Personas", "⋯ 全部预设风格"), rx + 10, sy + 3, CodexChromeRenderer.COL_MUTED);
            hits.add(new HudLayoutMetrics.HitBox(rx + 6, sy, rw - 12, 14, () -> {
                playClick.accept(1.1f);
                st.togglePopover(HarnessHudState.PopoverMode.PRESET_PICKER);
            }));
        }
    }

    private int drawHistorySessionRow(
            class_332 ctx, class_327 tr, int x, int y, int w, int h,
            HarnessHudState.SessionItem s, boolean allowDelete,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        boolean rowHov = inRect(mouseX, mouseY, x, y, w, h);
        boolean pendingDel = st.isPendingDeleteSession(s.id(), now);
        if (s.active() || rowHov) CodexChromeRenderer.drawHoverPill(ctx, x, y, w, h);
        String label = s.title().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Untitled Chat", "未命名对话") : s.title();
        boolean supportsV12 = st.supportsV12();
        boolean showDel = allowDelete && (rowHov || (supportsV12 && pendingDel));
        if (showDel) {
            String delLbl = (supportsV12 && pendingDel) ? net.liuhui.ai.hud.HudI18n.t("Sure?", "确认?") : "×";
            int delW = tr.method_1727(delLbl) + 6;
            int delX = x + w - delW - 2;
            ctx.method_25303(tr, trim(tr, label, Math.max(24, w - delW - 10)), x + 5, y + (h - 8) / 2,
                    s.active() ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED);
            ctx.method_25303(tr, delLbl, delX + 3, y + (h - 8) / 2,
                    pendingDel ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_MUTED);
            String sid = s.id();
            hits.add(new HudLayoutMetrics.HitBox(x, y, Math.max(20, w - delW - 4), h, () -> {
                playClick.accept(1.1f);
                HarnessNetworking.sendSwitchSession(sid);
            }));
            hits.add(new HudLayoutMetrics.HitBox(delX, y, delW, h, () -> {
                if (!st.supportsV12()) {
                    playClick.accept(0.85f);
                    st.setStatusNotice(st.getUnsupportedReasonLabel(2) + net.liuhui.ai.hud.HudI18n.t("; deleting sessions unsupported", "，不支持删除会话"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                    return;
                }
                if (st.requestDeleteSessionConfirm(sid, System.currentTimeMillis())) {
                    playClick.accept(0.85f);
                    HarnessNetworking.sendDeleteSession(sid);
                } else {
                    playClick.accept(1.0f);
                }
            }));
        } else {
            String age = HarnessHudState.formatRelativeAge(s.updatedAt(), now);
            int ageW = age.isEmpty() ? 0 : (tr.method_1727(age) + 6);
            ctx.method_25303(tr, trim(tr, label, Math.max(24, w - ageW - 10)), x + 5, y + (h - 8) / 2,
                    s.active() ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED);
            if (!age.isEmpty()) {
                ctx.method_25303(tr, age, x + w - ageW + 2, y + (h - 8) / 2, CodexChromeRenderer.COL_DIM);
            }
            String sid = s.id();
            hits.add(new HudLayoutMetrics.HitBox(x, y, w, h, () -> {
                playClick.accept(1.1f);
                HarnessNetworking.sendSwitchSession(sid);
            }));
        }
        return y + h + 2;
    }

    private int drawStyleRow(
            class_332 ctx, class_327 tr, int x, int y, int w,
            HarnessHudState.PersonaItem p, boolean active,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int h = 17;
        boolean hov = inRect(mouseX, mouseY, x, y, w, h);
        boolean pendingDel = p.custom() && st.isPendingDeleteBot(p.id(), now);
        if (active || hov) CodexChromeRenderer.drawHoverPill(ctx, x, y, w, h);
        CodexChromeRenderer.drawAvatar(ctx, p.id(), x + 4, y + 2, 13);
        boolean showDel = p.custom() && (hov || pendingDel) && st.supportsV12();
        int rightReserve = 6;
        if (showDel) {
            String delLbl = pendingDel ? net.liuhui.ai.hud.HudI18n.t("Sure?", "确认?") : "×";
            int delW = tr.method_1727(delLbl) + 6;
            int delX = x + w - delW - 2;
            rightReserve = delW + 6;
            ctx.method_25303(tr, delLbl, delX + 3, y + 5, pendingDel ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_MUTED);
            String pid = p.id();
            hits.add(new HudLayoutMetrics.HitBox(x, y, Math.max(20, w - delW - 4), h, () -> {
                playClick.accept(1.15f);
                HarnessNetworking.sendSwitchPersona(p);
            }));
            hits.add(new HudLayoutMetrics.HitBox(delX, y, delW, h, () -> {
                if (st.requestDeleteBotConfirm(pid, System.currentTimeMillis())) {
                    playClick.accept(0.85f);
                    HarnessNetworking.sendDeleteBot(pid);
                } else {
                    playClick.accept(1.0f);
                }
            }));
        } else {
            hits.add(new HudLayoutMetrics.HitBox(x, y, w, h, () -> {
                playClick.accept(1.15f);
                HarnessNetworking.sendSwitchPersona(p);
            }));
        }
        ctx.method_25303(tr, trim(tr, p.name(), Math.max(28, w - 22 - rightReserve)), x + 21, y + 5,
                active ? CodexChromeRenderer.COL_BLUE_TEXT : CodexChromeRenderer.COL_TEXT);
        return y + h + 2;
    }

    // =========================================================================
    // 3. Minimalist Top Bar (zero A- / A+ / auto-fallback clutter!)
    // =========================================================================

    public void renderTopBar(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int mouseX, int mouseY, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick, Runnable onClose
    ) {
        HudLayoutMetrics.Rect center = layout.centerRect();
        int cLeft = center.x(), cRight = center.right();
        int topH = layout.topBarHeight();
        int midY = (topH - 18) / 2;
        int txtY = (topH - 8) / 2;
        boolean full = layout.fullscreen();
        boolean compact = layout.compactTopBar();
        HarnessHudState.UiMode mode = st.getUiMode();

        ctx.method_25294(cLeft, topH - 1, cRight, topH, CodexChromeRenderer.COL_DIVIDER);

        // Right controls: Close ×, Fullscreen ⤢/⤡, Right Drawer Toggle ◫
        int btnX = cRight - 6;

        btnX -= 18;
        if (inRect(mouseX, mouseY, btnX, midY, 18, 18)) CodexChromeRenderer.drawHoverPill(ctx, btnX, midY, 18, 18);
        ctx.method_25303(tr, "×", btnX + 6, txtY, inRect(mouseX, mouseY, btnX, midY, 18, 18) ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_MUTED);
        hits.add(new HudLayoutMetrics.HitBox(btnX, midY, 18, 18, onClose));

        String fsLbl = full ? "⤡" : "⤢";
        btnX -= 20;
        if (inRect(mouseX, mouseY, btnX, midY, 18, 18)) CodexChromeRenderer.drawHoverPill(ctx, btnX, midY, 18, 18);
        ctx.method_25303(tr, fsLbl, btnX + 5, txtY, CodexChromeRenderer.COL_MUTED);
        hits.add(new HudLayoutMetrics.HitBox(btnX, midY, 18, 18, () -> {
            playClick.accept(1.15f);
            st.toggleFullscreenMode();
            LiuhuiAiHudClient.savePreferences();
        }));

        if (mode != HarnessHudState.UiMode.CHAT) {
            boolean drawerVis = st.isRightDrawerActuallyVisible(layout);
            String rrLbl = compact ? "◫" : (drawerVis ? net.liuhui.ai.hud.HudI18n.t("◫ Hide", "◫ 收起") : net.liuhui.ai.hud.HudI18n.t("◫ Panel", "◫ 面板"));
            int rrW = tr.method_1727(rrLbl) + 8;
            btnX -= (rrW + 2);
            if (inRect(mouseX, mouseY, btnX, midY, rrW, 18)) CodexChromeRenderer.drawHoverPill(ctx, btnX, midY, rrW, 18);
            ctx.method_25303(tr, rrLbl, btnX + 4, txtY, drawerVis ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED);
            hits.add(new HudLayoutMetrics.HitBox(btnX, midY, rrW, 18, () -> {
                playClick.accept(1.1f);
                if (st.isRightDrawerOverlayMode(layout)) {
                    st.toggleCompactRightDrawerOpen();
                } else {
                    st.toggleRightRailOpen();
                    LiuhuiAiHudClient.savePreferences();
                }
            }));
        }

        // Left: Clean Mode Title + Persona/Agent Pill
        int lx = cLeft + 10;
        int modeCol = switch (mode) {
            case AGENT -> CodexChromeRenderer.COL_AGENT_ACCENT;
            case CHAT -> CodexChromeRenderer.COL_CHAT_ACCENT;
            case HARNESS -> CodexChromeRenderer.COL_HARNESS_ACCENT;
            case EPHEMERAL -> 0xFFE8A45C;
        };
        String modeGlyph = switch (mode) {
            case AGENT -> "✦ ";
            case CHAT -> "○ ";
            case HARNESS -> "⚡ ";
            case EPHEMERAL -> "◇ ";
        };
        String modeTitle = modeGlyph + mode.label();
        ctx.method_25303(tr, modeTitle, lx, txtY, modeCol);
        lx += tr.method_1727(modeTitle) + 8;

        int maxPillW = Math.max(40, btnX - lx - 6);
        if (mode == HarnessHudState.UiMode.AGENT) {
            String agLbl = trim(tr, st.getAgentName() + (st.isAgentConnected() ? net.liuhui.ai.hud.HudI18n.t(" · Connected", " · 已连接") : net.liuhui.ai.hud.HudI18n.t(" · Offline", " · 离线")), maxPillW - 10);
            int pw = Math.min(maxPillW, tr.method_1727(agLbl) + 12);
            CodexChromeRenderer.drawBorderedBox(ctx, lx, midY + 1, pw, 16,
                    CodexChromeRenderer.COL_AGENT_SOFT_BG, CodexChromeRenderer.COL_AGENT_BORDER);
            ctx.method_25303(tr, agLbl, lx + 6, txtY, CodexChromeRenderer.COL_TEXT);
        } else {
            String suffix = mode == HarnessHudState.UiMode.CHAT ? " ▾" : "";
            String pName = trim(tr, st.getActivePersonaNameOnly(), Math.max(24, maxPillW - 28));
            int pw = Math.min(maxPillW, tr.method_1727(pName + suffix) + 28);
            boolean hov = inRect(mouseX, mouseY, lx, midY, pw, 18);
            if (hov || st.getPopoverMode() == HarnessHudState.PopoverMode.PRESET_PICKER) {
                CodexChromeRenderer.drawHoverPill(ctx, lx, midY, pw, 18);
            }
            CodexChromeRenderer.drawAvatar(ctx, st.getActivePersonaId(), lx + 3, midY + 2, 14);
            ctx.method_25303(tr, pName + suffix, lx + 20, txtY, CodexChromeRenderer.COL_TEXT);
            hits.add(new HudLayoutMetrics.HitBox(lx, midY, pw, 18, () -> {
                playClick.accept(1.1f);
                st.togglePopover(HarnessHudState.PopoverMode.PRESET_PICKER);
            }));
        }
    }

    // =========================================================================
    // 4. Mode-Specific Right Drawer (AGENT Profile/Schedule | HARNESS Inspector)
    // =========================================================================

    public void renderRightRail(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        HudLayoutMetrics.Rect rr = layout.rightRailRect();
        if (rr.isEmpty()) return;
        if (st.getUiMode() == HarnessHudState.UiMode.AGENT) {
            renderAgentRightDrawer(ctx, tr, rr, false, mouseX, mouseY, now, st, hits, playClick);
        } else if (st.getUiMode() == HarnessHudState.UiMode.HARNESS) {
            renderHarnessInspectorDrawer(ctx, tr, rr, false, mouseX, mouseY, now, st, hits, playClick);
        }
    }

    /** V4-HUD04: Floating overlay drawer for compact screens & sidebar mode. */
    public void renderRightRailOverlay(
            class_332 ctx, class_327 tr, HudLayoutMetrics.Rect ovRect,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        if (ovRect == null || ovRect.isEmpty()) return;
        if (st.getUiMode() == HarnessHudState.UiMode.AGENT) {
            renderAgentRightDrawer(ctx, tr, ovRect, true, mouseX, mouseY, now, st, hits, playClick);
        } else if (st.getUiMode() == HarnessHudState.UiMode.HARNESS) {
            renderHarnessInspectorDrawer(ctx, tr, ovRect, true, mouseX, mouseY, now, st, hits, playClick);
        }
    }

    /** Pure-Java content height of the Agent CREATE form (tested on 420x240 compact screens). */
    public static int computeCreateTaskFormHeight(String triggerType) {
        int h = 4; // top padding
        h += 14;   // header
        h += 11 + 23; // title label + field
        h += 11 + 23; // message label + field
        h += 11 + 38; // trigger label + 2x2 grid
        if (!"ON_LOGIN".equals(triggerType)) {
            h += 11 + 23; // value label + field
        }
        h += 11 + 22; // notify label + 3-col buttons
        h += 19 + 8;  // submit button + bottom padding
        return h;
    }

    private void renderAgentRightDrawer(
            class_332 ctx, class_327 tr, HudLayoutMetrics.Rect rr, boolean isOverlay,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int rx = rr.x(), ry = rr.y(), rw = rr.w(), rBot = rr.bottom();
        if (isOverlay) {
            CodexChromeRenderer.drawBorderedBox(ctx, rx, ry, rw, rr.h(),
                    CodexChromeRenderer.COL_RAIL, CodexChromeRenderer.COL_AGENT_BORDER);
        } else {
            ctx.method_25294(rx, ry, rx + rw, rBot, CodexChromeRenderer.COL_RAIL);
            ctx.method_25294(rx, ry, rx + 1, rBot, CodexChromeRenderer.COL_DIVIDER);
        }

        // Agent Profile Header
        int px = rx + 10, pw = rw - 20;
        CodexChromeRenderer.drawBorderedBox(ctx, px, ry + 10, 26, 26,
                CodexChromeRenderer.COL_AGENT_SOFT_BG, CodexChromeRenderer.COL_AGENT_ACCENT);
        ctx.method_25303(tr, "✦", px + 9, ry + 19, CodexChromeRenderer.COL_AGENT_ACCENT);
        int nameRightPad = isOverlay ? 48 : 32;
        ctx.method_25303(tr, trim(tr, st.getAgentName(), pw - nameRightPad), px + 32, ry + 12, CodexChromeRenderer.COL_TEXT);
        int dotCol = st.isAgentConnected() ? CodexChromeRenderer.COL_EMERALD : CodexChromeRenderer.COL_AMBER;
        ctx.method_25294(px + 32, ry + 26, px + 37, ry + 31, dotCol);
        ctx.method_25303(tr, st.isAgentConnected() ? net.liuhui.ai.hud.HudI18n.t("Connected", "已连接") : net.liuhui.ai.hud.HudI18n.t("Offline", "离线"), px + 40, ry + 25,
                st.isAgentConnected() ? CodexChromeRenderer.COL_EMERALD : CodexChromeRenderer.COL_AMBER);
        if (isOverlay) {
            int cx = rx + rw - 20, cy = ry + 8;
            if (inRect(mouseX, mouseY, cx, cy, 16, 16)) CodexChromeRenderer.drawHoverPill(ctx, cx, cy, 16, 16);
            ctx.method_25303(tr, "×", cx + 5, cy + 4, CodexChromeRenderer.COL_MUTED);
            hits.add(new HudLayoutMetrics.HitBox(cx, cy, 16, 16, () -> {
                playClick.accept(0.95f);
                st.setCompactRightDrawerOpen(false);
            }));
        }

        // 3 compact tabs: 概览 / 预定任务 / 新建任务
        int tabY = ry + 42;
        int tabW = (rw - 16) / 3;
        HarnessHudState.AgentDrawerTab[] tabs = HarnessHudState.AgentDrawerTab.values();
        for (int i = 0; i < tabs.length; i++) {
            HarnessHudState.AgentDrawerTab t = tabs[i];
            int tx = rx + 8 + i * tabW;
            boolean sel = st.getAgentDrawerTab() == t;
            boolean hov = inRect(mouseX, mouseY, tx, tabY, tabW - 2, 17);
            if (sel) CodexChromeRenderer.drawBorderedBox(ctx, tx, tabY, tabW - 2, 17,
                    CodexChromeRenderer.COL_AGENT_SOFT_BG, CodexChromeRenderer.COL_AGENT_BORDER);
            else if (hov) CodexChromeRenderer.drawHoverPill(ctx, tx, tabY, tabW - 2, 17);
            String tl = t == HarnessHudState.AgentDrawerTab.TASKS ? net.liuhui.ai.hud.HudI18n.t("Tasks", "任务") : (t == HarnessHudState.AgentDrawerTab.CREATE ? net.liuhui.ai.hud.HudI18n.t("New", "新建") : net.liuhui.ai.hud.HudI18n.t("Overview", "概览"));
            int lw = tr.method_1727(tl);
            ctx.method_25303(tr, tl, tx + Math.max(2, (tabW - 2 - lw) / 2), tabY + 5,
                    sel ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_MUTED);
            hits.add(new HudLayoutMetrics.HitBox(tx, tabY, tabW - 2, 17, () -> {
                playClick.accept(1.1f);
                st.setAgentDrawerTab(t);
            }));
        }
        ctx.method_25294(rx + 1, ry + 64, rx + rw - (isOverlay ? 1 : 0), ry + 65, CodexChromeRenderer.COL_DIVIDER);

        int viewTop = ry + 68, viewBot = rBot - 6, viewH = Math.max(40, viewBot - viewTop);
        List<HarnessHudState.AgentTaskItem> tasks = st.getAgentTasks();
        List<HarnessHudState.AgentInboxItem> inbox = st.getAgentInbox();

        int y = viewTop + 4;
        switch (st.getAgentDrawerTab()) {
            case OVERVIEW -> {
                int totalH = 60 + inbox.size() * 34 + 32;
                st.updateRightRailScrollBounds(totalH, viewH);
                int scrollY = st.getRightRailScrollOffset();
                ctx.method_44379(rx + 1, viewTop, rx + rw, viewBot);
                y -= scrollY;

                // Scheduled tasks summary card
                CodexChromeRenderer.drawBorderedBox(ctx, px, y, pw, 48,
                        CodexChromeRenderer.COL_AGENT_SOFT_BG, CodexChromeRenderer.COL_AGENT_BORDER);
                ctx.method_25303(tr, tasks.size() + net.liuhui.ai.hud.HudI18n.t(" scheduled tasks", " 项预定任务"), px + 8, y + 7, CodexChromeRenderer.COL_TEXT);
                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Zero-LLM", "零模型消耗"), px + pw - tr.method_1727(net.liuhui.ai.hud.HudI18n.t("Zero-LLM", "零模型消耗")) - 7, y + 7, CodexChromeRenderer.COL_EMERALD);
                String nextDesc = net.liuhui.ai.hud.HudI18n.t("Click New to add a reminder", "点「新建」添加定时提醒");
                if (!tasks.isEmpty()) {
                    HarnessHudState.AgentTaskItem nt = tasks.get(0);
                    nextDesc = nt.title() + " · " + nt.formatCountdown(now);
                }
                ctx.method_25303(tr, trim(tr, nextDesc, pw - 16), px + 8, y + 22, CodexChromeRenderer.COL_MUTED);
                addClampedHitBox(hits, px, y, pw, 48, viewTop, viewBot, () -> {
                    playClick.accept(1.1f);
                    st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.TASKS);
                });
                y += 56;

                // Today's Activity Timeline
                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Today", "今天"), px + 2, y, CodexChromeRenderer.COL_DIM);
                y += 13;
                if (inbox.isEmpty()) {
                    ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("No agent alerts yet", "暂无代理通知记录"), px + 2, y, CodexChromeRenderer.COL_DIM);
                } else {
                    for (HarnessHudState.AgentInboxItem item : inbox) {
                        String glyph = item.isUnread() ? "●" : (item.isSnoozed() ? "◷" : "✓");
                        int gCol = item.isUnread() ? CodexChromeRenderer.COL_AGENT_ACCENT
                                : (item.isSnoozed() ? CodexChromeRenderer.COL_AMBER : CodexChromeRenderer.COL_EMERALD);
                        ctx.method_25303(tr, glyph, px + 2, y + 2, gCol);
                        ctx.method_25303(tr, trim(tr, item.title(), pw - 42), px + 13, y + 2, CodexChromeRenderer.COL_TEXT);
                        String ts = formatHHmm(item.createdAtMs());
                        ctx.method_25303(tr, ts, px + pw - tr.method_1727(ts), y + 2, CodexChromeRenderer.COL_DIM);
                        ctx.method_25303(tr, trim(tr, item.message(), pw - 14), px + 13, y + 13, CodexChromeRenderer.COL_MUTED);
                        y += 28;
                    }
                }
                ctx.method_44380();
            }
            case TASKS -> {
                int totalH = 30 + tasks.size() * 44;
                st.updateRightRailScrollBounds(totalH, viewH);
                int scrollY = st.getRightRailScrollOffset();
                ctx.method_44379(rx + 1, viewTop, rx + rw, viewBot);
                y -= scrollY;

                // + 新建定时任务 button
                boolean newHov = inRect(mouseX, mouseY, px, y, pw, 19) && mouseY >= viewTop && mouseY <= viewBot;
                CodexChromeRenderer.drawBorderedBox(ctx, px, y, pw, 19,
                        newHov ? 0xFF282B44 : CodexChromeRenderer.COL_AGENT_SOFT_BG,
                        CodexChromeRenderer.COL_AGENT_BORDER);
                String nLbl = net.liuhui.ai.hud.HudI18n.t("+ New Task", "+ 新建定时任务");
                ctx.method_25303(tr, nLbl, px + (pw - tr.method_1727(nLbl)) / 2, y + 6, CodexChromeRenderer.COL_AGENT_ACCENT);
                addClampedHitBox(hits, px, y, pw, 19, viewTop, viewBot, () -> {
                    playClick.accept(1.15f);
                    st.resetCreateTaskForm();
                    st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.CREATE);
                    st.setPopoverMode(HarnessHudState.PopoverMode.AGENT_CREATE_TASK);
                });
                y += 25;

                if (tasks.isEmpty()) {
                    ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("No scheduled tasks yet", "还没有预定任务"), px + 2, y, CodexChromeRenderer.COL_DIM);
                } else {
                    for (HarnessHudState.AgentTaskItem t : tasks) {
                        CodexChromeRenderer.drawBorderedBox(ctx, px, y, pw, 38,
                                CodexChromeRenderer.COL_CARD, CodexChromeRenderer.COL_CARD_BORDER);
                        ctx.method_25303(tr, trim(tr, t.title(), pw - 48), px + 7, y + 6,
                                t.enabled() ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_DIM);
                        String sub = t.formatCountdown(now) + (t.scheduleDesc().isEmpty() ? "" : " · " + t.scheduleDesc());
                        ctx.method_25303(tr, trim(tr, sub, pw - 48), px + 7, y + 20,
                                t.enabled() ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_DIM);

                        // Enable/Disable toggle
                        String togLbl = t.enabled() ? net.liuhui.ai.hud.HudI18n.t("On", "开") : net.liuhui.ai.hud.HudI18n.t("Off", "关");
                        int togX = px + pw - 36;
                        CodexChromeRenderer.drawSubtlePill(ctx, togX, y + 6, 18, 14);
                        ctx.method_25303(tr, togLbl, togX + 5, y + 9,
                                t.enabled() ? CodexChromeRenderer.COL_EMERALD : CodexChromeRenderer.COL_DIM);
                        String tid = t.id();
                        boolean nextEn = !t.enabled();
                        addClampedHitBox(hits, togX, y + 6, 18, 14, viewTop, viewBot, () -> {
                            playClick.accept(1.1f);
                            HarnessNetworking.sendAgentToggleTask(tid, nextEn);
                        });

                        // Delete ×
                        int dx = px + pw - 16;
                        ctx.method_25303(tr, "×", dx + 3, y + 9, CodexChromeRenderer.COL_MUTED);
                        addClampedHitBox(hits, dx, y + 6, 14, 14, viewTop, viewBot, () -> {
                            playClick.accept(0.9f);
                            HarnessNetworking.sendAgentDeleteTask(tid);
                        });
                        y += 42;
                    }
                }
                ctx.method_44380();
            }
            case CREATE -> {
                int totalH = computeCreateTaskFormHeight(st.getTaskTriggerType());
                st.updateRightRailScrollBounds(totalH, viewH);
                int scrollY = st.getRightRailScrollOffset();
                ctx.method_44379(rx + 1, viewTop, rx + rw - (isOverlay ? 1 : 0), viewBot);
                y -= scrollY;

                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Zero-LLM · Scheduler", "零模型消耗 · 定时引擎"), px, y, CodexChromeRenderer.COL_EMERALD);
                y += 14;
                // Title input
                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Title", "标题"), px, y, CodexChromeRenderer.COL_MUTED);
                y += 11;
                y = drawTaskField(ctx, tr, px, y, pw, 18, st.getTaskTitle(), net.liuhui.ai.hud.HudI18n.t("Save Selection Reminder", "保存选区提醒"),
                        st.getTaskFocusField() == 0, now, viewTop, viewBot, hits, () -> st.setTaskFocusField(0));

                // Message input
                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Message", "提醒内容"), px, y, CodexChromeRenderer.COL_MUTED);
                y += 11;
                y = drawTaskField(ctx, tr, px, y, pw, 18, st.getTaskMessage(), net.liuhui.ai.hud.HudI18n.t("Remember to save your FAWE selection!", "别忘了保存 FAWE 选区！"),
                        st.getTaskFocusField() == 1, now, viewTop, viewBot, hits, () -> st.setTaskFocusField(1));

                // Trigger type selector
                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Trigger", "触发规则"), px, y, CodexChromeRenderer.COL_MUTED);
                y += 11;
                String[][] trigs = {{"INTERVAL", net.liuhui.ai.hud.HudI18n.t("Every N min", "每隔N分")}, {"ONCE_DELAY", net.liuhui.ai.hud.HudI18n.t("Delay", "延迟触发")}, {"DAILY_TIME", net.liuhui.ai.hud.HudI18n.t("Daily", "每日")}, {"ON_LOGIN", net.liuhui.ai.hud.HudI18n.t("On Login", "上线")}};
                int tw = (pw - 6) / 2;
                for (int i = 0; i < trigs.length; i++) {
                    int tx = px + (i % 2) * (tw + 6);
                    int ty = y + (i / 2) * 18;
                    boolean sel = trigs[i][0].equals(st.getTaskTriggerType());
                    CodexChromeRenderer.drawBorderedBox(ctx, tx, ty, tw, 15,
                            sel ? CodexChromeRenderer.COL_AGENT_SOFT_BG : CodexChromeRenderer.COL_CARD,
                            sel ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_CARD_BORDER);
                    ctx.method_25303(tr, trigs[i][1], tx + (tw - tr.method_1727(trigs[i][1])) / 2, ty + 4,
                            sel ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_MUTED);
                    String tCode = trigs[i][0];
                    addClampedHitBox(hits, tx, ty, tw, 15, viewTop, viewBot, () -> {
                        playClick.accept(1.05f);
                        st.setTaskTriggerType(tCode);
                    });
                }
                y += 38;

                // Value input (seconds / minutes / HH:mm)
                if (!"ON_LOGIN".equals(st.getTaskTriggerType())) {
                    String valLabel = "DAILY_TIME".equals(st.getTaskTriggerType()) ? net.liuhui.ai.hud.HudI18n.t("Time (HH:mm)", "时间 (HH:mm)")
                            : ("ONCE_DELAY".equals(st.getTaskTriggerType()) ? net.liuhui.ai.hud.HudI18n.t("Delay (e.g. 30s / 10m)", "延迟 (如 30s / 10)") : net.liuhui.ai.hud.HudI18n.t("Interval (min or 60s)", "间隔 (分钟 或 60s)"));
                    ctx.method_25303(tr, valLabel, px, y, CodexChromeRenderer.COL_MUTED);
                    y += 11;
                    String valPh = "DAILY_TIME".equals(st.getTaskTriggerType()) ? "20:00"
                            : ("ONCE_DELAY".equals(st.getTaskTriggerType()) ? "30s" : "30");
                    y = drawTaskField(ctx, tr, px, y, pw, 18, st.getTaskValueInput(), valPh,
                            st.getTaskFocusField() == 2, now, viewTop, viewBot, hits, () -> st.setTaskFocusField(2));
                }

                // Notify mode
                ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Notify Via", "提醒方式"), px, y, CodexChromeRenderer.COL_MUTED);
                y += 11;
                String[][] nModes = {{"TOAST", net.liuhui.ai.hud.HudI18n.t("Toast", "弹窗")}, {"CHAT", net.liuhui.ai.hud.HudI18n.t("Chat", "聊天")}, {"SILENT", net.liuhui.ai.hud.HudI18n.t("Silent", "静默")}};
                int nw = (pw - 8) / 3;
                for (int i = 0; i < nModes.length; i++) {
                    int nx = px + i * (nw + 4);
                    boolean sel = nModes[i][0].equals(st.getTaskNotifyMode());
                    CodexChromeRenderer.drawBorderedBox(ctx, nx, y, nw, 15,
                            sel ? CodexChromeRenderer.COL_AGENT_SOFT_BG : CodexChromeRenderer.COL_CARD,
                            sel ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_CARD_BORDER);
                    ctx.method_25303(tr, nModes[i][1], nx + (nw - tr.method_1727(nModes[i][1])) / 2, y + 4,
                            sel ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_MUTED);
                    String nCode = nModes[i][0];
                    addClampedHitBox(hits, nx, y, nw, 15, viewTop, viewBot, () -> {
                        playClick.accept(1.05f);
                        st.setTaskNotifyMode(nCode);
                    });
                }
                y += 22;

                // Submit button
                boolean ready = !st.getTaskTitle().trim().isEmpty() && !st.getTaskMessage().trim().isEmpty();
                boolean pending = st.isPendingAgentTaskCreate();
                CodexChromeRenderer.drawBorderedBox(ctx, px, y, pw, 19,
                        (ready && !pending) ? 0xFF4F46E5 : CodexChromeRenderer.COL_CARD,
                        (ready && !pending) ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_CARD_BORDER);
                String sLbl = pending ? net.liuhui.ai.hud.HudI18n.t("Submitting...", "提交中...") : net.liuhui.ai.hud.HudI18n.t("Create Task (Zero-LLM)", "创建任务 (零消耗)");
                ctx.method_25303(tr, sLbl, px + (pw - tr.method_1727(sLbl)) / 2, y + 6,
                        (ready && !pending) ? 0xFFFFFFFF : CodexChromeRenderer.COL_DIM);
                addClampedHitBox(hits, px, y, pw, 19, viewTop, viewBot, () -> {
                    if (!pending) {
                        playClick.accept(submitCreateAgentTask(st) ? 1.25f : 0.8f);
                    }
                });
                ctx.method_44380();
                if (st.getRightRailMaxScrollOffset() > 0) {
                    int trackX = rx + rw - 4;
                    int thumbH = Math.max(16, (int) ((viewH / (float) Math.max(1, totalH)) * (viewH - 4)));
                    float ratio = scrollY / (float) Math.max(1, st.getRightRailMaxScrollOffset());
                    int thumbY = viewTop + 2 + (int) (ratio * (viewH - 4 - thumbH));
                    ctx.method_25294(trackX, thumbY, trackX + 2, thumbY + thumbH, 0x778E8E95);
                }
            }
        }
    }

    /**
     * V4-HUD04 / V4-SCH04 / Carbon P2-03: Validates inputs strictly (zero silent 30-min fallback!),
     * supports explicit seconds suffix ("30s", "45秒"), and keeps draft intact until AGENT_SYNC confirms.
     */
    public static boolean submitCreateAgentTask(HarnessHudState st) {
        String title = st.getTaskTitle().trim();
        String msg = st.getTaskMessage().trim();
        if (title.isEmpty()) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Please enter a task title", "请填写任务标题"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        if (msg.isEmpty()) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Please enter a reminder message", "请填写提醒内容"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        String trig = st.getTaskTriggerType();
        int intervalSec = 0;
        String hhmm = "";
        if ("DAILY_TIME".equals(trig)) {
            hhmm = st.getTaskValueInput().trim();
            if (!HarnessHudState.validateDailyHHMM(hhmm)) {
                st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Time format must be HH:mm (e.g. 20:00)", "时间格式须为 HH:mm（例如 20:00）"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                return false;
            }
        } else if ("INTERVAL".equals(trig) || "ONCE_DELAY".equals(trig)) {
            intervalSec = HarnessHudState.parseTaskIntervalSeconds(trig, st.getTaskValueInput());
            if (intervalSec < 0) {
                String hint = "INTERVAL".equals(trig)
                        ? net.liuhui.ai.hud.HudI18n.t("Enter a valid interval (>= 60s or 1m)", "间隔须为有效数值（至少 60s 或 1 分钟）")
                        : net.liuhui.ai.hud.HudI18n.t("Enter a valid delay (e.g. 30s or 10m)", "延迟须为有效数值（例如 30s、45秒 或 10）");
                st.setStatusNotice(hint, HarnessHudState.STATUS_NOTICE_DURATION_MS);
                return false;
            }
        }
        boolean sent = HarnessNetworking.sendAgentCreateTask(
                title, msg, trig, intervalSec, hhmm, st.getTaskNotifyMode());
        if (sent) {
            st.markPendingAgentTaskCreate(true);
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Task submitted, awaiting server...", "已提交创建请求，等待服务端确认..."), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        } else {
            st.markPendingAgentTaskCreate(false);
        }
        return sent;
    }

    private int drawTaskField(
            class_332 ctx, class_327 tr, int x, int y, int w, int h,
            String value, String placeholder, boolean focused, long now,
            int viewTop, int viewBot,
            List<HudLayoutMetrics.HitBox> hits, Runnable onFocus
    ) {
        CodexChromeRenderer.drawBorderedBox(ctx, x, y, w, h,
                CodexChromeRenderer.COL_CARD,
                focused ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_CARD_BORDER);
        String show = value.isEmpty() ? placeholder : value + (focused && (now / 500L) % 2 == 0 ? "|" : "");
        ctx.method_25303(tr, trim(tr, show, w - 10), x + 5, y + 5,
                value.isEmpty() ? CodexChromeRenderer.COL_DIM : CodexChromeRenderer.COL_TEXT);
        addClampedHitBox(hits, x, y, w, h, viewTop, viewBot, onFocus);
        return y + h + 5;
    }

    private void renderHarnessInspectorDrawer(
            class_332 ctx, class_327 tr, HudLayoutMetrics.Rect rr, boolean isOverlay,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int rx = rr.x(), ry = rr.y(), rw = rr.w(), rBot = rr.bottom();
        if (isOverlay) {
            CodexChromeRenderer.drawBorderedBox(ctx, rx, ry, rw, rr.h(),
                    CodexChromeRenderer.COL_RAIL, CodexChromeRenderer.COL_CARD_BORDER);
        } else {
            ctx.method_25294(rx, ry, rx + rw, rBot, CodexChromeRenderer.COL_RAIL);
            ctx.method_25294(rx, ry, rx + 1, rBot, CodexChromeRenderer.COL_DIVIDER);
        }

        int px = rx + 8, pw = rw - 16;
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Inspector", "检查器"), px + 2, ry + 10, CodexChromeRenderer.COL_TEXT);
        if (isOverlay) {
            int cx = rx + rw - 20, cy = ry + 6;
            if (inRect(mouseX, mouseY, cx, cy, 16, 16)) CodexChromeRenderer.drawHoverPill(ctx, cx, cy, 16, 16);
            ctx.method_25303(tr, "×", cx + 5, cy + 4, CodexChromeRenderer.COL_MUTED);
            hits.add(new HudLayoutMetrics.HitBox(cx, cy, 16, 16, () -> {
                playClick.accept(0.95f);
                st.setCompactRightDrawerOpen(false);
            }));
        }
        ctx.method_25294(rx + 1, ry + 26, rx + rw - (isOverlay ? 1 : 0), ry + 27, CodexChromeRenderer.COL_DIVIDER);

        int viewTop = ry + 30, viewBot = rBot - 6, viewH = Math.max(40, viewBot - viewTop);
        List<HarnessHudState.StageStepItem> steps = st.isBusy() ? st.getActiveSteps() : st.getLastCompletedSteps();
        List<HarnessHudState.StageStepItem> subagents = new ArrayList<>();
        for (HarnessHudState.StageStepItem sp : steps) {
            if (sp.isSubagent()) subagents.add(sp);
        }

        int totalH = 190 + steps.size() * 18 + Math.max(1, subagents.size()) * 20;
        st.updateRightRailScrollBounds(totalH, viewH);
        int scrollY = st.getRightRailScrollOffset();

        ctx.method_44379(rx + 1, viewTop, rx + rw, viewBot);
        int y = viewTop + 4 - scrollY;

        // 1. 任务进度 (Point #3 of 3-Point Cohesive Motion!)
        int progH = 26 + Math.max(1, steps.size()) * 16;
        CodexChromeRenderer.drawBorderedBox(ctx, px, y, pw, progH,
                st.isBusy() ? CodexChromeRenderer.COL_THINK_BG : CodexChromeRenderer.COL_CARD,
                st.isBusy() ? CodexChromeRenderer.COL_HARNESS_ACCENT : CodexChromeRenderer.COL_CARD_BORDER);
        if (st.isBusy()) {
            CodexChromeRenderer.drawShimmerHairline(ctx, px + 1, y, pw - 2,
                    CodexChromeRenderer.COL_THINK_BORDER, CodexChromeRenderer.COL_HARNESS_ACCENT, now);
            CodexChromeRenderer.drawDotMatrixSpinner(ctx, px + 7, y + 6, CodexChromeRenderer.COL_HARNESS_ACCENT, now);
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Progress", "任务进度"), px + 20, y + 7, CodexChromeRenderer.COL_TEXT);
            String live = String.format(Locale.US, "%.1fs", st.getLiveElapsedMs(now) / 1000.0);
            ctx.method_25303(tr, live, px + pw - tr.method_1727(live) - 7, y + 7, CodexChromeRenderer.COL_HARNESS_ACCENT);
        } else {
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Progress", "任务进度"), px + 8, y + 7, CodexChromeRenderer.COL_TEXT);
            long lastMs = st.getLastCompletedElapsedMs();
            if (lastMs > 0L) {
                String lt = String.format(Locale.US, "%.1fs", lastMs / 1000.0);
                ctx.method_25303(tr, lt, px + pw - tr.method_1727(lt) - 7, y + 7, CodexChromeRenderer.COL_DIM);
            }
        }
        int sy = y + 22;
        if (steps.isEmpty()) {
            String emptyTxt = st.isBusy() ? (st.getStageText().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Waiting for steps...", "等待步骤...") : st.getStageText()) : net.liuhui.ai.hud.HudI18n.t("Idle · Ready", "空闲 · 准备就绪");
            ctx.method_25303(tr, trim(tr, emptyTxt, pw - 14), px + 8, sy, CodexChromeRenderer.COL_DIM);
        } else {
            for (HarnessHudState.StageStepItem sp : steps) {
                String g = sp.isDone() ? "✓" : (sp.isFailed() ? "✕" : "●");
                int c = sp.isDone() ? CodexChromeRenderer.COL_EMERALD
                        : (sp.isFailed() ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_HARNESS_ACCENT);
                ctx.method_25303(tr, g, px + 8, sy, c);
                String lbl = sp.label().isEmpty() ? sp.stepId() : sp.label();
                ctx.method_25303(tr, trim(tr, lbl, pw - 24), px + 19, sy,
                        sp.isRunning() ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED);
                sy += 16;
            }
        }
        y += progH + 8;

        // 2. 子智能体 (Specialized Subagents)
        int subH = 26 + Math.max(1, subagents.size()) * 19;
        CodexChromeRenderer.drawBorderedBox(ctx, px, y, pw, subH,
                CodexChromeRenderer.COL_CARD, CodexChromeRenderer.COL_CARD_BORDER);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Sub-Agent", "子智能体"), px + 8, y + 7, CodexChromeRenderer.COL_TEXT);
        int subY = y + 22;
        if (subagents.isEmpty()) {
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Docs / Diagnostics / Catalog", "资料员 / 勘测员 / 物品专员"), px + 8, subY, CodexChromeRenderer.COL_DIM);
        } else {
            for (HarnessHudState.StageStepItem sp : subagents) {
                String name = sp.subagentName().isEmpty() ? sp.label() : sp.subagentName();
                int dc = sp.isDone() ? CodexChromeRenderer.COL_EMERALD
                        : (sp.isFailed() ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_HARNESS_ACCENT);
                ctx.method_25294(px + 8, subY + 2, px + 13, subY + 7, dc);
                String ms = sp.elapsedMs() > 0 ? (sp.elapsedMs() + "ms") : (sp.isRunning() ? net.liuhui.ai.hud.HudI18n.t("Running", "运行中") : "");
                int mw = tr.method_1727(ms);
                ctx.method_25303(tr, trim(tr, name, pw - mw - 26), px + 17, subY + 1, CodexChromeRenderer.COL_TEXT);
                ctx.method_25303(tr, ms, px + pw - mw - 7, subY + 1, CodexChromeRenderer.COL_DIM);
                subY += 19;
            }
        }
        y += subH + 8;

        // 3. 服务器概览
        HarnessHudState.OverviewData ov = st.getOverview();
        CodexChromeRenderer.drawBorderedBox(ctx, px, y, pw, 86,
                CodexChromeRenderer.COL_CARD, CodexChromeRenderer.COL_CARD_BORDER);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Server Overview", "服务器概览"), px + 8, y + 7, CodexChromeRenderer.COL_TEXT);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("World: ", "世界：") + trim(tr, ov.world().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Spawn", "主城") : ov.world(), pw - 42),
                px + 8, y + 21, CodexChromeRenderer.COL_MUTED);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Time: ", "时间：") + (ov.beijingTime().isBlank() ? "--:--" : ov.beijingTime()),
                px + 8, y + 33, CodexChromeRenderer.COL_MUTED);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Online ", "在线 ") + ov.onlinePlayers() + net.liuhui.ai.hud.HudI18n.t(" · Trains ", " · 列车 ") + ov.activeTrains(),
                px + 8, y + 45, CodexChromeRenderer.COL_MUTED);
        ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Context ", "上下文 ") + st.formatContextPercent(),
                px + 8, y + 58, CodexChromeRenderer.COL_MUTED);
        int barX = px + 8, barW = pw - 16, barY = y + 71;
        ctx.method_25294(barX, barY, barX + barW, barY + 4, CodexChromeRenderer.COL_TRACK);
        float ratio = st.getContextUsageRatio();
        if (ratio > 0f) {
            ctx.method_25294(barX, barY, barX + Math.max(2, Math.round(barW * ratio)), barY + 4,
                    ratio >= 0.85f ? CodexChromeRenderer.COL_AMBER : CodexChromeRenderer.COL_HARNESS_ACCENT);
        }
        ctx.method_44380();
    }

    // =========================================================================
    // 5. Center Feed (Right-aligned user pills + open assistant typography + Agent inbox cards)
    // =========================================================================

    public void renderFeed(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int mouseX, int mouseY, long now, HarnessHudState st,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        HudLayoutMetrics.Rect center = layout.centerRect();
        HudLayoutMetrics.Rect vp = layout.feedViewportRect();
        int cLeft = center.x(), cRight = center.right();
        int feedTop = vp.y(), feedBottom = vp.bottom(), viewportH = vp.h();
        int contentX = layout.contentX(), contentW = layout.contentW();

        float fs = Math.max(0.75f, Math.min(1.30f, layout.uiScale()));
        int lineStep = Math.max(9, Math.round(10.5f * fs));
        int smallStep = Math.max(8, Math.round(9.5f * fs));
        int chipH = Math.max(15, Math.round(15.0f * fs));
        int pillRowMaxW = computePillRowMaxWidth(contentW);
        int userMaxW = Math.max(80, Math.round(contentW * 0.72f));
        int userTextMaxW = Math.max(44, (int) Math.floor((userMaxW - 20) / fs));
        int aiTextMaxW = Math.max(48, (int) Math.floor((contentW - 20) / fs));

        List<HarnessHudState.FeedEntry> entries = st.getFeed();
        List<HarnessHudState.AgentInboxItem> inboxItems = st.getUiMode() == HarnessHudState.UiMode.AGENT
                ? st.getAgentInbox() : List.of();
        boolean showLiveThink = st.isBusy() && st.getUiMode() != HarnessHudState.UiMode.CHAT;

        // Build unified height list: [inbox cards..., feed entries..., active thinking card?]
        List<Integer> heights = new ArrayList<>();
        for (HarnessHudState.AgentInboxItem inb : inboxItems) {
            int msgLines = wrapLines(tr, inb.message(), aiTextMaxW).size();
            heights.add(24 + msgLines * lineStep + 22);
        }
        for (HarnessHudState.FeedEntry e : entries) {
            String visText = st.getVisibleTextForEntry(e, now);
            if (e.isUser()) {
                int ul = wrapLines(tr, visText, userTextMaxW).size();
                heights.add(ul * lineStep + 12);
            } else {
                List<String> lines = wrapLines(tr, visText, aiTextMaxW);
                int stepsH = measureStepsSummaryHeight(e, st.isStepsExpanded(e.id()), smallStep);
                int trH = measureTraceHeightScaled(e, st.isTracesExpanded(), smallStep);
                int nH = (e.fallbackNotice() != null && !e.fallbackNotice().isBlank()) ? (smallStep + 4) : 0;
                int actionRowH = measureActionRowsHeight(tr, e, st, pillRowMaxW, chipH, Math.min(1.15f, fs));
                int planH = measurePendingPlanHeight(tr, e, st, aiTextMaxW, smallStep, chipH);
                heights.add(18 + stepsH + trH + nH + lines.size() * lineStep + planH + actionRowH + 8);
            }
        }
        int liveThinkH = 0;
        if (showLiveThink) {
            int stepCnt = st.getActiveSteps().size();
            liveThinkH = 22 + Math.min(5, stepCnt) * (smallStep + 3) + (stepCnt == 0 ? smallStep + 4 : 4);
            heights.add(liveThinkH);
        }

        HudLayoutMetrics.FeedLayoutResult heightProbe = HudLayoutMetrics.computeFeedLayout(heights, feedBottom, 0);
        int totalFeedH = heightProbe.totalContentHeight();
        st.updateScrollBounds(totalFeedH, viewportH);
        HudLayoutMetrics.FeedLayoutResult feedLayout = HudLayoutMetrics.computeFeedLayout(heights, feedBottom, st.getScrollOffset());

        if (feedBottom <= feedTop) return;
        ctx.method_44379(cLeft + 1, feedTop, cRight - 1, feedBottom);

        if (heights.isEmpty()) {
            renderEmptyState(ctx, tr, center, feedTop, viewportH, contentW, fs, lineStep, st);
            ctx.method_44380();
            return;
        }

        int slot = 0;
        // A. Render Agent proactive inbox cards with inline decision pills
        for (HarnessHudState.AgentInboxItem inb : inboxItems) {
            int topY = feedLayout.cardTops()[slot];
            int botY = feedLayout.cardBottoms()[slot];
            int cardH = heights.get(slot);
            slot++;
            if (botY >= feedTop - 10 && topY <= feedBottom + 10) {
                renderAgentInboxCard(ctx, tr, contentX, topY, contentW, cardH, fs, lineStep, chipH,
                        inb, mouseX, mouseY, feedTop, feedBottom, hits, playClick);
            }
        }

        // B. Render chat Feed entries
        for (HarnessHudState.FeedEntry e : entries) {
            int topY = feedLayout.cardTops()[slot];
            int botY = feedLayout.cardBottoms()[slot];
            int cardH = heights.get(slot);
            slot++;
            if (botY < feedTop - 10 || topY > feedBottom + 10) continue;

            if (e.isUser()) {
                // Compact right-aligned dark rounded pill (max ~72% width!)
                List<String> uLines = wrapLines(tr, e.text(), userTextMaxW);
                int maxLinePx = 0;
                for (String ul : uLines) {
                    maxLinePx = Math.max(maxLinePx, Math.round(tr.method_1727(ul) * fs));
                }
                int pillW = Math.min(userMaxW, Math.max(36, maxLinePx + 20));
                int pillX = contentX + contentW - pillW;
                CodexChromeRenderer.drawBorderedBox(ctx, pillX, topY, pillW, cardH,
                        CodexChromeRenderer.COL_USER_PILL, CodexChromeRenderer.COL_USER_PILL_BORDER);
                int ty = topY + 6;
                for (String ul : uLines) {
                    drawScaledText(ctx, tr, ul, pillX + 10, ty, fs, CodexChromeRenderer.COL_TEXT);
                    ty += lineStep;
                }
            } else {
                // Clean open typography directly on canvas (subtle 2px left accent bar, NO heavy double-box!)
                int accentCol = e.isError() ? CodexChromeRenderer.COL_RED
                        : ("AGENT".equals(e.mode()) ? CodexChromeRenderer.COL_AGENT_ACCENT
                        : ("CHAT".equals(e.mode()) ? CodexChromeRenderer.COL_CHAT_ACCENT : CodexChromeRenderer.COL_HARNESS_ACCENT));
                ctx.method_25294(contentX + 2, topY + 4, contentX + 4, botY - 4, (0x88 << 24) | (accentCol & 0x00FFFFFF));

                if (st.isTypewriterActive()) {
                    addClampedHitBox(hits, contentX, topY, contentW, 18, feedTop, feedBottom, st::finishTypewriterNow);
                }

                // Header
                CodexChromeRenderer.drawAvatar(ctx, e.personaId(), contentX + 10, topY + 2, 13);
                String speedPart = HarnessHudState.formatCardSpeed(e.tokPerSec());
                String timePart = e.elapsedMs() > 0 ? String.format(Locale.US, "%.1fs", e.elapsedMs() / 1000.0) : "";
                String meta = (!timePart.isEmpty() && !speedPart.isEmpty()) ? (" · " + timePart + " · " + speedPart)
                        : (!timePart.isEmpty() ? (" · " + timePart) : "");
                String title = stripLeadingIcon(e.personaBadge()) + meta;
                float smFs = Math.min(1.1f, fs);
                drawScaledText(ctx, tr, trim(tr, title, Math.max(40, (int) Math.floor((contentW - 36) / smFs))),
                        contentX + 27, topY + 4, smFs, e.isError() ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_MUTED);
                int cy = topY + 18;

                // Collapsible real-step Thinking Chain summary above finalized reply!
                if (!e.steps().isEmpty()) {
                    boolean exp = st.isStepsExpanded(e.id());
                    String sTime = e.elapsedMs() > 0 ? String.format(Locale.US, net.liuhui.ai.hud.HudI18n.t(" · %.1fs", " · 耗时 %.1fs"), e.elapsedMs() / 1000.0) : "";
                    String sumLbl = net.liuhui.ai.hud.HudI18n.t("Completed · ", "已完成 · 经历 ") + e.steps().size() + net.liuhui.ai.hud.HudI18n.t(" steps", " 个步骤") + sTime + (exp ? " ▾" : " ▸");
                    int sw = Math.min(contentW - 20, Math.round(tr.method_1727(sumLbl) * smFs) + 12);
                    int shRow = smallStep + 4;
                    boolean hov = inRect(mouseX, mouseY, contentX + 10, cy, sw, shRow) && mouseY >= feedTop && mouseY <= feedBottom;
                    CodexChromeRenderer.drawBorderedBox(ctx, contentX + 10, cy, sw, shRow,
                            hov ? 0xFF232632 : CodexChromeRenderer.COL_THINK_BG, CodexChromeRenderer.COL_THINK_BORDER);
                    drawScaledText(ctx, tr, trim(tr, sumLbl, Math.max(30, (int) Math.floor((sw - 8) / smFs))),
                            contentX + 15, cy + 2, smFs, CodexChromeRenderer.COL_HARNESS_ACCENT);
                    long entryId = e.id();
                    addClampedHitBox(hits, contentX + 10, cy, sw, shRow, feedTop, feedBottom, () -> {
                        playClick.accept(1.1f);
                        st.toggleStepsExpanded(entryId);
                    });
                    cy += shRow + 3;
                    if (exp) {
                        for (HarnessHudState.StageStepItem sp : e.steps()) {
                            String g = sp.isFailed() ? "✕ " : "✓ ";
                            int col = sp.isFailed() ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_EMERALD;
                            String detail = sp.detail().isEmpty() ? "" : (" · " + sp.detail());
                            String sa = sp.subagentName().isEmpty() ? "" : ("[" + sp.subagentName() + "] ");
                            drawScaledText(ctx, tr, trim(tr, g + sa + sp.label() + detail, aiTextMaxW - 8),
                                    contentX + 16, cy, smFs, col);
                            cy += smallStep + 2;
                        }
                        cy += 2;
                    }
                }

                // Legacy trace accordion (shown only if no structured steps)
                if (e.steps().isEmpty() && !e.traces().isEmpty()) {
                    int subCnt = HarnessHudState.countSubAgentTraces(e.traces());
                    String accLbl = (st.isTracesExpanded() ? "▼ " : "▶ ")
                            + (subCnt > 0 ? (net.liuhui.ai.hud.HudI18n.t("Sub-Agents (", "子代理 (") + subCnt + ") · " + e.traces().size() + net.liuhui.ai.hud.HudI18n.t(" steps", " 步")) : (net.liuhui.ai.hud.HudI18n.t("Tool Calls (", "工具调用 (") + e.traces().size() + ")"));
                    int accW = Math.min(contentW - 20, Math.round(tr.method_1727(accLbl) * smFs) + 10);
                    int accH = smallStep + 4;
                    if (inRect(mouseX, mouseY, contentX + 10, cy, accW, accH) && mouseY >= feedTop && mouseY <= feedBottom) {
                        CodexChromeRenderer.drawHoverPill(ctx, contentX + 10, cy, accW, accH);
                    }
                    drawScaledText(ctx, tr, accLbl, contentX + 13, cy + 2, smFs, CodexChromeRenderer.COL_MUTED);
                    addClampedHitBox(hits, contentX + 10, cy, accW, accH, feedTop, feedBottom, () -> {
                        playClick.accept(1.1f);
                        st.toggleTracesExpanded();
                    });
                    cy += accH + 2;
                    if (st.isTracesExpanded()) {
                        for (HarnessHudState.TraceItem trItem : e.traces()) {
                            String pill = (trItem.ok() ? "✓ " : "✗ ") + trItem.tool() + " · " + trItem.elapsedMs() + "ms";
                            drawScaledText(ctx, tr, trim(tr, pill, aiTextMaxW - 8), contentX + 16, cy, smFs,
                                    trItem.ok() ? CodexChromeRenderer.COL_MUTED : CodexChromeRenderer.COL_RED);
                            cy += smallStep + 2;
                        }
                        cy += 2;
                    }
                }

                // Fallback notice
                if (e.fallbackNotice() != null && !e.fallbackNotice().isBlank()) {
                    drawScaledText(ctx, tr, trim(tr, e.fallbackNotice(), aiTextMaxW),
                            contentX + 10, cy, smFs, CodexChromeRenderer.COL_AMBER);
                    cy += smallStep + 4;
                }

                // Open body typography directly on dark canvas
                String visText = st.getVisibleTextForEntry(e, now);
                int txtCol = e.isError() ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_TEXT;
                for (String line : wrapLines(tr, visText, aiTextMaxW)) {
                    drawScaledText(ctx, tr, line, contentX + 10, cy, fs, txtCol);
                    cy += lineStep;
                }

                // V4-HUD03: Inline PendingPlan approval card (HARNESS mode ONLY!)
                if (!e.isError() && e.pendingPlan() != null && e.pendingPlan().isValid()
                        && st.getUiMode() == HarnessHudState.UiMode.HARNESS) {
                    cy = renderPendingPlanCard(ctx, tr, contentX + 10, cy + 3, contentW - 20,
                            aiTextMaxW, Math.min(1.1f, fs), smallStep, chipH, e.pendingPlan(),
                            mouseX, mouseY, feedTop, feedBottom, st, hits, playClick);
                }

                // Inline action chips, fallback lock pill, ERROR_CARD retry pills
                float chFs = Math.min(1.15f, fs);
                int pillStartX = contentX + PILL_ROW_SIDE_PAD;
                int ax = pillStartX, ay = cy + 3;
                boolean anyPill = false;

                // V4-HUD02: Chat mode is strictly read-only — suppress executable Harness action buttons!
                if (!e.isError() && !e.actions().isEmpty() && st.getUiMode() != HarnessHudState.UiMode.CHAT) {
                    for (HarnessHudState.ActionItem act : e.actions()) {
                        String lbl = "▶ " + act.label();
                        int aw = Math.min(pillRowMaxW, Math.round(tr.method_1727(lbl) * chFs) + 12);
                        if (shouldWrapPill(anyPill, ax - pillStartX, aw, pillRowMaxW)) { ax = pillStartX; ay += chipH + 3; }
                        drawCardChip(ctx, tr, ax, ay, aw, chipH, chFs, lbl, CodexChromeRenderer.COL_EMERALD, mouseX, mouseY, feedTop, feedBottom);
                        String aType = act.type(), aTarget = act.target();
                        addClampedHitBox(hits, ax, ay, aw, chipH, feedTop, feedBottom, () -> {
                            playClick.accept(1.25f);
                            HarnessNetworking.sendAction(aType, aTarget);
                        });
                        ax += aw + PILL_ROW_GAP;
                        anyPill = true;
                    }
                }
                if (!e.isError() && !e.fallbackFromModel().isBlank() && !e.actualModelId().isBlank()) {
                    String lbl = net.liuhui.ai.hud.HudI18n.t("Fixed: ", "固定使用 ") + e.actualModelId();
                    int aw = Math.min(pillRowMaxW, Math.round(tr.method_1727(lbl) * chFs) + 12);
                    if (shouldWrapPill(anyPill, ax - pillStartX, aw, pillRowMaxW)) { ax = pillStartX; ay += chipH + 3; }
                    drawCardChip(ctx, tr, ax, ay, aw, chipH, chFs, lbl, CodexChromeRenderer.COL_BLUE_TEXT, mouseX, mouseY, feedTop, feedBottom);
                    String lockModel = e.actualModelId();
                    addClampedHitBox(hits, ax, ay, aw, chipH, feedTop, feedBottom, () -> {
                        playClick.accept(1.2f);
                        st.selectModelLocally(lockModel);
                        HarnessNetworking.sendSetModelThinking(st.getSelectedModel(), st.getSelectedThinking());
                    });
                    ax += aw + PILL_ROW_GAP;
                    anyPill = true;
                }
                if (e.isError() && !e.suggestedModels().isEmpty()) {
                    for (HarnessHudState.SuggestedModelItem sm : e.suggestedModels()) {
                        String lbl = net.liuhui.ai.hud.HudI18n.t("Switch to ", "切至 ") + sm.label() + (e.retryQuestion().isBlank() ? "" : net.liuhui.ai.hud.HudI18n.t(" & retry", " 并重发"));
                        int aw = Math.min(pillRowMaxW, Math.round(tr.method_1727(lbl) * chFs) + 12);
                        if (shouldWrapPill(anyPill, ax - pillStartX, aw, pillRowMaxW)) { ax = pillStartX; ay += chipH + 3; }
                        drawCardChip(ctx, tr, ax, ay, aw, chipH, chFs, lbl, CodexChromeRenderer.COL_AMBER, mouseX, mouseY, feedTop, feedBottom);
                        String tm = sm.id(), rq = e.retryQuestion(), os = e.sessionId();
                        boolean oro = e.readOnly();
                        addClampedHitBox(hits, ax, ay, aw, chipH, feedTop, feedBottom, () -> {
                            playClick.accept(1.2f);
                            if (!rq.isBlank() && !st.isBusy()) {
                                // V4-HUD02 / Carbon P2-04: Never stick CHAT's forced readOnly=true onto a HARNESS retry!
                                boolean retryRo = HarnessHudState.resolveRetryReadOnly(st.getUiMode(), st.isApprovalMode(), oro);
                                HarnessNetworking.sendAskWithOverride(rq, retryRo, tm, os);
                            } else if (rq.isBlank()) {
                                st.selectModelLocally(tm);
                                HarnessNetworking.sendSetModelThinking(st.getSelectedModel(), st.getSelectedThinking());
                            }
                        });
                        ax += aw + PILL_ROW_GAP;
                        anyPill = true;
                    }
                }
                // Ultra-light separator line between turns
                ctx.method_25294(contentX + 8, botY + 3, contentX + contentW - 8, botY + 4, 0x33FFFFFF);
            }
        }

        // C. Active Live Thinking Card (Point #1 of 3-Point Cohesive Motion!)
        if (showLiveThink) {
            int topY = feedLayout.cardTops()[slot];
            renderLiveThinkingCard(ctx, tr, contentX, topY, contentW, liveThinkH, smallStep, now, st);
        }

        ctx.method_44380();

        if (st.getMaxScrollOffset() > 0) {
            int trackX = cRight - 4;
            int trackH = Math.max(20, viewportH - 8);
            int thumbH = Math.max(20, (int) ((viewportH / (float) Math.max(1, totalFeedH)) * trackH));
            float ratio = st.getScrollOffset() / (float) Math.max(1, st.getMaxScrollOffset());
            int thumbY = feedTop + 4 + (int) ((1.0f - ratio) * (trackH - thumbH));
            ctx.method_25294(trackX, thumbY, trackX + 2, thumbY + thumbH, 0x778E8E95);
        }
    }

    private void renderEmptyState(
            class_332 ctx, class_327 tr, HudLayoutMetrics.Rect center,
            int feedTop, int viewportH, int contentW, float fs, int lineStep, HarnessHudState st
    ) {
        int emptyW = Math.min(contentW, 340);
        int emptyX = center.x() + (center.w() - emptyW) / 2;
        int emptyY = feedTop + Math.max(12, (viewportH - 92) / 3);
        HarnessHudState.UiMode mode = st.getUiMode();
        String headline = switch (mode) {
            case AGENT -> "✦ " + st.getAgentName();
            case CHAT -> st.isConnected() ? st.getActivePersonaNameOnly() : "Chat";
            case HARNESS -> "⚡ LiuhuiAI Harness";
            case EPHEMERAL -> net.liuhui.ai.hud.HudI18n.t("◇ Ephemeral Mode", "◇ 无痕会话");
        };
        if (mode == HarnessHudState.UiMode.AGENT) {
            CodexChromeRenderer.drawBorderedBox(ctx, emptyX + (emptyW - 30) / 2, emptyY, 30, 30,
                    CodexChromeRenderer.COL_AGENT_SOFT_BG, CodexChromeRenderer.COL_AGENT_ACCENT);
            ctx.method_25303(tr, "✦", emptyX + (emptyW - 6) / 2, emptyY + 11, CodexChromeRenderer.COL_AGENT_ACCENT);
        } else {
            CodexChromeRenderer.drawAvatar(ctx, st.getActivePersonaId(), emptyX + (emptyW - 30) / 2, emptyY, 30);
        }
        float hFs = Math.min(1.35f, fs * 1.15f);
        int hw = Math.round(tr.method_1727(headline) * hFs);
        drawScaledText(ctx, tr, headline, emptyX + (emptyW - hw) / 2, emptyY + 38, hFs, CodexChromeRenderer.COL_TEXT);

        String sub = switch (mode) {
            case AGENT -> net.liuhui.ai.hud.HudI18n.t("Zero-LLM reminders & updates — chat anytime", "零消耗定时提醒与驻守动态都在这里 · 随时直接对话");
            case CHAT -> net.liuhui.ai.hud.HudI18n.t("Clean chat mode · zero tool popups", "纯粹轻聊 · 无工具弹窗干扰 · 右侧已收起");
            case HARNESS -> net.liuhui.ai.hud.HudI18n.t("Full engineering workspace · tools, sub-agents & live steps", "全功能工程工作台 · 工具 / 子智能体 / 实时思考链");
            case EPHEMERAL -> net.liuhui.ai.hud.HudI18n.t("Text-only Ephemeral mode · no export · auto-purge", "纯文本临时创意模式 · 禁止导出 · 自动定时清除");
        };
        int subWrapW = Math.max(60, (int) Math.floor((emptyW - 18) / fs));
        int sy = emptyY + 42 + Math.round(12 * hFs);
        for (String sl : wrapLines(tr, sub, subWrapW)) {
            int sw = Math.round(tr.method_1727(sl) * fs);
            drawScaledText(ctx, tr, sl, emptyX + (emptyW - sw) / 2, sy, fs, CodexChromeRenderer.COL_MUTED);
            sy += lineStep;
        }
    }

    private void renderAgentInboxCard(
            class_332 ctx, class_327 tr, int x, int y, int w, int h,
            float fs, int lineStep, int chipH, HarnessHudState.AgentInboxItem inb,
            int mouseX, int mouseY, int feedTop, int feedBottom,
            List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        CodexChromeRenderer.drawBorderedBox(ctx, x, y, w, h,
                CodexChromeRenderer.COL_AGENT_SOFT_BG,
                inb.isUnread() ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_AGENT_BORDER);
        ctx.method_25294(x, y, x + 3, y + h, CodexChromeRenderer.COL_AGENT_ACCENT);

        String ts = formatHHmm(inb.createdAtMs());
        ctx.method_25303(tr, "✦ " + trim(tr, inb.title(), w - 68), x + 10, y + 6, CodexChromeRenderer.COL_TEXT);
        ctx.method_25303(tr, ts, x + w - tr.method_1727(ts) - 8, y + 6, CodexChromeRenderer.COL_DIM);

        int my = y + 19;
        int maxW = Math.max(44, (int) Math.floor((w - 20) / fs));
        for (String line : wrapLines(tr, inb.message(), maxW)) {
            drawScaledText(ctx, tr, line, x + 10, my, fs, CodexChromeRenderer.COL_MUTED);
            my += lineStep;
        }

        // Clickable Muse-style inline decision pills!
        int ax = x + 10;
        int ay = my + 3;
        List<HarnessHudState.AgentActionOption> opts = inb.actions().isEmpty()
                ? List.of(
                        new HarnessHudState.AgentActionOption("ACK", net.liuhui.ai.hud.HudI18n.t("Dismiss", "知道了")),
                        new HarnessHudState.AgentActionOption("SNOOZE_10M", net.liuhui.ai.hud.HudI18n.t("Snooze 10m", "10分钟后再提醒")),
                        new HarnessHudState.AgentActionOption("PAUSE_TASK", net.liuhui.ai.hud.HudI18n.t("Pause Task", "暂停该任务")))
                : inb.actions();
        for (HarnessHudState.AgentActionOption opt : opts) {
            int ow = Math.min(w - 20, tr.method_1727(opt.label()) + 12);
            if (ax + ow > x + w - 8) break;
            boolean hov = inRect(mouseX, mouseY, ax, ay, ow, chipH) && mouseY >= feedTop && mouseY <= feedBottom;
            CodexChromeRenderer.drawBorderedBox(ctx, ax, ay, ow, chipH,
                    hov ? 0xFF2B2F52 : 0xFF171928, CodexChromeRenderer.COL_AGENT_BORDER);
            ctx.method_25303(tr, opt.label(), ax + 6, ay + (chipH - 8) / 2,
                    inb.isUnread() ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_MUTED);
            String inboxId = inb.id();
            String dec = opt.id();
            addClampedHitBox(hits, ax, ay, ow, chipH, feedTop, feedBottom, () -> {
                playClick.accept(1.2f);
                HarnessNetworking.sendAgentDecision(inboxId, dec);
            });
            ax += ow + 5;
        }
    }

    private void renderLiveThinkingCard(
            class_332 ctx, class_327 tr, int x, int y, int w, int h,
            int smallStep, long now, HarnessHudState st
    ) {
        CodexChromeRenderer.drawBorderedBox(ctx, x, y, w, h,
                CodexChromeRenderer.COL_THINK_BG, CodexChromeRenderer.COL_THINK_BORDER);
        CodexChromeRenderer.drawShimmerHairline(ctx, x + 1, y, w - 2,
                CodexChromeRenderer.COL_THINK_BORDER, CodexChromeRenderer.COL_HARNESS_ACCENT, now);

        double liveSec = st.getLiveElapsedMs(now) / 1000.0;
        String liveStr = String.format(Locale.US, "%.1fs", liveSec);
        String hdr = trim(tr, "✦ " + (st.getStageText().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Thinking...", "正在思考...") : st.getStageText()), w - 60);
        drawShimmerText(ctx, tr, hdr, x + 8, y + 6, now);
        ctx.method_25303(tr, liveStr, x + w - tr.method_1727(liveStr) - 8, y + 6, CodexChromeRenderer.COL_HARNESS_ACCENT);

        List<HarnessHudState.StageStepItem> steps = st.getActiveSteps();
        int sy = y + 19;
        if (!steps.isEmpty()) {
            int maxShow = Math.min(5, steps.size());
            int start = Math.max(0, steps.size() - maxShow);
            for (int i = start; i < steps.size(); i++) {
                HarnessHudState.StageStepItem sp = steps.get(i);
                String g = sp.isDone() ? "✓ " : (sp.isFailed() ? "✕ " : "● ");
                int col = sp.isDone() ? CodexChromeRenderer.COL_EMERALD
                        : (sp.isFailed() ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_HARNESS_ACCENT);
                String line = g + (sp.subagentName().isEmpty() ? "" : "[" + sp.subagentName() + "] ")
                        + sp.label() + (sp.detail().isEmpty() ? "" : " · " + sp.detail());
                if (sp.isRunning()) {
                    drawShimmerText(ctx, tr, trim(tr, line, w - 20), x + 10, sy, now);
                } else {
                    ctx.method_25303(tr, trim(tr, line, w - 20), x + 10, sy, col);
                }
                sy += smallStep + 3;
            }
        }
    }

    // =========================================================================
    // 6. Status Notice & @ Mention Popup (live elapsed timer now inside Feed!)
    // =========================================================================

    public void renderBusyBarAndMentions(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            long now, HarnessHudState st, List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int contentX = layout.contentX(), contentW = layout.contentW();
        int composerY = layout.composerRect().y();

        if (st.isBusy()) {
            int barY = composerY - 16;
            CodexChromeRenderer.drawShimmerHairline(ctx, contentX + 4, barY + 12, contentW - 8,
                    0xFF282B36, CodexChromeRenderer.COL_HARNESS_ACCENT, now);
            String live = String.format(Locale.US, "✦ %.1fs · %s",
                    st.getLiveElapsedMs(now) / 1000.0,
                    st.getStageText().isBlank() ? net.liuhui.ai.hud.HudI18n.t("Thinking...", "思考中...") : st.getStageText());
            drawShimmerText(ctx, tr, trim(tr, live, contentW - 12), contentX + 6, barY + 1, now);
        }

        String statusNotice = st.getStatusNotice(now);
        if (!statusNotice.isEmpty()) {
            int noticeY = st.isBusy() ? (composerY - 33) : (composerY - 17);
            noticeY = Math.max(layout.topBarHeight() + 2, noticeY);
            CodexChromeRenderer.drawSubtlePill(ctx, contentX, noticeY, contentW, 14);
            ctx.method_25303(tr, trim(tr, "ⓘ " + statusNotice, contentW - 14), contentX + 7, noticeY + 3, CodexChromeRenderer.COL_AMBER);
        }

        List<HarnessHudState.PersonaItem> suggestions = st.getMentionSuggestions();
        if (!suggestions.isEmpty() && st.getPopoverMode() == HarnessHudState.PopoverMode.NONE) {
            int popH = suggestions.size() * 19 + 8;
            int popBaseY = st.isBusy()
                    ? (statusNotice.isEmpty() ? composerY - 22 : composerY - 38)
                    : (statusNotice.isEmpty() ? composerY - 4 : composerY - 22);
            int popY = Math.max(layout.topBarHeight() + 4, popBaseY - popH);
            int popW = Math.min(220, contentW);
            CodexChromeRenderer.drawPopoverCard(ctx, contentX, popY, popW, popH);
            int sel = st.getClampedMentionSelectedIdx(suggestions.size());
            for (int i = 0; i < suggestions.size(); i++) {
                HarnessHudState.PersonaItem p = suggestions.get(i);
                int ry = popY + 4 + i * 19;
                if (i == sel) CodexChromeRenderer.drawHoverPill(ctx, contentX + 4, ry, popW - 8, 17);
                CodexChromeRenderer.drawAvatar(ctx, p.id(), contentX + 8, ry + 2, 13);
                ctx.method_25303(tr, trim(tr, "@" + p.name() + " · " + p.id(), popW - 32),
                        contentX + 26, ry + 5, i == sel ? CodexChromeRenderer.COL_TEXT : CodexChromeRenderer.COL_MUTED);
                HarnessHudState.PersonaItem chosen = p;
                hits.add(new HudLayoutMetrics.HitBox(contentX + 4, ry, popW - 8, 17, () -> {
                    playClick.accept(1.15f);
                    st.applyMentionSuggestion(chosen);
                }));
            }
        }
    }

    // =========================================================================
    // 7. Bottom Composer (Codex Model/Thinking preserved + Red ■ Stop Button!)
    // =========================================================================

    public int countComposerLines(class_327 tr, String draft, int contentW, float uiScale) {
        if (draft == null || draft.isEmpty()) return 1;
        float compFs = Math.max(0.75f, Math.min(1.30f, uiScale));
        int maxW = Math.max(40, (int) Math.floor(Math.max(60, contentW - 24) / compFs));
        return Math.max(1, Math.min(HudLayoutMetrics.MAX_COMPOSER_LINES, wrapLinesWithOffsets(tr, draft, maxW).size()));
    }

    public void renderComposer(
            class_332 ctx, class_327 tr, HudLayoutMetrics layout,
            int mouseX, int mouseY, long now, HarnessHudState st,
            boolean composerFocused, List<HudLayoutMetrics.HitBox> hits,
            Consumer<Float> playClick, Runnable submitDraft
    ) {
        HudLayoutMetrics.Rect comp = layout.composerRect();
        int contentX = comp.x(), composerY = comp.y(), contentW = comp.w(), composerH = comp.h();
        float compFs = layout.composerFontScale();
        int lineStep = layout.composerLineStep();
        int maxVisLines = layout.composerLineCount();
        HarnessHudState.UiMode mode = st.getUiMode();

        CodexChromeRenderer.drawComposerCard(ctx, contentX, composerY, contentW, composerH);
        // Point #2 of 3-Point Cohesive Motion: subtle animated border glow while busy!
        if (st.isBusy()) {
            int glow = mode == HarnessHudState.UiMode.AGENT
                    ? CodexChromeRenderer.COL_AGENT_ACCENT : CodexChromeRenderer.COL_HARNESS_ACCENT;
            CodexChromeRenderer.drawShimmerHairline(ctx, contentX + 10, composerY, contentW - 20, 0x3360A5FA, glow, now);
            CodexChromeRenderer.drawShimmerHairline(ctx, contentX + 10, composerY + composerH - 1, contentW - 20, 0x2260A5FA, glow, now + 750L);
        } else if (composerFocused && st.getPopoverMode() == HarnessHudState.PopoverMode.NONE) {
            ctx.method_25294(contentX + 8, composerY, contentX + contentW - 8, composerY + 1, 0x664A4A55);
            ctx.method_25294(contentX + 8, composerY + composerH - 1, contentX + contentW - 8, composerY + composerH, 0x664A4A55);
        }

        int textX = contentX + 11;
        int textY = composerY + 6;
        int textMaxW = Math.max(60, contentW - 22);
        int effectiveMaxWidth = Math.max(40, (int) Math.floor(textMaxW / compFs));
        int caretH = Math.max(8, Math.round(9.5f * compFs));
        String draft = st.getInputDraft();

        lastComposerTextX = textX;
        lastComposerTextY = textY;
        lastComposerLineStep = lineStep;
        lastComposerFontScale = compFs;

        boolean showCaret = composerFocused
                && (now / 500L) % 2L == 0L
                && !st.isAllSelected()
                && st.getPopoverMode() == HarnessHudState.PopoverMode.NONE;

        if (draft.isEmpty()) {
            lastComposerVisibleLines = List.of(new WrappedLine(0, 0, ""));
            String placeholder = switch (mode) {
                case AGENT -> net.liuhui.ai.hud.HudI18n.t("Message your Personal Agent...", "向驻守代理交代或聊天...");
                case CHAT -> net.liuhui.ai.hud.HudI18n.t("With ", "和 ") + st.getActivePersonaNameOnly() + net.liuhui.ai.hud.HudI18n.t(" — say hi...", " 轻松聊两句...");
                case HARNESS -> net.liuhui.ai.hud.HudI18n.t("Ask Ops Harness... (Shift+Enter newline)", "交给 Harness 执行或提问 (Shift+Enter 换行)");
                case EPHEMERAL -> net.liuhui.ai.hud.HudI18n.t("Ephemeral prompt (text-only · no memory · no export)...", "输入临时创意构想（纯文本 · 不入记忆 · 禁止导出）...");
            };
            drawScaledText(ctx, tr, trim(tr, placeholder, effectiveMaxWidth),
                    textX + (composerFocused ? 2 : 0), textY, compFs, CodexChromeRenderer.COL_DIM);
            if (showCaret) ctx.method_25294(textX, textY - 1, textX + 1, textY + caretH, CodexChromeRenderer.COL_TEXT);
        } else {
            List<WrappedLine> allLines = wrapLinesWithOffsets(tr, draft, effectiveMaxWidth);
            int curPos = Math.max(0, Math.min(draft.length(), st.getCursorPos()));
            int caretLineIdx = findCaretLineIndex(allLines, curPos);
            int firstLine = allLines.size() > maxVisLines
                    ? Math.max(0, Math.min(allLines.size() - maxVisLines, caretLineIdx - maxVisLines + 1)) : 0;
            int endLine = Math.min(allLines.size(), firstLine + maxVisLines);
            List<WrappedLine> visLines = allLines.subList(firstLine, endLine);
            lastComposerVisibleLines = List.copyOf(visLines);

            for (int i = 0; i < visLines.size(); i++) {
                WrappedLine wl = visLines.get(i);
                int ly = textY + i * lineStep;
                if (st.isAllSelected() && !wl.text().isEmpty()) {
                    int selW = Math.min(textMaxW, Math.round(tr.method_1727(wl.text()) * compFs));
                    ctx.method_25294(textX - 1, ly - 1, textX + selW + 1, ly + caretH, 0x551D72F3);
                }
                drawScaledText(ctx, tr, wl.text(), textX, ly, compFs, CodexChromeRenderer.COL_TEXT);
                if (showCaret && (firstLine + i) == caretLineIdx) {
                    int localEnd = Math.max(wl.startIdx(), Math.min(wl.endIdx(), curPos));
                    String before = draft.substring(wl.startIdx(), localEnd).replace("\n", "");
                    int caretX = textX + Math.min(textMaxW, Math.round(tr.method_1727(before) * compFs));
                    ctx.method_25294(caretX, ly - 1, caretX + 1, ly + caretH, CodexChromeRenderer.COL_TEXT);
                }
            }
        }

        // Bottom Toolbar Row
        int row2Y = composerY + layout.composerInputH() + 3;
        int btnH = Math.max(15, Math.min(18, layout.composerRow2Height() - 6));

        // + Quick Menu button
        int plusX = contentX + 8;
        if (inRect(mouseX, mouseY, plusX, row2Y, 18, btnH) || st.getPopoverMode() == HarnessHudState.PopoverMode.PLUS_MENU) {
            CodexChromeRenderer.drawHoverPill(ctx, plusX, row2Y, 18, btnH);
        }
        ctx.method_25303(tr, "+", plusX + 6, row2Y + (btnH - 8) / 2, CodexChromeRenderer.COL_TEXT);
        hits.add(new HudLayoutMetrics.HitBox(plusX, row2Y, 18, btnH, () -> {
            playClick.accept(1.1f);
            st.togglePopover(HarnessHudState.PopoverMode.PLUS_MENU);
        }));

        // Right-most button: Blue ↑ Send (idle) OR Red ■ Stop (while busy!)
        int sendSize = Math.max(16, Math.min(20, btnH + 2));
        int sendX = contentX + contentW - sendSize - 8;
        int sendY = row2Y - 1;
        boolean sendHov = inRect(mouseX, mouseY, sendX, sendY, sendSize, sendSize);
        if (st.isBusy()) {
            CodexChromeRenderer.drawStopButton(ctx, sendX, sendY, sendSize, sendHov, now);
            hits.add(new HudLayoutMetrics.HitBox(sendX, sendY, sendSize, sendSize, () -> {
                playClick.accept(0.85f);
                HarnessNetworking.sendCancelRequest(st.getActiveRequestId());
            }));
        } else {
            boolean canSendNow = !draft.trim().isEmpty();
            CodexChromeRenderer.drawSendButton(ctx, sendX, sendY, sendSize, !canSendNow, sendHov);
            hits.add(new HudLayoutMetrics.HitBox(sendX, sendY, sendSize, sendSize, submitDraft));
        }

        int rightLimitX = sendX - 4;
        int leftLimitX = plusX + 22;

        // Character counter warning near 360 cap
        int cpLen = HarnessHudState.codePointLength(draft);
        int maxCp = st.getMaxQuestionCodepoints();
        if (cpLen >= Math.max(1, maxCp - 40)) {
            String cpLbl = cpLen + "/" + maxCp;
            int cpW = tr.method_1727(cpLbl) + 4;
            int cpX = rightLimitX - cpW;
            ctx.method_25303(tr, cpLbl, cpX + 2, row2Y + (btnH - 8) / 2,
                    cpLen >= maxCp ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_AMBER);
            rightLimitX = cpX - 4;
        }

        if (mode == HarnessHudState.UiMode.HARNESS) {
            // Antigravity telemetry + PRESERVED Codex Model & Thinking Triggers!
            String ctxStr = net.liuhui.ai.hud.HudI18n.t("Context ", "上下文 ") + st.formatContextPercent();
            String tpsStr = st.getLastTokPerSec() > 0 ? HarnessHudState.formatCardSpeed(st.getLastTokPerSec()) : "";
            String teleStr = tpsStr.isEmpty() ? ctxStr : (ctxStr + " · " + tpsStr);
            int teleW = tr.method_1727(teleStr);

            // Codex Model + Thinking Trigger (always clickable!)
            String modelLabel = st.getSelectedModelDisplayLabel();
            String thinkCn = st.isThinkingAdjustable()
                    ? HarnessHudState.thinkingLabelCn(st.getSelectedThinking()) : net.liuhui.ai.hud.HudI18n.t("Fixed", "固定");
            int maxTrigW = Math.max(48, rightLimitX - leftLimitX - (contentW >= 340 ? teleW + 12 : 4));
            String trigModel = trim(tr, modelLabel, Math.max(20, maxTrigW - tr.method_1727(thinkCn + " ▾") - 10));
            String trigFull = trigModel + " " + thinkCn + " ▾";
            int trigW = Math.min(maxTrigW, tr.method_1727(trigFull) + 10);

            int trigX = leftLimitX;
            boolean mtOpen = st.getPopoverMode() == HarnessHudState.PopoverMode.THINKING_SLIDER
                    || st.getPopoverMode() == HarnessHudState.PopoverMode.MODEL_LIST;
            if (mtOpen || inRect(mouseX, mouseY, trigX, row2Y, trigW, btnH)) {
                CodexChromeRenderer.drawHoverPill(ctx, trigX, row2Y, trigW, btnH);
            }
            ctx.method_25303(tr, trigModel, trigX + 5, row2Y + (btnH - 8) / 2, CodexChromeRenderer.COL_TEXT);
            int mlW = tr.method_1727(trigModel);
            ctx.method_25303(tr, " " + thinkCn + " ▾", trigX + 5 + mlW, row2Y + (btnH - 8) / 2, CodexChromeRenderer.COL_MUTED);
            hits.add(new HudLayoutMetrics.HitBox(trigX, row2Y, trigW, btnH, () -> {
                playClick.accept(1.15f);
                st.togglePopover(HarnessHudState.PopoverMode.THINKING_SLIDER);
            }));

            if (contentW >= 340 && trigX + trigW + 8 + teleW <= rightLimitX) {
                ctx.method_25303(tr, teleStr, rightLimitX - teleW, row2Y + (btnH - 8) / 2, CodexChromeRenderer.COL_DIM);
            }

            popoverAnchorX = trigX;
            popoverAnchorY = composerY - 6;
        } else if (mode == HarnessHudState.UiMode.CHAT) {
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Chat Only", "只读轻聊"), leftLimitX + 4, row2Y + (btnH - 8) / 2, CodexChromeRenderer.COL_DIM);
            popoverAnchorX = leftLimitX;
            popoverAnchorY = composerY - 6;
        } else {
            ctx.method_25303(tr, net.liuhui.ai.hud.HudI18n.t("Personal Agent · Zero-LLM", "驻守代理 · 零消耗定时"), leftLimitX + 4, row2Y + (btnH - 8) / 2, CodexChromeRenderer.COL_AGENT_ACCENT);
            popoverAnchorX = leftLimitX;
            popoverAnchorY = composerY - 6;
        }
    }

    public int resolveCaretIndexAtMouse(class_327 tr, String draft, double mx, double my) {
        if (draft == null || draft.isEmpty() || lastComposerVisibleLines.isEmpty()) return 0;
        int lineIdx = (int) Math.floor((my - lastComposerTextY) / Math.max(1, lastComposerLineStep));
        lineIdx = Math.max(0, Math.min(lastComposerVisibleLines.size() - 1, lineIdx));
        WrappedLine wl = lastComposerVisibleLines.get(lineIdx);
        double relX = Math.max(0, (mx - lastComposerTextX) / Math.max(0.5f, lastComposerFontScale));
        int bestPos = wl.endIdx();
        double accW = 0.0;
        for (int i = wl.startIdx(); i < wl.endIdx(); ) {
            int cp = draft.codePointAt(i);
            int charLen = Character.charCount(cp);
            int cw = tr.method_1727(draft.substring(i, i + charLen));
            if (accW + cw * 0.5 >= relX) { bestPos = i; break; }
            accW += cw;
            i += charLen;
            bestPos = i;
        }
        return bestPos;
    }

    private static int findCaretLineIndex(List<WrappedLine> lines, int cursorPos) {
        if (lines.isEmpty()) return 0;
        for (int i = 0; i < lines.size(); i++) {
            WrappedLine wl = lines.get(i);
            if (cursorPos >= wl.startIdx() && cursorPos <= wl.endIdx()) {
                if (cursorPos == wl.endIdx() && i + 1 < lines.size() && lines.get(i + 1).startIdx() == cursorPos) {
                    continue;
                }
                return i;
            }
        }
        return lines.size() - 1;
    }

    // =========================================================================
    // Shared Layout Math & Crisp Text Helpers (V2.2.3 invariants preserved!)
    // =========================================================================

    static final int PILL_ROW_SIDE_PAD = 12;
    static final int PILL_ROW_GAP = 5;

    static int computePillRowMaxWidth(int contentW) {
        return Math.max(48, contentW - PILL_ROW_SIDE_PAD * 2);
    }

    static boolean shouldWrapPill(boolean hasPrevPill, int usedRowW, int pillW, int pillRowMaxW) {
        return hasPrevPill && usedRowW + pillW > pillRowMaxW;
    }

    static int countPillRows(int[] rawPillWidths, int pillRowMaxW) {
        if (rawPillWidths == null || rawPillWidths.length == 0) return 0;
        int rows = 1, x = 0;
        for (int rawW : rawPillWidths) {
            int aw = Math.min(pillRowMaxW, rawW);
            if (shouldWrapPill(x > 0, x, aw, pillRowMaxW)) { rows++; x = 0; }
            x += aw + PILL_ROW_GAP;
        }
        return rows;
    }

    private void drawCardChip(
            class_332 ctx, class_327 tr, int x, int y, int w, int h, float fs,
            String label, int color, int mouseX, int mouseY, int feedTop, int feedBottom
    ) {
        boolean hov = inRect(mouseX, mouseY, x, y, w, h) && mouseY >= feedTop && mouseY <= feedBottom;
        if (hov) CodexChromeRenderer.drawHoverPill(ctx, x, y, w, h);
        else CodexChromeRenderer.drawSubtlePill(ctx, x, y, w, h);
        drawScaledText(ctx, tr, trim(tr, label, Math.max(24, (int) Math.floor((w - 10) / fs))),
                x + 5, y + Math.max(3, (h - Math.round(8 * fs)) / 2), fs, color);
    }

    private int measureStepsSummaryHeight(HarnessHudState.FeedEntry e, boolean expanded, int smallStep) {
        if (e.isUser() || e.steps().isEmpty()) return 0;
        int h = smallStep + 7;
        if (expanded) h += e.steps().size() * (smallStep + 2) + 2;
        return h;
    }

    private int measurePendingPlanHeight(
            class_327 tr, HarnessHudState.FeedEntry e, HarnessHudState st,
            int aiTextMaxW, int smallStep, int chipH
    ) {
        if (e.isUser() || e.isError() || e.pendingPlan() == null || !e.pendingPlan().isValid()) return 0;
        if (st.getUiMode() != HarnessHudState.UiMode.HARNESS) return 0;
        HarnessHudState.PendingPlanItem plan = e.pendingPlan();
        int wrapW = Math.max(36, aiTextMaxW - 12);
        int h = smallStep + 10; // header + padding
        if (!plan.summary().isEmpty()) {
            h += wrapLines(tr, plan.summary(), wrapW).size() * (smallStep + 2) + 2;
        }
        // V5.4.2 Dot HUD-02: Compute true wrapped line height for every step so Classic cards never clip or overlap!
        for (int i = 0; i < plan.steps().size(); i++) {
            String line = (i + 1) + ". " + plan.steps().get(i);
            h += Math.max(1, wrapLines(tr, line, wrapW).size()) * (smallStep + 2);
        }
        h += chipH + 10; // button / status row + bottom margin
        return h;
    }

    private int renderPendingPlanCard(
            class_332 ctx, class_327 tr, int x, int y, int w,
            int aiTextMaxW, float smFs, int smallStep, int chipH,
            HarnessHudState.PendingPlanItem plan,
            int mouseX, int mouseY, int feedTop, int feedBottom,
            HarnessHudState st, List<HudLayoutMetrics.HitBox> hits, Consumer<Float> playClick
    ) {
        int cardH = measurePendingPlanHeight(tr, new HarnessHudState.FeedEntry(
                0L, false, false, "default", "", "", "", List.of(), List.of(), 0L, -1.0,
                "", "", "", "", List.of(), "", false, List.of(), "HARNESS", plan), st, aiTextMaxW, smallStep, chipH) - 4;
        if (cardH < 24) return y;
        CodexChromeRenderer.drawBorderedBox(ctx, x, y, w, cardH, 0xFF1A1F2E, CodexChromeRenderer.COL_HARNESS_ACCENT);
        ctx.method_25294(x, y, x + 3, y + cardH, CodexChromeRenderer.COL_HARNESS_ACCENT);

        int py = y + 5;
        drawScaledText(ctx, tr, net.liuhui.ai.hud.HudI18n.t("✦ Pending Plan", "✦ 待批准执行计划"), x + 8, py, smFs, CodexChromeRenderer.COL_HARNESS_ACCENT);
        py += smallStep + 3;

        int wrapW = Math.max(36, aiTextMaxW - 12);
        if (!plan.summary().isEmpty()) {
            for (String line : wrapLines(tr, plan.summary(), wrapW)) {
                drawScaledText(ctx, tr, line, x + 8, py, smFs, CodexChromeRenderer.COL_TEXT);
                py += smallStep + 2;
            }
            py += 2;
        }
        for (int i = 0; i < plan.steps().size(); i++) {
            String line = (i + 1) + ". " + plan.steps().get(i);
            // V5.4.1 Dot H02: Wrap full step parameters instead of truncating with trim()!
            for (String wLine : wrapLines(tr, line, wrapW)) {
                drawScaledText(ctx, tr, wLine, x + 10, py, smFs, CodexChromeRenderer.COL_MUTED);
                py += smallStep + 2;
            }
        }

        py += 2;
        String state = st.getPlanDecisionState(plan.turnId());
        if (state.isEmpty()) {
            long tId = plan.turnId(), gen = plan.generation();
            String pSid = plan.sessionId();
            String pHash = plan.proposalHash();
            boolean truncated = plan.truncated();
            // V5.4.3 Dot P1-2: Align Classic risk gate with AgentHarnessEngine (>=3 steps == HIGH) AND enforce harnessRestricted!
            boolean spawnGuarded = st.isPlanSpawnGuarded(tId, System.currentTimeMillis());
            boolean restrictedViewer = st.isHarnessRestricted();
            boolean highRiskClassicReadOnly = plan.steps().size() >= 3
                    || plan.steps().stream().anyMatch(s -> {
                        String low = s == null ? "" : s.toLowerCase(Locale.ROOT);
                        return low.contains("rank") || low.contains("lp ") || low.contains("reload")
                                || low.contains("give") || low.contains("kill") || low.contains("ban");
                    });
            boolean denyOneClick = truncated || restrictedViewer || spawnGuarded || highRiskClassicReadOnly;
            String approveLbl = truncated ? net.liuhui.ai.hud.HudI18n.t("✕ Truncated (locked)", "✕ 步骤已截断禁批")
                    : (restrictedViewer ? net.liuhui.ai.hud.HudI18n.t("⚠ Restricted preview only", "⚠ 受限身份仅可预览")
                    : (highRiskClassicReadOnly ? net.liuhui.ai.hud.HudI18n.t("⚠ Confirm high-risk plans in ImGui", "⚠ 高危计划请在 ImGui 确认")
                    : (spawnGuarded ? net.liuhui.ai.hud.HudI18n.t("⏳ Cooldown...", "⏳ 确认冷却中...") : net.liuhui.ai.hud.HudI18n.t("✓ Approve Plan", "✓ 批准执行计划"))));
            int appW = Math.min(w - 16, Math.round(tr.method_1727(approveLbl) * smFs) + 12);
            drawCardChip(ctx, tr, x + 8, py, appW, chipH, smFs, approveLbl,
                    denyOneClick ? CodexChromeRenderer.COL_RED : CodexChromeRenderer.COL_EMERALD,
                    mouseX, mouseY, feedTop, feedBottom);
            if (!denyOneClick) {
                addClampedHitBox(hits, x + 8, py, appW, chipH, feedTop, feedBottom, () -> {
                    if (st.getPlanDecisionState(tId).isEmpty() && HarnessNetworking.sendApprovePlan(tId, pSid, gen, pHash)) {
                        st.markPlanDecisionSubmitted(tId, "APPROVED");
                        st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Approve plan request sent", "已发送批准执行请求"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                        playClick.accept(1.25f);
                    } else {
                        playClick.accept(0.8f);
                    }
                });
            }

            String cancelLbl = net.liuhui.ai.hud.HudI18n.t("✕ Cancel Plan", "✕ 取消计划");
            int canW = Math.min(w - 22 - appW, Math.round(tr.method_1727(cancelLbl) * smFs) + 12);
            if (canW > 30) {
                int cx = x + 12 + appW;
                drawCardChip(ctx, tr, cx, py, canW, chipH, smFs, cancelLbl, CodexChromeRenderer.COL_RED,
                        mouseX, mouseY, feedTop, feedBottom);
                addClampedHitBox(hits, cx, py, canW, chipH, feedTop, feedBottom, () -> {
                    if (st.getPlanDecisionState(tId).isEmpty() && HarnessNetworking.sendCancelPlan(tId, pSid, gen)) {
                        st.markPlanDecisionSubmitted(tId, "CANCELLED");
                        st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Cancel plan request sent", "已发送取消计划请求"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
                        playClick.accept(0.9f);
                    } else {
                        playClick.accept(0.8f);
                    }
                });
            }
        } else {
            boolean approved = "APPROVED".equals(state);
            drawScaledText(ctx, tr, approved ? net.liuhui.ai.hud.HudI18n.t("✓ Approval submitted", "✓ 已提交批准请求") : net.liuhui.ai.hud.HudI18n.t("✕ Cancellation submitted", "✕ 已提交取消请求"),
                    x + 8, py + 3, smFs, approved ? CodexChromeRenderer.COL_EMERALD : CodexChromeRenderer.COL_DIM);
        }
        return y + cardH + 4;
    }

    private int measureActionRowsHeight(
            class_327 tr, HarnessHudState.FeedEntry e, HarnessHudState st,
            int pillRowMaxW, int chipH, float chFs
    ) {
        List<String> labels = new ArrayList<>();
        if (!e.isUser() && !e.isError()) {
            // V4-HUD02: Chat mode suppresses executable action buttons!
            if (st.getUiMode() != HarnessHudState.UiMode.CHAT) {
                for (HarnessHudState.ActionItem a : e.actions()) labels.add("▶ " + a.label());
            }
            if (!e.fallbackFromModel().isBlank() && !e.actualModelId().isBlank()) {
                labels.add(net.liuhui.ai.hud.HudI18n.t("Fixed: ", "固定使用 ") + e.actualModelId());
            }
        } else if (e.isError()) {
            String suffix = e.retryQuestion().isBlank() ? "" : net.liuhui.ai.hud.HudI18n.t(" & retry", " 并重发");
            for (HarnessHudState.SuggestedModelItem sm : e.suggestedModels()) {
                labels.add(net.liuhui.ai.hud.HudI18n.t("Switch to ", "切至 ") + sm.label() + suffix);
            }
        }
        if (labels.isEmpty()) return 0;
        int[] rawWidths = new int[labels.size()];
        for (int i = 0; i < labels.size(); i++) {
            rawWidths[i] = Math.round(tr.method_1727(labels.get(i)) * chFs) + 12;
        }
        int rows = countPillRows(rawWidths, pillRowMaxW);
        return rows * chipH + (rows - 1) * 3 + 6;
    }

    private static int measureTraceHeightScaled(HarnessHudState.FeedEntry e, boolean expanded, int smallStep) {
        if (e.isUser() || !e.steps().isEmpty() || e.traces().isEmpty()) return 0;
        int accH = smallStep + 4;
        if (!expanded) return accH + 2;
        return accH + 2 + e.traces().size() * (smallStep + 2) + 2;
    }

    public static void drawScaledText(class_332 ctx, class_327 tr, String text, int x, int y, float scale, int color) {
        if (text == null || text.isEmpty()) return;
        boolean shadow = scale >= 0.90f && scale <= 1.35f;
        if (Math.abs(scale - 1.0f) < 0.01f) {
            ctx.method_51433(tr, text, x, y, color, shadow);
            return;
        }
        var mat = ctx.method_51448();
        mat.pushMatrix();
        mat.translate((float) x, (float) y);
        mat.scale(scale, scale);
        ctx.method_51433(tr, text, 0, 0, color, shadow);
        mat.popMatrix();
    }

    public static void drawShimmerText(class_332 ctx, class_327 tr, String text, int x, int y, long nowMs) {
        if (text == null || text.isEmpty()) return;
        double waveCenter = ((nowMs % 1500L) / 1500.0) * (text.length() + 10) - 5.0;
        int curX = x;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            int len = Character.charCount(cp);
            String ch = text.substring(i, i + len);
            double dist = Math.abs(i - waveCenter);
            float glow = (float) Math.max(0.0, 1.0 - dist / 4.2);
            int col;
            if (i == 0) {
                col = CodexChromeRenderer.COL_HARNESS_ACCENT;
            } else {
                int r = (int) (0x8E + (0xF8 - 0x8E) * glow);
                int g = (int) (0x8E + (0xFA - 0x8E) * glow);
                int b = (int) (0x95 + (0xFC - 0x95) * glow);
                col = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
            ctx.method_25303(tr, ch, curX, y, col);
            curX += tr.method_1727(ch);
            i += len;
        }
    }

    public static List<WrappedLine> wrapLinesWithOffsets(class_327 tr, String text, int maxW) {
        List<WrappedLine> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            out.add(new WrappedLine(0, 0, ""));
            return out;
        }
        int lineStart = 0, curW = 0, i = 0;
        while (i < text.length()) {
            if (text.charAt(i) == '\n') {
                out.add(new WrappedLine(lineStart, i, text.substring(lineStart, i)));
                i++; lineStart = i; curW = 0;
                continue;
            }
            int cp = text.codePointAt(i);
            int cnt = Character.charCount(cp);
            int cw = tr.method_1727(text.substring(i, i + cnt));
            if (curW + cw > maxW && i > lineStart) {
                out.add(new WrappedLine(lineStart, i, text.substring(lineStart, i)));
                lineStart = i; curW = 0;
            }
            curW += cw;
            i += cnt;
        }
        out.add(new WrappedLine(lineStart, text.length(), text.substring(lineStart)));
        return out;
    }

    public static List<String> wrapLines(class_327 tr, String text, int maxW) {
        List<WrappedLine> wls = wrapLinesWithOffsets(tr, text, maxW);
        List<String> out = new ArrayList<>(wls.size());
        for (WrappedLine wl : wls) out.add(wl.text());
        return out;
    }

    public static String trim(class_327 tr, String s, int maxW) {
        if (s == null) return "";
        s = HarnessHudState.stripVariationSelectors(s);
        if (tr.method_1727(s) <= maxW) return s;
        String t = s;
        while (t.length() > 1 && tr.method_1727(t + "…") > maxW) {
            int cp = t.codePointBefore(t.length());
            t = t.substring(0, t.length() - Character.charCount(cp));
        }
        return t + "…";
    }

    public static String trimTail(class_327 tr, String s, int maxW) {
        if (s == null) return "";
        if (tr.method_1727(s) <= maxW) return s;
        int start = 0;
        while (start < s.length() - 1 && tr.method_1727(s.substring(start)) > maxW) {
            start += Character.charCount(s.codePointAt(start));
        }
        return s.substring(start);
    }

    public static String stripLeadingIcon(String badge) {
        if (badge == null) return "";
        String t = HarnessHudState.stripVariationSelectors(badge.trim());
        int sp = t.indexOf(' ');
        if (sp > 0 && sp <= 4 && sp + 1 < t.length()) {
            String prefix = t.substring(0, sp);
            // HUD P2-25: Never strip ASCII words like "AI" from "AI 助手"!
            boolean hasLetterOrDigit = false;
            for (int i = 0; i < prefix.length(); i++) {
                char c = prefix.charAt(i);
                if (Character.isLetterOrDigit(c) && c < 128) {
                    hasLetterOrDigit = true;
                    break;
                }
            }
            if (!hasLetterOrDigit) {
                return t.substring(sp + 1).trim();
            }
        }
        return t;
    }

    private static String formatHHmm(long epochMs) {
        if (epochMs <= 0L) return "";
        return new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(epochMs));
    }

    private static void addClampedHitBox(
            List<HudLayoutMetrics.HitBox> hits, int x, int y, int w, int h,
            int clipTop, int clipBottom, Runnable action
    ) {
        int clampedTop = Math.max(y, clipTop);
        int clampedBot = Math.min(y + h, clipBottom);
        if (clampedBot > clampedTop && w > 0) {
            hits.add(new HudLayoutMetrics.HitBox(x, clampedTop, w, clampedBot - clampedTop, action));
        }
    }

    private static String resolveLocalPlayerName(class_310 client) {
        try {
            if (client != null && client.field_1724 != null) {
                String n = client.field_1724.method_5477().getString();
                if (n != null && !n.isBlank()) return n;
            }
        } catch (Throwable ignored) {}
        return "Player";
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
