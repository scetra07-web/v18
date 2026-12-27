package de.carve;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.awt.Color;

public class ColorScreen extends Screen {
    private static final int[] PRESETS = {0xFF5FA8, 0xFFFFFF, 0xFF4D6D, 0xFF99C8, 0xD9B3FF, 0xFF8A00, 0xFACC15, 0x4ADE80, 0xFF0000, 0x9A9A9A};
    private int slot;
    private final float[] hsb = new float[3];

    public ColorScreen() { super(Component.literal("Colors")); read(); }

    private void read() {
        int c = Settings.rgb(slot);
        Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, hsb);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        int x = width / 2 - 100, y = height / 2 - 90;
        g.fill(0, 0, width, height, 0x70000000);
        CarveVisuals.round(g, x - 10, y - 10, 220, 195, 0xF0121212);
        String[] names = {"Primary", "Secondary", "Lyrics"};
        for (int i = 0; i < 3; i++) {
            CarveVisuals.round(g, x + i * 67, y, 65, 18, slot == i ? 0xFF333333 : 0xFF1C1C1C);
            CarveVisuals.round(g, x + i * 67 + 3, y + 5, 8, 8, 0xFF000000 | Settings.rgb(i));
            g.text(font, font.plainSubstrByWidth(Lang.ui(names[i]), 50), x + i * 67 + 14, y + 5, 0xFFFFFFFF, false);
        }
        for (int i = 0; i < 50; i++) {
            for (int j = 0; j < 20; j++) {
                g.fill(x + i * 4, y + 26 + j * 4, x + i * 4 + 4, y + 30 + j * 4, Color.HSBtoRGB(hsb[0], i / 49f, 1 - j / 19f));
            }
            g.fill(x + i * 4, y + 112, x + i * 4 + 4, y + 124, Color.HSBtoRGB(i / 50f, 1, 1));
        }
        CarveVisuals.maskCorners(g, x, y + 26, 200, 80, 0xFF121212);
        CarveVisuals.maskCorners(g, x, y + 112, 200, 12, 0xFF121212);
        int px = x + (int) (hsb[1] * 198), py = y + 26 + (int) ((1 - hsb[2]) * 78);
        CarveVisuals.round(g, px - 3, py - 3, 7, 7, 0xFF000000);
        CarveVisuals.round(g, px - 2, py - 2, 5, 5, 0xFFFFFFFF);
        int hx = x + (int) (hsb[0] * 198);
        CarveVisuals.round(g, hx - 1, y + 109, 4, 18, 0xFFFFFFFF);
        for (int i = 0; i < PRESETS.length; i++) CarveVisuals.round(g, x + i * 20, y + 134, 18, 18, 0xFF000000 | PRESETS[i]);
        CarveVisuals.round(g, x + 60, y + 160, 80, 16, 0xFF2A2A2A);
        g.text(font, Lang.ui("Back"), width / 2 - font.width(Lang.ui("Back")) / 2, y + 164, 0xFFFFFFFF, false);
    }

    private boolean pick(double mx, double my) {
        double x = mx - (width / 2 - 100), y = my - (height / 2 - 90);
        if (x < 0 || x >= 200) return false;
        if (y >= 26 && y < 106) {
            hsb[1] = (float) (x / 199);
            hsb[2] = (float) Math.max(0, 1 - (y - 26) / 79);
        } else if (y >= 110 && y < 126) hsb[0] = (float) (x / 200);
        else return false;
        Settings.setRgb(slot, Color.HSBtoRGB(hsb[0], Math.min(1, hsb[1]), hsb[2]));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x() - (width / 2 - 100), y = event.y() - (height / 2 - 90);
        if (pick(event.x(), event.y())) return true;
        if (x >= 0 && x < 200 && y >= 0 && y < 18) { slot = Math.min(2, (int) (x / 67)); read(); return true; }
        if (x >= 0 && x < 200 && y >= 134 && y < 152) { Settings.setRgb(slot, PRESETS[(int) (x / 20)]); read(); return true; }
        if (x >= 60 && x < 140 && y >= 160 && y < 176) { onClose(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return pick(event.x(), event.y()) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public void onClose() { Settings.save(); minecraft.gui.setScreen(new MenuScreen()); }

    @Override
    public boolean isPauseScreen() { return false; }
}
