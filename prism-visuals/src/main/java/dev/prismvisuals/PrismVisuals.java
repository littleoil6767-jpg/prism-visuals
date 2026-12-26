package dev.prismvisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;

public final class PrismVisuals implements ClientModInitializer {
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("prismvisuals", path);
    }

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyMapping menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.prismvisuals.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT,
                KeyMapping.Category.register(id("main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.gui.screen() == null) client.gui.setScreen(new MenuScreen());
            }
            Combat.tick(client);
        });

        // Observes the player's own attacks. It never triggers, cancels or changes them.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && entity instanceof LivingEntity target) Combat.onAttack(player, target);
            return InteractionResult.PASS;
        });

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("hud"), Hud::render);

        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
            if (!Hud.crosshair(g)) original.extractRenderState(g, delta);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, original -> (g, delta) -> {
            if (!Config.on("health") || !Config.flag("health", "hide")) original.extractRenderState(g, delta);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.ARMOR_BAR, original -> (g, delta) -> {
            if (!Config.on("armor") || !Config.flag("armor", "hide")) original.extractRenderState(g, delta);
        });
    }
}
