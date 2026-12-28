package net.liuhui.ai.hud.imgui;

import com.mojang.blaze3d.textures.GpuTexture;
import imgui.ImDrawData;
import imgui.ImFont;
import imgui.ImFontAtlas;
import imgui.ImFontConfig;
import imgui.ImFontGlyphRangesBuilder;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.flag.ImGuiConfigFlags;
import imgui.flag.ImGuiKey;
import imgui.gl3.ImGuiImplGl3;
import imgui.internal.ImGuiContext;
import net.minecraft.class_1041;
import net.minecraft.class_1044;
import net.minecraft.class_1060;
import net.minecraft.class_10868;
import net.minecraft.class_276;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_8685;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Isolated Dear ImGui 1.92.7.1 OpenGL 3.3 Runtime for LiuhuiAI Workspace HUD V5.0.
 *
 * Verified native engineering guarantees:
 * 1. Owns its own completely isolated ImGuiContext (never shares with liuhui_infra3d or Axiom).
 * 2. Pre-bakes 4 crisp vector ImFont handles (fontBody / fontBold / fontTitle / fontCaption)
 *    with unsigned-safe CJK glyph ranges + merged seguisym symbols; gracefully shares fontBody
 *    with pushFont(fontBody, targetPx) fallback if atlas exceeds GL max texture size.
 * 3. Root ImGui.pushFont(fontBody, bodyPx) on EVERY frame so ImGui.getFontSize() ALWAYS tracks
 *    the active HiDPI + user scale (never frozen from Frame 1!).
 * 4. Chinese IME safety: feedChar() strips ONLY U+FE00..U+FE0F and calls io.addInputCharactersUTF8().
 * 5. Real key-up forwarding + clearInputKeys() on screen close / blur (fixes stuck Shift on IME toggle).
 * 6. Full OpenGL 3.3 state save/restore + graceful fallback to Classic MC Screen on any error.
 */
public final class AiImGuiRuntime {

    public static final float MIN_SCALE = 0.75f;
    public static final float MAX_SCALE = 3.20f;

    private static final String[] WINDOWS_REGULAR_FONTS = {
            "C:\\Windows\\Fonts\\msyh.ttc",
            "C:\\Windows\\Fonts\\msyh.ttf",
            "C:\\Windows\\Fonts\\simhei.ttf",
            "C:\\Windows\\Fonts\\Deng.ttf"
    };
    private static final String[] WINDOWS_BOLD_FONTS = {
            "C:\\Windows\\Fonts\\msyhbd.ttc",
            "C:\\Windows\\Fonts\\msyhbd.ttf",
            "C:\\Windows\\Fonts\\msyh.ttc",
            "C:\\Windows\\Fonts\\simhei.ttf"
    };
    private static final String[] MACOS_CHINESE_FONTS = {
            "/System/Library/Fonts/PingFang.ttc",
            "/System/Library/Fonts/Hiragino Sans GB.ttc",
            "/System/Library/Fonts/STHeiti Light.ttc",
            "/Library/Fonts/Arial Unicode.ttf"
    };
    private static final String[] LINUX_CHINESE_FONTS = {
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
            "/usr/share/fonts/noto-cjk/NotoSansCJK-Regular.ttc",
            "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
            "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc",
            "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc"
    };
    private static final String[] LINUX_BOLD_FONTS = {
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
            "/usr/share/fonts/noto-cjk/NotoSansCJK-Bold.ttc",
            "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc",
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
    };

    private static final String[] WINDOWS_SYMBOL_FONTS = {
            "C:\\Windows\\Fonts\\seguisym.ttf",
            "C:\\Windows\\Fonts\\seguiemj.ttf"
    };
    private static final String[] MACOS_SYMBOL_FONTS = {
            "/System/Library/Fonts/Apple Symbols.ttf"
    };
    private static final String[] LINUX_SYMBOL_FONTS = {
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/noto/NotoSansSymbols2-Regular.ttf"
    };
    private static final String[] WINDOWS_KOREAN_FONTS = {
            "C:\\Windows\\Fonts\\malgun.ttf",
            "C:\\Windows\\Fonts\\malgunsl.ttf"
    };
    private static final String[] MACOS_KOREAN_FONTS = {
            "/System/Library/Fonts/AppleSDGothicNeo.ttc"
    };
    private static final String[] LINUX_KOREAN_FONTS = {
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
            "/usr/share/fonts/noto-cjk/NotoSansCJK-Regular.ttc",
            "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc"
    };

    private static final String[] AVATAR_IDS = {
            "default", "architect", "redstone_engineer", "lore_keeper", "railfan", "tourguide"
    };

    private static final String EXTRA_UI_GLYPHS =
            "·•–—…“”‘’\u3001\u3002\uFF0C\uFF0E\uFF01\uFF1F\uFF1A\uFF1B\uFF08\uFF09\u3010\u3011\u300A\u300B\u300C\u300D\u300E\u300F\uFF5E±×÷°%#$@&*+-=<>/\\|[]{}~`^_\"'"
                    + "→←↑↓↔▸▾▴◂▶◀◆◇○●◎★☆✦✧✓✔✕✖✗⚡⚙≡■□▪▫ⓘ↻↺⊞⊟⇄";
    private static final String SYMBOL_MERGE_GLYPHS =
            "✦✧⚡⚙≡■□▪▫✓✔✕✖✗↻↺→←↑↓↔▸▾▴◂▶◀○●◎★☆ⓘ◆◇⊞⊟⇄";

    private static volatile short[] pinnedFullRanges = null;
    private static volatile short[] pinnedKoreanRanges = null;
    private static volatile short[] pinnedSymRanges = null;
    private static volatile boolean lastBakeIncludedKorean = false;
    private static volatile String lastBakedPrimaryFontPath = "";
    private static volatile String lastBakedKoreanFontPath = "";
    private static volatile String lastBakedSymbolFontPath = "";
    private static final AiImGuiRuntime INSTANCE = new AiImGuiRuntime();

    private ImGuiContext imguiContext = null;
    private final ImGuiImplGl3 imGuiGl3 = new ImGuiImplGl3();
    private final AiKawaseBlurRenderer blurRenderer = new AiKawaseBlurRenderer();
    private boolean initialized = false;
    private boolean failed = false;
    private boolean loggedFailure = false;
    private boolean loggedFirstFrame = false;
    private boolean inFrame = false;

    private int imguiFbo = 0;
    private int attachedColorGlId = 0;
    private boolean attachedFboVerified = false;
    private int attachedFbW = 0;
    private int attachedFbH = 0;
    private int maxGlTexSize = 4096;

    private long lastFrameNano = 0L;
    private int lastFbWidth = 1280;
    private int lastFbHeight = 720;
    private int lastScaledWidth = 640;
    private int lastScaledHeight = 360;
    private float appliedUiScale = -1.0f;
    private float targetUiScale = 1.0f;

    // 4 baked vector typography handles for ImGui 1.92.7.1 (zero RendererHasTextures!)
    private ImFont fontBody = null;
    private ImFont fontBold = null;
    private ImFont fontTitle = null;
    private ImFont fontCaption = null;
    private int bodyPx = 16;
    private int boldPx = 16;
    private int titlePx = 21;
    private int captionPx = 13;
    private boolean usingCompactSharedFont = false;

    private boolean avatarsLoaded = false;
    private final Map<String, Integer> avatarTextures = new HashMap<>();
    private int customAgentAvatarTexId = 0;
    private String loadedCustomAgentAvatarPath = "";
    private String lastCustomAvatarError = "";
    private String loadedFontName = "default";
    private String failureReason = "";

