package net.liuhui.ai.hud;

import java.util.List;
import java.util.Locale;

/**
 * 10-Language HUD Internationalization helper for ChunkHelm HUD v5.7.5 (zero Minecraft imports).
 *
 * <p>Supported languages: {@code en}, {@code zh}, {@code zh_tw}, {@code ja}, {@code ko},
 * {@code de}, {@code fr}, {@code es}, {@code pt_br}, {@code ru} (plus {@link LangMode#AUTO} auto-detect).
 * All non-English strings live in external UTF-8 resource bundles under {@code /lang/*.properties}.
 */
public final class HudI18n {

    public enum LangMode {
        AUTO("auto", "auto", "Auto"),
        EN_US("en_US", "en", "EN"),
        ZH_CN("zh_CN", "zh", HudI18nBundles.compat("selector.zh_CN", "ZH")),
        ZH_TW("zh_tw", "zh_tw", HudI18nBundles.compat("selector.zh_tw", "ZH-TW")),
        JA("ja", "ja", HudI18nBundles.compat("selector.ja", "JA")),
        KO("ko", "ko", HudI18nBundles.compat("selector.ko", "KO")),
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
    private static volatile String serverForcedLang = null;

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

    public static String getServerForcedLang() {
        return serverForcedLang;
    }

    public static void setServerForcedLang(String langCode) {
        if (langCode == null || langCode.isBlank()) {
            serverForcedLang = null;
        } else {
            serverForcedLang = mapClientLocaleToBundleCode(langCode);
        }
    }

    public static void clearServerForcedLang() {
        serverForcedLang = null;
    }

    public static void resetForTest() {
        mode = LangMode.AUTO;
        detectedClientLang = "";
        serverForcedLang = null;
    }

    /**
     * Resolves the active 10-language bundle code ({@code en}, {@code zh}, {@code zh_tw}, {@code ja}, {@code ko},
     * {@code de}, {@code fr}, {@code es}, {@code pt_br}, {@code ru}).
     * Precedence (V5.7.5 R3): explicit user manual selection ({@code mode != AUTO}) -> server-forced language -> detected client locale.
     */
    public static String effectiveBundleCode() {
        LangMode cur = mode;
        if (cur != LangMode.AUTO) return cur.bundleCode();
        String forced = serverForcedLang;
        if (forced != null && !forced.isBlank()) return forced;
        return mapClientLocaleToBundleCode(detectedClientLang);
    }

    /** Maps any Minecraft client locale code (e.g. {@code en_us}, {@code zh_tw}, {@code ja_jp}) to one of the 10 canonical bundle codes. */
    public static String mapClientLocaleToBundleCode(String rawLocale) {
        if (rawLocale == null || rawLocale.isBlank()) return "en";
        String norm = rawLocale.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        if (norm.equals("zh_tw") || norm.equals("zh_hk") || norm.equals("zh_mo")
                || norm.startsWith("zh_tw_") || norm.startsWith("zh_hk_") || norm.startsWith("zh_mo_")
                || norm.startsWith("zh_hant")) {
            return "zh_tw";
        }
        if (norm.startsWith("zh")) return "zh";
        if (norm.startsWith("ja")) return "ja";
        if (norm.startsWith("ko")) return "ko";
        if (norm.startsWith("de")) return "de";
        if (norm.startsWith("fr")) return "fr";
        if (norm.startsWith("es")) return "es";
        if (norm.startsWith("pt")) return "pt_br";
        if (norm.startsWith("ru")) return "ru";
        return "en";
    }

    public static LangMode effectiveLang() {
        String code = effectiveBundleCode();
        return switch (code) {
            case "zh" -> LangMode.ZH_CN;
            case "zh_tw" -> LangMode.ZH_TW;
            case "ja" -> LangMode.JA;
            case "ko" -> LangMode.KO;
            case "de" -> LangMode.DE;
            case "fr" -> LangMode.FR;
            case "es" -> LangMode.ES;
            case "pt_br" -> LangMode.PT_BR;
            case "ru" -> LangMode.RU;
            default -> LangMode.EN_US;
        };
    }

    public static String effectiveCode() {
        return effectiveLang().wire();
    }

