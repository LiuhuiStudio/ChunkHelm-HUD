package net.liuhui.ai.hud;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.networking.v1.C2SPlayChannelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.class_1109;
import net.minecraft.class_1144;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_239;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3417;
import net.minecraft.class_3965;
import net.minecraft.class_7923;
import net.minecraft.class_8710;
import net.minecraft.class_9129;
import net.minecraft.class_9139;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Byte-for-byte compatible raw-UTF8 CustomPayload bridge for Paper channel {@code liuhui:ai_harness} (Protocol v1.5).
 * Backwards-compatible with v1.1..v1.4 servers while advertising protocolMinor=5 and modVersion="5.0.0".
 * Supports FRAME_CHUNK reassembly (<=4 chunks), STREAM_DELTA, HANDOFF_RESULT, telemetry, artifacts[],
 * ESCALATE_PROPOSAL, UNDO_AUDIT, WATCHDOG_TPS_LT, contextChips, and live lookingAt raycast.
 */
public final class HarnessNetworking {

    public static final class_2960 CHANNEL = class_2960.method_60655("liuhui", "ai_harness");
    public static final int PROTOCOL_VERSION = 1;
    public static final int PROTOCOL_MINOR = HarnessHudState.PROTOCOL_MINOR;
    public static final String MOD_VERSION = HarnessHudState.MOD_VERSION;
    private static final int MAX_BYTES = 30_000;
    private static final Gson GSON = new Gson();

    public record RawJsonPayload(byte[] bytes) implements class_8710 {
        public static final class_8710.class_9154<RawJsonPayload> ID = new class_8710.class_9154<>(CHANNEL);
        public static final class_9139<class_9129, RawJsonPayload> CODEC = class_9139.method_56438(
                (payload, buf) -> {
                    byte[] data = payload.bytes() == null ? new byte[0] : payload.bytes();
                    buf.writeBytes(data);
                },
                buf -> {
                    int readable = buf.readableBytes();
                    if (readable <= 0) return new RawJsonPayload(new byte[0]);
                    if (readable > MAX_BYTES) {
                        buf.skipBytes(readable);
                        return new RawJsonPayload(new byte[0]);
                    }
                    byte[] data = new byte[readable];
                    buf.readBytes(data);
                    return new RawJsonPayload(data);
                }
        );

        @Override
        public class_8710.class_9154<? extends class_8710> method_56479() {
            return ID;
        }
    }

    private static boolean registered = false;

    private HarnessNetworking() {}

