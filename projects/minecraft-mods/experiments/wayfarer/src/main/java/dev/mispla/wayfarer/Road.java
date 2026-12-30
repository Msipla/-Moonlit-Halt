package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import static net.minecraft.world.level.block.Blocks.*;

/** A view through the front plane of a parked base. Only first returns are visible.
 * Mining is one deliberate, server-surveyed operation, never a side effect of driving. */
final class Road {
    static final int REACH=5, SWEEP=65535, PREV=65534, NEXT=65533, LIMIT=48, W=32, H=24;
    static final Set<Block> ROCKS=Set.of(STONE,GRANITE,ANDESITE,DIORITE,DEEPSLATE,TUFF,CALCITE,DIRT,GRASS_BLOCK,COARSE_DIRT);
    record Hit(BlockPos pos,BlockState state,int depth,boolean eligible){}
    // Page along the bumper first, then up. Survey and cut use the same window.
    record Window(int across,int high,int index){
        int columns(){return (across+W-1)/W;}
        int pages(){return columns()*((high+H-1)/H);}
        int x(){return index%columns()*W;}
        int y(){return index/columns()*H;}
        int width(){return Math.min(W,across-x());}
        int height(){return Math.min(H,high-y());}
        boolean valid(){return across>0&&high>0&&index>=0&&index<pages();}
    }
    record Face(int width,int height,List<Hit> cells){
        // At oblique angles two rays may hit the same voxel. Charge it to the pass once.
        List<Hit> batch(){
            var hits=new LinkedHashMap<BlockPos,Hit>();
            for(var h:cells)if(h!=null&&h.eligible&&hits.size()<LIMIT)hits.putIfAbsent(h.pos,h);
            return List.copyOf(hits.values());
        }
        void write(FriendlyByteBuf b){
            b.writeByte(width).writeByte(height);
            for(var hit:cells){
                if(hit==null){b.writeByte(0);continue;}
                b.writeByte(hit.depth);b.writeBlockPos(hit.pos);
                b.writeVarInt(Block.getId(hit.state)).writeBoolean(hit.eligible);
            }
        }
        static Face read(FriendlyByteBuf b){
            int w=b.readUnsignedByte(),h=b.readUnsignedByte();
            if(w<1||w>W||h<1||h>H)return null;
            var cells=new ArrayList<Hit>(w*h);
            for(int i=0;i<w*h;i++){
                int depth=b.readUnsignedByte();
                if(depth>REACH)return null;
                cells.add(depth==0?null:new Hit(b.readBlockPos(),Block.stateById(b.readVarInt()),depth,b.readBoolean()));
            }
            return new Face(w,h,cells);
        }
    }
    private record Survey(long id,long time,Window window,Face face){}
    private Survey last;
    private long next;
    private static boolean allowed(ServerPlayer p,BlockPos pos,BlockState s){
        var w=p.serverLevel();
        if(!ROCKS.contains(s.getBlock())||s.hasBlockEntity()||w.getBlockEntity(pos)!=null||!w.mayInteract(p,pos)
           ||s.getDestroySpeed(w,pos)<0)return false;
        for(var dir:Direction.values()){
            var at=pos.relative(dir);
            if(!w.hasChunkAt(at)||w.isOutsideBuildHeight(at))return false;
            var n=w.getBlockState(at);
            if(!n.getFluidState().isEmpty()||n.hasBlockEntity()||n.getBlock() instanceof FallingBlock||
                !n.isAir()&&!n.isCollisionShapeFullBlock(w,at))return false;
        }
        var area=new AABB(pos).inflate(.05).expandTowards(0,1,0);
        return w.getEntities((Entity)null,area,e->!e.isSpectator()).isEmpty()&&
            !VSGameUtilsKt.getShipsIntersecting(w,new AABB(pos).deflate(.01)).iterator().hasNext();
    }
    private Survey scan(Drive d,ServerPlayer p,int index){
        var w=p.serverLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
        if(!d.roadReady()||!d.ownedBy(p)||!p.mayBuild()||!p.isAlive()||d.getLevel()!=w||Drive.aboard(p)!=d
            ||ship==null||!ship.isStatic())return null;
        var box=ship.getShipAABB();
        if(box==null)return null;
        var window=new Window(box.maxX()-box.minX(),box.maxY()-box.minY(),index);
        if(!window.valid())return null;
        int width=window.width(),height=window.height();
        var frame=ship.getShipToWorld();
        var cells=new ArrayList<Hit>(width*height);
        var v=new Vector3d();
        for(int y=height-1;y>=0;y--)for(int x=0;x<width;x++){
            Hit hit=null;
            for(int z=1;z<=REACH;z++){
                frame.transformPosition(v.set(box.minX()+window.x()+x+.5,box.minY()+window.y()+y+.5,box.minZ()+.5-z));
                var pos=BlockPos.containing(v.x,v.y,v.z);
                if(w.isOutsideBuildHeight(pos)||!w.getWorldBorder().isWithinBounds(pos)||!w.hasChunkAt(pos)
                      ||VSGameUtilsKt.isBlockInShipyard(w,pos))return null;
                var s=w.getBlockState(pos);
                if(s.isAir())continue;
                hit=new Hit(pos,s,z,allowed(p,pos,s));break;
            }
            cells.add(hit);
        }
        return new Survey(w.random.nextLong(),w.getGameTime(),window,new Face(width,height,cells));
    }
    void inspect(Drive d,ServerPlayer p){inspect(d,p,0);}
    private void inspect(Drive d,ServerPlayer p,int page){
        var w=p.serverLevel();long now=w.getGameTime();
        if(now<next||!d.ownedBy(p))return;
        next=now+4;
        var survey=scan(d,p,page);
        if(survey==null){d.say(p,"请停稳房车，收起扩建部件并检查前方区块");return;}
        last=survey;
        var b=PacketByteBufs.create();
        b.writeBlockPos(d.getBlockPos()).writeLong(last.id);
        b.writeVarInt(last.window.index).writeVarInt(last.window.columns()).writeVarInt(last.window.pages());
        last.face.write(b);
        ServerPlayNetworking.send(p,Wayfarer.ROAD,b);
    }
    void cut(Drive d,ServerPlayer p,long id,int index){
        var s=last;
        if(s==null||s.id!=id||!d.ownedBy(p))return;
        if(index==PREV||index==NEXT){
            inspect(d,p,s.window.index+(index==NEXT?1:-1));
            return;
        }
        if(index<0||index!=SWEEP&&index>=s.face.cells.size())return;
        last=null;
        var w=p.serverLevel();
        long age=w.getGameTime()-s.time;
        var fresh=age<0||age>1200?null:scan(d,p,s.window.index);
        if(fresh==null||!fresh.window.equals(s.window)||!s.face.equals(fresh.face)){
            d.say(p,"路况已变化，未清理 · 请重新勘路");return;
        }
        List<Hit> targets;
        if(index==SWEEP)targets=s.face.batch();
        else{
            var hit=s.face.cells.get(index);
            if(hit==null||!hit.eligible)return;
            targets=List.of(hit);
        }
        // Powered by the base. Never switch the player's item, mine drops or run on cruise.
        int cleared=0;
        for(var h:targets){
            var at=h.pos;
            if(!w.hasChunkAt(at)||w.getBlockState(at)!=h.state||!allowed(p,at,h.state))continue;
            if(!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(w,p,at,h.state,null)){
                PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(w,p,at,h.state,null);
                continue;
            }
            if(w.getBlockState(at)!=h.state||!w.destroyBlock(at,false,p))continue;
            PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(w,p,at,h.state,null);
            cleared++;
        }
        d.say(p,"基地已清理 "+cleared+" 格"+(cleared<targets.size()?"  ·  受限部分保留":""));
    }
}