    public static boolean isZh() {
        String code = effectiveBundleCode();
        return "zh".equals(code) || "zh_tw".equals(code);
    }

    /** Translates a fixed UI bundle key in the active language with automatic English fallback. */
    public static String tr(String key) {
        return HudI18nBundles.get(effectiveBundleCode(), key);
    }

    /** Formats a fixed UI bundle key in the active language using {@link String#format(Locale, String, Object...)}. */
    public static String tr(String key, Object... args) {
        String tmpl = tr(key);
        if (args == null || args.length == 0) return tmpl;
        try {
            return String.format(Locale.ROOT, tmpl, args);
        } catch (Exception ignored) {
            return tmpl;
        }
    }

    /**
     * Resolves an English UI text via the 10-language bundle index and external {@code /lang/t_zh.properties}
     * resource table (zero Chinese literals in Java source).
     */
    public static String t(String en) {
        if (en == null) return "";
        String code = effectiveBundleCode();
        if (!"en".equals(code)) {
            String bundleHit = HudI18nBundles.lookupByEnglish(code, en);
            if (bundleHit != null && !bundleHit.isEmpty()) {
                return bundleHit;
            }
            if ("zh".equals(code) || "zh_tw".equals(code)) {
                String zhHit = HudI18nBundles.lookupInlineZh(en);
                if (zhHit != null && !zhHit.isEmpty()) {
                    return zhHit;
                }
            }
        }
        return en;
    }

    /** Formats a localized template looked up via {@link #t(String)}. */
    public static String tf(String enFmt, Object... args) {
        String tmpl = t(enFmt);
        if (args == null || args.length == 0) return tmpl;
        try {
            return String.format(Locale.ROOT, tmpl, args);
        } catch (Exception ignored) {
            return tmpl;
        }
    }

    /**
     * Backward-compatible bilingual helper: checks the 10-language bundle index first so all 10 languages
     * resolve automatically; falls back to {@code zh} for Simplified Chinese and {@code en} otherwise.
     */
    public static String t(String en, String zh) {
        String code = effectiveBundleCode();
        if (!"en".equals(code)) {
            String bundleHit = HudI18nBundles.lookupByEnglish(code, en);
            if (bundleHit != null && !bundleHit.isEmpty()) {
                return bundleHit;
            }
            if ("zh".equals(code)) {
                return zh != null ? zh : en;
            }
            if ("zh_tw".equals(code)) {
                String zhHit = HudI18nBundles.lookupInlineZh(en);
                return (zhHit != null && !zhHit.isEmpty()) ? zhHit : (zh != null ? zh : en);
            }
        }
        return en;
    }

    public static String brandTitle() {
        return tr("brand.title");
    }

    public static String defaultPersonaBadge() {
        return tr("persona.default_badge");
    }

    public static String langToggleLabel() {
        return langToggleLabel(mode);
    }

    public static String langToggleLabel(LangMode m) {
        if (m == null) return "Auto";
        if (m == LangMode.AUTO) {
            return "Auto (" + effectiveLang().selectorLabel() + ")";
        }
        return m.selectorLabel();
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
        String trim = level.trim();
        String low = trim.toLowerCase(Locale.ROOT);
        if ("auto".equals(low) || HudI18nBundles.compatList("thinking.auto_aliases").contains(trim)) return tr("thinking.auto");
        if ("low".equals(low) || HudI18nBundles.compatList("thinking.low_aliases").contains(trim)) return tr("thinking.low");
        if ("medium".equals(low) || "med".equals(low) || HudI18nBundles.compatList("thinking.medium_aliases").contains(trim)) return tr("thinking.medium");
        if ("high".equals(low) || HudI18nBundles.compatList("thinking.high_aliases").contains(trim)) return tr("thinking.high");
        if ("xhigh".equals(low) || "max".equals(low) || HudI18nBundles.compatList("thinking.xhigh_aliases").contains(trim)) return tr("thinking.xhigh");
        if ("fixed".equals(low) || HudI18nBundles.compatList("thinking.fixed_aliases").contains(trim)) return tr("thinking.fixed");
        return level;
    }