    public static void register() {
        if (registered) return;
        registered = true;
        PayloadTypeRegistry.playC2S().register(RawJsonPayload.ID, RawJsonPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RawJsonPayload.ID, RawJsonPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(RawJsonPayload.ID, (payload, ctx) -> {
            byte[] raw = payload.bytes();
            if (raw == null || raw.length == 0) return;
            String json = new String(raw, StandardCharsets.UTF_8);
            class_310 client = ctx.client();
            client.execute(() -> handleMessage(client, json));
        });
        C2SPlayChannelEvents.REGISTER.register((handler, sender, client, channels) -> {
            if (channels != null && channels.contains(CHANNEL)) {
                client.execute(() -> {
                    if (client.field_1755 instanceof HarnessDrawerScreen) {
                        HarnessHudState.get().setDrawerOpen(true);
                    }
                    sendHello();
                });
            }
        });
    }

    private static void handleMessage(class_310 client, String json) {
        try {
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
            String op = str(obj, "op");
            HarnessHudState st = HarnessHudState.get();
            switch (op) {
                case "FRAME_CHUNK" -> {
                    String reassembled = st.ingestFrameChunk(
                            str(obj, "frameId"),
                            intVal(obj, "idx", -1),
                            intVal(obj, "total", 0),
                            str(obj, "data"),
                            System.currentTimeMillis()
                    );
                    if (reassembled != null && !reassembled.isEmpty()) {
                        handleMessage(client, reassembled);
                    }
                }
                case "STREAM_DELTA" -> st.applyStreamDelta(
                        longVal(obj, "requestId", 0L),
                        str(obj, "sessionId"),
                        str(obj, "mode"),
                        longVal(obj, "seq", -1L),
                        str(obj, "deltaText"),
                        System.currentTimeMillis()
                );
                case "HANDOFF_RESULT" -> {
                    st.applyHandoffResult(
                            str(obj, "handoffId"),
                            str(obj, "status"),
                            str(obj, "targetMode"),
                            str(obj, "targetRef"),
                            str(obj, "message")
                    );
                    if ("APPLIED".equalsIgnoreCase(str(obj, "status")) && st.supportsV13()) {
                        sendAgentList();
                    }
                }
                case "HELLO_ACK" -> handleHelloAck(obj, st);
                case "STAGE" -> {
                    String stepId = str(obj, "stepId");
                    String category = str(obj, "category");
                    String stageName = str(obj, "stageName");
                    String label = str(obj, "label");
                    String detail = str(obj, "detail");
                    String stepStatus = str(obj, "stepStatus");
                    String subagentName = str(obj, "subagentName");
                    long elapsedMs = longVal(obj, "elapsedMs", 0L);
                    String phase = str(obj, "phase");
                    String effectivePhase = (!stageName.isBlank() && (phase.isBlank() || !phase.contains(stageName)))
                            ? (phase.isBlank() ? stageName : (stageName + " · " + phase))
                            : phase;
                    HarnessHudState.StageStepItem step = null;
                    if (!stepId.isBlank() || !label.isBlank()) {
                        step = new HarnessHudState.StageStepItem(
                                stepId.isBlank() ? effectivePhase : stepId,
                                !stageName.isBlank() ? stageName : (category.isBlank() ? "TOOL" : category),
                                label.isBlank() ? effectivePhase : label,
                                detail,
                                stepStatus.isBlank() ? "RUNNING" : stepStatus,
                                elapsedMs,
                                subagentName
                        );
                    }
                    float stageProg = floatVal(obj, "progress", 0.25f);
                    st.applyStage(
                            longVal(obj, "requestId", 0L),
                            str(obj, "sessionId"),
                            str(obj, "mode"),
                            effectivePhase,
                            stageProg,
                            elapsedMs,
                            step,
                            System.currentTimeMillis()
                    );
                }
                case "FINAL_CARD" -> handleFinalCard(client, obj, st);
                case "AGENT_SYNC" -> handleAgentSync(obj, st);
                case "AGENT_PUSH" -> {
                    List<HarnessHudState.AgentActionOption> opts = parseAgentActions(obj);
                    String nMode = str(obj, "notifyMode");
                    st.applyAgentPush(
                            str(obj, "inboxId"),
                            str(obj, "taskId"),
                            str(obj, "parentTaskId"),
                            str(obj, "title"),
                            str(obj, "message"),
                            nMode,
                            longVal(obj, "createdAtMs", 0L),
                            intVal(obj, "unreadCount", st.getAgentUnreadCount() + 1),
                            opts,
                            longVal(obj, "serverNowMs", 0L),
                            System.currentTimeMillis()
                    );
                    if (!"SILENT".equalsIgnoreCase(nMode)) {
                        playFeedbackSound(client, false);
                    }
                }
                case "ERROR_CARD" -> {
                    List<HarnessHudState.SuggestedModelItem> suggested = new ArrayList<>();
                    if (obj.has("suggestedModels") && obj.get("suggestedModels").isJsonArray()) {
                        for (JsonElement el : obj.getAsJsonArray("suggestedModels")) {
                            if (!el.isJsonObject()) continue;
                            JsonObject s = el.getAsJsonObject();
                            String sid = str(s, "id");
                            if (sid.isBlank()) continue;
                            suggested.add(new HarnessHudState.SuggestedModelItem(
                                    sid, str(s, "label"), str(s, "providerGroup"), intVal(s, "latencyMs", -1)));
                        }
                    }
                    String errCode = str(obj, "code");
                    String errMode = str(obj, "mode");
                    boolean cancelled = boolVal(obj, "cancelled", "CANCELLED".equalsIgnoreCase(errCode));
                    boolean controlError = boolVal(obj, "controlError", false);
                    boolean readOnly = boolVal(obj, "readOnly", false);
                    st.applyErrorCard(
                            longVal(obj, "requestId", 0L),
                            str(obj, "sessionId"),
                            errCode,
                            cancelled,
                            controlError,
                            readOnly,
                            str(obj, "message"),
                            longVal(obj, "elapsedMs", 0L),
                            str(obj, "failedModelId"),
                            str(obj, "retryQuestion"),
                            suggested,
                            errMode
                    );
                    if (!cancelled) {
                        playFeedbackSound(client, true);
                    }
                }
                case "PONG" -> { }
                default -> { }
            }
        } catch (Throwable ignored) {}
    }

    private static void handleHelloAck(JsonObject obj, HarnessHudState st) {
        List<HarnessHudState.PersonaItem> items = parsePersonas(obj, "personas", false);
        List<HarnessHudState.PersonaItem> customItems = parsePersonas(obj, "customPersonas", true);

        boolean hasSessionsField = obj.has("sessions") && obj.get("sessions").isJsonArray();
        List<HarnessHudState.SessionItem> sessionItems = new ArrayList<>();
        if (hasSessionsField) {
            for (JsonElement el : obj.getAsJsonArray("sessions")) {
                if (!el.isJsonObject()) continue;
                JsonObject s = el.getAsJsonObject();
                String sMode = str(s, "mode");
                if (sMode.isBlank()) sMode = str(obj, "activeMode");
                if (sMode.isBlank()) sMode = st.getUiMode().wire();
                sessionItems.add(new HarnessHudState.SessionItem(
                        str(s, "id"), str(s, "title"), str(s, "personaId"),
                        intVal(s, "turnCount", 0),
                        longVal(s, "updatedAt", 0L),
                        boolVal(s, "active", false),
                        sMode,
                        boolVal(s, "pinned", false)));
            }
        }
        List<HarnessHudState.SessionMessageItem> activeMsgs = null;
        if (obj.has("activeSessionMessages") && obj.get("activeSessionMessages").isJsonArray()) {
            activeMsgs = new ArrayList<>();
            for (JsonElement el : obj.getAsJsonArray("activeSessionMessages")) {
                if (!el.isJsonObject()) continue;
                JsonObject sm = el.getAsJsonObject();
                String text = str(sm, "text");
                if (text.isEmpty()) continue;
                activeMsgs.add(new HarnessHudState.SessionMessageItem(
                        str(sm, "role"), text, longVal(sm, "ts", 0L)));
            }
        }
        boolean availableModelsAuthoritative = obj.has("availableModels") && obj.get("availableModels").isJsonArray();
        List<HarnessHudState.AvailableModelItem> modelItems = new ArrayList<>();
        if (availableModelsAuthoritative) {
            for (JsonElement el : obj.getAsJsonArray("availableModels")) {
                if (!el.isJsonObject()) continue;
                JsonObject m = el.getAsJsonObject();
                List<String> mSup = parseStringArray(m, "supportedThinking");
                int ctxWin = intVal(m, "contextWindow", 128_000);
                String provGroup = str(m, "providerGroup");
                if (provGroup.isBlank()) provGroup = "Other";
                String health = str(m, "healthStatus");
                if (health.isBlank()) health = "OK";
                modelItems.add(new HarnessHudState.AvailableModelItem(
                        str(m, "id"), str(m, "label"), str(m, "desc"),
                        str(m, "maxThinking"), mSup, ctxWin,
                        provGroup, health, intVal(m, "cooldownSec", 0), intVal(m, "latencyMs", -1),
                        str(m, "tierGroup"), boolVal(m, "autoDiscovered", false)));
            }
        }
        List<String> activeSup = (obj.has("supportedThinking") && obj.get("supportedThinking").isJsonArray())
                ? parseStringArray(obj, "supportedThinking") : null;
        Boolean autoFallbackFlag = (obj.has("autoFallback") && obj.get("autoFallback").isJsonPrimitive())
                ? obj.get("autoFallback").getAsBoolean() : null;

        HarnessHudState.OverviewData ov = null;
        boolean hasActiveSessionIdField = false;
        if (obj.has("overview") && obj.get("overview").isJsonObject()) {
            JsonObject o = obj.getAsJsonObject("overview");
            int ctxMax = intVal(o, "contextMaxTokens", 128_000);
            int effCtxMax = intVal(o, "effectiveContextMaxTokens", ctxMax);
            ov = new HarnessHudState.OverviewData(
                    str(o, "world"), str(o, "beijingTime"),
                    intVal(o, "onlinePlayers", 0), intVal(o, "activeTrains", 0),
                    str(o, "activeSessionId"), str(o, "activeSessionTitle"),
                    intVal(o, "customPersonaCap", 3), doubleVal(o, "lastTokPerSec", -1.0),
                    intVal(o, "contextUsedTokens", 0), ctxMax, effCtxMax > 0 ? effCtxMax : ctxMax,
                    boolVal(o, "contextEstimated", true),
                    intVal(o, "agentUnreadCount", 0), intVal(o, "agentTaskCount", 0),
                    str(o, "playerName"), str(o, "balanceText"),
                    str(o, "lpGroupName"), str(o, "lpGroupDisplay"), str(o, "worldId"));
            hasActiveSessionIdField = o.has("activeSessionId");
        }
        HarnessHudState.TelemetrySnapshot telemetry = parseTelemetry(obj);

        boolean hasActiveRequestSessionId = obj.has("activeRequestSessionId")
                && !obj.get("activeRequestSessionId").isJsonNull();
        boolean hasActiveSessionGeneration = obj.has("activeSessionGeneration")
                && !obj.get("activeSessionGeneration").isJsonNull();

        boolean srvEphemeralEnabled = boolVal(obj, "ephemeralEnabled", false);
        long srvEphemeralGen = longVal(obj, "ephemeralGeneration", 0L);
        // V5.7.0 AI3-P1-05: Evict stale ephemeral cache & advance ephemeralGeneration BEFORE applyHelloAckV15 hydrates surviving turns!
        st.prepareV57EphemeralHandshake(srvEphemeralEnabled, srvEphemeralGen);
        st.applyHelloAckV15(
                intVal(obj, "protocolMinor", 1),
                intVal(obj, "maxQuestionLength", HarnessHudState.MAX_QUESTION_CODEPOINTS),
                intVal(obj, "maxHarnessQuestionLength", HarnessHudState.MAX_HARNESS_QUESTION_CODEPOINTS),
                longVal(obj, "activeRequestId", 0L),
                str(obj, "activeRequestSessionId"),
                hasActiveRequestSessionId,
                longVal(obj, "activeSessionGeneration", 0L),
                hasActiveSessionGeneration,
                str(obj, "activePersonaId"),
                str(obj, "activePersonaBadge"),
                str(obj, "modelBadge"),
                str(obj, "roleBadge"),
                str(obj, "selectedModel"),
                str(obj, "selectedThinking"),
                str(obj, "maxThinking"),
                str(obj, "userMaxThinking"),
                activeSup,
                autoFallbackFlag,
                items, customItems, sessionItems, hasSessionsField,
                str(obj, "sessionsScope"),
                boolVal(obj, "sessionsComplete", true),
                activeMsgs,
                modelItems, availableModelsAuthoritative, ov, hasActiveSessionIdField,
                longVal(obj, "serverNowMs", 0L),
                str(obj, "activeMode"),
                boolVal(obj, "canUseHarness", true),
                boolVal(obj, "harnessRestricted", false),
                boolVal(obj, "canAdjustThinking", true),
                str(obj, "notice"),
                boolVal(obj, "noticeError", false),
                telemetry,
                System.currentTimeMillis()
        );
        st.applyV56Capabilities(
                boolVal(obj, "canUseAgent", true),
                str(obj, "serverEdition"),
                boolVal(obj, "privacyConsentRequired", false),
                str(obj, "privacyConsentVersion"),
                str(obj, "agentGreeting")
        );
        st.applyV57EphemeralCapabilities(
                srvEphemeralEnabled,
                boolVal(obj, "ephemeralRequireHudWatermark", true),
                intVal(obj, "ephemeralTtlHours", 24),
                str(obj, "ephemeralWatermarkText"),
                srvEphemeralGen
        );
        if (autoFallbackFlag != null) {
            LiuhuiAiHudClient.savePreferences();
        }
        if (st.supportsV13() && st.canUseAgent() && st.getAgentTasks().isEmpty() && st.getAgentInbox().isEmpty()) {
            sendAgentList();
        }
    }

    private static void handleFinalCard(class_310 client, JsonObject obj, HarnessHudState st) {
        List<HarnessHudState.TraceItem> traces = new ArrayList<>();
        if (obj.has("traces") && obj.get("traces").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("traces")) {
                if (!el.isJsonObject()) continue;
                JsonObject t = el.getAsJsonObject();
                traces.add(new HarnessHudState.TraceItem(
                        str(t, "tool"), str(t, "summary"),
                        longVal(t, "elapsedMs", 0L), boolVal(t, "ok", true)));
            }
        }
        List<HarnessHudState.StageStepItem> steps = new ArrayList<>();
        if (obj.has("steps") && obj.get("steps").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("steps")) {
                if (!el.isJsonObject()) continue;
                JsonObject sp = el.getAsJsonObject();
                steps.add(new HarnessHudState.StageStepItem(
                        str(sp, "stepId"), str(sp, "category"), str(sp, "label"),
                        str(sp, "detail"), str(sp, "status"),
                        longVal(sp, "elapsedMs", 0L), str(sp, "subagentName")));
            }
        }
        List<HarnessHudState.ActionItem> actions = new ArrayList<>();
        if (obj.has("actions") && obj.get("actions").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("actions")) {
                if (!el.isJsonObject()) continue;
                JsonObject a = el.getAsJsonObject();
                actions.add(new HarnessHudState.ActionItem(
                        str(a, "type"), str(a, "target"), str(a, "label")));
            }
        }
        HarnessHudState.PendingPlanItem pendingPlan = null;
        if (obj.has("pendingPlan") && obj.get("pendingPlan").isJsonObject()) {
            JsonObject pp = obj.getAsJsonObject("pendingPlan");
            long pTurnId = longVal(pp, "turnId", 0L);
            List<String> pSteps = parseStringArray(pp, "steps");
            if (pTurnId > 0L) {
                pendingPlan = new HarnessHudState.PendingPlanItem(
                        pTurnId, str(pp, "sessionId"), longVal(pp, "generation", 0L),
                        str(pp, "summary"), pSteps,
                        str(pp, "proposalHash"), boolVal(pp, "truncated", false));
            }
        }
        HarnessHudState.HandoffOfferItem handoffOffer = null;
        if (obj.has("handoffOffer") && obj.get("handoffOffer").isJsonObject()) {
            JsonObject ho = obj.getAsJsonObject("handoffOffer");
            String hid = str(ho, "id");
            if (!hid.isBlank()) {
                handoffOffer = new HarnessHudState.HandoffOfferItem(
                        hid, str(ho, "sourceMode"), str(ho, "targetMode"),
                        str(ho, "title"), str(ho, "summary"), str(ho, "actionLabel"),
                        intVal(ho, "version", 1),
                        str(ho, "handoffKind"),
                        parseStringArray(ho, "displayedFields"),
                        str(ho, "payloadSha256"),
                        longVal(ho, "expiresAtMs", 0L));
            }
        }
        List<HarnessHudState.ArtifactItem> artifacts = parseArtifacts(obj);
        if (obj.has("telemetry") && obj.get("telemetry").isJsonObject()) {
            HarnessHudState.TelemetrySnapshot tSnap = parseTelemetry(obj);
            if (tSnap != null) st.setTelemetry(tSnap);
        }

        st.applyFinalCardAt(
                longVal(obj, "requestId", 0L),
                str(obj, "sessionId"),
                str(obj, "question"),
                str(obj, "reply"),
                str(obj, "personaId"),
                str(obj, "personaBadge"),
                str(obj, "modelBadge"),
                str(obj, "selectedModel"),
                str(obj, "selectedThinking"),
                str(obj, "fallbackNotice"),
                traces, actions,
                longVal(obj, "elapsedMs", 0L),
                System.currentTimeMillis(),
                doubleVal(obj, "tokPerSec", -1.0),
                intVal(obj, "contextUsedTokens", 0),
                intVal(obj, "contextMaxTokens", 128_000),
                boolVal(obj, "contextEstimated", true),
                str(obj, "actualModelId"),
                str(obj, "fallbackFromModel"),
                steps,
                str(obj, "mode"),
                pendingPlan,
                handoffOffer,
                artifacts
        );
        playFeedbackSound(client, false);
    }

    private static void handleAgentSync(JsonObject obj, HarnessHudState st) {
        if (obj.has("maxUserTasks")) {
            st.setMaxUserTasks(intVal(obj, "maxUserTasks", 8));
        }
        List<HarnessHudState.AgentTaskItem> tasks = new ArrayList<>();
        if (obj.has("tasks") && obj.get("tasks").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("tasks")) {
                if (!el.isJsonObject()) continue;
                JsonObject t = el.getAsJsonObject();
                tasks.add(new HarnessHudState.AgentTaskItem(
                        str(t, "id"), str(t, "title"), str(t, "message"),
                        str(t, "triggerType"), str(t, "scheduleDesc"),
                        longVal(t, "nextFireEpochMs", 0L), longVal(t, "nextFireSec", 0L),
                        boolVal(t, "enabled", true), str(t, "notifyMode"),
                        intVal(t, "runCount", 0), longVal(t, "lastRunMs", 0L),
                        str(t, "lastStatus"),
                        doubleVal(t, "threshold", 18.0),
                        intVal(t, "sustainSec", 15),
                        intVal(t, "intervalSec", 1800)));
            }
        }
        List<HarnessHudState.AgentInboxItem> inbox = new ArrayList<>();
        if (obj.has("inbox") && obj.get("inbox").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("inbox")) {
                if (!el.isJsonObject()) continue;
                JsonObject inb = el.getAsJsonObject();
                inbox.add(new HarnessHudState.AgentInboxItem(
                        str(inb, "id"), str(inb, "taskId"),
                        str(inb, "title"), str(inb, "message"),
                        str(inb, "status"), longVal(inb, "createdAtMs", 0L),
                        parseAgentActions(inb),
                        str(inb, "parentTaskId"), str(inb, "notifyMode")));
            }
        }
        st.applyAgentSync(
                str(obj, "agentName"),
                boolVal(obj, "connected", true),
                intVal(obj, "unreadCount", 0),
                tasks, inbox,
                longVal(obj, "serverNowMs", 0L),
                System.currentTimeMillis()
        );
    }

    private static HarnessHudState.TelemetrySnapshot parseTelemetry(JsonObject parent) {
        if (parent == null || !parent.has("telemetry") || !parent.get("telemetry").isJsonObject()) {
            return null;
        }
        JsonObject t = parent.getAsJsonObject("telemetry");
        List<Double> history = new ArrayList<>();
        if (t.has("msptHistory") && t.get("msptHistory").isJsonArray()) {
            for (JsonElement el : t.getAsJsonArray("msptHistory")) {
                if (el != null && el.isJsonPrimitive()) {
                    try {
                        double v = el.getAsDouble();
                        if (Double.isFinite(v) && v >= 0.0) history.add(v);
                    } catch (Exception ignored) {}
                }
            }
        }
        return new HarnessHudState.TelemetrySnapshot(
                longVal(t, "sampledAtMs", 0L),
                doubleVal(t, "tps1m", -1.0),
                doubleVal(t, "tps5m", -1.0),
                doubleVal(t, "msptP50", -1.0),
                doubleVal(t, "msptP95", -1.0),
                history,
                str(t, "world"),
                intVal(t, "chunkX", 0),
                intVal(t, "chunkZ", 0),
                str(t, "plotOrRes"),
                intVal(t, "selectionVolume", 0),
                str(t, "selectionSummary"),
                intVal(t, "onlinePlayers", 0),
                intVal(t, "activeTrains", 0),
                str(t, "origin")
        );
    }

    private static List<HarnessHudState.ArtifactItem> parseArtifacts(JsonObject obj) {
        List<HarnessHudState.ArtifactItem> list = new ArrayList<>();
        if (obj == null || !obj.has("artifacts") || !obj.get("artifacts").isJsonArray()) return list;
        for (JsonElement el : obj.getAsJsonArray("artifacts")) {
            if (!el.isJsonObject()) continue;
            JsonObject a = el.getAsJsonObject();
            String type = str(a, "type");
            if (type.isBlank()) continue;
            List<HarnessHudState.BlockShareItem> blocks = new ArrayList<>();
            JsonArray blockArr = (a.has("blocks") && a.get("blocks").isJsonArray())
                    ? a.getAsJsonArray("blocks")
                    : (a.has("blockShares") && a.get("blockShares").isJsonArray() ? a.getAsJsonArray("blockShares") : null);
            if (blockArr != null) {
                int idx = 0;
                for (JsonElement be : blockArr) {
                    if (!be.isJsonObject()) continue;
                    JsonObject bo = be.getAsJsonObject();
                    int col = intVal(bo, "color", 0);
                    if (col == 0) {
                        col = parseHexToAbgr(str(bo, "colorHex"));
                    }
                    if (col == 0) {
                        col = net.liuhui.ai.hud.imgui.AiImGuiTheme.BLOCK_BAR_PALETTE[idx % net.liuhui.ai.hud.imgui.AiImGuiTheme.BLOCK_BAR_PALETTE.length];
                    }
                    String bName = str(bo, "name");
                    if (bName.isBlank()) bName = str(bo, "block");
                    double pct = bo.has("pct") ? doubleVal(bo, "pct", 0.0) : doubleVal(bo, "percent", 0.0);
                    blocks.add(new HarnessHudState.BlockShareItem(bName, pct, col));
                    idx++;
                }
            }
            List<String> diffRemoved = new ArrayList<>(parseStringArray(a, "diffRemoved"));
            List<String> diffAdded = new ArrayList<>(parseStringArray(a, "diffAdded"));
            if (a.has("diffLines") && a.get("diffLines").isJsonArray()) {
                for (JsonElement de : a.getAsJsonArray("diffLines")) {
                    if (de.isJsonObject()) {
                        JsonObject dlo = de.getAsJsonObject();
                        String kind = str(dlo, "kind");
                        String text = str(dlo, "text");
                        if (text.isBlank()) continue;
                        if ("DEL".equalsIgnoreCase(kind)) diffRemoved.add(text);
                        else diffAdded.add(text);
                    } else if (de.isJsonPrimitive()) {
                        String rawLine = de.getAsString();
                        if (rawLine != null && !rawLine.isBlank()) {
                            if (rawLine.startsWith("-")) diffRemoved.add(rawLine.substring(1).trim());
                            else diffAdded.add(rawLine.startsWith("+") ? rawLine.substring(1).trim() : rawLine.trim());
                        }
                    }
                }
            }
            String title = str(a, "title");
            if (title.isBlank()) {
                title = switch (type) {
                    case "SERVER_DIAGNOSTIC" -> net.liuhui.ai.hud.HudI18n.t("Server Health Check", "服务器健康诊断");
                    case "SELECTION_PREFLIGHT" -> net.liuhui.ai.hud.HudI18n.t("Selection Preflight", "建筑选区预检");
                    case "DIFF_APPROVAL" -> net.liuhui.ai.hud.HudI18n.t("Change Proposal", "变更审批单");
                    case "AUDIT_ROLLBACK" -> net.liuhui.ai.hud.HudI18n.t("Execution Audit", "执行验收审计");
                    default -> type;
                };
            }
            String summary = str(a, "summary");
            if (summary.isBlank()) summary = str(a, "verdict");
            String risk = str(a, "riskLevel");
            if (risk.isBlank()) risk = str(a, "risk");
            String verifyMsg = str(a, "verifyMessage");
            if (verifyMsg.isBlank()) verifyMsg = str(a, "verifySummary");
            int selVol = a.has("selectionVolume") ? intVal(a, "selectionVolume", 0) : intVal(a, "volume", 0);
            String selBounds = str(a, "selectionBounds");
            if (selBounds.isBlank()) {
                String sz = str(a, "size");
                String p1 = str(a, "pos1");
                String p2 = str(a, "pos2");
                selBounds = !sz.isBlank() ? (sz + (!p1.isBlank() ? " (" + p1 + " -> " + p2 + ")" : "")) : "";
            }
            String undoTok = boolVal(a, "canUndo", true) ? str(a, "undoToken") : "";
            list.add(new HarnessHudState.ArtifactItem(
                    type,
                    title,
                    summary,
                    risk,
                    str(a, "status"),
                    str(a, "preStateHash"),
                    str(a, "proposalId"),
                    str(a, "proposalHash"),
                    longVal(a, "turnId", 0L),
                    str(a, "sessionId"),
                    longVal(a, "generation", 0L),
                    boolVal(a, "truncated", false),
                    boolVal(a, "escalated", false),
                    undoTok,
                    str(a, "auditId"),
                    longVal(a, "elapsedMs", 0L),
                    diffRemoved,
                    diffAdded,
                    parseStringArray(a, "hotspots"),
                    blocks,
                    parseStringArray(a, "metrics"),
                    verifyMsg,
                    doubleVal(a, "tps1m", -1.0),
                    doubleVal(a, "msptP50", -1.0),
                    doubleVal(a, "msptP95", -1.0),
                    selVol,
                    selBounds,
                    longVal(a, "createdAtMs", longVal(a, "executedAtMs", System.currentTimeMillis()))
            ));
        }
        return list;
    }

    private static int parseHexToAbgr(String hex) {
        if (hex == null) return 0;
        String h = hex.trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (h.length() != 6) return 0;
        try {
            int rgb = Integer.parseInt(h, 16);
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            return (0xFF << 24) | (b << 16) | (g << 8) | r;
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static List<HarnessHudState.PersonaItem> parsePersonas(JsonObject obj, String field, boolean custom) {
        List<HarnessHudState.PersonaItem> out = new ArrayList<>();
        if (obj.has(field) && obj.get(field).isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray(field)) {
                if (!el.isJsonObject()) continue;
                JsonObject p = el.getAsJsonObject();
                out.add(new HarnessHudState.PersonaItem(
                        str(p, "id"), str(p, "name"), str(p, "icon"),
                        str(p, "desc"), str(p, "greeting"), custom, str(p, "defaultModel")));
            }
        }
        return out;
    }

    private static List<String> parseStringArray(JsonObject obj, String key) {
        List<String> out = new ArrayList<>();
        if (obj != null && obj.has(key) && obj.get(key).isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray(key)) {
                if (el != null && el.isJsonPrimitive()) {
                    String s = el.getAsString().trim();
                    if (!s.isEmpty()) out.add(s);
                }
            }
        }
        return out;
    }

    private static void playFeedbackSound(class_310 client, boolean error) {
        if (!HarnessHudState.get().isSoundEnabled()) return;
        try {
            if (client == null) return;
            class_1144 sm = client.method_1483();
            if (sm == null) return;
            if (error) {
                sm.method_4873(class_1109.method_4757(class_3417.field_14624.comp_349(), 0.75f, 0.32f));
                sm.method_4872(class_1109.method_4757(class_3417.field_14624.comp_349(), 0.60f, 0.24f), 2);
            } else {
                sm.method_4873(class_1109.method_4757(class_3417.field_14725.comp_349(), 1.00f, 0.32f));
                sm.method_4872(class_1109.method_4757(class_3417.field_14725.comp_349(), 1.50f, 0.28f), 2);
            }
        } catch (Throwable ignored) {}
    }

    public static HarnessHudState.LookingAtInfo captureLookingAt() {
        try {
            class_310 client = class_310.method_1551();
            if (client == null || client.field_1687 == null || client.field_1765 == null) {
                return new HarnessHudState.LookingAtInfo(0, 64, 0, "");
            }
            if (client.field_1765 instanceof class_3965 bhr
                    && bhr.method_17783() == class_239.class_240.field_1332) {
                class_2338 bp = bhr.method_17777();
                class_2680 bs = client.field_1687.method_8320(bp);
                class_2248 block = bs.method_26204();
                class_2960 id = class_7923.field_41175.method_10221(block);
                String blockStr = id != null ? id.toString() : "";
                HarnessHudState.LookingAtInfo info = new HarnessHudState.LookingAtInfo(
                        bp.method_10263(), bp.method_10264(), bp.method_10260(), blockStr);
                HarnessHudState.get().setLastLookingAt(info);
                return info;
            }
        } catch (Throwable ignored) {}
        return new HarnessHudState.LookingAtInfo(0, 64, 0, "");
    }

    // =========================================================================
    // Client -> Server Senders (Protocol v1.5)
    // =========================================================================

    public static boolean sendHello() {
        HarnessHudState st = HarnessHudState.get();
        JsonObject o = new JsonObject();
        o.addProperty("op", "HELLO");
        o.addProperty("v", PROTOCOL_VERSION);
        o.addProperty("protocolMinor", PROTOCOL_MINOR);
        o.addProperty("modVersion", MOD_VERSION);
        o.addProperty("activeMode", st.getUiMode().wire());
        return send(o);
    }

    public static boolean sendSwitchMode(HarnessHudState.UiMode mode) {
        HarnessHudState st = HarnessHudState.get();
        HarnessHudState.UiMode eff = mode == null ? HarnessHudState.UiMode.CHAT : mode;
        if (eff == HarnessHudState.UiMode.HARNESS && !st.canUseHarness()) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Insufficient permission for Ops Harness", "当前权限无法使用 Harness 工作台"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        st.setUiMode(eff);
        if (!st.supportsV14()) {
            return true;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "SWITCH_MODE");
        o.addProperty("mode", eff.wire());
        return send(o);
    }

    public static JsonObject buildAskPayload(HarnessHudState.AskRequest req) {
        HarnessHudState st = HarnessHudState.get();
        JsonObject o = new JsonObject();
        o.addProperty("op", req.op());
        o.addProperty("text", req.text());
        o.addProperty("mode", req.mode());
        o.addProperty("readOnly", req.readOnly());
        o.addProperty("overrideModelId", req.overrideModelId());
        o.addProperty("targetSessionId", req.targetSessionId());
        if ("HARNESS".equalsIgnoreCase(req.mode()) && st.supportsV15()) {
            JsonArray chips = new JsonArray();
            for (String c : st.getAttachedContextChips()) {
                chips.add(c);
            }
            o.add("contextChips", chips);
            // H11: Only serialize lookingAt coordinates/block when the user explicitly attached the LOOKING_AT chip!
            if (st.isContextChipAttached(HarnessHudState.CHIP_LOOKING_AT)) {
                HarnessHudState.LookingAtInfo la = captureLookingAt();
                if (la.isPresent()) {
                    JsonObject lo = new JsonObject();
                    lo.addProperty("x", la.x());
                    lo.addProperty("y", la.y());
                    lo.addProperty("z", la.z());
                    lo.addProperty("block", la.block());
                    o.add("lookingAt", lo);
                }
            }
        }
        return o;
    }

    public static boolean sendAsk(String text) {
        if (text == null || text.isBlank()) return false;
        HarnessHudState st = HarnessHudState.get();
        HarnessHudState.AskRequest req = HarnessHudState.buildOrdinaryAskRequest(
                text, st.getUiMode(), !st.isApprovalMode());
        return sendAskRequest(req);
    }

    public static boolean sendCancelRequest(long requestId) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(3) + net.liuhui.ai.hud.HudI18n.t("; cancel request unsupported", "，不支持主动停止请求"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "CANCEL_REQUEST");
        o.addProperty("requestId", Math.max(0L, requestId));
        boolean sent = send(o);
        if (sent) {
            st.onLocalCancelRequested();
            st.clearStreamingState();
        }
        return sent;
    }

    public static boolean sendApprovePlan(long turnId, String sessionId, long generation) {
        return sendApprovePlan(turnId, sessionId, generation, "");
    }

    public static boolean sendApprovePlan(long turnId, String sessionId, long generation, String proposalHash) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13() || turnId <= 0L) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(3) + net.liuhui.ai.hud.HudI18n.t("; plan approval unsupported", "，不支持计划审批"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "APPROVE_PLAN");
        o.addProperty("turnId", turnId);
        o.addProperty("sessionId", sessionId == null ? "" : sessionId.trim());
        o.addProperty("generation", Math.max(0L, generation));
        if (st.supportsV15()) {
            o.addProperty("proposalHash", proposalHash == null ? "" : proposalHash.trim());
        }
        boolean sent = send(o);
        if (!sent) {
            st.clearPlanDecisionSubmitted(turnId);
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendCancelPlan(long turnId, String sessionId, long generation) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13() || turnId <= 0L) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(3) + net.liuhui.ai.hud.HudI18n.t("; cancelling plan unsupported", "，不支持取消计划"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "CANCEL_PLAN");
        o.addProperty("turnId", turnId);
        o.addProperty("sessionId", sessionId == null ? "" : sessionId.trim());
        o.addProperty("generation", Math.max(0L, generation));
        boolean sent = send(o);
        if (!sent) {
            st.clearPlanDecisionSubmitted(turnId);
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendEscalateProposal(String proposalId, long turnId, String sessionId, long generation) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV15()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(5) + net.liuhui.ai.hud.HudI18n.t("; admin escalation unsupported", "，不支持提交管理员审批单"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "ESCALATE_PROPOSAL");
        o.addProperty("proposalId", proposalId == null ? "" : proposalId.trim());
        o.addProperty("turnId", Math.max(0L, turnId));
        o.addProperty("sessionId", sessionId == null ? "" : sessionId.trim());
        o.addProperty("generation", Math.max(0L, generation));
        boolean sent = send(o);
        if (sent) {
            st.markProposalEscalated(proposalId);
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Escalated to online admins", "已提交给在线管理员审批"), 3_000L);
        } else {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Failed to submit escalation; please retry", "提交审批单失败，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendUndoAudit(String undoToken) {
        HarnessHudState st = HarnessHudState.get();
        if (undoToken == null || undoToken.isBlank()) return false;
        if (!st.supportsV15()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(5) + net.liuhui.ai.hud.HudI18n.t("; rollback unsupported", "，不支持一键回滚"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "UNDO_AUDIT");
        o.addProperty("undoToken", undoToken.trim());
        boolean sent = send(o);
        if (sent) {
            // V5.4.1 Dot H03: Mark PENDING (never prematurely REVERTED until server confirms!)
            st.markUndoTokenPending(undoToken);
            st.setStatusNotice(HudI18n.t("Rollback requested; awaiting server verification", "已发起回滚请求，等待服务端核验"), 3_000L);
        } else {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Rollback request not sent; please retry", "回滚请求未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendApproveHandoff(String handoffId) {
        return sendApproveHandoff(handoffId, "");
    }

    public static boolean sendApproveHandoff(String handoffId, String payloadSha256) {
        HarnessHudState st = HarnessHudState.get();
        if (handoffId == null || handoffId.isBlank()) return false;
        if (!st.supportsV14()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(4) + net.liuhui.ai.hud.HudI18n.t("; handoff unsupported", "，不支持跨系统转交"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "APPROVE_HANDOFF");
        o.addProperty("handoffId", handoffId.trim());
        if (st.supportsV15()) {
            o.addProperty("payloadSha256", payloadSha256 == null ? "" : payloadSha256.trim());
        }
        boolean sent = send(o);
        if (!sent) {
            st.clearHandoffDecisionSubmitted(handoffId);
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendCancelHandoff(String handoffId) {
        HarnessHudState st = HarnessHudState.get();
        if (handoffId == null || handoffId.isBlank()) return false;
        if (!st.supportsV14()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(4) + net.liuhui.ai.hud.HudI18n.t("; handoff unsupported", "，不支持跨系统转交"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "CANCEL_HANDOFF");
        o.addProperty("handoffId", handoffId.trim());
        boolean sent = send(o);
        if (!sent) {
            st.clearHandoffDecisionSubmitted(handoffId);
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendAgentList() {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13() || !st.canUseAgent()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "AGENT_LIST");
        return send(o);
    }

    public static boolean sendAgentMarkRead() {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13() || !st.canUseAgent()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "AGENT_MARK_READ");
        boolean sent = send(o);
        if (!sent) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        st.markAgentReadLocally();
        return true;
    }

    public static boolean sendAgentCreateTask(
            String title, String message, String triggerType, int intervalSec, String dailyHHMM, String notifyMode
    ) {
        return sendAgentCreateTask(title, message, triggerType, intervalSec, dailyHHMM, 18.0, 15, notifyMode);
    }

    public static boolean sendAgentCreateTask(
            String title, String message, String triggerType, int intervalSec, String dailyHHMM,
            double threshold, int sustainSec, String notifyMode
    ) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.canUseAgent()) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Personal Agent is disabled on this server", "当前服务器未开启个人驻守代理功能"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        if (!st.supportsV13()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(3) + net.liuhui.ai.hud.HudI18n.t("; scheduled tasks unsupported", "，不支持定时驻守任务"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "AGENT_CREATE_TASK");
        o.addProperty("title", title == null ? "" : title.trim());
        o.addProperty("message", message == null ? "" : message.trim());
        o.addProperty("triggerType", triggerType == null ? "INTERVAL" : triggerType.trim());
        o.addProperty("intervalSec", Math.max(0, intervalSec));
        o.addProperty("dailyHHMM", dailyHHMM == null ? "" : dailyHHMM.trim());
        o.addProperty("notifyMode", notifyMode == null ? "TOAST" : notifyMode.trim());
        if (st.supportsV15()) {
            o.addProperty("threshold", Double.isFinite(threshold) ? threshold : 18.0);
            o.addProperty("sustainSec", Math.max(0, sustainSec));
        }
        boolean sent = send(o);
        if (!sent) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendAgentEditTask(
            String taskId, String title, String message, String triggerType, int intervalSec, String dailyHHMM, String notifyMode
    ) {
        return sendAgentEditTask(taskId, title, message, triggerType, intervalSec, dailyHHMM, 18.0, 15, notifyMode);
    }

    public static boolean sendAgentEditTask(
            String taskId, String title, String message, String triggerType, int intervalSec, String dailyHHMM,
            double threshold, int sustainSec, String notifyMode
    ) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.canUseAgent()) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Personal Agent is disabled on this server", "当前服务器未开启个人驻守代理功能"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        if (!st.supportsV14() || taskId == null || taskId.isBlank()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(4) + net.liuhui.ai.hud.HudI18n.t("; editing tasks unsupported", "，不支持编辑任务"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "AGENT_EDIT_TASK");
        o.addProperty("taskId", taskId.trim());
        o.addProperty("title", title == null ? "" : title.trim());
        o.addProperty("message", message == null ? "" : message.trim());
        o.addProperty("triggerType", triggerType == null ? "INTERVAL" : triggerType.trim());
        o.addProperty("intervalSec", Math.max(0, intervalSec));
        o.addProperty("dailyHHMM", dailyHHMM == null ? "" : dailyHHMM.trim());
        o.addProperty("notifyMode", notifyMode == null ? "TOAST" : notifyMode.trim());
        if (st.supportsV15()) {
            o.addProperty("threshold", Double.isFinite(threshold) ? threshold : 18.0);
            o.addProperty("sustainSec", Math.max(0, sustainSec));
        }
        boolean sent = send(o);
        if (!sent) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendAgentToggleTask(String taskId, boolean enabled) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13() || !st.canUseAgent() || taskId == null || taskId.isBlank()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "AGENT_TOGGLE_TASK");
        o.addProperty("taskId", taskId.trim());
        o.addProperty("enabled", enabled);
        boolean sent = send(o);
        if (!sent) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        st.applyLocalAgentTaskToggle(taskId, enabled);
        return true;
    }

    public static boolean sendAgentDeleteTask(String taskId) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13() || !st.canUseAgent() || taskId == null || taskId.isBlank()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "AGENT_DELETE_TASK");
        o.addProperty("taskId", taskId.trim());
        boolean sent = send(o);
        if (!sent) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendAgentDecision(String inboxId, String decision) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV13() || !st.canUseAgent() || inboxId == null || inboxId.isBlank()) return false;
        String dec = (decision == null || decision.isBlank()) ? "ACK" : decision.trim().toUpperCase(java.util.Locale.ROOT);
        JsonObject o = new JsonObject();
        o.addProperty("op", "AGENT_DECISION");
        o.addProperty("inboxId", inboxId.trim());
        o.addProperty("decision", dec);
        boolean sent = send(o);
        if (!sent) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Action not sent; please retry", "操作未发出，请稍候重试"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        st.applyLocalAgentDecision(inboxId, dec);
        return true;
    }

    private static List<HarnessHudState.AgentActionOption> parseAgentActions(JsonObject obj) {
        List<HarnessHudState.AgentActionOption> opts = new ArrayList<>();
        if (obj != null && obj.has("actions") && obj.get("actions").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("actions")) {
                if (!el.isJsonObject()) continue;
                JsonObject ao = el.getAsJsonObject();
                String id = str(ao, "id");
                if (!id.isBlank()) {
                    opts.add(new HarnessHudState.AgentActionOption(id, str(ao, "label")));
                }
            }
        }
        return opts;
    }

    public static boolean sendAskWithOverride(String text, boolean readOnly, String overrideModelId, String targetSessionId) {
        if (text == null || text.isBlank()) return false;
        HarnessHudState st = HarnessHudState.get();
        String safeSession = (targetSessionId == null || targetSessionId.isBlank())
                ? st.getActiveSessionId() : targetSessionId.trim();
        boolean effReadOnly = HarnessHudState.resolveRetryReadOnly(st.getUiMode(), st.isApprovalMode(), readOnly);
        HarnessHudState.AskRequest req = new HarnessHudState.AskRequest(
                "ASK", text.trim(), st.getUiMode().wire(), effReadOnly, overrideModelId, safeSession);
        return sendAskRequest(req);
    }

    private static boolean sendAskRequest(HarnessHudState.AskRequest req) {
        JsonObject o = buildAskPayload(req);
        if (!send(o)) {
            HarnessHudState.get().applyErrorCard(0L, req.targetSessionId(), "UNSENT", false, false, req.readOnly(),
                    net.liuhui.ai.hud.HudI18n.t("Failed to send (disconnected or message too long). Ensure this server runs ChunkHelm.", "未能发送到服务端（通道未连接或内容过长），请确认已连入支持 ChunkHelm 的服务器。"),
                    0L, "", req.text(), List.of(), req.mode());
            return false;
        }
        HarnessHudState.get().appendUserMessage(req.text(), req.targetSessionId());
        return true;
    }

    public static boolean sendSwitchPersona(HarnessHudState.PersonaItem item) {
        if (item == null || item.id().isBlank()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "SWITCH_PERSONA");
        o.addProperty("personaId", item.id().trim());
        if (!send(o)) {
            HarnessHudState.get().applyErrorCard("UNSENT", net.liuhui.ai.hud.HudI18n.t("Failed to switch persona: disconnected.", "切换人设失败：通道尚未连接。"), 0L);
            return false;
        }
        HarnessHudState.get().optimisticSwitchPersona(item);
        return true;
    }

    public static boolean sendNewChat(String personaId) {
        return sendNewChat(personaId, HarnessHudState.get().getUiMode());
    }

    /**
     * V5.7.0 AI-P1-06: Pure builder for New Chat vs Ephemeral Reset wire payload.
     * In {@code EPHEMERAL} mode, clicking "New Chat" MUST clear/reset the ephemeral session
     * via {@code CLEAR_SESSION("ephemeral")} instead of silently sending {@code NEW_CHAT(mode="CHAT")}.
     */
    public static JsonObject buildNewChatOrResetPayload(
            String personaId,
            HarnessHudState.UiMode mode,
            boolean canUseHarness,
            boolean canUseAgent
    ) {
        String op = HarnessHudState.resolveNewChatWireOp(mode);
        String target = HarnessHudState.resolveNewChatWireTarget(mode, canUseHarness, canUseAgent);
        JsonObject o = new JsonObject();
        o.addProperty("op", op);
        if ("CLEAR_SESSION".equals(op)) {
            o.addProperty("sessionId", target);
            return o;
        }
        o.addProperty("personaId", personaId == null ? "" : personaId.trim());
        o.addProperty("mode", target);
        return o;
    }

    public static boolean sendNewChat(String personaId, HarnessHudState.UiMode mode) {
        HarnessHudState st = HarnessHudState.get();
        JsonObject o = buildNewChatOrResetPayload(personaId, mode, st.canUseHarness(), st.canUseAgent());
        boolean isEphemeralReset = (mode == HarnessHudState.UiMode.EPHEMERAL);
        boolean sent = send(o);
        if (sent) {
            st.onLocalNewChatStarted();
            if (isEphemeralReset) {
                st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Ephemeral session reset requested", "已请求重置临时创意会话"), 2_500L);
            } else {
                String effWire = o.has("mode") ? o.get("mode").getAsString() : "CHAT";
                String label = "HARNESS".equals(effWire) ? " Harness "
                        : ("AGENT".equals(effWire) ? " Agent " : " Chat ");
                st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Requested new ", "已请求新建") + label + net.liuhui.ai.hud.HudI18n.t("Chat", "对话"), 2_500L);
            }
        } else {
            st.setStatusNotice(st.getUnsupportedReasonLabel(1) + (isEphemeralReset ? net.liuhui.ai.hud.HudI18n.t("; cannot reset ephemeral session", "，无法重置临时创意会话") : net.liuhui.ai.hud.HudI18n.t("; cannot start new chat", "，无法新建对话")),
                    HarnessHudState.STATUS_NOTICE_DURATION_MS);
        }
        return sent;
    }

    public static boolean sendSwitchSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "SWITCH_SESSION");
        o.addProperty("sessionId", sessionId.trim());
        return send(o);
    }

    public static boolean sendPinSession(String sessionId, boolean pinned) {
        HarnessHudState st = HarnessHudState.get();
        if (sessionId == null || sessionId.isBlank()) return false;
        if (!st.supportsV14()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(4) + net.liuhui.ai.hud.HudI18n.t("; pinning sessions unsupported", "，不支持置顶会话"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        String sid = sessionId.trim();
        JsonObject o = new JsonObject();
        o.addProperty("op", "PIN_SESSION");
        o.addProperty("sessionId", sid);
        o.addProperty("pinned", pinned);
        boolean sent = send(o);
        if (sent) {
            st.applyLocalPinSession(sid, pinned);
            st.setStatusNotice(pinned ? net.liuhui.ai.hud.HudI18n.t("Session pinned", "已置顶该会话") : net.liuhui.ai.hud.HudI18n.t("Session unpinned", "已取消置顶"), 2_000L);
        }
        return sent;
    }

    public static boolean sendRenameSession(String sessionId, String title) {
        HarnessHudState st = HarnessHudState.get();
        if (sessionId == null || sessionId.isBlank() || title == null || title.isBlank()) return false;
        if (!st.supportsV14()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(4) + net.liuhui.ai.hud.HudI18n.t("; renaming sessions unsupported", "，不支持重命名会话"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        String sid = sessionId.trim();
        String safeTitle = HarnessHudState.safeCodepointPrefix(HarnessHudState.stripVariationSelectors(title.trim()), 40);
        JsonObject o = new JsonObject();
        o.addProperty("op", "RENAME_SESSION");
        o.addProperty("sessionId", sid);
        o.addProperty("title", safeTitle);
        boolean sent = send(o);
        if (sent) {
            st.applyLocalRenameSession(sid, safeTitle);
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Session renamed", "已重命名会话"), 2_000L);
        }
        return sent;
    }

    public static boolean sendClearSession(String sessionId) {
        HarnessHudState st = HarnessHudState.get();
        if (sessionId == null || sessionId.isBlank()) return false;
        if (!st.supportsV14()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(4) + net.liuhui.ai.hud.HudI18n.t("; clearing session unsupported", "，不支持清空会话"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        String sid = sessionId.trim();
        JsonObject o = new JsonObject();
        o.addProperty("op", "CLEAR_SESSION");
        o.addProperty("sessionId", sid);
        boolean sent = send(o);
        if (sent) {
            st.setStatusNotice(net.liuhui.ai.hud.HudI18n.t("Clear requested; awaiting server...", "已请求清空会话，等待服务端确认..."), 2_500L);
        }
        return sent;
    }

    public static boolean sendDeleteSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return false;
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV12()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(2) + net.liuhui.ai.hud.HudI18n.t("; deleting sessions unsupported", "，不支持删除会话"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        String sid = sessionId.trim();
        JsonObject o = new JsonObject();
        o.addProperty("op", "DELETE_SESSION");
        o.addProperty("sessionId", sid);
        boolean sent = send(o);
        if (sent) {
            st.onLocalDeleteSessionSent(sid);
        }
        return sent;
    }

    public static boolean sendDeleteBot(String personaId) {
        if (personaId == null || personaId.isBlank()) return false;
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV12()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(2) + net.liuhui.ai.hud.HudI18n.t("; deleting custom persona unsupported", "，不支持删除自定义风格"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "DELETE_BOT");
        o.addProperty("personaId", personaId.trim());
        return send(o);
    }

    public static boolean sendSetModelThinking(String model, String thinking) {
        JsonObject o = new JsonObject();
        o.addProperty("op", "SET_MODEL_THINKING");
        o.addProperty("model", model == null ? "" : model.trim());
        o.addProperty("thinking", thinking == null ? "" : thinking.trim());
        return send(o);
    }

    public static boolean sendSetAutoFallback(boolean enabled) {
        HarnessHudState st = HarnessHudState.get();
        if (!st.supportsV12()) {
            st.setStatusNotice(st.getUnsupportedReasonLabel(2) + net.liuhui.ai.hud.HudI18n.t("; auto-fallback unsupported", "，不支持遇阻自动切换"), HarnessHudState.STATUS_NOTICE_DURATION_MS);
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("op", "SET_AUTO_FALLBACK");
        o.addProperty("enabled", enabled);
        return send(o);
    }

    public static boolean sendRefreshOverview() {
        JsonObject o = new JsonObject();
        o.addProperty("op", "REFRESH_OVERVIEW");
        return send(o);
    }

    public static boolean sendCreateBot(String name, String style) {
        if (name == null || name.isBlank() || style == null || style.isBlank()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "CREATE_BOT");
        o.addProperty("name", name.trim());
        o.addProperty("style", style.trim());
        if (!send(o)) {
            HarnessHudState.get().applyErrorCard("UNSENT", net.liuhui.ai.hud.HudI18n.t("Failed to create persona: disconnected.", "创建自定义风格失败：通道尚未连接。"), 0L);
            return false;
        }
        return true;
    }

    public static boolean sendAction(String type, String target) {
        if (type == null || type.isBlank()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "RUN_ACTION");
        o.addProperty("actionType", type);
        o.addProperty("target", target == null ? "" : target);
        return send(o);
    }

    /** V5.6.0 Deliverable 3: Sends an explicitly player-confirmed /command for server validation & player.performCommand. */
    public static boolean sendExecConfirmedCmd(String command) {
        if (command == null || command.isBlank()) return false;
        JsonObject o = new JsonObject();
        o.addProperty("op", "EXEC_CONFIRMED_CMD");
        o.addProperty("command", command.trim());
        return send(o);
    }

    /** V5.6.0 Gate A: Sends explicit player acceptance of first-use privacy consent notice. */
    public static boolean sendAcceptPrivacyConsent(String version) {
        JsonObject o = new JsonObject();
        o.addProperty("op", "ACCEPT_PRIVACY_CONSENT");
        o.addProperty("version", version == null ? "" : version.trim());
        return send(o);
    }

    public static boolean send(JsonObject obj) {
        if (obj == null) return false;
        try {
            if (!ClientPlayNetworking.canSend(RawJsonPayload.ID)) return false;
            byte[] bytes = GSON.toJson(obj).getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_BYTES) return false;
            ClientPlayNetworking.send(new RawJsonPayload(bytes));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String str(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return "";
        try { return obj.get(key).getAsString(); } catch (Exception e) { return ""; }
    }

    private static int intVal(JsonObject obj, String key, int def) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return def;
        try { return obj.get(key).getAsInt(); } catch (Exception e) { return def; }
    }

    private static long longVal(JsonObject obj, String key, long def) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return def;
        try { return obj.get(key).getAsLong(); } catch (Exception e) { return def; }
    }

    private static double doubleVal(JsonObject obj, String key, double def) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return def;
        try { return obj.get(key).getAsDouble(); } catch (Exception e) { return def; }
    }

    private static float floatVal(JsonObject obj, String key, float def) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull() || !obj.get(key).isJsonPrimitive()) return def;
        try { return obj.get(key).getAsFloat(); } catch (Exception e) { return def; }
    }

    private static boolean boolVal(JsonObject obj, String key, boolean def) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return def;
        try { return obj.get(key).getAsBoolean(); } catch (Exception e) { return def; }
    }
}
