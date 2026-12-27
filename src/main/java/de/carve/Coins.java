package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Floating coins with their sign on both faces, one of them or all three.
 * The black Solana coin shows the picture textures/coin/solana.png.
 */
final class Coins {
    static final String[] NAMES = {"All", "Bitcoin", "Solana", "Litecoin"};
    private static final int[] FACE = {0xF7931A, 0x000000, 0x345D9D};
    private static final int[] RIM = {0xFFC45C, 0x454857, 0xB9C6DA};
    private static final int[] GLOW = {0xF7931A, 0x4C8BC5, 0x6C94D8};
    private static final int SIDES = 32;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    /** One trapezoid of the picture, in -0.5..0.5 of its size. */
    private record Piece(double topLeft, double topRight, double top, double lowLeft, double lowRight, double low, int rgb) {}

    private static List<Piece> solana;
    private static final Vec3[] offsets = new Vec3[3];
    private static long lastFrame;

    static void render(Minecraft mc, float partial, long now, Vec3 pos, Vec3 screenRight) {
        double time = now / 1000.0;
        int pick = (int) Settings.opt("Coins", "Coin");
        boolean orbit = Settings.opt("Coins", "Place") == 2;
        double side = Settings.opt("Coins", "Side") == 2 ? -1 : 1;
        // a single coin is a bit bigger; they grow while fading in
        double radius = Settings.opt("Coins", "Size") * (pick == 0 ? 0.23 : 0.32) * (0.6 + 0.4 * Draw.alpha);
        // where the camera roughly is, to know which face it sees
        Vec3 camera = pos.add(0, 1.6, 0).add(mc.player.getViewVector(partial)
                .scale(mc.options.getCameraType().isMirrored() ? 4 : -4));
        double dt = Math.min(0.1, (now - lastFrame) / 1000.0);
        boolean fresh = now - lastFrame > 250;
        lastFrame = now;
        for (int k = 0; k < 3; k++) {
            if (pick != 0 && pick != k + 1) {
                offsets[k] = null;
                continue;
            }
            Vec3 goal;
            if (orbit) {
                double a = time * 0.8 + k * Math.PI * 2 / 3;
                goal = new Vec3(Math.cos(a) * 1.35, 1.1, Math.sin(a) * 1.35);
            } else {
                // beside you; all three form a small arc
                double out = pick == 0 && k == 1 ? 1.2 : 0.9;
                double high = pick == 0 ? 1.75 - k * 0.55 : 1.35;
                goal = screenRight.scale(side * out).add(0, high, 0);
            }
            // glides to its new place instead of jumping there
            offsets[k] = fresh || offsets[k] == null ? goal
                    : offsets[k].add(goal.subtract(offsets[k]).scale(1 - Math.exp(-8 * dt)));
            Vec3 c = pos.add(offsets[k]).add(0, Math.sin(time * 2 + k * 2.1) * 0.08, 0);
            // turns all the way round, slower while a face looks at you
            double turn = time * 1.4 + k * 1.3;
            coin(c, camera, radius, turn - 0.42 * Math.sin(turn * 2), k, time);
        }
    }

    static void coin(Vec3 c, Vec3 camera, double r, double turn, int kind, double time) {
        Vec3 flat = new Vec3(camera.x - c.x, 0, camera.z - c.z).normalize();
        Vec3 side = new Vec3(flat.z, 0, -flat.x);
        Vec3 normal = flat.scale(Math.cos(turn)).add(side.scale(Math.sin(turn)));
        // always the face that looks at the camera, with its own right-hand side: never mirrored
        if (normal.dot(camera.subtract(c)) < 0) normal = normal.scale(-1);
        Vec3 across = new Vec3(normal.z, 0, -normal.x);
        double half = r * 0.13;

        Vec3 behind = c.subtract(flat.scale(r * 0.7));
        Souls.disc(behind, side, UP, r * 1.7, argb(14, GLOW[kind]));
        Souls.disc(behind, side, UP, r * 1.3, argb(30, GLOW[kind]));

        Vec3 front = c.add(normal.scale(half)), back = c.subtract(normal.scale(half));
        for (int i = 0; i < SIDES; i++) {
            double p = i * Math.PI * 2 / SIDES, q = (i + 1) * Math.PI * 2 / SIDES;
            Vec3 a = across.scale(Math.cos(p) * r).add(UP.scale(Math.sin(p) * r));
            Vec3 b = across.scale(Math.cos(q) * r).add(UP.scale(Math.sin(q) * r));
            // the ridged edge, only the part turned towards the camera
            if (a.add(b).dot(camera.subtract(c)) > 0) {
                CarveVisuals.quad(front.add(a), front.add(b), back.add(b), back.add(a),
                        argb(255, shade(RIM[kind], i % 2 == 0 ? 0.85 : 0.55)));
            }
            CarveVisuals.quad(front, front.add(a), front.add(b), front, argb(255, FACE[kind]));
            Draw.line(front.add(a), front.add(b), argb(255, RIM[kind]), 2.0f);
            Draw.line(front.add(a.scale(0.86)), front.add(b.scale(0.86)), argb(130, RIM[kind]), 1.2f);
        }

        // a little in front of the face, so the sign never flickers into it
        Vec3 s = c.add(normal.scale(half + r * 0.04));
        double k = r / 0.23;
        if (kind == 0) {
            // a B with two ticks above and below
            sign(s, across, k, -0.07, -0.11, -0.07, 0.11, 0.03, 0.11, 0.07, 0.07, 0.03, 0.01, -0.07, 0.01);
            sign(s, across, k, 0.03, 0.01, 0.08, -0.05, 0.04, -0.11, -0.07, -0.11);
            for (double x : new double[]{-0.04, 0.02}) {
                sign(s, across, k, x, 0.11, x, 0.15);
                sign(s, across, k, x, -0.11, x, -0.15);
            }
            sign(s, across, k, -0.10, 0.11, -0.07, 0.11);
            sign(s, across, k, -0.10, -0.11, -0.07, -0.11);
        } else if (kind == 1) {
            double size = r * 1.96;
            for (Piece p : solana()) {
                CarveVisuals.quad(at(s, across, p.topLeft() * size, p.top() * size), at(s, across, p.topRight() * size, p.top() * size),
                        at(s, across, p.lowRight() * size, p.low() * size), at(s, across, p.lowLeft() * size, p.low() * size),
                        argb(255, p.rgb()));
            }
        } else {
            // an L with a stroke through it
            sign(s, across, k, -0.02, 0.14, -0.07, -0.11, 0.09, -0.11);
            sign(s, across, k, -0.11, -0.03, 0.04, 0.04);
        }

        // now and then a glint runs over the face
        double phase = (time * 0.35 + kind * 0.33) % 1;
        if (phase < 0.25) {
            double d = (phase * 8 - 1) * r * 0.9, len = Math.sqrt(Math.max(0, r * r - d * d)) * 0.9;
            double mx = d * 0.707, my = -d * 0.707, step = len * 0.707;
            Vec3 lift = normal.scale(r * 0.03);
            Draw.line(at(s, across, mx - step, my - step).add(lift), at(s, across, mx + step, my + step).add(lift),
                    argb((int) (90 * Math.sin(phase * 4 * Math.PI)), 0xFFFFFF), 5.0f);
        }
    }

