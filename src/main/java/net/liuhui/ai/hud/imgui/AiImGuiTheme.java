package net.liuhui.ai.hud.imgui;

import imgui.ImDrawList;
import imgui.ImGuiStyle;
import imgui.flag.ImGuiCol;

/**
 * V5.1 High-Contrast Desktop Elevation Theme & Geometric Vector Icon Library.
 * All color constants use Dear ImGui's packed 32-bit ABGR layout: (A << 24) | (B << 16) | (G << 8) | R.
 *
 * Surface hierarchy (distinct tonal steps + crisp 1px DrawList structural borders):
 *   SURF_0_ABYSS (#090A0D) -> SURF_1_SIDEBAR (#111318) -> SURF_2_CANVAS (#171920)
 *   -> SURF_3_CARD (#1E212B) | SURF_4_COMPOSER (#0C0E12) | SURF_POPOVER (#0F1116).
 */
public final class AiImGuiTheme {

    // =========================================================================
    // V5.1 Distinct Tonal Hierarchy + Crisp 1px Structural Borders (0xAABBGGRR)
    // =========================================================================
    public static final int SURF_0_ABYSS       = 0xFD0D0A09; // #090A0D (54dp far-left icon rail)
    public static final int SURF_1_SIDEBAR     = 0xFB181311; // #111318 (history drawer & right inspector)
    public static final int SURF_2_CANVAS      = 0xFA201917; // #171920 (center workspace canvas)
    public static final int SURF_3_CARD        = 0xFF2B211E; // #1E212B (elevated cards / inspector / quick actions)
    public static final int SURF_3_CARD_ALT    = 0xFF362925; // #252936 (active / hovered / unread card tint)
    public static final int SURF_4_COMPOSER    = 0xFD120E0C; // #0C0E12 (recessed deep obsidian composer well)
    public static final int SURF_HOVER_PILL    = 0xFF322723; // #232732 (hover pill & row highlight)
    public static final int SURF_USER_BUBBLE   = 0xFF362924; // #242936 (elevated user message bubble)
    public static final int SURF_CODE_BG       = 0xFF120D0B; // #0B0D12 (deep mono code block & diff surface)
    public static final int SURF_POPOVER       = 0xFE16110F; // #0F1116 (floating popovers & model picker)
    public static final int SURF_SEARCH_BG     = 0xFF221A17; // #171A22 (popover search input background)
    public static final int SURF_SEND_IDLE     = 0xFF2B221E; // #1E222B (empty send button background)

    // Crisp 1px Structural Borders (drawn via ImDrawList; ImGui style borders stay 0px)
    public static final int PANE_BORDER        = 0xFF312723; // #232731 (pane & topbar hairline dividers)
    public static final int CARD_BORDER        = 0xFF42342E; // #2E3442 (elevated card & code block rim)
    public static final int BUBBLE_BORDER      = 0xFF524038; // #384052 (user message bubble rim)
    public static final int COMPOSER_BORDER    = 0xFF453630; // #303645 (composer well & idle send rim)
    public static final int POPUP_BORDER_COL   = 0xFF493A33; // #333A49 (floating popover rim)
    public static final int SEARCH_BORDER      = 0xFF3D302A; // #2A303D (search input rim)
    public static final int SPECULAR_TOP_EDGE  = 0x16FFFFFF; // 8.6% white top specular rim
    public static final int HAIRLINE_DIVIDER   = 0xFF2D2522; // subtle internal divider

    // Typography Colors
    public static final int TEXT_PRIMARY       = 0xFFF5F3F1; // #F1F3F5
    public static final int TEXT_LIST          = 0xFFE8E0DC; // #DCE0E8 (model row unselected text)
    public static final int TEXT_SECONDARY     = 0xFFD2CCC8; // #C8CCD2
    public static final int TEXT_MUTED         = 0xFF9C948E; // #8E949C
    public static final int TEXT_PLACEHOLDER   = 0xFF847D77; // #777D84 (clear readable placeholder)

    // Domain & State Accents (0xAABBGGRR)
    public static final int ACCENT_HARNESS     = 0xFFF8BD38; // #38BDF8 Electric Cyan
    public static final int ACCENT_AGENT       = 0xFFF88C81; // #818CF8 Muse Indigo
    public static final int ACCENT_CHAT        = 0xFFBFD42D; // #2DD4BF Mint Teal
    public static final int ACCENT_CODEX_BLUE  = 0xFFF6823B; // #3B82F6 Royal Blue
    public static final int ACCENT_BLUE_DEEP   = 0xFFEB6325; // #2563EB Deep Royal Blue
    public static final int ACCENT_GOLD_GATE   = 0xFF08B3EA; // #EAB308 Champagne Gold
    public static final int STATE_OK           = 0xFF81B910; // #10B981 Emerald
    public static final int STATE_EMERALD      = 0xFF5EC522; // #22C55E Vivid Emerald (tok/s & live ring)
    public static final int STATE_ERR          = 0xFF5E3FF4; // #F43F5E Rose Red
    public static final int STATE_WARN         = 0xFF0B9EF5; // #F59E0B Amber

    // Model-Family Official Brand Vector Icon Colors (0xAABBGGRR)
    public static final int BRAND_GOOGLE_BLUE  = 0xFFF48542; // #4285F4 Google Blue
    public static final int BRAND_GOOGLE_RED   = 0xFF3543EA; // #EA4335 Google Red
    public static final int BRAND_GOOGLE_YEL   = 0xFF05BCFB; // #FBBC05 Google Yellow
    public static final int BRAND_GOOGLE_GRN   = 0xFF53A834; // #34A853 Google Green
    public static final int BRAND_CLAUDE       = 0xFF5777D9; // #D97757 Anthropic Terracotta
    public static final int BRAND_CLAUDE_GOLD  = 0xFF78A6F0; // #F0A678 Warm Apricot
    public static final int BRAND_OPENAI       = 0xFF7FA310; // #10A37F OpenAI Emerald
    public static final int BRAND_OPENAI_MINT  = 0xFFD5EB74; // #74EBD5 Mint Ice
    public static final int BRAND_DEEPSEEK     = 0xFFFE6B4D; // #4D6BFE DeepSeek Electric Blue
    public static final int BRAND_DEEPSEEK_SKY = 0xFFFFB278; // #78B2FF DeepSeek Sky
    public static final int BRAND_QWEN         = 0xFFED5C61; // #615CED Qwen Indigo Violet
    public static final int BRAND_QWEN_LILAC   = 0xFFFA8BA7; // #A78BFA Luminous Lilac
    public static final int BRAND_LLAMA        = 0xFFFB8100; // #0081FB Meta Blue
    public static final int BRAND_MISTRAL_ORG  = 0xFF0070FF; // #FF7000 Mistral Orange
    public static final int BRAND_MISTRAL_YEL  = 0xFF00B8FF; // #FFB800 Mistral Gold
    public static final int BRAND_ZHIPU        = 0xFFFF6D2E; // #2E6DFF Zhipu Royal Blue
    public static final int BRAND_ZHIPU_CYAN   = 0xFFF5D822; // #22D8F5 Zhipu Sapphire Cyan
    public static final int BRAND_XAI          = 0xFFF8F2EA; // #EAF2F8 xAI Silver-White
    public static final int BRAND_XAI_ICE      = 0xFFFFC87A; // #7AC8FF xAI Ice Blue
    public static final int BRAND_KIMI         = 0xFFF16663; // #6366F1 Moonshot Midnight Indigo
    public static final int BRAND_KIMI_MOON    = 0xFFF8E867; // #67E8F8 Moonlight Cyan
    public static final int BRAND_NVIDIA       = 0xFF00B976; // #76B900 NVIDIA Neon Green
    public static final int BRAND_NVIDIA_LIME  = 0xFF5EE8A3; // #A3E85E Lime Emerald
    public static final int BRAND_MINIMAX      = 0xFF6B4BFF; // #FF4B6B MiniMax Coral-Magenta
    public static final int BRAND_MINIMAX_PINK = 0xFFA478FF; // #FF78A4 MiniMax Coral-Pink
    public static final int BRAND_DOUBAO       = 0xFFEB9825; // #2598EB Doubao Azure
    public static final int BRAND_DOUBAO_TEAL  = 0xFFBFDA2D; // #2DDABF Doubao Teal
    public static final int BRAND_COHERE       = 0xFF6277D1; // #D17762 Cohere Warm Coral
    public static final int BRAND_COHERE_SAGE  = 0xFF8FB87A; // #7AB88F Cohere Sage
    public static final int BRAND_GEMINI_A     = BRAND_GOOGLE_BLUE;
    public static final int BRAND_GEMINI_B     = BRAND_GOOGLE_RED;
    public static final int BRAND_OTHER        = 0xFFB8A394; // #94A3B8 Muted Slate

