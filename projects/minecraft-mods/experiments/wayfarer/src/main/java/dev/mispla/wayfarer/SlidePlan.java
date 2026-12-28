package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** One rigid room. All coordinates, including deployed contents, are recorded in its home frame. */
record SlidePlan(BlockPos low,BlockPos high,Direction face,int travel) {
    static final int BYTES=8, LIMIT=256;
    static SlidePlan between(BlockPos a,BlockPos b,Direction face,int n){
        return new SlidePlan(new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ())),
            new BlockPos(Math.max(a.getX(),b.getX()),Math.max(a.getY(),b.getY()),Math.max(a.getZ(),b.getZ())),face,n);
    }
    boolean valid(){
        if(travel<1||travel>6||!face.getAxis().isHorizontal()||low.getY()<1||
           !Loft.fits(low)||!Loft.fits(high)||!Loft.fits(at(low,true))||!Loft.fits(at(high,true)))return false;
        int x=high.getX()-low.getX()+1,y=high.getY()-low.getY()+1,z=high.getZ()-low.getZ()+1;
        return x>0&&y>0&&z>0&&x*y*z<=LIMIT;
    }
    byte[] encode(){
        return new byte[]{(byte)low.getX(),(byte)low.getY(),(byte)low.getZ(),(byte)high.getX(),(byte)high.getY(),
            (byte)high.getZ(),(byte)face.get2DDataValue(),(byte)travel};
    }
    static SlidePlan decode(byte[] b){
        if(b.length!=BYTES||b[6]<0||b[6]>3)return null;
        var plan=new SlidePlan(new BlockPos(b[0],b[1],b[2]),new BlockPos(b[3],b[4],b[5]),Direction.from2DDataValue(b[6]),b[7]);
        return plan.valid()?plan:null;
    }
    BlockPos at(BlockPos p,boolean open){return open?p.relative(face,travel):p;}
    boolean contains(BlockPos p){
        return p.getX()>=low.getX()&&p.getX()<=high.getX()&&p.getY()>=low.getY()&&p.getY()<=high.getY()&&
               p.getZ()>=low.getZ()&&p.getZ()<=high.getZ();
    }
    Iterable<BlockPos> sweep(){
        return BlockPos.betweenClosed(face.getAxisDirection()==Direction.AxisDirection.POSITIVE?low:at(low,true),
            face.getAxisDirection()==Direction.AxisDirection.POSITIVE?at(high,true):high);
    }
    int duration(){return 18+travel*8;}
    static float ease(double t){
        t=Math.max(0,Math.min(1,t));
        return (float)(t*t*t*(10+t*(-15+6*t)));
    }
    // Stable save IDs. Keep Loft IDs 1..24 unchanged.
    private static final List<Block> FURNITURE=List.of(Blocks.CRAFTING_TABLE,Blocks.BOOKSHELF,Blocks.CARTOGRAPHY_TABLE,
        Blocks.SMITHING_TABLE,Blocks.WHITE_WOOL,Blocks.RED_WOOL,Blocks.CYAN_WOOL,Blocks.GRAY_WOOL);
    static int code(BlockState state){
        int id=Loft.code(state);
        if(id>0)return id;
        int at=FURNITURE.indexOf(state.getBlock());
        return at>=0&&state==FURNITURE.get(at).defaultBlockState()?25+at:-1;
    }
    static BlockState material(int code){
        return code<=24?Loft.material(code):FURNITURE.get(code-25).defaultBlockState();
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
            var home=open?p.relative(face,-travel):p.immutable();
            if(!contains(home))return Survey.fail("滑道受阻",p.immutable());
            int id=code(state);
            if(id<1||state.hasBlockEntity())return Survey.fail("请移出"+state.getBlock().getName().getString(),p.immutable());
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
