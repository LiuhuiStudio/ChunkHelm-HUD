package net.liuhui.ai.hud;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 10-Language Fixed UI Bundles loader for ChunkHelm Companion HUD v5.7.5 (zero Minecraft imports).
 * Loads UTF-8 resource bundles from {@code /lang/<locale>.properties}, {@code /lang/t_zh.properties},
 * and {@code /lang/compat_maps.properties} with automatic English fallback.
 * Every character is strictly BMP (<= U+FFFF) and verified against the Dear ImGui 9-script font atlas.
 */
public final class HudI18nBundles {

    public static final List<String> SUPPORTED_LANGS = List.of(
            "en", "zh", "zh_tw", "ja", "ko", "de", "fr", "es", "pt_br", "ru"
    );

    private static final Map<String, Map<String, String>> BUNDLES = loadAllBundles();
    private static final Map<String, String> EN_TEXT_TO_KEY = buildReverseEnglishIndex(BUNDLES.get("en"));
    private static final Map<String, String> INLINE_ZH_MAP = loadResourceProps("/lang/t_zh.properties");
    private static final Map<String, String> COMPAT_MAPS = loadResourceProps("/lang/compat_maps.properties");

    private HudI18nBundles() {}

    public static Map<String, Map<String, String>> allBundles() {
        return BUNDLES;
    }

    public static Map<String, String> bundle(String langCode) {
        if (langCode == null) return BUNDLES.get("en");
        Map<String, String> found = BUNDLES.get(langCode.toLowerCase(Locale.ROOT));
        return found != null ? found : BUNDLES.get("en");
    }

    public static Set<String> allKeys() {
        return BUNDLES.get("en").keySet();
    }

    public static String get(String langCode, String key) {
        if (key == null) return "";
        Map<String, String> b = bundle(langCode);
        String val = b.get(key);
        if (val != null && !val.isEmpty()) return val;
        String en = BUNDLES.get("en").get(key);
        return en != null ? en : key;
    }

    /** Looks up a localized string by its exact English UI text across all 10 bundles. */
    public static String lookupByEnglish(String langCode, String enText) {
        if (enText == null || langCode == null) return null;
        String key = EN_TEXT_TO_KEY.get(enText);
        if (key == null) return null;
        Map<String, String> b = BUNDLES.get(langCode.toLowerCase(Locale.ROOT));
        if (b == null) return null;
        String val = b.get(key);
        return (val != null && !val.isEmpty()) ? val : null;
    }

    /** Looks up an inline English -> Simplified Chinese translation from {@code /lang/t_zh.properties}. */
    public static String lookupInlineZh(String enText) {
        if (enText == null) return null;
        return INLINE_ZH_MAP.get(enText);
    }

    /** Reads a compatibility lookup value from {@code /lang/compat_maps.properties}. */
    public static String compat(String key, String fallback) {
        if (key == null) return fallback;
        String v = COMPAT_MAPS.get(key);
        return (v != null && !v.isEmpty()) ? v : fallback;
    }

    /** Reads a pipe-separated alias list from {@code /lang/compat_maps.properties}. */
    public static List<String> compatList(String key) {
        String raw = COMPAT_MAPS.get(key);
        if (raw == null || raw.isBlank()) return List.of();
        String[] parts = raw.split("\\|");
        List<String> out = new ArrayList<>(parts.length);
        for (String p : parts) {
            if (!p.isEmpty()) out.add(p);
        }
        return List.copyOf(out);
    }

    private static Map<String, Map<String, String>> loadAllBundles() {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        for (String lang : SUPPORTED_LANGS) {
            out.put(lang, loadResourceProps("/lang/" + lang + ".properties"));
        }
        return Collections.unmodifiableMap(out);
    }

    private static Map<String, String> loadResourceProps(String resourcePath) {
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        try (InputStream in = HudI18nBundles.class.getResourceAsStream(resourcePath)) {
            if (in != null) {
                Properties props = new Properties();
                try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
                for (String name : props.stringPropertyNames()) {
                    map.put(name, props.getProperty(name, ""));
                }
            }
        } catch (Exception ignored) {
        }
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> buildReverseEnglishIndex(Map<String, String> enMap) {
        Map<String, String> rev = new HashMap<>();
        if (enMap != null) {
            for (Map.Entry<String, String> e : enMap.entrySet()) {
                rev.putIfAbsent(e.getValue(), e.getKey());
            }
        }
        return Collections.unmodifiableMap(rev);
    }
}
