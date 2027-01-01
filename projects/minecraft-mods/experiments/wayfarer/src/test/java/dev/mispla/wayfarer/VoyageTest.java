package dev.mispla.wayfarer;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.border.WorldBorder;

/** In-memory vanilla item, NBT and packet checks. Does not open a save or a window. */
public final class VoyageTest {
    private static final List<BlockPos> POINTS = List.of(
        new BlockPos(420, 0, 446), new BlockPos(420, 0, 427), new BlockPos(423, 0, 402),
        new BlockPos(417, 0, 397), new BlockPos(420, 0, 368));

    private static void require(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static final LogStamp DAWN = new LogStamp(0,
        new net.minecraft.resources.ResourceLocation("minecraft", "ocean"), "雨");

    private static void doorOrder() {
        var bottom = new BlockPos(-16, 72, -42);
        var lower = Blocks.WARPED_DOOR.defaultBlockState();
        var upper = lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        for (boolean descending : new boolean[]{true, false}) {
            var order = new LinkedHashSet<BlockPos>();
            Hull.select(order, descending ? bottom.above() : bottom, descending ? upper : lower);
            require(order.size() == 1, "selection must not pull in unselected neighbours");
            Hull.select(order, bottom.west(), Blocks.STONE.defaultBlockState());
            Hull.select(order, descending ? bottom : bottom.above(), descending ? lower : upper);
            var positions = List.copyOf(order);
            require(positions.size() == 3 && positions.contains(bottom.west()) && positions.contains(bottom)
                && positions.indexOf(bottom) < positions.indexOf(bottom.above()), "move lower door first");
        }
    }

    private static void dockedCabins() {
        var windows = new Waterline.Volumes();
        var cabin = Room.stock(Design.ROVER);
        var longRoom = new Room(new BlockPos(-3, 0, -15), new BlockPos(3, 4, 15));
        var frame = new org.joml.Matrix4d();
        for (int index = 0; index <= 8; index++) {
            windows.size = 0;
            for (int i = 0; i <= 8; i++) {
                if (i == index) windows.add(frame.translation(0, 0, 14), longRoom);
                else windows.add(frame.translation(4 + i, 0, 0), cabin);
            }
            require(windows.size == 4, "clipping uniform limit");
            int local = 0;
            for (int i = 0; i < windows.size; i++) {
                if (windows.frames[i].m32() == 14 && windows.extents[i].z > 15) local++;
                else require(windows.frames[i].m30() <= 7, "kept distant ship");
            }
            require(local == 1, "player cabin lost among berthed ships");
        }
        windows.size = 0;
        windows.add(frame.translation(200, 0, 0), cabin);
        windows.add(frame.translation(Double.NaN, 0, 0), cabin);
        require(windows.size == 0, "distant or invalid frame");
    }

    private static void landfall() {
        var panel = new Landfall();
        var underway = new Chart.Fix(0, 0, POINTS.get(4), null, "", 32, 4, POINTS, true, List.of());
        var arrived = new Chart.Fix(-2.25, 11.5, null, null, Passage.ARRIVED, 0, 0, POINTS, true, List.of());
        var idle = new Chart.Fix(-2.25, 11.5, null, null, "", 0, 0, POINTS, true, List.of());
        require(!panel.update(arrived, false, true), "boarding should not ring");
        panel.update(underway, true, true);
        require(!panel.update(arrived, true, true), "ringing while braking");
        require(panel.update(arrived, false, false), "anchor bell");
        for (int i = 0; i < 400; i++)
            require(!panel.update(i < 90 ? arrived : idle, false, false), "duplicate bell");
        require(panel.note().contains("4 段") && panel.note().contains("-3 / 11"), "arrival hidden under menu");
        for (int i = 0; i < 110; i++) panel.update(idle, false, true);
        require(panel.note().isEmpty(), "toast timed out");
        panel.update(underway, true, true);
        panel.update(arrived, false, true);
        panel.update(idle, true, false);
        require(panel.note().isEmpty(), "manual restart cleared arrival");
        panel.update(underway, true, true);
        panel.reset();
        require(!panel.update(arrived, false, true), "changed ship");
        panel.update(underway, true, true);
        require(!panel.update(idle, false, true) && panel.note().isEmpty(), "aborted route");
        var blocked = new Chart.Fix(0, 0, null, null, "船尾受阻  ·  已制动", 0, 0, List.of(), true,
            POINTS.subList(2, 5));
        panel.update(underway, true, true);
        require(!panel.update(blocked, true, false) && panel.note().isEmpty(), "still braking");
        require(!panel.update(blocked, false, false), "blocked must not chime");
        for (int i = 0; i < 200; i++) panel.update(idle, false, false);
        require(panel.interrupted() && panel.note().contains("船尾受阻") && panel.note().contains("3 点"),
            "galley obscured reason to stop");
        panel.update(underway, true, true);
        require(panel.note().isEmpty(), "resume should dismiss previous reason");
        panel.update(blocked, true, false);
        for (int i = 0; i < 125; i++) panel.update(idle, true, false);
        panel.update(idle, false, true);
        require(panel.note().isEmpty(), "late manual stop inherited a stale warning");
    }

    private static void lastKeel() {
        var owner = new java.util.UUID(1, 2);
        var guest = new java.util.UUID(3, 4);
        var here = Level.OVERWORLD.location();
        var away = Level.NETHER.location();
        var book = LastKeel.load(new CompoundTag());
        require(book.notice(owner, here, 0, 0) == null, "empty world has no destination");
        book.mark(owner, here, -100, 68, -11);
        require(book.isDirty() && book.notice(guest, here, 0, 0) == null, "captain only");
        book.setDirty(false);
        book.mark(owner, here, -100, 68, -11);
        book.mark(owner, here, -100, 4096, -11);
        require(!book.isDirty(), "stationary and out of range");
        book.mark(guest, away, 31, -25, 47);
        var tag = book.save(new CompoundTag());
        var rows = tag.getList("Fixes", 10);
        require(rows.size() == 2, "one mark each");
        var partial = new CompoundTag();
        partial.putUUID("Captain", owner);
        partial.putLong("Keel", 0L);
        partial.putString("Dimension", "no such world");
        rows.add(partial);
        var loaded = LastKeel.load(tag);
        String prefix = "message.wayfarer.last_keel.";
        require(loaded.notice(owner, here, -99, -10).equals(
            Component.translatable(prefix+"near", "-100, 68, -11")), "saved berth");
        require(loaded.notice(guest, here, 10, 20).equals(
            Component.translatable(prefix+"other", away.toString(), "31, -25, 47")), "no cross-dimension bearing");
        String[] points = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        for (int i = 0; i < points.length; i++) {
            double angle = Math.toRadians(i * 45);
            var words = loaded.notice(owner, here, -99.5-100*Math.sin(angle), -10.5+100*Math.cos(angle));
            require(words.equals(Component.translatable(prefix+"return", "-100, 68, -11",
                Component.translatable(prefix+points[i]), 100L)), "bearing "+points[i]);
        }
        loaded.mark(owner, away, 40, 60, 90);
        require(loaded.save(new CompoundTag()).getList("Fixes", 10).size() == 2
            && loaded.notice(owner, away, 40, 90).equals(Component.translatable(prefix+"near", "40, 60, 90")),
            "replace instead of collecting a travel history");
    }

    private static void compass() {
        var blank = new ItemStack(Items.COMPASS, 6);
        var pier = net.minecraft.core.GlobalPos.of(Level.OVERWORLD, new BlockPos(-143, 67, 613));
        var needle = BerthCompass.marked(blank, pier);
        require(blank.getCount() == 6 && !blank.hasTag() && needle.getCount() == 1, "compass input");
        var saved = ItemStack.of(needle.save(new CompoundTag()));
        require(pier.equals(net.minecraft.world.item.CompassItem.getLodestonePosition(saved.getTag())),
            "vanilla destination");
        require(pier.equals(BerthCompass.read(saved)) && saved.getTag().contains("LodestoneTracked")
            && !saved.getTag().getBoolean("LodestoneTracked"), "static berth");
        var second = net.minecraft.core.GlobalPos.of(Level.NETHER, new BlockPos(64, 29, -2048));
        var reset = BerthCompass.marked(saved, second);
        require(second.equals(BerthCompass.read(reset)) && pier.equals(BerthCompass.read(saved)), "remark");
        saved.getTag().putBoolean("LodestoneTracked", true);
        require(BerthCompass.marked(saved, second).isEmpty(), "preserve real lodestone");
        blank.setHoverName(Component.literal("纪念"));
        require(!BerthCompass.accepts(blank) && !BerthCompass.accepts(new ItemStack(Items.RECOVERY_COMPASS)),
            "protected compass");
        require(BerthCompass.relative(0, 1, 0) == 0 && BerthCompass.relative(0, -1, -180) == 0
            && BerthCompass.relative(1, 0, 0) == -90 && BerthCompass.relative(-1, 0, 0) == 90,
            "vanilla yaw conversion");
    }

    private static void book() {
        var entry = new VoyageBook.Entry(18500L, 43, Hull.Mode.SEA.ordinal(), 4.25,
            Collections.nCopies(POINTS.size(), DAWN));
        require(DAWN.clock().equals("06:00") && new LogStamp(18000, null, "").clock().equals("00:00"), "clock");
        var saved = new CompoundTag();
        entry.write(saved);
        require(entry.equals(VoyageBook.Entry.read(saved)), "observations");
        var original = VoyageBook.print(Level.OVERWORLD, Design.BELUGA, entry, POINTS);
        var book = ItemStack.of(original.save(new CompoundTag()));
        require(book.is(Items.WRITTEN_BOOK) && VoyageBook.isGuide(book), "item round trip");
        require(WrittenBookItem.makeSureTagIsValid(book.getTag()), "book format");
        var pages = book.getTag().getList("pages", 8);
        var text = new StringBuilder();
        for (int i = 0; i < pages.size(); i++)
            text.append(Component.Serializer.fromJson(pages.getString(i)).getString());
        require(text.indexOf("\\n") < 0, "escaped newline");
        require(text.indexOf("06:00 雨") >= 0 && pages.toString().contains("biome.minecraft.ocean"), "landscape");
        for (var p : POINTS) require(text.indexOf(p.getX() + " / " + p.getZ()) >= 0, "lost stop");
        var border = new WorldBorder();
        var back = new ArrayList<>(POINTS.subList(0, POINTS.size() - 1));
        Collections.reverse(back);
        require(VoyageBook.preview(book, Level.OVERWORLD, border, 420.5, 368.5).equals(back), "reverse");
        require(VoyageBook.preview(book, Level.OVERWORLD, border, 420.5, 446.5)
            .equals(POINTS.subList(1, POINTS.size())), "outbound");
        require(VoyageBook.preview(book, Level.NETHER, border, 420.5, 368.5).isEmpty(), "dimension");
        require(VoyageBook.preview(book, Level.OVERWORLD, border, 420.5, 427.5).isEmpty(), "midpoint");
        border.setSize(860);
        require(VoyageBook.preview(book, Level.OVERWORLD, border, 420.5, 368.5).isEmpty(), "border");
        require(!VoyageBook.isGuide(new ItemStack(Items.WRITTEN_BOOK)), "ordinary book");
    }

    private static void damage() {
        var breach = new Room.Fault(new BlockPos(0, 1, 6), "舱门未关");
        var transform = new org.joml.Matrix4d().translation(21, 55, -443).rotateY(Math.PI/2).translate(-1444.5, -54.5, -453.5);
        var keel = new BlockPos(1444, 54, 453);
        require(Instruments.repair(breach, keel, transform, 21, 55.5, -443, 0).contains("左方 6 格"), "turned hull");
        require(Instruments.repair(breach, keel, transform, 23, 55.5, -443, -90).contains("前方 4 格"), "walking");
        require(Instruments.repair(breach, keel, transform, 27, 53.5, -443, 80).contains("此处上方"), "overhead");
        require(Instruments.repair(breach, keel, transform, 27, 56.5, -443, 80).contains("此处脚下"), "floor");
        var data = new CompoundTag();
        data.putLongArray("UnfinishedStops", new long[]{POINTS.get(1).asLong()});
        var trip = new Passage();
        trip.read(data);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (boolean owner : new boolean[]{false, true}) {
                buf.clear();
                trip.sync(buf, 0, 0, 0, owner, Hull.Mode.SEA);
                breach.write(buf);
                var fix = Chart.Fix.decode(buf);
                require(fix.unfinished().size() == (owner ? 1 : 0), "leak beside draft");
                require(breach.equals(Room.Fault.read(buf)) && !buf.isReadable(), "shared damage location");
            }
            buf.clear();
            trip.start(POINTS.get(0), POINTS.subList(1, 5), 0, DAWN, 0, false);
            trip.sync(buf, 0, 0, 0, false, Hull.Mode.SEA);
            breach.write(buf);
            require(Chart.Fix.decode(buf).leg() == 1 && breach.equals(Room.Fault.read(buf)) && !buf.isReadable(),
                "damage while under way");
        } finally { buf.release(); }
    }

