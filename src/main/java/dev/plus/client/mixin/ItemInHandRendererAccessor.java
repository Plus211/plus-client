package dev.plus.client.mixin;

import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemInHandRenderer.class)
public interface ItemInHandRendererAccessor {
    @Accessor("mainHandHeight")
    void plus$setMainHandHeight(float v);

    @Accessor("oMainHandHeight")
    void plus$setOMainHandHeight(float v);
}
