package de.carve;

import net.minecraft.world.phys.Vec3;

/**
 * The "soul" look: a bright glowing diamond that pulls a long tail of smaller, fading diamonds.
 * Used by Ghost Souls, Fireflies, Ghost Pet and Soul Rise. Also home of the soft glow shapes.
 */
final class Souls {
    interface Path { Vec3 at(double time); }

    /** A square standing on its tip, facing the camera. */
    static void diamond(Vec3 p, Vec3 right, Vec3 up, double r, int color) {
        if ((color >>> 24) == 0) return;
        CarveVisuals.quad(p.add(right.scale(r)), p.add(up.scale(r)), p.subtract(right.scale(r)), p.subtract(up.scale(r)), color);
    }

    /** A round dot with a soft halo around it. */
    static void glowDot(Vec3 p, Vec3 right, Vec3 up, double size, int color) {
        int a = color >>> 24, rgb = color & 0xFFFFFF;
        disc(p, right, up, size * 2.2, ((a / 9) << 24) | rgb);
        disc(p, right, up, size * 1.4, ((a / 4) << 24) | rgb);
        disc(p, right, up, size * 0.8, color);
    }

    static void disc(Vec3 p, Vec3 right, Vec3 up, double r, int color) {
        if ((color >>> 24) == 0) return;
        Vec3 last = p.add(right.scale(r));
        for (int i = 2; i <= 12; i += 2) {
            double a = (i - 1) * Math.PI / 6, b = i * Math.PI / 6;
            Vec3 m = p.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
            Vec3 n = p.add(right.scale(Math.cos(b) * r)).add(up.scale(Math.sin(b) * r));
            CarveVisuals.quad(p, last, m, n, color);
            last = n;
        }
    }

    /** White like the classic look, or your own two colors. */
    static int color(int mode, double offset) {
        return (mode == 2 ? Settings.wave(offset, 255) : 0xF4F7FF) & 0xFFFFFF;
    }

    /**
     * Draws one soul. The tail is where the path was a moment ago, so it follows every curve exactly.
     *
     * @param step   time between two tail pieces
     * @param pieces number of tail pieces
     * @param head   half width of the head in blocks
     */
    static void trail(Path path, double time, double step, int pieces, double head, int rgb, double strength,
                      Vec3 right, Vec3 up) {
        if (strength <= 0.02) return;
        for (int i = pieces; i >= 1; i--) {
            double k = i / (double) (pieces + 1);
            Vec3 p = path.at(time - i * step);
            double size = head * (1 - 0.72 * k), fade = Math.pow(1 - k, 1.25) * strength;
            diamond(p, right, up, size * 1.55, alpha(35 * fade, rgb));
            diamond(p, right, up, size, alpha(105 * fade, rgb));
            diamond(p, right, up, size * 0.55, alpha(90 * fade, 0xFFFFFF));
        }
        Vec3 p = path.at(time);
        diamond(p, right, up, head * 2.3, alpha(22 * strength, rgb));
        diamond(p, right, up, head * 1.7, alpha(45 * strength, rgb));
        diamond(p, right, up, head * 1.28, alpha(95 * strength, rgb));
        diamond(p, right, up, head, alpha(235 * strength, rgb));
        diamond(p, right, up, head * 0.62, alpha(255 * strength, 0xFFFFFF));
    }

    private static int alpha(double alpha, int rgb) {
        return ((int) Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }
}
