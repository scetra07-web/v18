package de.carve;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

/** Own main menu with a turning figure. "Vanilla Menu" gives you everything else (options, realms). */
public class ClientMenuScreen extends Screen {
    static boolean vanilla;
    private static final String[] BUTTONS = {"Singleplayer", "Multiplayer", "Client", "Vanilla Menu", "Quit Game"};

    ClientMenuScreen() { super(Component.literal("Snow Visuals")); }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {}

    private int menuX() { return width / 3; }

    private int buttonY(int i) { return height / 2 - 30 + i * 20; }

    private boolean over(double mx, double my, int i) {
        return mx >= menuX() - 60 && mx < menuX() + 60 && my >= buttonY(i) && my < buttonY(i) + 17;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        g.fill(0, 0, width, height, 0xFF0D0E13);
        // soft wavy stripes on the right
        for (int k = 0; k < 6; k++) {
            for (int y = 0; y < height; y += 2) {
                int x = (int) (width * 0.78 + k * width * 0.045 + Math.sin(y / 38.0 + now / 2200.0 + k * 0.5) * 14);
                g.fill(x, y, x + 5, y + 2, ((14 + k * 4) << 24) | 0xFFFFFF);
            }
        }
        for (int i = 0; i < 40; i++) {
            int x = (int) ((i * 97 % 101) / 101.0 * width + Math.sin(now / 1100.0 + i) * 8);
            int y = (int) ((now / (30.0 + i % 5 * 9) + i * 53) % height);
            g.fill(x, y, x + 1 + i % 2, y + 1 + i % 2, 0x80FFFFFF);
        }
        flake(g, menuX(), height / 2 - 72, 14, Settings.wave(0, 255));
        String title = "Snow Visuals";
        g.text(font, title, menuX() - font.width(title) / 2, height / 2 - 52, 0xFFFFFFFF, true);
        for (int i = 0; i < BUTTONS.length; i++) {
            boolean hover = over(mx, my, i);
            if (hover) CarveVisuals.round(g, menuX() - 60, buttonY(i), 120, 17, 0x30FFFFFF);
            String text = Lang.ui(BUTTONS[i]);
            g.text(font, text, menuX() - font.width(text) / 2, buttonY(i) + 5, hover ? Settings.wave(0, 255) : 0xFFD8D8E0, true);
        }
        figure(g, width * 2 / 3.0, height * 0.55, Math.min(width / 9.0, height / 5.0), now / 1000.0);
        String name = minecraft.getUser().getName();
        g.text(font, name, width * 2 / 3 - font.width(name) / 2, (int) (height * 0.55 - Math.min(width / 9.0, height / 5.0) * 2), 0xFFFFFFFF, true);
    }

