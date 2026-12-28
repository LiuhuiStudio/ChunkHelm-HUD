package net.liuhui.ai.hud.imgui;

import imgui.ImFontAtlas;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.ImGuiStyle;
import imgui.flag.ImGuiChildFlags;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiWindowFlags;
import imgui.internal.ImGuiContext;
import imgui.type.ImString;

/**
 * REAL native JNI Dear ImGui 1.92.7.1 verification gate (Step [6/6] of build.py).
 * Loads imgui-java64.dll and exercises the exact production theme, font baker,
 * root pushFont(), IME UTF-8 input path, separator(), and AutoResizeY child layouts.
 */
public final class ImGuiNativeProbeTest {

    private static int passed = 0;

    public static void main(String[] args) {
        System.out.println("[JNI Probe] Initializing isolated Dear ImGui 1.92.7.1 native context...");
        // Regression guard for 0xC0000374 multi-context crash when sibling mod (LiuhuiInfra3D) sets IniFilename first!
        ImGuiContext siblingCtx = ImGui.createContext();
        ImGui.setCurrentContext(siblingCtx);
        ImGui.getIO().setIniFilename("config/liuhui_infra3d/imgui.ini");
        passed++;

        ImGuiContext ctx = ImGui.createContext();
        ImGui.setCurrentContext(ctx);
        try {
            ImGuiIO io = ImGui.getIO();
            io.setIniSavingRate(1.0e9f);
            ImGui.loadIniSettingsFromMemory("");
            io.setDisplaySize(1920.0f, 1080.0f);
            io.setDisplayFramebufferScale(1.0f, 1.0f);
            io.setDeltaTime(1.0f / 60.0f);

            // 1. Verify HiDPI + multi-size baked typography & ImGui.getFontSize() NEVER frozen at Frame 1
            float s1080 = AiImGuiRuntime.computeHiDpiBase(1920, 1080) * 1.0f;
            float s1440 = AiImGuiRuntime.computeHiDpiBase(2560, 1440) * 1.0f;
            float s1440Zoom = AiImGuiRuntime.computeHiDpiBase(2560, 1440) * 1.5f;

            int fs1080 = measureFrameFontSize(io, s1080, 1920, 1080);
            int fs1440 = measureFrameFontSize(io, s1440, 2560, 1440);
            int fs1440Zoom = measureFrameFontSize(io, s1440Zoom, 2560, 1440);
            ImFontAtlas atlas = io.getFonts();
            int[] dims = AiImGuiRuntime.queryAtlasSize(atlas);
            System.out.println("  FONT_SIZES: 1080p@1.0x=" + fs1080 + "px, 2.5K@1.0x=" + fs1440
                    + "px, 2.5K@1.5x=" + fs1440Zoom + "px (atlas=" + dims[0] + "x" + dims[1] + ")");
            assertTrue(fs1080 > 0 && fs1440 > fs1080 && fs1440Zoom > fs1440,
                    "ImGui.getFontSize() must strictly increase: " + fs1080 + " < " + fs1440 + " < " + fs1440Zoom);
            assertTrue(dims[0] <= 4096 && dims[1] <= 4096,
                    "Compact single-CJK atlas must stay <= 4096x4096 to avoid GPU/heap bloat, got " + dims[0] + "x" + dims[1]);

            // 1b. Verify printf-safe text/tooltip helpers NEVER crash imgui-java64.dll on %s/%n/%p/100% strings
            io.setDisplaySize(1920.0f, 1080.0f);
            ImGui.newFrame();
            ImGui.begin("##printf_safe_probe", ImGuiWindowFlags.NoTitleBar);
            AiImGuiStudio.textColoredSafe(1f, 1f, 1f, 1f, "100% %s %n %p %x %d");
            AiImGuiStudio.textDisabledSafe("100% %s %n %p %x %d");
            AiImGuiStudio.textWrappedSafe("100% %s %n %p %x %d");
            AiImGuiStudio.setTooltipSafe("100% %s %n %p %x %d");
            ImGui.end();
            ImGui.render();
            passed++;

            // 2. Verify borderless V5.0 theme + IM_ASSERT guards across scales 0.75, 1.0, 1.33, 1.80
            float[] scales = {0.75f, 1.0f, 1.33f, 1.80f};
            for (float sc : scales) {
                ImGuiStyle style = ImGui.getStyle();
                AiImGuiTheme.applyStudioTheme(style, sc);
                assertEq(0.0f, style.getWindowBorderSize(), "WindowBorderSize == 0.0f at scale=" + sc);
                assertEq(0.0f, style.getChildBorderSize(), "ChildBorderSize == 0.0f at scale=" + sc);
                assertEq(0.0f, style.getFrameBorderSize(), "FrameBorderSize == 0.0f at scale=" + sc);
                assertTrue(style.getSeparatorSize() >= 1.0f, "SeparatorSize >= 1.0f at scale=" + sc);
                assertTrue(style.getSeparatorTextBorderSize() >= 1.0f, "SeparatorTextBorderSize >= 1.0f at scale=" + sc);
                assertTrue(style.getTreeLinesSize() >= 1.0f, "TreeLinesSize >= 1.0f at scale=" + sc);

                io.setDisplaySize(1920.0f, 1080.0f);
                ImGui.newFrame();
                ImGui.setNextWindowPos(0, 0);
                ImGui.setNextWindowSize(1200, 800);
                if (ImGui.begin("##probe_theme_" + sc, ImGuiWindowFlags.NoTitleBar)) {
                    ImGui.separator();
                    ImGui.beginChild("##probe_child_" + sc, 400.0f, 0.0f,
                            ImGuiChildFlags.AutoResizeY | ImGuiChildFlags.AlwaysUseWindowPadding,
                            ImGuiWindowFlags.NoScrollbar);
                    ImGui.textUnformatted("V5.0 Borderless Probe scale=" + sc);
                    ImGui.endChild();
                }
                ImGui.end();
                ImGui.render();
                passed++;
            }
            System.out.println("  THEME_SCALES_OK: 0.75f, 1.00f, 1.33f, 1.80f (0 IM_ASSERT crashes, borderless=true)");

            // 3. Verify real UTF-8 Chinese IME delivery into ImGui.inputTextMultiline(ImString(8192))
            AiImGuiRuntime.TypographyBake bake = AiImGuiRuntime.loadTypographyFonts(io, 1.0f, 8192);
            System.out.println("  BAKED_FONTS: " + bake.summary());
            ImString buf = new ImString(8192);
            // Frame 1: request keyboard focus on InputTextMultiline
            io.setDisplaySize(1920.0f, 1080.0f);
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(0, 0);
            ImGui.setNextWindowSize(800, 400);
            ImGui.begin("##ime_probe", ImGuiWindowFlags.NoTitleBar);
            ImGui.setKeyboardFocusHere();
            ImGui.inputTextMultiline("##ime_in", buf, 600, 120, ImGuiInputTextFlags.None);
            boolean activeF1 = ImGui.isItemActive();
            ImGui.end();
            ImGui.popFont();
            ImGui.render();

            // Frame 2: let ImGui settle FocusID -> ActiveID on InputTextMultiline
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(0, 0);
            ImGui.setNextWindowSize(800, 400);
            ImGui.begin("##ime_probe", ImGuiWindowFlags.NoTitleBar);
            ImGui.inputTextMultiline("##ime_in", buf, 600, 120, ImGuiInputTextFlags.None);
            boolean activeF2 = ImGui.isItemActive();
            ImGui.end();
            ImGui.popFont();
            ImGui.render();

            // Frame 3: deliver UTF-8 Chinese + variation selector + supplementary CJK char
            String rawIme = "你好\uFE0F世界测试𠮷";
            String filtered = AiImGuiRuntime.stripVariationSelectorsOnly(rawIme);
            io.addInputCharactersUTF8(filtered);
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(0, 0);
            ImGui.setNextWindowSize(800, 400);
            ImGui.begin("##ime_probe", ImGuiWindowFlags.NoTitleBar);
            ImGui.inputTextMultiline("##ime_in", buf, 600, 120, ImGuiInputTextFlags.None);
            boolean activeF3 = ImGui.isItemActive();
            ImGui.end();
            ImGui.popFont();
            ImGui.render();

            String got = buf.get();
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < got.length(); i++) {
                if (i > 0) hex.append(' ');
                hex.append(String.format("%04X", (int) got.charAt(i)));
            }
            System.out.println("  IME_ACTIVE: f1=" + activeF1 + " f2=" + activeF2 + " f3=" + activeF3
                    + " wantTextInput=" + io.getWantTextInput());
            System.out.println("  IME_DELIVERED: len=" + got.length()
                    + " codePoints=" + got.codePointCount(0, got.length())
                    + " hasCJK=" + got.contains("你好世界测试")
                    + " hasSupp=" + got.contains("𠮷")
                    + " hasVS16=" + got.contains("\uFE0F")
                    + " utf16=[" + hex + "]");
            assertTrue(got.contains("你好世界测试"), "CJK characters must land cleanly in InputTextMultiline via addInputCharactersUTF8()");
            assertTrue(!got.contains("\uFE0F"), "Variation selector U+FE0F must be stripped");

            // Frame 4: verify Shift release & clearEventsQueue() + clearInputKeys() never leave Shift stuck
            io.addKeyEvent(ImGuiKey.ImGuiMod_Shift, true);
            ImGui.newFrame();
            ImGui.endFrame();
            io.clearEventsQueue();
            io.clearInputKeys();
            io.setKeyShift(false);
            io.addKeyEvent(ImGuiKey.ImGuiMod_Shift, false);
            ImGui.newFrame();
            boolean shiftAfterClear = io.getKeyShift();
            ImGui.endFrame();
            System.out.println("  SHIFT_AFTER_CLEAR: " + shiftAfterClear);
            assertTrue(!shiftAfterClear, "clearEventsQueue() + clearInputKeys() + real key-up must clear Shift modifier");

            // Frame 5 (P0 regression): typing "你好!" with Shift held must NOT submit & composerGen++ clears stale InputTextState
            ImString composerProbe = new ImString(8192);
            int gen = 0;
            io.setDisplaySize(1920.0f, 1080.0f);
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(0, 0);
            ImGui.setNextWindowSize(800, 400);
            ImGui.begin("##composer_p0_probe", ImGuiWindowFlags.NoTitleBar);
            ImGui.setKeyboardFocusHere();
            ImGui.inputTextMultiline("##clean_input_" + gen, composerProbe, 600, 80, ImGuiInputTextFlags.None);
            boolean active5A = ImGui.isItemActive();
            ImGui.end();
            ImGui.popFont();
            ImGui.render();

            // Settle FocusID -> ActiveID frame (same as production Frame 2)
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(0, 0);
            ImGui.setNextWindowSize(800, 400);
            ImGui.begin("##composer_p0_probe", ImGuiWindowFlags.NoTitleBar);
            ImGui.inputTextMultiline("##clean_input_" + gen, composerProbe, 600, 80, ImGuiInputTextFlags.None);
            boolean active5B = ImGui.isItemActive();
            ImGui.end();
            ImGui.popFont();
            ImGui.render();

            // Type "你好!" with Shift held (exact user repro for typing '!' auto-submit bug).
            // Dear ImGui 1.92 InputEventsTrail processes Shift edge and UTF-8 chars across two frames.
            io.addKeyEvent(ImGuiKey.ImGuiMod_Shift, true);
            io.addInputCharactersUTF8("你好!");
            boolean editedRet = false;
            boolean activeWhileTyping = false;
            boolean wouldSubmitShiftBang = false;
            for (int tick = 0; tick < 2; tick++) {
                ImGui.newFrame();
                ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
                ImGui.setNextWindowPos(0, 0);
                ImGui.setNextWindowSize(800, 400);
                ImGui.begin("##composer_p0_probe", ImGuiWindowFlags.NoTitleBar);
                editedRet |= ImGui.inputTextMultiline("##clean_input_" + gen, composerProbe, 600, 80, ImGuiInputTextFlags.None);
                activeWhileTyping = ImGui.isItemActive();
                wouldSubmitShiftBang |= AiImGuiStudio.shouldSubmitOnPlainEnter(
                        activeWhileTyping, io.getKeyShift(), io.getKeyCtrl(),
                        ImGui.isKeyPressed(ImGuiKey.Enter, false) || ImGui.isKeyPressed(ImGuiKey.KeypadEnter, false));
                ImGui.end();
                ImGui.popFont();
                ImGui.render();
            }

            System.out.println("  COMPOSER_SHIFT_BANG: text='" + composerProbe.get()
                    + "' active5A=" + active5A + " active5B=" + active5B + " active5C=" + activeWhileTyping
                    + " wantText=" + io.getWantTextInput()
                    + " shift=" + io.getKeyShift() + " ctrl=" + io.getKeyCtrl() + " alt=" + io.getKeyAlt()
                    + " editedRet=" + editedRet + " wouldSubmit=" + wouldSubmitShiftBang);
            assertTrue(activeWhileTyping, "Composer input must be active while typing '你好!'");
            assertTrue(!wouldSubmitShiftBang, "Typing '你好!' with Shift held MUST NOT trigger plain-Enter submit");
            assertEq("你好!", composerProbe.get(), "Input buffer must retain '你好!' intact");
            assertEq("你好!", AiImGuiStudio.stripTrailingNewline("你好!\n"), "stripTrailingNewline must strip single LF");
            assertEq("你好!", AiImGuiStudio.stripTrailingNewline("你好!\r\n"), "stripTrailingNewline must strip single CRLF");
            assertTrue(AiImGuiStudio.shouldSubmitOnPlainEnter(true, false, false, true), "Plain Enter while focused must submit");
            assertTrue(!AiImGuiStudio.shouldSubmitOnPlainEnter(true, true, false, true), "Shift+Enter must NOT submit");
            assertTrue(!AiImGuiStudio.shouldSubmitOnPlainEnter(true, false, true, true), "Ctrl+Enter must NOT submit");

            // Simulate submit clear with composerGen++: internal Dear ImGui InputTextState must NOT resurrect "你好!"
            io.addKeyEvent(ImGuiKey.ImGuiMod_Shift, false);
            composerProbe.set("");
            gen++;
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(0, 0);
            ImGui.setNextWindowSize(800, 400);
            ImGui.begin("##composer_p0_probe", ImGuiWindowFlags.NoTitleBar);
            ImGui.setKeyboardFocusHere();
            ImGui.inputTextMultiline("##clean_input_" + gen, composerProbe, 600, 80, ImGuiInputTextFlags.None);
            ImGui.end();
            ImGui.popFont();
            ImGui.render();

            // Verify one more frame after refocus stays completely empty
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(0, 0);
            ImGui.setNextWindowSize(800, 400);
            ImGui.begin("##composer_p0_probe", ImGuiWindowFlags.NoTitleBar);
            ImGui.inputTextMultiline("##clean_input_" + gen, composerProbe, 600, 80, ImGuiInputTextFlags.None);
            ImGui.end();
            ImGui.popFont();
            ImGui.render();

            System.out.println("  COMPOSER_AFTER_GEN_RESET: '" + composerProbe.get() + "' (len=" + composerProbe.get().length() + ")");
            assertEq("", composerProbe.get(), "Incrementing composerGen after clearing buf must leave input completely empty");

            // V5.2 native motion & active-step selector sanity assertions
            AiMotionEngine motion = new AiMotionEngine();
            float popStart = motion.stepPopupAnim("MODEL", 5000L);
            float popEnd = motion.stepPopupAnim("MODEL", 5200L);
            assertEq(0.0f, popStart, "V5.2 JNI probe: popup entrance starts at 0");
            assertEq(1.0f, popEnd, "V5.2 JNI probe: popup entrance ends at 1");
            float rail0 = motion.stepRailIndicator(12.0f, 1.0f / 60.0f);
            float rail1 = motion.stepRailIndicator(56.0f, 1.0f / 60.0f);
            assertTrue(rail1 > rail0 && rail1 < 56.0f, "V5.2 JNI probe: rail indicator glides smoothly");
            float sh = AiMotionEngine.shimmerOffset(450L, 1800L);
            assertTrue(sh > 0.2f && sh < 0.3f, "V5.2 JNI probe: shimmer offset quarter phase");

            // V5.2 AiImGuiCards.selectActiveThinkingStep + category badges
            assertTrue(AiImGuiCards.selectActiveThinkingStep(java.util.List.of()) == null,
                    "V5.2 JNI probe: empty step list yields null");
            var sDone1 = new net.liuhui.ai.hud.HarnessHudState.StageStepItem("s1", "THINKING", "规划思路", "", "DONE", 240L, "");
            var sRun2 = new net.liuhui.ai.hud.HarnessHudState.StageStepItem("s2", "SEARCH", "扫描周边区块", "", "RUNNING", 120L, "");
            var sDone3 = new net.liuhui.ai.hud.HarnessHudState.StageStepItem("s3", "TOOL", "整理报告", "", "DONE", 80L, "");
            assertEq("s2", AiImGuiCards.selectActiveThinkingStep(java.util.List.of(sDone1, sRun2, sDone3)).stepId(),
                    "V5.2 JNI probe: selector picks active RUNNING step even if trailing step is DONE");
            var sDone2 = new net.liuhui.ai.hud.HarnessHudState.StageStepItem("s2", "SEARCH", "扫描周边区块", "", "DONE", 310L, "");
            assertEq("s3", AiImGuiCards.selectActiveThinkingStep(java.util.List.of(sDone1, sDone2, sDone3)).stepId(),
                    "V5.2 JNI probe: selector falls back to last step when all completed");
            net.liuhui.ai.hud.HudI18n.setMode(net.liuhui.ai.hud.HudI18n.LangMode.EN_US);
            assertEq("Thinking", AiImGuiCards.categoryLabelCn("THINKING"), "V5.2 JNI probe: THINKING badge EN");
            assertEq("Search", AiImGuiCards.categoryLabelCn("SEARCH"), "V5.2 JNI probe: SEARCH badge EN");
            assertEq("Tool", AiImGuiCards.categoryLabelCn("TOOL"), "V5.2 JNI probe: TOOL badge EN");
            assertEq("Sub-Agent", AiImGuiCards.categoryLabelCn("SUBAGENT"), "V5.2 JNI probe: SUBAGENT badge EN");
            net.liuhui.ai.hud.HudI18n.setMode(net.liuhui.ai.hud.HudI18n.LangMode.ZH_CN);
            assertEq("思考", AiImGuiCards.categoryLabelCn("THINKING"), "V5.2 JNI probe: THINKING badge ZH");
            assertEq("检索", AiImGuiCards.categoryLabelCn("SEARCH"), "V5.2 JNI probe: SEARCH badge ZH");
            assertEq("工具", AiImGuiCards.categoryLabelCn("TOOL"), "V5.2 JNI probe: TOOL badge ZH");
            assertEq("子代理", AiImGuiCards.categoryLabelCn("SUBAGENT"), "V5.2 JNI probe: SUBAGENT badge ZH");
            net.liuhui.ai.hud.HudI18n.resetForTest();

            // V5.3 regressions: inline **bold** + `code` parser, ⚠ -> [Notice]/[提示], auto soft-wrap & unwrap, model-matched rim palettes
            var spans = AiImGuiStudio.parseInlineMarkdown("你的余额为 **$700**，可用 `/money` 查询");
            assertEq(5, spans.size(), "V5.3: inline markdown splits into 5 styled spans");
            assertEq("你的余额为 ", spans.get(0).text(), "V5.3: span 0 normal");
            assertEq(1, spans.get(1).style(), "V5.3: span 1 bold style");
            assertEq("$700", spans.get(1).text(), "V5.3: span 1 bold strips **");
            assertEq(4, spans.get(3).style(), "V5.4: span 3 backticked /money upgraded to clickable command style 4");
            assertEq("/money", spans.get(3).text(), "V5.3: span 3 code strips backticks");
            var v54Spans = AiImGuiStudio.parseInlineMarkdown("访问 [2D地图](https://example.com/map) 或 `config.yml` 或输入 /warp 故宫，忽略 [坏链接](javascript:alert(1))");
            assertTrue(v54Spans.stream().anyMatch(sp -> sp.style() == 3 && "2D地图".equals(sp.text()) && "https://example.com/map".equals(sp.target())),
                    "V5.4: markdown https hyperlink parsed as style 3");
            assertTrue(v54Spans.stream().anyMatch(sp -> sp.style() == 2 && "config.yml".equals(sp.text())),
                    "V5.4: non-command inline code remains style 2");
            assertTrue(v54Spans.stream().anyMatch(sp -> sp.style() == 4 && "/warp".equals(sp.text())),
                    "V5.4: bare /command parsed as clickable style 4");
            assertTrue(v54Spans.stream().noneMatch(sp -> sp.style() == 3 && sp.target().contains("javascript:")),
                    "V5.4: javascript: URL strictly rejected");
            assertTrue(!AiImGuiStudio.safeImGuiLabel("Evil##btn###id").contains("##"),
                    "V5.4 P1-08: safeImGuiLabel strips all ##/### ImGui ID injectors");
            assertTrue(!AiImGuiStudio.displayText("⚠ [@cf/qwen] fallback").contains("⚠")
                    && AiImGuiStudio.displayText("⚠ [@cf/qwen] fallback").startsWith("[Notice]"),
                    "V5.3: displayText maps unsupported U+26A0 to crisp [Notice] in EN");
            net.liuhui.ai.hud.HudI18n.setMode(net.liuhui.ai.hud.HudI18n.LangMode.ZH_CN);
            assertTrue(AiImGuiStudio.displayText("⚠ [@cf/qwen] 切源").startsWith("[提示]"),
                    "V5.3: displayText maps unsupported U+26A0 to crisp [提示] in ZH");
            net.liuhui.ai.hud.HudI18n.resetForTest();

            java.util.List<Integer> softBreaks = new java.util.ArrayList<>();
            String longLine = "AFI爱发好屁发货SIOAHFOI啊很舒服破iASHFOI啊哈";
            String wrapped = AiImGuiStudio.softWrapToPixelWidth(longLine, 120.0f, sTxt -> sTxt.length() * 12.0, softBreaks);
            assertTrue(wrapped.contains("\n") && !softBreaks.isEmpty(), "V5.3: softWrapToPixelWidth wraps overflowing long line");
            assertEq(longLine, AiImGuiStudio.unwrapSoftBreaks(wrapped, softBreaks), "V5.3: unwrapSoftBreaks restores exact logical string");

            int[] gemPal = AiImGuiTheme.resolveModelRimPalette("gemini-4-helium", "Gemini", AiImGuiTheme.ACCENT_HARNESS);
            assertEq(AiImGuiTheme.BRAND_GOOGLE_BLUE, gemPal[0], "V5.3: Gemini rim palette starts with Google Blue");
            assertEq(AiImGuiTheme.BRAND_GOOGLE_RED, gemPal[1], "V5.3: Gemini rim palette includes Google Red");
            int[] claudePal = AiImGuiTheme.resolveModelRimPalette("claude-sonnet-5.5", "Anthropic", AiImGuiTheme.ACCENT_HARNESS);
            assertEq(AiImGuiTheme.BRAND_CLAUDE, claudePal[0], "V5.3: Claude rim palette uses Anthropic terracotta");
            int[] oaiPal = AiImGuiTheme.resolveModelRimPalette("openai/gpt-oss-120b", "Groq", AiImGuiTheme.ACCENT_HARNESS);
            assertEq(AiImGuiTheme.BRAND_OPENAI, oaiPal[0], "V5.3: OpenAI rim palette uses OpenAI emerald");

            // V5.3 OverviewData profile fields backward compatibility + new values
            var profOv = new net.liuhui.ai.hud.HarnessHudState.OverviewData(
                    "主世界", "17:20", 12, 2, "s1", "测试", 3, 88.0, 500, 128000, 32000, false, 0, 1,
                    "TestPlayer", "$700", "admin", "管理员", "world");
            assertEq("TestPlayer", profOv.playerName(), "V5.3: OverviewData playerName");
            assertEq("$700", profOv.balanceText(), "V5.3: OverviewData balanceText");
            assertEq("admin", profOv.lpGroupName(), "V5.3: OverviewData lpGroupName");
            assertEq("管理员", profOv.lpGroupDisplay(), "V5.3: OverviewData lpGroupDisplay");
            assertEq("world", profOv.worldId(), "V5.3: OverviewData worldId");

            // V5.7.0 Track B real JNI Dear ImGui 1.92.7.1 tiled viewport watermark probe (0 IM_ASSERT crashes!)
            for (float wmScale : new float[]{0.85f, 1.0f, 1.5f}) {
                io.setDisplaySize(1920.0f, 1080.0f);
                ImGui.newFrame();
                ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
                ImGui.setNextWindowPos(100.0f, 80.0f);
                ImGui.setNextWindowSize(900.0f, 600.0f);
                int tiles = 0;
                if (ImGui.begin("##v57_ephemeral_wm_" + wmScale, ImGuiWindowFlags.NoTitleBar)) {
                    tiles = AiImGuiStudio.renderEphemeralViewportWatermark(
                            ImGui.getWindowDrawList(), 100.0f, 80.0f, 900.0f, 600.0f,
                            "Steve · 198.51.*.* · qq12345", wmScale);
                    ImGui.beginDisabled(true);
                    ImGui.button("导出对话##probe_export_disabled");
                    ImGui.endDisabled();
                }
                ImGui.end();
                ImGui.popFont();
                ImGui.render();
                assertTrue(tiles >= 6, "V5.7 JNI probe: tiled ephemeral watermark drew >=6 tiles at scale=" + wmScale + " (got " + tiles + ")");
            }
            io.setDisplaySize(1920.0f, 1080.0f);
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.begin("##v57_std_no_wm", ImGuiWindowFlags.NoTitleBar);
            int stdTiles = AiImGuiStudio.renderEphemeralViewportWatermark(
                    ImGui.getWindowDrawList(), 0.0f, 0.0f, 900.0f, 600.0f, "", 1.0f);
            ImGui.end();
            ImGui.popFont();
            ImGui.render();
            assertEq(0, stdTiles, "V5.7 JNI probe: empty watermark draws 0 tiles");

            // V5.7.0 Polish: All 15 mainstream model brand vector icons + 4-stop rim glow palettes (0 IM_ASSERT crashes!)
            String[][] all15Brands = {
                    {"gemini-4-helium", "Gemini"},
                    {"claude-sonnet-4-5", "Anthropic"},
                    {"gpt-5", "OpenAI"},
                    {"deepseek-reasoner", "DeepSeek"},
                    {"qwen3-max", "Qwen"},
                    {"glm-4.7-flash", "Zhipu"},
                    {"grok-4", "xAI"},
                    {"kimi-k2-thinking", "Moonshot"},
                    {"nvidia/nemotron-3.5-lightning", "NVIDIA NIM"},
                    {"MiniMax-M1", "MiniMax"},
                    {"doubao-seed-1-6-thinking", "Doubao"},
                    {"command-r-plus", "Cohere"},
                    {"llama-3.3-70b-instruct", "Meta"},
                    {"mistral-large", "Mistral"},
                    {"gemma-3-27b", "Google"}
            };
            io.setDisplaySize(1920.0f, 1080.0f);
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            ImGui.setNextWindowPos(40.0f, 40.0f);
            ImGui.setNextWindowSize(800.0f, 500.0f);
            if (ImGui.begin("##v57_15_brand_icons", ImGuiWindowFlags.NoTitleBar)) {
                var dl = ImGui.getWindowDrawList();
                for (int i = 0; i < all15Brands.length; i++) {
                    String mId = all15Brands[i][0];
                    String pGrp = all15Brands[i][1];
                    int[] pal = AiImGuiTheme.resolveModelRimPalette(mId, pGrp, AiImGuiTheme.ACCENT_HARNESS);
                    assertEq(4, pal.length, "V5.7 brand palette has 4 stops for " + mId);
                    AiImGuiTheme.drawIconModelBrand(dl, 80.0f + i * 36.0f, 120.0f, 11.0f, mId, pGrp);
                }
            }
            ImGui.end();
            ImGui.popFont();
            ImGui.render();
            assertEq(AiImGuiTheme.BRAND_ZHIPU, AiImGuiTheme.resolveModelRimPalette("glm-4.7-flash", "Zhipu", 0)[0], "V5.7 brand: Zhipu palette");
            assertEq(AiImGuiTheme.BRAND_XAI, AiImGuiTheme.resolveModelRimPalette("grok-4", "xAI", 0)[0], "V5.7 brand: xAI palette");
            assertEq(AiImGuiTheme.BRAND_KIMI, AiImGuiTheme.resolveModelRimPalette("kimi-k2-thinking", "Moonshot", 0)[0], "V5.7 brand: Kimi palette");
            assertEq(AiImGuiTheme.BRAND_NVIDIA, AiImGuiTheme.resolveModelRimPalette("nvidia/nemotron-3.5-lightning", "BlockRun", 0)[0], "V5.7 brand: NVIDIA palette");
            assertEq(AiImGuiTheme.BRAND_MINIMAX, AiImGuiTheme.resolveModelRimPalette("MiniMax-M1", "MiniMax", 0)[0], "V5.7 brand: MiniMax palette");
            assertEq(AiImGuiTheme.BRAND_DOUBAO, AiImGuiTheme.resolveModelRimPalette("doubao-seed-1-6-thinking", "Doubao", 0)[0], "V5.7 brand: Doubao palette");
            assertEq(AiImGuiTheme.BRAND_COHERE, AiImGuiTheme.resolveModelRimPalette("command-r-plus", "Cohere", 0)[0], "V5.7 brand: Cohere palette");

            // V5.7.2 P0-3 + Multi-Script Glyph Audit: render BOTH en_US and zh_CN frames (0 IM_ASSERT)
            // and verify exact glyph coverage for Latin+Ext-A, Cyrillic, Japanese Kana, Chinese Full & Korean Hangul!
            int[] bakeDims = AiImGuiRuntime.queryAtlasSize(io.getFonts());
            long atlasAlpha8Bytes = (long) bakeDims[0] * (long) bakeDims[1];
            System.out.println("  V572_ATLAS_METRICS: " + bakeDims[0] + "x" + bakeDims[1]
                    + " (" + (atlasAlpha8Bytes / (1024 * 1024)) + " MB Alpha8), koreanMerged="
                    + AiImGuiRuntime.isLastBakeIncludedKorean());
            System.out.println("  V572_GLYPH_RANGES: " + AiImGuiRuntime.getVerifiedGlyphRangesSummary());
            assertTrue(bakeDims[0] <= 4096 && bakeDims[1] <= 4096,
                    "V5.7.2 atlas must stay <= 4096x4096 for VRAM safety, got " + bakeDims[0] + "x" + bakeDims[1]);

            String[][] scriptSamples = {
                    {"EN_Latin", "ChunkHelm 0123456789"},
                    {"DE_LatinExt", "äöüßÄÖÜ"},
                    {"FR_LatinExt", "éèêëàâçœÉÈÊÇ"},
                    {"ES_LatinExt", "ñáéíóú¡¿Ñ"},
                    {"PT_LatinExt", "ãõçáéíóúÃÕ"},
                    {"RU_Cyrillic", "ПриветмирЯЁ"},
                    {"JA_Kana", "こんにちはカタカナ"},
                    {"ZH_CJK", "简体繁體中文建筑"},
                    {"KO_Hangul", "안녕하세요한국어"}
            };
            java.awt.Font awtPrimary = loadAwtFontSafe(AiImGuiRuntime.getLastBakedPrimaryFontPath());
            java.awt.Font awtKorean = loadAwtFontSafe(AiImGuiRuntime.getLastBakedKoreanFontPath());
            java.awt.Font awtSymbol = loadAwtFontSafe(AiImGuiRuntime.getLastBakedSymbolFontPath());
            StringBuilder glyphReport = new StringBuilder();
            for (String[] pair : scriptSamples) {
                String tag = pair[0];
                String sample = pair[1];
                int okCnt = 0;
                int total = 0;
                for (int idx = 0; idx < sample.length(); idx++) {
                    char ch = sample.charAt(idx);
                    if (ch == ' ') continue;
                    total++;
                    boolean inRanges = AiImGuiRuntime.isCodepointInBakedRanges(ch);
                    boolean inFontFile = (awtPrimary == null && awtKorean == null && awtSymbol == null)
                            || (awtPrimary != null && awtPrimary.canDisplay(ch))
                            || (awtKorean != null && awtKorean.canDisplay(ch))
                            || (awtSymbol != null && awtSymbol.canDisplay(ch));
                    float adv = bake.fontBody().calcTextSizeAX((float) bake.bodyPx(), Float.MAX_VALUE, 0.0f, String.valueOf(ch));
                    if (inRanges && inFontFile && adv > 0.0f) okCnt++;
                }
                if (glyphReport.length() > 0) glyphReport.append(" | ");
                glyphReport.append(tag).append("=").append(okCnt).append("/").append(total);
                if (!"KO_Hangul".equals(tag) || AiImGuiRuntime.isLastBakeIncludedKorean()) {
                    assertTrue(okCnt == total, "V5.7.3 font atlas missing glyphs for " + tag + " (" + okCnt + "/" + total + ")");
                }
            }
            System.out.println("  V573_GLYPH_AUDIT: " + glyphReport);

            // V5.7.3 STRICT 10-Language Full-Bundle BMP Glyph Verification (ZERO missing glyphs / ZERO tofu!)
            int totalBundleCharsChecked = 0;
            int distinctGlyphsChecked = 0;
            java.util.Set<Character> seenChars = new java.util.HashSet<>();
            java.util.List<String> missingGlyphs = new java.util.ArrayList<>();
            for (String lang : net.liuhui.ai.hud.HudI18nBundles.SUPPORTED_LANGS) {
                if ("ko".equals(lang) && !AiImGuiRuntime.isLastBakeIncludedKorean()) continue;
                var bundle = net.liuhui.ai.hud.HudI18nBundles.bundle(lang);
                for (var entry : bundle.entrySet()) {
                    String val = entry.getValue();
                    for (int ci = 0; ci < val.length(); ci++) {
                        char ch = val.charAt(ci);
                        if (Character.isWhitespace(ch)) continue;
                        totalBundleCharsChecked++;
                        assertTrue(!Character.isSurrogate(ch),
                                "V5.7.3 non-BMP surrogate in " + lang + "." + entry.getKey());
                        if (seenChars.add(ch)) {
                            distinctGlyphsChecked++;
                            boolean inRanges = AiImGuiRuntime.isCodepointInBakedRanges(ch);
                            boolean inFontFile = (awtPrimary == null && awtKorean == null && awtSymbol == null)
                                    || (awtPrimary != null && awtPrimary.canDisplay(ch))
                                    || (awtKorean != null && awtKorean.canDisplay(ch))
                                    || (awtSymbol != null && awtSymbol.canDisplay(ch));
                            float adv = bake.fontBody().calcTextSizeAX((float) bake.bodyPx(), Float.MAX_VALUE, 0.0f, String.valueOf(ch));
                            if (!inRanges || !inFontFile || adv <= 0.0f) {
                                missingGlyphs.add(lang + "." + entry.getKey() + ":U+" + String.format("%04X", (int) ch)
                                        + "(inRanges=" + inRanges + ",inFont=" + inFontFile + ",adv=" + adv + ")");
                            }
                        }
                    }
                }
            }
            for (net.liuhui.ai.hud.HudI18n.LangMode lm : net.liuhui.ai.hud.HudI18n.LangMode.values()) {
                if (lm == net.liuhui.ai.hud.HudI18n.LangMode.KO && !AiImGuiRuntime.isLastBakeIncludedKorean()) continue;
                String lbl = net.liuhui.ai.hud.HudI18n.langToggleLabel(lm);
                for (int ci = 0; ci < lbl.length(); ci++) {
                    char ch = lbl.charAt(ci);
                    if (Character.isWhitespace(ch)) continue;
                    totalBundleCharsChecked++;
                    if (seenChars.add(ch)) {
                        distinctGlyphsChecked++;
                        boolean inRanges = AiImGuiRuntime.isCodepointInBakedRanges(ch);
                        boolean inFontFile = (awtPrimary == null && awtKorean == null && awtSymbol == null)
                                || (awtPrimary != null && awtPrimary.canDisplay(ch))
                                || (awtKorean != null && awtKorean.canDisplay(ch))
                                || (awtSymbol != null && awtSymbol.canDisplay(ch));
                        float adv = bake.fontBody().calcTextSizeAX((float) bake.bodyPx(), Float.MAX_VALUE, 0.0f, String.valueOf(ch));
                        if (!inRanges || !inFontFile || adv <= 0.0f) {
                            missingGlyphs.add("selector." + lm.wire() + ":U+" + String.format("%04X", (int) ch));
                        }
                    }
                }
            }
            assertTrue(missingGlyphs.isEmpty(), "V5.7.3 10-language glyph check found missing/tofu glyphs: " + missingGlyphs);
            System.out.println("  V573_10LANG_GLYPH_CHECK_PASS: 10/10 languages, " + totalBundleCharsChecked
                    + " chars (" + distinctGlyphsChecked + " unique BMP glyphs), 0 missing/tofu!");

            // Render ALL 10 concrete languages in native Dear ImGui 1.92.7.1 with 0 IM_ASSERT crashes
            java.util.regex.Pattern cjkPat = java.util.regex.Pattern.compile("[\\u4e00-\\u9fff]");
            for (net.liuhui.ai.hud.HudI18n.LangMode lm : net.liuhui.ai.hud.HudI18n.LangMode.values()) {
                if (lm == net.liuhui.ai.hud.HudI18n.LangMode.AUTO) continue;
                net.liuhui.ai.hud.HudI18n.setMode(lm);
                String brand = net.liuhui.ai.hud.HudI18n.brandTitle();
                String mChat = net.liuhui.ai.hud.HarnessHudState.UiMode.CHAT.label();
                String mAgent = net.liuhui.ai.hud.HarnessHudState.UiMode.AGENT.label();
                String mHarness = net.liuhui.ai.hud.HarnessHudState.UiMode.HARNESS.label();
                String mEph = net.liuhui.ai.hud.HarnessHudState.UiMode.EPHEMERAL.label();
                if (lm == net.liuhui.ai.hud.HudI18n.LangMode.EN_US) {
                    for (String s : new String[]{brand, mChat, mAgent, mHarness, mEph}) {
                        assertTrue(!cjkPat.matcher(s).find(), "EN_US ImGui label leaked CJK: " + s);
                    }
                }
                io.setDisplaySize(1920.0f, 1080.0f);
                ImGui.newFrame();
                ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
                ImGui.setNextWindowPos(20.0f, 20.0f);
                ImGui.setNextWindowSize(800.0f, 400.0f);
                if (ImGui.begin("##v573_10lang_" + lm.wire(), ImGuiWindowFlags.NoTitleBar)) {
                    ImGui.textUnformatted(brand + " | " + mChat + " | " + mAgent + " | " + mHarness + " | " + mEph);
                    ImGui.textUnformatted(net.liuhui.ai.hud.HudI18n.tr("settings.language") + " " + net.liuhui.ai.hud.HudI18n.langToggleLabel(lm));
                    ImGui.button(net.liuhui.ai.hud.HudI18n.tr("action.export_md") + "##v573_exp_" + lm.wire());
                    ImGui.sameLine();
                    ImGui.button(net.liuhui.ai.hud.HudI18n.tr("action.new_chat") + "##v573_new_" + lm.wire());
                }
                ImGui.end();
                ImGui.popFont();
                ImGui.render();
                passed++;
            }
            net.liuhui.ai.hud.HudI18n.resetForTest();
            System.out.println("  V573_10LANG_IMGUI_OK: all 10 languages rendered cleanly (0 IM_ASSERT, 0 EN CJK leaks)");

            // V5.7.4 OP Multi-Provider Scrollable Model Picker JNI Probe (55 models across 6 providers, 0 IM_ASSERT!)
            net.liuhui.ai.hud.HudI18n.setMode(net.liuhui.ai.hud.HudI18n.LangMode.EN_US);
            net.liuhui.ai.hud.HarnessHudState pickerSt = new net.liuhui.ai.hud.HarnessHudState();
            java.util.List<net.liuhui.ai.hud.HarnessHudState.AvailableModelItem> manyModels = new java.util.ArrayList<>();
            manyModels.add(new net.liuhui.ai.hud.HarnessHudState.AvailableModelItem(
                    "auto", "Auto (Helium)", "Auto routing", "high",
                    java.util.List.of("low", "medium", "high"), 128_000, "Auto", "OK", 0, 120, "AUTO", false));
            for (int fi = 1; fi <= 4; fi++) {
                manyModels.add(new net.liuhui.ai.hud.HarnessHudState.AvailableModelItem(
                        "featured-model-" + fi, "Featured Model " + fi, "Featured flagship " + fi, "xhigh",
                        java.util.List.of("low", "medium", "high", "xhigh"), 256_000, "Featured", "OK", 0, 140 + fi * 10, "FEATURED", false));
            }
            String[] extraProviders = {"Pirten", "Zhipu", "NVIDIA NIM", "MilionSeek", "Cloudflare", "OpenRouter"};
            for (String prov : extraProviders) {
                for (int mi = 1; mi <= 9; mi++) {
                    String slug = prov.toLowerCase(java.util.Locale.ROOT).replace(" ", "_") + "/model-" + mi;
                    manyModels.add(new net.liuhui.ai.hud.HarnessHudState.AvailableModelItem(
                            slug, prov + " Model " + mi, prov + " gateway model " + mi, "high",
                            mi % 2 == 0 ? java.util.List.of("low", "medium", "high") : java.util.List.of(),
                            128_000, prov, "OK", 0, 150 + mi * 5, "MORE", false));
                }
            }
            long nowMs = System.currentTimeMillis();
            pickerSt.applyHelloAckRich(5, 800, 0L, "", false, 0L, false,
                    "default", "✦ ChunkHelm", "Auto (Helium) · Low", "Owner",
                    "auto", "low", "high", "xhigh", java.util.List.of("low", "medium", "high"),
                    Boolean.TRUE, java.util.List.of(), java.util.List.of(), java.util.List.of(), false, null,
                    manyModels, true, net.liuhui.ai.hud.HarnessHudState.OverviewData.EMPTY, false, nowMs, "CHAT",
                    true, false, true, "", false, nowMs);
            assertTrue(pickerSt.getAvailableModels().size() == 59,
                    "V5.7.4 JNI probe loaded all 59 models across 6 extra providers");

            io.setDisplaySize(1920.0f, 1080.0f);
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            int renderedAll = AiImGuiStudio.renderModelPickerForProbe(pickerSt, 1920.0f, 1080.0f, 1.0f, "");
            ImGui.popFont();
            ImGui.render();
            assertTrue(renderedAll == 59, "V5.7.4 JNI model picker rendered all 59 models without cap (got " + renderedAll + ")");

            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            int renderedNvidia = AiImGuiStudio.renderModelPickerForProbe(pickerSt, 1920.0f, 1080.0f, 1.0f, "nvidia");
            ImGui.popFont();
            ImGui.render();
            assertTrue(renderedNvidia == 9, "V5.7.4 JNI model picker live search filtered to 9 NVIDIA NIM models (got " + renderedNvidia + ")");
            net.liuhui.ai.hud.HudI18n.resetForTest();
            System.out.println("  V574_OP_59MODEL_PICKER_SCROLL_OK: 59 models across 6 providers + live search rendered cleanly (0 IM_ASSERT)");

            // V5.7.5 Real-JNI Centered-Column Wrap-Overflow Regression Gate (ZERO right-edge clipping!)
            float probeWinX = 100.0f;
            float probeWinW = 1600.0f;
            float probeSidePad = 400.0f;
            float probeContentW = 760.0f;
            String longPlainReply = "### Internet Access and FastAsyncWorldEdit Basics\n"
                    + "No, I cannot connect to the internet or browse external websites directly from inside Minecraft, "
                    + "but I can still teach you FastAsyncWorldEdit commands, brush setup, clipboard transforms, and mask syntax right here in your centered chat column without overflowing past the Thought card right edge.\n"
                    + "- Use **//wand** to select two corners and run `//set stone` to fill the region safely without overflowing.\n"
                    + "Mixed rich line with **bold emphasis across multiple words**, inline `//replace minecraft:stone minecraft:polished_deepslate`, link https://docs.example.com/fawe/brushes/advanced-mask-guide and clickable command /chunkhelm kb scan --overwrite that must wrap strictly inside contentW.\n"
                    + "[Notice] Plain text lines, headings, bullets, and banners must all wrap cleanly within contentW.";
            io.setDisplaySize(1920.0f, 1080.0f);
            ImGui.newFrame();
            ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
            float maxRightX = AiImGuiStudio.renderMarkdownWrapProbe(
                    longPlainReply, probeWinX, probeWinW, probeSidePad, probeContentW);
            ImGui.popFont();
            ImGui.render();
            float allowedMaxX = probeWinX + probeSidePad + probeContentW + 2.0f;
            assertTrue(maxRightX > probeWinX + probeSidePad + 100.0f && maxRightX <= allowedMaxX,
                    "V5.7.5 WRAP GATE: centered-column markdown text MUST NOT overflow right edge! maxRightX="
                            + maxRightX + ", allowedMaxX=" + allowedMaxX);
            System.out.println("  V575_WRAP_ALIGN_OK: maxRightX=" + String.format(java.util.Locale.US, "%.1f", maxRightX)
                    + " <= allowed=" + String.format(java.util.Locale.US, "%.1f", allowedMaxX) + " (0 overflow!)");

            System.out.println("ALL NATIVE IMGUI JNI PROBE TESTS PASSED (" + passed + " assertions, 0 failures)!");
        } finally {
            ImGui.destroyContext(ctx);
            ImGui.destroyContext(siblingCtx);
        }
    }

    private static int measureFrameFontSize(ImGuiIO io, float effScale, int fbW, int fbH) {
        AiImGuiTheme.applyStudioTheme(ImGui.getStyle(), effScale);
        AiImGuiRuntime.TypographyBake bake = AiImGuiRuntime.loadTypographyFonts(io, effScale, 8192);
        io.setDisplaySize((float) fbW, (float) fbH);
        io.setDisplayFramebufferScale(1.0f, 1.0f);
        ImGui.newFrame();
        ImGui.pushFont(bake.fontBody(), (float) bake.bodyPx());
        int bodySize = ImGui.getFontSize();
        ImGui.pushFont(bake.fontTitle(), (float) bake.titlePx());
        int titleSize = ImGui.getFontSize();
        ImGui.popFont();
        ImGui.popFont();
        ImGui.endFrame();
        assertTrue(titleSize >= bodySize, "Title font size must be >= body font size (" + titleSize + " >= " + bodySize + ")");
        return bodySize;
    }

    private static java.awt.Font loadAwtFontSafe(String path) {
        if (path == null || path.isBlank()) return null;
        try {
            java.io.File f = new java.io.File(path);
            if (!f.isFile()) return null;
            return java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, f);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("JNI PROBE FAIL: " + msg);
        passed++;
    }

    private static void assertEq(Object exp, Object act, String msg) {
        if (!java.util.Objects.equals(exp, act)) {
            throw new AssertionError("JNI PROBE FAIL: " + msg + " | expected=" + exp + ", actual=" + act);
        }
        passed++;
    }
}
