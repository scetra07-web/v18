package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** The visual-client style extras added in 1.8.0. */
final class Extra {
    private record Cube(Vec3 pos, Vec3 velocity, long start) {}
    private record Bolt(Vec3 pos, long start) {}

    private static final List<Cube> cubes = new ArrayList<>(), sparks = new ArrayList<>();
    private static final List<Bolt> bolts = new ArrayList<>();
    private static final Deque<Vec3> crumbs = new ArrayDeque<>();
    private static final Deque<Double> speeds = new ArrayDeque<>();
    private static final long SESSION = System.currentTimeMillis();
    private static LivingEntity watched;
    private static long hitAt;
    private static int combo, kills, hits;
    private static double islandWidth, peakSpeed;

    static int combo() { return combo; }

    static void clear() {
        cubes.clear();
        sparks.clear();
        bolts.clear();
        crumbs.clear();
        speeds.clear();
        watched = null;
        combo = 0;
    }

    static void hit(LivingEntity e) {
        watched = e;
        hitAt = System.currentTimeMillis();
        combo++;
        hits++;
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
        if (Settings.on("Hit Sparks")) {
            for (int i = 0; i < 18; i++) {
                Vec3 v = new Vec3(Math.random() - 0.5, Math.random() - 0.4, Math.random() - 0.5).scale(5);
                sparks.add(new Cube(c, v, hitAt));
            }
        }
        if (!Settings.on("Hit Cubes")) return;
        for (int i = 0; i < 10; i++) {
            Vec3 v = new Vec3(Math.random() - 0.5, Math.random() - 0.1, Math.random() - 0.5).scale(3);
            cubes.add(new Cube(c, v, hitAt));
        }
    }

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.player.hurtTime > 0 || now - hitAt > 3000) combo = 0;
        if (watched != null && now - hitAt > 5000) watched = null;
        if (watched != null && !watched.isAlive()) {
            kills++;
            if (Settings.on("Kill Lightning")) bolts.add(new Bolt(watched.position(), now));
            watched = null;
        }
        Vec3 p = mc.player.position();
        if (crumbs.isEmpty() || crumbs.peekFirst().distanceTo(p) > 0.35) crumbs.addFirst(p);
        while (crumbs.size() > 60) crumbs.removeLast();
        Vec3 v = mc.player.getDeltaMovement();
        speeds.addLast(Math.hypot(v.x, v.z) * 20);
        while (speeds.size() > 60) speeds.removeFirst();
    }

    private static double hash(int i, int salt) {
        double v = Math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    private static double wrap(double value, double center, double size) {
        double r = (value - center + size / 2) % size;
        return center + (r < 0 ? r + size : r) - size / 2;
    }

    private static Vec3 circle(Vec3 c, double radius, double a) {
        return c.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
    }

    private static void dot(Vec3 p, Vec3 right, Vec3 up, double size, int color) {
        CarveVisuals.quad(p.add(right.scale(size)), p.add(up.scale(size)), p.subtract(right.scale(size)), p.subtract(up.scale(size)), color);
    }

    private static void orb(Vec3 p, Vec3 right, Vec3 up, double size, double offset, int alpha) {
        dot(p, right, up, size * 2.4, Settings.wave(offset, alpha / 6));
        dot(p, right, up, size * 1.4, Settings.wave(offset, alpha / 2));
        dot(p, right, up, size * 0.6, (alpha << 24) | 0xFFFFFF);
    }

    private static void heart(Vec3 c, Vec3 right, Vec3 up, double s, int color) {
        Vec3 last = null;
        for (int i = 0; i <= 20; i++) {
            double t = i * Math.PI / 10;
            double x = Math.pow(Math.sin(t), 3);
            double y = (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16;
            Vec3 p = c.add(right.scale(x * s)).add(up.scale(y * s));
            if (last != null) CarveVisuals.quad(c, last, p, c, color);
            last = p;
        }
    }

    private static void cube(Vec3 c, double s, double spin, int color) {
        Vec3[] p = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -s : s, y = (i & 2) == 0 ? -s : s, z = (i & 4) == 0 ? -s : s;
            double rx = x * Math.cos(spin) - z * Math.sin(spin), rz = x * Math.sin(spin) + z * Math.cos(spin);
            double ry = y * Math.cos(spin * 0.7) - rz * Math.sin(spin * 0.7);
            p[i] = c.add(rx, ry, y * Math.sin(spin * 0.7) + rz * Math.cos(spin * 0.7));
        }
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) if ((i & bit) == 0) Draw.line(p[i], p[i | bit], color, 1.5f);
        }
    }

    /** Glowing diamonds with long tails that sweep around the target on tilted orbits. */
    private static void ghostSouls(LivingEntity target, Vec3 base, double time, Vec3 right, Vec3 up) {
        int count = (int) Settings.opt("Ghost Souls", "Count"), mode = (int) Settings.opt("Ghost Souls", "Color");
        double speed = 3.1 * Settings.opt("Ghost Souls", "Speed"), size = Settings.opt("Ghost Souls", "Size");
        int pieces = (int) (21 * Settings.opt("Ghost Souls", "Length"));
        double radius = target.getBbWidth() * 0.5 + 0.55, height = target.getBbHeight();
        for (int k = 0; k < count; k++) {
            double phase = k * Math.PI * 2 / count;
            int index = k;
            Souls.Path path = t -> {
                double a = t * speed + phase;
                // the tilt differs per soul and wanders slowly, so the arcs cross each other
                double y = height * (0.52 + 0.36 * Math.sin(a + index * 2.2 + t * 0.35));
                double r = radius * (1 + 0.08 * Math.sin(a * 2 + index));
                return circle(base.add(0, y, 0), r, a);
            };
            Souls.trail(path, time, 0.135 / speed, pieces, 0.17 * size, Souls.color(mode, k * 2), 1, right, up);
        }
    }

    /** target is null unless it is in line of sight. */
    static void render(Minecraft mc, float partial, long now, LivingEntity target) {
        double time = now / 1000.0;
        Vec3 pos = mc.player.getPosition(partial);
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        boolean visible = !mc.options.getCameraType().isFirstPerson() && !mc.player.isInvisible();
        double head = mc.player.isCrouching() ? 1.5 : 1.85;

        if (visible && Draw.show("Devil Horns") && Settings.opt("Devil Horns", "Style") == 1) {
            double body = Math.toRadians(mc.player.getViewYRot(partial));
            Vec3 side = new Vec3(Math.cos(body), 0, Math.sin(body));
            for (int d = -1; d <= 1; d += 2) {
                Vec3 last = pos.add(side.scale(d * 0.18)).add(0, head, 0);
                for (int i = 1; i <= 7; i++) {
                    Vec3 p = pos.add(side.scale(d * (0.18 + Math.sin(i / 7.0 * 2.2) * 0.2))).add(0, head + i * 0.048, 0);
                    Draw.line(last, p, Settings.wave(i * 0.2, 80), 14f - i * 1.6f);
                    Draw.line(last, p, Settings.wave(i * 0.2, 255), 7f - i * 0.8f);
                    last = p;
                }
                Souls.glowDot(last, right, up, 0.025, Settings.wave(1.4, 230));
            }
        }
        if (visible && Draw.show("Saturn Ring")) {
            Vec3 c = pos.add(0, 0.95, 0);
            for (int k = 0; k < 3; k++) {
                double r = 0.85 + k * 0.1;
                Vec3 last = circle(c, r, 0).add(0, Math.sin(time) * 0.28 * r, 0);
                for (int i = 1; i <= 48; i++) {
                    double a = i * Math.PI / 24;
                    Vec3 p = circle(c, r, a).add(0, Math.sin(a + time) * 0.28 * r, 0);
                    Draw.line(last, p, Settings.wave(a + k, 200 - k * 55), 2.5f - k * 0.5f);
                    last = p;
                }
            }
            double m = time * 1.7;
            Souls.glowDot(circle(c, 1.05, m).add(0, Math.sin(m + time) * 0.28 * 1.05, 0), right, up, 0.055, 0xF0FFFFFF);
        }
        if (visible && Draw.show("Orbit Hearts")) {
            for (int i = 0; i < 5; i++) {
                double a = time * 1.4 + i * Math.PI * 2 / 5;
                Vec3 p = circle(pos.add(0, 1.1 + Math.sin(a * 2) * 0.3, 0), 0.9, a);
                // double beat, like a real heart
                double beat = 1 + 0.22 * Math.pow(Math.max(0, Math.sin(time * 5.5 + i)), 8)
                        + 0.14 * Math.pow(Math.max(0, Math.sin(time * 5.5 + i - 1.1)), 8);
                heart(p, right, up, 0.13 * beat, Settings.wave(i, 70));
                heart(p, right, up, 0.085 * beat, Settings.wave(i, 240));
                Souls.disc(p.add(right.scale(-0.035)).add(up.scale(0.03)), right, up, 0.014, 0xD0FFFFFF);
            }
        }
        if (visible && Draw.show("Snow Cloud")) {
            Vec3 c = pos.add(0, head + 0.75 + Math.sin(time * 1.3) * 0.04, 0);
            for (int i = 0; i < 14; i++) {
                Vec3 p = circle(c, 0.1 + 0.33 * hash(i, 1), i * 0.7 + time * 0.3)
                        .add(0, hash(i, 2) * 0.14 + Math.sin(time * 2 + i) * 0.015, 0);
                Souls.disc(p, right, up, 0.18, 0x38C8D8F0);
                Souls.disc(p.add(0, 0.03, 0), right, up, 0.12, 0x80FFFFFF);
            }
            for (int i = 0; i < 18; i++) {
                double fall = (time * 0.6 + hash(i, 3)) % 1;
                Vec3 p = circle(c, 0.4 * hash(i, 4), hash(i, 5) * 6.28).add(0, -fall * 0.7, 0);
                dot(p, right, up, 0.02, ((int) (230 * (1 - fall)) << 24) | 0xFFFFFF);
            }
        }
        if (Draw.show("Breadcrumbs")) {
            Vec3 last = null;
            int i = 0;
            for (Vec3 c : crumbs) {
                Vec3 p = c.add(0, 0.08, 0);
                // a jump in the list means you were teleported
                if (last != null && last.distanceTo(p) < 8) CarveVisuals.glow(last, p, i * 0.15, 255 - i * 4);
                if (i % 4 == 0) Souls.glowDot(p, right, up, 0.04 * (1 - i / 75.0), Settings.wave(i * 0.15, 230 - i * 3));
                last = p;
                i++;
            }
        }

        if (target != null) {
            Vec3 base = target.getPosition(partial);
            double width = target.getBbWidth() + 0.2, height = target.getBbHeight();
            if (Draw.aim("Jello Circle")) {
                double y = height * (Math.sin(time * 2.6) + 1) / 2, trail = -Math.cos(time * 2.6) * 0.45;
                for (int i = 0; i < 48; i++) {
                    double a = i * Math.PI / 24, b = a + Math.PI / 24;
                    Vec3 p = circle(base.add(0, y, 0), width, a), q = circle(base.add(0, y, 0), width, b);
                    for (int k = 0; k < 6; k++) {
                        double from = trail * k / 6, to = trail * (k + 1) / 6;
                        CarveVisuals.quad(p.add(0, from, 0), q.add(0, from, 0), q.add(0, to, 0), p.add(0, to, 0), Settings.wave(a, 90 - k * 14));
                    }
                    Draw.line(p, q, Settings.wave(a, 255), 2.5f);
                    Draw.line(p, q, Settings.wave(a, 60), 7f);
                }
                for (int i = 0; i < 3; i++) {
                    double a = time * 2 + i * Math.PI * 2 / 3;
                    Souls.glowDot(circle(base.add(0, y, 0), width, a), right, up, 0.035, 0xF0FFFFFF);
                }
            }
            if (Draw.aim("Ghost Souls")) ghostSouls(target, base, time, right, up);
            if (Draw.aim("Target Crystals")) {
                for (int i = 0; i < 8; i++) {
                    double a = time + i * Math.PI / 4;
                    Vec3 p = circle(base.add(0, height * (0.2 + 0.6 * hash(i, 6)), 0), width + 0.15, a);
                    Vec3 top = p.add(0, 0.17, 0), bottom = p.add(0, -0.17, 0);
                    Vec3 r = right.scale(0.065);
                    CarveVisuals.quad(top, p.add(r), bottom, p.subtract(r), Settings.wave(i, 190));
                    Draw.line(top, bottom, 0xE0FFFFFF, 1.2f);
                    Souls.disc(p, right, up, 0.16, Settings.wave(i, 35));
                    Draw.line(top, p.add(r), Settings.wave(i, 255), 1.2f);
                    Draw.line(p.add(r), bottom, Settings.wave(i, 255), 1.2f);
                    Draw.line(bottom, p.subtract(r), Settings.wave(i, 255), 1.2f);
                    Draw.line(p.subtract(r), top, Settings.wave(i, 255), 1.2f);
                }
            }
        }

        Draw.reset();
        cubes.removeIf(c -> now - c.start() > 800);
        for (Cube c : cubes) {
            double age = (now - c.start()) / 1000.0;
            Vec3 p = c.pos().add(c.velocity().scale((1 - Math.exp(-4 * age)) / 4)).add(0, -0.8 * age * age, 0);
            cube(p, 0.07 * (1 - age), age * 9, Settings.wave(age * 4, 255));
        }
        sparks.removeIf(s -> now - s.start() > 450);
        for (Cube s : sparks) {
            double age = (now - s.start()) / 1000.0;
            Vec3 p = s.pos().add(s.velocity().scale((1 - Math.exp(-5 * age)) / 5)).add(0, -2.2 * age * age, 0);
            Vec3 tail = p.subtract(s.velocity().scale(0.05 * (1 - age * 2)));
            int alpha = (int) (255 * (1 - age / 0.45));
            Draw.line(tail, p, Settings.wave(age * 6, alpha / 3), 6f);
            Draw.line(tail, p, (alpha << 24) | 0xFFFFFF, 1.8f);
        }

        if (visible && Draw.show("Music Notes")) {
            for (int i = 0; i < 6; i++) {
                double life = (time * 0.35 + i / 6.0) % 1;
                Vec3 p = circle(pos.add(0, 0.7 + life * 1.6, 0), 0.75, i * 2.4 + time * 0.5)
                        .add(right.scale(Math.sin(time * 3 + i) * 0.07));
                int color = Settings.wave(i, (int) (255 * Math.sin(Math.PI * life)));
                Souls.disc(p.add(up.scale(0.08)), right, up, 0.17, ((color >>> 24) / 8 << 24) | (color & 0xFFFFFF));
                Vec3 stem = p.add(right.scale(0.05)), top = stem.add(up.scale(0.22));
                dot(p, right, up, 0.055, color);
                Draw.line(stem, top, color, 2.2f);
                Draw.line(top, top.add(right.scale(0.09)).add(up.scale(-0.07)), color, 2.2f);
            }
        }
        if (visible && Draw.show("Shield Dome")) {
            Vec3 c = pos.add(0, 1, 0);
            // a bright band sweeps over the dome, and the whole shield flashes when you get hurt
            double sweep = Math.sin(time * 1.6) * 1.2;
            CarveVisuals.glowRing(c.add(0, Math.sin(sweep) * 1.25, 0), Math.cos(sweep) * 1.25, 0,
                    mc.player.hurtTime > 0 ? 255 : 160);
            if (mc.player.hurtTime > 0) Souls.disc(c, right, up, 1.25, Settings.wave(0, 12 * mc.player.hurtTime));
            for (int ring = -2; ring <= 2; ring++) {
                double lat = ring * 0.5, r = Math.cos(lat) * 1.25, y = Math.sin(lat) * 1.25;
                Vec3 last = circle(c.add(0, y, 0), r, time * 0.4);
                for (int i = 1; i <= 32; i++) {
                    Vec3 p = circle(c.add(0, y, 0), r, time * 0.4 + i * Math.PI / 16);
                    Draw.line(last, p, Settings.wave(ring + i * 0.2, 90), 1.3f);
                    last = p;
                }
            }
            for (int m = 0; m < 8; m++) {
                double a = time * 0.4 + m * Math.PI / 4;
                Vec3 last = circle(c.add(0, -1.25, 0), 0, a);
                for (int i = 1; i <= 16; i++) {
                    double lat = -Math.PI / 2 + i * Math.PI / 16;
                    Vec3 p = circle(c.add(0, Math.sin(lat) * 1.25, 0), Math.cos(lat) * 1.25, a);
                    Draw.line(last, p, Settings.wave(m, 70), 1.3f);
                    last = p;
                }
            }
        }
        if (visible && Draw.show("Pulse Waves")) {
            for (int i = 0; i < 3; i++) {
                double t = (time * 0.6 + i / 3.0) % 1;
                CarveVisuals.glowRing(pos.add(0, 0.05, 0), 0.3 + t * 1.6, i * 2, (int) (230 * (1 - t)));
                Souls.disc(pos.add(0, 0.04, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.3 + t * 1.6, Settings.wave(i * 2, (int) (30 * (1 - t))));
            }
        }
        if (Draw.show("Falling Leaves")) {
            int[] colors = {0xE0E8892B, 0xE0C9462C, 0xE0E5B93A};
            float base = Draw.alpha;
            for (int i = 0; i < 70; i++) {
                Vec3 p = new Vec3(wrap(hash(i, 20) * 24 + Math.sin(time + i) * 0.7, pos.x, 24),
                        wrap(hash(i, 21) * 10 - time * (0.5 + hash(i, 22) * 0.4), pos.y + 3, 10),
                        wrap(hash(i, 23) * 24 + time * 0.4, pos.z, 24));
                Draw.alpha = base * Draw.soft(p.x - pos.x, 12) * Draw.soft(p.z - pos.z, 12) * Draw.soft(p.y - pos.y - 3, 5);
                double spin = time * 1.7 + i;
                Vec3 a = right.scale(Math.cos(spin) * 0.1).add(up.scale(Math.sin(spin) * 0.1));
                Vec3 b = right.scale(-Math.sin(spin) * 0.05).add(up.scale(Math.cos(spin) * 0.05));
                CarveVisuals.quad(p.add(a), p.add(b), p.subtract(a), p.subtract(b), colors[i % 3]);
                // midrib and stem
                Draw.line(p.add(a), p.subtract(a.scale(1.45)), 0xD07A3A14, 1.2f);
            }
        }
        if (Draw.show("Galaxy")) {
            Vec3 c = pos.add(0, 45, 0);
            for (int i = 0; i < 260; i++) {
                double d = hash(i, 24), a = (i % 3) * Math.PI * 2 / 3 + d * 5 + time * 0.05 + (hash(i, 25) - 0.5) * 0.6;
                Vec3 p = circle(c, 2 + d * 30, a);
                double twinkle = 0.75 + 0.25 * Math.sin(time * 2.5 + i);
                dot(p, new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.12 + 0.2 * hash(i, 26), Settings.wave(d * 4, (int) ((240 - d * 150) * twinkle)));
            }
            for (int i = 1; i <= 4; i++) {
                Souls.disc(c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), i * 1.1, Settings.wave(1, 46 - i * 8));
            }
            Souls.disc(c.add(0, -0.1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.8, 0xD0FFFFFF);
        }

        Draw.reset();
        bolts.removeIf(b -> now - b.start() > 500);
        for (Bolt b : bolts) {
            double t = (now - b.start()) / 500.0;
            // flickers like real lightning
            int alpha = (int) (255 * (1 - t) * (0.65 + 0.35 * Math.signum(Math.sin((now - b.start()) / 22.0))));
            int shape = (int) ((now - b.start()) / 90);
            Vec3 last = b.pos();
            for (int i = 1; i <= 14; i++) {
                Vec3 p = b.pos().add((hash(i + shape * 20, 7) - 0.5) * 0.9, i * 0.9, (hash(i + shape * 20, 8) - 0.5) * 0.9);
                if (i % 3 == 0) {
                    Vec3 fork = p.add((hash(i + shape, 27) - 0.5) * 2.4, -0.7, (hash(i + shape, 28) - 0.5) * 2.4);
                    Draw.line(p, fork, Settings.wave(i, alpha / 3), 6f);
                    Draw.line(p, fork, (alpha << 24) | 0xFFFFFF, 1.4f);
                }
                Draw.line(last, p, Settings.wave(i * 0.3, alpha / 4), 14f);
                Draw.line(last, p, (alpha << 24) | 0xFFFFFF, 3f);
                last = p;
            }
            CarveVisuals.glowRing(b.pos().add(0, 0.05, 0), 0.3 + t * 2.5, 0, alpha);
        }

        if (Draw.show("Bubbles")) {
            float base = Draw.alpha;
            for (int i = 0; i < 45; i++) {
                Vec3 p = new Vec3(wrap(hash(i, 9) * 20 + Math.sin(time * 0.6 + i) * 0.4, pos.x, 20),
                        wrap(hash(i, 10) * 7 + time * 0.3, pos.y + 2.5, 7), wrap(hash(i, 11) * 20, pos.z, 20));
                Draw.alpha = base * Draw.soft(p.x - pos.x, 10) * Draw.soft(p.z - pos.z, 10) * Draw.soft(p.y - pos.y - 2.5, 3.5);
                double r = 0.06 + 0.09 * hash(i, 12), wobble = 0.09 * Math.sin(time * 5 + i);
                Souls.disc(p, right, up, r, Settings.wave(i + 2, 28));
                Vec3 last = p.add(right.scale(r * (1 + wobble)));
                for (int k = 1; k <= 16; k++) {
                    double a = k * Math.PI / 8;
                    Vec3 q = p.add(right.scale(Math.cos(a) * r * (1 + wobble))).add(up.scale(Math.sin(a) * r * (1 - wobble)));
                    Draw.line(last, q, Settings.wave(i, 170), 1.3f);
                    last = q;
                }
                dot(p.add(right.scale(-r * 0.4)).add(up.scale(r * 0.4)), right, up, r * 0.2, 0xD0FFFFFF);
            }
        }
        if (Draw.show("Heart Particles")) {
            for (int i = 0; i < 40; i++) {
                double life = (time * 0.12 + hash(i, 13)) % 1;
                Vec3 p = new Vec3(wrap(hash(i, 14) * 20, pos.x, 20), pos.y + life * 5, wrap(hash(i, 15) * 20, pos.z, 20))
                        .add(right.scale(Math.sin(time * 1.8 + i) * 0.22));
                int alpha = (int) (220 * Math.sin(Math.PI * life));
                heart(p, right, up, 0.16, Settings.wave(i, alpha / 5));
                heart(p, right, up, 0.11, Settings.wave(i, alpha));
                Souls.disc(p.add(right.scale(-0.03)).add(up.scale(0.025)), right, up, 0.014, (alpha << 24) | 0xFFFFFF);
            }
        }

        Vec3 eye = pos.add(0, 1.6, 0);
        if (Draw.show("Constellations")) {
            for (int g = 0; g < 9; g++) {
                Vec3 last = null;
                for (int i = 0; i < 6; i++) {
                    double a = g * 0.7 + (hash(g * 10 + i, 16) - 0.5) * 0.5, e = 0.3 + (g % 3) * 0.3 + (hash(g * 10 + i, 17) - 0.5) * 0.3;
                    Vec3 p = eye.add(new Vec3(Math.cos(a) * Math.cos(e), Math.sin(e), Math.sin(a) * Math.cos(e)).scale(58));
                    if (last != null) {
                        Draw.line(last, p, Settings.wave(g, 110), 1.3f);
                        // a light travelling along the lines
                        double k = (time * 0.5 + g * 0.13 + i * 0.2) % 1;
                        orb(last.add(p.subtract(last).scale(k)), right, up, 0.12, g, 200);
                    }
                    orb(p, right, up, 0.3, g, (int) (190 + 60 * Math.sin(time * 2 + i + g)));
                    last = p;
                }
            }
        }
        if (Draw.show("Big Moon")) {
            Vec3 c = eye.add(20, 30, 40);
            Vec3 n = c.subtract(eye).normalize();
            Vec3 x = n.cross(new Vec3(0, 1, 0)).normalize(), y = x.cross(n).normalize();
            double[] size = {9, 7, 5.6, 4.5};
            int[] color = {Settings.wave(0, 18), Settings.wave(0, 40), Settings.wave(1, 90), 0xF0FFF8E8};
            for (int k = 0; k < 4; k++) {
                for (int i = 0; i < 40; i++) {
                    double a = i * Math.PI / 20, b = a + Math.PI / 20;
                    CarveVisuals.quad(c, c.add(x.scale(Math.cos(a) * size[k])).add(y.scale(Math.sin(a) * size[k])),
                            c.add(x.scale(Math.cos(b) * size[k])).add(y.scale(Math.sin(b) * size[k])), c, color[k]);
                }
            }
            // craters, slightly in front of the moon
            double[][] craters = {{-1.6, 1.2, 1.0}, {1.3, 0.4, 0.7}, {0.2, -1.8, 1.25}, {-2.2, -0.9, 0.5}, {1.8, 2.1, 0.55}, {0.3, 1.9, 0.4}};
            for (double[] k : craters) {
                Vec3 at = c.add(x.scale(k[0])).add(y.scale(k[1])).add(n.scale(-0.2));
                Souls.disc(at, x, y, k[2], 0x50B8B4A4);
                Souls.disc(at.add(x.scale(-0.12)).add(y.scale(0.12)), x, y, k[2] * 0.7, 0x38A09C90);
            }
        }
    }

    /** Draws one small panel like the top bar, if its module is on; returns the next free y. */
    private static int pill(Minecraft mc, GuiGraphicsExtractor g, String id, String text, int y, int dot) {
        if (!Draw.show(id)) return y;
        int w = mc.font.width(text) + 18;
        CarveVisuals.begin(g, id, 5, y, w, 14);
        CarveVisuals.panel(g, 5, y, w, 14);
        CarveVisuals.round(g, 9, y + 4, 6, 6, dot != 0 ? dot : Settings.wave(y / 40.0, 255));
        Draw.text(g, text, 18, y + 3, 0xFFFFFFFF, false);
        CarveVisuals.end(g);
        return y + Math.round(17 * Draw.level(id));
    }

    private static void pills(Minecraft mc, GuiGraphicsExtractor g) {
        var p = mc.player;
        String[] facing = {"South", "West", "North", "East"};
        var item = p.getMainHandItem();
        String held = item.isEmpty() ? "Empty hand" : item.isDamageableItem()
                ? "Durability " + (item.getMaxDamage() - item.getDamageValue()) : "Count " + item.getCount();
        int online = mc.getConnection() == null ? 0 : mc.getConnection().getOnlinePlayers().size();
        int y = g.guiHeight() / 2 - 40;
        y = pill(mc, g, "Coords", "XYZ " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ(), y, 0);
        y = pill(mc, g, "Direction", facing[Math.floorMod(Math.round(p.getYRot() / 90), 4)]
                + new String[]{" (+Z)", " (-X)", " (-Z)", " (+X)"}[Math.floorMod(Math.round(p.getYRot() / 90), 4)], y, 0);
        y = pill(mc, g, "Health", (int) Math.ceil(p.getHealth()) + " / " + (int) p.getMaxHealth() + " HP", y,
                CarveVisuals.healthColor(p.getHealth() / p.getMaxHealth()));
        y = pill(mc, g, "Food", "Hunger " + p.getFoodData().getFoodLevel() + " / 20", y,
                CarveVisuals.healthColor(p.getFoodData().getFoodLevel() / 20.0));
        y = pill(mc, g, "Armor Points", "Armor " + p.getArmorValue(), y,
                CarveVisuals.healthColor(p.getArmorValue() / 20.0));
        y = pill(mc, g, "Held Item", held, y, item.isDamageableItem()
                ? CarveVisuals.healthColor(1 - item.getDamageValue() / (double) item.getMaxDamage()) : 0);
        y = pill(mc, g, "Players Online", online + " online", y, 0);
        pill(mc, g, "Date", java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.ENGLISH)), y, 0);

    }

    static void hud(Minecraft mc, GuiGraphicsExtractor g, long now) {
        int w = g.guiWidth(), h = g.guiHeight();
        pills(mc, g);
        if (Draw.show("Low HP Vignette")) {
            float health = mc.player.getHealth() / mc.player.getMaxHealth();
            if (health < 0.4f) {
                // two quick beats, then a pause; faster the lower you are
                double beat = now % (long) (600 + health * 1500) / 220.0;
                double pulse = beat < 1 ? Math.sin(beat * Math.PI) : beat < 2 ? 0.6 * Math.sin((beat - 1) * Math.PI) : 0;
                double strength = (1 - health / 0.4) * (0.65 + 0.35 * pulse);
                for (int i = 0; i < 24; i++) {
                    int color = ((int) (strength * 130 * Math.pow(1 - i / 24.0, 2)) << 24) | 0xE0102A;
                    Draw.fill(g, i * 2, i * 2, w - i * 2, i * 2 + 2, color);
                    Draw.fill(g, i * 2, h - i * 2 - 2, w - i * 2, h - i * 2, color);
                    Draw.fill(g, i * 2, i * 2 + 2, i * 2 + 2, h - i * 2 - 2, color);
                    Draw.fill(g, w - i * 2 - 2, i * 2 + 2, w - i * 2, h - i * 2 - 2, color);
                }
            }
        }
        if (Draw.show("Combo Counter") && (combo > 1 || HudEditorScreen.open)) {
            String text = combo + "x Combo";
            int tw = mc.font.width(text) + 16, x = w / 2 - tw / 2, y = h / 2 + 30;
            CarveVisuals.begin(g, "Combo Counter", x, y, tw, 16);
            // bumps up with every hit; the bar shows how long the combo still lasts
            y -= (int) (3 * Math.max(0, 1 - (now - hitAt) / 140.0));
            CarveVisuals.panel(g, x, y, tw, 16);
            Draw.text(g, text, x + 8, y + 4, now - hitAt < 150 ? 0xFFFFFFFF : Settings.wave(0, 255), true);
            int left = (int) ((tw - 8) * Math.max(0, 1 - (now - hitAt) / 3000.0));
            if (left > 0) Draw.fill(g, x + 4, y + 14, x + 4 + left, y + 15, Settings.wave(1, 255));
            CarveVisuals.end(g);
        }
        if (Draw.show("Dynamic Island")) {
            boolean toggled = now - Settings.toggledAt < 1800;
            String text = toggled ? Settings.toggled + (Draw.show(Settings.toggled) ? "  on" : "  off")
                    : !Lyrics.lines.isEmpty() ? mc.font.plainSubstrByWidth(Lyrics.title, 150)
                    : "Snow Visuals  |  " + mc.getFps() + " FPS";
            islandWidth += (mc.font.width(text) + 26 - islandWidth) * 0.18;
            int tw = (int) Math.round(islandWidth), x = w / 2 - tw / 2, y = 52;
            CarveVisuals.begin(g, "Dynamic Island", x, y, tw, 18);
            CarveVisuals.round(g, x, y, tw, 18, 0xF0000000);
            CarveVisuals.round(g, x + 6, y + 6, 6, 6, toggled && !Draw.show(Settings.toggled) ? 0xFFFF4A5E : Settings.wave(0, 255));
            Draw.text(g, mc.font.plainSubstrByWidth(text, Math.max(0, tw - 20)), x + 17, y + 5, 0xFFFFFFFF, false);
            CarveVisuals.end(g);
        }
        if (Draw.show("Radar")) {
            int size = 70, x = w - size - 5, y = h - 190, cx = x + size / 2, cy = y + size / 2;
            CarveVisuals.begin(g, "Radar", x, y, size, size);
            CarveVisuals.panel(g, x, y, size, size);
            Draw.fill(g, cx, y + 5, cx + 1, y + size - 5, 0x40FFFFFF);
            Draw.fill(g, x + 5, cy, x + size - 5, cy + 1, 0x40FFFFFF);
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI / 24;
                int rx = cx + (int) Math.round(Math.cos(a) * 20), ry = cy + (int) Math.round(Math.sin(a) * 20);
                Draw.fill(g, rx, ry, rx + 1, ry + 1, 0x50FFFFFF);
            }
            double sweep = now / 500.0;
            for (int i = 2; i < 30; i++) {
                for (int k = 0; k < 6; k++) {
                    int sx = cx + (int) (Math.cos(sweep - k * 0.09) * i), sy = cy + (int) (Math.sin(sweep - k * 0.09) * i);
                    Draw.fill(g, sx, sy, sx + 1, sy + 1, Settings.wave(0, 150 - k * 25));
                }
            }
            Draw.text(g, "N", cx - (int) (Math.sin(Math.toRadians(mc.player.getYRot())) * 28) - 3,
                    cy + (int) (Math.cos(Math.toRadians(mc.player.getYRot())) * 28) - 4, 0xFFFF6070, true);
            double yaw = Math.toRadians(mc.player.getYRot());
            for (var e : mc.level.entitiesForRendering()) {
                // only players you can actually see, so it is no wallhack
                if (!(e instanceof Player other) || e == mc.player || other.isInvisible() || !mc.player.hasLineOfSight(other)) continue;
                double dx = other.getX() - mc.player.getX(), dz = other.getZ() - mc.player.getZ();
                int px = cx + (int) (-dx * Math.cos(yaw) - dz * Math.sin(yaw));
                int py = cy + (int) (dx * Math.sin(yaw) - dz * Math.cos(yaw));
                if (Math.abs(px - cx) < 31 && Math.abs(py - cy) < 31) Draw.fill(g, px - 1, py - 1, px + 2, py + 2, Settings.wave(0, 255));
            }
            Draw.fill(g, cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
            CarveVisuals.end(g);
        }
        if (Draw.show("Totem Counter")) {
            int count = 0;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                ItemStack stack = mc.player.getInventory().getItem(i);
                if (stack.getItem() == Items.TOTEM_OF_UNDYING) count += stack.getCount();
            }
            if (count > 0 || HudEditorScreen.open) {
                int x = w / 2 - 120, y = h - 22;
                CarveVisuals.begin(g, "Totem Counter", x, y, 24, 20);
                CarveVisuals.panel(g, x, y, 24, 20);
                g.item(new ItemStack(Items.TOTEM_OF_UNDYING), x + 3, y + 2);
                Draw.text(g, String.valueOf(count), x + 16, y + 11, count > 1 ? 0xFFFFFFFF
                        : now / 300 % 2 == 0 ? 0xFFFF3040 : 0xFFFFA0A0, true);
                CarveVisuals.end(g);
            }
        }
        if (Draw.show("Session Info")) {
            int x = w - 115, y = 180;
            long s = (now - SESSION) / 1000;
            String[][] rows = {{"Playtime", String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)},
                    {"Hits", String.valueOf(hits)}, {"Kills", String.valueOf(kills)},
                    {"Hits / min", String.format("%.1f", hits / Math.max(1.0, s / 60.0))}};
            CarveVisuals.begin(g, "Session Info", x, y, 110, 63);
            CarveVisuals.panel(g, x, y, 110, 63);
            Draw.text(g, "Session", x + 6, y + 6, Settings.wave(0, 255), false);
            for (int i = 0; i < rows.length; i++) {
                Draw.text(g, rows[i][0], x + 6, y + 18 + i * 11, 0xFFFFFFFF, false);
                Draw.text(g, rows[i][1], x + 104 - mc.font.width(rows[i][1]), y + 18 + i * 11, 0xFF9A9A9A, false);
            }
            CarveVisuals.end(g);
        }
        if (Draw.show("Speed Graph")) {
            int x = 180, y = h - 45;
            CarveVisuals.begin(g, "Speed Graph", x, y, 130, 40);
            CarveVisuals.panel(g, x, y, 130, 40);
            int i = 0;
            double last = 0;
            for (double speed : speeds) {
                int bar = (int) Math.max(1, Math.min(24, speed * 2.4));
                Draw.fill(g, x + 5 + i * 2, y + 36 - bar, x + 6 + i * 2, y + 36, Settings.wave(i * 0.1, 220));
                i++;
                last = speed;
            }
            Draw.text(g, String.format("%.1f BPS", last), x + 6, y + 4, 0xFFFFFFFF, false);
            // the highest recent speed stays for a while and sinks slowly
            double highest = 0;
            for (double speed : speeds) highest = Math.max(highest, speed);
            peakSpeed = Math.max(highest, peakSpeed * 0.997);
            int mark = y + 36 - (int) Math.max(1, Math.min(24, peakSpeed * 2.4));
            Draw.fill(g, x + 5, mark, x + 125, mark + 1, 0x50FFFFFF);
            String top = String.format("max %.1f", peakSpeed);
            Draw.text(g, top, x + 124 - mc.font.width(top), y + 4, 0xFF9A9A9A, false);
            CarveVisuals.end(g);
        }
    }
}
