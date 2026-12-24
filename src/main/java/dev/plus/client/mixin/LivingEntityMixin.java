package dev.plus.client.mixin;

import dev.plus.client.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "getCurrentSwingDuration", at = @At("HEAD"), cancellable = true)
    private void plus$swing(CallbackInfoReturnable<Integer> cir) {
        Hooks.swingCalls++;
        if (Hooks.swingDuration > 0 && (Object) this == Minecraft.getInstance().player) {
            cir.setReturnValue(Hooks.swingDuration);
        }
    }
}
