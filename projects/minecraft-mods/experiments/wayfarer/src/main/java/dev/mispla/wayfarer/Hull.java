package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;
import static dev.mispla.wayfarer.Wayfarer.*;
import static net.minecraft.world.level.block.Blocks.*;

final class Hull {
    enum Mode {
        LAND("陆巡", 5), SEA("浮航", 6), AIR("飞行", 9), DIVE("潜航", 4);
        final String title;
        final int speed;
        Mode(String title, int speed) { this.title = title; this.speed = speed; }
    }

    private final Map<BlockPos,BlockState> parts = new LinkedHashMap<>();
    private void put(int x, int y, int z, Block b) { put(x,y,z,b.defaultBlockState()); }
    private void put(int x, int y, int z, BlockState s) { parts.put(new BlockPos(x,y,z),s); }
    private void stair(int x, int y, int z, Block b, Direction d, boolean top) {
        put(x,y,z,b.defaultBlockState().setValue(StairBlock.FACING,d).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM));
    }

    private void cabin() {
        for (int z=-6;z<=6;z++) {
            for (int x=-2;x<=2;x++) {
                boolean rim = Math.abs(x)==2 || Math.abs(z)==6;
                put(x,0,z,rim ? POLISHED_DEEPSLATE : SPRUCE_PLANKS);
                put(x,4,z,rim ? SMOOTH_QUARTZ : (x==0 && Math.abs(z)<4 ? LIGHT_BLUE_STAINED_GLASS : STRIPPED_BIRCH_WOOD));
                if (!rim) continue;
                boolean pillar = Math.abs(x)==2 && (Math.abs(z)==6 || z==2 || z==-3);
                put(x,1,z,pillar ? CYAN_TERRACOTTA : z==-6 ? BLACK_STAINED_GLASS : WARPED_PLANKS);
                put(x,2,z,pillar ? CYAN_TERRACOTTA : LIGHT_BLUE_STAINED_GLASS);
                put(x,3,z,pillar ? CYAN_TERRACOTTA : Math.abs(z)>3 ? LIGHT_BLUE_STAINED_GLASS : WHITE_CONCRETE);
            }
        }
        for (int side : new int[]{-1,1}) {
            for (int z=-5;z<=5;z++) {
                var inward = side<0 ? Direction.EAST : Direction.WEST;
                stair(3*side,4,z,SMOOTH_QUARTZ_STAIRS,inward,false);
            }
            for (int z : new int[]{-4,0,4}) put(side,4,z,OCHRE_FROGLIGHT);
            put(2*side,1,-6,SEA_LANTERN);
            put(2*side,1,6,SHROOMLIGHT);
            put(side,1,-5,STRIPPED_DARK_OAK_WOOD);
            stair(side,1,-4,DARK_OAK_STAIRS,Direction.SOUTH,false);
            put(side,1,3,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,side<0 ? Direction.EAST : Direction.WEST));
            put(side,0,7,POLISHED_DEEPSLATE);
            stair(side,-1,8,POLISHED_DEEPSLATE_STAIRS,Direction.NORTH,false);
            put(side,1,7,SPRUCE_FENCE);
        }
        for(int x=-2;x<=2;x++) {
            stair(x,0,-7,POLISHED_DEEPSLATE_STAIRS,Direction.SOUTH,true);
            stair(x,4,-7,SMOOTH_QUARTZ_STAIRS,Direction.SOUTH,false);
        }
        put(0,0,7,SPRUCE_PLANKS);
        stair(0,-1,8,POLISHED_DEEPSLATE_STAIRS,Direction.NORTH,false);
        for(int y=1;y<=2;y++) put(0,y,6,SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH)
            .setValue(DoorBlock.HALF,y==1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
        put(-1,1,-2,CRAFTING_TABLE);
        put(-1,1,-1,FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,Direction.EAST));
        put(-1,1,0,SMOKER.defaultBlockState().setValue(SmokerBlock.FACING,Direction.EAST));
        put(1,1,-2,BOOKSHELF);
        stair(1,1,-1,SPRUCE_STAIRS,Direction.EAST,false);
        stair(1,1,0,SPRUCE_STAIRS,Direction.EAST,false);
        put(1,1,1,BOOKSHELF);
        put(0,0,0,CORE);
    }

    // Only the reserved parts change. Player blocks never enter this map.
    static Map<BlockPos,BlockState> frame(Mode mode) {
        Hull h = new Hull();
        for(int s : new int[]{-1,1}) {
            for(int z=-5;z<=5;z++) {
                h.put(s,-1,z,TRIM);
                switch(mode) {
                    case LAND -> {
                        if(Math.abs(z)>=3) h.put(2*s,-1,z,TREAD);
                        if(Math.abs(z)>=3) h.put(3*s,0,z,Math.abs(z)==5 ? JET : PANEL);
                        if(Math.abs(z)==4) h.put(3*s,-1,z,TREAD);
                    }
                    case SEA -> {
                        h.put(2*s,-1,z,TRIM);
                        h.put(3*s,0,z,Math.abs(z)==5 ? JET : PANEL);
                        if(Math.abs(z)<5) h.put(3*s,-1,z,TRIM);
                    }
                    case AIR -> {
                        if(Math.abs(z)<=2) h.put(3*s,1,z,TRIM);
                        if(z>=-2 && z<=3) h.put(5*s,0,z,Math.abs(z)==3 || z==-2 ? JET : TRIM);
                    }
                    case DIVE -> {
                        h.put(2*s,-1,z,TRIM);
                        if(Math.abs(z)<5) h.put(3*s,1,z,Math.abs(z)==4 ? JET : TRIM);
                        if(Math.abs(z)==4) h.put(3*s,0,z,PANEL);
                    }
                }
            }
            if(mode==Mode.AIR) for(int a=4;a<=7;a++) {
                int start = a-6;
                for(int i=0;i<4;i++) h.put(s*a,1,start+i,i==0 ? TRIM : PANEL);
                if(a==7) h.put(s*a,2,start+2,JET);
            }
            if(mode==Mode.DIVE) {
                h.put(s,5,3,TRIM); h.put(s,5,4,PANEL);
            }
        }
        if(mode==Mode.DIVE) {
            h.put(0,5,3,TRIM); h.put(0,5,4,TRIM);
            h.put(0,6,3,JET);
        }
        return h.parts;
    }

    static String launch(ServerLevel w, BlockPos origin, Player player) {
        AABB area = new AABB(origin.offset(-3,-1,-7),origin.offset(4,5,9));
        if(VSGameUtilsKt.isBlockInShipyard(w, origin) || VSGameUtilsKt.getShipsIntersecting(w,area).iterator().hasNext()
            || !w.getEntities((net.minecraft.world.entity.Entity)null,area,e -> !e.isSpectator()).isEmpty()) return "展开区域有实体或其他载具";
        for(var pos: BlockPos.betweenClosed(origin.offset(-3,-1,-7),origin.offset(3,4,8))) {
            if(w.isOutsideBuildHeight(pos) || !w.getWorldBorder().isWithinBounds(pos) || !w.hasChunkAt(pos)
                || !w.mayInteract(player,pos) || !w.isEmptyBlock(pos)) return "需要向北 16 格、宽 7 格、高 6 格的净空 · 受阻 " + pos.toShortString();
        }
        Hull h = new Hull();
        h.cabin();
        h.parts.putAll(frame(Mode.LAND));
        Set<BlockPos> selection = new HashSet<>();
        try {
            h.parts.forEach((p,state)-> {
                var dest = origin.offset(p);
                if(!w.setBlock(dest,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) throw new IllegalStateException("Deployment blocked");
                selection.add(dest);
            });
            ((Drive)w.getBlockEntity(origin)).claim(player);
            ServerShip ship = ShipAssembler.assembleToShip(w, selection, 1.0);
            ship.setStatic(true);
            return null;
        } catch(RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("wayfarer").error("Launch failed",e);
            for(var p:selection) if(w.getBlockState(p)==h.parts.get(p.subtract(origin)))
                w.setBlock(p,AIR.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            return "装配未完成，请检查游戏日志";
        }
    }

    static boolean sealed(ServerLevel w, BlockPos origin) {
        for(int x=-2;x<=2;x++) for(int y=0;y<=4;y++) for(int z=-6;z<=6;z++) {
            var p = origin.offset(x,y,z);
            var state = w.getBlockState(p);
            if(!state.getFluidState().isEmpty()) return false;
            if(Math.abs(x)!=2 && Math.abs(z)!=6 && y!=0 && y!=4) continue;
            if(state.getBlock() instanceof DoorBlock && Math.abs(z)==6 && !state.getValue(DoorBlock.OPEN)) continue;
            if(!state.isCollisionShapeFullBlock(w,p)) return false;
        }
        return true;
    }

    static boolean change(ServerLevel w, ServerShip ship, BlockPos origin, Mode from, Mode to) {
        var old = frame(from);
        var next = frame(to);
        for(var e:old.entrySet()) if(w.getBlockState(origin.offset(e.getKey()))!=e.getValue()) return false;
        for(var p:next.keySet()) {
            if(old.containsKey(p)) continue;
            var local=origin.offset(p);
            var center=ship.getShipToWorld().transformPosition(new Vector3d(local.getX()+.5,local.getY()+.5,local.getZ()+.5));
            var area=new AABB(center.x-.71,center.y-.5,center.z-.71,center.x+.71,center.y+.5,center.z+.71);
            for(var other:VSGameUtilsKt.getShipsIntersecting(w,area)) if(other.getId()!=ship.getId()) return false;
            if(!w.isEmptyBlock(local) || !w.getEntities((net.minecraft.world.entity.Entity)null,area,e->!e.isSpectator()).isEmpty()) return false;
            // The iterator reuses one mutable cursor. Check each position immediately.
            var scan=area.deflate(.015);
            for(var b:BlockPos.betweenClosed(BlockPos.containing(scan.minX,scan.minY,scan.minZ),
                    BlockPos.containing(scan.maxX,scan.maxY,scan.maxZ))) {
                if(!w.hasChunkAt(b) || !w.getWorldBorder().isWithinBounds(b) || w.isOutsideBuildHeight(b)) return false;
                var state=w.getBlockState(b);
                // VS treats some non-solid decorations as full voxels, including lanterns.
                if(!state.isAir() && !state.is(WATER) && !state.is(KELP) && !state.is(KELP_PLANT)
                    && !state.is(SEAGRASS) && !state.is(TALL_SEAGRASS)) return false;
            }
        }
        for(var p:old.keySet()) if(!next.containsKey(p)) w.setBlock(origin.offset(p),AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        next.forEach((p,s)->w.setBlock(origin.offset(p),s,Block.UPDATE_CLIENTS));
        return true;
    }
}