    // Diff Colors (0xAABBGGRR)
    public static final int DIFF_DEL_BG        = 0xFF22183A; // #3A1822
    public static final int DIFF_DEL_TXT       = 0xFFAFA4FD; // #FDA4AF
    public static final int DIFF_ADD_BG        = 0xFF282E11; // #112E28
    public static final int DIFF_ADD_TXT       = 0xFFB7E76E; // #6EE7B7

    // Block share chart palette (distinct cohesive cool/warm muted tones)
    public static final int[] BLOCK_BAR_PALETTE = {
            0xFFF8BD38, // cyan
            0xFFF88C81, // indigo
            0xFFBFD42D, // teal
            0xFF08B3EA, // gold
            0xFF81B910, // emerald
            0xFFB8A394, // slate
    };

    private AiImGuiTheme() {}

    /**
     * Applies the V5.0 borderless elevation ImGuiStyle at the given effective HiDPI scale.
     * Safe against Dear ImGui 1.92 IM_ASSERT(thickness > 0.0f) crashes across scales 0.75x..3.20x.
     */
    public static void applyStudioTheme(ImGuiStyle s, float scale) {
        if (s == null) return;

        // Reset every scalable size field to exact 1.0x baseline before scaleAllSizes()
        s.setWindowPadding(10.0f, 10.0f);
        s.setWindowRounding(12.0f);
        s.setWindowBorderSize(0.0f);
        s.setWindowMinSize(32.0f, 32.0f);
        s.setWindowTitleAlign(0.0f, 0.5f);
        s.setChildRounding(12.0f);
        s.setChildBorderSize(0.0f);
        s.setPopupRounding(16.0f);
        s.setPopupBorderSize(1.0f);
        s.setFramePadding(8.0f, 5.0f);
        s.setFrameRounding(8.0f);
        s.setFrameBorderSize(0.0f);
        s.setItemSpacing(8.0f, 6.0f);
        s.setItemInnerSpacing(6.0f, 4.0f);
        s.setCellPadding(6.0f, 4.0f);
        s.setTouchExtraPadding(0.0f, 0.0f);
        s.setIndentSpacing(16.0f);
        s.setColumnsMinSpacing(6.0f);
        s.setScrollbarSize(6.0f);
        s.setScrollbarRounding(3.0f);
        s.setGrabMinSize(10.0f);
        s.setGrabRounding(6.0f);
        s.setLogSliderDeadzone(4.0f);
        s.setTabRounding(6.0f);
        s.setTabBorderSize(0.0f);
        s.setImageRounding(0.0f);
        s.setImageBorderSize(0.0f);
        s.setTreeLinesSize(1.0f);
        s.setTreeLinesRounding(0.0f);
        s.setColorMarkerSize(0.0f);
        s.setSeparatorSize(1.0f);
        s.setSeparatorTextBorderSize(1.0f);
        s.setSeparatorTextPadding(14.0f, 3.0f);
        s.setDisplayWindowPadding(12.0f, 12.0f);
        s.setDisplaySafeAreaPadding(3.0f, 3.0f);
        s.setDockingSeparatorSize(1.0f);
        s.setMouseCursorScale(1.0f);
        s.setWindowMenuButtonPosition(-1);

        // Colors matched to 4-layer borderless elevation palette
        setColorAbgr(s, ImGuiCol.Text, TEXT_PRIMARY);
        setColorAbgr(s, ImGuiCol.TextDisabled, TEXT_MUTED);
        setColorAbgr(s, ImGuiCol.WindowBg, SURF_2_CANVAS);
        setColorAbgr(s, ImGuiCol.ChildBg, 0x00000000);
        setColorAbgr(s, ImGuiCol.PopupBg, SURF_POPOVER);
        setColorAbgr(s, ImGuiCol.Border, POPUP_BORDER_COL);
        setColorAbgr(s, ImGuiCol.BorderShadow, 0x00000000);

        setColorAbgr(s, ImGuiCol.FrameBg, SURF_3_CARD);
        setColorAbgr(s, ImGuiCol.FrameBgHovered, SURF_HOVER_PILL);
        setColorAbgr(s, ImGuiCol.FrameBgActive, SURF_USER_BUBBLE);

        setColorAbgr(s, ImGuiCol.Button, SURF_3_CARD_ALT);
        setColorAbgr(s, ImGuiCol.ButtonHovered, SURF_HOVER_PILL);
        setColorAbgr(s, ImGuiCol.ButtonActive, ACCENT_CODEX_BLUE);

        setColorAbgr(s, ImGuiCol.Header, withAlpha(ACCENT_CODEX_BLUE, 46));
        setColorAbgr(s, ImGuiCol.HeaderHovered, SURF_HOVER_PILL);
        setColorAbgr(s, ImGuiCol.HeaderActive, withAlpha(ACCENT_CODEX_BLUE, 84));

        // Transparent scrollbar track so empty scrollbar slots NEVER slice the canvas!
        s.setColor(ImGuiCol.ScrollbarBg, 0.0f, 0.0f, 0.0f, 0.0f);
        setColorAbgr(s, ImGuiCol.ScrollbarGrab, withAlpha(TEXT_MUTED, 85));
        setColorAbgr(s, ImGuiCol.ScrollbarGrabHovered, withAlpha(TEXT_SECONDARY, 145));
        setColorAbgr(s, ImGuiCol.ScrollbarGrabActive, withAlpha(ACCENT_HARNESS, 210));

        setColorAbgr(s, ImGuiCol.CheckMark, ACCENT_HARNESS);
        setColorAbgr(s, ImGuiCol.SliderGrab, ACCENT_CODEX_BLUE);
        setColorAbgr(s, ImGuiCol.SliderGrabActive, ACCENT_HARNESS);

        setColorAbgr(s, ImGuiCol.Separator, HAIRLINE_DIVIDER);
        setColorAbgr(s, ImGuiCol.SeparatorHovered, withAlpha(ACCENT_CODEX_BLUE, 140));
        setColorAbgr(s, ImGuiCol.SeparatorActive, ACCENT_HARNESS);

        setColorAbgr(s, ImGuiCol.Tab, SURF_1_SIDEBAR);
        setColorAbgr(s, ImGuiCol.TabHovered, SURF_HOVER_PILL);
        setColorAbgr(s, ImGuiCol.TabSelected, SURF_USER_BUBBLE);
        setColorAbgr(s, ImGuiCol.TextSelectedBg, withAlpha(ACCENT_CODEX_BLUE, 102));

        float safe = Math.max(AiImGuiRuntime.MIN_SCALE, Math.min(AiImGuiRuntime.MAX_SCALE,
                Float.isFinite(scale) ? scale : 1.0f));
        if (Math.abs(safe - 1.0f) > 0.001f) {
            s.scaleAllSizes(safe);
        }

        // CRITICAL Dear ImGui 1.92 IM_ASSERT guard: ScaleAllSizes(scale < 1.0f) truncates 1.0f -> 0.0f
        // ONLY on SeparatorSize / SeparatorTextBorderSize / TreeLinesSize — Window/Child/Frame borders STAY 0.0f!
        s.setSeparatorSize(Math.max(1.0f, s.getSeparatorSize()));
        s.setSeparatorTextBorderSize(Math.max(1.0f, s.getSeparatorTextBorderSize()));
        s.setTreeLinesSize(Math.max(1.0f, s.getTreeLinesSize()));

        // Enforce borderless V5.0 surface aesthetic unconditionally post-scale
        s.setWindowBorderSize(0.0f);
        s.setChildBorderSize(0.0f);
        s.setFrameBorderSize(0.0f);
        s.setPopupBorderSize(1.0f);
        s.setScrollbarSize(6.0f);
        s.setScrollbarRounding(3.0f);
        s.setGrabMinSize(Math.max(8.0f, s.getGrabMinSize()));
        s.setFontScaleMain(1.0f);
        s.setFontScaleDpi(1.0f);
    }

