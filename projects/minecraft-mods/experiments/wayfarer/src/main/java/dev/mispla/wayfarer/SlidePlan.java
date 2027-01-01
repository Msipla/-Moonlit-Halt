package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** One home frame. A skylight uses the top layer as two independent roof leaves. */
record SlidePlan(BlockPos low,BlockPos high,Direction face,int travel,boolean split) {
    // Only the active stroke is synchronised as cargo. Reserve half the vanilla
    // NBT read budget for the rest of the controller and the network envelope.
    static final int BYTES=18, LIMIT=(1<<20)/9;
    SlidePlan(BlockPos low,BlockPos high,Direction face,int travel){this(low,high,face,travel,false);}
    boolean vertical(){return face==Direction.UP;}
    String title(){return split?"开顶升舱":vertical()?"升降台":"滑舱";}
    int left(){return (high.getX()-low.getX()+1)/2;}
    int right(){return high.getX()-low.getX()+1-left();}
    boolean lid(BlockPos p){return split&&p.getY()==high.getY();}
    int throwX(BlockPos p){return p.getX()<low.getX()+left()?-left():right();}
    BlockPos foot(BlockPos p){return new BlockPos(p.getX(),low.getY(),p.getZ());}
    boolean jack(BlockPos p){
        return vertical()?p.getY()>=low.getY()&&p.getY()<low.getY()+travel:vacated(p);
    }
    static SlidePlan between(BlockPos a,BlockPos b,Direction face,int n){
        return new SlidePlan(new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ())),
            new BlockPos(Math.max(a.getX(),b.getX()),Math.max(a.getY(),b.getY()),Math.max(a.getZ(),b.getZ())),face,n);
    }
    boolean valid(){
        if(travel<1||travel>6||face==Direction.DOWN||low.getY()<1||
           !Loft.fits(low)||!Loft.fits(high)||!Loft.fits(at(low,true))||!Loft.fits(at(high,true)))return false;
        int x=high.getX()-low.getX()+1,y=high.getY()-low.getY()+1,z=high.getZ()-low.getZ()+1;
        if(x<1||y<1||z<1||(long)x*y*z>LIMIT)return false;
        if(!split)return true;
        return vertical()&&x>=2&&y>=2&&Loft.fits(high.above(travel-1))&&
            Loft.fits(low.west(left()))&&Loft.fits(high.east(right()));
    }
    byte[] encode(){
        return java.nio.ByteBuffer.allocate(BYTES).putLong(low.asLong()).putLong(high.asLong())
            .put((byte)(split?5:vertical()?4:face.get2DDataValue())).put((byte)travel).array();
    }
    // Fit an ordinary narrow room over one bearing. A short, explicit search
    // on request, never a per-frame scan. The exact two-corner tool is always
    // available, and the server surveys the final selection independently.
    static SlidePlan suggest(Map<BlockPos,BlockState> model,BlockPos rail,Direction face,int travel,Room room,Block bearing){
        if(face==Direction.UP)return null;
        var out=rail.above();
        var in=out.relative(face.getOpposite(),travel);
        if(!model.containsKey(in)||!model.containsKey(out))return null;
        var across=face.getClockWise();
        SlidePlan best=null;
        int score=Integer.MIN_VALUE;
        for(int width:new int[]{3,2,4,5})for(int offset=0;offset<width;offset++){
            var a=out.relative(across,-offset);
            var b=in.relative(across,width-offset-1);
            if(!model.containsKey(a)||!model.containsKey(b))continue;
            for(int rise:new int[]{3,2,4}){
                var box=between(a,b.above(rise),face,travel);
                if(!box.valid()||box.crosses(room))continue;
                var test=box.survey(model,false,bearing);
                if(test.error()!=null)continue;
                int roof=0,items=0;
                for(var entry:test.cargo.entrySet()){
                    if(entry.getKey().getY()==box.high.getY())roof++;
                    int id=entry.getValue();
                    if(id>=Loft.DESK&&id<Furnishing.TEAK.start)items++;
                }
                if(roof<2)continue;
                // Favour a compact furnished bay around the centre of the rail.
                int rank=Math.min(3,items)*4+Math.min(roof,6)-Math.abs(width-3)*4-
                    Math.abs(rise-3)*2-Math.abs(2*offset-width+1);
                if(rank>score){score=rank;best=box;}
            }
        }
        return best;
    }
    boolean crosses(Room room){
        if(!room.valid())return false;
        for(var cell:sweep()){
            if(cell.getX()>=room.min().getX()&&cell.getX()<=room.max().getX()&&
               cell.getY()>=room.min().getY()&&cell.getY()<=room.max().getY()&&
               cell.getZ()>=room.min().getZ()&&cell.getZ()<=room.max().getZ())return true;
        }
        return false;
    }
    static SlidePlan decode(byte[] b){
        if(b.length!=BYTES && b.length!=8)return null;
        int side=b[b.length-2];
        if(side<0||side>(b.length==8?3:5))return null;
        var buf=java.nio.ByteBuffer.wrap(b);
        var a=b.length==8?new BlockPos(b[0],b[1],b[2]):BlockPos.of(buf.getLong());
        var z=b.length==8?new BlockPos(b[3],b[4],b[5]):BlockPos.of(buf.getLong());
        if(b.length==8&&(long)(z.getX()-a.getX()+1)*(z.getY()-a.getY()+1)*(z.getZ()-a.getZ()+1)>256)return null;
        var plan=new SlidePlan(a,z,side<4?Direction.from2DDataValue(side):Direction.UP,b[b.length-1],side==5);
        return plan.valid()?plan:null;
    }
    BlockPos at(BlockPos p,boolean open){
        if(!open)return p;
        return lid(p)?p.offset(throwX(p),0,0):p.relative(face,travel);
    }
    BlockPos home(BlockPos p,boolean open){
        if(!open)return p.immutable();
        if(lid(p)){
            if(p.getX()<low.getX())return p.east(left());
            if(p.getX()>high.getX())return p.west(right());
        }
        return p.relative(face,-travel);
    }
    boolean port(BlockPos p,boolean open){
        var h=home(p,open);
        return contains(h)&&at(h,open).equals(p);
    }
    boolean roofPath(BlockPos p){
        return lid(p)&&p.getX()>=low.getX()-left()&&p.getX()<=high.getX()+right()
            &&p.getZ()>=low.getZ()&&p.getZ()<=high.getZ();
    }
    // The strip swept clear at the inboard end. A rail under a travelling
    // floor in this strip doubles as a lift. Outside it all rails stay put.
    boolean vacated(BlockPos p){
        return p.getY()==low.getY()&&contains(p)&&!contains(p.relative(face,-travel));
    }
    boolean contains(BlockPos p){
        return p.getX()>=low.getX()&&p.getX()<=high.getX()&&p.getY()>=low.getY()&&p.getY()<=high.getY()&&
               p.getZ()>=low.getZ()&&p.getZ()<=high.getZ();
    }
    Iterable<BlockPos> sweep(){
        if(split){
            var roof=new BlockPos(low.getX(),high.getY(),low.getZ());
            return com.google.common.collect.Iterables.concat(
                BlockPos.betweenClosed(low,high.above(travel-1)),
                BlockPos.betweenClosed(roof.west(left()),high.west(high.getX()-low.getX()+1)),
                BlockPos.betweenClosed(roof.east(high.getX()-low.getX()+1),high.east(right())));
        }
        return BlockPos.betweenClosed(face.getAxisDirection()==Direction.AxisDirection.POSITIVE?low:at(low,true),
            face.getAxisDirection()==Direction.AxisDirection.POSITIVE?at(high,true):high);
    }
    private int shutters(){return split?16+right()*5:0;}
    int duration(){return CabinMotion.duration(travel)+shutters();}
    float stroke(double openingTime){
        return CabinMotion.travel(openingTime-shutters(),CabinMotion.duration(travel));
    }
    float roof(double openingTime){
        return split?ease((openingTime-CabinMotion.LOCK)/shutters()):0;
    }
    static float ease(double t){
        t=Math.max(0,Math.min(1,t));
        return (float)(t*t*t*(10+t*(-15+6*t)));
    }
    // Slide stock has its own byte domain. Never pass these additional IDs
    // to the blueprint decoder (104 and above mean propulsion there).
    static final int LAST=Loft.LAST+16;
    // Two legacy slide-only colours are not in the blueprint palette.
    static int code(BlockState state){
        if(state==Blocks.CYAN_WOOL.defaultBlockState())return 31;
        if(state==Blocks.GRAY_WOOL.defaultBlockState())return 32;
        if(BerryBox.planted(state))return Loft.LAST+1+4*(state.getValue(BerryBox.CROP).ordinal()-1)
            +state.getValue(Interior.FRONT).get2DDataValue();
        int id=Loft.code(state);
        return id>0&&id<=Loft.LAST?id:-1;
    }
    static BlockState material(int code){
        if(code==31)return Blocks.CYAN_WOOL.defaultBlockState();
        if(code==32)return Blocks.GRAY_WOOL.defaultBlockState();
        if(code>Loft.LAST&&code<=LAST){
            int i=code-Loft.LAST-1;
            return Furnishing.GARDEN.state(Furnishing.GARDEN.start+i%4)
                .setValue(BerryBox.CROP,BerryBox.Crop.values()[1+i/4]);
        }
        return Loft.material(code);
    }
    record Survey(Map<BlockPos,Integer> cargo,BlockPos rail,String error,BlockPos fault){
        static Survey fail(String reason,BlockPos p){
            return new Survey(Map.of(),null,p==null?reason:reason+" · "+p.toShortString(),p);
        }
    }
    /** Shared by the blueprint and the server. No player-supplied material IDs. */
    Survey survey(Map<BlockPos,BlockState> model,boolean open){
        return survey(model,open,Wayfarer.RAIL);
    }
    Survey survey(Map<BlockPos,BlockState> model,boolean open,Block bearing){
        if(!valid())return Survey.fail("请在甲板上方选取，检查行程、屋顶宽度和单次同步空间",null);
        var fixed=new HashSet<>(model.keySet());
        Map<BlockPos,Integer> cargo=new LinkedHashMap<>();
        for(var p:sweep()){
            var state=model.get(p);
            if(state==null)continue;
            if(open&&jack(p)&&state.getBlock() instanceof SlideRail.Riser&&
                model.getOrDefault(foot(p).below(),Loft.EMPTY).is(bearing)){
                fixed.remove(p);continue;
            }
            var home=home(p,open);
            if(!contains(home)||!at(home,open).equals(p))return Survey.fail("行程受阻",p.immutable());
            int id=code(state);
            if(id<1||state.hasBlockEntity()&&!(state.getBlock() instanceof Furniture))return Survey.fail("请移出"+state.getBlock().getName().getString(),p.immutable());
            cargo.put(home,id);
            fixed.remove(p);
        }
        if(cargo.isEmpty())return Survey.fail("框内没有舱体",null);
        var body=new HashSet<>(cargo.keySet());
        if(split){
            for(var p:BlockPos.betweenClosed(new BlockPos(low.getX(),high.getY(),low.getZ()),high)){
                if(!body.remove(p)||cargo.get(p)>24)return Survey.fail("开顶需要一整层实心板或玻璃",p.immutable());
            }
            if(body.isEmpty())return Survey.fail("请把下方升降台也框进来",low);
        }
        var gap=detached(body,body.iterator().next());
        if(gap!=null)return Survey.fail("活动部分未连成一体",at(gap,open));
        gap=detached(new HashSet<>(fixed),BlockPos.ZERO);
        if(gap!=null)return Survey.fail("移开后船体会断开",gap);
        if(split){
            int support=0;
            for(var pos:cargo.keySet())if(lid(pos)){
                var end=at(pos,true);
                for(var side:Direction.values())if(fixed.contains(end.relative(side)))
                    support|=throwX(pos)<0?1:2;
            }
            if(support!=3)return Survey.fail("屋面移开后需贴住固定支承",
                (support&1)==0?new BlockPos(low.getX()-1,high.getY(),low.getZ()):high.east());
        }
        BlockPos near=null;
        for(var pos:cargo.keySet()){
            if(pos.getY()!=low.getY())continue;
            var rail=pos.below();
            if(!model.getOrDefault(rail,Loft.EMPTY).is(bearing))continue;
            near=rail;
            if(vertical()){
                if(!material(cargo.get(pos)).isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,pos))
                    return Survey.fail("升降支点上应有完整地板",pos);
                for(int j=0;j<travel;j++){
                    var head=pos.above(j);
                    if(open&&!(model.getOrDefault(head,Loft.EMPTY).getBlock() instanceof SlideRail.Riser))
                        return Survey.fail("升降支柱缺失，请原地固定",head);
                    fixed.add(head);
                }
                continue;
            }
            int n=1;
            while(n<=travel&&cargo.containsKey(pos.relative(face,-n)))n++;
            if(n>travel)return new Survey(cargo,rail,null,null);
        }
        if(vertical()&&near!=null){
            for(var cell:cargo.keySet())fixed.add(at(cell,true));
            var lost=detached(fixed,BlockPos.ZERO);
            if(lost!=null)return Survey.fail("展开后悬空，请在屋面旁加固定支承",lost);
            return new Survey(cargo,near,null,null);
        }
        return Survey.fail(near==null?"请在选区地板下嵌一台滑轨座":"行程超出支承，缩短行程或外移滑轨座",near);
    }
    private static BlockPos detached(Set<BlockPos> remaining,BlockPos root){
        var q=new ArrayDeque<BlockPos>();
        if(!remaining.remove(root))return root;
        q.add(root);
        while(!q.isEmpty()){
            var p=q.removeFirst();
            for(var dir:Direction.values()){
                var n=p.relative(dir);
                if(remaining.remove(n))q.addLast(n);
            }
        }
        return remaining.isEmpty()?null:Collections.min(remaining);
    }
}
