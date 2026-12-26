package dev.prismvisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.HashMap;
import java.util.Map;

final class MenuScreen extends Screen {
    private static final int W = 420, H = 260, LIST_X = 90, SET_X = 244, TOP = 34;
    private static final int TEXT = 0xF4F0FF, MUTED = 0x9C96B8, CARD = 0x1A1829;

    private static String category = "Combat";
    private static Config.Module selected = Config.MODULES.getFirst();

    private final Map<Config.Module, Float> switches = new HashMap<>();
    private float open, scale = 1;
    private int left, top, scroll, maxScroll;
    private long last = Util.getMillis();
    private boolean closing;

    private Config.Opt picker;      // color option with an expanded picker
    private Config.Opt dragging;    // option being dragged
    private int dragMode;           // 0 slider, 1 saturation/value, 2 hue
    private int dragX, dragY;       // origin of the dragged control
    private float hue, sat, val;

    MenuScreen() {
        super(Component.literal("Prism Visuals"));
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        // Dimming is drawn together with the window so both animate.
    }

    @Override
    public void onClose() { closing = true; }

    @Override
    public void removed() { Config.save(); }

    private double localX(double x) { return (x - width / 2.0) / scale + W / 2.0; }
    private double localY(double y) { return (y - height / 2.0) / scale + H / 2.0; }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        float speed = Config.f("theme", "anim");
        open = Mth.clamp(open + (closing ? -dt : dt) * 6 * speed, 0, 1);
        if (closing && open <= 0) {
            minecraft.gui.setScreen(null);
            return;
        }
        float eased = Gfx.easeOut(open);
        g.fill(0, 0, width, height, Gfx.argb(0x05040A, 0.55f * eased));

        float fit = Math.min(1f, Math.min((width - 10f) / W, (height - 10f) / H));
        scale = fit * (0.9f + 0.1f * eased);
        int mx = (int) localX(mouseX), my = (int) localY(mouseY);
        g.pose().pushMatrix();
        g.pose().translate(width / 2f, height / 2f);
        g.pose().scale(scale, scale);
        g.pose().translate(-W / 2f, -H / 2f);

        Gfx.glow(g, 0, 0, W, H, 10, Gfx.accent(0.5f), eased);
        Gfx.round(g, 0, 0, W, H, 10, Gfx.argb(0x0E0D18, 0.97f * eased));
        Gfx.text(g, "PRISM", 12, 11, 1.4f, Gfx.accent(0), eased);
        Gfx.text(g, "VISUALS", 58, 11, 1.4f, TEXT, eased);
        for (int x = 0; x < W - 24; x += 4) {
            g.fill(12 + x, 27, 16 + x, 28, Gfx.argb(Gfx.accent(x / (float) W), eased));
        }

        // Sidebar
        int y = TOP + 4;
        for (String c : Config.CATEGORIES) {
            boolean active = c.equals(category), hover = in(mx, my, 8, y, 74, 22);
            if (active || hover) Gfx.round(g, 8, y, 74, 22, 6, Gfx.argb(active ? Gfx.accent(0) : CARD, (active ? 0.9f : 1) * eased));
            Gfx.text(g, c, 16, y + 7, 1, active ? 0xFFFFFF : MUTED, eased);
            y += 26;
        }

        // Module list
        y = TOP + 4;
        for (Config.Module m : Config.MODULES) {
            if (!m.category.equals(category)) continue;
            boolean hover = in(mx, my, LIST_X, y, 146, 26);
            Gfx.round(g, LIST_X, y, 146, 26, 6, Gfx.argb(m == selected ? 0x2A2446 : hover ? 0x222036 : CARD, eased));
            Gfx.text(g, m.name, LIST_X + 7, y + 9, m.name.length() > 17 ? 0.85f : 1, TEXT, eased);
            float s = switches.getOrDefault(m, m.enabled ? 1f : 0f);
            s = Gfx.approach(s, m.enabled ? 1 : 0, dt, 18);
            switches.put(m, s);
            toggle(g, LIST_X + 120, y + 8, s, eased);
            y += 30;
        }

