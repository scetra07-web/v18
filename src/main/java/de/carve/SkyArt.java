package de.carve;

import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

/** Sky styles 5 (cell pattern), 6 (purple clouds) and 7 (ember clouds). */
final class SkyArt {
    private static final double RADIUS = 75;
    private static List<double[][]> cells;

    private static void fill(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) { CarveVisuals.quad(a, b, c, d, color); }

    private static int argb(int alpha, int rgb) { return (Math.max(0, Math.min(255, alpha)) << 24) | rgb; }

    private static double[] norm(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }

    /** Voronoi cells on a sphere, computed once. Each entry: center first, then the corners (unit vectors). */
    static List<double[][]> cells() {
        if (cells != null) return cells;
        int n = 170;
        java.util.Random random = new java.util.Random(7);
        double[][] seeds = new double[n][];
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + 0.5) / n, r = Math.sqrt(1 - y * y), a = i * 2.399963;
            seeds[i] = norm(Math.cos(a) * r + (random.nextDouble() - 0.5) * 0.14, y + (random.nextDouble() - 0.5) * 0.14,
                    Math.sin(a) * r + (random.nextDouble() - 0.5) * 0.14);
        }
        cells = new ArrayList<>();
        for (double[] s : seeds) {
            if (s[1] < -0.35) continue;
            double[] e1 = norm(-s[2], 0, s[0] + 1e-9), e2 = cross(s, e1);
            // a square in the tangent plane, cut down by every neighbour
            List<double[]> poly = new ArrayList<>(List.of(new double[]{-1, -1}, new double[]{1, -1}, new double[]{1, 1}, new double[]{-1, 1}));
            for (double[] t : seeds) {
                if (t == s) continue;
                double[] d = {s[0] - t[0], s[1] - t[1], s[2] - t[2]};
                double c = dot(s, d), u = dot(e1, d), v = dot(e2, d);
                List<double[]> next = new ArrayList<>();
                for (int i = 0; i < poly.size(); i++) {
                    double[] p = poly.get(i), q = poly.get((i + 1) % poly.size());
                    double fp = c + u * p[0] + v * p[1], fq = c + u * q[0] + v * q[1];
                    if (fp >= 0) next.add(p);
                    if ((fp >= 0) != (fq >= 0)) {
                        double k = fp / (fp - fq);
                        next.add(new double[]{p[0] + (q[0] - p[0]) * k, p[1] + (q[1] - p[1]) * k});
                    }
                }
                poly = next;
            }
            double[][] cell = new double[poly.size() + 1][];
            cell[0] = s;
            for (int i = 0; i < poly.size(); i++) {
                double[] p = poly.get(i);
                cell[i + 1] = norm(s[0] + e1[0] * p[0] + e2[0] * p[1], s[1] + e1[1] * p[0] + e2[1] * p[1],
                        s[2] + e1[2] * p[0] + e2[2] * p[1]);
            }
            cells.add(cell);
        }
        return cells;
    }

    /** Point between a cell center (k = 0) and a corner (k = 1), turned around the vertical axis. */
    private static Vec3 at(Vec3 eye, double[] center, double[] corner, double k, double cos, double sin) {
        double[] p = norm(center[0] + (corner[0] - center[0]) * k, center[1] + (corner[1] - center[1]) * k,
                center[2] + (corner[2] - center[2]) * k);
        return eye.add((p[0] * cos - p[2] * sin) * RADIUS, p[1] * RADIUS, (p[0] * sin + p[2] * cos) * RADIUS);
    }

    /** White web with soft dark holes. The pieces never overlap, so draw order does not matter. */
    static void cellSky(Vec3 eye, double clock) {
        int alpha = (int) Math.min(250, 235 * Settings.opt("Sky Color", "Strength"));
        double turn = clock % 100000 * 0.01, cos = Math.cos(turn), sin = Math.sin(turn);
        double[] edges = {1.0, 0.86, 0.76, 0.66, 0.54};
        int[] shades = {0xF4F2F0, 0xC4C2C2, 0x77767A, 0x2C2B31};
        for (double[][] cell : cells()) {
            double[] center = cell[0];
            for (int i = 1; i < cell.length; i++) {
                double[] a = cell[i], b = cell[i == cell.length - 1 ? 1 : i + 1];
                for (int s = 0; s < shades.length; s++) {
                    fill(at(eye, center, a, edges[s], cos, sin), at(eye, center, b, edges[s], cos, sin),
                            at(eye, center, b, edges[s + 1], cos, sin), at(eye, center, a, edges[s + 1], cos, sin),
                            argb(alpha, shades[s]));
                }
                Vec3 p = at(eye, center, a, edges[4], cos, sin), q = at(eye, center, b, edges[4], cos, sin);
                Vec3 mid = at(eye, center, a, 0, cos, sin);
                fill(mid, p, q, mid, argb(alpha, 0x0E0D14));
            }
        }
    }

    private static Vec3 dome(Vec3 eye, double a, double e) {
        return eye.add(Math.cos(a) * Math.cos(e) * RADIUS, Math.sin(e) * RADIUS, Math.sin(a) * Math.cos(e) * RADIUS);
    }

    /** Drifting clouds between three colors. */
    static void clouds(Vec3 eye, double clock, int dark, int middle, int light) {
        double t = clock % 100000 * 0.05, strength = Settings.opt("Sky Color", "Strength");
        int alpha = (int) Math.min(250, 225 * strength);
        int cols = 96, rows = 30;
        double step = Math.PI * 2 / cols, rise = 1.65 / rows;
        for (int r = 0; r < rows; r++) {
            double low = -0.08 + r * rise, high = low + rise, e = low + rise / 2;
            for (int i = 0; i < cols; i++) {
                double a = i * step, b = a + step, m = a + step / 2;
                double x = Math.cos(m) * Math.cos(e), y = Math.sin(e) * 2.2, z = Math.sin(m) * Math.cos(e);
                double v = Math.sin(3.1 * x + t + 1.7 * Math.sin(2.3 * z - t)) + Math.sin(4.7 * y + 2.1 * Math.sin(3.3 * x + t * 0.6))
                        + 0.6 * Math.sin(8.3 * z + 2.5 * Math.sin(5.1 * y) + t * 1.3) + 0.35 * Math.sin(13 * (x + y) + t);
                v = Math.max(0, Math.min(1, 0.5 + v / 4.6));
                int color = v < 0.5 ? mix(dark, middle, v * 2) : mix(middle, light, (v - 0.5) * 2);
                fill(dome(eye, a, low), dome(eye, a, high), dome(eye, b, high), dome(eye, b, low), argb(alpha, color));
            }
        }
    }

    private static int mix(int a, int b, double t) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            out |= (int) (x + (y - x) * t) << shift;
        }
        return out;
    }
}
