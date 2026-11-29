package com.moonclient.modules;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.entity.DamageUtils;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.world.BlockUtils;
import meteordevelopment.orbit.EventHandler;

import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class MoonAnchorAura extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .description("Distancia máxima para seleccionar objetivos.")
        .defaultValue(5.5)
        .min(1)
        .sliderMax(10)
        .build()
    );

    private final Setting<Double> placeRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("place-range")
        .description("Distancia máxima para colocar o utilizar anclas.")
        .defaultValue(5.5)
        .min(1)
        .sliderMax(7)
        .build()
    );

    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("Ticks entre acciones.")
        .defaultValue(2)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private final Setting<Double> minDamage = sgGeneral.add(new DoubleSetting.Builder()
        .name("min-damage")
        .description("Daño mínimo requerido al objetivo.")
        .defaultValue(8)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private final Setting<Double> maxSelfDamage = sgGeneral.add(new DoubleSetting.Builder()
        .name("max-self-damage")
        .description("Daño propio máximo permitido.")
        .defaultValue(6)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private final Setting<Double> minRatio = sgGeneral.add(new DoubleSetting.Builder()
        .name("min-ratio")
        .description("Relación mínima entre daño al objetivo y daño propio.")
        .defaultValue(2)
        .min(0)
        .sliderMax(5)
        .build()
    );

    private final Setting<Integer> glowstoneCharges = sgGeneral.add(new IntSetting.Builder()
        .name("glowstone-charges")
        .description("Cantidad de cargas de Glowstone antes de explotar.")
        .defaultValue(4)
        .min(1)
        .max(4)
        .sliderMin(1)
        .sliderMax(4)
        .build()
    );
    private int timer;
    private int pendingTicks;

    private BlockPos pendingPos;
    private int pendingCharges;

    public MoonAnchorAura() {
        super(com.moonclient.MoonClient.CATEGORY, "MoonAnchorAura",
            "Coloca, carga y detona anclas automáticamente.");
    }

    @Override
    public void onActivate() {
        timer = 0;
        pendingTicks = 0;
        pendingPos = null;
    }

    @Override
    public void onDeactivate() {
        pendingPos = null;
        pendingTicks = 0;
        InvUtils.swapBack();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        if (handlePendingCharge()) return;

        if (timer > 0) {
            timer--;
            return;
        }

        PlayerEntity target = findTarget();
        if (target == null) return;

        Candidate candidate = findBestPosition(target);
        if (candidate == null) return;

        BlockPos pos = candidate.pos();

        if (mc.player.squaredDistanceTo(Vec3d.ofCenter(pos)) >
            placeRange.get() * placeRange.get()) return;

        if (!mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)) {
            FindItemResult anchor = InvUtils.findInHotbar(Items.RESPAWN_ANCHOR);

            if (!anchor.found()) return;
            if (!BlockUtils.canPlace(pos)) return;

            if (BlockUtils.place(pos, anchor, true, 50, true)) {
                timer = delay.get();
            }

            return;
        }

        int charges = mc.world.getBlockState(pos).get(RespawnAnchorBlock.CHARGES);

        if (charges < glowstoneCharges.get()) {
            chargeAnchor(pos, charges);
            return;
        }

        if (mc.world.getRegistryKey().equals(World.NETHER)) return;

        explodeAnchor(pos);
    }

    private boolean handlePendingCharge() {
        if (pendingPos == null) return false;

        if (!mc.world.getBlockState(pendingPos).isOf(Blocks.RESPAWN_ANCHOR)) {
            clearPending();
            return false;
        }

        int currentCharges = mc.world.getBlockState(pendingPos)
            .get(RespawnAnchorBlock.CHARGES);

        if (currentCharges > pendingCharges) {
            clearPending();
            timer = delay.get();
            return true;
        }

        if (pendingTicks++ < 10) return true;

        clearPending();
        timer = 2;
        return true;
    }

    private void clearPending() {
        pendingPos = null;
        pendingTicks = 0;
    }

    private void chargeAnchor(BlockPos pos, int charges) {
        FindItemResult glowstone = InvUtils.findInHotbar(Items.GLOWSTONE);
        if (!glowstone.found()) return;

        Hand hand = glowstone.isOffhand() ? Hand.OFF_HAND : Hand.MAIN_HAND;

        if (!glowstone.isOffhand()) {
            if (!InvUtils.swap(glowstone.slot(), true)) return;
        }

        mc.interactionManager.interactBlock(
            mc.player,
            hand,
            new BlockHitResult(
                Vec3d.ofCenter(pos),
                Direction.UP,
                pos,
                false
            )
        );

        mc.player.swingHand(hand);
        InvUtils.swapBack();

        pendingPos = pos.toImmutable();
        pendingCharges = charges;
        pendingTicks = 0;
    }

        private void explodeAnchor(BlockPos pos) {
        if (mc.world.getRegistryKey().equals(World.NETHER)) return;

        if (!mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)) return;

        int charges = mc.world.getBlockState(pos).get(RespawnAnchorBlock.CHARGES);
        if (charges < glowstoneCharges.get()) return;

        int slot = -1;

        // Preferir una ranura vacía para interactuar con la mano principal.
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                slot = i;
                break;
            }
        }

        // Si no hay ranuras vacías, usar cualquier objeto que no sea Glowstone.
        if (slot == -1) {
            for (int i = 0; i < 9; i++) {
                if (!mc.player.getInventory().getStack(i).isOf(Items.GLOWSTONE)) {
                    slot = i;
                    break;
                }
            }
        }

        if (slot == -1) return;
        if (!InvUtils.swap(slot, true)) return;

        BlockHitResult hit = new BlockHitResult(
            new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5),
            Direction.UP,
            pos,
            false
        );

        BlockUtils.interact(hit, Hand.MAIN_HAND, true);

        InvUtils.swapBack();
        timer = delay.get();
    }

    private PlayerEntity findTarget() {
        PlayerEntity best = null;
        double bestDistance = range.get() * range.get();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator()) continue;

            double distance = mc.player.squaredDistanceTo(player);

            if (distance < bestDistance) {
                bestDistance = distance;
                best = player;
            }
        }

        return best;
    }

    private Candidate findBestPosition(PlayerEntity target) {
        BlockPos targetPos = target.getBlockPos();

        Direction[] directions = {
            Direction.NORTH,
            Direction.SOUTH,
            Direction.EAST,
            Direction.WEST
        };

        Candidate best = null;
        double bestDamage = 0;

        for (Direction direction : directions) {
            BlockPos pos = targetPos.offset(direction);

            boolean isAnchor = mc.world.getBlockState(pos)
                .isOf(Blocks.RESPAWN_ANCHOR);

            if (!isAnchor && !BlockUtils.canPlace(pos)) continue;

            double damage = DamageUtils.anchorDamage(target, Vec3d.ofCenter(pos));
            double selfDamage = DamageUtils.anchorDamage(
                mc.player,
                Vec3d.ofCenter(pos)
            );

            if (damage < minDamage.get()) continue;
            if (selfDamage > maxSelfDamage.get()) continue;

            double ratio = selfDamage <= 0 ? Double.POSITIVE_INFINITY :
                damage / selfDamage;

            if (ratio < minRatio.get()) continue;

            if (damage > bestDamage) {
                bestDamage = damage;
                best = new Candidate(pos.toImmutable(), damage, selfDamage);
            }
        }

        return best;
    }

    private record Candidate(BlockPos pos, double damage, double selfDamage) {
    }
}


