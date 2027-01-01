package dev.mispla.wayfarer;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Shared scale, keycaps and moving compass card for the helm and chart table. */
final class Instruments {
    static final int INK = 0xff0c191d, SLATE = 0xff192e33, EDGE = 0xff385155,
        BRASS = 0xffcca66d, GOLD = 0xffffcf85, IVORY = 0xfff5ecd8,
        FOAM = 0xff91e6cd, MUTED = 0xffa4b8b7, ALERT = 0xffff8c70;

    private static final String[] CARD = {"北", "NE", "东", "SE", "南", "SW", "西", "NW"};
    private static float previous, display, velocity;
    private static final Landfall landfall = new Landfall();
    static boolean rangBell;
    private static int parked, shownLeg;
    private static LogStamp sight;
    private static int paperTicks;
    private static float previousFraction, fraction;
    private static boolean aboard;
    private static net.minecraft.core.GlobalPos berth;
    static boolean scenic;
    private static BlockPos keel;
    private static final BlockPos[] trail = new BlockPos[128];
    private static int head, size;

    static void update() {
        berth = null;
        var client = Minecraft.getInstance();
        if (client.level != null && client.screen == null && Cockpit.paperInHand(client)) {
            if (sight == null || !Cockpit.keel.equals(keel) || client.level.getGameTime() % 10 == 0) {
                var fix = Cockpit.fix;
                sight = LogStamp.observe(client.level, BlockPos.containing(fix.x(), Cockpit.height, fix.z()));
            }
            paperTicks = Math.min(100, paperTicks + 1);
        } else {
            sight = null;
            paperTicks = 0;
        }
        rangBell = false;
        if (Cockpit.ticks <= 0) {
            var player = Minecraft.getInstance().player;
            if (player != null && player.isShiftKeyDown()) {
                berth = BerthCompass.read(player.getMainHandItem());
                if (berth == null) berth = BerthCompass.read(player.getOffhandItem());
            }
            landfall.reset();
            aboard = false;
            parked = shownLeg = 0;
            size = head = 0;
            if (Minecraft.getInstance().player == null) scenic = false;
            return;
        }
        if (!aboard || !Cockpit.keel.equals(keel)) {
            landfall.reset();
            parked = 0;
            keel = Cockpit.keel;
            shownLeg = 0;
            size = head = 0;
            display = Cockpit.heading;
            velocity = Cockpit.speed;
            aboard = true;
        }
        Chart.Fix nav = Cockpit.fix;
        var mc = Minecraft.getInstance();
        rangBell = landfall.update(nav, Cockpit.running,
            mc.screen == null && !mc.options.hideGui && !mc.options.renderDebug && !Cockpit.leaking());
        float measured = nav.legFraction();
        previousFraction = shownLeg == nav.leg() ? fraction : measured;
        fraction = Mth.lerp(.55f, previousFraction, measured);
        shownLeg = nav.leg();
        double gap = size == 0 ? 0 : SailingPlan.distance(nav.x(), nav.z(), trail[(head + trail.length - 1) % trail.length]);
        if (gap > 24) size = head = 0;
        if (size == 0 || gap >= 2) {
            trail[head] = BlockPos.containing(nav.x(), 0, nav.z());
            head = (head + 1) % trail.length;
            size = Math.min(size + 1, trail.length);
        }
        previous = display;
        display += Mth.wrapDegrees(Cockpit.heading - display) * .48f;
        velocity = Mth.lerp(.35f, velocity, Cockpit.speed);
        parked = Cockpit.running ? 0 : Math.min(200, parked + 1);
    }

    static void track(GuiGraphics g, int originX, int originZ, int left, int top, int scale) {
        for (int i = 0; i < size; i++) {
            BlockPos p = trail[(head + trail.length - size + i) % trail.length];
            int a = (p.getX() - originX) * scale + scale / 2, b = (p.getZ() - originZ) * scale + scale / 2;
            if (a < 0 || b < 0 || a >= Coast.SIZE || b >= Coast.SIZE) continue;
            int alpha = 65 + 160 * i / size;
            g.fill(left+a, top+b, left+a+1, top+b+1, (alpha << 24) | 0x89f0e3);
        }
    }

