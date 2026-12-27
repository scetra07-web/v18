package de.carve;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag HUD widgets with the left mouse button, right click resets one. */
public class HudEditorScreen extends Screen {
    static boolean open;
    private String dragging;
    private int grabX, grabY;

    HudEditorScreen() { super(Component.literal("HUD Editor")); }

    @Override
    protected void init() { open = true; }

    @Override
    public void removed() {
        open = false;
        Settings.save();
    }

    // no blur, the HUD behind has to stay sharp
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {}

    private static int offset(String id, String axis) { return Settings.number("hud." + id + "." + axis, 0); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        if (dragging != null) {
            int[] r = CarveVisuals.WIDGETS.get(dragging);
            if (r != null) {
                // keep the widget on the screen
                int x = Math.max(0, Math.min(width - r[2], mx - grabX)), y = Math.max(0, Math.min(height - r[3], my - grabY));
                Settings.set("hud." + dragging + ".x", x - r[0]);
                Settings.set("hud." + dragging + ".y", y - r[1]);
            }
        }
        for (var e : CarveVisuals.WIDGETS.entrySet()) {
            int[] r = e.getValue();
            int x = r[0] + offset(e.getKey(), "x"), y = r[1] + offset(e.getKey(), "y");
            CarveVisuals.round(g, x, y, r[2], r[3], e.getKey().equals(dragging) ? 0x70FFFFFF : 0x30FFFFFF);
            g.text(font, Lang.module(e.getKey()), x + 3, y + 3, Settings.wave(0, 255), true);
        }
        String help = Lang.ui("Drag: move   Right-click: reset   ESC: done");
        g.text(font, help, (width - font.width(help)) / 2, height / 2 + 20, 0xFFFFFFFF, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (var e : CarveVisuals.WIDGETS.entrySet()) {
            int[] r = e.getValue();
            double x = event.x() - r[0] - offset(e.getKey(), "x"), y = event.y() - r[1] - offset(e.getKey(), "y");
            if (x < 0 || y < 0 || x >= r[2] || y >= r[3]) continue;
            if (event.button() == 1) {
                Settings.set("hud." + e.getKey() + ".x", 0);
                Settings.set("hud." + e.getKey() + ".y", 0);
            } else if (event.button() == 0) {
                dragging = e.getKey();
                grabX = (int) x;
                grabY = (int) y;
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(new MenuScreen()); }

    @Override
    public boolean isPauseScreen() { return false; }
}
