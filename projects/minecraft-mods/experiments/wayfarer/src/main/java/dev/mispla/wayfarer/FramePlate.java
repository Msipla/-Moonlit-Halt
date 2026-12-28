package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.*;

/** Preset-only fairings keep their original block, lighting and collision during travel.
 * The keel renderer takes ownership of the moving faces until the next lock. */
final class FramePlate extends Block {
    static final BooleanProperty MOVING=BooleanProperty.create("folding");
    private static final Set<Drive> active=Collections.newSetFromMap(new WeakHashMap<>());
    FramePlate(Properties settings){
        super(settings);
        registerDefaultState(defaultBlockState().setValue(MOVING,false));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> def){def.add(MOVING);}
    public RenderShape getRenderShape(BlockState state){
        return state.getValue(MOVING)?RenderShape.INVISIBLE:RenderShape.MODEL;
    }
    public VoxelShape getOcclusionShape(BlockState s,BlockGetter w,BlockPos pos){
        return s.getValue(MOVING)||s.is(Wayfarer.TREAD)?Shapes.empty():Shapes.block();
    }
    static void begin(Drive d){active.add(d);}
    static void release(Drive d,ServerLevel w){
        active.remove(d);
        if(d.plan()!=Design.ROVER && d.plan()!=Design.BELUGA)return;
        Hull.frame(d.form(),d.plan()).forEach((off,state)->{
            var pos=d.getBlockPos().offset(off);
            if(w.hasChunkAt(pos)&&w.getBlockState(pos)==state.setValue(MOVING,true))
                w.setBlock(pos,state,UPDATE_CLIENTS);
        });
    }
    public void tick(BlockState state,ServerLevel w,BlockPos pos,RandomSource rng){
        if(!state.getValue(MOVING))return;
        for(var d:active){
            if(!d.isRemoved() && d.getLevel()==w && d.shift!=null && !d.shift.finished(w.getGameTime()) &&
                Hull.frame(d.form(),d.plan()).containsKey(pos.subtract(d.getBlockPos()))){
                w.scheduleTick(pos,this,100);return;
            }
        }
        w.setBlock(pos,state.setValue(MOVING,false),UPDATE_CLIENTS);
    }
}