    private static float angle(float dt) {
        return Mth.lerp(Mth.clamp(dt, 0f, 1f), previous, display);
    }

    static String degrees(double value) {
        int n = Math.floorMod((int)Math.round(value), 360);
        return (n < 10 ? "00" : n < 100 ? "0" : "") + n + "°";
    }

    static String gear() {
        int n = Cockpit.gear;
        if(!Cockpit.running)return Cockpit.mode==Hull.Mode.AIR.ordinal()?"悬停":"驻停";
        return n == 0 ? "空挡" : n < 0 ? "倒 " + (-n) : "前 " + n;
    }

    static String fit(Font font, String value, int width) {
        return font.width(value) <= width ? value : font.plainSubstrByWidth(value, width - font.width("…")) + "…";
    }

    static void right(GuiGraphics g, Font font, String value, int x, int y, int color) {
        g.drawString(font, value, x - font.width(value), y, color, false);
    }

    static void frame(GuiGraphics g, int x, int y, int h) {
        g.fill(x + 3, y + 3, x + 311, y + h + 3, 0x5901080c);
        g.fill(x, y + 1, x + 308, y + h - 1, EDGE);
        g.fill(x + 1, y, x + 307, y + h, EDGE);
        g.fillGradient(x + 1, y + 1, x + 307, y + h - 1, 0xff172b30, INK);
        g.fill(x + 1, y, x + 62, y + 1, BRASS);
        g.fill(x + 246, y, x + 307, y + 1, BRASS);
    }

    static class Key extends Button {
        boolean selected;
        int accent = FOAM;

