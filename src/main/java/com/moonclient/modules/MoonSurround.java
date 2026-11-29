package com.moonclient.modules;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.world.BlockUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public class MoonSurround extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> rotate = sgGeneral.add(new BoolSetting.Builder()
        .name("rotate")
        .description("Gira hacia los bloques que coloca.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> placeBottom = sgGeneral.add(new BoolSetting.Builder()
        .name("place-bottom")
        .description("Coloca obsidiana debajo de tus pies.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> doubleSurround = sgGeneral.add(new BoolSetting.Builder()
        .name("double-surround")
        .description("Intenta colocar una segunda capa.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Integer> blocksPerTick = sgGeneral.add(new IntSetting.Builder()
        .name("blocks-per-tick")
        .description("Cantidad máxima de bloques por tick.")
        .defaultValue(4)
        .min(1)
        .sliderMax(8)
        .build()
    );

    private static final Direction[] DIRECTIONS = {
        Direction.NORTH, Direction.SOUTH,
        Direction.EAST, Direction.WEST
    };

    public MoonSurround() {
        super(com.moonclient.MoonClient.CATEGORY, "MoonSurround",
            "Coloca obsidiana automáticamente alrededor del jugador.");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        FindItemResult obsidian = InvUtils.findInHotbar(Items.OBSIDIAN);
        if (!obsidian.found()) return;

        BlockPos center = mc.player.getBlockPos();
        int placed = 0;

        for (Direction direction : DIRECTIONS) {
            BlockPos pos = center.offset(direction);

            if (placeBlock(pos, obsidian)) {
                placed++;
                if (placed >= blocksPerTick.get()) return;
            }
        }

        if (placeBottom.get()) {
            BlockPos below = center.down();
            if (placeBlock(below, obsidian)) {
                placed++;
                if (placed >= blocksPerTick.get()) return;
            }
        }

        if (doubleSurround.get()) {
            for (Direction direction : DIRECTIONS) {
                BlockPos pos = center.offset(direction).up();

                if (placeBlock(pos, obsidian)) {
                    placed++;
                    if (placed >= blocksPerTick.get()) return;
                }
            }
        }
    }

    private boolean placeBlock(BlockPos pos, FindItemResult obsidian) {
        if (!mc.world.getBlockState(pos).isReplaceable()) return false;
        if (!BlockUtils.canPlace(pos)) return false;

        return BlockUtils.place(pos, obsidian, rotate.get(), 50, true);
    }
}