        drawSettings(g, mx, my, eased);
        g.pose().popMatrix();
    }

    private void toggle(GuiGraphicsExtractor g, int x, int y, float s, float alpha) {
        Gfx.round(g, x, y, 20, 10, 5, Gfx.argb(Gfx.mix(0x3A3654, Gfx.accent(0), s), alpha));
        Gfx.round(g, x + 1 + Math.round(10 * s), y + 1, 8, 8, 4, Gfx.argb(0xFFFFFF, alpha));
    }

    private int rowHeight(Config.Opt o) {
        if (o.type == Config.Type.SLIDER) return 26;
        return o.type == Config.Type.COLOR && o == picker ? 88 : 20;
    }

    private void drawSettings(GuiGraphicsExtractor g, int mx, int my, float alpha) {
        Gfx.round(g, SET_X, TOP + 4, 168, H - TOP - 12, 8, Gfx.argb(0x14121F, alpha));
        Gfx.text(g, selected.name, SET_X + 8, TOP + 11, 1, Gfx.accent(0.3f), alpha);

        int total = 0;
        for (Config.Opt o : selected.opts.values()) total += rowHeight(o);
        int view = H - TOP - 36;
        maxScroll = Math.max(0, total + 18 - view);
        scroll = Mth.clamp(scroll, 0, maxScroll);

        g.enableScissor(SET_X, TOP + 24, SET_X + 168, H - 10);
        int y = TOP + 26 - scroll;
        for (Config.Opt o : selected.opts.values()) {
            int x = SET_X + 8;
            Gfx.text(g, o.name, x, y + 3, 0.85f, MUTED, alpha);
            switch (o.type) {
                case TOGGLE -> toggle(g, x + 132, y + 1, (float) o.value, alpha);
                case CHOICE -> {
                    Gfx.round(g, x + 80, y, 72, 15, 4, Gfx.argb(CARD, alpha));
                    Gfx.centered(g, o.choices[(int) o.value], x + 116, y + 4, 0.85f, TEXT, alpha);
                }
                case SLIDER -> {
                    String v = o.step >= 1 ? Integer.toString((int) o.value) : String.format("%.2f", o.value);
                    Gfx.text(g, v, x + 152 - font.width(v) * 0.85f, y + 3, 0.85f, TEXT, alpha);
                    int fill = (int) (152 * (o.value - o.min) / (o.max - o.min));
                    Gfx.round(g, x, y + 15, 152, 4, 2, Gfx.argb(0x322E4A, alpha));
                    Gfx.round(g, x, y + 15, fill, 4, 2, Gfx.argb(Gfx.accent(fill / 152f), alpha));
                    Gfx.round(g, x + fill - 3, y + 13, 7, 8, 3, Gfx.argb(0xFFFFFF, alpha));
                }
                case COLOR -> {
                    Gfx.round(g, x + 124, y + 1, 28, 12, 4, Gfx.argb((int) o.value, alpha));
                    if (o == picker) drawPicker(g, x, y + 18, alpha);
                }
            }
            y += rowHeight(o);
        }
        Gfx.round(g, SET_X + 8, y + 2, 152, 14, 4, Gfx.argb(CARD, alpha));
        Gfx.centered(g, "Reset to defaults", SET_X + 84, y + 5, 0.85f, MUTED, alpha);
        g.disableScissor();
    }

    private void drawPicker(GuiGraphicsExtractor g, int x, int y, float alpha) {
        for (int i = 0; i < 152; i += 4) {
            g.fillGradient(x + i, y, x + i + 4, y + 50, Gfx.argb(Mth.hsvToRgb(hue, i / 151f, 1), alpha), Gfx.argb(0, alpha));
            g.fill(x + i, y + 55, x + i + 4, y + 65, Gfx.argb(Mth.hsvToRgb(i / 152f, 1, 1), alpha));
        }
        int px = x + (int) (sat * 150), py = y + (int) ((1 - val) * 48);
        g.outline(px - 2, py - 2, 5, 5, Gfx.argb(0xFFFFFF, alpha));
        g.fill(x + (int) (hue * 150), y + 53, x + (int) (hue * 150) + 2, y + 67, Gfx.argb(0xFFFFFF, alpha));
    }

    private void loadHsv(int rgb) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
        val = max;
        sat = max == 0 ? 0 : d / max;
        if (d == 0) hue = 0;
        else if (max == r) hue = ((g - b) / d + 6) % 6 / 6;
        else if (max == g) hue = ((b - r) / d + 2) / 6;
        else hue = ((r - g) / d + 4) / 6;
    }

    private void drag(double mx, double my) {
        if (dragging == null) return;
        float fx = (float) Mth.clamp((mx - dragX) / 151, 0, 1);
        if (dragMode == 0) {
            dragging.set(dragging.min + fx * (dragging.max - dragging.min));
            return;
        }
        if (dragMode == 1) {
            sat = fx;
            val = 1 - (float) Mth.clamp((my - dragY) / 49, 0, 1);
        } else {
            hue = Math.min(fx, 0.999f);
        }
        dragging.set(Mth.hsvToRgb(hue, sat, val) & 0xFFFFFF);
    }

    private void startDrag(Config.Opt o, int mode, int x, int y, double mx, double my) {
        dragging = o;
        dragMode = mode;
        dragX = x;
        dragY = y;
        drag(mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || closing) return false;
        double mx = localX(event.x()), my = localY(event.y());

        int y = TOP + 4;
        for (String c : Config.CATEGORIES) {
            if (in(mx, my, 8, y, 74, 22)) {
                category = c;
                select(Config.MODULES.stream().filter(m -> m.category.equals(c)).findFirst().orElse(selected));
                return true;
            }
            y += 26;
        }
        y = TOP + 4;
        for (Config.Module m : Config.MODULES) {
            if (!m.category.equals(category)) continue;
            if (in(mx, my, LIST_X, y, 146, 26)) {
                if (mx >= LIST_X + 112) m.enabled = !m.enabled;
                else select(m);
                return true;
            }
            y += 30;
        }
        if (!in(mx, my, SET_X, TOP + 24, 168, H - TOP - 34)) return false;

        y = TOP + 26 - scroll;
        for (Config.Opt o : selected.opts.values()) {
            int x = SET_X + 8;
            if (in(mx, my, x, y, 152, rowHeight(o))) {
                switch (o.type) {
                    case TOGGLE -> o.set(1 - o.value);
                    case CHOICE -> o.set((o.value + 1) % o.choices.length);
                    case SLIDER -> startDrag(o, 0, x, y, mx, my);
                    case COLOR -> {
                        if (my < y + 16) {
                            picker = picker == o ? null : o;
                            loadHsv((int) o.value);
                        } else if (o == picker) {
                            startDrag(o, my < y + 70 ? 1 : 2, x, y + 18, mx, my);
                        }
                    }
                }
                return true;
            }
            y += rowHeight(o);
        }
        if (in(mx, my, SET_X + 8, y + 2, 152, 14)) {
            selected.enabled = selected.defEnabled;
            selected.opts.values().forEach(o -> o.value = o.def);
            picker = null;
            return true;
        }
        return false;
    }

    private void select(Config.Module m) {
        selected = m;
        picker = null;
        scroll = 0;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        drag(localX(event.x()), localY(event.y()));
        return dragging != null;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll = Mth.clamp(scroll - (int) (vertical * 14), 0, maxScroll);
        return true;
    }
}
