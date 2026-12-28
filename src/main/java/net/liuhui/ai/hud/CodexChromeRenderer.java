package net.liuhui.ai.hud;

import net.minecraft.class_10799;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_742;
import net.minecraft.class_7532;
import net.minecraft.class_8685;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Crisp 4x-supersampled PNG UI chrome & MC 1.21.11 PlayerSkinDrawer helper for the V3.0
 * Muse + Antigravity + Codex matte charcoal HUD.
 * Uses exact 1:1 corner blitting + solid interior/edge fills for zero distortion at any GUI scale.
 */
public final class CodexChromeRenderer {

    public static final int COL_RAIL = 0xFF101012;
    public static final int COL_RAIL_SIDEBAR = 0xF0101012;
    public static final int COL_DRAWER_BG = 0xFF141417;
    public static final int COL_CANVAS = 0xFF171719;
    public static final int COL_CANVAS_SIDEBAR = 0xF2171719;
    public static final int COL_CARD = 0xFF212124;
    public static final int COL_CARD_BORDER = 0xFF2E2E33;
    public static final int COL_COMPOSER_BORDER = 0xFF38383E;
    public static final int COL_POPOVER_BG = 0xFC232327;
    public static final int COL_POPOVER_BORDER = 0xFF3E3E44;
    public static final int COL_HOVER = 0xFF2A2A2F;
    public static final int COL_DIVIDER = 0xFF26262B;
    public static final int COL_TEXT = 0xFFECECEE;
    public static final int COL_MUTED = 0xFF8E8E95;
    public static final int COL_DIM = 0xFF63636A;
    public static final int COL_BLUE = 0xFF1D72F3;
    public static final int COL_BLUE_TEXT = 0xFF60A5FA;
    public static final int COL_TRACK = 0xFF3A3A3E;
    public static final int COL_EMERALD = 0xFF34C759;
    public static final int COL_AMBER = 0xFFFF9F0A;
    public static final int COL_RED = 0xFFFF453A;

    // V3.0 Muse + Antigravity accent palette
    public static final int COL_AGENT_ACCENT = 0xFF818CF8;
    public static final int COL_AGENT_SOFT_BG = 0xFF1D1F30;
    public static final int COL_AGENT_BORDER = 0xFF313554;
    public static final int COL_CHAT_ACCENT = 0xFF34C759;
    public static final int COL_HARNESS_ACCENT = 0xFF38BDF8;
    public static final int COL_USER_PILL = 0xFF28282C;
    public static final int COL_USER_PILL_BORDER = 0xFF3A3A40;
    public static final int COL_STOP_RED = 0xFFE53935;
    public static final int COL_STOP_RED_HOVER = 0xFFEF5350;
    public static final int COL_THINK_BG = 0xFF1B1D24;
    public static final int COL_THINK_BORDER = 0xFF2C3140;

    private static final class_2960 TEX_CARD_R10 = uiTex("card_212121_r10");
    private static final class_2960 TEX_COMPOSER_R14 = uiTex("composer_r14");
    private static final class_2960 TEX_POPOVER_R12 = uiTex("popover_r12");
    private static final class_2960 TEX_PILL_HOVER_R6 = uiTex("pill_hover_r6");
    private static final class_2960 TEX_PILL_SUBTLE_R6 = uiTex("pill_subtle_r6");
    private static final class_2960 TEX_PILL_BLUE_R8 = uiTex("pill_blue_r8");
    private static final class_2960 TEX_PILL_TRACK_R8 = uiTex("pill_track_r8");
    private static final class_2960 TEX_SEND_BLUE = uiTex("send_btn_blue");
    private static final class_2960 TEX_SEND_HOVER = uiTex("send_btn_blue_hover");
    private static final class_2960 TEX_SEND_DISABLED = uiTex("send_btn_disabled");
    private static final class_2960 TEX_SLIDER_THUMB = uiTex("slider_thumb");
    private static final class_2960 TEX_UNREAD_BLUE = uiTex("unread_badge_blue");
    private static final class_2960 TEX_BRAND_MARK = uiTex("brand_mark");

    private static final Map<String, class_2960> AVATAR_IDS = new ConcurrentHashMap<>();

    private CodexChromeRenderer() {}

    private static class_2960 uiTex(String name) {
        return class_2960.method_60655("liuhui_ai_hud", "textures/ui/" + name + ".png");
    }

    public static class_2960 avatarTexture(String personaId) {
        String safe = HarnessHudState.resolveAvatarId(personaId);
        return AVATAR_IDS.computeIfAbsent(safe,
                k -> class_2960.method_60655("liuhui_ai_hud", "textures/personas/" + k + ".png"));
    }

    public static void drawAvatar(class_332 ctx, String personaId, int x, int y, int size) {
        try {
            ctx.method_25290(class_10799.field_56883, avatarTexture(personaId), x, y, 0.0f, 0.0f, size, size, size, size);
        } catch (Throwable t) {
            drawHoverPill(ctx, x, y, size, size);
        }
    }

