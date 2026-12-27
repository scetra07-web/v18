package de.carve;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Fire rings around the target and name tags with health, distance and ping. */
final class Combat2 {
    static void render(Minecraft mc, float partial, long now, LivingEntity target) {
        if (mc.player == null) return;
        Draw.reset();
        if (target != null && Draw.aim("Fire Rings")) fire(target.getPosition(partial), target.getBbHeight(), now / 1000.0);
        if (Draw.show("Name Tags")) tags(mc, partial, target);
    }

    private static void fire(Vec3 base, double height, double time) {
        // two ground rings
        for (double radius : new double[]{0.75, 1.0}) {
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20, b = a + Math.PI / 20;
                Vec3 p = base.add(Math.cos(a) * radius, 0.05, Math.sin(a) * radius);
                Vec3 q = base.add(Math.cos(b) * radius, 0.05, Math.sin(b) * radius);
                Draw.line(p, q, 0x50FF7A00, 12.0f);
                Draw.line(p, q, 0xE0FFB020, 3.0f);
            }
        }
        // a soft glow between the rings and embers that rise and burn out
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20, b = a + Math.PI / 20;
            for (int layer = 0; layer < 3; layer++) {
                double in = 0.62 + layer * 0.1, out = 1.14 - layer * 0.1;
                CarveVisuals.quad(base.add(Math.cos(a) * in, 0.04, Math.sin(a) * in), base.add(Math.cos(a) * out, 0.04, Math.sin(a) * out),
                        base.add(Math.cos(b) * out, 0.04, Math.sin(b) * out), base.add(Math.cos(b) * in, 0.04, Math.sin(b) * in), 0x16FF7A10);
            }
        }
        for (int i = 0; i < 16; i++) {
            double life = (time * 0.8 + i * 0.618) % 1, a = i * 2.4 + life;
            Vec3 p = base.add(Math.cos(a) * 0.87, 0.05 + life * 0.9, Math.sin(a) * 0.87);
            Draw.line(p, p.add(0, 0.09 * (1 - life), 0), ((int) (240 * (1 - life)) << 24) | 0xFFC060, 3.0f);
        }
        // two tilted comets circling the body
        for (int k = 0; k < 2; k++) {
            Vec3 last = null;
            for (int i = 0; i < 34; i++) {
                double a = time * 5 - i * 0.11 + k * Math.PI;
                double y = height * (0.55 + 0.15 * k) + Math.sin(a + k * 1.7) * 0.35;
                Vec3 p = base.add(Math.cos(a) * 0.85, y, Math.sin(a) * 0.85);
                double fade = 1 - i / 34.0;
                if (last != null) {
                    Draw.line(last, p, ((int) (80 * fade) << 24) | 0xFF5A00, (float) (26 * fade));
                    Draw.line(last, p, ((int) (230 * fade) << 24) | 0xFFA020, (float) (11 * fade));
                    Draw.line(last, p, ((int) (255 * fade) << 24) | 0xFFF0B0, (float) (4 * fade));
                }
                last = p;
            }
        }
    }

    private static void tags(Minecraft mc, float partial, LivingEntity target) {
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity e) || e == mc.player || !e.isAlive() || e.isInvisible()) continue;
            if (!(e instanceof Player) && e != target) continue;
            double distance = e.distanceTo(mc.player);
            // never through walls
            if (distance > 24 || !mc.player.hasLineOfSight(e)) continue;
            String info = Math.round(e.getHealth()) + " HP  " + Math.round(distance) + "M";
            if (e instanceof Player && mc.getConnection() != null) {
                var entry = mc.getConnection().getPlayerInfo(e.getUUID());
                if (entry != null) info += "  " + entry.getLatency() + "MS";
            }
            double size = 0.15 + distance * 0.006;
            // above the vanilla name
            Vec3 at = e.getPosition(partial).add(0, e.getBbHeight() + 0.75, 0);
            text(at.add(up.scale(size * 1.5)), StrokeFont.clean(e.getName().getString()), size, 0xFFFFFFFF, right, up);
            text(at, info, size * 0.85, CarveVisuals.healthColor(e.getHealth() / e.getMaxHealth()) | 0xFF000000, right, up);
        }
    }

    private static void text(Vec3 center, String text, double size, int color, Vec3 right, Vec3 up) {
        double total = 0;
        for (char c : text.toCharArray()) total += c == ' ' ? 0.45 : StrokeFont.glyph(c).width() / 6.0 + 0.26;
        double cursor = -total / 2;
        for (char c : text.toCharArray()) {
            if (c == ' ') { cursor += 0.45; continue; }
            StrokeFont.Glyph glyph = StrokeFont.glyph(c);
            for (double[][] stroke : glyph.strokes()) {
                for (int i = 1; i < stroke.length; i++) {
                    Vec3 a = center.add(right.scale((cursor + stroke[i - 1][0] / 6) * size)).add(up.scale(stroke[i - 1][1] / 6 * size));
                    Vec3 b = center.add(right.scale((cursor + stroke[i][0] / 6) * size)).add(up.scale(stroke[i][1] / 6 * size));
                    Draw.line(a, b, 0x60000000, 6.0f);
                    Draw.line(a, b, color, 2.0f);
                }
            }
            cursor += glyph.width() / 6.0 + 0.26;
        }
    }
}
