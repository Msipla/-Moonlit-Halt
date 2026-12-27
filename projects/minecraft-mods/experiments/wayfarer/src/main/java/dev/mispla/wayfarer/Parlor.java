package dev.mispla.wayfarer;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** One immutable set of local cuts for assembly, preview, the moving ribs and the locked room. */
final class Parlor {
    static final int RADIUS=3, DEPTH=5, RIDGE=5, TICKS=76;
    enum Part implements StringRepresentable {
        DECK, RUNNER, ROSE, SILL, WINDOW, ARCH, POST, LIGHT, BEAM, EAVE, PITCH, SKY, RIDGE,
        SHELF, PLANTER, CUSHION, BENCH, ATLAS, LOCKER, PENDANT;
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        boolean desk() { return this==BENCH || this==ATLAS || this==LOCKER; }
        int light() { return switch(this) { case LIGHT -> 14; case PENDANT -> 15; case ATLAS -> 8; default -> 0; }; }
    }
    record Piece(int x,int depth,int y,Part part,int turn) {
        BlockPos at(BlockPos root,Direction side) {return cell(root,side,x,depth).above(y);}
        Direction face(Direction side) {return Direction.from2DDataValue((side.get2DDataValue()+turn)&3);}
        BlockState state(Direction side) {
            return Wayfarer.PANE.defaultBlockState().setValue(Panel.PART,part).setValue(Panel.FACING,face(side));
        }
    }

    static BlockPos cell(BlockPos root,Direction side,int x,int depth) {
        return root.relative(side,depth).relative(side.getClockWise(),x);
    }
    static final List<Piece> PARTS=plan();
    private static List<Piece> plan() {
        var parts=new ArrayList<Piece>();
        for (int z=1;z<=DEPTH;z++) for (int x=-RADIUS;x<=RADIUS;x++) {
            int a=Math.abs(x);
            boolean end=z==1 || z==DEPTH, corner=end && a==RADIUS;
            int turn=corner || a<RADIUS ? z==1?2:0 : Integer.signum(x);
            Part floor=a<=1 && z<=3 ? (z==2 && x==0?Part.ROSE:Part.RUNNER) : Part.DECK;
            parts.add(new Piece(x,z,0,floor,0));
            if (a==RADIUS || z==DEPTH || z==1 && a==2) {
                parts.add(new Piece(x,z,1,corner?Part.POST:Part.SILL,turn));
                parts.add(new Piece(x,z,2,corner?Part.POST:Part.WINDOW,turn));
                parts.add(new Piece(x,z,3,corner?Part.LIGHT:Part.ARCH,turn));
            }
            if (a>=2) {
                parts.add(new Piece(x,z,4,a==3?Part.EAVE:Part.PITCH,Integer.signum(x)));
            } else {
                if (end) parts.add(new Piece(x,z,4,Part.BEAM,z==1?2:0));
                if (x==0 && (z==2 || z==4)) parts.add(new Piece(x,z,4,Part.PENDANT,0));
                parts.add(new Piece(x,z,5,x==0?Part.RIDGE:Part.SKY,0));
            }
            if (a==2 && z>=2 && z<=4) {
                var furnishing=switch(z) { case 4 -> Part.SHELF; case 3 -> Part.CUSHION; default -> Part.PLANTER; };
                parts.add(new Piece(x,z,1,furnishing,z==4?0:Integer.signum(x)));
                if (z==4) parts.add(new Piece(x,z,2,Part.SHELF,0));
            }
            if (z==4 && a<2)
                parts.add(new Piece(x,z,1,x==0?Part.ATLAS:x<0?Part.BENCH:Part.LOCKER,0));
        }
        return List.copyOf(parts);
    }

    static BlockPos obstruction(BlockPos root,Direction side,Predicate<BlockPos> occupied) {
        for(int y=1;y<=2;y++) if(occupied.test(root.above(y)))return root.above(y);
        for(int z=1;z<=DEPTH;z++) for(int x=-RADIUS;x<=RADIUS;x++) {
            var bottom=cell(root,side,x,z);
            for(int y=0;y<=RIDGE+1;y++) if(occupied.test(bottom.above(y)))return bottom.above(y);
        }
        return null;
    }

