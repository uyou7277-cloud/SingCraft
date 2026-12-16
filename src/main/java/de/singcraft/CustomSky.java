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
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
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
    private static Settings settings;

    static void initialize(Settings loaded) {
        settings = loaded;
    }

    static boolean active() {
        return settings != null && settings.skyTheme != SkyTheme.ORIGINAL;
    }

    public static void draw(GameRenderer renderer, CameraRenderState camera) {
        if (!active()) return;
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
        if (!WorldLyrics.submit(renderer.gameRenderState().levelRenderState, new PoseStack(), LYRICS)) return;
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix().mul(camera.viewRotationMatrix);
        try (var frame = renderer.featureRenderDispatcher().prepareFrame(LYRICS);
             var pass = RenderSystem.getDevice().createCommandEncoder()
                     .createRenderPass(() -> "SingCraft sky lyrics", target.getColorTextureView(), Optional.empty(),
                             target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, frame);
        } finally {
            view.popMatrix();
        }
    }
}