    public static void setColorAbgr(ImGuiStyle s, int idx, int abgr) {
        float r = (abgr & 0xFF) / 255.0f;
        float g = ((abgr >>> 8) & 0xFF) / 255.0f;
        float b = ((abgr >>> 16) & 0xFF) / 255.0f;
        float a = ((abgr >>> 24) & 0xFF) / 255.0f;
        s.setColor(idx, r, g, b, a);
    }

    public static float redF(int abgr)   { return (abgr & 0xFF) / 255.0f; }
    public static float greenF(int abgr) { return ((abgr >>> 8) & 0xFF) / 255.0f; }
    public static float blueF(int abgr)  { return ((abgr >>> 16) & 0xFF) / 255.0f; }
    public static float alphaF(int abgr) { return ((abgr >>> 24) & 0xFF) / 255.0f; }

    public static int withAlpha(int abgr, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (abgr & 0x00FFFFFF);
    }

    public static int scaleAlpha(int abgr, float factor) {
        int origA = (abgr >>> 24) & 0xFF;
        int nextA = Math.max(0, Math.min(255, Math.round(origA * factor)));
        return (nextA << 24) | (abgr & 0x00FFFFFF);
    }

    public static int lerpColor(int a, int b, float t) {
        float k = clamp(t, 0.0f, 1.0f);
        int ar = a & 0xFF, ag = (a >>> 8) & 0xFF, ab = (a >>> 16) & 0xFF, aa = (a >>> 24) & 0xFF;
        int br = b & 0xFF, bg = (b >>> 8) & 0xFF, bb = (b >>> 16) & 0xFF, ba = (b >>> 24) & 0xFF;
        int rr = Math.round(ar + (br - ar) * k);
        int rg = Math.round(ag + (bg - ag) * k);
        int rb = Math.round(ab + (bb - ab) * k);
        int ra = Math.round(aa + (ba - aa) * k);
        return (ra << 24) | (rb << 16) | (rg << 8) | rr;
    }

    public static float lerpExp(float current, float target, float speed, float dt) {
        if (!Float.isFinite(current)) return target;
        if (Math.abs(target - current) < 0.001f) return target;
        float k = 1.0f - (float) Math.exp(-speed * Math.max(0.0001f, Math.min(0.1f, dt)));
        return current + (target - current) * k;
    }

    public static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // =========================================================================
    // Elevation Drawing Primitives
    // =========================================================================

    public static void drawSoftDropShadow(
            ImDrawList dl, float x, float y, float w, float h, float rounding,
            int baseColor, int layers, float s
    ) {
        int baseA = (baseColor >>> 24) & 0xFF;
        for (int i = layers; i >= 1; i--) {
            float spread = i * 3.5f * s;
            float offsetY = i * 2.0f * s;
            int a = Math.max(1, Math.round(baseA / (float) (i + 0.8f)));
            dl.addRectFilled(
                    x - spread, y - spread * 0.4f + offsetY,
                    x + w + spread, y + h + spread + offsetY,
                    withAlpha(baseColor, a), rounding + spread * 0.6f
            );
        }
    }

    public static void drawSpecularTopEdge(ImDrawList dl, float x, float y, float w, float rounding, int color) {
        float inset = Math.min(w * 0.4f, Math.max(4.0f, rounding * 0.85f));
        if (w - inset * 2.0f > 4.0f) {
            dl.addLine(x + inset, y + 0.5f, x + w - inset, y + 0.5f, color, 1.0f);
        }
    }

    public static void drawCardSurface(
            ImDrawList dl, float x, float y, float w, float h, float rounding, int fillCol, boolean specular
    ) {
        drawCardSurface(dl, x, y, w, h, rounding, fillCol, CARD_BORDER, specular);
    }

    public static void drawCardSurface(
            ImDrawList dl, float x, float y, float w, float h, float rounding, int fillCol, int borderCol, boolean specular
    ) {
        dl.addRectFilled(x, y, x + w, y + h, fillCol, rounding);
        if (borderCol != 0) {
            dl.addRect(x, y, x + w, y + h, borderCol, rounding, 0, 1.0f);
        }
        if (specular) {
            drawSpecularTopEdge(dl, x, y, w, rounding, SPECULAR_TOP_EDGE);
        }
    }

    /**
     * V5.2 Live Dual-Kawase Frosted Glass surface.
     * Samples the blurred Minecraft framebuffer behind [x, y, w, h] using screen-normalized UVs
     * when available, layers translucent obsidian tint + crisp 1px border + top specular rim,
     * and falls back seamlessly to a solid surface when blur is unavailable (e.g. headless/error).
     */
    public static void drawFrostedSurface(
            ImDrawList dl, float x, float y, float w, float h, float rounding,
            int tintCol, int borderCol, float fbW, float fbH, boolean topSpecular
    ) {
        if (w <= 0.5f || h <= 0.5f) return;
        int blurTexId = AiImGuiRuntime.get().getBlurredTextureId();
        if (blurTexId > 0 && fbW > 1.0f && fbH > 1.0f) {
            float u0 = clamp(x / fbW, 0.0f, 1.0f);
            float v0 = clamp(1.0f - y / fbH, 0.0f, 1.0f);
            float u1 = clamp((x + w) / fbW, 0.0f, 1.0f);
            float v1 = clamp(1.0f - (y + h) / fbH, 0.0f, 1.0f);
            dl.addImageRounded(blurTexId, x, y, x + w, y + h, u0, v0, u1, v1, 0xFFFFFFFF, rounding);
            dl.addRectFilled(x, y, x + w, y + h, tintCol, rounding);
        } else {
            int solidAlpha = Math.min(255, Math.max((tintCol >>> 24) & 0xFF, 0xF5));
            dl.addRectFilled(x, y, x + w, y + h, withAlpha(tintCol, solidAlpha), rounding);
        }
        if (borderCol != 0) {
            dl.addRect(x, y, x + w, y + h, borderCol, rounding, 0, 1.0f);
        }
        if (topSpecular) {
            drawSpecularTopEdge(dl, x, y, w, rounding, SPECULAR_TOP_EDGE);
        }
    }

    /**
     * Soft diagonal/horizontal traveling specular sheen (~1.8s period) across active thinking ticker bars.
     */
    public static void drawShimmerSweep(
            ImDrawList dl, float x, float y, float w, float h, float rounding, int accentCol, long nowMs
    ) {
        if (w < 16.0f || h < 8.0f) return;
        float t = AiMotionEngine.shimmerOffset(nowMs, 1800L);
        float bandW = Math.max(48.0f, w * 0.34f);
        float skew = h * 0.55f;
        float cx = x - bandW + t * (w + bandW * 2.0f);

        dl.pushClipRect(x + 1.0f, y + 1.0f, x + w - 1.0f, y + h - 1.0f, true);
        int outerTint = withAlpha(accentCol, 0);
        int midTint = withAlpha(accentCol, 28);
        int coreTint = withAlpha(lerpColor(accentCol, 0xFFFFFFFF, 0.45f), 26);

        float half = bandW * 0.5f;
        dl.addQuadFilled(
                cx - half + skew, y, cx + skew, y,
                cx, y + h, cx - half, y + h, midTint);
        dl.addQuadFilled(
                cx + skew, y, cx + half + skew, y,
                cx + half, y + h, cx, y + h, outerTint);
        // Subtle crisp center glint
        float coreW = Math.max(10.0f, bandW * 0.18f);
        dl.addQuadFilled(
                cx - coreW * 0.5f + skew, y, cx + coreW * 0.5f + skew, y,
                cx + coreW * 0.5f, y + h, cx - coreW * 0.5f, y + h, coreTint);
        dl.popClipRect();
    }

