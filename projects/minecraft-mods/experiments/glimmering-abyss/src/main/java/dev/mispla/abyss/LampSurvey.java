package dev.mispla.abyss;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.block.LadderBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.ArrayList;
import java.util.List;

/** The original ladder and its backing lights are the landmarks, including in existing saves. */
final class LampSurvey {
    private static final String KEY = "AbyssLampSurvey";
    private static final int LIMIT = 32;
    private static final int RANGE = 112;

    static void initialize() {
        UseBlockCallback.EVENT.register(LampSurvey::use);
    }

    private static ActionResult use(PlayerEntity player, World world, Hand hand, BlockHitResult hit) {
        ItemStack held = player.getStackInHand(hand);
        boolean paper = held.isOf(Items.PAPER);
        if (player.isSpectator() || (!paper && !(held.isOf(Items.WRITTEN_BOOK) && held.getSubNbt(KEY) != null)))
            return ActionResult.PASS;
        BlockPos rung = litRung(world, hit.getBlockPos());
        if (rung == null) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        var server = (ServerWorld) world;
        if (!(server.getChunkManager().getChunkGenerator().getBiomeSource() instanceof NaturalAbyssBiomeSource source)
                || !source.lampStations()) return ActionResult.PASS;

        BlockPos foot = rung;
        while (foot.getY() > world.getBottomY() && world.getBlockState(foot.down()).isOf(Blocks.LADDER))
            foot = foot.down();
        if (foot.getY() > 10 || !backlit(world, foot)) return ActionResult.PASS;
        int rise = rung.getY() - foot.getY();
        if (paper && rise != 0) {
            player.sendMessage(Text.literal("纸页要在最下方的井灯上装订。"), true);
            return ActionResult.CONSUME;
        }
        ItemStack book = paper ? new ItemStack(Items.WRITTEN_BOOK) : held;
        NbtCompound data = book.getOrCreateSubNbt(KEY);
        List<Long> visits = new ArrayList<>();
        for (long v : data.getLongArray("Stations")) visits.add(v);
        if (rise == 0 && !visits.contains(foot.asLong()) && visits.size() < LIMIT) visits.add(foot.asLong());
        if (visits.isEmpty()) return ActionResult.PASS;
        if (rise >= 16 && visits.contains(foot.asLong()) && rise > data.getInt("Rise")) {
            data.putInt("Rise", rise);
            data.putLong("Gauge", foot.asLong());
        }
        data.putLongArray("Stations", visits);
        BlockPos home = BlockPos.fromLong(visits.get(0));
        boolean ready = visits.size() >= 3 && data.getInt("Rise") >= 16;
        boolean reward = ready && !data.getBoolean("Returned") && rise == 0 && home.equals(foot);
        if (reward) data.putBoolean("Returned", true);
        boolean dawn = rise >= 16 && data.contains("NightStation") && data.getLong("NightStation") == foot.asLong()
                && !data.getBoolean("ClockIssued");
        if (dawn) data.putBoolean("ClockIssued", true);
        BlockPos next = ready && !data.getBoolean("Returned") ? home : nearest(server, foot, visits);
        String lead = next == null ? "附近尚无可辨认的新井灯。可以循地表井标继续走，在另一处井底直接盖印。"
                : bearing(foot, next) + "约 " + Math.round(Math.sqrt(horizontalDistance(foot, next)))
                + " 格，井底 " + coords(next) + "。途中择路，见水可绕行。";
        writeBook(book, visits, data, lead);
        if (paper) {
            if (!player.getAbilities().creativeMode) held.decrement(1);
            if (held.isEmpty()) player.setStackInHand(hand, book);
            else player.getInventory().offerOrDrop(book);
        }
        if (reward) {
            ItemStack compass = new ItemStack(Items.COMPASS);
            var tag = compass.getOrCreateNbt();
            tag.put("LodestonePos", NbtHelper.fromBlockPos(home));
            tag.putString("LodestoneDimension", world.getRegistryKey().getValue().toString());
            tag.putBoolean("LodestoneTracked", false);
            compass.setCustomName(Text.literal("回灯针 · 首站"));
            player.getInventory().offerOrDrop(compass);
        }
        if (dawn) {
            var clock = new ItemStack(Items.CLOCK);
            clock.setCustomName(Text.literal("夜班怀表"));
            player.getInventory().offerOrDrop(clock);
        }
        String notice = dawn ? "晨班收到。深处不见天光，怀表仍能辨认晨昏。" : reward ? "巡回已交班。回灯针指向你的首站。" : "已记 " + visits.size() + " 站 · 最高测点 +"
                + data.getInt("Rise") + " 格。翻开路簿查看线索。";
        player.sendMessage(Text.literal(notice), true);
        return ActionResult.CONSUME;
    }

