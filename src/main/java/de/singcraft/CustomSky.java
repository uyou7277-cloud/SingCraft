package de.singcraft;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.Optional;
import java.util.OptionalDouble;

public final class CustomSky {
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(SingCraftClient.id("pipeline/firmament"))
            .withVertexShader(SingCraftClient.id("core/firmament"))
            .withFragmentShader(SingCraftClient.id("core/firmament"))
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER).build())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(new DepthStencilState(CompareOp.EQUAL, false))
            .withCull(false)
            .build());

    private static final long START = System.nanoTime();
    private static final SubmitNodeStorage LYRICS = new SubmitNodeStorage();
    private static final RenderStateDataKey<Border> BORDER = RenderStateDataKey.create(() -> "SingCraft world border");
    private static Settings settings;

    private record Border(WorldBorderRenderer renderer, WorldBorderRenderState state, Vec3 camera, double distance) {}

    static void initialize(Settings loaded) {
        settings = loaded;
    }

    static boolean active() {
        return settings != null && settings.skyTheme != SkyTheme.ORIGINAL;
    }

    public static boolean deferBorder(LevelRenderState level, WorldBorderRenderer renderer,
                                      WorldBorderRenderState state, Vec3 camera, double distance) {
        if (!active() || state.alpha <= 0) return false;
        level.setData(BORDER, new Border(renderer, state, camera, distance));
        return true;
    }

    public static void draw(GameRenderer renderer, CameraRenderState camera) {
        if (!active()) return;
        var level = renderer.gameRenderState().levelRenderState;
        var border = level.getData(BORDER);
        level.setData(BORDER, null);
        RenderTarget target = renderer.mainRenderTarget();
        // Only the camera orientation belongs in a skybox. Walking must cause no parallax.
        var inverse = new Matrix4f(camera.projectionMatrix).mul(camera.viewRotationMatrix).invert();
        float seconds = (System.nanoTime() - START) * 1.0e-9f;
        float farClip = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 0f : -1f;
        var uniforms = RenderSystem.getDynamicUniforms().writeTransform(inverse,
                new Vector4f(seconds, settings.skyTheme.ordinal(), farClip, 0));
        try (var pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "SingCraft sky", target.getColorTextureView(), Optional.empty(),
                        target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            pass.setUniform("DynamicTransforms", uniforms);
            pass.draw(3, 1, 0, 0);
        }
        boolean lyrics = WorldLyrics.submit(level, new PoseStack(), LYRICS);
        if (!lyrics && border == null) return;
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix().mul(camera.viewRotationMatrix);
        try (var frame = lyrics ? renderer.featureRenderDispatcher().prepareFrame(LYRICS) : null;
             var pass = RenderSystem.getDevice().createCommandEncoder()
                     .createRenderPass(() -> "SingCraft sky overlays", target.getColorTextureView(), Optional.empty(),
                             target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            if (frame != null) FeatureRenderDispatcher.renderAllFeatures(pass, frame);
            if (border != null) border.renderer.render(border.state, pass, border.camera, border.distance);
        } finally {
            view.popMatrix();
        }
    }
}
