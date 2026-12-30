package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** A keel owns its designs. Unloaded or demolished sockets can still be stowed from the helm. */
final class Wings {
    static final int LIMIT=16;
    private final Map<BlockPos,WingPlan> designs=new LinkedHashMap<>();
    private final Map<BlockPos,Mount> open=new LinkedHashMap<>();
    private Edit edit;
    private Stroke motion;
    private List<Mount> visible=List.of();
    private final Map<Mount,List<WingPlan.Tile>> raised=new HashMap<>();
    List<WingPlan.Tile> tiles(Mount m){return raised.get(m);}
    List<Mount> visible(){return visible;}

    private record Edit(BlockPos root,Direction face,long ticket,long expires) {}
    record Mount(BlockPos root,Direction face,WingPlan plan) {}
    record Stroke(Mount mount,boolean deploy,long start,List<WingPlan.Tile> tiles) {
        Stroke(Mount m,boolean deploy,long start) {this(m,deploy,start,m.plan.layout());}
        float tick(double now) {
            float elapsed=(float)(now-start);
            return deploy?elapsed:mount.plan.ticks()-elapsed;
        }
    }
    Stroke animation(){return motion;}
    boolean moving(){return motion!=null;}
    boolean out(){return moving()||!open.isEmpty();}
    int status(){return moving()?6:out()?5:0;}
    WingPlan design(BlockPos root){return designs.getOrDefault(root,WingPlan.EXAMPLES.get(0));}

    private static CompoundTag pack(Mount m) {
        var t=new CompoundTag();
        t.putLong("Root",m.root.asLong());
        t.putByte("Side",(byte)m.face.get2DDataValue());
        t.putByteArray("Plan",m.plan.encode());
        return t;
    }
    private static Mount unpack(CompoundTag t) {
        var plan=WingPlan.decode(t.getByteArray("Plan"));
        BlockPos root=BlockPos.of(t.getLong("Root"));
        int side=t.getByte("Side");
        if(plan==null||!Gangway.Span.inReach(root)||side<0||side>3)return null;
        return new Mount(root,Direction.from2DDataValue(side),plan);
    }

    // Sync only exposed tiles and the current stroke, never stored drafts.
    // A save still contains only the atomically placed sets and their plans.
    void write(CompoundTag tag,boolean client) {
        if(client) {
            if(!open.isEmpty()){
                var panels=new ListTag();
                for(var m:open.values())panels.add(pack(m));
                tag.put("WingPanels",panels);
            }
            if(motion!=null) {
                var t=pack(motion.mount);
                t.putLong("Start",motion.start);
                t.putBoolean("Deploy",motion.deploy);
                tag.put("WingMotion",t);
            }
            return;
        }
        if(designs.isEmpty() && open.isEmpty())return;
        var list=new ListTag();
        for(var e:designs.entrySet()) if(!open.containsKey(e.getKey()))
            list.add(pack(new Mount(e.getKey(),Direction.NORTH,e.getValue())));
        for(var m:open.values()) {
            var t=pack(m);t.putBoolean("Open",true);list.add(t);
        }
        tag.put("WingPlans",list);
    }
    void read(CompoundTag tag,boolean client) {
        designs.clear();open.clear();edit=null;motion=null;visible=List.of();raised.clear();
        if(client) {
            var panels=tag.getList("WingPanels",Tag.TAG_COMPOUND);
            for(int i=0;i<Math.min(panels.size(),LIMIT);i++){
                var m=unpack(panels.getCompound(i));
                if(m!=null)open.put(m.root,m);
            }
            if(tag.contains("WingMotion",Tag.TAG_COMPOUND)) {
                var t=tag.getCompound("WingMotion");
                var m=unpack(t);
                if(m!=null)motion=new Stroke(m,t.getBoolean("Deploy"),t.getLong("Start"));
            }
            var drawn=new ArrayList<>(open.values());
            for(var m:drawn)raised.put(m,m.plan.layout());
            if(motion!=null&&!open.containsKey(motion.mount.root))drawn.add(motion.mount);
            visible=List.copyOf(drawn);
            return;
        }
        var list=tag.getList("WingPlans",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(list.size(),LIMIT);i++){
            var t=list.getCompound(i);
            var m=unpack(t);
            if(m==null || designs.containsKey(m.root))continue;
            designs.put(m.root,m.plan);
            if(t.getBoolean("Open"))open.put(m.root,m);
        }
    }

