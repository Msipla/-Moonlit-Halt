package dev.mispla.wayfarer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Exercise the real blueprint and slide codec in the registered client. Never touches a level. */
final class RoomProbe {
    static boolean check(String label,SlidePlan plan,Map<BlockPos,BlockState> stock){
        var closed=plan.survey(stock,false);
        if(closed.error()!=null){
            SurvivalTrail.log(label+" closed rejected "+closed.error());return false;
        }
        var open=new HashMap<>(stock);
        closed.cargo().keySet().forEach(open::remove);
        for(var e:closed.cargo().entrySet()){
            var p=e.getKey();
            if(stock.get(p)!=SlidePlan.material(e.getValue()))throw new AssertionError("state mismatch "+p);
            if(open.put(plan.at(p,true),stock.get(p))!=null)throw new AssertionError("overlap "+p);
            if(plan.vacated(p)&&stock.getOrDefault(p.below(),Loft.EMPTY).is(Wayfarer.RAIL)
                    &&stock.get(p).isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,p)){
                for(int j=0;j<(plan.vertical()?plan.travel():1);j++)
                    if(open.put(p.above(j),Wayfarer.RISER.defaultBlockState())!=null)throw new AssertionError("jack "+p);
            }
        }
        var extended=plan.survey(open,true);
        boolean valid=extended.error()==null&&closed.cargo().equals(extended.cargo());
        SurvivalTrail.log(label+" cells "+closed.cargo().size()+" reversible cargo "+valid+" "+extended.error());
        return valid;
    }
    static void observe(){
        var model=Whitecap.build().blocks();
        SurvivalTrail.log("stock size "+model.size());
        check("stock library",Whitecap.LIBRARY,model);
        if(!check("stock garden",Whitecap.GARDEN_LIFT,model)){
            var draft=new HashMap<>(model);
            int changed=0;
            for(int z:new int[]{3,9}){
                var p=new BlockPos(-3,9,z);
                if(draft.get(p).is(Blocks.DARK_PRISMARINE)){changed++;draft.put(p,Blocks.WARPED_PLANKS.defaultBlockState());}
            }
            SurvivalTrail.log("scratch posts "+changed);
            if(changed==2)check("scratch garden",Whitecap.GARDEN_LIFT,draft);
        }
    }
}
