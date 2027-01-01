package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import static dev.mispla.wayfarer.Clearance.Kind.*;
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
        put(-1,1,0,GALLEY.defaultBlockState().setValue(SmokerBlock.FACING,Direction.EAST));
        put(1,1,-2,BOOKSHELF);
        stair(1,1,-1,SPRUCE_STAIRS,Direction.EAST,false);
        stair(1,1,0,SPRUCE_STAIRS,Direction.EAST,false);
        put(1,1,1,BOOKSHELF);
        put(0,0,0,CORE);
    }

    // The preview and the actual assembly share this exact list of blocks.
    record Blueprint(Map<BlockPos,BlockState> blocks, BlockPos low, BlockPos high) {
        int spanX(){return high.getX()-low.getX()+1;}
        int spanZ(){return high.getZ()-low.getZ()+1;}
        int spanY(){return high.getY()-low.getY()+1;}
        String size(){return spanX()+" × "+spanZ()+" × "+spanY();}
    }

    static Blueprint build(int options) {
        if(options==Whitecap.ID)return Whitecap.build();
        if(options==Horizon.ID)return Horizon.build();
        if(options==Estuary.ID)return Estuary.build();
        var d=Design.from(options%3);
        var h=new Hull();
        if(d==Design.ROVER)h.cabin();
        else h.salon(d);
        if(options>=9) h.parts.keySet().removeIf(p -> Math.abs(p.getX())<d.width && Math.abs(p.getZ())<d.length
                && p.getY()>0 && p.getY()<4);
        if(options>=18) {
            // Keep the floor, overhead structure and load-bearing ribs as a building guide.
            h.parts.keySet().removeIf(p -> {
                int x=Math.abs(p.getX()),z=Math.abs(p.getZ());
                return p.getY()>0 && p.getY()<4 && x<=d.width && z<=d.length
                        && !(x==d.width && (z==d.length || z==4));
            });
            for(int side:new int[]{-1,1})for(int z:new int[]{-4,4})for(int y=1;y<=3;y++)
                h.put(side*d.width,y,z,CYAN_TERRACOTTA);
        }
        if(options<9){
            h.put(1-d.width,1,1-d.length,HELM);
            var meter=new BlockPos(1-d.width,2,d==Design.ROVER?-2:1);
            h.parts.putIfAbsent(meter,RECORDER.defaultBlockState().setValue(Recorder.FACING,Direction.EAST));
            // Leave eye height stable when stepping up to the wheel.
            h.parts.remove(new BlockPos(1-d.width,1,2-d.length));
        }
        int finish=options/3%3;
        if(finish!=0) h.parts.replaceAll((p,s)->{
            if(s.is(CYAN_TERRACOTTA)||s.is(WARPED_PLANKS)||s.is(CYAN_WOOL)||s.is(DARK_PRISMARINE))
                return (finish==1 ? RED_TERRACOTTA : BLUE_TERRACOTTA).defaultBlockState();
            if(s.is(LIGHT_BLUE_STAINED_GLASS))return (finish==1 ? GLASS : GRAY_STAINED_GLASS).defaultBlockState();
            if(s.is(WHITE_WOOL) && finish==2)return LIGHT_GRAY_WOOL.defaultBlockState();
            return s;
        });
        h.parts.putAll(frame(d.start,d));
        var bounds=ShipAssembler.findMinAndMax(h.parts.keySet());
        return new Blueprint(h.parts,bounds.getFirst(),bounds.getSecond());
    }

    private void salon(Design d) {
        int w=d.width,l=d.length;
        boolean sub=d==Design.BELUGA;
        for(int z=-l;z<=l;z++)for(int x=-w;x<=w;x++){
            int a=Math.abs(x),b=Math.abs(z);
            boolean rim=a==w||b==l;
            boolean rib=(a==w && (b==l || z==-4 || z==1 || z==5)) || (b==l && a==w-1);
            put(x,0,z,rim?POLISHED_DEEPSLATE:sub && a==0 && b<5 ? LIGHT_BLUE_STAINED_GLASS : SPRUCE_PLANKS);
            put(x,4,z, rim ? SMOOTH_QUARTZ : (a==w-1 && z%4==0 ? OCHRE_FROGLIGHT :
                    (a==0 && !sub ? STRIPPED_DARK_OAK_WOOD : STRIPPED_BIRCH_WOOD)));
            if(!rim)continue;
            for(int y=1;y<=3;y++) {
                Block plate=rib ? (y==2 && b==l && a==w?SEA_LANTERN:CYAN_TERRACOTTA) :
                    (y==1 && z!=-l ? (sub ? DARK_PRISMARINE : WARPED_PLANKS):LIGHT_BLUE_STAINED_GLASS);
                put(x,y,z,plate);
            }
        }
        put(0,0,0,CORE);
        for(int y=1;y<=2;y++) put(0,y,l,SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH)
                .setValue(DoorBlock.HALF,y==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER));
        for(int x=-1;x<=1;x++) {
            put(x,0,l+1,SPRUCE_PLANKS);
            stair(x,-1,l+2,POLISHED_DEEPSLATE_STAIRS,Direction.NORTH,false);
            if(x!=0)put(x,1,l+1,DARK_OAK_FENCE);
        }
        for(int side:new int[]{-1,1}) {
            int x=side*(w-1);
            Direction in=side<0?Direction.EAST:Direction.WEST;
            put(x,1,4,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,in));
            put(x,1,5,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,in));
            put(x,1,-l+1,STRIPPED_DARK_OAK_WOOD);
            stair(x,1,-l+2,DARK_OAK_STAIRS,Direction.SOUTH,false);
            stair(x,1,-3,SPRUCE_STAIRS,in.getOpposite(),false);
            stair(x,1,-2,SPRUCE_STAIRS,in.getOpposite(),false);
            put(x,1,-4,BOOKSHELF);
            put(x,1,-1,BOOKSHELF);
            put(x,2,-1,LANTERN);
            if(sub) {
                put(x,1,6,side<0 ? CARTOGRAPHY_TABLE : LOOM);
                put(x,1,-5,side<0 ? SMITHING_TABLE : CARTOGRAPHY_TABLE);
            }
        }
        put(1-w,1,1,CRAFTING_TABLE);
        put(1-w,1,2,FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,Direction.EAST));
        put(1-w,1,3,GALLEY.defaultBlockState().setValue(SmokerBlock.FACING,Direction.EAST));
        put(w-1,1,1,BOOKSHELF);
        put(w-1,1,2,STRIPPED_SPRUCE_WOOD);
        put(w-1,2,2,FLOWER_POT);
        put(w-1,1,3,BOOKSHELF);
        if(sub) bathyscaphe(); else airship();
    }

    private void bathyscaphe() {
        // Outer pressure bands and swept brow frame an unobstructed observation window.
        for(int s:new int[]{-1,1}) {
            for(int z=-8;z<=8;z++) {
                var inward=s<0 ? Direction.EAST : Direction.WEST;
                stair(s*4,3,z,SMOOTH_QUARTZ_STAIRS,inward,false);
                stair(s*4,0,z,POLISHED_DEEPSLATE_STAIRS,inward,true);
                if(z==-8 || z==-4 || z==1 || z==5 || z==8) {
                    put(s*4,1,z,CYAN_TERRACOTTA);
                    put(s*4,2,z,z==-8?SEA_LANTERN:SMOOTH_QUARTZ);
                }
                if(Math.abs(z)<=6)put(s*2,-1,z,TRIM);
                if(z==0 || Math.abs(z)==4)put(s*4,0,z,TRIM);
            }
            for(int z=-5;z<=6;z++) {
                put(s*5,1,z,Math.abs(z)==5?CYAN_TERRACOTTA:SMOOTH_QUARTZ);
                put(s*5,0,z,TRIM);
            }
            put(s*5,1,-6,SEA_LANTERN);
            put(s*5,1,7,TURBINE);
            for(int z=-1;z<=3;z++) {
                put(s,5,z,SMOOTH_QUARTZ);
                if(z>=0 && z<=2)put(s,6,z,CYAN_TERRACOTTA);
            }
        }
        for(int x=-3;x<=3;x++){
            stair(x,0,-9,POLISHED_DEEPSLATE_STAIRS,Direction.SOUTH,true);
            stair(x,4,-9,SMOOTH_QUARTZ_STAIRS,Direction.SOUTH,false);
            if(Math.abs(x)<=1)put(x,0,-10,CYAN_TERRACOTTA);
        }
        for(int z=-1;z<=3;z++) {
            put(0,5,z,CYAN_TERRACOTTA);
            if(z>=0 && z<=2)put(0,6,z,z==0?SEA_LANTERN:SMOOTH_QUARTZ);
        }
        put(0,7,2,POLISHED_BLACKSTONE_WALL);
        put(0,8,2,REDSTONE_LAMP);
    }

    private void airship() {
        for(int s:new int[]{-1,1}) {
            for(int y=1;y<=2;y++) put(2*s,y,0,SPRUCE_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING,s<0?Direction.EAST:Direction.WEST)
                .setValue(DoorBlock.HALF,y==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER));
            for(int z=-7;z<=7;z++) {
                put(s*3,0,z,SPRUCE_PLANKS);
                put(s*4,0,z,DARK_OAK_PLANKS);
                put(s*4,1,z,DARK_OAK_FENCE);
                if(z==-6 || z==-2 || z==2 || z==6) {
                    for(int y=2;y<=9;y++)put(s*4,y,z,y==2||y==7?STRIPPED_SPRUCE_WOOD:CHAIN);
                    put(s*3,4,z,DARK_OAK_PLANKS);
                    put(s*3,3,z,LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
                }
            }
            for(int x=2;x<=4;x++) {
                put(s*x,0,8,SPRUCE_PLANKS);
                put(s*x,1,8,DARK_OAK_FENCE);
            }
            parts.remove(new BlockPos(s,1,8));
            for(int z=-4;z<=4;z++) {
                put(s*5,0,z,z==-4?SEA_LANTERN:CYAN_TERRACOTTA);
                put(s*5,-1,z,TRIM);
            }
            put(s*5,0,5,TURBINE);
            for(int z=-6;z<=6;z++)put(s,-1,z,TRIM);
        }
        // Hollow envelope with narrowing ends, longitudinal seams and transverse bands.
        for(int z=-11;z<=11;z++)for(int y=6;y<=16;y++)for(int x=-5;x<=5;x++) {
            if(!bag(x,y,z))continue;
            if(bag(x+1,y,z)&&bag(x-1,y,z)&&bag(x,y+1,z)&&bag(x,y-1,z)&&bag(x,y,z+1)&&bag(x,y,z-1))continue;
            int a=Math.abs(z);
            Block fabric=a==7||a==2 ? STRIPPED_DARK_OAK_WOOD :
                y==11||y==7||a>=10 ? CYAN_WOOL : y<10 ? LIGHT_GRAY_WOOL : WHITE_WOOL;
            put(x,y,z,fabric);
        }
        for(int z=8;z<=11;z++) {
            for(int x=-5;x<=5;x++) if(Math.abs(x)>=3)put(x,11,z,CYAN_WOOL);
            for(int y=12;y<=15;y++)put(0,y,z,y==15?SMOOTH_QUARTZ:CYAN_WOOL);
        }
        for(int z=-7;z<=7;z++)put(0,5,z,STRIPPED_DARK_OAK_WOOD);
        put(0,11,-12,SEA_LANTERN);
    }

    private static boolean bag(int x,int y,int z) {
        int v=y-11;
        return x*x+v*v+z*z*.21<27.5;
    }

    // Only the reserved parts change. Player blocks never enter this map.
    static Map<BlockPos,BlockState> frame(Mode mode,Design d) {
        if(d==Design.AURORA || d==Design.CUSTOM)return Map.of();
        if(d==Design.BELUGA){
            var foils=new Hull();
            for(int side:new int[]{-1,1}) {
                
                for(int i=0;i<3;i++)for(int j=0;j<3-i;j++) {
                    if(mode==Mode.SEA)foils.put(side*5,2+i,1+j, i==2?JET:TRIM);
                    else foils.put(side*(6+i),1,1+j,i==2?JET:PANEL);
                }
            }
            return foils.parts;
        }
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

    // A preview never reserves space. Deployment checks the same volume again
    // on the server, including permissions and entities that just moved into it.
    record Site(BlockPos origin, AABB area, BlockPos problem, String reason) {
        boolean clear() { return reason == null; }
    }

    static Site survey(net.minecraft.world.level.Level w, BlockPos click, Player player, Design plan, Blueprint kit) {
        var origin = click.north(kit.high.getZ()+1).above(2);
        var low = origin.offset(kit.low);
        var high = origin.offset(kit.high);
        AABB area = new AABB(low,high.offset(1,1,1));
        if (VSGameUtilsKt.isBlockInShipyard(w,origin) || VSGameUtilsKt.getShipsIntersecting(w,area).iterator().hasNext()
            || !w.getEntities((net.minecraft.world.entity.Entity)null,area,e -> !e.isSpectator()).isEmpty())
            return new Site(origin, area, null, "展开区域有实体或其他载具");
        for (var pos : BlockPos.betweenClosed(low,high)) {
            if (w.isOutsideBuildHeight(pos) || !w.getWorldBorder().isWithinBounds(pos) || !w.hasChunkAt(pos)
                    || !w.mayInteract(player,pos) || !w.isEmptyBlock(pos))
                return new Site(origin, area, pos.immutable(), "净空受阻  ·  " + pos.toShortString());
        }
        if (plan == Design.BELUGA) {
            for (int depth = 2; depth <= 10; depth++) {
                var p = origin.below(depth);
                if (w.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return new Site(origin, area, null, null);
                if (!w.getBlockState(p).getCollisionShape(w,p).isEmpty()) break;
            }
            return new Site(origin, area, origin.below(2), "请从码头北缘朝深水展开 · 艇底下方需要有水");
        }
        return new Site(origin, area, null, null);
    }

    // VS 2.4.11 replaces source cells in iteration order after copying. Replacing
    // the upper door first breaks the lower half and drops a second door.
    static void select(LinkedHashSet<BlockPos> selection,BlockPos pos,BlockState state) {
        selection.add(pos);
        if(state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER) {
            var upper=pos.above();
            if(selection.remove(upper))selection.add(upper);
        }
    }

    static String launch(ServerLevel w, BlockPos click, Player player,int options) {
        Design plan=Design.setting(options);
        var kit=build(options);
        var site=survey(w, click, player, plan, kit);
        if (!site.clear()) return site.reason();
        var origin=site.origin();
        var selection = new LinkedHashSet<BlockPos>();
        try {
            kit.blocks.forEach((p,state)-> {
                var dest = origin.offset(p);
                if(!w.setBlock(dest,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) throw new IllegalStateException("Deployment blocked");
                select(selection,dest,state);
            });
            var drive=(Drive)w.getBlockEntity(origin);
            drive.claim(player);
            if(options==Whitecap.ID)Whitecap.fit(drive,kit.blocks);
            else if(options==Horizon.ID)Horizon.fit(drive,kit.blocks);
            else if(options==Estuary.ID)Estuary.fit(drive,kit.blocks);
            else drive.equip(plan);
            ServerShip ship = ShipAssembler.assembleToShip(w, selection, 1.0);
            ship.setStatic(true);
            return null;
        } catch(RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("wayfarer").error("Launch failed",e);
            for(var p:selection) if(w.getBlockState(p)==kit.blocks.get(p.subtract(origin)))
                w.setBlock(p,AIR.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            return "装配未完成，请检查游戏日志";
        }
    }

    private static Clearance occupied(ServerLevel w,AABB area,Mode to,BlockPos part,BlockPos cell){
        var occupants=w.getEntities((net.minecraft.world.entity.Entity)null,area,e->!e.isSpectator());
        if(occupants.isEmpty())return null;
        return new Clearance(to,PASSENGER,part,cell,occupants.get(0).getType().getDescription());
    }

    // Use the very cell that vetoed movement. Never rescan or mutate to produce a hint.
    static Clearance change(ServerLevel w, ServerShip ship, BlockPos origin, Mode from, Mode to,Design plan,boolean apply) {
        var old = frame(from,plan);
        var next = frame(to,plan);
        var changes=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:old.entrySet()){
            var cell=e.getKey();var pos=origin.offset(cell);
            var block=e.getValue();var target=next.get(cell);
            boolean moves=target!=block;
            var hidden=block.setValue(FramePlate.MOVING,true);
            if(!w.hasChunkAt(pos))
                return new Clearance(to,UNLOADED,cell,Clearance.world(ship.getShipToWorld(),pos),Component.literal("机架未加载"));
            if(w.getBlockState(pos)!=(moves&&apply?hidden:block))
                return new Clearance(to,FRAME,cell,Clearance.world(ship.getShipToWorld(),pos),block.getBlock().getName());
            if(target==null){
                // The collision stays at source until lock. Do not withdraw a floor from a passenger.
                var center=ship.getShipToWorld().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5));
                var support=new AABB(center.x-.71,center.y-.49,center.z-.71,center.x+.71,center.y+.64,center.z+.71);
                var passenger=occupied(w,support,to,cell,BlockPos.containing(center.x,center.y,center.z));
                if(passenger!=null)return passenger;
            }
            if(moves)changes.put(pos,apply?(target==null?AIR.defaultBlockState():target):hidden);
        }
        for(var p:next.keySet()) {
            if(old.containsKey(p)) continue;
            var local=origin.offset(p);
            var center=ship.getShipToWorld().transformPosition(new Vector3d(local.getX()+.5,local.getY()+.5,local.getZ()+.5));
            var area=new AABB(center.x-.71,center.y-.5,center.z-.71,center.x+.71,center.y+.5,center.z+.71);
            var cell=BlockPos.containing(center.x,center.y,center.z);
            if(!w.hasChunkAt(local))return new Clearance(to,UNLOADED,p,cell,Component.literal("机架未加载"));
            if(!w.isEmptyBlock(local))return new Clearance(to,FITTING,p,cell,w.getBlockState(local).getBlock().getName());
            var hit=obstacle(w,ship,area,to,p,cell);
            if(hit!=null)return hit;
        }
        if(apply)next.forEach((cell,state)->{if(!old.containsKey(cell))changes.put(origin.offset(cell),state);});
        if(!Slide.replace(w,changes))
            return new Clearance(to,WRITE,BlockPos.ZERO,Clearance.world(ship.getShipToWorld(),origin),Component.literal("机架更新失败"));
        if(!apply)changes.forEach((pos,s)->w.scheduleTick(pos,s.getBlock(),100));
        return null;
    }

    static Clearance obstacle(ServerLevel w,ServerShip ship,AABB area,Mode to,BlockPos p,BlockPos cell){
        for(var other:VSGameUtilsKt.getShipsIntersecting(w,area)) if(ship==null||other.getId()!=ship.getId())
            return new Clearance(to,NEIGHBOUR,p,cell,Component.literal("其他基地"));
        var passenger=occupied(w,area,to,p,cell);
        if(passenger!=null)return passenger;
        // The iterator reuses one mutable cursor. Check each position immediately.
        var scan=area.deflate(.015);
        for(var b:BlockPos.betweenClosed(BlockPos.containing(scan.minX,scan.minY,scan.minZ),
                BlockPos.containing(scan.maxX,scan.maxY,scan.maxZ))) {
            if(!w.getWorldBorder().isWithinBounds(b)||w.isOutsideBuildHeight(b))
                return new Clearance(to,BOUNDARY,p,b,Component.literal("世界边界"));
            if(!w.hasChunkAt(b))return new Clearance(to,UNLOADED,p,b,Component.literal("区块未加载"));
            var state=w.getBlockState(b);
            // VS treats some non-solid decorations as full voxels, including lanterns.
            if(!state.isAir() && !state.is(WATER) && !state.is(KELP) && !state.is(KELP_PLANT)
                && !state.is(SEAGRASS) && !state.is(TALL_SEAGRASS))
                return new Clearance(to,TERRAIN,p,b,state.getBlock().getName());
        }
        return null;
    }
}