    public static String localizeRoleBadge(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) return tr("role.player");
        String trim = rawRole.trim();
        if ("Player".equals(trim) || HudI18nBundles.compatList("role.player_aliases").contains(trim)) return tr("role.player");
        if ("Junior Builder".equals(trim) || HudI18nBundles.compatList("role.junior_aliases").contains(trim)) return tr("role.junior_builder");
        if ("Senior Builder".equals(trim) || HudI18nBundles.compatList("role.senior_aliases").contains(trim)) return tr("role.senior_builder");
        if ("Admin".equals(trim) || HudI18nBundles.compatList("role.admin_aliases").contains(trim)) return tr("role.admin");
        if ("Owner".equals(trim) || HudI18nBundles.compatList("role.owner_aliases").contains(trim)) return tr("role.owner");
        return rawRole;
    }

    public static String localizeModelBadge(String rawBadge) {
        if (rawBadge == null || rawBadge.isBlank()) return tr("model.default_badge");
        if (effectiveLang() == LangMode.ZH_CN) return rawBadge;
        return rawBadge
                .replace(HudI18nBundles.compat("badge.replace.auto", "Auto"), tr("thinking.auto"))
                .replace(HudI18nBundles.compat("badge.replace.fixed_long", "Fixed"), tr("thinking.fixed"))
                .replace(HudI18nBundles.compat("badge.replace.fixed", "Fixed"), tr("thinking.fixed"))
                .replace(HudI18nBundles.compat("badge.replace.xhigh1", "XHigh"), tr("thinking.xhigh"))
                .replace(HudI18nBundles.compat("badge.replace.xhigh2", "XHigh"), tr("thinking.xhigh"))
                .replace(HudI18nBundles.compat("badge.replace.dot_low", "· Low"), "· " + tr("thinking.low"))
                .replace(HudI18nBundles.compat("badge.replace.dot_medium", "· Medium"), "· " + tr("thinking.medium"))
                .replace(HudI18nBundles.compat("badge.replace.dot_high", "· High"), "· " + tr("thinking.high"))
                .replace(HudI18nBundles.compat("badge.replace.low", "Low"), tr("thinking.low"))
                .replace(HudI18nBundles.compat("badge.replace.medium", "Medium"), tr("thinking.medium"))
                .replace(HudI18nBundles.compat("badge.replace.high", "High"), tr("thinking.high"));
    }

    public static String localizeAgentName(String rawName) {
        if (rawName == null || rawName.isBlank()) return tr("agent.default_name");
        String trimmed = rawName.trim();
        String sfx = HudI18nBundles.compat("agent.legacy_suffix", "");
        if ("ChunkHelm Agent".equals(trimmed)
                || HudI18nBundles.compatList("agent.legacy_names").contains(trimmed)
                || (!sfx.isEmpty() && trimmed.endsWith(sfx))) {
            return tr("agent.default_name");
        }
        return rawName;
    }

    public static String localizePersonaBadge(String rawBadge) {
        if (rawBadge == null || rawBadge.isBlank()) return defaultPersonaBadge();
        for (String m : HudI18nBundles.compatList("persona.system_markers")) {
            if (rawBadge.contains(m)) return tr("persona.system");
        }
        for (String m : HudI18nBundles.compatList("persona.legacy_markers")) {
            if (rawBadge.contains(m)) return defaultPersonaBadge();
        }
        return rawBadge;
    }

    public static String localizeWorldName(String rawWorld) {
        if (rawWorld == null || rawWorld.isBlank()
                || HudI18nBundles.compatList("world.unknown_aliases").contains(rawWorld.trim())) {
            return tr("world.unknown");
        }
        String trim = rawWorld.trim();
        if ("Overworld".equals(trim) || HudI18nBundles.compatList("world.overworld_aliases").contains(trim)) return tr("world.overworld");
        if ("The Nether".equals(trim) || HudI18nBundles.compatList("world.nether_aliases").contains(trim)) return tr("world.nether");
        if ("The End".equals(trim) || HudI18nBundles.compatList("world.end_aliases").contains(trim)) return tr("world.end");
        return rawWorld;
    }

    public static String localizePlotOrRes(String raw) {
        if (raw == null || raw.isBlank() || "Unclaimed".equals(raw.trim())
                || HudI18nBundles.compatList("plot.unclaimed_aliases").contains(raw.trim())) {
            return tr("plot.unclaimed");
        }
        return raw;
    }
}
