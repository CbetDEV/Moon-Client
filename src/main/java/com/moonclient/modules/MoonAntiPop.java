package com.moonclient.modules;

import com.moonclient.MoonClient;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.orbit.EventHandler;

public class MoonAntiPop extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> minHealth = sgGeneral.add(new DoubleSetting.Builder()
        .name("vida-minima")
        .description("Vida mínima para permitir AnchorAura.")
        .defaultValue(8.0)
        .min(1.0)
        .max(20.0)
        .sliderMin(1.0)
        .sliderMax(20.0)
        .build()
    );

    private final Setting<Boolean> antiFall = sgGeneral.add(new BoolSetting.Builder()
        .name("anti-fall")
        .description("Reinicia la distancia de caída local.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> protectAnchors = sgGeneral.add(new BoolSetting.Builder()
        .name("proteger-anchors")
        .description("Desactiva MoonAnchorAura si tu vida es baja.")
        .defaultValue(true)
        .build()
    );

    public MoonAntiPop() {
        super(MoonClient.CATEGORY, "MoonAntiPop",
            "Protección experimental contra daño propio y caídas.");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null) return;

        // Reinicio local de la distancia de caída.
        if (antiFall.get()) {
            mc.player.fallDistance = 0;
        }

        // Protección de vida para MoonAnchorAura.
        if (protectAnchors.get()
            && mc.player.getHealth() + mc.player.getAbsorptionAmount() <= minHealth.get()) {

            MoonAnchorAura anchor = Modules.get().get(MoonAnchorAura.class);

            if (anchor != null && anchor.isActive()) {
                anchor.toggle();
            }
        }
    }
}
