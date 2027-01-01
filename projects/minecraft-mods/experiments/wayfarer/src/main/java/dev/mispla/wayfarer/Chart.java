package dev.mispla.wayfarer;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import static dev.mispla.wayfarer.Instruments.*;
import static dev.mispla.wayfarer.Coast.SIZE;

final class Chart extends Screen {
    record Fix(double x, double z, BlockPos target, BlockPos[] marks, String warning, int elapsed,
               int leg, List<BlockPos> track, boolean enhanced, List<BlockPos> unfinished) {
        static Fix decode(FriendlyByteBuf b) {
            double x = b.readDouble(), z = b.readDouble();
            var point = b.readNullable(FriendlyByteBuf::readBlockPos);
            var slots = new BlockPos[Passage.SLOTS];
            for (int i = 0; i < slots.length; i++) slots[i] = b.readNullable(FriendlyByteBuf::readBlockPos);
            String warning = b.readUtf();
            int elapsed = b.readVarInt();
            if (b.readableBytes() >= 2) {
                int leg = b.readUnsignedByte(), count = b.readUnsignedByte();
                boolean valid = point == null ? leg == 0 : leg >= 1 && leg < count;
                if (valid && count <= SailingPlan.MAX_POINTS && b.readableBytes() >= count * 8) {
                    var track = new ArrayList<BlockPos>(count);
                    for (int i = 0; i < count; i++) track.add(b.readBlockPos());
                    if (count != 1 && (point == null || point.equals(track.get(leg)))) {
                        var saved = new ArrayList<BlockPos>();
                        if (point == null && b.isReadable()) {
                            int n = b.readUnsignedByte();
                            if (n <= Pilotage.MAX_LEGS && b.readableBytes() >= n * 8)
                                for (int i = 0; i < n; i++) saved.add(b.readBlockPos());
                        }
                        return new Fix(x, z, point, slots, warning, elapsed, leg, List.copyOf(track), true,
                            List.copyOf(saved));
                    }
                }
            }
            return new Fix(x, z, point, slots, warning, elapsed, 0, List.of(), false, List.of());
        }

        boolean shortApproach() {
            return target == null && track.size() == 2 && unfinished.size() == 1
                && track.get(1).equals(unfinished.get(0)) && SailingPlan.shortApproach(x, z, track.get(1));
        }

        int range(BlockPos p) { return (int)Math.round(SailingPlan.distance(x, z, p)); }
        int remaining() {
            return leg > 0 ? (int)Math.round(SailingPlan.length(x, z, track.subList(leg, track.size())))
                : target == null ? 0 : range(target);
        }
        float legFraction() {
            if (leg == 0) return 0;
            var from = track.get(leg - 1);
            double dx = target.getX() - from.getX(), dz = target.getZ() - from.getZ();
            double projection = (x - from.getX() - .5) * dx + (z - from.getZ() - .5) * dz;
            return (float)Mth.clamp(projection / Math.max(1, dx * dx + dz * dz), 0, 1);
        }

        String progress(int gear, float heading, float course) {
            if (target == null) return warning;
            String segment = track.size() > 2 ? "航段 " + leg + "/" + (track.size() - 1) : "直航";
            float turn = Mth.wrapDegrees(course - heading);
            String action;
            if (gear == 0 && Math.abs(turn) >= 10)
                action = (turn < 0 ? "左转 " : "右转 ") + Math.round(Math.abs(turn)) + "°";
            else if (range(target) <= 4)
                action = leg > 0 && leg < track.size() - 1 ? "换段减速" : gear < 0 ? "倒航入位" : "接近终点";
            else action = gear < 0 ? "倒航" : "巡航";
            return segment + "   " + action + "   余 " + remaining() + " 格   " + elapsed + " 秒";
        }
    }

    private static final ResourceLocation MAP = Wayfarer.id("dynamic/chart");
    // One world-cell transform for the coastline, marks, clicks and soundings.
    static final class View {
        int scale = 1, x, z;

        int span() { return SIZE / scale; }
        int pixelX(int wx) { return (wx - x) * scale + scale / 2; }
        int pixelZ(int wz) { return (wz - z) * scale + scale / 2; }
        int worldX(int i) { return x + Math.floorDiv(i, scale); }
        int worldZ(int j) { return z + Math.floorDiv(j, scale); }

