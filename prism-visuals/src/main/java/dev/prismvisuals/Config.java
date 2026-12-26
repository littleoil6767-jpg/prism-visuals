package dev.prismvisuals;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every module and option, plus JSON persistence. */
public final class Config {
    public enum Type { SLIDER, TOGGLE, COLOR, CHOICE }

    public static final class Opt {
        final String key, name;
        final Type type;
        final double min, max, step, def;
        final String[] choices;
        double value;

        Opt(String key, String name, Type type, double def, double min, double max, double step, String... choices) {
            this.key = key; this.name = name; this.type = type; this.def = def;
            this.min = min; this.max = max; this.step = step; this.choices = choices;
            this.value = def;
        }

        void set(double v) {
            if (!Double.isFinite(v)) return;
            if (type != Type.COLOR) v = Math.round(v / step) * step;
            value = Math.max(min, Math.min(max, v));
        }
    }

    public static final class Module {
        final String id, name, category;
        final Map<String, Opt> opts = new LinkedHashMap<>();
        boolean enabled, defEnabled;

        Module(String id, String name, String category, boolean enabled) {
            this.id = id; this.name = name; this.category = category;
            this.enabled = this.defEnabled = enabled;
        }

        Module add(Opt o) { opts.put(o.key, o); return this; }
        Module slider(String k, String n, double def, double min, double max, double step) {
            return add(new Opt(k, n, Type.SLIDER, def, min, max, step));
        }
        Module toggle(String k, String n, boolean def) { return add(new Opt(k, n, Type.TOGGLE, def ? 1 : 0, 0, 1, 1)); }
        Module color(String k, String n, int rgb) { return add(new Opt(k, n, Type.COLOR, rgb, 0, 0xFFFFFF, 1)); }
        Module choice(String k, String n, int def, String... c) {
            return add(new Opt(k, n, Type.CHOICE, def, 0, c.length - 1, 1, c));
        }
        Module palette(int mode) {
            return choice("mode", "Color mode", mode, "Solid", "Gradient", "RGB")
                    .color("color", "Color", 0x8B5CF6).color("color2", "Gradient color", 0x3B82F6);
        }
        Module position(double x, double y) {
            return slider("x", "Position X %", x, 0, 100, 1).slider("y", "Position Y %", y, 0, 100, 1)
                    .slider("scale", "Size", 1, 0.5, 2, 0.1);
        }
    }

    public static final String[] CATEGORIES = {"Combat", "Player", "HUD", "Effects"};
    public static final List<Module> MODULES = new ArrayList<>();
    private static final Map<String, Module> BY_ID = new LinkedHashMap<>();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("prismvisuals.json");

    static {
        reg(new Module("hitparticles", "Hit particles", "Combat", true)
                .choice("style", "Style", 0, "Color dust", "Sparks", "Magic")
                .slider("amount", "Amount", 12, 2, 60, 1).slider("size", "Size", 1, 0.4, 3, 0.1).palette(1));
        reg(new Module("critparticles", "Critical particles", "Combat", true)
                .slider("amount", "Amount", 24, 4, 80, 1).slider("size", "Size", 1.3, 0.4, 3, 0.1)
                .color("color", "Color", 0xFBBF24));
        reg(new Module("damage", "Damage numbers", "Combat", true)
                .slider("size", "Size", 1.2, 0.6, 3, 0.1).slider("time", "Duration (s)", 1, 0.4, 3, 0.1)
                .color("color", "Hit color", 0xFFFFFF).color("crit", "Critical color", 0xFBBF24));
        reg(new Module("hitmarker", "Hitmarker", "Combat", true)
                .slider("size", "Size", 1, 0.5, 2.5, 0.1).color("color", "Hit color", 0xE9D5FF)
                .color("crit", "Critical color", 0xFB7185));
        reg(new Module("combo", "Combo counter", "Combat", true)
                .slider("timeout", "Reset after (s)", 3, 1, 10, 0.5).position(58, 45));
        reg(new Module("kill", "Kill effects", "Combat", true)
                .choice("style", "Style", 0, "Nova", "Pillar", "Hearts", "Soulfire")
                .toggle("banner", "Kill banner", true).toggle("sound", "Sound", true)
                .color("color", "Color", 0xA855F7));

        reg(new Module("crosshair", "Custom crosshair", "Player", true)
                .choice("style", "Style", 0, "Cross", "Dot", "Circle", "T-shape")
                .slider("size", "Length", 5, 1, 16, 1).slider("gap", "Gap", 3, 0, 10, 1)
                .slider("thick", "Thickness", 1, 1, 4, 1).toggle("dot", "Center dot", false)
                .toggle("dynamic", "Expand on hit", true).palette(0));
        reg(new Module("hurt", "Hurt effect", "Player", true)
                .slider("strength", "Strength", 0.6, 0.1, 1, 0.05).color("color", "Color", 0xE11D48));

        reg(new Module("health", "Health HUD", "HUD", true).toggle("hide", "Hide vanilla hearts", false).position(2, 88));
        reg(new Module("armor", "Armor HUD", "HUD", true).toggle("hide", "Hide vanilla armor", false).position(98, 70));
        reg(new Module("keys", "Keystrokes", "HUD", true).position(2, 40));
        reg(new Module("cps", "CPS counter", "HUD", true).position(2, 10));
        reg(new Module("info", "FPS and ping", "HUD", true)
                .toggle("fps", "Show FPS", true).toggle("ping", "Show ping", true).position(2, 3));

        reg(new Module("theme", "Master and theme", "Effects", true)
                .slider("anim", "Animation speed", 1, 0.25, 3, 0.05).slider("rgb", "RGB speed", 1, 0.1, 4, 0.1)
                .color("accent", "Accent", 0x8B5CF6).color("accent2", "Second accent", 0x3B82F6));
        reg(new Module("glow", "Glow", "Effects", true).slider("strength", "Strength", 1, 0.2, 2, 0.1));
        reg(new Module("shake", "HUD shake", "Effects", false).slider("strength", "Strength", 3, 1, 10, 0.5));
    }

    private static void reg(Module m) { MODULES.add(m); BY_ID.put(m.id, m); }

    /** True when both this module and the master switch are enabled. */
    static boolean on(String id) { return BY_ID.get("theme").enabled && BY_ID.get(id).enabled; }
    static double num(String id, String key) { return BY_ID.get(id).opts.get(key).value; }
    static float f(String id, String key) { return (float) num(id, key); }
    static int rgb(String id, String key) { return (int) num(id, key); }
    static boolean flag(String id, String key) { return num(id, key) > 0.5; }

    static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Module m : MODULES) {
                if (!root.has(m.id)) continue;
                JsonObject o = root.getAsJsonObject(m.id);
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                for (Opt opt : m.opts.values()) if (o.has(opt.key)) opt.set(o.get(opt.key).getAsDouble());
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[PrismVisuals] Could not read config, using defaults: " + e);
        }
    }

    static void save() {
        JsonObject root = new JsonObject();
        for (Module m : MODULES) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            m.opts.values().forEach(opt -> o.addProperty(opt.key, opt.value));
            root.add(m.id, o);
        }
        try {
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (IOException e) {
            System.err.println("[PrismVisuals] Could not save config: " + e);
        }
    }
}
