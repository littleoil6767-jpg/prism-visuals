package dev.prismvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** Drawing, color and easing helpers. */
final class Gfx {
    private Gfx() {}

    static int argb(int rgb, float alpha) {
        return ((int) (Mth.clamp(alpha, 0f, 1f) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) Mth.lerp(t, a & 255, b & 255);
        return (r << 16) | (g << 8) | bl;
    }

    static int rainbow(float offset) {
        float hue = (float) ((Util.getMillis() / 4000.0 * Config.num("theme", "rgb") + offset) % 1.0);
        return Mth.hsvToRgb(hue, 0.7f, 1f) & 0xFFFFFF;
    }

    static int accent(float t) {
        return mix(Config.rgb("theme", "accent"), Config.rgb("theme", "accent2"), t);
    }

    /** Color for modules with Solid / Gradient / RGB modes. */
    static int palette(String module, float t) {
        return switch ((int) Config.num(module, "mode")) {
            case 1 -> mix(Config.rgb(module, "color"), Config.rgb(module, "color2"), t);
            case 2 -> rainbow(t * 0.4f);
            default -> Config.rgb(module, "color");
        };
    }

    static float easeOut(float t) {
        float u = 1 - Mth.clamp(t, 0f, 1f);
        return 1 - u * u * u;
    }

    /** Frame-rate independent smoothing toward a target. */
    static float approach(float from, float to, float seconds, float speed) {
        return from + (to - from) * (1 - (float) Math.exp(-seconds * speed * Config.num("theme", "anim")));
    }

    static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) < 4) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        g.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    static void glow(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int rgb, float alpha) {
        if (!Config.on("glow")) return;
        float s = Config.f("glow", "strength");
        for (int i = 4; i >= 1; i--) {
            round(g, x - i, y - i, w + i * 2, h + i * 2, r + i, argb(rgb, alpha * s * 0.05f * (5 - i)));
        }
    }

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        glow(g, x, y, w, h, 5, accent(0.5f), 0.5f);
        round(g, x, y, w, h, 5, argb(0x0E0D18, 0.82f));
    }

    static void text(GuiGraphicsExtractor g, String s, float x, float y, float scale, int rgb, float alpha) {
        if (alpha < 0.03f) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(Minecraft.getInstance().font, s, 0, 0, argb(rgb, alpha), true);
        g.pose().popMatrix();
    }

    static void centered(GuiGraphicsExtractor g, String s, float cx, float y, float scale, int rgb, float alpha) {
        text(g, s, cx - Minecraft.getInstance().font.width(s) * scale / 2f, y, scale, rgb, alpha);
    }
}