        void position(Coast map, int left, int top) {
            x = Mth.clamp(left, map.x0, map.x0 + SIZE - span());
            z = Mth.clamp(top, map.z0, map.z0 + SIZE - span());
        }

        void zoom(Coast map, int i, int j, boolean closer) {
            int wx = worldX(i), wz = worldZ(j);
            scale = Mth.clamp(closer ? scale * 2 : scale / 2, 1, 4);
            position(map, wx - i / scale, wz - j / scale);
        }
    }

    private final View view = new View();
    private final Screen bridge;
    private final BlockPos keel = Cockpit.keel;
    private final Coast coast = new Coast();
    private final ArrayList<BlockPos> draft = new ArrayList<>();
    private final Key[] marks = new Key[Passage.SLOTS];
    private DynamicTexture tile;
    private Key go, save, plot, undo, back, write;
    private LogStamp scenery;
    private int left, top, slot = -1, confirm, age, pending;
    private boolean drawing, returning, wasRunning, checkedBook;
    private int grabbed = -1, grabX, grabY;
    private BlockPos original;

    Chart(Screen previous) {
        super(Component.literal("近岸航图"));
        bridge = previous;
    }

    boolean connected() { return keel != null && keel.equals(Cockpit.keel); }

    public boolean isPauseScreen() { return false; }
    public void onClose() { minecraft.setScreen(bridge); }
    public void removed() {
        cancelDrag();
        if (tile != null) minecraft.getTextureManager().release(MAP);
        tile = null;
    }

    private Key key(int x, int y, int w, int h, String name, Runnable action) {
        return addRenderableWidget(new Key(left + x, top + y, w, h, name, action));
    }

    protected void init() {
        cancelDrag();
        left = width / 2 - 154;
        top = height / 2 - 113;
        if (tile == null) {
            tile = new DynamicTexture(SIZE, SIZE, false);
            minecraft.getTextureManager().register(MAP, tile);
        }
        survey();
        updateSurvey();
        if (!checkedBook && minecraft.player != null) {
            checkedBook = true;
            var held = minecraft.player.getMainHandItem();
            var nav = Cockpit.fix;
            if (VoyageSlip.marked(held) && !Cockpit.running && nav.enhanced) {
                var spot = VoyageSlip.preview(held, minecraft.level);
                if (spot == null) notice("这张沿途笺的位置不在当前世界范围内");
                else {
                    draft.add(spot);
                    drawing = true;
                    notice("已标出沿途笺的位置  ·  仅供规划，请先核对净空");
                }
            } else if (VoyageBook.isGuide(held) && !Cockpit.running && nav.enhanced) {
                var route = VoyageBook.preview(held, minecraft.level.dimension(),
                    minecraft.level.getWorldBorder(), nav.x, nav.z);
                if (route.isEmpty()) notice("请在原维度的起点或终点附近翻阅手记");
                else {
                    draft.addAll(route);
                    returning = nav.track.size() >= 2 && nav.track.subList(1, nav.track.size()).equals(route);
                    drawing = !returning && route.size() > 1;
                    notice("已读入手记  ·  核对净空和行进模式后再启航");
                }
            }
        }
        key(129, 2, 68, 15, "中线测深", () -> minecraft.setScreen(new Sounder(this)));
        for (int i = 0; i < marks.length; i++) {
            int index = i;
            marks[i] = key(202, 19 + i * 18, 100, 16, "", () -> chooseSlot(index));
        }
        write = key(202, 73, 100, 16, "写沿途笺", this::writeNote);
        write.visible = false;
        save = key(202, 92, 100, 16, "记录泊位", this::recordHere);
        plot = key(202, 113, 58, 17, "多点", () -> {
            if (returning) clear();
            drawing = !drawing;
            if (!drawing && draft.size() > 1) clear();
            slot = -1;
            confirm = 0;
        });
        undo = key(263, 113, 39, 17, "撤销", this::undo);
        back = key(202, 133, 100, 17, "预览返航", this::returnOrCopy);
        go = key(202, 166, 100, 20, "开始直航", this::sail);
        key(202, 189, 100, 20, "返回驾驶台", this::onClose);
    }

    private boolean hasPaper() {
        return minecraft.player != null && VoyageSlip.blank(minecraft.player.getMainHandItem());
    }

