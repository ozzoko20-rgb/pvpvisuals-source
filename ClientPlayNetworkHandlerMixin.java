package dev.pvp.visuals.mixin;

import dev.pvp.visuals.CombatStats;
import dev.pvp.visuals.Hud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    /** Статус 3 = смерть сущности, 35 = всплытие тотема бессмертия. */
    @Inject(method = "onEntityStatus", at = @At("HEAD"), require = 0)
    private void pvpvisuals$status(EntityStatusS2CPacket packet, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.isOnThread() || mc.world == null) return;
        int status = packet.getStatus();
        if (status != 3 && status != 35) return;
        Entity e = packet.getEntity(mc.world);
        if (e == null) return;
        if (status == 3) {
            CombatStats.died(e);
        } else if (e != mc.player) {
            Hud.pops.merge(e.getName().getString(), 1, Integer::sum);
        }
    }
}
