package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A physical snapshot of the berth. Never look up the ship after disembarking. */
final class BerthCompass {
    private static final String MARK = "WayfarerBerth";

    static GlobalPos read(ItemStack item) {
        if (!item.is(Items.COMPASS)) return null;
        var tag = item.getTag();
        if (tag == null || !tag.getBoolean(MARK) || tag.getBoolean(CompassItem.TAG_LODESTONE_TRACKED))
            return null;
        return CompassItem.getLodestonePosition(tag);
    }

    static boolean accepts(ItemStack item) {
        return item.is(Items.COMPASS) && (!item.hasTag() || read(item) != null);
    }

    static ItemStack marked(ItemStack blank, GlobalPos here) {
        if (!accepts(blank)) return ItemStack.EMPTY;
        ItemStack needle = blank.copyWithCount(1);
        var tag = needle.getOrCreateTag();
        tag.putBoolean(MARK, true);
        tag.putString(CompassItem.TAG_LODESTONE_DIMENSION, here.dimension().location().toString());
        tag.put(CompassItem.TAG_LODESTONE_POS, NbtUtils.writeBlockPos(here.pos()));
        tag.putBoolean(CompassItem.TAG_LODESTONE_TRACKED, false);
        if (!needle.hasCustomHoverName())
            needle.setHoverName(Component.translatable("item.wayfarer.berth_compass"));
        return needle;
    }

    static String bind(ServerPlayer player, BlockPos berth, boolean replace) {
        var held = player.getMainHandItem();
        var here = GlobalPos.of(player.level().dimension(), berth);
        var old = read(held);
        if (!accepts(held) || replace != (old != null)) return "手中物品已变化，请重新确认";
        if (here.equals(old)) return "归泊针已指向这里";
        var needle = marked(held, here);
        if (held.getCount() == 1) {
            player.setItemInHand(InteractionHand.MAIN_HAND, needle);
        } else {
            var inv = player.getInventory();
            if (inv.getFreeSlot() < 0 || !inv.add(needle)) return "请先腾出一个背包空位";
            if (!player.isCreative()) held.shrink(1);
        }
        return "已记下泊位  ·  上岸后手持归泊针潜行查看方向";
    }

    // Vanilla player yaw 0 faces south, and +90 faces west.
    static double relative(double dx, double dz, float playerYaw) {
        return Pilotage.wrap(Pilotage.azimuth(dx, dz) - (playerYaw + 180));
    }
}
