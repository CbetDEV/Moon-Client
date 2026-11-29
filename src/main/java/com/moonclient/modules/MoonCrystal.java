package com.moonclient.modules;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.entity.DamageUtils;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public class MoonCrystal extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgDamage = settings.createGroup("Damage");
    private final SettingGroup sgTiming = settings.createGroup("Timing");

    private final Setting<Double> targetRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("target-range")
        .defaultValue(12)
        .min(1)
        .sliderMax(20)
        .build()
    );

    private final Setting<Double> placeRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("place-range")
        .defaultValue(5)
        .min(1)
        .sliderMax(6)
        .build()
    );

    private final Setting<Double> breakRange = sgGeneral.add(new DoubleSetting.Builder()
        .name("break-range")
        .defaultValue(5)
        .min(1)
        .sliderMax(6)
        .build()
    );

    private final Setting<Boolean> doPlace = sgGeneral.add(new BoolSetting.Builder()
        .name("place")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> doBreak = sgGeneral.add(new BoolSetting.Builder()
        .name("break")
        .defaultValue(true)
        .build()
    );

    private final Setting<Double> minDamage = sgDamage.add(new DoubleSetting.Builder()
        .name("min-damage")
        .defaultValue(4)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private final Setting<Double> minBreakDamage = sgDamage.add(new DoubleSetting.Builder()
        .name("min-break-damage")
        .defaultValue(2.5)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private final Setting<Double> maxSelfDamage = sgDamage.add(new DoubleSetting.Builder()
        .name("max-self-damage")
        .defaultValue(8)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private final Setting<Double> maxFriendDamage = sgDamage.add(new DoubleSetting.Builder()
        .name("max-friend-damage")
        .defaultValue(8)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private final Setting<Boolean> antiSuicide = sgDamage.add(new BoolSetting.Builder()
        .name("anti-suicide")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> placeDelay = sgTiming.add(new IntSetting.Builder()
        .name("place-delay")
        .defaultValue(2)
        .min(0)
        .sliderMax(10)
        .build()
    );

    private final Setting<Integer> breakDelay = sgTiming.add(new IntSetting.Builder()
        .name("break-delay")
        .defaultValue(0)
        .min(0)
        .sliderMax(10)
        .build()
    );

    private int placeTimer;
    private int breakTimer;

    public MoonCrystal() {
        super(com.moonclient.MoonClient.CATEGORY, "MoonCrystal",
            "AutoCrystal con selección de daño y protección propia.");
    }

    @Override
    public void onActivate() {
        placeTimer = 0;
        breakTimer = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        if (placeTimer > 0) placeTimer--;
        if (breakTimer > 0) breakTimer--;

        PlayerEntity target = findTarget();
        if (target == null) return;

        if (doBreak.get() && breakTimer <= 0) {
            EndCrystalEntity crystal = findBestCrystal(target);

            if (crystal != null) {
                mc.interactionManager.attackEntity(mc.player, crystal);
                mc.player.swingHand(Hand.MAIN_HAND);
                breakTimer = breakDelay.get();
                return;
            }
        }

        if (doPlace.get() && placeTimer <= 0) {
            placeBestCrystal(target);
        }
    }

    private PlayerEntity findTarget() {
        PlayerEntity best = null;
        double bestDistance = targetRange.get() * targetRange.get();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator()) continue;
            if (Friends.get().isFriend(player)) continue;

            double distance = mc.player.squaredDistanceTo(player);

            if (distance < bestDistance) {
                bestDistance = distance;
                best = player;
            }
        }

        return best;
    }

    private EndCrystalEntity findBestCrystal(PlayerEntity target) {
        EndCrystalEntity best = null;
        double bestScore = 0;

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal)) continue;
            if (mc.player.distanceTo(crystal) > breakRange.get()) continue;

            BlockPos base = crystal.getBlockPos().down();
            Vec3d position = new Vec3d(crystal.getX(), crystal.getY(), crystal.getZ());

            double enemyDamage = DamageUtils.crystalDamage(target, position, false, base);
            double selfDamage = DamageUtils.crystalDamage(mc.player, position, false, base);

            if (enemyDamage < minBreakDamage.get()) continue;
            if (!safeDamage(selfDamage)) continue;
            if (damagesFriend(position, base)) continue;

            double score = enemyDamage - selfDamage * 0.5;

            if (score > bestScore) {
                bestScore = score;
                best = crystal;
            }
        }

        return best;
    }

    private void placeBestCrystal(PlayerEntity target) {
        FindItemResult crystalItem = InvUtils.findInHotbar(Items.END_CRYSTAL);
        if (!crystalItem.found()) return;

        BlockPos playerPos = mc.player.getBlockPos();

        BlockPos bestBase = null;
        double bestScore = 0;

        int radius = (int) Math.ceil(placeRange.get());

        for (int x = -radius; x <= radius; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos base = playerPos.add(x, y, z);

                    if (!isCrystalBase(base)) continue;
                    if (!mc.world.getBlockState(base.up()).isAir()) continue;
                    if (!mc.world.getBlockState(base.up(2)).isAir()) continue;

                    Vec3d crystalPos = new Vec3d(
                        base.getX() + 0.5,
                        base.getY() + 1.0,
                        base.getZ() + 0.5
                    );

                    if (mc.player.squaredDistanceTo(crystalPos) >
                        placeRange.get() * placeRange.get()) continue;

                    if (isBlocked(base)) continue;

                    double enemyDamage = DamageUtils.crystalDamage(
                        target, crystalPos, false, base
                    );

                    double selfDamage = DamageUtils.crystalDamage(
                        mc.player, crystalPos, false, base
                    );

                    if (enemyDamage < minDamage.get()) continue;
                    if (!safeDamage(selfDamage)) continue;
                    if (damagesFriend(crystalPos, base)) continue;

                    double score = enemyDamage - selfDamage * 0.5;

                    if (score > bestScore) {
                        bestScore = score;
                        bestBase = base;
                    }
                }
            }
        }

        if (bestBase == null) return;

        InvUtils.swap(crystalItem.slot(), false);

        Vec3d hitPos = new Vec3d(
            bestBase.getX() + 0.5,
            bestBase.getY() + 1.0,
            bestBase.getZ() + 0.5
        );

        mc.interactionManager.interactBlock(
            mc.player,
            Hand.MAIN_HAND,
            new BlockHitResult(hitPos, Direction.UP, bestBase, false)
        );

        mc.player.swingHand(Hand.MAIN_HAND);
        placeTimer = placeDelay.get();
    }

    private boolean isCrystalBase(BlockPos pos) {
        return mc.world.getBlockState(pos).isOf(Blocks.OBSIDIAN)
            || mc.world.getBlockState(pos).isOf(Blocks.BEDROCK);
    }

    private boolean isBlocked(BlockPos base) {
        Box box = new Box(
            base.getX(),
            base.getY() + 1,
            base.getZ(),
            base.getX() + 1,
            base.getY() + 3,
            base.getZ() + 1
        );

        for (Entity entity : mc.world.getEntities()) {
            if (entity.getBoundingBox().intersects(box)) return true;
        }

        return false;
    }

    private boolean safeDamage(double damage) {
        double health = mc.player.getHealth() + mc.player.getAbsorptionAmount();

        if (damage > maxSelfDamage.get()) return false;

        return !antiSuicide.get() || damage < health;
    }

    private boolean damagesFriend(Vec3d position, BlockPos base) {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.isAlive()) continue;
            if (!Friends.get().isFriend(player)) continue;

            double damage = DamageUtils.crystalDamage(
                player, position, false, base
            );

            if (damage > maxFriendDamage.get()) return true;
        }

        return false;
    }
}

