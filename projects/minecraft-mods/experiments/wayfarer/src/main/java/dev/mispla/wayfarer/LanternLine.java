package dev.mispla.wayfarer;

import java.util.LinkedHashMap;
import java.util.function.Function;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import static dev.mispla.wayfarer.Interior.*;

/** A narrow gallery behind the bearing. Same sight lines for the dimmer and
 * the hanging bells. Glazing lets light through, but stops the draught. */
final class LanternLine {
    static final int LENGTH=6;
    static boolean lamp(BlockState s){
        return s.hasProperty(LIGHT)&&!(s.getBlock() instanceof RigSocket);
    }
    static void trace(BlockPos root,Direction face,Function<BlockPos,BlockState> read,
                      boolean wind,Consumer<BlockPos> receive){
        var back=face.getOpposite();
        for(int row=-1;row<=1;row++){
            var p=root.above(row);
            for(int n=1;n<=LENGTH;n++){
                p=p.relative(back);
                var s=read.apply(p);
                if(s==null)break;
                if(s.isAir())continue;
                if(s.getBlock() instanceof Furniture f&&f.kind==Furnishing.BLIND){
                    if(s.getValue(Furniture.FOLDED))continue;
                    break;
                }
                if(lamp(s)){receive.accept(p);continue;}
                if(!wind&&s.getBlock() instanceof AbstractGlassBlock)continue;
                if(!wind&&row==0&&s.getBlock() instanceof RigSocket socket&&socket.kind==RigPlan.Kind.FAN
                    &&s.getValue(FRONT)==back)receive.accept(p);
                break;
            }
        }
    }
    static void dim(ServerPlayer p,BlockPos pos,BlockState state,Drive d){
        var w=p.serverLevel();
        if(!p.mayBuild()||!inReach(p,pos)||!w.mayInteract(p,pos))return;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
        if(ship!=null&&(d==null||!d.ownedBy(p)||!d.docked()||d.slide.moving()||!ship.isStatic()||d.form()==Hull.Mode.AIR)){
            p.displayClientMessage(Component.literal("收桨停稳后，由驾驶员空手调节廊灯"),true);
            return;
        }
        int next=(state.getValue(LIGHT)+2)%3;
        var targets=new LinkedHashMap<BlockPos,BlockState>();
        targets.put(pos,state.setValue(LIGHT,next));
        boolean linked=ship!=null&&!p.isShiftKeyDown()&&d.rig.mounts().stream().anyMatch(m->
            m.root().equals(pos.subtract(d.getBlockPos()))&&m.matches(state));
        var lamps=new java.util.ArrayList<BlockPos>();
        if(linked)trace(pos,state.getValue(FRONT),at->w.hasChunkAt(at)&&
            VSGameUtilsKt.getLoadedShipManagingPos(w,at)==ship?w.getBlockState(at):null,false,lamps::add);
        int count=0;
        for(var at:lamps){
            var s=w.getBlockState(at);
            if(!w.mayInteract(p,at)||!Furniture.ready(w,at))continue;
            if(!lamp(s)&&d.rig.mounts().stream().noneMatch(m->
                m.root().equals(at.subtract(d.getBlockPos()))&&m.matches(s)))continue;
            count++;
            if(s.getValue(LIGHT)!=next)targets.put(at,s.setValue(LIGHT,next));
        }
        if(!Slide.replace(w,targets)){
            p.displayClientMessage(Component.literal("灯组有变化，未调光"),true);return;
        }
        w.playSound(null,pos,SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.12f,.65f+next*.16f);
        String mode=switch(next){case 2->"明灯";case 1->"夜灯";default->"熄灯";};
        String tip=!linked?"单灯":count==0?"机座背后六格内可放吊灯":"带动 "+count+" 盏  ·  潜行只调本灯";
        p.displayClientMessage(Component.literal("折冠  ·  "+mode+"  /  "+tip),true);
    }
}