    private static void helm() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var a = new BlockPos(-28669952, 127, 12290052);
            var b = a.east();
            require(Wayfarer.Control.decode(buf) == null, "empty command");
            buf.writeByte(34).writeLong(a.asLong());
            var order = Wayfarer.Control.decode(buf);
            require(order.matches(a) && !order.matches(b) && order.action() == 34, "vessel changed");
            buf.clear().writeByte(0);
            require(Wayfarer.Control.decode(buf).matches(b), "legacy brake");
            buf.clear().writeByte(34).writeInt(0);
            require(Wayfarer.Control.decode(buf) == null, "truncated address");
            buf.clear().writeByte(40).writeLong(b.asLong());
            require(Wayfarer.Control.decode(buf) == null, "unexpected kit payload");
        } finally {
            buf.release();
        }
    }

    private static void shortApproach() {
        // Whitecap38, after a stern obstruction three blocks from the berth.
        double x = .476981827348589, z = -33.85453813122673;
        var dest = new BlockPos(0, 0, -31);
        var from = new BlockPos(0, 0, -47);
        var stops = List.of(dest);
        var data = new CompoundTag();
        data.putLongArray("ReturnTrack", new long[]{from.asLong(), dest.asLong()});
        data.putDouble("ReturnHeading", 359.9999935526219);
        data.putDouble("ReturnX", .4775903669336398);
        data.putDouble("ReturnZ", -30.52577291127579);
        data.putLongArray("UnfinishedStops", new long[]{dest.asLong()});
        var trip = new Passage();
        trip.read(data);
        require(trip.returnTrack(x,z).isEmpty() && trip.target == null, "no automatic restart or book");
        require(!SailingPlan.check(x,z,stops,trip.log,false).isEmpty(), "manual minimum unchanged");
        require(SailingPlan.check(x,z,stops,trip.log,true).isEmpty(), "return minimum");
        require(!SailingPlan.shortApproach(.5,-32.49,dest) && SailingPlan.shortApproach(.5,-32.5,dest)
                && !SailingPlan.shortApproach(.5,-34.5,dest), "short leg interval");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var mode : Hull.Mode.values()) for (boolean pilot : new boolean[]{false,true}) {
                buf.clear();
                trip.sync(buf,x,z,0,pilot,mode);
                var fix = Chart.Fix.decode(buf);
                boolean offer = pilot && mode == Hull.Mode.SEA;
                require(!buf.isReadable() && fix.target() == null && fix.shortApproach() == offer
                        && fix.track().isEmpty() != offer, "local preview " + mode + " " + pilot);
            }
        } finally {
            buf.release();
        }
        require(trip.chartTrack(x,z,true).equals(List.of(BlockPos.containing(x,0,z),dest))
                && trip.chartTrack(x,z,false).isEmpty(), "short track");
        require(trip.chartTrack(.5,-35,true).isEmpty() && trip.chartTrack(.5,-31,true).isEmpty(),
                "outside approach");
        require(trip.chartTrack(.5,-46.5,true).equals(List.of(from,dest)), "original return");
        for (String key : List.of("ReturnHeading","ReturnX","ReturnZ","ReturnTrack","UnfinishedStops")) {
            var partial = data.copy();
            partial.remove(key);
            trip.read(partial);
            require(trip.chartTrack(x,z,true).isEmpty(), "missing " + key);
        }
        for (var draft : List.of(new long[]{dest.east().asLong()}, new long[]{from.asLong(),dest.asLong()})) {
            data.putLongArray("UnfinishedStops",draft);
            trip.read(data);
            require(trip.chartTrack(x,z,true).isEmpty(), "unrelated draft");
        }
    }

    private static void packets() {
        var trip = new Passage();
        var data = new CompoundTag();
        data.putLong("Mooring0", POINTS.get(0).asLong());
        trip.read(data);
        require(trip.log[0].equals(POINTS.get(0)) && trip.log[1] == null, "0.5 mooring");
        var stops = POINTS.subList(1, POINTS.size());
        trip.start(POINTS.get(0), stops, 200, DAWN, 0, false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            trip.sync(buf, 420.5, 446.5, 340, false, Hull.Mode.SEA);
            var fix = Chart.Fix.decode(buf);
            require(!buf.isReadable() && fix.enhanced() && fix.leg() == 1 && fix.elapsed() == 7, "status");
            require(fix.legFraction() == 0 && fix.progress(0, 355, 15).contains("右转 20°")
                && fix.progress(0, 5, 345).contains("左转 20°"), "wrapped helm");
            require(fix.progress(-1, 0, Float.NaN).contains("倒航"), "reverse guidance");
            require(fix.track().equals(POINTS) && fix.target().equals(stops.get(0)), "course");
            require(fix.remaining() == Math.round(SailingPlan.length(420.5, 446.5, stops)), "remaining");
            buf.setIndex(0, buf.writerIndex() - 2 - 8 * POINTS.size());
            var legacy = Chart.Fix.decode(buf);
            require(!legacy.enhanced() && legacy.remaining() == 19, "0.5 packet");
            buf.clear();
            trip.sync(buf, 427.5, 437, 360, false, Hull.Mode.SEA);
            require(Chart.Fix.decode(buf).legFraction() == .5f, "along-track progress");
            trip.write(data);
            var restored = new Passage();
            restored.read(data);
            require(restored.target == null && restored.returnTrack(420.5, 446.5).isEmpty(), "cold restart");
            buf.clear();
            restored.sync(buf, 427.5, 437, 400, true, Hull.Mode.SEA);
            var resumed = Chart.Fix.decode(buf);
            require(resumed.unfinished().equals(stops) && resumed.target() == null && !buf.isReadable(), "draft after reload");
            buf.clear();
            restored.sync(buf, 427.5, 437, 400, false, Hull.Mode.SEA);
            require(Chart.Fix.decode(buf).unfinished().isEmpty(), "passenger draft");
            for (long[] bad : List.of(new long[7], new long[]{new BlockPos(1,1,1).asLong()})) {
                data.putLongArray("UnfinishedStops", bad);
                restored.read(data);
                buf.clear();
                restored.sync(buf, 427.5, 437, 400, true, Hull.Mode.SEA);
                require(Chart.Fix.decode(buf).unfinished().isEmpty(), "invalid draft");
            }
            trip.end("手动接管");
            buf.clear();
            trip.sync(buf, 420.5, 446.5, 360, true, Hull.Mode.SEA);
            var idle = Chart.Fix.decode(buf);
            require(idle.unfinished().equals(stops) && idle.target() == null && idle.track().isEmpty() && idle.warning().equals("手动接管"), "cancel");
        } finally {
            buf.release();
        }
    }

    private static void routes() {
        var marks = new BlockPos[4];
        var far = List.of(new BlockPos(-155, 0, -6));
        require(!SailingPlan.check(.5, .5, far, marks, false).isEmpty(), "unmarked remote point");
        marks[2] = far.get(0);
        require(SailingPlan.check(.5, .5, far, marks, false).isEmpty(), "marked remote point");
        require(!SailingPlan.check(.5, .5, List.of(BlockPos.ZERO), marks, false).isEmpty(), "zero leg");
        require(!SailingPlan.check(.5, .5, List.of(new BlockPos(5,1,0)), marks, false).isEmpty(), "off plane");
        var tag = new CompoundTag();
        new VoyageBook.Entry(2200, 20, 1, 3.5, List.of()).write(tag);
        require(VoyageBook.Entry.read(tag).peak() == 3.5, "log round trip");
        tag.getCompound("Voyage").putDouble("Peak", Double.NaN);
        require(VoyageBook.Entry.read(tag) == null, "invalid speed");
    }

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        damage();
        doorOrder();
        dockedCabins();
        landfall();
        compass();
        lastKeel();
        routes();
        helm();
        packets();
        shortApproach();
        book();
        DockViewTest.check();
        RefitTest.check();
        RigTest.check();
        LoftTest.check();
        ScaleTest.check();
        SlideTest.check();
        CarouselTest.check();
        LinkageTest.check();
        PatternPressTest.check();
        if(!dev.mispla.wayfarer.Estuary.SALON.vacated(new BlockPos(-3,1,3)))throw new AssertionError("inboard floor");
        TerraceTest.check();
        require(Approach.depthMargin(-3)>Approach.depthMargin(-.2)&&Approach.depthMargin(-20)<3,"dive brake margin");
        LightingTest.check();
        CounterTest.check();
        SignalGaugeTest.check();
        ShiftTest.check();
        ApproachTest.check();
        TelegraphTest.check();
        RunLogTest.check();
        RunningGearTest.check();
        ClearanceTest.check();
        BalconyTest.check();
        ParlorTest.check();
        WingPlanTest.check();
        CoastTest.check();
        new PassageTest().check(POINTS);
        System.out.println("Voyage checks passed on Minecraft " + SharedConstants.getCurrentVersion().getName());
    }
}
