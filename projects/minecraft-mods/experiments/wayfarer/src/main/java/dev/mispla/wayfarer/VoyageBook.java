package dev.mispla.wayfarer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;

/** A completed voyage can leave the ship as a normal readable, shelvable book.
 *  The optional route inside is only a chart draft. It never grants navigation privileges. */
final class VoyageBook {
    private static final String KEY = "WayfarerRoute";
    record Entry(long dayTime, int seconds, int mode, double peak, List<LogStamp> stamps) {
        Entry { stamps = List.copyOf(stamps); }

        void write(CompoundTag parent) {
            var data = new CompoundTag();
            data.putLong("DayTime", dayTime);
            data.putInt("Seconds", seconds);
            data.putInt("Mode", mode);
            data.putDouble("Peak", peak);
            if (!stamps.isEmpty()) {
                var entries = new ListTag();
                for (var stamp : stamps) entries.add(stamp.write());
                data.put("Observations", entries);
            }
            parent.put("Voyage", data);
        }

        static Entry read(CompoundTag parent) {
            if (!parent.contains("Voyage", 10)) return null;
            var data = parent.getCompound("Voyage");
            int mode = data.getInt("Mode");
            double speed = data.getDouble("Peak");
            if (mode < 0 || mode >= Hull.Mode.values().length || !Double.isFinite(speed) || speed < 0) return null;
            var entries = data.getList("Observations", 10);
            var stamps = new ArrayList<LogStamp>();
            if (entries.size() <= SailingPlan.MAX_POINTS) {
                for (int i = 0; i < entries.size(); i++) stamps.add(LogStamp.read(entries.getCompound(i)));
            }
            return new Entry(data.getLong("DayTime"), Math.max(0, data.getInt("Seconds")), mode, speed, stamps);
        }
    }

    private static String place(BlockPos point) {
        return point.getX() + " / " + point.getZ();
    }

    private static StringTag page(String words) {
        return StringTag.valueOf(Component.Serializer.toJson(Component.literal(words)));
    }

    static ItemStack print(ResourceKey<Level> dimension, Design design, Entry entry, List<BlockPos> route) {
        var book = new ItemStack(Items.WRITTEN_BOOK);
        var tag = book.getOrCreateTag();
        var from = route.get(0);
        var to = route.get(route.size() - 1);
        var day = Math.floorDiv(entry.dayTime, 24000L) + 1;
        int hour = (int)((Math.floorMod(entry.dayTime, 24000L) / 1000 + 6) % 24);
        String time = hour < 5 ? "夜航" : hour < 8 ? "晨光" : hour < 17 ? "白昼" : hour < 20 ? "暮色" : "夜航";
        long distance = Math.round(SailingPlan.length(from.getX() + .5, from.getZ() + .5, route.subList(1, route.size())));
        String speed = String.format(Locale.ROOT, "%.1f", entry.peak);
        tag.putString("title", time + "手记 · " + to.getX() + " / " + to.getZ());
        tag.putString("author", design.title);
        tag.putInt("generation", 0);
        tag.putBoolean("resolved", true);
        var pages = new ListTag();
        pages.add(page("   " + time + "手记\n   ───────\n\n" + design.title + "  ·  " + Hull.Mode.values()[entry.mode].title
            + "\n第 " + day + " 日抵达\n\n航线 " + distance + " 格\n用时 " + entry.seconds + " 秒\n峰值 " + speed
            + " m/s\n\n目的地\n" + place(to)));
        boolean observed = entry.stamps.size() == route.size();
        for (int i = 0; i < route.size(); i += 2) {
            var text = Component.literal("  沿途见闻   X / Z\n");
            for (int j = i; j < Math.min(i + 2, route.size()); j++) {
                String name = j == 0 ? "启程" : j == route.size() - 1 ? "抵达" : "航点 " + j;
                text.append(Component.literal("\n" + name).withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
                if (observed) {
                    var stamp = entry.stamps.get(j);
                    text.append("   " + stamp.clock() + " " + stamp.sky() + "\n").append(stamp.landscape());
                }
                text.append("\n" + place(route.get(j)) + "\n");
            }
            pages.add(StringTag.valueOf(Component.Serializer.toJson(text)));
        }
        pages.add(page("再走一次\n\n在起点或终点附近，手持本书，右击控制台打开航图。核对航点、行进模式和净空后，亲自下令启航。\n\n水道会变，旧航线不保证今天仍能通行。"));
        tag.put("pages", pages);
        var track = new CompoundTag();
        track.putString("Dimension", dimension.location().toString());
        track.putLongArray("Stops", route.stream().mapToLong(BlockPos::asLong).toArray());
        tag.put(KEY, track);
        return book;
    }

    static String copy(ServerPlayer player, Design design, Entry entry, List<BlockPos> home) {
        var blank = player.getMainHandItem();
        if (entry == null || home.size() < 2) return "先在航图上完成一次航行";
        if (!blank.is(Items.BOOK) || blank.hasTag()) return "请使用未命名的普通书";
        var route = new ArrayList<>(home);
        Collections.reverse(route);
        var written = print(player.level().dimension(), design, entry, route);
        if (!player.isCreative() && blank.getCount() == 1) {
            player.setItemInHand(InteractionHand.MAIN_HAND, written);
        } else {
            var inventory = player.getInventory();
            if (inventory.getFreeSlot() < 0 || !inventory.add(written)) return "请先腾出一个背包空位";
            if (!player.isCreative()) blank.shrink(1);
        }
        return "手记已誊好  ·  手持它打开航图可重走这条路";
    }

    static boolean isGuide(ItemStack held) {
        return held.is(Items.WRITTEN_BOOK) && held.hasTag() && held.getTag().contains(KEY, 10);
    }

    static List<BlockPos> preview(ItemStack held, ResourceKey<Level> dimension, WorldBorder border, double x, double z) {
        if (!isGuide(held)) return List.of();
        var data = held.getTag().getCompound(KEY);
        if (!dimension.location().toString().equals(data.getString("Dimension"))) return List.of();
        var points = data.getLongArray("Stops");
        if (points.length < 2 || points.length > SailingPlan.MAX_POINTS) return List.of();
        var route = new ArrayList<>(Arrays.stream(points).mapToObj(BlockPos::of).toList());
        for (var point : route)
            if (point.getY() != 0 || !border.isWithinBounds(point)) return List.of();
        double a = SailingPlan.distance(x, z, route.get(0));
        double b = SailingPlan.distance(x, z, route.get(route.size() - 1));
        if (Math.min(a, b) > 3) return List.of();
        if (b < a) Collections.reverse(route);
        return List.copyOf(route.subList(1, route.size()));
    }
}
