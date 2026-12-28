package net.liuhui.ai.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Pure-Java client-side state store for the Codex-Style LiuhuiAI Harness HUD (v2.2.0 / Protocol v1.2).
 * Zero Minecraft imports so every state invariant is unit-tested on Temurin JRE 21.
 */
public final class HarnessHudState {

    public enum RightRailTab {
        OVERVIEW("Overview"),
        SIDE_CHAT("Side Chat"),
        TOOLS("Tools");

        private final String en;
        RightRailTab(String en) { this.en = en; }
        public String label() { return HudI18n.t(en); }
    }

    public enum UiMode {
        AGENT("Personal Agent", "AGENT"),
        CHAT("Chat", "CHAT"),
        HARNESS("Ops Harness", "HARNESS"),
        EPHEMERAL("Ephemeral", "EPHEMERAL");

        private final String en;
        private final String wire;
        UiMode(String en, String wire) {
            this.en = en;
            this.wire = wire;
        }
        public String label() { return HudI18n.modeLabel(this); }
        public String wire() { return wire; }

        public static UiMode fromWire(String raw) {
            if (raw == null) return HARNESS;
            return switch (raw.trim().toUpperCase(Locale.ROOT)) {
                case "AGENT" -> AGENT;
                case "CHAT" -> CHAT;
                case "EPHEMERAL" -> EPHEMERAL;
                default -> HARNESS;
            };
        }
    }

    public enum AgentDrawerTab {
        OVERVIEW("Overview"),
        TASKS("Tasks"),
        CREATE("New Task");

        private final String en;
        AgentDrawerTab(String en) { this.en = en; }
        public String label() { return HudI18n.t(en); }
    }

    public enum PopoverMode {
        NONE,
        THINKING_SLIDER,
        MODEL_LIST,
        PRESET_PICKER,
        PLUS_MENU,
        CREATE_BOT,
        SETTINGS,
        AGENT_CREATE_TASK
    }

    public enum KeyDispatchResult {
        CONSUMED_BY_POPOVER,
        POPOVER_CLOSED_BY_ESC,
        FORWARD_TO_COMPOSER
    }

    public record SessionMessageItem(String role, String text, long ts) {
        public boolean isUser() {
            return role != null && "user".equalsIgnoreCase(role.trim());
        }
    }

    public record AskRequest(String op, String text, String mode, boolean readOnly, String overrideModelId, String targetSessionId) {
        public AskRequest {
            op = "ASK";
            text = text == null ? "" : text.trim();
            mode = UiMode.fromWire(mode).wire();
            overrideModelId = overrideModelId == null ? "" : overrideModelId.trim();
            targetSessionId = targetSessionId == null ? "" : targetSessionId.trim();
        }

        public AskRequest(String op, String text, boolean readOnly, String overrideModelId, String targetSessionId) {
            this(op, text, "HARNESS", readOnly, overrideModelId, targetSessionId);
        }

        public String toJson() {
            return "{\"op\":\"" + escapeJson(op)
                    + "\",\"text\":\"" + escapeJson(text)
                    + "\",\"mode\":\"" + escapeJson(mode)
                    + "\",\"readOnly\":" + readOnly
                    + ",\"overrideModelId\":\"" + escapeJson(overrideModelId)
                    + "\",\"targetSessionId\":\"" + escapeJson(targetSessionId)
                    + "\"}";
        }
    }

    public static final String MOD_VERSION = "5.7.5";
    public static final int PROTOCOL_MINOR = 5;
    public static final String DEFAULT_SESSION_BUCKET = "_default";
    public static final int MAX_QUESTION_CODEPOINTS = 360;
    public static final int MAX_HARNESS_QUESTION_CODEPOINTS = 2400;
    public static final int MIN_QUESTION_CODEPOINTS = 60;
    public static final int MAX_ALLOWED_QUESTION_CODEPOINTS = 1000;
    public static final int MAX_ALLOWED_HARNESS_QUESTION_CODEPOINTS = 4000;
    public static final int MAX_FRAME_CHUNKS = 4;
    public static final int MAX_PENDING_FRAME_CHUNKS = 16;
    public static final int MAX_CHUNK_DATA_CHARS = 32_768;
    public static final int MAX_PENDING_FRAME_CHARS = 262_144;
    public static final long FRAME_CHUNK_TTL_MS = 10_000L;
    public static final long PLAN_SPAWN_GUARD_MS = 400L;
    public static final long HIGH_RISK_HOLD_MS = 800L;
    public static final String CHIP_FAWE_SELECTION = "FAWE_SELECTION";
    public static final String CHIP_CURRENT_CHUNK = "CURRENT_CHUNK";
    public static final String CHIP_LOOKING_AT = "LOOKING_AT";
    public static final String CHIP_RECENT_ERRORS = "RECENT_ERRORS";
    public static final int CREATE_BOT_NAME_MAX_CP = 16;
    public static final int CREATE_BOT_STYLE_MAX_CP = 400;
    public static final int AGENT_TASK_TITLE_MAX_CP = 32;
    public static final int AGENT_TASK_MESSAGE_MAX_CP = 200;
    public static final long TOAST_DURATION_MS = 5_000L;
    public static final long OPTIMISTIC_ADMISSION_TIMEOUT_MS = 10_000L;
    public static final float[] UI_SCALE_STEPS = {0.75f, 0.85f, 0.95f, 1.05f, 1.20f, 1.35f, 1.55f, 1.80f};
    public static final long STATUS_NOTICE_DURATION_MS = 4_000L;
    private static final int CLOSED_REQUEST_HISTORY_CAP = 64;

