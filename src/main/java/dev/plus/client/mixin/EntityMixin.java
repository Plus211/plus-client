package dev.plus.client.mixin;

import dev.plus.client.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getPickRadius", at = @At("HEAD"), cancellable = true)
    private void plus$hitbox(CallbackInfoReturnable<Float> cir) {
        Hooks.pickCalls++;
        if (Hooks.hitbox <= 0) return;
        Entity self = (Entity) (Object) this;
        if (self instanceof Player && self != Minecraft.getInstance().player) {
            cir.setReturnValue((float) Hooks.hitbox);
        }
    }
}
