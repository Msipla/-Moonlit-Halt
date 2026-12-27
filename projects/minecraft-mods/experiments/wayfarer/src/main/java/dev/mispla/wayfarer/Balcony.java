package dev.mispla.wayfarer;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Shared travel interlock, animation clock and reversible panel placement for the balcony and parlor. */
final class Balcony {
    static final int TILES=6, BENCH=4, TICKS=28;
    BlockPos root=BlockPos.ZERO;
    Direction facing=Direction.NORTH;
    boolean parlor;
    private boolean open;
    int status() {return out() ? (parlor?2:0)+(moving()?2:1) : 0;}
    String name() {return parlor?"花厅":"阳台";}
    private int ticks() {return parlor?Parlor.TICKS:TICKS;}
    private int motion;
    private long due;

    boolean out() {return open || moving();}
    boolean moving() {return motion!=0;}
    float progress(double time) {
        float t=Mth.clamp((float)(1-(due-time)/ticks()),0,1);
        return motion<0 ? 1-t : t;
    }
    static BlockPos offset(BlockPos root,Direction side,int i) {
        return root.relative(side,1+i/3).relative(side.getClockWise(),i%3-1);
    }
    private BlockPos cell(Drive d,int i) {
        return d.getBlockPos().offset(offset(root,facing,i));
    }
    static BlockState floor(Direction direction,int i) {
        return Wayfarer.LEAF.defaultBlockState().setValue(Leaf.FACING,direction).setValue(Leaf.TILE,i);
    }
    static BlockPos obstruction(BlockPos root,Direction side,Predicate<BlockPos> occupied) {
        var hit=Gangway.Span.obstruction(root,true,occupied);
        for (int i=0;i<TILES && hit==null;i++)
            hit=Gangway.Span.obstruction(offset(root,side,i),false,occupied);
        return hit;
    }

    // Only the client needs the animation clock. A reloaded world never completes an old request.
    void write(CompoundTag tag,boolean client) {
        if (!open && !(client && moving())) return;
        var data=new CompoundTag();
        data.putLong("Root",root.asLong());
        data.putInt("Side",facing.get2DDataValue());
        data.putBoolean("Open",open);
        if (parlor) data.putBoolean("Parlor",true);
        if (client && moving()) {
            data.putInt("Motion",motion);
            data.putLong("Due",due);
        }
        tag.put("WayfarerBalcony",data);
    }

    void read(CompoundTag tag,boolean client) {
        parlor=open=false;
        motion=0;
        if (!tag.contains("WayfarerBalcony",10)) return;
        var data=tag.getCompound("WayfarerBalcony");
        root=BlockPos.of(data.getLong("Root"));
        if (!Gangway.Span.inReach(root)) return;
        facing=Direction.from2DDataValue(data.getInt("Side") & 3);
        parlor=data.getBoolean("Parlor");
        open=data.getBoolean("Open");
        if (client && !open) {
            motion=Mth.clamp(data.getInt("Motion"),-1,1);
            due=data.getLong("Due");
        }
    }

    void deploy(Drive d,ServerPlayer p,LoadedServerShip ship,BlockPos pos,Direction side) {
        root=pos.subtract(d.getBlockPos());
        facing=side;
        parlor=p.serverLevel().getBlockState(pos).is(Wayfarer.PARLOR);
        if (!Gangway.Span.inReach(root)) {d.say(p,name()+"座超出整备范围");return;}
        String issue=check(d,ship,p,true);
        if (issue!=null) {d.say(p,issue);return;}
        transition(d,ship,1);
        d.say(p,name()+"正在展开  ·  听到锁定声后再上台");
    }

    void stow(Drive d,ServerPlayer p,LoadedServerShip ship) {
        if (moving()) {d.say(p,name()+"正在收放，请稍候");return;}
        if (!open || !p.mayBuild() || !ship.isStatic()) return;
        var w=p.serverLevel();
        for (var visitor:w.players()) {
            if (parlor && ParlorDesk.inUse(visitor.containerMenu,d)) {
                d.say(p,"有人正在使用花厅书桌");return;
            }
            if (visitor.containerMenu instanceof Bench bench && bench.drive==d) {
                d.say(p,"有人正在使用阳台工作台");return;
            }
        }
        var issue=check(d,ship,p,false);
        if (issue!=null) {d.say(p,issue);return;}
        if (!changePanels(w,d,false)) {d.say(p,name()+"未能收起，请检查台面");return;}
        transition(d,ship,-1);
    }