    private void writeNote() {
        if (connected() && pending == 0 && Cockpit.writeSlip(minecraft)) pending = 20;
    }

    private void survey() {
        coast.begin(Mth.floor(Cockpit.fix.x), Mth.floor(Cockpit.fix.z));
        follow();
    }

    private void follow() {
        var nav = Cockpit.fix;
        view.position(coast, Mth.floor(nav.x) - view.span() / 2, Mth.floor(nav.z) - view.span() / 2);
    }

    private void updateSurvey() {
        if (coast.advance(minecraft.level)) coast.paint(tile);
    }

    private void clear() {
        cancelDrag();
        slot = -1;
        confirm = 0;
        returning = false;
        draft.clear();
    }

    private void chooseSlot(int index) {
        var point = Cockpit.fix.marks[index];
        if (point != null) choose(point);
        else if (!drawing) clear();
        slot = index;
        confirm = 0;
    }

    private void choose(BlockPos point) {
        if (!drawing || returning) clear();
        if (draft.size() == Pilotage.MAX_LEGS) { notice("最多六段，请先撤销"); return; }
        if (!draft.isEmpty() && point.equals(draft.get(draft.size() - 1))) return;
        draft.add(point);
        slot = -1;
        confirm = 0;
    }

    private void undo() {
        if (returning) clear();
        else if (!draft.isEmpty()) draft.remove(draft.size() - 1);
        slot = -1;
        confirm = 0;
    }

    private boolean hasBook() {
        return minecraft.player != null && minecraft.player.getMainHandItem().is(net.minecraft.world.item.Items.BOOK);
    }

    private void returnOrCopy() {
        var track = Cockpit.fix.track;
        if (track.size() < 2 || Cockpit.running || !connected() || pending > 0) return;
        // A held right-click with a stack of books must never spend them repeatedly.
        if (hasBook() && !Cockpit.fix.shortApproach()) {
            if (!Cockpit.pilot) return;
            var buf = PacketByteBufs.create();
            buf.writeByte(SailingPlan.COPY);
            buf.writeBlockPos(keel);
            ClientPlayNetworking.send(Wayfarer.NAV, buf);
            pending = 15;
            return;
        }
        clear();
        drawing = false;
        returning = true;
        draft.addAll(track.subList(1, track.size()));
        if (Cockpit.fix.shortApproach()) {
            // At 1x a three-block leg fits under the ship marker.
            view.scale = 4;
            follow();
            var berth = draft.get(0);
            notice("原泊位格  X " + berth.getX() + "  Z " + berth.getZ() + "   ·   确认后复查净空");
        }
    }

    private boolean compassMode() {
        return slot < 0 && !drawing && draft.isEmpty() && Cockpit.fix.enhanced && minecraft.player != null
            && BerthCompass.accepts(minecraft.player.getMainHandItem());
    }

    private boolean canRestore() {
        return Cockpit.pilot && slot < 0 && draft.isEmpty() && !Cockpit.fix.unfinished.isEmpty()
            && !Cockpit.fix.shortApproach();
    }

    private boolean closeFirst() {
        var nav = Cockpit.fix;
        return drawing && draft.size() > 1 && SailingPlan.distance(nav.x, nav.z, draft.get(0)) < 4;
    }

    private void recordHere() {
        if (Cockpit.running || !connected() || pending > 0) return;
        if (compassMode()) {
            boolean replace = BerthCompass.read(minecraft.player.getMainHandItem()) != null;
            if (replace && confirm == 0) { confirm = 50; return; }
            var packet = PacketByteBufs.create();
            packet.writeByte(replace ? SailingPlan.REBIND : SailingPlan.BIND);
            packet.writeBlockPos(keel);
            ClientPlayNetworking.send(Wayfarer.NAV, packet);
            confirm = 0;
            pending = 15;
            return;
        }
        if (!Cockpit.pilot) return;
        if (canRestore()) {
            clear();
            drawing = true;
            draft.addAll(Cockpit.fix.unfinished);
            notice("已载入余程  ·  请核对路线，返航将回到此处");
            return;
        }
        if (closeFirst()) {
            draft.remove(0);
            slot = -1;
            notice("已移去首点  ·  请检查新航段净空");
            return;
        }
        if (slot < 0 || drawing) return;
        if (Cockpit.fix.marks[slot] != null && confirm == 0) { confirm = 50; return; }
        var buf = PacketByteBufs.create();
        buf.writeByte(slot);
        buf.writeBlockPos(Cockpit.fix.enhanced ? keel : BlockPos.ZERO);
        ClientPlayNetworking.send(Wayfarer.NAV, buf);
        clear();
        pending = 8;
    }

