package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** The moving parts share one coordinate frame with the cabinet in the block model.
 * Only a station on the occupied ship may read the cabin's instrument bus. */
final class HelmRenderer implements BlockEntityRenderer<Helm.Station> {
    private final MachineView view=new MachineView();
    private static final Block BRASS=STRIPPED_OAK_WOOD, INK=POLISHED_BLACKSTONE, MILK=SMOOTH_QUARTZ,
        TEAK=STRIPPED_DARK_OAK_WOOD, GREEN=OXIDIZED_COPPER, RED=RED_CONCRETE;
    static boolean linked(net.minecraft.world.level.block.entity.BlockEntity station){
        var w=station.getLevel();
        if(w==null||Cockpit.ticks<=0||Cockpit.keel==null||!w.hasChunkAt(Cockpit.keel))return false;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,station.getBlockPos());
        return ship!=null && ship==VSGameUtilsKt.getLoadedShipManagingPos(w,Cockpit.keel);
    }
    static boolean hint(net.minecraft.client.gui.GuiGraphics g,net.minecraft.client.Minecraft mc){
        if(mc.player==null||mc.level==null||mc.player.isSpectator()||!mc.player.getMainHandItem().isEmpty()
            ||!mc.player.getOffhandItem().isEmpty()||!(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
            ||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK)return false;
        var s=mc.level.getBlockState(hit.getBlockPos());
        if(s.is(Wayfarer.FAN)){
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(mc.level,hit.getBlockPos());
            boolean here=ship!=null&&Cockpit.ticks>0&&Cockpit.keel!=null&&
                ship==VSGameUtilsKt.getLoadedShipManagingPos(mc.level,Cockpit.keel);
            String action=ship==null?"空手调光  ·  装船后可联动":!here||!Cockpit.pilot?"由船上驾驶员调光":
                Cockpit.mode>=2||Cockpit.running||ShiftDisplay.current()!=null?"收桨停稳后可以调光":
                mc.player.isShiftKeyDown()?"单独调光":"调节灯组  ·  潜行只调本灯";
            return caption(g,mc,"折冠旋翼  /  "+action);
        }
        if(s.is(Furnishing.PENDANT.block()))return caption(g,mc,"月白吊灯  /  空手调光  ·  潜行试铃看风路");
        if(!(mc.level.getBlockEntity(hit.getBlockPos()) instanceof Helm.Station desk)||!linked(desk))return false;
        String use=mc.options.keyUse.getTranslatedKeyMessage().getString();
        String label=use+"  驾驶台";
        // Match the exact ship-local ray which VS gives to useItemOn. The
        // display ray keeps a world location but a shipyard block position.
        var contact=hit;
        if(mc instanceof org.valkyrienskies.mod.mixinducks.client.MinecraftDuck vs
            && vs.vs$getOriginalCrosshairTarget() instanceof net.minecraft.world.phys.BlockHitResult local
            && local.getBlockPos().equals(hit.getBlockPos()))contact=local;
        var part=Helm.pick(contact);
        if(part!=null && Cockpit.pilot && part.available(Hull.Mode.values()[Cockpit.mode])){
            String action=part.title;
            if(part!=Telegraph.Control.BRAKE && (Cockpit.deckOut()||ShiftDisplay.current()!=null||ShiftDisplay.approach()!=null))action="动力锁定";
            else if(ShiftDisplay.approach()!=null)action="中止升降";
            else if(ShiftDisplay.current()!=null)action="取消变形";
            else if(Cockpit.fix.target()!=null)action+=" · 接管航线";
            String shift=mc.options.keyShift.getTranslatedKeyMessage().getString();
            label=mc.player.isShiftKeyDown()?use+"  "+action:label+"    "+shift+" + "+use+"  "+action;
        }
        return caption(g,mc,label);
    }
    private static boolean caption(net.minecraft.client.gui.GuiGraphics g,net.minecraft.client.Minecraft mc,String label){
        label=Instruments.fit(mc.font,label,g.guiWidth()-24);
        int x=g.guiWidth()/2,y=g.guiHeight()-98,r=mc.font.width(label)/2+6;
        g.fill(x-r,y,x+r,y+15,0xda0c1b1f);
        g.drawCenteredString(mc.font,label,x,y+3,mc.player.isShiftKeyDown()?Instruments.GOLD:Instruments.FOAM);
        return true;
    }
    static Telegraph.Motion sample(double now){
        var m=Cockpit.instruments;
        m.update(now,Cockpit.rudder,Cockpit.gear,Telegraph.dial(Cockpit.speed,Hull.Mode.values()[Cockpit.mode]),Cockpit.heading);
        return m;
    }
    public void render(Helm.Station station,float dt,PoseStack p,MultiBufferSource out,int light,int overlay){
        var m=linked(station)?sample(station.getLevel().getGameTime()+(double)dt):null;
        p.pushPose();
        p.scale(.0625f,.0625f,.0625f);
        view.update(p);
        var desk=new Desk(p,new RigMesh(out,overlay,view),LightTexture.pack(Math.max(11,LightTexture.block(light)),LightTexture.sky(light)));
        desk.gauge(true,m==null?0:m.bearing(),m!=null);
        desk.gauge(false,m==null?0:m.speed(),m!=null);
        desk.wheel(m==null?0:m.wheel());
        desk.handles(m);
        p.popPose();
    }
    static void miniature(com.mojang.blaze3d.vertex.PoseStack p,MultiBufferSource out,float angle){
        p.pushPose();
        p.scale(6.4f,-6.4f,6.4f);
        p.last().normal().identity().scale(1,-1,1);
        p.mulPose(Axis.XP.rotationDegrees(25));
        p.translate(-4.65,-11.94,-12.38);
        new Desk(p,new RigMesh(out,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY),LightTexture.FULL_BRIGHT).wheel(angle);
        p.popPose();
    }
    private record Desk(PoseStack p,RigMesh mesh,int light){
        void box(Block mat,float x,float y,float z,float w,float h,float d){
            mesh.box(p.last(),mat,mat==SEA_LANTERN||mat==SHROOMLIGHT?LightTexture.FULL_BRIGHT:light,x,y,z,w,h,d);
        }
        void wheel(float degrees){
            p.pushPose();p.translate(4.65,11.94,12.38);
            p.mulPose(Axis.XP.rotationDegrees(-25));
            box(INK,0,0,-1.26f,1.45f,1.45f,2.57f);
            box(BRASS,0,0,-.6f,1.72f,1.72f,.38f);
            p.mulPose(Axis.ZP.rotationDegrees(-degrees));
            for(int i=0;i<24;i++){
                box(TEAK,0,3,0,.826f,.62f,.65f);
                box(i%3==0?BRASS:STRIPPED_SPRUCE_WOOD,0,3,.33f,.807f,.34f,.09f);
                if(i%3==0){
                    box(BRASS,0,1.88f,0,.30f,2.13f,.34f);
                    box(TEAK,0,1.96f,.14f,.16f,1.35f,.15f);
                    box(BRASS,0,3.39f,0,.33f,.43f,.36f);
                    box(i==0?MILK:TEAK,0,3.81f,0,.4f,.64f,.45f);
                    box(i==0?SEA_LANTERN:BRASS,0,4.11f,0,.34f,.13f,.38f);
                }
                p.mulPose(Axis.ZP.rotationDegrees(15));
            }
            box(BRASS,0,0,0,1.93f,1.93f,1.06f);
            box(TEAK,0,0,.52f,1.56f,1.56f,.32f);
            box(GREEN,0,0,.71f,1.08f,1.08f,.16f);
            box(BRASS,0,0,.81f,.5f,.5f,.12f);
            p.popPose();
        }
        void gauge(boolean compass,float value,boolean live){
            p.pushPose();
            p.translate(compass?4.65:11.39,11.65,5.38);
            p.mulPose(Axis.XP.rotationDegrees(-22));
            box(INK,0,0,-.45f,4.35f,4.35f,1.16f);
            // Octagonal casing and four chamfers around the porcelain dial.
            for(int i=0;i<4;i++){
                box(compass?CYAN_TERRACOTTA:MILK,0,0,.19f+.004f*i,1.91f,4.41f,.17f);
                p.mulPose(Axis.ZP.rotationDegrees(45));
            }
            p.mulPose(Axis.ZP.rotationDegrees(180));
            for(int i=0;i<24;i++){
                box(BRASS,0,2.31f,.18f,.62f,.32f,.44f);
                if(compass||i<=9||i>=15){
                    Block tick=compass?MILK:i>=15&&i<=17?RED:INK;
                    box(tick,0,1.88f,.32f,.115f,i%3==0?.46f:.2f,.07f);
                }
                p.mulPose(Axis.ZP.rotationDegrees(15));
            }
            if(compass)box(live?SEA_LANTERN:MILK,0,2.38f,.48f,.29f,.23f,.12f);
            p.mulPose(Axis.ZP.rotationDegrees(compass?value:135-270*value));
            box(compass?RED:INK,0,.81f,.45f,.196f,1.73f,.155f);
            box(compass?MILK:BRASS,0,compass?-.74f:-.28f,.46f,.18f,compass?1.5f:.58f,.13f);
            box(BRASS,0,0,.58f,.47f,.47f,.18f);
            p.popPose();
        }
        void handles(Telegraph.Motion m){
            boolean on=m!=null;
            float pos=on?m.lever():0;
            float angle=11*pos-11;
            p.pushPose();p.translate(11.23,9.88,10.84);
            p.mulPose(Axis.XP.rotationDegrees(-angle));
            box(IRON_BLOCK,0,1.58f,0,.42f,3.35f,.44f);
            box(INK,0,3.15f,0,3.12f,.76f,.85f);
            box(MILK,0,3.15f,0,2.43f,.94f,.99f);
            for(int i:new int[]{-1,1})box(BRASS,1.39f*i,3.15f,0,.22f,.86f,.96f);
            p.popPose();
            for(int i=-2;i<=4;i++){
                var mat=on&&Cockpit.gear==i?i<0?SHROOMLIGHT:SEA_LANTERN:i<0?RED:i==0?MILK:GREEN;
                box(mat,9.91f,9.91f,11.63f-.78f*i,.8f,.15f,.29f);
                box(BRASS,12.59f,9.91f,11.63f-.78f*i,.48f,.15f,.15f);
            }
            float button=on&&Cockpit.running&&!(Cockpit.gear==0&&Cockpit.log.loss()>.1f)?10.17f:9.86f;
            box(RED,14.62f,button,12.9f,1.43f,.86f,1.87f);
            box(MILK,14.62f,button+.44f,12.9f,.85f,.085f,.21f);
            box(on&&Cockpit.running?SHROOMLIGHT:INK,14.59f,9.25f,14.18f,.71f,.36f,.21f);
            // The stepped face keeps the back switch visible over the front one.
            boolean trim=on && Cockpit.mode>=2;
            for(int i=0;i<2;i++){
                float z=8.52f+i*2.02f,y=11.88f-.66f*i;
                boolean engaged=trim && Float.isFinite(Cockpit.altitude)
                    && (i==0?Cockpit.altitude>Cockpit.height:Cockpit.altitude<Cockpit.height);
                box(INK,14.59f,8.48f+(y-9.08f)/2,z,1.91f,y-9.08f,1.94f);
                box(trim?BRASS:TEAK,14.59f,y-.6f,z,1.82f,.19f,1.87f);
                if(engaged)y-=.19f;
                box(trim?GREEN:POLISHED_DEEPSLATE,14.59f,y-.33f,z,1.53f,.56f,1.57f);
                var enamel=engaged?SEA_LANTERN:trim?MILK:POLISHED_ANDESITE;
                box(enamel,14.59f,y,z,.84f,.12f,.16f);
                if(i==0)box(enamel,14.59f,y,z,.16f,.13f,.84f);
            }
            box(on&&Cockpit.sealed?SEA_LANTERN:on&&Cockpit.leaking()?SHROOMLIGHT:INK,8.02f,12.42f,4.79f,.52f,.78f,.43f);
        }
    }
}
