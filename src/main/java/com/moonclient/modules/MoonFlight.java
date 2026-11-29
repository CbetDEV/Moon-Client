package com.moonclient.modules;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;

public class MoonFlight extends Module {
    public MoonFlight() {
        super(com.moonclient.MoonClient.CATEGORY, "MoonFlight", "Vuelo personalizado para MoonClient.");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null) return;
        mc.player.getAbilities().flying = true;
    }

    @Override
    public void onDeactivate() {
        if (mc.player == null) return;
        if (!mc.player.getAbilities().creativeMode) {
            mc.player.getAbilities().flying = false;
        }
    }
}