    private int stow;

    private void sail() {
        if (!Cockpit.pilot || !connected()) return;
        if (Cockpit.running) { Cockpit.send(0); return; }
        // Keep the draft. A late click must not stow another device or start the voyage.
        if (stow!=0 || Cockpit.deckOut()) {
            if (stow!=0 && stow==Cockpit.stowAction() && !Cockpit.deckBusy() && pending==0) {
                Cockpit.send(stow);
                pending=8;
            }
            return;
        }
        if (grabbed >= 0 || draft.isEmpty() || pending > 0 || !problem().isEmpty()) return;
        var buf = PacketByteBufs.create();
        if (!Cockpit.fix.enhanced) {
            buf.writeByte(10);
            buf.writeBlockPos(draft.get(0));
        } else {
            buf.writeByte(returning ? SailingPlan.RETURN : SailingPlan.PLOT);
            buf.writeBlockPos(keel);
            buf.writeByte(draft.size());
            for (BlockPos p : draft) buf.writeBlockPos(p);
        }
        ClientPlayNetworking.send(Wayfarer.NAV, buf);
        pending = 12;
    }

    private String problem() {
        Fix nav = Cockpit.fix;
        return SailingPlan.check(nav.x, nav.z, draft, nav.marks, returning);
    }

    private void notice(String msg) { Cockpit.notice = msg; Cockpit.noticeTicks = 45; }

    public void tick() {
        if (Cockpit.ticks <= 0 || minecraft.level == null || !connected()) {
            minecraft.setScreen(null);
            return;
        }
        if (confirm > 0) confirm--;
        if (pending > 0) pending--;
        if (Cockpit.running && !wasRunning) { clear(); drawing = false; }
        if (!Cockpit.running && wasRunning) survey();
        wasRunning = Cockpit.running;
        var nav = Cockpit.fix;
        if (++age % 10 == 0 && (Math.abs(nav.x - coast.x0 - 96) > 48 || Math.abs(nav.z - coast.z0 - 96) > 48))
            survey();
        if (Cockpit.running) {
            follow();
            if (scenery == null || age % 10 == 0)
                scenery = LogStamp.observe(minecraft.level, BlockPos.containing(nav.x, Cockpit.height, nav.z));
        } else scenery = null;
        updateSurvey();
    }

    @Override public boolean mouseScrolled(double x, double y, double delta) {
        int i = Mth.floor(x) - left - 5, j = Mth.floor(y) - top - 19;
        if (grabbed >= 0) return true;
        if (delta == 0 || i < 0 || j < 0 || i >= SIZE || j >= SIZE) return super.mouseScrolled(x, y, delta);
        view.zoom(coast, i, j, delta > 0);
        if (Cockpit.running) follow();
        return true;
    }

    private static boolean onMap(int i, int j) {
        return i >= 0 && j >= 0 && i < SIZE && j < SIZE;
    }

    // A saved return path is read-only. A drag only edits the local plot;
    // no course is transmitted until the pilot explicitly departs.
    private int pick(int i, int j) {
        if (!drawing || returning || Cockpit.running || pending > 0 || !onMap(i,j)) return -1;
        int best = -1, limit = 10;
        for (int n = 0; n < draft.size(); n++) {
            var p = draft.get(n);
            int a = view.pixelX(p.getX()), b = view.pixelZ(p.getZ());
            if (!onMap(a,b)) continue;
            int d = (a-i)*(a-i) + (b-j)*(b-j);
            if (d < limit) { limit = d; best = n; }
        }
        return best;
    }

    private void cancelDrag() {
        if (grabbed >= 0) draft.set(grabbed, original);
        grabbed = -1;
    }

