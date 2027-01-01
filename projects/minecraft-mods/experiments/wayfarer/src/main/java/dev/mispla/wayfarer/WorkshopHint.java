package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import static dev.mispla.wayfarer.Instruments.*;

/** One line under the crosshair. Read the same grid and travel as the machine. */
final class WorkshopHint {
    private static String text(String key,Object... args){
        return I18n.get("hint.wayfarer.workshop."+key,args);
    }
    static void draw(GuiGraphics g,Minecraft mc,BlockHitResult hit,BlockState state){
        var pos=hit.getBlockPos();
        if(state.is(PatternPress.BLOCK)){
            if(mc.level.getBlockEntity(pos) instanceof PatternPress.Bed bed&&bed.stowed())
                bed(g,mc,bed,PatternPress.slot(state.getValue(PatternPress.FRONT),hit));
            return;
        }
        if(state.is(Shuttle.STROKE)){
            var unit=Shuttle.Stroke.unit(state,mc.level,pos);
            if(unit!=null)slide(g,mc,unit,state.getValue(Shuttle.Stroke.INDEX)==unit.reach());
        }else if((state.is(Shuttle.TRAY)||state.is(Shuttle.GATE))&&mc.level.getBlockEntity(pos) instanceof Shuttle.Unit unit)
            slide(g,mc,unit,false);
    }

    // Only inspect the three visible input faces while looking at the bed.
    private static String supplyHint(PatternPress.Bed bed,Item part){
        var level=bed.getLevel();
        var pos=bed.getBlockPos();
        var face=bed.getBlockState().getValue(PatternPress.FRONT);
        boolean present=false,aligned=false,sample=false;
        for(var side:Direction.Plane.HORIZONTAL){
            if(side==face)continue;
            var next=pos.relative(side);
            if(!ShuttleSpace.local(level,pos,next)||!(level.getBlockEntity(next) instanceof Carousel.Wheel wheel))continue;
            present=true;
            if(wheel.outlet()!=side.getOpposite())continue;
            aligned=true;
            for(int i=0;i<wheel.getContainerSize();i++)if(wheel.getItem(i).is(part)){
                if(wheel.available(i)>0)return "calling";
                sample=true;
            }
        }
        return !present?"attach":!aligned?"turn":sample?"sample":"calling";
    }

    private static void bed(GuiGraphics g,Minecraft mc,PatternPress.Bed bed,int aim){
        var held=mc.player.getMainHandItem();
        String title;
        var missing=bed.shortage(aim);
        int tint=FOAM;
        boolean rule=held.is(Shuttle.RULE)&&bed.taught();
        if(bed.paused()&&bed.minimum()>0){
            title=text(rule?bed.callsForParts()?"paused_cancel":"paused_request":"paused_stock",bed.minimum());
            tint=GOLD;
        }
        else if(rule)title=text(bed.callsForParts()?"cancel":"request");
        else if(bed.paused()){title=text("restore");tint=GOLD;}
        else if(held.isEmpty()&&mc.player.isShiftKeyDown()&&bed.taught())title=text("wipe");
        else if(aim==PatternPress.LID&&bed.sample(held))
            title=text(held.getCount()==bed.minimum()?"unset":"set",held.getCount());
        else if(bed.jammed()){
            tint=ALERT;
            int out=bed.output();
            if(bed.remainder())title=text(bed.dish()?"dish_return":"remainder",
                    bed.getItem(out).getHoverName().getString(24));
            else title=text(bed.dish()?"dish_jam":"jam");
        }
        else if(bed.output()>=0)title=text("take",bed.getItem(bed.output()).getHoverName().getString());
        else if(bed.waiting()){
            int n=bed.reading();
            tint=n<0?ALERT:FOAM;
            title=text(switch(n){
                case PatternPress.Bed.NO_BARREL -> "barrel";
                case PatternPress.Bed.NO_DISH -> "dish";
                case PatternPress.Bed.NO_SAMPLE -> "dish_sample";
                case PatternPress.Bed.NO_ROOM -> bed.dish()?"dish_room":"room";
                case PatternPress.Bed.NO_RECIPE -> "lost";
                default -> bed.dish()?"reserved":"enough";
            },bed.minimum());
        }
        else if(!bed.taught())title=text(bed.isEmpty()?"fill":"start");
        else if(missing!=Items.AIR){
            tint=GOLD;
            int n=bed.handCount(held);
            if(n>0)title=text(aim==PatternPress.LID?"fill_now":"fill_lid",
                    fit(mc.font,held.getItem().getDescription().getString(),72),n);
            else title=text(bed.ordering()?supplyHint(bed,missing):"need",missing.getDescription().getString(),bed.missing(missing));
            if(bed.minimum()>0)title=text("progress",bed.reading(),bed.minimum(),title);
        }else return;
        // Keep all nine ingredients visible while aiming between rows.
        int top=g.guiHeight()/8;
        int x=PocketHint.card(g,mc,tint,title,top),y=top+3;
        for(int i=0;i<9;i++){
            int u=x+(i%3)*4,v=y+(i/3)*4;
            int colour=!bed.getItem(i).isEmpty()?FOAM:bed.wants(i)!=Items.AIR?GOLD:EDGE;
            if(i==aim)g.fill(u-1,v-1,u+4,v+4,IVORY);
            g.fill(u,v,u+3,v+3,colour);
        }
    }

