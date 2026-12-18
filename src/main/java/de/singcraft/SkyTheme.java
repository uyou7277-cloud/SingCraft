package de.singcraft;

import net.minecraft.network.chat.Component;

enum SkyTheme {
    ORIGINAL, AURORA, ECLIPSE, TEMPEST, NEBULA, RIFT, GOLDEN, MOONRISE, ORBIT;

    final net.minecraft.resources.Identifier thumbnail = SingCraftClient.id("textures/gui/skies/"
            + name().toLowerCase(java.util.Locale.ROOT) + ".png");

    Component title() {
        return Component.translatable("singcraft.sky." + name().toLowerCase(java.util.Locale.ROOT));
    }

}
