package de.carve;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The menu has its own size, independent of the GUI scale: categories on the left, search and looks
 * on top, a grid of visuals in the middle and the settings of one visual on the right.
 * All coordinates below are "menu units"; scale() turns them into GUI units.
 */
public class MenuScreen extends Screen {
    private static final int SIDE = 120, PANEL = 176, CARD_H = 28, PITCH = 32;
    private static final String[] LOOKS = {"Look: Sunset", "Look: Night", "Look: Dragon"};
    private static int category;
    private static int scroll;
    private static String query = "";
    private static String selected;
    private final long opened = System.currentTimeMillis();
    private EditBox search;

    public MenuScreen() { super(Component.literal("Snow Visuals")); }

    /** Whole screen pixels per menu unit (sharp text), divided by the GUI scale. */
    private float scale() {
        float gui = (float) minecraft.getWindow().getGuiScale();
        float pixelsHigh = height * gui, pixelsWide = width * gui;
        int k = Math.max(1, Math.min(Math.round(pixelsHigh / 420), (int) (pixelsWide / 500)));
        return k / gui;
    }

    private int viewW() { return (int) (width / scale()); }
    private int viewH() { return (int) (height / scale()); }
    private int w() { return Math.min(760, (int) (viewW() * 0.92)); }
    private int h() { return Math.min(440, (int) (viewH() * 0.92)); }
    private int left() { return (viewW() - w()) / 2; }
    private int top() { return (viewH() - h()) / 2; }

    private int gridX() { return left() + SIDE + 8; }
    private int gridY() { return top() + 50; }
    private boolean panelOpen() { return selected != null; }
    private int gridW() { return w() - SIDE - 20 - (panelOpen() ? PANEL + 6 : 0); }
    private int columns() { return Math.max(1, gridW() / 136); }
    private int cardW() { return (gridW() - (columns() - 1) * 4) / columns(); }
    private int rows() { return Math.max(1, (h() - 58) / PITCH); }
    private int maxScroll(int count) { return Math.max(0, (count + columns() - 1) / columns() - rows()); }
    private int panelX() { return left() + w() - PANEL - 8; }