    @Override public boolean mouseClicked(double x, double y, int b) {
        int i = Mth.floor(x) - left - 5, j = Mth.floor(y) - top - 19;
        if (grabbed >= 0) { cancelDrag(); return true; }
        if (!Cockpit.running && pending == 0 && onMap(i,j)) {
            int index = pick(i,j);
            if (b == 1) {
                if (index < 0) undo();
                else { draft.remove(index); slot = -1; confirm = 0; }
                return true;
            }
            if (b == 0) {
                if (index < 0) choose(new BlockPos(view.worldX(i), 0, view.worldZ(j)));
                else {
                    grabbed = index;
                    original = draft.get(index);
                    grabX = i - view.pixelX(original.getX());
                    grabY = j - view.pixelZ(original.getZ());
                    slot = -1;
                    confirm = 0;
                }
                return true;
            }
        }
        return super.mouseClicked(x, y, b);
    }

    @Override public boolean mouseDragged(double x, double y, int b, double dx, double dy) {
        if (grabbed < 0 || b != 0) return super.mouseDragged(x, y, b, dx, dy);
        int i = Mth.floor(x) - left - 5, j = Mth.floor(y) - top - 19;
        int u = i - grabX, v = j - grabY;
        draft.set(grabbed, onMap(i,j) && onMap(u,v) && !Cockpit.running
            ? new BlockPos(view.worldX(u), 0, view.worldZ(v)) : original);
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int b) {
        if (grabbed < 0 || b != 0) return super.mouseReleased(x, y, b);
        mouseDragged(x, y, b, 0, 0);
        grabbed = -1;
        return true;
    }

    private void label(GuiGraphics g, String msg, int dx, int dy, int color) {
        g.drawString(font, msg, left + dx, top + dy, color, false);
    }

    private static void change(Key button, String label) {
        if (!button.getMessage().getString().equals(label)) button.setMessage(Component.literal(label));
    }

    private void switches(GuiGraphics g, Fix nav) {
        boolean running = Cockpit.running, edit = !running && pending == 0 && grabbed < 0;
        for (int i = 0; i < marks.length; i++) {
            var p = nav.marks[i];
            marks[i].visible = !running;
            marks[i].active = edit;
            marks[i].selected = slot == i;
            change(marks[i], (i + 1) + "   " + (p == null ? "未记录" : p.getX() + "   " + p.getZ()));
        }
        write.visible = running;
        write.active = pending == 0 && Cockpit.paperInHand(minecraft)
            && !minecraft.player.getCooldowns().isOnCooldown(net.minecraft.world.item.Items.PAPER);
        write.accent = GOLD;
        if (running) {
            label(g, fit(font, scenery == null ? "观测中" : scenery.landscape().getString(), 96), 205, 24, IVORY);
            if (scenery != null) label(g, scenery.clock() + "   " + scenery.sky(), 205, 38, GOLD);
            label(g, fit(font, Mth.floor(nav.x) + " / " + Mth.floor(nav.z), 96), 205, 54, MUTED);
            change(write, Cockpit.leaking() ? "先修补舱室" : !nav.enhanced ? "仅供观测"
                : !hasPaper() ? "手持纸张可记录" : write.active ? "写沿途笺 ×1" : "等待墨迹干透");
        }
        save.visible = plot.visible = undo.visible = back.visible = !running;
        if (running) {
            // Replace unavailable editing commands with the current manoeuvre.
            g.fill(left+202, top+92, left+302, top+150, INK);
            label(g, nav.target == null ? "手动航行" : nav.leg > 0 ?
                "航段  " + nav.leg + " / " + (nav.track.size()-1) : "直航中", 207, 98, FOAM);
            label(g, nav.target == null ? gear() : "距航点  " + nav.range(nav.target) + " 格", 207, 111, IVORY);
            float delta = Mth.wrapDegrees(Cockpit.course - Cockpit.heading);
            String turn = Float.isFinite(delta) && Math.abs(delta) >= 3 ?
                (delta < 0 ? "左转 " : "右转 ") + Math.round(Math.abs(delta)) + "°" :
                Cockpit.gear < 0 ? "倒航" : Cockpit.gear > 0 ? "前进" : "空挡";
            label(g, turn, 207, 124, GOLD);
            label(g, String.format(java.util.Locale.ROOT, "%.1f m/s", Cockpit.speed), 207, 137, MUTED);
            legs(g, left + 203, top + 149, 100, 1);
        }
        boolean compass = compassMode();
        save.active = edit && (compass || canRestore() || Cockpit.pilot && (closeFirst() || slot >= 0 && !drawing));
        save.accent = confirm > 0 ? ALERT : compass ? GOLD : FOAM;
        if (compass) change(save, confirm > 0 ? "确认改写归泊针" :
            BerthCompass.read(minecraft.player.getMainHandItem()) == null ? "制作归泊针 ×1" : "重标归泊针");
        else if (canRestore()) change(save, "载入余程  ·  " + nav.unfinished.size() + " 点");
        else if (closeFirst() && Cockpit.pilot) change(save, "移去过近首点");
        else change(save, confirm > 0 ? "确认覆盖 " + (slot + 1) : slot < 0 ? "选泊位后记录" : "写入泊位 " + (slot + 1));
        plot.active = edit && nav.enhanced;
        plot.selected = drawing;
        change(plot, drawing ? "多点 " + draft.size() + "/6" : "多点");
        undo.active = edit && !draft.isEmpty();
        boolean approach = nav.shortApproach();
        boolean printing = !approach && hasBook() && !nav.track.isEmpty() && nav.target == null;
        back.active = edit && nav.target == null && nav.track.size() >= 2 && (!printing || Cockpit.pilot);
        back.accent = printing ? GOLD : FOAM;
        back.selected = returning;
        if (!running) change(back, approach ? (returning ? "靠泊预览中" : "预览靠泊")
                : printing ? "誊写手记 ×1" : returning ? "返航预览中" : "预览返航");
        boolean docked = !running && Cockpit.deckOut();
        boolean busy = Cockpit.deckBusy();
        stow=docked?Cockpit.stowAction():0;
        String error = running ? "" : docked ? busy ? "部件变形中" : stow==39 ? "先清空"+Cockpit.annex() : "先清空桥面" : problem();
        String status = running ? nav.target != null ? "剩余 " + nav.remaining() + " 格" : "手动航行" :
            compass ? "记录此刻船位" : !Cockpit.pilot ? "仅供查看" : !error.isEmpty() ? error :
            "全程 " + Math.round(SailingPlan.length(nav.x, nav.z, draft)) + " 格";
        label(g, fit(font, status, 98), 203, 154, !running && !draft.isEmpty() && !error.isEmpty() ? ALERT : GOLD);
        go.active = Cockpit.pilot && (running || edit && (docked ? !busy : error.isEmpty()));
        go.accent = running ? ALERT : GOLD;
        change(go, running ? "制动并停航" : docked ? busy ? "等待锁定" : stow==39 ? "收起"+Cockpit.annex() : "收回舷桥" : returning ? (approach ? "确认靠泊" : "沿航点返航") : draft.size() > 1 ? "沿航线出发" : "开始直航");
    }

