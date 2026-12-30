package dev.mispla.wayfarer;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.primitives.AABBd;
import org.valkyrienskies.core.api.ships.ServerShip;
import static dev.mispla.wayfarer.Hull.Mode;

/** The sockets are real building materials. Only the moving parts outside their
 * faces are virtual. Their working space is shared by the drawing board and ship. */
record RigPlan(List<Mount> mounts) {
    static final int FIRST=104, CROWN_END=111, LAST=127;
    static final RigPlan AUTO=new RigPlan(List.of());
    // The high bit on a crown is already a legacy telescopic flag. The
    // unused 128..133 range stores the three additional two-sided settings.
    static final int FIRST_LINK=128, LAST_LINK=133;
    enum Link {
        BOTH("海潜联动"), SURFACE("只放水翼"), DEPTH("只放潜舵"), PARK("保持收拢");
        final String title;
        Link(String title){this.title=title;}
        boolean sea(){return this==BOTH||this==SURFACE;}
        boolean dive(){return this==BOTH||this==DEPTH;}
        static Link of(int code){return code<FIRST_LINK?BOTH:values()[1+(code-FIRST_LINK)/2];}
        int code(int base){return this==BOTH?base:FIRST_LINK+(ordinal()-1)*2+base-Kind.FOIL.first;}
    }
    enum Kind {
        ARM("轮桨摇臂",104), BELT("贴舷履带",106), FAN("折冠旋翼",108),
        DUCT("百叶涵道",120), FOIL("浮梭水翼",124), WALK("鹭足行架",126);
        final String title;
        final int first;
        Kind(String title,int first){this.title=title;this.first=first;}
        // 112..119 are the two dimmed crown palettes, never an installed rig ID.
        static Kind of(int id){return id<106?ARM:id<108?BELT:id<120?FAN:id<124?DUCT:id<126||id>=FIRST_LINK?FOIL:WALK;}
        boolean elevated(){return this==FAN||this==DUCT;}
        int code(Direction face){return first+(elevated()?face.get2DDataValue():face==Direction.WEST?1:0);}
        Direction face(int id){
            if(id>=FIRST_LINK)return (id&1)==0?Direction.EAST:Direction.WEST;
            return elevated()?Direction.from2DDataValue(id-first):id==first?Direction.EAST:Direction.WEST;
        }
    }
    private static final int TELESCOPIC=1<<21;
    record Mount(BlockPos root, Kind kind, Direction face,boolean telescopic,Link link) {
        Mount(BlockPos root,Kind kind,Direction face,boolean telescopic){this(root,kind,face,telescopic,Link.BOTH);}
        Mount(BlockPos root,Kind kind,Direction face){this(root,kind,face,false);}
        static Mount fit(Map<BlockPos,BlockState> model,BlockPos root,Kind kind,Direction face){
            var heel=model.get(root.relative(face.getOpposite()));
            boolean reinforced=kind==Kind.FAN&&heel!=null&&heel.is(net.minecraft.world.level.block.Blocks.CUT_COPPER);
            var link=kind==Kind.FOIL?RigSocket.link(model.get(root)):Link.BOTH;
            return new Mount(root.immutable(),kind,face,reinforced,link);
        }
        int code(){return link.code(kind.code(face));}
        int side(){return face.getAxisDirection().getStep();}
        boolean matches(BlockState s){
            return s.getBlock() instanceof RigSocket socket && socket.kind==kind && s.getValue(Interior.FRONT)==face&&RigSocket.link(s)==link;
        }
        // Inclusive cells, measured from the outward face. Reserve the full
        // passage of the gimbal, even if neither locked pose fills the gap.
        Zone space(Mode from,Mode to){
            boolean lifting=from==Mode.AIR || to==Mode.AIR;
            boolean changing=from!=to;
            boolean land=from==Mode.LAND||to==Mode.LAND;
            boolean foil=link.sea()&&(from==Mode.SEA||to==Mode.SEA);
            boolean fin=link.dive()&&(from==Mode.DIVE||to==Mode.DIVE);
            int reach,half,up;
            switch(kind){
                case FAN -> {reach=lifting?(telescopic?8:4):1;half=lifting?(telescopic?4:2):0;up=lifting?3:2;}
                case BELT -> {reach=2;half=1;up=0;}
                case DUCT -> {reach=lifting?3:1;half=1;up=1;}
                case FOIL -> {reach=fin?4:foil?3:1;half=2;up=0;}
                case WALK -> {reach=land?3:2;half=1;up=1;}
                default -> {reach=lifting?5:changing?4:land?3:4;half=1;up=lifting||changing?2:1;}
            }
            var a=root.relative(face).relative(face.getClockWise(),half);
            var b=root.relative(face,reach).relative(face.getCounterClockWise(),half).above(up);
            return new Zone(new BlockPos(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ())),
                new BlockPos(Math.max(a.getX(),b.getX()),b.getY(),Math.max(a.getZ(),b.getZ())),
                switch(kind){
                    case FAN, DUCT -> 0;
                    case BELT -> land?1:.18;
                    case WALK -> land?1:0;
                    case FOIL -> foil?1:0;
                    case ARM -> land?1:.86;
                });
        }
    }
    record Zone(BlockPos low,BlockPos high,double below){
        boolean contains(BlockPos pos){
            return pos.getX()>=low.getX()&&pos.getX()<=high.getX()&&pos.getY()>=low.getY()&&pos.getY()<=high.getY()
                &&pos.getZ()>=low.getZ()&&pos.getZ()<=high.getZ();
        }
        Iterable<BlockPos> cells(){return BlockPos.betweenClosed(low,high);}
    }
    record Fault(Mount mount,BlockPos cell,String reason){
        String message(){return mount.kind.title+" "+mount.root.toShortString()+" · "+reason+" "+cell.toShortString();}
    }
    boolean foils(Mode mode){
        for(var m:mounts)if(m.kind==Kind.FOIL&&(mode==Mode.SEA&&m.link.sea()||mode==Mode.DIVE&&m.link.dive()))return true;
        return false;
    }
    boolean has(Kind kind){
        for(var m:mounts)if(m.kind==kind)return true;
        return false;
    }
    boolean manual(){return !mounts.isEmpty();}
    static RigPlan survey(Map<BlockPos,BlockState> model){
        var list=new ArrayList<Mount>();
        model.forEach((pos,s)->{
            if(s.getBlock() instanceof RigSocket socket)
                list.add(Mount.fit(model,pos,socket.kind,s.getValue(Interior.FRONT)));
        });
        list.sort(Comparator.comparing(Mount::root));
        return list.isEmpty()?AUTO:new RigPlan(List.copyOf(list));
    }
    Fault inspect(Predicate<BlockPos> occupied,Mode from,Mode to){
        var taken=new HashMap<BlockPos,Mount>();
        for(var m:mounts){
            if(!m.kind.elevated()&&m.face.getAxis()!=Direction.Axis.X)return new Fault(m,m.root,"请转向左右舷");
            if(!m.kind.elevated()&&m.root.getY()!=0)return new Fault(m,m.root,"请移至龙骨层");
            for(var c:m.space(from,to).cells()){
                if(occupied.test(c))return new Fault(m,c.immutable(),"移开挡块");
                var previous=taken.put(c.immutable(),m);
                if(previous!=null)return new Fault(m,previous.root,"避开"+previous.kind.title);
            }
        }
        return null;
    }
    String obstruction(BlockPos pos,Mode form){
        for(var m:mounts)if(m.space(form,form).contains(pos))
            return new Fault(m,pos,"占用通道").message();
        return null;
    }

    // The list is a survey of installed hardware, never a second material store.
    void write(CompoundTag tag){
        tag.remove("RigSockets");
        if(!manual()){tag.remove("RigLayout");return;}
        var data=java.nio.ByteBuffer.allocate(mounts.size()*9);
        for(var m:mounts)data.putLong(m.root.asLong()).put((byte)(m.code()|(m.telescopic?128:0)));
        tag.putByteArray("RigLayout",data.array());
    }
    static RigPlan read(CompoundTag tag){
        var saved=java.nio.ByteBuffer.wrap(tag.getByteArray("RigLayout"));
        int[] old=tag.getIntArray("RigSockets");
        if(saved.remaining()%9!=0)return AUTO;
        boolean legacy=!saved.hasRemaining();
        int n=legacy?old.length:saved.remaining()/9;
        if(n==0)return AUTO;
        var list=new ArrayList<Mount>();
        var seen=new HashSet<BlockPos>();
        for(int i=0;i<n;i++){
            BlockPos pos;
            int id;
            boolean longArm;
            if(legacy){
                int v=old[i];
                longArm=(v&TELESCOPIC)!=0;
                id=(v&~TELESCOPIC)>>>14;
                int x=(v>>9)&31,z=(v>>4)&31;
                if(x==31||z==31)return AUTO;
                pos=new BlockPos(x-15,v&15,z-15);
            }else{
                pos=BlockPos.of(saved.getLong());
                int code=saved.get()&255;
                boolean linked=code>=FIRST_LINK&&code<=LAST_LINK;
                longArm=!linked&&(code&128)!=0;
                id=linked?code:code&127;
            }
            var kind=Kind.of(id);
            if(id<FIRST||id>LAST_LINK||id>CROWN_END&&(legacy||id<Kind.DUCT.first)
                ||!Loft.fits(pos)||pos.equals(BlockPos.ZERO)||!seen.add(pos)
                ||!kind.elevated()&&pos.getY()!=0||kind!=Kind.FAN&&longArm)return AUTO;
            list.add(new Mount(pos,kind,kind.face(id),longArm,Link.of(id)));
        }
        return new RigPlan(List.copyOf(list));
    }
    // During construction the new anchors may not even exist yet. Check only
    // newly added workspaces, so removing a jammed fitting stays possible.
    void requireSpace(ServerLevel w,ServerShip ship,BlockPos base,Mode mode,RigPlan previous){
        if(!manual()||equals(previous))return;
        for(var m:mounts)if(!previous.mounts.contains(m)){
            var hit=outside(w,ship,base,m.space(mode,mode),mode);
            if(hit!=null)throw new IllegalArgumentException(m.kind.title+" "+m.root.toShortString()+
                " · "+hit.object().getString()+" "+hit.contact().toShortString()+" · "+hit.instruction());
        }
    }
    Clearance check(ServerLevel w,ServerShip ship,BlockPos base,Mode from,Mode to){
        return check(w,ship,base,from,to,0);
    }
    Clearance check(ServerLevel w,ServerShip ship,BlockPos base,Mode from,Mode to,double dy){
        if(!manual())return null;
        var tr=ship.getShipToWorld();
        List<Mount> working=null;
        for(var m:mounts){
            var anchor=base.offset(m.root);
            if(!w.hasChunkAt(anchor))
                return new Clearance(to,Clearance.Kind.UNLOADED,m.root,Clearance.world(tr,anchor),Component.literal("机座附近未加载"));
            if(!m.matches(w.getBlockState(anchor))){
                // Under water the refit desk is unavailable. A missing socket
                // has no moving parts; allow surfacing on the remaining gear.
                if(from==Mode.DIVE&&to==Mode.SEA){
                    if(working==null)working=new ArrayList<>(mounts);
                    working.remove(m);
                    continue;
                }
                return new Clearance(to,Clearance.Kind.FRAME,m.root,Clearance.world(tr,anchor),Component.literal("机座有变，请整备"));
            }
        }
        var moving=working==null?this:new RigPlan(working);
        var fault=moving.inspect(c->w.hasChunkAt(base.offset(c))&&!w.isEmptyBlock(base.offset(c)),from,to);
        if(fault!=null){
            var pos=base.offset(fault.cell);
            return new Clearance(to,Clearance.Kind.FITTING,fault.cell,Clearance.world(tr,pos),Component.literal(fault.message()));
        }
        return moving.sweep(w,ship,base,from,to,dy);
    }
    Clearance sweep(ServerLevel w,ServerShip ship,BlockPos base,Mode from,Mode to,double dy){
        for(var m:mounts){
            var hit=outside(w,ship,base,m.space(from,to),to,dy);
            if(hit!=null)return hit;
        }
        return null;
    }
    private static Clearance outside(ServerLevel w,ServerShip ship,BlockPos base,Zone zone,Mode to){
        return outside(w,ship,base,zone,to,0);
    }
    private static Clearance outside(ServerLevel w,ServerShip ship,BlockPos base,Zone zone,Mode to,double dy){
        var tr=ship==null?null:ship.getShipToWorld();
        var low=base.offset(zone.low);
        var high=base.offset(zone.high);
        // Empty approaches are common. Ask VS about neighbours and passengers
        // once for the whole rack. Resolve an exact cell only for a possible hit.
        // The suspension compresses on the one-block launch gap. Include
        // the wheel, but never claim the surface it is standing on.
        double down=zone.below;
        if(w.hasChunksAt(low,high)){
            var bounds=new AABBd(low.getX()+.02,low.getY()-down,low.getZ()+.02,
                high.getX()+.98,high.getY()+.98,high.getZ()+.98);
            if(tr!=null)bounds.transform(tr);
            var sweep=new AABB(bounds.minX,bounds.minY,bounds.minZ,bounds.maxX,bounds.maxY,bounds.maxZ).expandTowards(0,dy,0);
            if(Hull.obstacle(w,ship,sweep,to,zone.low,low)==null)return null;
        }
        for(var cell:zone.cells()){
            var at=base.offset(cell);
            var world=tr==null?at:Clearance.world(tr,at);
            if(!w.hasChunkAt(at))return new Clearance(to,Clearance.Kind.UNLOADED,cell,world,Component.literal("机座附近未加载"));
            double bottom=cell.getY()==zone.low.getY()?down:0;
            var box=new AABBd(at.getX()+.02,at.getY()-bottom,at.getZ()+.02,
                at.getX()+.98,at.getY()+.98,at.getZ()+.98);
            if(tr!=null)box.transform(tr);
            var area=new AABB(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ).expandTowards(0,dy,0);
            var hit=Hull.obstacle(w,ship,area,to,cell,world);
            if(hit!=null)return hit;
        }
        return null;
    }
}
