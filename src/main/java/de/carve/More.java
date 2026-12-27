package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The 20 visuals added in 1.9.0. */
final class More {
    private record Shard(Vec3 pos, Vec3 velocity, long start) {}
    private record Spot(Vec3 pos, long start) {}

    private static final List<Shard> shards = new ArrayList<>();
    private static final List<Spot> risen = new ArrayList<>(), fireworks = new ArrayList<>();
    private static LivingEntity watched;
    private static long hitAt;
    private static Vec3 pet;
    private static long lastFrame;

    static void clear() {
        shards.clear();
        risen.clear();
        fireworks.clear();
        watched = null;
        pet = null;
    }

    static void hit(LivingEntity e) {
        watched = e;
        hitAt = System.currentTimeMillis();
        if (!Settings.on("Hit Shards")) return;
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
        for (int i = 0; i < 14; i++) {
            Vec3 v = new Vec3(Math.random() - 0.5, Math.random() - 0.3, Math.random() - 0.5).scale(4);
            shards.add(new Shard(c, v, hitAt));
        }
    }

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (watched == null) return;
        if (!watched.isAlive()) {
            if (Settings.on("Soul Rise")) risen.add(new Spot(watched.position(), now));
            if (Settings.on("Kill Fireworks")) fireworks.add(new Spot(watched.position().add(0, 3.2, 0), now));
            watched = null;
        } else if (now - hitAt > 5000) watched = null;
    }

    private static double hash(int i, int salt) {
        double v = Math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    private static double wrap(double value, double center, double size) {
        double r = (value - center + size / 2) % size;
        return center + (r < 0 ? r + size : r) - size / 2;
    }

    private static Vec3 around(Vec3 c, double radius, double a) {
        return c.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
    }

    private static Vec3 sky(Vec3 eye, double azimuth, double elevation, double radius) {
        return eye.add(Math.cos(azimuth) * Math.cos(elevation) * radius, Math.sin(elevation) * radius,
                Math.sin(azimuth) * Math.cos(elevation) * radius);
    }

    private static int argb(double alpha, int rgb) {
        return ((int) Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private static void line(Vec3 a, Vec3 b, int color, double width) { Draw.line(a, b, color, (float) width); }

    static void render(Minecraft mc, float partial, long now, LivingEntity target) {
        double time = now / 1000.0;
        Vec3 pos = mc.player.getPosition(partial), eye = pos.add(0, 1.6, 0);
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        boolean visible = !mc.options.getCameraType().isFirstPerson() && !mc.player.isInvisible();
        double head = mc.player.isCrouching() ? 1.5 : 1.85;
        double body = Math.toRadians(mc.player.getPreciseBodyRotation(partial));

        if (visible) player(mc, pos, head, body, yaw, time, now, right, up);
        if (target != null) target(target, partial, time, right, up);
        kills(now, time, right, up);
        world(pos, time, right, up);
        sky(eye, time, right, up);
    }

    private static void player(Minecraft mc, Vec3 pos, double head, double body, double view, double time, long now,
                               Vec3 right, Vec3 up) {
        if (Draw.show("Flame Aura")) {
            for (int i = 0; i < 70; i++) {
                double life = (time * (0.7 + hash(i, 1) * 0.6) + hash(i, 2)) % 1;
                double a = hash(i, 3) * Math.PI * 2 + Math.sin(time * 2 + i) * 0.3;
                Vec3 p = around(pos, (0.55 - life * 0.25), a).add(0, life * 1.5, 0);
                double s = 0.09 * (1 - life);
                int color = Settings.wave(life * 4, (int) (210 * Math.sin(Math.PI * life)));
                Souls.disc(p, right, up, s * 1.8, argb((color >>> 24) / 4.0, color));
                Souls.diamond(p.add(0, s, 0), right, up.scale(2), s, color);
            }
        }
        if (Draw.show("Lightning Aura")) {
            long frame = now / 70;
            for (int k = 0; k < 4; k++) {
                int seed = (int) ((frame + k * 37) % 10000);
                double a = hash(seed, 4) * Math.PI * 2, y = 0.2 + hash(seed, 5) * 1.3;
                Vec3 last = around(pos, 0.5, a).add(0, y, 0);
                for (int i = 1; i <= 6; i++) {
                    Vec3 p = around(pos, 0.45 + hash(seed + i, 6) * 0.25, a + i * 0.22)
                            .add(0, y + (hash(seed + i, 7) - 0.5) * 0.45, 0);
                    line(last, p, Settings.wave(k, 80), 7);
                    line(last, p, 0xF0FFFFFF, 1.6);
                    last = p;
                }
            }
        }
        if (Draw.show("Rune Circle")) {
            Vec3 c = pos.add(0, 0.025, 0);
            for (int k = 0; k < 2; k++) {
                double r = k == 0 ? 1.25 : 0.95;
                for (int i = 0; i < 48; i++) {
                    CarveVisuals.glow(around(c, r, i * Math.PI / 24), around(c, r, (i + 1) * Math.PI / 24), k * 2, 220);
                }
            }
            double turn = time * 0.5;
            for (int t = 0; t < 2; t++) {
                for (int i = 0; i < 3; i++) {
                    double a = turn + t * Math.PI / 3 + i * Math.PI * 2 / 3;
                    line(around(c, 0.95, a), around(c, 0.95, a + Math.PI * 2 / 3), Settings.wave(t * 2, 170), 1.6);
                }
            }
            for (int i = 0; i < 12; i++) {
                double a = -time * 0.7 + i * Math.PI / 6;
                Vec3 m = around(c, 1.1, a), out = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-Math.sin(a), 0, Math.cos(a));
                int color = Settings.wave(i * 0.5, 230);
                line(m.subtract(out.scale(0.09)), m.add(out.scale(0.09)), color, 1.6);
                line(m.add(out.scale(i % 2 * 0.09)), m.add(side.scale(0.07)), color, 1.6);
                line(m.subtract(out.scale(i % 3 * 0.04)), m.subtract(side.scale(0.06)), color, 1.6);
            }
        }
        if (Draw.show("Floating Swords")) {
            Vec3 back = new Vec3(Math.sin(body), 0, -Math.cos(body)), side = new Vec3(Math.cos(body), 0, Math.sin(body));
            for (int i = 0; i < 6; i++) {
                double slot = (i - 2.5) / 2.5;
                Vec3 grip = pos.add(back.scale(0.55)).add(side.scale(slot * 0.95))
                        .add(0, head - 0.35 - slot * slot * 0.55 + Math.sin(time * 2 + i) * 0.06, 0);
                // blades fan out like a half circle behind the back
                Vec3 dir = side.scale(Math.sin(slot * 1.1)).add(0, Math.cos(slot * 1.1), 0);
                Vec3 across = side.scale(Math.cos(slot * 1.1)).add(0, -Math.sin(slot * 1.1), 0);
                Vec3 guard = grip.add(dir.scale(0.14)), tip = grip.add(dir.scale(0.85));
                int color = Settings.wave(i * 0.7, 190);
                CarveVisuals.quad(guard.add(across.scale(0.045)), grip.add(dir.scale(0.7)).add(across.scale(0.035)), tip,
                        guard.subtract(across.scale(0.045)), color);
                line(guard, tip, 0xF0FFFFFF, 1.4);
                line(guard.subtract(across.scale(0.11)), guard.add(across.scale(0.11)), Settings.wave(i * 0.7, 255), 3);
                line(grip, guard, Settings.wave(i * 0.7, 255), 2.2);
            }
        }
        if (Draw.show("Cat Ears")) {
            Vec3 side = new Vec3(Math.cos(view), 0, Math.sin(view)), front = new Vec3(-Math.sin(view), 0, Math.cos(view));
            double twitch = Math.pow(Math.max(0, Math.sin(time * 1.3)), 30) * 0.05;
            for (int d = -1; d <= 1; d += 2) {
                Vec3 in = pos.add(side.scale(d * 0.07)).add(0, head + 0.01, 0);
                Vec3 out = pos.add(side.scale(d * 0.27)).add(0, head - 0.01, 0);
                Vec3 tip = pos.add(side.scale(d * (0.25 + (d > 0 ? twitch : 0)))).add(0, head + 0.24, 0);
                CarveVisuals.quad(in, tip, out, in, Settings.wave(d, 220));
                Vec3 lift = front.scale(0.012), mid = in.add(out).add(tip).scale(1 / 3.0);
                CarveVisuals.quad(mid.add(in.subtract(mid).scale(0.55)).add(lift), mid.add(tip.subtract(mid).scale(0.6)).add(lift),
                        mid.add(out.subtract(mid).scale(0.55)).add(lift), mid.add(in.subtract(mid).scale(0.55)).add(lift), 0xE0FFC4D8);
                line(in, tip, 0xC0FFFFFF, 1.2);
                line(tip, out, 0xC0FFFFFF, 1.2);
            }
        }
        if (Draw.show("Ghost Pet")) {
            Vec3 goal = around(pos, 1.15, body + Math.PI + 0.6).add(0, head - 0.15 + Math.sin(time * 2.2) * 0.12, 0);
            double dt = Math.min(0.1, (now - lastFrame) / 1000.0);
            // follows with a little delay; jumps to you after teleports
            pet = pet == null || pet.distanceTo(goal) > 8 ? goal : pet.add(goal.subtract(pet).scale(1 - Math.exp(-4 * dt)));
            lastFrame = now;
            Vec3 c = pet;
            Vec3 lag = c.subtract(goal);
            for (int i = 6; i >= 1; i--) {
                Vec3 p = c.add(lag.scale(i * 0.12)).add(right.scale(Math.sin(time * 5 - i * 0.8) * 0.02 * i)).add(0, -i * 0.05, 0);
                Souls.disc(p, right, up, 0.16 * (1 - i / 8.0), argb(150 - i * 18, 0xE8F4FF));
            }
            Souls.glowDot(c, right, up, 0.19, 0xE6F4F8FF);
            double blink = (time % 4) < 0.12 ? 0.2 : 1;
            Vec3 toEye = right.cross(up).normalize();
            if (toEye.distanceTo(mc.player.getEyePosition(1).subtract(c).normalize()) > 1.41) toEye = toEye.scale(-1);
            for (int d = -1; d <= 1; d += 2) {
                Vec3 eyeAt = c.add(toEye.scale(0.17)).add(right.scale(d * 0.055)).add(up.scale(0.02));
                Souls.disc(eyeAt, right, up.scale(1.5 * blink), 0.027, 0xFF15151C);
                Souls.disc(eyeAt.add(right.scale(d * 0.06)).add(up.scale(-0.055)), right, up, 0.022, 0x90FF8FB0);
            }
        }
    }

    private static void target(LivingEntity e, float partial, double time, Vec3 right, Vec3 up) {
        Vec3 base = e.getPosition(partial);
        double height = e.getBbHeight(), radius = e.getBbWidth() * 0.5 + 0.22;
        if (Draw.aim("Target Chains")) {
            for (int k = 0; k < 2; k++) {
                double tilt = (k == 0 ? 1 : -1) * height * 0.22, spin = time * (k == 0 ? 1.4 : -1.4);
                Vec3 centre = base.add(0, height * 0.5, 0);
                for (int i = 0; i < 26; i++) {
                    double a = spin + i * Math.PI / 13;
                    Vec3 along = new Vec3(-Math.sin(a) * radius, Math.cos(a - spin) * tilt, Math.cos(a) * radius).normalize();
                    Vec3 c = around(centre, radius, a).add(0, Math.sin(a - spin) * tilt, 0);
                    Vec3 wide = i % 2 == 0 ? new Vec3(0, 1, 0) : new Vec3(Math.cos(a), 0, Math.sin(a));
                    Vec3 last = c.add(along.scale(0.085));
                    for (int s = 1; s <= 8; s++) {
                        double b = s * Math.PI / 4;
                        Vec3 p = c.add(along.scale(Math.cos(b) * 0.085)).add(wide.scale(Math.sin(b) * 0.045));
                        line(last, p, Settings.wave(k * 2 + i * 0.1, 240), 2.0);
                        last = p;
                    }
                }
            }
        }
        if (Draw.aim("Target Arrow")) {
            Vec3 tip = base.add(0, height + 0.35 + Math.abs(Math.sin(time * 4)) * 0.18, 0);
            Vec3 x = right.scale(Math.cos(time * 3) * 0.2), z = new Vec3(-right.z, 0, right.x).scale(Math.sin(time * 3) * 0.2);
            Vec3 top = tip.add(0, 0.34, 0);
            Vec3[] c = {top.add(x), top.add(z), top.subtract(x), top.subtract(z)};
            for (int i = 0; i < 4; i++) {
                CarveVisuals.quad(tip, c[i], c[(i + 1) % 4], tip, Settings.wave(i, i % 2 == 0 ? 200 : 140));
                line(tip, c[i], 0xF0FFFFFF, 1.4);
                line(c[i], c[(i + 1) % 4], Settings.wave(i, 255), 2.0);
            }
            Souls.disc(tip.add(0, 0.2, 0), right, up, 0.32, Settings.wave(0, 30));
        }
    }

    private static void kills(long now, double time, Vec3 right, Vec3 up) {
        Draw.reset();
        shards.removeIf(s -> now - s.start() > 600);
        for (Shard s : shards) {
            double age = (now - s.start()) / 1000.0, t = age / 0.6;
            Vec3 p = s.pos().add(s.velocity().scale((1 - Math.exp(-5 * age)) / 5)).add(0, -1.2 * age * age, 0);
            Vec3 dir = s.velocity().normalize().scale(0.14 * (1 - t));
            Vec3 across = dir.cross(new Vec3(0, 1, 0)).normalize().scale(0.035 * (1 - t));
            int color = Settings.wave(age * 8, (int) (230 * (1 - t)));
            CarveVisuals.quad(p.add(dir), p.add(across), p.subtract(dir.scale(0.4)), p.subtract(across), color);
            line(p, p.add(dir), argb(255 * (1 - t), 0xFFFFFF), 1.2);
        }
        risen.removeIf(s -> now - s.start() > 2200);
        for (Spot s : risen) {
            double t = (now - s.start()) / 2200.0;
            Vec3 base = s.pos();
            for (int k = 0; k < 3; k++) {
                double phase = k * Math.PI * 2 / 3;
                Souls.trail(at -> {
                    double u = Math.max(0, at);
                    return around(base.add(0, 0.3 + u * 2.2, 0), 0.55 * (1 - u / 3), phase + u * 5);
                }, t * 2.2, 0.035, 18, 0.13 * (1 - t * 0.5), 0xF4F7FF, Math.min(1, (1 - t) * 2), right, up);
            }
        }
        fireworks.removeIf(s -> now - s.start() > 1400);
        for (Spot s : fireworks) {
            double age = (now - s.start()) / 1000.0, t = age / 1.4;
            for (int i = 0; i < 70; i++) {
                double y = hash(i, 8) * 2 - 1, a = hash(i, 9) * Math.PI * 2, flat = Math.sqrt(1 - y * y);
                Vec3 dir = new Vec3(Math.cos(a) * flat, y, Math.sin(a) * flat).scale(2.2 + hash(i, 10) * 0.6);
                Vec3 p = s.pos().add(dir.scale(1 - Math.exp(-3 * age))).add(0, -0.9 * age * age, 0);
                Vec3 q = s.pos().add(dir.scale(1 - Math.exp(-3 * Math.max(0, age - 0.09)))).add(0, -0.9 * age * age, 0);
                int color = Settings.wave(i % 3 * 2, (int) (255 * (1 - t * t)));
                line(q, p, color, 2.4);
                Souls.disc(p, right, up, 0.05 * (1 - t), argb(255 * (1 - t), 0xFFFFFF));
            }
        }
    }

    private static void world(Vec3 pos, double time, Vec3 right, Vec3 up) {
        if (Draw.show("Wind Streaks")) {
            for (int i = 0; i < 26; i++) {
                double x = wrap(hash(i, 11) * 30 + time % 10000 * (2.5 + hash(i, 12)), pos.x, 30);
                double z = wrap(hash(i, 13) * 24, pos.z, 24), y = pos.y + 0.6 + hash(i, 14) * 4;
                double fade = Math.max(0, 1 - Math.abs(x - pos.x) / 15) * Math.max(0, Math.sin(time * 0.9 + i * 2));
                Vec3 last = null;
                for (int k = 0; k <= 14; k++) {
                    double px = x - k * 0.13;
                    Vec3 p = new Vec3(px, y + Math.sin(px * 1.3 + i) * 0.14, z + Math.cos(px * 0.9 + i) * 0.2);
                    if (last != null) line(last, p, argb(170 * fade * (1 - k / 15.0), 0xFFFFFF), 1.6);
                    last = p;
                }
            }
        }
        if (Draw.show("Dandelion Seeds")) {
            float base = Draw.alpha;
            for (int i = 0; i < 40; i++) {
                Vec3 p = new Vec3(wrap(hash(i, 15) * 20 + time % 10000 * 0.35 + Math.sin(time * 0.7 + i) * 0.5, pos.x, 20),
                        wrap(hash(i, 16) * 6 + Math.sin(time * 0.5 + i * 2) * 0.4, pos.y + 2, 6),
                        wrap(hash(i, 17) * 20 + Math.cos(time * 0.6 + i) * 0.5, pos.z, 20));
                Draw.alpha = base * Draw.soft(p.x - pos.x, 10) * Draw.soft(p.z - pos.z, 10) * Draw.soft(p.y - pos.y - 2, 3);
                Vec3 top = p.add(0, 0.11, 0);
                line(p, top, 0x90E8E0C8, 1);
                for (int k = 0; k < 7; k++) {
                    double a = k * Math.PI / 6 + Math.sin(time + i) * 0.2;
                    Vec3 end = top.add(right.scale(Math.cos(a) * 0.08)).add(up.scale(Math.sin(a) * 0.08));
                    line(top, end, 0xC0FFFFFF, 1);
                }
                Souls.disc(p, right, up, 0.016, 0xF0C9B37E);
            }
        }
        if (Draw.show("Ground Mist")) {
            for (int i = 0; i < 46; i++) {
                double x = wrap(hash(i, 18) * 22 + time % 10000 * 0.18, pos.x, 22), z = wrap(hash(i, 19) * 22, pos.z, 22);
                double r = 0.9 + hash(i, 20) * 1.1;
                double fade = Math.max(0, 1 - Math.hypot(x - pos.x, z - pos.z) / 11);
                Vec3 c = new Vec3(x, Math.floor(pos.y + 0.01) + 0.06 + hash(i, 21) * 0.3, z);
                for (int layer = 1; layer <= 3; layer++) {
                    Souls.disc(c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * layer / 3, argb(13 * fade, 0xDCE4F0));
                }
            }
        }
    }

    private static void sky(Vec3 eye, double time, Vec3 right, Vec3 up) {
        if (Draw.show("Nebula")) {
            for (int i = 0; i < 150; i++) {
                double arm = hash(i, 22);
                double a = 0.8 + arm * 2.6 + (hash(i, 23) - 0.5) * 0.5;
                double e = 0.45 + Math.sin(arm * 5) * 0.2 + (hash(i, 24) - 0.5) * 0.3;
                Vec3 p = sky(eye, a, e, 68);
                Vec3 x = new Vec3(-Math.sin(a), 0, Math.cos(a)), y = sky(eye, a, e + 1.5708, 1).subtract(eye);
                double size = 3 + hash(i, 25) * 5, pulse = 0.85 + 0.15 * Math.sin(time * 0.5 + i);
                // many very faint layers, so the circles melt into one cloud
                int color = Settings.wave(arm * 5, 4);
                for (int layer = 1; layer <= 4; layer++) Souls.disc(p, x, y, size * pulse * (0.25 + layer * 0.22), color);
                if (i % 3 == 0) Souls.diamond(sky(eye, a + 0.03, e + 0.02, 66), x, y, 0.16, argb(200 * pulse, 0xFFFFFF));
            }
        }
        if (Draw.show("Planets")) {
            planet(eye, 3.9, 0.55, 3.6, 0xD98E5A, 0xF2C38A, true, time);
            planet(eye, 5.4, 0.85, 1.8, 0x5A8FD9, 0x9CC8FF, false, time);
            planet(eye, 2.6, 0.3, 1.1, 0x9A9AA8, 0xD0D0DA, false, time);
        }
        if (Draw.show("Comet")) {
            Souls.Path path = t -> sky(eye, t * 0.045, 0.75 + Math.sin(t * 0.11) * 0.18, 55);
            for (int i = 40; i >= 1; i--) {
                double k = i / 41.0;
                Vec3 p = path.at(time - i * 0.28);
                Souls.disc(p, right, up, 0.5 + k * 1.6, Settings.wave(k * 3, (int) (50 * (1 - k))));
                Souls.disc(p, right, up, 0.55 * (1 - k), argb(190 * (1 - k), 0xEAF6FF));
            }
            Souls.glowDot(path.at(time), right, up, 0.85, 0xFFFFFFFF);
        }
        if (Draw.show("Black Hole")) {
            double a = 1.1, e = 0.62;
            Vec3 c = sky(eye, a, e, 52);
            Vec3 x = new Vec3(-Math.sin(a), 0, Math.cos(a)), y = sky(eye, a, e + 1.5708, 1).subtract(eye);
            for (int ring = 0; ring < 9; ring++) {
                double r = 3.6 + ring * 0.55, turn = time * (1.6 - ring * 0.13);
                Vec3 last = null;
                for (int i = 0; i <= 56; i++) {
                    double b = i * Math.PI / 28;
                    // a flat, slightly tilted disc
                    Vec3 p = c.add(x.scale(Math.cos(b) * r)).add(y.scale(Math.sin(b) * r * 0.3 + Math.cos(b) * r * 0.12));
                    double bright = 0.55 + 0.45 * Math.sin(b * 2 - turn * 2 + ring);
                    if (last != null) line(last, p, Settings.wave(ring * 0.5, (int) ((230 - ring * 22) * bright)), 3.2);
                    last = p;
                }
            }
            Vec3 front = c.add(eye.subtract(c).normalize().scale(1.5));
            Souls.disc(front, x, y, 3.1, Settings.wave(1, 90));
            Souls.disc(c.add(eye.subtract(c).normalize().scale(1.9)), x, y, 2.6, 0xFF000000);
        }
    }

    private static void planet(Vec3 eye, double a, double e, double r, int dark, int light, boolean ringed, double time) {
        Vec3 c = sky(eye, a, e, 62);
        Vec3 x = new Vec3(-Math.sin(a), 0, Math.cos(a)), y = sky(eye, a, e + 1.5708, 1).subtract(eye);
        Vec3 toward = eye.subtract(c).normalize();
        Souls.disc(c, x, y, r * 1.18, argb(40, light));
        Souls.disc(c.add(toward.scale(0.1)), x, y, r, argb(255, dark));
        for (int i = 1; i <= 4; i++) {
            double k = i / 5.0;
            Souls.disc(c.add(toward.scale(0.1 + i * 0.05)).add(x.scale(-r * k * 0.45)).add(y.scale(r * k * 0.45)), x, y,
                    r * (1 - k * 0.85), argb(60 + i * 20, light));
        }
        if (!ringed) return;
        for (int ring = 0; ring < 3; ring++) {
            double rr = r * (1.45 + ring * 0.18);
            Vec3 last = null;
            for (int i = 0; i <= 48; i++) {
                double b = i * Math.PI / 24;
                double near = Math.sin(b) < 0 ? 0.6 : -0.6;
                Vec3 p = c.add(x.scale(Math.cos(b) * rr)).add(y.scale(Math.sin(b) * rr * 0.28 + Math.cos(b) * rr * 0.18))
                        .add(toward.scale(near * r));
                if (last != null) line(last, p, argb(190 - ring * 50, light), 2.6);
                last = p;
            }
        }
    }

    static void hud(Minecraft mc, GuiGraphicsExtractor g, long now) {
        int w = g.guiWidth(), h = g.guiHeight(), cx = w / 2, cy = h / 2;
        if (Draw.show("Health Ring") && mc.options.getCameraType().isFirstPerson()) {
            double health = Math.max(0, Math.min(1, mc.player.getHealth() / mc.player.getMaxHealth()));
            double food = Math.max(0, Math.min(1, mc.player.getFoodData().getFoodLevel() / 20.0));
            int color = 0xFF000000 | java.awt.Color.HSBtoRGB((float) (health * 0.33), 0.75f, 1f);
            for (int i = 0; i <= 40; i++) {
                double k = i / 40.0, a = Math.PI * (0.75 + k * 0.5);
                int dx = (int) Math.round(Math.cos(a) * 20), dy = (int) Math.round(Math.sin(a) * 20);
                Draw.fill(g, cx + dx, cy - dy, cx + dx + 2, cy - dy + 2, k <= health ? color : 0x50000000);
                Draw.fill(g, cx - dx - 1, cy - dy, cx - dx + 1, cy - dy + 2, k <= food ? 0xFFE8A24A : 0x50000000);
            }
        }
        if (Draw.show("Speed Lines")) {
            Vec3 v = mc.player.getDeltaMovement();
            double speed = Math.min(1, Math.max(0, (Math.hypot(v.x, v.z) * 20 - 5) / 4));
            if (speed <= 0) return;
            for (int i = 0; i < 36; i++) {
                double a = hash(i, 26) * Math.PI * 2, t = (now / 420.0 + hash(i, 27)) % 1;
                for (int k = 0; k < 10; k++) {
                    double d = 0.62 + t * 0.35 + k * 0.012;
                    int x = cx + (int) (Math.cos(a) * d * w / 2 * 1.15), y = cy + (int) (Math.sin(a) * d * h / 2 * 1.15);
                    Draw.fill(g, x, y, x + 1, y + 1, argb(speed * 190 * Math.sin(Math.PI * t) * k / 10.0, 0xFFFFFF));
                }
            }
        }
    }
}
