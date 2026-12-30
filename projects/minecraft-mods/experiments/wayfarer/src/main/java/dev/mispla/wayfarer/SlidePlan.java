package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** One rigid room. All coordinates, including deployed contents, are recorded in its home frame. */
record SlidePlan(BlockPos low,BlockPos high,Direction face,int travel) {
    static final int BYTES=18, LIMIT=256;
    static SlidePlan between(BlockPos a,BlockPos b,Direction face,int n){
        return new SlidePlan(new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ())),
            new BlockPos(Math.max(a.getX(),b.getX()),Math.max(a.getY(),b.getY()),Math.max(a.getZ(),b.getZ())),face,n);
    }
    boolean valid(){
        if(travel<1||travel>6||!face.getAxis().isHorizontal()||low.getY()<1||
           !Loft.fits(low)||!Loft.fits(high)||!Loft.fits(at(low,true))||!Loft.fits(at(high,true)))return false;
        int x=high.getX()-low.getX()+1,y=high.getY()-low.getY()+1,z=high.getZ()-low.getZ()+1;
        return x>0&&y>0&&z>0&&(long)x*y*z<=LIMIT;
    }
    byte[] encode(){
        return java.nio.ByteBuffer.allocate(BYTES).putLong(low.asLong()).putLong(high.asLong())
            .put((byte)face.get2DDataValue()).put((byte)travel).array();
    }
    // Fit an ordinary narrow room over one bearing. A short, explicit search
    // on request, never a per-frame scan. The exact two-corner tool is always
    // available, and the server surveys the final selection independently.
    static SlidePlan suggest(Map<BlockPos,BlockState> model,BlockPos rail,Direction face,int travel,Room room,Block bearing){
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
        if(side<0||side>3)return null;
        var buf=java.nio.ByteBuffer.wrap(b);
        var a=b.length==8?new BlockPos(b[0],b[1],b[2]):BlockPos.of(buf.getLong());
        var z=b.length==8?new BlockPos(b[3],b[4],b[5]):BlockPos.of(buf.getLong());
        var plan=new SlidePlan(a,z,Direction.from2DDataValue(side),b[b.length-1]);
        return plan.valid()?plan:null;
    }
    BlockPos at(BlockPos p,boolean open){return open?p.relative(face,travel):p;}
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
        return BlockPos.betweenClosed(face.getAxisDirection()==Direction.AxisDirection.POSITIVE?low:at(low,true),
            face.getAxisDirection()==Direction.AxisDirection.POSITIVE?at(high,true):high);
    }
    int duration(){return CabinMotion.duration(travel);}
    static float ease(double t){
        t=Math.max(0,Math.min(1,t));
        return (float)(t*t*t*(10+t*(-15+6*t)));
    }
    // Two legacy slide-only colours are not in the blueprint palette.
    static int code(BlockState state){
        if(state==Blocks.CYAN_WOOL.defaultBlockState())return 31;
        if(state==Blocks.GRAY_WOOL.defaultBlockState())return 32;
        int id=Loft.code(state);
        return id>0&&id<=Loft.LAST?id:-1;
    }
    static BlockState material(int code){
        if(code==31)return Blocks.CYAN_WOOL.defaultBlockState();
        if(code==32)return Blocks.GRAY_WOOL.defaultBlockState();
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
        if(!valid())return Survey.fail("请在甲板上方选取，框内至多 256 格且行程不越界",null);
        var fixed=new HashSet<>(model.keySet());
        Map<BlockPos,Integer> cargo=new LinkedHashMap<>();
        for(var p:sweep()){
            var state=model.get(p);
            if(state==null)continue;
            if(open&&vacated(p)&&state.getBlock() instanceof SlideRail.Riser&&
                model.getOrDefault(p.below(),Loft.EMPTY).is(bearing))continue;
            var home=open?p.relative(face,-travel):p.immutable();
            if(!contains(home))return Survey.fail("滑道受阻",p.immutable());
            int id=code(state);
            if(id<1||state.hasBlockEntity()&&!(state.getBlock() instanceof Furniture))return Survey.fail("请移出"+state.getBlock().getName().getString(),p.immutable());
            cargo.put(home,id);
            fixed.remove(p);
        }
        if(cargo.isEmpty())return Survey.fail("框内没有舱体",null);
        var split=detached(new HashSet<>(cargo.keySet()),cargo.keySet().iterator().next());
        if(split!=null)return Survey.fail("活动部分未连成一体",at(split,open));
        split=detached(fixed,BlockPos.ZERO);
        if(split!=null)return Survey.fail("移开后船体会断开",split);
        BlockPos near=null;
        for(var pos:cargo.keySet()){
            if(pos.getY()!=low.getY())continue;
            var rail=pos.below();
            if(!model.getOrDefault(rail,Loft.EMPTY).is(bearing))continue;
            near=rail;
            int n=1;
            while(n<=travel&&cargo.containsKey(pos.relative(face,-n)))n++;
            if(n>travel)return new Survey(cargo,rail,null,null);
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
