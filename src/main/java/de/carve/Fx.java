package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** The additional player, combat, world and sky visuals. */
final class Fx {
    private record Step(Vec3 pos, double yaw, int side, long start) {}
    private record Burst(Vec3 pos, long start) {}
    private record Number(Vec3 pos, String text, long start) {}

    private static final List<Step> steps = new ArrayList<>();
    private static final List<Burst> rings = new ArrayList<>(), beams = new ArrayList<>();
    private static final List<Number> numbers = new ArrayList<>();
    private static LivingEntity watched;
    private static float watchedHealth;
    private static int side = 1;

    static void clear() {
        steps.clear();
        rings.clear();
        beams.clear();
        numbers.clear();
        watched = null;
    }

    static void hit(LivingEntity e) {
        if (Settings.on("Hit Ring")) rings.add(new Burst(e.position().add(0, e.getBbHeight() * 0.55, 0), System.currentTimeMillis()));
        if (watched != e) {
            watched = e;
            watchedHealth = e.getHealth();
        }
    }

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (watched != null) {
            float health = watched.getHealth();
            if (health < watchedHealth && Settings.on("Damage Numbers")) {
                Vec3 at = watched.position().add(Math.random() * 0.8 - 0.4, watched.getBbHeight() + 0.1, Math.random() * 0.8 - 0.4);
                numbers.add(new Number(at, String.valueOf(Math.max(1, Math.round(watchedHealth - health))), now));
            }
            watchedHealth = health;
            if (!watched.isAlive()) {
                if (Settings.on("Kill Beam")) beams.add(new Burst(watched.position(), now));
                watched = null;
            }
        }
        if (Settings.on("Footsteps") && mc.player.onGround()
                && (steps.isEmpty() || steps.get(steps.size() - 1).pos().distanceTo(mc.player.position()) > 0.7)) {
            side = -side;
            steps.add(new Step(mc.player.position(), Math.toRadians(mc.player.getYRot()), side, now));
        }
        steps.removeIf(s -> now - s.start() > 3000);
    }

    private static double hash(int i, int salt) {
        double v = Math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    /** Wraps a fixed world coordinate into a box around the player. */
    private static double wrap(double value, double center, double size) {
        return center + Math.floorMod((long) Math.floor((value - center + size / 2) * 1000), (long) (size * 1000)) / 1000.0 - size / 2;
    }

    private static void fill(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) { CarveVisuals.quad(a, b, c, d, color); }

    private static void dot(Vec3 p, Vec3 right, Vec3 up, double size, int color) {
        // soft edge plus an octagon core, so particles look round
        int soft = (((color >>> 24) / 4) << 24) | (color & 0xFFFFFF);
        fill(p.add(right.scale(size * 1.5)), p.add(up.scale(size * 1.5)), p.subtract(right.scale(size * 1.5)), p.subtract(up.scale(size * 1.5)), soft);
        Vec3 x = right.scale(size * 0.85), y = up.scale(size * 0.85);
        Vec3 dx = x.scale(0.7), dy = y.scale(0.7);
        fill(p.add(x), p.add(dx).add(dy), p.add(y), p, color);
        fill(p.add(y), p.subtract(dx).add(dy), p.subtract(x), p, color);
        fill(p.subtract(x), p.subtract(dx).subtract(dy), p.subtract(y), p, color);
        fill(p.subtract(y), p.add(dx).subtract(dy), p.add(x), p, color);
    }

    private static Vec3 sky(Vec3 eye, double azimuth, double elevation, double radius) {
        return eye.add(Math.cos(azimuth) * Math.cos(elevation) * radius, Math.sin(elevation) * radius,
                Math.sin(azimuth) * Math.cos(elevation) * radius);
    }

    static void render(Minecraft mc, float partial, long now) {
        double time = now / 1000.0;
        Vec3 pos = mc.player.getPosition(partial), eye = pos.add(0, 1.6, 0);
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        boolean visible = !mc.options.getCameraType().isFirstPerson() && !mc.player.isInvisible();
        double head = mc.player.isCrouching() ? 1.5 : 1.85;

        player(pos, head, visible, time, right, up);
        combat(now, right, up);
        world(mc, pos, time, right, up);
        rain(mc, pos, time);
        if (Draw.show("Wet Floor")) wetFloor(mc, partial, pos, time, visible);
        if (Draw.show("Glow Particles")) glowParticles(pos, time, right, up);
        skyFx(eye, time, now, right, up);
    }

    private static void player(Vec3 pos, double head, boolean visible, double time, Vec3 right, Vec3 up) {
        if (visible && Draw.show("Crown")) {
            Vec3 base = pos.add(0, head + 0.12, 0);
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20 + time, b = (i + 1) * Math.PI / 20 + time;
                Vec3 p = base.add(Math.cos(a) * 0.3, 0, Math.sin(a) * 0.3), q = base.add(Math.cos(b) * 0.3, 0, Math.sin(b) * 0.3);
                double ha = 0.08 + 0.14 * Math.abs(i % 8 - 4) / 4.0, hb = 0.08 + 0.14 * Math.abs((i + 1) % 8 - 4) / 4.0;
                fill(p, q, q.add(0, hb, 0), p.add(0, ha, 0), Settings.wave(i * Math.PI / 20, 120));
                Draw.line(p.add(0, ha, 0), q.add(0, hb, 0), Settings.wave(i * Math.PI / 20, 255), 2.0f);
                Draw.line(p, q, Settings.wave(i * Math.PI / 20, 255), 2.0f);
                // jewels on the peaks
                if (i % 8 == 0) Souls.glowDot(p.add(0, ha + 0.02, 0), right, up, 0.022, 0xF0FFFFFF);
            }
        }
        if (visible && Draw.show("Spiral Aura")) {
            for (int k = 0; k < 2; k++) {
                double tip = time * 3 + k * Math.PI + 30 * 0.2;
                Souls.glowDot(pos.add(Math.cos(tip) * 0.65, 30 * 0.033, Math.sin(tip) * 0.65), right, up, 0.05, Settings.wave(1.5 + k * 3, 230));
                for (int i = 0; i < 60; i++) {
                    double a = time * 3 + k * Math.PI + i * 0.2, b = a + 0.2;
                    int alpha = (int) (255 * Math.sin(Math.PI * i / 60));
                    CarveVisuals.glow(pos.add(Math.cos(a) * 0.65, i * 0.033, Math.sin(a) * 0.65),
                            pos.add(Math.cos(b) * 0.65, (i + 1) * 0.033, Math.sin(b) * 0.65), i * 0.05 + k * 3, alpha);
                }
            }
        }
        if (visible && Draw.show("Atom Rings")) {
            Vec3 center = pos.add(0, 1, 0);
            Souls.disc(center, right, up, 0.5 + 0.05 * Math.sin(time * 3), Settings.wave(1, 22));
            for (int k = 0; k < 3; k++) {
                double turn = k * Math.PI / 3 + time * 0.6;
                Vec3 axis = new Vec3(Math.cos(turn), 0, Math.sin(turn));
                Vec3 tilted = new Vec3(-Math.sin(turn) * 0.7, k == 1 ? -0.7 : 0.7, Math.cos(turn) * 0.7);
                Vec3 last = center.add(axis.scale(1.05));
                for (int i = 1; i <= 40; i++) {
                    double a = i * Math.PI / 20;
                    Vec3 p = center.add(axis.scale(Math.cos(a) * 1.05)).add(tilted.scale(Math.sin(a) * 1.05));
                    Draw.line(last, p, Settings.wave(k * 2, 110), 1.5f);
                    last = p;
                }
                double electron = time * 3 + k * 2;
                for (int i = 6; i >= 0; i--) {
                    double a = electron - i * 0.09;
                    Souls.glowDot(center.add(axis.scale(Math.cos(a) * 1.05)).add(tilted.scale(Math.sin(a) * 1.05)), right, up,
                            0.06 * (1 - i / 9.0), Settings.wave(k * 2, 255 - i * 34));
                }
            }
        }
        if (Draw.show("Sparkles") && visible) {
            for (int i = 0; i < 24; i++) {
                double life = (time * (0.4 + hash(i, 1) * 0.5) + hash(i, 2)) % 1;
                double a = hash(i, 3) * Math.PI * 2, r = 0.45 + hash(i, 4) * 0.5;
                Vec3 p = pos.add(Math.cos(a) * r, life * 2.2, Math.sin(a) * r);
                double s = 0.06 * Math.sin(Math.PI * life);
                Souls.disc(p, right, up, s * 1.3, Settings.wave(i, 60));
                Draw.line(p.subtract(right.scale(s)), p.add(right.scale(s)), Settings.wave(i, 255), 2.0f);
                Draw.line(p.subtract(up.scale(s * 1.5)), p.add(up.scale(s * 1.5)), Settings.wave(i, 255), 2.0f);
            }
        }
        if (Draw.show("Butterflies") && visible) {
            for (int i = 0; i < 3; i++) {
                double a = time * 0.9 + i * 2.1;
                Vec3 p = pos.add(Math.cos(a) * 1.2, 1.3 + Math.sin(a * 2.3) * 0.5, Math.sin(a) * 1.2);
                Vec3 forward = new Vec3(-Math.sin(a), 0, Math.cos(a)), out = new Vec3(Math.cos(a), 0, Math.sin(a));
                double flap = Math.sin(time * 14 + i) * 0.9;
                p = p.add(0, -Math.sin(flap) * 0.04, 0);
                Draw.line(p.subtract(forward.scale(0.08)), p.add(forward.scale(0.09)), 0xF0201820, 3.0f);
                for (int d = -1; d <= 1; d += 2) {
                    Vec3 feeler = p.add(forward.scale(0.17)).add(out.scale(d * 0.05)).add(0, 0.06, 0);
                    Draw.line(p.add(forward.scale(0.09)), feeler, 0xC0FFFFFF, 1.0f);
                }
                for (int d = -1; d <= 1; d += 2) {
                    Vec3 wing = out.scale(d * Math.cos(flap) * 0.2).add(0, Math.sin(flap) * 0.2, 0);
                    fill(p, p.add(wing).add(forward.scale(0.14)), p.add(wing.scale(0.75)), p, Settings.wave(i * 2, 220));
                    fill(p, p.add(wing.scale(0.7)), p.add(wing.scale(0.55)).add(forward.scale(-0.12)), p, Settings.wave(i * 2 + 1, 180));
                }
            }
        }
        if (Draw.show("Footsteps")) {
            long now = System.currentTimeMillis();
            for (Step s : steps) {
                int alpha = (int) (200 * Math.max(0, 1 - (now - s.start()) / 3000.0));
                Vec3 ahead = new Vec3(-Math.sin(s.yaw()), 0, Math.cos(s.yaw())), across = new Vec3(Math.cos(s.yaw()), 0, Math.sin(s.yaw()));
                Vec3 c = s.pos().add(across.scale(s.side() * 0.16)).add(0, 0.02, 0);
                dot(c, across.scale(0.6), ahead, 0.16, Settings.wave(s.side(), alpha));
                dot(c.add(ahead.scale(0.23)), across.scale(0.8), ahead.scale(0.7), 0.08, Settings.wave(s.side(), alpha));
                double age = (now - s.start()) / 500.0;
                if (age < 1) circle(c.x, c.y, c.z, 0.12 + age * 0.3, Settings.wave(s.side(), (int) (150 * (1 - age))));
            }
        }
    }

    private static void combat(long now, Vec3 right, Vec3 up) {
        Draw.reset();
        rings.removeIf(r -> now - r.start() > 400);
        for (Burst r : rings) {
            double t = (now - r.start()) / 400.0, radius = 0.2 + (1 - Math.pow(1 - t, 3)) * 1.1;
            Vec3 last = r.pos().add(right.scale(radius));
            for (int i = 1; i <= 40; i++) {
                double a = i * Math.PI / 20;
                Vec3 p = r.pos().add(right.scale(Math.cos(a) * radius)).add(up.scale(Math.sin(a) * radius));
                CarveVisuals.glow(last, p, i * 0.15, (int) (255 * (1 - t)));
                Vec3 in = r.pos().add(right.scale(Math.cos(a) * radius * 0.65)).add(up.scale(Math.sin(a) * radius * 0.65));
                Draw.line(r.pos().add(right.scale(Math.cos(a - Math.PI / 20) * radius * 0.65)).add(up.scale(Math.sin(a - Math.PI / 20) * radius * 0.65)),
                        in, ((int) (170 * (1 - t)) << 24) | 0xFFFFFF, 1.2f);
                if (i % 5 == 0) Souls.diamond(r.pos().add(p.subtract(r.pos()).scale(1.18)), right, up, 0.045 * (1 - t), Settings.wave(i, 240));
                last = p;
            }
        }
        beams.removeIf(b -> now - b.start() > 1200);
        for (Burst b : beams) {
            double t = (now - b.start()) / 1200.0;
            int alpha = (int) (255 * (1 - t));
            Vec3 top = b.pos().add(0, 14, 0);
            Draw.line(b.pos(), top, Settings.wave(0, alpha / 6), (float) (40 * (1 - t) + 4));
            Draw.line(b.pos(), top, Settings.wave(1, alpha / 3), (float) (18 * (1 - t) + 2));
            Draw.line(b.pos(), top, (alpha << 24) | 0xFFFFFF, 3.0f);
            CarveVisuals.glowRing(b.pos().add(0, 0.05, 0), 0.3 + t * 2, 0, alpha);
            for (int i = 0; i < 40; i++) {
                double h = (i / 40.0 + t * 1.3) % 1, a = i * 0.55 + t * 9;
                Souls.glowDot(b.pos().add(Math.cos(a) * (0.55 + t * 0.4), h * 7, Math.sin(a) * (0.55 + t * 0.4)), right, up,
                        0.05 * (1 - h), Settings.wave(i * 0.2, alpha));
            }
        }
        numbers.removeIf(n -> now - n.start() > 900);
        for (Number n : numbers) {
            double t = (now - n.start()) / 900.0;
            int alpha = (int) (255 * (1 - t * t));
            Vec3 origin = n.pos().add(0, t * 0.7, 0);
            // pops in big, then settles; strong hits turn yellow and red
            int damage = Integer.parseInt(n.text());
            int tone = damage >= 8 ? 0xFF4040 : damage >= 4 ? 0xFFC23C : 0xFFFFFF;
            double cursor = -StrokeFont.width(n.text()) / 2;
            double size = 0.3 * (1 + 0.7 * Math.max(0, 1 - t * 6)) * (1 + Math.min(10, damage) * 0.025);
            for (char c : n.text().toCharArray()) {
                StrokeFont.Glyph glyph = StrokeFont.glyph(c);
                for (double[][] stroke : glyph.strokes()) {
                    for (int i = 1; i < stroke.length; i++) {
                        Vec3 a = origin.add(right.scale((cursor + stroke[i - 1][0] / 6) * size)).add(up.scale(stroke[i - 1][1] / 6 * size));
                        Vec3 b = origin.add(right.scale((cursor + stroke[i][0] / 6) * size)).add(up.scale(stroke[i][1] / 6 * size));
                        Draw.line(a, b, Settings.wave(0, alpha / 3), 8.0f);
                        Draw.line(a, b, (alpha << 24) | tone, 3.0f);
                    }
                }
                cursor += glyph.width() / 6 + 0.26;
            }
        }
    }

    /** Souls like Ghost Souls, but flying freely through the air around you. */
    private static void fireflies(Vec3 pos, double time, Vec3 right, Vec3 up) {
        int count = (int) (36 * Settings.opt("Fireflies", "Amount")), mode = (int) Settings.opt("Fireflies", "Color");
        double speed = Settings.opt("Fireflies", "Speed"), size = Settings.opt("Fireflies", "Size");
        double length = Settings.opt("Fireflies", "Length");
        for (int i = 0; i < count; i++) {
            // the home point stays in the world; it only jumps to the other side once it is far away
            double hx = wrap(hash(i, 1) * 26, pos.x, 26), hz = wrap(hash(i, 3) * 26, pos.z, 26);
            double hy = wrap(hash(i, 2) * 5, pos.y + 2.2, 5);
            // fade out towards the edge of the box, so nothing pops in or out
            double edge = 1 - smooth(10, 13, Math.max(Math.abs(hx - pos.x), Math.abs(hz - pos.z)));
            edge *= 1 - smooth(1.8, 2.5, Math.abs(hy - pos.y - 2.2));
            if (edge <= 0.02) continue;
            double w1 = 0.55 + hash(i, 50) * 0.5, w2 = 0.9 + hash(i, 51) * 0.8, p1 = hash(i, 52) * 6.28, p2 = hash(i, 53) * 6.28;
            double turn = hash(i, 54) < 0.5 ? -1 : 1;
            Souls.Path path = t -> {
                double u = t * speed;
                return new Vec3(hx + Math.sin(u * w1 + p1) * 1.7 + Math.sin(u * w2 * 1.7 + p2) * 0.45,
                        hy + Math.sin(u * w2 + p1) * 0.55 + Math.sin(u * w1 * 2.3 + p2) * 0.2,
                        hz + Math.cos(u * w1 * turn + p1) * 1.7 + Math.cos(u * w2 * 1.3 + p2) * 0.45);
            };
            double pulse = 0.82 + 0.18 * Math.sin(time * 2.4 + i * 1.7);
            double head = (0.11 + 0.05 * hash(i, 55)) * size;
            // never right in front of your eyes
            Vec3 here = path.at(time);
            edge *= smooth(1.6, 3.2, here.distanceTo(pos.add(0, 1.6, 0)));
            Souls.trail(path, time, 0.065 / Math.max(0.25, speed), (int) (16 * length), head,
                    Souls.color(mode, i * 0.6), edge * pulse, right, up);
            // a tiny spark that drops off the head now and then
            double fall = (time * 0.8 + hash(i, 56)) % 1;
            Vec3 spark = path.at(time - fall * 0.8).add(0, -fall * fall * 0.45, 0);
            Souls.diamond(spark, right, up, head * 0.28 * (1 - fall), ((int) (210 * edge * (1 - fall)) << 24) | 0xFFFFFF);
        }
    }

    private static void world(Minecraft mc, Vec3 pos, double time, Vec3 right, Vec3 up) {
        if (Draw.show("Fireflies")) fireflies(pos, time, right, up);
        if (Draw.show("Sakura Petals")) {
            float base = Draw.alpha;
            for (int i = 0; i < (int) (90 * Settings.opt("Sakura Petals", "Amount")); i++) {
                Vec3 p = new Vec3(wrap(hash(i, 4) * 24 + time * 0.5 + Math.sin(time + i) * 0.5, pos.x, 24),
                        wrap(hash(i, 5) * 10 - time * (0.45 + hash(i, 6) * 0.3), pos.y + 3, 10),
                        wrap(hash(i, 7) * 24 + Math.cos(time * 0.7 + i) * 0.5, pos.z, 24));
                Draw.alpha = base * Draw.soft(p.x - pos.x, 12) * Draw.soft(p.z - pos.z, 12) * Draw.soft(p.y - pos.y - 3, 5);
                double spin = time * 2 + i, flip = 0.25 + 0.75 * Math.abs(Math.sin(time * 3 + i * 1.3));
                Vec3 a = right.scale(Math.cos(spin) * 0.09).add(up.scale(Math.sin(spin) * 0.09));
                Vec3 b = right.scale(-Math.sin(spin) * 0.055 * flip).add(up.scale(Math.cos(spin) * 0.055 * flip));
                int color = i % 3 == 0 ? 0xE0FFE3EF : 0xE0FFA9CB;
                // two halves with a notch at the tip, so it reads as a blossom petal
                fill(p.subtract(a), p.add(b), p.add(a).add(b.scale(0.45)), p.add(a.scale(0.55)), color);
                fill(p.subtract(a), p.add(a.scale(0.55)), p.add(a).subtract(b.scale(0.45)), p.subtract(b), color);
            }
        }
        if (Draw.show("Block Outline") && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var shape = mc.level.getBlockState(hit.getBlockPos()).getShape(mc.level, hit.getBlockPos());
            if (!shape.isEmpty()) {
                var box = shape.bounds().inflate(0.004).move(hit.getBlockPos());
                Vec3[] c = new Vec3[8];
                for (int i = 0; i < 8; i++) {
                    c[i] = new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ);
                }
                for (int i = 0; i < 8; i++) {
                    for (int bit = 1; bit <= 4; bit <<= 1) {
                        if ((i & bit) == 0) CarveVisuals.glow(c[i], c[i | bit], i * 0.7, 230);
                    }
                    Souls.glowDot(c[i], right, up, 0.018, Settings.wave(i * 0.7, 230));
                }
                // faint filled sides that breathe
                int tone = Settings.wave(0, (int) (26 + 14 * Math.sin(time * 3)));
                int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
                for (int[] f : faces) fill(c[f[0]], c[f[1]], c[f[2]], c[f[3]], tone);
            }
        }
    }

    private static double smooth(double from, double to, double v) {
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static void aurora(Vec3 eye, double clock, Vec3 right, Vec3 up) {
        Minecraft mc = Minecraft.getInstance();
        double quality = Settings.opt("Aurora", "Quality"), bright = Settings.opt("Aurora", "Brightness");
        double tall = Settings.opt("Aurora", "Height"), gaps = Settings.opt("Aurora", "Gaps");
        double time = clock % 100000 * Settings.opt("Aurora", "Speed");
        int bands = (int) Settings.opt("Aurora", "Bands");
        int parts = (int) (160 * quality), rows = Math.max(8, (int) (18 * quality));

        double[] height = new double[rows + 1], glow = new double[rows];
        for (int r = 0; r <= rows; r++) height[r] = Math.pow(r / (double) rows, 1.35) * 0.2 * tall;
        for (int r = 0; r < rows; r++) {
            double u = (r + 0.5) / rows;
            glow[r] = smooth(0, 0.12, u) * Math.exp(-2.6 * u) * (1 - u) * 1.55;
        }
        // only draw the half of the sky you can see, that pays for the finer steps
        double viewYaw = Math.toRadians(mc.player.getYRot()) + (mc.options.getCameraType().isMirrored() ? Math.PI : 0);
        double facing = Math.atan2(Math.cos(viewYaw), -Math.sin(viewYaw));
        boolean cull = Math.abs(mc.player.getXRot()) < 45;

        double step = Math.PI * 2 / parts;
        for (int band = 0; band < bands; band++) {
            for (int i = 0; i < parts; i++) {
                double a = i * step, b = a + step, mid = a + step / 2;
                if (cull && Math.cos(mid - facing) < -0.3) continue;
                double drift = Math.sin(mid * 2 + time * 0.21 + band * 2.1) + Math.sin(mid * 3 - time * 0.13 + band * 4.7);
                double visible = 1 - Math.min(1, gaps) * (1 - smooth(-0.9 + (gaps - 1), 0.9 + (gaps - 1), drift));
                double shimmer = 0.88 + 0.12 * Math.sin(mid * 7 - time * 0.7 + band * 2);
                double strength = 84 * bright * visible * shimmer;
                if (strength < 3) continue;
                // thin moving rays inside the curtain
                strength *= 0.86 + 0.28 * Math.pow(0.5 + 0.5 * Math.sin(mid * 41 + Math.sin(mid * 13 + time * 0.4) * 3 + band), 3);
                double ea = wave(a, time, band), eb = wave(b, time, band);
                for (int r = 0; r < rows; r++) {
                    int alpha = (int) Math.min(255, strength * glow[r]);
                    if (alpha < 2) continue;
                    fill(sky(eye, a, ea + height[r], 55), sky(eye, a, ea + height[r + 1], 55),
                            sky(eye, b, eb + height[r + 1], 55), sky(eye, b, eb + height[r], 55),
                            Settings.wave(band * 1.5 + mid + r * 1.4 / rows, alpha));
                }
            }
        }
    }

    /** Lower edge of a curtain; only whole multiples of a, so the ring has no seam. */
    private static double wave(double a, double time, int band) {
        return 0.36 + band * 0.13 + Math.sin(a * 2 + time * 0.16 + band * 2) * 0.06 + Math.sin(a * 5 - time * 0.23 + band) * 0.018;
    }

    /** Soft color gradient over the whole sky, behind the other sky visuals. */
    private static void skyColor(Vec3 eye) {
        double strength = Settings.opt("Sky Color", "Strength");
        for (int r = 0; r < 42; r++) {
            double low = -0.08 + r * 0.0394, high = low + 0.0394;
            // the glow at the horizon slowly breathes
            double breathe = 1 + 0.16 * Math.sin(System.currentTimeMillis() / 2600.0) * Math.exp(-r / 7.0);
            int alpha = (int) Math.min(255, (26 + 48 * Math.exp(-r / 9.0)) * strength * breathe);
            // primary color at the horizon, blending into the secondary one higher up
            int color = (alpha << 24) | mix(skyRgb(0), skyRgb(1), Math.max(0, Math.min(1, (r - 9) / 21.0)));
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI / 16, b = a + Math.PI / 16;
                fill(sky(eye, a, low, 75), sky(eye, a, Math.min(1.57, high), 75),
                        sky(eye, b, Math.min(1.57, high), 75), sky(eye, b, low, 75), color);
            }
        }
    }

    /** Slowly swirling black and white marble. */
    private static void marbleSky(Vec3 eye, double clock) {
        double t = clock % 100000 * 0.12, strength = Settings.opt("Sky Color", "Strength");
        int alpha = (int) Math.min(245, 205 * strength);
        double step = Math.PI * 2 / 96, rise = (1.57 + 0.08) / 32;
        for (int r = 0; r < 32; r++) {
            double low = -0.08 + r * rise, high = low + rise, e = low + rise / 2;
            for (int i = 0; i < 96; i++) {
                double a = i * step, b = a + step, m = a + step / 2;
                double x = Math.cos(m) * Math.cos(e), y = Math.sin(e), z = Math.sin(m) * Math.cos(e);
                double v = 0.5 + 0.5 * Math.sin(4 * x + 2.4 * Math.sin(3.5 * y + t) + 2 * Math.sin(4.5 * z - t * 0.7)
                        + 1.3 * Math.sin(7 * (x + z) + 3 * y + t * 0.5));
                int gray = (int) (25 + 215 * v * v);
                fill(sky(eye, a, low, 75), sky(eye, a, high, 75), sky(eye, b, high, 75), sky(eye, b, low, 75),
                        (alpha << 24) | (gray << 16) | (gray << 8) | gray);
            }
        }
    }

    /** 0 = horizon, 1 = zenith. Style 1: your colors, 2: sunset, 3: deep blue night. */
    private static int skyRgb(int end) {
        return switch ((int) Settings.opt("Sky Color", "Style")) {
            case 2 -> end == 0 ? 0xFFB347 : 0xFF4F6D;
            case 3 -> end == 0 ? 0x2FB8E6 : 0x2A2F9E;
            case 5 -> end == 0 ? 0xE8E6E4 : 0x1A1922;
            case 6 -> end == 0 ? 0xD77BFF : 0x2A0B52;
            case 7 -> end == 0 ? 0xFFA53C : 0x3A0A06;
            default -> Settings.rgb(end);
        };
    }

    private static int mix(int a, int b, double t) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            out |= (int) (x + (y - x) * t) << shift;
        }
        return out;
    }

    private static int ground(Minecraft mc, double x, double z) {
        return mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
    }

    private static void rain(Minecraft mc, Vec3 pos, double time) {
        if (Draw.show("Rain")) {
            double speed = 14 * Settings.opt("Rain", "Speed"), length = 0.7 * Settings.opt("Rain", "Length");
            int count = (int) (220 * Settings.opt("Rain", "Amount"));
            float base = Draw.alpha;
            for (int i = 0; i < count; i++) {
                double x = wrap(hash(i, 30) * 24, pos.x, 24), z = wrap(hash(i, 31) * 24, pos.z, 24);
                double y = wrap(hash(i, 32) * 14 - time % 10000 * speed, pos.y + 5, 14);
                if (y < ground(mc, x, z)) continue;
                Draw.alpha = base * Draw.soft(x - pos.x, 12) * Draw.soft(z - pos.z, 12) * Draw.soft(y - pos.y - 5, 7);
                // slightly slanted by the wind, with a brighter drop at the bottom
                Vec3 low = new Vec3(x, y, z);
                Draw.line(low, new Vec3(x - length * 0.12, y + length, z), 0x58DCE6FF, 1.2f);
                Draw.line(low, new Vec3(x - length * 0.03, y + length * 0.25, z), 0xA8FFFFFF, 1.6f);
            }
        }
        if (Draw.show("Rain Ripples")) {
            int count = (int) (70 * Settings.opt("Rain Ripples", "Amount"));
            double size = 0.45 * Settings.opt("Rain Ripples", "Size");
            for (int i = 0; i < count; i++) {
                double cycle = time % 10000 * 1.2 + hash(i, 33), t = cycle % 1;
                int n = (int) cycle;
                double x = wrap(hash(i * 131 + n, 34) * 18, pos.x, 18), z = wrap(hash(i * 131 + n, 35) * 18, pos.z, 18);
                double y = ground(mc, x, z) + 0.015;
                if (Math.abs(y - pos.y) > 6) continue;
                int color = Settings.wave(i, (int) (170 * (1 - t)));
                Vec3 last = new Vec3(x + t * size, y, z);
                for (int k = 1; k <= 16; k++) {
                    double a = k * Math.PI / 8;
                    Vec3 p = new Vec3(x + Math.cos(a) * t * size, y, z + Math.sin(a) * t * size);
                    Draw.line(last, p, color, 1.5f);
                    last = p;
                }
                if (t > 0.3) circle(x, y, z, (t - 0.3) * size * 0.8, Settings.wave(i + 2, (int) (120 * (1 - t))));
            }
        }
    }

    /** Where the camera roughly is; needed to place reflections correctly. */
    private static Vec3 camera(Minecraft mc, Vec3 eye, float partial) {
        if (mc.options.getCameraType().isFirstPerson()) return eye;
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 look = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        return eye.add(look.scale(mc.options.getCameraType().isMirrored() ? 4 : -4));
    }

    private static double noise(int x, int z) {
        double v = Math.sin(x * 127.1 + z * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    private static double puddle(double x, double z) {
        int xi = (int) Math.floor(x / 2.5), zi = (int) Math.floor(z / 2.5);
        double fx = x / 2.5 - xi, fz = z / 2.5 - zi;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = noise(xi, zi) + (noise(xi + 1, zi) - noise(xi, zi)) * fx;
        double b = noise(xi, zi + 1) + (noise(xi + 1, zi + 1) - noise(xi, zi + 1)) * fx;
        return a + (b - a) * fz;
    }

    /** Rounded puddles with mirror images of blocks, creatures and yourself, plus rain rings. */
    private static void wetFloor(Minecraft mc, float partial, Vec3 pos, double clock, boolean visible) {
        int level = mc.player.onGround() ? (int) Math.round(pos.y) : ground(mc, pos.x, pos.z);
        double y = level + 0.008;
        Vec3 cam = camera(mc, pos.add(0, 1.6, 0), partial);
        if (cam.y <= y + 0.1) return;
        double mirror = Settings.opt("Wet Floor", "Reflection"), amount = Settings.opt("Wet Floor", "Puddles");
        double threshold = 0.74 - 0.3 * amount;
        int water = Settings.on("Sky Color") ? mix(0x0B1220, skyRgb(0), 0.3) : mix(0x0B1220, Settings.rgb(1), 0.1);

        // smooth outlines: every grid cell is cut where the puddle field crosses the edge value
        double cell = 0.4;
        double startX = Math.floor(pos.x) - 10, startZ = Math.floor(pos.z) - 10;
        for (int i = 0; i < 50; i++) {
            for (int k = 0; k < 50; k++) {
                double x = startX + i * cell, z = startZ + k * cell, cx = x + cell / 2, cz = z + cell / 2;
                double fade = 1 - smooth(7, 10, Math.hypot(cx - pos.x, cz - pos.z));
                if (fade < 0.05 || ground(mc, cx, cz) != level) continue;
                double[] px = {x, x + cell, x + cell, x}, pz = {z, z, z + cell, z + cell}, v = new double[4];
                for (int n = 0; n < 4; n++) v[n] = puddle(px[n], pz[n]);
                for (int layer = 0; layer < 3; layer++) {
                    int alpha = (int) (48 * fade * Math.min(1.4, mirror));
                    cut(px, pz, v, threshold + layer * 0.035, y + layer * 0.0004, (alpha << 24) | water);
                }
            }
        }
        double core = threshold + 0.04;
        mirrorBlocks(mc, pos, cam, level, core, mirror);
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity other) || entity == mc.player || other.isInvisible()
                    || Math.abs(other.getY() - level) > 3 || other.distanceToSqr(mc.player) > 100) continue;
            Vec3 at = other.getPosition(partial);
            box(at, cam, level + 0.014, (((int) Math.min(200, 85 * mirror)) << 24) | 0x1A1A24,
                    0, 0, other.getBbWidth() * 0.4, other.getBbHeight() / 2, other.getBbWidth() * 0.3, other.getBbHeight() / 2, 0, 0);
        }
        if (visible) reflection(mc, partial, pos, cam, level + 0.016, mirror);

        double time = clock % 10000;
        // glints that light up on the water
        for (int i = 0; i < 60; i++) {
            double shine = Math.pow(Math.max(0, Math.sin(time * 1.7 + i * 2.3)), 8);
            double x = wrap(noise(i, 21) * 16, pos.x, 16), z = wrap(noise(i, 22) * 16, pos.z, 16);
            if (shine < 0.05 || puddle(x, z) < core || ground(mc, x, z) != level) continue;
            int tone = ((int) (210 * shine) << 24) | 0xFFFFFF;
            Draw.line(new Vec3(x - 0.07 * shine, level + 0.022, z), new Vec3(x + 0.07 * shine, level + 0.022, z), tone, 1.2f);
            Draw.line(new Vec3(x, level + 0.022, z - 0.07 * shine), new Vec3(x, level + 0.022, z + 0.07 * shine), tone, 1.2f);
        }
        for (int i = 0; i < 90; i++) {
            double cycle = time * 1.1 + noise(i, 7), t = cycle - Math.floor(cycle);
            int n = (int) cycle;
            double x = wrap(noise(i * 31 + n, 3) * 16, pos.x, 16), z = wrap(noise(i * 31 + n, 9) * 16, pos.z, 16);
            if (puddle(x, z) < core || ground(mc, x, z) != level) continue;
            circle(x, level + 0.02, z, 0.04 + t * 0.34, (((int) (150 * (1 - t) * (1 - t))) << 24) | 0xE8F0FF);
            if (t > 0.25) circle(x, level + 0.02, z, (t - 0.25) * 0.3, (((int) (90 * (1 - t))) << 24) | 0xE8F0FF);
        }
    }

    static void circle(double x, double y, double z, double radius, int color) {
        Vec3 last = new Vec3(x + radius, y, z);
        for (int k = 1; k <= 24; k++) {
            double a = k * Math.PI / 12;
            Vec3 p = new Vec3(x + Math.cos(a) * radius, y, z + Math.sin(a) * radius);
            Draw.line(last, p, color, 1.2f);
            last = p;
        }
    }

    /** Draws the part of a square in which the corner values are above the edge value. */
    private static void cut(double[] x, double[] z, double[] v, double edge, double y, int color) {
        List<Vec3> shape = new ArrayList<>(6);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            if (v[i] >= edge) shape.add(new Vec3(x[i], y, z[i]));
            if (v[i] >= edge != v[j] >= edge) {
                double t = (edge - v[i]) / (v[j] - v[i]);
                shape.add(new Vec3(x[i] + (x[j] - x[i]) * t, y, z[i] + (z[j] - z[i]) * t));
            }
        }
        for (int i = 1; i + 1 < shape.size(); i += 2) {
            Vec3 last = shape.get(Math.min(i + 2, shape.size() - 1));
            fill(shape.get(0), shape.get(i), shape.get(i + 1), last, color);
        }
    }

    /** Mirrors the block sides facing the camera into the puddles, in their map color. */
    private static void mirrorBlocks(Minecraft mc, Vec3 pos, Vec3 cam, int level, double core, double mirror) {
        int drawn = 0;
        int px = (int) Math.floor(pos.x), pz = (int) Math.floor(pos.z);
        for (int dx = -9; dx <= 9 && drawn < 220; dx++) {
            for (int dz = -9; dz <= 9 && drawn < 220; dz++) {
                for (int dy = 0; dy < 7; dy++) {
                    BlockPos at = new BlockPos(px + dx, level + dy, pz + dz);
                    var state = mc.level.getBlockState(at);
                    if (state.isAir() || state.getCollisionShape(mc.level, at).isEmpty()) continue;
                    int rgb = mix(state.getMapColor(mc.level, at).col, 0x05080F, 0.3);
                    int alpha = (int) (Math.min(220, 130 * mirror) * (1 - dy / 9.0));
                    int sx = cam.x < at.getX() ? -1 : cam.x > at.getX() + 1 ? 1 : 0;
                    int sz = cam.z < at.getZ() ? -1 : cam.z > at.getZ() + 1 ? 1 : 0;
                    if (sx != 0 && mc.level.getBlockState(at.offset(sx, 0, 0)).isAir()) {
                        double x = at.getX() + (sx > 0 ? 1 : 0);
                        face(cam, level, core, new Vec3(x, at.getY(), at.getZ()), new Vec3(0, 0, 1), (alpha << 24) | rgb);
                        drawn++;
                    }
                    if (sz != 0 && mc.level.getBlockState(at.offset(0, 0, sz)).isAir()) {
                        double z = at.getZ() + (sz > 0 ? 1 : 0);
                        face(cam, level, core, new Vec3(at.getX(), at.getY(), z), new Vec3(1, 0, 0),
                                (alpha << 24) | mix(rgb, 0, 0.18));
                        drawn++;
                    }
                }
            }
        }
    }

    private static void face(Vec3 cam, int level, double core, Vec3 corner, Vec3 along, int color) {
        double floor = level + 0.012;
        int n = 3;
        Vec3[][] p = new Vec3[n + 1][n + 1];
        for (int i = 0; i <= n; i++) {
            for (int k = 0; k <= n; k++) {
                Vec3 real = corner.add(along.scale(i / (double) n)).add(0, k / (double) n, 0);
                Vec3 below = new Vec3(real.x, floor - (real.y - level), real.z);
                double t = (cam.y - floor) / (cam.y - below.y);
                p[i][k] = cam.add(below.subtract(cam).scale(t));
            }
        }
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < n; k++) {
                Vec3 middle = p[i][k].add(p[i + 1][k + 1]).scale(0.5);
                // mirror images only exist where there is water
                if (puddle(middle.x, middle.z) < core) continue;
                fill(p[i][k], p[i + 1][k], p[i + 1][k + 1], p[i][k + 1], color);
            }
        }
    }

    /** Your figure mirrored below the floor, drawn where the view ray crosses the floor. */
    private static void reflection(Minecraft mc, float partial, Vec3 pos, Vec3 cam, double y, double mirror) {
        double yaw = Math.toRadians(mc.player.getPreciseBodyRotation(partial));
        double sneak = mc.player.isCrouching() ? 0.25 : 0;
        double walk = mc.player.walkAnimation.position(partial), speed = Math.min(1, mc.player.walkAnimation.speed(partial));
        double swing = Math.cos(walk * 0.6662) * 1.2 * speed;
        int color = Settings.wave(1, (int) Math.min(200, 70 * mirror));
        box(pos, cam, y, color, yaw, 0, 0.235, 0.235, 0.235, 1.645 - sneak, 0, 0);
        box(pos, cam, y, color, yaw, 0, 0.235, 0.355, 0.118, 1.055 - sneak, 0, 0);
        for (int s = -1; s <= 1; s += 2) {
            box(pos, cam, y, color, yaw, s * 0.353, 0.118, 0.355, 0.118, 1.055 - sneak, s * swing * 0.8, 1.3 - sneak);
            box(pos, cam, y, color, yaw, s * 0.118, 0.118, 0.352, 0.118, 0.352, -s * swing, 0.704);
        }
    }

    private static void box(Vec3 pos, Vec3 cam, double floor, int color, double yaw, double offset, double hx, double hy,
                            double hz, double cy, double swing, double pivot) {
        Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)), front = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3[] c = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double x = offset + ((i & 1) == 0 ? -hx : hx);
            double height = cy + ((i & 2) == 0 ? -hy : hy);
            double z = (i & 4) == 0 ? -hz : hz;
            double dy = height - pivot;
            double ry = swing == 0 ? height : pivot + dy * Math.cos(swing) - z * Math.sin(swing);
            double rz = swing == 0 ? z : dy * Math.sin(swing) + z * Math.cos(swing);
            Vec3 below = pos.add(side.scale(x)).add(front.scale(rz));
            below = new Vec3(below.x, floor - Math.max(0, pos.y + ry - floor), below.z);
            double t = (cam.y - floor) / Math.max(0.01, cam.y - below.y);
            c[i] = cam.add(below.subtract(cam).scale(t));
        }
        // the two broad sides are enough, more faces would only stack up opacity
        fill(c[4], c[5], c[7], c[6], color);
        fill(c[0], c[4], c[6], c[2], color);
    }

    private static void glowParticles(Vec3 pos, double time, Vec3 right, Vec3 up) {
        int count = (int) (70 * Settings.opt("Glow Particles", "Amount"));
        float base = Draw.alpha;
        for (int i = 0; i < count; i++) {
            Vec3 p = new Vec3(wrap(hash(i, 40) * 22 + Math.sin(time * 0.3 + i) * 0.8, pos.x, 22),
                    wrap(hash(i, 41) * 8 + time % 10000 * (0.15 + hash(i, 42) * 0.2), pos.y + 3, 8),
                    wrap(hash(i, 43) * 22 + Math.cos(time * 0.25 + i) * 0.8, pos.z, 22));
            Draw.alpha = base * Draw.soft(p.x - pos.x, 11) * Draw.soft(p.z - pos.z, 11);
            double twinkle = 0.7 + 0.3 * Math.sin(time * 3 + i * 2.1);
            double fade = Math.max(0, Math.min(1, (pos.y + 7 - p.y) / 2)) * Math.max(0, Math.min(1, (p.y - pos.y + 1) / 1.5));
            double size = 0.035 + 0.04 * hash(i, 44);
            Souls.glowDot(p, right, up, size * twinkle, Settings.wave(i, (int) (225 * fade)));
            Souls.disc(p, right, up, size * 0.35, ((int) (220 * fade * twinkle) << 24) | 0xFFFFFF);
        }
    }

    private static void skyFx(Vec3 eye, double time, long now, Vec3 right, Vec3 up) {
        if (Draw.show("Sky Color")) {
            switch ((int) Settings.opt("Sky Color", "Style")) {
                case 4 -> marbleSky(eye, time);
                case 5 -> SkyArt.cellSky(eye, time);
                case 6 -> SkyArt.clouds(eye, time, 0x2A0B52, 0x8A2BE2, 0xD77BFF);
                case 7 -> SkyArt.clouds(eye, time, 0x3A0A06, 0xD8420A, 0xFFA53C);
                default -> skyColor(eye);
            }
        }
        if (Draw.show("Aurora")) aurora(eye, time, right, up);
        if (Draw.show("Starfield")) {
            for (int i = 0; i < (int) (220 * Settings.opt("Starfield", "Amount")); i++) {
                Vec3 p = sky(eye, hash(i, 8) * Math.PI * 2, Math.asin(0.12 + hash(i, 9) * 0.86), 60);
                double twinkle = 0.55 + 0.45 * Math.sin(time * (1 + hash(i, 10) * 2) + i);
                double size = 0.08 + hash(i, 11) * 0.1;
                int[] tones = {0xFFFFFF, 0xFFFFFF, 0xBFD8FF, 0xFFE4B8};
                int tone = tones[(int) (hash(i, 18) * 4)];
                dot(p, right, up, size, ((int) (230 * twinkle) << 24) | tone);
                // the brightest ones get a cross shaped glint
                if (i % 17 == 0) {
                    double glint = size * 5 * twinkle;
                    Draw.line(p.subtract(right.scale(glint)), p.add(right.scale(glint)), ((int) (130 * twinkle) << 24) | tone, 1.0f);
                    Draw.line(p.subtract(up.scale(glint)), p.add(up.scale(glint)), ((int) (130 * twinkle) << 24) | tone, 1.0f);
                }
            }
        }
        if (Draw.show("Shooting Stars")) {
            for (int i = 0; i < 3; i++) {
                double cycle = time / (3.5 + i) + i * 0.37;
                int n = (int) (cycle % 10000);
                double t = (cycle % 1) * 3.5;
                if (t > 1) continue;
                double a = hash(n, 12 + i) * Math.PI * 2 + t * 0.45, e = 0.85 - hash(n, 15 + i) * 0.3 - t * 0.25;
                Vec3 last = sky(eye, a, e, 50);
                Souls.glowDot(last, right, up, 0.3, ((int) (255 * Math.sin(Math.PI * t)) << 24) | 0xFFFFFF);
                for (int k = 1; k <= 14; k++) {
                    Vec3 p = sky(eye, a - k * 0.018, e + k * 0.01, 50);
                    int alpha = (int) (255 * Math.sin(Math.PI * t) * (1 - k / 15.0));
                    Draw.line(last, p, (alpha << 24) | 0xFFFFFF, 3.5f - k * 0.2f);
                    Draw.line(last, p, Settings.wave(i, alpha / 3), 9.0f - k * 0.5f);
                    last = p;
                }
            }
        }
        if (Draw.show("Sky Lanterns")) {
            for (int i = 0; i < 24; i++) {
                double rise = (time * 0.01 + hash(i, 16)) % 1;
                Vec3 p = sky(eye, hash(i, 17) * Math.PI * 2 + time * 0.005, 0.12 + rise * 0.8, 40);
                int alpha = (int) (230 * Math.min(1, Math.sin(Math.PI * rise) * 3));
                if (alpha <= 8) continue;
                dot(p, right, up, 0.9, ((alpha / 8) << 24) | 0xFF9A3C);
                Vec3 w = right.scale(0.28), h = up.scale(0.38);
                fill(p.subtract(w.scale(0.7)).subtract(h), p.add(w.scale(0.7)).subtract(h), p.add(w).add(h), p.subtract(w).add(h), (alpha << 24) | 0xFFB55A);
                double flicker = 0.8 + 0.2 * Math.sin(time * 9 + i * 3) * Math.sin(time * 5.3 + i);
                dot(p.subtract(h.scale(0.5)), right, up, 0.16 * flicker, (alpha << 24) | 0xFFF0B8);
                Draw.line(p.add(h).subtract(w), p.add(h).add(w), (alpha << 24) | 0xC0521E, 2.0f);
                Draw.line(p.subtract(h).subtract(w.scale(0.7)), p.subtract(h).add(w.scale(0.7)), (alpha << 24) | 0xC0521E, 2.0f);
            }
        }
        if (Draw.show("Sky Ring")) {
            for (int i = 0; i < 90; i++) {
                double a = i * Math.PI / 45, b = (i + 1) * Math.PI / 45;
                for (int k = 0; k < 2; k++) {
                    Vec3 p = eye.add(Math.cos(a) * (18 + k * 2), 14 + k, Math.sin(a) * (18 + k * 2));
                    Vec3 q = eye.add(Math.cos(b) * (18 + k * 2), 14 + k, Math.sin(b) * (18 + k * 2));
                    int alpha = (int) (110 + 110 * Math.sin(a * 2 + time * (k == 0 ? 1.5 : -1)));
                    CarveVisuals.glow(p, q, a + k * 2, Math.max(0, alpha));
                }
            }
            for (int i = 0; i < 6; i++) {
                double a = time * 0.35 + i * Math.PI / 3;
                Souls.glowDot(eye.add(Math.cos(a) * 19, 14.5, Math.sin(a) * 19), right, up, 0.22, 0xF0FFFFFF);
            }
        }
    }
}