    // A label can use either side of its marker. Reserve all dots first, then
    // prefer the next waypoint over other numbers when several docks coincide.
    private final int[] occupiedX = new int[2 * (Passage.SLOTS + Pilotage.MAX_LEGS) + 1];
    private final int[] occupiedY = new int[occupiedX.length];
    private int occupied;

    private void reserve(int a, int b) {
        occupiedX[occupied] = a;
        occupiedY[occupied++] = b;
    }

    private void number(GuiGraphics g, int x, int y, int a, int b, String id, int color) {
        for (int k = 0; k < 6; k++) {
            int u = k >= 4 ? a : a + (k % 2 == 0 ? 10 : -10);
            int v = b + (k < 2 ? -5 : k < 4 ? 6 : k == 4 ? -12 : 12);
            if (u < x+5 || u >= x+SIZE-5 || v < y+6 || v >= y+SIZE-6) continue;
            boolean clear = true;
            for (int n = 0; n < occupied; n++)
                if (Math.abs(u-occupiedX[n]) < 10 && Math.abs(v-occupiedY[n]) < 11) { clear = false; break; }
            if (!clear) continue;
            reserve(u, v);
            g.fill(u-4, v-5, u+5, v+5, 0xd80c191d);
            g.drawString(font, id, u-font.width(id)/2, v-4, color, false);
            return;
        }
    }

