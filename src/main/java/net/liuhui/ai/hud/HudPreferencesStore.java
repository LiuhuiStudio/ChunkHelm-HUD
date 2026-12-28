package net.liuhui.ai.hud;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Pure-Java persistent local preferences store for LiuhuiAI HUD V4.0 (zero Minecraft imports).
 * Persists global vector {@code uiScale} (0.75..1.80, migrating from legacy {@code fontScale}),
 * {@code useImGui} (Dear ImGui desktop studio vs Classic MC Screen fallback),
 * {@code chatFontScale}, {@code fullscreenMode}, {@code rightRailOpen},
 * {@code historyDrawerOpen}, {@code soundEnabled}, and {@code autoFallback} atomically.
 */
public final class HudPreferencesStore {

    public static final float MIN_FONT_SCALE = 0.75f;
    public static final float MAX_FONT_SCALE = 1.75f;
    public static final float MIN_UI_SCALE = 0.75f;
    public static final float MAX_UI_SCALE = 1.80f;
    public static final float DEFAULT_UI_SCALE = 0.95f;

    public record Preferences(
            float chatFontScale,
            boolean fullscreenMode,
            boolean rightRailOpen,
            boolean soundEnabled,
            boolean autoFallback,
            float uiScale,
            boolean historyDrawerOpen,
            boolean useImGui,
            String customAgentAvatarPath,
            String language,
            boolean pinnedMiniHud
    ) {
        public Preferences {
            if (!Float.isFinite(chatFontScale)) {
                chatFontScale = 1.00f;
            }
            chatFontScale = Math.max(MIN_FONT_SCALE, Math.min(MAX_FONT_SCALE, chatFontScale));
            if (!Float.isFinite(uiScale)) {
                uiScale = DEFAULT_UI_SCALE;
            }
            uiScale = Math.max(MIN_UI_SCALE, Math.min(MAX_UI_SCALE, uiScale));
            customAgentAvatarPath = customAgentAvatarPath == null ? "" : customAgentAvatarPath.trim();
            language = HudI18n.LangMode.parse(language).wire();
        }

        /** Backwards-compatible 10-arg constructor preserving V5.7.2-V5.7.5 callers & tests. */
        public Preferences(
                float chatFontScale,
                boolean fullscreenMode,
                boolean rightRailOpen,
                boolean soundEnabled,
                boolean autoFallback,
                float uiScale,
                boolean historyDrawerOpen,
                boolean useImGui,
                String customAgentAvatarPath,
                String language
        ) {
            this(chatFontScale, fullscreenMode, rightRailOpen, soundEnabled, autoFallback, uiScale, historyDrawerOpen, useImGui, customAgentAvatarPath, language, false);
        }

        /** Backwards-compatible 9-arg constructor preserving V5.6/V5.7.1 callers & tests. */
        public Preferences(
                float chatFontScale,
                boolean fullscreenMode,
                boolean rightRailOpen,
                boolean soundEnabled,
                boolean autoFallback,
                float uiScale,
                boolean historyDrawerOpen,
                boolean useImGui,
                String customAgentAvatarPath
        ) {
            this(chatFontScale, fullscreenMode, rightRailOpen, soundEnabled, autoFallback, uiScale, historyDrawerOpen, useImGui, customAgentAvatarPath, "auto", false);
        }

        /** Backwards-compatible 8-arg constructor preserving V4.0/V5.5 callers & tests. */
        public Preferences(
                float chatFontScale,
                boolean fullscreenMode,
                boolean rightRailOpen,
                boolean soundEnabled,
                boolean autoFallback,
                float uiScale,
                boolean historyDrawerOpen,
                boolean useImGui
        ) {
            this(chatFontScale, fullscreenMode, rightRailOpen, soundEnabled, autoFallback, uiScale, historyDrawerOpen, useImGui, "", "auto", false);
        }

        /** Backwards-compatible 7-arg constructor preserving V3.0 callers & tests. */
        public Preferences(
                float chatFontScale,
                boolean fullscreenMode,
                boolean rightRailOpen,
                boolean soundEnabled,
                boolean autoFallback,
                float uiScale,
                boolean historyDrawerOpen
        ) {
            this(chatFontScale, fullscreenMode, rightRailOpen, soundEnabled, autoFallback, uiScale, historyDrawerOpen, true, "", "auto", false);
        }

        /** Backwards-compatible 5-arg constructor preserving V2.2.3 callers & tests. */
        public Preferences(
                float chatFontScale,
                boolean fullscreenMode,
                boolean rightRailOpen,
                boolean soundEnabled,
                boolean autoFallback
        ) {
            this(chatFontScale, fullscreenMode, rightRailOpen, soundEnabled, autoFallback, DEFAULT_UI_SCALE, false, true, "", "auto", false);
        }

        public static Preferences defaults() {
            return new Preferences(1.00f, false, true, true, true, DEFAULT_UI_SCALE, false, true, "", "auto", false);
        }
    }

    private HudPreferencesStore() {}

