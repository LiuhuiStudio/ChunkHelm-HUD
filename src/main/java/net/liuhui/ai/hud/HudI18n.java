package net.liuhui.ai.hud;

import java.util.Locale;

/**
 * Bilingual (en_US / zh_CN) HUD Internationalization helper for ChunkHelm HUD v5.7.2 (zero Minecraft imports).
 *
 * <ul>
 *   <li>{@link LangMode#AUTO} (default): inspects Minecraft client language code
 *       ({@code zh_*} -> Chinese {@code zh_CN}; ALL other client languages -> native English {@code en_US}).</li>
 *   <li>{@link LangMode#EN_US}: forces 100% English UI (even on a Chinese OS / Chinese MC client, e.g. for screenshots).</li>
 *   <li>{@link LangMode#ZH_CN}: forces 100% Simplified Chinese UI.</li>
 * </ul>
 */
public final class HudI18n {

    public enum LangMode {
        AUTO("auto"),
        EN_US("en_US"),
        ZH_CN("zh_CN");

        private final String wire;

        LangMode(String wire) {
            this.wire = wire;
        }

        public String wire() {
            return wire;
        }

        public static LangMode parse(String raw) {
            if (raw == null || raw.isBlank()) return AUTO;
            String norm = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
            if ("auto".equals(norm)) return AUTO;
            if (norm.startsWith("zh")) return ZH_CN;
            if (norm.startsWith("en")) return EN_US;
            return AUTO;
        }

        public LangMode next() {
            return switch (this) {
                case AUTO -> EN_US;
                case EN_US -> ZH_CN;
                case ZH_CN -> AUTO;
            };
        }
    }

    private static volatile LangMode mode = LangMode.AUTO;
    private static volatile String detectedClientLang = "";

    private HudI18n() {}

    public static LangMode getMode() {
        return mode;
    }

    public static void setMode(LangMode newMode) {
        mode = newMode != null ? newMode : LangMode.AUTO;
    }

    public static void setMode(String rawMode) {
        mode = LangMode.parse(rawMode);
    }

    public static String getDetectedClientLang() {
        return detectedClientLang;
    }

    public static void setDetectedClientLang(String mcLangCode) {
        detectedClientLang = mcLangCode == null ? "" : mcLangCode.trim().toLowerCase(Locale.ROOT);
    }

    public static void resetForTest() {
        mode = LangMode.AUTO;
        detectedClientLang = "";
    }

    /** True when Simplified Chinese UI is currently active; false means native English (en_US). */
    public static boolean isZh() {
        LangMode m = mode;
        if (m == LangMode.ZH_CN) return true;
        if (m == LangMode.EN_US) return false;
        String cli = detectedClientLang;
        return cli != null && cli.startsWith("zh");
    }

    public static String effectiveCode() {
        return isZh() ? "zh_CN" : "en_US";
    }

    /** Inline bilingual selector: returns {@code zh} when Chinese is active, {@code en} when English is active. */
    public static String t(String en, String zh) {
        return isZh() ? zh : en;
    }

    public static String brandTitle() {
        return t("ChunkHelm", "ChunkHelm · 流徽助手");
    }

    public static String langToggleLabel(LangMode m) {
        return switch (m != null ? m : LangMode.AUTO) {
            case AUTO -> "Auto";
            case EN_US -> "EN";
            case ZH_CN -> "中文";
        };
    }

    public static String modeLabel(HarnessHudState.UiMode uiMode) {
        if (uiMode == null) return t("Chat", "对话");
        return switch (uiMode) {
            case CHAT -> t("Chat", "对话");
            case AGENT -> t("Personal Agent", "私人代理");
            case HARNESS -> t("Ops Harness", "工程台");
            case EPHEMERAL -> t("Ephemeral", "无痕会话");
        };
    }

    public static String modeShortLabel(HarnessHudState.UiMode uiMode) {
        if (uiMode == null) return t("Chat", "对话");
        return switch (uiMode) {
            case CHAT -> t("Chat", "对话");
            case AGENT -> t("Agent", "代理");
            case HARNESS -> t("Harness", "工程台");
            case EPHEMERAL -> t("Ephemeral", "无痕");
        };
    }

    public static String thinkingLabel(String level) {
        if (level == null || level.isBlank()) return t("Low", "低");
        return switch (level.trim().toLowerCase(Locale.ROOT)) {
            case "auto", "自动" -> t("Auto", "自动");
            case "low", "低" -> t("Low", "低");
            case "medium", "med", "中" -> t("Medium", "中");
            case "high", "高" -> t("High", "高");
            case "xhigh", "max", "极高", "超高" -> t("XHigh", "极高");
            case "fixed", "固定", "固定推理" -> t("Fixed", "固定");
            default -> level;
        };
    }

    public static String localizeRoleBadge(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) return t("Player", "玩家");
        if (isZh()) return rawRole;
        return switch (rawRole.trim()) {
            case "玩家", "普通玩家", "市民" -> "Player";
            case "初级建筑师", "普通建筑师", "建筑师" -> "Junior Builder";
            case "高级建筑师" -> "Senior Builder";
            case "管理员", "管理" -> "Admin";
            case "服主" -> "Owner";
            default -> rawRole;
        };
    }

    public static String localizeModelBadge(String rawBadge) {
        if (rawBadge == null || rawBadge.isBlank()) return t("Auto · Low", "自动 · 低");
        if (isZh()) return rawBadge;
        String out = rawBadge
                .replace("自动", "Auto")
                .replace("固定推理", "Fixed")
                .replace("固定", "Fixed")
                .replace("极高", "XHigh")
                .replace("超高", "XHigh")
                .replace("· 低", "· Low")
                .replace("· 中", "· Medium")
                .replace("· 高", "· High")
                .replace("低", "Low")
                .replace("中", "Medium")
                .replace("高", "High");
        return out;
    }

    public static String localizeAgentName(String rawName) {
        if (rawName == null || rawName.isBlank()) return t("ChunkHelm Agent", "ChunkHelm 驻守代理");
        if (!isZh() && ("流徽驻守代理".equals(rawName.trim()) || "ChunkHelm 驻守代理".equals(rawName.trim()))) {
            return "ChunkHelm Agent";
        }
        return rawName;
    }

    public static String localizePersonaBadge(String rawBadge) {
        if (rawBadge == null || rawBadge.isBlank()) return t("✦ ChunkHelm", "✦ ChunkHelm 助手");
        if (!isZh() && (rawBadge.contains("流徽助手") || rawBadge.contains("系统提示"))) {
            return rawBadge.contains("系统提示") ? "System" : "✦ ChunkHelm";
        }
        return rawBadge;
    }

    public static String localizeWorldName(String rawWorld) {
        if (rawWorld == null || rawWorld.isBlank() || "未知世界".equals(rawWorld.trim())) {
            return t("Unknown World", "未知世界");
        }
        if (!isZh()) {
            return switch (rawWorld.trim()) {
                case "主世界" -> "Overworld";
                case "下界" -> "The Nether";
                case "末地" -> "The End";
                default -> rawWorld;
            };
        }
        return rawWorld;
    }

    public static String localizePlotOrRes(String raw) {
        if (raw == null || raw.isBlank() || "无保护区".equals(raw.trim())) {
            return t("Unclaimed", "无保护区");
        }
        return raw;
    }
}
