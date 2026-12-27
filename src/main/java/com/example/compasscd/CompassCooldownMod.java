package com.example.compasscd;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public class CompassCooldownMod implements ClientModInitializer {
    private static final Pattern WAYPOINT_PATTERN =
            Pattern.compile("Найдено сокровище по координатам:\\s*(-?\\d+),\\s*(-?\\d+)");

    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> onTooltip(stack, lines));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChatMessage(message);
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> onChatMessage(message));
    }

    private void onTooltip(ItemStack stack, List<Component> lines) {
        if (stack.isEmpty()) return;
        if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("compass")) return;

        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return;

        CompoundTag radar = data.copyTag().getCompoundOrEmpty("region-radar");
        long delay = radar.getLongOr("delay", 0L);
        if (delay <= 0L) return;

        long remaining = delay - System.currentTimeMillis();
        if (remaining <= 0L) {
            lines.add(Component.literal("[КД: готово]").withStyle(ChatFormatting.GREEN));
            return;
        }

        long total = remaining / 1000L;
        String text = String.format("[КД: %dч. %02dм. %02dс.]", total / 3600, total / 60 % 60, total % 60);
        lines.add(Component.literal(text).withStyle(ChatFormatting.RED));
    }

    private void onChatMessage(Component message) {
        Matcher matcher = WAYPOINT_PATTERN.matcher(message.getString());
        if (!matcher.find() || !XaeroIntegration.isAvailable()) return;

        int x = Integer.parseInt(matcher.group(1));
        int z = Integer.parseInt(matcher.group(2));
        Minecraft client = Minecraft.getInstance();
        int y = client.player != null ? (int) client.player.getY() : 64;
        XaeroIntegration.removeWaypointsByName("Сокровище");
        XaeroIntegration.addWaypoint(x, y, z, "Сокровище");
    }
}
