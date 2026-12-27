package de.carve;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.TitleScreen;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class CarveVisuals implements ClientModInitializer {
    private record Circle(Vec3 pos, long start, boolean landing) {}

    /** kind: 0 = star, 1 = broken heart */
    private record Bit(Vec3 pos, Vec3 velocity, long start, long life, int kind) {}
    private record Slash(LivingEntity entity, long start, double tilt) {}
    private static final class Flake {
        Vec3 pos;
        final long start = System.currentTimeMillis();
        final double phase = Math.random() * 6.28;
        Flake(Vec3 pos) { this.pos = pos; }
    }

    private final List<Bit> bits = new ArrayList<>();
    private final List<Slash> slashes = new ArrayList<>();
    private final List<Flake> flakes = new ArrayList<>();
    private final List<Circle> circles = new ArrayList<>();
    private final Deque<Vec3> trail = new ArrayDeque<>();
    private LivingEntity lastSeen;
    private float seenLevel;
    private long seenFrame;
    private boolean wasOnGround = true;
    private boolean replaceTitle;
    private LivingEntity target, struck;
    private long targetUntil, hitAt;
    private final List<Long> clicks = new ArrayList<>();
    private boolean wasAttacking, wasUsing;
    private final List<Long> rightClicks = new ArrayList<>();
    private final List<KeyMapping> keys = new ArrayList<>();
    private record Ghost(Vec3 pos, long start) {}
    private final List<Ghost> ghosts = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        Settings.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("snowvisuals", "main"));
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.snowvisuals.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        KeyMapping play = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.snowvisuals.lyrics_play", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        KeyMapping restart = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.snowvisuals.lyrics_restart", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, category));

        KeyMapping flip = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.snowvisuals.knife_flip", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, category));

        keys.addAll(List.of(open, play, restart, flip));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) mc.gui.setScreen(new MenuScreen());
            while (play.consumeClick()) Lyrics.toggle();
            while (restart.consumeClick()) Lyrics.restart();
            while (flip.consumeClick()) Knife.flip();
            Spotify.tick();
            if (mc.player != null) ClientMenuScreen.vanilla = false;
            if (replaceTitle) {
                replaceTitle = false;
                mc.gui.setScreen(new ClientMenuScreen());
            }
            tick(mc);
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            Minecraft mc = Minecraft.getInstance();
            if (level.isClientSide() && player == mc.player && entity instanceof LivingEntity living) {
                target = living;
                struck = living;
                targetUntil = System.currentTimeMillis() + 5000;
                hitAt = System.currentTimeMillis();
                if (Settings.on("Hit Slash")) slashes.add(new Slash(living, hitAt, Math.random() * Math.PI));
                Fx.hit(living);
                Extra.hit(living);
                Astolfo.hit(living);
                More.hit(living);
                if (Settings.on("Hit Stars")) scatter(living, 0, 12);
                if (Settings.on("Hit Sound")) {
                    mc.level.playLocalSound(living.getX(), living.getY(), living.getZ(),
                            SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.5f,
                            (float) (1.0 + Math.min(8, Extra.combo()) * 0.07 + Math.random() * 0.05), false);
                }
            }
            return InteractionResult.PASS;
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> render(Minecraft.getInstance()));

        // own main menu: swapped on the next tick, never while the title screen is still setting up
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen && Settings.on("Client Menu") && !ClientMenuScreen.vanilla) replaceTitle = true;
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("snowvisuals", "hud"),
                (graphics, delta) -> hud(graphics));
    }

    private void tick(Minecraft mc) {
        if (mc.player == null) {
            circles.clear();
            trail.clear();
            ghosts.clear();
            bits.clear();
            slashes.clear();
            flakes.clear();
            Fx.clear();
            Extra.clear();
            More.clear();
            Astolfo.clear();
            SkyLyrics.recenter();
            target = null;
            lastSeen = null;
            seenLevel = 0;
            return;
        }
        Fx.tick(mc);
        Extra.tick(mc);
        More.tick(mc);
        Astolfo.tick(mc);
        boolean onGround = mc.player.onGround();
        if (wasOnGround && !onGround && mc.player.getDeltaMovement().y > 0) {
            circles.add(new Circle(mc.player.position(), System.currentTimeMillis(), false));
        } else if (!wasOnGround && onGround) {
            circles.add(new Circle(mc.player.position(), System.currentTimeMillis(), true));
        }
        wasOnGround = onGround;
        trail.addFirst(mc.player.position());
        while (trail.size() > (int) (30 * Settings.opt("Trail", "Length"))) trail.removeLast();
        long time = System.currentTimeMillis();
        if (Settings.on("Ghost Trail") && (ghosts.isEmpty() || (time - ghosts.get(ghosts.size() - 1).start() > 120
                && ghosts.get(ghosts.size() - 1).pos().distanceTo(mc.player.position()) > 0.4))) {
            ghosts.add(new Ghost(mc.player.position(), time));
        }
        ghosts.removeIf(gh -> time - gh.start() > 700);
        if (target != null && target == struck && !target.isAlive() && Settings.on("Kill Hearts")) scatter(target, 1, 24);
        if (Settings.on("Target ESP") || Settings.on("Target HUD") || Settings.on("Jello Circle")
                || Settings.on("Ghost Souls") || Settings.on("Target Crystals")
                || Settings.on("Target Chains") || Settings.on("Target Arrow")
                || Settings.on("Fire Rings") || Settings.on("Name Tags") || Settings.on("Diamond ESP")) {
            LivingEntity seen = lookedAt(mc);
            if (seen != null) {
                // keep the longer time of a fresh hit on the same target
                targetUntil = Math.max(seen == target ? targetUntil : 0, System.currentTimeMillis() + 800);
                target = seen;
            }
        }
        if (Draw.level("Snow Particles") <= 0) flakes.clear();
        else if (Settings.on("Snow Particles") && flakes.size() < (int) (70 * Settings.opt("Snow Particles", "Amount"))) {
            flakes.add(new Flake(mc.player.position().add(Math.random() * 20 - 10, Math.random() * 6, Math.random() * 20 - 10)));
        }
        for (Flake f : flakes) f.pos = f.pos.add(Math.sin(f.phase + f.start) * 0.004, -0.008, Math.cos(f.phase) * 0.004);
        flakes.removeIf(f -> System.currentTimeMillis() - f.start > 6000);
        if (target != null && (!target.isAlive() || System.currentTimeMillis() > targetUntil)) target = null;
    }

    /** The living entity under the crosshair, up to 32 blocks and never through walls. */
    private static LivingEntity lookedAt(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition(), end = eye.add(mc.player.getViewVector(1.0f).scale(32));
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || entity == mc.player || !living.isAlive() || living.isInvisible()
                    || entity.getClass().getSimpleName().equals("ArmorStand")) continue;
            var hit = living.getBoundingBox().inflate(0.15).clip(eye, end);
            if (hit.isPresent() && hit.get().distanceToSqr(eye) < nearest) {
                nearest = hit.get().distanceToSqr(eye);
                best = living;
            }
        }
        return best != null && mc.player.hasLineOfSight(best) ? best : null;
    }

    /** Four glowing corners turning around the target, facing the camera. */
    private static void marker(Minecraft mc, LivingEntity e, float partial, double time) {
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        Vec3 center = e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0);
        // pulled towards you, otherwise the body would hide it
        Vec3 toEye = mc.player.getEyePosition(partial).subtract(center);
        double distance = toEye.length(), pull = Math.min(0.7, distance * 0.4);
        center = center.add(toEye.normalize().scale(pull));
        double scale = (distance - pull) / Math.max(0.1, distance) * Settings.opt("Target ESP", "Size");
        double radius = (0.62 + Math.sin(time * 4) * 0.04) * scale;
        boolean pink = Settings.opt("Target ESP", "Color") == 1;
        Souls.diamond(center, right, up, (0.035 + 0.015 * Math.sin(time * 6)) * scale, 0xD0FFFFFF);
        Souls.diamond(center, right, up, 0.09 * scale, tint(pink ? 0xFF6FCB : Settings.wave(0, 255), 60));
        for (int i = 0; i < 4; i++) {
            double a = time * 1.6 + i * Math.PI / 2;
            int rgb = (pink ? 0xFF6FCB : Settings.wave(i, 255)) & 0xFFFFFF;
            chevron(center, right, up, a, radius, 0.26 * scale, 0.17 * scale, tint(rgb, 45));
            chevron(center, right, up, a, radius, 0.25 * scale, 0.11 * scale, tint(rgb, 110));
            chevron(center, right, up, a, radius, 0.24 * scale, 0.065 * scale, tint(rgb, 240));
            chevron(center, right, up, a, radius, 0.22 * scale, 0.022 * scale, 0xD0FFFFFF);
        }
    }

    /** A right-angled corner with its tip pointing outwards. */
    private static void chevron(Vec3 c, Vec3 right, Vec3 up, double angle, double radius, double arm, double width, int color) {
        Vec3 out = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
        Vec3 side = right.scale(-Math.sin(angle)).add(up.scale(Math.cos(angle)));
        Vec3 tip = c.add(out.scale(radius));
        Vec3 outer = tip.add(out.scale(width * 0.707)), inner = tip.subtract(out.scale(width * 0.707));
        for (int d = -1; d <= 1; d += 2) {
            Vec3 end = tip.subtract(out.scale(arm * 0.707)).add(side.scale(d * arm * 0.707));
            Vec3 across = out.add(side.scale(d)).scale(0.707 * width / 2);
            quad(outer, end.add(across), end.subtract(across), inner, color);
        }
    }

    private void scatter(LivingEntity e, int kind, int count) {
        Vec3 center = e.position().add(0, e.getBbHeight() / 2, 0);
        for (int i = 0; i < count; i++) {
            Vec3 velocity = new Vec3(Math.random() - 0.5, Math.random() - 0.2, Math.random() - 0.5).scale(2.4);
            bits.add(new Bit(center, velocity, System.currentTimeMillis(), 700 + (long) (Math.random() * 600), kind));
        }
    }

    private static int tint(int rgb, int alpha) { return (alpha << 24) | (rgb & 0xFFFFFF); }

    private static Vec3 point(Vec3 c, Vec3 right, Vec3 up, double x, double y) {
        return c.add(right.scale(x)).add(up.scale(y));
    }

    static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        color = Draw.fade(color);
        if ((color >>> 24) == 0) return;
        Gizmos.rect(a, b, c, d, GizmoStyle.fill(color));
        Gizmos.rect(d, c, b, a, GizmoStyle.fill(color));
    }

    private static void star(Vec3 c, Vec3 right, Vec3 up, double size, int color) {
        for (int i = 0; i < 5; i++) {
            double a = Math.PI / 2 + i * Math.PI * 2 / 5, s = Math.PI / 5;
            quad(c, point(c, right, up, Math.cos(a - s) * size * 0.45, Math.sin(a - s) * size * 0.45),
                    point(c, right, up, Math.cos(a) * size, Math.sin(a) * size),
                    point(c, right, up, Math.cos(a + s) * size * 0.45, Math.sin(a + s) * size * 0.45), color);
        }
    }

    /** Two heart halves with a zigzag crack between them. */
    private static void brokenHeart(Vec3 c, Vec3 right, Vec3 up, double s, int color) {
        double[][] half = {{0.08, 0.45}, {0.45, 0.85}, {0.95, 0.6}, {0.95, 0.1}, {0.08, -0.85}, {0.25, -0.3}, {-0.05, 0.05}};
        for (int dir = -1; dir <= 1; dir += 2) {
            Vec3 middle = point(c, right, up, dir * 0.45 * s, 0.2 * s);
            for (int i = 0; i < half.length; i++) {
                double[] a = half[i], b = half[(i + 1) % half.length];
                Vec3 p = point(c, right, up, dir * (a[0] + 0.06) * s, a[1] * s);
                Vec3 q = point(c, right, up, dir * (b[0] + 0.06) * s, b[1] * s);
                quad(middle, p, q, middle, color);
            }
        }
    }

    /** A glowing sickle: thick in the middle, pointed at both ends. */
    private static void crescent(Vec3 c, Vec3 right, Vec3 up, double radius, double from, double sweep, double width, int alpha) {
        int[] colors = {tint(Settings.rgb(0), alpha / 5), tint(Settings.rgb(0), alpha / 2), tint(0xFFFFFF, alpha)};
        double[] widths = {width * 2.6, width * 1.6, width * 0.8};
        for (int layer = 0; layer < 3; layer++) {
            for (int i = 0; i < 24; i++) {
                double a = from + sweep * i / 24, b = from + sweep * (i + 1) / 24;
                double wa = widths[layer] * Math.sin(Math.PI * i / 24), wb = widths[layer] * Math.sin(Math.PI * (i + 1) / 24);
                quad(point(c, right, up, Math.cos(a) * (radius + wa / 2), Math.sin(a) * (radius + wa / 2)),
                        point(c, right, up, Math.cos(b) * (radius + wb / 2), Math.sin(b) * (radius + wb / 2)),
                        point(c, right, up, Math.cos(b) * (radius - wb / 2), Math.sin(b) * (radius - wb / 2)),
                        point(c, right, up, Math.cos(a) * (radius - wa / 2), Math.sin(a) * (radius - wa / 2)), colors[layer]);
            }
        }
    }

    private void effects(Minecraft mc, float partial, long now) {
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));

        slashes.removeIf(s -> now - s.start() > 350);
        for (Slash s : slashes) {
            // Nothing is drawn through walls
            if (!mc.player.hasLineOfSight(s.entity())) continue;
            double t = (now - s.start()) / 350.0;
            int alpha = (int) (235 * (1 - t));
            Vec3 c = s.entity().getPosition(partial).add(0, s.entity().getBbHeight() * 0.55, 0);
            crescent(c, right, up, 0.6 + t * 0.35, s.tilt() + t * 2.5, Math.PI * 1.1, 0.16, alpha);
            crescent(c, right, up, 0.45 + t * 0.3, s.tilt() + Math.PI + t * 2.5, Math.PI * 0.7, 0.1, alpha);
            double end = s.tilt() + t * 2.5 + Math.PI * 1.1, r = 0.6 + t * 0.35;
            for (int i = 0; i < 4; i++) {
                Souls.diamond(point(c, right, up, Math.cos(end + i * 0.16) * (r + i * 0.07 * t), Math.sin(end + i * 0.16) * (r + i * 0.07 * t)),
                        right, up, 0.055 * (1 - t) * (1 - i * 0.2), tint(0xFFFFFF, alpha));
            }
        }

        bits.removeIf(b -> now - b.start() > b.life());
        for (Bit b : bits) {
            double age = (now - b.start()) / 1000.0, t = (now - b.start()) / (double) b.life();
            double drag = (1 - Math.exp(-3 * age)) / 3;
            Vec3 p = b.pos().add(b.velocity().scale(drag)).add(0, b.kind() == 1 ? -0.4 * age * age : 0, 0);
            int alpha = (int) (255 * (1 - t * t));
            if (b.kind() == 0) {
                double spin = age * 6 + b.velocity().x * 3;
                Vec3 r2 = right.scale(Math.cos(spin)).add(up.scale(Math.sin(spin)));
                Vec3 u2 = up.scale(Math.cos(spin)).subtract(right.scale(Math.sin(spin)));
                star(p, r2, u2, 0.11, tint(Settings.rgb(0), alpha / 4));
                star(p, r2, u2, 0.065, tint(0xFFFFFF, alpha));
            } else {
                brokenHeart(p, right, up, 0.145, tint(0xFF2A55, alpha / 2));
                brokenHeart(p, right, up, 0.12, tint(0x1A0A10, alpha));
            }
        }

        Draw.show("Snow Particles");
        for (Flake f : flakes) {
            double age = (now - f.start) / 6000.0;
            int alpha = (int) (200 * Math.max(0, Math.sin(Math.PI * Math.min(1, age))));
            double size = (0.035 + 0.02 * Math.sin(f.phase)) * Settings.opt("Snow Particles", "Size");
            disc(f.pos, right, up, size * 1.8, tint(0xFFFFFF, alpha / 7));
            disc(f.pos, right, up, size * 0.65, tint(0xFFFFFF, alpha));
            // every fifth flake is a real six-armed crystal that turns while falling
            if (((int) (f.phase * 100)) % 5 == 0) {
                for (int i = 0; i < 3; i++) {
                    double a = i * Math.PI / 3 + age * 5 + f.phase;
                    Vec3 arm = right.scale(Math.cos(a) * size * 2.6).add(up.scale(Math.sin(a) * size * 2.6));
                    Draw.line(f.pos.subtract(arm), f.pos.add(arm), tint(0xFFFFFF, alpha), 1.2f);
                }
            }
        }
    }

    private static void disc(Vec3 c, Vec3 right, Vec3 up, double radius, int color) {
        for (int i = 0; i < 12; i += 2) {
            double a = i * Math.PI / 6, b = (i + 1) * Math.PI / 6, d = (i + 2) * Math.PI / 6;
            quad(c, point(c, right, up, Math.cos(a) * radius, Math.sin(a) * radius),
                    point(c, right, up, Math.cos(b) * radius, Math.sin(b) * radius),
                    point(c, right, up, Math.cos(d) * radius, Math.sin(d) * radius), color);
        }
    }

    private static Vec3 ring(Vec3 center, double radius, int i, int parts) {
        double a = Math.PI * 2 * i / parts;
        return center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
    }

    /** A line with a soft glow around it. */
    static void glow(Vec3 a, Vec3 b, double offset, int alpha) {
        // one faint halo only: stacked wide lines showed beads at every joint
        if (alpha / 9 > 1) Draw.line(a, b, Settings.wave(offset, alpha / 9), 5.0f);
        Draw.line(a, b, Settings.wave(offset, alpha), 1.8f);
    }

    static void glowRing(Vec3 center, double radius, double offset, int alpha) {
        for (int i = 0; i < 72; i++) {
            glow(ring(center, radius, i, 72), ring(center, radius, i + 1, 72), offset + i * Math.PI / 36, alpha);
        }
    }

    private static void orb(Vec3 p, double offset, int alpha) {
        for (int i = 0; i < 3; i++) {
            double s = 0.03 + i * 0.015;
            glow(p.add(-s, 0, 0), p.add(s, 0, 0), offset, alpha / (i + 1));
            glow(p.add(0, -s, 0), p.add(0, s, 0), offset, alpha / (i + 1));
            glow(p.add(0, 0, -s), p.add(0, 0, s), offset, alpha / (i + 1));
        }
    }

    /** The target to draw, fading in when it is picked up and out when it is let go. Never through walls. */
    private LivingEntity fadingTarget(Minecraft mc, long now) {
        float step = Math.min(100, now - seenFrame) / 250f;
        seenFrame = now;
        if (target != null && mc.player.hasLineOfSight(target)) {
            if (target != lastSeen) seenLevel = 0;
            lastSeen = target;
            seenLevel = Math.min(1, seenLevel + step);
        } else {
            seenLevel = Math.max(0, seenLevel - step);
            if (lastSeen != null && (seenLevel <= 0 || !lastSeen.isAlive() || !mc.player.hasLineOfSight(lastSeen))) {
                lastSeen = null;
                seenLevel = 0;
            }
        }
        return lastSeen;
    }

    private void render(Minecraft mc) {
        if (mc.player == null) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 pos = mc.player.getPosition(partial);
        long now = System.currentTimeMillis();
        double time = now / 1000.0;
        boolean visible = !mc.options.getCameraType().isFirstPerson() && !mc.player.isInvisible();
        double head = mc.player.isCrouching() ? 1.5 : 1.85;
        double viewYaw = Math.toRadians(mc.player.getViewYRot(partial)), viewPitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(viewYaw), 0, -Math.sin(viewYaw));
        Vec3 up = new Vec3(-Math.sin(viewYaw) * Math.sin(viewPitch), Math.cos(viewPitch), Math.cos(viewYaw) * Math.sin(viewPitch));
        Draw.reset();
        LivingEntity seen = fadingTarget(mc, now);
        Draw.focus = seenLevel;
        effects(mc, partial, now);
        Fx.render(mc, partial, now);
        SkyLyrics.render(mc, partial, now);
        Extra.render(mc, partial, now, seen);
        More.render(mc, partial, now, seen);
        Cosmetics.render(mc, partial, now);
        Combat2.render(mc, partial, now, seen);
        Knife.render(mc, partial, now);
        Astolfo.render(mc, partial, now, seen);
        glowAndGhosts(mc, partial, pos, visible, now);

        if (visible && Draw.show("China Hat")) {
            double radius = 0.65 * Settings.opt("China Hat", "Size"), cover = Settings.opt("China Hat", "Opacity");
            Vec3 base = pos.add(0, head, 0), tip = base.add(0, 0.32 * Settings.opt("China Hat", "Height"), 0);
            for (int i = 0; i < 64; i++) {
                Vec3 a = ring(base, radius, i, 64), b = ring(base, radius, i + 1, 64);
                if (Settings.opt("China Hat", "Style") == 2) {
                    // gradient from the first color at the brim to the second at the tip
                    for (int s = 0; s < 6; s++) {
                        double k0 = s / 6.0, k1 = (s + 1) / 6.0;
                        int mixed = 0;
                        for (int shift = 0; shift <= 16; shift += 8) {
                            int x = (Settings.rgb(0) >> shift) & 255, y = (Settings.rgb(1) >> shift) & 255;
                            mixed |= (int) (x + (y - x) * (k0 + k1) / 2) << shift;
                        }
                        quad(a.add(tip.subtract(a).scale(k0)), b.add(tip.subtract(b).scale(k0)), b.add(tip.subtract(b).scale(k1)),
                                a.add(tip.subtract(a).scale(k1)), tint(mixed, (int) Math.min(255, 165 * cover)));
                    }
                } else quad(tip, a, b, tip, Settings.wave(i * Math.PI / 32, (int) Math.min(255, 130 * cover)));
                Draw.line(a, b, Settings.wave(i * Math.PI / 32, 55), 6.0f);
                Draw.line(a, b, Settings.wave(i * Math.PI / 32, 255), 2.0f);
                // a shimmer ring running down the hat
                double k = (time * 0.45) % 1;
                Draw.line(tip.add(a.subtract(tip).scale(k)), tip.add(b.subtract(tip).scale(k)),
                        tint(0xFFFFFF, (int) (130 * Math.sin(Math.PI * k))), 1.5f);
            }
            Souls.glowDot(tip, right, up, 0.028, Settings.wave(0, 240));
        }
        if (visible && Draw.show("Halo") && Settings.opt("Halo", "Style") == 1) {
            double radius = 0.3 * Settings.opt("Halo", "Size");
            Vec3 c = pos.add(0, head + 0.45 * Settings.opt("Halo", "Height") + Math.sin(time * 2) * 0.03, 0);
            for (int i = 0; i < 64; i++) {
                int solid = Settings.wave(2 + i * Math.PI / 32, 235), soft = Settings.wave(2 + i * Math.PI / 32, 60);
                quad(ring(c, radius - 0.03, i, 64), ring(c, radius + 0.03, i, 64), ring(c, radius + 0.03, i + 1, 64), ring(c, radius - 0.03, i + 1, 64), solid);
                quad(ring(c, radius - 0.075, i, 64), ring(c, radius + 0.075, i, 64), ring(c, radius + 0.075, i + 1, 64), ring(c, radius - 0.075, i + 1, 64), soft);
            }
            for (int i = 0; i < 3; i++) {
                double a = time * 1.8 + i * Math.PI * 2 / 3;
                Souls.glowDot(c.add(Math.cos(a) * radius, 0.02, Math.sin(a) * radius), right, up,
                        0.016 + 0.008 * Math.sin(time * 6 + i * 2), 0xF0FFFFFF);
            }
        }
        if (visible && Draw.show("Wings") && Settings.opt("Wings", "Style") == 2) {
            double yaw = Math.toRadians(mc.player.getPreciseBodyRotation(partial));
            Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
            Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3 root = pos.add(back.scale(0.25)).add(0, head - 0.6, 0);
            double flap = 0.3 + Math.sin(time * 4) * 0.2;
            for (int dir = -1; dir <= 1; dir += 2) {
                Vec3 last = root;
                for (int i = 1; i <= 6; i++) {
                    Vec3 p = root.add(side.scale(dir * i * 0.17)).add(back.scale(i * 0.17 * flap))
                            .add(0, Math.sin(i / 6.0 * Math.PI) * 0.55, 0);
                    Vec3 low = root.add(side.scale(dir * i * 0.1)).add(back.scale(i * 0.1 * flap)).add(0, -0.45, 0);
                    quad(last, p, low, root, Settings.wave(i * 0.5, 55));
                    glow(last, p, i, 255);
                    Vec3 feather = root.add(side.scale(dir * i * 0.1)).add(back.scale(i * 0.1 * flap)).add(0, -0.45, 0);
                    glow(p, feather, i, 190);
                    // second, shorter row of feathers and a light on each tip
                    Vec3 lower = feather.add(side.scale(dir * i * 0.035)).add(0, -0.12 - i * 0.035, 0);
                    quad(feather, lower, low, low, Settings.wave(i * 0.5 + 2, 90));
                    glow(feather, lower, i + 2, 150);
                    Souls.glowDot(p, right, up, 0.014 + i * 0.002, Settings.wave(i, 220));
                    last = p;
                }
            }
        }
        if (visible && Draw.show("Orbit Orbs")) {
            for (int i = 0; i < 4; i++) {
                double a = time * 2 * Settings.opt("Orbit Orbs", "Speed") + i * Math.PI / 2, r = 0.9 * Settings.opt("Orbit Orbs", "Distance");
                for (int k = 9; k >= 1; k--) {
                    double b = a - k * 0.09;
                    Souls.disc(pos.add(Math.cos(b) * r, 1 + Math.sin(b * 2) * 0.3, Math.sin(b) * r), right, up,
                            0.055 * (1 - k / 11.0), Settings.wave(i, 190 - k * 19));
                }
                Vec3 p = pos.add(Math.cos(a) * r, 1 + Math.sin(a * 2) * 0.3, Math.sin(a) * r);
                orb(p, i, 255);
                Souls.glowDot(p, right, up, 0.055, Settings.wave(i, 235));
            }
        }
        if (Draw.show("Foot Aura")) {
            double r = (0.5 + Math.sin(time * 3) * 0.05) * Settings.opt("Foot Aura", "Size");
            Vec3 c = pos.add(0, 0.03, 0);
            for (int i = 1; i <= 4; i++) {
                Souls.disc(c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * (0.4 + i * 0.22), Settings.wave(1 + i * 0.4, 20));
            }
            glowRing(c, r, 1, 190);
            glowRing(c, r * 0.72, 3, 90);
            for (int i = 0; i < 12; i++) {
                double a = time * 0.9 + i * Math.PI / 6;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                glow(c.add(out.scale(r * 1.08)), c.add(out.scale(r * (1.2 + 0.08 * Math.sin(time * 4 + i)))), i * 0.5, 200);
            }
        }

        circles.removeIf(c -> now - c.start() > 900);
        for (Circle c : circles) {
            if (!Draw.show(c.landing() ? "Landing Ripple" : "Jump Circles")) continue;
            double t = Math.min(1, (now - c.start()) / 900.0), grow = 1 - Math.pow(1 - t, 3);
            int alpha = (int) (255 * (1 - t));
            Vec3 at = c.pos().add(0, 0.04, 0);
            grow *= Settings.opt(c.landing() ? "Landing Ripple" : "Jump Circles", "Size");
            for (int i = 0; i < 48; i++) {
                double r = 0.3 + grow * (c.landing() ? 2.0 : 1.3);
                quad(at, ring(at, r, i, 48), ring(at, r, i + 1, 48), at, Settings.wave(i * Math.PI / 24, alpha / 7));
            }
            glowRing(at, 0.3 + grow * (c.landing() ? 2.0 : 1.3), 0, alpha);
            glowRing(at, 0.15 + grow * (c.landing() ? 1.3 : 0.8), 3, alpha / 2);
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI / 5 + t * (c.landing() ? -1.5 : 2.5), r = 0.3 + grow * (c.landing() ? 2.25 : 1.5);
                Souls.glowDot(at.add(Math.cos(a) * r, c.landing() ? Math.sin(Math.PI * t) * 0.25 : t * 0.45, Math.sin(a) * r),
                        right, up, 0.035 * (1 - t), Settings.wave(i * 0.6, alpha));
            }
        }

        if (Draw.show("Trail") && Settings.opt("Trail", "Style") > 1) {
            // style 2: light beams at hip height, style 3: a wide path on the ground
            boolean ground = Settings.opt("Trail", "Style") == 3;
            Vec3 last = pos;
            int i = 0, size = Math.max(1, trail.size());
            for (Vec3 p : trail) {
                Vec3 step = p.subtract(last);
                if (i > 0 && step.horizontalDistanceSqr() > 1.0E-6) {
                    double fade = 1 - i / (double) size;
                    Vec3 across = new Vec3(-step.z, 0, step.x).normalize();
                    if (ground) {
                        Vec3 w = across.scale(0.45), h = new Vec3(0, 0.03, 0);
                        quad(last.add(w).add(h), p.add(w).add(h), p.subtract(w).add(h), last.subtract(w).add(h),
                                Settings.wave(i * 0.1, (int) (170 * fade)));
                    } else {
                        for (int k = -1; k <= 1; k++) {
                            Vec3 shift = across.scale(k * 0.14).add(0, 0.75 - Math.abs(k) * 0.12, 0);
                            Draw.line(last.add(shift), p.add(shift), Settings.wave(i * 0.1 + k, (int) (70 * fade)), (float) (16 * fade));
                            Draw.line(last.add(shift), p.add(shift), Settings.wave(i * 0.1 + k, (int) (230 * fade)), (float) (4 * fade));
                            if (k == 0) Draw.line(last.add(shift), p.add(shift), tint(0xFFFFFF, (int) (220 * fade)), 2.0f);
                        }
                    }
                }
                last = p;
                i++;
            }
        } else if (Draw.show("Trail")) {
            // one smooth fading ribbon instead of separate lines
            Vec3 last = pos;
            int i = 0, size = Math.max(1, trail.size());
            for (Vec3 p : trail) {
                if (i > 0) {
                    int alpha = (int) (130 * (1 - i / (double) size));
                    // the ribbon gets narrower towards its end
                    double h0 = 0.35 * (1 - (i - 1) / (double) size), h1 = 0.35 * (1 - i / (double) size);
                    quad(last.add(0, 0.6 - h0, 0), p.add(0, 0.6 - h1, 0), p.add(0, 0.6 + h1, 0), last.add(0, 0.6 + h0, 0), Settings.wave(i * 0.15, alpha));
                    Draw.line(last.add(0, 0.6 + h0, 0), p.add(0, 0.6 + h1, 0), Settings.wave(i * 0.15, alpha), 1.5f);
                    Draw.line(last.add(0, 0.6 - h0, 0), p.add(0, 0.6 - h1, 0), Settings.wave(i * 0.15, alpha), 1.5f);
                    Draw.line(last.add(0, 0.6, 0), p.add(0, 0.6, 0), tint(0xFFFFFF, alpha), 2.0f);
                    last = p;
                }
                i++;
            }
        }

        // Line of sight only, so nothing shows through walls
        boolean esp = seen != null && Draw.aim("Target ESP");
        if (esp && Settings.opt("Target ESP", "Style") == 1) {
            marker(mc, seen, partial, time);
        } else if (esp) {
            Vec3 base = seen.getPosition(partial);
            for (int k = 0; k < 3; k++) {
                for (int i = 0; i < 14; i++) {
                    double a = time * 4 - i * 0.12 + k * Math.PI * 2 / 3, b = a - 0.12;
                    double y = seen.getBbHeight() * (Math.sin(time * 2 + k) + 1) / 2;
                    glow(base.add(Math.cos(a) * 0.7, y, Math.sin(a) * 0.7),
                            base.add(Math.cos(b) * 0.7, y, Math.sin(b) * 0.7), k * 2, 255 - i * 17);
                    if (i == 0) Souls.glowDot(base.add(Math.cos(a) * 0.7, y, Math.sin(a) * 0.7), right, up, 0.055, Settings.wave(k * 2, 240));
                }
            }
        }
        Draw.reset();
    }

    private void glowAndGhosts(Minecraft mc, float partial, Vec3 pos, boolean visible, long now) {
        double yaw = Math.toRadians(mc.player.getViewYRot(partial)), pitch = Math.toRadians(mc.player.getViewXRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = new Vec3(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        if (Draw.show("Player Glow")) {
            Vec3 eye = mc.player.getEyePosition(partial);
            for (var other : mc.level.players()) {
                boolean self = other == mc.player;
                // never through walls and never for invisible players
                if (other.isInvisible() || (self ? !visible : !mc.player.hasLineOfSight(other))) continue;
                Vec3 center = other.getPosition(partial).add(0, 0.95, 0);
                // behind the body, so only the rim around it shows
                Vec3 behind = center.add(center.subtract(eye).normalize().scale(0.5));
                for (int i = 0; i < 6; i++) {
                    double breathe = 1 + 0.04 * Math.sin(now / 450.0);
                    ellipse(behind, right, up, (0.42 + i * 0.09) * breathe, (1.1 + i * 0.07) * breathe,
                            tint(i < 2 ? 0xFFFFFF : Settings.wave(i * 0.4, 255), 24 - i * 2));
                }
            }
        }
        if (visible && Draw.show("Ghost Trail")) {
            for (Ghost gh : ghosts) {
                if (gh.pos().distanceTo(pos) < 0.5) continue;
                int alpha = (int) Math.max(0, 110 * (1 - (now - gh.start()) / 700.0));
                int color = tint(Settings.wave((now - gh.start()) / 200.0, 255), alpha);
                Vec3 base = gh.pos();
                block(base.add(0, 1.65, 0), right, 0.22, 0.22, color);
                block(base.add(0, 1.07, 0), right, 0.36, 0.35, color);
                block(base.add(0, 0.36, 0), right, 0.23, 0.36, color);
                Vec3 x = right.scale(0.36), top = base.add(0, 1.42, 0), low = base.add(0, 0.72, 0);
                Draw.line(top.subtract(x), top.add(x), tint(0xFFFFFF, alpha), 1.5f);
                Draw.line(top.add(x), low.add(x), tint(0xFFFFFF, alpha), 1.5f);
                Draw.line(top.subtract(x), low.subtract(x), tint(0xFFFFFF, alpha), 1.5f);
            }
        }
    }

    private static void block(Vec3 c, Vec3 right, double hx, double hy, int color) {
        Vec3 x = right.scale(hx);
        quad(c.subtract(x).add(0, -hy, 0), c.add(x).add(0, -hy, 0), c.add(x).add(0, hy, 0), c.subtract(x).add(0, hy, 0), color);
    }

    private static void ellipse(Vec3 c, Vec3 right, Vec3 up, double rx, double ry, int color) {
        for (int i = 0; i < 32; i += 2) {
            double a = i * Math.PI / 16, b = (i + 1) * Math.PI / 16, d = (i + 2) * Math.PI / 16;
            quad(c, point(c, right, up, Math.cos(a) * rx, Math.sin(a) * ry), point(c, right, up, Math.cos(b) * rx, Math.sin(b) * ry),
                    point(c, right, up, Math.cos(d) * rx, Math.sin(d) * ry), color);
        }
    }

    private static final int PANEL = 0xD0101014, MUTED = 0xFF9A9A9A;

    /** Extra scale of the screen that is drawing right now (the menu has its own size). */
    static float ui = 1;

    /** Filled rectangle with smooth corners, drawn in real screen pixels. */
    static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        color = Draw.fade(color);
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        float scale = (float) Minecraft.getInstance().getWindow().getGuiScale() * ui;
        int px = Math.round(x * scale), py = Math.round(y * scale), pw = Math.round(w * scale), ph = Math.round(h * scale);
        int r = Math.min(Math.round(6 * scale), Math.min(pw, ph) / 2);
        g.pose().pushMatrix();
        g.pose().scale(1 / scale);
        g.fill(px, py + r, px + pw, py + ph - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5, inset = r - Math.sqrt(r * r - dy * dy);
            int full = (int) Math.ceil(inset);
            int soft = tint(color, (int) ((color >>> 24) * (full - inset)));
            for (int row : new int[]{py + i, py + ph - 1 - i}) {
                g.fill(px + full, row, px + pw - full, row + 1, color);
                if (full > 0 && (soft >>> 24) > 0) {
                    g.fill(px + full - 1, row, px + full, row + 1, soft);
                    g.fill(px + pw - full, row, px + pw - full + 1, row + 1, soft);
                }
            }
        }
        g.pose().popMatrix();
    }

    /** Rounds something already drawn (like a color gradient) by painting its corners over. */
    static void maskCorners(GuiGraphicsExtractor g, int x, int y, int w, int h, int background) {
        float scale = (float) Minecraft.getInstance().getWindow().getGuiScale() * ui;
        int px = Math.round(x * scale), py = Math.round(y * scale), pw = Math.round(w * scale), ph = Math.round(h * scale);
        int r = Math.min(Math.round(6 * scale), Math.min(pw, ph) / 2);
        g.pose().pushMatrix();
        g.pose().scale(1 / scale);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int cut = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            for (int row : new int[]{py + i, py + ph - 1 - i}) {
                g.fill(px, row, px + cut, row + 1, background);
                g.fill(px + pw - cut, row, px + pw, row + 1, background);
            }
        }
        g.pose().popMatrix();
    }

    /** HUD background with a soft shadow. */
    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        round(g, x - 3, y - 1, w + 6, h + 6, 0x14000000);
        round(g, x - 2, y - 1, w + 4, h + 4, 0x24000000);
        round(g, x - 1, y, w + 2, h + 2, 0x38000000);
        round(g, x, y, w, h, PANEL);
        // a light top edge and a colored line at the bottom that runs through your two colors
        Draw.fill(g, x + 6, y, x + w - 6, y + 1, 0x24FFFFFF);
        for (int k = 0; k < 5; k++) Draw.fill(g, x + 5, y + 1 + k, x + w - 5, y + 2 + k, ((11 - k * 2) << 24) | 0xFFFFFF);
        int inner = w - 12;
        for (int i = 0; i < inner; i += 4) {
            Draw.fill(g, x + 6 + i, y + h - 1, x + 6 + Math.min(inner, i + 4), y + h, Settings.wave(x / 60.0 + i / 40.0, (int) (40 + 190 * Math.sin(Math.PI * i / Math.max(1, inner)))));
        }
    }

    /** Green when full, yellow in the middle, red when low. */
    static int healthColor(double fraction) {
        return 0xFF000000 | java.awt.Color.HSBtoRGB((float) (Math.max(0, Math.min(1, fraction)) * 0.33), 0.72f, 1f);
    }

    /** Per widget: when it appeared and when it was last drawn, for the slide-in. */
    private static final java.util.Map<String, long[]> SHOWN = new java.util.HashMap<>();

    /** Default rectangle (x, y, width, height) of every HUD widget drawn in the last frame. */
    static final java.util.Map<String, int[]> WIDGETS = new java.util.LinkedHashMap<>();

    private static float before = 1;

    static void begin(GuiGraphicsExtractor g, String id, int x, int y, int w, int h) {
        WIDGETS.put(id, new int[]{x, y, w, h});
        long now = System.currentTimeMillis();
        long[] seen = SHOWN.computeIfAbsent(id, key -> new long[]{now, now});
        if (now - seen[1] > 250) seen[0] = now;
        seen[1] = now;
        before = Draw.alpha;
        Draw.alpha *= (float) Math.min(1, (now - seen[0]) / 260.0);
        double left = Math.pow(1 - Math.min(1, (now - seen[0]) / 260.0), 3);
        // widgets glide in from the nearer side of the screen
        float slide = (float) (left * (x < g.guiWidth() / 2 ? -24 : 24));
        g.pose().pushMatrix();
        g.pose().translate((float) Settings.number("hud." + id + ".x", 0) + slide, (float) Settings.number("hud." + id + ".y", 0));
    }

    static void end(GuiGraphicsExtractor g) {
        g.pose().popMatrix();
        Draw.alpha = before;
    }

    /** A small panel with an accent dot; returns the x position for the next one. */
    private int label(GuiGraphicsExtractor g, String text, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.font.width(text) + 18;
        panel(g, x, y, w, 14);
        round(g, x + 4, y + 4, 6, 6, Settings.wave(x / 60.0, 255));
        Draw.text(g, text, x + 13, y + 3, 0xFFFFFFFF, false);
        return x + w + 3;
    }

    /** Like label, but the dot shows a status color. */
    private int status(GuiGraphicsExtractor g, String text, int x, int y, double quality) {
        int next = label(g, text, x, y);
        round(g, x + 4, y + 4, 6, 6, healthColor(quality));
        return next;
    }

    private final java.util.Map<String, Float> pressed = new java.util.HashMap<>();

    private void key(GuiGraphicsExtractor g, String name, int x, int y, int w, boolean down) {
        Minecraft mc = Minecraft.getInstance();
        // lights up at once and fades out softly
        float glow = down ? 1f : Math.max(0f, pressed.getOrDefault(name, 0f) - 0.08f);
        pressed.put(name, glow);
        round(g, x, y, w, 18, PANEL);
        if (glow > 0.02f) round(g, x, y, w, 18, Settings.wave(x / 30.0, (int) (220 * glow)));
        Draw.text(g, name, x + (w - mc.font.width(name)) / 2, y + 5, glow > 0.5f ? 0xFF101010 : 0xFFFFFFFF, false);
    }

    private final java.util.Map<Integer, Integer> longestEffect = new java.util.HashMap<>();

    private void potions(GuiGraphicsExtractor g, int y) {
        Minecraft mc = Minecraft.getInstance();
        var active = new ArrayList<>(mc.player.getActiveEffects());
        if (active.isEmpty()) longestEffect.clear();
        if (active.isEmpty() && !HudEditorScreen.open) return;
        begin(g, "Potions", 5, y, 130, 18 + Math.max(1, active.size()) * 11);
        panel(g, 5, y, 130, 18 + Math.max(1, active.size()) * 11);
        Draw.text(g, "Potions", 11, y + 5, 0xFFFFFFFF, false);
        int ly = y + 17;
        for (var effect : active) {
            String name = effect.getEffect().value().getDisplayName().getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            int seconds = effect.getDuration() / 20;
            String left = effect.isInfiniteDuration() ? "**:**" : String.format("%d:%02d", seconds / 60, seconds % 60);
            round(g, 11, ly + 1, 5, 5, 0xFF000000 | effect.getEffect().value().getColor());
            Draw.text(g, mc.font.plainSubstrByWidth(name, 80), 20, ly, 0xFFFFFFFF, false);
            boolean ending = !effect.isInfiniteDuration() && seconds < 10;
            Draw.text(g, left, 129 - mc.font.width(left), ly,
                    ending && System.currentTimeMillis() / 250 % 2 == 0 ? 0xFFFF5060 : MUTED, false);
            // remember the longest time seen, so the bar starts full
            int id = effect.getEffect().value().hashCode();
            int longest = longestEffect.merge(id, effect.getDuration(), Math::max);
            if (!effect.isInfiniteDuration() && longest > 0) {
                Draw.fill(g, 20, ly + 9, 20 + (int) (109.0 * effect.getDuration() / longest), ly + 10,
                        0x90000000 | (effect.getEffect().value().getColor() & 0xFFFFFF));
            }
            ly += 11;
        }
        end(g);
    }

    private void inventory(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        int x = g.guiWidth() - 157, y = g.guiHeight() - 108;
        begin(g, "Inventory", x, y, 152, 68);
        panel(g, x, y, 152, 68);
        Draw.text(g, "Inventory", x + 6, y + 5, 0xFFFFFFFF, false);
        for (int i = 0; i < 27; i++) {
            var stack = mc.player.getInventory().getItem(i + 9);
            int sx = x + 4 + (i % 9) * 16, sy = y + 17 + (i / 9) * 16;
            Draw.fill(g, sx, sy, sx + 15, sy + 15, 0x22FFFFFF);
            if (stack.isEmpty()) continue;
            g.item(stack, sx, sy);
            g.itemDecorations(mc.font, stack, sx, sy);
        }
        end(g);
    }

    private void armor(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int x = g.guiWidth() / 2 + 96, y = g.guiHeight() - 22, i = 0;
        begin(g, "Armor HUD", x, y, 83, 20);
        for (EquipmentSlot slot : slots) {
            var stack = mc.player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            panel(g, x + i * 21, y, 20, 20);
            g.item(stack, x + i * 21 + 2, y + 2);
            g.itemDecorations(mc.font, stack, x + i * 21 + 2, y + 2);
            if (stack.isDamageableItem()) {
                double rest = 1 - stack.getDamageValue() / (double) stack.getMaxDamage();
                Draw.fill(g, x + i * 21 + 2, y - 3, x + i * 21 + 18, y - 1, 0x80000000);
                Draw.fill(g, x + i * 21 + 2, y - 3, x + i * 21 + 2 + (int) (16 * rest), y - 1, healthColor(rest));
            }
            i++;
        }
        end(g);
    }

    private void compass(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        int cx = g.guiWidth() / 2;
        begin(g, "Compass", cx - 70, 4, 140, 18);
        panel(g, cx - 70, 4, 140, 16);
        for (int i = 0; i < 8; i++) {
            double diff = Math.IEEEremainder(i * 45 - mc.player.getYRot(), 360);
            int x = cx + (int) diff;
            if (Math.abs(diff) > 60) continue;
            Draw.text(g, names[i], x - mc.font.width(names[i]) / 2, 8, i % 2 == 0 ? 0xFFFFFFFF : MUTED, false);
        }
        for (int degree = 0; degree < 360; degree += 15) {
            double diff = Math.IEEEremainder(degree - mc.player.getYRot(), 360);
            if (degree % 45 != 0 && Math.abs(diff) <= 64) Draw.fill(g, cx + (int) diff, 10, cx + (int) diff + 1, 13, 0x60FFFFFF);
        }
        Draw.fill(g, cx, 18, cx + 1, 22, Settings.wave(0, 255));
        String degrees = Math.floorMod(Math.round(mc.player.getYRot()) + 180, 360) + "\u00b0";
        Draw.text(g, degrees, cx - mc.font.width(degrees) / 2, 23, 0xFFFFFFFF, true);
        end(g);
    }

    private void nowPlaying(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        long total = Lyrics.lines.isEmpty() ? 1 : Lyrics.lines.get(Lyrics.lines.size() - 1).time() + 5000;
        long pos = Lyrics.lines.isEmpty() ? 0 : Math.min(Lyrics.position(), total);
        int w = 160, x = (g.guiWidth() - w) / 2, y = 26;
        begin(g, "Now Playing", x, y, w, 22);
        panel(g, x, y, w, 22);
        String name = mc.font.plainSubstrByWidth(Lyrics.title, w - 12);
        Draw.text(g, name, x + (w - mc.font.width(name)) / 2, y + 5, 0xFFFFFFFF, false);
        round(g, x + 6, y + 16, w - 12, 3, 0xFF333333);
        round(g, x + 6, y + 16, (int) ((w - 12) * pos / Math.max(1, total)), 3, Settings.wave(0, 255));
        int knob = x + 6 + (int) ((w - 14) * pos / Math.max(1, total));
        round(g, knob - 1, y + 14, 6, 6, 0xFFFFFFFF);
        String from = String.format("%d:%02d", pos / 60000, pos / 1000 % 60), to = String.format("%d:%02d", total / 60000, total / 1000 % 60);
        Draw.text(g, from, x + 4, y + 25, MUTED, true);
        Draw.text(g, to, x + w - 4 - mc.font.width(to), y + 25, MUTED, true);
        end(g);
    }

    private float shownHealth = 1;
    private LivingEntity shownLast;

    private void targetHud(GuiGraphicsExtractor g, LivingEntity shown, int ty, long now) {
        Minecraft mc = Minecraft.getInstance();
        int x = 5;
        float health = Math.max(0, Math.min(1, shown.getHealth() / shown.getMaxHealth()));
        if (shown != shownLast) shownHealth = health;
        shownLast = shown;
        shownHealth += (health - shownHealth) * 0.08f;
        String name = shown.getName().getString();
        int w = Math.max(130, mc.font.width(name) + 50);
        boolean hurt = now - hitAt < 250;
        panel(g, x, ty, w, 38);
        if (shown instanceof AbstractClientPlayer player) {
            // the face of the skin, including the hat layer
            PlayerFaceExtractor.extractRenderState(g, player.getSkin(), x + 4, ty + 4, 30);
        } else {
            // mobs have no player skin
            round(g, x + 4, ty + 4, 30, 30, 0xFF303030);
            String initial = name.substring(0, Math.min(1, name.length()));
            Draw.text(g, initial, x + 19 - mc.font.width(initial) / 2, ty + 15, 0xFFFFFFFF, false);
        }
        if (hurt) Draw.fill(g, x + 4, ty + 4, x + 34, ty + 34, 0x70FF2040);
        Draw.text(g, name, x + 40, ty + 6, 0xFFFFFFFF, false);
        Draw.text(g, (int) Math.ceil(shown.getHealth()) + " HP", x + 40, ty + 17, MUTED, false);
        String percent = Math.round(health * 100) + "%";
        Draw.text(g, percent, x + w - 6 - mc.font.width(percent), ty + 17, healthColor(health), false);
        int bar = w - 46;
        round(g, x + 40, ty + 29, bar, 5, 0xFF333333);
        // the pale part slowly follows and shows the damage you just did
        round(g, x + 40, ty + 29, (int) (bar * Math.max(health, shownHealth)), 5, 0x90FFFFFF);
        round(g, x + 40, ty + 29, (int) (bar * health), 5, healthColor(health));
    }

    private void hotkeys(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        String[] names = {"Menu", "Lyrics Play", "Lyrics Restart"};
        int x = g.guiWidth() - 135, y = 60, h = 18 + keys.size() * 11;
        begin(g, "Hotkeys", x, y, 130, h);
        panel(g, x, y, 130, h);
        Draw.text(g, "Hotkeys", x + 6, y + 5, 0xFFFFFFFF, false);
        for (int i = 0; i < keys.size(); i++) {
            String key = mc.font.plainSubstrByWidth(keys.get(i).getTranslatedKeyMessage().getString(), 45);
            Draw.text(g, names[i], x + 6, y + 17 + i * 11, 0xFFFFFFFF, false);
            round(g, x + 121 - mc.font.width(key), y + 15 + i * 11, mc.font.width(key) + 6, 11, 0xFF2C2C34);
            Draw.text(g, key, x + 124 - mc.font.width(key), y + 17 + i * 11, 0xFFFFFFFF, false);
        }
        end(g);
    }

    /** Hotbar items that are on cooldown right now. */
    private void cooldowns(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        var lines = new java.util.LinkedHashMap<String, Integer>();
        for (int i = 0; i < 9; i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            float left = mc.player.getCooldowns().getCooldownPercent(stack, 0);
            if (left > 0) lines.put(stack.getHoverName().getString(), (int) Math.ceil(left * 100));
        }
        if (lines.isEmpty() && !HudEditorScreen.open) return;
        int x = g.guiWidth() - 135, y = 118, h = 18 + Math.max(1, lines.size()) * 11;
        begin(g, "Cooldowns", x, y, 130, h);
        panel(g, x, y, 130, h);
        Draw.text(g, "Cooldowns", x + 6, y + 5, 0xFFFFFFFF, false);
        int ly = y + 17;
        for (var line : lines.entrySet()) {
            String left = line.getValue() + "%";
            Draw.text(g, mc.font.plainSubstrByWidth(line.getKey(), 90), x + 6, ly, 0xFFFFFFFF, false);
            Draw.text(g, left, x + 124 - mc.font.width(left), ly, MUTED, false);
            Draw.fill(g, x + 6, ly + 9, x + 6 + 118 * line.getValue() / 100, ly + 10, Settings.wave(ly / 20.0, 220));
            ly += 11;
        }
        end(g);
    }

    private void hud(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        WIDGETS.clear();
        Draw.reset();
        long now = System.currentTimeMillis();
        boolean attacking = mc.options.keyAttack.isDown();
        if (attacking && !wasAttacking) clicks.add(now);
        wasAttacking = attacking;
        clicks.removeIf(t -> now - t > 1000);
        boolean using = mc.options.keyUse.isDown();
        if (using && !wasUsing) rightClicks.add(now);
        wasUsing = using;
        rightClicks.removeIf(t -> now - t > 1000);

        int y = 5;
        if (Draw.show("Top Bar") && Settings.opt("Top Bar", "Style") == 2) {
            var server = mc.getCurrentServer();
            String[] parts = {"* " + mc.getUser().getName(), server == null ? "Singleplayer" : server.ip,
                    mc.getFps() + " FPS", java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))};
            int total = 6;
            for (String part : parts) total += mc.font.width(part) + 12;
            begin(g, "Top Bar", 5, y, total, 16);
            panel(g, 5, y, total, 16);
            int x = 11;
            for (int i = 0; i < parts.length; i++) {
                Draw.text(g, parts[i], x, y + 4, i == 0 ? Settings.wave(0, 255) : 0xFFFFFFFF, false);
                x += mc.font.width(parts[i]) + 12;
                if (i < parts.length - 1) Draw.fill(g, x - 7, y + 4, x - 6, y + 12, 0x60FFFFFF);
            }
            y += 19;
            end(g);
        } else if (Draw.show("Top Bar")) {
            begin(g, "Top Bar", 5, y, 230, 31);
            int x = label(g, "Snow Visuals", 5, y);
            x = label(g, mc.getUser().getName(), x, y);
            x = status(g, mc.getFps() + " FPS", x, y, (mc.getFps() - 20) / 100.0);
            label(g, mc.getSingleplayerServer() != null ? "Singleplayer" : "Multiplayer", x, y);
            y += 17;
            var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
            Runtime runtime = Runtime.getRuntime();
            x = status(g, (info == null ? 0 : info.getLatency()) + " ms", 5, y, 1 - (info == null ? 0 : info.getLatency()) / 250.0);
            long ram = (runtime.totalMemory() - runtime.freeMemory()) * 100 / runtime.maxMemory();
            status(g, "RAM " + ram + "%", x, y, (100 - ram) / 60.0);
            y += 17;
            end(g);
        }
        if (Draw.show("Clock")) {
            begin(g, "Clock", 5, y, 66, 14);
            label(g, java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")), 5, y);
            end(g);
            y += Math.round(17 * Draw.level("Clock"));
        }
        if (Draw.show("CPS")) {
            begin(g, "CPS", 5, y, 70, 14);
            label(g, clicks.size() + " | " + rightClicks.size() + " CPS", 5, y);
            end(g);
            y += Math.round(17 * Draw.level("CPS"));
        }
        if (Draw.show("Target HUD")) {
            LivingEntity shown = lastSeen != null ? lastSeen : HudEditorScreen.open ? mc.player : null;
            if (shown != null) {
                if (shown == lastSeen) Draw.alpha *= seenLevel;
                begin(g, "Target HUD", 5, y + 2, 130, 38);
                targetHud(g, shown, y + 2, now);
                end(g);
            }
            y += Math.round(42 * Draw.level("Target HUD"));
        }
        if (Draw.show("Potions")) potions(g, y + 3);
        if (Draw.show("Info Bar")) {
            Vec3 v = mc.player.getDeltaMovement();
            begin(g, "Info Bar", 5, g.guiHeight() - 19, 200, 14);
            int x = label(g, String.format("%.1f BPS", Math.hypot(v.x, v.z) * 20), 5, g.guiHeight() - 19);
            x = label(g, mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ(), x, g.guiHeight() - 19);
            label(g, new String[]{"S", "W", "N", "E"}[Math.floorMod(Math.round(mc.player.getYRot() / 90), 4)], x, g.guiHeight() - 19);
            end(g);
        }
        if (Draw.show("Inventory")) inventory(g);

        if (Draw.show("Keystrokes")) {
            int x = 5, k = g.guiHeight() - 110;
            begin(g, "Keystrokes", x, k, 58, 78);
            key(g, "W", x + 20, k, 18, mc.options.keyUp.isDown());
            key(g, "A", x, k + 20, 18, mc.options.keyLeft.isDown());
            key(g, "S", x + 20, k + 20, 18, mc.options.keyDown.isDown());
            key(g, "D", x + 40, k + 20, 18, mc.options.keyRight.isDown());
            key(g, "SPACE", x, k + 40, 58, mc.options.keyJump.isDown());
            key(g, "LMB", x, k + 60, 28, mc.options.keyAttack.isDown());
            key(g, "RMB", x + 30, k + 60, 28, mc.options.keyUse.isDown());
            end(g);
        }
        if (Draw.show("Module List")) {
            var names = new ArrayList<String>();
            for (int c = 0; c < Settings.MODULES.length; c++) {
                if (Settings.isHud(c)) continue;
                for (String name : Settings.MODULES[c]) if (Draw.level(name) > 0) names.add(name);
            }
            names.sort((p, q) -> mc.font.width(q) - mc.font.width(p));
            int ly = 5;
            begin(g, "Module List", g.guiWidth() - 100, 5, 95, Math.max(12, names.size() * 11));
            float list = Draw.alpha;
            for (String name : names) {
                float level = Draw.level(name);
                Draw.alpha = list * level;
                int slide = Math.round((1 - level) * 30);
                int left = g.guiWidth() - mc.font.width(name) - 9 + slide, edge = g.guiWidth() - 5 + slide;
                Draw.fill(g, left, ly, edge, ly + 11, 0x80000000);
                Draw.text(g, name, left + 2, ly + 2, Settings.wave(ly / 30.0, 255), true);
                Draw.fill(g, edge, ly, edge + 2, ly + 11, Settings.wave(ly / 30.0, 255));
                Draw.fill(g, left - 1, ly, left, ly + 11, Settings.wave(ly / 30.0, 120));
                ly += Math.round(11 * level);
            }
            end(g);
        }
        if (Draw.show("Armor HUD")) armor(g);
        if (Draw.show("Compass")) compass(g);
        if (Draw.show("Now Playing") && (!Lyrics.lines.isEmpty() || HudEditorScreen.open)) nowPlaying(g);
        if (Draw.show("Hotkeys")) hotkeys(g);
        if (Draw.show("Cooldowns")) cooldowns(g);
        Extra.hud(mc, g, now);
        More.hud(mc, g, now);
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        if (Draw.show("Crosshair") && mc.options.getCameraType().isFirstPerson()) {
            double radius = 8 + 4 * Math.max(0, 1 - (now - hitAt) / 180.0);
            Draw.fill(g, cx, cy, cx + 1, cy + 1, 0xFFFFFFFF);
            for (int i = 0; i < 32; i++) {
                int x = cx + (int) Math.round(Math.cos(i * Math.PI / 16) * radius);
                int py = cy + (int) Math.round(Math.sin(i * Math.PI / 16) * radius);
                Draw.fill(g, x, py, x + 1, py + 1, Settings.wave(i * Math.PI / 16, 255));
            }
        }
        if (Draw.show("Hit Marker") && now - hitAt < 250) {
            // jumps outwards and settles back
            int pop = (int) (3 * Math.max(0, 1 - (now - hitAt) / 120.0));
            for (int i = 4 + pop; i < 9 + pop; i++) {
                for (int dx = -1; dx <= 1; dx += 2) {
                    for (int dy = -1; dy <= 1; dy += 2) Draw.fill(g, cx + dx * i, cy + dy * i, cx + dx * i + 2, cy + dy * i + 2, Settings.wave(i * 0.3, (int) (255 - (now - hitAt))));
                }
            }
        }
        Draw.reset();
    }
}