    private void route(GuiGraphics g, Fix nav, int x, int y, int cx, int cy, float dt) {
        List<BlockPos> points = nav.target == null ? draft : nav.leg > 0 ? nav.track : List.of(nav.target);
        int start = nav.leg > 0 ? 1 : 0;
        occupied = 0;
        reserve(cx, cy);
        for (int i = start; i < points.size(); i++) {
            var p = points.get(i);
            reserve(x + view.pixelX(p.getX()), y + view.pixelZ(p.getZ()));
        }
        for (var mark : nav.marks) {
            if (mark == null || points.contains(mark)) continue;
            int a = x + view.pixelX(mark.getX()), b = y + view.pixelZ(mark.getZ());
            if (a < x || a >= x + SIZE || b < y || b >= y + SIZE) continue;
            reserve(a,b);
            g.fill(a - 2, b - 2, a + 3, b + 3, BRASS);
        }
        int ax = cx, ay = cy;
        for (int i = start; i < points.size(); i++) {
            boolean spent = i < nav.leg, current = i == (nav.leg > 0 ? nav.leg : 0);
            var p = points.get(i);
            int bx = x + view.pixelX(p.getX()), by = y + view.pixelZ(p.getZ());
            if (current) { ax = cx; ay = cy; }
            else if (spent && i == 1) {
                ax = x + view.pixelX(points.get(0).getX());
                ay = y + view.pixelZ(points.get(0).getZ());
            }
            int color = spent ? 0x809db8b4 : i == grabbed ? FOAM : current ? GOLD : IVORY;
            int length = Math.max(1, Math.max(Math.abs(bx - ax), Math.abs(by - ay)));
            int phase = current && nav.target != null ? (int)((age + dt) * .65f) % 6 : 0;
            int skip = Math.max(0, Math.max(Math.abs(ax - x - 96), Math.abs(ay - y - 96)) - 100);
            for (int t = Math.max(4, skip) + phase; t < length - 3 && t < skip + 210; t += 6) {
                int u = ax + (int)((long)(bx - ax) * t / length), v = ay + (int)((long)(by - ay) * t / length);
                int water = coast.waterAt(view.worldX(u - x) - coast.x0, view.worldZ(v - y) - coast.z0);
                boolean shoal = !spent && Cockpit.mode == Hull.Mode.SEA.ordinal() && water >= 0 && water <= 2;
                g.fill(u, v, u + 2, v + 2, shoal ? ALERT : color);
            }
            if (bx >= x && bx < x + SIZE && by >= y && by < y + SIZE) {
                boolean tight = false;
                for (int n = 1; n <= points.size() - start; n++) {
                    if (n == i - start + 1) continue;
                    if (Math.abs(occupiedX[n]-bx) < 7 && Math.abs(occupiedY[n]-by) < 7) { tight = true; break; }
                }
                if (tight) g.fill(bx - 1, by - 1, bx + 2, by + 2, color);
                else {
                    g.fill(bx - 3, by - 3, bx + 4, by + 4, INK);
                    g.fill(bx - 2, by - 2, bx + 3, by + 3, color);
                    g.fill(bx - 1, by - 1, bx + 2, by + 2, INK);
                }
                if (points.size() - start > 1 && !spent)
                    number(g, x, y, bx, by, Integer.toString(i - start + 1), color);
                else if (returning && nav.shortApproach())
                    number(g, x, y, bx, by, "泊", color);
            } else if (current) {
                double scale = Math.min(92.0 / Math.max(1, Math.abs(bx - x - 96)),
                                        92.0 / Math.max(1, Math.abs(by - y - 96)));
                int px = x + 96 + (int)((bx - x - 96) * scale);
                int py = y + 96 + (int)((by - y - 96) * scale);
                g.fill(px - 2, py - 2, px + 3, py + 3, GOLD);
            }
            ax = bx;
            ay = by;
        }
        if (points.isEmpty()) for (int i = 0; i < marks.length; i++) {
            var mark = nav.marks[i];
            if (mark == null) continue;
            int a = x + view.pixelX(mark.getX()), b = y + view.pixelZ(mark.getZ());
            if (a >= x && a < x + SIZE && b >= y && b < y + SIZE)
                number(g, x, y, a, b, Integer.toString(i+1), GOLD);
        }
    }

