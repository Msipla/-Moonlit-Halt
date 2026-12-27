package dev.mispla.wayfarer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** A passenger's observation. The position is a suggestion, never a saved berth. */
final class VoyageSlip {
    private static final String KEY = "WayfarerSighting";

    static boolean blank(ItemStack stack) { return stack.is(Items.PAPER) && !stack.hasTag(); }

    static boolean marked(ItemStack stack) {
        return stack.is(Items.PAPER) && stack.hasTag() && stack.getTag().contains(KEY, 10);
    }

    static BlockPos preview(ItemStack stack, Level world) {
        if (!marked(stack)) return null;
        var data = stack.getTag().getCompound(KEY);
        if (!data.contains("Position", 4) || !world.dimension().location().toString().equals(data.getString("Dimension")))
            return null;
        var pos = BlockPos.of(data.getLong("Position"));
        return world.getWorldBorder().isWithinBounds(pos) ? new BlockPos(pos.getX(), 0, pos.getZ()) : null;
    }

    private static StringTag line(Component text) {
        return StringTag.valueOf(Component.Serializer.toJson(text));
    }

    static String write(ServerPlayer player, BlockPos pos, Design ship) {
        var held = player.getMainHandItem();
        if (!blank(held)) return "请手持普通纸张";
        if (player.getCooldowns().isOnCooldown(Items.PAPER)) return "墨迹未干";
        var world = player.serverLevel();
        var sight = LogStamp.observe(world, pos);
        if (sight.biome() == null) return "此处地貌尚未载入";
        var slip = new ItemStack(Items.PAPER);
        slip.setHoverName(Component.literal("沿途笺  ·  ").append(sight.landscape()).withStyle(ChatFormatting.AQUA));
        var data = sight.write();
        data.putString("Dimension", world.dimension().location().toString());
        data.putLong("Position", pos.asLong());
        slip.getOrCreateTag().put(KEY, data);
        var lore = new ListTag();
        lore.add(line(Component.literal(ship.title + "   第 " + (Math.floorDiv(sight.time(),24000L)+1)
            + " 日   " + sight.clock() + " " + sight.sky()).withStyle(ChatFormatting.GOLD)));
        lore.add(line(Component.literal("X " + pos.getX() + "   Y " + pos.getY() + "   Z " + pos.getZ()).withStyle(ChatFormatting.WHITE)));
        lore.add(line(Component.literal("驻停后手持此笺打开航图，可预览此地").withStyle(ChatFormatting.GRAY)));
        slip.getOrCreateTagElement("display").put("Lore", lore);

        if (!player.isCreative() && held.getCount() == 1) player.setItemInHand(InteractionHand.MAIN_HAND, slip);
        else {
            var bag = player.getInventory();
            if (bag.getFreeSlot() < 0 || !bag.add(slip)) return "请先腾出一个背包空位";
            if (!player.isCreative()) held.shrink(1);
        }
        player.getCooldowns().addCooldown(Items.PAPER, 20);
        return "沿途笺已写好  ·  " + sight.clock() + "   " + pos.getX() + " / " + pos.getZ();
    }
}