    static void recordNight(ServerPlayerEntity player, BlockPos bed) {
        var world = player.getServerWorld();
        if (world.getRegistryKey() != World.OVERWORLD || !(world.getChunkManager().getChunkGenerator().getBiomeSource()
                instanceof NaturalAbyssBiomeSource source) || !source.lampStations()) return;
        for (Hand hand : Hand.values()) {
            ItemStack book = player.getStackInHand(hand);
            NbtCompound data = book.getSubNbt(KEY);
            if (!book.isOf(Items.WRITTEN_BOOK) || data == null || data.contains("NightStation")) continue;
            long[] stations = data.getLongArray("Stations");
            // Include home in the comparison to avoid crediting a neighbouring station.
            long shortest = 40L * 40 + 1;
            int index = -1;
            for (int i = 0; i < stations.length; i++) {
                BlockPos station = BlockPos.fromLong(stations[i]);
                long distance = horizontalDistance(bed, station);
                if (Math.abs(station.getY() - bed.getY()) <= 12 && distance < shortest) {
                    index = i;
                    shortest = distance;
                }
            }
            if (index <= 0) continue;
            data.putLong("NightStation", stations[index]);
            data.putLong("Bed", bed.asLong());
            data.putLong("Morning", world.getTimeOfDay() / 24000);
            writeBook(book, java.util.Arrays.stream(stations).boxed().toList(), data, data.getString("Lead"));
            player.sendMessage(Text.literal("天已亮。到本站井底上方第二盏灯交接晨班。"), false);
            break;
        }
    }

    private static boolean backlit(World w, BlockPos pos) {
        var state = w.getBlockState(pos);
        if (!state.isOf(Blocks.LADDER)) return false;
        var back = pos.offset(state.get(LadderBlock.FACING).getOpposite());
        return w.isChunkLoaded(back) && w.getBlockState(back).isOf(GlimmeringAbyss.WARM_WINDOW);
    }

    private static BlockPos litRung(World w, BlockPos pos) {
        if (backlit(w, pos)) return pos;
        // The crosshair often touches the rung above a backing light.
        if (w.getBlockState(pos).isOf(Blocks.LADDER) && backlit(w, pos.down())) return pos.down();
        if (w.getBlockState(pos).isOf(GlimmeringAbyss.WARM_WINDOW))
            for (Direction dir : Direction.Type.HORIZONTAL) {
                var beside = pos.offset(dir);
                if (w.isChunkLoaded(beside) && backlit(w, beside)
                        && w.getBlockState(beside).get(LadderBlock.FACING) == dir) return beside;
            }
        return null;
    }

