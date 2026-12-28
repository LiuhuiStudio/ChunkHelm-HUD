package net.liuhui.ai.hud.imgui;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.nio.ByteBuffer;

/**
 * Lightweight OpenGL 3.3 Core (#version 150) 2-Pass 1/4-Resolution Dual-Kawase Frosted Glass Blur.
 *
 * Uses two compact RGBA8 textures + FBOs at max(64, fbW/4) x max(64, fbH/4) (< 1.5 MB VRAM even at 4K)
 * and a single empty VAO fullscreen triangle (zero VBO required). Saves and restores EVERY touched GL state.
 * Fails closed silently to disabled mode (getBlurredTextureId() == 0) on any GL/shader/FBO error.
 *
 * NOTE: Constructor performs ZERO OpenGL calls so class loading stays safe in headless unit tests.
 */
public final class AiKawaseBlurRenderer {

    private static final String VERT_SRC = """
            #version 150
            out vec2 vUv;
            void main() {
                vec2 pos = vec2(
                    (gl_VertexID == 1) ? 3.0 : -1.0,
                    (gl_VertexID == 2) ? 3.0 : -1.0
                );
                vUv = pos * 0.5 + 0.5;
                gl_Position = vec4(pos, 0.0, 1.0);
            }
            """;

    private static final String DOWN_FRAG_SRC = """
            #version 150
            uniform sampler2D uTex;
            uniform vec2 uHalfPixel;
            in vec2 vUv;
            out vec4 fragColor;
            void main() {
                vec4 sum = texture(uTex, vUv) * 4.0;
                sum += texture(uTex, vUv - uHalfPixel.xy);
                sum += texture(uTex, vUv + uHalfPixel.xy);
                sum += texture(uTex, vUv + vec2(uHalfPixel.x, -uHalfPixel.y));
                sum += texture(uTex, vUv - vec2(uHalfPixel.x, -uHalfPixel.y));
                fragColor = vec4(sum.rgb / 8.0, 1.0);
            }
            """;

    private static final String UP_FRAG_SRC = """
            #version 150
            uniform sampler2D uTex;
            uniform vec2 uHalfPixel;
            in vec2 vUv;
            out vec4 fragColor;
            void main() {
                vec4 sum = vec4(0.0);
                sum += texture(uTex, vUv + vec2(-uHalfPixel.x * 2.0, 0.0));
                sum += texture(uTex, vUv + vec2(-uHalfPixel.x,  uHalfPixel.y)) * 2.0;
                sum += texture(uTex, vUv + vec2(0.0,  uHalfPixel.y * 2.0));
                sum += texture(uTex, vUv + vec2( uHalfPixel.x,  uHalfPixel.y)) * 2.0;
                sum += texture(uTex, vUv + vec2( uHalfPixel.x * 2.0, 0.0));
                sum += texture(uTex, vUv + vec2( uHalfPixel.x, -uHalfPixel.y)) * 2.0;
                sum += texture(uTex, vUv + vec2(0.0, -uHalfPixel.y * 2.0));
                sum += texture(uTex, vUv + vec2(-uHalfPixel.x, -uHalfPixel.y)) * 2.0;
                fragColor = vec4(sum.rgb / 12.0, 1.0);
            }
            """;

    private boolean initialized = false;
    private boolean failed = false;
    private boolean loggedFailure = false;

    private int progDown = 0;
    private int progUp = 0;
    private int locDownTex = -1;
    private int locDownHalfPx = -1;
    private int locUpTex = -1;
    private int locUpHalfPx = -1;

    private int emptyVao = 0;
    private int fboA = 0;
    private int fboB = 0;
    private int texA = 0;
    private int texB = 0;
    private int targetW = 0;
    private int targetH = 0;
    private boolean hasValidBlur = false;

    private final int[] viewportBuf = new int[4];
    private ByteBuffer colorMaskBuf = null;

    public AiKawaseBlurRenderer() {}

    public int getBlurredTextureId() {
        return (!failed && initialized && hasValidBlur && texB > 0) ? texB : 0;
    }

    public boolean isFailed() {
        return failed;
    }

