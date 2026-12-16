package de.singcraft;

import dev.lambdaurora.lambdynlights.api.DynamicLightsContext;
import dev.lambdaurora.lambdynlights.api.DynamicLightsInitializer;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehavior;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehaviorManager;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class LyricLightInitializer implements DynamicLightsInitializer, LyricLight.Output {
    private DynamicLightBehaviorManager lights;
    private ClientLevel level;
    private Point source;

    @Override
    public void onInitializeDynamicLights(DynamicLightsContext context) {
        lights = context.dynamicLightBehaviorManager();
        LyricLight.connect(this);
    }

    @Override
    public void update(ClientLevel world, Vec3 position, int luminance) {
        boolean emit = world != null && position != null && luminance > 0;
        if (emit ? level == world && source != null && source.luminance() == luminance
                && source.position().equals(position) : source == null) {
            return;
        }
        lights.remove(source);
        source = emit ? new Point(position, luminance) : null;
        level = emit ? world : null;
        if (source != null) {
            lights.add(source);
        }
    }

    private record Point(Vec3 position, int luminance) implements DynamicLightBehavior {
        @Override
        public double lightAtPos(BlockPos pos, double falloffRatio) {
            double distance = Math.sqrt(position.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
            return Math.max(0, luminance - distance * falloffRatio);
        }

        @Override
        public BoundingBox getBoundingBox() {
            var center = BlockPos.containing(position);
            return new BoundingBox(center.getX(), center.getY(), center.getZ(),
                    center.getX() + 1, center.getY() + 1, center.getZ() + 1);
        }

        @Override
        public boolean hasChanged() {
            return false;
        }
    }
}
