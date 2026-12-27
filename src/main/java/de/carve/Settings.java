package de.carve;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Settings {
    public static final String[] CATEGORIES = {"Cosmetics", "Auras", "Movement", "Target", "Hits & Kills", "World", "Sky",
            "HUD", "Info"};
    public static final String[][] MODULES = {
            {"China Hat", "Halo", "Wings", "Astolfo Wings", "Crown", "Devil Horns", "Cat Ears", "Butterfly Knife", "Hand Position", "Glass Body",
                    "Player Glow", "Hide Armor", "Ghost Pet", "Plane Mount", "Coins"},
            {"Orbit Orbs", "Foot Aura", "Spiral Aura", "Atom Rings", "Saturn Ring", "Orbit Hearts", "Flame Aura",
                    "Lightning Aura", "Rune Circle", "Floating Swords", "Shield Dome", "Pulse Waves", "Sparkles",
                    "Butterflies", "Snow Cloud", "Music Notes"},
            {"Trail", "Dash Trail", "Projectile Trails", "Ghost Trail", "Breadcrumbs", "Footsteps", "Jump Circles", "Landing Ripple"},
            {"Target ESP", "Diamond ESP", "Target HUD", "Jello Circle", "Ghost Souls", "Target Crystals", "Target Chains",
                    "Target Arrow", "Fire Rings", "Name Tags"},
            {"Hit Slash", "Hit Stars", "Hit Sound", "Hit Marker", "Hit Ring", "Damage Numbers", "Hit Cubes",
                    "Combo Counter", "Hit Sparks", "Hit Shards", "Kill Hearts", "Kill Beam", "Kill Lightning",
                    "Soul Rise", "Kill Fireworks", "Dust Kill", "Ragdoll"},
            {"Snow Particles", "Fireflies", "Sakura Petals", "Block Outline", "Rain", "Rain Ripples", "Wet Floor",
                    "Glow Particles", "Bubbles", "Heart Particles", "Falling Leaves", "Wind Streaks",
                    "Dandelion Seeds", "Ground Mist", "Line Glyphs", "Cube Particles", "Item Physics"},
            {"Sky Lyrics", "Custom Time", "Aurora", "Starfield", "Shooting Stars", "Sky Lanterns", "Sky Ring", "Sky Color",
                    "Constellations", "Big Moon", "Galaxy", "Nebula", "Planets", "Comet", "Black Hole"},
            {"Top Bar", "Potions", "Inventory", "Info Bar", "Keystrokes", "CPS", "Clock", "Crosshair", "Module List",
                    "Armor HUD", "Compass", "Now Playing", "Hotkeys", "Cooldowns", "Dynamic Island", "Radar",
                    "Totem Counter", "Speed Graph", "Low HP Vignette", "Health Ring", "Speed Lines", "Aspect Ratio"},
            {"Coords", "Direction", "Health", "Food", "Armor Points", "Held Item", "Players Online", "Date",
                    "Session Info", "Client Menu"}};

    /** Categories that only hold screen widgets; the Module List leaves them out. */
    static boolean isHud(int category) {
        return CATEGORIES[category].equals("HUD") || CATEGORIES[category].equals("Info");
    }

    private static final java.util.Set<String> OFF_BY_DEFAULT = java.util.Set.of(
            "Halo", "Wings", "Orbit Orbs", "Trail", "Foot Aura",
            "Keystrokes", "CPS", "Clock", "Crosshair", "Module List",
            "Crown", "Spiral Aura", "Atom Rings", "Sparkles", "Butterflies", "Footsteps",
            "Hit Ring", "Damage Numbers", "Kill Beam", "Fireflies", "Sakura Petals", "Block Outline",
            "Aurora", "Starfield", "Shooting Stars", "Sky Lanterns", "Sky Ring",
            "Armor HUD", "Compass", "Now Playing",
            "Glass Body", "Rain", "Rain Ripples", "Sky Color",
            "Wet Floor", "Glow Particles",
            "Player Glow", "Ghost Trail", "Hide Armor", "Hotkeys", "Cooldowns",
            "Devil Horns", "Saturn Ring", "Orbit Hearts", "Snow Cloud", "Breadcrumbs", "Jello Circle", "Ghost Souls",
            "Target Crystals", "Hit Cubes", "Kill Lightning", "Combo Counter", "Bubbles", "Heart Particles",
            "Constellations", "Big Moon", "Dynamic Island", "Radar", "Totem Counter", "Session Info", "Speed Graph",
            "Low HP Vignette", "Music Notes", "Shield Dome", "Pulse Waves", "Hit Sparks", "Falling Leaves", "Galaxy",
            "Coords", "Direction", "Health", "Food", "Armor Points", "Held Item", "Players Online", "Date",
            "Flame Aura", "Lightning Aura", "Rune Circle", "Floating Swords", "Cat Ears", "Ghost Pet",
            "Hit Shards", "Target Chains", "Target Arrow", "Soul Rise", "Kill Fireworks",
            "Wind Streaks", "Dandelion Seeds", "Ground Mist", "Nebula", "Planets", "Comet", "Black Hole",
            "Health Ring", "Speed Lines",
            "Plane Mount", "Coins", "Butterfly Knife", "Fire Rings", "Name Tags",
            "Astolfo Wings", "Line Glyphs", "Cube Particles", "Dash Trail", "Diamond ESP", "Dust Kill", "Ragdoll",
            "Projectile Trails", "Custom Time", "Aspect Ratio", "Item Physics", "Hand Position");

    record Opt(String label, int def, int min, int max, int step, String unit) {}

    private static Opt pct(String label) { return new Opt(label, 100, 25, 200, 25, "%"); }

    static final java.util.Map<String, java.util.List<Opt>> OPTIONS = java.util.Map.ofEntries(
            opts("Aurora", pct("Brightness"), pct("Height"), new Opt("Gaps", 100, 0, 200, 25, "%"), new Opt("Speed", 100, 0, 300, 25, "%"),
                    new Opt("Bands", 3, 1, 4, 1, ""), pct("Quality")),
            opts("China Hat", pct("Size"), pct("Height"), pct("Opacity"), new Opt("Style", 1, 1, 2, 1, "")),
            opts("Coins", new Opt("Coin", 0, 0, 3, 1, ""), new Opt("Place", 1, 1, 2, 1, ""),
                    new Opt("Side", 1, 1, 2, 1, ""), pct("Size")),
            opts("Wings", new Opt("Style", 1, 1, 2, 1, ""), pct("Size")),
            opts("Devil Horns", new Opt("Style", 1, 1, 2, 1, "")),
            opts("Top Bar", new Opt("Style", 1, 1, 2, 1, "")),
            opts("Butterfly Knife", pct("Size"), new Opt("Side", 100, 50, 150, 10, "%"), new Opt("Height", 100, 50, 150, 10, "%")),
            opts("Halo", pct("Size"), pct("Height"), new Opt("Style", 1, 1, 2, 1, "")),
            opts("Glass Body", pct("Opacity"), new Opt("Color", 1, 1, 2, 1, "")),
            opts("Target ESP", new Opt("Style", 1, 1, 2, 1, ""), new Opt("Color", 1, 1, 2, 1, ""), pct("Size")),
            opts("Wet Floor", pct("Reflection"), pct("Puddles")),
            opts("Glow Particles", pct("Amount")),
            opts("Rain", pct("Amount"), pct("Speed"), pct("Length")),
            opts("Rain Ripples", pct("Amount"), pct("Size")),
            opts("Sky Color", pct("Strength"), new Opt("Style", 1, 1, 7, 1, "")),
            opts("Sky Lyrics", new Opt("Glow", 100, 0, 200, 25, "%"), new Opt("Slant", 0, 0, 200, 25, "%")),
            opts("Snow Particles", pct("Amount"), pct("Size")),
            opts("Fireflies", pct("Amount"), pct("Size"), pct("Speed"), pct("Length"), new Opt("Color", 1, 1, 2, 1, "")),
            opts("Ghost Souls", new Opt("Count", 3, 2, 5, 1, ""), pct("Size"), pct("Speed"), pct("Length"), new Opt("Color", 1, 1, 2, 1, "")),
            opts("Sakura Petals", pct("Amount")),
            opts("Starfield", pct("Amount")),
            opts("Trail", pct("Length"), new Opt("Style", 1, 1, 3, 1, "")),
            opts("Jump Circles", pct("Size")),
            opts("Landing Ripple", pct("Size")),
            opts("Foot Aura", pct("Size")),
            opts("Orbit Orbs", pct("Speed"), pct("Distance")),
            opts("Astolfo Wings", pct("Size")),
            opts("Line Glyphs", new Opt("Count", 50, 10, 120, 10, ""), new Opt("Speed", 2, 1, 2, 1, "")),
            opts("Cube Particles", pct("Amount"), pct("Size")),
            opts("Dash Trail", pct("Length")),
            opts("Diamond ESP", pct("Size")),
            opts("Dust Kill", pct("Amount")),
            opts("Projectile Trails", pct("Amount")),
            opts("Custom Time", new Opt("Time", 0, 0, 23, 1, "h")),
            opts("Aspect Ratio", new Opt("Ratio", 1, 1, 4, 1, "")),
            opts("Item Physics", pct("Size"), pct("Speed")),
            opts("Hand Position", new Opt("X", 0, -10, 10, 1, ""), new Opt("Y", 0, -10, 10, 1, ""),
                    new Opt("Z", 0, -10, 10, 1, ""), pct("Size"), new Opt("Spin", 0, 0, 1, 1, "")));

    private static java.util.Map.Entry<String, java.util.List<Opt>> opts(String module, Opt... list) {
        return java.util.Map.entry(module, java.util.List.of(list));
    }

    static int value(String module, Opt o) {
        return Math.max(o.min(), Math.min(o.max(), number(module + "." + o.label(), o.def())));
    }

    static final String[] RATIOS = {"4:3", "16:10", "16:9", "21:9"};

    /** The text shown in the menu for an option. */
    static String display(String module, Opt o) {
        int v = value(module, o);
        if (module.equals("Custom Time")) return String.format("%02d:00", v);
        if (module.equals("Aspect Ratio")) return RATIOS[v - 1];
        if (module.equals("Coins") && o.unit().isEmpty()) {
            return Lang.ui(switch (o.label()) {
                case "Coin" -> Coins.NAMES[v];
                case "Place" -> v == 2 ? "Orbit" : "Beside";
                default -> v == 2 ? "Left" : "Right";
            });
        }
        return v + o.unit();
    }

    /** Factor for percent options (100 % = 1.0), the plain number for counts. */
    static double opt(String module, String label) {
        for (Opt o : OPTIONS.get(module)) {
            if (o.label().equals(label)) return o.unit().isEmpty() ? value(module, o) : value(module, o) / 100.0;
        }
        return 1;
    }

    private static final Properties DATA = new Properties();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("snowvisuals.properties");

    public static void load() {
        if (!Files.exists(FILE)) return;
        try (var in = Files.newInputStream(FILE)) { DATA.load(in); }
        catch (IOException e) { System.err.println("Snow Visuals: " + e.getMessage()); }
        migrate();
    }

    /** Option names used to be German and are part of the saved keys. */
    private static final java.util.Map<String, String> OLD_LABELS = java.util.Map.ofEntries(
            java.util.Map.entry("Helligkeit", "Brightness"),
            java.util.Map.entry("Höhe", "Height"),
            java.util.Map.entry("Lücken", "Gaps"),
            java.util.Map.entry("Tempo", "Speed"),
            java.util.Map.entry("Bänder", "Bands"),
            java.util.Map.entry("Qualität", "Quality"),
            java.util.Map.entry("Größe", "Size"),
            java.util.Map.entry("Deckkraft", "Opacity"),
            java.util.Map.entry("Stil", "Style"),
            java.util.Map.entry("Farbe", "Color"),
            java.util.Map.entry("Spiegelung", "Reflection"),
            java.util.Map.entry("Pfützen", "Puddles"),
            java.util.Map.entry("Menge", "Amount"),
            java.util.Map.entry("Länge", "Length"),
            java.util.Map.entry("Stärke", "Strength"),
            java.util.Map.entry("Leuchten", "Glow"),
            java.util.Map.entry("Neigung", "Slant"),
            java.util.Map.entry("Abstand", "Distance"));

    private static void migrate() {
        for (String key : DATA.stringPropertyNames()) {
            int dot = key.lastIndexOf('.');
            if (dot < 0 || !OPTIONS.containsKey(key.substring(0, dot))) continue;
            String label = OLD_LABELS.get(key.substring(dot + 1));
            if (label == null) continue;
            DATA.putIfAbsent(key.substring(0, dot + 1) + label, DATA.getProperty(key));
            DATA.remove(key);
        }
    }

    public static void save() {
        try (var out = Files.newOutputStream(FILE)) { DATA.store(out, "Snow Visuals"); }
        catch (IOException e) { System.err.println("Snow Visuals: " + e.getMessage()); }
    }

    public static boolean on(String key) { return Boolean.parseBoolean(DATA.getProperty(key, String.valueOf(!OFF_BY_DEFAULT.contains(key)))); }

    static String toggled = "";
    static long toggledAt;

    public static void toggle(String key) {
        Draw.changing(key);
        DATA.setProperty(key, String.valueOf(!on(key)));
        toggled = key;
        toggledAt = System.currentTimeMillis();
        save();
    }

    /** Color of the glass skin: mostly white with a hint of the theme color. */
    public static int glass() {
        int theme = wave(0, 255), out = 0;
        for (int shift = 0; shift <= 16; shift += 8) out |= (opt("Glass Body", "Color") == 2 ? (theme >> shift) & 255 : (((theme >> shift) & 255) + 255) / 2) << shift;
        // a slow shimmer, like light moving over glass
        double pulse = 0.9 + 0.1 * Math.sin(System.currentTimeMillis() / 700.0);
        return ((int) Math.min(220, 85 * opt("Glass Body", "Opacity") * pulse * Draw.level("Glass Body")) << 24) | out;
    }

    private static void enable(boolean value, String... modules) {
        for (String module : modules) {
            if (on(module) != value) Draw.changing(module);
            DATA.setProperty(module, String.valueOf(value));
        }
    }

    /** One-click looks: 0 = sunset with puddles and glass skin, 1 = blue night, 2 = dragon on the cell sky. */
    static void preset(int which) {
        if (which == 0) {
            enable(true, "Sky Color", "Wet Floor", "Rain", "Glass Body", "Halo");
            enable(false, "Aurora", "China Hat", "Glow Particles", "Snow Particles", "Rain Ripples", "Starfield");
            set("Sky Color.Style", 2);
        } else if (which == 2) {
            enable(true, "Sky Color", "Wings", "Devil Horns", "Halo", "Top Bar", "Fire Rings", "Name Tags", "Trail");
            enable(false, "Aurora", "China Hat", "Wet Floor", "Rain", "Starfield");
            set("Sky Color.Style", 5);
            set("Wings.Style", 1);
            set("Devil Horns.Style", 2);
            set("Halo.Style", 2);
            set("Top Bar.Style", 2);
            set("Trail.Style", 2);
        } else {
            enable(true, "Sky Color", "Aurora", "Glass Body", "China Hat", "Glow Particles", "Starfield");
            enable(false, "Wet Floor", "Rain", "Rain Ripples", "Halo", "Snow Particles");
            set("Sky Color.Style", 3);
        }
        save();
    }

    public static int rgb(int slot) {
        try { return Integer.parseInt(DATA.getProperty("color" + slot, slot == 0 ? "ff5fa8" : slot == 2 ? "45f0b0" : "ffffff"), 16); }
        catch (NumberFormatException e) { return 0xFF5FA8; }
    }

    public static void setRgb(int slot, int rgb) { DATA.setProperty("color" + slot, Integer.toHexString(rgb & 0xFFFFFF)); }

    public static int color(int alpha) { return (alpha << 24) | rgb(0); }

    public static int number(String key, int def) {
        try {
            int value = Integer.parseInt(DATA.getProperty(key, String.valueOf(def)));
            // size, height and distance are steps 0..4
            return key.matches("lyrics(Size|Height|Distance)") ? Math.max(0, Math.min(4, value)) : value;
        } catch (NumberFormatException e) { return def; }
    }

    public static void set(String key, int value) { DATA.setProperty(key, String.valueOf(value)); save(); }

    /** Animated blend between primary and secondary color. */
    public static int wave(double offset, int alpha) {
        double t = (Math.sin(System.currentTimeMillis() / 600.0 + offset) + 1) / 2;
        int a = rgb(0), b = rgb(1), out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            out |= (int) (x + (y - x) * t) << shift;
        }
        return (alpha << 24) | out;
    }
}