    /**
     * Resolves a 4-stop brand-matched traveling-light rim palette for the currently selected model.
     */
    public static int[] resolveModelRimPalette(String modelId, String providerGroup, int fallbackAccent) {
        String id = modelId == null ? "" : modelId.toLowerCase(java.util.Locale.ROOT);
        String prov = providerGroup == null ? "" : providerGroup.toLowerCase(java.util.Locale.ROOT);
        if ("auto".equals(id) || id.contains("gemini") || id.contains("neon") || id.contains("carbon")
                || id.contains("helium") || id.contains("hydrogen") || prov.contains("google")
                || prov.contains("gemini") || prov.contains("auto")) {
            return new int[]{BRAND_GOOGLE_BLUE, BRAND_GOOGLE_RED, BRAND_GOOGLE_YEL, BRAND_GOOGLE_GRN};
        }
        if (id.contains("claude") || prov.contains("anthropic")) {
            return new int[]{BRAND_CLAUDE, BRAND_CLAUDE_GOLD, BRAND_CLAUDE, 0xFF6285E6};
        }
        if (id.contains("gpt") || id.contains("openai") || id.contains("astra") || id.contains("sol")
                || id.startsWith("o1") || id.startsWith("o3") || id.startsWith("o4") || prov.contains("openai")) {
            return new int[]{BRAND_OPENAI, BRAND_OPENAI_MINT, BRAND_OPENAI, 0xFFE6F4D1};
        }
        if (id.contains("deepseek") || prov.contains("deepseek") || prov.contains("milionseek")) {
            return new int[]{BRAND_DEEPSEEK, BRAND_DEEPSEEK_SKY, BRAND_DEEPSEEK, 0xFFF8BD38};
        }
        if (id.contains("qwen") || id.contains("qwq") || id.contains("qvq") || prov.contains("qwen") || prov.contains("alibaba") || prov.contains("dashscope")) {
            return new int[]{BRAND_QWEN, BRAND_QWEN_LILAC, BRAND_QWEN, 0xFFF472B6};
        }
        if (id.contains("glm") || id.contains("zhipu") || id.contains("chatglm") || prov.contains("zhipu") || prov.contains("bigmodel")) {
            return new int[]{BRAND_ZHIPU, BRAND_ZHIPU_CYAN, BRAND_ZHIPU, 0xFFFFFFFF};
        }
        if (id.contains("grok") || id.contains("xai") || prov.contains("xai")) {
            return new int[]{BRAND_XAI, BRAND_XAI_ICE, BRAND_XAI, 0xFFB8A394};
        }
        if (id.contains("kimi") || id.contains("moonshot") || prov.contains("moonshot")) {
            return new int[]{BRAND_KIMI, BRAND_KIMI_MOON, BRAND_KIMI, 0xFFFA8BA7};
        }
        if (id.contains("nemotron") || id.contains("nvidia") || prov.contains("nvidia")) {
            return new int[]{BRAND_NVIDIA, BRAND_NVIDIA_LIME, BRAND_NVIDIA, 0xFF81B910};
        }
        if (id.contains("minimax") || id.contains("abab") || prov.contains("minimax")) {
            return new int[]{BRAND_MINIMAX, BRAND_MINIMAX_PINK, BRAND_MINIMAX, 0xFFF0A678};
        }
        if (id.contains("doubao") || id.contains("seed") || prov.contains("doubao") || prov.contains("volc") || prov.contains("ark")) {
            return new int[]{BRAND_DOUBAO, BRAND_DOUBAO_TEAL, BRAND_DOUBAO, 0xFFF8BD38};
        }
        if (id.contains("cohere") || id.contains("command") || prov.contains("cohere")) {
            return new int[]{BRAND_COHERE, BRAND_COHERE_SAGE, BRAND_COHERE, BRAND_CLAUDE_GOLD};
        }
        if (id.contains("llama") || prov.contains("meta")) {
            return new int[]{BRAND_LLAMA, 0xFFF8BD38, BRAND_LLAMA, 0xFFFA8B60};
        }
        if (id.contains("mistral") || prov.contains("mistral")) {
            return new int[]{BRAND_MISTRAL_ORG, BRAND_MISTRAL_YEL, BRAND_GOOGLE_RED, BRAND_MISTRAL_YEL};
        }
        if (id.contains("gemma")) {
            return new int[]{BRAND_GOOGLE_BLUE, BRAND_GOOGLE_GRN, 0xFFF8BD38, BRAND_GOOGLE_BLUE};
        }
        int hi = lerpColor(fallbackAccent, 0xFFFFFFFF, 0.32f);
        return new int[]{fallbackAccent, hi, fallbackAccent, STATE_WARN};
    }

    private static int sampleCyclicPalette(int[] pal, float t) {
        if (pal == null || pal.length == 0) return ACCENT_HARNESS;
        if (pal.length == 1) return pal[0];
        float u = t - (float) Math.floor(t);
        float scaled = u * pal.length;
        int idx0 = ((int) Math.floor(scaled)) % pal.length;
        int idx1 = (idx0 + 1) % pal.length;
        float f = scaled - (float) Math.floor(scaled);
        // Smoothstep for silk-like color transitions
        float sf = f * f * (3.0f - 2.0f * f);
        return lerpColor(pal[idx0], pal[idx1], sf);
    }

    /**
     * Antigravity signature focus / streaming continuous traveling-light glow border.
     * V5.3: 44-segment horizontal sampling (zero visible block seams) + model-brand synced palette.
     */
    public static void drawComposerAccentRim(
            ImDrawList dl, float x, float y, float w, float h, float r, float intensity, int domainAccent, float s
    ) {
        drawComposerAccentRim(dl, x, y, w, h, r, intensity, domainAccent, s, 0L, false, "", "");
    }

    public static void drawComposerAccentRim(
            ImDrawList dl, float x, float y, float w, float h, float r,
            float intensity, int domainAccent, float s, long nowMs, boolean isStreaming
    ) {
        drawComposerAccentRim(dl, x, y, w, h, r, intensity, domainAccent, s, nowMs, isStreaming, "", "");
    }

