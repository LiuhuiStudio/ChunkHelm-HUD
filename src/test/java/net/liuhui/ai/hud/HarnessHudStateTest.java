package net.liuhui.ai.hud;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure-Java unit tests for {@link HarnessHudState}, {@link HudPreferencesStore}, and {@link HudLayoutMetrics}
 * executed on Temurin JRE 21 inside build.py.
 */
public final class HarnessHudStateTest {

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        testHudStateV12();
        testLegacyV11Compatibility();
        testFortyEightModelGroupingAndScrollClamp();
        testPreferencesStore();
        testLayoutMetricsAndZOrder();
        testResponsiveMatrixExhaustive();
        testH01BusyClosureAndCancelled();
        testH02PerSessionFeedBucketsAndIsolation();
        testH03CodepointQuestionLimitAndSurrogates();
        testP205PopoverKeyboardIsolation();
        testP206AtomicErrorCardSwitchAndRetry();
        testP207UnifiedFeedLayoutZeroClipping();
        testP208AuthoritativeEmptyAvailableModels();
        testP209ProtocolMinorCapabilityNegotiation();
        testHA_LazySessionPromotion();
        testHB_OrdinaryAskVsLockedRetry();
        testHC_SessionGenerationClearAndChatCommandQuestion();
        testHD_IndependentActiveRequestSessionId();
        testHE_ControlErrorIsolation();
        testHF_ThinkingSliderTailSendAndFinalCardSync();
        testHG_PresetPickerScrollAndLeftRailNewChat();
        testHH_NoOptimisticGreetingInOldBucket();
        testR3H1_OptimisticAskRejectionUnlocksBusy();
        testR3H2_ZeroToOneGenerationClear();
        testR3H3_DeleteLastSessionClearsActiveAndFeed();
        testR3H5_OrdinaryAskCrossSessionNoGhostBubble();
        testR3P203_FinalCardDoesNotOverwriteNewerPref();
        testP202_UnifiedPillRowWrapWidth();
        testP204_CreateBotCodepointInputClamp();
        testV3_GlobalUiScaleMatrixAndChatWidth();
        testV3_LegacyFontScaleMigrationAndPreferences();
        testV3_ModesAskSerializationAndCancelRequest();
        testV3_StageStepsLiveClockAndCollapseToggle();
        testV3_AgentSyncPushCountdownsAndToast();
        testV4_HUD01_CreateDrawerFocusAndEscSync();
        testV4_HUD02_ModeIsolationAndErrorCardRetry();
        testV4_HUD03_PendingPlanParsingAndProtocolJson();
        testV4_HUD04_CreateFormScrollCompactOverlayAndDurationParser();
        testV4_HUD05_OptimisticAdmissionTimeout();
        testV4_SCH04_DraftPersistenceAndDeleteInboxUnread();
        testV40_ThreeDomainIsolationPinRenameClear();
        testV40_RoleGatingHandoffAndEditTask();
        testV40_AuditFixesVS16ZeroResetSkewAndToastQueue();
        testV50_ProtocolV15ChunksStreamingDraftsReceiptsAndArtifacts();
        testV52_MotionEngineAndThinkingTickerSelector();
        testV54_SecurityAndUxHardening();
        testV56_CustomAvatarSsrfPrivacyConfirmAndServerGating();
        testV57_LocalExportAndEphemeralCreativeIsolation();
        System.out.println("ALL FABRIC HUD STATE/PREFS/LAYOUT TESTS PASSED (" + passed + " assertions, 0 failures)!");
    }

    private static void testHudStateV12() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // 1. Rich HELLO_ACK (including v1.2 providerGroup, healthStatus, cooldownSec, latencyMs, autoFallback, effectiveContextMaxTokens)
        st.applyHelloAckRich(
                "ikun", "🐔 鸡哥", "Helium · 低", "高级建筑师",
                "gemini-4-helium", "high", "medium", "medium",
                List.of("low", "medium", "high"), Boolean.FALSE,
                List.of(
                        new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认", "你好"),
                        new HarnessHudState.PersonaItem("ikun", "鸡哥", "🐔", "两年半", "鸡你太美 Baby！"),
                        new HarnessHudState.PersonaItem("xuefeng", "老张规划", "📢", "巧乐兹", "听我的别整虚的！")
                ),
                List.of(
                        new HarnessHudState.PersonaItem("c_dot01", "dot", "🎭", "私人助手机器人", "你好！", true)
                ),
                List.of(
                        new HarnessHudState.SessionItem("s1", "主城建筑规划", "ikun", 4, 2000L, true),
                        new HarnessHudState.SessionItem("s2", "轨交线路咨询", "default", 2, 1000L, false)
                ),
                List.of(
                        new HarnessHudState.AvailableModelItem("auto", "自动(Hydrogen)", "自动", "high",
                                List.of("low", "medium", "high", "xhigh"), 128_000, "Auto", "OK", 0, 310),
                        new HarnessHudState.AvailableModelItem("gemini-4-helium", "Helium", "极速", "medium",
                                List.of("low", "medium", "high"), 128_000, "Gemini", "COOLDOWN", 35, -1),
                        new HarnessHudState.AvailableModelItem("gemini-4-neon", "Neon", "旗舰", "xhigh",
                                List.of("low", "medium", "high", "xhigh"), 128_000, "Gemini", "OK", 0, 520),
                        new HarnessHudState.AvailableModelItem("deepseek-v4.1-flash-free", "DS-V4.1-Flash", "固定", "low",
                                List.of(), 65_536, "MilionSeek", "ERROR", 0, -1)
                ),
                new HarnessHudState.OverviewData("流徽主城", "12:30", 14, 3, "s1", "主城建筑规划",
                        3, -1.0, 5_000, 128_000, 10_000, false)
        );
        assertTrue(st.isConnected(), "Should be connected after HELLO_ACK");
        assertTrue(!st.isAutoFallback(), "autoFallback synced as false from HELLO_ACK");
        assertEq(10_000, st.getEffectiveContextMaxTokens(), "effectiveContextMaxTokens should override contextMaxTokens");
        assertEq("50%", st.formatContextPercent(), "Context % computed against effectiveContextMaxTokens=10000");
        assertEq("Auto", st.getAvailableModels().get(0).providerGroup(), "providerGroup preserved");
        assertEq("COOLDOWN", st.getAvailableModels().get(1).healthStatus(), "healthStatus preserved");
        assertEq(35, st.getAvailableModels().get(1).cooldownSec(), "cooldownSec preserved");
        assertEq(310, st.getAvailableModels().get(0).latencyMs(), "latencyMs preserved");

        assertEq("architect", HarnessHudState.resolveAvatarId("architect"), "Known avatar architect resolves to itself");
        assertEq("redstone_engineer", HarnessHudState.resolveAvatarId("redstone_engineer"), "Known avatar redstone_engineer resolves to itself");
        assertEq("lore_keeper", HarnessHudState.resolveAvatarId("lore_keeper"), "Known avatar lore_keeper resolves to itself");
        assertEq("default", HarnessHudState.resolveAvatarId("c_dot01"), "Unknown custom persona falls back to default.png");
        assertEq("medium", st.getSelectedThinking(), "selectedThinking must clamp to maxThinking=medium");
        assertEq(1, st.getCustomPersonas().size(), "customPersonas loaded");
        assertTrue(st.canCreateCustomBot() && st.getCustomPersonaCap() == 3, "Custom bot quota 1/3 allows creation");
        assertEq(2, st.getSessions().size(), "sessions loaded");
        assertEq("流徽主城", st.getOverview().world(), "overview world loaded");

        // 2. Backwards-compatible OverviewData constructor falls back effectiveContextMaxTokens -> contextMaxTokens
        HarnessHudState.OverviewData legacyOv = new HarnessHudState.OverviewData(
                "w", "12:00", 1, 0, "s1", "t", 3, 20.0, 1000, 64_000, true);
        assertEq(64_000, legacyOv.effectiveContextMaxTokens(), "Legacy OverviewData uses contextMaxTokens fallback");

        // 3. Thinking Slider clamping
        st.selectThinkingStop(3);
        assertEq("medium", st.getSelectedThinking(), "Slider stop 3 clamped to maxThinking=medium");
        st.selectThinkingStop(0);
        assertEq("low", st.getSelectedThinking(), "Slider stop 0 sets low");
        st.selectModelLocally("deepseek-v4.1-flash-free");
        assertTrue(!st.isThinkingAdjustable(), "Fixed-reasoning model disables thinking slider");
        assertTrue(!st.selectThinkingStop(2), "Slider clicks ignored when model has fixed reasoning");
        st.applyHelloAckRich("architect", "📐 Master Architect", "Neon · High", "Senior Builder",
                "gemini-4-neon", "high", "xhigh", "xhigh", List.of("low", "medium", "high", "xhigh"),
                st.getPersonas(), st.getCustomPersonas(), st.getSessions(), st.getAvailableModels(), st.getOverview());
        assertTrue(st.isThinkingAdjustable(), "Neon enables thinking slider");
        st.selectThinkingStop(3);
        assertEq("xhigh", st.getSelectedThinking(), "Slider stop 3 allowed on Neon");
        HudI18n.setMode(HudI18n.LangMode.EN_US);
        assertEq("XHigh", HarnessHudState.thinkingLabelCn("xhigh"), "xhigh label in EN is XHigh");
        HudI18n.setMode(HudI18n.LangMode.ZH_CN);
        assertEq("极高", HarnessHudState.thinkingLabelCn("xhigh"), "xhigh label in ZH is 极高");
        HudI18n.resetForTest();
        st.selectModelLocally("gemini-4-helium");
        assertEq(3, st.getActiveSupportedThinking().size(), "Helium exposes 3 stops");
        st.selectThinkingStop(3);
        assertTrue(!"xhigh".equals(st.getSelectedThinking()), "Helium never accepts xhigh");
        st.resetModelThinkingLocally();
        assertEq("auto", st.getSelectedModel(), "Reset restores model=auto");
        assertEq("low", st.getSelectedThinking(), "Reset restores thinking=low");

        // 4. Real-data tok/s & FINAL_CARD / ERROR_CARD v1.2 fields
        assertEq("— tok/s", HarnessHudState.formatTokPerSec(-1.0), "Missing usage renders — tok/s");
        assertEq("— tok/s", HarnessHudState.formatTokPerSec(Double.NaN), "NaN speed renders — tok/s");
        assertEq("42.5 tok/s", HarnessHudState.formatTokPerSec(42.54), "Positive speed formats with 1 decimal");
        assertEq("43 tok/s", HarnessHudState.formatCardSpeed(42.6), "Card speed formats rounded integer");
        assertEq("", HarnessHudState.formatCardSpeed(0.0), "Zero card speed returns empty string");

        st.applyFinalCardAt("已切至备用模型", "ikun", "🐔 鸡哥", "CF · 低", "已自动切换",
                List.of(), List.of(), 1000L, 5000L, 52.3, 35_840, 128_000, false,
                "cf-llama-3.3", "gemini-4-helium");
        HarnessHudState.FeedEntry fbEntry = st.getFeed().get(st.getFeed().size() - 1);
        assertEq("cf-llama-3.3", fbEntry.actualModelId(), "FINAL_CARD actualModelId stored");
        assertEq("gemini-4-helium", fbEntry.fallbackFromModel(), "FINAL_CARD fallbackFromModel stored");
        assertEq("已自动切换", fbEntry.fallbackNotice(), "FINAL_CARD fallbackNotice stored");
        assertEq(52.3, fbEntry.tokPerSec(), "FINAL_CARD tokPerSec stored");
        assertEq(35_840, st.getContextUsedTokens(), "contextUsedTokens updated");
        assertEq(128_000, st.getContextMaxTokens(), "contextMaxTokens updated");
        assertTrue(!st.isContextEstimated(), "contextEstimated updated to false");
        assertEq("28%", st.formatContextPercent(), "Exact promptTokens formats without tilde");

        st.applyErrorCard("429", "当前模型繁忙", 900L, "gemini-4-helium", "主城怎么去",
                List.of(
                        new HarnessHudState.SuggestedModelItem("cf-llama", "Llama 3.3", "Cloudflare", 420),
                        new HarnessHudState.SuggestedModelItem("deepseek-v4.1-flash-free", "", "deepseek", -1)
                ));
        HarnessHudState.FeedEntry errEntry = st.getFeed().get(st.getFeed().size() - 1);
        assertTrue(errEntry.isError(), "ERROR_CARD is marked isError");
        assertEq("gemini-4-helium", errEntry.failedModelId(), "ERROR_CARD failedModelId stored");
        assertEq("主城怎么去", errEntry.retryQuestion(), "ERROR_CARD retryQuestion stored");
        assertEq(2, errEntry.suggestedModels().size(), "ERROR_CARD suggestedModels stored");
        assertEq("Cloudflare", errEntry.suggestedModels().get(0).providerGroup(), "SuggestedModel providerGroup normalized");
        assertEq("deepseek-v4.1-flash-free", errEntry.suggestedModels().get(1).label(), "Blank SuggestedModel label falls back to id");
        assertEq("DeepSeek", errEntry.suggestedModels().get(1).providerGroup(), "deepseek normalizes cleanly to DeepSeek");

        // ERROR_CARD with empty retryQuestion and empty suggestedModels
        st.applyErrorCard("500", "", 500L, "", "", List.of());
        HarnessHudState.FeedEntry emptyErr = st.getFeed().get(st.getFeed().size() - 1);
        assertTrue(emptyErr.text().contains("500"), "Empty error message falls back to code");
        assertEq("", emptyErr.retryQuestion(), "Empty retryQuestion preserved cleanly");
        assertEq(0, emptyErr.suggestedModels().size(), "Empty suggestedModels preserved cleanly");

        // 5. 2-click delete confirmation with 4s expiry
        assertTrue(!st.requestDeleteSessionConfirm("s2", 1_000L), "First click arms delete session");
        assertTrue(st.isPendingDeleteSession("s2", 3_500L), "Pending delete active within 4s");
        assertTrue(st.requestDeleteSessionConfirm("s2", 4_000L), "Second click within 4s confirms deletion");
        assertTrue(!st.isPendingDeleteSession("s2", 4_100L), "Confirm clears pending state");

        assertTrue(!st.requestDeleteBotConfirm("c_dot01", 10_000L), "First click arms delete bot");
        assertTrue(!st.isPendingDeleteBot("c_dot01", 14_500L), "Pending delete bot expires after 4s");
        assertTrue(!st.requestDeleteBotConfirm("c_dot01", 14_600L), "Click after expiry re-arms instead of deleting");

        // 6. Sound & autoFallback toggles
        assertTrue(st.isSoundEnabled(), "Sound defaults to enabled");
        assertTrue(!st.toggleSoundEnabled(), "toggleSoundEnabled flips to false");
        assertTrue(st.toggleAutoFallback(), "toggleAutoFallback flips to true");

        // 7. Multiline & codepoint-safe composer editing
        st.clearInput();
        st.appendInput("第一行\n你好🐔世界");
        assertTrue(st.getInputDraft().contains("\n"), "Newline preserved in multiline composer");
        st.moveCursor(-2);
        st.appendInput("流徽");
        assertEq("第一行\n你好🐔流徽世界", st.getInputDraft(), "Mid-string insert on line 2 after emoji");
        st.backspaceInput();
        st.moveCursor(-1);
        st.backspaceInput();
        assertEq("第一行\n你好流世界", st.getInputDraft(), "Backspace deletes full surrogate-pair emoji");
        st.deleteForwardInput();
        assertEq("第一行\n你好世界", st.getInputDraft(), "Delete removes char after cursor");
        st.setCursorPos(2);
        assertEq(2, st.getCursorPos(), "setCursorPos sets caret precisely");

        // 8. @ Mention autocomplete
        st.clearInput();
        st.appendInput("@dot");
        var dotSugg = st.getMentionSuggestions();
        assertEq(1, dotSugg.size(), "Expected 1 match for @dot");
        assertTrue(st.applyMentionSuggestion(dotSugg.get(0)), "applyMentionSuggestion succeeds for custom bot");
        assertEq("@dot ", st.getInputDraft(), "Completed mention appends trailing space");

        // 9. Right rail & feed scroll clamping + disconnect reset
        st.updateRightRailScrollBounds(320, 180);
        st.scrollRightRailBy(999);
        assertEq(140, st.getRightRailScrollOffset(), "Right rail scroll clamps to max=140");
        st.scrollRightRailBy(-999);
        assertEq(0, st.getRightRailScrollOffset(), "Right rail scroll clamps to 0");
        // Resize viewport smaller/larger clamps rightRailScrollOffset dynamically
        st.scrollRightRailBy(120);
        st.updateRightRailScrollBounds(320, 260);
        assertEq(60, st.getRightRailScrollOffset(), "Resize larger clamps right rail scroll offset down to new max=60");
        st.updateRightRailScrollBounds(200, 300);
        assertEq(0, st.getRightRailScrollOffset(), "When content fits viewport, right rail scroll resets to 0");

        st.setDrawerOpen(true);
        st.setDrawerOpen(false);
        st.appendUserMessage("@鸡哥 放首歌");
        assertTrue(st.shouldShowFloatingMiniPill() && st.isBusy(), "Mini pill shows while busy and closed");
        st.applyFinalCardAt("鸡你太美 Baby！欢迎点歌。", "ikun", "🐔 鸡哥", "Helium · 低", "",
                List.of(new HarnessHudState.TraceItem("sub:a", "ok", 5, true)),
                List.of(), 800L, 10_000L);
        assertEq(1, st.getUnreadCount(), "unreadCount increments while closed");
        st.resetOnDisconnect();
        assertTrue(!st.isConnected() && !st.isDrawerOpen() && st.getFeed().isEmpty()
                && !st.isPendingDeleteSession("s2", 1_000L), "Disconnect resets transient state cleanly");
    }

    private static void testLegacyV11Compatibility() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.setAutoFallback(false);

        // Legacy 5-arg HELLO_ACK (missing all v1.2 fields: autoFallbackFlag is null -> preserves false)
        st.applyHelloAck("default", "✦ 流徽助手", "自动 · 低", "玩家",
                List.of(new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认")));
        assertTrue(st.isConnected(), "Legacy HELLO_ACK connects");
        assertTrue(!st.isAutoFallback(), "Legacy HELLO_ACK with null autoFallback preserves prior preference");

        // Legacy AvailableModelItem 4-arg & 6-arg constructors default v1.2 fields safely
        HarnessHudState.AvailableModelItem m4 = new HarnessHudState.AvailableModelItem("m1", "M1", "d", "medium");
        assertEq("Other", m4.providerGroup(), "Legacy 4-arg model defaults providerGroup=Other");
        assertEq("OK", m4.healthStatus(), "Legacy 4-arg model defaults healthStatus=OK");
        assertEq(0, m4.cooldownSec(), "Legacy 4-arg model defaults cooldownSec=0");
        assertEq(-1, m4.latencyMs(), "Legacy 4-arg model defaults latencyMs=-1");
        assertEq(128_000, m4.contextWindow(), "Legacy 4-arg model defaults contextWindow=128000");

        HarnessHudState.AvailableModelItem m6 = new HarnessHudState.AvailableModelItem(
                "m2", "M2", "d", "low", null, 32_000);
        assertEq("Other", m6.providerGroup(), "Legacy 6-arg model defaults providerGroup=Other");
        assertEq("OK", m6.healthStatus(), "Legacy 6-arg model defaults healthStatus=OK");
        assertEq(0, m6.supportedThinking().size(), "Null supportedThinking normalizes to empty list");

        // Legacy OverviewData 6-arg constructor
        HarnessHudState.OverviewData ov6 = new HarnessHudState.OverviewData("world", "09:00", 5, 1, "s0", "默认");
        assertEq(3, ov6.customPersonaCap(), "Legacy 6-arg overview defaults customPersonaCap=3");
        assertEq(-1.0, ov6.lastTokPerSec(), "Legacy 6-arg overview defaults lastTokPerSec=-1.0");
        assertEq(128_000, ov6.effectiveContextMaxTokens(), "Legacy 6-arg overview defaults effectiveContextMaxTokens=128000");
        assertTrue(ov6.contextEstimated(), "Legacy 6-arg overview defaults contextEstimated=true");

        // Legacy FINAL_CARD & ERROR_CARD overloads (missing v1.2 fields)
        st.applyFinalCard("你好！", "default", "✦ 流徽助手", "自动 · 低", "", List.of(), List.of(), 450L);
        HarnessHudState.FeedEntry fLegacy = st.getFeed().get(st.getFeed().size() - 1);
        assertEq("", fLegacy.actualModelId(), "Legacy FINAL_CARD defaults actualModelId empty");
        assertEq("", fLegacy.fallbackFromModel(), "Legacy FINAL_CARD defaults fallbackFromModel empty");
        assertEq(-1.0, fLegacy.tokPerSec(), "Legacy FINAL_CARD defaults tokPerSec=-1.0");

        st.applyErrorCard("429", "请求过快", 200L);
        HarnessHudState.FeedEntry eLegacy = st.getFeed().get(st.getFeed().size() - 1);
        assertTrue(eLegacy.isError(), "Legacy ERROR_CARD marks isError");
        assertEq("", eLegacy.failedModelId(), "Legacy ERROR_CARD defaults failedModelId empty");
        assertEq("", eLegacy.retryQuestion(), "Legacy ERROR_CARD defaults retryQuestion empty");
        assertEq(0, eLegacy.suggestedModels().size(), "Legacy ERROR_CARD defaults suggestedModels empty");

        // Legacy FeedEntry 8-arg constructor
        HarnessHudState.FeedEntry fe8 = new HarnessHudState.FeedEntry(
                false, false, "✦ 流徽助手", "hi", "", List.of(), List.of(), 100L);
        assertEq("default", fe8.personaId(), "Legacy FeedEntry 8-arg defaults personaId=default");
        assertEq("", fe8.actualModelId(), "Legacy FeedEntry 8-arg defaults actualModelId empty");
        assertEq(0, fe8.suggestedModels().size(), "Legacy FeedEntry 8-arg defaults suggestedModels empty");

        // normalizeProviderGroup / normalizeHealthStatus edge cases
        assertEq("Auto", HarnessHudState.normalizeProviderGroup("自动"), "自动 normalizes to Auto");
        assertEq("Gemini", HarnessHudState.normalizeProviderGroup("google"), "google normalizes to Gemini");
        assertEq("Cloudflare", HarnessHudState.normalizeProviderGroup("CF"), "CF normalizes to Cloudflare");
        assertEq("MilionSeek", HarnessHudState.normalizeProviderGroup("millionseek"), "millionseek normalizes to MilionSeek");
        assertEq("Pirten", HarnessHudState.normalizeProviderGroup("PIRTEN"), "PIRTEN normalizes to Pirten");
        assertEq("Other", HarnessHudState.normalizeProviderGroup(null), "null providerGroup normalizes to Other");
        assertEq("Other", HarnessHudState.normalizeProviderGroup("unknown_vendor"), "unknown providerGroup normalizes to Other");
        assertEq("OK", HarnessHudState.normalizeHealthStatus("weird"), "unknown healthStatus normalizes to OK");
        assertEq("UNCONFIGURED", HarnessHudState.normalizeHealthStatus("unconfigured"), "unconfigured healthStatus normalized");
        assertEq("COOLDOWN", HarnessHudState.normalizeHealthStatus("cooldown"), "cooldown healthStatus normalized");
        assertEq("ERROR", HarnessHudState.normalizeHealthStatus("error"), "error healthStatus normalized");
    }

    private static void testFortyEightModelGroupingAndScrollClamp() {
        List<HarnessHudState.AvailableModelItem> models48 = new ArrayList<>(48);
        String[] rawGroups = {"Other", "Pirten", "MilionSeek", "Cloudflare", "Gemini", "Auto"};
        for (int i = 0; i < 48; i++) {
            String g = rawGroups[i % rawGroups.length];
            String health = (i % 7 == 0) ? "COOLDOWN" : (i % 11 == 0 ? "ERROR" : (i % 13 == 0 ? "UNCONFIGURED" : "OK"));
            models48.add(new HarnessHudState.AvailableModelItem(
                    "model-" + i,
                    "Model " + i,
                    "Desc " + i,
                    i % 3 == 0 ? "xhigh" : "medium",
                    List.of("low", "medium", "high"),
                    128_000,
                    g,
                    health,
                    "COOLDOWN".equals(health) ? 45 : -5, // negative cooldown must clamp to 0
                    "OK".equals(health) ? (100 + i * 10) : -1
            ));
        }

        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.applyHelloAckRich("default", "✦ 流徽助手", "Auto · 低", "玩家",
                "model-47", "low", "high", "xhigh", List.of("low", "medium", "high"), Boolean.TRUE,
                List.of(new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认")),
                List.of(), List.of(), models48, HarnessHudState.OverviewData.EMPTY);
        assertEq(48, st.getAvailableModels().size(), "All 48 models retained in HarnessHudState");

        // Verify negative cooldownSec clamped to 0 on every model
        for (HarnessHudState.AvailableModelItem m : st.getAvailableModels()) {
            assertTrue(m.cooldownSec() >= 0, "cooldownSec must never be negative for " + m.id());
        }

        // Mirror HudPopoversRenderer canonical grouping & ordering
        Map<String, List<HarnessHudState.AvailableModelItem>> grouped = new LinkedHashMap<>();
        for (String g : HarnessHudState.PROVIDER_GROUP_ORDER) {
            grouped.put(g, new ArrayList<>());
        }
        for (HarnessHudState.AvailableModelItem m : st.getAvailableModels()) {
            grouped.computeIfAbsent(m.providerGroup(), k -> new ArrayList<>()).add(m);
        }
        List<String> actualOrder = new ArrayList<>(grouped.keySet());
        assertEq(HarnessHudState.PROVIDER_GROUP_ORDER, actualOrder, "Grouped keys follow exact PROVIDER_GROUP_ORDER");
        int totalRows = 0; // 6 headers + 48 model rows = 54
        int totalModels = 0;
        for (Map.Entry<String, List<HarnessHudState.AvailableModelItem>> e : grouped.entrySet()) {
            assertEq(8, e.getValue().size(), "Group " + e.getKey() + " should contain 8 models");
            totalRows += 1 + e.getValue().size();
            totalModels += e.getValue().size();
        }
        assertEq(48, totalModels, "Total grouped models equals 48");
        assertEq(54, totalRows, "Total rows (6 headers + 48 models) equals 54");

        // Verify scroll clamping across multiple screen heights (resize simulation)
        int[] heights = {160, 240, 270, 360, 540};
        for (int sh : heights) {
            int maxAllowedH = Math.max(100, sh - 48);
            int maxVisibleRows = Math.max(3, (maxAllowedH - 28 - 18) / 20);
            int visibleRows = Math.min(totalRows, maxVisibleRows);
            int maxScroll = Math.max(0, totalRows - visibleRows);
            int clampedOverflow = Math.max(0, Math.min(maxScroll, 999));
            int clampedUnderflow = Math.max(0, Math.min(maxScroll, -50));
            assertEq(maxScroll, clampedOverflow, "Model list scroll clamps upper bound @ sh=" + sh);
            assertEq(0, clampedUnderflow, "Model list scroll clamps lower bound @ sh=" + sh);
            assertTrue(visibleRows >= 3 && visibleRows <= totalRows, "visibleRows stays valid @ sh=" + sh);
        }
    }

    private static void testPreferencesStore() throws Exception {
        Path tmpDir = Files.createTempDirectory("liuhui_hud_prefs_test_");
        Path file = tmpDir.resolve("liuhui_ai_hud.properties");
        try {
            // Missing file returns defaults
            HudPreferencesStore.Preferences def = HudPreferencesStore.load(file);
            assertEq(1.00f, def.chatFontScale(), "Missing file defaults font scale to 1.00");
            assertTrue(def.soundEnabled() && def.autoFallback() && def.rightRailOpen() && !def.fullscreenMode(),
                    "Missing file defaults match contract");

            // Round-trip save + load with clamping
            HudPreferencesStore.Preferences custom = new HudPreferencesStore.Preferences(1.50f, true, false, false, false);
            assertTrue(HudPreferencesStore.save(file, custom), "save() succeeds atomically");
            HudPreferencesStore.Preferences loaded = HudPreferencesStore.load(file);
            assertEq(1.50f, loaded.chatFontScale(), "Round-trip font scale");
            assertTrue(loaded.fullscreenMode() && !loaded.rightRailOpen() && !loaded.soundEnabled() && !loaded.autoFallback(),
                    "Round-trip booleans");

            // applyTo / snapshotFrom round-trip
            HarnessHudState st = HarnessHudState.get();
            HudPreferencesStore.applyTo(loaded, st);
            HudPreferencesStore.Preferences snap = HudPreferencesStore.snapshotFrom(st);
            assertEq(loaded, snap, "applyTo -> snapshotFrom round-trips identically");

            // Alternate boolean tokens (1/yes/0/no) & extreme numeric clamp
            Files.writeString(file, "chatFontScale=0.1\nfullscreenMode=yes\nrightRailOpen=0\nsoundEnabled=1\nautoFallback=no\n");
            HudPreferencesStore.Preferences alt = HudPreferencesStore.load(file);
            assertEq(0.75f, alt.chatFontScale(), "File value 0.1 clamps low to 0.75");
            assertTrue(alt.fullscreenMode() && !alt.rightRailOpen() && alt.soundEnabled() && !alt.autoFallback(),
                    "Alternate yes/0/1/no booleans parse accurately");

            // Corrupt file falls back gracefully without throwing
            Files.writeString(file, "chatFontScale=not_a_number\nfullscreenMode=maybe\n");
            HudPreferencesStore.Preferences fallback = HudPreferencesStore.load(file);
            assertEq(1.00f, fallback.chatFontScale(), "Corrupt font scale falls back to 1.00");
            assertTrue(!fallback.fullscreenMode(), "Corrupt boolean falls back to default");

            // Bounds clamping including NaN / Infinity
            HudPreferencesStore.Preferences clampedLow = new HudPreferencesStore.Preferences(0.10f, false, true, true, true);
            HudPreferencesStore.Preferences clampedHigh = new HudPreferencesStore.Preferences(9.90f, false, true, true, true);
            HudPreferencesStore.Preferences clampedNaN = new HudPreferencesStore.Preferences(Float.NaN, false, true, true, true);
            HudPreferencesStore.Preferences clampedInf = new HudPreferencesStore.Preferences(Float.POSITIVE_INFINITY, false, true, true, true);
            assertEq(0.75f, clampedLow.chatFontScale(), "Font scale clamps low to 0.75");
            assertEq(1.75f, clampedHigh.chatFontScale(), "Font scale clamps high to 1.75");
            assertEq(1.00f, clampedNaN.chatFontScale(), "NaN font scale defaults to 1.00");
            assertEq(1.00f, clampedInf.chatFontScale(), "Infinity font scale defaults to 1.00");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(tmpDir);
        }
    }

    private static void testLayoutMetricsAndZOrder() {
        // Composer grows cleanly from 1 to 4 lines on spacious screens
        HudLayoutMetrics l1 = HudLayoutMetrics.compute(960, 540, true, true, 1.0f, 1.0f, 1, false);
        HudLayoutMetrics l4 = HudLayoutMetrics.compute(960, 540, true, true, 1.0f, 1.0f, 4, false);
        assertTrue(l4.composerRect().h() > l1.composerRect().h(), "4-line composer must be taller than 1-line");
        assertTrue(l4.feedViewportRect().h() >= HudLayoutMetrics.MIN_FEED_VIEWPORT_H, "Feed preserves min height");

        // Popover clamping keeps popovers strictly inside screen bounds even on 285x160
        int[][] popSizes = {{216, 98}, {268, 280}, {320, 260}, {160, 120}, {400, 400}};
        int[][] popScreens = {{285, 160}, {427, 240}, {426, 240}, {640, 360}, {480, 270}, {960, 540}};
        int[][] popOrigins = {{-50, -50}, {0, 0}, {500, 500}, {1000, -100}, {-100, 1000}};
        for (int[] sc : popScreens) {
            int sw = sc[0], sh = sc[1];
            for (int[] ps : popSizes) {
                for (int[] org : popOrigins) {
                    HudLayoutMetrics.Rect clamped = HudLayoutMetrics.clampPopover(org[0], org[1], ps[0], ps[1], sw, sh);
                    assertTrue(clamped.x() >= 0 && clamped.y() >= 0
                                    && clamped.right() <= sw && clamped.bottom() <= sh
                                    && clamped.w() > 0 && clamped.h() > 0,
                            "Clamped popover out of bounds @ " + sw + "x" + sh + " size=" + ps[0] + "x" + ps[1]);
                }
            }
        }

        // Strict Z-order click isolation: clicking outside open popover dismisses it WITHOUT clicking baseHitBoxes!
        AtomicInteger baseClicks = new AtomicInteger(0);
        AtomicInteger popClicks = new AtomicInteger(0);
        AtomicInteger dismissals = new AtomicInteger(0);
        List<HudLayoutMetrics.HitBox> base = List.of(new HudLayoutMetrics.HitBox(0, 0, 200, 200, baseClicks::incrementAndGet));
        List<HudLayoutMetrics.HitBox> pop = List.of(new HudLayoutMetrics.HitBox(100, 100, 50, 50, popClicks::incrementAndGet));
        HudLayoutMetrics.Rect popBounds = new HudLayoutMetrics.Rect(90, 90, 100, 100);

        var outHit = HudLayoutMetrics.dispatchClick(120, 120, true, popBounds, pop, base, dismissals::incrementAndGet);
        assertEq(HudLayoutMetrics.ClickOutcome.POPOVER_HIT, outHit, "Popover hit intercepts click");
        assertEq(1, popClicks.get(), "Popover callback ran once");
        assertEq(0, baseClicks.get(), "Base callback MUST NOT run");

        var outConsume = HudLayoutMetrics.dispatchClick(95, 95, true, popBounds, pop, base, dismissals::incrementAndGet);
        assertEq(HudLayoutMetrics.ClickOutcome.POPOVER_CONSUMED, outConsume, "Click inside popover frame is consumed");
        assertEq(0, dismissals.get(), "Consumed click must not dismiss");
        assertEq(0, baseClicks.get(), "Consumed click must not reach base");

        var outDismiss = HudLayoutMetrics.dispatchClick(10, 10, true, popBounds, pop, base, dismissals::incrementAndGet);
        assertEq(HudLayoutMetrics.ClickOutcome.POPOVER_DISMISSED, outDismiss, "Outside click dismisses popover");
        assertEq(1, dismissals.get(), "Dismiss callback ran once");
        assertEq(0, baseClicks.get(), "Outside dismiss click MUST NOT bleed through to baseHitBoxes!");

        var outBase = HudLayoutMetrics.dispatchClick(10, 10, false, HudLayoutMetrics.Rect.EMPTY, pop, base, dismissals::incrementAndGet);
        assertEq(HudLayoutMetrics.ClickOutcome.BASE_HIT, outBase, "With no popover, baseHitBoxes receives click");
        assertEq(1, baseClicks.get(), "Base callback ran once");
    }

    private static void testResponsiveMatrixExhaustive() {
        // Covers 854x480 (427x240, 285x160), 1280x720 (640x360, 426x240), 1920x1080 (960x540, 640x360, 480x270)
        int[][] matrix = {
                {427, 240}, // 854x480 @ guiScale 2
                {285, 160}, // 854x480 @ guiScale 3
                {640, 360}, // 1280x720 @ guiScale 2 / 1920x1080 @ guiScale 3
                {426, 240}, // 1280x720 @ guiScale 3
                {960, 540}, // 1920x1080 @ guiScale 2
                {480, 270}, // 1920x1080 @ guiScale 4
        };
        float[] fontScales = {0.75f, 1.0f, 1.25f, 1.5f, 1.75f};
        int[] composerLines = {1, 2, 3, 4};

        for (int[] res : matrix) {
            int sw = res[0], sh = res[1];
            for (boolean full : new boolean[]{false, true}) {
                for (boolean rightOpen : new boolean[]{false, true}) {
                    for (float fs : fontScales) {
                        for (int lines : composerLines) {
                            HudLayoutMetrics m = HudLayoutMetrics.compute(sw, sh, full, rightOpen, 1.0f, fs, lines, false);
                            String ctx = sw + "x" + sh + " full=" + full + " rr=" + rightOpen + " fs=" + fs + " lines=" + lines;
                            assertTrue(!m.leftRailRect().overlaps(m.centerRect())
                                            && !m.rightRailRect().overlaps(m.centerRect()),
                                    "Rails must not overlap center @ " + ctx);
                            assertTrue(!m.topBarRect().overlaps(m.feedViewportRect())
                                            && !m.feedViewportRect().overlaps(m.composerRect())
                                            && !m.topBarRect().overlaps(m.composerRect()),
                                    "topBar/feed/composer must not overlap vertically @ " + ctx);
                            assertTrue(m.topBarRect().y() >= 0
                                            && m.topBarRect().bottom() <= m.feedViewportRect().y()
                                            && m.feedViewportRect().bottom() <= m.composerRect().y()
                                            && m.composerRect().bottom() <= sh,
                                    "Vertical order & bounds strictly inside [0, screenH] @ " + ctx);
                            assertTrue(m.feedViewportRect().h() >= HudLayoutMetrics.MIN_FEED_VIEWPORT_H,
                                    "feedViewportRect.h >= " + HudLayoutMetrics.MIN_FEED_VIEWPORT_H + " @ " + ctx + " (got " + m.feedViewportRect().h() + ")");
                        }
                    }
                }
            }
        }
        // Also check busy=true on tiny 285x160 preserves MIN_FEED_VIEWPORT_H
        HudLayoutMetrics tinyBusy = HudLayoutMetrics.compute(285, 160, false, false, 1.0f, 1.75f, 4, true);
        assertTrue(tinyBusy.feedViewportRect().h() >= HudLayoutMetrics.MIN_FEED_VIEWPORT_H,
                "tiny 285x160 busy=true preserves MIN_FEED_VIEWPORT_H (got " + tinyBusy.feedViewportRect().h() + ")");
    }

    private static void testH01BusyClosureAndCancelled() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.applyHelloAckRich(
                2, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium", "high"), Boolean.TRUE,
                List.of(new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认")),
                List.of(),
                List.of(new HarnessHudState.SessionItem("s1", "会话1", "default", 1, 1000L, true)),
                List.of(),
                List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium")),
                true,
                new HarnessHudState.OverviewData("w", "12:00", 1, 0, "s1", "会话1")
        );

        // Start request #10 via STAGE
        st.appendUserMessage("查一下在线人数");
        assertTrue(st.isBusy(), "Optimistic user ask sets busy");
        st.applyStage(10L, "s1", "执行工具中...", 0.4f, 500L);
        assertEq(10L, st.getActiveRequestId(), "STAGE tracks activeRequestId=10");
        assertEq("s1", st.getBusySessionId(), "STAGE tracks busySessionId=s1");

        // Click NEW_CHAT while busy -> clears busy immediately and marks req 10 closed
        st.onLocalNewChatStarted();
        assertTrue(!st.isBusy(), "NEW_CHAT while busy clears busy immediately");
        assertEq(0L, st.getActiveRequestId(), "NEW_CHAT resets activeRequestId");
        assertTrue(st.getStatusNotice(System.currentTimeMillis()).toLowerCase(java.util.Locale.ROOT).contains("cancelled"), "NEW_CHAT sets subtle cancel notice");

        // Late stale STAGE for cancelled req #10 MUST be ignored!
        st.applyStage(10L, "s1", "迟到的旧阶段", 0.7f, 1200L);
        assertTrue(!st.isBusy(), "Stale STAGE for cancelled request #10 must NOT re-enter busy");

        // Late CANCELLED ERROR_CARD for req #10 does NOT add red error card to feed
        int feedBefore = st.getFeed().size();
        st.applyErrorCard(10L, "s1", "CANCELLED", true, false, "已取消旧请求", 1300L, "", "", List.of());
        assertTrue(!st.isBusy(), "CANCELLED keeps busy=false");
        assertEq(feedBefore, st.getFeed().size(), "CANCELLED does NOT append red error card");

        // Start new request #12, verify stale STAGE #11 ignored
        st.applyStage(12L, "s1", "新请求运行中", 0.5f, 300L);
        assertTrue(st.isBusy() && st.getActiveRequestId() == 12L, "Request #12 is active");
        st.applyStage(11L, "s1", "旧请求#11", 0.9f, 999L);
        assertEq(12L, st.getActiveRequestId(), "Older STAGE #11 ignored while #12 is active");
        assertEq("新请求运行中", st.getStageText(), "Stage text unchanged by stale STAGE #11");

        // Start optimistic request on s2, verify late CANCELLED for #10 on s1 does NOT clear s2 busy
        st.onLocalNewChatStarted();
        st.appendUserMessage("新会话的问题", "s2");
        assertTrue(st.isBusy(), "s2 optimistic request sets busy");
        st.applyErrorCard(10L, "s1", "CANCELLED", true, false, "迟到取消s1", 1500L, "", "", List.of());
        assertTrue(st.isBusy(), "Late CANCELLED for s1 must NOT clobber brand-new optimistic request on s2");

        // /ai chat command failure (requestId == 0 or matching activeRequestId) clears busy cleanly
        st.applyStage(20L, "s2", "/ai 执行中", 0.3f, 200L);
        st.applyErrorCard(20L, "s2", "429", false, false, "上游限流", 800L, "gemini-4-helium", "重试问题", List.of());
        assertTrue(!st.isBusy(), "/ai ERROR_CARD clears busy cleanly");
        assertTrue(st.getFeedForSession("s2").stream().anyMatch(HarnessHudState.FeedEntry::isError),
                "Non-cancelled ERROR_CARD is recorded in session s2");

        // HELLO_ACK with activeRequestId==0 on SAME session must NOT clobber optimistic request
        st.appendUserMessage("乐观请求", "s2");
        st.applyHelloAckRich(
                2, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium", "high"), Boolean.TRUE,
                List.of(new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认")),
                List.of(),
                List.of(new HarnessHudState.SessionItem("s2", "会话2", "default", 1, 2000L, true)),
                List.of(),
                List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium")),
                true,
                new HarnessHudState.OverviewData("w", "12:01", 1, 0, "s2", "会话2")
        );
        assertTrue(st.isBusy(), "Periodic HELLO_ACK with activeRequestId==0 must NOT clobber same-session optimistic request");

        // Deleting busy session clears busy cleanly
        st.onLocalDeleteSessionSent("s2");
        assertTrue(!st.isBusy(), "onLocalDeleteSessionSent clears busy for matching busySessionId");
    }

    private static void testH02PerSessionFeedBucketsAndIsolation() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var pIkun = new HarnessHudState.PersonaItem("ikun", "鸡哥", "🐔", "两年半");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));

        // Connect to Session A
        st.applyHelloAckRich(
                2, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium", "high"), Boolean.TRUE,
                List.of(pDefault, pIkun), List.of(),
                List.of(
                        new HarnessHudState.SessionItem("sessA", "会话A", "default", 2, 2000L, true),
                        new HarnessHudState.SessionItem("sessB", "会话B", "ikun", 2, 1000L, false)
                ),
                List.of(new HarnessHudState.SessionMessageItem("user", "A的问题", 100L)),
                models, true,
                new HarnessHudState.OverviewData("w", "12:00", 1, 0, "sessA", "会话A")
        );
        assertEq("sessA", st.getActiveSessionId(), "Active session is sessA");
        assertEq(1, st.getFeed().size(), "sessA hydrated with 1 message");
        assertEq("A的问题", st.getFeed().get(0).text(), "sessA shows A's message");

        // Switch to Session B with activeSessionMessages history hydration
        st.applyHelloAckRich(
                2, 360, 0L,
                "ikun", "🐔 鸡哥", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium", "high"), Boolean.TRUE,
                List.of(pDefault, pIkun), List.of(),
                List.of(
                        new HarnessHudState.SessionItem("sessA", "会话A", "default", 2, 2000L, false),
                        new HarnessHudState.SessionItem("sessB", "会话B", "ikun", 2, 3000L, true)
                ),
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "B的历史提问", 200L),
                        new HarnessHudState.SessionMessageItem("assistant", "B的历史回复", 210L)
                ),
                models, true,
                new HarnessHudState.OverviewData("w", "12:01", 1, 0, "sessB", "会话B")
        );
        assertEq("sessB", st.getActiveSessionId(), "Active session switched to sessB");
        assertEq(2, st.getFeed().size(), "sessB hydrated from activeSessionMessages");
        assertEq("B的历史提问", st.getFeed().get(0).text(), "sessB does NOT leak sessA cards");
        assertEq("B的历史回复", st.getFeed().get(1).text(), "sessB restores assistant message");
        assertEq("ikun", st.getActivePersonaId(), "Active persona is ikun in sessB");

        // Late FINAL_CARD for Session A arrives while viewing Session B!
        st.applyFinalCardAt(
                55L, "sessA", "迟到的A回复", "default", "✦ 流徽助手", "OtherModel · 高", "",
                List.of(), List.of(), 900L, 5000L, 40.0, 1200, 128_000, false,
                "other-model", ""
        );
        assertEq(2, st.getFeed().size(), "Late FINAL_CARD for sessA must NOT appear in sessB feed");
        assertEq("ikun", st.getActivePersonaId(), "Late FINAL_CARD for sessA must NOT overwrite sessB activePersonaId");
        assertEq("🐔 鸡哥", st.getActivePersonaBadge(), "Late FINAL_CARD for sessA must NOT overwrite sessB activePersonaBadge");
        assertEq(2, st.getFeedForSession("sessA").size(), "Late FINAL_CARD IS stored inside sessA bucket");
        assertEq("迟到的A回复", st.getFeedForSession("sessA").get(1).text(), "sessA bucket holds its late reply");

        // NEW_CHAT -> Session C with empty activeSessionMessages shows BLANK feed
        st.applyHelloAckRich(
                2, 360, 0L,
                "ikun", "🐔 鸡哥", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium", "high"), Boolean.TRUE,
                List.of(pDefault, pIkun), List.of(),
                List.of(
                        new HarnessHudState.SessionItem("sessB", "会话B", "ikun", 2, 3000L, false),
                        new HarnessHudState.SessionItem("sessC", "新聊天", "ikun", 0, 4000L, true)
                ),
                List.of(),
                models, true,
                new HarnessHudState.OverviewData("w", "12:02", 1, 0, "sessC", "新聊天")
        );
        assertEq(0, st.getFeed().size(), "NEW_CHAT sessC with empty history shows blank feed");
        // Deleted sessA is no longer in sessions -> its bucket must be pruned!
        assertEq(0, st.getFeedForSession("sessA").size(), "Deleted sessA bucket pruned cleanly");
        assertEq(2, st.getFeedForSession("sessB").size(), "Surviving sessB bucket preserved");
    }

    private static void testH03CodepointQuestionLimitAndSurrogates() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.clearStatusNotice();

        // 359 Chinese chars + 10 four-byte emojis (each emoji is 2 UTF-16 chars, 1 code point!)
        String base359 = "流".repeat(359);
        st.setInputDraft(base359);
        assertEq(359, HarnessHudState.codePointLength(st.getInputDraft()), "359 CJK chars = 359 codepoints");
        assertEq("", st.getStatusNotice(System.currentTimeMillis()), "No truncation warning below cap");

        String emojis = "🐔🚀🔥🎉✨💎🌟🎮🏰⚡";
        st.appendInput(emojis);
        String after = st.getInputDraft();
        assertEq(360, HarnessHudState.codePointLength(after), "Exact 360 Unicode codepoints allowed");
        assertEq(361, after.length(), "359 CJK + 1 4-byte emoji = 361 UTF-16 chars without splitting!");
        assertTrue(after.endsWith("🐔"), "Last codepoint is complete 🐔 emoji (no broken high surrogate)");
        assertTrue(!st.getStatusNotice(System.currentTimeMillis()).isEmpty(), "Truncation sets visible notice");

        // Verify zero unpaired surrogates anywhere in string
        for (int i = 0; i < after.length(); i++) {
            char c = after.charAt(i);
            if (Character.isHighSurrogate(c)) {
                assertTrue(i + 1 < after.length() && Character.isLowSurrogate(after.charAt(i + 1)),
                        "No dangling high surrogate at index " + i);
                i++;
            } else {
                assertTrue(!Character.isLowSurrogate(c), "No dangling low surrogate at index " + i);
            }
        }

        // All-emoji paste of 400 emojis clamps cleanly to 360 codepoints (720 UTF-16 units)
        st.clearInput();
        st.clearStatusNotice();
        st.setInputDraft("🐔".repeat(400));
        assertEq(360, HarnessHudState.codePointLength(st.getInputDraft()), "400 emojis clamped to 360 codepoints");
        assertEq(720, st.getInputDraft().length(), "360 4-byte emojis = 720 UTF-16 chars intact");
        assertTrue(st.getStatusNotice(System.currentTimeMillis()).contains("360"), "Notice mentions 360 limit");

        // Server maxQuestionLength override clamped to [60, 1000]
        st.applyHelloAckRich(
                2, 200, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), Boolean.TRUE,
                List.of(), List.of(), List.of(), List.of(), List.of(), true, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(200, st.getMaxQuestionCodepoints(), "HELLO_ACK maxQuestionLength respected");
        assertEq(200, HarnessHudState.codePointLength(st.getInputDraft()), "Existing draft clamped safely on lower server limit");
        st.applyHelloAckRich(
                2, 10, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), Boolean.TRUE,
                List.of(), List.of(), List.of(), List.of(), List.of(), true, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(60, st.getMaxQuestionCodepoints(), "maxQuestionLength clamps lower bound to 60");
        st.applyHelloAckRich(
                2, 5000, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), Boolean.TRUE,
                List.of(), List.of(), List.of(), List.of(), List.of(), true, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(1000, st.getMaxQuestionCodepoints(), "maxQuestionLength clamps upper bound to 1000");
    }

    private static void testP205PopoverKeyboardIsolation() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.setInputDraft("背后草稿");

        HarnessHudState.PopoverMode[] nonCreatePopovers = {
                HarnessHudState.PopoverMode.MODEL_LIST,
                HarnessHudState.PopoverMode.PRESET_PICKER,
                HarnessHudState.PopoverMode.THINKING_SLIDER,
                HarnessHudState.PopoverMode.PLUS_MENU
        };
        for (HarnessHudState.PopoverMode mode : nonCreatePopovers) {
            st.setPopoverMode(mode);
            assertEq(HarnessHudState.KeyDispatchResult.CONSUMED_BY_POPOVER,
                    st.routeNonCreateBotKey(false), "Non-ESC key (e.g. Enter) consumed by " + mode);
            assertTrue(!st.appendInputIfNoPopover("X"), "charTyped blocked when " + mode + " is open");
            assertEq("背后草稿", st.getInputDraft(), "Composer draft untouched while " + mode + " is open");
            assertEq(HarnessHudState.KeyDispatchResult.POPOVER_CLOSED_BY_ESC,
                    st.routeNonCreateBotKey(true), "ESC closes " + mode);
            assertEq(HarnessHudState.PopoverMode.NONE, st.getPopoverMode(), "Mode resets to NONE on ESC from " + mode);
        }

        // CREATE_BOT also blocks composer char leakage
        st.setPopoverMode(HarnessHudState.PopoverMode.CREATE_BOT);
        assertTrue(!st.appendInputIfNoPopover("Y"), "charTyped blocked from composer while CREATE_BOT is open");
        assertEq("背后草稿", st.getInputDraft(), "Composer draft untouched while CREATE_BOT is open");

        // When NONE, keys & chars forward normally to composer
        st.setPopoverMode(HarnessHudState.PopoverMode.NONE);
        assertEq(HarnessHudState.KeyDispatchResult.FORWARD_TO_COMPOSER,
                st.routeNonCreateBotKey(false), "Keys forward when no popover is open");
        assertTrue(st.appendInputIfNoPopover("!"), "charTyped appends when no popover is open");
        assertEq("背后草稿!", st.getInputDraft(), "Draft updated cleanly after popover closes");
    }

    private static void testP206AtomicErrorCardSwitchAndRetry() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.applyErrorCard(
                77L, "sess-orig", "429", false, true,
                "当前模型繁忙", 900L, "gemini-4-helium", "帮我查\"领地\"\n不要修改",
                List.of(new HarnessHudState.SuggestedModelItem("cf-llama-3.3", "Llama 3.3", "Cloudflare", 380))
        );
        HarnessHudState.FeedEntry err = st.getFeedForSession("sess-orig").get(0);
        assertEq("sess-orig", err.sessionId(), "Error card stores original sessionId");
        assertTrue(err.readOnly(), "Error card stores original readOnly=true");

        HarnessHudState.AskRequest req = HarnessHudState.buildAskRequestForRetry(err, "cf-llama-3.3", "sess-other");
        assertEq("ASK", req.op(), "Atomic retry uses op=ASK");
        assertEq("cf-llama-3.3", req.overrideModelId(), "Atomic retry carries overrideModelId");
        assertEq("sess-orig", req.targetSessionId(), "Atomic retry preserves original card sessionId over active session");
        assertTrue(req.readOnly(), "Atomic retry preserves original readOnly bit");
        String json = req.toJson();
        assertTrue(json.contains("\"op\":\"ASK\""), "JSON contains op=ASK");
        assertTrue(json.contains("\"readOnly\":true"), "JSON contains readOnly=true");
        assertTrue(json.contains("\"overrideModelId\":\"cf-llama-3.3\""), "JSON contains overrideModelId");
        assertTrue(json.contains("\"targetSessionId\":\"sess-orig\""), "JSON contains targetSessionId");
        assertTrue(json.contains("\\\"领地\\\"") && json.contains("\\n"), "JSON properly escapes quotes and newlines");
    }

    private static void testP207UnifiedFeedLayoutZeroClipping() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        int feedTop = 38;
        int viewportH = 220;
        int feedBottom = feedTop + viewportH;

        List<Integer> heights = new ArrayList<>(40);
        for (int i = 0; i < 40; i++) {
            heights.add(28 + (i % 4) * 14); // 40 non-empty variable-height cards
        }
        var probe = HudLayoutMetrics.computeFeedLayout(heights, feedBottom, 0);
        st.updateScrollBounds(probe.totalContentHeight(), viewportH);
        assertTrue(st.getMaxScrollOffset() > 0, "40 cards exceed 220px viewport");
        st.setScrollOffset(999999);
        assertEq(st.getMaxScrollOffset(), st.getScrollOffset(), "setScrollOffset clamps to maxScrollOffset");

        var scrolled = HudLayoutMetrics.computeFeedLayout(heights, feedBottom, st.getScrollOffset());
        assertEq(feedTop + HudLayoutMetrics.FEED_TOP_PAD, scrolled.cardTops()[0],
                "Card #0 top matches feedTop + FEED_TOP_PAD with 0px discrepancy");
        assertTrue(scrolled.cardTops()[0] >= feedTop, "Card #0 top >= feedViewportRect.y (zero top clipping)");

        // Bottom position at scrollOffset=0 matches feedBottom - FEED_BOTTOM_PAD
        var atBottom = HudLayoutMetrics.computeFeedLayout(heights, feedBottom, 0);
        assertEq(feedBottom - HudLayoutMetrics.FEED_BOTTOM_PAD, atBottom.cardBottoms()[39],
                "Newest card bottom matches feedBottom - FEED_BOTTOM_PAD exactly");

        // Strict clamping when maxScrollOffset == 0
        st.updateScrollBounds(100, 300);
        assertEq(0, st.getMaxScrollOffset(), "Short feed has maxScrollOffset=0");
        st.setScrollOffset(50);
        assertEq(0, st.getScrollOffset(), "setScrollOffset clamps to 0 when maxScrollOffset == 0");
    }

    private static void testP208AuthoritativeEmptyAvailableModels() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // Populate initial non-empty models
        st.applyHelloAckRich(
                2, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), Boolean.TRUE,
                List.of(), List.of(), List.of(), List.of(),
                List.of(new HarnessHudState.AvailableModelItem("gemini-4-helium", "Helium", "d", "medium")),
                true, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(1, st.getAvailableModels().size(), "Initial model loaded");
        assertTrue(st.isAvailableModelsAuthoritative(), "Marked authoritative");
        assertTrue(!st.shouldUseLegacyModelFallback(), "No legacy fallback when authoritative non-empty");

        // Authoritative EMPTY array [] MUST clear stale models and NEVER trigger fake OK fallback!
        st.applyHelloAckRich(
                2, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), Boolean.TRUE,
                List.of(), List.of(), List.of(), List.of(),
                List.of(), true, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(0, st.getAvailableModels().size(), "Authoritative empty availableModels clears stale models");
        assertTrue(st.isAvailableModelsAuthoritative(), "Remains authoritative after empty array");
        assertTrue(!st.shouldUseLegacyModelFallback(), "MUST NOT fabricate legacy OK fallback for authoritative []");

        // Legacy v1.1 with missing availableModels field uses legacy compat fallback
        st.resetOnDisconnect();
        st.applyHelloAckRich(
                1, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), null,
                List.of(), List.of(), List.of(), null,
                List.of(), false, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(0, st.getAvailableModels().size(), "Legacy missing availableModels leaves list empty");
        assertTrue(!st.isAvailableModelsAuthoritative(), "Missing field is NOT authoritative");
        assertTrue(st.shouldUseLegacyModelFallback(), "v1.1 + omitted field enables legacy compat fallback");
    }

    private static void testP209ProtocolMinorCapabilityNegotiation() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        assertEq(1, st.getServerProtocolMinor(), "Defaults to protocolMinor=1 before handshake");
        assertTrue(!st.supportsV12(), "supportsV12() is false before handshake");

        st.applyHelloAckRich(
                1, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), null,
                List.of(), List.of(), List.of(), null,
                List.of(), false, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(1, st.getServerProtocolMinor(), "v1.1 server reports protocolMinor=1");
        assertTrue(!st.supportsV12(), "supportsV12() is false on v1.1 server");

        st.applyHelloAckRich(
                2, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), Boolean.TRUE,
                List.of(), List.of(), List.of(), List.of(),
                List.of(), true, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(2, st.getServerProtocolMinor(), "v1.2 server reports protocolMinor=2");
        assertTrue(st.supportsV12(), "supportsV12() is true on v1.2 server");
        assertTrue(!st.supportsV13(), "supportsV13() is false on v1.2 server");

        st.applyHelloAckRich(
                3, 360, 0L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家",
                "auto", "low", "medium", "medium", List.of("low", "medium"), Boolean.TRUE,
                List.of(), List.of(), List.of(), List.of(),
                List.of(), true, HarnessHudState.OverviewData.EMPTY
        );
        assertEq(3, st.getServerProtocolMinor(), "v1.3 server reports protocolMinor=3");
        assertTrue(st.supportsV12() && st.supportsV13() && !st.supportsV14(), "supportsV12/13 true & supportsV14 false on v1.3 server");

        assertEq("5.7.5", HarnessHudState.MOD_VERSION, "MOD_VERSION must match V5.7.5 (5.7.5)");
    }

    private static void testHA_LazySessionPromotion() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));

        // Path 1: Brand-new player (activeSessionId == ""), STAGE arrives with real sessionId S1
        assertEq("", st.getActiveSessionId(), "H-A: fresh player starts with empty activeSessionId");
        st.appendUserMessage("第一次提问", "");
        assertEq(1, st.getFeedForSession(HarnessHudState.DEFAULT_SESSION_BUCKET).size(),
                "H-A: optimistic Q1 lands in _default bucket");
        st.applyStage(1L, "S1", "正在思考...", 0.4f, 200L);
        assertEq("S1", st.getActiveSessionId(), "H-A: STAGE promotes activeSessionId to S1");
        assertEq("S1", st.getBusySessionId(), "H-A: STAGE sets busySessionId to S1");
        assertEq(0, st.getFeedForSession(HarnessHudState.DEFAULT_SESSION_BUCKET).size(),
                "H-A: _default bucket drained on promotion");
        assertEq(1, st.getFeed().size(), "H-A: Q1 immediately visible in promoted view S1");
        assertEq("第一次提问", st.getFeed().get(0).text(), "H-A: Q1 text preserved");
        assertEq("S1", st.getFeed().get(0).sessionId(), "H-A: Q1 retagged with real sessionId S1");

        st.applyFinalCardAt(1L, "S1", "第一次提问", "第一次回答", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 500L, 1000L, 35.0, 120, 128_000, false, "gemini-4-helium", "");
        assertEq(2, st.getFeed().size(), "H-A: Q1 and A1 both visible without duplicate Q1");
        assertTrue(st.getFeed().get(0).isUser() && "第一次提问".equals(st.getFeed().get(0).text()), "H-A: index 0 is Q1");
        assertTrue(!st.getFeed().get(1).isUser() && "第一次回答".equals(st.getFeed().get(1).text()), "H-A: index 1 is A1");

        // Path 2: Direct FINAL_CARD promotion without STAGE + Q2 + reopen hydration preserves order
        st.resetOnDisconnect();
        st.appendUserMessage("Q1", "");
        st.applyFinalCardAt(2L, "S2", "Q1", "A1", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 300L, 2000L, 40.0, 100, 128_000, false, "gemini-4-helium", "");
        assertEq("S2", st.getActiveSessionId(), "H-A: FINAL_CARD promotes activeSessionId to S2");
        assertEq(2, st.getFeed().size(), "H-A: direct FINAL_CARD shows [Q1, A1]");
        st.appendUserMessage("Q2", "");
        st.applyFinalCardAt(3L, "S2", "Q2", "A2", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 300L, 3000L, 40.0, 150, 128_000, false, "gemini-4-helium", "");
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(),
                List.of(new HarnessHudState.SessionItem("S2", "会话2", "default", 4, 3000L, true)),
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "Q1", 10L),
                        new HarnessHudState.SessionMessageItem("assistant", "A1", 20L),
                        new HarnessHudState.SessionMessageItem("user", "Q2", 30L),
                        new HarnessHudState.SessionMessageItem("assistant", "A2", 40L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "S2", "会话2"));
        assertEq(4, st.getFeed().size(), "H-A: reopen preserves 4 turns with zero duplicates");
        assertEq("Q1", st.getFeed().get(0).text(), "H-A: order[0]=Q1");
        assertEq("A1", st.getFeed().get(1).text(), "H-A: order[1]=A1");
        assertEq("Q2", st.getFeed().get(2).text(), "H-A: order[2]=Q2");
        assertEq("A2", st.getFeed().get(3).text(), "H-A: order[3]=A2");

        // Path 3: HELLO_ACK promotes _default [Q1] and reconciles [Q1, A1] without duplicating Q1
        st.resetOnDisconnect();
        st.appendUserMessage("首问", "");
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(),
                List.of(new HarnessHudState.SessionItem("S3", "会话3", "default", 2, 4000L, true)),
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "首问", 10L),
                        new HarnessHudState.SessionMessageItem("assistant", "首答", 20L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "S3", "会话3"));
        assertEq("S3", st.getActiveSessionId(), "H-A: HELLO_ACK promotes activeSessionId to S3");
        assertEq(2, st.getFeed().size(), "H-A: HELLO_ACK reconciles [首问, 首答] without duplicate");
        assertEq("首问", st.getFeed().get(0).text(), "H-A: reconciled[0]=首问");
        assertEq("首答", st.getFeed().get(1).text(), "H-A: reconciled[1]=首答");

        // Path 4: Reply-only bucket gets missing question prepended from authoritative history
        st.resetOnDisconnect();
        st.applyFinalCardAt(4L, "S4", "", "只有回答", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 200L, 4000L, 30.0, 50, 128_000, false, "gemini-4-helium", "");
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(),
                List.of(new HarnessHudState.SessionItem("S4", "会话4", "default", 2, 4000L, true)),
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "缺失的提问", 10L),
                        new HarnessHudState.SessionMessageItem("assistant", "只有回答", 20L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "S4", "会话4"));
        assertEq(2, st.getFeed().size(), "H-A: reply-only bucket prepends missing question");
        assertEq("缺失的提问", st.getFeed().get(0).text(), "H-A: prepended question at index 0");
        assertEq("只有回答", st.getFeed().get(1).text(), "H-A: reply stays at index 1");
    }

    private static void testHB_OrdinaryAskVsLockedRetry() {
        HarnessHudState.AskRequest ordinary = HarnessHudState.buildOrdinaryAskRequest("@奶龙 现在几点", false);
        assertEq("ASK", ordinary.op(), "H-B: ordinary op is ASK");
        assertEq("", ordinary.targetSessionId(), "H-B: ordinary ASK MUST send empty targetSessionId");
        assertEq("", ordinary.overrideModelId(), "H-B: ordinary ASK sends empty overrideModelId");
        assertTrue(!ordinary.readOnly(), "H-B: ordinary ASK preserves readOnly=false");
        assertTrue(ordinary.toJson().contains("\"targetSessionId\":\"\""), "H-B: JSON encodes empty targetSessionId");

        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.applyErrorCard(15L, "sess-card", "429", false, false, true, "限流", 600L,
                "gemini-4-helium", "重试这个问题",
                List.of(new HarnessHudState.SuggestedModelItem("cf-llama-3.3", "Llama 3.3", "Cloudflare", 320)));
        HarnessHudState.FeedEntry card = st.getFeedForSession("sess-card").get(0);
        HarnessHudState.AskRequest retry = HarnessHudState.buildAskRequestForRetry(card, "cf-llama-3.3", "sess-view");
        assertEq("sess-card", retry.targetSessionId(), "H-B: retry locks targetSessionId to card.sessionId");
        assertEq("cf-llama-3.3", retry.overrideModelId(), "H-B: retry carries overrideModelId");
        assertTrue(retry.readOnly(), "H-B: retry preserves card.readOnly");
    }

    private static void testHC_SessionGenerationClearAndChatCommandQuestion() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));
        var sessions = List.of(
                new HarnessHudState.SessionItem("A", "会话A", "default", 2, 2000L, true),
                new HarnessHudState.SessionItem("B", "会话B", "default", 1, 1000L, false)
        );
        // Hydrate B first, then A with generation=1
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions,
                List.of(new HarnessHudState.SessionMessageItem("user", "B的历史", 50L)),
                models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "B", "会话B"));
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions,
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "旧问题", 100L),
                        new HarnessHudState.SessionMessageItem("assistant", "旧回答", 110L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:01", 1, 0, "A", "会话A"));
        st.setInputDraft("还没发送的草稿");
        assertEq(2, st.getFeed().size(), "H-C: A starts with 2 turns");
        assertEq(1L, st.getSessionGeneration("A"), "H-C: A recorded generation=1");

        // /ai clear bumps A generation from 1 -> 2 and returns empty activeSessionMessages
        st.applyHelloAckRich(2, 360, 0L, "", true, 2L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:02", 1, 0, "A", "会话A"));
        assertEq(0, st.getFeed().size(), "H-C: generation bump 1->2 clears local bucket A");
        assertEq(2L, st.getSessionGeneration("A"), "H-C: A generation updated to 2");
        assertEq(1, st.getFeedForSession("B").size(), "H-C: unrelated session B preserved");
        assertEq("还没发送的草稿", st.getInputDraft(), "H-C: composer draft preserved");

        // Stale generation=1 must NOT downgrade stored generation=2
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:02", 1, 0, "A", "会话A"));
        assertEq(2L, st.getSessionGeneration("A"), "H-C: stale generation=1 ignored");

        // /ai chat observer receives FINAL_CARD with question and NO prior optimistic user bubble
        st.applyFinalCardAt(30L, "A", "服里现在几点", "中午十二点", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 400L, 5000L, 42.0, 120, 128_000, false, "gemini-4-helium", "");
        assertEq(2, st.getFeed().size(), "H-C: /ai FINAL_CARD prepends question before reply");
        assertTrue(st.getFeed().get(0).isUser() && "服里现在几点".equals(st.getFeed().get(0).text()), "H-C: prepended user Q");
        assertTrue(!st.getFeed().get(1).isUser() && "中午十二点".equals(st.getFeed().get(1).text()), "H-C: assistant A");

        // Repeating the exact same /ai question on the next turn MUST still prepend the second question
        st.applyFinalCardAt(31L, "A", "服里现在几点", "还是十二点", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 400L, 6000L, 42.0, 140, 128_000, false, "gemini-4-helium", "");
        assertEq(4, st.getFeed().size(), "H-C: repeated /ai question still prepends on new turn");
        assertTrue(st.getFeed().get(2).isUser() && "服里现在几点".equals(st.getFeed().get(2).text()), "H-C: turn 2 Q");
        assertTrue(!st.getFeed().get(3).isUser() && "还是十二点".equals(st.getFeed().get(3).text()), "H-C: turn 2 A");

        // Optimistic composer question matching FINAL_CARD.question must NOT duplicate
        st.appendUserMessage("HUD提问", "A");
        st.applyFinalCardAt(32L, "A", "HUD提问", "HUD回答", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 400L, 7000L, 42.0, 160, 128_000, false, "gemini-4-helium", "");
        assertEq(6, st.getFeed().size(), "H-C: matching optimistic bubble prevents duplicate question");
    }

    private static void testHD_IndependentActiveRequestSessionId() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));
        var sessions = List.of(
                new HarnessHudState.SessionItem("A", "会话A", "default", 1, 2000L, false),
                new HarnessHudState.SessionItem("B", "会话B", "default", 1, 3000L, true)
        );
        // Session A is busy (req=7, activeRequestSessionId="A") while player is VIEWING session B!
        st.applyHelloAckRich(2, 360, 7L, "A", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions,
                List.of(new HarnessHudState.SessionMessageItem("user", "B的内容", 10L)),
                models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "B", "会话B"));
        assertEq("B", st.getActiveSessionId(), "H-D: viewing session B");
        assertTrue(st.isBusy(), "H-D: busy=true for request #7");
        assertEq(7L, st.getActiveRequestId(), "H-D: activeRequestId=7");
        assertEq("A", st.getBusySessionId(), "H-D: busySessionId stays A (never overwritten with viewed B)");

        // Deleting side session B MUST NOT cancel busy session A!
        st.onLocalDeleteSessionSent("B");
        assertTrue(st.isBusy(), "H-D: deleting B must NOT cancel A's busy state");
        assertEq(7L, st.getActiveRequestId(), "H-D: activeRequestId=7 intact after deleting B");
        assertEq("A", st.getBusySessionId(), "H-D: busySessionId=A intact after deleting B");

        // Explicit blank activeRequestSessionId="" must NOT overwrite existing busySessionId with overview.activeSessionId
        st.applyHelloAckRich(2, 360, 7L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "B", "会话B"));
        assertEq("A", st.getBusySessionId(), "H-D: explicit blank field does not overwrite busySessionId with B");

        // Later FINAL_CARD for A completes cleanly
        st.applyFinalCardAt(7L, "A", "", "A的回复", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 700L, 4000L, 38.0, 200, 128_000, false, "gemini-4-helium", "");
        assertTrue(!st.isBusy(), "H-D: FINAL_CARD for A clears busy");
        assertEq(1, st.getFeedForSession("A").size(), "H-D: reply stored in A bucket");
        assertEq("A的回复", st.getFeedForSession("A").get(0).text(), "H-D: A bucket holds reply");

        // Deleting busy session A itself DOES cancel request #8!
        st.applyStage(8L, "A", "执行中", 0.5f, 300L);
        st.onLocalDeleteSessionSent("A");
        assertTrue(!st.isBusy(), "H-D: deleting busy session A cancels request #8");
        assertEq(0L, st.getActiveRequestId(), "H-D: activeRequestId reset to 0");
        st.applyStage(8L, "A", "迟到stage", 0.9f, 999L);
        assertTrue(!st.isBusy(), "H-D: stale stage for cancelled #8 ignored");
    }

    private static void testHE_ControlErrorIsolation() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.applyStage(9L, "A", "正在执行工具...", 0.45f, 500L);
        int feedBefore = st.getFeedForSession("A").size();

        // Explicit controlError=true, requestId=0 must NOT terminate activeRequestId=9
        st.applyErrorCard(0L, "", "INVALID_NAME", false, true, false,
                "创建 Bot 失败：名称过长", 0L, "", "", List.of());
        assertTrue(st.isBusy(), "H-E: controlError keeps busy=true");
        assertEq(9L, st.getActiveRequestId(), "H-E: controlError keeps activeRequestId=9");
        assertEq("A", st.getBusySessionId(), "H-E: controlError keeps busySessionId=A");
        assertTrue(st.getStatusNotice(System.currentTimeMillis()).contains("名称过长"),
                "H-E: controlError surfaces as status notice");
        assertEq(feedBefore, st.getFeedForSession("A").size(),
                "H-E: controlError does NOT pollute feed with red error card");

        // Legacy requestId==0 with controlError=false while activeRequestId=9 (not optimistic) is also isolated
        st.applyErrorCard(0L, "", "SESSION_BUSY", false, false, false,
                "切换会话失败", 0L, "", "", List.of());
        assertTrue(st.isBusy() && st.getActiveRequestId() == 9L,
                "H-E: non-optimistic requestId=0 error never kills active non-zero request #9");
    }

    private static void testHF_ThinkingSliderTailSendAndFinalCardSync() {
        HarnessHudState.ThinkingSliderSync sync = new HarnessHudState.ThinkingSliderSync();
        List<String> sent = new ArrayList<>();
        java.util.function.BiPredicate<String, String> recorder = (m, t) -> {
            sent.add(m + ":" + t);
            return true;
        };

        // Rapid drag: low (t=100, sent), medium (t=150, held), high (t=200, held), release at t=220
        assertTrue(sync.onDragChanged("auto", "low", 100L, recorder), "H-F: initial change sent immediately");
        assertTrue(!sync.onDragChanged("auto", "medium", 150L, recorder), "H-F: rapid medium throttled");
        assertTrue(!sync.onDragChanged("auto", "high", 200L, recorder), "H-F: rapid high throttled");
        assertTrue(sync.isDirty(), "H-F: dirty after throttled drag");
        assertTrue(!sync.onDragReleased(220L, recorder), "H-F: release within throttle defers tail-send");
        assertTrue(sync.isReleasePending(), "H-F: releasePending set");
        assertTrue(!sync.tickPendingTailSend(419L, recorder), "H-F: tail-send waits until 320ms elapsed");
        assertTrue(sync.tickPendingTailSend(420L, recorder), "H-F: tail-send fires at 320ms");
        assertEq(List.of("auto:low", "auto:high"), sent, "H-F: final settled tier sent, intermediate medium skipped");
        assertTrue(!sync.isDirty(), "H-F: clean after tail-send");

        // Release after throttle window sends immediately on release
        sync.onDragChanged("auto", "xhigh", 500L, recorder);
        assertTrue(sync.onDragReleased(800L, recorder), "H-F: release past throttle sends immediately");
        assertEq("auto:xhigh", sent.get(2), "H-F: xhigh sent on release");

        // FINAL_CARD syncs selectedModel & selectedThinking + model metadata
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "high",
                List.of("low", "medium"), Boolean.TRUE,
                List.of(new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认")),
                List.of(),
                List.of(new HarnessHudState.SessionItem("S1", "会话1", "default", 1, 1000L, true)),
                List.of(),
                List.of(
                        new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium", List.of("low", "medium"), 128_000, "Auto", "OK", 0, -1),
                        new HarnessHudState.AvailableModelItem("cf-llama-3.3", "Llama 3.3", "d", "high", List.of("low", "medium", "high"), 64_000, "Cloudflare", "OK", 0, 320)
                ), true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "S1", "会话1"));
        st.applyFinalCardAt(40L, "S1", "q", "ok", "default", "✦ 流徽助手", "Llama 3.3 · 高",
                "cf-llama-3.3", "high", "", List.of(), List.of(), 450L, 2000L, 50.0, 200, 64_000, false, "cf-llama-3.3", "");
        assertEq("cf-llama-3.3", st.getSelectedModel(), "H-F: FINAL_CARD syncs selectedModel");
        assertEq("high", st.getSelectedThinking(), "H-F: FINAL_CARD syncs selectedThinking");
        assertEq(List.of("low", "medium", "high"), st.getActiveSupportedThinking(), "H-F: metadata synced for cf-llama-3.3");
    }

    private static void testHG_PresetPickerScrollAndLeftRailNewChat() {
        // Tiny 285x160 viewport with 10 personas -> single col, 2 visible rows, maxScroll=8, row 9 reachable!
        HudLayoutMetrics.PresetPickerLayout tinyTop = HudLayoutMetrics.computePresetPickerLayout(285, 160, 0, 285, 10, 0);
        assertEq(1, tinyTop.cols(), "H-G: 285x160 uses 1 column");
        assertEq(10, tinyTop.totalRows(), "H-G: 10 personas = 10 rows");
        assertEq(2, tinyTop.visibleRows(), "H-G: 285x160 shows 2 rows at a time");
        assertEq(8, tinyTop.maxScroll(), "H-G: maxScroll=8 reaches rows 8 & 9");
        assertEq(0, tinyTop.clampedScroll(), "H-G: scroll 0 stays 0");

        HudLayoutMetrics.PresetPickerLayout tinyEnd = HudLayoutMetrics.computePresetPickerLayout(285, 160, 0, 285, 10, 99);
        assertEq(8, tinyEnd.clampedScroll(), "H-G: scroll clamps to maxScroll=8");
        int lastVisibleIdx = (tinyEnd.clampedScroll() + tinyEnd.visibleRows()) * tinyEnd.cols() - 1;
        assertEq(9, lastVisibleIdx, "H-G: 10th persona (index 9) reachable at max scroll on 285x160");

        // Larger viewport 640x360 with 10 personas uses 2 cols = 5 rows
        HudLayoutMetrics.PresetPickerLayout wide = HudLayoutMetrics.computePresetPickerLayout(640, 360, 148, 492, 10, 0);
        assertEq(2, wide.cols(), "H-G: 640x360 uses 2 columns");
        assertEq(5, wide.totalRows(), "H-G: 10 personas / 2 cols = 5 rows");

        // Left-rail "+ 新聊天" triggers NEW_CHAT for active persona
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "ikun", "🐔 鸡哥", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(), List.of(), List.of(), List.of(),
                List.of(), true, HarnessHudState.OverviewData.EMPTY);
        List<String> newChatPersona = new ArrayList<>();
        assertTrue(HarnessHudState.triggerNewChat(st, pid -> { newChatPersona.add(pid); return true; }),
                "H-G: left-rail +新聊天 invokes NEW_CHAT sender");
        assertEq(List.of("ikun"), newChatPersona, "H-G: NEW_CHAT uses activePersonaId");
    }

    private static void testHH_NoOptimisticGreetingInOldBucket() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认", "你好我是默认");
        var pIkun = new HarnessHudState.PersonaItem("ikun", "鸡哥", "🐔", "两年半", "鸡你太美欢迎你");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));

        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault, pIkun), List.of(),
                List.of(new HarnessHudState.SessionItem("A", "会话A", "default", 1, 1000L, true)),
                List.of(new HarnessHudState.SessionMessageItem("user", "A的原话", 10L)),
                models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "A", "会话A"));

        // Switch persona optimistically -> MUST NOT inject greeting into old bucket A!
        st.optimisticSwitchPersona(pIkun);
        assertEq(1, st.getFeedForSession("A").size(), "H-H: old session A bucket stays untouched (no greeting injected)");
        assertEq("A的原话", st.getFeedForSession("A").get(0).text(), "H-H: A only has its original message");
        assertEq("default", st.getActivePersonaId(), "H-H: activePersonaId waits for HELLO_ACK confirmation");

        // Now HELLO_ACK confirms brand-new empty session B for ikun -> welcome greeting lands in B!
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L,
                "ikun", "🐔 鸡哥", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault, pIkun), List.of(),
                List.of(
                        new HarnessHudState.SessionItem("A", "会话A", "default", 1, 1000L, false),
                        new HarnessHudState.SessionItem("B", "会话B", "ikun", 0, 2000L, true)
                ),
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:01", 1, 0, "B", "会话B"));
        assertEq(1, st.getFeedForSession("A").size(), "H-H: old session A still untouched after ACK");
        assertEq(1, st.getFeedForSession("B").size(), "H-H: confirmed empty session B receives welcome greeting");
        assertEq("鸡你太美欢迎你", st.getFeedForSession("B").get(0).text(), "H-H: B holds ikun greeting");
    }

    private static void testR3H1_OptimisticAskRejectionUnlocksBusy() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));
        var sessions = List.of(new HarnessHudState.SessionItem("A", "会话A", "default", 1, 1000L, true));
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "A", "会话A"), true);

        // Optimistic ASK rejected with requestId=0, controlError=false, code="COOLDOWN" -> unlocks cleanly
        st.appendUserMessage("连发提问1", "");
        assertTrue(st.isBusy(), "R3-H1: optimistic ASK sets busy=true");
        st.applyErrorCard(0L, "A", "COOLDOWN", false, false, false,
                "提问太快，请稍后再试", 0L, "", "连发提问1", List.of());
        assertTrue(!st.isBusy(), "R3-H1: COOLDOWN rejection (req=0, controlError=false) unlocks busy");
        assertEq(0L, st.getActiveRequestId(), "R3-H1: activeRequestId stays 0");
        assertTrue(st.getFeedForSession("A").stream().anyMatch(e -> e.isError() && "连发提问1".equals(e.retryQuestion())),
                "R3-H1: retryable error card kept in session A");

        // Mismatched sessionId on optimistic rejection (req=0, controlError=false) MUST STILL unlock busy
        st.appendUserMessage("失效会话重试", "deleted-sid");
        assertTrue(st.isBusy(), "R3-H1: retry sets busy=true");
        st.applyErrorCard(0L, "A", "INVALID_SESSION", false, false, false,
                "目标会话已失效", 0L, "", "失效会话重试", List.of());
        assertTrue(!st.isBusy(), "R3-H1: mismatched sessionId rejection still unlocks optimistic busy");

        // controlError=true during optimistic ASK stays isolated and keeps busy=true
        st.appendUserMessage("提问2", "");
        st.applyErrorCard(0L, "", "CREATE_BOT_FAIL", false, true, false,
                "创建 Bot 失败", 0L, "", "", List.of());
        assertTrue(st.isBusy(), "R3-H1: controlError=true does NOT clear optimistic busy");

        // controlError=true, requestId=0 during live activeRequestId=9 keeps busy=true & activeRequestId=9
        st.applyStage(9L, "A", "思考中...", 0.4f, 300L);
        st.applyErrorCard(0L, "", "SWITCH_SESSION_FAIL", false, true, false,
                "切换会话失败", 0L, "", "", List.of());
        assertTrue(st.isBusy(), "R3-H1: controlError=true keeps busy=true during req #9");
        assertEq(9L, st.getActiveRequestId(), "R3-H1: controlError=true keeps activeRequestId=9");
        assertEq("A", st.getBusySessionId(), "R3-H1: controlError=true keeps busySessionId=A");
    }

    private static void testR3H2_ZeroToOneGenerationClear() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));
        var sessions = List.of(
                new HarnessHudState.SessionItem("A", "会话A", "default", 0, 1000L, true),
                new HarnessHudState.SessionItem("B", "会话B", "default", 1, 900L, false)
        );
        // Hydrate B first with 1 turn
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(new HarnessHudState.SessionMessageItem("user", "B的记录", 50L)),
                models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "B", "会话B"), true);

        // Fresh session A with explicit activeSessionGeneration=0
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:01", 1, 0, "A", "会话A"), true);
        assertEq(0L, st.getSessionGeneration("A"), "R3-H2: explicit gen=0 recorded");

        // Turn 1 happens on A
        st.appendUserMessage("第一问", "");
        st.applyFinalCardAt(1L, "A", "第一问", "第一答", "default", "✦ 流徽助手", "自动 · 低",
                "", "", "", List.of(), List.of(), 300L, 1000L, 40.0, 80, 128_000, false, "gemini-4-helium", "");
        st.setInputDraft("未发草稿");
        assertEq(2, st.getFeed().size(), "R3-H2: A has 2 entries before first /ai clear");

        // VERY FIRST /ai clear bumps generation 0 -> 1 with activeSessionMessages=[]
        st.applyHelloAckRich(2, 360, 0L, "", true, 1L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:02", 1, 0, "A", "会话A"), true);
        assertEq(0, st.getFeed().size(), "R3-H2: generation 0->1 clears bucket A on VERY FIRST /ai clear");
        assertEq(1L, st.getSessionGeneration("A"), "R3-H2: generation updated to 1");
        assertEq(1, st.getFeedForSession("B").size(), "R3-H2: session B preserved");
        assertEq("未发草稿", st.getInputDraft(), "R3-H2: composer draft preserved");

        // Stale gen=0 must not downgrade gen=1
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:02", 1, 0, "A", "会话A"), true);
        assertEq(1L, st.getSessionGeneration("A"), "R3-H2: stale gen=0 ignored");
    }

    private static void testR3H3_DeleteLastSessionClearsActiveAndFeed() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));
        var onlyS = List.of(new HarnessHudState.SessionItem("S", "唯一会话", "default", 2, 1000L, true));

        st.applyHelloAckRich(2, 360, 0L, "", true, 1L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), onlyS, true,
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "仅存的问题", 10L),
                        new HarnessHudState.SessionMessageItem("assistant", "仅存的回答", 20L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "S", "唯一会话"), true);
        assertEq("S", st.getActiveSessionId(), "R3-H3: starts on sole session S");
        assertEq(2, st.getFeed().size(), "R3-H3: S has 2 entries");
        assertEq(1L, st.getSessionGeneration("S"), "R3-H3: S generation recorded");

        // Delete S while an optimistic request is pending -> authoritative empty sessions=[] & activeSessionId=""
        st.appendUserMessage("马上被删", "");
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), List.of(), true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:01", 1, 0, "", ""), true);
        assertEq("", st.getActiveSessionId(), "R3-H3: activeSessionId cleared to empty");
        assertEq(0, st.getSessions().size(), "R3-H3: sessions list empty");
        assertEq(0, st.getFeedForSession("S").size(), "R3-H3: deleted session S bucket pruned");
        assertEq(0L, st.getSessionGeneration("S"), "R3-H3: deleted session S generation pruned");
        assertEq(0, st.getFeed().size(), "R3-H3: visible feed empty after deleting last session");
        assertTrue(!st.isBusy(), "R3-H3: busy unlocked when last session deleted");
    }

    private static void testR3H5_OrdinaryAskCrossSessionNoGhostBubble() {
        HarnessHudState st = HarnessHudState.get();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium"));
        var sessions = List.of(
                new HarnessHudState.SessionItem("A", "会话A", "default", 2, 1000L, true),
                new HarnessHudState.SessionItem("B", "会话B", "ikun", 2, 900L, false)
        );

        // Path 1: HELLO_ACK switches A -> B before FINAL_CARD
        st.resetOnDisconnect();
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "A旧问", 10L),
                        new HarnessHudState.SessionMessageItem("assistant", "A旧答", 20L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "A", "会话A"), true);
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "B旧问", 30L),
                        new HarnessHudState.SessionMessageItem("assistant", "B旧答", 40L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "B", "会话B"), true);
        // Switch view back to A
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "A", "会话A"), true);

        // Send ordinary @persona ASK (targetSessionId="") from A
        st.appendUserMessage("@鸡哥 你好", "");
        assertEq(3, st.getFeedForSession("A").size(), "R3-H5: optimistic bubble briefly in A");

        // Server's immediate HELLO_ACK routes active request #15 to B
        st.applyHelloAckRich(2, 360, 15L, "B", true, 0L, true,
                "ikun", "🐔 鸡哥", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(
                        new HarnessHudState.SessionMessageItem("user", "B旧问", 30L),
                        new HarnessHudState.SessionMessageItem("assistant", "B旧答", 40L)
                ), models, true, new HarnessHudState.OverviewData("w", "12:01", 1, 0, "B", "会话B"), true);
        assertEq(2, st.getFeedForSession("A").size(), "R3-H5: ghost bubble removed from A on HELLO_ACK switch");
        assertEq(3, st.getFeedForSession("B").size(), "R3-H5: pending bubble migrated to B");

        st.applyFinalCardAt(15L, "B", "@鸡哥 你好", "鸡你太美", "ikun", "🐔 鸡哥", "自动 · 低",
                "", "", "", List.of(), List.of(), 400L, 2000L, 45.0, 120, 128_000, false, "gemini-4-helium", "");
        assertEq(2, st.getFeedForSession("A").size(), "R3-H5: A still has ZERO ghost entry after FINAL_CARD");
        assertEq(4, st.getFeedForSession("B").size(), "R3-H5: B has old 2 + exactly 1 new Q+A pair");
        assertEq("@鸡哥 你好", st.getFeedForSession("B").get(2).text(), "R3-H5: B[2] is Q");
        assertEq("鸡你太美", st.getFeedForSession("B").get(3).text(), "R3-H5: B[3] is A");

        // Path 2: Direct FINAL_CARD without prior HELLO_ACK/STAGE still removes ghost from A
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "medium",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:02", 1, 0, "A", "会话A"), true);
        st.appendUserMessage("@鸡哥 第二问", "");
        st.applyFinalCardAt(16L, "B", "@鸡哥 第二问", "第二答", "ikun", "🐔 鸡哥", "自动 · 低",
                "", "", "", List.of(), List.of(), 400L, 3000L, 45.0, 140, 128_000, false, "gemini-4-helium", "");
        assertTrue(!st.isBusy(), "R3-H5: direct cross-session FINAL_CARD unlocks busy");
        assertEq(2, st.getFeedForSession("A").size(), "R3-H5: A has ZERO ghost entry after direct FINAL_CARD");
        assertEq(6, st.getFeedForSession("B").size(), "R3-H5: B has exactly 1 new Q+A pair (no dup)");

        // Path 3: STAGE switches A -> B then FINAL_CARD
        st.appendUserMessage("@鸡哥 第三问", "");
        st.applyStage(17L, "B", "鸡哥思考中", 0.5f, 200L);
        assertEq(2, st.getFeedForSession("A").size(), "R3-H5: ghost removed from A on STAGE switch");
        st.applyFinalCardAt(17L, "B", "@鸡哥 第三问", "第三答", "ikun", "🐔 鸡哥", "自动 · 低",
                "", "", "", List.of(), List.of(), 400L, 4000L, 45.0, 160, 128_000, false, "gemini-4-helium", "");
        assertEq(2, st.getFeedForSession("A").size(), "R3-H5: A still clean after STAGE+FINAL_CARD");
        assertEq(8, st.getFeedForSession("B").size(), "R3-H5: B has exactly 1 new Q+A pair after STAGE+FINAL_CARD");
    }

    private static void testR3P203_FinalCardDoesNotOverwriteNewerPref() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        var pDefault = new HarnessHudState.PersonaItem("default", "流徽助手", "✦", "默认");
        var models = List.of(
                new HarnessHudState.AvailableModelItem("auto", "自动", "d", "medium", List.of("low", "medium"), 128_000, "Auto", "OK", 0, -1),
                new HarnessHudState.AvailableModelItem("cf-llama-3.3", "Llama 3.3", "d", "high", List.of("low", "medium", "high"), 64_000, "Cloudflare", "OK", 0, 320)
        );
        var sessions = List.of(new HarnessHudState.SessionItem("S1", "会话1", "default", 1, 1000L, true));
        st.applyHelloAckRich(2, 360, 0L, "", true, 0L, true,
                "default", "✦ 流徽助手", "自动 · 低", "玩家", "auto", "low", "medium", "high",
                List.of("low", "medium"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:00", 1, 0, "S1", "会话1"), true);

        // Start request #50 with auto/low
        st.appendUserMessage("旧请求", "");
        st.applyStage(50L, "S1", "运行中", 0.5f, 200L);

        // Newer HELLO_ACK moves player preference forward to cf-llama-3.3/high while #50 is still running
        st.applyHelloAckRich(2, 360, 50L, "S1", true, 0L, true,
                "default", "✦ 流徽助手", "Llama 3.3 · 高", "玩家", "cf-llama-3.3", "high", "high", "high",
                List.of("low", "medium", "high"), Boolean.TRUE, List.of(pDefault), List.of(), sessions, true,
                List.of(), models, true, new HarnessHudState.OverviewData("w", "12:01", 1, 0, "S1", "会话1"), true);

        // Old request #50 FINAL_CARD carries auto/low -> MUST NOT overwrite cf-llama-3.3/high!
        st.applyFinalCardAt(50L, "S1", "旧请求", "旧答复", "default", "✦ 流徽助手", "自动 · 低",
                "auto", "low", "", List.of(), List.of(), 500L, 2000L, 40.0, 120, 128_000, false, "gemini-4-helium", "");
        assertEq("cf-llama-3.3", st.getSelectedModel(), "R3-P2-03: old FINAL_CARD must NOT overwrite newer selectedModel");
        assertEq("high", st.getSelectedThinking(), "R3-P2-03: old FINAL_CARD must NOT overwrite newer selectedThinking");
        assertEq("Llama 3.3 · 高", st.getModelBadge(), "R3-P2-03: old FINAL_CARD must NOT overwrite newer modelBadge");
    }

    private static void testP202_UnifiedPillRowWrapWidth() {
        // Narrow viewport contentW = 120: render width is contentW - 24 = 96 (NOT old cardInnerW = 100)
        int maxW120 = HudFeedAndComposerRenderer.computePillRowMaxWidth(120);
        assertEq(96, maxW120, "P2-02: contentW=120 pillRowMaxW matches render width 96");
        // Two pills summing to 98px (46 + 5 + 47) must wrap to 2 rows identically in measure & render
        assertTrue(HudFeedAndComposerRenderer.shouldWrapPill(true, 46 + HudFeedAndComposerRenderer.PILL_ROW_GAP, 47, maxW120),
                "P2-02: 46+5+47=98px wraps on contentW=120 (maxW=96)");
        assertEq(2, HudFeedAndComposerRenderer.countPillRows(new int[]{46, 47}, maxW120),
                "P2-02: measure counts 2 rows for [46, 47] on contentW=120");
        // Exact boundary 46 + 5 + 45 = 96 stays on 1 row
        assertTrue(!HudFeedAndComposerRenderer.shouldWrapPill(true, 46 + HudFeedAndComposerRenderer.PILL_ROW_GAP, 45, maxW120),
                "P2-02: 46+5+45=96px fits on 1 row on contentW=120 (maxW=96)");
        assertEq(1, HudFeedAndComposerRenderer.countPillRows(new int[]{46, 45}, maxW120),
                "P2-02: measure counts 1 row for [46, 45] on contentW=120");
        // contentW = 125 -> 101px; contentW = 130 -> 106px (no false extra row for 50+5+50=105)
        assertEq(101, HudFeedAndComposerRenderer.computePillRowMaxWidth(125), "P2-02: contentW=125 -> 101");
        int maxW130 = HudFeedAndComposerRenderer.computePillRowMaxWidth(130);
        assertEq(106, maxW130, "P2-02: contentW=130 -> 106");
        assertEq(1, HudFeedAndComposerRenderer.countPillRows(new int[]{50, 50}, maxW130),
                "P2-02: 50+5+50=105px stays on 1 row on contentW=130 (maxW=106)");
        // Floor clamp for extreme narrow width
        assertEq(48, HudFeedAndComposerRenderer.computePillRowMaxWidth(40), "P2-02: pillRowMaxW floors at 48");
        // Single oversized pill clamped to pillRowMaxW still yields 1 row
        assertEq(1, HudFeedAndComposerRenderer.countPillRows(new int[]{140}, maxW120),
                "P2-02: oversized single pill clamps cleanly to 1 row");
    }

    private static void testP204_CreateBotCodepointInputClamp() {
        assertEq(16, HarnessHudState.CREATE_BOT_NAME_MAX_CP, "P2-04: name cap is 16 codepoints");
        assertEq(400, HarnessHudState.CREATE_BOT_STYLE_MAX_CP, "P2-04: style cap is 400 codepoints (aligned with server)");

        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.resetCreateBotForm();
        st.clearStatusNotice();

        // Name field: 15 CJK + paste 3 four-byte emojis -> clamps to 16 codepoints (15 CJK + first emoji)
        st.setCreateBotFocusField(0);
        st.appendCreateBotInput("流".repeat(15));
        assertEq(15, HarnessHudState.codePointLength(st.getCreateBotName()), "P2-04: 15 CJK chars accepted in name");
        assertEq("", st.getStatusNotice(System.currentTimeMillis()), "P2-04: no notice below name cap");
        st.appendCreateBotInput("🐔🚀🔥");
        String nameAfter = st.getCreateBotName();
        assertEq(16, HarnessHudState.codePointLength(nameAfter), "P2-04: name clamped to 16 codepoints");
        assertEq(17, nameAfter.length(), "P2-04: 15 CJK + 1 emoji = 17 UTF-16 chars (no split surrogate)");
        assertTrue(nameAfter.endsWith("🐔"), "P2-04: name ends with full 🐔 emoji");
        assertTrue(st.getStatusNotice(System.currentTimeMillis()).contains("16"), "P2-04: name clamp sets status notice mentioning 16");
        assertNoUnpairedSurrogates(nameAfter, "P2-04 name");

        // Backspace removes full surrogate-pair emoji cleanly
        st.backspaceCreateBotInput();
        assertEq(15, HarnessHudState.codePointLength(st.getCreateBotName()), "P2-04: backspace removes full emoji codepoint from name");
        assertEq("流".repeat(15), st.getCreateBotName(), "P2-04: remaining name intact after emoji backspace");
        assertNoUnpairedSurrogates(st.getCreateBotName(), "P2-04 name after backspace");

        // Style field: 399 CJK + paste 3 four-byte emojis -> clamps to 400 codepoints (399 CJK + first emoji)
        st.clearStatusNotice();
        st.setCreateBotFocusField(1);
        st.appendCreateBotInput("风".repeat(399));
        assertEq(399, HarnessHudState.codePointLength(st.getCreateBotStyle()), "P2-04: 399 CJK chars accepted in style");
        assertEq("", st.getStatusNotice(System.currentTimeMillis()), "P2-04: no notice below style cap");
        st.appendCreateBotInput("🎨🚀✨");
        String styleAfter = st.getCreateBotStyle();
        assertEq(400, HarnessHudState.codePointLength(styleAfter), "P2-04: style clamped to 400 codepoints");
        assertEq(401, styleAfter.length(), "P2-04: 399 CJK + 1 emoji = 401 UTF-16 chars (no split surrogate)");
        assertTrue(styleAfter.endsWith("🎨"), "P2-04: style ends with full 🎨 emoji");
        assertTrue(st.getStatusNotice(System.currentTimeMillis()).contains("400"), "P2-04: style clamp sets status notice mentioning 400");
        assertNoUnpairedSurrogates(styleAfter, "P2-04 style");

        // Backspace removes full emoji from style
        st.backspaceCreateBotInput();
        assertEq(399, HarnessHudState.codePointLength(st.getCreateBotStyle()), "P2-04: backspace removes full emoji codepoint from style");
        assertNoUnpairedSurrogates(st.getCreateBotStyle(), "P2-04 style after backspace");

        // All-emoji long paste clamps cleanly at 400 codepoints (800 UTF-16 chars)
        st.resetCreateBotForm();
        st.clearStatusNotice();
        st.setCreateBotFocusField(1);
        st.appendCreateBotInput("🚀".repeat(420));
        assertEq(400, HarnessHudState.codePointLength(st.getCreateBotStyle()), "P2-04: 420 emojis clamped to 400 codepoints");
        assertEq(800, st.getCreateBotStyle().length(), "P2-04: 400 emojis = 800 UTF-16 chars intact");
        assertTrue(st.getStatusNotice(System.currentTimeMillis()).contains("400"), "P2-04: emoji paste clamp sets notice");
        assertNoUnpairedSurrogates(st.getCreateBotStyle(), "P2-04 emoji style");
    }

    private static void testV3_GlobalUiScaleMatrixAndChatWidth() {
        // Resolutions: 854x480, 1280x720, 1920x1080 × guiScale 2, 3, 4
        int[][] matrix = {
                {427, 240}, // 854x480 @ 2
                {285, 160}, // 854x480 @ 3
                {214, 120}, // 854x480 @ 4
                {640, 360}, // 1280x720 @ 2 / 1920x1080 @ 3
                {427, 240}, // 1280x720 @ 3
                {320, 180}, // 1280x720 @ 4
                {960, 540}, // 1920x1080 @ 2
                {480, 270}, // 1920x1080 @ 4
        };
        float[] scales = {0.75f, 0.95f, 1.15f, 1.30f};

        // 1. Strict proportional scaling check at 1920x1080 @ guiScale 2 (960x540)
        HudLayoutMetrics s075 = HudLayoutMetrics.compute(960, 540, true, true, true,
                HarnessHudState.UiMode.HARNESS, 1.0f, 0.75f, 1, false);
        HudLayoutMetrics s095 = HudLayoutMetrics.compute(960, 540, true, true, true,
                HarnessHudState.UiMode.HARNESS, 1.0f, 0.95f, 1, false);
        HudLayoutMetrics s115 = HudLayoutMetrics.compute(960, 540, true, true, true,
                HarnessHudState.UiMode.HARNESS, 1.0f, 1.15f, 1, false);
        HudLayoutMetrics s130 = HudLayoutMetrics.compute(960, 540, true, true, true,
                HarnessHudState.UiMode.HARNESS, 1.0f, 1.30f, 1, false);
        assertTrue(s075.iconRailWidth() < s095.iconRailWidth()
                        && s095.iconRailWidth() < s115.iconRailWidth()
                        && s115.iconRailWidth() < s130.iconRailWidth(),
                "V3: iconRailWidth scales strictly monotonically with uiScale");
        assertTrue(s075.historyDrawerWidth() < s095.historyDrawerWidth()
                        && s095.historyDrawerWidth() < s115.historyDrawerWidth()
                        && s115.historyDrawerWidth() < s130.historyDrawerWidth(),
                "V3: historyDrawerWidth scales strictly monotonically with uiScale");
        assertTrue(s075.rightDrawerWidth() < s095.rightDrawerWidth()
                        && s095.rightDrawerWidth() < s115.rightDrawerWidth()
                        && s115.rightDrawerWidth() < s130.rightDrawerWidth(),
                "V3: rightDrawerWidth scales strictly monotonically with uiScale");
        assertTrue(s075.topBarHeight() < s095.topBarHeight()
                        && s095.topBarHeight() < s115.topBarHeight()
                        && s115.topBarHeight() < s130.topBarHeight(),
                "V3: topBarHeight scales strictly monotonically with uiScale");
        assertTrue(s075.composerBaseHeight() < s095.composerBaseHeight()
                        && s095.composerBaseHeight() < s115.composerBaseHeight()
                        && s115.composerBaseHeight() < s130.composerBaseHeight(),
                "V3: composerBaseHeight scales strictly monotonically with uiScale");
        assertTrue(s075.avatarSize() < s130.avatarSize()
                        && s075.rowHeight() < s130.rowHeight()
                        && s075.cardPadding() < s130.cardPadding(),
                "V3: avatarSize, rowHeight, cardPadding scale proportionally with uiScale");

        // 2. Full matrix check across modes, uiScales, history open/closed, zero overlaps
        for (int[] res : matrix) {
            int sw = res[0], sh = res[1];
            for (float sc : scales) {
                for (HarnessHudState.UiMode mode : HarnessHudState.UiMode.values()) {
                    for (boolean hist : new boolean[]{false, true}) {
                        for (boolean rr : new boolean[]{false, true}) {
                            HudLayoutMetrics m = HudLayoutMetrics.compute(sw, sh, true, rr, hist, mode, 1.0f, sc, 1, false);
                            String ctx = sw + "x" + sh + " sc=" + sc + " mode=" + mode + " hist=" + hist + " rr=" + rr;
                            assertTrue(!m.iconRailRect().overlaps(m.historyDrawerRect()), "V3: iconRail vs history overlap @ " + ctx);
                            assertTrue(!m.leftRailRect().overlaps(m.centerRect()), "V3: leftRail vs center overlap @ " + ctx);
                            assertTrue(!m.rightRailRect().overlaps(m.centerRect()), "V3: rightRail vs center overlap @ " + ctx);
                            assertTrue(!m.topBarRect().overlaps(m.feedViewportRect()), "V3: topBar vs feed overlap @ " + ctx);
                            assertTrue(!m.feedViewportRect().overlaps(m.composerRect()), "V3: feed vs composer overlap @ " + ctx);
                            assertTrue(m.feedViewportRect().h() >= HudLayoutMetrics.MIN_FEED_VIEWPORT_H,
                                    "V3: feed preserves MIN_FEED_VIEWPORT_H @ " + ctx);
                        }
                    }
                }
                // CHAT mode with default collapsed history & right drawer gives >= 75% screen width to chat!
                HudLayoutMetrics chat = HudLayoutMetrics.compute(sw, sh, true, false, false,
                        HarnessHudState.UiMode.CHAT, 1.0f, sc, 1, false);
                double ratio = chat.centerRect().w() / (double) Math.max(200, sw);
                assertTrue(!chat.showRightRail(), "V3: CHAT mode hides right rail @ " + sw + "x" + sh + " sc=" + sc);
                assertTrue(ratio >= 0.75, "V3: CHAT mode chat area >= 75% (" + String.format("%.1f%%", ratio * 100) + ") @ " + sw + "x" + sh + " sc=" + sc);
            }
        }
        // Verify AGENT opens right drawer at sw>=420 and HARNESS opens at sw>=460
        HudLayoutMetrics ag420 = HudLayoutMetrics.compute(420, 240, true, true, false,
                HarnessHudState.UiMode.AGENT, 1.0f, 0.95f, 1, false);
        assertTrue(ag420.showRightRail(), "V3: AGENT mode opens right drawer at sw=420");
        HudLayoutMetrics hn420 = HudLayoutMetrics.compute(420, 240, true, true, false,
                HarnessHudState.UiMode.HARNESS, 1.0f, 0.95f, 1, false);
        assertTrue(!hn420.showRightRail(), "V3: HARNESS mode keeps right drawer closed at sw=420 (<460)");
        HudLayoutMetrics hn460 = HudLayoutMetrics.compute(460, 270, true, true, false,
                HarnessHudState.UiMode.HARNESS, 1.0f, 0.95f, 1, false);
        assertTrue(hn460.showRightRail(), "V3: HARNESS mode opens right drawer at sw=460");
    }

    private static void testV3_LegacyFontScaleMigrationAndPreferences() throws Exception {
        Path tmpDir = Files.createTempDirectory("liuhui_hud_v3_prefs_");
        Path file = tmpDir.resolve("liuhui_ai_hud.properties");
        try {
            // Default uiScale is 0.95f, historyDrawerOpen is false
            HudPreferencesStore.Preferences def = HudPreferencesStore.load(file);
            assertEq(0.95f, def.uiScale(), "V3: default uiScale is 0.95f");
            assertTrue(!def.historyDrawerOpen(), "V3: historyDrawerOpen defaults to false");

            // Legacy fontScale migration -> uiScale
            Files.writeString(file, "fontScale=1.15\nfullscreenMode=true\n");
            HudPreferencesStore.Preferences migrated = HudPreferencesStore.load(file);
            assertEq(1.15f, migrated.uiScale(), "V3: legacy fontScale migrates cleanly to uiScale");
            assertTrue(migrated.fullscreenMode(), "V3: fullscreenMode preserved during migration");

            // Legacy fontScale out-of-range clamps cleanly to [0.75, 1.80] (V4.0 Dear ImGui vector scale!)
            Files.writeString(file, "fontScale=2.0\n");
            assertEq(1.80f, HudPreferencesStore.load(file).uiScale(), "V4.0: legacy fontScale=2.0 clamps uiScale to 1.80");
            Files.writeString(file, "fontScale=0.5\n");
            assertEq(0.75f, HudPreferencesStore.load(file).uiScale(), "V3: legacy fontScale=0.5 clamps uiScale to 0.75");

            // Explicit uiScale overrides legacy fontScale and round-trips historyDrawerOpen + useImGui
            HudPreferencesStore.Preferences v4 = new HudPreferencesStore.Preferences(1.0f, true, false, true, true, 1.55f, true, false);
            assertTrue(HudPreferencesStore.save(file, v4), "V4.0: save succeeds");
            HudPreferencesStore.Preferences loaded = HudPreferencesStore.load(file);
            assertEq(1.55f, loaded.uiScale(), "V4.0: uiScale 1.55 round-trips");
            assertTrue(loaded.historyDrawerOpen(), "V4.0: historyDrawerOpen round-trips");
            assertTrue(!loaded.useImGui(), "V4.0: useImGui=false round-trips");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(tmpDir);
        }
    }

    private static void testV3_ModesAskSerializationAndCancelRequest() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // CHAT mode defaults right drawer CLOSED and forces readOnly=true
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        assertEq(HarnessHudState.UiMode.CHAT, st.getUiMode(), "V3: switched to CHAT mode");
        assertTrue(!st.isRightRailOpen(), "V3: CHAT mode defaults rightRailOpen=false");
        HarnessHudState.AskRequest chatAsk = HarnessHudState.buildOrdinaryAskRequest("你好呀", st.getUiMode(), false);
        assertEq("CHAT", chatAsk.mode(), "V3: CHAT ASK mode=CHAT");
        assertTrue(chatAsk.readOnly(), "V3: CHAT ASK enforces readOnly=true");
        assertTrue(chatAsk.toJson().contains("\"mode\":\"CHAT\""), "V3: CHAT ASK JSON contains mode=CHAT");

        // AGENT mode opens right drawer and preserves mode=AGENT
        st.setUiMode(HarnessHudState.UiMode.AGENT);
        assertTrue(st.isRightRailOpen(), "V3: AGENT mode defaults rightRailOpen=true");
        HarnessHudState.AskRequest agentAsk = HarnessHudState.buildOrdinaryAskRequest("帮我记一下", st.getUiMode(), false);
        assertEq("AGENT", agentAsk.mode(), "V3: AGENT ASK mode=AGENT");
        assertTrue(agentAsk.toJson().contains("\"mode\":\"AGENT\""), "V3: AGENT ASK JSON contains mode=AGENT");

        // HARNESS mode opens right drawer and preserves approval/readOnly bit
        st.setUiMode(HarnessHudState.UiMode.HARNESS);
        assertTrue(st.isRightRailOpen(), "V3: HARNESS mode defaults rightRailOpen=true");
        HarnessHudState.AskRequest harnessAsk = HarnessHudState.buildOrdinaryAskRequest("检查选区", st.getUiMode(), false);
        assertEq("HARNESS", harnessAsk.mode(), "V3: HARNESS ASK mode=HARNESS");
        assertTrue(!harnessAsk.readOnly(), "V3: HARNESS ASK keeps readOnly=false when approvalMode on");

        // CANCEL_REQUEST JSON serialization & state handling
        String cancelJson = HarnessHudState.buildCancelRequestJson(42L);
        assertEq("{\"op\":\"CANCEL_REQUEST\",\"requestId\":42}", cancelJson, "V3: CANCEL_REQUEST JSON matches v1.3");
        st.appendUserMessage("长时间任务", "S1", 10_000L);
        st.applyStage(42L, "S1", "执行中...", 0.3f, 500L, null, 10_500L);
        st.onLocalCancelRequested();
        assertTrue(st.getStatusNotice(10_600L).toLowerCase(java.util.Locale.ROOT).contains("stop"), "V3: onLocalCancelRequested sets stopping notice");
        st.applyErrorCard(42L, "S1", "CANCELLED", true, false, false, "已停止", 1200L, "", "", List.of());
        assertTrue(!st.isBusy(), "V3: CANCELLED ERROR_CARD unlocks busy cleanly");
        assertEq(0L, st.getActiveRequestId(), "V3: activeRequestId cleared after CANCELLED");
        assertEq(0, st.getActiveSteps().size(), "V3: activeSteps cleared after CANCELLED");
    }

    private static void testV3_StageStepsLiveClockAndCollapseToggle() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // Start request at t=1000ms
        st.appendUserMessage("查一下资料库", "S1", 1_000L);
        assertTrue(st.isBusy(), "V3: busy after appendUserMessage");
        // Live elapsed clock ticks WITHOUT any new server packet!
        assertEq(1_400L, st.getLiveElapsedMs(2_400L), "V3: live elapsed clock ticks to 1.4s with zero new packet");
        assertEq(3_700L, st.getLiveElapsedMs(4_700L), "V3: live elapsed clock continues to 3.7s");

        // STAGE upsert: kb_search RUNNING -> DONE preserving detail & subagentName
        st.applyStage(77L, "S1", "正在查阅流徽资料库...", 0.4f, 400L,
                new HarnessHudState.StageStepItem("kb_search", "KB", "正在查阅流徽资料库", "", "RUNNING", 0L, "资料员"),
                1_400L);
        assertEq(1, st.getActiveSteps().size(), "V3: step inserted on RUNNING");
        assertTrue(st.getActiveSteps().get(0).isRunning(), "V3: step initially RUNNING");
        assertTrue(st.getActiveSteps().get(0).isSubagent(), "V3: step with subagentName recognized as subagent");

        st.applyStage(77L, "S1", "查阅完成", 0.7f, 900L,
                new HarnessHudState.StageStepItem("kb_search", "KB", "查阅流徽资料库", "命中 3 条资料", "DONE", 500L, "资料员"),
                1_900L);
        assertEq(1, st.getActiveSteps().size(), "V3: upsert by stepId keeps count=1");
        assertTrue(st.getActiveSteps().get(0).isDone(), "V3: step transitioned RUNNING -> DONE");
        assertEq("命中 3 条资料", st.getActiveSteps().get(0).detail(), "V3: DONE detail recorded");

        // FINAL_CARD attaches steps[], clears activeSteps, saves lastCompletedSteps, and supports expand/collapse toggle
        List<HarnessHudState.StageStepItem> finalSteps = List.of(
                new HarnessHudState.StageStepItem("kb_search", "KB", "查阅流徽资料库", "命中 3 条", "DONE", 210L, "资料员"),
                new HarnessHudState.StageStepItem("model", "MODEL", "生成答复", "", "DONE", 980L, "")
        );
        st.applyFinalCardAt(77L, "S1", "查一下资料库", "找到 3 条相关资料！",
                "default", "✦ 流徽助手", "Helium · 低", "", "", "",
                List.of(), List.of(), 1_450L, 2_450L, 48.2, 1240, 10_000, false,
                "gemini-4-helium", "", finalSteps, "HARNESS");
        assertTrue(!st.isBusy(), "V3: FINAL_CARD exits busy");
        assertEq(0, st.getActiveSteps().size(), "V3: activeSteps cleared on completion");
        assertEq(2, st.getLastCompletedSteps().size(), "V3: lastCompletedSteps retained for Harness Inspector");
        assertEq(1_450L, st.getLastCompletedElapsedMs(), "V3: lastCompletedElapsedMs retained");

        HarnessHudState.FeedEntry reply = st.getFeedForSession("S1").get(st.getFeedForSession("S1").size() - 1);
        assertEq(2, reply.steps().size(), "V3: FINAL_CARD stores structured steps[]");
        assertEq("HARNESS", reply.mode(), "V3: FINAL_CARD stores mode");
        assertTrue(!st.isStepsExpanded(reply.id()), "V3: steps collapsed by default");
        st.toggleStepsExpanded(reply.id());
        assertTrue(st.isStepsExpanded(reply.id()), "V3: click expands steps");
        st.toggleStepsExpanded(reply.id());
        assertTrue(!st.isStepsExpanded(reply.id()), "V3: second click collapses steps");
    }

    private static void testV3_AgentSyncPushCountdownsAndToast() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // 1. AGENT_SYNC parsing & live countdowns
        long now = 1_000_000L;
        var t1 = new HarnessHudState.AgentTaskItem("t1", "保存选区提醒", "别忘了保存！",
                "INTERVAL", "每 30 分钟", now + 185_000L, 185L, true, "TOAST", 2, now - 10_000L, "OK");
        var t2 = new HarnessHudState.AgentTaskItem("t2", "倒计时测试", "该喝水啦",
                "ONCE_DELAY", "倒计时", now + 14_000L, 14L, true, "TOAST", 0, 0L, "");
        var t3 = new HarnessHudState.AgentTaskItem("t3", "上线问候", "欢迎回来",
                "ON_LOGIN", "每次上线", 0L, 0L, true, "CHAT", 5, 0L, "OK");
        var t4 = new HarnessHudState.AgentTaskItem("t4", "暂停任务", "停用中",
                "INTERVAL", "每 10 分钟", now + 600_000L, 600L, false, "SILENT", 1, 0L, "PAUSED");

        assertEq(185L, t1.computeRemainingSec(now), "V3: countdown remaining=185s");
        assertEq("in 3m 5s", t1.formatCountdown(now), "V3: formatCountdown 3m5s");
        assertEq("in 14s", t2.formatCountdown(now), "V3: formatCountdown 14s");
        assertEq("On next login", t3.formatCountdown(now), "V3: formatCountdown ON_LOGIN");
        assertEq("Paused", t4.formatCountdown(now), "V3: formatCountdown paused");

        st.applyAgentSync("流徽驻守代理", true, 1, List.of(t1, t2, t3, t4), List.of(
                new HarnessHudState.AgentInboxItem("in1", "t1", "保存选区提醒", "记得保存！", "UNREAD", now - 5_000L,
                        List.of(new HarnessHudState.AgentActionOption("ACK", "知道了")))
        ));
        assertTrue(st.isAgentConnected(), "V3: agent connected");
        assertEq(4, st.getAgentTaskCount(), "V3: 4 tasks synced");
        assertEq(1, st.getAgentUnreadCount(), "V3: 1 unread notification");

        // 2. Closed-HUD proactive Toast on AGENT_PUSH (notifyMode=TOAST)
        st.setDrawerOpen(false);
        st.applyAgentPush("in2", "t2", "喝水提醒", "站起来活动一下", "TOAST", now, 2, List.of(), now);
        assertEq(2, st.getAgentUnreadCount(), "V3: unread count bumped to 2");
        assertTrue(st.getActiveToast(now) != null, "V3: Toast created when HUD closed and notifyMode=TOAST");
        assertTrue(st.getToastAlpha(now) == 0.0f, "V3: Toast fades in smoothly from 0");
        assertTrue(st.getToastAlpha(now + 1_000L) > 0.99f, "V3: Toast fully visible at 1s");
        assertTrue(st.getToastAlpha(now + 4_800L) < 0.5f, "V3: Toast fades out near expiry");
        assertTrue(st.getActiveToast(now + 5_100L) == null, "V3: Toast expires cleanly after 5s");

        // Open HUD suppresses Toast creation
        st.setDrawerOpen(true);
        st.applyAgentPush("in3", "t1", "静默测试", "开着HUD不弹Toast", "TOAST", now + 6_000L, 3, List.of(), now + 6_000L);
        assertTrue(st.getActiveToast(now + 6_100L) == null, "V3: Toast suppressed while HUD is open");

        // 3. Inline decisions (ACK / SNOOZE_10M / PAUSE_TASK)
        st.applyLocalAgentDecision("in1", "PAUSE_TASK");
        assertTrue(st.getAgentInbox().stream().anyMatch(x -> "in1".equals(x.id()) && x.isAcked()), "V3: in1 marked ACKED");
        assertTrue(st.getAgentTasks().stream().anyMatch(x -> "t1".equals(x.id()) && !x.enabled()), "V3: PAUSE_TASK paused t1");
        st.applyLocalAgentDecision("in2", "SNOOZE_10M");
        assertTrue(st.getAgentInbox().stream().anyMatch(x -> "in2".equals(x.id()) && x.isSnoozed()), "V3: in2 marked SNOOZED");

        // 4. All Protocol v1.3 Agent JSON builders match PROTOCOL.md 1:1
        String createJson = HarnessHudState.buildAgentCreateTaskJson("保存提醒", "别忘了保存", "INTERVAL", 30, "", "TOAST");
        assertTrue(createJson.contains("\"op\":\"AGENT_CREATE_TASK\"")
                && createJson.contains("\"intervalSec\":60") // enforced >= 60s minimum!
                && createJson.contains("\"triggerType\":\"INTERVAL\"")
                && createJson.contains("\"notifyMode\":\"TOAST\""),
                "V3: AGENT_CREATE_TASK JSON matches v1.3 and clamps INTERVAL>=60s");
        String onceJson = HarnessHudState.buildAgentCreateTaskJson("倒计时", "测试", "ONCE_DELAY", 3, "", "CHAT");
        assertTrue(onceJson.contains("\"intervalSec\":10"), "V3: ONCE_DELAY clamps >= 10s");
        assertEq("{\"op\":\"AGENT_TOGGLE_TASK\",\"taskId\":\"t1\",\"enabled\":false}",
                HarnessHudState.buildAgentToggleTaskJson("t1", false), "V3: AGENT_TOGGLE_TASK JSON");
        assertEq("{\"op\":\"AGENT_DELETE_TASK\",\"taskId\":\"t1\"}",
                HarnessHudState.buildAgentDeleteTaskJson("t1"), "V3: AGENT_DELETE_TASK JSON");
        assertEq("{\"op\":\"AGENT_DECISION\",\"inboxId\":\"in1\",\"decision\":\"SNOOZE_10M\"}",
                HarnessHudState.buildAgentDecisionJson("in1", "SNOOZE_10M"), "V3: AGENT_DECISION JSON");
        assertEq("{\"op\":\"AGENT_LIST\"}", HarnessHudState.buildAgentListJson(), "V3: AGENT_LIST JSON");
        assertEq("{\"op\":\"AGENT_MARK_READ\"}", HarnessHudState.buildAgentMarkReadJson(), "V3: AGENT_MARK_READ JSON");

        // 5. Create-Task inline form codepoint safety
        st.resetCreateTaskForm();
        st.setTaskFocusField(0);
        st.appendTaskInput("提".repeat(40));
        assertEq(HarnessHudState.AGENT_TASK_TITLE_MAX_CP, HarnessHudState.codePointLength(st.getTaskTitle()),
                "V3: task title clamped to max codepoints (32)");
        st.setTaskTriggerType("DAILY_TIME");
        assertEq("20:00", st.getTaskValueInput(), "V3: DAILY_TIME sets default 20:00");
        st.setTaskFocusField(2);
        st.backspaceTaskInput();
        st.appendTaskInput("5");
        assertEq("20:05", st.getTaskValueInput(), "V3: DAILY_TIME accepts numeric HH:mm edit");
    }

    private static void testV4_HUD01_CreateDrawerFocusAndEscSync() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.setDrawerOpen(true);
        st.setUiMode(HarnessHudState.UiMode.AGENT);
        st.setInputDraft("主框草稿");

        // Entering CREATE synchronizes popoverMode and locks keyboard focus
        st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.CREATE);
        assertEq(HarnessHudState.PopoverMode.AGENT_CREATE_TASK, st.getPopoverMode(),
                "V4-HUD01: entering CREATE sets PopoverMode.AGENT_CREATE_TASK");
        assertTrue(st.isAgentCreateFocused(true),
                "V4-HUD01: AGENT + CREATE + visible drawer claims exclusive focus");
        assertTrue(!st.isAgentCreateFocused(false),
                "V4-HUD01: hidden right drawer does NOT claim CREATE focus");
        assertTrue(!st.appendInputIfNoPopover("X", true),
                "V4-HUD01: typing while AGENT+CREATE active does NOT leak to composer");
        assertEq("主框草稿", st.getInputDraft(),
                "V4-HUD01: composer draft remains untouched during CREATE");

        // Esc exits BOTH CREATE tab and PopoverMode simultaneously
        st.exitAgentCreateToTasks();
        assertEq(HarnessHudState.AgentDrawerTab.TASKS, st.getAgentDrawerTab(),
                "V4-HUD01: exitAgentCreateToTasks returns tab to TASKS");
        assertEq(HarnessHudState.PopoverMode.NONE, st.getPopoverMode(),
                "V4-HUD01: exitAgentCreateToTasks clears AGENT_CREATE_TASK popover");
        assertTrue(!st.isAgentCreateFocused(true),
                "V4-HUD01: focus released after exiting CREATE");
        assertTrue(st.appendInputIfNoPopover("!", true),
                "V4-HUD01: composer accepts typing again after exiting CREATE");
        assertEq("主框草稿!", st.getInputDraft(),
                "V4-HUD01: composer updated cleanly after exiting CREATE");

        // Switching mode out of AGENT also cleans up CREATE tab
        st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.CREATE);
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        assertEq(HarnessHudState.AgentDrawerTab.TASKS, st.getAgentDrawerTab(),
                "V4-HUD01: switching away from AGENT exits CREATE tab");
        assertEq(HarnessHudState.PopoverMode.NONE, st.getPopoverMode(),
                "V4-HUD01: switching away from AGENT clears popover");

        // Closing HUD drawer also exits CREATE cleanly
        st.setUiMode(HarnessHudState.UiMode.AGENT);
        st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.CREATE);
        st.setDrawerOpen(false);
        assertEq(HarnessHudState.AgentDrawerTab.TASKS, st.getAgentDrawerTab(),
                "V4-HUD01: closing drawer exits CREATE tab");
        assertEq(HarnessHudState.PopoverMode.NONE, st.getPopoverMode(),
                "V4-HUD01: closing drawer clears AGENT_CREATE_TASK popover");
    }

    private static void testV4_HUD02_ModeIsolationAndErrorCardRetry() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        st.applyErrorCard(
                88L, "sess-chat", "429", false, false, true,
                "模型限流", 500L, "gemini-4-helium", "帮我查流徽规则",
                List.of(new HarnessHudState.SuggestedModelItem("cf-llama-3.3", "Llama 3.3", "Cloudflare", 320)),
                "CHAT"
        );
        HarnessHudState.FeedEntry err = st.getFeedForSession("sess-chat").get(0);
        assertEq("CHAT", err.mode(), "V4-HUD02: ERROR_CARD stores original mode=CHAT");
        assertTrue(err.readOnly(), "V4-HUD02: ERROR_CARD stores original readOnly=true");

        // Retrying from HARNESS with approvalMode=true MUST NOT stick CHAT's readOnly=true!
        HarnessHudState.AskRequest harnessRetry = HarnessHudState.buildAskRequestForRetry(
                err, "cf-llama-3.3", "sess-other", HarnessHudState.UiMode.HARNESS, true);
        assertEq("HARNESS", harnessRetry.mode(), "V4-HUD02/P2-04: retry sends HARNESS mode");
        assertTrue(!harnessRetry.readOnly(), "V4-HUD02/P2-04: HARNESS approvalMode=true retry has readOnly=false");
        assertEq("sess-chat", harnessRetry.targetSessionId(), "V4-HUD02/P2-04: retry preserves error card sessionId");

        // Retrying from HARNESS with approvalMode=false MUST use readOnly=true
        HarnessHudState.AskRequest harnessReadOnlyRetry = HarnessHudState.buildAskRequestForRetry(
                err, "cf-llama-3.3", "sess-other", HarnessHudState.UiMode.HARNESS, false);
        assertTrue(harnessReadOnlyRetry.readOnly(), "V4-HUD02/P2-04: HARNESS approvalMode=false retry has readOnly=true");

        // Retrying from CHAT MUST always enforce readOnly=true
        HarnessHudState.AskRequest chatRetry = HarnessHudState.buildAskRequestForRetry(
                err, "cf-llama-3.3", "sess-other", HarnessHudState.UiMode.CHAT, true);
        assertEq("CHAT", chatRetry.mode(), "V4-HUD02/P2-04: CHAT retry sends CHAT mode");
        assertTrue(chatRetry.readOnly(), "V4-HUD02/P2-04: CHAT retry always enforces readOnly=true");

        // V5.4: AGENT mode is strictly read-only on retry (writes belong exclusively to HARNESS)
        HarnessHudState.AskRequest agentRetry = HarnessHudState.buildAskRequestForRetry(
                err, "cf-llama-3.3", "sess-other", HarnessHudState.UiMode.AGENT, true);
        assertEq("AGENT", agentRetry.mode(), "V4-HUD02/P2-04: AGENT retry sends AGENT mode");
        assertTrue(agentRetry.readOnly(), "V5.4 P0-07: AGENT retry always enforces readOnly=true");
    }

    private static void testV4_HUD03_PendingPlanParsingAndProtocolJson() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        HarnessHudState.PendingPlanItem plan = new HarnessHudState.PendingPlanItem(
                42L, "sess-plan", 3L, "布置北广场灯柱",
                List.of("清理杂物", "放置 4 根欧式路灯", "校验照明")
        );
        assertTrue(plan.isValid(), "V4-HUD03: PendingPlanItem with turnId>0 is valid");
        st.applyFinalCardAt(
                101L, "sess-plan", "布置北广场灯柱", "已生成可执行计划，请审阅后批准。",
                "default", "✦ 流徽助手", "Helium", "auto", "low", "",
                List.of(), List.of(), 900L, 50_000L, 42.0, 800, 10_000, false,
                "gemini-4-helium", "", List.of(), "HARNESS", plan
        );
        HarnessHudState.FeedEntry entry = st.getFeedForSession("sess-plan").get(1);
        assertTrue(entry.pendingPlan() != null, "V4-HUD03: FINAL_CARD stores pendingPlan");
        assertEq(42L, entry.pendingPlan().turnId(), "V4-HUD03: pendingPlan turnId=42");
        assertEq(3L, entry.pendingPlan().generation(), "V4-HUD03: pendingPlan generation=3");
        assertEq(3, entry.pendingPlan().steps().size(), "V4-HUD03: pendingPlan steps preserved");

        assertEq("{\"op\":\"APPROVE_PLAN\",\"turnId\":42,\"sessionId\":\"sess-plan\",\"generation\":3}",
                HarnessHudState.buildApprovePlanJson(42L, "sess-plan", 3L),
                "V4-HUD03: APPROVE_PLAN JSON matches PROTOCOL.md v1.3 1:1");
        assertEq("{\"op\":\"CANCEL_PLAN\",\"turnId\":42,\"sessionId\":\"sess-plan\",\"generation\":3}",
                HarnessHudState.buildCancelPlanJson(42L, "sess-plan", 3L),
                "V4-HUD03: CANCEL_PLAN JSON matches PROTOCOL.md v1.3 1:1");

        // Double-click prevention & rollback
        assertEq("", st.getPlanDecisionState(42L), "V4-HUD03: plan starts unsubmitted");
        assertTrue(st.markPlanDecisionSubmitted(42L, "APPROVED"), "V4-HUD03: first submission accepted");
        assertTrue(!st.markPlanDecisionSubmitted(42L, "CANCELLED"), "V4-HUD03: duplicate submission blocked");
        assertEq("APPROVED", st.getPlanDecisionState(42L), "V4-HUD03: decision state locked to APPROVED");
        st.clearPlanDecisionSubmitted(42L);
        assertEq("", st.getPlanDecisionState(42L), "V4-HUD03: rollback clears submitted state");
    }

    private static void testV4_HUD04_CreateFormScrollCompactOverlayAndDurationParser() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // 1. CREATE form scroll bounds on 420x240 compact screen reach submit button
        int formH = 4 + 14 + 34 + 34 + 49 + 34 + 33 + 27; // 229px (matches computeCreateTaskFormHeight("INTERVAL"))
        int viewH420 = 240 - 6 - 68; // 166px
        st.updateRightRailScrollBounds(formH, viewH420);
        assertTrue(st.getRightRailMaxScrollOffset() > 0,
                "V4-HUD04: 420x240 CREATE form enables scrolling (maxScroll=" + st.getRightRailMaxScrollOffset() + ")");
        st.scrollRightRailBy(999);
        assertEq(st.getRightRailMaxScrollOffset(), st.getRightRailScrollOffset(),
                "V4-HUD04: scroll clamps cleanly at bottom");
        int submitBottomInView = (formH - 8) - st.getRightRailScrollOffset();
        assertTrue(submitBottomInView <= viewH420,
                "V4-HUD04: submit button bottom fits inside 420x240 viewport when scrolled");

        // 2. Compact-screen overlay right drawer toggle
        st.setUiMode(HarnessHudState.UiMode.AGENT);
        HudLayoutMetrics compactLayout = HudLayoutMetrics.compute(
                360, 240, true, true, false, HarnessHudState.UiMode.AGENT, 1.0f, 0.95f, 1, false);
        assertTrue(!compactLayout.showRightRail(), "V4-HUD04: 360x240 hides inline right rail");
        assertTrue(st.isRightDrawerOverlayMode(compactLayout), "V4-HUD04: 360x240 enables overlay drawer mode");
        assertTrue(!st.isRightDrawerActuallyVisible(compactLayout), "V4-HUD04: overlay starts closed");
        st.toggleCompactRightDrawerOpen();
        assertTrue(st.isRightDrawerActuallyVisible(compactLayout), "V4-HUD04: toggle opens compact overlay drawer");
        HudLayoutMetrics.Rect ovRect = HudLayoutMetrics.computeCompactRightDrawerRect(360, 240, 0.95f);
        assertTrue(ovRect.x() >= 0 && ovRect.y() >= 0 && ovRect.right() <= 360 && ovRect.bottom() <= 240,
                "V4-HUD04: compact overlay rect stays inside 360x240 bounds");
        st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.CREATE);
        assertTrue(st.isAgentCreateFocused(st.isRightDrawerActuallyVisible(compactLayout)),
                "V4-HUD04: CREATE form inside open overlay owns focus");
        st.toggleCompactRightDrawerOpen();
        assertTrue(!st.isRightDrawerActuallyVisible(compactLayout), "V4-HUD04: toggle closes compact overlay drawer");
        assertEq(HarnessHudState.AgentDrawerTab.TASKS, st.getAgentDrawerTab(),
                "V4-HUD04: closing overlay exits CREATE cleanly");

        // 3. Seconds suffix parser & strict validation (NO silent 30-min fallback!)
        assertEq(30, HarnessHudState.parseTaskIntervalSeconds("ONCE_DELAY", "30s"), "V4-HUD04: ONCE_DELAY 30s -> 30");
        assertEq(45, HarnessHudState.parseTaskIntervalSeconds("ONCE_DELAY", "45秒"), "V4-HUD04: ONCE_DELAY 45秒 -> 45");
        assertEq(600, HarnessHudState.parseTaskIntervalSeconds("ONCE_DELAY", "10"), "V4-HUD04: ONCE_DELAY 10 -> 600s");
        assertEq(600, HarnessHudState.parseTaskIntervalSeconds("ONCE_DELAY", "10m"), "V4-HUD04: ONCE_DELAY 10m -> 600s");
        assertEq(-1, HarnessHudState.parseTaskIntervalSeconds("ONCE_DELAY", "5s"), "V4-HUD04: ONCE_DELAY <10s rejected");
        assertEq(-1, HarnessHudState.parseTaskIntervalSeconds("ONCE_DELAY", ""), "V4-HUD04: empty rejected");
        assertEq(-1, HarnessHudState.parseTaskIntervalSeconds("ONCE_DELAY", "abc"), "V4-HUD04: non-numeric rejected");
        assertEq(60, HarnessHudState.parseTaskIntervalSeconds("INTERVAL", "60s"), "V4-HUD04: INTERVAL 60s -> 60");
        assertEq(-1, HarnessHudState.parseTaskIntervalSeconds("INTERVAL", "30s"), "V4-HUD04: INTERVAL <60s rejected");
        assertEq(300, HarnessHudState.parseTaskIntervalSeconds("INTERVAL", "5"), "V4-HUD04: INTERVAL 5 -> 300s");
        assertEq(-1, HarnessHudState.parseTaskIntervalSeconds("INTERVAL", "0"), "V4-HUD04: INTERVAL 0 rejected");
        assertTrue(HarnessHudState.validateDailyHHMM("08:30"), "V4-HUD04: 08:30 valid");
        assertTrue(HarnessHudState.validateDailyHHMM("23:59"), "V4-HUD04: 23:59 valid");
        assertTrue(!HarnessHudState.validateDailyHHMM("24:00"), "V4-HUD04: 24:00 invalid");
        assertTrue(!HarnessHudState.validateDailyHHMM("8:30"), "V4-HUD04: 8:30 invalid");
        assertTrue(!HarnessHudState.validateDailyHHMM("bad"), "V4-HUD04: bad invalid");

        // 4. Server-aligned caps (32/200) & seconds input allowed in field 2
        assertEq(32, HarnessHudState.AGENT_TASK_TITLE_MAX_CP, "V4-HUD04: title cap=32 matches server");
        assertEq(200, HarnessHudState.AGENT_TASK_MESSAGE_MAX_CP, "V4-HUD04: message cap=200 matches server");
        st.resetCreateTaskForm();
        st.setTaskTriggerType("ONCE_DELAY");
        st.setTaskFocusField(2);
        st.backspaceTaskInput();
        st.backspaceTaskInput();
        st.appendTaskInput("30s");
        assertEq("30s", st.getTaskValueInput(), "V4-HUD04: ONCE_DELAY value field accepts '30s'");
    }

    private static void testV4_HUD05_OptimisticAdmissionTimeout() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        long t0 = 100_000L;
        st.appendUserMessage("等待受理测试", "", t0);
        assertTrue(st.isBusy(), "V4-HUD05: optimistic ASK sets busy=true");
        assertEq(0L, st.getActiveRequestId(), "V4-HUD05: activeRequestId=0 before server receipt");

        assertTrue(!st.checkAdmissionTimeout(t0 + 9_999L), "V4-HUD05: no timeout before 10s");
        assertTrue(st.isBusy(), "V4-HUD05: still busy at 9.999s");

        assertTrue(st.checkAdmissionTimeout(t0 + 10_000L), "V4-HUD05: auto-unlocks at 10_000ms");
        assertTrue(!st.isBusy(), "V4-HUD05: busy cleared after admission timeout");
        assertTrue(st.getStatusNotice(t0 + 10_500L).toLowerCase(java.util.Locale.ROOT).contains("unlocked"),
                "V4-HUD05: timeout shows clear retryable unlock notice");

        // Admitted request (activeRequestId > 0) MUST NOT be cleared by admission timeout
        st.appendUserMessage("已受理请求", "", t0 + 20_000L);
        st.applyStage(99L, "sess-ok", "思考中", 0.3f, 100L, null, t0 + 20_100L);
        assertEq(99L, st.getActiveRequestId(), "V4-HUD05: STAGE sets activeRequestId=99");
        assertTrue(!st.checkAdmissionTimeout(t0 + 80_000L),
                "V4-HUD05: admitted request ignores optimistic admission timeout");
        assertTrue(st.isBusy(), "V4-HUD05: admitted request stays busy");

        // Honest cancel wording
        st.onLocalCancelRequested();
        assertEq("Stop request sent", st.getStatusNotice(System.currentTimeMillis()),
                "V4-HUD05: cancel notice uses honest wording");
    }

    private static void testV4_SCH04_DraftPersistenceAndDeleteInboxUnread() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();
        st.setUiMode(HarnessHudState.UiMode.AGENT);
        st.setAgentDrawerTab(HarnessHudState.AgentDrawerTab.CREATE);
        st.setTaskFocusField(0);
        st.appendTaskInput("备份选区");
        st.setTaskFocusField(1);
        st.appendTaskInput("每半小时记得保存");
        st.markPendingAgentTaskCreate(true);

        // Control error clears pending flag but KEEPS user draft intact!
        st.applyErrorCard(0L, "", "RATE_LIMIT", false, true, false,
                "操作过于频繁", 0L, "", "", List.of(), "AGENT");
        assertTrue(!st.isPendingAgentTaskCreate(), "V4-SCH04: control error clears pending create flag");
        assertEq("备份选区", st.getTaskTitle(), "V4-SCH04: draft title preserved on error");
        assertEq("每半小时记得保存", st.getTaskMessage(), "V4-SCH04: draft message preserved on error");

        // Successful AGENT_SYNC clears draft and switches back to TASKS
        st.markPendingAgentTaskCreate(true);
        st.applyAgentSync("流徽驻守代理", true, 2, List.of(), List.of(
                new HarnessHudState.AgentInboxItem("u1", "t1", "未读1", "内容1", "UNREAD", 1000L, List.of()),
                new HarnessHudState.AgentInboxItem("u2", "t1", "已读2", "内容2", "READ", 900L, List.of()),
                new HarnessHudState.AgentInboxItem("u3", "t1", "未读3", "内容3", "UNREAD", 800L, List.of())
        ));
        assertTrue(!st.isPendingAgentTaskCreate(), "V4-SCH04: AGENT_SYNC clears pending create flag");
        assertEq("", st.getTaskTitle(), "V4-SCH04: AGENT_SYNC clears draft title");
        assertEq(HarnessHudState.AgentDrawerTab.TASKS, st.getAgentDrawerTab(),
                "V4-SCH04: AGENT_SYNC navigates CREATE -> TASKS");
        assertEq(HarnessHudState.PopoverMode.NONE, st.getPopoverMode(),
                "V4-SCH04: AGENT_SYNC clears AGENT_CREATE_TASK popover");

        // DELETE_INBOX on UNREAD decrements agentUnreadCount; on READ does not!
        assertEq(2, st.getAgentUnreadCount(), "P2-05a: starts with unread=2");
        st.applyLocalAgentDecision("u1", "DELETE_INBOX");
        assertEq(1, st.getAgentUnreadCount(), "P2-05a: deleting UNREAD item decrements unread to 1");
        st.applyLocalAgentDecision("u2", "DELETE_INBOX");
        assertEq(1, st.getAgentUnreadCount(), "P2-05a: deleting READ item keeps unread=1");

        // Toast mark read locally clears unread & marks remaining item READ
        st.markAgentReadLocally();
        assertEq(0, st.getAgentUnreadCount(), "P2-05a: markAgentReadLocally zeroes unread count");
        assertTrue(st.getAgentInbox().stream().noneMatch(HarnessHudState.AgentInboxItem::isUnread),
                "P2-05a: remaining inbox items marked READ");
    }

    private static void testV40_ThreeDomainIsolationPinRenameClear() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // CHAT domain gets its own activeSessionId & sessions
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        HarnessHudState.SessionItem c1 = new HarnessHudState.SessionItem(
                "chat-1", "聊天会话1", "default", 2, 1000L, true, "CHAT", false);
        st.applyHelloAckRich(
                4, 360, 0L, "", false, 1L, true,
                "default", "✦ 流徽助手", "Helium", "玩家", "auto", "low", "high", "high",
                List.of("low", "medium", "high"), true, List.of(), List.of(),
                List.of(c1), true, List.of(new HarnessHudState.SessionMessageItem("user", "聊天内容", 1000L)),
                List.of(), true, new HarnessHudState.OverviewData("world", "12:00", 1, 0, "chat-1", "聊天会话1"),
                true, 5_000_000_000_000L, "CHAT", true, false, true, "", false, 5_000_000_000_000L
        );
        assertEq("chat-1", st.getActiveSessionId(), "V4.0: CHAT domain activeSessionId=chat-1");
        assertEq(1, st.getFeed().size(), "V4.0: CHAT feed has 1 entry");

        // Switching to HARNESS MUST NOT share CHAT activeSessionId or feed!
        st.setUiMode(HarnessHudState.UiMode.HARNESS);
        assertEq("", st.getActiveSessionId(), "V4.0: HARNESS starts with isolated empty activeSessionId");
        assertEq(0, st.getFeed().size(), "V4.0: HARNESS starts with empty isolated feed");

        HarnessHudState.SessionItem h1 = new HarnessHudState.SessionItem(
                "harness-1", "工程会话1", "architect", 4, 2000L, true, "HARNESS", false);
        st.applyHelloAckRich(
                4, 360, 0L, "", false, 1L, true,
                "architect", "建筑师", "Helium", "管理", "auto", "low", "high", "xhigh",
                List.of("low", "medium", "high"), true, List.of(), List.of(),
                List.of(h1), true, List.of(new HarnessHudState.SessionMessageItem("user", "建筑指令", 2000L)),
                List.of(), true, new HarnessHudState.OverviewData("world", "12:01", 1, 0, "harness-1", "工程会话1"),
                true, 5_000_000_000_000L, "HARNESS", true, false, true, "", false, 5_000_000_000_000L
        );
        assertEq("harness-1", st.getActiveSessionId(), "V4.0: HARNESS activeSessionId=harness-1");

        // Switching back to CHAT restores chat-1 cleanly!
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        assertEq("chat-1", st.getActiveSessionId(), "V4.0: switching back to CHAT restores chat-1");
        assertEq(1, st.getSessionsForCurrentMode().size(), "V4.0: CHAT mode sees only CHAT sessions");

        // Real pin / rename / clear
        st.applyLocalPinSession("chat-1", true);
        assertTrue(st.getSessionsForCurrentMode().get(0).pinned(), "V4.0: local pin sets pinned=true");
        st.applyLocalRenameSession("chat-1", "置顶聊天\uFE0F标题");
        assertEq("置顶聊天标题", st.getSessionsForCurrentMode().get(0).title(), "V4.0: rename strips VS16 & updates title");
        st.applyLocalClearSession("chat-1");
        assertEq(0, st.getFeed().size(), "V4.0: clear removes entries from active bucket");
        assertEq(0, st.getSessionsForCurrentMode().get(0).turnCount(), "V4.0: clear zeroes turnCount");

        // v1.4 JSON builders
        assertEq("{\"op\":\"SWITCH_MODE\",\"mode\":\"AGENT\"}",
                HarnessHudState.buildSwitchModeJson(HarnessHudState.UiMode.AGENT), "V4.0: SWITCH_MODE JSON");
        assertEq("{\"op\":\"NEW_CHAT\",\"personaId\":\"default\",\"mode\":\"CHAT\"}",
                HarnessHudState.buildNewChatJson("default", HarnessHudState.UiMode.CHAT), "V4.0: NEW_CHAT JSON");
        assertEq("{\"op\":\"PIN_SESSION\",\"sessionId\":\"chat-1\",\"pinned\":true}",
                HarnessHudState.buildPinSessionJson("chat-1", true), "V4.0: PIN_SESSION JSON");
        assertEq("{\"op\":\"RENAME_SESSION\",\"sessionId\":\"chat-1\",\"title\":\"新标题\"}",
                HarnessHudState.buildRenameSessionJson("chat-1", "新标题\uFE0F"), "V4.0: RENAME_SESSION JSON");
        assertEq("{\"op\":\"CLEAR_SESSION\",\"sessionId\":\"chat-1\"}",
                HarnessHudState.buildClearSessionJson("chat-1"), "V4.0: CLEAR_SESSION JSON");
    }

    private static void testV40_RoleGatingHandoffAndEditTask() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // Standard PLAYER: canUseHarness=false, canAdjustThinking=false
        st.applyHelloAckRich(
                4, 360, 0L, "", false, 1L, true,
                "default", "流徽助手", "Helium", "玩家", "auto", "low", "high", "low",
                List.of("low", "medium", "high"), true, List.of(), List.of(),
                List.of(), true, List.of(), List.of(), true,
                new HarnessHudState.OverviewData("world", "12:00", 1, 0, "", ""), true,
                1_700_000_000_000L, "HARNESS", false, false, false, "", false, 1_700_000_000_000L
        );
        assertTrue(!st.canUseHarness(), "V4.0: PLAYER canUseHarness=false");
        assertEq(HarnessHudState.UiMode.CHAT, st.getUiMode(), "V4.0: HARNESS forced back to CHAT for PLAYER");
        st.setUiMode(HarnessHudState.UiMode.HARNESS);
        assertEq(HarnessHudState.UiMode.CHAT, st.getUiMode(), "V4.0: setUiMode(HARNESS) blocked when !canUseHarness");
        assertTrue(!st.canAdjustThinking(), "V4.0: canAdjustThinking=false");
        assertTrue(!st.isThinkingAdjustable(), "V4.0: thinking slider locked when !canAdjustThinking");

        // BUILDER_SENIOR: canUseHarness=true, harnessRestricted=true, canAdjustThinking=true
        st.applyHelloAckRich(
                4, 360, 0L, "", false, 1L, true,
                "default", "流徽助手", "Helium", "高级建筑师", "auto", "low", "high", "high",
                List.of("low", "medium", "high"), true, List.of(), List.of(),
                List.of(), true, List.of(), List.of(), true,
                new HarnessHudState.OverviewData("world", "12:00", 1, 0, "", ""), true,
                1_700_000_000_000L, "HARNESS", true, true, true, "已进入受限视图", false, 1_700_000_000_000L
        );
        assertTrue(st.canUseHarness() && st.isHarnessRestricted() && st.canAdjustThinking(),
                "V4.0: BUILDER_SENIOR role flags synced");
        assertTrue(st.isThinkingAdjustable(), "V4.0: BUILDER_SENIOR can adjust thinking");

        // Handoff offer JSON + single-use state
        assertEq("{\"op\":\"APPROVE_HANDOFF\",\"handoffId\":\"ho-1\"}",
                HarnessHudState.buildApproveHandoffJson("ho-1"), "V4.0: APPROVE_HANDOFF JSON");
        assertEq("{\"op\":\"CANCEL_HANDOFF\",\"handoffId\":\"ho-1\"}",
                HarnessHudState.buildCancelHandoffJson("ho-1"), "V4.0: CANCEL_HANDOFF JSON");
        assertTrue(st.markHandoffDecisionSubmitted("ho-1", "APPROVED"), "V4.0: first handoff click accepted");
        assertTrue(!st.markHandoffDecisionSubmitted("ho-1", "CANCELLED"), "V4.0: duplicate handoff click blocked");
        st.clearHandoffDecisionSubmitted("ho-1");
        assertEq("", st.getHandoffDecisionState("ho-1"), "V4.0: rollback unlocks handoff");

        // AGENT_EDIT_TASK JSON + edit form population
        assertEq("{\"op\":\"AGENT_EDIT_TASK\",\"taskId\":\"t1\",\"title\":\"存盘\",\"message\":\"保存选区\",\"triggerType\":\"ONCE_DELAY\",\"intervalSec\":30,\"dailyHHMM\":\"\",\"notifyMode\":\"TOAST\"}",
                HarnessHudState.buildAgentEditTaskJson("t1", "存盘", "保存选区", "ONCE_DELAY", 30, "", "TOAST"),
                "V4.0: AGENT_EDIT_TASK JSON matches v1.4");
        HarnessHudState.AgentTaskItem task = new HarnessHudState.AgentTaskItem(
                "t1", "存盘", "保存选区", "ONCE_DELAY", "30秒后", 0L, 30L, true, "TOAST", 0, 0L, "");
        st.startEditAgentTask(task);
        assertTrue(st.isEditingAgentTask(), "V4.0: editing mode active");
        assertEq("t1", st.getEditingTaskId(), "V4.0: editingTaskId=t1");
        assertEq("30s", st.getTaskValueInput(), "V4.0: ONCE_DELAY populated as 30s");
        st.cancelEditAgentTask();
        assertTrue(!st.isEditingAgentTask(), "V4.0: cancel clears editing state");
    }

    private static void testV40_AuditFixesVS16ZeroResetSkewAndToastQueue() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // HUD P1-14: Disconnected vs legacy v1.1 wording
        assertEq("Not connected to server", st.getUnsupportedReasonLabel(4), "V4.0/P1-14: disconnected says Not connected to server");

        // VS16 stripping
        assertEq("你好⚡", HarnessHudState.stripVariationSelectors("你好⚡\uFE0F\uFE0E"), "V4.0: VS1..VS16 stripped");

        // HUD P0-8: Plan control error unlocks submittedPlanDecisions
        assertTrue(st.markPlanDecisionSubmitted(77L, "APPROVED"), "V4.0/P0-8: plan 77 locked");
        st.applyErrorCard(0L, "", "PLAN_CONFLICT", false, true, false, "计划已过期", 0L, "", "", List.of(), "HARNESS");
        assertEq("", st.getPlanDecisionState(77L), "V4.0/P0-8: plan rejection unlocks button");

        // HUD P2-23: Zero-reset telemetry on authoritative HELLO_ACK
        st.applyFinalCardAt(1L, "s-old", "q", "a", "default", "助手", "Helium", "auto", "low", "",
                List.of(), List.of(), 500L, 10_000L, 55.0, 2000, 10_000, false, "gemini-4-helium", "",
                List.of(), "HARNESS", null, null);
        assertEq(2000, st.getContextUsedTokens(), "V4.0/P2-23: context starts at 2000");
        st.applyHelloAckRich(
                4, 360, 0L, "", false, 1L, true,
                "default", "助手", "Helium", "管理", "auto", "low", "high", "xhigh",
                List.of("low", "medium", "high"), true, List.of(), List.of(),
                List.of(), true, List.of(), List.of(), true,
                new HarnessHudState.OverviewData("world", "12:00", 1, 0, "s-new", "新会话", 3, -1.0, 0, 10_000, 10_000, true, 0, 0),
                true, 2_000_000_000_000L, "HARNESS", true, false, true, "", false, 1_999_990_000_000L
        );
        assertEq(0, st.getContextUsedTokens(), "V4.0/P2-23: contextUsedTokens resets to 0");
        assertEq(-1.0, st.getLastTokPerSec(), "V4.0/P2-23: lastTokPerSec resets to -1.0");
        assertEq(10_000_000L, st.getServerClockOffsetMs(), "V4.0: server clock skew offset = +10000s");
        assertEq(2_000_000_000_000L, st.getServerNowMs(1_999_990_000_000L), "V4.0: getServerNowMs corrects skew");

        // pendingAgentTaskCreate 10s timeout
        st.markPendingAgentTaskCreate(true, 10_000L);
        assertTrue(!st.checkAdmissionTimeout(19_999L), "V4.0: task create no timeout before 10s");
        assertTrue(st.checkAdmissionTimeout(20_000L), "V4.0: task create auto-unlocks at 10s");
        assertTrue(!st.isPendingAgentTaskCreate(), "V4.0: pendingAgentTaskCreate cleared");

        // Toast queue preserves concurrent pushes
        st.resetOnDisconnect();
        st.applyAgentPush("i1", "t1", "提醒1", "内容1", "TOAST", 1000L, 1, List.of(), 1000L);
        st.applyAgentPush("i2", "t2", "提醒2", "内容2", "TOAST", 1100L, 2, List.of(), 1100L);
        assertEq("i1", st.getActiveToast(1200L).inboxId(), "V4.0: toast 1 plays first");
        assertEq(1, st.getQueuedToastCount(), "V4.0: toast 2 queued (not overwritten!)");
        assertEq("i2", st.getActiveToast(6100L).inboxId(), "V4.0: toast 2 pops cleanly after toast 1 expires");
        assertEq(0, st.getQueuedToastCount(), "V4.0: queue empty after pop");

        // HUD P0-9: promoteDefaultBucketIfNeeded preserves steps, mode, pendingPlan & handoffOffer!
        st.resetOnDisconnect();
        HarnessHudState.StageStepItem sp = new HarnessHudState.StageStepItem("s1", "TOOL", "检索", "d", "DONE", 100L, "");
        HarnessHudState.PendingPlanItem pp = new HarnessHudState.PendingPlanItem(9L, "", 1L, "计划", List.of("步1"));
        HarnessHudState.HandoffOfferItem ho = new HarnessHudState.HandoffOfferItem("h9", "HARNESS", "AGENT", "标题", "摘要", "批准");
        st.applyFinalCardAt(5L, "", "问", "答", "default", "助手", "Helium", "auto", "low", "",
                List.of(), List.of(), 100L, 5000L, 40.0, 100, 10000, false, "gemini-4-helium", "",
                List.of(sp), "HARNESS", pp, ho);
        st.applyStage(6L, "real-sid", "继续", 0.5f, 200L, null, 5200L);
        HarnessHudState.FeedEntry promoted = st.getFeedForSession("real-sid").stream()
                .filter(e -> !e.isUser()).findFirst().orElseThrow();
        assertEq(1, promoted.steps().size(), "V4.0/P0-9: promoted entry preserves steps");
        assertTrue(promoted.pendingPlan() != null && promoted.pendingPlan().turnId() == 9L,
                "V4.0/P0-9: promoted entry preserves pendingPlan");
        assertTrue(promoted.handoffOffer() != null && "h9".equals(promoted.handoffOffer().id()),
                "V4.0/P0-9: promoted entry preserves handoffOffer");
    }

    private static void testV50_ProtocolV15ChunksStreamingDraftsReceiptsAndArtifacts() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // 1. MOD_VERSION & Protocol v1.5 negotiation
        assertEq("5.7.5", HarnessHudState.MOD_VERSION, "V5.7.5: MOD_VERSION=5.7.5");
        assertEq(5, HarnessHudState.PROTOCOL_MINOR, "V5.0: PROTOCOL_MINOR=5");
        assertEq("{\"op\":\"HELLO\",\"v\":1,\"protocolMinor\":5,\"modVersion\":\"5.4.4\",\"activeMode\":\"CHAT\"}",
                HarnessHudState.buildHelloJson(5, "5.4.4", HarnessHudState.UiMode.CHAT),
                "V5.4.4: HELLO advertises protocolMinor=5 & modVersion=5.4.4");

        // 2. FRAME_CHUNK reassembly (out-of-order, <=4 chunks, invalid rejected, TTL cleanup)
        assertTrue(st.ingestFrameChunk("fc-1", 1, 2, "\"ok\":true}", 1000L) == null, "V5.0: partial chunk 1/2 waits");
        String full = st.ingestFrameChunk("fc-1", 0, 2, "{\"op\":\"PONG\",", 1100L);
        assertEq("{\"op\":\"PONG\",\"ok\":true}", full, "V5.0: out-of-order FRAME_CHUNK reassembles cleanly");
        assertEq(0, st.getPendingChunkCount(), "V5.0: completed chunk buffer cleaned up");
        assertTrue(st.ingestFrameChunk("fc-bad", 0, 5, "x", 1200L) == null, "V5.0: >4 chunks rejected");
        st.ingestFrameChunk("fc-stale", 0, 2, "half", 1000L);
        assertEq(1, st.getPendingChunkCount(), "V5.0: stale chunk buffered");
        st.ingestFrameChunk("fc-other", 0, 2, "a", 12_000L);
        assertEq(1, st.getPendingChunkCount(), "V5.0: stale >10s chunk evicted");

        // 3. maxHarnessQuestionLength=2400 & per-domain draft isolation
        var chatSess1 = new HarnessHudState.SessionItem("chat-a", "闲聊A", "default", 2, 100L, true, "CHAT", false);
        var chatSess2 = new HarnessHudState.SessionItem("chat-b", "闲聊B", "default", 1, 90L, false, "CHAT", false);
        var tel = new HarnessHudState.TelemetrySnapshot(
                2_000_000_000_000L, 19.95, 19.92, 18.4, 27.2, List.of(18.1, 18.4, 19.0),
                "world", -4, -2, "主城保护区", 1200, "10x12x10", 5, 2, "paper_tick_sampler");
        st.applyHelloAckV15(
                5, 600, 2400, 0L, "", false, 1L, true,
                "default", "流徽助手", "GPT-OSS 120B", "管理", "auto", "low", "high", "xhigh",
                List.of("low", "medium", "high"), true, List.of(), List.of(),
                List.of(chatSess1, chatSess2), true, "CHAT", true, List.of(),
                List.of(), true, new HarnessHudState.OverviewData("world", "12:00", 5, 2, "chat-a", "闲聊A"),
                true, 2_000_000_000_000L, "CHAT", true, false, true, "", false, tel, 2_000_000_000_000L
        );
        assertTrue(st.supportsV15(), "V5.0: supportsV15() true");
        assertEq(600, st.getEffectiveMaxQuestionCodepoints(), "V5.0: CHAT limit=600");
        assertEq(19.95, st.getTelemetry().tps1m(), "V5.0: telemetry tps1m synced");
        assertEq(3, st.getTelemetry().msptHistory().size(), "V5.0: telemetry msptHistory synced");

        st.setInputDraft("聊天私房草稿");
        st.setUiMode(HarnessHudState.UiMode.HARNESS);
        assertEq("", st.getInputDraft(), "V5.0: HARNESS starts with clean isolated draft");
        assertEq(2400, st.getEffectiveMaxQuestionCodepoints(), "V5.0: HARNESS limit=2400");
        String longLog = "E".repeat(2400);
        st.setInputDraft(longLog + "OVERFLOW");
        assertEq(2400, HarnessHudState.codePointLength(st.getInputDraft()), "V5.0: HARNESS accepts exact 2400 cp log");
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        assertEq("聊天私房草稿", st.getInputDraft(), "V5.0: switching back to CHAT restores private draft intact");

        // 4. sessionsComplete=false NEVER deletes local sessions outside partial page!
        var chatSessPage = new HarnessHudState.SessionItem("chat-c", "分页新会话", "default", 1, 200L, false, "CHAT", false);
        st.applyHelloAckV15(
                5, 600, 2400, 0L, "", false, 1L, true,
                "default", "流徽助手", "GPT-OSS 120B", "管理", "auto", "low", "high", "xhigh",
                List.of("low", "medium", "high"), true, List.of(), List.of(),
                List.of(chatSessPage), true, "CHAT", false, List.of(),
                List.of(), true, new HarnessHudState.OverviewData("world", "12:01", 5, 2, "chat-a", "闲聊A"),
                true, 2_000_000_001_000L, "CHAT", true, false, true, "", false, tel, 2_000_000_001_000L
        );
        assertEq(3, st.getSessions().size(), "V5.0: partial sessionsComplete=false preserves chat-a & chat-b while upserting chat-c");

        // 5. STREAM_DELTA seq deduplication & clearing on FINAL_CARD
        st.applyStreamDelta(99L, "h-1", "HARNESS", 0L, "你好", 5000L);
        st.applyStreamDelta(99L, "h-1", "HARNESS", 0L, "重复", 5010L);
        st.applyStreamDelta(99L, "h-1", "HARNESS", 1L, "世界", 5020L);
        assertEq("你好世界", st.getStreamingText(), "V5.0: STREAM_DELTA deduplicates seq & concatenates cleanly");

        // 6. artifacts[] + undoStack + FINAL_CARD clears stream
        var art = new HarnessHudState.ArtifactItem(
                "AUDIT_ROLLBACK", "重载插件", "已核验通过", "LOW", "VERIFIED",
                "pre", "p1", "hash1", 42L, "h-1", 1L, false, false, "undo-99", "AUD-001", 120L,
                List.of("old"), List.of("new"), List.of(), List.of(), List.of(), "零报错",
                19.9, 18.0, 22.0, 0, "", 5100L);
        st.applyFinalCardAt(99L, "h-1", "问题", "完成", "default", "总控", "GPT-OSS", "auto", "low", "",
                List.of(), List.of(), 120L, 5100L, 120.0, 500, 128000, false, "gpt-oss", "",
                List.of(), "HARNESS", null, null, List.of(art));
        assertEq("", st.getStreamingText(), "V5.0: FINAL_CARD clears streaming buffer");
        assertEq(1, st.getUndoStack().size(), "V5.0: undoToken recorded in UndoStack");
        assertEq("undo-99", st.getUndoStack().get(0).undoToken(), "V5.0: undoToken matches");

        // 7. HANDOFF_RESULT honest receipt
        assertTrue(st.markHandoffDecisionSubmitted("ho-9", "APPROVED"), "V5.0: handoff submitted");
        assertTrue(st.getHandoffResult("ho-9") == null, "V5.0: receipt null until server confirms");
        st.applyHandoffResult("ho-9", "APPLIED", "AGENT", "task-7", "已在 Agent 创建哨兵");
        assertTrue(st.getHandoffResult("ho-9").isApplied(), "V5.0: HANDOFF_RESULT marks APPLIED");
        assertEq("task-7", st.getHandoffResult("ho-9").targetRef(), "V5.0: targetRef preserved");

        // 8. WATCHDOG_TPS_LT, ESCALATE_PROPOSAL, UNDO_AUDIT, hash-bound APPROVE_HANDOFF JSON
        assertEq("{\"op\":\"APPROVE_HANDOFF\",\"handoffId\":\"ho-9\",\"payloadSha256\":\"abcdef0123456789\"}",
                HarnessHudState.buildApproveHandoffJson("ho-9", "abcdef0123456789"),
                "V5.0: hash-bound APPROVE_HANDOFF JSON");
        assertEq("{\"op\":\"ESCALATE_PROPOSAL\",\"proposalId\":\"prop-1\",\"turnId\":42,\"sessionId\":\"h-1\",\"generation\":1}",
                HarnessHudState.buildEscalateProposalJson("prop-1", 42L, "h-1", 1L),
                "V5.0: ESCALATE_PROPOSAL JSON");
        assertEq("{\"op\":\"UNDO_AUDIT\",\"undoToken\":\"undo-99\"}",
                HarnessHudState.buildUndoAuditJson("undo-99"),
                "V5.0: UNDO_AUDIT JSON");
        var wdTask = new HarnessHudState.AgentTaskItem(
                "wd1", "TPS哨兵", "低于18报警", "WATCHDOG_TPS_LT", "", 0L, 0L, true, "TOAST", 0, 0L, "", 18.0, 15);
        assertTrue(wdTask.isWatchdog(), "V5.0: WATCHDOG_TPS_LT recognized");
        assertEq("TPS < 18.0 for 15s", wdTask.formatCountdown(5000L), "V5.0: watchdog countdown label");
        assertTrue(HarnessHudState.buildAgentCreateTaskJsonV15("TPS哨兵", "报警", "WATCHDOG_TPS_LT", 0, "", 18.0, 15, "TOAST")
                .contains("\"threshold\":18.0,\"sustainSec\":15"), "V5.0: watchdog create JSON carries threshold & sustainSec");

        // 9. Spawn guard (400ms)
        st.notePlanDisplayed(555L, 10_000L);
        assertTrue(st.isPlanSpawnGuarded(555L, 10_200L), "V5.0: plan guarded within 400ms");
        assertTrue(!st.isPlanSpawnGuarded(555L, 10_401L), "V5.0: plan unlocked after 400ms");
    }

    private static void testV52_MotionEngineAndThinkingTickerSelector() {
        net.liuhui.ai.hud.imgui.AiMotionEngine motion = new net.liuhui.ai.hud.imgui.AiMotionEngine();

        // 1. Spring convergence + finite clamping on huge / negative / NaN dt
        var sp = new net.liuhui.ai.hud.imgui.AiMotionEngine.SpringState(0.0f);
        float overshootPeak = 0.0f;
        for (int i = 0; i < 90; i++) {
            float v = sp.step(100.0f, 340.0f, 24.0f, 1.0f / 60.0f);
            assertTrue(Float.isFinite(v), "V5.2: spring stays finite");
            if (v > overshootPeak) overshootPeak = v;
        }
        assertTrue(overshootPeak > 100.0f, "V5.2: rail spring (340/24) has subtle overshoot");
        assertTrue(Math.abs(sp.pos - 100.0f) < 0.01f && sp.vel == 0.0f, "V5.2: spring snaps cleanly to target");

        float afterNan = sp.step(50.0f, Float.NaN, Float.POSITIVE_INFINITY, Float.NaN);
        assertTrue(Float.isFinite(afterNan), "V5.2: NaN inputs never poison spring");
        sp.pos = Float.NaN;
        float recovered = sp.step(42.0f, 280.0f, 26.0f, 999.0f);
        assertTrue(Float.isFinite(recovered) && Math.abs(recovered - 42.0f) < 0.01f, "V5.2: NaN pos recovers cleanly");

        // 2. Easing & shimmer helpers
        assertEq(0.0f, net.liuhui.ai.hud.imgui.AiMotionEngine.easeOutCubic(-1.0f), "V5.2: easeOutCubic clamps <0");
        assertEq(1.0f, net.liuhui.ai.hud.imgui.AiMotionEngine.easeOutCubic(2.0f), "V5.2: easeOutCubic clamps >1");
        float sh = net.liuhui.ai.hud.imgui.AiMotionEngine.shimmerOffset(900L, 1800L);
        assertTrue(Math.abs(sh - 0.5f) < 0.001f, "V5.2: shimmerOffset midpoint");

        // 3. Accordion height smoothing (expand & collapse, never negative)
        for (int i = 0; i < 10; i++) {
            motion.stepAccordionHeight("live", 120.0f, 1.0f / 60.0f);
        }
        float midExpand = motion.getAccordionHeight("live");
        assertTrue(midExpand > 5.0f && midExpand < 125.0f, "V5.2: accordion smoothly expands");
        for (int i = 0; i < 90; i++) {
            motion.stepAccordionHeight("live", 120.0f, 1.0f / 60.0f);
        }
        assertTrue(Math.abs(motion.getAccordionHeight("live") - 120.0f) < 0.5f, "V5.2: accordion settles at target height");
        for (int i = 0; i < 90; i++) {
            float ch = motion.stepAccordionHeight("live", 0.0f, 1.0f / 60.0f);
            assertTrue(ch >= 0.0f, "V5.2: accordion height never negative");
        }
        assertEq(0.0f, motion.getAccordionHeight("live"), "V5.2: accordion collapses cleanly to 0");

        // 4. Entry appear map strictly capped at <= 128
        for (long id = 1L; id <= 200L; id++) {
            float a = motion.stepEntryAppear(id, 0.016f);
            assertTrue(a > 0.0f && a <= 1.0f, "V5.2: entry appear normalized");
        }
        assertTrue(motion.getEntryAppearMapSize() <= 128, "V5.2: entryAppear map capped <= 128");

        // 5. Popup entrance progress over 140ms & drawer springs
        assertEq(0.0f, motion.stepPopupAnim("MODEL", 1000L), "V5.2: popup starts at 0");
        assertTrue(Math.abs(motion.stepPopupAnim("MODEL", 1070L) - 0.5f) < 0.01f, "V5.2: popup halfway at 70ms");
        assertEq(1.0f, motion.stepPopupAnim("MODEL", 1200L), "V5.2: popup completes at 140ms+");
        assertEq(0.0f, motion.stepPopupAnim("THINK", 1200L), "V5.2: switching popup restarts entrance");
        float hw = motion.stepHistoryDrawerW(248.0f, 1.0f / 60.0f);
        assertTrue(hw > 0.0f && hw < 248.0f, "V5.2: history drawer slides smoothly");

        // 6. Active thinking step ticker transitions
        var t1 = motion.stepTicker("live", "s1", "正在读取区块", 1000L);
        assertEq(1.0f, t1.progress(), "V5.2: initial ticker step starts settled");
        var t2 = motion.stepTicker("live", "s2", "分析实体热点", 1500L);
        assertTrue(t2.switched(), "V5.2: step change flags transition");
        assertEq("正在读取区块", t2.prevLabel(), "V5.2: previous label retained for cross-fade");
        assertEq("分析实体热点", t2.activeLabel(), "V5.2: new label active");
        var t2Mid = motion.stepTicker("live", "s2", "分析实体热点", 1600L);
        assertTrue(Math.abs(t2Mid.progress() - 0.5f) < 0.01f, "V5.2: ticker halfway at 100ms/200ms");

    }

    private static void testV54_SecurityAndUxHardening() {
        HarnessHudState st = HarnessHudState.get();
        st.resetOnDisconnect();

        // 1. H04: FRAME_CHUNK bounded pending backlog & oversized chunk rejection
        long now = 50_000L;
        String oversized = "X".repeat(HarnessHudState.MAX_CHUNK_DATA_CHARS + 1);
        assertTrue(st.ingestFrameChunk("big-1", 0, 2, oversized, now) == null,
                "V5.4 H04: oversized FRAME_CHUNK rejected");
        assertEq(0, st.getPendingChunkCount(), "V5.4 H04: oversized chunk leaves 0 pending");
        for (int i = 0; i < 25; i++) {
            st.ingestFrameChunk("f-" + i, 0, 2, "part0", now + i);
        }
        assertTrue(st.getPendingChunkCount() <= HarnessHudState.MAX_PENDING_FRAME_CHUNKS,
                "V5.4 H04: pending FRAME_CHUNK backlog strictly capped <= " + HarnessHudState.MAX_PENDING_FRAME_CHUNKS);

        // 2. H05: Streaming bubble scoped strictly to active mode & session
        st.setUiMode(HarnessHudState.UiMode.HARNESS);
        st.applyStreamDelta(101L, "sess-h1", "HARNESS", 1L, "排查日志中...", now + 100);
        assertTrue(st.isStreamingVisibleForCurrentView(), "V5.4 H05: streaming visible in originating HARNESS mode");
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        assertTrue(!st.isStreamingVisibleForCurrentView(), "V5.4 H05: HARNESS stream hidden after switching to CHAT mode");
        st.setUiMode(HarnessHudState.UiMode.HARNESS);
        assertTrue(st.isStreamingVisibleForCurrentView(), "V5.4 H05: HARNESS stream visible again in HARNESS mode");

        // 3. H03: Mixin frame liveness tracker
        assertTrue(!st.isImGuiMixinActive(now), "V5.4 H03: mixin inactive before first render");
        st.markImGuiFrameRendered(now);
        assertTrue(st.isImGuiMixinActive(now + 500L), "V5.4 H03: mixin active within 2.5s window");
        assertTrue(!st.isImGuiMixinActive(now + 3_000L), "V5.4 H03: mixin marked stale after >2.5s for Classic fallback");

        // 4. P0-07: Retry readOnly resolution stays read-only in CHAT/AGENT
        assertTrue(HarnessHudState.resolveRetryReadOnly(HarnessHudState.UiMode.CHAT, true, false),
                "V5.4 P0-07: CHAT retry always forces readOnly=true");
        assertTrue(HarnessHudState.resolveRetryReadOnly(HarnessHudState.UiMode.AGENT, true, false),
                "V5.4 P0-07: AGENT retry always forces readOnly=true");
        assertTrue(!HarnessHudState.resolveRetryReadOnly(HarnessHudState.UiMode.HARNESS, true, false),
                "V5.4 P0-07: HARNESS approval mode preserves write retry when card was writable");

        // 5. V5.4.1 Dot H02/H03: Mode-scoped STAGE never overwrites foreground CHAT session; undo pending state clears on error
        st.resetOnDisconnect();
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        st.applyStage(201L, "sess-harness-bg", "HARNESS", "OBSERVE", 0.4f, 120L, null, now + 200);
        assertTrue(!"sess-harness-bg".equals(st.getActiveSessionId()),
                "V5.4.1 H02: background HARNESS STAGE never overwrites foreground CHAT activeSessionId");
        st.markUndoTokenPending("undo-tok-7");
        assertTrue(st.isUndoTokenPending("undo-tok-7") && !st.isUndoTokenReverted("undo-tok-7"),
                "V5.4.1 H03: sending undo marks pending, NOT prematurely reverted");
        st.applyErrorCard(0L, "", "UNDO_FAILED", false, true, false, "回滚失败", 0L, "", "", List.of(), "HARNESS");
        assertTrue(!st.isUndoTokenPending("undo-tok-7"),
                "V5.4.1 H03: UNDO_FAILED control error clears pending undo state");

        // 6. V5.4.2 Dot HUD-05: Cross-domain DELTA/FINAL never promotes empty activeSessionId; duplicate FINAL is idempotent!
        st.resetOnDisconnect();
        st.setUiMode(HarnessHudState.UiMode.AGENT);
        st.applyStreamDelta(301L, "sess-harness-late", "HARNESS", 1L, "late chunk", now + 300);
        assertTrue(!"sess-harness-late".equals(st.getActiveSessionId()),
                "V5.4.2 HUD-05: cross-domain HARNESS DELTA never promotes empty AGENT activeSessionId");
        st.onLocalNewChatStarted();
        assertEq("", st.getStreamingText(), "V5.4.2 HUD-05: onLocalNewChatStarted clears stale streamingBuffer");
        st.setUiMode(HarnessHudState.UiMode.CHAT);
        st.applyFinalCardAt(302L, "sess-chat-1", "q", "reply1", "default", "助手", "3.0-Flash",
                "", "", "", List.of(), List.of(), 100L, now + 400, 50.0, 100, 10000, true,
                "gemini-3-flash-preview", "", List.of(), "CHAT", null, null, List.of());
        int countAfterFirst = st.getFeed().size();
        st.applyFinalCardAt(302L, "sess-chat-1", "q", "reply1", "default", "助手", "3.0-Flash",
                "", "", "", List.of(), List.of(), 100L, now + 410, 50.0, 100, 10000, true,
                "gemini-3-flash-preview", "", List.of(), "CHAT", null, null, List.of());
        assertEq(countAfterFirst, st.getFeed().size(),
                "V5.4.2 HUD-05: duplicate FINAL_CARD for closed requestId is strictly idempotent");

        st.resetOnDisconnect();
    }

    private static void testV56_CustomAvatarSsrfPrivacyConfirmAndServerGating() throws Exception {
        // 1. Version alignment
        assertEq("5.7.5", HarnessHudState.MOD_VERSION, "V5.7.5: MOD_VERSION bumped to 5.7.5");

        // 2. CustomAvatarLoader local file validation + square crop/scale + magic bytes + size/dim limits
        Path tmpDir = Files.createTempDirectory("liuhui_hud_v56_av_");
        try {
            // Valid non-square PNG (200x120 -> center-cropped & scaled to 128x128 RGBA)
            Path validPng = tmpDir.resolve("my_agent.png");
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 120, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            javax.imageio.ImageIO.write(img, "png", validPng.toFile());
            var okRes = CustomAvatarLoader.loadLocalAvatar(validPng);
            assertTrue(okRes.ok(), "V5.6 D4: valid PNG loaded cleanly");
            assertEq(CustomAvatarLoader.OUTPUT_SIZE, okRes.width(), "V5.6 D4: output width=128");
            assertEq(CustomAvatarLoader.OUTPUT_SIZE, okRes.height(), "V5.6 D4: output height=128");
            assertEq(128 * 128 * 4, okRes.rgbaBytes().length, "V5.6 D4: exact 128x128x4 RGBA buffer");

            // Fake PNG (HTML bytes with .png extension) rejected by magic-byte check
            Path fakePng = tmpDir.resolve("fake.png");
            Files.writeString(fakePng, "<html>not a png</html>");
            assertTrue(!CustomAvatarLoader.loadLocalAvatar(fakePng).ok(), "V5.6 D4: fake PNG rejected by magic bytes");

            // Oversized > 2 MB file rejected
            Path bigPng = tmpDir.resolve("huge.png");
            byte[] huge = new byte[(int) CustomAvatarLoader.MAX_FILE_BYTES + 16];
            huge[0] = (byte) 0x89; huge[1] = 0x50; huge[2] = 0x4E; huge[3] = 0x47;
            huge[4] = 0x0D; huge[5] = 0x0A; huge[6] = 0x1A; huge[7] = 0x0A;
            Files.write(bigPng, huge);
            assertTrue(!CustomAvatarLoader.loadLocalAvatar(bigPng).ok(), "V5.6 D4: >2MB file rejected");

            // Oversized dimension > 2048 rejected
            Path widePng = tmpDir.resolve("wide.png");
            java.awt.image.BufferedImage wideImg = new java.awt.image.BufferedImage(2049, 16, java.awt.image.BufferedImage.TYPE_INT_RGB);
            javax.imageio.ImageIO.write(wideImg, "png", widePng.toFile());
            assertTrue(!CustomAvatarLoader.loadLocalAvatar(widePng).ok(), "V5.6 D4: >2048px dimension rejected");

            // V5.6.0 Carbon A-P0-02: Tiny (<100B) crafted PNG header claiming 10000x10000 rejected via ImageReader header check WITHOUT OOM raster allocation!
            Path bombPng = tmpDir.resolve("oom_bomb.png");
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            baos.write(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
            byte[] ihdr = new byte[]{
                    'I', 'H', 'D', 'R',
                    0x00, 0x00, 0x27, 0x10, // width = 10000
                    0x00, 0x00, 0x27, 0x10, // height = 10000
                    8, 2, 0, 0, 0           // 8-bit RGB
            };
            java.util.zip.CRC32 crc = new java.util.zip.CRC32();
            crc.update(ihdr);
            int ihdrCrc = (int) crc.getValue();
            baos.write(new byte[]{0, 0, 0, 13});
            baos.write(ihdr);
            baos.write(new byte[]{(byte) (ihdrCrc >>> 24), (byte) (ihdrCrc >>> 16), (byte) (ihdrCrc >>> 8), (byte) ihdrCrc});
            baos.write(new byte[]{0, 0, 0, 0, 'I', 'E', 'N', 'D', (byte) 0xAE, 0x42, 0x60, (byte) 0x82});
            Files.write(bombPng, baos.toByteArray());
            assertTrue(Files.size(bombPng) < 100L, "V5.6 A-P0-02: crafted 10000x10000 PNG bomb is < 100 bytes");
            var bombRes = CustomAvatarLoader.loadLocalAvatar(bombPng);
            assertTrue(!bombRes.ok() && bombRes.errorMessage().contains("10000x10000"),
                    "V5.6 A-P0-02: 10000x10000 PNG bomb rejected cleanly via ImageReader header BEFORE raster decode");

            // Unsupported extension & URL rejected by local loader
            Path txtFile = tmpDir.resolve("note.txt");
            Files.writeString(txtFile, "hello");
            assertTrue(!CustomAvatarLoader.loadLocalAvatar(txtFile).ok(), "V5.6 D4: non-image extension rejected");
            assertTrue(!CustomAvatarLoader.loadLocalAvatar("https://cdn.example.com/a.png").ok(),
                    "V5.6 D4: URL rejected by local file picker");
            assertTrue(!CustomAvatarLoader.loadLocalAvatar(tmpDir.resolve("missing.png")).ok(),
                    "V5.6 D4: missing file rejected");

            // Client SSRF URL guard (incl. Carbon A-P2-02 IPv6 transition prefixes & 192.0.0.0/24, 192.0.2.0/24)
            CustomAvatarLoader.DnsResolver dns = host -> switch (host) {
                case "cdn.example.com" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("93.184.216.34")};
                case "loop.local" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("127.0.0.1")};
                case "priv.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("192.168.1.5")};
                case "cgnat.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("100.64.0.1")};
                case "meta.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("169.254.169.254")};
                case "v6loop.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("::1")};
                case "compat.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("::127.0.0.1")};
                case "nat64.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("64:ff9b::10.0.0.1")};
                case "nat64loc.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("64:ff9b:1::8.8.8.8")};
                case "six2four.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("2002:c0a8:0101::1")};
                case "teredo.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("2001:0000:c0a8:0101::1")};
                case "testnet.test" -> new java.net.InetAddress[]{java.net.InetAddress.getByName("192.0.2.1")};
                default -> throw new java.net.UnknownHostException(host);
            };
            assertTrue(CustomAvatarLoader.validateRemoteAvatarUrl("https://cdn.example.com/a.png", dns).allowed(),
                    "V5.6 D4: public HTTPS URL allowed");
            for (String bad : List.of("http://cdn.example.com/a.png", "https://loop.local/a.png",
                    "https://priv.test/a.png", "https://cgnat.test/a.png", "https://meta.test/a.png", "https://v6loop.test/a.png",
                    "https://compat.test/a.png", "https://nat64.test/a.png", "https://nat64loc.test/a.png",
                    "https://six2four.test/a.png", "https://teredo.test/a.png", "https://testnet.test/a.png")) {
                assertTrue(!CustomAvatarLoader.validateRemoteAvatarUrl(bad, dns).allowed(),
                        "V5.6 D4+A-P2-02: client SSRF guard blocks " + bad);
            }

            // 3. HudPreferencesStore customAgentAvatarPath persistence & reset
            Path prefFile = tmpDir.resolve("hud_v56.properties");
            HarnessHudState st = HarnessHudState.get();
            st.resetOnDisconnect();
            st.setCustomAgentAvatarPath(validPng.toString());
            assertTrue(HudPreferencesStore.save(prefFile, HudPreferencesStore.snapshotFrom(st)),
                    "V5.6 D4: preferences saved with customAgentAvatarPath");
            var loaded = HudPreferencesStore.load(prefFile);
            assertEq(validPng.toString(), loaded.customAgentAvatarPath(),
                    "V5.6 D4: customAgentAvatarPath persisted across reload");
            st.setCustomAgentAvatarPath("");
            HudPreferencesStore.save(prefFile, HudPreferencesStore.snapshotFrom(st));
            assertEq("", HudPreferencesStore.load(prefFile).customAgentAvatarPath(),
                    "V5.6 D4: reset clears customAgentAvatarPath");

            // 4. Server-driven FREE/PRO capability gating (zero client lock!) + Privacy consent + Agent greeting
            st.resetOnDisconnect();
            st.setUiMode(HarnessHudState.UiMode.AGENT);
            assertEq(HarnessHudState.UiMode.AGENT, st.getUiMode(), "V5.6 D5: initially in AGENT mode");
            st.applyV56Capabilities(false, "FREE", true, "2026-12-v1", "");
            assertTrue(!st.canUseAgent(), "V5.6 D5: FREE server hides Agent tab");
            assertEq("FREE", st.getServerEdition(), "V5.6 D5: serverEdition=FREE");
            assertEq(HarnessHudState.UiMode.CHAT, st.getUiMode(), "V5.6 D5: FREE server clamps AGENT -> CHAT cleanly");
            assertTrue(st.isPrivacyConsentRequired() && "2026-12-v1".equals(st.getPrivacyConsentVersion()),
                    "V5.6 Gate A: privacyConsentRequired synced from HELLO_ACK");
            st.clearPrivacyConsentRequired();
            assertTrue(!st.isPrivacyConsentRequired(), "V5.6 Gate A: privacyConsentRequired clears after acceptance");
            st.applyV56Capabilities(true, "PRO", false, "2026-12-v1", "早安，小徽！记得今日签到哦。");
            assertTrue(st.canUseAgent() && "PRO".equals(st.getServerEdition()), "V5.6 D5: PRO server unlocks Agent dynamically");
            assertEq("早安，小徽！记得今日签到哦。", st.getAgentGreeting(), "V5.6 D2: dynamic personalized agentGreeting synced");
            st.resetOnDisconnect();
        } finally {
            try (var walk = Files.walk(tmpDir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (Exception ignored) {}
                });
            }
        }
    }

    private static void testV57_LocalExportAndEphemeralCreativeIsolation() throws Exception {
        Path tmpDir = Files.createTempDirectory("liuhui_hud_v57_");
        try {
            assertEq("5.7.5", HarnessHudState.MOD_VERSION, "V5.7.5: MOD_VERSION bumped to 5.7.5");
            String safeFn = HudChatExporter.sanitizeTitleForFilename("../../etc/passwd:bad*<>|?");
            assertTrue(!safeFn.contains("..") && !safeFn.contains("/") && !safeFn.contains("\\")
                    && !safeFn.contains(":") && !safeFn.contains("*"),
                    "V5.7: filename sanitizer strips path traversal & illegal Windows chars: " + safeFn);
            assertTrue(HudChatExporter.sanitizeTitleForFilename("CON").startsWith("chat_"),
                    "V5.7: Windows reserved device name CON escaped safely");

            List<HarnessHudState.FeedEntry> stdFeed = List.of(
                    new HarnessHudState.FeedEntry(1L, true, false, "default", "玩家",
                            "帮我写一份主城游览路线，勿泄露 sk-" + "secret1234567890", "", List.of(), List.of(), 0L, -1.0),
                    new HarnessHudState.FeedEntry(2L, false, false, "default", "流徽助手 sk-" + "BadgeSecret1234567890",
                            "推荐先逛故宫，再乘环线列车。", "", List.of(new HarnessHudState.TraceItem("kb_search", "RAW_TOOL_INTERNAL_DUMP", 12L, true)),
                            List.of(), 420L, 65.0),
                    new HarnessHudState.FeedEntry(3L, false, true, "default", "流徽助手",
                            "ERROR_CARD_INTERNAL", "", List.of(), List.of(), 50L, -1.0)
            );
            long fixedTs = 1_800_000_000_000L;
            String secretTitle = "../../故宫:路线*? sk-" + "TestKey12345678901234567890";
            var mdRes = HudChatExporter.exportSessionMarkdown(tmpDir, secretTitle, stdFeed, false, fixedTs);
            assertTrue(mdRes.ok() && mdRes.file() != null && Files.isRegularFile(mdRes.file()),
                    "V5.7 Track A: standard session exports .md cleanly");
            Path expectedDir = tmpDir.toAbsolutePath().normalize().resolve("liuhui-ai-exports");
            assertTrue(mdRes.file().toAbsolutePath().normalize().startsWith(expectedDir),
                    "V5.7 Track A: exported file strictly confined under <mcRunDir>/liuhui-ai-exports/");
            assertTrue(mdRes.fileName().startsWith("chat_") && mdRes.fileName().endsWith(".md")
                            && !mdRes.fileName().contains("故宫") && !mdRes.fileName().contains("sk-TestKey"),
                    "V5.7 AI-P1-07: neutral unique filename chat_<ts>_<4hex>.md contains NO session title or secrets: " + mdRes.fileName());
            assertTrue(!mdRes.message().contains("sk-TestKey") && !mdRes.message().contains("故宫"),
                    "V5.7 AI-P1-07: export success toast contains NO raw session title");
            String mdBody = Files.readString(mdRes.file());
            assertTrue(mdBody.contains("Exported at") && mdBody.contains(HudChatExporter.AI_DISCLAIMER_EN) && mdBody.contains("Redaction"),
                    "V5.7 Track A + AI-P1-07: header includes export timestamp, AI disclaimer & honest redaction scope note");
            assertTrue(mdBody.contains("帮我写一份主城游览路线") && mdBody.contains("推荐先逛故宫"),
                    "V5.7 Track A: visible user + assistant turns exported");
            assertTrue(!mdBody.contains("sk-" + "secret1234567890")
                            && !mdBody.contains("sk-" + "TestKey12345678901234567890")
                            && !mdBody.contains("sk-" + "BadgeSecret1234567890")
                            && mdBody.contains("[REDACTED]"),
                    "V5.7 AI-P1-07: secrets uniformly scrubbed across title, badge, and message body in Markdown");
            assertTrue(!mdBody.contains("RAW_TOOL_INTERNAL_DUMP") && !mdBody.contains("ERROR_CARD_INTERNAL"),
                    "V5.7 Track A: tool debug dumps & error cards excluded");

            // AI-P1-07: Two exports within the EXACT same second MUST create two distinct files (CREATE_NEW, zero overwrite!)
            var mdRes2 = HudChatExporter.exportSessionMarkdown(tmpDir, secretTitle, stdFeed, false, fixedTs);
            assertTrue(mdRes2.ok() && mdRes2.file() != null && !mdRes2.file().equals(mdRes.file())
                            && Files.isRegularFile(mdRes.file()) && Files.isRegularFile(mdRes2.file()),
                    "V5.7 AI-P1-07: same-second consecutive exports create two distinct files without overwrite");

            var jsonRes = HudChatExporter.exportSessionJson(tmpDir, secretTitle, stdFeed, false, fixedTs);
            assertTrue(jsonRes.ok() && jsonRes.fileName().startsWith("chat_") && jsonRes.fileName().endsWith(".json"),
                    "V5.7 Track A + AI-P1-07: JSON helper uses neutral filename");
            String jsonBody = Files.readString(jsonRes.file());
            assertTrue(!jsonBody.contains("sk-" + "TestKey12345678901234567890")
                            && !jsonBody.contains("sk-" + "BadgeSecret1234567890")
                            && !jsonBody.contains("sk-" + "secret1234567890"),
                    "V5.7 AI-P1-07: JSON export uniformly scrubs title, badge/author, and message body");

            var ephExportBlocked = HudChatExporter.exportSessionMarkdown(tmpDir, "创意稿", stdFeed, true, fixedTs);
            assertTrue(!ephExportBlocked.ok() && ephExportBlocked.file() == null,
                    "V5.7 Track B: ephemeral session MUST hard-block local export");

            HarnessHudState st = HarnessHudState.get();
            st.resetOnDisconnect();
            assertTrue(!st.isEphemeralEnabled() && !st.isEphemeralSessionActive() && st.canExportCurrentSession(),
                    "V5.7: standard session starts non-ephemeral with export enabled");
            st.setUiMode(HarnessHudState.UiMode.EPHEMERAL);
            assertEq(HarnessHudState.UiMode.CHAT, st.getUiMode(),
                    "V5.7: cannot enter EPHEMERAL when server ephemeralEnabled=false");

            // AI-P1-05: In CHAT mode, watermark MUST remain empty even if ephemeralEnabled=true!
            st.setInputDraft("normal chat draft");
            st.applyV57EphemeralCapabilities(true, true, 24, "Steve · 198.51.*.* · qq12345", 1L);
            assertTrue(st.isEphemeralEnabled() && st.isEphemeralRequireHudWatermark() && st.getEphemeralTtlHours() == 24,
                    "V5.7: HELLO_ACK ephemeral fields synced");
            assertEq("", st.getEphemeralWatermarkText(),
                    "V5.7 AI-P1-05: watermark MUST be empty when uiMode != EPHEMERAL");
            assertTrue(!st.isEphemeralSessionActive() && st.canExportCurrentSession(),
                    "V5.7: standard CHAT has zero watermark & export enabled even when ephemeral is available");

            // Enter EPHEMERAL and receive EPHEMERAL HELLO_ACK with watermark + cached turn
            st.setUiMode(HarnessHudState.UiMode.EPHEMERAL);
            st.applyV57EphemeralCapabilities(true, true, 24, "Steve · 198.51.*.* · qq12345", 1L);
            assertEq(HarnessHudState.UiMode.EPHEMERAL, st.getUiMode(), "V5.7: switched into EPHEMERAL mode");
            assertEq("Steve · 198.51.*.* · qq12345", st.getEphemeralWatermarkText(),
                    "V5.7 AI-P1-05: watermark populated ONLY while uiMode == EPHEMERAL");
            assertTrue(st.isEphemeralSessionActive() && !st.canExportCurrentSession(),
                    "V5.7: EPHEMERAL session disables export & enables viewport watermark");

            // AI-P1-03: Generation increment unconditionally evicts cached ephemeral feed in RAM even on empty message list!
            st.applyFinalCardAt(101L, "ephemeral", "secret Q", "secret A",
                    "ephemeral", "临时创意", "creative", "", "", "",
                    List.of(), List.of(), 120L, System.currentTimeMillis(),
                    45.0, 10, 10000, true, "creative", "");
            assertTrue(!st.getFeedForSession("ephemeral").isEmpty(), "V5.7 AI-P1-03: cached ephemeral feed populated");
            st.applyV57EphemeralCapabilities(true, true, 24, "Steve · 198.51.*.* · qq12345", 2L);
            assertTrue(st.getFeedForSession("ephemeral").isEmpty() && st.getEphemeralGeneration() == 2L,
                    "V5.7 AI-P1-03: advancing ephemeralGeneration unconditionally clears cached ephemeral turns in RAM");

            // AI2-P1-03: Authoritative HELLO_ACK reconciliation evicts naturally expired turns (BOTH partial AND full expiry!)
            st.applyFinalCardAt(102L, "ephemeral", "old expired Q", "old expired A",
                    "ephemeral", "临时创意", "creative", "", "", "",
                    List.of(), List.of(), 100L, System.currentTimeMillis(),
                    40.0, 10, 10000, true, "creative", "");
            st.applyFinalCardAt(103L, "ephemeral", "fresh Q", "fresh A",
                    "ephemeral", "临时创意", "creative", "", "", "",
                    List.of(), List.of(), 100L, System.currentTimeMillis(),
                    40.0, 10, 10000, true, "creative", "");
            assertTrue(st.getFeedForSession("ephemeral").size() >= 4,
                    "V5.7 AI2-P1-03: both old and fresh ephemeral turns cached before expiry sync");
            // AI2-P1-03 + AI3-P1-05: Exact HarnessNetworking HELLO_ACK sequence with newGen > oldGen + partial expiry!
            // MUST evict expired turn AND PRESERVE surviving fresh turn (never wipe fresh turn after applyHelloAckV15!)
            st.prepareV57EphemeralHandshake(true, 5L);
            st.applyHelloAckV15(
                    5, 600, 2400, 0L, "", false, 0L, false,
                    "default", "助手", "std", "玩家", "auto", "low", "low", "low", List.of("low"), true,
                    List.of(), List.of(), List.of(), true, "EPHEMERAL", true,
                    List.of(
                            new HarnessHudState.SessionMessageItem("user", "fresh Q", 2000L),
                            new HarnessHudState.SessionMessageItem("assistant", "fresh A", 2001L)
                    ),
                    List.of(), false,
                    new HarnessHudState.OverviewData("w", "12:00", 1, 0, "ephemeral", "临时创意私聊"), true,
                    System.currentTimeMillis(), "EPHEMERAL", false, false, false, "", false, null, System.currentTimeMillis());
            st.applyV57EphemeralCapabilities(true, true, 24, "Steve · 198.51.*.* · qq12345", 5L);
            var partialFeed = st.getFeedForSession("ephemeral");
            assertEq(2, partialFeed.size(), "V5.7 AI3-P1-05: partial expiry with newGen>oldGen keeps surviving 2 entries intact");
            assertEq("fresh Q", partialFeed.get(0).text(), "V5.7 AI3-P1-05: fresh user turn retained after full HELLO_ACK flow");
            assertEq("fresh A", partialFeed.get(1).text(), "V5.7 AI3-P1-05: fresh assistant turn retained after full HELLO_ACK flow");
            // Full expiry: server sends empty activeSessionMessages with newGen=6 -> cached ephemeral feed cleared completely!
            st.prepareV57EphemeralHandshake(true, 6L);
            st.applyHelloAckV15(
                    5, 600, 2400, 0L, "", false, 0L, false,
                    "default", "助手", "std", "玩家", "auto", "low", "low", "low", List.of("low"), true,
                    List.of(), List.of(), List.of(), true, "EPHEMERAL", true,
                    List.of(),
                    List.of(), false,
                    new HarnessHudState.OverviewData("w", "12:00", 1, 0, "ephemeral", "临时创意私聊"), true,
                    System.currentTimeMillis(), "EPHEMERAL", false, false, false, "", false, null, System.currentTimeMillis());
            st.applyV57EphemeralCapabilities(true, true, 24, "Steve · 198.51.*.* · qq12345", 6L);
            assertTrue(st.getFeedForSession("ephemeral").isEmpty(),
                    "V5.7 AI2-P1-03: full expiry (empty server list) clears cached ephemeral turns completely");

            // AI-P1-06: Server-driven revocation / mode switch MUST isolate drafts AND wipe EPHEMERAL draft!
            st.setInputDraft("secret ephemeral draft");
            st.prepareV57EphemeralHandshake(false);
            st.applyHelloAckV15(
                    5, 600, 2400, 0L, "", false, 0L, false,
                    "default", "助手", "std", "玩家", "auto", "low", "low", "low", List.of("low"), true,
                    List.of(), List.of(), List.of(), true, "CHAT", true, List.of(), List.of(), false, null, false,
                    System.currentTimeMillis(), "CHAT", false, false, false, "", false, null, System.currentTimeMillis());
            st.applyV57EphemeralCapabilities(false, true, 24, "", 2L);
            assertEq(HarnessHudState.UiMode.CHAT, st.getUiMode(),
                    "V5.7 AI-P1-06: revoking ephemeralEnabled forces clean exit back to CHAT");
            assertEq("normal chat draft", st.getInputDraft(),
                    "V5.7 AI-P1-06: CHAT composer restores CHAT draft and NEVER leaks 'secret ephemeral draft'");
            assertEq("", st.getDraftForMode(HarnessHudState.UiMode.EPHEMERAL),
                    "V5.7 AI-P1-06: EPHEMERAL draft bucket wiped on revocation");
            assertTrue(st.getEphemeralWatermarkText().isEmpty() && st.canExportCurrentSession(),
                    "V5.7 AI-P1-05: watermark cleared & export restored on return to CHAT");

            // AI-P1-06: "New Chat" in EPHEMERAL mode emits CLEAR_SESSION("ephemeral"), NEVER NEW_CHAT(mode="CHAT")!
            assertEq("CLEAR_SESSION", HarnessHudState.resolveNewChatWireOp(HarnessHudState.UiMode.EPHEMERAL),
                    "V5.7 AI-P1-06: New Chat in EPHEMERAL sends CLEAR_SESSION");
            assertEq("ephemeral", HarnessHudState.resolveNewChatWireTarget(HarnessHudState.UiMode.EPHEMERAL, true, true),
                    "V5.7 AI-P1-06: New Chat in EPHEMERAL targets sessionId=ephemeral (never NEW_CHAT CHAT)");
            assertEq("NEW_CHAT", HarnessHudState.resolveNewChatWireOp(HarnessHudState.UiMode.CHAT),
                    "V5.7 AI-P1-06: New Chat in CHAT still sends NEW_CHAT");
            assertEq("CHAT", HarnessHudState.resolveNewChatWireTarget(HarnessHudState.UiMode.CHAT, true, true),
                    "V5.7 AI-P1-06: New Chat in CHAT targets mode=CHAT");

            // V5.7 Polish: Mainstream provider group normalization (preserving existing groups & adding 17 brands)
            assertEq("Zhipu", HarnessHudState.normalizeProviderGroup("zhipu"), "V5.7 Polish: zhipu -> Zhipu");
            assertEq("Qwen", HarnessHudState.normalizeProviderGroup("dashscope"), "V5.7 Polish: dashscope -> Qwen");
            assertEq("Moonshot", HarnessHudState.normalizeProviderGroup("kimi"), "V5.7 Polish: kimi -> Moonshot");
            assertEq("xAI", HarnessHudState.normalizeProviderGroup("grok"), "V5.7 Polish: grok -> xAI");
            assertEq("NVIDIA", HarnessHudState.normalizeProviderGroup("NVIDIA NIM"), "V5.7 Polish: NVIDIA NIM -> NVIDIA");
            assertEq("MiniMax", HarnessHudState.normalizeProviderGroup("minimax"), "V5.7 Polish: minimax -> MiniMax");
            assertEq("Doubao", HarnessHudState.normalizeProviderGroup("ark"), "V5.7 Polish: ark -> Doubao");
            assertEq("SiliconFlow", HarnessHudState.normalizeProviderGroup("siliconflow"), "V5.7 Polish: siliconflow -> SiliconFlow");
            assertEq("Cohere", HarnessHudState.normalizeProviderGroup("cohere"), "V5.7 Polish: cohere -> Cohere");
            assertEq("DeepSeek", HarnessHudState.normalizeProviderGroup("deepseek"), "V5.7 Polish: deepseek -> DeepSeek");
            assertEq("OpenAI", HarnessHudState.normalizeProviderGroup("openai"), "V5.7 Polish: openai -> OpenAI");
            assertEq("Anthropic", HarnessHudState.normalizeProviderGroup("claude"), "V5.7 Polish: claude -> Anthropic");
            st.resetOnDisconnect();

            // =========================================================================
            // V5.7.2 P0-3: Full EN / ZH Bilingual ChunkHelm HUD & Zero Chinese Leak in EN
            // =========================================================================
            HudI18n.resetForTest();
            try {
                // 1. Auto-detect MC client language (zh_* -> ZH, ALL others -> EN)
                HudI18n.setMode(HudI18n.LangMode.AUTO);
                HudI18n.setDetectedClientLang("en_us");
                assertTrue(!HudI18n.isZh(), "AUTO + en_us -> EN");
                HudI18n.setDetectedClientLang("de_de");
                assertTrue(!HudI18n.isZh(), "AUTO + de_de -> EN fallback");
                HudI18n.setDetectedClientLang("ja_jp");
                assertTrue(!HudI18n.isZh(), "AUTO + ja_jp -> EN fallback");
                HudI18n.setDetectedClientLang("zh_cn");
                assertTrue(HudI18n.isZh(), "AUTO + zh_cn -> ZH");
                HudI18n.setDetectedClientLang("zh_tw");
                assertTrue(HudI18n.isZh(), "AUTO + zh_tw -> ZH");

                // 2. Manual 1-click override (EN on Chinese client for English screenshots!)
                HudI18n.setMode(HudI18n.LangMode.EN_US);
                assertTrue(!HudI18n.isZh(), "Forced EN_US overrides zh_tw client");
                assertEq("en_US", HudI18n.effectiveCode(), "effectiveCode == en_US");

                // 3. Preferences persistence round-trip for language
                Path langPrefsFile = tmpDir.resolve("hud_lang_prefs.properties");
                HudPreferencesStore.save(langPrefsFile, HudPreferencesStore.snapshotFrom(st));
                HudPreferencesStore.Preferences reloadedLang = HudPreferencesStore.load(langPrefsFile);
                assertEq("en_US", reloadedLang.language(), "HudPreferencesStore persists language=en_US");
                HudI18n.setMode(HudI18n.LangMode.ZH_CN);
                HudPreferencesStore.applyTo(reloadedLang, st);
                assertEq(HudI18n.LangMode.EN_US, HudI18n.getMode(), "HudPreferencesStore.applyTo restores language=en_US");

                // 4. Verify ZERO Chinese characters leak in EN_US mode across all core HUD labels & exports
                java.util.regex.Pattern cjk = java.util.regex.Pattern.compile("[\\u4e00-\\u9fff]");
                List<String> enSamples = new ArrayList<>();
                enSamples.add(HudI18n.brandTitle());
                for (HarnessHudState.UiMode m : HarnessHudState.UiMode.values()) enSamples.add(m.label());
                for (HarnessHudState.RightRailTab tab : HarnessHudState.RightRailTab.values()) enSamples.add(tab.label());
                for (HarnessHudState.AgentDrawerTab tab : HarnessHudState.AgentDrawerTab.values()) enSamples.add(tab.label());
                for (String lvl : List.of("auto", "low", "medium", "high", "xhigh", "fixed")) {
                    enSamples.add(HudI18n.thinkingLabel(lvl));
                }
                enSamples.add(HudI18n.localizeRoleBadge("高级建筑师"));
                enSamples.add(HudI18n.localizeModelBadge("自动 · 低"));
                enSamples.add(HudI18n.localizeAgentName("流徽驻守代理"));
                enSamples.add(HudI18n.localizePersonaBadge("✦ 流徽助手"));
                enSamples.add(HudI18n.localizeWorldName("主世界"));
                enSamples.add(HudI18n.localizePlotOrRes("无保护区"));
                enSamples.add(st.getUnsupportedReasonLabel(2));
                var sampleTask = new HarnessHudState.AgentTaskItem("t1", "Reminder", "Daily check", "ON_LOGIN", "", 0L, 0L, true, "TOAST", 0, 0L, "");
                enSamples.add(sampleTask.formatCountdown(1000L));
                var pausedTask = new HarnessHudState.AgentTaskItem("t2", "Paused", "msg", "DAILY_TIME", "20:00", 0L, 0L, false, "TOAST", 0, 0L, "");
                enSamples.add(pausedTask.formatCountdown(1000L));
                enSamples.add(CustomAvatarLoader.loadLocalAvatar("").errorMessage());
                enSamples.add(HudChatExporter.formatMarkdown("Test Chat", List.of(), 1_760_000_000_000L));
                enSamples.add(HudChatExporter.formatJson("Test Chat", List.of(), 1_760_000_000_000L));
                enSamples.add(HudChatExporter.exportSessionMarkdown(tmpDir, "Test Chat", List.of(), true, 1_760_000_000_000L).message());

                // V5.7.2 Round 2 Carbon P1-04 zero-CJK checks on HUD state strings!
                String relNow = HarnessHudState.formatRelativeAge(1_000L, 10_000L);
                assertEq("now", relNow, "EN formatRelativeAge < 60s -> now");
                enSamples.add(relNow);

                var enHandoff = new HarnessHudState.HandoffOfferItem("h1", "CHAT", "AGENT", "Title", "Summary", "");
                assertEq("Approve handoff", enHandoff.actionLabel(), "EN HandoffOfferItem default actionLabel");
                enSamples.add(enHandoff.actionLabel());

                HarnessHudState enState = new HarnessHudState();
                enState.markPendingAgentTaskCreate(true);
                enState.applyAgentSync("Agent", true, 0, List.of(), List.of());
                long nowChk = System.currentTimeMillis();
                enSamples.add(enState.getStatusNotice(nowChk));
                assertEq("Scheduled task synced", enState.getStatusNotice(nowChk), "EN applyAgentSync toast");

                enState.applyAgentPush("in_en1", "t_en1", "", "Body", "TOAST", 1000L, 1, List.of(), 2000L);
                assertTrue(!enState.getAgentInbox().isEmpty(), "EN applyAgentPush inserts inbox item");
                var enPushItem = enState.getAgentInbox().get(0);
                assertEq("Agent Reminder", enPushItem.title(), "EN applyAgentPush default title");
                enSamples.add(enPushItem.title());
                for (var actOpt : enPushItem.actions()) {
                    enSamples.add(actOpt.label());
                }

                enState.applyErrorCard(0L, "", "TEST_ERR", false, true, false, "", 0L, "", "", List.of(), "CHAT");
                nowChk = System.currentTimeMillis();
                enSamples.add(enState.getStatusNotice(nowChk));
                assertTrue(enState.getStatusNotice(nowChk).startsWith("Action failed"), "EN control error fallback");

                enState.setInputDraft("x".repeat(enState.getEffectiveMaxQuestionCodepoints() + 20));
                enSamples.add(enState.getStatusNotice(System.currentTimeMillis()));
                enState.setCreateBotFocusField(0);
                enState.appendCreateBotInput("A".repeat(HarnessHudState.CREATE_BOT_NAME_MAX_CP + 10));
                enSamples.add(enState.getStatusNotice(System.currentTimeMillis()));
                enState.setCreateBotFocusField(1);
                enState.appendCreateBotInput("B".repeat(HarnessHudState.CREATE_BOT_STYLE_MAX_CP + 10));
                enSamples.add(enState.getStatusNotice(System.currentTimeMillis()));

                assertEq("ChunkHelm", HudI18n.brandTitle(), "EN brand title is ChunkHelm");
                assertEq("Chat", HarnessHudState.UiMode.CHAT.label(), "EN CHAT mode");
                assertEq("Personal Agent", HarnessHudState.UiMode.AGENT.label(), "EN AGENT mode");
                assertEq("Ops Harness", HarnessHudState.UiMode.HARNESS.label(), "EN HARNESS mode");
                assertEq("Ephemeral", HarnessHudState.UiMode.EPHEMERAL.label(), "EN EPHEMERAL mode");
                for (String s : enSamples) {
                    assertTrue(!cjk.matcher(s).find(), "V5.7.2 P0-3: EN_US mode MUST NOT leak Chinese chars: " + s);
                }

                // 5. Verify ZH_CN mode labels
                HudI18n.setMode(HudI18n.LangMode.ZH_CN);
                assertEq("ChunkHelm · 助手", HudI18n.brandTitle(), "ZH brand title");
                assertEq("对话", HarnessHudState.UiMode.CHAT.label(), "ZH CHAT mode");
                assertEq("私人代理", HarnessHudState.UiMode.AGENT.label(), "ZH AGENT mode");
                assertEq("工程台", HarnessHudState.UiMode.HARNESS.label(), "ZH HARNESS mode");
                assertEq("无痕会话", HarnessHudState.UiMode.EPHEMERAL.label(), "ZH EPHEMERAL mode");
                assertEq("自动", HudI18n.thinkingLabel("auto"), "ZH Auto thinking");
                assertEq("极高", HudI18n.thinkingLabel("xhigh"), "ZH XHigh thinking");
                assertEq("固定", HudI18n.thinkingLabel("fixed"), "ZH Fixed thinking");

                // =========================================================================
                // V5.7.3: 10-Language Fixed UI Bundles, Locale Mapping, OBS-P3-01 & Prefs
                // =========================================================================
                assertEq(11, HudI18n.LangMode.values().length, "V5.7.3: Settings language selector offers Auto + 10 languages");
                assertEq(10, HudI18nBundles.SUPPORTED_LANGS.size(), "V5.7.3: 10 Fabric HUD language bundles");
                HudI18n.setMode(HudI18n.LangMode.AUTO);
                String[][] localeCases = {
                        {"en_us", "en"}, {"en_gb", "en"}, {"it_it", "en"}, {"", "en"},
                        {"zh_cn", "zh"}, {"zh_sg", "zh"},
                        {"zh_tw", "zh_tw"}, {"zh_hk", "zh_tw"}, {"zh_mo", "zh_tw"},
                        {"ja_jp", "ja"}, {"ko_kr", "ko"}, {"de_de", "de"},
                        {"fr_fr", "fr"}, {"es_es", "es"}, {"es_mx", "es"},
                        {"pt_br", "pt_br"}, {"pt_pt", "pt_br"}, {"ru_ru", "ru"}
                };
                for (String[] tc : localeCases) {
                    HudI18n.setDetectedClientLang(tc[0]);
                    assertEq(tc[1], HudI18n.effectiveBundleCode(), "V5.7.3: AUTO locale map " + tc[0] + " -> " + tc[1]);
                }

                // 100% key parity, non-empty values, placeholder parity, BMP-only, and zero CJK in non-CJK bundles
                java.util.regex.Pattern fmtPat = java.util.regex.Pattern.compile("%(?:\\d+\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?[a-zA-Z%]");
                var enHudBundle = HudI18nBundles.bundle("en");
                assertTrue(enHudBundle.size() >= 60, "V5.7.3: Fabric HUD en bundle has >= 60 fixed UI keys");
                var nonCjk = java.util.Set.of("en", "de", "fr", "es", "pt_br", "ru");
                for (String lang : HudI18nBundles.SUPPORTED_LANGS) {
                    var b = HudI18nBundles.bundle(lang);
                    assertEq(enHudBundle.keySet(), b.keySet(), "V5.7.3: 100% key parity for HUD lang=" + lang);
                    for (var e : enHudBundle.entrySet()) {
                        String key = e.getKey();
                        String enVal = e.getValue();
                        String val = b.get(key);
                        assertTrue(val != null && !val.isBlank(), "V5.7.3: non-empty HUD key " + lang + "." + key);
                        for (int ci = 0; ci < val.length(); ci++) {
                            assertTrue(!Character.isSurrogate(val.charAt(ci)),
                                    "V5.7.3: HUD translation must be strictly BMP (no surrogate emoji): " + lang + "." + key);
                        }
                        List<String> enPh = new ArrayList<>();
                        var mEn = fmtPat.matcher(enVal);
                        while (mEn.find()) enPh.add(mEn.group());
                        List<String> lPh = new ArrayList<>();
                        var mL = fmtPat.matcher(val);
                        while (mL.find()) lPh.add(mL.group());
                        assertEq(enPh, lPh, "V5.7.3: HUD placeholder parity for " + lang + "." + key);
                        if (nonCjk.contains(lang)) {
                            assertTrue(!cjk.matcher(val).find(), "V5.7.3: zero CJK leak in HUD " + lang + "." + key + ": " + val);
                        }
                    }
                }
                // Missing key falls back cleanly to key; unknown lang falls back to EN
                HudI18n.setMode(HudI18n.LangMode.DE);
                assertEq("missing.hud.key", HudI18n.tr("missing.hud.key"), "V5.7.3: missing key fallback");
                assertEq(enHudBundle.get("mode.chat"), HudI18nBundles.get("unknown_xx", "mode.chat"), "V5.7.3: unknown lang EN fallback");
                assertEq("Export .md", HudI18n.t("Export .md", "导出 .md"), "V5.7.3: t() resolves DE bundle");
                HudI18n.setMode(HudI18n.LangMode.FR);
                assertEq("Exporter .md", HudI18n.t("Export .md", "导出 .md"), "V5.7.3: t() resolves FR bundle via English lookup");
                HudI18n.setMode(HudI18n.LangMode.JA);
                assertEq(".md 書き出し", HudI18n.t("Export .md", "导出 .md"), "V5.7.3: t() resolves JA bundle via English lookup");

                // Preferences round-trip for ALL 11 LangModes (Auto + 10 languages)
                for (HudI18n.LangMode lm : HudI18n.LangMode.values()) {
                    HudI18n.setMode(lm);
                    Path pFile = tmpDir.resolve("hud_lang_" + lm.wire() + ".properties");
                    HudPreferencesStore.save(pFile, HudPreferencesStore.snapshotFrom(st));
                    HudPreferencesStore.Preferences loaded = HudPreferencesStore.load(pFile);
                    assertEq(lm.wire(), loaded.language(), "V5.7.3: prefs round-trip language=" + lm.wire());
                    HudI18n.setMode(HudI18n.LangMode.AUTO);
                    HudPreferencesStore.applyTo(loaded, st);
                    assertEq(lm, HudI18n.getMode(), "V5.7.3: prefs applyTo restores " + lm);
                }

                // [OBS-P3-01] HarnessHudState.applyFinalCard with empty/legacy personaBadge NEVER leaks "✦ 流徽助手" in EN!
                HudI18n.setMode(HudI18n.LangMode.EN_US);
                HarnessHudState obsState = new HarnessHudState();
                obsState.applyFinalCard("Hello!", "default", "", "Auto · Low", "", List.of(), List.of(), 100L);
                obsState.applyFinalCard("Hi again!", "default", "✦ 流徽助手", "Auto · Low", "", List.of(), List.of(), 120L);
                for (var entry : obsState.getFeed()) {
                    if (!entry.isUser()) {
                        assertTrue(!entry.personaBadge().contains("流徽助手") && !cjk.matcher(entry.personaBadge()).find(),
                                "V5.7.3 OBS-P3-01: EN feed entry personaBadge must not leak 流徽助手: " + entry.personaBadge());
                    }
                }
                assertEq("✦ ChunkHelm", HudI18n.localizePersonaBadge(""), "V5.7.3 OBS-P3-01: blank badge localized EN");
                assertEq("✦ ChunkHelm", HudI18n.localizePersonaBadge("✦ 流徽助手"), "V5.7.3 OBS-P3-01: legacy badge localized EN");
                assertEq("5.7.5", HarnessHudState.MOD_VERSION, "V5.7.5: HarnessHudState.MOD_VERSION == 5.7.5");
                assertTrue(!cjk.matcher(HarnessHudState.OverviewData.EMPTY.world()).find(),
                        "V5.7.5: OverviewData.EMPTY.world has 0 CJK: " + HarnessHudState.OverviewData.EMPTY.world());
                assertTrue(!cjk.matcher(HarnessHudState.TelemetrySnapshot.EMPTY.plotOrRes()).find(),
                        "V5.7.5: TelemetrySnapshot.EMPTY.plotOrRes has 0 CJK: " + HarnessHudState.TelemetrySnapshot.EMPTY.plotOrRes());

                // =========================================================================
                // V5.7.4 P1: Instant Optimistic Model/Thinking Switch, Stale HELLO_ACK Guard & Error Revert
                // =========================================================================
                HudI18n.setMode(HudI18n.LangMode.EN_US);
                HarnessHudState optSt = new HarnessHudState();
                List<HarnessHudState.AvailableModelItem> optModels = List.of(
                        new HarnessHudState.AvailableModelItem("auto", "Auto (Helium)", "Auto routing", "high",
                                List.of("low", "medium", "high"), 128_000, "Auto", "OK", 0, 120, "AUTO", false),
                        new HarnessHudState.AvailableModelItem("glm-4.7-flash", "GLM 4.7 Flash", "Zhipu fast", "high",
                                List.of("low", "medium", "high"), 128_000, "Zhipu", "OK", 0, 180, "MORE", false),
                        new HarnessHudState.AvailableModelItem("nvidia/nemotron-3-ultra-550b-a55b", "Nemotron 3 Ultra", "NVIDIA", "xhigh",
                                List.of("low", "medium", "high", "xhigh"), 128_000, "NVIDIA NIM", "OK", 0, 210, "MORE", false)
                );
                long t0 = System.currentTimeMillis();
                optSt.applyHelloAckRich(5, 800, 0L, "", false, 0L, false,
                        "default", "✦ ChunkHelm", "Auto (Helium) · Low", "Owner",
                        "auto", "low", "high", "xhigh", List.of("low", "medium", "high"),
                        Boolean.TRUE, List.of(), List.of(), List.of(), false, null,
                        optModels, true, HarnessHudState.OverviewData.EMPTY, false, t0, "CHAT",
                        true, false, true, "", false, t0);
                assertEq("auto", optSt.getActiveModelId(), "V5.7.4: initial model auto");
                assertEq("low", optSt.getActiveThinkingEffort(), "V5.7.4: initial thinking low");
                assertTrue(!optSt.isOptimisticModelPrefPending(), "V5.7.4: initially not pending");

                // Click GLM 4.7 Flash + High thinking -> updates IMMEDIATELY (<1ms, before any server ACK!)
                optSt.selectModelLocally("glm-4.7-flash");
                optSt.selectSupportedStopByIndex(2); // "high"
                assertEq("glm-4.7-flash", optSt.getActiveModelId(), "V5.7.4: instant optimistic activeModelId");
                assertEq("GLM 4.7 Flash", optSt.getActiveModelShortLabel(), "V5.7.4: instant optimistic shortLabel");
                assertEq("high", optSt.getActiveThinkingEffort(), "V5.7.4: instant optimistic thinking effort");
                assertTrue(optSt.getModelBadge().contains("GLM 4.7 Flash"), "V5.7.4: instant optimistic pill badge: " + optSt.getModelBadge());
                assertTrue(optSt.isOptimisticModelPrefPending(), "V5.7.4: pending flag active until server ACK");

                // Out-of-order stale HELLO_ACK carrying old "auto"/"low" within 1500ms MUST NOT flicker back!
                long tStale = System.currentTimeMillis();
                optSt.applyHelloAckRich(5, 800, 0L, "", false, 0L, false,
                        "default", "✦ ChunkHelm", "Auto (Helium) · Low", "Owner",
                        "auto", "low", "high", "xhigh", List.of("low", "medium", "high"),
                        Boolean.TRUE, List.of(), List.of(), List.of(), false, null,
                        optModels, true, HarnessHudState.OverviewData.EMPTY, false, tStale, "CHAT",
                        true, false, true, "", false, tStale);
                assertEq("glm-4.7-flash", optSt.getActiveModelId(), "V5.7.4: stale HELLO_ACK does NOT flicker model back");
                assertEq("high", optSt.getActiveThinkingEffort(), "V5.7.4: stale HELLO_ACK does NOT flicker thinking back");

                // Confirming HELLO_ACK arrives -> reconciles cleanly and clears pending flag
                long tConfirm = System.currentTimeMillis();
                optSt.applyHelloAckRich(5, 800, 0L, "", false, 0L, false,
                        "default", "✦ ChunkHelm", "GLM 4.7 Flash · High", "Owner",
                        "glm-4.7-flash", "high", "high", "xhigh", List.of("low", "medium", "high"),
                        Boolean.TRUE, List.of(), List.of(), List.of(), false, null,
                        optModels, true, HarnessHudState.OverviewData.EMPTY, false, tConfirm, "CHAT",
                        true, false, true, "✓ Model switched to GLM 4.7 Flash", false, tConfirm);
                assertEq("glm-4.7-flash", optSt.getActiveModelId(), "V5.7.4: confirmed activeModelId");
                assertEq("high", optSt.getActiveThinkingEffort(), "V5.7.4: confirmed activeThinkingEffort");
                assertTrue(!optSt.isOptimisticModelPrefPending(), "V5.7.4: pending flag cleared after matching HELLO_ACK");

                // Next optimistic switch rejected by explicit server control error -> reverts cleanly to last confirmed!
                optSt.selectModelLocally("nvidia/nemotron-3-ultra-550b-a55b");
                assertEq("nvidia/nemotron-3-ultra-550b-a55b", optSt.getActiveModelId(), "V5.7.4: optimistic switch to Nemotron");
                optSt.applyErrorCard(0L, "", "MODEL_UNCONFIGURED", false, true, false,
                        "Provider not configured for this model.", 0L, "", "", List.of(), "CHAT");
                assertEq("glm-4.7-flash", optSt.getActiveModelId(), "V5.7.4: explicit MODEL_UNCONFIGURED reverts cleanly");
                assertEq("high", optSt.getActiveThinkingEffort(), "V5.7.4: explicit MODEL_UNCONFIGURED restores thinking");
                assertTrue(!optSt.isOptimisticModelPrefPending(), "V5.7.4: pending flag cleared on error revert");

                // V5.7.5: Closed-HUD Ctrl+P rising-edge debounce + F1 hudHidden suppression
                optSt.setDrawerOpen(false);
                optSt.setPinnedMiniHud(false);
                optSt.resetClosedHudCtrlPLatch();
                assertTrue(optSt.handleClosedHudCtrlP(true, true), "V5.7.5: Ctrl+P rising edge toggles pin ON");
                assertTrue(optSt.isPinnedMiniHud(), "V5.7.5: pinnedMiniHud is now true");
                assertTrue(!optSt.handleClosedHudCtrlP(true, true), "V5.7.5: holding Ctrl+P does NOT flicker");
                assertTrue(optSt.isPinnedMiniHud(), "V5.7.5: still pinned while held");
                assertTrue(optSt.shouldRenderPinnedMiniHud(false), "V5.7.5: renders when F1 hudHidden=false & drawer closed");
                assertTrue(!optSt.shouldRenderPinnedMiniHud(true), "V5.7.5: suppressed when F1 hudHidden=true");
                optSt.handleClosedHudCtrlP(false, false); // release
                assertTrue(optSt.handleClosedHudCtrlP(true, true), "V5.7.5: second Ctrl+P rising edge unpins");
                assertTrue(!optSt.isPinnedMiniHud(), "V5.7.5: pinnedMiniHud is now false");

                // V5.7.5 R3 Mod A (HELMA-R2-P1-01): Explicit manual mode > serverForcedLang > detectedClientLang (and serverForcedLang isolated from detectedClientLang)
                HudI18n.resetForTest();
                HudI18n.setDetectedClientLang("zh_cn");
                HudI18n.setMode(HudI18n.LangMode.AUTO);
                HudI18n.setServerForcedLang("en");
                assertEq("en", HudI18n.effectiveBundleCode(), "V5.7.5 R3: AUTO + serverForcedLang=en keeps EN even on zh_cn client (0 EN-server leak)");
                assertEq("zh_cn", HudI18n.getDetectedClientLang(), "V5.7.5 R3: detectedClientLang NEVER clobbered by serverForcedLang");
                HudI18n.setMode(HudI18n.LangMode.JA);
                assertEq("ja", HudI18n.effectiveBundleCode(), "V5.7.5 R3: explicit manual JA takes priority over serverForcedLang=en");
                HudI18n.setMode(HudI18n.LangMode.AUTO);
                assertEq("en", HudI18n.effectiveBundleCode(), "V5.7.5 R3: switching back to AUTO honors serverForcedLang=en while connected");
                HudI18n.clearServerForcedLang();
                assertEq("zh", HudI18n.effectiveBundleCode(), "V5.7.5 R3: clearing serverForcedLang restores intact detected zh_cn");
                HudI18n.setDetectedClientLang("fr_fr");
                HudI18n.setServerForcedLang("ko");
                optSt.resetOnDisconnect();
                assertEq("fr", HudI18n.effectiveBundleCode(), "V5.7.5 R3: resetOnDisconnect clears serverForcedLang back to detected fr_fr");

                // V5.7.5 R2 Mod B: pinnedMiniHud persistence round-trip (Ctrl+P -> save -> reload -> true; toggle off -> save -> reload -> false)
                Path pinPrefsFile = tmpDir.resolve("v575_r2_pin_prefs.properties");
                optSt.setPinnedMiniHud(false);
                optSt.resetClosedHudCtrlPLatch();
                assertTrue(optSt.handleClosedHudCtrlP(true, true), "V5.7.5 R2: Ctrl+P pins mini-HUD");
                assertTrue(HudPreferencesStore.save(pinPrefsFile, HudPreferencesStore.snapshotFrom(optSt)), "V5.7.5 R2: save pinnedMiniHud=true");
                HarnessHudState reloadedPin = new HarnessHudState();
                HudPreferencesStore.applyTo(HudPreferencesStore.load(pinPrefsFile), reloadedPin);
                assertTrue(reloadedPin.isPinnedMiniHud(), "V5.7.5 R2: reloaded pinnedMiniHud == true");
                reloadedPin.togglePinnedMiniHud();
                assertTrue(HudPreferencesStore.save(pinPrefsFile, HudPreferencesStore.snapshotFrom(reloadedPin)), "V5.7.5 R2: save pinnedMiniHud=false");
                HarnessHudState reloadedUnpin = new HarnessHudState();
                HudPreferencesStore.applyTo(HudPreferencesStore.load(pinPrefsFile), reloadedUnpin);
                assertTrue(!reloadedUnpin.isPinnedMiniHud(), "V5.7.5 R2: reloaded pinnedMiniHud == false");

                // V5.7.5 R2 Mod B: HudChatExporter.formatJson escapes disclaimer cleanly & state preserves 15-arg AgentTaskItem / 9-arg AgentInboxItem / 23-arg FeedEntry
                String jsonExp = HudChatExporter.formatJson("My Session", List.of(), System.currentTimeMillis());
                assertTrue(jsonExp.contains("\"disclaimer\": \"") && jsonExp.contains("\"title\": \"My Session\""), "V5.7.5 R2: formatJson valid with escaped disclaimer");
                HarnessHudState stPreserve = new HarnessHudState();
                var origTask = new HarnessHudState.AgentTaskItem(
                        "t1", "TPS Watch", "Alert", "TPS_WATCHDOG", "TPS<17.5", 0L, 60L, true, "TOAST", 2, 100L, "OK", 17.5, 20, 300);
                var origInbox = new HarnessHudState.AgentInboxItem(
                        "i1", "t1", "Alert", "Body", "UNREAD", 100L, List.of(), "parent_t0", "CHAT");
                stPreserve.applyAgentSync("Agent", true, 1, List.of(origTask), List.of(origInbox));
                stPreserve.applyLocalAgentTaskToggle("t1", false);
                var toggledTask = stPreserve.getAgentTasks().get(0);
                assertEq(17.5, toggledTask.threshold(), "V5.7.5 R2: applyLocalAgentTaskToggle preserves threshold");
                assertEq(20, toggledTask.sustainSec(), "V5.7.5 R2: applyLocalAgentTaskToggle preserves sustainSec");
                assertEq(300, toggledTask.intervalSec(), "V5.7.5 R2: applyLocalAgentTaskToggle preserves intervalSec");
                stPreserve.markAgentReadLocally();
                var readInbox = stPreserve.getAgentInbox().get(0);
                assertEq("parent_t0", readInbox.parentTaskId(), "V5.7.5 R2: markAgentReadLocally preserves parentTaskId");
                assertEq("CHAT", readInbox.notifyMode(), "V5.7.5 R2: markAgentReadLocally preserves notifyMode");
            } finally {
                HudI18n.resetForTest();
            }
        } finally {
            try (var walk = Files.walk(tmpDir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (Exception ignored) {}
                });
            }
        }
    }

    private static void assertNoUnpairedSurrogates(String s, String label) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isHighSurrogate(c)) {
                assertTrue(i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1)),
                        label + ": dangling high surrogate at " + i);
                i++;
            } else {
                assertTrue(!Character.isLowSurrogate(c), label + ": dangling low surrogate at " + i);
            }
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        passed++;
    }

    private static void assertEq(Object exp, Object act, String msg) {
        if (!java.util.Objects.equals(exp, act)) {
            throw new AssertionError("FAIL: " + msg + " | expected=" + exp + ", actual=" + act);
        }
        passed++;
    }
}
