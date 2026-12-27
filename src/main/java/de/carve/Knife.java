package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Field;

/**
 * A butterfly knife in your own hand while you hold a sword. HandMixin takes the sword out of the
 * vanilla hand renderer for one frame, so Minecraft draws your bare arm with your skin.
 * The knife is only drawn when that really happened.
 */
public final class Knife {
    private static final long LENGTH = 2400;
    private static long hiddenAt, flipAt;
    private static ItemStack taken;
    private static Field handItem;

    /** Seconds, then the angles of the held handle, the free handle and the blade in degrees. */
    private static final double[][] FRAMES = {
            {0.00, -20, -20, 160},
            {0.18, -45, 60, 150},
            {0.40, -80, 200, 80},
            {0.60, -60, 330, -100},
            {0.85, -75, 565, -295},
            {1.00, -72, 560, -295},
            {1.75, -72, 560, -295},
            {2.05, -50, 700, -430},
            {2.40, -20, 700, -560}};

    public static boolean wanted() {
        Minecraft mc = Minecraft.getInstance();
        return Settings.on("Butterfly Knife") && mc.player != null && mc.options.getCameraType().isFirstPerson()
                && mc.player.getMainHandItem().is(ItemTags.SWORDS);
    }

    /** True if the sword could be taken out of the hand, so the empty arm gets drawn. */
    public static boolean takeSword(Object renderer) {
        hiddenAt = System.currentTimeMillis();
        try {
            if (handItem == null) {
                handItem = renderer.getClass().getDeclaredField("mainHandItem");
                handItem.setAccessible(true);
            }
            taken = (ItemStack) handItem.get(renderer);
            handItem.set(renderer, ItemStack.EMPTY);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    public static void giveBack(Object renderer) {
        if (taken == null) return;
        try { handItem.set(renderer, taken); }
        catch (ReflectiveOperationException e) { System.err.println("Snow Visuals: " + e.getMessage()); }
        taken = null;
    }

    /** Key G. */
    static void flip() {
        if (wanted() && System.currentTimeMillis() - flipAt > LENGTH) flipAt = System.currentTimeMillis();
    }

    private static double[] pose(double seconds) {
        for (int i = 1; i < FRAMES.length; i++) {
            if (seconds > FRAMES[i][0]) continue;
            double[] a = FRAMES[i - 1], b = FRAMES[i];
            double k = Math.max(0, (seconds - a[0]) / (b[0] - a[0]));
            k = k * k * (3 - 2 * k);
            return new double[]{a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k, a[3] + (b[3] - a[3]) * k};
        }
        return new double[]{FRAMES[0][1], FRAMES[0][2], FRAMES[0][3]};
    }

    static void render(Minecraft mc, float partial, long now) {
        if (!wanted() || now - hiddenAt > 250) return;
        Draw.reset();
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        Vec3 forward = mc.player.getViewVector(partial);
        // half the screen height at distance 1, so the knife keeps its place with any FOV
        double half = Math.tan(Math.toRadians(mc.options.fov().get()) / 2), depth = 0.35;
        double unit = half * depth * Settings.opt("Butterfly Knife", "Size");
        double stab = Math.sin(mc.player.getAttackAnim(partial) * Math.PI);
        double x = 0.85 * Settings.opt("Butterfly Knife", "Side") - stab * 0.3;
        double y = -0.45 + (Settings.opt("Butterfly Knife", "Height") - 1) * 0.6 + stab * 0.15;
        Vec3 pivot = mc.player.getEyePosition(partial).add(forward.scale(depth))
                .add(right.scale(half * depth * x)).add(up.scale(half * depth * y));

        boolean flipping = now - flipAt < LENGTH;
        double seconds = flipping ? (now - flipAt) / 1000.0 : 0;
        // faint copies of where it just was, only while it moves
        if (flipping) {
            for (int ghost = 3; ghost >= 1; ghost--) {
                double[] then = pose(Math.max(0, seconds - ghost * 0.025)), here = pose(seconds);
                if (Math.abs(then[1] - here[1]) < 4) continue;
                handle(pivot, right, up, unit, then[1], 1, 55 / ghost);
                blade(pivot, right, up, unit, then[2], 55 / ghost);
            }
        }
        double[] p = pose(seconds);
        handle(pivot, right, up, unit, p[1], 1, 245);
        blade(pivot, right, up, unit, p[2], 250);
        handle(pivot, right, up, unit, p[0], -1, 245);
        Souls.glowDot(pivot, right, up, unit * 0.022, 0xF0FFFFFF);
    }

    /** A point of one knife part: along its axis and across it, in screen units. */
    private static Vec3 point(Vec3 pivot, Vec3 right, Vec3 up, double unit, double degrees, double along, double across) {
        double a = Math.toRadians(degrees), c = Math.cos(a), s = Math.sin(a);
        return pivot.add(right.scale((c * along - s * across) * unit)).add(up.scale((s * along + c * across) * unit));
    }

    private static int argb(int alpha, int rgb) { return (alpha << 24) | (rgb & 0xFFFFFF); }

    /** Curved blade with a light cutting edge. */
    private static void blade(Vec3 p, Vec3 r, Vec3 u, double unit, double angle, int alpha) {
        // {along, back of the blade, cutting edge}
        double[][] shape = {{0.00, 0.028, -0.028}, {0.10, 0.030, -0.030}, {0.16, 0.050, -0.036}, {0.32, 0.054, -0.052},
                {0.48, 0.060, -0.050}, {0.60, 0.078, -0.032}, {0.70, 0.098, 0.012}, {0.78, 0.104, 0.092}};
        for (int i = 1; i < shape.length; i++) {
            double[] a = shape[i - 1], b = shape[i];
            Vec3 a1 = point(p, r, u, unit, angle, a[0], a[1]), a2 = point(p, r, u, unit, angle, a[0], a[2]);
            Vec3 b1 = point(p, r, u, unit, angle, b[0], b[1]), b2 = point(p, r, u, unit, angle, b[0], b[2]);
            CarveVisuals.quad(a1, b1, b2, a2, argb(alpha, i % 2 == 0 ? 0x2A2E3B : 0x323747));
            Draw.line(a1, b1, argb(alpha, 0x8D96AE), 1.5f);
            Draw.line(a2, b2, argb(alpha, 0xEEF2FF), 2.0f);
        }
        if (alpha > 200) {
            Draw.line(point(p, r, u, unit, angle, 0.2, 0.01), point(p, r, u, unit, angle, 0.55, 0.012),
                    Settings.wave(0, 200), 2.5f);
        }
    }

    /** One bent handle with a colored inlay and pins; side says which way it bends. */
    private static void handle(Vec3 p, Vec3 r, Vec3 u, double unit, double angle, int side, int alpha) {
        int parts = 8;
        for (int i = 0; i < parts; i++) {
            double a = i / (double) parts, b = (i + 1) / (double) parts;
            double ca = side * (0.006 + 0.075 * a * a), cb = side * (0.006 + 0.075 * b * b);
            Vec3 a1 = point(p, r, u, unit, angle, a * 0.66, ca + 0.030), a2 = point(p, r, u, unit, angle, a * 0.66, ca - 0.030);
            Vec3 b1 = point(p, r, u, unit, angle, b * 0.66, cb + 0.030), b2 = point(p, r, u, unit, angle, b * 0.66, cb - 0.030);
            CarveVisuals.quad(a1, b1, b2, a2, argb(alpha, 0x111218));
            Draw.line(a1, b1, argb(alpha, 0x4A4F60), 1.5f);
            Draw.line(a2, b2, argb(alpha, 0x4A4F60), 1.5f);
            if (i >= 1 && i <= 5) {
                Draw.line(point(p, r, u, unit, angle, a * 0.66, ca), point(p, r, u, unit, angle, b * 0.66, cb),
                        argb(alpha, Settings.wave(1, 255)), 5.0f);
            }
        }
        if (alpha > 200) {
            for (double k : new double[]{0.06, 0.62}) {
                Souls.disc(point(p, r, u, unit, angle, k * 0.66, side * (0.006 + 0.075 * k * k)), r, u, unit * 0.009, 0xFFC9CEDD);
            }
        }
    }
}
