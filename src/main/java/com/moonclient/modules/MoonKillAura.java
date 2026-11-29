package com.moonclient.modules;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;

public class MoonKillAura extends Module {
    public MoonKillAura() {
        super(com.moonclient.MoonClient.CATEGORY, "MoonKillAura",
            "Ataca automáticamente a los jugadores cercanos.");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        if (mc.player.getAttackCooldownProgress(0.5f) < 0.9f) return;

        PlayerEntity target = null;
        double bestDistance = 4.5 * 4.5;

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator()) continue;

            double distance = mc.player.squaredDistanceTo(player);

            if (distance < bestDistance) {
                bestDistance = distance;
                target = player;
            }
        }

        if (target == null) return;

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
    }
}
