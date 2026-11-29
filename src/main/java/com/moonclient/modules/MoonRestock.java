package com.moonclient.modules;

import com.moonclient.MoonClient;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

public class MoonRestock extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> threshold = sgGeneral.add(new IntSetting.Builder()
        .name("threshold")
        .description("Reponer cuando la pila tenga esta cantidad o menos, pero nunca si llega a cero.")
        .defaultValue(16)
        .min(1)
        .max(63)
        .sliderMin(1)
        .sliderMax(63)
        .build()
    );

    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("Ticks de espera entre reposiciones.")
        .defaultValue(2)
        .min(0)
        .max(20)
        .sliderMin(0)
        .sliderMax(20)
        .build()
    );

    private int cooldown = 0;

    public MoonRestock() {
        super(MoonClient.CATEGORY, "MoonRestock",
            "Repone pilas de la hotbar antes de que se terminen.");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        // No tocar inventarios abiertos ni interfaces de otros contenedores.
        if (mc.currentScreen != null) return;

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        // Evitar interferir con objetos que el jugador tenga en el cursor.
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;

        // Revisar los nueve espacios de la hotbar.
        for (int hotbarSlot = 0; hotbarSlot < 9; hotbarSlot++) {
            ItemStack hotbarStack = mc.player.getInventory().getStack(hotbarSlot);

            // Regla importante: una ranura vacía nunca se repone.
            if (hotbarStack.isEmpty()) continue;

            if (hotbarStack.getCount() > threshold.get()) continue;

            // Buscar el mismo objeto en el inventario principal (slots 9-35).
            for (int inventorySlot = 9; inventorySlot < 36; inventorySlot++) {
                ItemStack inventoryStack = mc.player.getInventory().getStack(inventorySlot);

                if (inventoryStack.isEmpty()) continue;

                // Compara también los componentes para no mezclar variantes.
                if (!ItemStack.areItemsAndComponentsEqual(hotbarStack, inventoryStack)) continue;

                // PlayerScreenHandler: hotbar 36-44, inventario 9-35.
                int screenHotbarSlot = 36 + hotbarSlot;
                int syncId = mc.player.currentScreenHandler.syncId;

                // Recoger la pila de reserva, completar la hotbar y devolver sobrantes.
                mc.interactionManager.clickSlot(
                    syncId, inventorySlot, 0, SlotActionType.PICKUP, mc.player
                );

                mc.interactionManager.clickSlot(
                    syncId, screenHotbarSlot, 0, SlotActionType.PICKUP, mc.player
                );

                mc.interactionManager.clickSlot(
                    syncId, inventorySlot, 0, SlotActionType.PICKUP, mc.player
                );

                cooldown = delay.get();
                return;
            }
        }
    }

    @Override
    public void onDeactivate() {
        cooldown = 0;
    }
}