    private String check(Drive d,LoadedServerShip ship,ServerPlayer p,boolean extend) {
        var w=p.serverLevel();
        var mount=d.getBlockPos().offset(root);
        if (extend) {
            if (!w.hasChunkAt(mount)) return name()+"座尚未加载";
            var state=w.getBlockState(mount);
            if (!state.is(parlor?Wayfarer.PARLOR:Wayfarer.BALCONY) || state.getValue(DeckMount.FACING)!=facing) return name()+"座已变化";
        }
        if (parlor) return Parlor.check(p,ship,mount,facing,extend);
        for (int i=0;i<TILES;i++) {
            var pos=cell(d,i);
            if (!w.hasChunkAt(pos) || w.isOutsideBuildHeight(pos.above(2))
                || VSGameUtilsKt.getLoadedShipManagingPos(w,pos)!=ship) return "阳台超出本船已加载范围";
            if (!extend && w.getBlockState(pos)==floor(facing,i)
                && (!w.isEmptyBlock(pos.above()) || !w.isEmptyBlock(pos.above(2))))
                return "请清空阳台  ·  "+where(i)+"仍有方块";
            String issue=DeckMount.outside(p,ship,pos,extend,"阳台上有人、生物或掉落物");
            if (issue!=null) return issue+"  ·  "+where(i);
        }
        if (extend) {
            var hit=obstruction(mount,facing,pos->!w.isEmptyBlock(pos));
            if (hit!=null) return "阳台展开受阻  ·  请留出 3 × 2 格及上方两格";
        }
        return null;
    }

    private static String where(int i) {
        return (i<3?"内排":"外排")+switch(i%3) {case 0->"左侧";case 1->"中间";default->"右侧";};
    }

    // Stage the whole attachment before sending neighbour notifications. A player edit is never erased.
    record Panel(BlockPos pos,BlockState state) {}
    private boolean changePanels(ServerLevel w,Drive d,boolean place) {
        var panels=new java.util.ArrayList<Panel>();
        if (parlor) {
            var mount=d.getBlockPos().offset(root);
            for (var piece:Parlor.PARTS) panels.add(new Panel(piece.at(mount,facing),piece.state(facing)));
        } else {
            for (int i=0;i<TILES;i++) panels.add(new Panel(cell(d,i),floor(facing,i)));
        }
        boolean ok=placePanels(w,panels,place);
        open=ok?place:panels.stream().anyMatch(b->w.getBlockState(b.pos)==b.state);
        if(!ok)d.syncHull();
        return ok;
    }

    static boolean placePanels(ServerLevel w,java.util.List<Panel> panels,boolean place) {
        int flags=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        var changed=new java.util.ArrayList<Panel>();
        var air=Blocks.AIR.defaultBlockState();
        for (var panel:panels) {
            if (!place && w.getBlockState(panel.pos)!=panel.state) continue;
            if ((place && !w.isEmptyBlock(panel.pos)) || !w.setBlock(panel.pos,place?panel.state:air,flags)) {
                for (int j=changed.size()-1;j>=0;j--) {
                    var prev=changed.get(j);
                    if (w.getBlockState(prev.pos)==(place?prev.state:air))
                        w.setBlock(prev.pos,place?air:prev.state,flags);
                }
                return false;
            }
            changed.add(panel);
        }
        for (var panel:changed) w.updateNeighborsAt(panel.pos,panel.state.getBlock());
        return true;
    }

