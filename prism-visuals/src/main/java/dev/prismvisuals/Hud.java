package dev.prismvisuals;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

final class Hud {
    private Hud() {}

    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static final float[] KEY_ANIM = new float[7];
    private static boolean leftDown, rightDown;
    private static float shownHealth = -1, trailHealth = -1;
    private static long lastFrame;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !Config.on("theme")) return;
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        clicks(mc, now);

        hurt(g, now);
        if (Config.on("damage")) numbers(g, mc, delta.getGameTimeDeltaPartialTick(true), now);

        g.pose().pushMatrix();
        if (Config.on("shake")) {
            float k = Math.max(0, 1 - (now - Combat.lastHurt) / 300f) * Config.f("shake", "strength");
            g.pose().translate(Mth.sin(now * 0.09f) * k, Mth.cos(now * 0.13f) * k);
        }
        if (Config.on("hitmarker")) hitmarker(g, now);
        if (Config.on("combo")) combo(g, now);
        if (Config.on("kill") && Config.flag("kill", "banner")) banner(g, now);
        if (Config.on("health")) health(g, player, dt);
        if (Config.on("armor")) armor(g, mc, player);
        if (Config.on("keys")) keys(g, mc, dt);
        if (Config.on("cps")) box(g, "cps", LEFT.size() + " | " + RIGHT.size() + " CPS");
        if (Config.on("info")) info(g, mc);
        g.pose().popMatrix();
    }

    private static void clicks(Minecraft mc, long now) {
        boolean inGame = mc.gui.screen() == null;
        boolean l = inGame && mc.options.keyAttack.isDown(), r = inGame && mc.options.keyUse.isDown();
        if (l && !leftDown) LEFT.add(now);
        if (r && !rightDown) RIGHT.add(now);
        leftDown = l;
        rightDown = r;
        while (!LEFT.isEmpty() && now - LEFT.peek() > 1000) LEFT.poll();
        while (!RIGHT.isEmpty() && now - RIGHT.peek() > 1000) RIGHT.poll();
    }

    /** Positions a widget by percentage, keeping it fully on screen, and applies its scale. */
    private static void begin(GuiGraphicsExtractor g, String id, int w, int h) {
        float s = Config.f(id, "scale");
        float x = Math.max(0, g.guiWidth() - w * s) * Config.f(id, "x") / 100f;
        float y = Math.max(0, g.guiHeight() - h * s) * Config.f(id, "y") / 100f;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
    }

    private static void box(GuiGraphicsExtractor g, String id, String label) {
        int w = Minecraft.getInstance().font.width(label) + 12;
        begin(g, id, w, 16);
        Gfx.panel(g, 0, 0, w, 16);
        Gfx.text(g, label, 6, 4, 1, 0xF4F0FF, 1);
        g.pose().popMatrix();
    }

    private static void info(GuiGraphicsExtractor g, Minecraft mc) {
        StringBuilder s = new StringBuilder();
        if (Config.flag("info", "fps")) s.append(mc.getFps()).append(" FPS");
        if (Config.flag("info", "ping") && mc.getConnection() != null) {
            var entry = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (entry != null) s.append(s.isEmpty() ? "" : "  |  ").append(entry.getLatency()).append(" ms");
        }
        if (!s.isEmpty()) box(g, "info", s.toString());
    }

    static boolean crosshair(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.on("crosshair") || !mc.options.getCameraType().isFirstPerson()) return false;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        int style = (int) Config.num("crosshair", "style");
        int len = (int) Config.num("crosshair", "size"), t = (int) Config.num("crosshair", "thick");
        int gap = (int) Config.num("crosshair", "gap");
        if (Config.flag("crosshair", "dynamic")) {
            gap += Math.round(3 * Math.max(0, 1 - (Util.getMillis() - Combat.lastHit) / 200f));
        }
        int c = Gfx.argb(Gfx.palette("crosshair", 0.5f), 1);
        int a = cx - t / 2, b = cy - t / 2;
        if (style == 1 || Config.flag("crosshair", "dot")) g.fill(a, b, a + t, b + t, c);
        if (style == 0 || style == 3) {
            g.fill(cx - gap - len, b, cx - gap, b + t, c);
            g.fill(cx + gap + 1, b, cx + gap + 1 + len, b + t, c);
            g.fill(a, cy + gap + 1, a + t, cy + gap + 1 + len, c);
            if (style == 0) g.fill(a, cy - gap - len, a + t, cy - gap, c);
        } else if (style == 2) {
            float radius = gap + len;
            for (int i = 0; i < 48; i++) {
                int x = cx + Math.round(Mth.cos(i * Mth.TWO_PI / 48) * radius);
                int y = cy + Math.round(Mth.sin(i * Mth.TWO_PI / 48) * radius);
                g.fill(x, y, x + t, y + t, c);
            }
        }
        return true;
    }

    private static void hitmarker(GuiGraphicsExtractor g, long now) {
        float life = (now - Combat.lastHit) / 350f * Config.f("theme", "anim");
        if (life >= 1) return;
        int rgb = Config.rgb("hitmarker", Combat.lastHitCrit ? "crit" : "color");
        float s = Config.f("hitmarker", "size") * (1.5f - 0.5f * Gfx.easeOut(life * 3));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() / 2f);
        g.pose().rotate(Mth.PI / 4);
        g.pose().scale(s, s);
        int c = Gfx.argb(rgb, 1 - life * life);
        g.fill(-10, -1, -4, 1, c);
        g.fill(4, -1, 10, 1, c);
        g.fill(-1, -10, 1, -4, c);
        g.fill(-1, 4, 1, 10, c);
        g.pose().popMatrix();
    }

    /** Projects the hit position to the screen from the player's view. Approximate during FOV effects. */
    private static void numbers(GuiGraphicsExtractor g, Minecraft mc, float partial, long now) {
        if (Combat.NUMBERS.isEmpty()) return;
        var camera = mc.options.getCameraType();
        Vec3 forward = mc.player.getViewVector(partial);
        float yaw = mc.player.getViewYRot(partial) * Mth.DEG_TO_RAD;
        if (camera.isMirrored()) {
            forward = forward.scale(-1);
            yaw += Mth.PI;
        }
        Vec3 eye = mc.player.getEyePosition(partial);
        if (!camera.isFirstPerson()) eye = eye.subtract(forward.scale(4));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        Vec3 up = right.cross(forward);
        double focal = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        float life = Config.f("damage", "time") * 1000;

        for (Combat.Number n : Combat.NUMBERS) {
            float t = (now - n.born()) / life;
            if (t >= 1) continue;
            Vec3 d = n.pos().add(0, Gfx.easeOut(t) * 0.7, 0).add(right.scale(n.drift() * t)).subtract(eye);
            double z = d.dot(forward);
            if (z < 0.3) continue;
            float x = (float) (g.guiWidth() / 2.0 + d.dot(right) * focal / z);
            float y = (float) (g.guiHeight() / 2.0 - d.dot(up) * focal / z);
            float pop = 1 + 0.6f * (1 - Gfx.easeOut(t * 6 * Config.f("theme", "anim")));
            float scale = Config.f("damage", "size") * pop * (n.crit() ? 1.3f : 1);
            Gfx.centered(g, n.text(), x, y, scale, Config.rgb("damage", n.crit() ? "crit" : "color"),
                    Math.min(1, (1 - t) * 3));
        }
    }

    private static void combo(GuiGraphicsExtractor g, long now) {
        if (Combat.combo < 2) return;
        float pop = 1 + 0.35f * (1 - Gfx.easeOut((now - Combat.lastHit) / 200f * Config.f("theme", "anim")));
        float left = 1 - (now - Combat.lastHit) / (Config.f("combo", "timeout") * 1000);
        begin(g, "combo", 70, 30);
        Gfx.panel(g, 0, 0, 70, 30);
        Gfx.centered(g, Combat.combo + "x", 35, 5, 1.6f * pop, Gfx.rainbow(0), 1);
        Gfx.centered(g, "COMBO", 35, 20, 0.7f, 0xC4B5FD, 1);
        g.fill(5, 27, 5 + (int) (60 * Mth.clamp(left, 0, 1)), 28, Gfx.argb(Gfx.accent(0.3f), 1));
        g.pose().popMatrix();
    }

    private static void banner(GuiGraphicsExtractor g, long now) {
        float t = (now - Combat.lastKill) / 1600f;
        if (t >= 1) return;
        float in = Gfx.easeOut(t * 5 * Config.f("theme", "anim"));
        float alpha = Math.min(in, (1 - t) * 4);
        float y = g.guiHeight() * 0.22f - (1 - in) * 12;
        Gfx.centered(g, "ELIMINATED", g.guiWidth() / 2f, y, 2, Config.rgb("kill", "color"), alpha);
        Gfx.centered(g, Combat.killName, g.guiWidth() / 2f, y + 20, 1, 0xFFFFFF, alpha);
        int half = (int) (80 * Gfx.easeOut(t * 2));
        g.fill(g.guiWidth() / 2 - half, (int) y + 32, g.guiWidth() / 2 + half, (int) y + 33,
                Gfx.argb(Gfx.accent(0.5f), alpha));
    }

    private static void hurt(GuiGraphicsExtractor g, long now) {
        if (!Config.on("hurt")) return;
        float a = (1 - (now - Combat.lastHurt) / 500f * Config.f("theme", "anim")) * Config.f("hurt", "strength");
        if (a <= 0 || Combat.lastHurt == 0) return;
        int w = g.guiWidth(), h = g.guiHeight(), rgb = Config.rgb("hurt", "color");
        int edge = h / 4;
        g.fillGradient(0, 0, w, edge, Gfx.argb(rgb, a), Gfx.argb(rgb, 0));
        g.fillGradient(0, h - edge, w, h, Gfx.argb(rgb, 0), Gfx.argb(rgb, a));
        for (int i = 0; i < 12; i++) {
            int c = Gfx.argb(rgb, a * (1 - i / 12f) * 0.8f), step = Math.max(1, w / 100);
            g.fill(i * step, 0, (i + 1) * step, h, c);
            g.fill(w - (i + 1) * step, 0, w - i * step, h, c);
        }
    }

    private static void health(GuiGraphicsExtractor g, Player p, float dt) {
        float hp = p.getHealth(), max = Math.max(1, p.getMaxHealth()), absorb = p.getAbsorptionAmount();
        if (shownHealth < 0) shownHealth = trailHealth = hp;
        shownHealth = Gfx.approach(shownHealth, hp, dt, 14);
        trailHealth = Math.max(shownHealth, Gfx.approach(trailHealth, hp, dt, 3));
        begin(g, "health", 120, 26);
        Gfx.panel(g, 0, 0, 120, 26);
        String label = String.format("%.1f / %.0f", hp, max) + (absorb > 0 ? String.format("  +%.1f", absorb) : "");
        Gfx.text(g, label, 6, 4, 1, 0xF4F0FF, 1);
        Gfx.round(g, 6, 16, 108, 5, 2, Gfx.argb(0x27243A, 1));
        Gfx.round(g, 6, 16, (int) (108 * Mth.clamp(trailHealth / max, 0, 1)), 5, 2, Gfx.argb(0xFFFFFF, 0.7f));
        float frac = Mth.clamp(shownHealth / max, 0, 1);
        int color = frac < 0.3f ? 0xF43F5E : Gfx.accent(1 - frac);
        Gfx.round(g, 6, 16, (int) (108 * frac), 5, 2, Gfx.argb(color, 1));
        g.pose().popMatrix();
    }

    private static void armor(GuiGraphicsExtractor g, Minecraft mc, Player p) {
        begin(g, "armor", 52, 80);
        Gfx.panel(g, 0, 0, 52, 80);
        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack stack = p.getItemBySlot(ARMOR[i]);
            int y = 4 + i * 19;
            if (stack.isEmpty()) {
                Gfx.text(g, "-", 10, y + 4, 1, 0x6B6680, 1);
                continue;
            }
            g.item(stack, 4, y);
            if (stack.isDamageableItem()) {
                float left = 1 - (float) stack.getDamageValue() / Math.max(1, stack.getMaxDamage());
                Gfx.text(g, Math.round(left * 100) + "%", 24, y + 4, 0.8f, Gfx.mix(0xF43F5E, 0x4ADE80, left), 1);
            }
        }
        g.pose().popMatrix();
    }

    private static void keys(GuiGraphicsExtractor g, Minecraft mc, float dt) {
        var o = mc.options;
        boolean[] down = {o.keyUp.isDown(), o.keyLeft.isDown(), o.keyDown.isDown(), o.keyRight.isDown(),
                leftDown, rightDown, o.keyJump.isDown()};
        String[] names = {"W", "A", "S", "D", "LMB", "RMB", "SPACE"};
        int[][] r = {{22, 0, 20, 20}, {0, 22, 20, 20}, {22, 22, 20, 20}, {44, 22, 20, 20},
                {0, 44, 31, 20}, {33, 44, 31, 20}, {0, 66, 64, 14}};
        begin(g, "keys", 64, 80);
        for (int i = 0; i < 7; i++) {
            KEY_ANIM[i] = Gfx.approach(KEY_ANIM[i], down[i] ? 1 : 0, dt, 25);
            int x = r[i][0], y = r[i][1], w = r[i][2], h = r[i][3];
            if (down[i]) Gfx.glow(g, x, y, w, h, 4, Gfx.accent(0), 1);
            Gfx.round(g, x, y, w, h, 4, Gfx.argb(Gfx.mix(0x0E0D18, Gfx.accent(i / 6f), KEY_ANIM[i]), 0.82f));
            Gfx.centered(g, names[i], x + w / 2f, y + (h - 8) / 2f, 1, 0xFFFFFF, 1);
        }
        g.pose().popMatrix();
    }
}