    public static void drawComposerAccentRim(
            ImDrawList dl, float x, float y, float w, float h, float r,
            float intensity, int domainAccent, float s, long nowMs, boolean isStreaming,
            String modelId, String providerGroup
    ) {
        float k = clamp(intensity, 0.0f, 1.0f);
        if (k <= 0.01f || w < r * 2.5f || h < r * 2.5f) return;

        float cr = Math.min(r, Math.min(w, h) * 0.48f);
        int segH = 44;
        int segV = 10;
        int segC = 10;
        int cap = (segH + segV) * 2 + segC * 4 + 4;
        float[] px = new float[cap];
        float[] py = new float[cap];
        float[] dist = new float[cap];
        int n = 0;

        // Build closed clockwise high-resolution rounded-rectangle perimeter
        for (int i = 0; i <= segH; i++) {
            px[n] = x + cr + (w - cr * 2.0f) * (i / (float) segH);
            py[n] = y;
            n++;
        }
        for (int i = 1; i <= segC; i++) {
            float a = (float) (-Math.PI * 0.5 + (Math.PI * 0.5) * (i / (float) segC));
            px[n] = x + w - cr + (float) Math.cos(a) * cr;
            py[n] = y + cr + (float) Math.sin(a) * cr;
            n++;
        }
        for (int i = 1; i <= segV; i++) {
            px[n] = x + w;
            py[n] = y + cr + (h - cr * 2.0f) * (i / (float) segV);
            n++;
        }
        for (int i = 1; i <= segC; i++) {
            float a = (float) ((Math.PI * 0.5) * (i / (float) segC));
            px[n] = x + w - cr + (float) Math.cos(a) * cr;
            py[n] = y + h - cr + (float) Math.sin(a) * cr;
            n++;
        }
        for (int i = 1; i <= segH; i++) {
            px[n] = (x + w - cr) - (w - cr * 2.0f) * (i / (float) segH);
            py[n] = y + h;
            n++;
        }
        for (int i = 1; i <= segC; i++) {
            float a = (float) (Math.PI * 0.5 + (Math.PI * 0.5) * (i / (float) segC));
            px[n] = x + cr + (float) Math.cos(a) * cr;
            py[n] = y + h - cr + (float) Math.sin(a) * cr;
            n++;
        }
        for (int i = 1; i <= segV; i++) {
            px[n] = x;
            py[n] = (y + h - cr) - (h - cr * 2.0f) * (i / (float) segV);
            n++;
        }
        for (int i = 1; i <= segC; i++) {
            float a = (float) (Math.PI + (Math.PI * 0.5) * (i / (float) segC));
            px[n] = x + cr + (float) Math.cos(a) * cr;
            py[n] = y + cr + (float) Math.sin(a) * cr;
            n++;
        }

        float totalLen = 0.0f;
        dist[0] = 0.0f;
        for (int i = 1; i < n; i++) {
            float dx = px[i] - px[i - 1];
            float dy = py[i] - py[i - 1];
            totalLen += (float) Math.sqrt(dx * dx + dy * dy);
            dist[i] = totalLen;
        }
        if (totalLen <= 1.0f) return;

        int[] palette = resolveModelRimPalette(modelId, providerGroup, domainAccent);
        float coreThick = Math.max(1.25f, 1.45f * s);
        float haloThick = Math.max(3.4f, 4.6f * s);
        float orbitPhase = isStreaming ? AiMotionEngine.shimmerOffset(nowMs, 2600L) : 0.64f;
        float colorShift = isStreaming ? AiMotionEngine.shimmerOffset(nowMs, 4200L) : 0.12f;

        for (int i = 0; i < n - 1; i++) {
            float u = ((dist[i] + dist[i + 1]) * 0.5f) / totalLen;
            float dHead = Math.abs(u - orbitPhase);
            if (dHead > 0.5f) dHead = 1.0f - dHead;

            float alphaShape;
            if (isStreaming) {
                float primary = (float) Math.exp(-(dHead * dHead) / 0.028f);
                float dOpp = Math.abs(0.5f - dHead);
                float secondary = 0.42f * (float) Math.exp(-(dOpp * dOpp) / 0.048f);
                alphaShape = Math.min(1.0f, primary + secondary);
            } else {
                float dAnchor = Math.abs(u - 0.67f);
                if (dAnchor > 0.5f) dAnchor = 1.0f - dAnchor;
                alphaShape = (float) Math.exp(-(dAnchor * dAnchor) / 0.072f);
            }

            if (alphaShape <= 0.015f) continue;
            int segCol = sampleCyclicPalette(palette, u * 1.35f + colorShift);
            int haloA = Math.round(k * alphaShape * (isStreaming ? 74.0f : 50.0f));
            int coreA = Math.round(k * alphaShape * (isStreaming ? 242.0f : 210.0f));
            dl.addLine(px[i], py[i], px[i + 1], py[i + 1], withAlpha(segCol, haloA), haloThick);
            dl.addLine(px[i], py[i], px[i + 1], py[i + 1], withAlpha(segCol, coreA), coreThick);
        }
    }

    public static void drawToggleSwitch(
            ImDrawList dl, float x, float y, float w, float h, float animT, int activeCol
    ) {
        float t = clamp(animT, 0.0f, 1.0f);
        int bg = lerpColor(SURF_HOVER_PILL, activeCol, t);
        float r = h * 0.5f;
        dl.addRectFilled(x, y, x + w, y + h, bg, r);
        float pad = h * 0.14f;
        float knobR = (h - pad * 2.0f) * 0.5f;
        float kx = x + pad + knobR + t * (w - (pad + knobR) * 2.0f);
        float ky = y + r;
        dl.addCircleFilled(kx, ky, knobR, 0xFFF9F5F1, 20);
    }

    public static void drawCircularCountdownArc(
            ImDrawList dl, float cx, float cy, float radius, float progress, int trackCol, int arcCol, float thick
    ) {
        dl.addCircle(cx, cy, radius, trackCol, 24, thick);
        float p = clamp(progress, 0.0f, 1.0f);
        if (p > 0.01f) {
            float start = (float) (-Math.PI * 0.5);
            float end = start + (float) (Math.PI * 2.0 * p);
            dl.pathClear();
            dl.pathArcTo(cx, cy, radius, start, end, 24);
            dl.pathStroke(arcCol, 0, thick);
        }
    }

    // =========================================================================
    // Crisp Geometric Vector Icons (ZERO tofu / missing glyphs!)
    // =========================================================================

    public static void drawIconSendArrow(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float top = cy - r * 0.72f;
        float bot = cy + r * 0.72f;
        dl.addLine(cx, bot, cx, top, col, thick);
        dl.addLine(cx - r * 0.58f, cy - r * 0.12f, cx, top, col, thick);
        dl.addLine(cx + r * 0.58f, cy - r * 0.12f, cx, top, col, thick);
    }

    public static void drawIconStopSquare(ImDrawList dl, float cx, float cy, float r, int col) {
        float half = r * 0.60f;
        dl.addRectFilled(cx - half, cy - half, cx + half, cy + half, col, r * 0.22f);
    }

    public static void drawIconClose(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float d = r * 0.62f;
        dl.addLine(cx - d, cy - d, cx + d, cy + d, col, thick);
        dl.addLine(cx + d, cy - d, cx - d, cy + d, col, thick);
    }

    public static void drawIconPlus(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float d = r * 0.72f;
        dl.addLine(cx - d, cy, cx + d, cy, col, thick);
        dl.addLine(cx, cy - d, cx, cy + d, col, thick);
    }

    public static void drawIconSearch(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float cr = r * 0.52f;
        float ox = cx - r * 0.14f;
        float oy = cy - r * 0.14f;
        dl.addCircle(ox, oy, cr, col, 20, thick);
        dl.addLine(ox + cr * 0.72f, oy + cr * 0.72f, cx + r * 0.78f, cy + r * 0.78f, col, thick);
    }

    public static void drawIconChevron(ImDrawList dl, float cx, float cy, float r, int dir, int col, float thick) {
        // dir: 0=down, 1=right, 2=up, 3=left
        float d = r * 0.55f;
        switch (dir) {
            case 0 -> { // down
                dl.addLine(cx - d, cy - d * 0.45f, cx, cy + d * 0.50f, col, thick);
                dl.addLine(cx, cy + d * 0.50f, cx + d, cy - d * 0.45f, col, thick);
            }
            case 1 -> { // right
                dl.addLine(cx - d * 0.45f, cy - d, cx + d * 0.50f, cy, col, thick);
                dl.addLine(cx + d * 0.50f, cy, cx - d * 0.45f, cy + d, col, thick);
            }
            case 2 -> { // up
                dl.addLine(cx - d, cy + d * 0.45f, cx, cy - d * 0.50f, col, thick);
                dl.addLine(cx, cy - d * 0.50f, cx + d, cy + d * 0.45f, col, thick);
            }
            default -> { // left
                dl.addLine(cx + d * 0.45f, cy - d, cx - d * 0.50f, cy, col, thick);
                dl.addLine(cx - d * 0.50f, cy, cx + d * 0.45f, cy + d, col, thick);
            }
        }
    }

    public static void drawIconCheck(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        dl.addLine(cx - r * 0.65f, cy + r * 0.05f, cx - r * 0.16f, cy + r * 0.54f, col, thick);
        dl.addLine(cx - r * 0.16f, cy + r * 0.54f, cx + r * 0.72f, cy - r * 0.46f, col, thick);
    }