    public static void drawBrandMark(class_332 ctx, int x, int y, int size) {
        try {
            ctx.method_25290(class_10799.field_56883, TEX_BRAND_MARK, x, y, 0.0f, 0.0f, size, size, size, size);
        } catch (Throwable t) {
            ctx.method_25294(x, y, x + size, y + size, COL_HOVER);
        }
    }

    public static void drawSendButton(class_332 ctx, int x, int y, int size, boolean disabled, boolean hovered) {
        class_2960 tex = disabled ? TEX_SEND_DISABLED : (hovered ? TEX_SEND_HOVER : TEX_SEND_BLUE);
        try {
            ctx.method_25290(class_10799.field_56883, tex, x, y, 0.0f, 0.0f, size, size, size, size);
        } catch (Throwable t) {
            ctx.method_25294(x, y, x + size, y + size, disabled ? 0xFF343438 : COL_BLUE);
        }
    }

    /** Crisp red circular/rounded stop button (shown in place of send button while busy). */
    public static void drawStopButton(class_332 ctx, int x, int y, int size, boolean hovered, long nowMs) {
        int bg = hovered ? COL_STOP_RED_HOVER : COL_STOP_RED;
        int pulse = (int) (Math.sin(nowMs / 240.0) * 18.0);
        int haloAlpha = Math.max(0x28, Math.min(0x66, 0x42 + pulse));
        int haloCol = (haloAlpha << 24) | (0xE53935);
        // Subtle outer halo while running
        ctx.method_25294(x - 1, y + 1, x + size + 1, y + size - 1, haloCol);
        ctx.method_25294(x + 1, y - 1, x + size - 1, y + size + 1, haloCol);
        // Rounded body
        ctx.method_25294(x + 2, y, x + size - 2, y + size, bg);
        ctx.method_25294(x, y + 2, x + size, y + size - 2, bg);
        ctx.method_25294(x + 1, y + 1, x + size - 1, y + size - 1, bg);
        // White square stop icon centered inside
        int sq = Math.max(6, size / 3);
        int sx = x + (size - sq) / 2;
        int sy = y + (size - sq) / 2;
        ctx.method_25294(sx, sy, sx + sq, sy + sq, 0xFFFFFFFF);
    }

    /** Synchronized 3x3 animated dot-matrix constellation spinner for Harness Inspector & active thinking. */
    public static void drawDotMatrixSpinner(class_332 ctx, int x, int y, int accentColor, long nowMs) {
        int[] order = {0, 1, 2, 5, 8, 7, 6, 3};
        int head = (int) ((nowMs / 95L) % order.length);
        int rgb = accentColor & 0x00FFFFFF;
        for (int i = 0; i < order.length; i++) {
            int idx = order[i];
            int cx = idx % 3;
            int cy = idx / 3;
            int dist = (head - i + order.length) % order.length;
            int alpha = dist == 0 ? 0xFF : (dist == 1 ? 0xCC : (dist == 2 ? 0x88 : 0x33));
            ctx.method_25294(x + cx * 3, y + cy * 3, x + cx * 3 + 2, y + cy * 3 + 2, (alpha << 24) | rgb);
        }
        // Center pulsing dot
        int cAlpha = (int) (0x66 + 0x55 * (0.5 + 0.5 * Math.sin(nowMs / 260.0)));
        ctx.method_25294(x + 3, y + 3, x + 5, y + 5, (cAlpha << 24) | rgb);
    }

    /** Smooth animated horizontal shimmer sweep hairline (1px) for active thinking & composer border glow. */
    public static void drawShimmerHairline(class_332 ctx, int x, int y, int w, int baseColor, int glowColor, long nowMs) {
        if (w <= 4) return;
        ctx.method_25294(x, y, x + w, y + 1, baseColor);
        int sweepW = Math.max(18, Math.min(72, w / 3));
        double phase = (nowMs % 1500L) / 1500.0;
        int start = (int) (phase * (w + sweepW)) - sweepW;
        int sx0 = x + Math.max(0, start);
        int sx1 = x + Math.min(w, start + sweepW);
        if (sx1 > sx0) {
            int coreW = Math.max(6, (sx1 - sx0) / 2);
            int mid = (sx0 + sx1) / 2;
            int rgb = glowColor & 0x00FFFFFF;
            ctx.method_25294(sx0, y, sx1, y + 1, (0x77 << 24) | rgb);
            ctx.method_25294(Math.max(sx0, mid - coreW / 2), y, Math.min(sx1, mid + coreW / 2), y + 1, (0xEE << 24) | rgb);
        }
    }

    /** Clean flat rounded rect with 1px hairline border (used for user pills, toast, agent cards). */
    public static void drawBorderedBox(class_332 ctx, int x, int y, int w, int h, int fillCol, int borderCol) {
        if (w <= 0 || h <= 0) return;
        ctx.method_25294(x, y, x + w, y + h, fillCol);
        if (borderCol != 0 && w >= 2 && h >= 2) {
            ctx.method_25294(x, y, x + w, y + 1, borderCol);
            ctx.method_25294(x, y + h - 1, x + w, y + h, borderCol);
            ctx.method_25294(x, y, x + 1, y + h, borderCol);
            ctx.method_25294(x + w - 1, y, x + w, y + h, borderCol);
        }
    }