    /** The visuals in the grid: the category, or all matches of the search. */
    private List<String> visible() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return List.of(Settings.MODULES[category]);
        var found = new ArrayList<String>();
        for (String[] group : Settings.MODULES) {
            for (String name : group) {
                if (name.toLowerCase(Locale.ROOT).contains(q) || Lang.module(name).toLowerCase(Locale.ROOT).contains(q)) found.add(name);
            }
        }
        return found;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    protected void init() {
        search = new EditBox(font, gridX() + 7, top() + 13, 136, 12, Component.literal("Search"));
        search.setBordered(false);
        search.setMaxLength(40);
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
        });
        // drawn by hand inside the scaled menu, so it is only registered for typing
        addWidget(search);
        setFocused(search);
    }

    private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String text, int color) {
        CarveVisuals.round(g, x, y, w, 16, inside(mx, my, x, y, w, 16) ? 0xFF353535 : 0xFF242424);
        String cut = font.plainSubstrByWidth(text, w - 4);
        g.text(font, cut, x + (w - font.width(cut)) / 2, y + 4, color, false);
    }

    private void toggle(GuiGraphicsExtractor g, int x, int y, String name, double wave) {
        float level = Draw.level(name);
        CarveVisuals.round(g, x, y, 20, 11, 0xFF3A3A3A);
        CarveVisuals.round(g, x, y, 20, 11, ((int) (255 * level) << 24) | (Settings.wave(wave, 255) & 0xFFFFFF));
        CarveVisuals.round(g, x + 1 + Math.round(9 * level), y + 1, 9, 9, level > 0.5f ? 0xFF121212 : 0xFFB0B0B0);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int guiX, int guiY, float delta) {
        super.extractRenderState(g, guiX, guiY, delta);
        long now = System.currentTimeMillis();
        g.fill(0, 0, width, height, 0x60000000);
        // falling snow behind the window
        for (int i = 0; i < 90; i++) {
            int x = (int) ((i * 97 % 101) / 101.0 * width + Math.sin(now / 900.0 + i) * 6);
            int y = (int) ((now / (25.0 + i % 5 * 8) + i * 53) % height);
            int s = 1 + i % 3 / 2;
            g.fill(x, y, x + s, y + s, 0xA0FFFFFF);
        }
        float scale = scale();
        int mx = (int) (guiX / scale), my = (int) (guiY / scale);
        g.pose().pushMatrix();
        g.pose().scale(scale);
        CarveVisuals.ui = scale;
        try {
            int slide = (int) (18 * Math.pow(1 - Math.min(1, (now - opened) / 220.0), 3));
            g.pose().translate(0, slide);
            window(g, mx, my, delta);
        } finally {
            CarveVisuals.ui = 1;
            g.pose().popMatrix();
        }
    }

    private void window(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int x = left(), y = top(), w = w(), h = h();
        CarveVisuals.round(g, x, y, w, h, 0xF4101012);
        CarveVisuals.round(g, x + 4, y + 4, SIDE - 4, h - 8, 0xFF19191C);
        g.text(font, "Snow Visuals", x + 14, y + 13, Settings.wave(0, 255), false);

        boolean searching = !query.trim().isEmpty();
        for (int c = 0; c < Settings.CATEGORIES.length; c++) {
            int by = y + 30 + c * 18;
            boolean chosen = c == category && !searching;
            if (chosen || inside(mx, my, x + 8, by, SIDE - 12, 17)) {
                CarveVisuals.round(g, x + 8, by, SIDE - 12, 17, chosen ? 0xFF303035 : 0xFF232327);
            }
            if (chosen) g.fill(x + 10, by + 4, x + 12, by + 13, Settings.wave(c * 0.3, 255));
            g.text(font, Lang.ui(Settings.CATEGORIES[c]), x + 17, by + 5, chosen ? 0xFFFFFFFF : 0xFF9A9A9A, false);
            int on = 0;
            for (String name : Settings.MODULES[c]) if (Settings.on(name)) on++;
            if (on > 0) {
                String count = String.valueOf(on);
                g.text(font, count, x + SIDE - 9 - font.width(count), by + 5, Settings.wave(c * 0.3, 255), false);
            }
        }
        button(g, mx, my, x + 8, y + h - 44, SIDE - 12, Lang.module("Sky Lyrics"), Settings.wave(1, 255));
        button(g, mx, my, x + 8, y + h - 25, SIDE - 12, Lang.ui("Colors"), 0xFFFFFFFF);
        CarveVisuals.round(g, x + 14, y + h - 20, 7, 7, Settings.wave(0, 255));

        // top bar: search and the one-click looks
        CarveVisuals.round(g, gridX(), y + 8, 150, 18, 0xFF050506);
        search.extractRenderState(g, mx, my, delta);
        if (query.isEmpty()) g.text(font, Lang.ui("Search visuals"), gridX() + 12, y + 13, 0xFF5E5E66, false);
        for (int i = 0; i < 3; i++) button(g, mx, my, lookX(i), y + 9, lookW(), Lang.ui(LOOKS[i]), 0xFFFFFFFF);

        List<String> modules = visible();
        scroll = Math.max(0, Math.min(scroll, maxScroll(modules.size())));
        String title = Lang.ui(searching ? "Search results" : Settings.CATEGORIES[category]);
        g.text(font, title, gridX(), y + 36, 0xFFFFFFFF, false);
        int active = 0;
        for (String name : modules) if (Settings.on(name)) active++;
        g.text(font, active + "/" + modules.size(), gridX() + font.width(title) + 8, y + 36, 0xFF6A6A72, false);
        if (hudCategory()) button(g, mx, my, x + w - 92, y + 31, 84, Lang.ui("HUD Editor"), Settings.wave(0, 255));
        else {
            String hint = Lang.ui("Right-click: settings");
            g.text(font, hint, x + w - 10 - font.width(hint), y + 36, 0xFF5E5E66, false);
        }

        int cols = columns(), cw = cardW();
        for (int i = scroll * cols; i < Math.min(modules.size(), (scroll + rows()) * cols); i++) {
            String name = modules.get(i);
            int cx = cardX(i), cy = cardY(i);
            boolean on = Settings.on(name), hover = inside(mx, my, cx, cy, cw, CARD_H);
            boolean options = Settings.OPTIONS.containsKey(name);
            CarveVisuals.round(g, cx, cy, cw, CARD_H, name.equals(selected) ? 0xFF303038 : hover ? 0xFF27272C : 0xFF1B1B1F);
            if (on) g.fill(cx, cy + 7, cx + 2, cy + CARD_H - 7, Settings.wave(i * 0.4, 255));
            g.text(font, font.plainSubstrByWidth(Lang.module(name), cw - (options ? 46 : 36)), cx + 8, cy + 10,
                    on ? 0xFFFFFFFF : 0xFF8A8A92, false);
            toggle(g, cx + cw - 26, cy + 9, name, i * 0.4);
            if (options) {
                for (int d = 0; d < 3; d++) g.fill(cx + cw - 36 + d * 3, cy + 14, cx + cw - 35 + d * 3, cy + 15, 0xFF9A9AA4);
            }
        }
        if (modules.isEmpty()) g.text(font, Lang.ui("Nothing found"), gridX(), gridY() + 8, 0xFF6A6A72, false);
        int max = maxScroll(modules.size());
        if (max > 0) {
            int track = rows() * PITCH - 4, bar = Math.max(16, track * rows() / (rows() + max));
            int bx = gridX() + gridW() + 2;
            g.fill(bx, gridY(), bx + 2, gridY() + track, 0x30FFFFFF);
            g.fill(bx, gridY() + (track - bar) * scroll / max, bx + 2, gridY() + (track - bar) * scroll / max + bar, Settings.wave(0, 255));
        }
        if (panelOpen()) panel(g, mx, my);
    }

    private void panel(GuiGraphicsExtractor g, int mx, int my) {
        int x = panelX(), y = gridY();
        var options = Settings.OPTIONS.get(selected);
        CarveVisuals.round(g, x, y, PANEL, 74 + options.size() * 21, 0xFF19191C);
        g.text(font, font.plainSubstrByWidth(Lang.module(selected), PANEL - 44), x + 8, y + 9, Settings.wave(0, 255), false);
        toggle(g, x + PANEL - 28, y + 7, selected, 0);
        int row = y + 26;
        for (Settings.Opt o : options) {
            String value = Settings.display(selected, o);
            g.text(font, font.plainSubstrByWidth(Lang.option(o.label()), 74), x + 8, row + 4, 0xFFFFFFFF, false);
            button(g, mx, my, x + 86, row, 18, "-", 0xFFFFFFFF);
            g.text(font, value, x + 127 - font.width(value) / 2, row + 4, 0xFFFFFFFF, false);
            button(g, mx, my, x + 150, row, 18, "+", 0xFFFFFFFF);
            row += 21;
        }
        button(g, mx, my, x + 8, row + 4, 77, Lang.ui("Default"), 0xFFFFFFFF);
        button(g, mx, my, x + 91, row + 4, 77, Lang.ui("Close"), 0xFFFFFFFF);
    }

    private boolean hudCategory() { return query.trim().isEmpty() && Settings.isHud(category); }
    private int lookW() { return Math.min(92, (w() - SIDE - 175) / 3 - 3); }
    private int lookX(int i) { return left() + w() - 8 - (3 - i) * (lookW() + 3) + 3; }
    private int cardX(int i) { return gridX() + (i % columns()) * (cardW() + 4); }
    private int cardY(int i) { return gridY() + (i / columns() - scroll) * PITCH; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float scale = scale();
        double mx = event.x() / scale, my = event.y() / scale;
        int x = left(), y = top(), button = event.button();
        if (button != 0 && button != 1) return true;

        if (panelOpen() && clickPanel(mx, my, button)) return true;
        if (button == 0) {
            for (int c = 0; c < Settings.CATEGORIES.length; c++) {
                if (!inside(mx, my, x + 8, y + 30 + c * 18, SIDE - 12, 17)) continue;
                category = c;
                scroll = 0;
                selected = null;
                search.setValue("");
                return true;
            }
            for (int i = 0; i < 3; i++) {
                if (inside(mx, my, lookX(i), y + 9, lookW(), 16)) {
                    Settings.preset(i);
                    return true;
                }
            }
            if (hudCategory() && inside(mx, my, x + w() - 92, y + 31, 84, 16)) {
                minecraft.gui.setScreen(new HudEditorScreen());
                return true;
            }
            if (inside(mx, my, x + 8, y + h() - 44, SIDE - 12, 16)) {
                minecraft.gui.setScreen(new LyricsScreen());
                return true;
            }
            if (inside(mx, my, x + 8, y + h() - 25, SIDE - 12, 16)) {
                minecraft.gui.setScreen(new ColorScreen());
                return true;
            }
        }
        List<String> modules = visible();
        int cols = columns(), cw = cardW();
        for (int i = scroll * cols; i < Math.min(modules.size(), (scroll + rows()) * cols); i++) {
            if (!inside(mx, my, cardX(i), cardY(i), cw, CARD_H)) continue;
            String name = modules.get(i);
            boolean options = Settings.OPTIONS.containsKey(name);
            // left click switches, right click or the three dots open the settings
            if (options && (button == 1 || inside(mx, my, cardX(i) + cw - 40, cardY(i) + 6, 13, 16))) {
                selected = name.equals(selected) ? null : name;
            } else if (button == 0) Settings.toggle(name);
            return true;
        }
        return true;
    }

    private boolean clickPanel(double mx, double my, int button) {
        int x = panelX(), y = gridY();
        var options = Settings.OPTIONS.get(selected);
        if (!inside(mx, my, x, y, PANEL, 74 + options.size() * 21)) return false;
        if (button != 0) return true;
        if (inside(mx, my, x + PANEL - 28, y + 7, 20, 11)) {
            Settings.toggle(selected);
            return true;
        }
        int row = y + 26;
        for (Settings.Opt o : options) {
            int dir = inside(mx, my, x + 86, row, 18, 16) ? -1 : inside(mx, my, x + 150, row, 18, 16) ? 1 : 0;
            if (dir != 0) {
                int next = Math.max(o.min(), Math.min(o.max(), Settings.value(selected, o) + dir * o.step()));
                Settings.set(selected + "." + o.label(), next);
                return true;
            }
            row += 21;
        }
        if (inside(mx, my, x + 8, row + 4, 77, 16)) {
            for (Settings.Opt o : options) Settings.set(selected + "." + o.label(), o.def());
        } else if (inside(mx, my, x + 91, row + 4, 77, 16)) selected = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(visible().size()), scroll - (int) Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
