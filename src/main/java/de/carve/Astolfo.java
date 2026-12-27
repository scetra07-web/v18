package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Visuals adapted from Astolfo Visuals by SRS (https://github.com/SRS-0/AstolfoVisuals, GPL-3.0),
 * used with the owner's permission. Shapes and movement follow the original; drawn with gizmos.
 */
final class Astolfo {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static final class Glyph {
        final List<Vec3> points = new ArrayList<>();
        final long born = System.currentTimeMillis();
        int steps, wait, lastStep = 1, axis;
        long removedAt;
    }

    private static final class Cube {
        Vec3 pos, last, motion;
        final Vec3 spin = new Vec3(random(-0.6, 0.6), random(-0.6, 0.6), random(-0.6, 0.6));
        final Vec3 turn = new Vec3(random(0, 6.28), random(0, 6.28), random(0, 6.28));
        final long born = System.currentTimeMillis(), life = (long) random(4000, 7500);
        final double scale = random(0.85, 1.15);
        Cube(Vec3 pos, Vec3 motion) { this.pos = pos; this.last = pos; this.motion = motion; }
    }

    private static final class Dash {
        Vec3 pos, last, motion;
        final long born = System.currentTimeMillis();
        Dash(Vec3 pos, Vec3 motion) { this.pos = pos; this.last = pos; this.motion = motion; }
    }

    private static final class Part {
        Vec3 pos, last, motion;
        final double w, h, d;
        double angle, lastAngle;
        final double turnSpeed = random(-0.3, 0.3), axisYaw = random(0, 6.28);
        Part(Vec3 pos, Vec3 motion, double w, double h, double d) {
            this.pos = pos; this.last = pos; this.motion = motion; this.w = w; this.h = h; this.d = d;
        }
    }

    private record Spark(Vec3 pos, Vec3 velocity, long born) {}
    private record Speck(double x, double y, double z, double fall, double delay) {}
    private record Dust(Vec3 pos, long born, List<Speck> specks) {}
    private record Doll(List<Part> parts, double ground, double yaw, long born) {}
    private static final class Watched {
        final LivingEntity entity;
        long hitAt;
        Watched(LivingEntity entity) { this.entity = entity; }
    }

    private static final List<Glyph> glyphs = new ArrayList<>();
    private static final List<Cube> cubes = new ArrayList<>();
    private static final List<Dash> dashes = new ArrayList<>();
    private static final List<Spark> sparks = new ArrayList<>();
    private static final List<Dust> dusts = new ArrayList<>();
    private static final List<Doll> dolls = new ArrayList<>();
    private static final Map<Integer, Watched> watched = new HashMap<>();
    private static LivingEntity diamondTarget;
    private static long diamondStart;
    private static Vec3 lastPos;

    static void clear() {
        glyphs.clear();
        cubes.clear();
        dashes.clear();
        sparks.clear();
        dusts.clear();
        dolls.clear();
        watched.clear();
        diamondTarget = null;
        lastPos = null;
    }

    static void hit(LivingEntity e) {
        if (!Settings.on("Dust Kill") && !Settings.on("Ragdoll")) return;
        watched.computeIfAbsent(e.getId(), id -> new Watched(e)).hitAt = System.currentTimeMillis();
    }

    private static double random(double from, double to) { return from + Math.random() * (to - from); }

    private static int argb(double alpha, int rgb) {
        return ((int) Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    /** Theme color pushed towards white by k (0..1). */
    private static int tone(double offset, double k) {
        int c = Settings.wave(offset, 255), out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int v = (c >> shift) & 255;
            out |= (int) (v + (255 - v) * k) << shift;
        }
        return out;
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double t) { return a.add(b.subtract(a).scale(t)); }

    // ------------------------------------------------------------------ tick

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        kills(now);
        tickGlyphs(mc, now);
        tickCubes(mc, now);
        tickDash(mc, now);
        tickProjectiles(mc, now);
        tickDolls(now);
    }

    private static void kills(long now) {
        var it = watched.values().iterator();
        while (it.hasNext()) {
            Watched w = it.next();
            LivingEntity e = w.entity;
            if (e.isDeadOrDying()) {
                if (Settings.on("Dust Kill")) addDust(e, now);
                if (Settings.on("Ragdoll")) addDoll(e, now);
                it.remove();
            } else if (!e.isAlive() || now - w.hitAt > 8000) it.remove();
        }
        dusts.removeIf(d -> now - d.born() > 3000);
    }

    private static void addDust(LivingEntity e, long now) {
        double width = e.getBbWidth(), height = e.getBbHeight();
        List<Speck> specks = new ArrayList<>();
        for (int i = 0; i < (int) (220 * Settings.opt("Dust Kill", "Amount")); i++) {
            specks.add(new Speck(random(-0.5, 0.5) * width, random(0, height), random(-0.5, 0.5) * width,
                    random(0.001, 0.004), random(0, 1200)));
        }
        dusts.add(new Dust(e.position(), now, specks));
    }

    private static void addDoll(LivingEntity e, long now) {
        double s = e.getBbHeight() / 1.8, yaw = Math.toRadians(e.getYRot());
        Vec3 base = e.position(), side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        // {sideways, height, width, tall, deep}: head, body, arms, legs
        double[][] shape = {{0, 1.57, 0.46, 0.46, 0.46}, {0, 1.0, 0.46, 0.66, 0.24}, {-0.34, 1.0, 0.2, 0.66, 0.2},
                {0.34, 1.0, 0.2, 0.66, 0.2}, {-0.12, 0.34, 0.22, 0.66, 0.22}, {0.12, 0.34, 0.22, 0.66, 0.22}};
        List<Part> parts = new ArrayList<>();
        for (double[] p : shape) {
            Vec3 motion = side.scale(p[0] * 0.2 + random(-0.06, 0.06)).add(0, random(0.12, 0.3), 0)
                    .add(random(-0.07, 0.07), 0, random(-0.07, 0.07));
            parts.add(new Part(base.add(side.scale(p[0] * s)).add(0, p[1] * s, 0), motion, p[2] * s, p[3] * s, p[4] * s));
        }
        dolls.add(new Doll(parts, base.y, yaw, now));
    }

    private static void tickDolls(long now) {
        dolls.removeIf(d -> now - d.born() > 3000);
        for (Doll doll : dolls) {
            for (Part p : doll.parts()) {
                p.last = p.pos;
                p.lastAngle = p.angle;
                double floor = doll.ground() + Math.min(p.w, p.d) / 2;
                p.motion = p.motion.add(0, -0.035, 0);
                p.pos = p.pos.add(p.motion);
                if (p.pos.y <= floor) {
                    p.pos = new Vec3(p.pos.x, floor, p.pos.z);
                    p.motion = new Vec3(p.motion.x * 0.55, -p.motion.y * 0.3, p.motion.z * 0.55);
                    // lie down flat
                    p.angle += (Math.PI / 2 - p.angle % Math.PI) * 0.35;
                } else p.angle += p.turnSpeed;
            }
        }
    }

    private static boolean free(Minecraft mc, Vec3 p) {
        return mc.level.getBlockState(BlockPos.containing(p.x, p.y, p.z)).isAir();
    }

    private static final int[][] AXES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private static void tickGlyphs(Minecraft mc, long now) {
        if (Draw.level("Line Glyphs") <= 0) {
            glyphs.clear();
            return;
        }
        int pace = Settings.opt("Line Glyphs", "Speed") == 1 ? 1 : 2;
        for (Glyph g : glyphs) {
            if (g.removedAt != 0) continue;
            if (g.steps <= 0) g.removedAt = now;
            else if (g.wait > 0) g.wait = Math.max(0, g.wait - pace);
            else {
                boolean added = false;
                for (int attempt = 0; attempt < 6 && !added; attempt++) {
                    int axis = (int) (Math.random() * 6);
                    // always a right angle to the last piece
                    if (axis / 2 == g.axis / 2) continue;
                    int length = 1 + (int) (Math.random() * 3);
                    Vec3 next = g.points.get(g.points.size() - 1).add(AXES[axis][0] * length, AXES[axis][1] * length, AXES[axis][2] * length);
                    if (!free(mc, next)) continue;
                    g.axis = axis;
                    g.lastStep = g.wait = length * 2;
                    g.points.add(next);
                    g.steps--;
                    added = true;
                }
                if (!added) g.steps = 0;
            }
        }
        glyphs.removeIf(g -> g.removedAt != 0 && now - g.removedAt > 500);
        int count = (int) Settings.opt("Line Glyphs", "Count");
        double view = Math.toRadians(mc.player.getYRot());
        for (int tries = 0; glyphs.size() < count && tries < 12; tries++) {
            double yaw = view + random(-1.0, 1.0), distance = random(6, 24);
            Vec3 me = mc.player.position();
            Vec3 start = new Vec3(Math.floor(me.x - Math.sin(yaw) * distance), Math.floor(me.y + random(0, 12)),
                    Math.floor(me.z + Math.cos(yaw) * distance));
            if (!free(mc, start)) continue;
            Glyph g = new Glyph();
            g.points.add(start);
            g.steps = 7 + (int) (Math.random() * 5);
            g.axis = (int) (Math.random() * 6);
            glyphs.add(g);
        }
    }

    private static void tickCubes(Minecraft mc, long now) {
        if (Draw.level("Cube Particles") <= 0) {
            cubes.clear();
            return;
        }
        cubes.removeIf(c -> now - c.born > c.life);
        for (Cube c : cubes) {
            c.last = c.pos;
            c.pos = c.pos.add(c.motion);
            c.motion = c.motion.scale(0.995).add(0, 0.0001, 0);
        }
        int count = (int) (40 * Settings.opt("Cube Particles", "Amount"));
        for (int i = 0; i < 2 && cubes.size() < count; i++) {
            double a = random(0, Math.PI * 2), r = random(2.5, 16);
            Vec3 p = mc.player.position().add(Math.cos(a) * r, random(-0.3, 0.7) * 6, Math.sin(a) * r);
            cubes.add(new Cube(p, new Vec3(random(-0.008, 0.008), random(0.003, 0.013), random(-0.008, 0.008))));
        }
    }

    private static void tickDash(Minecraft mc, long now) {
        Vec3 pos = mc.player.position();
        double length = Settings.opt("Dash Trail", "Length");
        dashes.removeIf(d -> now - d.born > 700 * length);
        for (Dash d : dashes) {
            d.last = d.pos;
            d.pos = d.pos.add(d.motion);
            d.motion = d.motion.scale(0.92);
            if (now - d.born < 250 && Math.random() < 0.4) {
                sparks.add(new Spark(d.pos, new Vec3(random(-0.6, 0.6), random(-0.6, 0.6), random(-0.6, 0.6)), now));
            }
        }
        if (Settings.on("Dash Trail") && lastPos != null) {
            Vec3 step = pos.subtract(lastPos);
            if (Math.hypot(step.x, step.z) >= 0.05 && step.length() < 8) {
                for (int i = 0; i < 2; i++) {
                    Vec3 p = lerp(lastPos, pos, i / 2.0).add(random(-0.3, 0.3), random(0.15, 1.6), random(-0.3, 0.3));
                    dashes.add(new Dash(p, step.scale(0.12).add(random(-0.01, 0.01), random(-0.008, 0.012), random(-0.01, 0.01))));
                }
            }
        }
        lastPos = pos;
    }

    private static void tickProjectiles(Minecraft mc, long now) {
        sparks.removeIf(s -> now - s.born() > 1200);
        if (!Settings.on("Projectile Trails")) return;
        int amount = Math.max(1, (int) Math.round(2 * Settings.opt("Projectile Trails", "Amount")));
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof AbstractArrow) && !(e instanceof ThrownEnderpearl)) continue;
            if (e.getDeltaMovement().lengthSqr() <= 0.01) continue;
            for (int i = 0; i < amount && sparks.size() < 500; i++) {
                Vec3 p = e.position().subtract(e.getDeltaMovement().scale(i / (double) amount)).add(0, e.getBbHeight() / 2, 0);
                sparks.add(new Spark(p, new Vec3(random(-0.25, 0.25), random(-0.25, 0.25), random(-0.25, 0.25)), now));
            }
        }
    }

    // ------------------------------------------------------------------ render

    static void render(Minecraft mc, float partial, long now, LivingEntity target) {
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        if (Draw.show("Astolfo Wings")) wings(mc, partial, now);
        if (Draw.show("Line Glyphs")) drawGlyphs(partial, now, right, up);
        if (Draw.show("Cube Particles")) drawCubes(partial, now, right, up);
        Draw.reset();
        if (!mc.options.getCameraType().isFirstPerson()) drawDash(partial, now, right, up);
        Draw.reset();
        drawSparks(now, right, up);
        if (target != null && Draw.aim("Diamond ESP")) diamonds(target, partial, now, right, up);
        else diamondTarget = null;
        Draw.reset();
        drawDust(now, right, up);
        drawDolls(partial, now);
    }

    /** {sideways, up, strength} of the wing outline. */
    private static final double[][] WING = {{0.08, 0.10, 0.88}, {0.28, 0.34, 0.78}, {0.56, 0.82, 0.62}, {0.86, 0.30, 0.52},
            {1.14, 0.46, 0.40}, {1.24, 0.04, 0.30}, {1.02, -0.18, 0.28}, {1.18, -0.64, 0.22}, {0.86, -0.46, 0.20},
            {0.80, -0.98, 0.14}, {0.54, -0.74, 0.16}, {0.30, -1.16, 0.12}, {0.10, -0.54, 0.18}};

    private static void wings(Minecraft mc, float partial, long now) {
        var player = mc.player;
        if (mc.options.getCameraType().isFirstPerson() || player.isInvisible() || player.isInWater()
                || player.isFallFlying() || player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) return;
        double size = Settings.opt("Astolfo Wings", "Size");
        double body = Math.toRadians(player.getPreciseBodyRotation(partial));
        Vec3 back = new Vec3(Math.sin(body), 0, -Math.cos(body)), side = new Vec3(Math.cos(body), 0, Math.sin(body));
        boolean sneak = player.isCrouching();
        Vec3 motion = player.getDeltaMovement();
        double move = Math.min(1, Math.hypot(motion.x, motion.z) * 4);
        double open = Math.toRadians(8 + Math.sin(now / 1000.0 * 2.4) * 4.5 + move * 14);
        Vec3 anchor = player.getPosition(partial).add(0, sneak ? 0.98 : 1.32, 0).add(back.scale(sneak ? 0.26 : 0.16));
        for (int d = -1; d <= 1; d += 2) {
            Vec3 across = side.scale(d * Math.cos(open)).add(back.scale(Math.sin(open)));
            Vec3 root = anchor.add(side.scale(d * 0.06)).add(back.scale(0.03));
            Vec3[] out = new Vec3[WING.length];
            for (int i = 0; i < WING.length; i++) {
                out[i] = root.add(across.scale(WING[i][0] * size)).add(0, WING[i][1] * size, 0);
            }
            for (int i = 0; i < WING.length; i++) {
                int j = (i + 1) % WING.length;
                double strength = (WING[i][2] + WING[j][2]) / 2;
                // three bands, fading towards the edge
                CarveVisuals.quad(root, lerp(root, out[i], 0.45), lerp(root, out[j], 0.45), root, argb(150, tone(0, 0.45)));
                CarveVisuals.quad(lerp(root, out[i], 0.45), lerp(root, out[i], 0.75), lerp(root, out[j], 0.75), lerp(root, out[j], 0.45),
                        argb(60 + 80 * strength, tone(i * 0.25, 0.2)));
                CarveVisuals.quad(lerp(root, out[i], 0.75), out[i], out[j], lerp(root, out[j], 0.75),
                        argb(30 + 80 * strength, tone(i * 0.25, 0)));
                Draw.line(out[i], out[j], argb(50, tone(i * 0.25, 0)), 7.0f);
                Draw.line(out[i], out[j], argb(220, tone(i * 0.25, 0.25)), 2.0f);
            }
            for (int rib : new int[]{2, 4, 7, 9, 11}) {
                Draw.line(root, lerp(root, out[rib], 0.96), argb(90, tone(rib * 0.25, 0.4)), 1.5f);
            }
        }
    }

    private static void drawGlyphs(float partial, long now, Vec3 right, Vec3 up) {
        int number = 0;
        for (Glyph g : glyphs) {
            number++;
            if (g.points.size() < 2) continue;
            double alpha = g.removedAt != 0 ? Math.max(0, 1 - (now - g.removedAt) / 500.0) : Math.min(1, (now - g.born) / 500.0);
            double advance = Math.max(0, Math.min(1, 1 - (g.wait - partial) / Math.max(1.0, g.lastStep)));
            int last = g.points.size() - 1;
            Vec3 previous = g.points.get(0);
            for (int i = 1; i <= last; i++) {
                Vec3 p = g.points.get(i);
                if (i == last && g.removedAt == 0) p = lerp(g.points.get(i - 1), p, advance);
                double a = 255 * alpha * (0.25 + i / (double) g.points.size() / 1.75);
                int color = tone(number * 0.4 + i * 0.2, 0.1);
                Draw.line(previous, p, argb(a * 0.08, color), 9.0f);
                Draw.line(previous, p, argb(a, color), 2.0f);
                if (i == last) Souls.glowDot(p, right, up, 0.05, argb(255 * alpha, color));
                previous = p;
            }
        }
    }

    private static Vec3 rotate(double x, double y, double z, Vec3 r) {
        double cz = Math.cos(r.z), sz = Math.sin(r.z), cy = Math.cos(r.y), sy = Math.sin(r.y), cx = Math.cos(r.x), sx = Math.sin(r.x);
        double x1 = x * cz - y * sz, y1 = x * sz + y * cz;
        double x2 = x1 * cy + z * sy, z2 = -x1 * sy + z * cy;
        return new Vec3(x2, y1 * cx - z2 * sx, y1 * sx + z2 * cx);
    }

    /** Corner numbers of a box: bit 0 = x, bit 1 = y, bit 2 = z. */
    private static final int[][] FACES = {{2, 6, 7, 3}, {0, 1, 5, 4}, {4, 5, 7, 6}, {0, 2, 3, 1}, {0, 4, 6, 2}, {1, 3, 7, 5}};
    private static final double[] SHADE = {1.0, 0.55, 0.88, 0.7, 0.78, 0.82};
    private static final int[][] EDGES = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    private static int shade(int rgb, double k) {
        return (int) (((rgb >> 16) & 255) * k) << 16 | (int) (((rgb >> 8) & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    private static void box(Vec3[] c, int rgb, double alpha) {
        for (int f = 0; f < FACES.length; f++) {
            int[] q = FACES[f];
            CarveVisuals.quad(c[q[0]], c[q[1]], c[q[2]], c[q[3]], argb(60 * alpha, shade(rgb, SHADE[f])));
        }
        for (int[] e : EDGES) Draw.line(c[e[0]], c[e[1]], argb(220 * alpha, rgb), 2.0f);
    }

    private static void drawCubes(float partial, long now, Vec3 right, Vec3 up) {
        double base = 0.25 * Settings.opt("Cube Particles", "Size");
        for (Cube c : cubes) {
            long age = now - c.born;
            double alpha = Math.max(0, Math.min(1, Math.min(age / 600.0, (c.life - age) / 900.0)));
            if (alpha <= 0.01) continue;
            Vec3 p = lerp(c.last, c.pos, partial), turn = c.turn.add(c.spin.scale(age / 1000.0));
            double s = base * c.scale * (0.5 + 0.5 * alpha);
            Vec3[] corners = new Vec3[8];
            for (int i = 0; i < 8; i++) {
                corners[i] = p.add(rotate(((i & 1) - 0.5) * s, (((i >> 1) & 1) - 0.5) * s, (((i >> 2) & 1) - 0.5) * s, turn));
            }
            int color = tone(c.born % 1000 / 160.0, 0.1);
            Souls.disc(p, right, up, s * 1.6, argb(22 * alpha, color));
            Souls.disc(p, right, up, s * 0.9, argb(35 * alpha, color));
            box(corners, color, alpha);
            // the glowing core: diagonals through the cube
            for (int i = 0; i < 4; i++) Draw.line(corners[i], corners[7 - i], argb(90 * alpha, color), 1.5f);
        }
    }

    private static void drawDash(float partial, long now, Vec3 right, Vec3 up) {
        double life = 700 * Settings.opt("Dash Trail", "Length");
        for (Dash d : dashes) {
            double alpha = Math.max(0, 1 - (now - d.born) / life);
            Vec3 p = lerp(d.last, d.pos, partial);
            int color = tone(d.born % 2000 / 320.0, 0.15);
            Souls.disc(p, right, up, 0.16 * alpha, argb(40 * alpha, color));
            Souls.diamond(p, right, up, 0.07 * alpha, argb(230 * alpha, color));
            Souls.diamond(p, right, up, 0.03 * alpha, argb(255 * alpha, 0xFFFFFF));
        }
    }

    private static void drawSparks(long now, Vec3 right, Vec3 up) {
        for (Spark s : sparks) {
            double age = (now - s.born()) / 1000.0, alpha = Math.max(0, 1 - age / 1.2);
            Vec3 p = s.pos().add(s.velocity().scale((1 - Math.exp(-3 * age)) / 3));
            Souls.diamond(p, right, up, 0.055 * alpha, argb(60 * alpha, tone(s.born() % 900 / 140.0, 0)));
            Souls.diamond(p, right, up, 0.028 * alpha, argb(240 * alpha, tone(s.born() % 900 / 140.0, 0.4)));
        }
    }

    /** Two spirals of small 3D diamonds that fly in around the target. */
    private static void diamonds(LivingEntity target, float partial, long now, Vec3 right, Vec3 up) {
        if (target != diamondTarget) {
            diamondTarget = target;
            diamondStart = now;
        }
        double time = (now - diamondStart) / 1000.0;
        double arrive = 1 - Math.pow(1 - Math.min(1, time / 0.4), 3);
        double height = target.getBbHeight(), size = Settings.opt("Diamond ESP", "Size");
        Vec3 center = target.getPosition(partial).add(0, height * 0.5, 0);
        boolean hurt = target.hurtTime > 0;
        for (int i = 0; i < 18; i++) {
            double progress = (i / 2) / 8.0;
            double angle = progress * 3 * Math.PI + (i % 2) * Math.PI + time * 0.8;
            double radius = target.getBbWidth() * 1.1 + (1 - arrive) * 3;
            double y = -height * 0.5 + height * 1.2 * progress + (1 - arrive) * 2;
            Vec3 p = center.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            int color = hurt ? 0xFF3030 : tone(i * 0.2, 0.1);
            double spin = time * 1.05 + i * 0.26, w = 0.056 * size, h = 0.144 * size;
            Vec3 a = new Vec3(Math.cos(spin) * w, 0, Math.sin(spin) * w), b = new Vec3(-a.z, 0, a.x);
            Vec3[] ring = {p.add(a), p.add(b), p.subtract(a), p.subtract(b)};
            Vec3 top = p.add(UP.scale(h)), bottom = p.subtract(UP.scale(h));
            Souls.disc(p, right, up, 0.14 * size, argb(45 * arrive, color));
            for (int k = 0; k < 4; k++) {
                Vec3 m = ring[k], n = ring[(k + 1) % 4];
                CarveVisuals.quad(top, m, n, top, argb(170 * arrive, shade(color, 1 - k * 0.12)));
                CarveVisuals.quad(bottom, m, n, bottom, argb(140 * arrive, shade(color, 0.85 - k * 0.12)));
                Draw.line(top, m, argb(230 * arrive, color), 1.5f);
                Draw.line(bottom, m, argb(230 * arrive, color), 1.5f);
                Draw.line(m, n, argb(230 * arrive, color), 1.5f);
            }
        }
    }

    /** The killed body falls apart into dust. */
    private static void drawDust(long now, Vec3 right, Vec3 up) {
        for (Dust d : dusts) {
            long age = now - d.born();
            double fade = Math.max(0, 1 - age / 3000.0);
            int i = 0;
            for (Speck s : d.specks()) {
                double y = s.y(), alpha = fade;
                if (age > s.delay()) {
                    y -= (age - s.delay()) * s.fall();
                    if (y <= 0) {
                        y = 0;
                        alpha *= 0.6;
                    }
                }
                Souls.diamond(d.pos().add(s.x(), y, s.z()), right, up, 0.035, argb(255 * alpha, tone(i++ * 0.05, 0.35)));
            }
        }
    }

    private static void drawDolls(float partial, long now) {
        for (Doll doll : dolls) {
            double alpha = Math.max(0, Math.min(1, (3000 - (now - doll.born())) / 800.0));
            for (Part p : doll.parts()) {
                Vec3 c = lerp(p.last, p.pos, partial);
                double angle = p.lastAngle + (p.angle - p.lastAngle) * partial;
                Vec3 axis = new Vec3(Math.cos(p.axisYaw), 0, Math.sin(p.axisYaw));
                Vec3[] corners = new Vec3[8];
                for (int i = 0; i < 8; i++) {
                    Vec3 local = rotate(((i & 1) - 0.5) * p.w, (((i >> 1) & 1) - 0.5) * p.h, (((i >> 2) & 1) - 0.5) * p.d,
                            new Vec3(0, -doll.yaw(), 0));
                    // turn around a flat axis (Rodrigues)
                    Vec3 turned = local.scale(Math.cos(angle)).add(axis.cross(local).scale(Math.sin(angle)))
                            .add(axis.scale(axis.dot(local) * (1 - Math.cos(angle))));
                    corners[i] = c.add(turned);
                }
                box(corners, tone(p.axisYaw, 0.15), alpha);
            }
        }
    }
}