    public int renderBlur(int srcColorTexId, int fbW, int fbH) {
        if (failed || srcColorTexId <= 0 || fbW <= 0 || fbH <= 0) {
            return 0;
        }
        int tw = Math.max(64, fbW / 4);
        int th = Math.max(64, fbH / 4);

        if (colorMaskBuf == null) {
            colorMaskBuf = ByteBuffer.allocateDirect(4);
        }

        // Snapshot EVERY GL state touched by the blur pass
        int prevProg = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int prevTex2D = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevSampler = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
        int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewportBuf);
        int prevVpX = viewportBuf[0], prevVpY = viewportBuf[1], prevVpW = viewportBuf[2], prevVpH = viewportBuf[3];
        boolean prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        colorMaskBuf.clear();
        GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, colorMaskBuf);
        boolean prevCmR = colorMaskBuf.get(0) != 0;
        boolean prevCmG = colorMaskBuf.get(1) != 0;
        boolean prevCmB = colorMaskBuf.get(2) != 0;
        boolean prevCmA = colorMaskBuf.get(3) != 0;

        try {
            if (!initialized) {
                initResources();
            }
            if (tw != targetW || th != targetH) {
                allocateTargets(tw, th);
            }

            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColorMask(true, true, true, true);
            GL11.glViewport(0, 0, targetW, targetH);

            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL33.glBindSampler(0, 0);
            GL30.glBindVertexArray(emptyVao);

            // Pass 1: Downsample 4-tap Dual-Kawase from live MC framebuffer into FBO A
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fboA);
            GL20.glUseProgram(progDown);
            GL20.glUniform1i(locDownTex, 0);
            GL20.glUniform2f(locDownHalfPx, 1.5f / (float) Math.max(1, fbW), 1.5f / (float) Math.max(1, fbH));
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, srcColorTexId);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

            // Pass 2: Upsample/spread 8-tap Dual-Kawase from FBO A into FBO B
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fboB);
            GL20.glUseProgram(progUp);
            GL20.glUniform1i(locUpTex, 0);
            GL20.glUniform2f(locUpHalfPx, 1.75f / (float) targetW, 1.75f / (float) targetH);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texA);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

            hasValidBlur = true;
            return texB;
        } catch (Throwable t) {
            disableOnError(t);
            return 0;
        } finally {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GL20.glUseProgram(prevProg);
            GL30.glBindVertexArray(prevVao);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex2D);
            GL33.glBindSampler(0, prevSampler);
            GL13.glActiveTexture(prevActiveTex);
            GL11.glViewport(prevVpX, prevVpY, prevVpW, prevVpH);
            if (prevScissor) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (prevBlend) GL11.glEnable(GL11.GL_BLEND); else GL11.glDisable(GL11.GL_BLEND);
            if (prevDepth) GL11.glEnable(GL11.GL_DEPTH_TEST); else GL11.glDisable(GL11.GL_DEPTH_TEST);
            if (prevCull) GL11.glEnable(GL11.GL_CULL_FACE); else GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColorMask(prevCmR, prevCmG, prevCmB, prevCmA);
        }
    }

    private void initResources() {
        progDown = compileProgram(VERT_SRC, DOWN_FRAG_SRC, "KawaseDown");
        progUp = compileProgram(VERT_SRC, UP_FRAG_SRC, "KawaseUp");
        locDownTex = GL20.glGetUniformLocation(progDown, "uTex");
        locDownHalfPx = GL20.glGetUniformLocation(progDown, "uHalfPixel");
        locUpTex = GL20.glGetUniformLocation(progUp, "uTex");
        locUpHalfPx = GL20.glGetUniformLocation(progUp, "uHalfPixel");
        emptyVao = GL30.glGenVertexArrays();
        fboA = GL30.glGenFramebuffers();
        fboB = GL30.glGenFramebuffers();
        texA = createBlurTexture();
        texB = createBlurTexture();
        initialized = true;
    }

    private void allocateTargets(int tw, int th) {
        targetW = tw;
        targetH = th;
        hasValidBlur = false;

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texA);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, tw, th, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fboA);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texA, 0);
        if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Kawase FBO A incomplete");
        }

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texB);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, tw, th, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fboB);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texB, 0);
        if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Kawase FBO B incomplete");
        }
    }

    private static int createBlurTexture() {
        int id = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return id;
    }

    private static int compileProgram(String vertSrc, String fragSrc, String name) {
        int vs = 0;
        int fs = 0;
        int prog = 0;
        try {
            vs = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
            GL20.glShaderSource(vs, vertSrc);
            GL20.glCompileShader(vs);
            if (GL20.glGetShaderi(vs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(name + " vert compile failed: " + GL20.glGetShaderInfoLog(vs));
            }
            fs = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
            GL20.glShaderSource(fs, fragSrc);
            GL20.glCompileShader(fs);
            if (GL20.glGetShaderi(fs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(name + " frag compile failed: " + GL20.glGetShaderInfoLog(fs));
            }
            prog = GL20.glCreateProgram();
            GL20.glAttachShader(prog, vs);
            GL20.glAttachShader(prog, fs);
            GL20.glLinkProgram(prog);
            if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(name + " link failed: " + GL20.glGetProgramInfoLog(prog));
            }
            return prog;
        } catch (Throwable t) {
            if (prog > 0) GL20.glDeleteProgram(prog);
            throw t;
        } finally {
            if (vs > 0) GL20.glDeleteShader(vs);
            if (fs > 0) GL20.glDeleteShader(fs);
        }
    }

    private void disableOnError(Throwable t) {
        failed = true;
        hasValidBlur = false;
        cleanupGlObjects();
        if (!loggedFailure) {
            loggedFailure = true;
            System.err.println("[LiuhuiAI-HUD] Kawase frosted glass disabled (solid fallback): "
                    + t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    private void cleanupGlObjects() {
        try {
            if (fboA > 0) { GL30.glDeleteFramebuffers(fboA); fboA = 0; }
            if (fboB > 0) { GL30.glDeleteFramebuffers(fboB); fboB = 0; }
            if (texA > 0) { GL11.glDeleteTextures(texA); texA = 0; }
            if (texB > 0) { GL11.glDeleteTextures(texB); texB = 0; }
            if (emptyVao > 0) { GL30.glDeleteVertexArrays(emptyVao); emptyVao = 0; }
            if (progDown > 0) { GL20.glDeleteProgram(progDown); progDown = 0; }
            if (progUp > 0) { GL20.glDeleteProgram(progUp); progUp = 0; }
        } catch (Throwable ignored) {}
        initialized = false;
        hasValidBlur = false;
        targetW = 0;
        targetH = 0;
    }

    public void shutdown() {
        if (!initialized && fboA == 0 && fboB == 0 && texA == 0 && texB == 0 && progDown == 0 && progUp == 0) {
            return;
        }
        cleanupGlObjects();
    }
}
