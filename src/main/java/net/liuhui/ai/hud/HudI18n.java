package net.liuhui.ai.hud;

import java.util.List;
import java.util.Locale;

/**
 * 10-Language HUD Internationalization helper for ChunkHelm HUD v5.7.3 (zero Minecraft imports).
 *
 * <p>Supported languages: {@code en}, {@code zh}, {@code zh_tw}, {@code ja}, {@code ko},
 * {@code de}, {@code fr}, {@code es}, {@code pt_br}, {@code ru} (plus {@link LangMode#AUTO} auto-detect).
 */
public final class HudI18n {

    public enum LangMode {
        AUTO("auto", "auto", "Auto"),
        EN_US("en_US", "en", "EN"),
        ZH_CN("zh_CN", "zh", "简体"),
        ZH_TW("zh_tw", "zh_tw", "繁體"),
        JA("ja", "ja", "日本語"),
        KO("ko", "ko", "한국어"),
        DE("de", "de", "DE"),
        FR("fr", "fr", "FR"),
        ES("es", "es", "ES"),
        PT_BR("pt_br", "pt_br", "PT-BR"),
        RU("ru", "ru", "RU");

        private final String wire;
        private final String bundleCode;
        private final String selectorLabel;

        LangMode(String wire, String bundleCode, String selectorLabel) {
            this.wire = wire;
            this.bundleCode = bundleCode;
            this.selectorLabel = selectorLabel;
        }

        public String wire() {
            return wire;
        }

        public String bundleCode() {
            return bundleCode;
        }

        public String selectorLabel() {
            return selectorLabel;
        }

        public static LangMode parse(String raw) {
            if (raw == null || raw.isBlank()) return AUTO;
            String norm = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
            if ("auto".equals(norm)) return AUTO;
            if (norm.equals("zh_tw") || norm.equals("zh_hk") || norm.equals("zh_mo")
                    || norm.startsWith("zh_tw_") || norm.startsWith("zh_hk_") || norm.startsWith("zh_mo_")
                    || norm.startsWith("zh_hant")) {
                return ZH_TW;
            }
            if (norm.startsWith("zh")) return ZH_CN;
            if (norm.startsWith("en")) return EN_US;
            if (norm.startsWith("ja")) return JA;
            if (norm.startsWith("ko")) return KO;
            if (norm.startsWith("de")) return DE;
            if (norm.startsWith("fr")) return FR;
            if (norm.startsWith("es")) return ES;
            if (norm.startsWith("pt")) return PT_BR;
            if (norm.startsWith("ru")) return RU;
            return AUTO;
        }

        public LangMode next() {
            LangMode[] vals = values();
            return vals[(this.ordinal() + 1) % vals.length];
        }
    }

    public static final List<String> SUPPORTED_BUNDLE_CODES = HudI18nBundles.SUPPORTED_LANGS;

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

    /** Maps a Minecraft client language code to one of the 10 concrete {@link LangMode} values (never AUTO). */
    public static LangMode mapClientLocale(String mcLangCode) {
        if (mcLangCode == null || mcLangCode.isBlank()) return LangMode.EN_US;
        String norm = mcLangCode.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        if (norm.equals("zh_tw") || norm.equals("zh_hk") || norm.equals("zh_mo")
                || norm.startsWith("zh_tw_") || norm.startsWith("zh_hk_") || norm.startsWith("zh_mo_")
                || norm.startsWith("zh_hant")) {
            return LangMode.ZH_TW;
        }
        if (norm.startsWith("zh")) return LangMode.ZH_CN;
        if (norm.startsWith("ja")) return LangMode.JA;
        if (norm.startsWith("ko")) return LangMode.KO;
        if (norm.startsWith("de")) return LangMode.DE;
        if (norm.startsWith("fr")) return LangMode.FR;
        if (norm.startsWith("es")) return LangMode.ES;
        if (norm.startsWith("pt")) return LangMode.PT_BR;
        if (norm.startsWith("ru")) return LangMode.RU;
        return LangMode.EN_US;
    }

    /** Resolves active concrete language (never AUTO). */
    public static LangMode effectiveLang() {
        LangMode m = mode;
        if (m != null && m != LangMode.AUTO) return m;
        return mapClientLocale(detectedClientLang);
    }

    /** Active canonical 10-language bundle code: en, zh, zh_tw, ja, ko, de, fr, es, pt_br, or ru. */
    public static String effectiveBundleCode() {
        return effectiveLang().bundleCode();
    }

    /** Wire code for effective language (preserves en_US / zh_CN compatibility). */
    public static String effectiveCode() {
        return effectiveLang().wire();
    }

    /** True when Simplified or Traditional Chinese UI is currently active. */
    public static boolean isZh() {
        LangMode eff = effectiveLang();
        return eff == LangMode.ZH_CN || eff == LangMode.ZH_TW;
    }

    /** Looks up a fixed UI bundle key in the active 10-language bundle with clean English fallback. */
    public static String tr(String key) {
        return HudI18nBundles.get(effectiveBundleCode(), key);
    }