    private static boolean here(Drive d,ServerPlayer p,LoadedServerShip ship,BlockPos pos,Direction face) {
        var w=p.serverLevel();
        if(ship==null || !p.isAlive() || !d.ownedBy(p) || !p.mayBuild() || !d.docked() || d.slide.out() || d.terrace.out() || !ship.isStatic()
            || d.getLevel()!=w || d.isRemoved() || !w.hasChunkAt(pos) || !Gangway.Span.inReach(pos.subtract(d.getBlockPos()))
            || VSGameUtilsKt.getLoadedShipManagingPos(w,pos)!=ship) return false;
        var state=w.getBlockState(pos);
        return state.is(Wayfarer.SPINDLE) && state.getValue(DeckMount.FACING)==face;
    }
    private static boolean near(ServerPlayer p,LoadedServerShip ship,BlockPos pos) {
        var v=ship.getShipToWorld().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5));
        return p.distanceToSqr(v.x,v.y,v.z)<=36;
    }

    void use(Drive d,ServerPlayer p,BlockPos pos,Direction face,boolean editor) {
        var w=p.serverLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
        if(!here(d,p,ship,pos,face)||!near(p,ship,pos)) {
            d.say(p,"请由基地主人停稳自建基地，退出潜航并靠近枢轴");return;
        }
        if(moving()||d.bridge.moving()||d.patio.moving()){d.say(p,"请等甲板部件锁定");return;}
        var root=pos.subtract(d.getBlockPos());
        edit=null;
        if(open.containsKey(root)) {
            if(editor)d.say(p,"请先收起这片折翼再改图");
            else stow(d,p,ship,open.get(root));
            return;
        }
        if(!designs.containsKey(root) && designs.size()>=LIMIT) {
            designs.keySet().removeIf(r->{
                var at=d.getBlockPos().offset(r);
                return !open.containsKey(r) && w.hasChunkAt(at) && !w.getBlockState(at).is(Wayfarer.SPINDLE);
            });
            if(designs.size()>=LIMIT){d.say(p,"本船已记录 16 处枢轴，移除闲置枢轴后再试");return;}
        }
        var plan=design(root);
        if(editor) {
            edit=new Edit(root,face,w.random.nextLong(),w.getGameTime()+12000);
            var buf=PacketByteBufs.create();
            buf.writeBlockPos(d.getBlockPos()).writeLong(edit.ticket).writeBytes(plan.encode());
            buf.writeBytes(survey(p,ship,pos,face));
            ServerPlayNetworking.send(p,Wayfarer.WING_EDIT,buf);
        } else {
            var m=new Mount(root,face,plan);
            String issue=check(d,p,ship,m,true);
            if(issue!=null){d.say(p,issue);return;}
            designs.put(root,plan);
            begin(d,ship,m,true);
            d.say(p,"折翼展开中  ·  锁定后再踏上");
        }
    }

    // A bounded snapshot for instant feedback while editing. Live deployment also
    // checks entities and nearby ships and revalidates at the joints and at lock.
    private static byte[] survey(ServerPlayer p,LoadedServerShip ship,BlockPos pos,Direction face) {
        var w=p.serverLevel();
        byte[] mask=new byte[WingPlan.CELLS];
        for(int z=1;z<=WingPlan.SIZE;z++)for(int x=-WingPlan.MID;x<=WingPlan.MID;x++){
            var b=Parlor.cell(pos,face,x,z);
            int slot=WingPlan.column(x,z);
            if(!w.hasChunkAt(b)||VSGameUtilsKt.getLoadedShipManagingPos(w,b)!=ship){mask[slot]=-1;continue;}
            for(int y=0;y<8;y++) {
                var at=b.above(y);
                if(w.isOutsideBuildHeight(at)||!w.isEmptyBlock(at)
                    ||DeckMount.terrain(p,DeckMount.footprint(ship,at,y==0?.8125:0,1))!=null)
                    mask[slot]|=(byte)(1<<y);
            }
        }
        return mask;
    }

    void save(Drive d,ServerPlayer p,long ticket,WingPlan plan) {
        var pending=edit;
        if(pending==null||ticket!=pending.ticket||!d.ownedBy(p))return;
        edit=null;
        var w=p.serverLevel();
        var pos=d.getBlockPos().offset(pending.root);
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
        if(plan==null||plan.issue()!=null||moving()||w.getGameTime()>pending.expires
                || !here(d,p,ship,pos,pending.face)||!near(p,ship,pos)||open.containsKey(pending.root)){
            d.say(p,"未写入  ·  请停稳并靠近原枢轴重新改图");return;
        }
        designs.put(pending.root,plan);
        d.setChanged();
        var issue=check(d,p,ship,new Mount(pending.root,pending.face,plan),true);
        d.say(p,issue==null?"折翼图已保存  ·  空手右击试展":"已存图，暂不能展开  ·  "+issue);
    }

    static String check(Drive d,ServerPlayer p,LoadedServerShip ship,Mount m,boolean deploy) {
        var w=p.serverLevel();
        var pos=d.getBlockPos().offset(m.root);
        if(deploy && !here(d,p,ship,pos,m.face))return "枢轴或驾驶状态已变化";
        var expected=new HashMap<BlockPos,BlockState>();
        if(!deploy)for(var tile:m.plan.layout())expected.put(tile.pos(pos,m.face),WingPanel.state(tile,m.face));
        for(var c:m.plan.envelope()){
            var base=Parlor.cell(pos,m.face,c.x(),c.depth());
            var loc="  ·  "+Parlor.location(c.x(),c.depth());
            if(!w.hasChunkAt(base)||w.isOutsideBuildHeight(base.above(c.max()))
                    ||VSGameUtilsKt.getLoadedShipManagingPos(w,base)!=ship)return "超出本船已加载范围"+loc;
            for(int y=c.min();y<=c.max();y++) {
                var at=base.above(y);
                var s=w.getBlockState(at);
                if(!s.isAir() && s!=expected.get(at))
                    return (deploy?"折翼路径受阻":"请移走新增方块")+loc+"  第 "+(y+1)+" 层";
            }
            String issue=DeckMount.outside(p,ship,base,deploy,"折翼范围内有人或物品",
                c.min()==0?.8125:c.min(),c.max()+1.0);
            if(issue!=null)return issue+loc;
        }
        return null;
    }

    private boolean change(Drive d,Mount m,boolean deploy) {
        var w=(ServerLevel)d.getLevel();
        var pos=d.getBlockPos().offset(m.root);
        var list=new ArrayList<Balcony.Panel>();
        for(var tile:m.plan.layout())list.add(new Balcony.Panel(tile.pos(pos,m.face),WingPanel.state(tile,m.face)));
        boolean ok=Balcony.placePanels(w,list,deploy);
        if(ok?deploy:list.stream().anyMatch(b->w.getBlockState(b.pos())==b.state()))open.put(m.root,m);
        else open.remove(m.root);
        d.setChanged();
        return ok;
    }

    void sample(Drive d,ServerPlayer p,BlockPos pos) {
        var w=p.serverLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
        if(ship==null||!near(p,ship,pos)||moving()||!d.ownedBy(p)||!p.mayBuild()||
            !w.hasChunkAt(pos)||VSGameUtilsKt.getLoadedShipManagingPos(w,pos)!=ship)return;
        var item=p.getOffhandItem();
        int ink=0;
        for(int i=0;i<Loft.STOCK.size();i++)if(item.is(Loft.STOCK.get(i).asItem())){
            ink=i<8?1:i<13?3:i<16?5:i>=22?2:4;break;
        }
        if(ink==0){d.say(p,"副手拿木板、切制铜块、玻璃、砖石或灯作样本");return;}
        for(var mount:open.values()){
            var root=d.getBlockPos().offset(mount.root);
            if(!here(d,p,ship,root,mount.face))continue;
            for(var tile:mount.plan.layout()){
                if(!tile.pos(root,mount.face).equals(pos))continue;
                var expected=WingPanel.state(tile,mount.face);
                if(w.getBlockState(pos)!=expected||tile.ink()==ink)return;
                var next=mount.plan.paint(tile.x()+WingPlan.MID,tile.row(),ink);
                if(!w.setBlock(pos,expected.setValue(WingPanel.INK,ink),net.minecraft.world.level.block.Block.UPDATE_CLIENTS))return;
                designs.put(mount.root,next);
                open.put(mount.root,new Mount(mount.root,mount.face,next));
                d.syncHull();
                d.say(p,"折翼图已同步  ·  第 "+(tile.row()+1)+" 排");
                return;
            }
        }
    }
    void stowLast(Drive d,ServerPlayer p,LoadedServerShip ship) {
        Mount last=null;
        for(var m:open.values())last=m;
        if(last!=null)stow(d,p,ship,last);
    }
    private void stow(Drive d,ServerPlayer p,LoadedServerShip ship,Mount m) {
        if(moving()||!p.mayBuild()||!ship.isStatic()||!d.docked()||d.bridge.moving()||d.patio.moving())return;
        var issue=check(d,p,ship,m,false);
        if(issue!=null){d.say(p,issue);return;}
        if(!change(d,m,false)){d.say(p,"折翼未能收起，请检查面板");return;}
        begin(d,ship,m,false);
    }

    private void begin(Drive d,LoadedServerShip ship,Mount m,boolean deploy) {
        motion=new Stroke(m,deploy,d.getLevel().getGameTime());
        sound(d,ship,deploy?SoundEvents.PISTON_EXTEND:SoundEvents.PISTON_CONTRACT,deploy?.85f:.67f);
        d.syncHull();
    }
    private void sound(Drive d,LoadedServerShip ship,SoundEvent sound,float pitch) {
        var pos=d.getBlockPos().offset(motion.mount.root);
        var v=ship.getShipToWorld().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5));
        d.getLevel().playSound(null,v.x,v.y,v.z,sound,SoundSource.BLOCKS,.35f,pitch);
    }
    void tick(Drive d,ServerLevel w,LoadedServerShip ship,ServerPlayer owner) {
        if(motion==null)return;
        var m=motion.mount;
        int elapsed=(int)(w.getGameTime()-motion.start);
        int total=m.plan.ticks();
        boolean done=elapsed>=total;
        int position=motion.deploy?elapsed:total-elapsed;
        boolean seam=position>0 && position<total && (position==m.plan.begins(1)||position==m.plan.begins(2));
        String issue=null;
        if(motion.deploy) {
            if(owner==null)issue="基地主人已离船";
            else if(done||seam)issue=check(d,owner,ship,m,true);
        }
        if(!done && issue==null) {
            if(seam)sound(d,ship,SoundEvents.WOODEN_TRAPDOOR_OPEN,1.08f);
            return;
        }
        if(issue!=null&&motion.deploy&&elapsed>0){
            // No tiles have been committed yet. Retrace the exact hinge
            // sequence up to this seam, including a veto at the final latch.
            motion=new Stroke(m,false,w.getGameTime()-total+Math.min(elapsed,total));
            sound(d,ship,Wayfarer.BRAKE,1.14f);
            if(owner!=null)d.say(owner,issue+" · 折翼正在退回");
            d.syncHull();
            return;
        }
        if(issue==null && motion.deploy && !change(d,m,true))issue="面板落位失败，请检查空间";
        sound(d,ship,issue==null?SoundEvents.IRON_TRAPDOOR_CLOSE:SoundEvents.PISTON_CONTRACT,issue==null?1.2f:.58f);
        if(owner!=null)d.say(owner,issue!=null?issue:motion.deploy?"折翼已锁定":open.isEmpty()?"折翼已收起":"已收一翼  ·  还有 "+open.size()+" 翼");
        motion=null;d.syncHull();
    }
}
