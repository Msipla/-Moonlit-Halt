package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;


import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** One telescopic gangway per keel. */
final class Gangway {
    static final int REACH = 3, TICKS = 7;

    static final class Tread extends HorizontalDirectionalBlock {
        static final IntegerProperty SECTION=IntegerProperty.create("section",1,REACH);
        private static final VoxelShape SHAPE=Block.box(0,12,0,16,16,16);
        Tread() {
            super(Properties.of().strength(-1,3600000).noLootTable().noOcclusion().sound(SoundType.METAL)
                .pushReaction(PushReaction.BLOCK).lightLevel(s->5));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING,SECTION); }
        public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos p,CollisionContext ctx) { return SHAPE; }
    }

    // The client animates only the moving end. Physical support is committed by the server.
    static final class Span {
        BlockPos root=BlockPos.ZERO;
        Direction facing=Direction.NORTH;
        int length;
        private int motion;
        private long due;
        boolean out() { return length!=0 || motion!=0; }
        boolean moving() { return motion!=0; }
        BlockPos at(int index) { return root.relative(facing,index); }
        BlockState tread(int index) {
            return Wayfarer.STEP.defaultBlockState().setValue(FACING,facing).setValue(Tread.SECTION,index);
        }
        float fraction(double now) {
            float t=Mth.clamp((float)(1-(due-now)/TICKS),0,1);
            return motion>0?ease(t):1-ease(t);
        }
        static float ease(float t) {
            return t*t*(3-2*t);
        }

        // Loading a save never resumes construction. Send the animation only to viewers.
        void write(CompoundTag tag,boolean client) {
            if (length==0 && !(client && moving())) return;
            var data=new CompoundTag();
            data.putLong("Root",root.asLong());
            data.putInt("Side",facing.get2DDataValue());
            data.putInt("Length",length);
            if (client && moving()) {
                data.putInt("Motion",motion);
                data.putLong("Due",due);
            }
            tag.put("WayfarerGangway",data);
        }

        void read(CompoundTag tag,boolean client) {
            length=motion=0;
            if (!tag.contains("WayfarerGangway",10)) return;
            var data=tag.getCompound("WayfarerGangway");
            root=BlockPos.of(data.getLong("Root"));
            if (!inReach(root)) return;
            facing=Direction.from2DDataValue(data.getInt("Side") & 3);
            length=Mth.clamp(data.getInt("Length"),0,REACH);
            if (client && length<REACH) {
                motion=Mth.clamp(data.getInt("Motion"),-1,1);
                due=data.getLong("Due");
            }
        }

        // Use the same local envelope for the workshop preview and server-side extension.
        static BlockPos obstruction(BlockPos floor, boolean mount, java.util.function.Predicate<BlockPos> occupied) {
            for (int y=mount?1:0;y<=2;y++) {
                var p=floor.above(y);
                if (occupied.test(p)) return p;
            }
            return null;
        }

        static boolean inReach(BlockPos base) {
            return Loft.fits(base);
        }

        void deploy(Drive d,ServerPlayer player,LoadedServerShip ship,BlockPos pos,Direction side) {
            root=pos.subtract(d.getBlockPos());
            facing=side;
            if (!inReach(root)) { d.say(player,"舷桥座超出整备范围");return; }
            String problem=clearance(d,ship,player,1,true);
            if (problem!=null) {d.say(player,problem);return;}
            advance(d,1);
            d.say(player,"舷桥展开中  ·  请在甲板上等候");
        }

        void stow(Drive d,ServerPlayer player,LoadedServerShip ship) {
            if (!out() || !player.mayBuild() || !ship.isStatic()) return;
            if (moving()) {d.say(player,"舷桥正在伸缩");return;}
            withdraw(d,ship,player);
        }

        private void advance(Drive d,int direction) {
            motion=direction;
            var world=(ServerLevel)d.getLevel();
            due=world.getGameTime()+TICKS;
            d.syncHull();
            var pivot=shipPoint(d,world);
            if (pivot!=null) world.playSound(null,pivot.x,pivot.y,pivot.z,
                direction==0?SoundEvents.IRON_TRAPDOOR_CLOSE:direction<0?SoundEvents.PISTON_CONTRACT:SoundEvents.PISTON_EXTEND,
                SoundSource.BLOCKS,direction==0?.48f:.24f,direction==0?1.2f:.8f+.12f*length);
        }

        private org.joml.Vector3d shipPoint(Drive d,ServerLevel world) {
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(world,d.getBlockPos());
            if (ship==null) return null;
            var p=d.getBlockPos().offset(root);
            return ship.getShipToWorld().transformPosition(new org.joml.Vector3d(p.getX()+.5,p.getY()+.5,p.getZ()+.5));
        }

        private void halt(Drive d,ServerPlayer p,String reason) {
            if (moving()) advance(d,0);
            if (p!=null) d.say(p,reason);
        }

        void tick(Drive d, ServerLevel world, LoadedServerShip ship, ServerPlayer player) {
            if (!moving() || world.getGameTime()<due) return;
            if (player==null || !player.mayBuild() || !ship.isStatic()) {advance(d,0);return;}
            if (motion<0) {withdraw(d,ship,player);return;}
            var mount=d.getBlockPos().offset(root);
            if (!world.hasChunkAt(mount)) {halt(d,player,"舷桥座尚未加载");return;}
            var base=world.getBlockState(mount);
            if (!base.is(Wayfarer.GANGWAY) || base.getValue(FACING)!=facing) {
                halt(d,player,"舷桥座已变化，停止展开");return;
            }
            String problem=clearance(d,ship,player,length+1,true);
            if (problem!=null) {halt(d,player,problem);return;}
            var cell=d.getBlockPos().offset(at(length+1));
            if (!world.setBlock(cell,tread(length+1),Block.UPDATE_ALL)) {halt(d,player,"舷桥展开受阻");return;}
            length++;
            String stop=length==REACH?null:clearance(d,ship,player,length+1,true);
            if (length==REACH || stop!=null) {
                // Keep the crossing and retraction cues visible even if a rig reports a long fault.
                String locked="舷桥锁定"+length+"格 · 确认接岸再走 · 空手点桥座收回";
                halt(d,player,stop==null?locked:locked+" · "+stop);
            } else advance(d,1);
        }

        private void withdraw(Drive d,LoadedServerShip ship,ServerPlayer player) {
            if (length==0) {
                halt(d,player,d.patio.out() ? "舷桥已收回  ·  离港前请收起"+d.patio.name() : "舷桥已收回");
                return;
            }
            for (int i=1;i<=length;i++) {
                String problem=clearance(d,ship,player,i,false);
                if (problem!=null) {halt(d,player,problem);return;}
            }
            var world=player.serverLevel();
            var cell=d.getBlockPos().offset(at(length));
            // Never erase a replacement block, even after a restart or a creative edit.
            if (world.getBlockState(cell)==tread(length) && !world.removeBlock(cell,false)) {
                halt(d,player,"舷桥未能收回");return;
            }
            length--;
            advance(d,-1);
        }

        private String clearance(Drive d,LoadedServerShip ship,ServerPlayer player,int index,boolean extend) {
            var world=player.serverLevel();
            var cell=d.getBlockPos().offset(at(index));
            if (!world.hasChunkAt(cell) || VSGameUtilsKt.getLoadedShipManagingPos(world,cell)!=ship)
                return "舷桥超出本船已加载范围";
            if (extend) {
                if (obstruction(d.getBlockPos().offset(root),true,p->!world.isEmptyBlock(p))!=null)
                    return "请留出桥座上方两格空间";
                var hit=obstruction(cell,false,p->!world.isEmptyBlock(p));
                if (hit!=null) return hit.equals(cell)?"船侧空间不足":"请留出桥面上方空间";
            } else if (world.getBlockState(cell)==tread(index) && !world.isEmptyBlock(cell.above())) {
                return "请先移走踏板上的方块";
            }

            return DeckMount.outside(player,ship,cell,extend,"桥面有人或物品，请先让开");
        }
    }
}
