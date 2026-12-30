package dev.mispla.wayfarer;

import java.util.LinkedHashMap;
import java.util.function.Function;
import java.util.function.Consumer;
import java.util.function.BiConsumer;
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
        for(int row=-1;row<=1;row++)
            row(root,face,row,LENGTH,read,(at,path)->{if(!wind||path==Path.OPEN)receive.accept(at);});
    }

    enum Path {
        OPEN("风路通畅  ·  开桨会响，熄灯可静音"),
        GLASS("隔窗可调光  ·  玻璃挡风"),
        BLIND("帘子挡住了  ·  卷起再试"),
        WALL("中间有隔断  ·  留一条空隙"),
        NONE("移到折冠背后六格内  ·  可高低一格");
        final String tip;
        Path(String tip){this.tip=tip;}
    }

    // The same walk drives group dimming, wind and a hand test. Glass
    // changes the rest of this ray, never the rows above or below it.
    private static Path row(BlockPos root,Direction face,int height,int length,Function<BlockPos,BlockState> read,
                            BiConsumer<BlockPos,Path> receive){
        var back=face.getOpposite();
        var p=root.above(height);
        Path path=Path.OPEN;
        for(int n=1;n<=length;n++){
            p=p.relative(back);
            var s=read.apply(p);
            if(s==null)return Path.WALL;
            if(s.isAir())continue;
            if(s.getBlock() instanceof Furniture f&&f.kind==Furnishing.BLIND){
                if(s.getValue(Furniture.FOLDED))continue;
                return Path.BLIND;
            }
            if(lamp(s)){receive.accept(p,path);continue;}
            if(s.getBlock() instanceof AbstractGlassBlock){path=Path.GLASS;continue;}
            if(height==0&&s.getBlock() instanceof RigSocket socket&&socket.kind==RigPlan.Kind.FAN
                &&s.getValue(FRONT)==back)receive.accept(p,path);
            return Path.WALL;
        }
        return path;
    }

    static int aligned(BlockPos root,Direction face,BlockPos bell){
        int delta=bell.getY()-root.getY();
        if(Math.abs(delta)>1)return 0;
        int steps=Math.abs(bell.getX()-root.getX())+Math.abs(bell.getZ()-root.getZ());
        return steps<=LENGTH&&root.above(delta).relative(face.getOpposite(),steps).equals(bell)?steps:0;
    }

    static Path path(Drive d,BlockPos bell){
        var w=d.getLevel();
        Path best=Path.NONE;
        for(var m:d.rig.mounts()){
            if(m.kind()!=RigPlan.Kind.FAN)continue;
            var root=d.getBlockPos().offset(m.root());
            int steps=aligned(root,m.face(),bell);
            if(steps==0||!w.hasChunkAt(root)||!m.matches(w.getBlockState(root)))continue;
            // Stop at the lamp itself so the far side cannot veto a connection.
            var result=row(root,m.face(),bell.getY()-root.getY(),steps-1,at->
                !w.hasChunkAt(at)?null:w.getBlockState(at),
                (at,path)->{});
            if(result.ordinal()<best.ordinal())best=result;
            if(best==Path.OPEN)break;
        }
        return best;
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
