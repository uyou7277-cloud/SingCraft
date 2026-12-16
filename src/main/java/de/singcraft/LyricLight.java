package de.singcraft;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

final class LyricLight {
    private static Output output;

    private LyricLight() {}

    static void connect(Output renderer) {
        output = renderer;
    }

    static boolean available() {
        return output != null;
    }

    static void update(ClientLevel level, Vec3 position, int luminance) {
        if (output != null) {
            output.update(level, position, luminance);
        }
    }

    interface Output {
        void update(ClientLevel level, Vec3 position, int luminance);
    }
}
