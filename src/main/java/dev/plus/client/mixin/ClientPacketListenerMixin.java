package dev.plus.client.mixin;

import dev.plus.client.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
    @Inject(method = "handleSetEntityMotion", at = @At("HEAD"), cancellable = true)
    private void plus$knockback(ClientboundSetEntityMotionPacket packet, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (!Hooks.kbOn || mc.player == null || !mc.isSameThread()) return;
        if (packet.getId() != mc.player.getId()) return;
        Vec3 m = packet.getMovement();
        mc.player.setDeltaMovement(m.x * Hooks.kbH, m.y * Hooks.kbV, m.z * Hooks.kbH);
        ci.cancel();
    }
}
