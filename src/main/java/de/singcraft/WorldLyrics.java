package de.singcraft;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

final class WorldLyrics {
    private static final RenderStateDataKey<List<TextState>> STATE = RenderStateDataKey.create(() -> "SingCraft lyrics");
    static final float[][] GLOW_OFFSETS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {0.71f, 0.71f}, {-0.71f, 0.71f}, {0.71f, -0.71f}, {-0.71f, -0.71f}
    };
    private final Settings settings;
    private final LyricsPlayback playback;
    private ClientLevel level;
    private final LyricSequence sequence = new LyricSequence();
    private Anchor previousAnchor;
    private Anchor anchor;
    private boolean slideDown;
    private Lyrics.Source credit;

    WorldLyrics(Settings settings, LyricsPlayback playback) {
        this.settings = settings;
        this.playback = playback;
    }

    void extract(LevelExtractionContext context) {
        var client = Minecraft.getInstance();
        var frame = playback.frame(settings);
        context.levelState().setData(STATE, null);
        credit = null;
        int active = frame == null ? -1 : frame.lyrics().activeLine(frame.position());
        if (client.player == null || active < 0) {
            LyricLight.update(null, null, 0);
            sequence.clear();
            level = null;
            return;
        }
        if (level != context.level() || anchor == null || anchor.sky() != settings.sky) {
            sequence.clear();
            level = context.level();
        }
        var last = sequence.current();
        boolean newLine = sequence.update(frame.lyrics(), active, settings.wordsPerGroup, frame.position());
        if (last != sequence.current()) {
            previousAnchor = anchor;
            if (newLine || settings.repositionPerGroup) {
                double aspect = (double) client.getWindow().getWidth() / Math.max(1, client.getWindow().getHeight());
                anchor = createAnchor(context.camera(), context.level(), aspect);
            }
            // Choose once at the boundary, so moving the camera cannot reverse a slide mid-frame.
            slideDown = sequence.previous() != null && previousAnchor != anchor
                    && anchor.elevation(context.camera()) > previousAnchor.elevation(context.camera());
        }
        if (client.gui.hud.isHidden()) {
            LyricLight.update(null, null, 0);
            return;
        }

        LyricLight.update(context.level(), anchor.position(), settings.light);
        var current = draw(client.font, sequence.current(), anchor, frame.position());
        if (sequence.previous() != null && settings.motion > 0) {
            var previous = draw(client.font, sequence.previous(), previousAnchor, frame.position());
            context.levelState().setData(STATE, List.of(previous, current));
        } else {
            context.levelState().setData(STATE, List.of(current));
        }
        credit = frame.lyrics().source();
    }

    private TextState draw(Font font, LyricSequence.Cue cue, Anchor placement, long position) {
        var motion = sequence.motion(cue, position, settings.motion);
        if (slideDown && sequence.previous() != null) {
            motion = new LyricSequence.Motion(motion.alpha(), motion.scale(), -motion.slide());
        }
        var drawing = cue.animation().layout(font, settings, position, placement.wrapWidth(), motion);
        return new TextState(placement, drawing, settings.glow, settings.colors.highlight,
                settings.shadow, settings.seeThrough && !placement.sky() ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL);
    }

    static FormattedCharSequence tint(FormattedCharSequence row, int color) {
        return sink -> row.accept((index, style, codepoint) -> sink.accept(index, style.withColor(color), codepoint));
    }

    private Anchor createAnchor(Camera camera, ClientLevel level, double aspect) {
        var random = ThreadLocalRandom.current();
        double depth = settings.distance * random.nextDouble(0.88, 1.12);
        double halfHeight = depth * Math.tan(Math.toRadians(camera.getFov() * 0.5));
        double halfWidth = halfHeight * aspect;
        double horizontalOffset = halfWidth * random.nextDouble(-0.27, 0.27);
        double verticalOffset = Math.min(settings.height * random.nextDouble(0.8, 1.2), halfHeight * 0.43);
        Vec3 offset = new Vec3(camera.forwardVector()).scale(depth)
                .add(new Vec3(camera.leftVector()).scale(horizontalOffset))
                .add(new Vec3(camera.upVector()).scale(verticalOffset));
        Vec3 origin = camera.position();
        int wrap = Math.clamp((int) (halfWidth * 1.05 / settings.size), 32, 155);
        if (settings.sky) {
            double azimuth = Math.atan2(-offset.x, offset.z);
            double elevation = Math.clamp(Math.atan2(offset.y, offset.horizontalDistance()),
                    Math.toRadians(9), Math.toRadians(87));
            Vec3 direction = new Vec3(-Math.sin(azimuth) * Math.cos(elevation), Math.sin(elevation),
                    Math.cos(azimuth) * Math.cos(elevation));
            var rotation = new Quaternionf().rotationYXZ((float) (Math.PI - azimuth), (float) elevation, 0);
            Vec3 nearby = direction.scale(Math.min(depth, 10));
            Vec3 localLight = origin.add(clearOffset(camera, level, new Vec3(nearby.x, Math.min(3, nearby.y), nearby.z)));
            return new Anchor(localLight, rotation, (float) (settings.size / depth * 0.78), wrap, direction);
        }
        double scale = settings.size;
        if (!settings.seeThrough) {
            Vec3 clear = clearOffset(camera, level, offset);
            scale *= clear.length() / offset.length();
            offset = clear;
        }
        return new Anchor(origin.add(offset), new Quaternionf(camera.rotation()), (float) scale, wrap, null);
    }

    private static Vec3 clearOffset(Camera camera, ClientLevel level, Vec3 offset) {
        Vec3 origin = camera.position();
        var hit = level.clip(new ClipContext(origin, origin.add(offset),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, camera.entity()));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return offset.scale(Math.clamp(origin.distanceTo(hit.getLocation()) * 0.74, 0.13, offset.length())
                    / offset.length());
        }
        return offset;
    }

    Lyrics.Source credit() {
        return credit;
    }

    static void submit(LevelRenderContext context) {
        if (!CustomSky.active()) submit(context.levelState(), context.poseStack(), context.submitNodeCollector());
    }

    static boolean submit(LevelRenderState state, PoseStack pose, SubmitNodeCollector collector) {
        var layers = state.getData(STATE);
        if (layers == null) return false;
        for (TextState text : layers) {
            if (text.drawing().alpha() >= 5) submitLayer(state, pose, collector, text);
        }
        return true;
    }

    private static void submitLayer(LevelRenderState state, PoseStack pose, SubmitNodeCollector collector, TextState text) {
        Anchor anchor = text.anchor();
        var camera = state.cameraRenderState;
        Vec3 relative = anchor.position().subtract(camera.pos);
        float scale = anchor.scale();
        if (anchor.sky()) {
            float skyDistance = Math.max(12,
                    Math.min(camera.depthFar * 0.88f, camera.fogData.renderDistanceStart * 0.96f));
            relative = anchor.skyDirection().scale(skyDistance);
            scale *= skyDistance;
        }
        pose.pushPose();
        pose.translate(relative.x, relative.y, relative.z);
        pose.rotate(anchor.orientation());
        var drawing = text.drawing();
        scale *= drawing.scale();
        pose.scale(scale, -scale, scale);
        pose.translate(0, drawing.slide(), 0);
        if (text.glow() > 0) submitGlow(collector, pose, text);
        for (var piece : drawing.pieces()) {
            collector.submitText(pose, piece.x(), piece.y(), piece.text(), text.shadow(),
                    text.mode(), LightCoordsUtil.FULL_BRIGHT, drawing.alpha() << 24 | 0xffffff, 0, 0);
        }
        pose.popPose();
    }

    static int glowAlpha(int opacity, int glow) {
        return glow == 0 ? 0 : Math.round(opacity * (.115f + .15f * glow / 100f));
    }

    static float glowRadius(int glow) {
        return .22f + .5f * glow / 100f;
    }

    private static void submitGlow(SubmitNodeCollector collector, PoseStack pose, TextState text) {
        int alpha = glowAlpha(text.drawing().alpha(), text.glow());
        if (alpha < 26) {
            return;
        }
        float radius = glowRadius(text.glow());
        pose.pushPose();
        pose.translate(0, 0, -0.12f);
        for (var piece : text.drawing().pieces()) {
            var glow = tint(piece.text(), text.highlight());
            for (float[] offset : GLOW_OFFSETS) {
                collector.submitText(pose, piece.x() + offset[0] * radius,
                        piece.y() + offset[1] * radius, glow, false, text.mode(),
                        LightCoordsUtil.FULL_BRIGHT, alpha << 24 | 0xffffff, 0, 0);
            }
        }
        pose.popPose();
    }

    private record Anchor(Vec3 position, Quaternionfc orientation, float scale, int wrapWidth, Vec3 skyDirection) {
        double elevation(Camera camera) {
            Vec3 direction = sky() ? skyDirection : position.subtract(camera.position()).normalize();
            return direction.dot(new Vec3(camera.upVector()));
        }

        boolean sky() {
            return skyDirection != null;
        }
    }

    private record TextState(Anchor anchor, LyricAnimation.Frame drawing, int glow, int highlight,
                             boolean shadow, Font.DisplayMode mode) {}
}
