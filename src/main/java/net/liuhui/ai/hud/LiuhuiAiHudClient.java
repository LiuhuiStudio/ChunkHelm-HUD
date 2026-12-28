package net.liuhui.ai.hud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.liuhui.ai.hud.imgui.AiImGuiCards;
import net.liuhui.ai.hud.imgui.AiImGuiRuntime;
import net.liuhui.ai.hud.imgui.AiImGuiStudio;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_3675;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;

/**
 * Optional companion Fabric 1.21.11 client mod for LiuhuiAI Workspace HUD V5.0 (Protocol v1.5).
 *  - Primary renderer: isolated Dear ImGui 1.92.7.1 Desktop Studio (via GameRendererAiImGuiMixin).
 *  - Automatic zero-crash fallback: Classic MC Screen & HudRenderCallback overlays.
 *  - Dynamic bound key label (never hardcoded "J")!
 */
public final class LiuhuiAiHudClient implements ClientModInitializer {

    private static class_304 keyOpenDrawer;
    private static Path prefsFile;
    private static final long CLIENT_START_MS = System.currentTimeMillis();

    @Override
    public void onInitializeClient() {
        prefsFile = resolvePrefsFile();
        HudPreferencesStore.Preferences prefs = HudPreferencesStore.load(prefsFile);
        HudPreferencesStore.applyTo(prefs, HarnessHudState.get());

        HarnessNetworking.register();

        class_304.class_11900 category = class_304.class_11900.method_74698(
                class_2960.method_60655("liuhui_ai_hud", "harness")
        );
        keyOpenDrawer = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.liuhui_ai_hud.toggle",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_J,
                category
        ));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
            boolean keepOpen = client.field_1755 instanceof HarnessDrawerScreen;
            HudI18n.clearServerForcedLang();
            HarnessHudState.get().resetOnDisconnect();
            AiImGuiCards.resetTaskFormBuffers();
            AiImGuiStudio.resetComposerState();
            if (keepOpen) {
                HarnessHudState.get().setDrawerOpen(true);
            }
            HarnessNetworking.sendHello();
        }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(() -> {
                    HudI18n.clearServerForcedLang();
                    AiImGuiRuntime.get().clearInputKeys();
                    AiImGuiCards.resetTaskFormBuffers();
                    AiImGuiStudio.resetComposerState();
                    HarnessHudState.get().resetOnDisconnect();
                }));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> AiImGuiRuntime.get().shutdown());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            syncMinecraftClientLanguage(client);
            HarnessHudState st = HarnessHudState.get();
            long tickNow = System.currentTimeMillis();
            st.checkAdmissionTimeout(tickNow);
            if (st.isConnected()) {
                st.getThinkingSliderSync().tickPendingTailSend(
                        tickNow, HarnessNetworking::sendSetModelThinking);
            }
            // V5.7.5: Rising-edge Ctrl+P toggle/unpin for Pinned Mini-HUD when drawer is CLOSED
            if (client.field_1755 == null && client.field_1724 != null && client.method_22683() != null) {
                long winHandle = client.method_22683().method_4490();
                if (winHandle != 0L) {
                    boolean ctrlDown = GLFW.glfwGetKey(winHandle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                            || GLFW.glfwGetKey(winHandle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
                    boolean pDown = GLFW.glfwGetKey(winHandle, GLFW.GLFW_KEY_P) == GLFW.GLFW_PRESS;
                    if (st.handleClosedHudCtrlP(ctrlDown, pDown)) {
                        savePreferences();
                    }
                }
            } else {
                st.resetClosedHudCtrlPLatch();
            }
            while (keyOpenDrawer.method_1436()) {
                if (client.field_1755 instanceof HarnessDrawerScreen) {
                    client.method_1507(null);
                } else if (client.field_1724 != null) {
                    if (st.getActiveToast(System.currentTimeMillis()) != null) {
                        st.setUiMode(HarnessHudState.UiMode.AGENT);
                        st.clearActiveToast();
                        // Do NOT prematurely mark-read before the user sees the inbox!
                    }
                    client.method_1507(new HarnessDrawerScreen());
                }
            }
        });

        // Classic fallback closed-HUD overlay (skipped automatically when ImGui overlay is active)
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> renderClassicOverlay(ctx));
    }

    public static void syncMinecraftClientLanguage(class_310 client) {
        try {
            if (client != null && client.method_1526() != null) {
                String lang = client.method_1526().method_4669();
                if (lang != null && !lang.isBlank()) {
                    HudI18n.setDetectedClientLang(lang);
                }
            }
        } catch (Throwable ignored) {}
    }

    public static String getToggleKeyDisplayName() {
        try {
            if (keyOpenDrawer != null) {
                String lbl = keyOpenDrawer.method_16007().getString();
                if (lbl != null && !lbl.isBlank()) return lbl;
            }
        } catch (Throwable ignored) {}
        return "J";
    }

    public static void savePreferences() {
        Path file = prefsFile != null ? prefsFile : resolvePrefsFile();
        if (file == null) return;
        HudPreferencesStore.save(file, HudPreferencesStore.snapshotFrom(HarnessHudState.get()));
    }

    private static Path resolvePrefsFile() {
        try {
            return FabricLoader.getInstance().getConfigDir().resolve("liuhui_ai_hud.properties");
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Path resolveGameRunDir() {
        try {
            return FabricLoader.getInstance().getGameDir();
        } catch (Throwable ignored) {
            return Path.of(".").toAbsolutePath().normalize();
        }
    }

    private static void renderClassicOverlay(class_332 ctx) {
        HarnessHudState st = HarnessHudState.get();
        if (st.isDrawerOpen()) return;
        long nowCheck = System.currentTimeMillis();
        // Skip Classic overlay when Dear ImGui overlay is actively rendering (auto-fallback if Mixin stops firing H03!)
        if (st.isUseImGui() && AiImGuiRuntime.get().isAvailable()
                && ((nowCheck - CLIENT_START_MS) < 2_500L || st.isImGuiMixinActive(nowCheck))) return;

        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return;
        if (client.field_1690 != null && client.field_1690.field_1842) return;
        class_327 tr = client.field_1772;
        if (tr == null) return;

        long now = System.currentTimeMillis();
        int sw = client.method_22683().method_4486();
        String keyName = getToggleKeyDisplayName();
        int topY = 10;

        HarnessHudState.ToastNotification toast = st.getActiveToast(now);
        if (toast != null) {
            float alpha = st.getToastAlpha(now);
            int aByte = Math.max(0, Math.min(255, Math.round(alpha * 244)));
            if (aByte > 12) {
                int tw = Math.min(220, Math.max(148, sw - 24));
                int th = 42;
                int tx = sw - tw - 10;
                int slideOffset = Math.round((1.0f - Math.min(1.0f, alpha * 1.4f)) * 8);
                int ty = topY - slideOffset;
                int bg = (aByte << 24) | 0x1A1B26;
                int border = (Math.min(255, Math.round(alpha * 220)) << 24) | 0x3D4166;
                int accent = (Math.min(255, Math.round(alpha * 255)) << 24) | 0x818CF8;
                int txtCol = (Math.min(255, Math.round(alpha * 255)) << 24) | 0xECECEE;
                int mutedCol = (Math.min(255, Math.round(alpha * 230)) << 24) | 0x9CA3AF;

                CodexChromeRenderer.drawBorderedBox(ctx, tx, ty, tw, th, bg, border);
                ctx.method_25294(tx, ty, tx + 3, ty + th, accent);

                String hint = HudI18n.tf("Press %s", keyName);
                int hintW = tr.method_1727(hint);
                String title = HudFeedAndComposerRenderer.trim(tr, "✦ " + HudI18n.t("Agent") + " · " + toast.title(), tw - hintW - 22);
                ctx.method_25303(tr, title, tx + 9, ty + 7, txtCol);
                ctx.method_25303(tr, hint, tx + tw - hintW - 8, ty + 7, accent);

                String msg = HudFeedAndComposerRenderer.trim(tr, toast.message(), tw - 18);
                ctx.method_25303(tr, msg, tx + 9, ty + 23, mutedCol);
                topY += th + 6;
            }
        }

        if (!st.shouldShowFloatingMiniPill()) return;
        String label;
        int dotCol = CodexChromeRenderer.COL_BLUE;
        if (st.isBusy()) {
            double secs = st.getLiveElapsedMs(now) / 1000.0;
            label = String.format(java.util.Locale.US, HudI18n.t("[%s] Thinking %.1fs"), keyName, secs);
            dotCol = CodexChromeRenderer.COL_HARNESS_ACCENT;
        } else if (st.getAgentUnreadCount() > 0) {
            label = "[" + keyName + "] ✦ " + st.getAgentUnreadCount() + HudI18n.t(" alerts");
            dotCol = CodexChromeRenderer.COL_AGENT_ACCENT;
        } else {
            label = "[" + keyName + "] " + st.getUnreadCount() + HudI18n.t(" new");
        }
        int pw = tr.method_1727(label) + 22;
        int px = sw - pw - 10;

        CodexChromeRenderer.drawSubtlePill(ctx, px, topY, pw, 18);
        ctx.method_25294(px + 6, topY + 6, px + 12, topY + 12, dotCol);
        ctx.method_25303(tr, label, px + 16, topY + 5, 0xFFECECEE);
    }
}
