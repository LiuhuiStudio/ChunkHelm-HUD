package net.liuhui.ai.hud.mixin;

import net.liuhui.ai.hud.imgui.AiImGuiStudio;
import net.minecraft.class_757;
import net.minecraft.class_9779;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Single minimal audited Mixin for LiuhuiAI HUD V4.0 Dear ImGui Desktop Studio:
 * hooks GameRenderer.render() TAIL so Dear ImGui renders crisply on top of MC's main RenderTarget
 * right before MinecraftClient blits it to screen (100% compatible with Sodium/Iris/Axiom/LiuhuiInfra3D).
 */
@Mixin(class_757.class)
public abstract class GameRendererAiImGuiMixin {
    @Inject(method = "method_3192(Lnet/minecraft/class_9779;Z)V", at = @At("TAIL"))
    private void liuhuiAiHud$onGameRendererFrameEnd(class_9779 tickCounter, boolean tick, CallbackInfo ci) {
        AiImGuiStudio.onGameRendererFrameEnd();
    }
}
