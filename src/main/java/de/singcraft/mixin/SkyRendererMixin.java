package de.singcraft.mixin;

import de.singcraft.CustomSky;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class SkyRendererMixin {
    // Shader packs have finished compositing the world here. The world depth still
    // distinguishes the empty background from terrain before the hand pass begins.
    @Inject(method = "render3dHud", at = @At("HEAD"))
    private void singcraft$drawSky(CameraRenderState camera, PlayerRenderState player,
                                   OptionsRenderState options, boolean outline, CallbackInfo ci) {
        CustomSky.draw((GameRenderer)(Object)this, camera);
    }
}
