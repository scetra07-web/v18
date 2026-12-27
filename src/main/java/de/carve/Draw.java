package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * All blending in one place. Everything is drawn through here (or through CarveVisuals.quad / round),
 * multiplied with "alpha". A module asks show("Name") instead of Settings.on("Name"): it then fades in
 * when switched on and fades out when switched off.
 */
final class Draw {
    /** How visible the thing being drawn right now is, 0..1. */
    static float alpha = 1;
    /** How far the effects around the current target are faded in. */
    static float focus = 1;

    private static final long FADE = 450;
    private record Change(long at, float from) {}
    private static final Map<String, Change> CHANGES = new HashMap<>();

    static float level(String module) {
        float goal = Settings.on(module) ? 1 : 0;
        Change c = CHANGES.get(module);
        if (c == null) return goal;
        float p = (System.currentTimeMillis() - c.at()) / (float) FADE;
        if (p >= 1) {
            CHANGES.remove(module);
            return goal;
        }
        return c.from() + (goal - c.from()) * p * p * (3 - 2 * p);
    }

    /** Call right before a module is switched, so the fade starts from what is on screen. */
    static void changing(String module) { CHANGES.put(module, new Change(System.currentTimeMillis(), level(module))); }

    static boolean show(String module) { return use(level(module)); }

    /** Like show, for effects that sit on the target. */
    static boolean aim(String module) { return use(level(module) * focus); }

    private static boolean use(float level) {
        alpha = level > 0 ? level : 1;
        return level > 0;
    }

    static void reset() { alpha = 1; }

    /** 1 inside a particle box, fading to 0 at its border, so nothing pops in or out. */
    static float soft(double offset, double half) {
        return (float) Math.max(0, Math.min(1, (half - Math.abs(offset)) / (half * 0.3)));
    }

    static int fade(int color) {
        if (alpha >= 1) return color;
        return (Math.round((color >>> 24) * Math.max(0, alpha)) << 24) | (color & 0xFFFFFF);
    }

    static void line(Vec3 a, Vec3 b, int color, float width) {
        int faded = fade(color);
        if ((faded >>> 24) != 0) Gizmos.line(a, b, faded, width);
    }

    static void fill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        int faded = fade(color);
        if ((faded >>> 24) != 0) g.fill(x0, y0, x1, y1, faded);
    }

    static void text(GuiGraphicsExtractor g, String text, int x, int y, int color, boolean shadow) {
        int faded = fade(color);
        // Minecraft treats an almost invisible text colour as solid
        if ((faded >>> 24) >= 8) g.text(Minecraft.getInstance().font, text, x, y, faded, shadow);
    }
}
