package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** The wall IS the floor and canopy. Keep the last real stop until both
 * leaves can lock. Neither a save nor a client packet can mint material. */
final class Terrace {
    static final int TICKS=66, WIDTH=5, COUNT=WIDTH*4;
    enum Style {
        SPLIT("露台",2), PIER("长埠",4), SHADE("雨篷",4);
        final String title;
        final int reach;
        Style(String title,int reach){this.title=title;this.reach=reach;}
    }
    record Bay(BlockPos root,Direction face,Style style) {
        Bay(BlockPos root,Direction face){this(root,face,Style.SPLIT);}
        int space(){return style.reach+1;}
        boolean upper(int row){return style==Style.SHADE||style==Style.SPLIT&&row>=2;}
        float angle(float progress,boolean upper){
            // The divided wall unlocks the transom first. A single leaf
            // takes the entire stroke to swing its longer, heavier edge.
            double u=style==Style.SPLIT?(upper?progress/.78:(progress-.22)/.78):progress;
            return (upper?90:-90)*SlidePlan.ease(u);
        }
        BlockPos cell(int x,int depth,int height){return Parlor.cell(root,face,x,depth).above(height);}
        BlockPos at(int i,boolean out){
            int row=i/WIDTH;
            return cell(i%WIDTH-2,out?(upper(row)?4-row:row+1):1,out?(upper(row)?5:0):row+1);
        }
        boolean valid(){
            return face.getAxis().isHorizontal()&&Loft.fits(root)&&
                Loft.fits(cell(-2,space(),0))&&Loft.fits(cell(2,space(),5));
        }
        boolean covers(BlockPos p){
            var v=p.subtract(root);
            int along=v.getX()*face.getStepX()+v.getZ()*face.getStepZ();
            int across=v.getZ()*face.getStepX()-v.getX()*face.getStepZ();
            return Math.abs(across)<=2&&along>0&&along<=space()&&v.getY()>=0&&v.getY()<=5;
        }
        // A cached pool of reflected light may outlive a lock by several
        // frames. Identify the original receiver from either physical stop.
        int leaf(int x,int y,int z){
            x-=root.getX();y-=root.getY();z-=root.getZ();
            int depth=x*face.getStepX()+z*face.getStepZ();
            if(depth<1||depth>style.reach||Math.abs(z*face.getStepX()-x*face.getStepZ())>2)return -1;
            if(y==0)return style==Style.SHADE?-1:2;
            if(y==5)return style==Style.PIER?-1:3;
            return depth==1&&y>0&&y<5?(upper(y-1)?1:0):-1;
        }
        boolean isolated(SlidePlan slide,Room room){
            if(slide!=null)for(var c:slide.sweep())if(covers(c)||covers(c.below()))return false;
            if(room.valid())for(int x=-2;x<=2;x++)for(int z=1;z<=space();z++){
                var p=cell(x,z,0);
                if(p.getX()>=room.min().getX()&&p.getX()<=room.max().getX()&&
                   p.getZ()>=room.min().getZ()&&p.getZ()<=room.max().getZ()&&
                   p.getY()<=room.max().getY()&&p.getY()+5>=room.min().getY())return false;
            }
            return true;
        }
    }
    static int material(BlockState s){
        int id=Loft.code(s);
        return (id>0&&id<=Loft.STOCK.size()||id>=101&&id<=103)?id:0;
    }
    Bay bay;
    private boolean open;
    private long start,brake=-1;
    private byte[] manifest;
    boolean moving(){return manifest!=null;}
    boolean open(){return open;}
    boolean out(){return open||moving();}
    boolean returning(){return brake>=0;}
    int status(){return moving()?11:10;}
    int cargo(int i){return manifest[i]&255;}
    float progress(double now){
        if(!moving())return open?1:0;
        double elapsed=(brake<0?now:brake-Math.abs(now-brake))-start;
        float t=(float)Math.max(0,Math.min(1,elapsed/TICKS));
        return open?1-t:t;
    }
    void survey(Assembly.Plan plan){
        if(bay!=null){
            var old=plan.blocks().getOrDefault(plan.origin().offset(bay.root),Loft.EMPTY);
            if(old.is(Wayfarer.SILL)&&old.getValue(DeckMount.FACING)==bay.face)return;
        }
        bay=null;
        for(var e:plan.blocks().entrySet())if(e.getValue().is(Wayfarer.SILL)){
            var b=new Bay(e.getKey().subtract(plan.origin()),e.getValue().getValue(DeckMount.FACING));
            if(b.valid()){bay=b;break;}
        }
    }
    void write(CompoundTag tag,boolean client){
        if(bay==null)return;
        var t=new CompoundTag();
        t.putLong("Root",bay.root.asLong());
        t.putByte("Side",(byte)bay.face.get2DDataValue());
        t.putByte("Style",(byte)bay.style.ordinal());
        t.putBoolean("Open",open);
        if(client&&moving()){
            t.putByteArray("Load",manifest);
            t.putLong("Start",start);
            t.putLong("Brake",brake);
        }
        tag.put("Terrace",t);
    }
    void read(CompoundTag tag,boolean client){
        bay=null;manifest=null;open=false;brake=-1;
        if(!tag.contains("Terrace",10))return;
        var t=tag.getCompound("Terrace");
        int side=t.getByte("Side");
        if(!t.contains("Root",4)||side<0||side>3)return;
        int style=t.getByte("Style");
        if(style<0||style>=Style.values().length)return;
        var b=new Bay(BlockPos.of(t.getLong("Root")),Direction.from2DDataValue(side),Style.values()[style]);
        if(!b.valid())return;
        bay=b;open=t.getBoolean("Open");
        if(!client)return;
        byte[] stock=t.getByteArray("Load");
        if(stock.length!=COUNT)return;
        for(byte id:stock)if(id<1||id>24&&id<101||id>103)return;
        manifest=stock;start=t.getLong("Start");brake=t.getLong("Brake");
    }