    public static void drawIconPin(ImDrawList dl, float cx, float cy, float r, boolean filled, int col, float thick) {
        if (filled) {
            dl.addCircleFilled(cx + r * 0.22f, cy - r * 0.30f, r * 0.36f, col, 12);
            dl.addLine(cx + r * 0.08f, cy - r * 0.12f, cx - r * 0.58f, cy + r * 0.62f, col, thick);
        } else {
            dl.addCircle(cx + r * 0.22f, cy - r * 0.30f, r * 0.34f, col, 12, thick);
            dl.addLine(cx + r * 0.02f, cy - r * 0.06f, cx - r * 0.58f, cy + r * 0.62f, col, thick);
        }
    }

    public static void drawIconSliders(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float w = r * 0.80f;
        float dy = r * 0.52f;
        dl.addLine(cx - w, cy - dy, cx + w, cy - dy, col, thick);
        dl.addCircleFilled(cx - w * 0.32f, cy - dy, thick * 1.45f, col, 12);
        dl.addLine(cx - w, cy, cx + w, cy, col, thick);
        dl.addCircleFilled(cx + w * 0.36f, cy, thick * 1.45f, col, 12);
        dl.addLine(cx - w, cy + dy, cx + w, cy + dy, col, thick);
        dl.addCircleFilled(cx - w * 0.10f, cy + dy, thick * 1.45f, col, 12);
    }

    public static void drawIconLock(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float bw = r * 0.62f;
        float bh = r * 0.46f;
        dl.addRect(cx - bw, cy - r * 0.05f, cx + bw, cy + bh + r * 0.30f, col, r * 0.16f, 0, thick);
        dl.pathClear();
        dl.pathArcTo(cx, cy - r * 0.08f, r * 0.38f, (float) Math.PI, (float) (Math.PI * 2.0), 14);
        dl.pathStroke(col, 0, thick);
    }

    public static void drawIconClockArc(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        dl.addCircle(cx, cy, r * 0.78f, col, 20, thick);
        dl.addLine(cx, cy, cx, cy - r * 0.45f, col, thick);
        dl.addLine(cx, cy, cx + r * 0.36f, cy + r * 0.20f, col, thick);
    }

    public static void drawIconRefresh(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float ar = r * 0.66f;
        dl.pathClear();
        dl.pathArcTo(cx, cy, ar, -0.45f, (float) (Math.PI * 1.45), 20);
        dl.pathStroke(col, 0, thick);
        float ax = cx + (float) Math.cos(-0.45f) * ar;
        float ay = cy + (float) Math.sin(-0.45f) * ar;
        dl.addLine(ax, ay, ax - r * 0.38f, ay - r * 0.08f, col, thick);
        dl.addLine(ax, ay, ax + r * 0.06f, ay - r * 0.36f, col, thick);
    }

    public static void drawIconUndo(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float ar = r * 0.56f;
        dl.pathClear();
        dl.pathArcTo(cx + r * 0.10f, cy + r * 0.08f, ar, (float) (-Math.PI * 0.85), (float) (Math.PI * 0.50), 18);
        dl.pathStroke(col, 0, thick);
        float hx = cx - r * 0.40f;
        float hy = cy - r * 0.16f;
        dl.addLine(hx, hy, hx + r * 0.38f, hy - r * 0.10f, col, thick);
        dl.addLine(hx, hy, hx + r * 0.04f, hy - r * 0.38f, col, thick);
    }

    public static void drawIconAgentSpark(ImDrawList dl, float cx, float cy, float r, int col) {
        float o = r * 0.88f;
        float i = r * 0.28f;
        dl.pathClear();
        dl.pathLineTo(cx, cy - o);
        dl.pathLineTo(cx + i, cy - i);
        dl.pathLineTo(cx + o, cy);
        dl.pathLineTo(cx + i, cy + i);
        dl.pathLineTo(cx, cy + o);
        dl.pathLineTo(cx - i, cy + i);
        dl.pathLineTo(cx - o, cy);
        dl.pathLineTo(cx - i, cy - i);
        dl.pathFillConvex(col);
    }

    public static void drawIconChatCircle(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        dl.addCircle(cx, cy - r * 0.05f, r * 0.68f, col, 24, thick);
        dl.addLine(cx - r * 0.35f, cy + r * 0.48f, cx - r * 0.66f, cy + r * 0.78f, col, thick);
        dl.addLine(cx - r * 0.66f, cy + r * 0.78f, cx - r * 0.08f, cy + r * 0.62f, col, thick);
    }

    public static void drawIconHarnessBolt(ImDrawList dl, float cx, float cy, float r, int col) {
        // Sharp two-triangle lightning bolt
        dl.addTriangleFilled(
                cx + r * 0.16f, cy - r * 0.88f,
                cx - r * 0.60f, cy + r * 0.10f,
                cx + r * 0.12f, cy + r * 0.10f,
                col
        );
        dl.addTriangleFilled(
                cx - r * 0.12f, cy - r * 0.10f,
                cx + r * 0.60f, cy - r * 0.10f,
                cx - r * 0.16f, cy + r * 0.88f,
                col
        );
    }

    public static void drawIconHistory(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float w = r * 0.72f;
        dl.addLine(cx - w, cy - r * 0.48f, cx + w, cy - r * 0.48f, col, thick);
        dl.addLine(cx - w, cy, cx + w * 0.65f, cy, col, thick);
        dl.addLine(cx - w, cy + r * 0.48f, cx + w * 0.85f, cy + r * 0.48f, col, thick);
    }

    public static void drawIconMoreDots(ImDrawList dl, float cx, float cy, float r, int col) {
        float dr = Math.max(1.4f, r * 0.20f);
        float dx = r * 0.56f;
        dl.addCircleFilled(cx - dx, cy, dr, col, 10);
        dl.addCircleFilled(cx, cy, dr, col, 10);
        dl.addCircleFilled(cx + dx, cy, dr, col, 10);
    }

    public static void drawIconSidebarToggle(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float w = r * 0.78f;
        float h = r * 0.64f;
        dl.addRect(cx - w, cy - h, cx + w, cy + h, col, r * 0.18f, 0, thick);
        dl.addLine(cx + w * 0.28f, cy - h, cx + w * 0.28f, cy + h, col, thick);
    }

    public static void drawIconFullscreen(ImDrawList dl, float cx, float cy, float r, boolean expanded, int col, float thick) {
        float d = r * 0.66f;
        float leg = r * 0.34f;
        if (!expanded) {
            dl.addLine(cx - d, cy - d, cx - d + leg, cy - d, col, thick);
            dl.addLine(cx - d, cy - d, cx - d, cy - d + leg, col, thick);
            dl.addLine(cx + d, cy + d, cx + d - leg, cy + d, col, thick);
            dl.addLine(cx + d, cy + d, cx + d, cy + d - leg, col, thick);
        } else {
            dl.addLine(cx - leg, cy - leg, cx - d, cy - leg, col, thick);
            dl.addLine(cx - leg, cy - leg, cx - leg, cy - d, col, thick);
            dl.addLine(cx + leg, cy + leg, cx + d, cy + leg, col, thick);
            dl.addLine(cx + leg, cy + leg, cx + leg, cy + d, col, thick);
        }
    }

    public static void drawIconShield(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float w = r * 0.68f;
        float top = cy - r * 0.78f;
        float mid = cy + r * 0.06f;
        float bot = cy + r * 0.84f;
        dl.addLine(cx, top, cx + w, cy - r * 0.48f, col, thick);
        dl.addLine(cx + w, cy - r * 0.48f, cx + w * 0.86f, mid, col, thick);
        dl.addLine(cx + w * 0.86f, mid, cx, bot, col, thick);
        dl.addLine(cx, bot, cx - w * 0.86f, mid, col, thick);
        dl.addLine(cx - w * 0.86f, mid, cx - w, cy - r * 0.48f, col, thick);
        dl.addLine(cx - w, cy - r * 0.48f, cx, top, col, thick);
    }

