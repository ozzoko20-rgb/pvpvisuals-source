package dev.pvp.visuals.mixin;

import dev.pvp.visuals.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    /** Подменяет соотношение сторон 3D-проекции: растягивает картинку по горизонтали. HUD/GUI не затрагивает. */
    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), require = 0)
    private void pvpvisuals$aspect(CallbackInfoReturnable<Matrix4f> cir) {
        if (!Config.I.aspectEnabled) return;
        var win = MinecraftClient.getInstance().getWindow();
        if (win.getFramebufferHeight() <= 0) return;
        float cur = (float) win.getFramebufferWidth() / win.getFramebufferHeight();
        float target = Math.max(0.3f, Config.I.aspectRatio);
        cir.getReturnValue().scale(cur / target, 1f, 1f);
    }
}