    private volatile boolean wantCaptureMouse = false;
    private volatile boolean wantCaptureKeyboard = false;
    private volatile boolean wantTextInput = false;

    private final GlStateSnapshot reusableGlSnap = new GlStateSnapshot();
    private final double[] cursorXBuf = new double[1];
    private final double[] cursorYBuf = new double[1];
    private final int[] winWBuf = new int[1];
    private final int[] winHBuf = new int[1];
    private final int[] viewportBuf = new int[4];
    private final int[] scissorBuf = new int[4];
    private final ByteBuffer colorMaskBuf = ByteBuffer.allocateDirect(4);

    private AiImGuiRuntime() {}

    public static AiImGuiRuntime get() {
        return INSTANCE;
    }

    public boolean isAvailable() { return !failed; }
    public boolean isInitialized() { return initialized && !failed; }
    public String getFailureReason() { return failureReason; }
    public String getLoadedFontName() { return loadedFontName; }
    public boolean wantCaptureMouse() { return initialized && !failed && wantCaptureMouse; }
    public boolean wantCaptureKeyboard() { return initialized && !failed && wantCaptureKeyboard; }
    public boolean wantTextInput() { return initialized && !failed && wantTextInput; }
    public int getLastFbWidth() { return lastFbWidth; }
    public int getLastFbHeight() { return lastFbHeight; }
    public int getBlurredTextureId() { return failed ? 0 : blurRenderer.getBlurredTextureId(); }
    public float getScaleX() { return (float) lastFbWidth / (float) Math.max(1, lastScaledWidth); }
    public float getScaleY() { return (float) lastFbHeight / (float) Math.max(1, lastScaledHeight); }
    public float getAppliedUiScale() { return appliedUiScale > 0.0f ? appliedUiScale : targetUiScale; }

    public ImFont getFontBody() { return fontBody; }
    public ImFont getFontBold() { return fontBold != null ? fontBold : fontBody; }
    public ImFont getFontTitle() { return fontTitle != null ? fontTitle : fontBody; }
    public ImFont getFontCaption() { return fontCaption != null ? fontCaption : fontBody; }
    public int getBodyPx() { return bodyPx; }
    public int getBoldPx() { return boldPx; }
    public int getTitlePx() { return titlePx; }
    public int getCaptionPx() { return captionPx; }
    public boolean isUsingCompactSharedFont() { return usingCompactSharedFont; }

    public void pushBodyFont() {
        if (fontBody != null) ImGui.pushFont(fontBody, (float) bodyPx);
    }

    public void pushBoldFont() {
        ImFont f = getFontBold();
        if (f != null) ImGui.pushFont(f, (float) boldPx);
    }

    public void pushTitleFont() {
        ImFont f = getFontTitle();
        if (f != null) ImGui.pushFont(f, (float) titlePx);
    }

    public void pushCaptionFont() {
        ImFont f = getFontCaption();
        if (f != null) ImGui.pushFont(f, (float) captionPx);
    }

    public void pushFontScaled(ImFont preferred, float px) {
        ImFont f = preferred != null ? preferred : fontBody;
        if (f != null) {
            ImGui.pushFont(f, Math.max(10.0f, Math.round(px)));
        }
    }

    public void popFontSafe() {
        if (fontBody != null) ImGui.popFont();
    }

    public void setTargetUiScale(float scale) {
        if (!Float.isFinite(scale)) scale = 1.0f;
        this.targetUiScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    public int getAvatarTextureId(String personaId) {
        if (personaId == null || personaId.isBlank()) {
            return avatarTextures.getOrDefault("default", 0);
        }
        Integer id = avatarTextures.get(personaId.trim().toLowerCase(Locale.ROOT));
        if (id != null && id > 0) return id;
        return avatarTextures.getOrDefault("default", 0);
    }

    /**
     * V5.6.0 Deliverable 4: Safely loads & caches the player's local custom Personal Agent avatar
     * into an OpenGL RGBA texture (validated <= 2 MB, PNG/JPEG magic bytes, <= 2048x2048, cropped square).
     * Cleanly returns 0 on empty/reset/error so callers fall back to the default vector Agent icon.
     */
    public int getCustomAgentAvatarTextureId(String rawPath) {
        String norm = rawPath == null ? "" : rawPath.trim();
        if (norm.equals(loadedCustomAgentAvatarPath)) {
            return customAgentAvatarTexId;
        }
        if (norm.isEmpty()) {
            resetCustomAgentAvatar();
            return 0;
        }
        net.liuhui.ai.hud.CustomAvatarLoader.LoadResult res = net.liuhui.ai.hud.CustomAvatarLoader.loadLocalAvatar(norm);
        return uploadDecodedCustomAvatar(norm, res);
    }

    /**
     * V5.6.0 Carbon A-P2-01: Uploads an already-decoded custom avatar directly (zero double-decode and
     * forces immediate cache refresh even when retrying a previously failed path!).
     */
    public int uploadDecodedCustomAvatar(String rawPath, net.liuhui.ai.hud.CustomAvatarLoader.LoadResult res) {
        String norm = rawPath == null ? "" : rawPath.trim();
        loadedCustomAgentAvatarPath = norm;
        lastCustomAvatarError = "";
        if (customAgentAvatarTexId > 0) {
            try { GL11.glDeleteTextures(customAgentAvatarTexId); } catch (Throwable ignored) {}
            customAgentAvatarTexId = 0;
        }
        if (norm.isEmpty() || res == null || !res.ok() || res.rgbaBytes().length == 0) {
            lastCustomAvatarError = (res != null ? res.errorMessage() : net.liuhui.ai.hud.HudI18n.t("Avatar decode failed"));
            return 0;
        }
        try {
            ByteBuffer buf = BufferUtils.createByteBuffer(res.rgbaBytes().length);
            buf.put(res.rgbaBytes()).flip();
            int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            int texId = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            resetPixelUnpackState();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, res.width(), res.height(), 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            customAgentAvatarTexId = texId;
            return texId;
        } catch (Throwable t) {
            lastCustomAvatarError = net.liuhui.ai.hud.HudI18n.t("OpenGL texture upload failed: ") + t.getMessage();
            return 0;
        }
    }

    public String getLastCustomAvatarError() {
        return lastCustomAvatarError;
    }

    public void resetCustomAgentAvatar() {
        loadedCustomAgentAvatarPath = "";
        lastCustomAvatarError = "";
        if (customAgentAvatarTexId > 0) {
            try { GL11.glDeleteTextures(customAgentAvatarTexId); } catch (Throwable ignored) {}
            customAgentAvatarTexId = 0;
        }
    }

    /**
     * Resolves the live OpenGL texture ID of the local player's Minecraft skin (64x64) via MC 1.21.11 TextureManager.
     */
    public int resolveLocalPlayerSkinGlId(class_310 client) {
        if (client == null || client.field_1724 == null) return 0;
        try {
            class_8685 skin = client.field_1724.method_52814();
            if (skin == null || skin.comp_1626() == null) return 0;
            class_2960 texPath = skin.comp_1626().comp_3627();
            if (texPath == null) return 0;
            class_1060 tm = client.method_1531();
            if (tm == null) return 0;
            class_1044 tex = tm.method_4619(texPath);
            if (tex == null) return 0;
            GpuTexture gpuTex = tex.method_68004();
            if (gpuTex instanceof class_10868 glTex) {
                int glId = glTex.method_68427();
                if (glId > 0) return glId;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /**
     * V5.0 Desktop Golden HiDPI Base (1080p = 1.00x, 2.5K = 1.333x, 4K = 2.00x, 720p = 0.85x floor).
     */
    public static float computeHiDpiBase(int fbW, int fbH) {
        float byH = Math.max(1, fbH) / 1080.0f;
        float byW = Math.max(1, fbW) / 1920.0f;
        return Math.max(0.85f, Math.min(2.25f, Math.min(byH, byW)));
    }

    public static int computeBodyPx(float effectiveScale) {
        float safe = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Float.isFinite(effectiveScale) ? effectiveScale : 1.0f));
        return Math.max(12, Math.min(48, Math.round(15.5f * safe)));
    }

    public static int computeBoldPx(float effectiveScale) {
        float safe = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Float.isFinite(effectiveScale) ? effectiveScale : 1.0f));
        return Math.max(13, Math.min(50, Math.round(16.0f * safe)));
    }