    private static void slide(GuiGraphics g,Minecraft mc,Shuttle.Unit unit,boolean tip){
        var held=mc.player.getMainHandItem();
        boolean shift=mc.player.isShiftKeyDown();
        String title;
        int tint=FOAM;
        if(unit.waitingAlone()){
            tint=GOLD;
            title=text("collect",unit.getItem(0).getHoverName().getString(24));
        }else if(unit.blockedAt()!=null){
            tint=unit.awaitingBin()?GOLD:ALERT;
            int n=unit.blockedAt().distManhattan(unit.getBlockPos());
            if(n==0)title=text("base");
            else title=unit.awaitingBin()?text("bin"):n>unit.length()?text("full"):text("wait",n);
        }else if(unit.moving())return;
        else if(tip&&!unit.gate()&&unit.extended()&&unit.empty()&&held.is(Items.IRON_NUGGET)){
            tint=GOLD;
            title=text(unit.route()==Shuttle.Route.NEAREST?"direct":"nearest");
        }else if(held.is(Shuttle.RULE)){
            tint=GOLD;
            if(tip&&unit.extended()&&unit.empty())
                title=text(unit.gate()?"signal":unit.route()==Shuttle.Route.ROUND?"direct":"loop");
            else title=text(shift?"hold":"link");
        }else if(tip&&!unit.gate()&&unit.extended()&&unit.empty()&&!shift){
            title=held.isEmpty()?text("empty_tip"):text("send_back",fit(mc.font,held.getHoverName().getString(),84));
        }else if(!held.isEmpty())return;
        else if(unit.parked){title=text("restore");tint=GOLD;}
        else if(!unit.empty()){
            if(!tip&&unit.extended()||shift&&!unit.stowed())return;
            title=text(tip||shift?"take":"deliver",fit(mc.font,unit.getItem(0).getHoverName().getString(),84));
        }else if(unit.extended()){
            if(shift)return;
            title=text(unit.route()==Shuttle.Route.NEAREST?"near_back":"back",unit.reach());
        }else if(unit.stowed())title=text(shift?"adjust":unit.route()==Shuttle.Route.NEAREST?"near_out":"out",unit.length());
        else return;
        int x=PocketHint.card(g,mc,tint,title),y=g.guiHeight()/2+27;
        for(int i=0;i<6;i++)g.fill(x+2*i,y-(i<unit.reach()?4:1),x+2*i+1,y+4,i<unit.reach()?tint:EDGE);
    }
}
