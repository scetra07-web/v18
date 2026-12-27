package de.carve;

import net.minecraft.network.chat.Component;
import java.util.Locale;

/** Menu texts. The English names stay the keys of the saved settings, only the display is translated. */
final class Lang {
    static String id(String english) {
        return english.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    static String module(String name) { return text("module", name); }

    static String option(String label) { return text("option", label); }

    static String ui(String english) { return text("ui", english); }

    private static String text(String group, String english) {
        return Component.translatableWithFallback("snowvisuals." + group + "." + id(english), english).getString();
    }
}
