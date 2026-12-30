package dev.mispla.wayfarer;

import com.mojang.blaze3d.platform.Lighting;
import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static dev.mispla.wayfarer.Instruments.*;

final class LoftDesk extends Screen {
    private static final String[] TOOLS={"添建","换材","拆除","取样","框选","粘贴"};
    private static final int[] ICONS={1,2,3,4,8,9};
    private static final String[] GROUP={"木作","窗灯","石材","书房","起居","陈设"};
    SlidePlan saved;
    private SlideBench rail;
    final RigPreview rigs;
    private static final int DRIVES=Loft.SLOTS-Loft.RIG;
    private int modeStart(){return paletteX+DRIVES*slot+2;}
    private int modeWidth(){return Math.min(35,(x+w-55-modeStart())/4);}
    private boolean mechanical(){return material>=Loft.RIG;}
    private final Shipyard yard;
    final Loft draft;
    private final long ticket;
    private final boolean aboard;
    private DockView camera=new DockView();
    private final ItemStack[] swatches=java.util.stream.IntStream.range(0,Loft.SLOTS).mapToObj(i->new ItemStack(Loft.sample(i))).toArray(ItemStack[]::new);
    private final Brass.Key[] tools=new Brass.Key[TOOLS.length];
    private Brass.Key undo,redo,mirror,commit,up,down;
    private final Map<BlockPos,BlockState> clip=new LinkedHashMap<>();
    private BlockPos corner,moveFrom;
    private Brass.Key move,turn;
    private boolean relocating;
    private int x,y,w,h,l,r,t,b,paletteX,paletteY,slot,tool,material=9,cut;
    private float panX,panY,zoom=1;
    private int drag=-1;
    private boolean mirrored,review;
    private long until,discardUntil;
    private String message,problem,hover;
    private Matrix4f frame;
    Hull.Blueprint bounds;
    private int[] bill;
    private int repeat=-1;
    private final BlockState[] samples=java.util.stream.IntStream.range(0,Loft.SLOTS)
        .mapToObj(i->Loft.sample(i).defaultBlockState()).toArray(BlockState[]::new);
    private BlockState selectedState(){return samples[material];}
    private String swatchName(int index){
        String label=swatches[index].getHoverName().getString();
        var state=samples[index];
        if(state.getBlock() instanceof RigSocket socket)label=socket.kind.title;
        if(state.hasProperty(RigSocket.LINK))label+=" · "+RigSocket.link(state).title;
        if(state.hasProperty(Interior.FRONT))
            label+=" · 朝"+switch(state.getValue(Interior.FRONT)){case EAST->"东";case WEST->"西";case NORTH->"北";default->"南";};
        if(state.hasProperty(Interior.LIGHT))
            label+=switch(state.getValue(Interior.LIGHT)){case 2->" · 阅读";case 1->" · 夜灯";default->" · 熄灯";};
        if(state.hasProperty(Furniture.FOLDED))label+=state.getValue(Furniture.FOLDED)?" · 收起":" · 展开";
        return label;
    }
    private String gestures(int index){
        var s=samples[index];
        String hint=s.hasProperty(Interior.FRONT)?"  再点转向":"";
        if(s.hasProperty(Interior.LIGHT))hint+=hint.isEmpty()?"  再点调光":"  右键调光";
        if(s.getBlock() instanceof RigSocket socket)
            return hint+"  ·  "+switch(socket.kind){
                case FAN -> "背靠切制铜块可装长桨";
                case DUCT -> "任意外墙 · 飞行时转平开百叶";
                case WALK -> "龙骨两侧 · 交替迈步，收腿护舷";
                case FOIL -> "右键换联动 · 两侧配对抬升";
                default -> "龙骨层朝左或右";
            };
        if(s.hasProperty(Furniture.FOLDED))hint+="  右键开合";
        return hint;
    }
    private void choose(int n,boolean secondary){
        cancelMove();
        var s=samples[n];
        if(n==repeat||secondary){
            if(secondary&&s.hasProperty(RigSocket.LINK))s=s.cycle(RigSocket.LINK);
            else if(s.getBlock() instanceof RigSocket&&(!secondary||!s.hasProperty(Interior.LIGHT)))s=RigSocket.turn(s);
            else if(secondary&&s.hasProperty(Furniture.FOLDED))s=s.cycle(Furniture.FOLDED);
            else if(s.hasProperty(Interior.LIGHT)&&(secondary||!s.hasProperty(Interior.FRONT)))
                s=s.setValue(Interior.LIGHT,(s.getValue(Interior.LIGHT)+2)%3);
            else if(s.hasProperty(Interior.FRONT))s=s.setValue(Interior.FRONT,s.getValue(Interior.FRONT).getClockWise());
        }
        samples[n]=s;
        material=repeat=n;
        if(tool>1)select(1);
    }
    private Loft.Quote quote;