    static String check(ServerPlayer p,LoadedServerShip ship,BlockPos root,Direction side,boolean extend) {
        var w=p.serverLevel();
        if (extend && (!w.isEmptyBlock(root.above()) || !w.isEmptyBlock(root.above(2)))) return "请留出花厅入口上方两格";
        var expected=new HashMap<BlockPos,BlockState>();
        if (!extend) for (var piece:PARTS) expected.put(piece.at(root,side),piece.state(side));
        for(int z=1;z<=DEPTH;z++) for(int x=-RADIUS;x<=RADIUS;x++) {
            var bottom=cell(root,side,x,z);
            if (!w.hasChunkAt(bottom) || w.isOutsideBuildHeight(bottom.above(RIDGE+1))
                || VSGameUtilsKt.getLoadedShipManagingPos(w,bottom)!=ship) return "花厅超出本船已加载范围";
            // Keep one layer above the skylight clear on both entry and exit.
            for(int y=0;y<=RIDGE+1;y++) {
                var at=bottom.above(y);
                var state=w.getBlockState(at);
                if (!state.isAir() && state!=expected.get(at))
                    return (extend?"展开受阻":"请移走新增方块")+"  ·  "+location(x,z)+"  第 "+(y+1)+" 层";
            }
            String issue=DeckMount.outside(p,ship,bottom,extend,"花厅有人、生物或物品",extend?RIDGE+1:RIDGE+2.25);
            if (issue!=null) return issue+"  ·  "+location(x,z);
        }
        return null;
    }

    static String location(int x,int depth) {
        return "向外 "+depth+" 格  "+(x==0?"中间":(x<0?"左":"右")+Math.abs(x)+" 格");
    }

    // Rotated, cached collision boxes. North-facing frames sit at the outside edge.
    static final class Panel extends HorizontalDirectionalBlock {
        static final EnumProperty<Part> PART=EnumProperty.create("part",Part.class);
        private static final VoxelShape[] SHAPES=shapes();
        Panel() {
            super(Properties.of().strength(-1,3600000).noLootTable().noOcclusion().sound(SoundType.WOOD)
                .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(PART).light()));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {b.add(FACING,PART);}
        private static VoxelShape[] shapes() {
            var result=new VoxelShape[Part.values().length*4];
            for(var part:Part.values()) for(var dir:Direction.Plane.HORIZONTAL) {
                int z= switch(part) {
                    case WINDOW,ARCH -> 4; case SILL -> 7; case SHELF -> 12; case BEAM -> 5; default -> 16;
                };
                int top=switch(part) {
                    case EAVE -> 8; case SKY -> 4; case RIDGE -> 7; case CUSHION -> 10;
                    case BENCH,ATLAS,LOCKER -> 14; default -> 16;
                };
                int base=switch(part) { case DECK,RUNNER,ROSE -> 12; case PITCH -> 8; default -> 0; };
                var shape=switch(dir) {
                    case NORTH -> box(0,base,0,16,top,z);
                    case SOUTH -> box(0,base,16-z,16,top,16);
                    case EAST -> box(16-z,base,0,16,top,16);
                    default -> box(0,base,0,z,top,16);
                };
                result[part.ordinal()*4+dir.get2DDataValue()]=switch(part) {
                    case PENDANT -> box(4,1,4,12,16,12);
                    case POST,LIGHT -> box(2,0,2,14,16,14);
                    default -> shape;
                };
            }
            return result;
        }
        public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c) {
            return SHAPES[s.getValue(PART).ordinal()*4+s.getValue(FACING).get2DDataValue()];
        }
        public InteractionResult use(BlockState s,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
            var part=s.getValue(PART);
            if (!part.desk() || hand!=InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()
                || player.isShiftKeyDown()) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p && !p.isSpectator()) ParlorDesk.open(p,pos,part);
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
    }
}