    /** Strips Unicode variation selectors U+FE00..U+FE0F globally to prevent tofu boxes. */
    public static String stripVariationSelectors(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\uFE00' && c <= '\uFE0F') {
                if (sb == null) {
                    sb = new StringBuilder(s.length());
                    sb.append(s, 0, i);
                }
            } else if (sb != null) {
                sb.append(c);
            }
        }
        return sb == null ? s : sb.toString();
    }

    public record StageStepItem(
            String stepId,
            String category,
            String label,
            String detail,
            String status,
            long elapsedMs,
            String subagentName
    ) {
        public StageStepItem {
            stepId = stepId == null ? "" : stepId.trim();
            category = category == null ? "TOOL" : category.trim().toUpperCase(Locale.ROOT);
            label = label == null ? "" : label.trim();
            detail = detail == null ? "" : detail.trim();
            status = status == null ? "RUNNING" : status.trim().toUpperCase(Locale.ROOT);
            elapsedMs = Math.max(0L, elapsedMs);
            subagentName = subagentName == null ? "" : subagentName.trim();
        }

        public boolean isRunning() { return "RUNNING".equals(status); }
        public boolean isDone() { return "DONE".equals(status); }
        public boolean isFailed() { return "FAILED".equals(status); }
        public boolean isSubagent() {
            return "SUBAGENT".equals(category) || !subagentName.isEmpty();
        }
    }

    public record AgentActionOption(String id, String label) {
        public AgentActionOption {
            id = id == null ? "" : id.trim();
            label = (label == null || label.isBlank()) ? id : label.trim();
        }
    }

    public record AgentTaskItem(
            String id,
            String title,
            String message,
            String triggerType,
            String scheduleDesc,
            long nextFireEpochMs,
            long nextFireSec,
            boolean enabled,
            String notifyMode,
            int runCount,
            long lastRunMs,
            String lastStatus,
            double threshold,
            int sustainSec,
            int intervalSec
    ) {
        public AgentTaskItem {
            id = id == null ? "" : id.trim();
            title = title == null ? "" : title.trim();
            message = message == null ? "" : message.trim();
            triggerType = triggerType == null ? "INTERVAL" : triggerType.trim().toUpperCase(Locale.ROOT);
            scheduleDesc = scheduleDesc == null ? "" : scheduleDesc.trim();
            nextFireSec = Math.max(0L, nextFireSec);
            notifyMode = notifyMode == null ? "TOAST" : notifyMode.trim().toUpperCase(Locale.ROOT);
            runCount = Math.max(0, runCount);
            lastStatus = lastStatus == null ? "" : lastStatus.trim();
            threshold = Double.isFinite(threshold) ? threshold : 18.0;
            sustainSec = Math.max(0, sustainSec);
            intervalSec = Math.max(0, intervalSec);
        }

        public AgentTaskItem(
                String id, String title, String message, String triggerType, String scheduleDesc,
                long nextFireEpochMs, long nextFireSec, boolean enabled, String notifyMode,
                int runCount, long lastRunMs, String lastStatus, double threshold, int sustainSec
        ) {
            this(id, title, message, triggerType, scheduleDesc, nextFireEpochMs, nextFireSec,
                    enabled, notifyMode, runCount, lastRunMs, lastStatus, threshold, sustainSec, 1800);
        }

        public AgentTaskItem(
                String id, String title, String message, String triggerType, String scheduleDesc,
                long nextFireEpochMs, long nextFireSec, boolean enabled, String notifyMode,
                int runCount, long lastRunMs, String lastStatus
        ) {
            this(id, title, message, triggerType, scheduleDesc, nextFireEpochMs, nextFireSec,
                    enabled, notifyMode, runCount, lastRunMs, lastStatus, 18.0, 15);
        }

        public boolean isWatchdog() { return "WATCHDOG_TPS_LT".equals(triggerType); }

        /** Live client-ticked remaining seconds to next trigger. */
        public long computeRemainingSec(long nowMs) {
            if (!enabled) return 0L;
            if (isWatchdog()) return 0L;
            if (nextFireEpochMs > 0L) {
                return Math.max(0L, (nextFireEpochMs - nowMs + 999L) / 1000L);
            }
            return nextFireSec;
        }

        public String formatCountdown(long nowMs) {
            if (!enabled) return HudI18n.t("Paused");
            if (isWatchdog()) return String.format(Locale.US, HudI18n.t("TPS < %.1f for %ds"), threshold, sustainSec);
            if ("ON_LOGIN".equals(triggerType)) return HudI18n.t("On next login");
            long rem = computeRemainingSec(nowMs);
            if (rem <= 0L) return HudI18n.t("Due now");
            if (rem < 60L) return HudI18n.tf("in %ds", rem);
            if (rem < 3600L) {
                long m = rem / 60L;
                long s = rem % 60L;
                return s > 0 && m < 5
                        ? HudI18n.tf("in %dm %ds", m, s)
                        : HudI18n.tf("in %dm", m);
            }
            long h = rem / 3600L;
            long m = (rem % 3600L) / 60L;
            return m > 0
                    ? HudI18n.tf("in %dh %dm", h, m)
                    : HudI18n.tf("in %dh", h);
        }
    }

    public record AgentInboxItem(
            String id,
            String taskId,
            String title,
            String message,
            String status,
            long createdAtMs,
            List<AgentActionOption> actions,
            String parentTaskId,
            String notifyMode
    ) {
        public AgentInboxItem {
            id = id == null ? "" : id.trim();
            taskId = taskId == null ? "" : taskId.trim();
            title = title == null ? "" : stripVariationSelectors(title.trim());
            message = message == null ? "" : stripVariationSelectors(message.trim());
            status = status == null ? "UNREAD" : status.trim().toUpperCase(Locale.ROOT);
            actions = actions == null ? List.of() : List.copyOf(actions);
            parentTaskId = parentTaskId == null ? "" : parentTaskId.trim();
            notifyMode = (notifyMode == null || notifyMode.isBlank()) ? "TOAST" : notifyMode.trim().toUpperCase(Locale.ROOT);
        }

        public AgentInboxItem(
                String id, String taskId, String title, String message,
                String status, long createdAtMs, List<AgentActionOption> actions
        ) {
            this(id, taskId, title, message, status, createdAtMs, actions, "", "TOAST");
        }

        public boolean isUnread() { return "UNREAD".equals(status); }
        public boolean isSnoozed() { return "SNOOZED".equals(status); }
        public boolean isAcked() { return "ACKED".equals(status) || "ACK".equals(status) || "READ".equals(status); }
    }

    public record ToastNotification(
            String inboxId,
            String title,
            String message,
            long createdAtMs,
            long expiresAtMs
    ) {}

    public static final List<String> PROVIDER_GROUP_ORDER = List.of(
            "Auto", "Gemini", "Cloudflare", "MilionSeek", "Pirten", "Other"
    );

    public static final long DELETE_CONFIRM_TIMEOUT_MS = 4_000L;

    public record PersonaItem(String id, String name, String icon, String desc, String greeting, boolean custom, String defaultModel) {
        public PersonaItem {
            defaultModel = defaultModel == null ? "" : defaultModel.trim();
        }

        public PersonaItem(String id, String name, String icon, String desc, String greeting, boolean custom) {
            this(id, name, icon, desc, greeting, custom, "");
        }

        public PersonaItem(String id, String name, String icon, String desc) {
            this(id, name, icon, desc, "", false, "");
        }

        public PersonaItem(String id, String name, String icon, String desc, String greeting) {
            this(id, name, icon, desc, greeting, false, "");
        }

        public String shortBadge() {
            return stripVariationSelectors((icon == null || icon.isBlank() ? "" : icon + " ") + (name == null ? id : name));
        }
    }

    public record SessionItem(
            String id, String title, String personaId, int turnCount, long updatedAt, boolean active,
            String mode, boolean pinned
    ) {
        public SessionItem {
            mode = (mode == null || mode.isBlank()) ? "HARNESS" : UiMode.fromWire(mode).wire();
        }

        public SessionItem(String id, String title, String personaId, int turnCount, long updatedAt, boolean active) {
            this(id, title, personaId, turnCount, updatedAt, active, "HARNESS", false);
        }
    }

    public record AvailableModelItem(
            String id,
            String label,
            String desc,
            String maxThinking,
            List<String> supportedThinking,
            int contextWindow,
            String providerGroup,
            String healthStatus,
            int cooldownSec,
            int latencyMs,
            String tierGroup,
            boolean autoDiscovered
    ) {
        public AvailableModelItem {
            providerGroup = normalizeProviderGroup(providerGroup);
            healthStatus = normalizeHealthStatus(healthStatus);
            cooldownSec = Math.max(0, cooldownSec);
            supportedThinking = supportedThinking == null ? List.of() : List.copyOf(supportedThinking);
            tierGroup = normalizeTierGroup(tierGroup, id, providerGroup);
        }

        public AvailableModelItem(
                String id, String label, String desc, String maxThinking,
                List<String> supportedThinking, int contextWindow,
                String providerGroup, String healthStatus, int cooldownSec, int latencyMs
        ) {
            this(id, label, desc, maxThinking, supportedThinking, contextWindow,
                    providerGroup, healthStatus, cooldownSec, latencyMs, "", false);
        }

        public AvailableModelItem(
                String id, String label, String desc, String maxThinking,
                List<String> supportedThinking, int contextWindow
        ) {
            this(id, label, desc, maxThinking, supportedThinking, contextWindow, "Other", "OK", 0, -1, "", false);
        }

        public AvailableModelItem(String id, String label, String desc, String maxThinking) {
            this(id, label, desc, maxThinking, List.of("low", "medium", "high"), 128_000, "Other", "OK", 0, -1, "", false);
        }
    }

    public static String normalizeTierGroup(String raw, String modelId, String providerGroup) {
        if (raw != null && !raw.isBlank()) {
            String u = raw.trim().toUpperCase(Locale.ROOT);
            if ("AUTO".equals(u) || "FEATURED".equals(u) || "ENGINEERING".equals(u) || "MORE".equals(u)) {
                return u;
            }
        }
        String mid = modelId == null ? "" : modelId.toLowerCase(Locale.ROOT);
        if ("auto".equals(mid) || "Auto".equalsIgnoreCase(providerGroup)) return "AUTO";
        if (mid.startsWith("@cf/") || "Cloudflare".equalsIgnoreCase(providerGroup)) return "MORE";
        if (mid.contains("oss-120b") || mid.contains("neon") || mid.contains("gpt-5") || mid.contains("astra")
                || "Pirten".equalsIgnoreCase(providerGroup)) return "ENGINEERING";
        return "FEATURED";
    }

    public record SuggestedModelItem(String id, String label, String providerGroup, int latencyMs) {
        public SuggestedModelItem {
            id = id == null ? "" : id.trim();
            label = (label == null || label.isBlank()) ? id : label.trim();
            providerGroup = normalizeProviderGroup(providerGroup);
        }
    }

    public record OverviewData(
            String world,
            String beijingTime,
            int onlinePlayers,
            int activeTrains,
            String activeSessionId,
            String activeSessionTitle,
            int customPersonaCap,
            double lastTokPerSec,
            int contextUsedTokens,
            int contextMaxTokens,
            int effectiveContextMaxTokens,
            boolean contextEstimated,
            int agentUnreadCount,
            int agentTaskCount,
            String playerName,
            String balanceText,
            String lpGroupName,
            String lpGroupDisplay,
            String worldId
    ) {
        public OverviewData {
            if (effectiveContextMaxTokens <= 0) {
                effectiveContextMaxTokens = contextMaxTokens > 0 ? contextMaxTokens : 128_000;
            }
            agentUnreadCount = Math.max(0, agentUnreadCount);
            agentTaskCount = Math.max(0, agentTaskCount);
            playerName = playerName == null ? "" : playerName;
            balanceText = balanceText == null ? "" : balanceText;
            lpGroupName = lpGroupName == null ? "" : lpGroupName;
            lpGroupDisplay = lpGroupDisplay == null ? "" : lpGroupDisplay;
            worldId = worldId == null ? "" : worldId;
        }

        public OverviewData(
                String world,
                String beijingTime,
                int onlinePlayers,
                int activeTrains,
                String activeSessionId,
                String activeSessionTitle,
                int customPersonaCap,
                double lastTokPerSec,
                int contextUsedTokens,
                int contextMaxTokens,
                int effectiveContextMaxTokens,
                boolean contextEstimated,
                int agentUnreadCount,
                int agentTaskCount
        ) {
            this(world, beijingTime, onlinePlayers, activeTrains, activeSessionId, activeSessionTitle,
                    customPersonaCap, lastTokPerSec, contextUsedTokens, contextMaxTokens,
                    effectiveContextMaxTokens, contextEstimated, agentUnreadCount, agentTaskCount,
                    "", "", "", "", "");
        }

        public OverviewData(
                String world,
                String beijingTime,
                int onlinePlayers,
                int activeTrains,
                String activeSessionId,
                String activeSessionTitle,
                int customPersonaCap,
                double lastTokPerSec,
                int contextUsedTokens,
                int contextMaxTokens,
                int effectiveContextMaxTokens,
                boolean contextEstimated
        ) {
            this(world, beijingTime, onlinePlayers, activeTrains, activeSessionId, activeSessionTitle,
                    customPersonaCap, lastTokPerSec, contextUsedTokens, contextMaxTokens,
                    effectiveContextMaxTokens, contextEstimated, 0, 0, "", "", "", "", "");
        }

        public OverviewData(
                String world,
                String beijingTime,
                int onlinePlayers,
                int activeTrains,
                String activeSessionId,
                String activeSessionTitle,
                int customPersonaCap,
                double lastTokPerSec,
                int contextUsedTokens,
                int contextMaxTokens,
                boolean contextEstimated
        ) {
            this(world, beijingTime, onlinePlayers, activeTrains, activeSessionId, activeSessionTitle,
                    customPersonaCap, lastTokPerSec, contextUsedTokens, contextMaxTokens, contextMaxTokens,
                    contextEstimated, 0, 0, "", "", "", "", "");
        }

        public OverviewData(
                String world,
                String beijingTime,
                int onlinePlayers,
                int activeTrains,
                String activeSessionId,
                String activeSessionTitle
        ) {
            this(world, beijingTime, onlinePlayers, activeTrains, activeSessionId, activeSessionTitle,
                    3, -1.0, 0, 128_000, 128_000, true, 0, 0, "", "", "", "", "");
        }

        public static final OverviewData EMPTY = new OverviewData(
                "Unknown World", "--:--", 0, 0, "", "", 3, -1.0, 0, 128_000, 128_000, true, 0, 0, "", "", "", "", ""
        );
    }

    public record TraceItem(String tool, String summary, long elapsedMs, boolean ok) {
        public boolean isSubAgent() {
            return tool != null && tool.startsWith("sub:");
        }
    }

    public record ActionItem(String type, String target, String label) {}

    public record PendingPlanItem(
            long turnId,
            String sessionId,
            long generation,
            String summary,
            List<String> steps,
            String proposalHash,
            boolean truncated
    ) {
        public PendingPlanItem {
            sessionId = sessionId == null ? "" : sessionId.trim();
            summary = summary == null ? "" : summary.trim();
            steps = steps == null ? List.of() : List.copyOf(steps);
            proposalHash = proposalHash == null ? "" : proposalHash.trim();
        }

        public PendingPlanItem(long turnId, String sessionId, long generation, String summary, List<String> steps) {
            this(turnId, sessionId, generation, summary, steps, "", false);
        }

        public boolean isValid() { return turnId > 0L; }
    }

    public record HandoffOfferItem(
            String id,
            String sourceMode,
            String targetMode,
            String title,
            String summary,
            String actionLabel,
            int version,
            String handoffKind,
            List<String> displayedFields,
            String payloadSha256,
            long expiresAtMs
    ) {
        public HandoffOfferItem {
            id = id == null ? "" : id.trim();
            sourceMode = (sourceMode == null || sourceMode.isBlank()) ? "CHAT" : UiMode.fromWire(sourceMode).wire();
            targetMode = (targetMode == null || targetMode.isBlank()) ? "AGENT" : UiMode.fromWire(targetMode).wire();
            title = title == null ? "" : stripVariationSelectors(title.trim());
            summary = summary == null ? "" : stripVariationSelectors(summary.trim());
            actionLabel = (actionLabel == null || actionLabel.isBlank()) ? HudI18n.t("Approve handoff") : stripVariationSelectors(actionLabel.trim());
            version = Math.max(1, version);
            handoffKind = handoffKind == null ? "" : handoffKind.trim();
            displayedFields = displayedFields == null ? List.of() : List.copyOf(displayedFields);
            payloadSha256 = payloadSha256 == null ? "" : payloadSha256.trim();
        }

        public HandoffOfferItem(
                String id, String sourceMode, String targetMode, String title, String summary, String actionLabel
        ) {
            this(id, sourceMode, targetMode, title, summary, actionLabel, 1, "", List.of(), "", 0L);
        }

        public boolean isValid() { return !id.isEmpty(); }
    }

    public record HandoffResultItem(
            String handoffId,
            String status,
            String targetMode,
            String targetRef,
            String message
    ) {
        public HandoffResultItem {
            handoffId = handoffId == null ? "" : handoffId.trim();
            status = status == null ? "ERROR" : status.trim().toUpperCase(Locale.ROOT);
            targetMode = targetMode == null ? "" : targetMode.trim();
            targetRef = targetRef == null ? "" : targetRef.trim();
            message = message == null ? "" : stripVariationSelectors(message.trim());
        }

        public boolean isApplied() { return "APPLIED".equals(status); }
    }

    public record LookingAtInfo(int x, int y, int z, String block) {
        public LookingAtInfo {
            block = block == null ? "" : block.trim();
        }
        public boolean isPresent() { return !block.isEmpty(); }
    }

    public record TelemetrySnapshot(
            long sampledAtMs,
            double tps1m,
            double tps5m,
            double msptP50,
            double msptP95,
            List<Double> msptHistory,
            String world,
            int chunkX,
            int chunkZ,
            String plotOrRes,
            int selectionVolume,
            String selectionSummary,
            int onlinePlayers,
            int activeTrains,
            String origin
    ) {
        public TelemetrySnapshot {
            msptHistory = msptHistory == null ? List.of() : List.copyOf(msptHistory);
            world = world == null ? "" : world.trim();
            plotOrRes = (plotOrRes == null || plotOrRes.isBlank()) ? "Unclaimed" : plotOrRes.trim();
            selectionSummary = selectionSummary == null ? "" : selectionSummary.trim();
            origin = origin == null ? "" : origin.trim();
        }

        public boolean hasValidSample() { return sampledAtMs > 0L; }

        public boolean isStale(long serverNowMs, long ttlMs) {
            if (sampledAtMs <= 0L) return true;
            return (serverNowMs - sampledAtMs) > ttlMs;
        }

        public static final TelemetrySnapshot EMPTY = new TelemetrySnapshot(
                0L, -1.0, -1.0, -1.0, -1.0, List.of(), "", 0, 0, "Unclaimed", 0, "", 0, 0, ""
        );
    }

    public record BlockShareItem(String blockName, double percent, int colorAbgr) {
        public BlockShareItem {
            blockName = blockName == null ? "" : blockName.trim();
            percent = Double.isFinite(percent) ? Math.max(0.0, Math.min(100.0, percent)) : 0.0;
        }
    }

    public record ArtifactItem(
            String type,
            String title,
            String summary,
            String riskLevel,
            String status,
            String preStateHash,
            String proposalId,
            String proposalHash,
            long turnId,
            String sessionId,
            long generation,
            boolean truncated,
            boolean escalated,
            String undoToken,
            String auditId,
            long elapsedMs,
            List<String> diffRemoved,
            List<String> diffAdded,
            List<String> hotspots,
            List<BlockShareItem> blockShares,
            List<String> metrics,
            String verifyMessage,
            double tps1m,
            double msptP50,
            double msptP95,
            int selectionVolume,
            String selectionBounds,
            long createdAtMs
    ) {
        public ArtifactItem {
            type = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
            title = title == null ? "" : stripVariationSelectors(title.trim());
            summary = summary == null ? "" : stripVariationSelectors(summary.trim());
            riskLevel = riskLevel == null ? "LOW" : riskLevel.trim().toUpperCase(Locale.ROOT);
            status = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
            preStateHash = preStateHash == null ? "" : preStateHash.trim();
            proposalId = proposalId == null ? "" : proposalId.trim();
            proposalHash = proposalHash == null ? "" : proposalHash.trim();
            sessionId = sessionId == null ? "" : sessionId.trim();
            undoToken = undoToken == null ? "" : undoToken.trim();
            auditId = auditId == null ? "" : auditId.trim();
            diffRemoved = diffRemoved == null ? List.of() : List.copyOf(diffRemoved);
            diffAdded = diffAdded == null ? List.of() : List.copyOf(diffAdded);
            hotspots = hotspots == null ? List.of() : List.copyOf(hotspots);
            blockShares = blockShares == null ? List.of() : List.copyOf(blockShares);
            metrics = metrics == null ? List.of() : List.copyOf(metrics);
            verifyMessage = verifyMessage == null ? "" : stripVariationSelectors(verifyMessage.trim());
            selectionBounds = selectionBounds == null ? "" : selectionBounds.trim();
        }

        public boolean isHighRisk() {
            return "HIGH".equals(riskLevel) || "HIGH_RISK".equals(riskLevel) || "HIGH_DIFF_GATE".equals(riskLevel);
        }
    }

    public record UndoStackEntry(String undoToken, String auditId, String summary, long tsMs, boolean reverted) {
        public UndoStackEntry {
            undoToken = undoToken == null ? "" : undoToken.trim();
            auditId = auditId == null ? "" : auditId.trim();
            summary = summary == null ? "" : stripVariationSelectors(summary.trim());
        }
    }

    private static final class FrameChunkBuffer {
        final int total;
        final String[] parts;
        final long firstSeenMs;
        int receivedCount = 0;

        FrameChunkBuffer(int total, long nowMs) {
            this.total = total;
            this.parts = new String[total];
            this.firstSeenMs = nowMs;
        }
    }

    public record FeedEntry(
            long id,
            boolean isUser,
            boolean isError,
            String personaId,
            String personaBadge,
            String text,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            double tokPerSec,
            String actualModelId,
            String fallbackFromModel,
            String failedModelId,
            String retryQuestion,
            List<SuggestedModelItem> suggestedModels,
            String sessionId,
            boolean readOnly,
            List<StageStepItem> steps,
            String mode,
            PendingPlanItem pendingPlan,
            HandoffOfferItem handoffOffer,
            List<ArtifactItem> artifacts
    ) {
        public FeedEntry {
            actualModelId = actualModelId == null ? "" : actualModelId;
            fallbackFromModel = fallbackFromModel == null ? "" : fallbackFromModel;
            failedModelId = failedModelId == null ? "" : failedModelId;
            retryQuestion = retryQuestion == null ? "" : retryQuestion;
            suggestedModels = suggestedModels == null ? List.of() : List.copyOf(suggestedModels);
            sessionId = sessionId == null ? "" : sessionId;
            steps = steps == null ? List.of() : List.copyOf(steps);
            mode = (mode == null || mode.isBlank()) ? "HARNESS" : mode.trim().toUpperCase(Locale.ROOT);
            artifacts = artifacts == null ? List.of() : List.copyOf(artifacts);
        }

        public FeedEntry(
                long id, boolean isUser, boolean isError, String personaId, String personaBadge,
                String text, String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions,
                long elapsedMs, double tokPerSec, String actualModelId, String fallbackFromModel,
                String failedModelId, String retryQuestion, List<SuggestedModelItem> suggestedModels,
                String sessionId, boolean readOnly, List<StageStepItem> steps, String mode,
                PendingPlanItem pendingPlan, HandoffOfferItem handoffOffer
        ) {
            this(id, isUser, isError, personaId, personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, tokPerSec, actualModelId, fallbackFromModel, failedModelId, retryQuestion,
                    suggestedModels, sessionId, readOnly, steps, mode, pendingPlan, handoffOffer, List.of());
        }

        public FeedEntry(
                long id, boolean isUser, boolean isError, String personaId, String personaBadge,
                String text, String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions,
                long elapsedMs, double tokPerSec, String actualModelId, String fallbackFromModel,
                String failedModelId, String retryQuestion, List<SuggestedModelItem> suggestedModels,
                String sessionId, boolean readOnly, List<StageStepItem> steps, String mode,
                PendingPlanItem pendingPlan
        ) {
            this(id, isUser, isError, personaId, personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, tokPerSec, actualModelId, fallbackFromModel, failedModelId, retryQuestion,
                    suggestedModels, sessionId, readOnly, steps, mode, pendingPlan, null);
        }

        public FeedEntry(
                long id, boolean isUser, boolean isError, String personaId, String personaBadge,
                String text, String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions,
                long elapsedMs, double tokPerSec, String actualModelId, String fallbackFromModel,
                String failedModelId, String retryQuestion, List<SuggestedModelItem> suggestedModels,
                String sessionId, boolean readOnly, List<StageStepItem> steps, String mode
        ) {
            this(id, isUser, isError, personaId, personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, tokPerSec, actualModelId, fallbackFromModel, failedModelId, retryQuestion,
                    suggestedModels, sessionId, readOnly, steps, mode, null, null);
        }

        public FeedEntry(
                long id, boolean isUser, boolean isError, String personaId, String personaBadge,
                String text, String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions,
                long elapsedMs, double tokPerSec, String actualModelId, String fallbackFromModel,
                String failedModelId, String retryQuestion, List<SuggestedModelItem> suggestedModels,
                String sessionId, boolean readOnly
        ) {
            this(id, isUser, isError, personaId, personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, tokPerSec, actualModelId, fallbackFromModel, failedModelId, retryQuestion,
                    suggestedModels, sessionId, readOnly, List.of(), "HARNESS");
        }

        public FeedEntry(
                long id, boolean isUser, boolean isError, String personaId, String personaBadge,
                String text, String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions,
                long elapsedMs, double tokPerSec, String actualModelId, String fallbackFromModel,
                String failedModelId, String retryQuestion, List<SuggestedModelItem> suggestedModels
        ) {
            this(id, isUser, isError, personaId, personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, tokPerSec, actualModelId, fallbackFromModel, failedModelId, retryQuestion,
                    suggestedModels, "", false);
        }

        public FeedEntry(
                long id, boolean isUser, boolean isError, String personaId, String personaBadge,
                String text, String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions,
                long elapsedMs, double tokPerSec
        ) {
            this(id, isUser, isError, personaId, personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, tokPerSec, "", "", "", "", List.of(), "", false);
        }

        public FeedEntry(
                long id, boolean isUser, boolean isError, String personaId, String personaBadge,
                String text, String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions, long elapsedMs
        ) {
            this(id, isUser, isError, personaId, personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, -1.0, "", "", "", "", List.of(), "", false);
        }

        public FeedEntry(
                boolean isUser, boolean isError, String personaBadge, String text,
                String fallbackNotice, List<TraceItem> traces, List<ActionItem> actions, long elapsedMs
        ) {
            this(0L, isUser, isError, "default", personaBadge, text, fallbackNotice, traces, actions,
                    elapsedMs, -1.0, "", "", "", "", List.of(), "", false);
        }
    }

    public static final int MAX_ENTRIES = 40;
    public static final int MAX_INPUT_CHARS = MAX_QUESTION_CODEPOINTS;
    public static final float TYPEWRITER_CHARS_PER_SEC = 95.0f;
    public static final List<String> THINKING_STOPS = List.of("low", "medium", "high", "xhigh");
    public static final List<String> THINKING_LABELS_CN = HudI18nBundles.compatList("thinking.labels_zh");
    public static final List<String> THINKING_LABELS_EN = List.of("Low", "Medium", "High", "XHigh");
    public static final float[] FONT_SCALE_STEPS = {0.75f, 1.00f, 1.25f, 1.50f, 1.75f};
    public static final Set<String> KNOWN_AVATAR_IDS = Set.of(
            "default", "architect", "redstone_engineer", "lore_keeper", "railfan", "tourguide"
    );

    private static final HarnessHudState INSTANCE = new HarnessHudState();
    private static final AtomicLong ENTRY_SEQ = new AtomicLong(1L);

    private volatile boolean connected = false;
    private volatile boolean busy = false;
    private volatile boolean drawerOpen = false;
    private volatile int unreadCount = 0;

    // Protocol negotiation & request lifecycle tracking (v1.2)
    private volatile int serverProtocolMinor = 1;
    private volatile int maxQuestionCodepoints = MAX_QUESTION_CODEPOINTS;
    private volatile boolean availableModelsAuthoritative = false;
    private volatile long activeRequestId = 0L;
    private volatile long maxClosedRequestId = 0L;
    private volatile String busySessionId = "";
    private volatile boolean optimisticInFlight = false;
    private volatile long optimisticSentAtMs = 0L;
    private volatile String activeSessionId = "";
    private String pendingOptimisticSessionKey = "";
    private long pendingOptimisticEntryId = -1L;
    private String pendingOptimisticQuestion = "";
    private long modelPrefVersion = 0L;
    private long activeRequestPrefVersion = -1L;
    private volatile String pendingSwitchPersonaId = "";
    private volatile String pendingSwitchPersonaBadge = "";
    private volatile String pendingSwitchPersonaGreeting = "";
    private volatile String statusNotice = "";
    private volatile long statusNoticeExpiresAtMs = 0L;
    private final Set<Long> closedRequestIds = new LinkedHashSet<>();
    private final Map<String, Long> sessionGenerations = new LinkedHashMap<>();
    private final ThinkingSliderSync thinkingSliderSync = new ThinkingSliderSync();

    /**
     * Pure-Java throttle & tail-send tracker for the Thinking Slider (H-F).
     * Ensures rapid dragging never drops the final settled tier against the server's 300ms throttle.
     */
    public static final class ThinkingSliderSync {
        public static final long THROTTLE_MS = 320L;

        private String lastSentModel = "";
        private String lastSentThinking = "";
        private String currentModel = "";
        private String currentThinking = "";
        private boolean dirty = false;
        private boolean releasePending = false;
        private long lastSentAtMs = 0L;
        private long pendingDueAtMs = 0L;

        public synchronized void reset() {
            lastSentModel = "";
            lastSentThinking = "";
            currentModel = "";
            currentThinking = "";
            dirty = false;
            releasePending = false;
            lastSentAtMs = 0L;
            pendingDueAtMs = 0L;
        }

        public synchronized void recordExternalSend(String model, String thinking, long nowMs) {
            this.lastSentModel = model == null ? "" : model.trim();
            this.lastSentThinking = thinking == null ? "" : thinking.trim();
            this.currentModel = this.lastSentModel;
            this.currentThinking = this.lastSentThinking;
            this.dirty = false;
            this.releasePending = false;
            this.lastSentAtMs = Math.max(1L, nowMs);
            this.pendingDueAtMs = 0L;
        }

        public synchronized boolean onDragChanged(
                String model, String thinking, long nowMs,
                java.util.function.BiPredicate<String, String> sender
        ) {
            String m = model == null ? "" : model.trim();
            String t = thinking == null ? "" : thinking.trim();
            this.currentModel = m;
            this.currentThinking = t;
            if (m.equals(this.lastSentModel) && t.equals(this.lastSentThinking)) {
                this.dirty = false;
                this.releasePending = false;
                this.pendingDueAtMs = 0L;
                return false;
            }
            this.dirty = true;
            long safeNow = Math.max(1L, nowMs);
            if (this.lastSentAtMs == 0L || (safeNow - this.lastSentAtMs) >= THROTTLE_MS) {
                return trySend(m, t, safeNow, sender);
            }
            this.pendingDueAtMs = this.lastSentAtMs + THROTTLE_MS;
            return false;
        }

        public synchronized boolean onDragReleased(
                long nowMs,
                java.util.function.BiPredicate<String, String> sender
        ) {
            if (!this.dirty || (this.currentModel.equals(this.lastSentModel) && this.currentThinking.equals(this.lastSentThinking))) {
                this.dirty = false;
                this.releasePending = false;
                this.pendingDueAtMs = 0L;
                return false;
            }
            long safeNow = Math.max(1L, nowMs);
            if (this.lastSentAtMs == 0L || (safeNow - this.lastSentAtMs) >= THROTTLE_MS) {
                return trySend(this.currentModel, this.currentThinking, safeNow, sender);
            }
            this.releasePending = true;
            this.pendingDueAtMs = this.lastSentAtMs + THROTTLE_MS;
            return false;
        }

        public synchronized boolean tickPendingTailSend(
                long nowMs,
                java.util.function.BiPredicate<String, String> sender
        ) {
            if (!this.dirty) return false;
            long safeNow = Math.max(1L, nowMs);
            if (this.pendingDueAtMs > 0L && safeNow >= this.pendingDueAtMs) {
                return trySend(this.currentModel, this.currentThinking, safeNow, sender);
            }
            return false;
        }

        public synchronized boolean flushPending(
                long nowMs,
                java.util.function.BiPredicate<String, String> sender
        ) {
            if (!this.dirty) return false;
            return trySend(this.currentModel, this.currentThinking, Math.max(1L, nowMs), sender);
        }

        public synchronized boolean isDirty() { return dirty; }
        public synchronized boolean isReleasePending() { return releasePending; }
        public synchronized String getCurrentThinking() { return currentThinking; }
        public synchronized String getLastSentThinking() { return lastSentThinking; }

        private boolean trySend(
                String model, String thinking, long safeNow,
                java.util.function.BiPredicate<String, String> sender
        ) {
            if (sender == null) return false;
            boolean sent = sender.test(model, thinking);
            if (sent) {
                this.lastSentModel = model;
                this.lastSentThinking = thinking;
                this.lastSentAtMs = safeNow;
                this.dirty = false;
                this.releasePending = false;
                this.pendingDueAtMs = 0L;
            }
            return sent;
        }
    }

    // Layout & V3.0 Muse + Antigravity + Codex workspace modes
    private volatile boolean fullscreenMode = false;
    private volatile boolean rightRailOpen = true;
    private volatile boolean compactRightDrawerOpen = false;
    private volatile boolean historyDrawerOpen = false;
    private volatile UiMode uiMode = UiMode.HARNESS;
    private volatile AgentDrawerTab agentDrawerTab = AgentDrawerTab.OVERVIEW;
    private volatile RightRailTab rightRailTab = RightRailTab.OVERVIEW;
    private volatile PopoverMode popoverMode = PopoverMode.NONE;
    private volatile boolean approvalMode = true; // true = "", false = ""
    private volatile float uiScale = HudPreferencesStore.DEFAULT_UI_SCALE;
    private volatile boolean useImGui = true;

    // V4.0 Protocol v1.4 role-based capability gating, clock skew & 3-domain session isolation
    private volatile boolean canUseHarness = true;
    private volatile boolean canUseAgent = true;
    private volatile String serverEdition = "PRO";
    private volatile boolean privacyConsentRequired = false;
    private volatile String privacyConsentVersion = "";
    private volatile String agentGreeting = "";
    private volatile String customAgentAvatarPath = "";
    private volatile boolean ephemeralEnabled = false;
    private volatile boolean ephemeralRequireHudWatermark = true;
    private volatile int ephemeralTtlHours = 24;
    private volatile String ephemeralWatermarkText = "";
    private volatile long ephemeralGeneration = 0L;
    private volatile boolean harnessRestricted = false;
    private volatile boolean canAdjustThinking = true;
    private volatile long serverClockOffsetMs = 0L;
    private volatile String serverNotice = "";
    private volatile boolean serverNoticeError = false;
    private final Map<UiMode, String> modeActiveSessionIds = new java.util.EnumMap<>(UiMode.class);
    private final Map<UiMode, List<SessionItem>> modeSessions = new java.util.EnumMap<>(UiMode.class);
    private final Map<String, UiMode> sessionModeMap = new LinkedHashMap<>();

    // V5.0 Protocol v1.5 fields: per-domain drafts, chunks, streaming, telemetry, artifacts, chips, receipts
    private volatile int maxHarnessQuestionCodepoints = MAX_QUESTION_CODEPOINTS;
    private volatile String sessionsScope = "";
    private volatile boolean sessionsComplete = true;
    private volatile TelemetrySnapshot telemetry = TelemetrySnapshot.EMPTY;
    private volatile LookingAtInfo lastLookingAt = new LookingAtInfo(0, 64, 0, "");
    private final Map<UiMode, String> draftByMode = new java.util.EnumMap<>(UiMode.class);
    private final Map<UiMode, Boolean> pinnedBottomByMode = new java.util.EnumMap<>(UiMode.class);
    private final Map<UiMode, Integer> unseenCountByMode = new java.util.EnumMap<>(UiMode.class);
    private final Set<String> attachedContextChips = new LinkedHashSet<>();
    private final Map<String, FrameChunkBuffer> frameChunkBuffers = new LinkedHashMap<>();
    private final Map<String, HandoffResultItem> handoffResults = new LinkedHashMap<>();
    private final Set<String> escalatedProposals = new LinkedHashSet<>();
    private final Set<String> revertedUndoTokens = new LinkedHashSet<>();
    private final List<UndoStackEntry> undoStack = Collections.synchronizedList(new ArrayList<>());
    private final Map<Long, Long> planSpawnTimesMs = new LinkedHashMap<>();
    private volatile long streamingRequestId = 0L;
    private volatile String streamingSessionId = "";
    private volatile String streamingMode = "";
    private volatile long lastStreamSeq = -1L;
    private final StringBuilder streamingBuffer = new StringBuilder();
    private volatile boolean pinnedMiniHud = false;
    private volatile boolean commandPaletteOpen = false;
    private volatile int maxUserTasks = 8;
    private double taskThreshold = 18.0;
    private int taskSustainSec = 15;

    // V3.0/V4.0 live client elapsed clock & per-card trace/step tracking
    private volatile long busyStartedAtMs = 0L;
    private volatile long lastCompletedElapsedMs = 0L;
    private final Map<String, StageStepItem> activeSteps = new LinkedHashMap<>();
    private final List<StageStepItem> lastCompletedSteps = Collections.synchronizedList(new ArrayList<>());
    private final Set<Long> expandedStepCardIds = new LinkedHashSet<>();
    private final Set<Long> expandedTraceCardIds = new LinkedHashSet<>();
    private final Map<Long, String> submittedPlanDecisions = new LinkedHashMap<>();
    private final Map<String, String> submittedHandoffDecisions = new LinkedHashMap<>();

    // V3.0/V4.0 Agent proactive companion state (Protocol v1.3 / v1.4)
    private volatile String agentName = "ChunkHelm Agent";
    private volatile boolean agentConnected = false;
    private volatile int agentUnreadCount = 0;
    private volatile int agentTaskCount = 0;
    private final List<AgentTaskItem> agentTasks = Collections.synchronizedList(new ArrayList<>());
    private final List<AgentInboxItem> agentInbox = Collections.synchronizedList(new ArrayList<>());
    private volatile ToastNotification activeToast = null;
    private final java.util.Deque<ToastNotification> toastQueue = new java.util.ArrayDeque<>();

    // V3.0/V4.0 Agent Create/Edit-Task inline form state
    private volatile boolean pendingAgentTaskCreate = false;
    private volatile long pendingAgentTaskCreateAtMs = 0L;
    private volatile String editingTaskId = "";
    private String taskTitle = "";
    private String taskMessage = "";
    private String taskTriggerType = "INTERVAL"; // INTERVAL | ONCE_DELAY | DAILY_TIME | ON_LOGIN
    private String taskValueInput = "30"; // minutes for INTERVAL/ONCE_DELAY, HH:mm for DAILY_TIME
    private String taskNotifyMode = "TOAST"; // TOAST | CHAT | SILENT
    private int taskFocusField = 0; // 0=title, 1=message, 2=value

    // v1.2 settings & 2-click delete confirmation
    private volatile boolean autoFallback = true;
    private volatile boolean soundEnabled = true;
    private volatile String pendingDeleteSessionId = "";
    private volatile long pendingDeleteSessionExpiresAtMs = 0L;
    private volatile String pendingDeleteBotId = "";
    private volatile long pendingDeleteBotExpiresAtMs = 0L;

    // Active persona, model & 4-stop thinking state
    private volatile String activePersonaId = "default";
    private volatile String activePersonaBadge = "✦ ChunkHelm";
    private volatile String modelBadge = "Auto · Low";
    private volatile String roleBadge = "Player";
    private volatile String selectedModel = "auto";
    private volatile String selectedThinking = "low";
    private volatile String preOptimisticModel = "auto";
    private volatile String preOptimisticThinking = "low";
    private volatile boolean optimisticModelPrefPending = false;
    private volatile long optimisticModelPrefAtMs = 0L;
    private static final long OPTIMISTIC_MODEL_PREF_GUARD_MS = 1_500L;
    private volatile String maxThinking = "medium";
    private volatile String userMaxThinking = "medium";
    private volatile List<String> activeSupportedThinking = List.of("low", "medium", "high");
    private volatile int customPersonaCap = 3;
    private volatile double lastTokPerSec = -1.0;
    private volatile int contextUsedTokens = 0;
    private volatile int contextMaxTokens = 128_000;
    private volatile int effectiveContextMaxTokens = 128_000;
    private volatile boolean contextEstimated = true;

    private volatile String stageText = "";
    private volatile float stageProgress = 0.0f;
    private volatile long stageElapsedMs = 0L;
    private volatile boolean tracesExpanded = false;
    private volatile float chatFontScale = 1.00f;
    private volatile int scrollOffset = 0;
    private volatile int maxScrollOffset = 0;
    private volatile int rightRailScrollOffset = 0;
    private volatile int rightRailMaxScrollOffset = 0;
    private volatile long latestAiEntryId = -1L;
    private volatile long latestAiRevealStartMs = 0L;
    private volatile boolean latestAiRevealFinished = true;
    private volatile int mentionSelectedIdx = 0;
    private volatile OverviewData overview = OverviewData.EMPTY;

    private final List<PersonaItem> personas = Collections.synchronizedList(new ArrayList<>());
    private final List<PersonaItem> customPersonas = Collections.synchronizedList(new ArrayList<>());
    private final List<SessionItem> sessions = Collections.synchronizedList(new ArrayList<>());
    private final List<AvailableModelItem> availableModels = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, List<FeedEntry>> sessionFeeds = new LinkedHashMap<>();

    // Main composer input (codepoint-safe + cursor-following viewStart + multiline)
    private String inputDraft = "";
    private int cursorPos = 0;
    private int inputViewStart = 0;
    private boolean allSelected = false;

    // Side-chat quick scratchpad & Create-Bot modal drafts
    private String sideChatDraft = "";
    private String createBotName = "";
    private String createBotStyle = "";
    private int createBotFocusField = 0; // 0 = name, 1 = style

    public static HarnessHudState get() {
        return INSTANCE;
    }

    public static String normalizeProviderGroup(String raw) {
        if (raw == null || raw.isBlank()) return "Other";
        String n = raw.trim().toLowerCase(Locale.ROOT);
        if (HudI18nBundles.compatList("thinking.auto_aliases").contains(raw.trim())) return "Auto";
        return switch (n) {
            case "auto" -> "Auto";
            case "gemini", "google" -> "Gemini";
            case "cloudflare", "cf" -> "Cloudflare";
            case "milionseek", "millionseek" -> "MilionSeek";
            case "deepseek" -> "DeepSeek";
            case "pirten" -> "Pirten";
            case "openai" -> "OpenAI";
            case "anthropic", "claude" -> "Anthropic";
            case "zhipu", "bigmodel", "glm", "chatglm" -> "Zhipu";
            case "qwen", "dashscope", "alibaba", "aliyun" -> "Qwen";
            case "moonshot", "kimi" -> "Moonshot";
            case "xai", "grok" -> "xAI";
            case "minimax" -> "MiniMax";
            case "doubao", "volc", "volcengine", "ark", "bytedance" -> "Doubao";
            case "siliconflow" -> "SiliconFlow";
            case "nvidia", "nvidia nim", "nvidia-nim", "nim" -> "NVIDIA";
            case "groq" -> "Groq";
            case "openrouter", "openrouter free", "openrouter-free" -> "OpenRouter";
            case "kilo", "kilo free" -> "Kilo";
            case "blockrun", "blockrun free" -> "BlockRun";
            case "cohere" -> "Cohere";
            case "requesty" -> "Requesty";
            case "meganova" -> "MegaNova";
            default -> "Other";
        };
    }

    public static String normalizeHealthStatus(String raw) {
        if (raw == null || raw.isBlank()) return "OK";
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "COOLDOWN" -> "COOLDOWN";
            case "ERROR" -> "ERROR";
            case "UNCONFIGURED" -> "UNCONFIGURED";
            default -> "OK";
        };
    }

    public static String resolveAvatarId(String personaId) {
        if (personaId == null || personaId.isBlank()) return "default";
        String norm = personaId.trim().toLowerCase(Locale.ROOT);
        return KNOWN_AVATAR_IDS.contains(norm) ? norm : "default";
    }

    public static int countSubAgentTraces(List<TraceItem> traces) {
        if (traces == null || traces.isEmpty()) return 0;
        int n = 0;
        for (TraceItem t : traces) {
            if (t != null && t.isSubAgent()) n++;
        }
        return n;
    }

    public static int thinkingToStopIndex(String level) {
        if (level == null) return 0;
        String trim = level.trim();
        String low = trim.toLowerCase(Locale.ROOT);
        if ("medium".equals(low) || "med".equals(low) || HudI18nBundles.compatList("thinking.medium_aliases").contains(trim)) return 1;
        if ("high".equals(low) || HudI18nBundles.compatList("thinking.high_aliases").contains(trim)) return 2;
        if ("xhigh".equals(low) || "max".equals(low) || HudI18nBundles.compatList("thinking.xhigh_aliases").contains(trim)) return 3;
        return 0;
    }

    public static String stopIndexToThinking(int idx) {
        int clamped = Math.max(0, Math.min(THINKING_STOPS.size() - 1, idx));
        return THINKING_STOPS.get(clamped);
    }

    public static String thinkingLabelCn(String level) {
        return HudI18n.thinkingLabel(level);
    }

    public static String thinkingLabel(String level) {
        return HudI18n.thinkingLabel(level);
    }

    public synchronized void resetOnDisconnect() {
        HudI18n.clearServerForcedLang();
        connected = false;
        busy = false;
        drawerOpen = false;
        unreadCount = 0;
        serverProtocolMinor = 1;
        maxQuestionCodepoints = MAX_QUESTION_CODEPOINTS;
        maxHarnessQuestionCodepoints = MAX_QUESTION_CODEPOINTS;
        sessionsScope = "";
        sessionsComplete = true;
        telemetry = TelemetrySnapshot.EMPTY;
        lastLookingAt = new LookingAtInfo(0, 64, 0, "");
        draftByMode.clear();
        pinnedBottomByMode.clear();
        unseenCountByMode.clear();
        attachedContextChips.clear();
        frameChunkBuffers.clear();
        handoffResults.clear();
        escalatedProposals.clear();
        revertedUndoTokens.clear();
        pendingUndoTokens.clear();
        undoStack.clear();
        planSpawnTimesMs.clear();
        clearStreamingState();
        commandPaletteOpen = false;
        maxUserTasks = 8;
        taskThreshold = 18.0;
        taskSustainSec = 15;
        availableModelsAuthoritative = false;
        activeRequestId = 0L;
        maxClosedRequestId = 0L;
        busySessionId = "";
        optimisticInFlight = false;
        optimisticSentAtMs = 0L;
        activeSessionId = "";
        clearPendingOptimistic();
        modelPrefVersion = 0L;
        activeRequestPrefVersion = -1L;
        pendingSwitchPersonaId = "";
        pendingSwitchPersonaBadge = "";
        pendingSwitchPersonaGreeting = "";
        statusNotice = "";
        statusNoticeExpiresAtMs = 0L;
        closedRequestIds.clear();
        sessionGenerations.clear();
        thinkingSliderSync.reset();
        popoverMode = PopoverMode.NONE;
        activePersonaId = "default";
        activePersonaBadge = HudI18n.t("✦ ChunkHelm");
        modelBadge = HudI18n.t("Auto · Low");
        roleBadge = HudI18n.t("Player");
        selectedModel = "auto";
        selectedThinking = "low";
        preOptimisticModel = "auto";
        preOptimisticThinking = "low";
        optimisticModelPrefPending = false;
        optimisticModelPrefAtMs = 0L;
        maxThinking = "medium";
        userMaxThinking = "medium";
        activeSupportedThinking = List.of("low", "medium", "high");
        customPersonaCap = 3;
        lastTokPerSec = -1.0;
        contextUsedTokens = 0;
        contextMaxTokens = 128_000;
        effectiveContextMaxTokens = 128_000;
        contextEstimated = true;
        stageText = "";
        stageProgress = 0.0f;
        stageElapsedMs = 0L;
        busyStartedAtMs = 0L;
        lastCompletedElapsedMs = 0L;
        activeSteps.clear();
        lastCompletedSteps.clear();
        expandedStepCardIds.clear();
        expandedTraceCardIds.clear();
        submittedPlanDecisions.clear();
        submittedHandoffDecisions.clear();
        canUseHarness = true;
        canUseAgent = true;
        serverEdition = "PRO";
        privacyConsentRequired = false;
        privacyConsentVersion = "";
        agentGreeting = "";
        ephemeralEnabled = false;
        ephemeralRequireHudWatermark = true;
        ephemeralTtlHours = 24;
        ephemeralWatermarkText = "";
        ephemeralGeneration = 0L;
        harnessRestricted = false;
        canAdjustThinking = true;
        serverClockOffsetMs = 0L;
        serverNotice = "";
        serverNoticeError = false;
        modeActiveSessionIds.clear();
        modeSessions.clear();
        sessionModeMap.clear();
        agentName = HudI18n.t("ChunkHelm Agent");
        agentConnected = false;
        agentUnreadCount = 0;
        agentTaskCount = 0;
        agentTasks.clear();
        agentInbox.clear();
        activeToast = null;
        toastQueue.clear();
        pendingAgentTaskCreate = false;
        pendingAgentTaskCreateAtMs = 0L;
        editingTaskId = "";
        compactRightDrawerOpen = false;
        resetCreateTaskForm();
        scrollOffset = 0;
        maxScrollOffset = 0;
        rightRailScrollOffset = 0;
        rightRailMaxScrollOffset = 0;
        latestAiEntryId = -1L;
        latestAiRevealStartMs = 0L;
        latestAiRevealFinished = true;
        mentionSelectedIdx = 0;
        overview = OverviewData.EMPTY;
        clearPendingDeletes();
        personas.clear();
        customPersonas.clear();
        sessions.clear();
        availableModels.clear();
        sessionFeeds.clear();
        clearInput();
        sideChatDraft = "";
        createBotName = "";
        createBotStyle = "";
        createBotFocusField = 0;
    }

    public synchronized void setDrawerOpen(boolean open) {
        this.drawerOpen = open;
        if (open) {
            this.unreadCount = 0;
        } else {
            this.popoverMode = PopoverMode.NONE;
            this.compactRightDrawerOpen = false;
            if (this.agentDrawerTab == AgentDrawerTab.CREATE) {
                this.agentDrawerTab = AgentDrawerTab.TASKS;
            }
            clearPendingDeletes();
        }
    }

    public boolean isDrawerOpen() { return drawerOpen; }
    public synchronized int getUnreadCount() { return unreadCount; }
    public boolean shouldShowFloatingMiniPill() { return !drawerOpen && (busy || unreadCount > 0 || agentUnreadCount > 0); }

    // ---- V3.0/V4.0 Mode, 3-Domain Isolation, History Drawer & Global uiScale ----
    public UiMode getUiMode() { return uiMode; }
    public synchronized void setUiMode(UiMode mode) {
        if (mode == null) return;
        // V4.0 role-based gating: HARNESS hidden & blocked when !canUseHarness
        if (mode == UiMode.HARNESS && !this.canUseHarness) {
            mode = UiMode.CHAT;
        }
        // V5.6.0 server-driven capability gating: AGENT hidden & blocked on FREE servers (zero client lock!)
        if (mode == UiMode.AGENT && !this.canUseAgent) {
            mode = UiMode.CHAT;
        }
        // V5.7.0 server-driven ephemeral creative mode gating
        boolean ephemeralRevoked = (mode == UiMode.EPHEMERAL && !this.ephemeralEnabled);
        if (ephemeralRevoked) {
            mode = UiMode.CHAT;
        }
        transitionUiModeInternal(mode, ephemeralRevoked || !this.ephemeralEnabled);
    }

    /**
     * V5.7.0 AI-P1-05 + AI-P1-06: Single draft-isolated mode transition used by BOTH local switches
     * and server-driven HELLO_ACK mode switches/revocations.
     */
    private void transitionUiModeInternal(UiMode mode, boolean wipeOutgoingEphemeralDraft) {
        if (mode == null) return;
        if (mode != UiMode.EPHEMERAL) {
            this.ephemeralWatermarkText = "";
        }
        if (this.uiMode == mode) {
            if (wipeOutgoingEphemeralDraft) {
                draftByMode.remove(UiMode.EPHEMERAL);
            }
            return;
        }
        // Save outgoing domain's active session pointer, session list & isolated draft
        modeActiveSessionIds.put(this.uiMode, this.activeSessionId == null ? "" : this.activeSessionId);
        if (this.uiMode == UiMode.EPHEMERAL && wipeOutgoingEphemeralDraft) {
            draftByMode.remove(UiMode.EPHEMERAL);
        } else {
            draftByMode.put(this.uiMode, this.inputDraft == null ? "" : this.inputDraft);
        }
        synchronized (sessions) {
            modeSessions.put(this.uiMode, new ArrayList<>(sessions));
        }
        this.uiMode = mode;
        // Restore incoming domain's own active session pointer, session list & isolated draft (zero cross-domain leak!)
        this.activeSessionId = modeActiveSessionIds.getOrDefault(mode, "");
        String restoredDraft = draftByMode.getOrDefault(mode, "");
        this.inputDraft = restoredDraft;
        this.cursorPos = restoredDraft.length();
        this.inputViewStart = Math.min(this.inputViewStart, this.cursorPos);
        this.allSelected = false;
        this.mentionSelectedIdx = 0;
        List<SessionItem> restoredSessions = modeSessions.get(mode);
        this.sessions.clear();
        if (restoredSessions != null) {
            this.sessions.addAll(restoredSessions);
        }
        clearPendingOptimistic();
        this.popoverMode = PopoverMode.NONE;
        if (mode != UiMode.AGENT && this.agentDrawerTab == AgentDrawerTab.CREATE) {
            this.agentDrawerTab = AgentDrawerTab.TASKS;
        }
        if (mode == UiMode.CHAT || mode == UiMode.EPHEMERAL) {
            this.compactRightDrawerOpen = false;
        }
        // CHAT and EPHEMERAL modes default right drawer CLOSED for maximum reading space
        this.rightRailOpen = (mode != UiMode.CHAT && mode != UiMode.EPHEMERAL);
        this.scrollOffset = 0;
        this.rightRailScrollOffset = 0;
    }

    public boolean isUseImGui() { return useImGui; }
    public synchronized void setUseImGui(boolean use) { this.useImGui = use; }

    public boolean canUseHarness() { return canUseHarness; }
    public boolean canUseAgent() { return canUseAgent; }
    public String getServerEdition() { return serverEdition; }
    public boolean isPrivacyConsentRequired() { return privacyConsentRequired; }
    public String getPrivacyConsentVersion() { return privacyConsentVersion; }
    public String getAgentGreeting() { return agentGreeting; }
    public String getCustomAgentAvatarPath() { return customAgentAvatarPath; }
    public boolean isEphemeralEnabled() { return ephemeralEnabled; }
    public boolean isEphemeralRequireHudWatermark() { return ephemeralRequireHudWatermark; }
    public int getEphemeralTtlHours() { return ephemeralTtlHours; }
    public String getEphemeralWatermarkText() { return this.uiMode == UiMode.EPHEMERAL ? ephemeralWatermarkText : ""; }
    public long getEphemeralGeneration() { return ephemeralGeneration; }
    public boolean isEphemeralSessionActive() { return this.uiMode == UiMode.EPHEMERAL; }
    public boolean canExportCurrentSession() { return !isEphemeralSessionActive(); }
    public synchronized void setCustomAgentAvatarPath(String path) {
        this.customAgentAvatarPath = path == null ? "" : path.trim();
    }
    public synchronized void applyV56Capabilities(
            boolean canUseAgentFlag,
            String edition,
            boolean consentRequired,
            String consentVersion,
            String greeting
    ) {
        this.canUseAgent = canUseAgentFlag;
        this.serverEdition = (edition == null || edition.isBlank()) ? "PRO" : edition.trim().toUpperCase(Locale.ROOT);
        this.privacyConsentRequired = consentRequired;
        this.privacyConsentVersion = consentVersion == null ? "" : consentVersion.trim();
        this.agentGreeting = greeting == null ? "" : stripVariationSelectors(greeting).trim();
        if (!this.canUseAgent && this.uiMode == UiMode.AGENT) {
            transitionUiModeInternal(UiMode.CHAT, false);
        }
    }

    /** Called immediately before {@code applyHelloAckV15} so server-driven EPHEMERAL mode sync/revocation is atomic. */
    public synchronized void prepareV57EphemeralHandshake(boolean enabled) {
        prepareV57EphemeralHandshake(enabled, this.ephemeralGeneration);
    }

    /**
     * V5.7.0 AI3-P1-05: Updates {@code ephemeralGeneration} & evicts stale ephemeral cache BEFORE
     * {@code applyHelloAckV15} populates the fresh authoritative surviving turns (prevents post-hydration wipe!).
     */
    public synchronized void prepareV57EphemeralHandshake(boolean enabled, long generation) {
        this.ephemeralEnabled = enabled;
        if (generation > this.ephemeralGeneration) {
            this.ephemeralGeneration = generation;
            sessionFeeds.remove("ephemeral");
            sessionGenerations.remove("ephemeral");
            if (this.uiMode == UiMode.EPHEMERAL) {
                clearPendingOptimistic();
                this.busy = false;
                this.busySessionId = "";
                this.optimisticInFlight = false;
            }
        }
        if (!enabled) {
            draftByMode.remove(UiMode.EPHEMERAL);
            sessionFeeds.remove("ephemeral");
            sessionGenerations.remove("ephemeral");
            this.ephemeralWatermarkText = "";
            if (this.uiMode == UiMode.EPHEMERAL) {
                transitionUiModeInternal(UiMode.CHAT, true);
            }
        }
    }

    public synchronized void applyV57EphemeralCapabilities(
            boolean enabled,
            boolean requireHudWatermark,
            int ttlHours,
            String watermarkText
    ) {
        applyV57EphemeralCapabilities(enabled, requireHudWatermark, ttlHours, watermarkText, this.ephemeralGeneration);
    }

    public synchronized void applyV57EphemeralCapabilities(
            boolean enabled,
            boolean requireHudWatermark,
            int ttlHours,
            String watermarkText,
            long generation
    ) {
        this.ephemeralEnabled = enabled;
        this.ephemeralRequireHudWatermark = requireHudWatermark;
        this.ephemeralTtlHours = Math.max(0, ttlHours);
        if (generation > this.ephemeralGeneration) {
            this.ephemeralGeneration = generation;
            // V5.7.0 AI-P1-03: Unconditionally evict cached ephemeral turns in RAM on generation advance (even when new list is empty!)
            sessionFeeds.remove("ephemeral");
            sessionGenerations.remove("ephemeral");
            if (this.uiMode == UiMode.EPHEMERAL) {
                clearPendingOptimistic();
                this.busy = false;
                this.busySessionId = "";
                this.optimisticInFlight = false;
            }
        }
        if (!this.ephemeralEnabled) {
            draftByMode.remove(UiMode.EPHEMERAL);
            sessionFeeds.remove("ephemeral");
            sessionGenerations.remove("ephemeral");
            this.ephemeralWatermarkText = "";
            if (this.uiMode == UiMode.EPHEMERAL) {
                transitionUiModeInternal(UiMode.CHAT, true);
            }
            return;
        }
        // V5.7.0 AI-P1-05: Keep watermark text ONLY while uiMode == EPHEMERAL; clear otherwise!
        this.ephemeralWatermarkText = (this.uiMode == UiMode.EPHEMERAL && watermarkText != null)
                ? stripVariationSelectors(watermarkText).trim()
                : "";
    }

    /** V5.7.0 AI-P1-06: Pure wire-op resolver for New Chat / Ephemeral Reset button. */
    public static String resolveNewChatWireOp(UiMode mode) {
        return mode == UiMode.EPHEMERAL ? "CLEAR_SESSION" : "NEW_CHAT";
    }

    /** V5.7.0 AI-P1-06: Pure target-mode/sessionId resolver for New Chat / Ephemeral Reset button. */
    public static String resolveNewChatWireTarget(UiMode mode, boolean canUseHarnessFlag, boolean canUseAgentFlag) {
        if (mode == UiMode.EPHEMERAL) return "ephemeral";
        if (mode == UiMode.HARNESS && canUseHarnessFlag) return UiMode.HARNESS.wire();
        if (mode == UiMode.AGENT && canUseAgentFlag) return UiMode.AGENT.wire();
        return UiMode.CHAT.wire();
    }
    public synchronized void clearPrivacyConsentRequired() {
        this.privacyConsentRequired = false;
    }
    public boolean isHarnessRestricted() { return harnessRestricted; }
    public boolean canAdjustThinking() { return canAdjustThinking; }
    public long getServerClockOffsetMs() { return serverClockOffsetMs; }
    public synchronized void updateServerClockOffset(long serverNowMs, long localNowMs) {
        if (serverNowMs > 1_000_000_000_000L && localNowMs > 0L) {
            this.serverClockOffsetMs = serverNowMs - localNowMs;
        }
    }
    public long getServerNowMs(long localNowMs) {
        return localNowMs + this.serverClockOffsetMs;
    }
    public String getServerNotice() { return serverNotice; }
    public boolean isServerNoticeError() { return serverNoticeError; }

    public AgentDrawerTab getAgentDrawerTab() { return agentDrawerTab; }
    public synchronized void setAgentDrawerTab(AgentDrawerTab tab) {
        if (tab == null) return;
        boolean changed = (tab != this.agentDrawerTab);
        this.agentDrawerTab = tab;
        if (changed) {
            this.rightRailScrollOffset = 0;
        }
        if (tab == AgentDrawerTab.CREATE) {
            if (this.popoverMode == PopoverMode.NONE || this.popoverMode == PopoverMode.AGENT_CREATE_TASK) {
                this.popoverMode = PopoverMode.AGENT_CREATE_TASK;
            }
        } else if (this.popoverMode == PopoverMode.AGENT_CREATE_TASK) {
            this.popoverMode = PopoverMode.NONE;
        }
    }

    /** V4-HUD01: Single synchronized exit from Agent CREATE form back to TASKS. */
    public synchronized void exitAgentCreateToTasks() {
        if (this.agentDrawerTab == AgentDrawerTab.CREATE) {
            this.agentDrawerTab = AgentDrawerTab.TASKS;
            this.rightRailScrollOffset = 0;
        }
        if (this.popoverMode == PopoverMode.AGENT_CREATE_TASK) {
            this.popoverMode = PopoverMode.NONE;
        }
    }

    /** V4-HUD01: Unified keyboard focus ownership check for the Agent CREATE form. */
    public synchronized boolean isAgentCreateFocused(boolean rightDrawerVisible) {
        return this.uiMode == UiMode.AGENT
                && this.agentDrawerTab == AgentDrawerTab.CREATE
                && rightDrawerVisible;
    }

    public boolean isHistoryDrawerOpen() { return historyDrawerOpen; }
    public synchronized void setHistoryDrawerOpen(boolean open) { this.historyDrawerOpen = open; }
    public synchronized void toggleHistoryDrawer() { this.historyDrawerOpen = !this.historyDrawerOpen; }

    public float getUiScale() { return uiScale; }
    public synchronized void setUiScale(float scale) {
        if (!Float.isFinite(scale)) scale = HudPreferencesStore.DEFAULT_UI_SCALE;
        this.uiScale = Math.max(HudPreferencesStore.MIN_UI_SCALE, Math.min(HudPreferencesStore.MAX_UI_SCALE, scale));
    }
    public synchronized void stepUiScale(int delta) {
        int closest = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < UI_SCALE_STEPS.length; i++) {
            float d = Math.abs(UI_SCALE_STEPS[i] - this.uiScale);
            if (d < bestDist) {
                bestDist = d;
                closest = i;
            }
        }
        int next = Math.max(0, Math.min(UI_SCALE_STEPS.length - 1, closest + delta));
        this.uiScale = UI_SCALE_STEPS[next];
    }
    public synchronized int getUiScalePercent() {
        return Math.round(this.uiScale * 100.0f);
    }

    // ---- Layout & Codex toggles ----
    public boolean isFullscreenMode() { return fullscreenMode; }
    public synchronized void setFullscreenMode(boolean fs) {
        this.fullscreenMode = fs;
        this.popoverMode = PopoverMode.NONE;
    }
    public synchronized void toggleFullscreenMode() {
        setFullscreenMode(!this.fullscreenMode);
    }

    public boolean isRightRailOpen() { return rightRailOpen; }
    public synchronized void setRightRailOpen(boolean open) {
        this.rightRailOpen = open;
        if (!open) {
            exitAgentCreateToTasks();
        }
    }
    public synchronized void toggleRightRailOpen() {
        setRightRailOpen(!this.rightRailOpen);
    }

    // V4-HUD04: Compact-screen / sidebar floating overlay right drawer
    public boolean isCompactRightDrawerOpen() { return compactRightDrawerOpen; }
    public synchronized void setCompactRightDrawerOpen(boolean open) {
        this.compactRightDrawerOpen = open;
        if (open) {
            this.rightRailScrollOffset = 0;
        } else {
            exitAgentCreateToTasks();
        }
    }
    public synchronized void toggleCompactRightDrawerOpen() {
        setCompactRightDrawerOpen(!this.compactRightDrawerOpen);
    }
    public boolean isRightDrawerOverlayMode(HudLayoutMetrics layout) {
        return layout != null && this.uiMode != UiMode.CHAT && !layout.showRightRail();
    }
    public boolean isRightDrawerActuallyVisible(HudLayoutMetrics layout) {
        return layout != null && (layout.showRightRail() || (isRightDrawerOverlayMode(layout) && this.compactRightDrawerOpen));
    }

    public RightRailTab getRightRailTab() { return rightRailTab; }
    public synchronized void setRightRailTab(RightRailTab tab) {
        if (tab != null && tab != this.rightRailTab) {
            this.rightRailTab = tab;
            this.rightRailScrollOffset = 0;
        }
    }

    // ---- v1.2 settings: autoFallback & soundEnabled ----
    public boolean isAutoFallback() { return autoFallback; }
    public synchronized void setAutoFallback(boolean enabled) { this.autoFallback = enabled; }
    public synchronized boolean toggleAutoFallback() {
        this.autoFallback = !this.autoFallback;
        return this.autoFallback;
    }

    public boolean isSoundEnabled() { return soundEnabled; }
    public synchronized void setSoundEnabled(boolean enabled) { this.soundEnabled = enabled; }
    public synchronized boolean toggleSoundEnabled() {
        this.soundEnabled = !this.soundEnabled;
        return this.soundEnabled;
    }

    // ---- v1.2 2-click delete confirmation (4s timeout) ----
    public synchronized void clearPendingDeletes() {
        this.pendingDeleteSessionId = "";
        this.pendingDeleteSessionExpiresAtMs = 0L;
        this.pendingDeleteBotId = "";
        this.pendingDeleteBotExpiresAtMs = 0L;
    }

    public synchronized boolean isPendingDeleteSession(String sessionId, long nowMs) {
        if (sessionId == null || sessionId.isBlank()) return false;
        if (nowMs > pendingDeleteSessionExpiresAtMs) {
            pendingDeleteSessionId = "";
            pendingDeleteSessionExpiresAtMs = 0L;
            return false;
        }
        return sessionId.equals(pendingDeleteSessionId);
    }

    /** Returns {@code true} when the second click confirms deletion; {@code false} when armed on first click. */
    public synchronized boolean requestDeleteSessionConfirm(String sessionId, long nowMs) {
        if (sessionId == null || sessionId.isBlank()) return false;
        if (isPendingDeleteSession(sessionId, nowMs)) {
            pendingDeleteSessionId = "";
            pendingDeleteSessionExpiresAtMs = 0L;
            return true;
        }
        pendingDeleteSessionId = sessionId;
        pendingDeleteSessionExpiresAtMs = nowMs + DELETE_CONFIRM_TIMEOUT_MS;
        return false;
    }

    private String pendingClearSessionId = "";
    private long pendingClearSessionExpiresAtMs = 0L;

    public synchronized boolean isPendingClearSession(String sessionId, long nowMs) {
        if (sessionId == null || sessionId.isBlank()) return false;
        if (nowMs > pendingClearSessionExpiresAtMs) {
            pendingClearSessionId = "";
            pendingClearSessionExpiresAtMs = 0L;
            return false;
        }
        return sessionId.equals(pendingClearSessionId);
    }

    /** V5.4.1: 2-click confirmation before clearing all messages in a session (matching delete). */
    public synchronized boolean requestClearSessionConfirm(String sessionId, long nowMs) {
        if (sessionId == null || sessionId.isBlank()) return false;
        if (isPendingClearSession(sessionId, nowMs)) {
            pendingClearSessionId = "";
            pendingClearSessionExpiresAtMs = 0L;
            return true;
        }
        pendingClearSessionId = sessionId;
        pendingClearSessionExpiresAtMs = nowMs + DELETE_CONFIRM_TIMEOUT_MS;
        return false;
    }

    public synchronized boolean isPendingDeleteBot(String botId, long nowMs) {
        if (botId == null || botId.isBlank()) return false;
        if (nowMs > pendingDeleteBotExpiresAtMs) {
            pendingDeleteBotId = "";
            pendingDeleteBotExpiresAtMs = 0L;
            return false;
        }
        return botId.equals(pendingDeleteBotId);
    }

    /** Returns {@code true} when the second click confirms deletion; {@code false} when armed on first click. */
    public synchronized boolean requestDeleteBotConfirm(String botId, long nowMs) {
        if (botId == null || botId.isBlank()) return false;
        if (isPendingDeleteBot(botId, nowMs)) {
            pendingDeleteBotId = "";
            pendingDeleteBotExpiresAtMs = 0L;
            return true;
        }
        pendingDeleteBotId = botId;
        pendingDeleteBotExpiresAtMs = nowMs + DELETE_CONFIRM_TIMEOUT_MS;
        return false;
    }

    // ---- Font scale ----
    public float getChatFontScale() {
        return this.chatFontScale;
    }

    public synchronized void setChatFontScale(float scale) {
        this.chatFontScale = Math.max(0.75f, Math.min(1.75f, scale));
    }

    public synchronized void stepChatFontScale(int delta) {
        int closest = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < FONT_SCALE_STEPS.length; i++) {
            float d = Math.abs(FONT_SCALE_STEPS[i] - this.chatFontScale);
            if (d < bestDist) {
                bestDist = d;
                closest = i;
            }
        }
        int next = Math.max(0, Math.min(FONT_SCALE_STEPS.length - 1, closest + delta));
        this.chatFontScale = FONT_SCALE_STEPS[next];
    }

    public synchronized int getChatFontPercent() {
        return Math.round(this.chatFontScale * 100.0f);
    }

    public PopoverMode getPopoverMode() { return popoverMode; }
    public synchronized void setPopoverMode(PopoverMode mode) {
        this.popoverMode = mode == null ? PopoverMode.NONE : mode;
    }
    public synchronized void togglePopover(PopoverMode mode) {
        this.popoverMode = (this.popoverMode == mode) ? PopoverMode.NONE : mode;
    }

    /**
     * Popover keyboard isolation (P2-05): when any non-CREATE_BOT popover is open,
     * Escape closes it and every other key is consumed so Enter/shortcuts never leak to the composer.
     */
    public synchronized KeyDispatchResult routeNonCreateBotKey(boolean isEscape) {
        if (this.popoverMode != PopoverMode.NONE
                && this.popoverMode != PopoverMode.CREATE_BOT
                && this.popoverMode != PopoverMode.AGENT_CREATE_TASK) {
            if (isEscape) {
                this.popoverMode = PopoverMode.NONE;
                return KeyDispatchResult.POPOVER_CLOSED_BY_ESC;
            }
            return KeyDispatchResult.CONSUMED_BY_POPOVER;
        }
        return KeyDispatchResult.FORWARD_TO_COMPOSER;
    }

    /** Appends text to the composer only when no popover/modal is open. */
    public synchronized boolean appendInputIfNoPopover(String s) {
        if (this.popoverMode != PopoverMode.NONE) return false;
        appendInput(s);
        return true;
    }

    /** V4-HUD01: Appends text to the composer only when no popover/modal AND no Agent CREATE form is active. */
    public synchronized boolean appendInputIfNoPopover(String s, boolean rightDrawerVisible) {
        if (isAgentCreateFocused(rightDrawerVisible)) return false;
        return appendInputIfNoPopover(s);
    }

    public boolean isApprovalMode() { return approvalMode; }
    public synchronized void toggleApprovalMode() { this.approvalMode = !this.approvalMode; }
    public synchronized void setApprovalMode(boolean mode) { this.approvalMode = mode; }

    // ---- Subtle temporary status notices ----
    public synchronized void setStatusNotice(String message, long durationMs) {
        setStatusNoticeAt(message, System.currentTimeMillis(), durationMs);
    }

    public synchronized void setStatusNoticeAt(String message, long nowMs, long durationMs) {
        if (message == null || message.isBlank()) {
            clearStatusNotice();
            return;
        }
        this.statusNotice = message.trim();
        this.statusNoticeExpiresAtMs = nowMs + Math.max(500L, durationMs);
    }

    public synchronized String getStatusNotice(long nowMs) {
        if (statusNotice == null || statusNotice.isEmpty()) return "";
        if (nowMs > statusNoticeExpiresAtMs) {
            statusNotice = "";
            statusNoticeExpiresAtMs = 0L;
            return "";
        }
        return statusNotice;
    }

    public synchronized void clearStatusNotice() {
        this.statusNotice = "";
        this.statusNoticeExpiresAtMs = 0L;
    }

    // ---- Protocol capability helpers ----
    public int getServerProtocolMinor() { return serverProtocolMinor; }
    public boolean supportsV12() { return serverProtocolMinor >= 2; }
    public boolean supportsV13() { return serverProtocolMinor >= 3; }
    public boolean supportsV14() { return serverProtocolMinor >= 4; }
    public boolean supportsV15() { return serverProtocolMinor >= 5; }
    public int getMaxHarnessQuestionCodepoints() { return maxHarnessQuestionCodepoints; }
    public int getEffectiveMaxQuestionCodepoints() {
        return this.uiMode == UiMode.HARNESS ? this.maxHarnessQuestionCodepoints : this.maxQuestionCodepoints;
    }
    public String getSessionsScope() { return sessionsScope; }
    public boolean isSessionsComplete() { return sessionsComplete; }
    public TelemetrySnapshot getTelemetry() { return telemetry; }
    public synchronized void setTelemetry(TelemetrySnapshot snap) {
        if (snap != null) this.telemetry = snap;
    }
    public LookingAtInfo getLastLookingAt() { return lastLookingAt; }
    public synchronized void setLastLookingAt(LookingAtInfo info) {
        this.lastLookingAt = info == null ? new LookingAtInfo(0, 64, 0, "") : info;
    }
    private volatile boolean ctrlPWasDown = false;
    public boolean isPinnedMiniHud() { return pinnedMiniHud; }
    public synchronized void setPinnedMiniHud(boolean pinned) { this.pinnedMiniHud = pinned; }
    public synchronized void togglePinnedMiniHud() { this.pinnedMiniHud = !this.pinnedMiniHud; }
    /** V5.7.5: Rising-edge Ctrl+P toggle/unpin handler when HUD drawer is closed (prevents hold flicker). */
    public synchronized boolean handleClosedHudCtrlP(boolean ctrlDown, boolean pDown) {
        boolean pressedNow = ctrlDown && pDown;
        boolean rising = pressedNow && !this.ctrlPWasDown;
        this.ctrlPWasDown = pressedNow;
        if (rising) {
            togglePinnedMiniHud();
            setStatusNotice(this.pinnedMiniHud
                    ? HudI18n.t("Mini monitor pinned (visible when HUD is closed)")
                    : HudI18n.t("Mini monitor unpinned"), 2_500L);
        }
        return rising;
    }
    public synchronized void resetClosedHudCtrlPLatch() {
        this.ctrlPWasDown = false;
    }
    /** V5.7.5: Pinned mini-HUD MUST be hidden when F1 hide-HUD is active or when drawer is open. */
    public boolean shouldRenderPinnedMiniHud(boolean hudHidden) {
        return !hudHidden && !this.drawerOpen && this.pinnedMiniHud;
    }
    public boolean isCommandPaletteOpen() { return commandPaletteOpen; }
    public synchronized void setCommandPaletteOpen(boolean open) { this.commandPaletteOpen = open; }
    public synchronized void toggleCommandPaletteOpen() { this.commandPaletteOpen = !this.commandPaletteOpen; }
    public int getMaxUserTasks() { return Math.max(1, maxUserTasks); }
    public synchronized void setMaxUserTasks(int max) { this.maxUserTasks = Math.max(1, max); }
    public double getTaskThreshold() { return taskThreshold; }
    public int getTaskSustainSec() { return taskSustainSec; }
    public synchronized void setTaskThreshold(double t) { this.taskThreshold = Double.isFinite(t) ? Math.max(1.0, Math.min(20.0, t)) : 18.0; }
    public synchronized void setTaskSustainSec(int s) { this.taskSustainSec = Math.max(5, Math.min(600, s)); }
    public synchronized List<String> getAttachedContextChips() { return List.copyOf(attachedContextChips); }
    public synchronized boolean hasAttachedContextChips() { return !attachedContextChips.isEmpty(); }
    public synchronized boolean isContextChipAttached(String chip) { return chip != null && attachedContextChips.contains(chip); }
    public synchronized void toggleContextChip(String chip) {
        if (chip == null || chip.isBlank()) return;
        String c = chip.trim().toUpperCase(Locale.ROOT);
        if (!attachedContextChips.remove(c)) attachedContextChips.add(c);
    }
    public synchronized void removeContextChip(String chip) {
        if (chip != null) attachedContextChips.remove(chip.trim().toUpperCase(Locale.ROOT));
    }
    public synchronized void clearContextChips() { attachedContextChips.clear(); }

    public synchronized void setPinnedBottomForMode(UiMode mode, boolean pinned) {
        if (mode == null) return;
        pinnedBottomByMode.put(mode, pinned);
        if (pinned) unseenCountByMode.put(mode, 0);
    }
    public synchronized boolean isPinnedBottomForMode(UiMode mode) {
        return mode == null || pinnedBottomByMode.getOrDefault(mode, true);
    }
    public synchronized int getUnseenCountForMode(UiMode mode) {
        return mode == null ? 0 : unseenCountByMode.getOrDefault(mode, 0);
    }
    public synchronized void incrementUnseenIfScrolledUp(UiMode mode) {
        if (mode != null && !isPinnedBottomForMode(mode)) {
            unseenCountByMode.put(mode, unseenCountByMode.getOrDefault(mode, 0) + 1);
        }
    }

    public synchronized void notePlanDisplayed(long turnId, long nowMs) {
        if (turnId > 0L) planSpawnTimesMs.putIfAbsent(turnId, nowMs);
    }
    public synchronized boolean isPlanSpawnGuarded(long turnId, long nowMs) {
        Long ts = planSpawnTimesMs.get(turnId);
        if (ts == null) {
            planSpawnTimesMs.put(turnId, nowMs);
            return true;
        }
        return (nowMs - ts) < PLAN_SPAWN_GUARD_MS;
    }

    public synchronized boolean isProposalEscalated(String proposalId) {
        return proposalId != null && escalatedProposals.contains(proposalId.trim());
    }
    public synchronized void markProposalEscalated(String proposalId) {
        if (proposalId != null && !proposalId.isBlank()) escalatedProposals.add(proposalId.trim());
    }
    private final Set<String> pendingUndoTokens = new java.util.HashSet<>();

    public synchronized boolean isUndoTokenPending(String undoToken) {
        return undoToken != null && pendingUndoTokens.contains(undoToken.trim());
    }

    public synchronized void markUndoTokenPending(String undoToken) {
        if (undoToken != null && !undoToken.isBlank()) pendingUndoTokens.add(undoToken.trim());
    }

    public synchronized void clearPendingUndoTokens() {
        pendingUndoTokens.clear();
    }

    public synchronized boolean isUndoTokenReverted(String undoToken) {
        return undoToken != null && revertedUndoTokens.contains(undoToken.trim());
    }
    public synchronized void markUndoTokenReverted(String undoToken) {
        if (undoToken == null || undoToken.isBlank()) return;
        String tok = undoToken.trim();
        pendingUndoTokens.remove(tok);
        revertedUndoTokens.add(tok);
        synchronized (undoStack) {
            for (int i = 0; i < undoStack.size(); i++) {
                UndoStackEntry u = undoStack.get(i);
                if (tok.equals(u.undoToken())) {
                    undoStack.set(i, new UndoStackEntry(u.undoToken(), u.auditId(), u.summary(), u.tsMs(), true));
                }
            }
        }
    }
    public synchronized List<UndoStackEntry> getUndoStack() {
        synchronized (undoStack) {
            return List.copyOf(undoStack);
        }
    }
    public synchronized void recordUndoEntry(String undoToken, String auditId, String summary, long tsMs) {
        if (undoToken == null || undoToken.isBlank()) return;
        String tok = undoToken.trim();
        synchronized (undoStack) {
            undoStack.removeIf(u -> tok.equals(u.undoToken()));
            undoStack.add(0, new UndoStackEntry(tok, auditId, summary, tsMs, revertedUndoTokens.contains(tok)));
            while (undoStack.size() > 24) undoStack.remove(undoStack.size() - 1);
        }
    }

    private volatile long lastImGuiFrameRenderMs = 0L;

    public void markImGuiFrameRendered(long nowMs) {
        this.lastImGuiFrameRenderMs = Math.max(1L, nowMs);
    }

    public boolean isImGuiMixinActive(long nowMs) {
        long ts = this.lastImGuiFrameRenderMs;
        return ts > 0L && (nowMs - ts) < 2_500L;
    }

    /**
     * V1.5 FRAME_CHUNK reassembler (up to 4 chunks, 10s stale TTL cleanup, bounded pending backlog H04).
     * Returns the complete reassembled JSON payload once all chunks arrive, or null while pending/invalid.
     */
    public synchronized String ingestFrameChunk(String frameId, int idx, int total, String data, long nowMs) {
        frameChunkBuffers.entrySet().removeIf(e -> (nowMs - e.getValue().firstSeenMs) > FRAME_CHUNK_TTL_MS);
        if (frameId == null || frameId.isBlank() || total <= 0 || total > MAX_FRAME_CHUNKS || idx < 0 || idx >= total) {
            return null;
        }
        String safeData = data == null ? "" : data;
        if (safeData.length() > MAX_CHUNK_DATA_CHARS) {
            return null;
        }
        String key = frameId.trim();
        FrameChunkBuffer buf = frameChunkBuffers.get(key);
        if (buf == null || buf.total != total) {
            while (frameChunkBuffers.size() >= MAX_PENDING_FRAME_CHUNKS) {
                String oldestKey = null;
                long oldestTs = Long.MAX_VALUE;
                for (var e : frameChunkBuffers.entrySet()) {
                    if (e.getValue().firstSeenMs < oldestTs) {
                        oldestTs = e.getValue().firstSeenMs;
                        oldestKey = e.getKey();
                    }
                }
                if (oldestKey == null) break;
                frameChunkBuffers.remove(oldestKey);
            }
            buf = new FrameChunkBuffer(total, nowMs);
            frameChunkBuffers.put(key, buf);
        }
        int totalPendingChars = safeData.length();
        for (FrameChunkBuffer b : frameChunkBuffers.values()) {
            for (String p : b.parts) {
                if (p != null) totalPendingChars += p.length();
            }
        }
        if (totalPendingChars > MAX_PENDING_FRAME_CHARS) {
            frameChunkBuffers.remove(key);
            return null;
        }
        if (buf.parts[idx] == null) {
            buf.receivedCount++;
        }
        buf.parts[idx] = safeData;
        if (buf.receivedCount < buf.total) {
            return null;
        }
        StringBuilder full = new StringBuilder();
        for (String part : buf.parts) {
            full.append(part == null ? "" : part);
        }
        frameChunkBuffers.remove(key);
        return full.toString();
    }

    public synchronized int getPendingChunkCount() {
        return frameChunkBuffers.size();
    }

    /** V1.5 STREAM_DELTA live coalesced token append with sequence deduplication. */
    public synchronized void applyStreamDelta(
            long requestId, String sessionId, String mode, long seq, String deltaText, long nowMs
    ) {
        if (requestId > 0L && isRequestClosed(requestId)) return;
        if (requestId > 0L && this.activeRequestId > 0L && requestId < this.activeRequestId) return;
        if (requestId != this.streamingRequestId && requestId > 0L) {
            this.streamingRequestId = requestId;
            this.streamingSessionId = sessionId == null ? "" : sessionId.trim();
            this.streamingMode = mode == null ? "" : mode.trim();
            this.lastStreamSeq = -1L;
            this.streamingBuffer.setLength(0);
        }
        if (seq >= 0L && seq <= this.lastStreamSeq) {
            return; // Deduplicate replayed/out-of-order chunk
        }
        if (seq >= 0L) this.lastStreamSeq = seq;
        if (deltaText != null && !deltaText.isEmpty()) {
            this.streamingBuffer.append(deltaText);
        }
        if (!this.busy) {
            this.busy = true;
            this.busyStartedAtMs = Math.max(1L, nowMs);
        }
        if (requestId > 0L) this.activeRequestId = requestId;
        // V5.4.2 Dot HUD-05: NEVER promote empty activeSessionId across mismatched domains!
        boolean sameDomain = (mode == null || mode.isBlank() || mode.trim().equalsIgnoreCase(this.uiMode.wire()));
        if (sessionId != null && !sessionId.isBlank()) {
            if (sameDomain) {
                promoteDefaultBucketIfNeeded(sessionId.trim());
            }
            this.busySessionId = sessionId.trim();
        }
        if (sameDomain) {
            incrementUnseenIfScrolledUp(this.uiMode);
        }
    }

    public synchronized String getStreamingText() { return streamingBuffer.toString(); }
    public synchronized long getStreamingRequestId() { return streamingRequestId; }
    public synchronized String getStreamingSessionId() { return streamingSessionId; }
    public synchronized String getStreamingMode() { return streamingMode; }
    /** H05 + V5.4.2 HUD-05: Scope streaming bubble strictly to active request's ID, domain & session! */
    public synchronized boolean isStreamingVisibleForCurrentView() {
        if (!busy) return false;
        if (this.activeRequestId > 0L && this.streamingRequestId > 0L && this.streamingRequestId != this.activeRequestId) {
            return false;
        }
        if (streamingMode != null && !streamingMode.isBlank() && !streamingMode.equalsIgnoreCase(uiMode.wire())) {
            return false;
        }
        String checkSid = (streamingSessionId != null && !streamingSessionId.isBlank()) ? streamingSessionId : busySessionId;
        if (checkSid != null && !checkSid.isBlank()
                && activeSessionId != null && !activeSessionId.isBlank()
                && !checkSid.equals(activeSessionId)) {
            return false;
        }
        return true;
    }
    public synchronized void clearStreamingState() {
        this.streamingRequestId = 0L;
        this.streamingSessionId = "";
        this.streamingMode = "";
        this.lastStreamSeq = -1L;
        this.streamingBuffer.setLength(0);
    }

    /** V1.5 HANDOFF_RESULT honest receipt handler. */
    public synchronized void applyHandoffResult(
            String handoffId, String status, String targetMode, String targetRef, String message
    ) {
        if (handoffId == null || handoffId.isBlank()) return;
        String hid = handoffId.trim();
        HandoffResultItem res = new HandoffResultItem(hid, status, targetMode, targetRef, message);
        this.handoffResults.put(hid, res);
        this.submittedHandoffDecisions.put(hid, res.status());
        if (!res.message().isEmpty()) {
            setStatusNotice(res.message(), STATUS_NOTICE_DURATION_MS);
        }
    }

    public synchronized HandoffResultItem getHandoffResult(String handoffId) {
        if (handoffId == null || handoffId.isBlank()) return null;
        return this.handoffResults.get(handoffId.trim());
    }

    public synchronized String getDraftForMode(UiMode mode) {
        if (mode == null) return "";
        if (mode == this.uiMode) return this.inputDraft == null ? "" : this.inputDraft;
        return draftByMode.getOrDefault(mode, "");
    }
    /** HUD P1-14: Honest message distinguishing disconnected state vs legacy server version. */
    public String getUnsupportedReasonLabel(int requiredMinor) {
        if (!this.connected) {
            return HudI18n.t("Not connected to server");
        }
        return HudI18n.tf("Older server (v1.%d), requires v1.%d+", this.serverProtocolMinor, requiredMinor);
    }
    public int getMaxQuestionCodepoints() { return maxQuestionCodepoints; }
    public boolean isAvailableModelsAuthoritative() { return availableModelsAuthoritative; }
    public synchronized boolean shouldUseLegacyModelFallback() {
        return this.serverProtocolMinor < 2
                && !this.availableModelsAuthoritative
                && this.availableModels.isEmpty();
    }
    public long getActiveRequestId() { return activeRequestId; }
    public String getBusySessionId() { return busySessionId; }
    public String getActiveRequestSessionId() { return busySessionId; }
    public String getActiveSessionId() { return activeSessionId; }
    public ThinkingSliderSync getThinkingSliderSync() { return thinkingSliderSync; }
    public synchronized long getSessionGeneration(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return 0L;
        return sessionGenerations.getOrDefault(sessionId.trim(), 0L);
    }

    /** H-B: Ordinary composer ASK always sends empty targetSessionId so server-side @persona routing never collides. */
    public static AskRequest buildOrdinaryAskRequest(String text, boolean readOnly) {
        return buildOrdinaryAskRequest(text, UiMode.HARNESS, readOnly);
    }

    /** V3.0: Ordinary composer ASK carrying explicit mode (CHAT enforces readOnly=true automatically). */
    public static AskRequest buildOrdinaryAskRequest(String text, UiMode mode, boolean readOnly) {
        UiMode effMode = mode == null ? UiMode.HARNESS : mode;
        boolean effReadOnly = (effMode == UiMode.CHAT) || readOnly;
        return new AskRequest("ASK", text == null ? "" : text.trim(), effMode.wire(), effReadOnly, "", "");
    }

    // ---- Pure-Java Protocol v1.3 JSON builders (unit-tested directly) ----
    public static String buildCancelRequestJson(long requestId) {
        return "{\"op\":\"CANCEL_REQUEST\",\"requestId\":" + Math.max(0L, requestId) + "}";
    }

    public static String buildAgentListJson() {
        return "{\"op\":\"AGENT_LIST\"}";
    }

    public static String buildAgentMarkReadJson() {
        return "{\"op\":\"AGENT_MARK_READ\"}";
    }

    public static String buildAgentCreateTaskJson(
            String title, String message, String triggerType, int intervalSec, String dailyHHMM, String notifyMode
    ) {
        String safeTrigger = triggerType == null || triggerType.isBlank() ? "INTERVAL" : triggerType.trim().toUpperCase(Locale.ROOT);
        String safeNotify = notifyMode == null || notifyMode.isBlank() ? "TOAST" : notifyMode.trim().toUpperCase(Locale.ROOT);
        int safeInterval = "INTERVAL".equals(safeTrigger) ? Math.max(60, intervalSec)
                : ("ONCE_DELAY".equals(safeTrigger) ? Math.max(10, intervalSec) : Math.max(0, intervalSec));
        return "{\"op\":\"AGENT_CREATE_TASK\""
                + ",\"title\":\"" + escapeJson(title == null ? "" : title.trim()) + "\""
                + ",\"message\":\"" + escapeJson(message == null ? "" : message.trim()) + "\""
                + ",\"triggerType\":\"" + escapeJson(safeTrigger) + "\""
                + ",\"intervalSec\":" + safeInterval
                + ",\"dailyHHMM\":\"" + escapeJson(dailyHHMM == null ? "" : dailyHHMM.trim()) + "\""
                + ",\"notifyMode\":\"" + escapeJson(safeNotify) + "\"}";
    }

    public static String buildAgentToggleTaskJson(String taskId, boolean enabled) {
        return "{\"op\":\"AGENT_TOGGLE_TASK\",\"taskId\":\"" + escapeJson(taskId == null ? "" : taskId.trim())
                + "\",\"enabled\":" + enabled + "}";
    }

    public static String buildAgentDeleteTaskJson(String taskId) {
        return "{\"op\":\"AGENT_DELETE_TASK\",\"taskId\":\"" + escapeJson(taskId == null ? "" : taskId.trim()) + "\"}";
    }

    public static String buildAgentDecisionJson(String inboxId, String decision) {
        return "{\"op\":\"AGENT_DECISION\",\"inboxId\":\"" + escapeJson(inboxId == null ? "" : inboxId.trim())
                + "\",\"decision\":\"" + escapeJson(decision == null ? "ACK" : decision.trim().toUpperCase(Locale.ROOT)) + "\"}";
    }

    /** V4-HUD03: Protocol v1.3 APPROVE_PLAN JSON builder. */
    public static String buildApprovePlanJson(long turnId, String sessionId, long generation) {
        return "{\"op\":\"APPROVE_PLAN\",\"turnId\":" + Math.max(0L, turnId)
                + ",\"sessionId\":\"" + escapeJson(sessionId == null ? "" : sessionId.trim()) + "\""
                + ",\"generation\":" + Math.max(0L, generation) + "}";
    }

    /** V4-HUD03: Protocol v1.3 CANCEL_PLAN JSON builder. */
    public static String buildCancelPlanJson(long turnId, String sessionId, long generation) {
        return "{\"op\":\"CANCEL_PLAN\",\"turnId\":" + Math.max(0L, turnId)
                + ",\"sessionId\":\"" + escapeJson(sessionId == null ? "" : sessionId.trim()) + "\""
                + ",\"generation\":" + Math.max(0L, generation) + "}";
    }

    // ---- Pure-Java Protocol v1.4 JSON builders (unit-tested directly) ----
    public static String buildSwitchModeJson(UiMode mode) {
        UiMode eff = mode == null ? UiMode.CHAT : mode;
        return "{\"op\":\"SWITCH_MODE\",\"mode\":\"" + eff.wire() + "\"}";
    }

    public static String buildNewChatJson(String personaId, UiMode mode) {
        UiMode eff = (mode == UiMode.HARNESS) ? UiMode.HARNESS : UiMode.CHAT;
        return "{\"op\":\"NEW_CHAT\",\"personaId\":\"" + escapeJson(personaId == null ? "" : personaId.trim())
                + "\",\"mode\":\"" + eff.wire() + "\"}";
    }

    public static String buildPinSessionJson(String sessionId, boolean pinned) {
        return "{\"op\":\"PIN_SESSION\",\"sessionId\":\"" + escapeJson(sessionId == null ? "" : sessionId.trim())
                + "\",\"pinned\":" + pinned + "}";
    }

    public static String buildRenameSessionJson(String sessionId, String title) {
        String safeTitle = safeCodepointPrefix(stripVariationSelectors(title == null ? "" : title.trim()), 40);
        return "{\"op\":\"RENAME_SESSION\",\"sessionId\":\"" + escapeJson(sessionId == null ? "" : sessionId.trim())
                + "\",\"title\":\"" + escapeJson(safeTitle) + "\"}";
    }

    public static String buildClearSessionJson(String sessionId) {
        return "{\"op\":\"CLEAR_SESSION\",\"sessionId\":\"" + escapeJson(sessionId == null ? "" : sessionId.trim()) + "\"}";
    }

    public static String buildApproveHandoffJson(String handoffId) {
        return "{\"op\":\"APPROVE_HANDOFF\",\"handoffId\":\"" + escapeJson(handoffId == null ? "" : handoffId.trim()) + "\"}";
    }

    /** V1.5: Hash-bound single-use handoff approval. */
    public static String buildApproveHandoffJson(String handoffId, String payloadSha256) {
        String sha = payloadSha256 == null ? "" : payloadSha256.trim();
        return "{\"op\":\"APPROVE_HANDOFF\",\"handoffId\":\"" + escapeJson(handoffId == null ? "" : handoffId.trim())
                + "\",\"payloadSha256\":\"" + escapeJson(sha) + "\"}";
    }

    public static String buildHelloJson(int protocolMinor, String modVersion, UiMode activeMode) {
        UiMode eff = activeMode == null ? UiMode.CHAT : activeMode;
        return "{\"op\":\"HELLO\",\"v\":1,\"protocolMinor\":" + Math.max(1, protocolMinor)
                + ",\"modVersion\":\"" + escapeJson(modVersion == null ? MOD_VERSION : modVersion)
                + "\",\"activeMode\":\"" + eff.wire() + "\"}";
    }

    public static String buildApprovePlanJson(long turnId, String sessionId, long generation, String proposalHash) {
        return "{\"op\":\"APPROVE_PLAN\",\"turnId\":" + Math.max(0L, turnId)
                + ",\"sessionId\":\"" + escapeJson(sessionId == null ? "" : sessionId.trim()) + "\""
                + ",\"generation\":" + Math.max(0L, generation)
                + ",\"proposalHash\":\"" + escapeJson(proposalHash == null ? "" : proposalHash.trim()) + "\"}";
    }

    public static String buildEscalateProposalJson(String proposalId, long turnId, String sessionId, long generation) {
        return "{\"op\":\"ESCALATE_PROPOSAL\",\"proposalId\":\"" + escapeJson(proposalId == null ? "" : proposalId.trim())
                + "\",\"turnId\":" + Math.max(0L, turnId)
                + ",\"sessionId\":\"" + escapeJson(sessionId == null ? "" : sessionId.trim()) + "\""
                + ",\"generation\":" + Math.max(0L, generation) + "}";
    }

    public static String buildUndoAuditJson(String undoToken) {
        return "{\"op\":\"UNDO_AUDIT\",\"undoToken\":\"" + escapeJson(undoToken == null ? "" : undoToken.trim()) + "\"}";
    }

    public static String buildAgentCreateTaskJsonV15(
            String title, String message, String triggerType, int intervalSec, String dailyHHMM,
            double threshold, int sustainSec, String notifyMode
    ) {
        String safeTrigger = triggerType == null || triggerType.isBlank() ? "INTERVAL" : triggerType.trim().toUpperCase(Locale.ROOT);
        String safeNotify = notifyMode == null || notifyMode.isBlank() ? "TOAST" : notifyMode.trim().toUpperCase(Locale.ROOT);
        int safeInterval = "INTERVAL".equals(safeTrigger) ? Math.max(60, intervalSec)
                : ("ONCE_DELAY".equals(safeTrigger) ? Math.max(10, intervalSec) : Math.max(0, intervalSec));
        return "{\"op\":\"AGENT_CREATE_TASK\""
                + ",\"title\":\"" + escapeJson(title == null ? "" : title.trim()) + "\""
                + ",\"message\":\"" + escapeJson(message == null ? "" : message.trim()) + "\""
                + ",\"triggerType\":\"" + escapeJson(safeTrigger) + "\""
                + ",\"intervalSec\":" + safeInterval
                + ",\"dailyHHMM\":\"" + escapeJson(dailyHHMM == null ? "" : dailyHHMM.trim()) + "\""
                + ",\"threshold\":" + (Double.isFinite(threshold) ? threshold : 18.0)
                + ",\"sustainSec\":" + Math.max(0, sustainSec)
                + ",\"notifyMode\":\"" + escapeJson(safeNotify) + "\"}";
    }

    public static String buildAgentEditTaskJsonV15(
            String taskId, String title, String message, String triggerType, int intervalSec, String dailyHHMM,
            double threshold, int sustainSec, String notifyMode
    ) {
        String safeTrigger = triggerType == null || triggerType.isBlank() ? "INTERVAL" : triggerType.trim().toUpperCase(Locale.ROOT);
        String safeNotify = notifyMode == null || notifyMode.isBlank() ? "TOAST" : notifyMode.trim().toUpperCase(Locale.ROOT);
        int safeInterval = "INTERVAL".equals(safeTrigger) ? Math.max(60, intervalSec)
                : ("ONCE_DELAY".equals(safeTrigger) ? Math.max(10, intervalSec) : Math.max(0, intervalSec));
        return "{\"op\":\"AGENT_EDIT_TASK\""
                + ",\"taskId\":\"" + escapeJson(taskId == null ? "" : taskId.trim()) + "\""
                + ",\"title\":\"" + escapeJson(title == null ? "" : title.trim()) + "\""
                + ",\"message\":\"" + escapeJson(message == null ? "" : message.trim()) + "\""
                + ",\"triggerType\":\"" + escapeJson(safeTrigger) + "\""
                + ",\"intervalSec\":" + safeInterval
                + ",\"dailyHHMM\":\"" + escapeJson(dailyHHMM == null ? "" : dailyHHMM.trim()) + "\""
                + ",\"threshold\":" + (Double.isFinite(threshold) ? threshold : 18.0)
                + ",\"sustainSec\":" + Math.max(0, sustainSec)
                + ",\"notifyMode\":\"" + escapeJson(safeNotify) + "\"}";
    }

    public static String buildAskJsonV15(AskRequest req, List<String> contextChips, LookingAtInfo lookingAt) {
        StringBuilder chips = new StringBuilder("[");
        if (contextChips != null) {
            for (int i = 0; i < contextChips.size(); i++) {
                if (i > 0) chips.append(',');
                chips.append('"').append(escapeJson(contextChips.get(i))).append('"');
            }
        }
        chips.append(']');
        LookingAtInfo la = lookingAt == null ? new LookingAtInfo(0, 64, 0, "") : lookingAt;
        return "{\"op\":\"" + escapeJson(req.op())
                + "\",\"text\":\"" + escapeJson(req.text())
                + "\",\"mode\":\"" + escapeJson(req.mode())
                + "\",\"readOnly\":" + req.readOnly()
                + ",\"overrideModelId\":\"" + escapeJson(req.overrideModelId())
                + "\",\"targetSessionId\":\"" + escapeJson(req.targetSessionId())
                + "\",\"contextChips\":" + chips
                + ",\"lookingAt\":{\"x\":" + la.x() + ",\"y\":" + la.y() + ",\"z\":" + la.z()
                + ",\"block\":\"" + escapeJson(la.block()) + "\"}}";
    }

    public static String buildCancelHandoffJson(String handoffId) {
        return "{\"op\":\"CANCEL_HANDOFF\",\"handoffId\":\"" + escapeJson(handoffId == null ? "" : handoffId.trim()) + "\"}";
    }

    public static String buildAgentEditTaskJson(
            String taskId, String title, String message, String triggerType, int intervalSec, String dailyHHMM, String notifyMode
    ) {
        String safeTrigger = triggerType == null || triggerType.isBlank() ? "INTERVAL" : triggerType.trim().toUpperCase(Locale.ROOT);
        String safeNotify = notifyMode == null || notifyMode.isBlank() ? "TOAST" : notifyMode.trim().toUpperCase(Locale.ROOT);
        int safeInterval = "INTERVAL".equals(safeTrigger) ? Math.max(60, intervalSec)
                : ("ONCE_DELAY".equals(safeTrigger) ? Math.max(10, intervalSec) : Math.max(0, intervalSec));
        return "{\"op\":\"AGENT_EDIT_TASK\""
                + ",\"taskId\":\"" + escapeJson(taskId == null ? "" : taskId.trim()) + "\""
                + ",\"title\":\"" + escapeJson(title == null ? "" : title.trim()) + "\""
                + ",\"message\":\"" + escapeJson(message == null ? "" : message.trim()) + "\""
                + ",\"triggerType\":\"" + escapeJson(safeTrigger) + "\""
                + ",\"intervalSec\":" + safeInterval
                + ",\"dailyHHMM\":\"" + escapeJson(dailyHHMM == null ? "" : dailyHHMM.trim()) + "\""
                + ",\"notifyMode\":\"" + escapeJson(safeNotify) + "\"}";
    }

    public synchronized String getHandoffDecisionState(String handoffId) {
        if (handoffId == null || handoffId.isBlank()) return "";
        return submittedHandoffDecisions.getOrDefault(handoffId.trim(), "");
    }

    public synchronized boolean markHandoffDecisionSubmitted(String handoffId, String decision) {
        if (handoffId == null || handoffId.isBlank()) return false;
        String id = handoffId.trim();
        if (submittedHandoffDecisions.containsKey(id)) return false;
        submittedHandoffDecisions.put(id, decision == null ? "APPROVED" : decision.trim().toUpperCase(Locale.ROOT));
        return true;
    }

    public synchronized void clearHandoffDecisionSubmitted(String handoffId) {
        if (handoffId != null) submittedHandoffDecisions.remove(handoffId.trim());
    }

    public synchronized void applyLocalPinSession(String sessionId, boolean pinned) {
        if (sessionId == null || sessionId.isBlank()) return;
        String sid = sessionId.trim();
        synchronized (sessions) {
            for (int i = 0; i < sessions.size(); i++) {
                SessionItem s = sessions.get(i);
                if (sid.equals(s.id())) {
                    sessions.set(i, new SessionItem(s.id(), s.title(), s.personaId(), s.turnCount(), s.updatedAt(), s.active(), s.mode(), pinned));
                    break;
                }
            }
        }
    }

    public synchronized void applyLocalRenameSession(String sessionId, String newTitle) {
        if (sessionId == null || sessionId.isBlank() || newTitle == null || newTitle.isBlank()) return;
        String sid = sessionId.trim();
        String safeTitle = safeCodepointPrefix(stripVariationSelectors(newTitle.trim()), 40);
        synchronized (sessions) {
            for (int i = 0; i < sessions.size(); i++) {
                SessionItem s = sessions.get(i);
                if (sid.equals(s.id())) {
                    sessions.set(i, new SessionItem(s.id(), safeTitle, s.personaId(), s.turnCount(), s.updatedAt(), s.active(), s.mode(), s.pinned()));
                    break;
                }
            }
        }
    }

    public synchronized void applyLocalClearSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return;
        String sid = sessionId.trim();
        List<FeedEntry> bucket = sessionFeeds.get(sid);
        if (bucket != null) bucket.clear();
        if (sid.equals(this.activeSessionId)) {
            this.scrollOffset = 0;
            this.maxScrollOffset = 0;
            this.latestAiEntryId = -1L;
            this.latestAiRevealFinished = true;
        }
        synchronized (sessions) {
            for (int i = 0; i < sessions.size(); i++) {
                SessionItem s = sessions.get(i);
                if (sid.equals(s.id())) {
                    sessions.set(i, new SessionItem(s.id(), s.title(), s.personaId(), 0, s.updatedAt(), s.active(), s.mode(), s.pinned()));
                    break;
                }
            }
        }
    }

    public synchronized List<SessionItem> getSessionsForCurrentMode() {
        String targetMode = (this.uiMode == UiMode.HARNESS) ? "HARNESS" : (this.uiMode == UiMode.AGENT ? "AGENT" : "CHAT");
        List<SessionItem> out = new ArrayList<>();
        synchronized (sessions) {
            for (SessionItem s : sessions) {
                if (s != null && targetMode.equalsIgnoreCase(s.mode())) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    public synchronized String getPlanDecisionState(long turnId) {
        if (turnId <= 0L) return "";
        return submittedPlanDecisions.getOrDefault(turnId, "");
    }

    public synchronized boolean markPlanDecisionSubmitted(long turnId, String decision) {
        if (turnId <= 0L || submittedPlanDecisions.containsKey(turnId)) return false;
        submittedPlanDecisions.put(turnId, decision == null ? "APPROVED" : decision.trim().toUpperCase(Locale.ROOT));
        return true;
    }

    public synchronized void clearPlanDecisionSubmitted(long turnId) {
        submittedPlanDecisions.remove(turnId);
    }

    /** H-G: Left-rail "+ " triggers NEW_CHAT directly for the active persona. */
    public static boolean triggerNewChat(HarnessHudState st, java.util.function.Predicate<String> sender) {
        if (st == null || sender == null) return false;
        return sender.test(st.getActivePersonaId());
    }

    public synchronized void onLocalNewChatStarted() {
        if (this.busy) {
            if (this.activeRequestId > 0L) {
                recordClosedRequestId(this.activeRequestId);
            }
            this.busy = false;
            this.busyStartedAtMs = 0L;
            this.stageText = "";
            this.stageProgress = 0.0f;
            this.stageElapsedMs = 0L;
            this.activeSteps.clear();
            this.activeRequestId = 0L;
            this.optimisticInFlight = false;
            this.optimisticSentAtMs = 0L;
            this.busySessionId = "";
            this.activeRequestPrefVersion = -1L;
            clearStreamingState();
            clearPendingOptimistic();
            setStatusNotice(HudI18n.t("Started new chat; previous request cancelled"), STATUS_NOTICE_DURATION_MS);
        }
    }

    public synchronized void onLocalCancelRequested() {
        if (this.busy) {
            setStatusNotice(HudI18n.t("Stop request sent"), 2_500L);
        }
    }

    public synchronized void onLocalDeleteSessionSent(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return;
        String sid = sessionId.trim();
        if (this.busy && sid.equals(this.busySessionId)) {
            if (this.activeRequestId > 0L) {
                recordClosedRequestId(this.activeRequestId);
            }
            this.busy = false;
            this.busyStartedAtMs = 0L;
            this.stageText = "";
            this.stageProgress = 0.0f;
            this.stageElapsedMs = 0L;
            this.activeSteps.clear();
            this.activeRequestId = 0L;
            this.optimisticInFlight = false;
            this.optimisticSentAtMs = 0L;
            this.busySessionId = "";
            this.activeRequestPrefVersion = -1L;
            clearPendingOptimistic();
            setStatusNotice(HudI18n.t("Session deleted; active request cancelled"), STATUS_NOTICE_DURATION_MS);
        }
    }

    public static AskRequest buildAskRequestForRetry(FeedEntry errorCard, String overrideModelId, String fallbackSessionId) {
        String q = errorCard == null ? "" : errorCard.retryQuestion();
        boolean ro = errorCard != null && errorCard.readOnly();
        String sid = (errorCard != null && !errorCard.sessionId().isBlank())
                ? errorCard.sessionId()
                : (fallbackSessionId == null ? "" : fallbackSessionId);
        return new AskRequest("ASK", q, ro, overrideModelId, sid);
    }

    /** V4-HUD02 / Carbon P2-04: Mode-aware retry readOnly calculation (never sticks CHAT readOnly onto HARNESS). */
    public static boolean resolveRetryReadOnly(UiMode currentMode, boolean currentApprovalMode, boolean cardReadOnly) {
        UiMode effMode = currentMode == null ? UiMode.HARNESS : currentMode;
        if (effMode == UiMode.CHAT || effMode == UiMode.AGENT) {
            return true;
        }
        return !currentApprovalMode;
    }

    /** V4-HUD02 / Carbon P2-04: Mode-aware ERROR_CARD retry request builder. */
    public static AskRequest buildAskRequestForRetry(
            FeedEntry errorCard, String overrideModelId, String fallbackSessionId,
            UiMode currentUiMode, boolean currentApprovalMode
    ) {
        UiMode effMode = currentUiMode == null ? UiMode.HARNESS : currentUiMode;
        String q = errorCard == null ? "" : errorCard.retryQuestion();
        boolean ro = resolveRetryReadOnly(effMode, currentApprovalMode, errorCard != null && errorCard.readOnly());
        String sid = (errorCard != null && !errorCard.sessionId().isBlank())
                ? errorCard.sessionId()
                : (fallbackSessionId == null ? "" : fallbackSessionId);
        return new AskRequest("ASK", q, effMode.wire(), ro, overrideModelId, sid);
    }

    // ---- Protocol state updates ----
    public synchronized void applyHelloAck(
            String personaId, String personaBadge, String model, String role, List<PersonaItem> items
    ) {
        applyHelloAckRich(1, MAX_QUESTION_CODEPOINTS, 0L,
                personaId, personaBadge, model, role,
                this.selectedModel, this.selectedThinking, this.maxThinking,
                this.userMaxThinking, this.activeSupportedThinking, null,
                items, null, null, null, null, false, null);
    }

    public synchronized void applyHelloAckRich(
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            List<AvailableModelItem> modelItems,
            OverviewData ov
    ) {
        applyHelloAckRich(2, MAX_QUESTION_CODEPOINTS, 0L,
                personaId, personaBadge, modelBadgeStr, role,
                selModel, selThinking, maxThink, maxThink, this.activeSupportedThinking, null,
                builtinItems, customItems, sessionItems, null,
                modelItems, modelItems != null && !modelItems.isEmpty(), ov);
    }

    public synchronized void applyHelloAckRich(
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            String userMaxThink,
            List<String> supportedThink,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            List<AvailableModelItem> modelItems,
            OverviewData ov
    ) {
        applyHelloAckRich(2, MAX_QUESTION_CODEPOINTS, 0L,
                personaId, personaBadge, modelBadgeStr, role,
                selModel, selThinking, maxThink, userMaxThink, supportedThink, null,
                builtinItems, customItems, sessionItems, null,
                modelItems, modelItems != null && !modelItems.isEmpty(), ov);
    }

    public synchronized void applyHelloAckRich(
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            String userMaxThink,
            List<String> supportedThink,
            Boolean autoFallbackFlag,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            List<AvailableModelItem> modelItems,
            OverviewData ov
    ) {
        applyHelloAckRich(2, MAX_QUESTION_CODEPOINTS, 0L,
                personaId, personaBadge, modelBadgeStr, role,
                selModel, selThinking, maxThink, userMaxThink, supportedThink, autoFallbackFlag,
                builtinItems, customItems, sessionItems, null,
                modelItems, modelItems != null && !modelItems.isEmpty(), ov);
    }

    public synchronized void applyHelloAckRich(
            int protocolMinor,
            int maxQuestionLength,
            long serverActiveRequestId,
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            String userMaxThink,
            List<String> supportedThink,
            Boolean autoFallbackFlag,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            List<SessionMessageItem> activeSessionMessages,
            List<AvailableModelItem> modelItems,
            boolean modelsAuthoritative,
            OverviewData ov
    ) {
        applyHelloAckRich(protocolMinor, maxQuestionLength, serverActiveRequestId, "", false, 0L,
                personaId, personaBadge, modelBadgeStr, role,
                selModel, selThinking, maxThink, userMaxThink, supportedThink, autoFallbackFlag,
                builtinItems, customItems, sessionItems, activeSessionMessages,
                modelItems, modelsAuthoritative, ov);
    }

    public synchronized void applyHelloAckRich(
            int protocolMinor,
            int maxQuestionLength,
            long serverActiveRequestId,
            String serverActiveRequestSessionId,
            boolean hasActiveRequestSessionId,
            long activeSessionGeneration,
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            String userMaxThink,
            List<String> supportedThink,
            Boolean autoFallbackFlag,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            List<SessionMessageItem> activeSessionMessages,
            List<AvailableModelItem> modelItems,
            boolean modelsAuthoritative,
            OverviewData ov
    ) {
        applyHelloAckRich(protocolMinor, maxQuestionLength, serverActiveRequestId,
                serverActiveRequestSessionId, hasActiveRequestSessionId,
                activeSessionGeneration, activeSessionGeneration > 0L,
                personaId, personaBadge, modelBadgeStr, role,
                selModel, selThinking, maxThink, userMaxThink, supportedThink, autoFallbackFlag,
                builtinItems, customItems, sessionItems, sessionItems != null,
                activeSessionMessages, modelItems, modelsAuthoritative,
                ov, ov != null && ov.activeSessionId() != null && !ov.activeSessionId().isBlank());
    }

    public synchronized void applyHelloAckRich(
            int protocolMinor,
            int maxQuestionLength,
            long serverActiveRequestId,
            String serverActiveRequestSessionId,
            boolean hasActiveRequestSessionId,
            long activeSessionGeneration,
            boolean hasActiveSessionGeneration,
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            String userMaxThink,
            List<String> supportedThink,
            Boolean autoFallbackFlag,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            boolean hasSessionsField,
            List<SessionMessageItem> activeSessionMessages,
            List<AvailableModelItem> modelItems,
            boolean modelsAuthoritative,
            OverviewData ov,
            boolean hasActiveSessionIdField
    ) {
        applyHelloAckRich(
                protocolMinor, maxQuestionLength,
                serverActiveRequestId, serverActiveRequestSessionId, hasActiveRequestSessionId,
                activeSessionGeneration, hasActiveSessionGeneration,
                personaId, personaBadge, modelBadgeStr, role,
                selModel, selThinking, maxThink, userMaxThink,
                supportedThink, autoFallbackFlag,
                builtinItems, customItems, sessionItems, hasSessionsField,
                activeSessionMessages, modelItems, modelsAuthoritative,
                ov, hasActiveSessionIdField,
                0L, "", true, false, true, "", false, System.currentTimeMillis()
        );
    }

    /** V4.0 Protocol v1.4 authoritative HELLO_ACK handler with role-gating, clock skew, mode sync & notice. */
    public synchronized void applyHelloAckRich(
            int protocolMinor,
            int maxQuestionLength,
            long serverActiveRequestId,
            String serverActiveRequestSessionId,
            boolean hasActiveRequestSessionId,
            long activeSessionGeneration,
            boolean hasActiveSessionGeneration,
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            String userMaxThink,
            List<String> supportedThink,
            Boolean autoFallbackFlag,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            boolean hasSessionsField,
            List<SessionMessageItem> activeSessionMessages,
            List<AvailableModelItem> modelItems,
            boolean modelsAuthoritative,
            OverviewData ov,
            boolean hasActiveSessionIdField,
            long serverNowMs,
            String serverActiveMode,
            boolean canUseHarnessFlag,
            boolean harnessRestrictedFlag,
            boolean canAdjustThinkingFlag,
            String notice,
            boolean noticeError,
            long localNowMs
    ) {
        this.connected = true;
        this.serverProtocolMinor = Math.max(1, protocolMinor);
        if (serverNowMs > 0L) {
            updateServerClockOffset(serverNowMs, localNowMs);
        }
        // V4.0 role-based capability gating (only override defaults for v1.4 or explicit restriction)
        if (this.serverProtocolMinor >= 4 || !canUseHarnessFlag || harnessRestrictedFlag || !canAdjustThinkingFlag) {
            this.canUseHarness = canUseHarnessFlag;
            this.harnessRestricted = harnessRestrictedFlag;
            this.canAdjustThinking = canAdjustThinkingFlag;
            if (!this.canUseHarness && this.uiMode == UiMode.HARNESS) {
                transitionUiModeInternal(UiMode.CHAT, false);
            }
        }
        if (serverActiveMode != null && !serverActiveMode.isBlank()) {
            UiMode srvMode = UiMode.fromWire(serverActiveMode);
            if (srvMode == UiMode.HARNESS && !this.canUseHarness) {
                srvMode = UiMode.CHAT;
            }
            if (srvMode == UiMode.EPHEMERAL && !this.ephemeralEnabled) {
                srvMode = UiMode.CHAT;
            }
            if (srvMode != this.uiMode) {
                // V5.7.0 AI-P1-06: Route server-driven mode switch through draft-bucket isolation (wiping EPHEMERAL draft on revocation!)
                transitionUiModeInternal(srvMode, !this.ephemeralEnabled);
            }
        }
        this.serverNotice = notice == null ? "" : stripVariationSelectors(notice.trim());
        this.serverNoticeError = noticeError;
        if (!this.serverNotice.isEmpty()) {
            setStatusNoticeAt(this.serverNotice, localNowMs, STATUS_NOTICE_DURATION_MS);
        }
        int clampedMaxQ = maxQuestionLength > 0
                ? Math.max(MIN_QUESTION_CODEPOINTS, Math.min(MAX_ALLOWED_QUESTION_CODEPOINTS, maxQuestionLength))
                : MAX_QUESTION_CODEPOINTS;
        this.maxQuestionCodepoints = clampedMaxQ;
        if (this.serverProtocolMinor < 5) {
            this.maxHarnessQuestionCodepoints = clampedMaxQ;
        }
        int effMaxQ = getEffectiveMaxQuestionCodepoints();
        if (codePointLength(this.inputDraft) > effMaxQ) {
            this.inputDraft = safeCodepointPrefix(this.inputDraft, effMaxQ);
            this.cursorPos = Math.min(this.cursorPos, this.inputDraft.length());
            this.inputViewStart = Math.min(this.inputViewStart, this.cursorPos);
        }

        if (personaId != null && !personaId.isBlank()) this.activePersonaId = personaId;
        if (personaBadge != null && !personaBadge.isBlank()) this.activePersonaBadge = personaBadge;
        if (role != null && !role.isBlank()) this.roleBadge = role;
        if (autoFallbackFlag != null) this.autoFallback = autoFallbackFlag;
        if (userMaxThink != null && !userMaxThink.isBlank()) {
            this.userMaxThinking = stopIndexToThinking(thinkingToStopIndex(userMaxThink));
        }

        // V5.7.4 P1: Smooth reconciliation for instant optimistic model/thinking switching.
        // If the user just clicked a model or thinking effort (<1.5s ago), ignore an out-of-order
        // stale HELLO_ACK carrying the old preference so the pill never flickers back!
        String cleanSelModel = (selModel != null && !selModel.isBlank()) ? selModel.trim() : "";
        String cleanSelThink = (selThinking != null && !selThinking.isBlank()) ? selThinking.trim() : "";
        boolean keepOptimistic = false;
        if (this.optimisticModelPrefPending) {
            boolean modelMatches = cleanSelModel.isEmpty() || cleanSelModel.equalsIgnoreCase(this.selectedModel);
            boolean thinkMatches = cleanSelThink.isEmpty()
                    || stopIndexToThinking(thinkingToStopIndex(cleanSelThink)).equalsIgnoreCase(this.selectedThinking);
            boolean isStaleEchoOfOldPref = (cleanSelModel.isEmpty() || cleanSelModel.equalsIgnoreCase(this.preOptimisticModel))
                    && (cleanSelThink.isEmpty() || stopIndexToThinking(thinkingToStopIndex(cleanSelThink)).equalsIgnoreCase(this.preOptimisticThinking));
            long elapsedOpt = Math.max(0L, localNowMs - this.optimisticModelPrefAtMs);
            if (noticeError) {
                this.optimisticModelPrefPending = false;
                this.optimisticModelPrefAtMs = 0L;
            } else if (modelMatches && thinkMatches) {
                this.optimisticModelPrefPending = false;
                this.optimisticModelPrefAtMs = 0L;
                this.preOptimisticModel = this.selectedModel;
                this.preOptimisticThinking = this.selectedThinking;
            } else if (isStaleEchoOfOldPref && elapsedOpt < OPTIMISTIC_MODEL_PREF_GUARD_MS) {
                keepOptimistic = true;
            } else {
                this.optimisticModelPrefPending = false;
                this.optimisticModelPrefAtMs = 0L;
            }
        }

        boolean helloPrefChanged = false;
        if (!keepOptimistic) {
            if (modelBadgeStr != null && !modelBadgeStr.isBlank()) this.modelBadge = modelBadgeStr;
            if (!cleanSelModel.isEmpty()) {
                if (!cleanSelModel.equals(this.selectedModel)) {
                    helloPrefChanged = true;
                }
                this.selectedModel = cleanSelModel;
                this.preOptimisticModel = cleanSelModel;
            }
            if (supportedThink != null) {
                List<String> normSup = new ArrayList<>();
                for (String s : supportedThink) {
                    if (s != null && !s.isBlank()) {
                        String n = stopIndexToThinking(thinkingToStopIndex(s));
                        if (!normSup.contains(n)) normSup.add(n);
                    }
                }
                this.activeSupportedThinking = List.copyOf(normSup);
            }
            if (maxThink != null && !maxThink.isBlank()) this.maxThinking = stopIndexToThinking(thinkingToStopIndex(maxThink));
            if (!cleanSelThink.isEmpty()) {
                String nextThink = clampThinkingToMax(cleanSelThink);
                if (!nextThink.equals(this.selectedThinking)) {
                    helloPrefChanged = true;
                }
                this.selectedThinking = nextThink;
                this.preOptimisticThinking = nextThink;
            }
        }
        if (helloPrefChanged) {
            this.modelPrefVersion++;
        }
        this.personas.clear();
        if (builtinItems != null) this.personas.addAll(builtinItems);
        if (customItems != null) {
            this.customPersonas.clear();
            this.customPersonas.addAll(customItems);
        }

        String prevSessionId = this.activeSessionId == null ? "" : this.activeSessionId;
        String newSessionId = "";
        if (ov != null && ov.activeSessionId() != null && !ov.activeSessionId().isBlank()) {
            newSessionId = ov.activeSessionId().trim();
        }
        if (hasSessionsField || sessionItems != null) {
            if (this.sessionsComplete) {
                this.sessions.clear();
                if (sessionItems != null) {
                    this.sessions.addAll(sessionItems);
                }
            } else if (sessionItems != null && !sessionItems.isEmpty()) {
                // V1.5 partial/scoped list: upsert returned sessions WITHOUT deleting existing local sessions!
                Map<String, SessionItem> merged = new LinkedHashMap<>();
                synchronized (this.sessions) {
                    for (SessionItem prev : this.sessions) {
                        if (prev != null && prev.id() != null && !prev.id().isBlank()) {
                            merged.put(prev.id().trim(), prev);
                        }
                    }
                }
                for (SessionItem inc : sessionItems) {
                    if (inc != null && inc.id() != null && !inc.id().isBlank()) {
                        merged.put(inc.id().trim(), inc);
                    }
                }
                this.sessions.clear();
                this.sessions.addAll(merged.values());
            }
            if (newSessionId.isBlank() && !hasActiveSessionIdField && sessionItems != null) {
                for (SessionItem s : sessionItems) {
                    if (s.active() && s.id() != null && !s.id().isBlank()) {
                        newSessionId = s.id().trim();
                        break;
                    }
                }
            }
        }

        boolean busySessionDeleted = false;
        boolean authoritativeCompleteList = this.sessionsComplete;
        boolean sessionsAuthoritativelyEmpty = authoritativeCompleteList && hasSessionsField && (sessionItems == null || sessionItems.isEmpty());
        if (hasSessionsField || (sessionItems != null && !sessionItems.isEmpty())) {
            if (authoritativeCompleteList) {
                Set<String> validIds = new LinkedHashSet<>();
                if (sessionItems != null) {
                    for (SessionItem s : sessionItems) {
                        if (s.id() != null && !s.id().isBlank()) {
                            validIds.add(s.id().trim());
                        }
                    }
                }
                if (!newSessionId.isBlank()) {
                    validIds.add(newSessionId);
                }
                if (!this.busySessionId.isBlank() && !validIds.contains(this.busySessionId)) {
                    busySessionDeleted = true;
                }
                // V5.4.4 Dot P1-07: Only prune cached feeds belonging to the active domain (preserve other domains' rich cards!)
                String curModeWire = this.uiMode.wire();
                sessionFeeds.entrySet().removeIf(en -> {
                    String k = en.getKey();
                    if (DEFAULT_SESSION_BUCKET.equals(k) || validIds.contains(k)) return false;
                    List<FeedEntry> entries = en.getValue();
                    if (entries == null || entries.isEmpty()) return true;
                    String entryMode = entries.get(entries.size() - 1).mode();
                    return entryMode == null || entryMode.isBlank() || entryMode.equalsIgnoreCase(curModeWire);
                });
                sessionGenerations.keySet().removeIf(k -> !validIds.contains(k) && !sessionFeeds.containsKey(k));
                if (!this.pendingOptimisticSessionKey.isBlank()
                        && !DEFAULT_SESSION_BUCKET.equals(this.pendingOptimisticSessionKey)
                        && !validIds.contains(this.pendingOptimisticSessionKey)) {
                    clearPendingOptimistic();
                }
            }
        }

        // R3-H3: Authoritative empty activeSessionId clears active view and _default bucket when last session is deleted.
        boolean authoritativeClearedActive = hasActiveSessionIdField && newSessionId.isBlank();
        if (authoritativeClearedActive) {
            boolean hadActiveSession = !prevSessionId.isBlank();
            this.activeSessionId = "";
            if (hadActiveSession || busySessionDeleted || !this.optimisticInFlight
                    || (sessionsAuthoritativelyEmpty && !prevSessionId.isBlank())) {
                sessionFeeds.remove(DEFAULT_SESSION_BUCKET);
                clearPendingOptimistic();
            }
            if (hadActiveSession || busySessionDeleted) {
                this.scrollOffset = 0;
                this.maxScrollOffset = 0;
                this.latestAiEntryId = -1L;
                this.latestAiRevealStartMs = 0L;
                this.latestAiRevealFinished = true;
            }
        }

        boolean promotedFromDefault = false;
        boolean generationBumped = false;
        boolean sessionChanged = (authoritativeClearedActive && !prevSessionId.isBlank())
                || (!newSessionId.isBlank() && !newSessionId.equals(prevSessionId));
        String reqSidForRoute = serverActiveRequestSessionId == null ? "" : serverActiveRequestSessionId.trim();
        FeedEntry relocatedPending = null;
        String relocatedPendingTarget = "";

        if (!newSessionId.isBlank()) {
            // H-A: Promote "_default" bucket into the newly assigned real session ID before hydration.
            if (prevSessionId.isBlank()) {
                promotedFromDefault = promoteDefaultBucketIfNeeded(newSessionId);
                if (promotedFromDefault && this.optimisticInFlight && this.busySessionId.isBlank()) {
                    this.busySessionId = newSessionId;
                }
            } else {
                this.activeSessionId = newSessionId;
            }

            // R3-H2: Record generation even when 0 (if field is explicitly present) so 0 -> 1 clears on first /ai clear.
            if (hasActiveSessionGeneration && activeSessionGeneration >= 0L) {
                Long prevGen = sessionGenerations.get(newSessionId);
                if (prevGen != null && activeSessionGeneration > prevGen) {
                    generationBumped = true;
                    List<FeedEntry> toClear = sessionFeeds.get(newSessionId);
                    if (toClear != null) {
                        toClear.clear();
                    }
                    if (newSessionId.equals(this.pendingOptimisticSessionKey)) {
                        clearPendingOptimistic();
                    }
                    this.scrollOffset = 0;
                    this.maxScrollOffset = 0;
                    this.latestAiEntryId = -1L;
                    this.latestAiRevealStartMs = 0L;
                    this.latestAiRevealFinished = true;
                }
                if (prevGen == null || activeSessionGeneration > prevGen) {
                    sessionGenerations.put(newSessionId, activeSessionGeneration);
                }
            }

            // R3-H5: Detach pending ordinary ASK optimistic bubble before hydrating target session B.
            if (this.pendingOptimisticEntryId > 0L
                    && !this.pendingOptimisticSessionKey.isBlank()
                    && !DEFAULT_SESSION_BUCKET.equals(this.pendingOptimisticSessionKey)) {
                String candidateTarget = "";
                if (serverActiveRequestId > 0L && !isRequestClosed(serverActiveRequestId) && !reqSidForRoute.isBlank()) {
                    candidateTarget = reqSidForRoute;
                } else if (this.optimisticInFlight && !newSessionId.equals(this.pendingOptimisticSessionKey)) {
                    candidateTarget = newSessionId;
                }
                if (!candidateTarget.isBlank() && !candidateTarget.equals(this.pendingOptimisticSessionKey)) {
                    relocatedPending = detachPendingOptimisticEntry();
                    relocatedPendingTarget = candidateTarget;
                    if (this.optimisticInFlight) {
                        this.busySessionId = candidateTarget;
                    }
                }
            }

            if (sessionChanged && !generationBumped) {
                this.scrollOffset = 0;
                this.maxScrollOffset = 0;
                this.latestAiEntryId = -1L;
                this.latestAiRevealStartMs = 0L;
                this.latestAiRevealFinished = true;
            }

            // V5.7.0 AI2-P1-03: Authoritatively replace cached ephemeral turns on EVERY ephemeral HELLO_ACK
            // so both full expiry (empty list) and partial expiry (expired turn dropped) reconcile immediately!
            boolean isAuthoritativeEphemeralSync = "ephemeral".equals(newSessionId);
            if (activeSessionMessages != null && (isAuthoritativeEphemeralSync || !activeSessionMessages.isEmpty() || generationBumped)) {
                List<FeedEntry> bucket = sessionFeeds.computeIfAbsent(newSessionId, k -> new ArrayList<>());
                if (isAuthoritativeEphemeralSync) {
                    replaceBucketWithAuthoritative(bucket, activeSessionMessages, newSessionId);
                } else {
                    reconcileBucketWithAuthoritative(bucket, activeSessionMessages, newSessionId, promotedFromDefault && !generationBumped);
                }
            }

            if (relocatedPending != null && !relocatedPendingTarget.isBlank()) {
                reattachPendingOptimisticEntry(relocatedPending, relocatedPendingTarget);
            }

            // H-H: Append pending persona welcome greeting ONLY after HELLO_ACK confirms the target session.
            if (!this.pendingSwitchPersonaId.isBlank()
                    && this.activePersonaId.equalsIgnoreCase(this.pendingSwitchPersonaId)) {
                String greet = this.pendingSwitchPersonaGreeting;
                String gPid = this.pendingSwitchPersonaId;
                String gBadge = this.pendingSwitchPersonaBadge;
                this.pendingSwitchPersonaId = "";
                this.pendingSwitchPersonaBadge = "";
                this.pendingSwitchPersonaGreeting = "";
                if (!greet.isBlank()) {
                    List<FeedEntry> bucket = sessionFeeds.get(newSessionId);
                    if (bucket == null || bucket.isEmpty()) {
                        addFeedEntryToSession(newSessionId, new FeedEntry(
                                ENTRY_SEQ.getAndIncrement(), false, false,
                                gPid, gBadge, greet,
                                "", List.of(), List.of(), 0L, -1.0,
                                "", "", "", "", List.of(), newSessionId, false
                        ));
                    }
                }
            }
        }

        // H01 + H-D: Sync activeRequestId & independent activeRequestSessionId without overwriting busySessionId with view ID.
        if (serverActiveRequestId > 0L) {
            if (!isRequestClosed(serverActiveRequestId)) {
                if (this.activeRequestPrefVersion < 0L) {
                    this.activeRequestPrefVersion = this.modelPrefVersion;
                }
                this.activeRequestId = serverActiveRequestId;
                this.optimisticInFlight = false;
                this.busy = true;
                if (this.busyStartedAtMs <= 0L) {
                    this.busyStartedAtMs = System.currentTimeMillis();
                }
                String reqSid = reqSidForRoute;
                if (!reqSid.isBlank()) {
                    this.busySessionId = reqSid;
                } else if (!hasActiveRequestSessionId && this.busySessionId.isBlank() && !newSessionId.isBlank()) {
                    this.busySessionId = newSessionId;
                }
            }
        } else {
            boolean keepOptimisticForActiveSession = this.optimisticInFlight
                    && !authoritativeClearedActive
                    && (this.busySessionId.isBlank()
                    || this.busySessionId.equals(newSessionId)
                    || (!sessionChanged && !busySessionDeleted));
            if (busySessionDeleted || (sessionChanged && !keepOptimisticForActiveSession)) {
                if (this.activeRequestId > 0L) {
                    recordClosedRequestId(this.activeRequestId);
                }
                this.busy = false;
                this.busyStartedAtMs = 0L;
                this.stageText = "";
                this.stageProgress = 0.0f;
                this.stageElapsedMs = 0L;
                this.activeSteps.clear();
                this.activeRequestId = 0L;
                this.optimisticInFlight = false;
                this.optimisticSentAtMs = 0L;
                this.busySessionId = "";
                this.activeRequestPrefVersion = -1L;
                clearPendingOptimistic();
            }
        }

        // P2-08: distinguish authoritative empty availableModels [] from omitted legacy v1.1 field
        if (modelsAuthoritative) {
            this.availableModelsAuthoritative = true;
            this.availableModels.clear();
            if (modelItems != null) {
                this.availableModels.addAll(modelItems);
            }
        } else if (modelItems != null && !modelItems.isEmpty()) {
            this.availableModels.clear();
            this.availableModels.addAll(modelItems);
        }

        if (ov != null) {
            this.overview = ov;
            if (ov.customPersonaCap() > 0) this.customPersonaCap = ov.customPersonaCap();
            // HUD P2-23: Authoritative zero-reset for telemetry so cleared/fresh sessions never show stale numbers
            this.lastTokPerSec = (Double.isFinite(ov.lastTokPerSec()) && ov.lastTokPerSec() > 0.0)
                    ? ov.lastTokPerSec() : -1.0;
            this.contextUsedTokens = Math.max(0, ov.contextUsedTokens());
            if (ov.contextMaxTokens() > 0) this.contextMaxTokens = ov.contextMaxTokens();
            this.effectiveContextMaxTokens = ov.effectiveContextMaxTokens() > 0
                    ? ov.effectiveContextMaxTokens() : this.contextMaxTokens;
            this.contextEstimated = ov.contextEstimated();
            this.agentUnreadCount = Math.max(0, ov.agentUnreadCount());
            this.agentTaskCount = Math.max(0, ov.agentTaskCount());
        }
        if (this.sessions != null) {
            synchronized (this.sessions) {
                this.modeSessions.put(this.uiMode, new ArrayList<>(this.sessions));
                for (SessionItem s : this.sessions) {
                    if (s != null && s.id() != null && !s.id().isBlank()) {
                        this.sessionModeMap.put(s.id().trim(), UiMode.fromWire(s.mode()));
                    }
                }
            }
        }
        if (this.activeSessionId != null && !this.activeSessionId.isBlank()) {
            this.modeActiveSessionIds.put(this.uiMode, this.activeSessionId);
        }
        this.mentionSelectedIdx = 0;
    }

    public boolean isThinkingAdjustable() {
        return this.canAdjustThinking && this.activeSupportedThinking != null && this.activeSupportedThinking.size() > 1;
    }

    public List<String> getActiveSupportedThinking() {
        return this.activeSupportedThinking;
    }

    public String getUserMaxThinking() {
        return this.userMaxThinking;
    }

    public boolean isThinkingLevelAllowedForUser(String level) {
        return thinkingToStopIndex(level) <= thinkingToStopIndex(this.userMaxThinking);
    }

    public boolean canCreateCustomBot() {
        return getCustomPersonas().size() < Math.max(1, this.customPersonaCap);
    }

    public int getCustomPersonaCap() {
        return Math.max(1, this.customPersonaCap);
    }

    public synchronized String clampThinkingToMax(String requested) {
        if (!isThinkingAdjustable()) {
            return this.activeSupportedThinking.isEmpty() ? "low" : this.activeSupportedThinking.get(0);
        }
        int maxIdx = Math.min(thinkingToStopIndex(this.maxThinking), thinkingToStopIndex(this.userMaxThinking));
        int reqIdx = thinkingToStopIndex(requested);
        int targetIdx = Math.min(reqIdx, maxIdx);
        String best = this.activeSupportedThinking.get(0);
        for (String sup : this.activeSupportedThinking) {
            int sIdx = thinkingToStopIndex(sup);
            if (sIdx <= targetIdx) best = sup;
        }
        return best;
    }

    public synchronized boolean selectThinkingStop(int stopIdx) {
        if (!isThinkingAdjustable()) return false;
        String requested = stopIndexToThinking(stopIdx);
        String next = clampThinkingToMax(requested);
        boolean changed = !next.equals(this.selectedThinking);
        if (changed) {
            if (!this.optimisticModelPrefPending) {
                this.preOptimisticModel = this.selectedModel;
                this.preOptimisticThinking = this.selectedThinking;
            }
            this.optimisticModelPrefPending = true;
            this.optimisticModelPrefAtMs = System.currentTimeMillis();
            this.selectedThinking = next;
            this.modelPrefVersion++;
        }
        rebuildLocalModelBadge();
        return changed || next.equals(requested);
    }

    public synchronized boolean selectSupportedStopByIndex(int supportedListIdx) {
        if (!isThinkingAdjustable()) return false;
        int clampedListIdx = Math.max(0, Math.min(this.activeSupportedThinking.size() - 1, supportedListIdx));
        String level = this.activeSupportedThinking.get(clampedListIdx);
        String next = clampThinkingToMax(level);
        boolean changed = !next.equals(this.selectedThinking);
        if (changed) {
            if (!this.optimisticModelPrefPending) {
                this.preOptimisticModel = this.selectedModel;
                this.preOptimisticThinking = this.selectedThinking;
            }
            this.optimisticModelPrefPending = true;
            this.optimisticModelPrefAtMs = System.currentTimeMillis();
            this.selectedThinking = next;
            this.modelPrefVersion++;
        }
        rebuildLocalModelBadge();
        return changed;
    }

    public synchronized void selectModelLocally(String modelId) {
        if (modelId == null || modelId.isBlank()) return;
        String clean = modelId.trim();
        if (!this.optimisticModelPrefPending) {
            this.preOptimisticModel = this.selectedModel;
            this.preOptimisticThinking = this.selectedThinking;
        }
        this.optimisticModelPrefPending = true;
        this.optimisticModelPrefAtMs = System.currentTimeMillis();
        this.selectedModel = clean;
        this.modelPrefVersion++;
        syncSelectedModelMetadata(clean);
        rebuildLocalModelBadge();
    }

    private void syncSelectedModelMetadata(String modelId) {
        if (modelId == null || modelId.isBlank()) return;
        synchronized (availableModels) {
            for (AvailableModelItem m : availableModels) {
                if (m.id().equalsIgnoreCase(modelId)) {
                    this.activeSupportedThinking = m.supportedThinking() == null
                            ? List.of() : List.copyOf(m.supportedThinking());
                    if (m.maxThinking() != null && !m.maxThinking().isBlank()) {
                        this.maxThinking = stopIndexToThinking(thinkingToStopIndex(m.maxThinking()));
                    }
                    if (m.contextWindow() > 0) {
                        this.contextMaxTokens = m.contextWindow();
                        this.effectiveContextMaxTokens = Math.min(this.effectiveContextMaxTokens, m.contextWindow());
                        if (this.effectiveContextMaxTokens <= 0) this.effectiveContextMaxTokens = m.contextWindow();
                    }
                    this.selectedThinking = clampThinkingToMax(this.selectedThinking);
                    break;
                }
            }
        }
    }

    public synchronized void resetModelThinkingLocally() {
        this.selectedModel = "auto";
        this.modelPrefVersion++;
        synchronized (availableModels) {
            for (AvailableModelItem m : availableModels) {
                if ("auto".equalsIgnoreCase(m.id())) {
                    this.activeSupportedThinking = m.supportedThinking() == null
                            ? List.of("low", "medium", "high") : List.copyOf(m.supportedThinking());
                    if (m.maxThinking() != null && !m.maxThinking().isBlank()) {
                        this.maxThinking = stopIndexToThinking(thinkingToStopIndex(m.maxThinking()));
                    }
                    if (m.contextWindow() > 0) this.contextMaxTokens = m.contextWindow();
                    break;
                }
            }
        }
        this.selectedThinking = clampThinkingToMax("low");
        rebuildLocalModelBadge();
    }

    private void rebuildLocalModelBadge() {
        String mLabel = getSelectedModelDisplayLabel();
        this.modelBadge = isThinkingAdjustable()
                ? (mLabel + " · " + HudI18n.thinkingLabel(this.selectedThinking))
                : (mLabel + " · " + HudI18n.t("Fixed"));
    }

    public static String formatTokPerSec(double tps) {
        if (!Double.isFinite(tps) || tps <= 0.0) return "— tok/s";
        return String.format(Locale.US, "%.1f tok/s", tps);
    }

    public static String formatCardSpeed(double tps) {
        if (!Double.isFinite(tps) || tps <= 0.0) return "";
        return String.format(Locale.US, "%.0f tok/s", tps);
    }

    public double getLastTokPerSec() { return lastTokPerSec; }
    public int getContextUsedTokens() { return contextUsedTokens; }
    public int getContextMaxTokens() { return contextMaxTokens; }
    public int getEffectiveContextMaxTokens() {
        return effectiveContextMaxTokens > 0 ? effectiveContextMaxTokens : contextMaxTokens;
    }
    public boolean isContextEstimated() { return contextEstimated; }

    public float getContextUsageRatio() {
        int max = getEffectiveContextMaxTokens();
        if (max <= 0 || contextUsedTokens <= 0) return 0.0f;
        return Math.max(0.0f, Math.min(1.0f, contextUsedTokens / (float) max));
    }

    public String formatContextPercent() {
        int max = getEffectiveContextMaxTokens();
        if (max <= 0 || contextUsedTokens <= 0) return "—";
        int pct = Math.max(1, Math.min(100, (int) Math.round((contextUsedTokens * 100.0) / max)));
        return (contextEstimated ? "~" : "") + pct + "%";
    }

    public String getSelectedModelDisplayLabel() {
        String sel = this.selectedModel;
        synchronized (availableModels) {
            for (AvailableModelItem m : availableModels) {
                if (m.id().equalsIgnoreCase(sel) && m.label() != null && !m.label().isBlank()) {
                    return m.label();
                }
            }
        }
        if (sel == null || sel.isBlank() || "auto".equalsIgnoreCase(sel)) {
            int dot = this.modelBadge.indexOf('·');
            return dot > 0 ? this.modelBadge.substring(0, dot).trim() : HudI18n.t("Auto");
        }
        return sel;
    }

    public synchronized String getActivePersonaNameOnly() {
        for (PersonaItem p : getAllPersonas()) {
            if (p.id().equals(this.activePersonaId)) return p.name();
        }
        String b = HudI18n.localizePersonaBadge(this.activePersonaBadge);
        int sp = b.indexOf(' ');
        return (sp > 0 && sp + 1 < b.length()) ? b.substring(sp + 1).trim() : b;
    }

    public synchronized void optimisticSwitchPersona(PersonaItem item) {
        if (item == null) return;
        this.pendingSwitchPersonaId = item.id() == null ? "" : item.id().trim();
        this.pendingSwitchPersonaBadge = item.shortBadge();
        this.pendingSwitchPersonaGreeting = item.greeting() == null ? "" : item.greeting().trim();
        setStatusNotice(HudI18n.tf("Switching to %s...", item.shortBadge()), 2_500L);
    }

    public synchronized void applyStage(String phase, float progress, long elapsedMs) {
        applyStage(0L, "", phase, progress, elapsedMs, null, System.currentTimeMillis());
    }

    public synchronized void applyStage(long requestId, String sessionId, String phase, float progress, long elapsedMs) {
        applyStage(requestId, sessionId, phase, progress, elapsedMs, null, System.currentTimeMillis());
    }

    public synchronized void applyStage(
            long requestId,
            String sessionId,
            String phase,
            float progress,
            long elapsedMs,
            StageStepItem step
    ) {
        applyStage(requestId, sessionId, phase, progress, elapsedMs, step, System.currentTimeMillis());
    }

    public synchronized void applyStage(
            long requestId,
            String sessionId,
            String phase,
            float progress,
            long elapsedMs,
            StageStepItem step,
            long nowMs
    ) {
        applyStage(requestId, sessionId, "", phase, progress, elapsedMs, step, nowMs);
    }

    /** V5.4.1 Dot H02: Mode-scoped STAGE ingestion — background STAGE from domain A NEVER mutates foreground view B! */
    public synchronized void applyStage(
            long requestId,
            String sessionId,
            String modeFromStage,
            String phase,
            float progress,
            long elapsedMs,
            StageStepItem step,
            long nowMs
    ) {
        if (requestId > 0L) {
            if (isRequestClosed(requestId)) {
                return; // Ignore stale STAGE for already cancelled/completed request
            }
            if (this.activeRequestId > 0L && requestId < this.activeRequestId) {
                return; // Ignore older STAGE when a newer request is already active
            }
            if (this.activeRequestPrefVersion < 0L) {
                this.activeRequestPrefVersion = this.modelPrefVersion;
            }
            boolean isNewRequest = (this.activeRequestId != requestId && !this.optimisticInFlight);
            if (isNewRequest) {
                this.activeSteps.clear();
                this.busyStartedAtMs = Math.max(1L, nowMs - Math.max(0L, elapsedMs));
            }
            this.activeRequestId = requestId;
            this.optimisticInFlight = false;
            this.optimisticSentAtMs = 0L;
        }
        String normStageMode = (modeFromStage == null || modeFromStage.isBlank()) ? "" : modeFromStage.trim().toUpperCase(Locale.ROOT);
        if (!normStageMode.isEmpty()) {
            this.streamingMode = normStageMode;
        }
        boolean matchesCurrentDomain = normStageMode.isEmpty() || normStageMode.equalsIgnoreCase(this.uiMode.wire());
        if (sessionId != null && !sessionId.isBlank()) {
            String sid = sessionId.trim();
            if (matchesCurrentDomain) {
                // H-A: Promote "_default" bucket ONLY when STAGE belongs to the currently visible domain!
                promoteDefaultBucketIfNeeded(sid);
                if (this.pendingOptimisticEntryId > 0L
                        && !this.pendingOptimisticSessionKey.isBlank()
                        && !sid.equals(this.pendingOptimisticSessionKey)) {
                    FeedEntry moved = detachPendingOptimisticEntry();
                    reattachPendingOptimisticEntry(moved, sid);
                }
            }
            this.busySessionId = sid;
        }
        if (!this.busy || this.busyStartedAtMs <= 0L) {
            this.busyStartedAtMs = Math.max(1L, nowMs - Math.max(0L, elapsedMs));
        }
        this.busy = true;
        this.stageText = phase == null ? HudI18n.t("Thinking...") : phase;
        this.stageProgress = Math.max(0.0f, Math.min(1.0f, progress));
        this.stageElapsedMs = Math.max(0L, elapsedMs);
        if (step != null && (!step.stepId().isEmpty() || !step.label().isEmpty())) {
            String key = !step.stepId().isEmpty() ? step.stepId() : step.label();
            StageStepItem prev = this.activeSteps.get(key);
            StageStepItem merged = step;
            if (prev != null && step.detail().isEmpty() && !prev.detail().isEmpty()) {
                merged = new StageStepItem(step.stepId(), step.category(), step.label(), prev.detail(),
                        step.status(), Math.max(prev.elapsedMs(), step.elapsedMs()),
                        step.subagentName().isEmpty() ? prev.subagentName() : step.subagentName());
            }
            this.activeSteps.put(key, merged);
        }
    }

    /** Live 60fps client elapsed timer — NEVER stuck at 0.0s while waiting for server packets! */
    public synchronized long getLiveElapsedMs(long nowMs) {
        if (!this.busy) {
            return Math.max(0L, this.stageElapsedMs);
        }
        long clientDelta = this.busyStartedAtMs > 0L ? Math.max(0L, nowMs - this.busyStartedAtMs) : 0L;
        return Math.max(Math.max(0L, this.stageElapsedMs), clientDelta);
    }

    public synchronized long getBusyStartedAtMs() { return busyStartedAtMs; }
    public synchronized long getLastCompletedElapsedMs() { return lastCompletedElapsedMs; }
    public synchronized List<StageStepItem> getActiveSteps() { return List.copyOf(activeSteps.values()); }
    public synchronized List<StageStepItem> getLastCompletedSteps() {
        synchronized (lastCompletedSteps) {
            return List.copyOf(lastCompletedSteps);
        }
    }
    public synchronized boolean isStepsExpanded(long entryId) { return expandedStepCardIds.contains(entryId); }
    public synchronized void toggleStepsExpanded(long entryId) {
        if (!expandedStepCardIds.remove(entryId)) {
            expandedStepCardIds.add(entryId);
        }
    }
    public synchronized boolean isTracesExpanded(long entryId) { return expandedTraceCardIds.contains(entryId); }
    public synchronized void toggleTracesExpanded(long entryId) {
        if (!expandedTraceCardIds.remove(entryId)) {
            expandedTraceCardIds.add(entryId);
        }
    }

    public synchronized void appendUserMessage(String question) {
        appendUserMessage(question, this.activeSessionId, System.currentTimeMillis());
    }

    public synchronized void appendUserMessage(String question, String targetSessionId) {
        appendUserMessage(question, targetSessionId, System.currentTimeMillis());
    }

    public synchronized void appendUserMessage(String question, String targetSessionId, long nowMs) {
        if (question == null || question.isBlank()) return;
        boolean isOrdinaryAsk = (targetSessionId == null || targetSessionId.isBlank());
        String safeSid = !isOrdinaryAsk ? targetSessionId.trim() : "";
        String key = safeSid.isEmpty() ? currentSessionKey() : safeSid;
        String cleanQuestion = question.trim();
        this.busy = true;
        this.busyStartedAtMs = Math.max(1L, nowMs);
        this.optimisticInFlight = true;
        this.optimisticSentAtMs = Math.max(1L, nowMs);
        this.activeRequestId = 0L;
        this.activeRequestPrefVersion = this.modelPrefVersion;
        this.busySessionId = safeSid.isEmpty() ? (DEFAULT_SESSION_BUCKET.equals(key) ? "" : key) : safeSid;
        this.stageText = this.uiMode == UiMode.CHAT
                ? HudI18n.t("Thinking...")
                : HudI18n.t("Sent, waiting for tools & model...");
        this.stageProgress = 0.1f;
        this.stageElapsedMs = 0L;
        this.activeSteps.clear();
        if (key.equals(currentSessionKey())) {
            this.scrollOffset = 0;
        }
        String entrySid = DEFAULT_SESSION_BUCKET.equals(key) ? "" : key;
        long entryId = ENTRY_SEQ.getAndIncrement();
        boolean effReadOnly = (this.uiMode == UiMode.CHAT) || !approvalMode;
        addFeedEntryToSession(key, new FeedEntry(
                entryId, true, false,
                activePersonaId, "", cleanQuestion, "", List.of(), List.of(), 0L, -1.0,
                "", "", "", "", List.of(), entrySid, effReadOnly, List.of(), this.uiMode.wire()));
        if (isOrdinaryAsk) {
            this.pendingOptimisticSessionKey = key;
            this.pendingOptimisticEntryId = entryId;
            this.pendingOptimisticQuestion = cleanQuestion;
        } else {
            clearPendingOptimistic();
        }
    }

    /**
     * V4-HUD05: Client-side optimistic ASK admission timeout.
     * If an optimistic ASK receives no server STAGE/activeRequestId receipt within 10s,
     * unlock busy cleanly so the HUD can never freeze permanently.
     */
    public synchronized boolean checkAdmissionTimeout(long nowMs) {
        boolean timedOutTask = false;
        if (this.pendingAgentTaskCreate && this.pendingAgentTaskCreateAtMs > 0L
                && (nowMs - this.pendingAgentTaskCreateAtMs) >= OPTIMISTIC_ADMISSION_TIMEOUT_MS) {
            this.pendingAgentTaskCreate = false;
            this.pendingAgentTaskCreateAtMs = 0L;
            setStatusNoticeAt(HudI18n.t("Task save timed out; please retry"), nowMs, STATUS_NOTICE_DURATION_MS);
            timedOutTask = true;
        }
        if (!this.optimisticInFlight || this.activeRequestId > 0L) {
            return timedOutTask;
        }
        long sentAt = this.optimisticSentAtMs > 0L ? this.optimisticSentAtMs : this.busyStartedAtMs;
        if (sentAt <= 0L || (nowMs - sentAt) < OPTIMISTIC_ADMISSION_TIMEOUT_MS) {
            return false;
        }
        this.busy = false;
        this.busyStartedAtMs = 0L;
        this.optimisticInFlight = false;
        this.optimisticSentAtMs = 0L;
        this.stageText = "";
        this.stageProgress = 0.0f;
        this.stageElapsedMs = 0L;
        this.activeSteps.clear();
        this.busySessionId = "";
        this.activeRequestPrefVersion = -1L;
        clearPendingOptimistic();
        setStatusNoticeAt(HudI18n.t("No server receipt; unlocked for retry"), nowMs, STATUS_NOTICE_DURATION_MS);
        return true;
    }

    public synchronized void applyFinalCard(
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs
    ) {
        applyFinalCardAt(reply, personaId, personaBadge, model, fallbackNotice, traces, actions, elapsedMs,
                System.currentTimeMillis(), -1.0, 0, this.contextMaxTokens, true, "", "");
    }

    public synchronized void applyFinalCard(
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated
    ) {
        applyFinalCardAt(reply, personaId, personaBadge, model, fallbackNotice, traces, actions, elapsedMs,
                System.currentTimeMillis(), tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated, "", "");
    }

    public synchronized void applyFinalCard(
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel
    ) {
        applyFinalCardAt(reply, personaId, personaBadge, model, fallbackNotice, traces, actions, elapsedMs,
                System.currentTimeMillis(), tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated,
                actualModelId, fallbackFromModel);
    }

    public synchronized void applyFinalCardAt(
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs
    ) {
        applyFinalCardAt(reply, personaId, personaBadge, model, fallbackNotice, traces, actions, elapsedMs,
                nowMs, -1.0, 0, this.contextMaxTokens, true, "", "");
    }

    public synchronized void applyFinalCardAt(
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated
    ) {
        applyFinalCardAt(reply, personaId, personaBadge, model, fallbackNotice, traces, actions, elapsedMs,
                nowMs, tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated, "", "");
    }

    public synchronized void applyFinalCardAt(
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel
    ) {
        applyFinalCardAt(0L, "", reply, personaId, personaBadge, model, fallbackNotice, traces, actions,
                elapsedMs, nowMs, tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated,
                actualModelId, fallbackFromModel);
    }

    public synchronized void applyFinalCardAt(
            long requestId,
            String sessionId,
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel
    ) {
        applyFinalCardAt(requestId, sessionId, "", reply, personaId, personaBadge, model,
                "", "", fallbackNotice, traces, actions, elapsedMs, nowMs,
                tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated, actualModelId, fallbackFromModel);
    }

    public synchronized void applyFinalCardAt(
            long requestId,
            String sessionId,
            String question,
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String selectedModelFromCard,
            String selectedThinkingFromCard,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel
    ) {
        applyFinalCardAt(requestId, sessionId, question, reply, personaId, personaBadge, model,
                selectedModelFromCard, selectedThinkingFromCard, fallbackNotice, traces, actions,
                elapsedMs, nowMs, tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated,
                actualModelId, fallbackFromModel, null, "");
    }

    public synchronized void applyFinalCardAt(
            long requestId,
            String sessionId,
            String question,
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String selectedModelFromCard,
            String selectedThinkingFromCard,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel,
            List<StageStepItem> stepsFromCard,
            String modeFromCard
    ) {
        applyFinalCardAt(requestId, sessionId, question, reply, personaId, personaBadge, model,
                selectedModelFromCard, selectedThinkingFromCard, fallbackNotice, traces, actions,
                elapsedMs, nowMs, tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated,
                actualModelId, fallbackFromModel, stepsFromCard, modeFromCard, null);
    }

    public synchronized void applyFinalCardAt(
            long requestId,
            String sessionId,
            String question,
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String selectedModelFromCard,
            String selectedThinkingFromCard,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel,
            List<StageStepItem> stepsFromCard,
            String modeFromCard,
            PendingPlanItem pendingPlan
    ) {
        applyFinalCardAt(
                requestId, sessionId, question, reply, personaId, personaBadge, model,
                selectedModelFromCard, selectedThinkingFromCard, fallbackNotice, traces, actions,
                elapsedMs, nowMs, tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated,
                actualModelId, fallbackFromModel, stepsFromCard, modeFromCard, pendingPlan, null
        );
    }

    /** V1.5 HELLO_ACK entry point carrying maxHarnessQuestionLength, sessionsScope/Complete & telemetry. */
    public synchronized void applyHelloAckV15(
            int protocolMinor,
            int maxQuestionLength,
            int maxHarnessQuestionLength,
            long serverActiveRequestId,
            String serverActiveRequestSessionId,
            boolean hasActiveRequestSessionId,
            long activeSessionGeneration,
            boolean hasActiveSessionGeneration,
            String personaId,
            String personaBadge,
            String modelBadgeStr,
            String role,
            String selModel,
            String selThinking,
            String maxThink,
            String userMaxThink,
            List<String> supportedThink,
            Boolean autoFallbackFlag,
            List<PersonaItem> builtinItems,
            List<PersonaItem> customItems,
            List<SessionItem> sessionItems,
            boolean hasSessionsField,
            String sessionsScopeVal,
            boolean sessionsCompleteVal,
            List<SessionMessageItem> activeSessionMessages,
            List<AvailableModelItem> modelItems,
            boolean modelsAuthoritative,
            OverviewData ov,
            boolean hasActiveSessionIdField,
            long serverNowMs,
            String serverActiveMode,
            boolean canUseHarnessFlag,
            boolean harnessRestrictedFlag,
            boolean canAdjustThinkingFlag,
            String notice,
            boolean noticeError,
            TelemetrySnapshot telemetrySnap,
            long localNowMs
    ) {
        this.maxHarnessQuestionCodepoints = maxHarnessQuestionLength > 0
                ? Math.max(MIN_QUESTION_CODEPOINTS, Math.min(MAX_ALLOWED_HARNESS_QUESTION_CODEPOINTS, maxHarnessQuestionLength))
                : (protocolMinor >= 5 ? MAX_HARNESS_QUESTION_CODEPOINTS : MAX_QUESTION_CODEPOINTS);
        this.sessionsScope = sessionsScopeVal == null ? "" : sessionsScopeVal.trim();
        this.sessionsComplete = sessionsCompleteVal;
        if (telemetrySnap != null) {
            this.telemetry = telemetrySnap;
        }
        applyHelloAckRich(
                protocolMinor, maxQuestionLength, serverActiveRequestId, serverActiveRequestSessionId,
                hasActiveRequestSessionId, activeSessionGeneration, hasActiveSessionGeneration,
                personaId, personaBadge, modelBadgeStr, role, selModel, selThinking, maxThink, userMaxThink,
                supportedThink, autoFallbackFlag, builtinItems, customItems, sessionItems, hasSessionsField,
                activeSessionMessages, modelItems, modelsAuthoritative, ov, hasActiveSessionIdField,
                serverNowMs, serverActiveMode, canUseHarnessFlag, harnessRestrictedFlag, canAdjustThinkingFlag,
                notice, noticeError, localNowMs
        );
        // Reset completeness flag back to true after one-shot HELLO_ACK so legacy callers behave cleanly
        this.sessionsComplete = true;
    }

    public synchronized void applyFinalCardAt(
            long requestId,
            String sessionId,
            String question,
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String selectedModelFromCard,
            String selectedThinkingFromCard,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel,
            List<StageStepItem> stepsFromCard,
            String modeFromCard,
            PendingPlanItem pendingPlan,
            HandoffOfferItem handoffOffer
    ) {
        applyFinalCardAt(
                requestId, sessionId, question, reply, personaId, personaBadge, model,
                selectedModelFromCard, selectedThinkingFromCard, fallbackNotice, traces, actions,
                elapsedMs, nowMs, tokPerSec, ctxUsedTokens, ctxMaxTokens, ctxEstimated,
                actualModelId, fallbackFromModel, stepsFromCard, modeFromCard, pendingPlan, handoffOffer, List.of()
        );
    }

    public synchronized void applyFinalCardAt(
            long requestId,
            String sessionId,
            String question,
            String reply,
            String personaId,
            String personaBadge,
            String model,
            String selectedModelFromCard,
            String selectedThinkingFromCard,
            String fallbackNotice,
            List<TraceItem> traces,
            List<ActionItem> actions,
            long elapsedMs,
            long nowMs,
            double tokPerSec,
            int ctxUsedTokens,
            int ctxMaxTokens,
            boolean ctxEstimated,
            String actualModelId,
            String fallbackFromModel,
            List<StageStepItem> stepsFromCard,
            String modeFromCard,
            PendingPlanItem pendingPlan,
            HandoffOfferItem handoffOffer,
            List<ArtifactItem> artifactsFromCard
    ) {
        boolean isAlreadyClosed = requestId > 0L && isRequestClosed(requestId);
        boolean isRoutableOrdinaryAsk = this.pendingOptimisticEntryId > 0L;
        boolean isWrongOptimisticSession = !isRoutableOrdinaryAsk
                && this.optimisticInFlight
                && !this.busySessionId.isBlank()
                && sessionId != null && !sessionId.isBlank()
                && !this.busySessionId.equals(sessionId.trim());
        boolean isStaleOlderRequest = isAlreadyClosed
                || (this.activeRequestId > 0L && requestId > 0L && requestId < this.activeRequestId)
                || isWrongOptimisticSession;
        if (requestId > 0L) {
            recordClosedRequestId(requestId);
        }
        List<StageStepItem> finalSteps;
        if (stepsFromCard != null && !stepsFromCard.isEmpty()) {
            finalSteps = List.copyOf(stepsFromCard);
        } else if (!isStaleOlderRequest && !this.activeSteps.isEmpty()) {
            finalSteps = List.copyOf(this.activeSteps.values());
        } else {
            finalSteps = List.of();
        }
        String finalMode = (modeFromCard == null || modeFromCard.isBlank())
                ? this.uiMode.wire() : UiMode.fromWire(modeFromCard).wire();
        String safeSid = (sessionId != null && !sessionId.isBlank()) ? sessionId.trim() : "";
        boolean prefMovedAhead = false;
        if (!isStaleOlderRequest) {
            clearStreamingState();
            prefMovedAhead = (this.activeRequestPrefVersion >= 0L && this.modelPrefVersion > this.activeRequestPrefVersion)
                    || this.thinkingSliderSync.isDirty();
            long effElapsed = elapsedMs > 0L ? elapsedMs : getLiveElapsedMs(nowMs);
            this.busy = false;
            this.busyStartedAtMs = 0L;
            this.stageText = "";
            this.stageProgress = 1.0f;
            this.stageElapsedMs = effElapsed;
            this.lastCompletedElapsedMs = effElapsed;
            this.lastCompletedSteps.clear();
            this.lastCompletedSteps.addAll(finalSteps);
            this.activeSteps.clear();
            this.activeRequestId = 0L;
            this.optimisticInFlight = false;
            this.optimisticSentAtMs = 0L;
            this.busySessionId = "";
            this.activeRequestPrefVersion = -1L;
            // H-A + V5.4.2 HUD-05: Only promote "_default" bucket when FINAL_CARD domain matches current view mode!
            if (!safeSid.isEmpty() && finalMode.equalsIgnoreCase(this.uiMode.wire())) {
                promoteDefaultBucketIfNeeded(safeSid);
            }
            // R3-H5: Move pending ordinary ASK optimistic bubble out of old session bucket before appending reply.
            if (this.pendingOptimisticEntryId > 0L) {
                if (!safeSid.isEmpty()
                        && !this.pendingOptimisticSessionKey.isBlank()
                        && !safeSid.equals(this.pendingOptimisticSessionKey)) {
                    FeedEntry moved = detachPendingOptimisticEntry();
                    reattachPendingOptimisticEntry(moved, safeSid);
                }
                clearPendingOptimistic();
            }
            // H-F / R3-P2-03: Sync selectedModel & selectedThinking from FINAL_CARD ONLY if no newer preference change moved ahead.
            if (!prefMovedAhead) {
                boolean prefChanged = false;
                if (selectedModelFromCard != null && !selectedModelFromCard.isBlank()) {
                    this.selectedModel = selectedModelFromCard.trim();
                    syncSelectedModelMetadata(this.selectedModel);
                    prefChanged = true;
                }
                if (selectedThinkingFromCard != null && !selectedThinkingFromCard.isBlank()) {
                    this.selectedThinking = clampThinkingToMax(selectedThinkingFromCard.trim());
                    prefChanged = true;
                }
                if (prefChanged && (model == null || model.isBlank())) {
                    rebuildLocalModelBadge();
                }
            }
        }

        String curKey = currentSessionKey();
        String targetKey = safeSid.isEmpty() ? curKey : safeSid;
        boolean isCurrentSession = targetKey.equals(curKey);
        double cleanTps = (Double.isFinite(tokPerSec) && tokPerSec > 0.0) ? tokPerSec : -1.0;

        String entryPersonaId = (personaId != null && !personaId.isBlank())
                ? personaId : (isCurrentSession ? this.activePersonaId : "default");
        String entryPersonaBadge = (personaBadge != null && !personaBadge.isBlank())
                ? HudI18n.localizePersonaBadge(personaBadge)
                : (isCurrentSession ? HudI18n.localizePersonaBadge(this.activePersonaBadge) : HudI18n.defaultPersonaBadge());

        if (isCurrentSession && !isStaleOlderRequest) {
            this.scrollOffset = 0;
            if (personaId != null && !personaId.isBlank()) this.activePersonaId = personaId;
            if (personaBadge != null && !personaBadge.isBlank()) this.activePersonaBadge = personaBadge;
            if (!prefMovedAhead && model != null && !model.isBlank()) this.modelBadge = model;
            this.lastTokPerSec = cleanTps;
            if (ctxUsedTokens > 0) this.contextUsedTokens = ctxUsedTokens;
            if (ctxMaxTokens > 0) {
                this.contextMaxTokens = ctxMaxTokens;
                this.effectiveContextMaxTokens = ctxMaxTokens;
            }
            this.contextEstimated = ctxEstimated;
        }

        long id = ENTRY_SEQ.getAndIncrement();
        String safeReply = reply == null ? "" : reply;
        if (isCurrentSession && !isStaleOlderRequest) {
            this.latestAiEntryId = id;
            this.latestAiRevealStartMs = nowMs;
            this.latestAiRevealFinished = safeReply.length() <= 6;
        }
        // V5.4.3 Dot P1-6: Duplicate FINAL_CARD for an already-closed requestId is 100% side-effect-free idempotent
        // (no unreadCount bump, no undoStack mutation, no duplicate feed card!)
        if (isAlreadyClosed) {
            return;
        }
        if (!this.drawerOpen) {
            this.unreadCount++;
        }
        String entrySid = DEFAULT_SESSION_BUCKET.equals(targetKey) ? "" : targetKey;
        // H-C: For /ai chat observers (no local optimistic user bubble), prepend the question card before the reply.
        String cleanQuestion = question == null ? "" : question.trim();
        if (!cleanQuestion.isEmpty() && !hasRecentMatchingUserMessage(targetKey, cleanQuestion)) {
            addFeedEntryToSession(targetKey, new FeedEntry(
                    ENTRY_SEQ.getAndIncrement(), true, false,
                    entryPersonaId, "", cleanQuestion, "",
                    List.of(), List.of(), 0L, -1.0,
                    "", "", "", "", List.of(),
                    entrySid, false));
        }
        List<ArtifactItem> safeArtifacts = artifactsFromCard == null ? List.of() : List.copyOf(artifactsFromCard);
        for (ArtifactItem art : safeArtifacts) {
            if (art != null && !art.undoToken().isEmpty()) {
                recordUndoEntry(art.undoToken(), art.auditId(), art.title(), art.createdAtMs() > 0L ? art.createdAtMs() : nowMs);
            }
        }
        if (pendingPlan != null && pendingPlan.isValid()) {
            notePlanDisplayed(pendingPlan.turnId(), nowMs);
        }
        if (isCurrentSession && !isPinnedBottomForMode(this.uiMode)) {
            incrementUnseenIfScrolledUp(this.uiMode);
        }
        addFeedEntryToSession(targetKey, new FeedEntry(
                id, false, false, entryPersonaId, entryPersonaBadge,
                safeReply,
                fallbackNotice == null ? "" : fallbackNotice,
                traces == null ? List.of() : List.copyOf(traces),
                actions == null ? List.of() : List.copyOf(actions),
                elapsedMs,
                cleanTps,
                actualModelId,
                fallbackFromModel,
                "", "", List.of(),
                entrySid, false,
                finalSteps,
                finalMode,
                pendingPlan,
                handoffOffer,
                safeArtifacts
        ));
    }

    public synchronized void applyErrorCard(String code, String message, long elapsedMs) {
        applyErrorCard(0L, "", code, "CANCELLED".equalsIgnoreCase(code), false,
                message, elapsedMs, "", "", List.of());
    }

    public synchronized void applyErrorCard(
            String code,
            String message,
            long elapsedMs,
            String failedModelId,
            String retryQuestion,
            List<SuggestedModelItem> suggestedModels
    ) {
        applyErrorCard(0L, "", code, "CANCELLED".equalsIgnoreCase(code), false,
                message, elapsedMs, failedModelId, retryQuestion, suggestedModels);
    }

    public synchronized void applyErrorCard(
            long requestId,
            String sessionId,
            String code,
            boolean cancelled,
            boolean readOnly,
            String message,
            long elapsedMs,
            String failedModelId,
            String retryQuestion,
            List<SuggestedModelItem> suggestedModels
    ) {
        applyErrorCard(requestId, sessionId, code, cancelled, false, readOnly,
                message, elapsedMs, failedModelId, retryQuestion, suggestedModels);
    }

    public synchronized void applyErrorCard(
            long requestId,
            String sessionId,
            String code,
            boolean cancelled,
            boolean controlError,
            boolean readOnly,
            String message,
            long elapsedMs,
            String failedModelId,
            String retryQuestion,
            List<SuggestedModelItem> suggestedModels
    ) {
        applyErrorCard(requestId, sessionId, code, cancelled, controlError, readOnly,
                message, elapsedMs, failedModelId, retryQuestion, suggestedModels, "");
    }

    public synchronized void applyErrorCard(
            long requestId,
            String sessionId,
            String code,
            boolean cancelled,
            boolean controlError,
            boolean readOnly,
            String message,
            long elapsedMs,
            String failedModelId,
            String retryQuestion,
            List<SuggestedModelItem> suggestedModels,
            String modeFromCard
    ) {
        // H-E: Non-ASK control errors (or requestId==0 while a real non-zero request is live and not optimistic)
        // display as a status notice without terminating the unrelated activeRequestId.
        boolean isControlError = controlError
                || (requestId == 0L && this.activeRequestId > 0L && !this.optimisticInFlight);
        if (isControlError) {
            if (this.pendingAgentTaskCreate) {
                this.pendingAgentTaskCreate = false;
                this.pendingAgentTaskCreateAtMs = 0L;
            }
            // HUD P0-8: Unlock plan approval buttons if server rejected plan action
            String upperCode = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
            String planKw = HudI18nBundles.compat("error.plan_kw", "plan");
            String handoffKw = HudI18nBundles.compat("error.handoff_kw", "handoff");
            String undoKw = HudI18nBundles.compat("error.undo_kw", "undo");
            if (upperCode.contains("PLAN") || (message != null && message.contains(planKw))) {
                this.submittedPlanDecisions.clear();
            }
            if (upperCode.contains("HANDOFF") || (message != null && message.contains(handoffKw))) {
                this.submittedHandoffDecisions.clear();
            }
            if (upperCode.contains("UNDO") || (message != null && message.contains(undoKw))) {
                this.pendingUndoTokens.clear();
            }
            // V5.7.4 P1: Revert optimistic model/thinking switch ONLY when the server explicitly rejects it.
            if (this.optimisticModelPrefPending
                    && (upperCode.startsWith("MODEL_") || upperCode.startsWith("THINKING_"))) {
                this.selectedModel = this.preOptimisticModel == null || this.preOptimisticModel.isBlank()
                        ? "auto" : this.preOptimisticModel;
                this.selectedThinking = this.preOptimisticThinking == null || this.preOptimisticThinking.isBlank()
                        ? "low" : this.preOptimisticThinking;
                this.optimisticModelPrefPending = false;
                this.optimisticModelPrefAtMs = 0L;
                this.modelPrefVersion++;
                syncSelectedModelMetadata(this.selectedModel);
                rebuildLocalModelBadge();
            }
            String notice = (message == null || message.isBlank())
                    ? (HudI18n.t("Action failed (") + (code == null || code.isBlank() ? "ERROR" : code.trim()) + ")")
                    : message.trim();
            setStatusNotice(notice, STATUS_NOTICE_DURATION_MS);
            return;
        }

        boolean isCancelled = cancelled || "CANCELLED".equalsIgnoreCase(code == null ? "" : code.trim());
        // R3-H1: Unaccepted ASK rejection (controlError==false, requestId==0, optimisticInFlight==true)
        // MUST always clear busy & optimisticInFlight cleanly so the user can immediately ask again or retry.
        boolean isOptimisticRejection = !controlError && requestId == 0L && this.optimisticInFlight;
        boolean isAlreadyClosed = requestId > 0L && isRequestClosed(requestId);
        boolean isRoutableOrdinaryAsk = this.pendingOptimisticEntryId > 0L;
        boolean isWrongOptimisticSession = !isOptimisticRejection
                && !isRoutableOrdinaryAsk
                && this.optimisticInFlight
                && !this.busySessionId.isBlank()
                && sessionId != null && !sessionId.isBlank()
                && !this.busySessionId.equals(sessionId.trim());
        boolean isStaleOlderRequest = !isOptimisticRejection && (
                isAlreadyClosed
                        || (this.activeRequestId > 0L && requestId > 0L && requestId < this.activeRequestId)
                        || isWrongOptimisticSession
        );
        if (requestId > 0L) {
            recordClosedRequestId(requestId);
        }
        String safeSid = (sessionId != null && !sessionId.isBlank()) ? sessionId.trim() : "";
        if (!isStaleOlderRequest) {
            clearStreamingState();
            this.busy = false;
            this.busyStartedAtMs = 0L;
            this.stageText = "";
            this.stageProgress = 0.0f;
            this.activeSteps.clear();
            this.activeRequestId = 0L;
            this.optimisticInFlight = false;
            this.optimisticSentAtMs = 0L;
            this.busySessionId = "";
            this.activeRequestPrefVersion = -1L;
            // H-A + V5.4.2 HUD-05: Only promote "_default" bucket when ERROR_CARD domain matches current view mode!
            boolean sameErrDomain = (modeFromCard == null || modeFromCard.isBlank()
                    || UiMode.fromWire(modeFromCard).wire().equalsIgnoreCase(this.uiMode.wire()));
            if (!isCancelled && !safeSid.isEmpty() && sameErrDomain) {
                promoteDefaultBucketIfNeeded(safeSid);
            }
            if (this.pendingOptimisticEntryId > 0L) {
                if (!isCancelled && !safeSid.isEmpty()
                        && !this.pendingOptimisticSessionKey.isBlank()
                        && !safeSid.equals(this.pendingOptimisticSessionKey)) {
                    FeedEntry moved = detachPendingOptimisticEntry();
                    reattachPendingOptimisticEntry(moved, safeSid);
                }
                clearPendingOptimistic();
            }
        }
        if (isCancelled) {
            if (!isStaleOlderRequest) {
                String notice = (message == null || message.isBlank()) ? HudI18n.t("Request cancelled") : message.trim();
                setStatusNotice(notice, STATUS_NOTICE_DURATION_MS);
            }
            return;
        }
        // V5.4.4 Carbon P2-01: Duplicate ERROR_CARD for already-closed requestId is side-effect-free idempotent!
        if (isAlreadyClosed) {
            return;
        }

        String curKey = currentSessionKey();
        String targetKey = safeSid.isEmpty() ? curKey : safeSid;
        if (targetKey.equals(curKey) && !isStaleOlderRequest) {
            this.scrollOffset = 0;
        }
        if (!this.drawerOpen) this.unreadCount++;
        String text = (message == null || message.isBlank()) ? HudI18n.tf("✖ Request error (%s)", code) : message;
        String entrySid = DEFAULT_SESSION_BUCKET.equals(targetKey) ? "" : targetKey;
        String errMode = (modeFromCard == null || modeFromCard.isBlank())
                ? this.uiMode.wire() : UiMode.fromWire(modeFromCard).wire();
        addFeedEntryToSession(targetKey, new FeedEntry(
                ENTRY_SEQ.getAndIncrement(), false, true, "default", HudI18n.t("System"),
                text, "", List.of(), List.of(), elapsedMs, -1.0,
                "", "", failedModelId, retryQuestion, suggestedModels,
                entrySid, readOnly, List.of(), errMode, null));
    }

    public synchronized String getVisibleTextForEntry(FeedEntry entry, long nowMs) {
        if (entry == null || entry.text() == null) return "";
        String full = entry.text();
        if (entry.isUser() || entry.isError() || entry.id() != this.latestAiEntryId || this.latestAiRevealFinished) {
            return full;
        }
        long elapsedMs = Math.max(0L, nowMs - this.latestAiRevealStartMs);
        int cpTotal = full.codePointCount(0, full.length());
        int cpVis = (int) Math.ceil((elapsedMs / 1000.0) * TYPEWRITER_CHARS_PER_SEC);
        if (cpVis >= cpTotal) {
            this.latestAiRevealFinished = true;
            return full;
        }
        int endIdx = full.offsetByCodePoints(0, Math.max(1, cpVis));
        return full.substring(0, endIdx);
    }

    public synchronized boolean isTypewriterActive() {
        return !this.latestAiRevealFinished && this.latestAiEntryId >= 0L;
    }

    public synchronized void finishTypewriterNow() {
        this.latestAiRevealFinished = true;
    }

    private String currentSessionKey() {
        if (this.activeSessionId != null && !this.activeSessionId.isBlank()) {
            return this.activeSessionId;
        }
        // Keep legacy "_default" for HARNESS mode so existing tests stay 100% compatible,
        // while physically isolating CHAT and AGENT empty buckets!
        return (this.uiMode == UiMode.HARNESS)
                ? DEFAULT_SESSION_BUCKET
                : (DEFAULT_SESSION_BUCKET + "_" + this.uiMode.wire());
    }

    /**
     * H-A: Promotes the lazy "_default" bucket into a real server-assigned session ID
     * when activeSessionId is currently empty, migrating any optimistic user messages seamlessly.
     */
    private boolean promoteDefaultBucketIfNeeded(String realSessionId) {
        if (realSessionId == null || realSessionId.isBlank()) return false;
        String sid = realSessionId.trim();
        if (this.activeSessionId != null && !this.activeSessionId.isBlank()) return false;
        String defKey = currentSessionKey();
        this.activeSessionId = sid;
        if (DEFAULT_SESSION_BUCKET.equals(this.pendingOptimisticSessionKey)
                || this.pendingOptimisticSessionKey.startsWith(DEFAULT_SESSION_BUCKET + "_")) {
            this.pendingOptimisticSessionKey = sid;
        }
        List<FeedEntry> defBucket = sessionFeeds.remove(defKey);
        if (defBucket == null && !DEFAULT_SESSION_BUCKET.equals(defKey)) {
            defBucket = sessionFeeds.remove(DEFAULT_SESSION_BUCKET);
        }
        if (defBucket == null || defBucket.isEmpty()) {
            return false;
        }
        List<FeedEntry> target = sessionFeeds.computeIfAbsent(sid, k -> new ArrayList<>());
        boolean targetWasEmpty = target.isEmpty();
        List<FeedEntry> toInsert = new ArrayList<>(defBucket.size());
        for (FeedEntry e : defBucket) {
            // HUD P0-9 + V5.7.5 R2: Preserve ALL 23 FeedEntry fields (including steps, mode, pendingPlan, handoffOffer, artifacts)!
            FeedEntry retagged = (e.sessionId() == null || e.sessionId().isBlank())
                    ? new FeedEntry(
                            e.id(), e.isUser(), e.isError(),
                            e.personaId(), e.personaBadge(), e.text(),
                            e.fallbackNotice(), e.traces(), e.actions(),
                            e.elapsedMs(), e.tokPerSec(), e.actualModelId(), e.fallbackFromModel(),
                            e.failedModelId(), e.retryQuestion(), e.suggestedModels(),
                            sid, e.readOnly(), e.steps(), e.mode(), e.pendingPlan(), e.handoffOffer(), e.artifacts())
                    : e;
            if (!targetWasEmpty && retagged.isUser() && retagged.text() != null) {
                String qTrim = retagged.text().trim();
                boolean dup = false;
                for (FeedEntry ex : target) {
                    if (ex.isUser() && ex.text() != null && ex.text().trim().equals(qTrim)) {
                        dup = true;
                        break;
                    }
                }
                if (dup) continue;
            }
            toInsert.add(retagged);
        }
        if (targetWasEmpty) {
            target.addAll(toInsert);
        } else if (!toInsert.isEmpty()) {
            target.addAll(0, toInsert);
        }
        while (target.size() > MAX_ENTRIES) {
            target.remove(0);
        }
        this.scrollOffset = 0;
        return !toInsert.isEmpty();
    }

    private FeedEntry toFeedEntry(SessionMessageItem msg, String sessionId) {
        if (msg.isUser()) {
            return new FeedEntry(
                    ENTRY_SEQ.getAndIncrement(), true, false,
                    this.activePersonaId, "", msg.text(), "",
                    List.of(), List.of(), 0L, -1.0,
                    "", "", "", "", List.of(), sessionId, false);
        }
        return new FeedEntry(
                ENTRY_SEQ.getAndIncrement(), false, false,
                this.activePersonaId, this.activePersonaBadge, msg.text(), "",
                List.of(), List.of(), 0L, -1.0,
                "", "", "", "", List.of(), sessionId, false);
    }

    /**
     * V5.7.0 AI2-P1-03: Authoritatively replaces an ephemeral feed bucket with the server's
     * current non-expired turns (emptying on full expiry, pruning expired turns on partial expiry).
     */
    private void replaceBucketWithAuthoritative(
            List<FeedEntry> bucket,
            List<SessionMessageItem> auth,
            String sessionId
    ) {
        bucket.clear();
        if (auth != null && !auth.isEmpty()) {
            for (SessionMessageItem msg : auth) {
                if (msg == null || msg.text() == null || msg.text().isEmpty()) continue;
                bucket.add(toFeedEntry(msg, sessionId));
            }
            while (bucket.size() > MAX_ENTRIES) {
                bucket.remove(0);
            }
        }
        if (bucket.isEmpty()) {
            this.scrollOffset = 0;
            this.maxScrollOffset = 0;
            this.latestAiEntryId = -1L;
            this.latestAiRevealStartMs = 0L;
            this.latestAiRevealFinished = true;
        }
    }

    /**
     * H-A / H-C: Hydrates an empty bucket or reconciles promoted/reply-only buckets
     * against authoritative activeSessionMessages without duplicating or dropping questions.
     */
    private void reconcileBucketWithAuthoritative(
            List<FeedEntry> bucket,
            List<SessionMessageItem> auth,
            String sessionId,
            boolean promotedFromDefault
    ) {
        if (auth == null || auth.isEmpty()) return;
        if (bucket.isEmpty()) {
            for (SessionMessageItem msg : auth) {
                if (msg == null || msg.text() == null || msg.text().isEmpty()) continue;
                bucket.add(toFeedEntry(msg, sessionId));
            }
            while (bucket.size() > MAX_ENTRIES) {
                bucket.remove(0);
            }
            return;
        }
        // If bucket starts with an assistant reply whose preceding user question exists in auth, prepend it.
        FeedEntry first = bucket.get(0);
        if (!first.isUser() && !first.isError() && first.text() != null && !first.text().isBlank()) {
            String firstTrim = first.text().trim();
            for (int i = 1; i < auth.size(); i++) {
                SessionMessageItem cur = auth.get(i);
                SessionMessageItem prev = auth.get(i - 1);
                if (cur != null && !cur.isUser() && cur.text() != null && cur.text().trim().equals(firstTrim)
                        && prev != null && prev.isUser() && prev.text() != null && !prev.text().isBlank()) {
                    bucket.add(0, toFeedEntry(prev, sessionId));
                    break;
                }
            }
        }
        // If just promoted from "_default" (e.g. optimistic Q1), append any subsequent authoritative turns (e.g. A1).
        if (promotedFromDefault) {
            FeedEntry last = bucket.get(bucket.size() - 1);
            String lastTrim = last.text() == null ? "" : last.text().trim();
            int matchIdx = -1;
            for (int i = auth.size() - 1; i >= 0; i--) {
                SessionMessageItem m = auth.get(i);
                if (m != null && m.isUser() == last.isUser()
                        && m.text() != null && m.text().trim().equals(lastTrim)) {
                    matchIdx = i;
                    break;
                }
            }
            if (matchIdx >= 0) {
                for (int i = matchIdx + 1; i < auth.size(); i++) {
                    SessionMessageItem m = auth.get(i);
                    if (m == null || m.text() == null || m.text().isEmpty()) continue;
                    bucket.add(toFeedEntry(m, sessionId));
                }
            }
        }
        while (bucket.size() > MAX_ENTRIES) {
            bucket.remove(0);
        }
    }

    private void clearPendingOptimistic() {
        this.pendingOptimisticSessionKey = "";
        this.pendingOptimisticEntryId = -1L;
        this.pendingOptimisticQuestion = "";
    }

    private FeedEntry detachPendingOptimisticEntry() {
        if (this.pendingOptimisticEntryId <= 0L || this.pendingOptimisticSessionKey.isBlank()) {
            return null;
        }
        List<FeedEntry> src = sessionFeeds.get(this.pendingOptimisticSessionKey);
        if (src == null) return null;
        for (int i = src.size() - 1; i >= 0; i--) {
            FeedEntry e = src.get(i);
            if (e.id() == this.pendingOptimisticEntryId) {
                src.remove(i);
                return e;
            }
        }
        return null;
    }

    private void reattachPendingOptimisticEntry(FeedEntry moved, String targetSessionId) {
        if (targetSessionId == null || targetSessionId.isBlank()) return;
        String sid = targetSessionId.trim();
        this.pendingOptimisticSessionKey = sid;
        if (moved == null) return;
        String cleanQ = moved.text() == null ? "" : moved.text().trim();
        if (!cleanQ.isEmpty() && hasRecentMatchingUserMessage(sid, cleanQ)) {
            return;
        }
        // HUD P0-9 + V5.7.5 R2: Preserve ALL 23 FeedEntry fields (including artifacts) when relocating pending optimistic entry!
        FeedEntry retagged = new FeedEntry(
                moved.id(), moved.isUser(), moved.isError(),
                moved.personaId(), moved.personaBadge(), moved.text(),
                moved.fallbackNotice(), moved.traces(), moved.actions(),
                moved.elapsedMs(), moved.tokPerSec(), moved.actualModelId(), moved.fallbackFromModel(),
                moved.failedModelId(), moved.retryQuestion(), moved.suggestedModels(),
                sid, moved.readOnly(), moved.steps(), moved.mode(), moved.pendingPlan(), moved.handoffOffer(), moved.artifacts()
        );
        addFeedEntryToSession(sid, retagged);
    }

    /** H-C: Checks whether the current turn already has a matching user question bubble before appending the reply. */
    private boolean hasRecentMatchingUserMessage(String sessionKey, String cleanQuestion) {
        List<FeedEntry> bucket = sessionFeeds.get(sessionKey);
        if (bucket == null || bucket.isEmpty()) return false;
        for (int i = bucket.size() - 1; i >= 0; i--) {
            FeedEntry e = bucket.get(i);
            if (!e.isUser() && !e.isError()) {
                return false; // Reached previous assistant reply
            }
            if (e.isUser() && e.text() != null && e.text().trim().equals(cleanQuestion)) {
                return true;
            }
        }
        return false;
    }

    private void recordClosedRequestId(long requestId) {
        if (requestId <= 0L) return;
        if (requestId > this.maxClosedRequestId) {
            this.maxClosedRequestId = requestId;
        }
        closedRequestIds.add(requestId);
        while (closedRequestIds.size() > CLOSED_REQUEST_HISTORY_CAP) {
            var it = closedRequestIds.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            } else {
                break;
            }
        }
    }

    private boolean isRequestClosed(long requestId) {
        if (requestId <= 0L) return false;
        return requestId <= this.maxClosedRequestId || closedRequestIds.contains(requestId);
    }

    private void addFeedEntryToSession(String sessionKey, FeedEntry entry) {
        String key = (sessionKey == null || sessionKey.isBlank()) ? DEFAULT_SESSION_BUCKET : sessionKey.trim();
        List<FeedEntry> bucket = sessionFeeds.computeIfAbsent(key, k -> new ArrayList<>());
        bucket.add(entry);
        while (bucket.size() > MAX_ENTRIES) {
            bucket.remove(0);
        }
    }

    // ---- Scroll clamping ----
    public synchronized void updateScrollBounds(int totalContentHeight, int viewportHeight) {
        this.maxScrollOffset = Math.max(0, totalContentHeight - viewportHeight);
        if (this.scrollOffset > this.maxScrollOffset) this.scrollOffset = this.maxScrollOffset;
        if (this.scrollOffset < 0) this.scrollOffset = 0;
    }

    public synchronized void scrollBy(int delta) {
        int next = this.scrollOffset + delta;
        if (next < 0) next = 0;
        if (next > this.maxScrollOffset) next = this.maxScrollOffset;
        this.scrollOffset = next;
    }

    public int getScrollOffset() { return scrollOffset; }
    public int getMaxScrollOffset() { return maxScrollOffset; }
    public synchronized void setScrollOffset(int offset) {
        int max = Math.max(0, this.maxScrollOffset);
        this.scrollOffset = Math.max(0, Math.min(max, offset));
    }

    public synchronized void updateRightRailScrollBounds(int totalContentHeight, int viewportHeight) {
        this.rightRailMaxScrollOffset = Math.max(0, totalContentHeight - viewportHeight);
        if (this.rightRailScrollOffset > this.rightRailMaxScrollOffset) {
            this.rightRailScrollOffset = this.rightRailMaxScrollOffset;
        }
        if (this.rightRailScrollOffset < 0) this.rightRailScrollOffset = 0;
    }

    public synchronized void scrollRightRailBy(int delta) {
        int next = this.rightRailScrollOffset + delta;
        if (next < 0) next = 0;
        if (next > this.rightRailMaxScrollOffset) next = this.rightRailMaxScrollOffset;
        this.rightRailScrollOffset = next;
    }

    public int getRightRailScrollOffset() { return rightRailScrollOffset; }
    public int getRightRailMaxScrollOffset() { return rightRailMaxScrollOffset; }

    // ---- Codepoint-safe cursor-aware & Chinese-IME-friendly multiline input editing ----
    public synchronized String getInputDraft() { return inputDraft; }
    public synchronized int getCursorPos() { return cursorPos; }
    public synchronized int getInputViewStart() { return inputViewStart; }
    public synchronized void setInputViewStart(int vs) {
        this.inputViewStart = Math.max(0, Math.min(this.inputDraft.length(), vs));
    }
    public synchronized boolean isAllSelected() { return allSelected; }

    public synchronized void setInputDraft(String s) {
        String clean = (s == null) ? "" : s.replace("\r\n", "\n").replace("\r", "\n");
        int maxCp = getEffectiveMaxQuestionCodepoints();
        if (codePointLength(clean) > maxCp) {
            clean = safeCodepointPrefix(clean, maxCp);
            setStatusNotice(HudI18n.tf("Message length limit reached (%d chars)", maxCp), STATUS_NOTICE_DURATION_MS);
        }
        this.inputDraft = clean;
        draftByMode.put(this.uiMode, clean);
        this.cursorPos = clean.length();
        this.inputViewStart = 0;
        this.allSelected = false;
        this.mentionSelectedIdx = 0;
    }

    public synchronized void clearInput() {
        this.inputDraft = "";
        draftByMode.put(this.uiMode, "");
        this.cursorPos = 0;
        this.inputViewStart = 0;
        this.allSelected = false;
        this.mentionSelectedIdx = 0;
    }

    public synchronized void selectAllInput() {
        this.allSelected = !this.inputDraft.isEmpty();
        this.cursorPos = this.inputDraft.length();
    }

    public synchronized void setCursorPos(int pos) {
        this.allSelected = false;
        int clamped = Math.max(0, Math.min(this.inputDraft.length(), pos));
        if (clamped > 0 && clamped < this.inputDraft.length()
                && Character.isLowSurrogate(this.inputDraft.charAt(clamped))) {
            clamped--;
        }
        this.cursorPos = clamped;
        this.mentionSelectedIdx = 0;
    }

    /** Steps cursor by Unicode codepoints so surrogate-pair emojis NEVER split! */
    public synchronized void moveCursor(int codepointDelta) {
        this.allSelected = false;
        if (codepointDelta == 0 || this.inputDraft.isEmpty()) {
            this.mentionSelectedIdx = 0;
            return;
        }
        int pos = this.cursorPos;
        int steps = Math.abs(codepointDelta);
        if (codepointDelta < 0) {
            for (int i = 0; i < steps && pos > 0; i++) {
                int cp = this.inputDraft.codePointBefore(pos);
                pos -= Character.charCount(cp);
            }
        } else {
            int len = this.inputDraft.length();
            for (int i = 0; i < steps && pos < len; i++) {
                int cp = this.inputDraft.codePointAt(pos);
                pos += Character.charCount(cp);
            }
        }
        this.cursorPos = Math.max(0, Math.min(this.inputDraft.length(), pos));
        this.mentionSelectedIdx = 0;
    }

    public synchronized void moveCursorHome() {
        this.allSelected = false;
        this.cursorPos = 0;
        this.inputViewStart = 0;
        this.mentionSelectedIdx = 0;
    }

    public synchronized void moveCursorEnd() {
        this.allSelected = false;
        this.cursorPos = this.inputDraft.length();
        this.mentionSelectedIdx = 0;
    }

    public synchronized void appendInput(String s) {
        if (s == null || s.isEmpty()) return;
        String clean = s.replace("\r\n", "\n").replace("\r", "\n");
        if (this.allSelected) {
            this.inputDraft = "";
            this.cursorPos = 0;
            this.inputViewStart = 0;
            this.allSelected = false;
        }
        String before = this.inputDraft.substring(0, this.cursorPos);
        String after = this.inputDraft.substring(this.cursorPos);
        int beforeCp = codePointLength(before);
        int afterCp = codePointLength(after);
        int cleanCp = codePointLength(clean);
        int maxCp = getEffectiveMaxQuestionCodepoints();
        if (beforeCp + cleanCp + afterCp > maxCp) {
            int allowCp = Math.max(0, maxCp - (beforeCp + afterCp));
            setStatusNotice(HudI18n.tf("Message length limit reached (%d chars)", maxCp), STATUS_NOTICE_DURATION_MS);
            if (allowCp == 0) return;
            clean = safeCodepointPrefix(clean, allowCp);
            if (clean.isEmpty()) return;
        }
        this.inputDraft = before + clean + after;
        draftByMode.put(this.uiMode, this.inputDraft);
        this.cursorPos = before.length() + clean.length();
        this.mentionSelectedIdx = 0;
    }

    public synchronized void backspaceInput() {
        if (this.allSelected) {
            clearInput();
            return;
        }
        if (this.cursorPos > 0) {
            int cp = this.inputDraft.codePointBefore(this.cursorPos);
            int charCnt = Character.charCount(cp);
            int nextPos = Math.max(0, this.cursorPos - charCnt);
            this.inputDraft = this.inputDraft.substring(0, nextPos) + this.inputDraft.substring(this.cursorPos);
            this.cursorPos = nextPos;
            if (this.inputViewStart > this.cursorPos) this.inputViewStart = this.cursorPos;
            this.mentionSelectedIdx = 0;
        }
    }

    public synchronized void deleteForwardInput() {
        if (this.allSelected) {
            clearInput();
            return;
        }
        if (this.cursorPos < this.inputDraft.length()) {
            int cp = this.inputDraft.codePointAt(this.cursorPos);
            int charCnt = Character.charCount(cp);
            int afterIdx = Math.min(this.inputDraft.length(), this.cursorPos + charCnt);
            this.inputDraft = this.inputDraft.substring(0, this.cursorPos) + this.inputDraft.substring(afterIdx);
            this.mentionSelectedIdx = 0;
        }
    }

    public static int codePointLength(String s) {
        return (s == null || s.isEmpty()) ? 0 : s.codePointCount(0, s.length());
    }

    public static String safeCodepointPrefix(String s, int maxCodepoints) {
        if (s == null || maxCodepoints <= 0) return "";
        int totalCp = s.codePointCount(0, s.length());
        if (totalCp <= maxCodepoints) return s;
        int endIdx = s.offsetByCodePoints(0, maxCodepoints);
        return s.substring(0, endIdx);
    }

    private static String escapeJson(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public synchronized int updateAndGetViewStart(int maxWidthPx, java.util.function.ToIntFunction<String> measureWidth) {
        int len = this.inputDraft.length();
        int cur = Math.max(0, Math.min(len, this.cursorPos));
        int vs = Math.max(0, Math.min(len, this.inputViewStart));
        if (vs > 0 && vs < len && Character.isLowSurrogate(this.inputDraft.charAt(vs))) {
            vs--;
        }
        if (cur < vs) {
            vs = cur;
        }
        while (vs < cur && measureWidth.applyAsInt(this.inputDraft.substring(vs, cur)) > maxWidthPx) {
            int cp = this.inputDraft.codePointAt(vs);
            vs += Character.charCount(cp);
        }
        while (vs > 0 && measureWidth.applyAsInt(this.inputDraft.substring(vs, len)) < maxWidthPx) {
            int prevCp = this.inputDraft.codePointBefore(vs);
            int cand = vs - Character.charCount(prevCp);
            if (measureWidth.applyAsInt(this.inputDraft.substring(cand, Math.max(cur, cand))) <= maxWidthPx
                    && measureWidth.applyAsInt(this.inputDraft.substring(cand, len)) <= maxWidthPx) {
                vs = cand;
            } else {
                break;
            }
        }
        this.inputViewStart = vs;
        return vs;
    }

    // ---- Create-Bot modal draft helpers ----
    public synchronized String getCreateBotName() { return createBotName; }
    public synchronized String getCreateBotStyle() { return createBotStyle; }
    public synchronized int getCreateBotFocusField() { return createBotFocusField; }
    public synchronized void setCreateBotFocusField(int f) { this.createBotFocusField = (f == 1) ? 1 : 0; }
    public synchronized void resetCreateBotForm() {
        this.createBotName = "";
        this.createBotStyle = "";
        this.createBotFocusField = 0;
    }
    public synchronized void appendCreateBotInput(String s) {
        if (s == null || s.isEmpty()) return;
        if (createBotFocusField == 0) {
            int curCp = codePointLength(createBotName);
            int addCp = codePointLength(s);
            if (curCp + addCp > CREATE_BOT_NAME_MAX_CP) {
                int allowCp = Math.max(0, CREATE_BOT_NAME_MAX_CP - curCp);
                setStatusNotice(HudI18n.tf("Bot name limit reached (%d chars)", CREATE_BOT_NAME_MAX_CP), STATUS_NOTICE_DURATION_MS);
                if (allowCp == 0) return;
                s = safeCodepointPrefix(s, allowCp);
                if (s.isEmpty()) return;
            }
            createBotName += s;
        } else {
            int curCp = codePointLength(createBotStyle);
            int addCp = codePointLength(s);
            if (curCp + addCp > CREATE_BOT_STYLE_MAX_CP) {
                int allowCp = Math.max(0, CREATE_BOT_STYLE_MAX_CP - curCp);
                setStatusNotice(HudI18n.tf("Bot style prompt limit reached (%d chars)", CREATE_BOT_STYLE_MAX_CP), STATUS_NOTICE_DURATION_MS);
                if (allowCp == 0) return;
                s = safeCodepointPrefix(s, allowCp);
                if (s.isEmpty()) return;
            }
            createBotStyle += s;
        }
    }
    public synchronized void backspaceCreateBotInput() {
        if (createBotFocusField == 0 && !createBotName.isEmpty()) {
            int cp = createBotName.codePointBefore(createBotName.length());
            createBotName = createBotName.substring(0, createBotName.length() - Character.charCount(cp));
        } else if (createBotFocusField == 1 && !createBotStyle.isEmpty()) {
            int cp = createBotStyle.codePointBefore(createBotStyle.length());
            createBotStyle = createBotStyle.substring(0, createBotStyle.length() - Character.charCount(cp));
        }
    }

    // ---- Side-chat quick scratchpad ----
    public synchronized String getSideChatDraft() { return sideChatDraft; }
    public synchronized void setSideChatDraft(String s) { this.sideChatDraft = s == null ? "" : s; }

    // ---- @ quick-mention autocomplete (includes BOTH custom + official personas) ----
    public synchronized int findActiveMentionStart() {
        String beforeCursor = this.inputDraft.substring(0, Math.min(this.cursorPos, this.inputDraft.length()));
        int at = Math.max(beforeCursor.lastIndexOf('@'), beforeCursor.lastIndexOf('\uFF20'));
        if (at < 0) return -1;
        if (at > 0 && !Character.isWhitespace(beforeCursor.charAt(at - 1))) return -1;
        String query = beforeCursor.substring(at + 1);
        if (query.contains(" ") || query.contains("\n")) return -1;
        return at;
    }

    public synchronized List<PersonaItem> getAllPersonas() {
        List<PersonaItem> all = new ArrayList<>();
        synchronized (customPersonas) { all.addAll(customPersonas); }
        synchronized (personas) { all.addAll(personas); }
        return all;
    }

    public synchronized List<PersonaItem> getMentionSuggestions() {
        int at = findActiveMentionStart();
        if (at < 0) return List.of();
        String query = this.inputDraft.substring(at + 1, this.cursorPos).trim().toLowerCase(Locale.ROOT);
        List<PersonaItem> out = new ArrayList<>();
        for (PersonaItem p : getAllPersonas()) {
            if (query.isEmpty()
                    || p.name().toLowerCase(Locale.ROOT).contains(query)
                    || p.id().toLowerCase(Locale.ROOT).contains(query)) {
                out.add(p);
            }
        }
        return out.size() > 6 ? out.subList(0, 6) : out;
    }

    public synchronized int getMentionSelectedIdx() { return mentionSelectedIdx; }
    public synchronized int getClampedMentionSelectedIdx(int size) {
        if (size <= 0) {
            this.mentionSelectedIdx = 0;
            return 0;
        }
        int idx = Math.max(0, Math.min(size - 1, this.mentionSelectedIdx));
        this.mentionSelectedIdx = idx;
        return idx;
    }

    public synchronized void moveMentionSelection(int delta) {
        List<PersonaItem> list = getMentionSuggestions();
        if (list.isEmpty()) {
            this.mentionSelectedIdx = 0;
            return;
        }
        int cur = getClampedMentionSelectedIdx(list.size());
        this.mentionSelectedIdx = (cur + delta + list.size()) % list.size();
    }

    public synchronized boolean applyMentionSuggestion(PersonaItem chosen) {
        if (chosen == null) return false;
        int at = findActiveMentionStart();
        if (at < 0) return false;
        String before = this.inputDraft.substring(0, at);
        String after = this.inputDraft.substring(this.cursorPos);
        String inserted = "@" + chosen.name() + " ";
        String merged = before + inserted + after;
        if (codePointLength(merged) > this.maxQuestionCodepoints) {
            setStatusNotice(HudI18n.tf("Message length limit reached (%d chars)", this.maxQuestionCodepoints), STATUS_NOTICE_DURATION_MS);
            return false;
        }
        this.inputDraft = merged;
        this.cursorPos = before.length() + inserted.length();
        this.allSelected = false;
        this.mentionSelectedIdx = 0;
        return true;
    }

    // ---- V3.0 Agent proactive companion (Protocol v1.3) ----
    public synchronized void applyAgentSync(
            String name,
            boolean isConnected,
            int unread,
            List<AgentTaskItem> tasks,
            List<AgentInboxItem> inbox
    ) {
        if (name != null && !name.isBlank()) this.agentName = name.trim();
        this.agentConnected = isConnected;
        this.agentUnreadCount = Math.max(0, unread);
        this.agentTasks.clear();
        if (tasks != null) this.agentTasks.addAll(tasks);
        this.agentTaskCount = this.agentTasks.size();
        this.agentInbox.clear();
        if (inbox != null) this.agentInbox.addAll(inbox);
        if (this.pendingAgentTaskCreate) {
            this.pendingAgentTaskCreate = false;
            this.pendingAgentTaskCreateAtMs = 0L;
            this.editingTaskId = "";
            resetCreateTaskForm();
            exitAgentCreateToTasks();
            setStatusNotice(HudI18n.t("Scheduled task synced"), STATUS_NOTICE_DURATION_MS);
        }
    }

    public synchronized void applyAgentSync(
            String name,
            boolean isConnected,
            int unread,
            List<AgentTaskItem> tasks,
            List<AgentInboxItem> inbox,
            long serverNowMs,
            long localNowMs
    ) {
        if (serverNowMs > 0L) {
            updateServerClockOffset(serverNowMs, localNowMs);
        }
        applyAgentSync(name, isConnected, unread, tasks, inbox);
    }

    public synchronized void applyAgentPush(
            String inboxId,
            String taskId,
            String title,
            String message,
            String notifyMode,
            long createdAtMs,
            int unreadCountFromServer,
            List<AgentActionOption> actions,
            long nowMs
    ) {
        applyAgentPush(inboxId, taskId, "", title, message, notifyMode, createdAtMs, unreadCountFromServer, actions, 0L, nowMs);
    }

    public synchronized void applyAgentPush(
            String inboxId,
            String taskId,
            String parentTaskId,
            String title,
            String message,
            String notifyMode,
            long createdAtMs,
            int unreadCountFromServer,
            List<AgentActionOption> actions,
            long serverNowMs,
            long nowMs
    ) {
        if (serverNowMs > 0L) {
            updateServerClockOffset(serverNowMs, nowMs);
        }
        String safeTitle = stripVariationSelectors((title == null || title.isBlank()) ? HudI18n.t("Agent Reminder") : title.trim());
        String safeMsg = stripVariationSelectors(message == null ? "" : message.trim());
        String safeMode = (notifyMode == null || notifyMode.isBlank()) ? "TOAST" : notifyMode.trim().toUpperCase(Locale.ROOT);
        List<AgentActionOption> safeActions = (actions == null || actions.isEmpty())
                ? List.of(
                        new AgentActionOption("ACK", HudI18n.t("Got it")),
                        new AgentActionOption("SNOOZE_10M", HudI18n.t("Snooze 10m")),
                        new AgentActionOption("PAUSE_TASK", HudI18n.t("Pause task")))
                : List.copyOf(actions);
        AgentInboxItem item = new AgentInboxItem(
                inboxId, taskId, safeTitle, safeMsg, "UNREAD",
                createdAtMs > 0L ? createdAtMs : nowMs, safeActions, parentTaskId, safeMode);
        synchronized (this.agentInbox) {
            this.agentInbox.removeIf(x -> !item.id().isEmpty() && item.id().equals(x.id()));
            this.agentInbox.add(0, item);
            while (this.agentInbox.size() > 30) {
                this.agentInbox.remove(this.agentInbox.size() - 1);
            }
        }
        this.agentUnreadCount = Math.max(0, unreadCountFromServer);
        this.agentConnected = true;
        if (!this.drawerOpen && "TOAST".equals(safeMode)) {
            ToastNotification incoming = new ToastNotification(
                    item.id(), safeTitle, safeMsg, nowMs, nowMs + TOAST_DURATION_MS);
            if (this.activeToast == null || nowMs > this.activeToast.expiresAtMs()) {
                this.activeToast = incoming;
            } else {
                // Queue concurrent toasts so none are silently overwritten!
                this.toastQueue.addLast(incoming);
            }
        }
    }

    public synchronized ToastNotification getActiveToast(long nowMs) {
        ToastNotification t = this.activeToast;
        if (t != null && nowMs > t.expiresAtMs()) {
            this.activeToast = null;
            t = null;
        }
        if (t == null && !this.toastQueue.isEmpty()) {
            ToastNotification next = this.toastQueue.pollFirst();
            this.activeToast = new ToastNotification(
                    next.inboxId(), next.title(), next.message(), nowMs, nowMs + TOAST_DURATION_MS);
            return this.activeToast;
        }
        return t;
    }

    public synchronized int getQueuedToastCount() {
        return this.toastQueue.size();
    }

    public synchronized void clearActiveToast() {
        this.activeToast = null;
        this.toastQueue.clear();
    }

    /** Smooth fade-in (0..220ms) and fade-out (last 650ms) alpha in [0, 1]. */
    public float getToastAlpha(long nowMs) {
        ToastNotification t = getActiveToast(nowMs);
        if (t == null) return 0.0f;
        long elapsed = Math.max(0L, nowMs - t.createdAtMs());
        long remaining = Math.max(0L, t.expiresAtMs() - nowMs);
        float in = Math.min(1.0f, elapsed / 220.0f);
        float out = Math.min(1.0f, remaining / 650.0f);
        return Math.max(0.0f, Math.min(in, out));
    }

    public synchronized void markAgentReadLocally() {
        this.agentUnreadCount = 0;
        synchronized (this.agentInbox) {
            for (int i = 0; i < this.agentInbox.size(); i++) {
                AgentInboxItem x = this.agentInbox.get(i);
                if (x.isUnread()) {
                    this.agentInbox.set(i, new AgentInboxItem(
                            x.id(), x.taskId(), x.title(), x.message(), "READ", x.createdAtMs(), x.actions(),
                            x.parentTaskId(), x.notifyMode()));
                }
            }
        }
    }

    public synchronized void applyLocalAgentDecision(String inboxId, String decision) {
        if (inboxId == null || inboxId.isBlank()) return;
        String dec = decision == null ? "ACK" : decision.trim().toUpperCase(Locale.ROOT);
        synchronized (this.agentInbox) {
            if ("DELETE_INBOX".equals(dec)) {
                java.util.Iterator<AgentInboxItem> it = this.agentInbox.iterator();
                while (it.hasNext()) {
                    AgentInboxItem x = it.next();
                    if (inboxId.equals(x.id())) {
                        if (x.isUnread() && this.agentUnreadCount > 0) {
                            this.agentUnreadCount--;
                        }
                        it.remove();
                    }
                }
            } else {
                String nextStatus = "SNOOZE_10M".equals(dec) ? "SNOOZED" : "ACKED";
                for (int i = 0; i < this.agentInbox.size(); i++) {
                    AgentInboxItem x = this.agentInbox.get(i);
                    if (inboxId.equals(x.id())) {
                        if (x.isUnread() && this.agentUnreadCount > 0) this.agentUnreadCount--;
                        this.agentInbox.set(i, new AgentInboxItem(
                                x.id(), x.taskId(), x.title(), x.message(), nextStatus, x.createdAtMs(), x.actions(),
                                x.parentTaskId(), x.notifyMode()));
                        if ("PAUSE_TASK".equals(dec) && !x.taskId().isEmpty()) {
                            applyLocalAgentTaskToggle(x.taskId(), false);
                        }
                        break;
                    }
                }
            }
        }
    }

    public synchronized void applyLocalAgentTaskToggle(String taskId, boolean enabled) {
        if (taskId == null || taskId.isBlank()) return;
        synchronized (this.agentTasks) {
            for (int i = 0; i < this.agentTasks.size(); i++) {
                AgentTaskItem t = this.agentTasks.get(i);
                if (taskId.equals(t.id())) {
                    this.agentTasks.set(i, new AgentTaskItem(
                            t.id(), t.title(), t.message(), t.triggerType(), t.scheduleDesc(),
                            t.nextFireEpochMs(), t.nextFireSec(), enabled, t.notifyMode(),
                            t.runCount(), t.lastRunMs(), enabled ? t.lastStatus() : "PAUSED",
                            t.threshold(), t.sustainSec(), t.intervalSec()));
                    break;
                }
            }
        }
    }

    public String getAgentName() { return agentName; }
    public boolean isAgentConnected() { return agentConnected; }
    public int getAgentUnreadCount() { return agentUnreadCount; }
    public int getAgentTaskCount() {
        synchronized (agentTasks) {
            return Math.max(agentTaskCount, agentTasks.size());
        }
    }
    public List<AgentTaskItem> getAgentTasks() { synchronized (agentTasks) { return List.copyOf(agentTasks); } }
    public List<AgentInboxItem> getAgentInbox() { synchronized (agentInbox) { return List.copyOf(agentInbox); } }

    // ---- V3.0 Create-Task form helpers (codepoint-safe) ----
    public synchronized String getTaskTitle() { return taskTitle; }
    public synchronized String getTaskMessage() { return taskMessage; }
    public synchronized String getTaskTriggerType() { return taskTriggerType; }
    public synchronized String getTaskValueInput() { return taskValueInput; }
    public synchronized String getTaskNotifyMode() { return taskNotifyMode; }
    public synchronized int getTaskFocusField() { return taskFocusField; }
    public synchronized void setTaskFocusField(int f) { this.taskFocusField = Math.max(0, Math.min(2, f)); }
    public synchronized void setTaskTriggerType(String trigger) {
        if (trigger == null) return;
        String t = trigger.trim().toUpperCase(Locale.ROOT);
        this.taskTriggerType = t;
        if ("INTERVAL".equals(t)) this.taskValueInput = "30";
        else if ("ONCE_DELAY".equals(t)) this.taskValueInput = "10";
        else if ("DAILY_TIME".equals(t)) this.taskValueInput = "20:00";
        else this.taskValueInput = "";
    }
    public synchronized void setTaskNotifyMode(String mode) {
        if (mode == null) return;
        this.taskNotifyMode = mode.trim().toUpperCase(Locale.ROOT);
    }
    public synchronized void resetCreateTaskForm() {
        this.taskTitle = "";
        this.taskMessage = "";
        this.taskTriggerType = "INTERVAL";
        this.taskValueInput = "30";
        this.taskNotifyMode = "TOAST";
        this.taskFocusField = 0;
    }
    public synchronized void markPendingAgentTaskCreate(boolean pending) {
        this.pendingAgentTaskCreate = pending;
        this.pendingAgentTaskCreateAtMs = pending ? System.currentTimeMillis() : 0L;
    }

    public synchronized void markPendingAgentTaskCreate(boolean pending, long nowMs) {
        this.pendingAgentTaskCreate = pending;
        this.pendingAgentTaskCreateAtMs = pending ? Math.max(1L, nowMs) : 0L;
    }

    public synchronized boolean isPendingAgentTaskCreate() {
        return this.pendingAgentTaskCreate;
    }

    public synchronized String getEditingTaskId() {
        return this.editingTaskId;
    }

    public synchronized boolean isEditingAgentTask() {
        return this.editingTaskId != null && !this.editingTaskId.isEmpty();
    }

    public synchronized void startEditAgentTask(AgentTaskItem task) {
        if (task == null || task.id().isBlank()) return;
        this.editingTaskId = task.id();
        this.taskTitle = task.title();
        this.taskMessage = task.message();
        this.taskTriggerType = task.triggerType();
        this.taskNotifyMode = task.notifyMode();
        this.taskThreshold = task.threshold();
        this.taskSustainSec = task.sustainSec();
        this.taskFocusField = 0;
        if ("DAILY_TIME".equals(task.triggerType())) {
            String desc = task.scheduleDesc();
            this.taskValueInput = (desc != null && desc.matches(".*\\d{2}:\\d{2}.*"))
                    ? desc.replaceAll(".*(\\d{2}:\\d{2}).*", "$1") : "20:00";
        } else if ("WATCHDOG_TPS_LT".equals(task.triggerType())) {
            this.taskValueInput = String.format(Locale.US, "%.1f", task.threshold());
        } else if ("ONCE_DELAY".equals(task.triggerType())) {
            long rem = Math.max(10L, task.nextFireSec());
            this.taskValueInput = rem < 60L ? (rem + "s") : ((rem / 60L) + "m");
        } else if ("INTERVAL".equals(task.triggerType())) {
            int mins = Math.max(1, (task.intervalSec() > 0 ? task.intervalSec() : 1800) / 60);
            this.taskValueInput = String.valueOf(mins);
        } else {
            this.taskValueInput = "";
        }
        setAgentDrawerTab(AgentDrawerTab.CREATE);
    }

    public synchronized void cancelEditAgentTask() {
        this.editingTaskId = "";
        resetCreateTaskForm();
        exitAgentCreateToTasks();
    }

    public synchronized void setTaskTitleDirect(String v) {
        this.taskTitle = safeCodepointPrefix(stripVariationSelectors(v == null ? "" : v), AGENT_TASK_TITLE_MAX_CP);
    }

    public synchronized void setTaskMessageDirect(String v) {
        this.taskMessage = safeCodepointPrefix(stripVariationSelectors(v == null ? "" : v), AGENT_TASK_MESSAGE_MAX_CP);
    }

    public synchronized void setTaskValueInputDirect(String v) {
        this.taskValueInput = v == null ? "" : v.trim();
    }

    /**
     * V4-HUD04 / Carbon P2-03: Strict duration parser supporting explicit seconds (e.g. "30s", "45")
     * and minutes (e.g. "10", "10m", "10"). Returns -1 for invalid/out-of-range input (NO silent fallback!).
     */
    public static int parseTaskIntervalSeconds(String triggerType, String rawInput) {
        if (rawInput == null) return -1;
        String s = rawInput.trim();
        if (s.isEmpty()) return -1;
        String trig = triggerType == null ? "INTERVAL" : triggerType.trim().toUpperCase(Locale.ROOT);
        int minSec = "INTERVAL".equals(trig) ? 60 : 10;
        int maxSec = 86_400;

        String lower = s.toLowerCase(Locale.ROOT);
        boolean isSeconds = false;
        String numPart = lower;
        String secSfx = HudI18nBundles.compat("duration.sec_suffix", "s");
        String minSfxLong = HudI18nBundles.compat("duration.min_suffix_long", "min");
        String minSfxShort = HudI18nBundles.compat("duration.min_suffix_short", "m");
        if (lower.endsWith("sec")) {
            isSeconds = true;
            numPart = lower.substring(0, lower.length() - 3).trim();
        } else if (lower.endsWith("s") || lower.endsWith(secSfx)) {
            isSeconds = true;
            numPart = lower.substring(0, lower.length() - (lower.endsWith("s") ? 1 : secSfx.length())).trim();
        } else if (lower.endsWith("min")) {
            numPart = lower.substring(0, lower.length() - 3).trim();
        } else if (lower.endsWith(minSfxLong)) {
            numPart = lower.substring(0, lower.length() - minSfxLong.length()).trim();
        } else if (lower.endsWith("m") || lower.endsWith(minSfxShort)) {
            numPart = lower.substring(0, lower.length() - (lower.endsWith("m") ? 1 : minSfxShort.length())).trim();
        }
        if (numPart.isEmpty()) return -1;
        for (int i = 0; i < numPart.length(); i++) {
            char c = numPart.charAt(i);
            if (c < '0' || c > '9') return -1;
        }
        try {
            long val = Long.parseLong(numPart);
            long secs = isSeconds ? val : (val * 60L);
            if (secs < minSec || secs > maxSec) return -1;
            return (int) secs;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** V4-HUD04 / Carbon P2-03: Strict HH:mm (00..23:00..59) validator. */
    public static boolean validateDailyHHMM(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.length() != 5 || s.charAt(2) != ':') return false;
        try {
            int hh = Integer.parseInt(s.substring(0, 2));
            int mm = Integer.parseInt(s.substring(3, 5));
            return hh >= 0 && hh <= 23 && mm >= 0 && mm <= 59;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public synchronized void appendTaskInput(String s) {
        if (s == null || s.isEmpty()) return;
        if (taskFocusField == 0) {
            int curCp = codePointLength(taskTitle);
            int allowCp = Math.max(0, AGENT_TASK_TITLE_MAX_CP - curCp);
            if (allowCp > 0) taskTitle += safeCodepointPrefix(s, allowCp);
        } else if (taskFocusField == 1) {
            int curCp = codePointLength(taskMessage);
            int allowCp = Math.max(0, AGENT_TASK_MESSAGE_MAX_CP - curCp);
            if (allowCp > 0) taskMessage += safeCodepointPrefix(s, allowCp);
        } else {
            int maxLen = "DAILY_TIME".equals(taskTriggerType) ? 5 : 6;
            String extraChars = HudI18nBundles.compat("duration.allowed_extra_chars", "");
            String filtered = "DAILY_TIME".equals(taskTriggerType)
                    ? s.replaceAll("[^0-9:]", "")
                    : s.replaceAll("[^0-9sSmM" + java.util.regex.Pattern.quote(extraChars) + "]", "");
            if (!filtered.isEmpty() && taskValueInput.length() < maxLen) {
                int allow = maxLen - taskValueInput.length();
                taskValueInput += filtered.substring(0, Math.min(allow, filtered.length()));
            }
        }
    }
    public synchronized void backspaceTaskInput() {
        if (taskFocusField == 0 && !taskTitle.isEmpty()) {
            int cp = taskTitle.codePointBefore(taskTitle.length());
            taskTitle = taskTitle.substring(0, taskTitle.length() - Character.charCount(cp));
        } else if (taskFocusField == 1 && !taskMessage.isEmpty()) {
            int cp = taskMessage.codePointBefore(taskMessage.length());
            taskMessage = taskMessage.substring(0, taskMessage.length() - Character.charCount(cp));
        } else if (taskFocusField == 2 && !taskValueInput.isEmpty()) {
            taskValueInput = taskValueInput.substring(0, taskValueInput.length() - 1);
        }
    }

    public static String formatRelativeAge(long updatedAtMs, long nowMs) {
        if (updatedAtMs <= 0L || nowMs <= updatedAtMs) return "";
        long sec = (nowMs - updatedAtMs) / 1000L;
        if (sec < 60L) return HudI18n.t("now");
        if (sec < 3600L) return (sec / 60L) + "m";
        if (sec < 86400L) return (sec / 3600L) + "h";
        return (sec / 86400L) + "d";
    }

    // ---- Read-only getters ----
    public boolean isConnected() { return connected; }
    public boolean isBusy() { return busy; }
    public String getActivePersonaId() { return activePersonaId; }
    public String getActivePersonaBadge() { return activePersonaBadge; }
    public String getModelBadge() { return modelBadge; }
    public String getRoleBadge() { return roleBadge; }
    public String getSelectedModel() { return selectedModel; }
    public String getSelectedThinking() { return selectedThinking; }
    public String getActiveModelId() { return selectedModel; }
    public String getActiveModelShortLabel() { return getSelectedModelDisplayLabel(); }
    public String getActiveThinkingEffort() { return selectedThinking; }
    public boolean isOptimisticModelPrefPending() { return optimisticModelPrefPending; }
    public String getMaxThinking() { return maxThinking; }
    public OverviewData getOverview() { return overview; }
    public String getStageText() { return stageText; }
    public float getStageProgress() { return stageProgress; }
    public long getStageElapsedMs() { return stageElapsedMs; }
    public boolean isTracesExpanded() { return tracesExpanded; }
    public void toggleTracesExpanded() { this.tracesExpanded = !this.tracesExpanded; }
    public List<PersonaItem> getPersonas() { synchronized (personas) { return List.copyOf(personas); } }
    public List<PersonaItem> getCustomPersonas() { synchronized (customPersonas) { return List.copyOf(customPersonas); } }
    public List<SessionItem> getSessions() { synchronized (sessions) { return List.copyOf(sessions); } }
    public List<AvailableModelItem> getAvailableModels() { synchronized (availableModels) { return List.copyOf(availableModels); } }
    public synchronized List<FeedEntry> getFeed() {
        List<FeedEntry> bucket = sessionFeeds.get(currentSessionKey());
        return bucket == null ? List.of() : List.copyOf(bucket);
    }
    public synchronized List<FeedEntry> getFeedForSession(String sessionId) {
        String key = (sessionId == null || sessionId.isBlank()) ? DEFAULT_SESSION_BUCKET : sessionId.trim();
        List<FeedEntry> bucket = sessionFeeds.get(key);
        return bucket == null ? List.of() : List.copyOf(bucket);
    }
}