    public static Preferences load(Path configFile) {
        Preferences def = Preferences.defaults();
        if (configFile == null || !Files.exists(configFile)) {
            return def;
        }
        try (InputStream in = Files.newInputStream(configFile)) {
            Properties props = new Properties();
            props.load(in);
            float fontScale = parseFloat(props.getProperty("chatFontScale"), def.chatFontScale());
            String rawUiScale = props.getProperty("uiScale");
            if (rawUiScale == null || rawUiScale.isBlank()) {
                rawUiScale = props.getProperty("fontScale");
            }
            float uiScale = parseFloat(rawUiScale, def.uiScale());
            boolean full = parseBool(props.getProperty("fullscreenMode"), def.fullscreenMode());
            boolean rightRail = parseBool(props.getProperty("rightRailOpen"), def.rightRailOpen());
            boolean historyOpen = parseBool(props.getProperty("historyDrawerOpen"), def.historyDrawerOpen());
            boolean sound = parseBool(props.getProperty("soundEnabled"), def.soundEnabled());
            boolean autoFb = parseBool(props.getProperty("autoFallback"), def.autoFallback());
            boolean useImGui = parseBool(props.getProperty("useImGui"), def.useImGui());
            String customAvatar = props.getProperty("customAgentAvatarPath", "");
            String lang = props.getProperty("language", def.language());
            boolean pinnedMini = parseBool(props.getProperty("pinnedMiniHud"), def.pinnedMiniHud());
            return new Preferences(fontScale, full, rightRail, sound, autoFb, uiScale, historyOpen, useImGui, customAvatar, lang, pinnedMini);
        } catch (Throwable ignored) {
            return def;
        }
    }

    public static boolean save(Path configFile, Preferences prefs) {
        if (configFile == null || prefs == null) return false;
        Path tmp = null;
        try {
            Path parent = configFile.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            Properties props = new Properties();
            props.setProperty("uiScale", String.format(java.util.Locale.US, "%.2f", prefs.uiScale()));
            props.setProperty("chatFontScale", String.format(java.util.Locale.US, "%.2f", prefs.chatFontScale()));
            props.setProperty("fullscreenMode", Boolean.toString(prefs.fullscreenMode()));
            props.setProperty("rightRailOpen", Boolean.toString(prefs.rightRailOpen()));
            props.setProperty("historyDrawerOpen", Boolean.toString(prefs.historyDrawerOpen()));
            props.setProperty("soundEnabled", Boolean.toString(prefs.soundEnabled()));
            props.setProperty("autoFallback", Boolean.toString(prefs.autoFallback()));
            props.setProperty("useImGui", Boolean.toString(prefs.useImGui()));
            props.setProperty("customAgentAvatarPath", prefs.customAgentAvatarPath() == null ? "" : prefs.customAgentAvatarPath());
            props.setProperty("language", HudI18n.LangMode.parse(prefs.language()).wire());
            props.setProperty("pinnedMiniHud", Boolean.toString(prefs.pinnedMiniHud()));

            tmp = (parent != null ? parent : Path.of(".")).resolve(configFile.getFileName().toString() + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                props.store(out, "ChunkHelm HUD v5.7.5 Local Preferences");
            }
            try {
                Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (Throwable ignored) {
            if (tmp != null) {
                try { Files.deleteIfExists(tmp); } catch (Throwable ignored2) {}
            }
            return false;
        }
    }

    public static void applyTo(Preferences prefs, HarnessHudState state) {
        if (prefs == null || state == null) return;
        state.setUiScale(prefs.uiScale());
        state.setChatFontScale(prefs.chatFontScale());
        state.setFullscreenMode(prefs.fullscreenMode());
        state.setRightRailOpen(prefs.rightRailOpen());
        state.setHistoryDrawerOpen(prefs.historyDrawerOpen());
        state.setSoundEnabled(prefs.soundEnabled());
        state.setAutoFallback(prefs.autoFallback());
        state.setUseImGui(prefs.useImGui());
        state.setCustomAgentAvatarPath(prefs.customAgentAvatarPath());
        state.setPinnedMiniHud(prefs.pinnedMiniHud());
        HudI18n.setMode(prefs.language());
    }

    public static Preferences snapshotFrom(HarnessHudState state) {
        if (state == null) return Preferences.defaults();
        return new Preferences(
                state.getChatFontScale(),
                state.isFullscreenMode(),
                state.isRightRailOpen(),
                state.isSoundEnabled(),
                state.isAutoFallback(),
                state.getUiScale(),
                state.isHistoryDrawerOpen(),
                state.isUseImGui(),
                state.getCustomAgentAvatarPath(),
                HudI18n.getMode().wire(),
                state.isPinnedMiniHud()
        );
    }

    private static float parseFloat(String raw, float fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            float v = Float.parseFloat(raw.trim());
            return Float.isFinite(v) ? v : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean parseBool(String raw, boolean fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(s) || "1".equals(s) || "yes".equals(s)) return true;
        if ("false".equals(s) || "0".equals(s) || "no".equals(s)) return false;
        return fallback;
    }
}