    void tick(Drive d,ServerLevel w,LoadedServerShip ship,ServerPlayer p) {
        if (!moving()) return;
        if (motion>0 && (p==null || !p.mayBuild() || !ship.isStatic())) {
            transition(d,ship,0);
            return;
        }
        if (w.getGameTime()<due) {
            // Recheck the full swept volume at each mechanical changeover.
            long elapsed=ticks()-(due-w.getGameTime());
            if (parlor ? elapsed==22 || elapsed==48 || elapsed==61 : elapsed==TICKS/2) {
                if (motion>0) {
                    String issue=check(d,ship,p,true);
                    if (issue!=null) {transition(d,ship,0);d.say(p,issue);return;}
                }
                if (parlor) sound(d,ship,elapsed==48?SoundEvents.IRON_TRAPDOOR_OPEN:
                    SoundEvents.WOODEN_TRAPDOOR_OPEN,.36f,(motion>0?.69f:1.28f)+motion*elapsed*.008f);
                else sound(d,ship,SoundEvents.WOODEN_TRAPDOOR_OPEN,.35f,motion>0?.8f:1.1f);
            }
            return;
        }
        String message=name()+"已收起"+(d.bridge.out()?"  ·  离港前请收回舷桥":"");
        if (motion>0) {
            var issue=check(d,ship,p,true);
            if (issue!=null) message=issue;
            else if (changePanels(w,d,true)) message=parlor?"花厅已锁定  ·  窗前从左到右为合成、制图、储物":"阳台已锁定  ·  空手右击外排九宫格可合成";
            else message="展开中断  ·  请检查台面";
        }
        transition(d,ship,0);
        if (p!=null) d.say(p,message);
    }

    private void transition(Drive d,LoadedServerShip ship,int state) {
        var w=(ServerLevel)d.getLevel();
        boolean aborted=state==0 && motion>0 && !open;
        motion=state;
        due=w.getGameTime()+ticks();
        d.syncHull();
        if (aborted) sound(d,ship,SoundEvents.PISTON_CONTRACT,.34f,.52f);
        else sound(d,ship,state==0?SoundEvents.IRON_TRAPDOOR_CLOSE:
            state>0?SoundEvents.PISTON_EXTEND:SoundEvents.PISTON_CONTRACT,.44f,state==0?.93f:.67f);
    }

    private void sound(Drive d,LoadedServerShip ship,net.minecraft.sounds.SoundEvent event,float volume,float pitch) {
        var pos=d.getBlockPos().offset(root);
        var v=ship.getShipToWorld().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5));
        d.getLevel().playSound(null,v.x,v.y,v.z,event,SoundSource.BLOCKS,volume,pitch);
    }

    static final class Leaf extends HorizontalDirectionalBlock {
        static final IntegerProperty TILE=IntegerProperty.create("tile",0,TILES-1);
        private static final VoxelShape SHAPE=Block.box(0,12,0,16,16,16);
        Leaf() {
            super(Properties.of().strength(-1,3600000).noLootTable().noOcclusion().sound(SoundType.WOOD)
                .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(TILE)==BENCH?9:5));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {b.add(FACING,TILE);}
        public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c) {return SHAPE;}
        public InteractionResult use(BlockState s,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
            if (s.getValue(TILE)!=BENCH || hand!=InteractionHand.MAIN_HAND ||
                !player.getMainHandItem().isEmpty() || player.isShiftKeyDown()) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p && !p.isSpectator()) {
                var drive=Drive.aboard(p);
                if (drive!=null && drive.patio.access(drive,p,pos))
                    p.openMenu(new SimpleMenuProvider((id,inv,user)->new Bench(id,inv,drive,pos),
                        Component.translatable("container.wayfarer.balcony")));
            }
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
    }

    private boolean access(Drive d,ServerPlayer p,BlockPos pos) {
        var w=p.serverLevel();
        if (!open || d.isRemoved() || d.getLevel()!=w || !pos.equals(cell(d,BENCH)) || !w.hasChunkAt(pos)
            || w.getBlockState(pos)!=floor(facing,BENCH)) return false;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
        if (ship==null || !ship.isStatic()) return false;
        var v=ship.getShipToWorld().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5));
        return p.distanceToSqr(v.x,v.y,v.z)<=64;
    }

    // Vanilla crafting returns the contents on close. Its normal distance test uses shipyard coordinates.
    private static final class Bench extends CraftingMenu {
        final Drive drive;
        final BlockPos pos;
        Bench(int id,Inventory inventory,Drive drive,BlockPos pos) {
            super(id,inventory,ContainerLevelAccess.create(inventory.player.level(),pos));
            this.drive=drive;
            this.pos=pos;
        }
        @Override public boolean stillValid(Player player) {
            return player instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && drive.patio.access(drive,p,pos);
        }
    }
}