    private static BlockPos nearest(ServerWorld w, BlockPos here, List<Long> visits) {
        // Inspect only resident FULL chunks on an explicit interaction. Most sections have no ladders.
        BlockPos best = null;
        long distance = (long) RANGE * RANGE + 1;
        for (int cx = (here.getX() - RANGE) >> 4; cx <= (here.getX() + RANGE) >> 4; cx++)
            for (int cz = (here.getZ() - RANGE) >> 4; cz <= (here.getZ() + RANGE) >> 4; cz++) {
                var chunk = w.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (int sy = -4; sy <= 0; sy++) {
                    var section = chunk.getSection(w.sectionCoordToIndex(sy));
                    if (!section.hasAny(s -> s.isOf(Blocks.LADDER))) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (!section.getBlockState(x, y, z).isOf(Blocks.LADDER)) continue;
                        var p = new BlockPos((cx << 4) + x, (sy << 4) + y, (cz << 4) + z);
                        long d = horizontalDistance(here, p);
                        if (p.getY() > 10 || d >= distance || visits.contains(p.asLong())
                                || w.getBlockState(p.down()).isOf(Blocks.LADDER) || !backlit(w, p)) continue;
                        best = p;
                        distance = d;
                    }
                }
            }
        return best;
    }

    private static long horizontalDistance(BlockPos a, BlockPos b) {
        long x = (long) b.getX() - a.getX(), z = (long) b.getZ() - a.getZ();
        return x * x + z * z;
    }

    private static String coords(BlockPos p) {
        return p.getX() + " / " + p.getY() + " / " + p.getZ();
    }

    private static String bearing(BlockPos a, BlockPos b) {
        int sector = Math.floorMod((int) Math.round(Math.atan2(b.getX() - a.getX(), a.getZ() - b.getZ()) / (Math.PI / 4)), 8);
        return List.of("北", "东北", "东", "东南", "南", "西南", "西", "西北").get(sector);
    }

    private static void page(NbtList pages, String text) {
        pages.add(NbtString.of(Text.Serializer.toJson(Text.literal(text))));
    }

    private static void writeBook(ItemStack book, List<Long> visits, NbtCompound data, String lead) {
        var tag = book.getOrCreateNbt();
        tag.putString("title", "岩台巡灯路簿");
        tag.putString("author", "岩台灯务所");
        tag.putBoolean("resolved", true);
        tag.putInt("generation", 2);
        var pages = new NbtList();
        data.putString("Lead", lead);
        if (data.contains("NightStation") && !data.getBoolean("ClockIssued")) {
            page(pages, "晨班交接\n\n回到 " + coords(BlockPos.fromLong(data.getLong("NightStation")))
                    + " 的井梯，向上攀十六格或更高。持簿轻碰梯背暖灯，领取报时的怀表。\n\n下一页是原巡线方向。");
        }
        page(pages, "巡灯手记　·　下一程\n\n" + lead + "\n\n已记 " + visits.size() + " 站　测深 +" + data.getInt("Rise") + " 格");
        page(pages, "交班约定\n\n持本簿碰各站井底的暖灯或灯前梯级。任一已记井上攀至第二盏灯，持簿测深。\n\n集齐三处井印和一次测深，回首站领回灯针。此后仍可续记，最多三十二站。");
        if (!data.contains("NightStation")) {
            page(pages, "夜班邀约\n\n登记第二站后，在首站以外任一已记井的井底四十格内，手持路簿睡到天亮。可以自带床。清晨到同井的高灯交班。");
        } else {
            page(pages, "客舍晨笺\n\n第 " + data.getLong("Morning") + " 日，床位 " + coords(BlockPos.fromLong(data.getLong("Bed")))
                    + "。\n\n" + (data.getBoolean("ClockIssued") ? "晨班收到。井下的表针和地上的太阳重新对上了。" : "天已亮。请去井壁高灯留下晨班签注。"));
        }
        if (data.contains("Gauge")) page(pages, "井尺拓记\n\n井底 " + coords(BlockPos.fromLong(data.getLong("Gauge")))
                + "\n\n最高实测 +" + data.getInt("Rise") + " 格。旧班组将暖灯嵌在梯背，供巡线人分段记高。");
        if (data.getBoolean("Returned")) page(pages, "合班回执\n\n出巡与回井的印迹已核对。把回灯针收好，走进下一片黑暗时，指针还认得第一扇亮窗。");
        for (int i = visits.size() - 1; i >= 0; i--)
            page(pages, (i == 0 ? "首站" : "第 " + (i + 1) + " 站") + "　·　井印\n\n" + coords(BlockPos.fromLong(visits.get(i))));
        tag.put("pages", pages);
    }
}