    public void render(GuiGraphics g, int mx, int my, float dt) {
        Fix nav = Cockpit.fix;
        frame(g, left, top, 226);
        label(g, "近岸航图  北 ↑  " + view.scale + "×", 7, 6, IVORY);
        if (coast.progress() < 100) right(g, font, coast.progress() + "%", left + 123, top + 6, FOAM);
        label(g, Cockpit.running ? "沿途见闻" : "泊位", 203, 6, BRASS);
        right(g, font, degrees(Cockpit.heading), left + 301, top + 6, FOAM);
        int x = left + 5, y = top + 19;
        g.blit(MAP, x, y, SIZE, SIZE, view.x - coast.x0, view.z - coast.z0, view.span(), view.span(), SIZE, SIZE);
        g.enableScissor(x, y, x + SIZE, y + SIZE);
        for (int i = 0; i < SIZE; i += 24) {
            g.fill(x + i, y, x + i + 1, y + SIZE, 0x24c8e6da);
            g.fill(x, y + i, x + SIZE, y + i + 1, 0x24c8e6da);
        }
        int cx = x + view.pixelX(Mth.floor(nav.x)), cy = y + view.pixelZ(Mth.floor(nav.z));
        // Batch the tiny trail and route quads inside one scissor region.
        g.drawManaged(() -> {
            track(g, view.x, view.z, x, y, view.scale);
            route(g, nav, x, y, cx, cy, dt);
        });
        // Keep the ship discoverable if zoom is centred on a distant berth.
        int sx = Mth.clamp(cx, x + 3, x + SIZE - 4), sy = Mth.clamp(cy, y + 3, y + SIZE - 4);
        if (cx < x || cx >= x+SIZE || cy < y || cy >= y+SIZE) {
            g.fill(sx-3, sy-3, sx+4, sy+4, INK);
            g.fill(sx-2, sy-2, sx+3, sy+3, FOAM);
        } else {
            double r = Math.toRadians(Cockpit.heading);
            for (int i = 0; i < 10; i++) {
                int a = cx + (int)(Math.sin(r) * i), b = cy - (int)(Math.cos(r) * i);
                g.fill(a - 1, b - 1, a + 2, b + 2, FOAM);
            }
            g.fill(cx - 3, cy - 3, cx + 4, cy + 4, INK);
            g.fill(cx - 2, cy - 2, cx + 3, cy + 3, IVORY);
        }
        int i = mx - x, j = my - y;
        boolean hover = onMap(i, j);
        if (hover && !Cockpit.running) {
            g.fill(mx, y, mx + 1, y + SIZE, 0x55f5ecd8);
            g.fill(x, my, x + SIZE, my + 1, 0x55f5ecd8);
        }
        g.disableScissor();
        switches(g, nav);
        int wx = view.worldX(i), wz = view.worldZ(j);
        String readout = hover ? "X " + wx + "  Z " + wz + "   " + coast.reading(wx-coast.x0, wz-coast.z0)
            : "船位 " + Mth.floor(nav.x) + "  " + Mth.floor(nav.z);
        int point = pick(i,j);
        String hint = point >= 0 ? "拖动调整 · 右键删点" : hover ? "仅地表 · 无绕障" :
            drawing && !Cockpit.running ? "右键撤销" : "滚轮缩放 · " + 24 / view.scale + " m";
        String caution = !hover && !Cockpit.running && !draft.isEmpty() && Cockpit.mode == Hull.Mode.SEA.ordinal()
            ? coast.caution(nav.x, nav.z, draft) : "";
        if (Cockpit.leaking()) label(g, fit(font, Cockpit.alarm(), 294), 7, 214, ALERT);
        else if (grabbed >= 0) {
            var dest = draft.get(grabbed);
            String line = "航点 " + (grabbed+1) + "   X " + dest.getX() + "   Z " + dest.getZ();
            label(g, fit(font, line, 182), 7, 214, FOAM);
            right(g, font, "拖出图外取消", left+301, top+214, GOLD);
        }
        else if (!caution.isEmpty() && go.isHoveredOrFocused())
            label(g, caution, 7, 214, ALERT);
        else if (point < 0 && (Cockpit.noticeTicks > 0 || !nav.warning.isEmpty()))
            label(g, fit(font, Cockpit.noticeTicks > 0 ? Cockpit.notice : nav.warning, 294), 7, 214, GOLD);
        else if (!caution.isEmpty()) label(g, caution, 7, 214, ALERT);
        else {
            label(g, fit(font, readout, 288 - font.width(hint)), 7, 214, FOAM);
            right(g, font, hint, left + 301, top + 214, MUTED);
        }
        super.render(g, mx, my, dt);
    }
}
