package de.singcraft;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;


import net.minecraft.util.ARGB;

import java.util.EnumMap;
import java.util.HexFormat;
import java.util.regex.Pattern;

final class LyricColorsScreen extends Screen {
    private final Studio.Preview preview = new Studio.Preview();
    private int rowHeight, stageHeight, panelHeight;
    private static final int BUTTON_HEIGHT = 20;
    private static final int HEX_WIDTH = 66;
    private static final int RESET_WIDTH = 82;
    private static final Pattern RGB = Pattern.compile("#?[0-9a-fA-F]{6}");
    private static final HexFormat HEX = HexFormat.of().withUpperCase();
    private static final LyricPalette.Role[] ROLES = LyricPalette.Role.values();
    private final Screen parent;
    private final Settings settings;
    private final LyricsPlayback playback;
    private final EnumMap<LyricPalette.Role, EditBox> fields = new EnumMap<>(LyricPalette.Role.class);
    private int top;
    private int left;
    private int panelWidth;
    private int swatchX;

    LyricColorsScreen(Screen parent, Settings settings, LyricsPlayback playback) {
        super(Component.translatable("singcraft.colors.title"));
        this.parent = parent;
        this.settings = settings;
        this.playback = playback;
    }

    @Override
    protected void init() {
        fields.clear();
        panelWidth = Math.min(420, width - 32);
        panelHeight = Math.min(246, height - 12);
        stageHeight = Math.min(76, panelHeight / 4);
        rowHeight = Math.min(26, (panelHeight - stageHeight - 57) / 4);
        left = (width - panelWidth) / 2;
        top = Math.max(2, (height - panelHeight) / 2);
        int resetX = left + panelWidth - RESET_WIDTH;
        int hexX = resetX - HEX_WIDTH - 6;
        swatchX = hexX - 23;
        for (int index = 0; index < ROLES.length; index++) {
            var role = ROLES[index];
            int y = top + 30 + stageHeight + index * rowHeight;
            var input = new EditBox(font, hexX + 4, y + 5, HEX_WIDTH - 8, 11, Component.translatable(role.label));
            input.setBordered(false);
            input.setTextShadow(false);
            input.setMaxLength(7);
            input.setTooltip(Tooltip.create(Component.translatable("singcraft.colors.hex")));
            if (role == LyricPalette.Role.SHADOW) {
                input.setHint(Component.translatable("singcraft.colors.auto"));
            }
            fields.put(role, input);
            input.setResponder(value -> updateColor(role, input, value));
            refreshField(role);
            addRenderableWidget(input);
            addButton(resetX, y, RESET_WIDTH, Component.translatable("controls.reset"), button -> {
                settings.colors.reset(role);
                refreshField(role);
            }).setTooltip(Tooltip.create(Component.translatable("singcraft.colors.reset_one", Component.translatable(role.label))));
        }

        int y = top + panelHeight - 24;
        int third = (panelWidth - 12) / 3;
        addButton(left, y, third, Component.translatable("singcraft.colors.reset_all"), button -> {
            settings.colors.resetAll();
            fields.keySet().forEach(this::refreshField);
        });
        addButton(left + third + 6, y, third, Component.translatable("singcraft.colors.preview"), button -> {
            playback.startPreview();
            minecraft.gui.setScreen(null);
        }).active = minecraft.level != null;
        addButton(left + 2 * (third + 6), y, third, Component.translatable("gui.done"), button -> onClose());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        HudStyle.panel(graphics,left-6,top,panelWidth+12,panelHeight,Studio.PANEL);
        HudStyle.label(graphics,font,title,left+2,top+5,HudStyle.TEXT,1.45f);
        preview.draw(graphics,font,settings,left,top+24,panelWidth,stageHeight);
        for (int index = 0; index < ROLES.length; index++) {
            var role = ROLES[index];
            int y = top + 30 + stageHeight + index * rowHeight;
            Studio.caption(graphics,font,Component.translatable(role.label),left,y,swatchX-left-4,BUTTON_HEIGHT,1,HudStyle.TEXT,false);
            var field=fields.get(role);
            HudStyle.panel(graphics,field.getX()-4,y,HEX_WIDTH,BUTTON_HEIGHT,
                    field.isFocused() ? Studio.HOVER : Studio.CONTROL);
            Integer rgb = settings.colors.get(role);
            int swatch = rgb == null ? ARGB.scaleRGB(0xff000000 | settings.colors.text, 0.25f) : 0xff000000 | rgb;
            HudStyle.circle(graphics,swatchX,y+2,16,0xff9b90a8);
            HudStyle.circle(graphics,swatchX+1,y+3,14,swatch);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float tick) {
        Studio.background(g,width,height);
    }
    private void updateColor(LyricPalette.Role role, EditBox input, String value) {
        boolean auto = role == LyricPalette.Role.SHADOW && value.isEmpty();
        boolean valid = RGB.matcher(value).matches();
        if (valid) {
            settings.colors.set(role, HexFormat.fromHexDigits(value, value.startsWith("#") ? 1 : 0, value.length()));
        } else if (auto) {
            settings.colors.reset(role);
        }
        input.setTextColor(valid || auto || value.isEmpty() ? 0xffffffff : 0xffff8585);
    }

    private void refreshField(LyricPalette.Role role) {
        Integer color = settings.colors.get(role);
        fields.get(role).setValue(color == null ? "" : "#" + HEX.toHexDigits(color, 6));
    }

    private Button addButton(int x, int y, int width, Component label, Button.OnPress onPress) {
        return addRenderableWidget(Studio.button(font,x,y,width,BUTTON_HEIGHT,label,()->false,onPress));
    }

    @Override
    public void removed() {
        settings.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