    public static void drawIconSpeedGauge(ImDrawList dl, float cx, float cy, float r, int col, float thick) {
        float gr = r * 0.82f;
        float gy = cy + r * 0.14f;
        dl.pathClear();
        dl.pathArcTo(cx, gy, gr, (float) (Math.PI * 0.92), (float) (Math.PI * 2.08), 18);
        dl.pathStroke(col, 0, thick);
        // Needle pointing toward upper-right fast zone
        dl.addLine(cx, gy, cx + gr * 0.56f, gy - gr * 0.54f, col, thick);
        dl.addCircleFilled(cx, gy, Math.max(1.1f, thick * 0.95f), col, 8);
    }

    /**
     * Official-silhouette multi-color model-family brand vector icons (sharp at all HiDPI scales).
     */
    public static void drawIconModelBrand(
            ImDrawList dl, float cx, float cy, float r, String modelId, String providerGroup
    ) {
        String id = modelId == null ? "" : modelId.toLowerCase(java.util.Locale.ROOT);
        String prov = providerGroup == null ? "" : providerGroup.toLowerCase(java.util.Locale.ROOT);
        float t = Math.max(1.1f, r * 0.19f);

        if ("auto".equals(id) || id.contains("gemini") || id.contains("neon") || id.contains("carbon")
                || id.contains("helium") || id.contains("hydrogen")
                || prov.contains("google") || prov.contains("gemini") || prov.contains("auto")) {
            // Official Google Gemini 4-color concave 4-point star (Red TL, Yellow BL, Green BR, Blue TR)
            drawGeminiStarQuadrant(dl, cx, cy, r * 1.02f, -1.0f, -1.0f, BRAND_GOOGLE_RED);
            drawGeminiStarQuadrant(dl, cx, cy, r * 1.02f, -1.0f,  1.0f, BRAND_GOOGLE_YEL);
            drawGeminiStarQuadrant(dl, cx, cy, r * 1.02f,  1.0f,  1.0f, BRAND_GOOGLE_GRN);
            drawGeminiStarQuadrant(dl, cx, cy, r * 1.02f,  1.0f, -1.0f, BRAND_GOOGLE_BLUE);
        } else if (id.contains("claude") || prov.contains("anthropic")) {
            // Official Claude 12-ray asymmetric terracotta starburst
            int rays = 12;
            for (int i = 0; i < rays; i++) {
                float a = (float) (i * (Math.PI * 2.0 / rays) - Math.PI * 0.5);
                float inner = r * 0.18f;
                float outer = r * (i % 3 == 0 ? 0.98f : (i % 2 == 0 ? 0.86f : 0.74f));
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                dl.addLine(cx + ca * inner, cy + sa * inner, cx + ca * outer, cy + sa * outer, BRAND_CLAUDE, t * 0.92f);
            }
        } else if (id.contains("gpt") || id.contains("openai") || id.contains("astra")
                || id.contains("sol") || id.startsWith("o1") || id.startsWith("o3") || id.startsWith("o4")
                || prov.contains("openai")) {
            // Official OpenAI 6-petal interlocking rosette knot
            float orbit = r * 0.42f;
            float pr = r * 0.44f;
            for (int i = 0; i < 6; i++) {
                float a = (float) (i * Math.PI / 3.0 - Math.PI / 6.0);
                float pcx = cx + (float) Math.cos(a) * orbit;
                float pcy = cy + (float) Math.sin(a) * orbit;
                dl.pathClear();
                dl.pathArcTo(pcx, pcy, pr, a - 1.35f, a + 1.85f, 10);
                dl.pathStroke(BRAND_OPENAI, 0, Math.max(1.05f, r * 0.17f));
            }
            dl.addCircle(cx, cy, r * 0.22f, withAlpha(BRAND_OPENAI_MINT, 210), 6, Math.max(0.95f, r * 0.13f));
        } else if (id.contains("deepseek") || prov.contains("deepseek") || prov.contains("milionseek")) {
            // Official DeepSeek stylized electric-blue whale silhouette
            // Plump rounded whale body on left-center + sweeping back + forked raised tail on right
            float bx = cx - r * 0.14f;
            float by = cy + r * 0.08f;
            dl.addCircleFilled(bx, by, r * 0.58f, BRAND_DEEPSEEK, 16);
            // Lower belly smoothing + tail peduncle curving right-up
            dl.addTriangleFilled(
                    bx + r * 0.20f, by - r * 0.42f,
                    bx + r * 0.30f, by + r * 0.44f,
                    cx + r * 0.72f, cy - r * 0.06f,
                    BRAND_DEEPSEEK);
            // Upper & lower tail flukes
            dl.addTriangleFilled(
                    cx + r * 0.54f, cy - r * 0.04f,
                    cx + r * 0.98f, cy - r * 0.54f,
                    cx + r * 0.86f, cy + r * 0.02f,
                    BRAND_DEEPSEEK);
            dl.addTriangleFilled(
                    cx + r * 0.56f, cy + r * 0.02f,
                    cx + r * 0.96f, cy + r * 0.36f,
                    cx + r * 0.82f, cy - r * 0.04f,
                    BRAND_DEEPSEEK_SKY);
            // Tiny crisp eye dot
            dl.addCircleFilled(bx - r * 0.20f, by - r * 0.10f, Math.max(1.0f, r * 0.13f), 0xFFFFFFFF, 8);
        } else if (id.contains("qwen") || id.contains("qwq") || id.contains("qvq") || prov.contains("qwen") || prov.contains("alibaba") || prov.contains("dashscope")) {
            // Official Qwen 6-lobe interlocking indigo-violet star rosette
            float outer = r * 0.92f;
            for (int k = 0; k < 2; k++) {
                float rot = k == 0 ? (float) (-Math.PI / 2.0) : (float) (Math.PI / 2.0);
                float[] vx = new float[3], vy = new float[3];
                for (int i = 0; i < 3; i++) {
                    float a = rot + (float) (i * 2.0 * Math.PI / 3.0);
                    vx[i] = cx + (float) Math.cos(a) * outer;
                    vy[i] = cy + (float) Math.sin(a) * outer;
                }
                int col = k == 0 ? BRAND_QWEN : BRAND_QWEN_LILAC;
                dl.addTriangle(vx[0], vy[0], vx[1], vy[1], vx[2], vy[2], col, Math.max(1.1f, r * 0.19f));
            }
            dl.addCircleFilled(cx, cy, r * 0.24f, BRAND_QWEN, 10);
        } else if (id.contains("glm") || id.contains("zhipu") || id.contains("chatglm") || prov.contains("zhipu") || prov.contains("bigmodel")) {
            // Zhipu / GLM sapphire-cyan hexagonal Z-sparkle emblem
            float hexR = r * 0.90f;
            dl.pathClear();
            for (int i = 0; i < 6; i++) {
                float a = (float) (i * Math.PI / 3.0 - Math.PI / 6.0);
                dl.pathLineTo(cx + (float) Math.cos(a) * hexR, cy + (float) Math.sin(a) * hexR);
            }
            dl.pathStroke(BRAND_ZHIPU, 1, Math.max(1.15f, t));
            float z = r * 0.42f;
            dl.addLine(cx - z, cy - z * 0.78f, cx + z, cy - z * 0.78f, BRAND_ZHIPU_CYAN, Math.max(1.2f, t));
            dl.addLine(cx + z, cy - z * 0.78f, cx - z, cy + z * 0.78f, BRAND_ZHIPU_CYAN, Math.max(1.2f, t));
            dl.addLine(cx - z, cy + z * 0.78f, cx + z, cy + z * 0.78f, BRAND_ZHIPU_CYAN, Math.max(1.2f, t));
            dl.addCircleFilled(cx + z * 0.92f, cy - z * 0.92f, Math.max(1.0f, r * 0.13f), BRAND_ZHIPU_CYAN, 8);
        } else if (id.contains("grok") || id.contains("xai") || prov.contains("xai")) {
            // xAI / Grok diagonal orbital slash-X icon
            float d = r * 0.74f;
            dl.addLine(cx - d * 0.72f, cy - d * 0.72f, cx + d * 0.72f, cy + d * 0.72f, BRAND_XAI, Math.max(1.25f, t * 1.05f));
            dl.addLine(cx - d * 0.85f, cy + d * 0.82f, cx + d * 0.92f, cy - d * 0.88f, BRAND_XAI_ICE, Math.max(1.3f, t * 1.15f));
            dl.pathClear();
            dl.pathArcTo(cx, cy, r * 0.82f, -0.85f, 2.35f, 14);
            dl.pathStroke(withAlpha(BRAND_XAI, 210), 0, Math.max(1.05f, r * 0.14f));
        } else if (id.contains("kimi") || id.contains("moonshot") || prov.contains("moonshot")) {
            // Moonshot / Kimi crescent moon + moonlight star dot
            dl.pathClear();
            dl.pathArcTo(cx - r * 0.08f, cy, r * 0.76f, 0.78f, (float) (Math.PI * 2.0 - 0.78f), 18);
            dl.pathStroke(BRAND_KIMI, 0, Math.max(1.35f, r * 0.24f));
            dl.pathClear();
            dl.pathArcTo(cx - r * 0.08f, cy, r * 0.62f, 1.05f, (float) (Math.PI * 2.0 - 1.05f), 14);
            dl.pathStroke(BRAND_KIMI_MOON, 0, Math.max(1.0f, r * 0.12f));
            dl.addCircleFilled(cx + r * 0.56f, cy - r * 0.42f, Math.max(1.2f, r * 0.18f), BRAND_KIMI_MOON, 10);
        } else if (id.contains("nemotron") || id.contains("nvidia") || prov.contains("nvidia")) {
            // NVIDIA / Nemotron neon-green spiral eye emblem
            dl.pathClear();
            dl.pathArcTo(cx, cy, r * 0.84f, -2.55f, 0.85f, 16);
            dl.pathStroke(BRAND_NVIDIA, 0, Math.max(1.25f, t * 1.05f));
            dl.pathClear();
            dl.pathArcTo(cx, cy, r * 0.54f, -0.45f, 2.75f, 14);
            dl.pathStroke(BRAND_NVIDIA_LIME, 0, Math.max(1.15f, t * 0.95f));
            dl.addCircleFilled(cx, cy, Math.max(1.2f, r * 0.22f), BRAND_NVIDIA, 10);
        } else if (id.contains("minimax") || id.contains("abab") || prov.contains("minimax")) {
            // MiniMax coral-magenta dual-wave M emblem
            float w = r * 0.78f;
            float h = r * 0.56f;
            dl.addLine(cx - w, cy + h, cx - w * 0.46f, cy - h, BRAND_MINIMAX, Math.max(1.25f, t * 1.05f));
            dl.addLine(cx - w * 0.46f, cy - h, cx, cy + h * 0.28f, BRAND_MINIMAX_PINK, Math.max(1.25f, t * 1.05f));
            dl.addLine(cx, cy + h * 0.28f, cx + w * 0.46f, cy - h, BRAND_MINIMAX_PINK, Math.max(1.25f, t * 1.05f));
            dl.addLine(cx + w * 0.46f, cy - h, cx + w, cy + h, BRAND_MINIMAX, Math.max(1.25f, t * 1.05f));
            dl.addCircleFilled(cx, cy - h * 0.72f, Math.max(1.0f, r * 0.13f), BRAND_MINIMAX_PINK, 8);
        } else if (id.contains("doubao") || id.contains("seed") || prov.contains("doubao") || prov.contains("volc") || prov.contains("ark")) {
            // ByteDance / Doubao / Seed azure-teal dual-petal spark
            float d = r * 0.82f;
            dl.addTriangleFilled(cx, cy - d, cx + d * 0.58f, cy, cx - d * 0.14f, cy + d * 0.18f, BRAND_DOUBAO);
            dl.addTriangleFilled(cx, cy + d, cx - d * 0.58f, cy, cx + d * 0.14f, cy - d * 0.18f, BRAND_DOUBAO_TEAL);
            dl.addCircleFilled(cx, cy, Math.max(1.0f, r * 0.16f), 0xFFFFFFFF, 8);
        } else if (id.contains("cohere") || id.contains("command") || prov.contains("cohere")) {
            // Cohere / Command warm-coral & sage organic twin-node icon
            dl.addCircleFilled(cx - r * 0.34f, cy - r * 0.24f, r * 0.42f, BRAND_COHERE, 14);
            dl.addCircleFilled(cx + r * 0.34f, cy + r * 0.26f, r * 0.38f, BRAND_COHERE_SAGE, 14);
            dl.addLine(cx - r * 0.16f, cy - r * 0.10f, cx + r * 0.18f, cy + r * 0.12f, 0xFFFFFFFF, Math.max(1.05f, t * 0.85f));
        } else if (id.contains("llama") || prov.contains("meta")) {
            // Official Meta smooth Möbius infinity loop ∞
            int steps = 32;
            dl.pathClear();
            for (int i = 0; i <= steps; i++) {
                float theta = (float) (i * Math.PI * 2.0 / steps);
                float sT = (float) Math.sin(theta);
                float cT = (float) Math.cos(theta);
                float denom = 1.0f + 0.52f * sT * sT;
                float lx = cx + (r * 0.94f * cT) / denom;
                float ly = cy + (r * 0.92f * sT * cT) / denom;
                dl.pathLineTo(lx, ly);
            }
            dl.pathStroke(BRAND_LLAMA, 0, Math.max(1.25f, r * 0.22f));
        } else if (id.contains("mistral") || prov.contains("mistral")) {
            // Official Mistral warm amber-orange stepped M bars
            float u = r * 0.34f;
            dl.addRectFilled(cx - u * 2.1f, cy - u * 1.9f, cx - u * 1.1f, cy + u * 1.9f, BRAND_MISTRAL_ORG, 1.0f);
            dl.addRectFilled(cx + u * 1.1f, cy - u * 1.9f, cx + u * 2.1f, cy + u * 1.9f, BRAND_MISTRAL_ORG, 1.0f);
            dl.addRectFilled(cx - u * 1.1f, cy - u * 0.9f, cx - u * 0.1f, cy + u * 0.1f, BRAND_MISTRAL_YEL, 1.0f);
            dl.addRectFilled(cx + u * 0.1f, cy - u * 0.9f, cx + u * 1.1f, cy + u * 0.1f, BRAND_MISTRAL_YEL, 1.0f);
            dl.addRectFilled(cx - u * 0.5f, cy, cx + u * 0.5f, cy + u * 1.0f, BRAND_GOOGLE_RED, 1.0f);
        } else if (id.contains("gemma")) {
            // Google Gemma faceted diamond
            float d = r * 0.88f;
            dl.addTriangleFilled(cx, cy - d, cx + d, cy, cx, cy, BRAND_GOOGLE_BLUE);
            dl.addTriangleFilled(cx, cy - d, cx, cy, cx - d, cy, 0xFFF8BD38);
            dl.addTriangleFilled(cx + d, cy, cx, cy + d, cx, cy, BRAND_GOOGLE_GRN);
            dl.addTriangleFilled(cx - d, cy, cx, cy, cx, cy + d, withAlpha(BRAND_GOOGLE_BLUE, 210));
        } else {
            // Clean muted geometric diamond fallback
            float d = r * 0.72f;
            dl.addQuad(cx, cy - d, cx + d, cy, cx, cy + d, cx - d, cy, BRAND_OTHER, t);
            dl.addCircleFilled(cx, cy, r * 0.20f, BRAND_OTHER, 10);
        }
    }

    private static void drawGeminiStarQuadrant(
            ImDrawList dl, float cx, float cy, float r, float sx, float sy, int col
    ) {
        int segs = 6;
        float prevX = cx + sx * r;
        float prevY = cy;
        for (int i = 1; i <= segs; i++) {
            float u = i / (float) segs;
            float nx = cx + sx * r * (float) Math.pow(1.0f - u, 2.25);
            float ny = cy + sy * r * (float) Math.pow(u, 2.25);
            dl.addTriangleFilled(cx, cy, prevX, prevY, nx, ny, col);
            prevX = nx;
            prevY = ny;
        }
    }
}