        Key(int x, int y, int w, int h, String name, Runnable press) {
            super(x, y, w, h, Component.literal(name), b -> press.run(), narration -> narration.get());
        }

        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager sounds) {
            sounds.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(),.9f,.16f));
        }

        @Override public void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            Font f = Minecraft.getInstance().font;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hover = active && isHoveredOrFocused();
            int edge = hover || selected ? accent : active ? EDGE : 0xff24383b;
            int bg = hover ? 0xff355257 : selected ? 0xff254745 : active ? SLATE : 0xff102125;
            int text = selected || hover ? accent : !active ? 0xff809393 : accent == FOAM ? IVORY : accent;
            g.fill(x, y + 1, x + w, y + h - 1, edge);
            g.fill(x + 1, y, x + w - 1, y + h, edge);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
            if (selected) g.fill(x + 1, y + 3, x + 3, y + h - 3, accent);
            String label = fit(f, getMessage().getString(), w - 8);
            g.drawString(f, label, x + (w - f.width(label)) / 2, y + (h - 8) / 2, text, false);
        }
    }

    // Fixed lubber line, moving five-degree divisions. Use the wrapped delta
    // on both sides of north. Gold shows the commanded heading, including astern.
    static void tape(GuiGraphics g, Font f, int cx, int y, int half, float dt) {
        float yaw = angle(dt);
        int first = Mth.floor(yaw / 5);
        for (int i = first - 10; i <= first + 10; i++) {
            int x = cx + Math.round((i * 5 - yaw) * 2);
            if (Math.abs(x - cx) >= half - 1) continue;
            boolean card = i % 9 == 0;
            g.fill(x, y, x + 1, y + (card ? 6 : i % 3 == 0 ? 4 : 2), card ? IVORY : 0xff799596);
            if (card && Math.abs(x - cx) < half - 8) {
                String name = CARD[Math.floorMod(i / 9, 8)];
                g.drawString(f, name, x - f.width(name) / 2, y + 7, i % 72 == 0 ? GOLD : MUTED, false);
            }
        }
        if (Float.isFinite(Cockpit.course)) {
            int dx = Math.round(Mth.wrapDegrees(Cockpit.course - yaw) * 2);
            int p = cx + Mth.clamp(dx, 3 - half, half - 3);
            g.fill(p - 2, y - 1, p + 3, y + 1, GOLD);
            g.fill(p - 1, y + 1, p + 2, y + 3, GOLD);
        }
        g.fill(cx - 2, y - 3, cx + 3, y - 2, FOAM);
        g.fill(cx, y - 2, cx + 1, y + 5, FOAM);
    }

    // Equal slots keep short turns visible. Fill follows the actual projected position.
    static void legs(GuiGraphics g, int x, int y, int width, float dt) {
        var nav = Cockpit.fix;
        if (nav.leg() == 0) return;
        int count = nav.track().size() - 1;
        float part = shownLeg == nav.leg() ? Mth.lerp(Mth.clamp(dt, 0, 1), previousFraction, fraction)
            : nav.legFraction();
        for (int n = 1; n <= count; n++) {
            int left = x + (n - 1) * width / count, right = x + n * width / count - 2;
            g.fill(left, y, right, y + 2, n < nav.leg() ? FOAM : EDGE);
            if (n != nav.leg()) continue;
            int cursor = left + Math.round((right - left - 1) * part);
            g.fill(left, y, cursor + 1, y + 2, BRASS);
            g.fill(cursor - 1, y - 1, cursor + 2, y + 3, GOLD);
        }
    }

    // Ashore the vanilla needle works on its own. Sneak for a bearing and height.
    private static void ashore(GuiGraphics g, Minecraft mc) {
        if (berth == null || mc.player == null || !mc.player.isShiftKeyDown()) return;
        var player = mc.player;
        int cx = g.guiWidth() / 2;
        if (!berth.dimension().equals(player.level().dimension())) {
            g.drawCenteredString(mc.font, "归泊针  ·  泊位在另一维度", cx, 10, GOLD);
            return;
        }
        var point = berth.pos();
        double dx = point.getX() + .5 - player.getX(), dz = point.getZ() + .5 - player.getZ();
        double turn = BerthCompass.relative(dx, dz, player.getYRot());
        long distance = Math.round(Math.hypot(dx, dz));
        String direction = distance <= 2 ? "泊位附近" : Math.abs(turn) < 5 ? "正前方"
            : (turn < 0 ? "左转 " : "右转 ") + Math.round(Math.abs(turn)) + "°";
        String msg = "泊位   " + distance + " 格     Y " + point.getY() + "     " + direction;
        g.fill(cx - 104, 7, cx + 104, 32, 0xdb0c191d);
        g.drawCenteredString(mc.font, fit(mc.font, msg, 198), cx, 11, IVORY);
        g.fill(cx - 94, 26, cx + 95, 27, EDGE);
        for (int i = -4; i <= 4; i++) {
            int x = cx + i * 23;
            g.fill(x, i == 0 ? 22 : 24, x + 1, 29, i == 0 ? IVORY : MUTED);
        }
        int cursor = distance <= 2 ? cx : cx + (int)Math.round(Mth.clamp(turn, -90, 90) * 92 / 90);
        int color = distance <= 2 || Math.abs(turn) < 5 ? FOAM : GOLD;
        g.fill(cursor - 2, 23, cursor + 3, 26, color);
        g.fill(cursor - 1, 26, cursor + 2, 28, color);
    }

    // Project a hull-relative repair point into world space. The bearing follows
    // the person walking through the cabin, even when looking aft or turning.
    static String repair(Room.Fault fault, BlockPos keel, org.joml.Matrix4dc transform,
                         double x, double y, double z, float yaw) {
        var cell = keel.offset(fault.offset());
        var p = transform.transformPosition(new org.joml.Vector3d(cell.getX()+.5,cell.getY()+.5,cell.getZ()+.5));
        double dx = p.x - x, dz = p.z - z;
        double distance = Math.hypot(dx, dz);
        double turn = BerthCompass.relative(dx, dz, yaw);
        String side = distance < .9 ? "此处" : Math.abs(turn) > 165 ? "身后" :
            Math.abs(turn) < 15 ? "前方" : (turn < 0 ? "左" : "右") + (Math.abs(turn) > 100 ? "后方" : "方");
        String vertical = p.y-y > 2 ? "上方" : p.y-y < 0 ? "脚下" : "";
        return "失密  " + fault.cause() + "  ·  " + side + (distance < .9 ? "" : " " + Math.round(distance) + " 格") + vertical;
    }

    private static String help(Minecraft mc) {
        var fault = Cockpit.breach;
        if (fault == null || fault.offset() == null || mc.level == null || mc.player == null) return Cockpit.alarm();
        var ship = org.valkyrienskies.mod.common.VSGameUtilsKt.getLoadedShipManagingPos(mc.level, Cockpit.keel);
        if (ship == null) return Cockpit.alarm();
        var p = mc.player;
        return repair(fault, Cockpit.keel, ship.getShipToWorld(), p.getX(), p.getY(), p.getZ(), p.getYRot());
    }

    // Pocket horizon. Keep the centre of the view clear while the player writes.
    static void horizon(GuiGraphics g, Font f, int x, int y, LogStamp view, String interaction) {
        g.fill(x, y, x + 238, y + 15, 0xdc0b1c20);
        g.fill(x, y, x + 2, y + 15, BRASS);
        boolean day = Math.floorMod(view.time(), 24000L) < 12000;
        int light = day ? GOLD : FOAM;
        int u = x + 8, v = y + 11;
        g.fill(u, v, u + 26, v + 1, EDGE);
        if ("晴".equals(view.sky())) {
            double t = Math.floorMod(view.time(), 12000L) / 12000.0;
            int a = u + 2 + (int)Math.round(21 * t), b = v - 2 - (int)Math.round(5 * Math.sin(Math.PI * t));
            g.fill(a - 1, b - 1, a + 2, b + 2, light);
            if (!day) g.fill(a, b - 1, a + 2, b + 1, INK);
            g.fill(a - 2, v, a + 3, v + 1, light);
        } else if (!view.sky().isEmpty()) {
            g.fill(u + 5, v - 7, u + 21, v - 5, MUTED);
            g.fill(u + 9, v - 9, u + 16, v - 7, MUTED);
            boolean snow = "雪".equals(view.sky());
            for (int i = 0; i < 4; i++) {
                int a = u + 6 + 4 * i, b = v - 4 + (i & 1);
                g.fill(a, b, a + 1, b + (snow ? 1 : 2), snow ? IVORY : FOAM);
            }
        }
        String weather = view.clock() + " " + view.sky();
        g.drawString(f, weather, x + 39, y + 4, light, false);
        int left = x + 45 + f.width(weather);
        String action = fit(f, interaction, 100);
        right(g, f, action, x + 231, y + 4, GOLD);
        g.drawString(f, fit(f, view.landscape().getString(), 225 - f.width(action) - left + x),
            left, y + 4, IVORY, false);
    }

    // VS keeps a world hit point for display, but addresses the block in shipyard
    // space. Pick sub-block controls with the same local ray as the Use action.
    static BlockHitResult localHit(Minecraft mc, BlockHitResult display) {
        return mc instanceof org.valkyrienskies.mod.mixinducks.client.MinecraftDuck vs
                ? blockContact(display, vs.vs$getOriginalCrosshairTarget()) : display;
    }

    static BlockHitResult blockContact(BlockHitResult display, HitResult original) {
        return original instanceof BlockHitResult local && local.getType() == HitResult.Type.BLOCK
                && display.getType() == HitResult.Type.BLOCK && local.getBlockPos().equals(display.getBlockPos())
                ? local : display;
    }

    private static void toolHint(GuiGraphics g,Minecraft mc){
        PocketHint.draw(g,mc);
        berthHint(g,mc);
    }

    private static void berthHint(GuiGraphics g,Minecraft mc){
        if(mc.player==null||mc.level==null||mc.player.isSpectator()||!mc.player.mayBuild()
                ||!mc.player.getMainHandItem().is(Shuttle.RULE)
                ||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        var pos=localHit(mc,hit).getBlockPos();
        var state=mc.level.getBlockState(pos);
        if(!state.is(BerthLamp.LAMP)||!(mc.level.getBlockEntity(pos) instanceof BerthLamp.Lens lamp))return;
        boolean aboard=org.valkyrienskies.mod.common.VSGameUtilsKt.isBlockInShipyard(mc.level,pos);
        boolean aligned=state.getValue(BerthLamp.SIGNAL)==2;
        // The light only confirms alignment. It cannot prove that a transfer succeeded.
        String key;
        if(!lamp.assigned)key="start";
        else if(aboard)key=lamp.quota>0?"quota":"receive";
        else if(!lamp.routed)key="connect";
        else key=aligned?"aligned":"await";
        int tint=aligned&&lamp.assigned?FOAM:GOLD;
        var sample=mc.player.getOffhandItem();
        var text=aboard&&lamp.assigned&&!sample.isEmpty()
                ?Component.translatable("hint.wayfarer.berth.set",fit(mc.font,sample.getHoverName().getString(),82),sample.getCount())
                :Component.translatable("hint.wayfarer.berth."+key,lamp.quota);
        var result=lamp.result;
        if(aboard&&aligned&&lamp.assigned&&result!=BerthCargo.Result.IDLE&&!mc.player.isShiftKeyDown()){
            text=Component.translatable("hint.wayfarer.berth."+result.name().toLowerCase(Locale.ROOT),lamp.quota);
            tint=result==BerthCargo.Result.MOVED||result==BerthCargo.Result.ENOUGH?FOAM:GOLD;
        }
        int x=PocketHint.card(g,mc,tint,text.getString()),y=g.guiHeight()/2+22;
        g.fill(x,y,x+3,y+9,tint);
        g.fill(x+6,y,x+9,y+9,tint);
        if(aligned)g.fill(x+3,y+4,x+6,y+5,tint);
    }

    private static void benchHint(GuiGraphics g, Minecraft mc) {
        if (Cockpit.patio != 1 && Cockpit.patio != 3 || mc.player == null || mc.level == null || mc.player.isSpectator()
            || mc.player.isShiftKeyDown() || !mc.player.getMainHandItem().isEmpty()
            || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
            || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        var state = mc.level.getBlockState(hit.getBlockPos());
        String key;
        if (state.is(Wayfarer.PANE) && state.getValue(Parlor.Panel.PART).desk())
            key=state.getValue(Parlor.Panel.PART).getSerializedName();
        else if (state.is(Wayfarer.LEAF) && state.getValue(Balcony.Leaf.TILE)==Balcony.BENCH) key="balcony";
        else return;
        var hint = Component.translatable("hint.wayfarer."+key, mc.options.keyUse.getTranslatedKeyMessage());
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2 + 14;
        String label = fit(mc.font, hint.getString(), g.guiWidth()-24);
        int radius = mc.font.width(label) / 2 + 6;
        g.fill(x-radius, y, x+radius, y+15, 0xd30c1b1f);
        g.drawCenteredString(mc.font, label, x, y+3, FOAM);
    }

    static void hud(GuiGraphics g, float dt) {
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.options.renderDebug) return;
        if (Cockpit.ticks <= 0) {
            if(Cockpit.obstruction!=null && Cockpit.obstruction.hud(g,mc))return;
            if(!LaunchPreview.hint(g,mc.font)){
                ashore(g,mc);
                toolHint(g,mc);
            }
            return;
        }
        Chart.Fix nav = Cockpit.fix;
        boolean leak = Cockpit.leaking();
        var shift=ShiftDisplay.current();
        if(!scenic&&!leak&&shift!=null){ShiftDisplay.compact(g,shift,dt);return;}
        if(!leak && shift==null && nav.warning().isEmpty() && Cockpit.obstruction!=null && Cockpit.obstruction.hud(g,mc))return;
        if (!leak && !landfall.note().isEmpty()) {
            int cx = g.guiWidth() / 2;
            String text = fit(mc.font, landfall.note(), 224);
            int half = mc.font.width(text) / 2 + 10;
            g.fill(cx-half, 7, cx+half, 25, 0xd30c1b1f);
            g.fill(cx-half, 24, cx+half, 25, BRASS);
            g.drawCenteredString(mc.font, text, cx, 12, landfall.interrupted() ? ALERT : FOAM);
            return;
        }
        boolean paper = !leak && sight != null && nav.warning().isEmpty() && mc.player != null
            && (mc.player.isShiftKeyDown() || !scenic && paperTicks < 100);
        if (paper) {
            String action = mc.player.getCooldowns().isOnCooldown(net.minecraft.world.item.Items.PAPER)
                ? "墨迹未干" : Cockpit.jotKey();
            horizon(g, mc.font, g.guiWidth() / 2 - 119, scenic ? 7 : 30, sight, action);
        }
        if (scenic && !leak) {
            if (!nav.warning().isEmpty()) g.drawCenteredString(mc.font, nav.warning(), g.guiWidth()/2, 10, GOLD);
            return;
        }
        String progress = nav.progress(Cockpit.gear, Cockpit.heading, Cockpit.course);
        boolean quiet=!leak && !paper && nav.warning().isEmpty();
        boolean atHelm=quiet && HelmRenderer.hint(g,mc);
        if (quiet && !atHelm && !RecorderRenderer.reading(g,mc)) {
            benchHint(g, mc);
            toolHint(g,mc);
        }else if(!leak&&!Cockpit.running&&!nav.warning().isEmpty()){
            // A recent stop still occupies the top strip. Keep it and show the
            // lamp's result independently below the crosshair at the berth.
            berthHint(g,mc);
        }
        // A parked home should stay quiet once the boarding hint has passed.
        if (parked > 100 && progress.isEmpty() && !leak && Cockpit.mode != 3) return;
        Font f = mc.font;
        int cx = g.guiWidth() / 2, x = cx - 119, y = 7;
        g.fill(x, y, x + 238, y + 23, 0xc30b171c);
        g.fill(x, y, x + 2, y + 23, leak ? ALERT : Cockpit.running ? FOAM : BRASS);
        tape(g, f, cx, y + 5, 51, dt);
        var leg=ShiftDisplay.approach();
        var form=Hull.Mode.values()[Cockpit.mode];
        String phase=leg==null?form.title+"  "+gear():leg.label(form,Cockpit.height);
        g.drawString(f, phase, x + 7, y + 3, IVORY, false);
        g.drawString(f, String.format(Locale.ROOT, "%.1f m/s", velocity), x + 7, y + 13, FOAM, false);
        right(g, f, degrees(Cockpit.heading), x + 231, y + 3, IVORY);
        right(g, f, "Y " + Math.round(Cockpit.height) + (Cockpit.sealed ? " 密封" : " 通风"),
              x + 231, y + 13, Cockpit.sealed ? FOAM : leak ? ALERT : GOLD);
        String hint = leak ? help(mc) : !progress.isEmpty() ? progress :
            !Cockpit.running && !atHelm ? "右击控制台或龙骨驾驶" : "";
        if (paper) {
            legs(g, x + 7, y + 38, 224, dt);
        } else if (!hint.isEmpty()) {
            hint = fit(f, hint, 224);
            int w = f.width(hint) / 2;
            int half = nav.leg() > 0 ? 112 : w;
            g.fill(cx - half - 6, y + 23, cx + half + 6, y + 36, 0xd30c1b1f);
            g.drawString(f, hint, cx - w, y + 26, leak ? ALERT : GOLD, false);
            if (!leak) legs(g, cx - half, y + 36, half * 2 + 2, dt);
        }
    }
}
