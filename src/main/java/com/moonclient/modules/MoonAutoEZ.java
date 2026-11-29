package com.moonclient.modules;

import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;

import java.util.LinkedList;
import java.util.List;
import java.util.Random;

public class MoonAutoEZ extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgKill = settings.createGroup("Kill");
    private final SettingGroup sgPop = settings.createGroup("Pop");

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("enemy-range")
        .description("Distancia máxima para detectar enemigos.")
        .defaultValue(25)
        .min(0)
        .sliderMax(50)
        .build()
    );

    private final Setting<Integer> tickDelay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("Ticks entre mensajes.")
        .defaultValue(50)
        .min(0)
        .sliderMax(100)
        .build()
    );

    private final Setting<Boolean> kill = sgKill.add(new BoolSetting.Builder()
        .name("kill")
        .description("Enviar mensaje cuando un enemigo muere.")
        .defaultValue(true)
        .build()
    );

    private final Setting<List<String>> killMessages = sgKill.add(new StringListSetting.Builder()
        .name("kill-messages")
        .description("Mensajes enviados al detectar una muerte.")
        .defaultValue(List.of(
            "%player% papeado por MoonClient",
            "%player% no estaba preparado 🌙",
            "GG %player% ez"
        ))
        .build()
    );

    private final Setting<Boolean> pop = sgPop.add(new BoolSetting.Builder()
        .name("pop")
        .description("Enviar mensaje cuando un enemigo pierde un tótem.")
        .defaultValue(true)
        .build()
    );

    private final Setting<List<String>> popMessages = sgPop.add(new StringListSetting.Builder()
        .name("pop-messages")
        .description("Mensajes enviados cuando un enemigo popeó.")
        .defaultValue(List.of(
            "Le rompiste el tótem a %player% 🌙",
            "%player% acaba de popear 💀",
            "Pop pop %player%!"
        ))
        .build()
    );

    private final Random random = new Random();
    private final List<Message> messageQueue = new LinkedList<>();

    private int lastKillMessage = -1;
    private int lastPopMessage = -1;
    private int timer;
    private boolean lastState;
    private String targetName;

    public MoonAutoEZ() {
        super(com.moonclient.MoonClient.CATEGORY, "MoonAutoEZ",
            "Envía mensajes automáticos al detectar kills y pops.");
    }

    @Override
    public void onActivate() {
        timer = 0;
        lastState = false;
        lastKillMessage = -1;
        lastPopMessage = -1;
        targetName = null;
        messageQueue.clear();
    }

    @Override
    public void onDeactivate() {
        messageQueue.clear();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) return;

        timer++;

        if (kill.get() && anyDead(range.get())) {
            if (!lastState) {
                lastState = true;
                sendKillMessage();
            }
        } else {
            lastState = false;
        }

        if (timer >= tickDelay.get() && !messageQueue.isEmpty()) {
            Message message = messageQueue.remove(0);
            ChatUtils.sendPlayerMsg(message.text());
            timer = 0;

            if (message.kill()) {
                messageQueue.removeIf(Message::kill);
            }
        }
    }

    @EventHandler
    private void onReceive(PacketEvent.Receive event) {
        if (!(event.packet instanceof EntityStatusS2CPacket packet)) return;
        if (packet.getStatus() != 35) return;
        if (mc.player == null || mc.world == null || !pop.get()) return;

        Entity entity = packet.getEntity(mc.world);

        if (!(entity instanceof PlayerEntity player)) return;
        if (player == mc.player || Friends.get().isFriend(player)) return;

        if (mc.player.getEntityPos().distanceTo(player.getEntityPos()) > range.get()) return;

        sendPopMessage(player.getName().getString());
    }

    private boolean anyDead(double maxRange) {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || Friends.get().isFriend(player)) continue;

            if (player.getEntityPos().distanceTo(mc.player.getEntityPos()) > maxRange) continue;

            if (player.getHealth() <= 0) {
                targetName = player.getName().getString();
                return true;
            }
        }

        return false;
    }

    private void sendKillMessage() {
        List<String> messages = killMessages.get();
        if (messages.isEmpty()) return;

        int index = random.nextInt(messages.size());

        if (messages.size() > 1 && index == lastKillMessage) {
            index = (index + 1) % messages.size();
        }

        lastKillMessage = index;

        String text = messages.get(index)
            .replace("%player%", targetName == null ? "You" : targetName);

        messageQueue.add(0, new Message(text, true));
    }

    private void sendPopMessage(String playerName) {
        List<String> messages = popMessages.get();
        if (messages.isEmpty()) return;

        int index = random.nextInt(messages.size());

        if (messages.size() > 1 && index == lastPopMessage) {
            index = (index + 1) % messages.size();
        }

        lastPopMessage = index;

        String text = messages.get(index).replace("%player%", playerName);

        messageQueue.add(new Message(text, false));
    }

    private record Message(String text, boolean kill) {
    }
}