    public static String tr(String key, Object... args) {
        String tmpl = HudI18nBundles.get(effectiveBundleCode(), key);
        if (args == null || args.length == 0) return tmpl;
        try {
            return String.format(Locale.US, tmpl, args);
        } catch (Exception ignored) {
            return tmpl;
        }
    }

    /**
     * Inline selector: returns exact 10-language bundle translation when present for {@code en},
     * {@code zh} for Simplified Chinese, or clean English fallback.
     */
    public static String t(String en, String zh) {
        LangMode eff = effectiveLang();
        if (eff == LangMode.EN_US) return en;
        if (eff == LangMode.ZH_CN) return zh;
        String translated = HudI18nBundles.lookupByEnglish(eff.bundleCode(), en);
        if (translated != null && !translated.isEmpty()) return translated;
        return en;
    }

    public static String brandTitle() {
        return tr("brand.title");
    }

    public static String defaultPersonaBadge() {
        return tr("persona.default_badge");
    }

    public static String langToggleLabel(LangMode m) {
        return (m != null ? m : LangMode.AUTO).selectorLabel();
    }

    public static String modeLabel(HarnessHudState.UiMode uiMode) {
        if (uiMode == null) return tr("mode.chat");
        return switch (uiMode) {
            case CHAT -> tr("mode.chat");
            case AGENT -> tr("mode.agent");
            case HARNESS -> tr("mode.harness");
            case EPHEMERAL -> tr("mode.ephemeral");
        };
    }

    public static String modeShortLabel(HarnessHudState.UiMode uiMode) {
        if (uiMode == null) return tr("mode.chat");
        return switch (uiMode) {
            case CHAT -> tr("mode.chat");
            case AGENT -> tr("mode.short.agent");
            case HARNESS -> tr("mode.harness");
            case EPHEMERAL -> tr("mode.short.ephemeral");
        };
    }

    public static String thinkingLabel(String level) {
        if (level == null || level.isBlank()) return tr("thinking.low");
        return switch (level.trim().toLowerCase(Locale.ROOT)) {
            case "auto", "自动" -> tr("thinking.auto");
            case "low", "低" -> tr("thinking.low");
            case "medium", "med", "中" -> tr("thinking.medium");
            case "high", "高" -> tr("thinking.high");
            case "xhigh", "max", "极高", "超高" -> tr("thinking.xhigh");
            case "fixed", "固定", "固定推理" -> tr("thinking.fixed");
            default -> level;
        };
    }

    public static String localizeRoleBadge(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) return tr("role.player");
        return switch (rawRole.trim()) {
            case "玩家", "普通玩家", "市民", "Player" -> tr("role.player");
            case "初级建筑师", "普通建筑师", "建筑师", "Junior Builder" -> tr("role.junior_builder");
            case "高级建筑师", "Senior Builder" -> tr("role.senior_builder");
            case "管理员", "管理", "Admin" -> tr("role.admin");
            case "服主", "Owner" -> tr("role.owner");
            default -> rawRole;
        };
    }

    public static String localizeModelBadge(String rawBadge) {
        if (rawBadge == null || rawBadge.isBlank()) return tr("model.default_badge");
        if (effectiveLang() == LangMode.ZH_CN) return rawBadge;
        return rawBadge
                .replace("自动", tr("thinking.auto"))
                .replace("固定推理", tr("thinking.fixed"))
                .replace("固定", tr("thinking.fixed"))
                .replace("极高", tr("thinking.xhigh"))
                .replace("超高", tr("thinking.xhigh"))
                .replace("· 低", "· " + tr("thinking.low"))
                .replace("· 中", "· " + tr("thinking.medium"))
                .replace("· 高", "· " + tr("thinking.high"))
                .replace("低", tr("thinking.low"))
                .replace("中", tr("thinking.medium"))
                .replace("高", tr("thinking.high"));
    }

    public static String localizeAgentName(String rawName) {
        if (rawName == null || rawName.isBlank()) return tr("agent.default_name");
        String trimmed = rawName.trim();
        if ("流徽驻守代理".equals(trimmed) || "ChunkHelm 驻守代理".equals(trimmed) || "ChunkHelm Agent".equals(trimmed)) {
            return tr("agent.default_name");
        }
        return rawName;
    }

    public static String localizePersonaBadge(String rawBadge) {
        if (rawBadge == null || rawBadge.isBlank()) return defaultPersonaBadge();
        if (rawBadge.contains("系统提示")) {
            return tr("persona.system");
        }
        if (rawBadge.contains("流徽助手")) {
            return defaultPersonaBadge();
        }
        return rawBadge;
    }

    public static String localizeWorldName(String rawWorld) {
        if (rawWorld == null || rawWorld.isBlank() || "未知世界".equals(rawWorld.trim())) {
            return tr("world.unknown");
        }
        return switch (rawWorld.trim()) {
            case "主世界", "Overworld" -> tr("world.overworld");
            case "下界", "The Nether" -> tr("world.nether");
            case "末地", "The End" -> tr("world.end");
            default -> rawWorld;
        };
    }

    public static String localizePlotOrRes(String raw) {
        if (raw == null || raw.isBlank() || "无保护区".equals(raw.trim()) || "Unclaimed".equals(raw.trim())) {
            return tr("plot.unclaimed");
        }
        return raw;
    }
}