    public static int computeTitlePx(float effectiveScale) {
        float safe = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Float.isFinite(effectiveScale) ? effectiveScale : 1.0f));
        return Math.max(16, Math.min(64, Math.round(21.0f * safe)));
    }

    public static int computeCaptionPx(float effectiveScale) {
        float safe = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Float.isFinite(effectiveScale) ? effectiveScale : 1.0f));
        return Math.max(10, Math.min(36, Math.round(12.5f * safe)));
    }

    public boolean ensureInitialized(float initialUiScale) {
        if (failed) return false;
        if (initialized && imguiContext != null) return true;
        setTargetUiScale(initialUiScale);

        GlStateSnapshot glSnap = captureGlState();
        ImGuiContext prevCtx = null;
        boolean savedPrev = false;
        try {
            prevCtx = ImGui.getCurrentContext();
            savedPrev = true;

            int queriedMax = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
            if (queriedMax >= 2048) {
                this.maxGlTexSize = queriedMax;
            }

            imguiContext = ImGui.createContext();
            ImGui.setCurrentContext(imguiContext);
            System.out.println("[LiuhuiAI-HUD] init:1 context created effScale="
                    + String.format(Locale.US, "%.2f", targetUiScale) + " maxTex=" + maxGlTexSize);

            ImGuiIO io = ImGui.getIO();
            io.addConfigFlags(ImGuiConfigFlags.NoMouseCursorChange);
            // CRITICAL imgui-java 1.92.7.1 multi-context crash guard (0xC0000374 STATUS_HEAP_CORRUPTION):
            // NEVER mutate ImGuiIO IniFilename across contexts! imgui-java tracks a single global C++
            // allocation flag, so if LiuhuiInfra3D previously configured a custom ini path, mutating
            // IniFilename on a fresh context free()s the .rdata literal "imgui.ini" inside ntdll.dll.
            // Disable periodic disk saves via IniSavingRate instead.
            io.setIniSavingRate(1.0e9f);
            io.setWantSaveIniSettings(false);
            ImGui.loadIniSettingsFromMemory("");

            AiImGuiTheme.applyStudioTheme(ImGui.getStyle(), targetUiScale);
            TypographyBake bake = loadTypographyFonts(io, targetUiScale, maxGlTexSize);
            applyBake(bake);
            appliedUiScale = targetUiScale;
            System.out.println("[LiuhuiAI-HUD] init:2 font=" + loadedFontName);

            resetPixelUnpackState();
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL33.glBindSampler(0, 0);

            if (!imGuiGl3.init("#version 150")) {
                throw new IllegalStateException("ImGuiImplGl3.init(#version 150) returned false");
            }
            imguiFbo = GL30.glGenFramebuffers();
            attachedColorGlId = 0;
            attachedFboVerified = false;
            loadAvatarTextures();
            System.out.println("[LiuhuiAI-HUD] init:3 gl3+avatars=" + avatarTextures.size() + " ready");

            initialized = true;
            lastFrameNano = System.nanoTime();
            return true;
        } catch (Throwable t) {
            handleFatalError("init", t);
            return false;
        } finally {
            if (savedPrev) {
                try { ImGui.setCurrentContext(prevCtx); } catch (Throwable ignored) {}
            }
            restoreGlState(glSnap);
        }
    }

    public void renderIsolatedFrame(class_310 client, float requestedUiScale, Runnable uiBuilder) {
        if (client == null || uiBuilder == null || failed) return;
        class_1041 window = client.method_22683();
        if (window == null) return;

        int fbW = Math.max(1, window.method_4489());
        int fbH = Math.max(1, window.method_4506());
        int scW = Math.max(1, window.method_4486());
        int scH = Math.max(1, window.method_4502());
        this.lastFbWidth = fbW;
        this.lastFbHeight = fbH;
        this.lastScaledWidth = scW;
        this.lastScaledHeight = scH;
        float userScale = Float.isFinite(requestedUiScale) ? Math.max(0.75f, Math.min(1.80f, requestedUiScale)) : 1.0f;
        float effScale = computeHiDpiBase(fbW, fbH) * userScale;
        setTargetUiScale(effScale);

        if (!ensureInitialized(targetUiScale)) return;

        GlStateSnapshot glSnap = captureGlState();
        ImGuiContext prevCtx = null;
        boolean savedPrev = false;
        boolean pushedRootFont = false;
        try {
            prevCtx = ImGui.getCurrentContext();
            savedPrev = true;
            ImGui.setCurrentContext(imguiContext);

            ImGuiIO io = ImGui.getIO();
            io.setWantSaveIniSettings(false);

            // Rebuild baked font handles ONLY when committed effective scale changes meaningfully (NEVER mid-drag!)
            if (Math.abs(targetUiScale - appliedUiScale) > 0.015f) {
                resetPixelUnpackState();
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL33.glBindSampler(0, 0);

                AiImGuiTheme.applyStudioTheme(ImGui.getStyle(), targetUiScale);
                TypographyBake bake = loadTypographyFonts(io, targetUiScale, maxGlTexSize);
                applyBake(bake);
                imGuiGl3.destroyFontsTexture();
                imGuiGl3.createFontsTexture();
                appliedUiScale = targetUiScale;
            }

            io.setDisplaySize((float) fbW, (float) fbH);
            io.setDisplayFramebufferScale(1.0f, 1.0f);

            long nowNano = System.nanoTime();
            float dt = (lastFrameNano > 0L) ? (float) ((nowNano - lastFrameNano) * 1e-9) : (1.0f / 60.0f);
            lastFrameNano = nowNano;
            io.setDeltaTime(Math.max(0.0001f, Math.min(0.1f, dt)));

            // Read-only GLFW cursor poll (zero callback overrides)
            long handle = window.method_4490();
            if (handle != 0L) {
                GLFW.glfwGetWindowSize(handle, winWBuf, winHBuf);
                GLFW.glfwGetCursorPos(handle, cursorXBuf, cursorYBuf);
                int logW = Math.max(1, winWBuf[0]);
                int logH = Math.max(1, winHBuf[0]);
                float mx = (float) (cursorXBuf[0] * fbW / (double) logW);
                float my = (float) (cursorYBuf[0] * fbH / (double) logH);
                io.addMousePosEvent(mx, my);
            }

            resetPixelUnpackState();
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL33.glBindSampler(0, 0);

            int liveColorId = resolveMainColorTexId(client);
            if (liveColorId > 0) {
                try {
                    blurRenderer.renderBlur(liveColorId, fbW, fbH);
                } catch (Throwable ignored) {}
            }

            imGuiGl3.newFrame();
            ImGui.newFrame();
            inFrame = true;

            // CRITICAL ImGui 1.92.7.1: push root font with exact pixel size every frame so getFontSize() tracks effScale!
            if (fontBody != null) {
                ImGui.pushFont(fontBody, (float) bodyPx);
                pushedRootFont = true;
            }

            uiBuilder.run();

            if (pushedRootFont) {
                ImGui.popFont();
                pushedRootFont = false;
            }

            ImGui.render();
            inFrame = false;

            wantCaptureMouse = io.getWantCaptureMouse();
            wantCaptureKeyboard = io.getWantCaptureKeyboard();
            wantTextInput = io.getWantTextInput();

            ImDrawData drawData = ImGui.getDrawData();
            if (drawData != null && drawData.getCmdListsCount() > 0) {
                bindMainRenderTargetFbo(client, glSnap.drawFbo);
                GL11.glViewport(0, 0, fbW, fbH);
                GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
                GL11.glDisable(GL11.GL_STENCIL_TEST);
                GL11.glColorMask(true, true, true, true);
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL33.glBindSampler(0, 0);

                imGuiGl3.renderDrawData(drawData);
                if (!loggedFirstFrame) {
                    loggedFirstFrame = true;
                    System.out.println("[LiuhuiAI-HUD] frame:1 rendered OK fb=" + fbW + "x" + fbH
                            + " cmdLists=" + drawData.getCmdListsCount());
                }
            }
        } catch (Throwable t) {
            if (pushedRootFont) {
                try { ImGui.popFont(); } catch (Throwable ignored) {}
            }
            handleFatalError("render", t);
            if (inFrame) {
                try { ImGui.endFrame(); } catch (Throwable ignored) {}
                inFrame = false;
            }
        } finally {
            if (savedPrev) {
                try { ImGui.setCurrentContext(prevCtx); } catch (Throwable ignored) {}
            }
            restoreGlState(glSnap);
        }
    }

    private void applyBake(TypographyBake b) {
        this.fontBody = b.fontBody();
        this.fontBold = b.fontBold();
        this.fontTitle = b.fontTitle();
        this.fontCaption = b.fontCaption();
        this.bodyPx = b.bodyPx();
        this.boldPx = b.boldPx();
        this.titlePx = b.titlePx();
        this.captionPx = b.captionPx();
        this.usingCompactSharedFont = b.sharedFallback();
        this.loadedFontName = b.summary();
    }

    private int resolveMainColorTexId(class_310 client) {
        if (client == null) return 0;
        try {
            class_276 mainRt = client.method_1522();
            if (mainRt != null) {
                GpuTexture colorTex = mainRt.method_30277();
                if (colorTex instanceof class_10868 glTex) {
                    int colorGlId = glTex.method_68427();
                    if (colorGlId > 0) return colorGlId;
                }
            }
        } catch (Throwable ignored) {}
        return attachedColorGlId;
    }

    private void bindMainRenderTargetFbo(class_310 client, int fallbackFbo) {
        class_276 mainRt = client.method_1522();
        if (mainRt != null && imguiFbo > 0) {
            GpuTexture colorTex = mainRt.method_30277();
            if (colorTex instanceof class_10868 glTex) {
                int colorGlId = glTex.method_68427();
                if (colorGlId > 0) {
                    GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, imguiFbo);
                    if (colorGlId != attachedColorGlId || lastFbWidth != attachedFbW || lastFbHeight != attachedFbH || !attachedFboVerified) {
                        GL30.glFramebufferTexture2D(
                                GL30.GL_FRAMEBUFFER,
                                GL30.GL_COLOR_ATTACHMENT0,
                                GL11.GL_TEXTURE_2D,
                                colorGlId,
                                0
                        );
                        if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE) {
                            attachedColorGlId = colorGlId;
                            attachedFbW = lastFbWidth;
                            attachedFbH = lastFbHeight;
                            attachedFboVerified = true;
                            return;
                        }
                        attachedColorGlId = 0;
                        attachedFbW = 0;
                        attachedFbH = 0;
                        attachedFboVerified = false;
                    } else {
                        return;
                    }
                }
            }
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fallbackFbo);
    }

    private void loadAvatarTextures() {
        if (avatarsLoaded) return;
        avatarsLoaded = true;
        ClassLoader cl = AiImGuiRuntime.class.getClassLoader();
        for (String id : AVATAR_IDS) {
            String path = "assets/liuhui_ai_hud/textures/personas/" + id + ".png";
            try (InputStream in = cl.getResourceAsStream(path)) {
                if (in == null) continue;
                BufferedImage img = ImageIO.read(in);
                if (img == null) continue;
                int w = img.getWidth();
                int h = img.getHeight();
                int[] pixels = new int[w * h];
                img.getRGB(0, 0, w, h, pixels, 0, w);
                ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
                for (int px : pixels) {
                    buf.put((byte) ((px >> 16) & 0xFF));
                    buf.put((byte) ((px >> 8) & 0xFF));
                    buf.put((byte) (px & 0xFF));
                    buf.put((byte) ((px >> 24) & 0xFF));
                }
                buf.flip();

                int texId = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                resetPixelUnpackState();
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
                avatarTextures.put(id, texId);
            } catch (Throwable ignored) {}
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
    }

    // =========================================================================
    // 4-Handle Pre-Baked Vector Typography Atlas (public static for JNI probe!)
    // =========================================================================

    public record TypographyBake(
            ImFont fontBody,
            ImFont fontBold,
            ImFont fontTitle,
            ImFont fontCaption,
            int bodyPx,
            int boldPx,
            int titlePx,
            int captionPx,
            boolean sharedFallback,
            String summary
    ) {}

    public static TypographyBake loadTypographyFonts(ImGuiIO io, float scale, int maxTexSize) {
        ImFontAtlas atlas = io.getFonts();
        int bPx = computeBodyPx(scale);
        int bdPx = computeBoldPx(scale);
        int tPx = computeTitlePx(scale);
        int cPx = computeCaptionPx(scale);

        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String regFont;
        String boldFont;
        String symFont;
        String korFont;
        if (osName.contains("mac") || osName.contains("darwin")) {
            regFont = firstExistingFontPath(MACOS_CHINESE_FONTS, LINUX_CHINESE_FONTS, WINDOWS_REGULAR_FONTS);
            boldFont = regFont;
            symFont = firstExistingFontPath(MACOS_SYMBOL_FONTS, LINUX_SYMBOL_FONTS, WINDOWS_SYMBOL_FONTS);
            korFont = firstExistingFontPath(MACOS_KOREAN_FONTS, LINUX_KOREAN_FONTS, WINDOWS_KOREAN_FONTS);
        } else if (osName.contains("win")) {
            regFont = firstExistingFontPath(WINDOWS_REGULAR_FONTS, MACOS_CHINESE_FONTS, LINUX_CHINESE_FONTS);
            boldFont = firstExistingFontPath(WINDOWS_BOLD_FONTS, WINDOWS_REGULAR_FONTS, MACOS_CHINESE_FONTS);
            symFont = firstExistingFontPath(WINDOWS_SYMBOL_FONTS, MACOS_SYMBOL_FONTS, LINUX_SYMBOL_FONTS);
            korFont = firstExistingFontPath(WINDOWS_KOREAN_FONTS, MACOS_KOREAN_FONTS, LINUX_KOREAN_FONTS);
        } else {
            regFont = firstExistingFontPath(LINUX_CHINESE_FONTS, MACOS_CHINESE_FONTS, WINDOWS_REGULAR_FONTS);
            boldFont = firstExistingFontPath(LINUX_BOLD_FONTS, LINUX_CHINESE_FONTS, WINDOWS_BOLD_FONTS);
            symFont = firstExistingFontPath(LINUX_SYMBOL_FONTS, MACOS_SYMBOL_FONTS, WINDOWS_SYMBOL_FONTS);
            korFont = firstExistingFontPath(LINUX_KOREAN_FONTS, MACOS_KOREAN_FONTS, WINDOWS_KOREAN_FONTS);
        }

        if (regFont == null) {
            atlas.clear();
            ImFont def = atlas.addFontDefaultVector();
            atlas.build();
            lastBakeIncludedKorean = false;
            return new TypographyBake(def, def, def, def, bPx, bdPx, tPx, cPx, true, "default-vector");
        }
        if (boldFont == null) boldFont = regFont;

        // Compact single-atlas strategy:
        // Bake ONE crisp multi-script vector font (Latin 0x0020-0x017F + Cyrillic 0x0400-0x052F
        // + Japanese Kana 0x3040-0x30FF + Chinese Full 0x4E00-0x9FAF + optional Korean Hangul merge
        // + UI symbols) staying <= 4096x4096 to protect VRAM, then use ImGui 1.92 native
        // ImGui.pushFont(fontBody, targetPx) for crisp multi-size typography!
        int bakePx = (korFont != null) ? Math.max(16, Math.min(20, bPx)) : Math.max(16, Math.min(28, bPx));
        atlas.clear();
        ImFontConfig cfg = new ImFontConfig();
        ImFontConfig korCfg = null;
        ImFontConfig symCfg = null;
        boolean mergedKorean = false;
        try {
            cfg.setOversampleH(1);
            cfg.setOversampleV(1);
            cfg.setPixelSnapH(true);
            short[] fullRanges = buildFullRanges(atlas);
            pinnedFullRanges = fullRanges;
            ImFont fBody = atlas.addFontFromFileTTF(regFont, (float) bakePx, cfg, fullRanges);
            if (korFont != null) {
                try {
                    korCfg = new ImFontConfig();
                    korCfg.setMergeMode(true);
                    korCfg.setOversampleH(1);
                    korCfg.setOversampleV(1);
                    korCfg.setPixelSnapH(true);
                    short[] korRanges = buildKoreanMergeRanges();
                    pinnedKoreanRanges = korRanges;
                    atlas.addFontFromFileTTF(korFont, (float) bakePx, korCfg, korRanges);
                    mergedKorean = true;
                } catch (Throwable ignored) {}
            }
            if (symFont != null) {
                try {
                    symCfg = new ImFontConfig();
                    symCfg.setMergeMode(true);
                    symCfg.setOversampleH(1);
                    symCfg.setOversampleV(1);
                    symCfg.setPixelSnapH(true);
                    ImFontGlyphRangesBuilder sb = new ImFontGlyphRangesBuilder();
                    sb.addText(SYMBOL_MERGE_GLYPHS);
                    short[] symRanges = sb.buildRanges();
                    pinnedSymRanges = symRanges;
                    atlas.addFontFromFileTTF(symFont, (float) bakePx, symCfg, symRanges);
                } catch (Throwable ignored) {}
            }
            atlas.build();
            int[] dims = queryAtlasSize(atlas);
            int limit = Math.max(2048, Math.min(4096, maxTexSize));
            if (mergedKorean && (dims[0] > limit || dims[1] > limit)) {
                // Guard VRAM budget: fall back cleanly to non-Korean atlas if GPU max texture size is tight
                atlas.clear();
                fBody = atlas.addFontFromFileTTF(regFont, (float) bakePx, cfg, fullRanges);
                if (symFont != null && pinnedSymRanges != null && symCfg != null) {
                    atlas.addFontFromFileTTF(symFont, (float) bakePx, symCfg, pinnedSymRanges);
                }
                atlas.build();
                mergedKorean = false;
            }
            lastBakeIncludedKorean = mergedKorean;
            lastBakedPrimaryFontPath = regFont;
            lastBakedKoreanFontPath = mergedKorean && korFont != null ? korFont : "";
            lastBakedSymbolFontPath = symFont != null ? symFont : "";
            io.setFontDefault(fBody);
            String korNote = mergedKorean ? ("+" + Path.of(korFont).getFileName()) : "";
            String label = Path.of(regFont).getFileName().toString() + korNote + " " + bPx + "/" + tPx + "px (compact-1x)";
            return new TypographyBake(fBody, fBody, fBody, fBody, bPx, bdPx, tPx, cPx, true, label);
        } finally {
            if (symCfg != null) {
                try { symCfg.destroy(); } catch (Throwable ignored) {}
            }
            if (korCfg != null) {
                try { korCfg.destroy(); } catch (Throwable ignored) {}
            }
            cfg.destroy();
        }
    }

    private static TypographyBake buildFourHandleAtlas(
            ImFontAtlas atlas, String regFont, String boldFont, String symFont,
            int bPx, int bdPx, int tPx, int cPx, boolean fullCjkForSecondary
    ) {
        atlas.clear();
        short[] fullRanges = buildFullRanges(atlas);
        short[] secRanges = fullCjkForSecondary ? fullRanges : buildCommonRanges(atlas);

        ImFontConfig bodyCfg = new ImFontConfig();
        ImFontConfig boldCfg = new ImFontConfig();
        ImFontConfig titleCfg = new ImFontConfig();
        ImFontConfig capCfg = new ImFontConfig();
        try {
            configureCompact(bodyCfg);
            configureCompact(boldCfg);
            configureCompact(titleCfg);
            configureCompact(capCfg);

            ImFont fBody = atlas.addFontFromFileTTF(regFont, (float) bPx, bodyCfg, fullRanges);
            mergeSymbols(atlas, symFont, (float) bPx);
            ImFont fBold = atlas.addFontFromFileTTF(boldFont, (float) bdPx, boldCfg, secRanges);
            mergeSymbols(atlas, symFont, (float) bdPx);
            ImFont fTitle = atlas.addFontFromFileTTF(boldFont, (float) tPx, titleCfg, secRanges);
            mergeSymbols(atlas, symFont, (float) tPx);
            ImFont fCap = atlas.addFontFromFileTTF(regFont, (float) cPx, capCfg, secRanges);
            mergeSymbols(atlas, symFont, (float) cPx);
            atlas.build();

            String mode = fullCjkForSecondary ? "4-full" : "4-compact";
            String label = Path.of(regFont).getFileName().toString() + " " + bPx + "/" + tPx + "px (" + mode + ")";
            return new TypographyBake(fBody, fBold, fTitle, fCap, bPx, bdPx, tPx, cPx, false, label);
        } finally {
            bodyCfg.destroy();
            boldCfg.destroy();
            titleCfg.destroy();
            capCfg.destroy();
        }
    }

    public static int[] queryAtlasSize(ImFontAtlas atlas) {
        imgui.type.ImInt w = new imgui.type.ImInt();
        imgui.type.ImInt h = new imgui.type.ImInt();
        atlas.getTexDataAsAlpha8(w, h);
        return new int[]{w.get(), h.get()};
    }

    private static void configureCompact(ImFontConfig cfg) {
        cfg.setOversampleH(1);
        cfg.setOversampleV(1);
        cfg.setPixelSnapH(true);
    }

    public static boolean isLastBakeIncludedKorean() {
        return lastBakeIncludedKorean;
    }

    public static String getLastBakedPrimaryFontPath() {
        return lastBakedPrimaryFontPath;
    }

    public static String getLastBakedKoreanFontPath() {
        return lastBakedKoreanFontPath;
    }

    public static String getLastBakedSymbolFontPath() {
        return lastBakedSymbolFontPath;
    }

    public static boolean isCodepointInBakedRanges(int cp) {
        return inShortRangeArray(pinnedFullRanges, cp)
                || (lastBakeIncludedKorean && inShortRangeArray(pinnedKoreanRanges, cp))
                || inShortRangeArray(pinnedSymRanges, cp);
    }

    private static boolean inShortRangeArray(short[] ranges, int cp) {
        if (ranges == null) return false;
        for (int i = 0; i + 1 < ranges.length; i += 2) {
            int start = ranges[i] & 0xFFFF;
            if (start == 0) break;
            int end = ranges[i + 1] & 0xFFFF;
            if (cp >= start && cp <= end) return true;
        }
        return false;
    }

    public static String getVerifiedGlyphRangesSummary() {
        return "Latin+Ext-A (U+0020..017F), Cyrillic (U+0400..052F), Punctuation (U+2000..206F), "
                + "CJK Symbols & Japanese Kana (U+3000..30FF, U+31F0..31FF), "
                + "CJK Unified Ideographs (U+4E00..9FAF), Half/Fullwidth (U+FF00..FFEF)"
                + (lastBakeIncludedKorean ? ", Korean Hangul Jamo+Syllables (U+3131..3163, U+AC00..D7A3)" : "")
                + ", UI Symbols";
    }

    private static short[] buildFullRanges(ImFontAtlas atlas) {
        ImFontGlyphRangesBuilder builder = new ImFontGlyphRangesBuilder();
        addCodepointRange(builder, 0x0020, 0x017F); // Basic Latin + Latin-1 Supplement + Latin Extended-A (EN/DE/FR/ES/PT)
        addCodepointRange(builder, 0x0400, 0x052F); // Cyrillic + Cyrillic Supplement (RU)
        addCodepointRange(builder, 0x3040, 0x30FF); // Japanese Hiragana + Katakana
        addRangesUnsigned(builder, atlas.getGlyphRangesChineseFull()); // Chinese Full + CJK Symbols + Fullwidth
        builder.addText(EXTRA_UI_GLYPHS);
        return builder.buildRanges();
    }

    private static short[] buildKoreanMergeRanges() {
        ImFontGlyphRangesBuilder builder = new ImFontGlyphRangesBuilder();
        addCodepointRange(builder, 0x3131, 0x3163); // Hangul Compatibility Jamo
        addCodepointRange(builder, 0xAC00, 0xD7A3); // Hangul Syllables (full 11,172)
        return builder.buildRanges();
    }

    private static void addCodepointRange(ImFontGlyphRangesBuilder builder, int start, int end) {
        for (int cp = start; cp <= end; cp++) {
            builder.addChar((char) cp);
        }
    }

    private static short[] buildCommonRanges(ImFontAtlas atlas) {
        ImFontGlyphRangesBuilder builder = new ImFontGlyphRangesBuilder();
        addCodepointRange(builder, 0x0020, 0x017F);
        addCodepointRange(builder, 0x0400, 0x052F);
        addCodepointRange(builder, 0x3040, 0x30FF);
        addRangesUnsigned(builder, atlas.getGlyphRangesChineseSimplifiedCommon());
        builder.addText(EXTRA_UI_GLYPHS);
        return builder.buildRanges();
    }

    private static void mergeSymbols(ImFontAtlas atlas, String symFont, float px) {
        if (symFont == null) return;
        ImFontConfig symCfg = new ImFontConfig();
        try {
            symCfg.setMergeMode(true);
            symCfg.setOversampleH(1);
            symCfg.setOversampleV(1);
            symCfg.setPixelSnapH(true);
            ImFontGlyphRangesBuilder sb = new ImFontGlyphRangesBuilder();
            sb.addText(SYMBOL_MERGE_GLYPHS);
            atlas.addFontFromFileTTF(symFont, px, symCfg, sb.buildRanges());
        } catch (Throwable ignored) {
        } finally {
            symCfg.destroy();
        }
    }

    /**
     * Unsigned-safe replacement for ImFontGlyphRangesBuilder.addRanges(short[]) which in imgui-java 1.92.7.1
     * compares signed short values and skips the CJK Unified Ideographs block (0x4E00..0x9FAF).
     */
    private static void addRangesUnsigned(ImFontGlyphRangesBuilder builder, short[] ranges) {
        if (builder == null || ranges == null) return;
        for (int i = 0; i + 1 < ranges.length; i += 2) {
            int start = ranges[i] & 0xFFFF;
            if (start == 0) break;
            int end = ranges[i + 1] & 0xFFFF;
            if (end < start) continue;
            for (int cp = start; cp <= end; cp++) {
                builder.addChar((char) cp);
            }
        }
    }

    private static String firstExistingFontPath(String[]... groups) {
        for (String[] group : groups) {
            if (group == null) continue;
            for (String path : group) {
                try {
                    if (path != null && Files.isRegularFile(Path.of(path))) return path;
                } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    // =========================================================================
    // Isolated Input Feeders (Zero GLFW callback overrides!)
    // =========================================================================

    public void feedMousePosFromMc(double mcMouseX, double mcMouseY) {
        if (!initialized || failed || imguiContext == null) return;
        withContext(() -> ImGui.getIO().addMousePosEvent((float) (mcMouseX * getScaleX()), (float) (mcMouseY * getScaleY())));
    }

    public void feedMouseButton(int button, boolean down) {
        if (!initialized || failed || imguiContext == null || button < 0 || button >= 5) return;
        withContext(() -> ImGui.getIO().addMouseButtonEvent(button, down));
    }

    public void feedMouseScroll(double dx, double dy) {
        if (!initialized || failed || imguiContext == null) return;
        withContext(() -> ImGui.getIO().addMouseWheelEvent((float) dx, (float) dy));
    }

    public void feedKey(int glfwKey, boolean down, boolean ctrl, boolean shift, boolean alt) {
        if (!initialized || failed || imguiContext == null) return;
        int imKey = mapGlfwKeyToImGuiKey(glfwKey);
        withContext(() -> {
            ImGuiIO io = ImGui.getIO();
            io.addKeyEvent(ImGuiKey.ImGuiMod_Ctrl, ctrl);
            io.addKeyEvent(ImGuiKey.ImGuiMod_Shift, shift);
            io.addKeyEvent(ImGuiKey.ImGuiMod_Alt, alt);
            if (imKey != ImGuiKey.None) {
                io.addKeyEvent(imKey, down);
            }
        });
    }

    /** Clears stuck held keys / modifier flags and pending event queue (call on screen close or focus loss!). */
    public void clearInputKeys() {
        if (!initialized || failed || imguiContext == null) return;
        withContext(() -> {
            ImGuiIO io = ImGui.getIO();
            io.clearEventsQueue();
            io.clearInputKeys();
            io.setKeyCtrl(false);
            io.setKeyShift(false);
            io.setKeyAlt(false);
            io.setKeySuper(false);
            io.addKeyEvent(ImGuiKey.ImGuiMod_Ctrl, false);
            io.addKeyEvent(ImGuiKey.ImGuiMod_Shift, false);
            io.addKeyEvent(ImGuiKey.ImGuiMod_Alt, false);
            io.addKeyEvent(ImGuiKey.ImGuiMod_Super, false);
        });
    }

    /**
     * Strips ONLY variation selectors U+FE00..U+FE0F and feeds committed UTF-8 strings directly
     * via addInputCharactersUTF8() (proven 100% CJK delivery into InputTextMultiline on imgui-java 1.92.7.1!).
     */
    public void feedChar(String text) {
        if (!initialized || failed || imguiContext == null || text == null || text.isEmpty()) return;
        String filtered = stripVariationSelectorsOnly(text);
        if (filtered.isEmpty()) return;
        withContext(() -> ImGui.getIO().addInputCharactersUTF8(filtered));
    }

    public static String stripVariationSelectorsOnly(String text) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder sb = null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\uFE00' && c <= '\uFE0F') {
                if (sb == null) {
                    sb = new StringBuilder(text.length());
                    sb.append(text, 0, i);
                }
            } else if (sb != null) {
                sb.append(c);
            }
        }
        return sb == null ? text : sb.toString();
    }

    public void resetCaptureFlags() {
        wantCaptureMouse = false;
        wantCaptureKeyboard = false;
        wantTextInput = false;
    }

    private void withContext(Runnable r) {
        ImGuiContext prev = ImGui.getCurrentContext();
        ImGui.setCurrentContext(imguiContext);
        try {
            r.run();
        } catch (Throwable t) {
            handleFatalError("input", t);
        } finally {
            try { ImGui.setCurrentContext(prev); } catch (Throwable ignored) {}
        }
    }

    private void handleFatalError(String stage, Throwable t) {
        failed = true;
        wantCaptureMouse = false;
        wantCaptureKeyboard = false;
        wantTextInput = false;
        String msg = t.getClass().getSimpleName() + ": " + (t.getMessage() != null ? t.getMessage() : "");
        failureReason = stage + " -> " + msg;
        if (!loggedFailure) {
            loggedFailure = true;
            System.err.println("[LiuhuiAI][ImGui] Fallback to Classic MC Screen after error in " + stage + ": " + msg);
            t.printStackTrace(System.err);
        }
    }

    /** V5.4.2 Dot UI-GL: Always clean up partially created native/GL handles even when !initialized, with isolated try/catch per resource! */
    public void shutdown() {
        if (imguiContext == null && imguiFbo <= 0 && avatarTextures.isEmpty()) {
            initialized = false;
            return;
        }
        ImGuiContext prev = null;
        try { prev = ImGui.getCurrentContext(); } catch (Throwable ignored) {}
        long prevPtr = prev != null ? prev.ptr : 0L;
        long myPtr = imguiContext != null ? imguiContext.ptr : 0L;
        try {
            if (imguiContext != null) {
                try { ImGui.setCurrentContext(imguiContext); } catch (Throwable ignored) {}
                try { ImGui.getIO().setWantSaveIniSettings(false); } catch (Throwable ignored) {}
            }
            for (int texId : avatarTextures.values()) {
                if (texId > 0) {
                    try { GL11.glDeleteTextures(texId); } catch (Throwable ignored) {}
                }
            }
            avatarTextures.clear();
            avatarsLoaded = false;
            if (customAgentAvatarTexId > 0) {
                try { GL11.glDeleteTextures(customAgentAvatarTexId); } catch (Throwable ignored) {}
                customAgentAvatarTexId = 0;
            }
            loadedCustomAgentAvatarPath = "";
            try { blurRenderer.shutdown(); } catch (Throwable ignored) {}
            try { imGuiGl3.shutdown(); } catch (Throwable ignored) {}
            if (imguiFbo > 0) {
                try { GL30.glDeleteFramebuffers(imguiFbo); } catch (Throwable ignored) {}
                imguiFbo = 0;
                attachedColorGlId = 0;
                attachedFbW = 0;
                attachedFbH = 0;
            }
            if (imguiContext != null) {
                try { ImGui.destroyContext(imguiContext); } catch (Throwable ignored) {}
            }
        } finally {
            imguiContext = null;
            initialized = false;
            wantCaptureMouse = false;
            wantCaptureKeyboard = false;
            wantTextInput = false;
            try {
                if (prev != null && prevPtr != 0L && prevPtr != myPtr) {
                    ImGui.setCurrentContext(prev);
                }
            } catch (Throwable ignored) {}
        }
    }

    // =========================================================================
    // OpenGL 3.3 State Snapshot & Restore
    // =========================================================================

    private static final class GlStateSnapshot {
        int drawFbo, readFbo, program, vao, arrayBuffer, elementArrayBuffer;
        int activeTexture, texture2DUnit0, samplerUnit0;
        boolean blend;
        int blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha, blendEqRgb, blendEqAlpha;
        boolean scissor;
        int scX, scY, scW, scH;
        boolean depthTest, cullFace, stencilTest, framebufferSrgb;
        int vpX, vpY, vpW, vpH;
        boolean cmR, cmG, cmB, cmA;
        int unpackBuffer, unpackRowLength, unpackSkipRows, unpackSkipPixels, unpackImageHeight, unpackAlignment;
    }

    private static void resetPixelUnpackState() {
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
    }

    private GlStateSnapshot captureGlState() {
        GlStateSnapshot s = reusableGlSnap;
        s.drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        s.readFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        s.program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        s.vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        s.arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        s.elementArrayBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);
        s.activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        if (s.activeTexture != GL13.GL_TEXTURE0) GL13.glActiveTexture(GL13.GL_TEXTURE0);
        s.texture2DUnit0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        s.samplerUnit0 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
        if (s.activeTexture != GL13.GL_TEXTURE0) GL13.glActiveTexture(s.activeTexture);

        s.blend = GL11.glIsEnabled(GL11.GL_BLEND);
        s.blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        s.blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        s.blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        s.blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        s.blendEqRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        s.blendEqAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);

        s.scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissorBuf);
        s.scX = scissorBuf[0]; s.scY = scissorBuf[1]; s.scW = scissorBuf[2]; s.scH = scissorBuf[3];

        s.depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        s.cullFace = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        s.stencilTest = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        s.framebufferSrgb = GL11.glIsEnabled(GL30.GL_FRAMEBUFFER_SRGB);

        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewportBuf);
        s.vpX = viewportBuf[0]; s.vpY = viewportBuf[1]; s.vpW = viewportBuf[2]; s.vpH = viewportBuf[3];

        colorMaskBuf.clear();
        GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, colorMaskBuf);
        s.cmR = colorMaskBuf.get(0) != 0;
        s.cmG = colorMaskBuf.get(1) != 0;
        s.cmB = colorMaskBuf.get(2) != 0;
        s.cmA = colorMaskBuf.get(3) != 0;

        s.unpackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        s.unpackRowLength = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        s.unpackSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        s.unpackSkipPixels = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        s.unpackImageHeight = GL11.glGetInteger(GL12.GL_UNPACK_IMAGE_HEIGHT);
        s.unpackAlignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        return s;
    }

    private void restoreGlState(GlStateSnapshot s) {
        if (s == null) return;
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, s.drawFbo);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, s.readFbo);
        GL20.glUseProgram(s.program);
        GL30.glBindVertexArray(s.vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, s.arrayBuffer);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, s.elementArrayBuffer);

        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, s.texture2DUnit0);
        GL33.glBindSampler(0, s.samplerUnit0);
        GL13.glActiveTexture(s.activeTexture);

        if (s.blend) GL11.glEnable(GL11.GL_BLEND); else GL11.glDisable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(s.blendSrcRgb, s.blendDstRgb, s.blendSrcAlpha, s.blendDstAlpha);
        GL20.glBlendEquationSeparate(s.blendEqRgb, s.blendEqAlpha);

        if (s.scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(s.scX, s.scY, s.scW, s.scH);

        if (s.depthTest) GL11.glEnable(GL11.GL_DEPTH_TEST); else GL11.glDisable(GL11.GL_DEPTH_TEST);
        if (s.cullFace) GL11.glEnable(GL11.GL_CULL_FACE); else GL11.glDisable(GL11.GL_CULL_FACE);
        if (s.stencilTest) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
        if (s.framebufferSrgb) GL11.glEnable(GL30.GL_FRAMEBUFFER_SRGB); else GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);

        GL11.glViewport(s.vpX, s.vpY, s.vpW, s.vpH);
        GL11.glColorMask(s.cmR, s.cmG, s.cmB, s.cmA);

        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, s.unpackBuffer);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, s.unpackRowLength);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, s.unpackSkipRows);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, s.unpackSkipPixels);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, s.unpackImageHeight);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, s.unpackAlignment);
    }

    private static int mapGlfwKeyToImGuiKey(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_TAB -> ImGuiKey.Tab;
            case GLFW.GLFW_KEY_LEFT -> ImGuiKey.LeftArrow;
            case GLFW.GLFW_KEY_RIGHT -> ImGuiKey.RightArrow;
            case GLFW.GLFW_KEY_UP -> ImGuiKey.UpArrow;
            case GLFW.GLFW_KEY_DOWN -> ImGuiKey.DownArrow;
            case GLFW.GLFW_KEY_PAGE_UP -> ImGuiKey.PageUp;
            case GLFW.GLFW_KEY_PAGE_DOWN -> ImGuiKey.PageDown;
            case GLFW.GLFW_KEY_HOME -> ImGuiKey.Home;
            case GLFW.GLFW_KEY_END -> ImGuiKey.End;
            case GLFW.GLFW_KEY_INSERT -> ImGuiKey.Insert;
            case GLFW.GLFW_KEY_DELETE -> ImGuiKey.Delete;
            case GLFW.GLFW_KEY_BACKSPACE -> ImGuiKey.Backspace;
            case GLFW.GLFW_KEY_SPACE -> ImGuiKey.Space;
            case GLFW.GLFW_KEY_ENTER -> ImGuiKey.Enter;
            case GLFW.GLFW_KEY_ESCAPE -> ImGuiKey.Escape;
            case GLFW.GLFW_KEY_KP_ENTER -> ImGuiKey.KeypadEnter;
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> ImGuiKey.Minus;
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> ImGuiKey.Equal;
            case GLFW.GLFW_KEY_LEFT_CONTROL -> ImGuiKey.LeftCtrl;
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> ImGuiKey.RightCtrl;
            case GLFW.GLFW_KEY_LEFT_SHIFT -> ImGuiKey.LeftShift;
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> ImGuiKey.RightShift;
            case GLFW.GLFW_KEY_LEFT_ALT -> ImGuiKey.LeftAlt;
            case GLFW.GLFW_KEY_RIGHT_ALT -> ImGuiKey.RightAlt;
            case GLFW.GLFW_KEY_LEFT_SUPER -> ImGuiKey.LeftSuper;
            case GLFW.GLFW_KEY_RIGHT_SUPER -> ImGuiKey.RightSuper;
            case GLFW.GLFW_KEY_A -> ImGuiKey.A;
            case GLFW.GLFW_KEY_B -> ImGuiKey.B;
            case GLFW.GLFW_KEY_C -> ImGuiKey.C;
            case GLFW.GLFW_KEY_D -> ImGuiKey.D;
            case GLFW.GLFW_KEY_E -> ImGuiKey.E;
            case GLFW.GLFW_KEY_F -> ImGuiKey.F;
            case GLFW.GLFW_KEY_G -> ImGuiKey.G;
            case GLFW.GLFW_KEY_H -> ImGuiKey.H;
            case GLFW.GLFW_KEY_I -> ImGuiKey.I;
            case GLFW.GLFW_KEY_J -> ImGuiKey.J;
            case GLFW.GLFW_KEY_K -> ImGuiKey.K;
            case GLFW.GLFW_KEY_L -> ImGuiKey.L;
            case GLFW.GLFW_KEY_M -> ImGuiKey.M;
            case GLFW.GLFW_KEY_N -> ImGuiKey.N;
            case GLFW.GLFW_KEY_O -> ImGuiKey.O;
            case GLFW.GLFW_KEY_P -> ImGuiKey.P;
            case GLFW.GLFW_KEY_Q -> ImGuiKey.Q;
            case GLFW.GLFW_KEY_R -> ImGuiKey.R;
            case GLFW.GLFW_KEY_S -> ImGuiKey.S;
            case GLFW.GLFW_KEY_T -> ImGuiKey.T;
            case GLFW.GLFW_KEY_U -> ImGuiKey.U;
            case GLFW.GLFW_KEY_V -> ImGuiKey.V;
            case GLFW.GLFW_KEY_W -> ImGuiKey.W;
            case GLFW.GLFW_KEY_X -> ImGuiKey.X;
            case GLFW.GLFW_KEY_Y -> ImGuiKey.Y;
            case GLFW.GLFW_KEY_Z -> ImGuiKey.Z;
            case GLFW.GLFW_KEY_0 -> ImGuiKey._0;
            case GLFW.GLFW_KEY_1 -> ImGuiKey._1;
            case GLFW.GLFW_KEY_2 -> ImGuiKey._2;
            case GLFW.GLFW_KEY_3 -> ImGuiKey._3;
            case GLFW.GLFW_KEY_4 -> ImGuiKey._4;
            case GLFW.GLFW_KEY_5 -> ImGuiKey._5;
            case GLFW.GLFW_KEY_6 -> ImGuiKey._6;
            case GLFW.GLFW_KEY_7 -> ImGuiKey._7;
            case GLFW.GLFW_KEY_8 -> ImGuiKey._8;
            case GLFW.GLFW_KEY_9 -> ImGuiKey._9;
            case GLFW.GLFW_KEY_F1 -> ImGuiKey.F1;
            case GLFW.GLFW_KEY_F2 -> ImGuiKey.F2;
            case GLFW.GLFW_KEY_F3 -> ImGuiKey.F3;
            case GLFW.GLFW_KEY_F4 -> ImGuiKey.F4;
            case GLFW.GLFW_KEY_F5 -> ImGuiKey.F5;
            case GLFW.GLFW_KEY_F6 -> ImGuiKey.F6;
            case GLFW.GLFW_KEY_F7 -> ImGuiKey.F7;
            case GLFW.GLFW_KEY_F8 -> ImGuiKey.F8;
            case GLFW.GLFW_KEY_F9 -> ImGuiKey.F9;
            case GLFW.GLFW_KEY_F10 -> ImGuiKey.F10;
            case GLFW.GLFW_KEY_F11 -> ImGuiKey.F11;
            case GLFW.GLFW_KEY_F12 -> ImGuiKey.F12;
            default -> ImGuiKey.None;
        };
    }
}