    void use(Drive d,ServerPlayer p,LoadedServerShip ship,BlockPos root,Direction face){
        var choice=bay!=null&&bay.root.equals(root)&&bay.face==face?bay:new Bay(root,face);
        if(!p.isShiftKeyDown()){toggle(d,p,ship,choice);return;}
        cycle(d,p,ship,choice);
    }
    void cycle(Drive d,ServerPlayer p,LoadedServerShip ship,Bay choice){
        if(out()||!d.docked()||!ship.isStatic()||d.slide.moving()){
            d.say(p,"请停稳并合拢舷墙再选用途");return;
        }
        var styles=Style.values();
        var next=new Bay(choice.root,choice.face,styles[(choice.style.ordinal()+1)%styles.length]);
        if(!next.valid()){d.say(p,"翻舷超出整备边界");return;}
        bay=next;d.syncHull();
        d.say(p,"翻舷 · "+bay.style.title+"  /  留 "+bay.space()+" 格净空 · 松开潜行右击展开");
    }
    void toggle(Drive d,ServerPlayer p,LoadedServerShip ship,Bay request){
        if(ship==null||!p.isAlive()||!p.mayBuild()||Drive.aboard(p)!=d||!d.ownedBy(p)
            ||!d.docked()||!ship.isStatic()||d.bridge.out()||d.patio.out()||d.wings.out()||d.slide.moving()){
            d.say(p,"请由主人停稳，退出潜航并收好舷桥、折翼和阳台");return;
        }
        if(moving()){d.say(p,"请等舷墙落锁");return;}
        if(request==null||!request.valid()){d.say(p,"请检查翻舷座外的整备边界");return;}
        if(open&&!request.equals(bay)){d.say(p,"请先收起已展开的露台");return;}
        var old=bay;
        bay=request;
        var stock=new byte[COUNT];
        String issue=check(d,p,ship,stock,true);
        if(issue!=null){bay=old;d.say(p,issue);return;}
        start=p.serverLevel().getGameTime();brake=-1;manifest=stock;
        d.syncHull();sound(d,ship,false);
        d.say(p,bay.style.title+(open?"回收中  ·  请留在内侧":"展开中  ·  请等落锁"));
    }
    private String check(Drive d,ServerPlayer p,LoadedServerShip ship,byte[] stock,boolean full){
        var w=p.serverLevel();
        var k=d.getBlockPos();
        var mount=k.offset(bay.root);
        var s=w.getBlockState(mount);
        if(!open&&(!s.is(Wayfarer.SILL)||s.getValue(DeckMount.FACING)!=bay.face))return "翻舷座已变化，请整备";
        if(!bay.isolated(null,d.room))return "舷墙与密封舱相交";
        for(var plan:d.slide.rooms.plans())if(!bay.isolated(plan,Room.OPEN))return "舷墙与"+plan.title()+"相交";
        for(int i=0;i<COUNT;i++){
            var pos=k.offset(bay.at(i,open));
            if(!w.hasChunkAt(pos))return "舷墙尚未加载";
            int id=material(w.getBlockState(pos));
            if(id==0)return "缺少舷板  ·  请在 "+bay.at(i,open).toShortString()+" 补上木板、整块玻璃或饰板";
            if(stock[i]!=0&&stock[i]!=id)return "舷板有改动";
            stock[i]=(byte)id;
        }
        // The inner and outer faces must not tear off a player's attached
        // ladder, rail or torch. Full cubes and independent furnishings stay.
        if(full)for(int i=0;i<COUNT;i++){
            var rel=bay.at(i,open);
            for(var dir:Direction.values()){
                var neighbor=rel.relative(dir);
                if(bay.covers(neighbor))continue;
                var pos=k.offset(neighbor);
                if(!w.hasChunkAt(pos))return "舷墙附近未加载";
                var state=w.getBlockState(pos);
                if(!state.isAir()&&!(state.getBlock() instanceof Furniture)&&!(state.getBlock() instanceof PromenadeRail)&&!Loft.fixedStep(state)&&
                    (!state.isCollisionShapeFullBlock(w,pos)||state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock))
                    return "请移开舷板边的附着物 · "+neighbor.toShortString();
            }
        }
        // The outside corner sweeps one cell beyond the locked edge.
        for(int x=-2;x<=2;x++)for(int depth=1;depth<=bay.space();depth++){
            var base=k.offset(bay.cell(x,depth,0));
            if(!w.hasChunkAt(base)||w.isOutsideBuildHeight(base.above(5))||
                VSGameUtilsKt.getLoadedShipManagingPos(w,base)!=ship)return "请等舷外区块加载";
            for(int y=0;y<6;y++){
                var rel=bay.cell(x,depth,y);
                if(!w.mayInteract(p,k.offset(rel)))return "舷外没有施工权限";
                boolean occupied=open?bay.leaf(rel.getX(),rel.getY(),rel.getZ())>=2:depth==1&&y>=1&&y<=4;
                if(!occupied&&!w.isEmptyBlock(base.above(y)))return "请移开舷外方块  ·  "+rel.toShortString();
                if(full&&d.rig.manual()&&d.rig.obstruction(rel,d.form())!=null)return "挡住机组通道  ·  "+rel.toShortString();
            }
            String issue=DeckMount.outside(p,ship,base,full,"请退回固定甲板，收走舷外物品",.002,5.998);
            if(issue!=null)return issue+"  ·  "+Parlor.location(x,depth);
        }
        return null;
    }
    void reverse(Drive d,LoadedServerShip ship,ServerPlayer p,String cause){
        if(!moving()||returning())return;
        brake=d.getLevel().getGameTime();d.syncHull();sound(d,ship,false);
        if(p!=null)d.say(p,cause+"  ·  舷墙正在退回");
    }
    void tick(Drive d,ServerLevel w,LoadedServerShip ship,ServerPlayer p){
        if(!moving())return;
        long now=w.getGameTime();
        boolean due=now-start>=TICKS;
        if(returning()){
            if(now-brake<brake-start)return;
        }else if(p!=null&&p.mayBuild()&&ship.isStatic()&&d.docked()&&now>=start&&now-start<=TICKS+8){
            if(!due&&(now-start)%3!=0)return;
            var issue=check(d,p,ship,manifest,due);
            if(issue!=null){reverse(d,ship,p,issue);return;}
            if(!due)return;
            var moves=new LinkedHashMap<BlockPos,BlockState>();
            for(int i=0;i<COUNT;i++){
                moves.put(d.getBlockPos().offset(bay.at(i,open)),Loft.EMPTY);
                moves.put(d.getBlockPos().offset(bay.at(i,!open)),Loft.material(cargo(i)));
            }
            if(!Slide.replace(w,moves)){reverse(d,ship,p,"舷墙未能锁定");return;}
            open=!open;
            for(var pos:moves.keySet())w.updateNeighborsAt(pos,w.getBlockState(pos).getBlock());
        }
        manifest=null;brake=-1;d.syncHull();sound(d,ship,true);
        if(p!=null)d.say(p,!open?"舷墙已合拢":bay.style==Style.SHADE?"雨篷已锁定 · 下方临空，请勿踏出":bay.style.title+"已锁定 · 临水侧无栏杆");
    }
    private void sound(Drive d,LoadedServerShip ship,boolean locked){
        var p=d.getBlockPos().offset(bay.root);
        var v=ship.getShipToWorld().transformPosition(new Vector3d(p.getX()+.5,p.getY()+.5,p.getZ()+.5));
        d.getLevel().playSound(null,v.x,v.y,v.z,locked?Wayfarer.CLUTCH:Wayfarer.PAWL,SoundSource.BLOCKS,.46f,open?.78f:.94f);
    }
}
