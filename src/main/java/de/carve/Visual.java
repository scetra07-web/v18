package de.carve;

/** What the mixins need to know about the settings. */
public final class Visual {
    public static boolean on(String module) { return Settings.on(module); }

    /** Percent options as a factor, plain options as their number. */
    public static float option(String module, String label) { return (float) Settings.opt(module, label); }

    /** The chosen hour as Minecraft ticks; tick 0 is 6 in the morning. */
    public static long dayTicks() {
        int hour = Settings.value("Custom Time", Settings.OPTIONS.get("Custom Time").get(0));
        return Math.floorMod(hour - 6, 24) * 1000L;
    }

    public static float aspect() {
        return switch ((int) Settings.opt("Aspect Ratio", "Ratio")) {
            case 2 -> 1.6f;
            case 3 -> 16f / 9f;
            case 4 -> 21f / 9f;
            default -> 4f / 3f;
        };
    }
}
