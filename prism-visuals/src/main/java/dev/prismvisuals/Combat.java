package dev.prismvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Turns the results of the player's own hits into visual state. */
final class Combat {
    private Combat() {}

    record Number(Vec3 pos, String text, boolean crit, long born, float drift) {}

    private static final class Target {
        final LivingEntity entity;
        float health;
        int hurtTime;
        long attacked;
        boolean crit, pending;

        Target(LivingEntity e) {
            entity = e;
            health = e.getHealth() + e.getAbsorptionAmount();
            hurtTime = e.hurtTime;
        }
    }

    private static final Map<Integer, Target> TARGETS = new HashMap<>();
    static final List<Number> NUMBERS = new ArrayList<>();
    static long lastHit, lastKill, lastHurt;
    static boolean lastHitCrit;
    static int combo;
    static String killName = "";
    private static int selfHurtTime;
    private static ClientLevel lastLevel;

    static void onAttack(Player player, LivingEntity entity) {
        Target t = TARGETS.computeIfAbsent(entity.getId(), k -> new Target(entity));
        t.attacked = Util.getMillis();
        t.pending = true;
        // Cosmetic prediction of a vanilla critical hit.
        t.crit = player.getAttackStrengthScale(0.5f) > 0.9f && player.fallDistance > 0 && !player.onGround()
                && !player.onClimbable() && !player.isInWater() && !player.isPassenger()
                && !player.isSprinting() && !player.hasEffect(MobEffects.BLINDNESS);
    }

    static void tick(Minecraft client) {
        if (client.level != lastLevel) {
            lastLevel = client.level;
            TARGETS.clear();
            NUMBERS.clear();
            combo = 0;
            selfHurtTime = 0;
        }
        if (client.player == null || client.level == null) return;
        long now = Util.getMillis();

        if (client.player.hurtTime > selfHurtTime) {
            lastHurt = now;
            combo = 0;
        }
        selfHurtTime = client.player.hurtTime;
        if (combo > 0 && now - lastHit > Config.num("combo", "timeout") * 1000) combo = 0;
        NUMBERS.removeIf(n -> now - n.born() > Config.num("damage", "time") * 1000);

        var it = TARGETS.values().iterator();
        while (it.hasNext()) {
            Target t = it.next();
            LivingEntity e = t.entity;
            boolean recent = now - t.attacked < 1500;
            float health = e.getHealth() + e.getAbsorptionAmount();
            float lost = t.health - health;
            boolean hurt = e.hurtTime > t.hurtTime;

            if (recent && t.pending && (hurt || lost > 0.01f)) {
                t.pending = false;
                hit(client, e, t.crit, now);
            }
            if (recent && lost > 0.01f && Config.on("damage")) {
                if (NUMBERS.size() >= 40) NUMBERS.remove(0);
                float drift = ThreadLocalRandom.current().nextFloat(-0.4f, 0.4f);
                NUMBERS.add(new Number(e.position().add(0, e.getBbHeight() + 0.2, 0),
                        String.format("%.1f", lost), t.crit, now, drift));
            }
            t.health = health;
            t.hurtTime = e.hurtTime;

            if (e.isDeadOrDying()) {
                if (now - t.attacked < 3000) kill(client, e, now);
                it.remove();
            } else if (e.isRemoved() || now - t.attacked > 5000) {
                it.remove();
            }
        }
    }

    private static void hit(Minecraft client, LivingEntity e, boolean crit, long now) {
        lastHit = now;
        lastHitCrit = crit;
        combo++;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);

        if (Config.on("hitparticles")) {
            int style = (int) Config.num("hitparticles", "style");
            for (int i = 0; i < (int) Config.num("hitparticles", "amount"); i++) {
                ParticleOptions p = switch (style) {
                    case 1 -> ParticleTypes.CRIT;
                    case 2 -> ParticleTypes.ENCHANTED_HIT;
                    default -> new DustParticleOptions(Gfx.palette("hitparticles", rng.nextFloat()),
                            Config.f("hitparticles", "size"));
                };
                scatter(client, p, c, 0.45, 0.2);
            }
        }
        if (crit && Config.on("critparticles")) {
            var p = new DustParticleOptions(Config.rgb("critparticles", "color"), Config.f("critparticles", "size"));
            for (int i = 0; i < (int) Config.num("critparticles", "amount"); i++) scatter(client, p, c, 0.7, 0.3);
        }
    }

    private static void scatter(Minecraft client, ParticleOptions p, Vec3 c, double spread, double speed) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        client.level.addParticle(p,
                c.x + r.nextDouble(-spread, spread), c.y + r.nextDouble(-spread, spread), c.z + r.nextDouble(-spread, spread),
                r.nextDouble(-speed, speed), r.nextDouble(-speed, speed), r.nextDouble(-speed, speed));
    }

    private static void kill(Minecraft client, LivingEntity e, long now) {
        if (!Config.on("kill")) return;
        lastKill = now;
        killName = e.getName().getString();
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        int style = (int) Config.num("kill", "style");
        var dust = new DustParticleOptions(Config.rgb("kill", "color"), 1.8f);
        for (int i = 0; i < 70; i++) {
            double a = i * 0.45;
            switch (style) {
                case 1 -> client.level.addParticle(i % 2 == 0 ? dust : ParticleTypes.END_ROD,
                        c.x + Math.cos(a) * 0.5, c.y - 1 + i * 0.07, c.z + Math.sin(a) * 0.5, 0, 0.05, 0);
                case 2 -> scatter(client, i % 3 == 0 ? ParticleTypes.HEART : dust, c, 0.9, 0.1);
                case 3 -> client.level.addParticle(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : dust,
                        c.x, c.y, c.z, Math.cos(a) * 0.15, 0.02 + (i % 5) * 0.02, Math.sin(a) * 0.15);
                default -> scatter(client, i % 2 == 0 ? ParticleTypes.END_ROD : dust, c, 0.3, 0.35);
            }
        }
        if (Config.flag("kill", "sound")) {
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f));
        }
    }
}
