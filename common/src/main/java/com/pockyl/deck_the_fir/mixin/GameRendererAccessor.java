package com.pockyl.deck_the_fir.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** How wide the view is right now, zooms and the station's own camera included. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Invoker("getFov")
    float deck_the_fir$fov(Camera camera, float partialTick, boolean useFovSetting);
}