    LoftDesk(Shipyard yard,Hull.Blueprint hull,boolean aboard,long ticket) {
        super(Component.literal("基地蓝图"));
        this.yard=yard;this.aboard=aboard;this.ticket=ticket;
        draft=new Loft(hull.blocks());
        rigs=new RigPreview(aboard);
        rigs.refresh(draft.model);
        if(rigs.installation!=null)problem=rigs.installation.message();
        bounds=hull;cut=hull.high().getY();
        camera.turn(33,27,0);camera.update(500);
        bill=draft.bill();
    }
    public boolean isPauseScreen(){return false;}
    Brass.Key key(int a,int z,int width,int height,String name,Runnable action){
        return addRenderableWidget(new Brass.Key(a,z,width,height,name,action));
    }
    private Brass.Key stamp(int a,int z,int icon,String name,Runnable action){
        var k=key(a,z,20,19,name,action);k.icon=icon;return k;
    }
    private void reset(){
        proof=null;camera.turn(33,27,Util.getMillis());zoom=1;panX=panY=0;cut=bounds.high().getY();controls();
    }
    private void controls(){
        if(review||up==null)return;
        up.active=cut<bounds.high().getY();down.active=cut>bounds.low().getY();
        if(rail!=null||commit==null)return;
        for(int i=0;i<tools.length;i++)tools[i].selected=tool==i;
        tools[5].active=!clip.isEmpty();
        undo.active=draft.hasHistory(false);redo.active=draft.hasHistory(true);
        mirror.selected=mirrored;commit.active=problem==null&&!draft.changes().isEmpty();
    }
    void rebuild(){drag=-1;rebuildWidgets();}
    void leaveRail(){rail=null;rebuild();}
    private void openRail(){
        if(!draft.changes().isEmpty()){warn("请先施工或撤销改动，再为实船设定滑轨");return;}
        cancelMove();corner=null;rail=new SlideBench(this,ticket);rebuild();
    }
    private void cancelMove(){
        relocating=false;moveFrom=null;
        if(move!=null)move.selected=false;
    }
    private void select(int i){cancelMove();tool=i;corner=null;until=0;controls();}
    private void change(int delta){
        proof=null;
        cut=Mth.clamp(cut+delta,bounds.low().getY(),bounds.high().getY());
        controls();
    }
    private void review(boolean on){
        review=on;drag=-1;
        if(on)quote=minecraft.player.isCreative()?null:draft.quote(minecraft.player.getInventory().items);
        rebuildWidgets();
    }
    // One short-lived local sketch. It owns no work order and cannot
    // submit anything. A new server survey must match the site first.
    private record Sketch(java.lang.ref.WeakReference<net.minecraft.client.multiplayer.ClientLevel> world,
                          BlockPos root,boolean aboard,Loft draft,long until){}
    private static Sketch sketch;
    private BlockPos root;
    private boolean night;
    private Lamplight.Proof proof;
    private Brass.Key lantern;
    private Joinery film;
    private boolean waiting,closedOrder,success,rejected;
    void site(net.minecraft.client.multiplayer.ClientLevel world,BlockPos at,boolean reopen){
        root=at;
        if(sketch!=null&&(sketch.world.get()!=world||Util.getMillis()>sketch.until))sketch=null;
        if(reopen&&sketch!=null&&sketch.root.equals(at)&&sketch.aboard==aboard){
            restore(sketch.draft,"返回工位");
            sketch=null;
        }
    }
    @Override public void onClose(){
        if((waiting||rejected)&&!success&&root!=null&&!draft.changes().isEmpty())
            sketch=new Sketch(new java.lang.ref.WeakReference<>(minecraft.level),root,aboard,draft,Util.getMillis()+120000);
        super.onClose();
    }
    private void restore(Loft prior,String reason){
        var clash=draft.recover(prior);
        refresh();
        rejected=true;
        warn(reason+"  ·  留稿 "+draft.changes().size()+" 格"+
            (clash==null?"":"  ·  略过冲突 "+clash.toShortString()));
        until+=4200;
    }
    boolean awaiting(Long id){return id!=null&&ticket==id&&waiting&&!closedOrder;}
    void unavailable(boolean applied,String why){
        closedOrder=true;success=applied;
        message=(applied?"已施工，请重新测绘":"未施工")+"  ·  "+why;
    }
    void resume(LoftDesk old,boolean applied,String why){
        camera=old.camera;panX=old.panX;panY=old.panY;zoom=old.zoom;
        night=old.night;material=old.material;tool=old.tool;mirrored=old.mirrored;
        System.arraycopy(old.samples,0,samples,0,samples.length);
        clip.putAll(old.clip);
        if(old.cut!=old.bounds.high().getY())cut=Mth.clamp(old.cut,bounds.low().getY(),bounds.high().getY());
        if(!applied){
            restore(old.draft,"未施工  ·  "+why);
        }else if(old.draft.changes().entrySet().stream().allMatch(e->draft.original(e.getKey())==e.getValue())){
            film=new Joinery(old.draft,this);
        }else warn("已施工，复测有变化  ·  请检查实物");
    }
    private void finish(){
        if(film==null)return;
        int n=film.count();
        film=null;
        rebuild();
        message="施工完成  ·  "+n+" 格  ·  可继续修改或检查与"+(aboard?"整备":"装配");
        success=true;until=Util.getMillis()+3600;
    }
    private void send(){
        if(waiting||!review)return;
        if(problem!=null||draft.changes().isEmpty()||quote!=null&&quote.fault()!=null)return;
        var buf=PacketByteBufs.create();
        buf.writeBoolean(aboard).writeLong(ticket);
        Loft.write(buf,draft.changes());
        ClientPlayNetworking.send(Wayfarer.BUILD,buf);
        waiting=true;review=false;rebuild();
    }
    private int sheetWidth(){return Math.min(w-24,java.util.Arrays.stream(bill).filter(n->n!=0).count()>24?480:332);}
    private int sheetHeight(){return Math.min(h-14,java.util.Arrays.stream(bill).filter(n->n!=0).count()>24?256:216);}
    protected void init(){
        w=Math.min(650,width-12);h=Math.min(420,height-12);
        x=(width-w)/2;y=(height-h)/2;
        l=x+36;r=x+w-34;t=y+29;b=y+h-63;
        slot=Math.min(26,(w-120)/8);paletteX=x+(w-8*slot)/2;paletteY=b+6;
        if(mechanical()){
            slot=Math.min(26,(w-214)/DRIVES);
            paletteX=x+Math.max(56,(w-DRIVES*slot-138)/2);
        }
        if(waiting)return;
        if(film!=null){
            key(x+w-72,b+5,58,18,"略过",this::finish).accent=GOLD;
            return;
        }
        if(review){
            int sx=(width-sheetWidth())/2,sy=(height+sheetHeight())/2;
            key(sx+10,sy-26,62,18,"再改改",()->review(false));
            var k=key(sx+sheetWidth()-86,sy-26,76,18,"确认施工",this::send);
            k.accent=GOLD;k.active=quote==null||quote.fault()==null;
            return;
        }
        up=key(r+6,t+2,19,16,"+",()->change(1));
        down=key(r+6,t+42,19,16,"−",()->change(-1));
        key(r+4,b-40,23,17,"俯",()->camera.turn(0,90,Util.getMillis()));
        key(r+4,b-19,23,17,"全",this::reset);
        if(rail!=null){rail.init(x,y,w,h);controls();return;}
        int end=x+w-9;
        if(aboard)key(end-195,y+5,40,17,"滑轨",this::openRail).accent=GOLD;
        var gear=key(end-(aboard?238:195),y+5,40,17,mechanical()?"建材":"机械",()->{
            material=mechanical()?0:Loft.RIG;repeat=-1;
            if(mechanical()||tool>1)select(1);
            rebuildWidgets();
        });
        gear.accent=mechanical()?FOAM:GOLD;
        lantern=null;
        if(!mechanical()){
            cancelMove();
            lantern=key(r+2,b-61,29,17,night?"白昼":"试灯",()->{night=!night;rebuild();});
            lantern.accent=night?FOAM:GOLD;
        }
        if(mechanical()){
            move=key(r+2,(t+b)/2-3,29,16,"挪位",()->{
                if(relocating)cancelMove();
                else {select(1);relocating=true;move.selected=true;}
            });
            move.selected=relocating;
            turn=key(r+2,(t+b)/2+15,29,16,"试转",()->{
                var alt=rigs.alternative();
                if(alt==null||mirrored)return;
                stage(Map.of(rigs.pivot(),alt));
                rigs.target(rigs.form,draft.model);
            });
            turn.accent=GOLD;
            int a=modeStart(),step=modeWidth();
            for(var mode:Hull.Mode.values()){
                var k=key(a+step*mode.ordinal(),paletteY+2,step-1,19,mode.title,()->{
                    rigs.target(mode,draft.model);rebuildWidgets();
                });
                k.selected=rigs.form==mode;
                k.accent=k.selected?GOLD:FOAM;
            }
        }
        undo=stamp(end-152,y+4,5,"撤销",()->history(false));
        redo=stamp(end-130,y+4,6,"重做",()->history(true));
        mirror=stamp(end-108,y+4,7,"左右镜像",()->{cancelMove();mirrored=!mirrored;controls();});
        key(end-83,y+5,80,17,"检查与"+(aboard?"整备":"装配"),()->{
            if(draft.changes().isEmpty())minecraft.setScreen(yard);
            else warn("请先施工，或撤销改动再返回");
        });
        int step=Math.min(25,(b-t)/TOOLS.length);
        for(int i=0;i<TOOLS.length;i++){
            int k=i;
            tools[i]=stamp(x+9,t+2+i*step,ICONS[i],TOOLS[i],()->select(k));
        }
        if(paletteX-x>=106){
            for(int i=0;i<GROUP.length;i++){
                int page=i;
                var tab=key(x+9+i%3*31,paletteY-2+i/3*14,30,13,GROUP[i],()->{
                    material=page*8;repeat=-1;rebuildWidgets();
                });
                if(page==material/8){tab.accent=GOLD;tab.selected=true;}
            }
        }else key(x+10,paletteY+2,42,19,mechanical()?"木作":GROUP[material/8]+" ›",()->{
            material=mechanical()?0:((material/8+1)%GROUP.length)*8;repeat=-1;rebuildWidgets();
        });
        key(end-43,paletteY+2,40,19,"清稿",()->{
            if(draft.changes().isEmpty())return;
            var edits=new LinkedHashMap<BlockPos,BlockState>();
            draft.changes().keySet().forEach(pos->edits.put(pos,draft.original(pos)));
            stage(edits);
        });
        commit=key(end-70,y+h-26,68,18,"核对用料",()->review(true));commit.accent=GOLD;controls();
    }
    private void warn(String msg){success=false;message=msg;until=Util.getMillis()+2700;}
    private void history(boolean forward){cancelMove();draft.history(forward);refresh();}
    private void refresh(){
        proof=null;
        rigs.refresh(draft.model);
        problem=draft.problem();
        if(problem==null&&rigs.installation!=null)problem=rigs.installation.message();
        bill=draft.bill();until=discardUntil=0;
        int old=bounds.high().getY();
        var box=net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(BlockPos.ZERO,BlockPos.ZERO);
        draft.model.keySet().forEach(box::encapsulate);
        bounds=new Hull.Blueprint(draft.model,new BlockPos(box.minX(),box.minY(),box.minZ()),
            new BlockPos(box.maxX(),box.maxY(),box.maxZ()));
        cut=Mth.clamp(cut==old?bounds.high().getY():cut,bounds.low().getY(),bounds.high().getY());
        controls();
    }
    private void stage(Map<BlockPos,BlockState> change){
        cancelMove();
        String issue=draft.stage(change);
        if(issue!=null)warn(issue);else refresh();
    }
    private boolean inside(double u,double v){return u>=l&&u<r&&v>=t&&v<b;}
    BlockPick pick(double u,double v){
        return frame==null||!inside(u,v)?null:BlockPick.find(frame,draft.model.keySet(),cut,u,v);
    }
    private int swatch(double u,double v){
        if(u<paletteX||u>=paletteX+slot*(mechanical()?DRIVES:8)||v<paletteY||v>=paletteY+slot)return -1;
        return material/8*8+(int)(u-paletteX)/slot;
    }
    private void copy(BlockPos at){
        if(corner==null){corner=at;return;}
        var found=new LinkedHashMap<BlockPos,BlockState>();
        var region=net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(corner,at);
        for(var entry:draft.model.entrySet()){
            var p=entry.getKey();
            if(!region.isInside(p))continue;
            var state=entry.getValue();
            if(Loft.code(state)<1){warn("框选仅支持材料栏中的方块");corner=null;return;}
            found.put(p.immutable().subtract(corner),state);
            if(found.size()>Loft.LIMIT){warn("请缩小框选范围");corner=null;return;}
        }
        clip.clear();clip.putAll(found);select(5);
    }
    private void edit(BlockPick hit,int action){
        if(hit==null)return;
        var at=hit.at();
        if(action==3){
            int n=Loft.code(draft.model.get(at));
            if(n<1){warn("这类部件需要手动安装");return;}
            material=Loft.slot(n);repeat=material;
            samples[material]=draft.model.get(at);
            select(1);rebuildWidgets();return;
        }
        if(action==4){copy(at);return;}
        var target=action==0||action==5?at.relative(hit.side()):at;
        var edits=new LinkedHashMap<BlockPos,BlockState>();
        if(relocating){
            var current=draft.model.get(at);
            if(moveFrom==null){
                if(!(current.getBlock() instanceof RigSocket)){warn("先点一座机械，再点要与它对调的方块");return;}
                moveFrom=at;until=0;return;
            }
            if(moveFrom.equals(at)){cancelMove();return;}
            var socket=draft.model.get(moveFrom);
            if(Loft.code(current)<1){warn("请选能用蓝图拆换的材料");return;}
            if(Integer.signum(moveFrom.getX())*Integer.signum(at.getX())<0){
                var across=net.minecraft.world.level.block.Mirror.FRONT_BACK;
                socket=socket.mirror(across);
                if(current.getBlock() instanceof RigSocket)current=current.mirror(across);
            }
            edits.put(moveFrom,current);edits.put(at,socket);
            cancelMove();
        }else if(action==5){
            if(clip.isEmpty())return;
            clip.forEach((offset,state)->edits.put(target.offset(offset),state));
        }else edits.put(target,action==2?Loft.EMPTY:selectedState());
        if(mirrored)for(var e:new ArrayList<>(edits.entrySet())){
            var a=e.getKey();
            var opposite=new BlockPos(-a.getX(),a.getY(),a.getZ());
            if(opposite.equals(a))continue;
            var reflected=e.getValue().mirror(net.minecraft.world.level.block.Mirror.FRONT_BACK);
            var prev=edits.putIfAbsent(opposite,reflected);
            if(prev!=null&&prev!=reflected){warn("镜像在中线重叠");return;}
        }
        if((action==0||action==5)&&edits.keySet().stream().anyMatch(draft.model::containsKey)){
            warn("这里已有方块，换材请用铅笔");return;
        }
        stage(edits);
        if(draft.model.containsKey(target)){proof=null;cut=Math.max(cut,target.getY());controls();}
    }
    public boolean mouseClicked(double u,double v,int btn){
        if(waiting)return true;
        if(film!=null)return super.mouseClicked(u,v,btn);
        if(review)return super.mouseClicked(u,v,btn);
        if(rail!=null&&btn==0&&rail.press(u,v))return true;
        int n=rail==null?swatch(u,v):-1;
        if(n>=0){choose(n,btn==1);return true;}
        if(inside(u,v)){
            if(btn==1||btn==0&&hasShiftDown())drag=btn;
            else if(rail!=null)rail.click(pick(u,v));
            else edit(pick(u,v),btn==2?3:tool);
            return true;
        }
        return super.mouseClicked(u,v,btn);
    }
    public boolean mouseDragged(double u,double v,int btn,double dx,double dy){
        if(waiting||film!=null)return true;
        if(rail!=null&&btn==0&&rail.drag(u))return true;
        if(!review&&drag==btn){
            if(btn==0||hasShiftDown()){
                panX=Mth.clamp(panX+(float)dx,-w*zoom,w*zoom);panY=Mth.clamp(panY+(float)dy,-h*zoom,h*zoom);
            }else camera.drag(dx,dy);
            return true;
        }
        return super.mouseDragged(u,v,btn,dx,dy);
    }
    public boolean mouseReleased(double u,double v,int btn){
        if(rail!=null)rail.release();
        drag=-1;return super.mouseReleased(u,v,btn);
    }
    public boolean mouseScrolled(double u,double v,double n){
        if(waiting||film!=null)return true;
        if(review||!inside(u,v))return super.mouseScrolled(u,v,n);
        if(hasShiftDown()){change(n>0?1:-1);return true;}
        float old=zoom;
        float span=Math.max(bounds.spanX(),Math.max(bounds.spanZ(),bounds.high().getY()-bounds.low().getY()+1));
        zoom=Mth.clamp(zoom*(float)Math.pow(1.15,n),.6f,Math.max(5,span*.24f));
        float dx=(float)(u-(l+r)*.5),dy=(float)(v-(t+b)*.5);
        panX=dx-(dx-panX)*zoom/old;panY=dy-(dy-panY)*zoom/old;return true;
    }
    public boolean keyPressed(int k,int sc,int mod){
        if(film!=null){if(k==256)onClose();else if(k==32||k==257)finish();return true;}
        if(waiting){if(k==256)onClose();return true;}
        if(rail!=null){if(k==256){leaveRail();return true;}return super.keyPressed(k,sc,mod);}
        if(!review&&hasControlDown()&&(k==90||k==89)){history(k==89||hasShiftDown());return true;}
        if(k==256&&review){review(false);return true;}
        if(k==256&&relocating){cancelMove();return true;}
        if(k==256&&corner!=null){corner=null;return true;}
        if(k==256&&!draft.changes().isEmpty()&&Util.getMillis()>discardUntil){
            discardUntil=Util.getMillis()+2600;
            warn(rejected?"再按 Esc 离开，2 分钟内回到这里可续稿":"图纸尚未施工，再按一次 Esc 放弃");
            return true;
        }
        return super.keyPressed(k,sc,mod);
    }
    static void line(GuiGraphics g,Vector3f a,Vector3f b,int rgb) {
        float u=b.x-a.x,v=b.y-a.y;
        int count=Math.max(1,(int)Math.ceil(Math.max(Math.abs(u),Math.abs(v))));
        for(int i=0;i<=count;i++){
            int px=Math.round(a.x+u*i/count),py=Math.round(a.y+v*i/count);
            g.fill(px,py,px+1,py+1,rgb);
        }
    }
    // Trace the exact selected face. For an addition, project a second rim one block out.
    private void trace(GuiGraphics g,BlockPick hit){
        var at=hit.at();var d=hit.side();
        boolean add=tool==0||tool==5;
        int color=tool==2||add&&(!Loft.fits(at.relative(d))||draft.model.containsKey(at.relative(d)))?ALERT:GOLD;
        var u=d.getAxis()==Direction.Axis.X?Direction.SOUTH:Direction.EAST;
        var v=d.getAxis()==Direction.Axis.Y?Direction.SOUTH:Direction.UP;
        var ring=new Vector3f[4];
        for(int layer=0;layer<=(add?1:0);layer++){
            for(int i=0;i<4;i++){
                float a=(i==0||i==3)?-.5f:.5f,b=i<2?-.5f:.5f;
                var point=frame.transformPosition(at.getX()+.5f+d.getStepX()*(.5f+layer)+a*u.getStepX()+b*v.getStepX(),
                    at.getY()+.5f+d.getStepY()*(.5f+layer)+b*v.getStepY(),
                    at.getZ()+.5f+d.getStepZ()*(.5f+layer)+a*u.getStepZ()+b*v.getStepZ(),new Vector3f());
                if(layer>0)line(g,ring[i],point,color&0x88ffffff);
                ring[i]=point;
            }
            for(int i=0;i<4;i++)line(g,ring[i],ring[(i+1)%4],layer==0?color:color&0xccffffff);
        }
    }
    private void scene(GuiGraphics g,int mx,int my) {
        Brass.chart(g,l,t,r-l,b-t);
        g.flush();g.enableScissor(l,t,r,b);
        var pose=g.pose();pose.pushPose();
        pose.translate((l+r)*.5+panX,(t+b)*.5+panY,165);
        camera.update(Util.getMillis());
        boolean show=rail!=null||mechanical()||review;
        var view=rail==null?bounds:rail.view();
        if(show)view=rigs.view(view);
        camera.apply(pose,view,show&&cut==bounds.high().getY()?view.high().getY():cut,null,r-l,b-t,zoom);
        // Compress depth only. Very close zoom must not clip the bow or cover controls.
        var matrix=pose.last().pose();
        matrix.m02(matrix.m02()*.12f).m12(matrix.m12()*.12f).m22(matrix.m22()*.12f).m32(165+(matrix.m32()-165)*.12f);
        frame=new Matrix4f(matrix);
        Lighting.setupFor3DItems();
        boolean twilight=night&&!show&&!waiting;
        if(twilight)com.mojang.blaze3d.systems.RenderSystem.setShaderColor(.43f,.52f,.65f,1);
        for(var e:draft.model.entrySet()){
            var pos=e.getKey();if(pos.getY()>cut)continue;
            pose.pushPose();pose.translate(pos.getX(),pos.getY(),pos.getZ());
            if(rail!=null){
                float lift=rail.lift(pos);
                if(lift>0){
                    pose.pushPose();pose.translate(0,lift-1,0);
                    FurnitureRenderer.display(Wayfarer.RISER.defaultBlockState(),pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
                rail.transform(pos,g);
            }
            FurnitureRenderer.display(e.getValue(),pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        if(show)rigs.draw(g,cut,rail!=null);
        g.flush();pose.popPose();
        if(twilight){
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1,1,1,1);
            if(proof==null)proof=new Lamplight.Proof(draft.model,draft.changes().keySet(),cut,false);
            proof.draw(frame,1);
        }
        pose.pushPose();pose.translate(0,0,384);
        if(mechanical()&&rail==null)rigs.mark(g,frame,cut);
        for(var e:draft.changes().entrySet()){
            var pos=e.getKey();if(pos.getY()>cut)continue;
            var dot=frame.transformPosition(pos.getX()+.5f,pos.getY()+.7f,pos.getZ()+.5f,new Vector3f());
            int a=Math.round(dot.x),z=Math.round(dot.y);
            g.fill(a-2,z-2,a+2,z+2,INK);
            g.fill(a-1,z-1,a+1,z+1,e.getValue()==Loft.EMPTY?ALERT:FOAM);
        }
        if(rail!=null){
            rail.overlay(g,frame,rail.picking()?pick(mx,my):null,cut);
            g.flush();pose.popPose();g.disableScissor();return;
        }
        if(moveFrom!=null)DockView.mark(g,frame,moveFrom,GOLD);
        if(corner!=null)DockView.mark(g,frame,corner,GOLD);
        var hit=review||waiting?null:pick(mx,my);
        if(hit!=null){
            var at=hit.at();
            var side=hit.side();
            trace(g,hit);
            if(mechanical())rigs.outline(g,frame,at);
            String name=draft.model.get(at).getBlock().getName().getString();
            hover=switch(tool){
                case 0 -> "添建  "+swatchName(material)+"  ·  "+at.relative(side).toShortString();
                case 1 -> name+"  →  "+swatchName(material);
                case 4 -> corner==null?"框选起点  ·  "+at.toShortString():"复制到此  ·  "+at.toShortString();
                default -> TOOLS[tool]+"  ·  "+name+"    "+at.toShortString();
            };
        }
        g.flush();pose.popPose();g.disableScissor();
    }
    void text(GuiGraphics g,String s,int x,int y,int limit,int color){
        g.drawString(font,fit(font,s,limit),x,y,color,false);
    }
    private void sheet(GuiGraphics g){
        int sw=sheetWidth(),sh=sheetHeight(),a=(width-sw)/2,z=(height-sh)/2;
        g.fill(0,0,width,height,0xba050d13);Brass.base(g,a,z,sw,sh);
        text(g,"用料单   /   "+draft.changes().size()+" 格",a+30,z+10,sw-46,GOLD);
        Brass.patch(g,a+9,z+29,sw-18,sh-79,0,320,192,96);
        int count=0;
        for(int n:bill)if(n!=0)count++;
        int rows=Math.max(1,(sh-87)/10),columns=Math.max(1,(count+rows-1)/rows);
        int row=0,span=(sw-26)/columns;
        int stride=Math.min(20,(sh-87)/Math.max(1,Math.min(count,rows)));
        for(int i=0;i<bill.length;i++)if(bill[i]!=0){
            int left=a+14+span*(row/rows),top=z+35+stride*(row%rows);
            int color=bill[i]>0?Brass.BROWN:0xff155555;
            String amount="× "+Math.abs(bill[i]);
            int label=left;
            if(stride>=18){
                g.renderItem(swatches[i],left,top-4);
                label+=20;
                g.fill(left,top+12,left+span-4,top+13,0x50442720);
            }
            text(g,(bill[i]>0?"用  ":"还  ")+swatches[i].getHoverName().getString(),
                label,top,span-12-font.width(amount)-(label-left),color);
            g.drawString(font,amount,left+span-6-font.width(amount),top,color,false);
            row++;
        }
        if(row==0){
            text(g,"只调整布局，复用原材料",a+14,z+38,sw-32,Brass.BROWN);
            int dy=56;
            for(var e:draft.changes().entrySet()){
                if(dy>sh-65)break;
                var pos=e.getKey();
                var after=e.getValue();
                String change=draft.original(pos).getBlock().getName().getString()+" → "+after.getBlock().getName().getString();
                if(after.getBlock() instanceof RigSocket&&after.getBlock()==draft.original(pos).getBlock()){
                    var side=after.getValue(Interior.FRONT);
                    change=((RigSocket)after.getBlock()).kind.title+"  ·  朝"+switch(side){
                        case NORTH->"船头";case SOUTH->"船尾";case WEST->"左舷";default->"右舷";
                    };
                    if(after.hasProperty(RigSocket.LINK))change+=" · "+RigSocket.link(after).title;
                }
                text(g,pos.toShortString()+"    "+change,a+14,z+dy,sw-32,Brass.BROWN);
                dy+=13;
            }
        }
        String note=quote==null?"创造模式  ·  不消耗材料":quote.fault()!=null?quote.fault():"背包材料齐全  ·  余料放回背包";
        text(g,note,a+11,z+sh-43,sw-22,quote!=null&&quote.fault()!=null?ALERT:FOAM);
    }
    private boolean overMode(int mx,int my){
        return mx>modeStart()&&mx<modeStart()+4*modeWidth()&&my>paletteY&&my<paletteY+22;
    }
    public void render(GuiGraphics g,int mx,int my,float dt) {
        hover=null;
        g.fill(0,0,width,height,0xb0081116);
        Brass.base(g,x,y,w,h);
        if(rail!=null){
            scene(g,mx,my);
            text(g,"层",r+11,t+20,15,MUTED);
            text(g,""+(cut+1),r+10,t+31,17,GOLD);
            rail.paint(g,mx,my,rail.picking()?pick(mx,my):null);
            super.render(g,mx,my,dt);return;
        }
        if(film!=null){
            if(film.tick(Util.getMillis())){
                film.draw(g,this,camera,panX,panY,zoom,l,t,r,b);
                super.render(g,mx,my,dt);
                return;
            }
            finish();
        }
        if(waiting){
            text(g,"建造台   /   "+(closedOrder?"需复测":"等待回执"),x+30,y+10,w-52,GOLD);
            scene(g,mx,my);
            text(g,closedOrder?message:"正在核验图纸和材料  ·  已提交 "+draft.changes().size()+" 格",l,b+12,r-l,closedOrder?ALERT:IVORY);
            text(g,"Esc 回到现场  ·  退出不会取消已提交的施工",l,b+32,r-l,MUTED);
            return;
        }
        text(g,"建造台",x+30,y+10,40,IVORY);
        text(g,(night&&!mechanical()&&!review?"试灯":aboard?"停驻":"工坊")+"  /  "+draft.model.size()+" 格",x+71,y+10,w-(aboard?323:280),GOLD);
        scene(g,mx,my);
        if(!review){
            int amount=draft.changes().size();
            if(amount>0){
                g.pose().pushPose();g.pose().translate(0,0,390);
                g.drawString(font,"已改 "+amount+" 格",l+6,b-14,GOLD,true);
                g.pose().popPose();
            }
            if(mechanical()){
                g.pose().pushPose();g.pose().translate(0,0,390);
                boolean hard=rigs.installation!=null||rigs.fault!=null;
                boolean clash=hard||rigs.passage!=null;
                var alt=rigs.alternative();
                turn.visible=alt!=null;
                turn.active=turn.visible&&!mirrored;
                g.fill(l+2,t+5,r-2,t+(clash?34:21),0xe509181b);
                text(g,rigs.diagnosis(),l+6,t+9,r-l-12,hard?ALERT:clash?GOLD:FOAM);
                if(clash){
                    String next=alt==null?"试试挪位或低履带":mirrored?"关闭镜像可单独试转":
                        "点试转，改朝"+switch(alt.getValue(Interior.FRONT)){
                            case EAST->"右舷";case WEST->"左舷";case SOUTH->"船尾";default->"船头";
                        }+"  ·  可撤销";
                    String why=hard?"":rigs.passage.mount().kind().title+"占道 "+rigs.passage.cell().toShortString()+"  /  ";
                    text(g,why+next,l+6,t+22,r-l-12,IVORY);
                }
                g.pose().popPose();
                if(!clash&&overMode(mx,my))hover="点击试变形  ·  仅检查本船，驾驶前复查周围空间";
            }
            if(relocating)hover=moveFrom==null?"挪位  ·  先点机座，再点交换位置，Esc 取消":
                "已选 "+moveFrom.toShortString()+"  ·  点另一格对调  ·  跨舷自动换向";
            if(up.isMouseOver(mx,my)||down.isMouseOver(mx,my))hover="逐层查看  ·  Shift + 滚轮";
        }
        text(g,"层",r+11,t+20,15,MUTED);
        text(g,""+(cut+1),r+10,t+31,17,GOLD);
        if(!review){
            for(int i=0;i<tools.length;i++){
                if(tools[i].isMouseOver(mx,my))hover=TOOLS[i]+(i==4?"  ·  依次点两个对角，第一点为粘贴锚点":"");
            }
            if(mechanical()&&turn.isMouseOver(mx,my))hover="试转只改图纸  ·  复查四种形态，确认施工才会动实船";
            if(mechanical()&&move.isMouseOver(mx,my))hover="机座挪位  ·  与另一块材料对调，支持撤销";
            if(inside(mx,my)&&hover==null&&corner==null&&problem==null&&tool<2)
                hover="右拖旋转  ·  滚轮缩放  ·  Shift 拖动平移";
            if(mirror.isMouseOver(mx,my))hover="沿龙骨左右镜像  ·  同时修改两舷";
            if(lantern!=null&&lantern.isMouseOver(mx,my))hover=night?"回到白昼视图":"试灯  ·  降低层数，预览桌灯、壁灯和吊灯";
            if(undo.isMouseOver(mx,my))hover="撤销  Ctrl + Z";
            if(redo.isMouseOver(mx,my))hover="重做  Ctrl + Y";
        }
        int over=swatch(mx,my);
        for(int j=0;j<(mechanical()?DRIVES:8);j++){
            int i=material/8*8+j,a=paletteX+slot*j;
            g.fill(a,paletteY,a+slot-2,paletteY+slot-2,0xff102023);
            Brass.border(g,a,paletteY,slot-2,slot-2,material==i?GOLD:i==over?FOAM:EDGE);
            g.renderItem(swatches[i],a+(slot-18)/2,paletteY+(slot-18)/2);
            if(mechanical()){
                int color=i==Loft.RIG?GOLD:i==Loft.RIG+1?FOAM:IVORY;
                g.fill(a+3,paletteY+slot-5,a+slot-5,paletteY+slot-4,color);
            }
            if(i==over)hover=swatchName(i)+gestures(i);
        }
        String hint=hover!=null?hover:corner!=null?"点另一角复制  ·  Esc 取消":problem!=null?problem:
            TOOLS[tool]+"  "+(tool<2?swatchName(material):tool==5?clip.size()+" 格":"")+
            "    右拖旋转  ·  滚轮缩放  ·  Shift 拖动平移";
        boolean alert=until>Util.getMillis();
        text(g,alert?message:hint,x+11,y+h-21,w-96,(alert?!success:problem!=null)?ALERT:FOAM);
        if(review){
            g.flush();g.pose().pushPose();g.pose().translate(0,0,450);
            sheet(g);super.render(g,mx,my,dt);g.flush();g.pose().popPose();
        }else super.render(g,mx,my,dt);
    }
}
