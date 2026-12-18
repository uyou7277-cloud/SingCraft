package de.singcraft.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.commands.RenderPass;
import de.singcraft.CustomSky;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class WorldBorderMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    // Classic transparency writes depth even where the border is almost invisible.
    // Leave the separate order-independent transparency passes alone.
    @WrapWithCondition(method = "executeClassicTransparency", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/WorldBorderRenderer;render(Lnet/minecraft/client/renderer/state/level/WorldBorderRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/world/phys/Vec3;D)V"))
    private boolean singcraft$renderBorderNow(WorldBorderRenderer renderer, WorldBorderRenderState border,
                                              RenderPass pass, Vec3 camera, double distance) {
        return !CustomSky.deferBorder(levelRenderState, renderer, border, camera, distance);
    }
}