    public static void drawSliderThumb(class_332 ctx, int x, int y, int size) {
        try {
            ctx.method_25290(class_10799.field_56883, TEX_SLIDER_THUMB, x, y, 0.0f, 0.0f, size, size, size, size);
        } catch (Throwable t) {
            ctx.method_25294(x, y, x + size, y + size, 0xFFFFFFFF);
        }
    }

    public static void drawUnreadDot(class_332 ctx, int x, int y, int size) {
        try {
            ctx.method_25290(class_10799.field_56883, TEX_UNREAD_BLUE, x, y, 0.0f, 0.0f, size, size, size, size);
        } catch (Throwable t) {
            ctx.method_25294(x, y, x + size, y + size, COL_BLUE);
        }
    }

    /** Draws the player's OWN Minecraft skin head (with hat layer) via MC 1.21.11 PlayerSkinDrawer. */
    public static void drawPlayerSkinHead(class_332 ctx, class_310 client, int x, int y, int size) {
        try {
            if (client != null && client.field_1724 instanceof class_742 abstractPlayer) {
                class_8685 skin = abstractPlayer.method_52814();
                if (skin != null) {
                    class_7532.method_52722(ctx, skin, x, y, size);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
        drawAvatar(ctx, "default", x, y, size);
    }

    public static void drawCard(class_332 ctx, int x, int y, int w, int h) {
        draw9Slice(ctx, TEX_CARD_R10, 24, 10, x, y, w, h, COL_CARD, COL_CARD_BORDER);
    }

    public static void drawComposerCard(class_332 ctx, int x, int y, int w, int h) {
        draw9Slice(ctx, TEX_COMPOSER_R14, 32, 14, x, y, w, h, COL_CARD, COL_COMPOSER_BORDER);
    }

    public static void drawPopoverCard(class_332 ctx, int x, int y, int w, int h) {
        draw9Slice(ctx, TEX_POPOVER_R12, 28, 12, x, y, w, h, COL_POPOVER_BG, COL_POPOVER_BORDER);
    }

    public static void drawHoverPill(class_332 ctx, int x, int y, int w, int h) {
        draw9Slice(ctx, TEX_PILL_HOVER_R6, 16, 6, x, y, w, h, COL_HOVER, 0);
    }

    public static void drawSubtlePill(class_332 ctx, int x, int y, int w, int h) {
        draw9Slice(ctx, TEX_PILL_SUBTLE_R6, 16, 6, x, y, w, h, COL_CARD, 0xFF363636);
    }

    public static void drawBluePill(class_332 ctx, int x, int y, int w, int h) {
        draw9Slice(ctx, TEX_PILL_BLUE_R8, 20, 8, x, y, w, h, COL_BLUE, 0);
    }

    public static void drawTrackPill(class_332 ctx, int x, int y, int w, int h) {
        draw9Slice(ctx, TEX_PILL_TRACK_R8, 20, 8, x, y, w, h, COL_TRACK, 0);
    }

    /**
     * Pure vector-stepped flat rounded rect — zero external PNG texture dependency, so missing/reloaded
     * resource-pack corner sprites can NEVER produce purple-black checkerboards.
     */
    private static void draw9Slice(
            class_332 ctx,
            class_2960 tex,
            int texSize,
            int corner,
            int x,
            int y,
            int w,
            int h,
            int fillCol,
            int borderCol
    ) {
        if (w <= 0 || h <= 0) return;
        int r = Math.max(0, Math.min(Math.min(corner, 6), Math.min(w / 2, h / 2)));
        if (r <= 1) {
            drawBorderedBox(ctx, x, y, w, h, fillCol, borderCol);
            return;
        }
        // Horizontal stepped fill strips for crisp rounded corners
        for (int dy = 0; dy < r; dy++) {
            double dist = (r - 0.5) - dy;
            int inset = (int) Math.floor(r - Math.sqrt(Math.max(0.0, (double) r * r - dist * dist)));
            ctx.method_25294(x + inset, y + dy, x + w - inset, y + dy + 1, fillCol);
            ctx.method_25294(x + inset, y + h - 1 - dy, x + w - inset, y + h - dy, fillCol);
        }
        ctx.method_25294(x, y + r, x + w, y + h - r, fillCol);

        if (borderCol != 0) {
            ctx.method_25294(x + r, y, x + w - r, y + 1, borderCol);
            ctx.method_25294(x + r, y + h - 1, x + w - r, y + h, borderCol);
            ctx.method_25294(x, y + r, x + 1, y + h - r, borderCol);
            ctx.method_25294(x + w - 1, y + r, x + w, y + h - r, borderCol);
        }
    }
}