    private static void flake(GuiGraphicsExtractor g, int x, int y, int r, int color) {
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + Math.PI / 2;
            for (int d = 0; d <= r; d++) {
                int px = x + (int) Math.round(Math.cos(a) * d), py = y + (int) Math.round(Math.sin(a) * d);
                g.fill(px, py, px + 2, py + 2, color);
            }
        }
    }

    private record Face(double[][] points, double depth, int color) {}

    /** A blocky figure with wings and a halo, turned slowly; drawn face by face from back to front. */
    private void figure(GuiGraphicsExtractor g, double cx, double cy, double unit, double time) {
        double turn = Math.sin(time * 0.6) * 0.7;
        List<Face> faces = new ArrayList<>();
        int skin = 0xE8E8F0, dark = 0x23252F;
        box(faces, -0.25, 0.75, -0.25, 0.25, 1.25, 0.25, skin, turn);
        box(faces, -0.25, 0.0, -0.13, 0.25, 0.75, 0.13, dark, turn);
        box(faces, -0.5, 0.0, -0.13, -0.26, 0.75, 0.13, skin, turn);
        box(faces, 0.26, 0.0, -0.13, 0.5, 0.75, 0.13, skin, turn);
        box(faces, -0.25, -0.75, -0.13, -0.01, 0.0, 0.13, dark, turn);
        box(faces, 0.01, -0.75, -0.13, 0.25, 0.0, 0.13, skin, turn);
        double flap = 0.25 + Math.sin(time * 3) * 0.18;
        double[][] wing = {{0.2, 0.65}, {0.75, 1.15}, {1.5, 1.05}, {1.2, 0.65}, {1.25, 0.25}, {0.85, 0.4}, {0.65, 0.05}, {0.45, 0.35}};
        for (int d = -1; d <= 1; d += 2) {
            double[][] points = new double[wing.length][];
            double depth = 0;
            for (int i = 0; i < wing.length; i++) {
                points[i] = turn(d * wing[i][0], wing[i][1], -0.18 - (wing[i][0] - 0.2) * flap, turn);
                depth += points[i][2] / wing.length;
            }
            faces.add(new Face(points, depth, 0xC0000000 | (Settings.wave(d, 255) & 0xFFFFFF)));
        }
        faces.sort((a, b) -> Double.compare(a.depth(), b.depth()));

        float scale = (float) minecraft.getWindow().getGuiScale();
        g.pose().pushMatrix();
        g.pose().scale(1 / scale);
        for (Face f : faces) polygon(g, f, cx * scale, cy * scale, unit * scale);
        for (int i = 0; i < 90; i++) {
            double a = i * Math.PI / 45;
            int px = (int) ((cx + Math.cos(a) * unit * 0.34) * scale), py = (int) ((cy - unit * (1.45 + Math.sin(a) * 0.09)) * scale);
            g.fill(px, py, px + (int) (2 * scale), py + (int) (2 * scale), 0xFFFFD36B);
        }
        g.pose().popMatrix();
    }

    private static double[] turn(double x, double y, double z, double a) {
        return new double[]{x * Math.cos(a) + z * Math.sin(a), y, -x * Math.sin(a) + z * Math.cos(a)};
    }

    private static void box(List<Face> out, double x0, double y0, double z0, double x1, double y1, double z1, int rgb, double a) {
        double[][] c = new double[8][];
        for (int i = 0; i < 8; i++) c[i] = turn((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1, a);
        int[][] sides = {{4, 5, 7, 6}, {1, 0, 2, 3}, {0, 4, 6, 2}, {5, 1, 3, 7}, {6, 7, 3, 2}};
        double[] light = {1.0, 0.55, 0.72, 0.72, 1.15};
        for (int s = 0; s < sides.length; s++) {
            double[][] p = new double[4][];
            double depth = 0;
            for (int i = 0; i < 4; i++) {
                p[i] = c[sides[s][i]];
                depth += p[i][2] / 4;
            }
            int color = 0xFF000000;
            for (int shift = 0; shift <= 16; shift += 8) color |= (int) Math.min(255, ((rgb >> shift) & 255) * light[s]) << shift;
            out.add(new Face(p, depth, color));
        }
    }

    /** Fills a polygon row by row (even-odd rule). */
    private static void polygon(GuiGraphicsExtractor g, Face f, double cx, double cy, double unit) {
        double[][] p = f.points();
        double top = Double.MAX_VALUE, bottom = -Double.MAX_VALUE;
        for (double[] v : p) {
            top = Math.min(top, cy - v[1] * unit);
            bottom = Math.max(bottom, cy - v[1] * unit);
        }
        double[] cross = new double[p.length];
        for (int row = (int) top; row < bottom; row++) {
            int n = 0;
            double y = row + 0.5;
            for (int i = 0; i < p.length; i++) {
                double[] a = p[i], b = p[(i + 1) % p.length];
                double ay = cy - a[1] * unit, by = cy - b[1] * unit;
                if ((ay <= y) != (by <= y)) cross[n++] = cx + (a[0] + (b[0] - a[0]) * (y - ay) / (by - ay)) * unit;
            }
            java.util.Arrays.sort(cross, 0, n);
            for (int i = 0; i + 1 < n; i += 2) {
                g.fill((int) Math.round(cross[i]), row, (int) Math.round(cross[i + 1]), row + 1, f.color());
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (int i = 0; i < BUTTONS.length; i++) {
                if (!over(event.x(), event.y(), i)) continue;
                switch (i) {
                    case 0 -> minecraft.gui.setScreen(new SelectWorldScreen(this));
                    case 1 -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this));
                    case 2 -> minecraft.gui.setScreen(new MenuScreen());
                    case 3 -> {
                        vanilla = true;
                        minecraft.gui.setScreen(new TitleScreen());
                    }
                    default -> minecraft.stop();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}