    private static Vec3 at(Vec3 c, Vec3 across, double x, double y) { return c.add(across.scale(x)).add(0, y, 0); }

    /** A line through the given x, y pairs on the face of a coin. */
    private static void sign(Vec3 c, Vec3 across, double k, double... xy) {
        for (int i = 2; i < xy.length; i += 2) {
            Draw.line(at(c, across, xy[i - 2] * k, xy[i - 1] * k), at(c, across, xy[i] * k, xy[i + 1] * k), 0xFFFFFFFF, 4.0f);
        }
    }

    private static int argb(int alpha, int rgb) { return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF); }

    private static int shade(int rgb, double k) {
        return (int) (((rgb >> 16) & 255) * k) << 16 | (int) (((rgb >> 8) & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    private static List<Piece> solana() {
        if (solana != null) return solana;
        solana = new ArrayList<>();
        try (InputStream in = Coins.class.getResourceAsStream("/assets/snowvisuals/textures/coin/solana.png")) {
            if (in == null) throw new IOException("solana.png is missing");
            slice(ImageIO.read(in), solana);
        } catch (IOException e) {
            System.err.println("Snow Visuals: " + e.getMessage());
        }
        return solana;
    }

    /**
     * Cuts the coloured shapes of the picture into small trapezoids with the picture's colours.
     * Black and see-through pixels are the coin itself. Expects one shape per pixel row.
     */
    private static void slice(BufferedImage img, List<Piece> out) {
        int w = img.getWidth(), h = img.getHeight(), bands = 8, columns = 12;
        for (int y = 0; y < h; y++) {
            if (span(img, y) == null) continue;
            int end = y;
            while (end + 1 < h && span(img, end + 1) != null) end++;
            for (int b = 0; b < bands; b++) {
                int y0 = y + (end - y) * b / bands, y1 = y + (end - y) * (b + 1) / bands;
                int[] top = span(img, y0), low = span(img, y1);
                for (int i = 0; i < columns; i++) {
                    double k0 = i / (double) columns, k1 = (i + 1) / (double) columns;
                    double a = top[0] + (top[1] - top[0]) * k0, c = top[0] + (top[1] - top[0]) * k1;
                    double d = low[0] + (low[1] - low[0]) * k0, e = low[0] + (low[1] - low[0]) * k1;
                    int rgb = img.getRGB(Math.min(w - 1, (int) ((a + c + d + e) / 4)), (y0 + y1) / 2) & 0xFFFFFF;
                    out.add(new Piece(a / w - 0.5, c / w - 0.5, 0.5 - y0 / (double) h,
                            d / w - 0.5, e / w - 0.5, 0.5 - y1 / (double) h, rgb));
                }
            }
            y = end;
        }
    }

    /** First and one past the last coloured pixel of a row, or null. */
    private static int[] span(BufferedImage img, int y) {
        int first = -1, last = -1;
        for (int x = 0; x < img.getWidth(); x++) {
            int p = img.getRGB(x, y);
            if ((p >>> 24) < 128 || Math.max((p >> 16) & 255, Math.max((p >> 8) & 255, p & 255)) <= 60) continue;
            if (first < 0) first = x;
            last = x + 1;
        }
        return first < 0 ? null : new int[]{first, last};
    }
}
