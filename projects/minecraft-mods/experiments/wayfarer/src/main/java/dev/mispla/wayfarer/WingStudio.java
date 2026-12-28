package dev.mispla.wayfarer;

import java.util.*;
import com.mojang.blaze3d.platform.Lighting;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import static dev.mispla.wayfarer.Instruments.*;

/** The bottom of the unfolded drawing always faces the player. No packets leave
 * this screen until the owner explicitly writes a finished design to the spindle. */
final class WingStudio extends Screen {
    private static final int[] COLOR={0xff243b40,0xffc48654,0xff308c8a,0xffa7dbec,0xffbb8740,0xffffda83};
    private static final int[] GROUP={FOAM,GOLD,0xff9ebfff};
    private static final String[] BRUSH={"擦","木","瓦","窗","纹","灯"};
    private static final String[] STAGES={"甲板","立面","回檐"};
    private static final String[] SPEED={"快","中","慢","缓"};
    private static WingPlan clipboard;
    private final BlockPos keel;
    private final long ticket;
    private final DockView view=new DockView();
    private final Deque<WingPlan> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private final byte[] mask;
    private BlockPos obstruction;
    private WingPlan alternative;
    private Key suggest;
    private WingPlan plan;
    private List<WingPlan.Tile> layout;
    private Hull.Blueprint bounds;
    private final Key[] ink=new Key[6],less=new Key[3],more=new Key[3],style=new Key[3],speed=new Key[3];
    private Key back,again,paste,play,save;
    private int x,y,w,h,cell,split,extra,brush=1,sample;
    private boolean painting,scrubbing,orbit;
    private int lastX=-1,lastY,fold;
    private float progress=1,zoom=1;
    private long playing=-1;

    WingStudio(BlockPos keel,long ticket,WingPlan p,byte[] mask) {
        super(Component.literal("折翼工坊"));
        this.keel=keel;this.ticket=ticket;this.mask=mask;
        view.turn(-33,28,0);view.update(500);
        set(p);
    }

    public boolean isPauseScreen(){return false;}
    private Key button(int at,int top,int width,String text,Runnable action){
        var key=new Brass.Key(at,top,width,16,text,action);
        key.icon=switch(text){
            case "撤销"->5;case "重做"->6;case "镜像"->7;case "复制"->8;case "粘贴"->9;default->-1;
        };
        return addRenderableWidget(key);
    }
    private void set(WingPlan next) {
        plan=next;layout=plan.layout();
        obstruction=plan.issue()==null?plan.obstruction(mask):null;
        alternative=obstruction==null?null:plan.alternative(mask);
        int left=0,right=0,reach=0,height=0;
        for(var tile:layout) {
            left=Math.min(left,tile.x());right=Math.max(right,tile.x());
            reach=Math.max(reach,tile.depth());height=Math.max(height,tile.y());
        }
        // Fit the entire stroke rather than moving the camera whenever another panel appears.
        if(plan.swing(1)&&plan.length(1)>0)reach=Math.max(reach,plan.deck()+plan.length(1));
        if(plan.swing(2)&&plan.length(2)>0)height=Math.max(height,plan.rise()+plan.length(2));
        if(obstruction!=null){
            left=Math.min(left,obstruction.getX());right=Math.max(right,obstruction.getX());
            reach=Math.max(reach,-obstruction.getZ());height=Math.max(height,obstruction.getY());
        }
        bounds=new Hull.Blueprint(Map.of(),new BlockPos(left,0,-reach),new BlockPos(right,height,0));
        playing=-1;progress=1;
    }
    private void remember() {
        if(undo.size()==64)undo.removeLast();
        undo.push(plan);redo.clear();
    }
    private void change(WingPlan next) {if(!next.equals(plan)){remember();set(next);}}
    private void history(Deque<WingPlan> from,Deque<WingPlan> to){
        if(from.isEmpty())return;
        to.push(plan);set(from.pop());
    }
    private int bands(int i){return i==0?plan.deck():i==1?plan.rise():7-plan.deck()-plan.rise();}
    private void seam(int i,int delta){
        int[] n={bands(0),bands(1),bands(2)};
        // Moving a seam trades rows with its neighbour. Always keep one row on deck.
        int other=i==0?1:i==2?1:n[2]>0||delta<0?2:0;
        if(delta>0 && n[other]==(other==0?1:0))other=3-i-other;
        n[i]+=delta;n[other]-=delta;
        if(n[0]>0 && n[1]>=0 && n[2]>=0)change(new WingPlan(plan.tiles(),n[0],n[1],plan.turns(),plan.pace()));
    }
    private void cycle(int i) {
        int next=(plan.speed(i)+1)%4;
        change(new WingPlan(plan.tiles(),plan.deck(),plan.rise(),plan.turns(),plan.pace()+((next-plan.speed(i))<<(2*i))));
    }
    private void send(){
        if(plan.issue()!=null)return;
        var buf=PacketByteBufs.create();
        buf.writeBlockPos(keel).writeLong(ticket).writeBytes(plan.encode());
        ClientPlayNetworking.send(Wayfarer.WING_SAVE,buf);
        onClose();
    }

    protected void init(){
        cell=15+Mth.clamp(Math.min((height-240)/7,(width-320)/14),0,12);
        extra=7*(cell-15);h=228+extra;w=308+Math.max(0,Math.min(236,width-320));
        x=(width-w)/2;y=(height-h)/2;split=x+138+extra;
        int end=x+w-9;
        back=button(end-122,y+5,22,"撤销",()->history(undo,redo));
        again=button(end-98,y+5,22,"重做",()->history(redo,undo));
        button(end-74,y+5,22,"镜像",()->change(plan.mirrored()));
        button(end-50,y+5,22,"复制",()->{clipboard=plan;paste.active=true;});
        paste=button(end-26,y+5,22,"粘贴",()->{if(clipboard!=null)change(clipboard);});
        int line=y+extra;
        for(int j=0;j<6;j++){
            int slot=(j+1)%6,span=(120+extra)/6;
            ink[slot]=button(x+10+j*span,line+139,span-1,BRUSH[slot],()->brush=slot);
            ink[slot].accent=slot==0?MUTED:slot==2?FOAM:COLOR[slot];
        }
        button(x+10,line+177,67+extra,"切换图样",()->change(WingPlan.EXAMPLES.get(++sample%WingPlan.EXAMPLES.size())));
        button(x+80+extra,line+177,48,"清空",()->change(new WingPlan("0".repeat(49),plan.deck(),plan.rise(),plan.turns(),plan.pace())));
        play=button(split,line+116,38,"试展",()->{
            if(playing>=0)playing=-1;
            else {if(progress>=1)progress=0;playing=Util.getMillis()-Math.round(progress*plan.ticks()*50);}
        });
        for(int j=0;j<3;j++) {
            int i=j,top=line+139+19*j;
            less[i]=button(split+24,top,17,"-",()->seam(i,-1));
            more[i]=button(split+59,top,17,"+",()->seam(i,1));
            style[i]=button(split+79,top,(end-split-82)/2,"直推",()->{
                if(i!=0)change(new WingPlan(plan.tiles(),plan.deck(),plan.rise(),plan.turns()^(1<<(i-1)),plan.pace()));
            });
            int right=style[i].getX()+style[i].getWidth()+3;
            speed[i]=button(right,top,end-right,"中",()->cycle(i));
        }
        suggest=button(end-106,y+h-23,38,"取消",()->{
            if(alternative==null)onClose();
            else {change(alternative);playing=Util.getMillis();}
        });
        save=button(end-65,y+h-23,65,"写入枢轴",this::send);
        save.accent=GOLD;
        refresh();
    }
    private static void title(Key key,String text){
        if(!key.getMessage().getString().equals(text))key.setMessage(Component.literal(text));
    }
    private void refresh(){
        back.active=!undo.isEmpty();again.active=!redo.isEmpty();paste.active=clipboard!=null;
        for(int i=0;i<6;i++)ink[i].selected=brush==i;
        play.active=!layout.isEmpty();
        title(play,playing>=0?"暂停":progress>0&&progress<1?"继续":"试展");
        for(int i=0;i<3;i++){
            less[i].active=bands(i)>(i==0?1:0);
            more[i].active=bands(i)<(i==0?7:6);
            style[i].active=i!=0 && bands(i)>0;
            speed[i].active=bands(i)>0;
            title(style[i],plan.swing(i)?"翻转":"直推");
            title(speed[i],SPEED[plan.speed(i)]+(speed[i].getWidth()>=40?" "+plan.duration(i):""));
        }
        save.active=plan.issue()==null;
        title(suggest,alternative==null?"取消":"改直推");
        suggest.accent=alternative==null?FOAM:GOLD;
    }

    private boolean grid(double mx,double my) {
        return mx>=x+23&&mx<x+23+7*cell&&my>=y+28&&my<y+28+7*cell;
    }
    private void paint(double mx,double my,int button) {
        int u=(int)(mx-x-23)/cell,v=6-(int)(my-y-28)/cell;
        if(lastX<0){lastX=u;lastY=v;}
        int steps=Math.max(1,Math.max(Math.abs(u-lastX),Math.abs(v-lastY)));
        var next=plan;
        for(int i=1;i<=steps;i++)
            next=next.paint(lastX+Math.round((u-lastX)*i/(float)steps),lastY+Math.round((v-lastY)*i/(float)steps),button==1?0:brush);
        if(!next.equals(plan)){
            if(!painting)remember();
            painting=true;set(next);
        }
        lastX=u;lastY=v;
    }
    private void seek(double mx){
        playing=-1;
        progress=Mth.clamp((float)(mx-split-44)/(x+w-12-split-44),0,1);
    }
    private boolean inView(double mx,double my){return mx>=split&&mx<x+w-9&&my>=y+27&&my<y+113+extra;}
    public boolean mouseClicked(double mx,double my,int b){
        if(b==0&&mx>=x+6&&mx<x+23&&my>=y+27&&my<y+29+7*cell){
            double row=7-(my-y-28)/cell;
            fold=row>plan.deck()+plan.rise()/2.0?2:1;
            return true;
        }
        if((b==0||b==1)&&grid(mx,my)){painting=false;lastX=-1;paint(mx,my,b);return true;}
        if(b==0&&mx>=split+42&&mx<=x+w-9&&my>=y+116+extra&&my<y+132+extra){
            scrubbing=true;seek(mx);return true;
        }
        if(inView(mx,my)){
            if(b==1){view.turn(-33,28,Util.getMillis());zoom=1;}
            else orbit=true;
            return true;
        }
        return super.mouseClicked(mx,my,b);
    }
    public boolean mouseDragged(double mx,double my,int b,double dx,double dy) {
        if(fold!=0){
            int n=7-(int)Math.round((my-y-28)/cell);
            int edge=plan.deck()+plan.rise();
            int first=fold==1?Mth.clamp(n,1,edge):plan.deck();
            int second=fold==2?Mth.clamp(n,first,7):edge;
            var next=new WingPlan(plan.tiles(),first,second-first,plan.turns(),plan.pace());
            if(!next.equals(plan)){
                if(!painting)remember();
                painting=true;set(next);
            }
            return true;
        }
        if(scrubbing){seek(mx);return true;}
        if(orbit){view.drag(dx,dy);return true;}
        if((b==0||b==1)&&grid(mx,my)&&lastX>=0){paint(mx,my,b);return true;}
        return super.mouseDragged(mx,my,b,dx,dy);
    }
    public boolean mouseReleased(double mx,double my,int b){
        fold=0;painting=scrubbing=orbit=false;lastX=-1;
        return super.mouseReleased(mx,my,b);
    }
    public boolean mouseScrolled(double mx,double my,double delta) {
        if(!inView(mx,my))return super.mouseScrolled(mx,my,delta);
        zoom=Mth.clamp(zoom*(float)Math.pow(1.14,delta),.65f,2.6f);return true;
    }
    private void scene(GuiGraphics g,int line,long now) {
        int width=x+w-9-split,height=line+113-y-27;
        Brass.chart(g,split,y+27,width,height);

        g.flush();g.enableScissor(split,y+27,x+w-9,line+113);
        var pose=g.pose();pose.pushPose();
        pose.translate(split+width*.5,y+27+height*.5,160);
        view.update(now);
        view.apply(pose,bounds,bounds.high().getY(),null,width+6,height+6,zoom);
        Lighting.setupFor3DItems();
        minecraft.getBlockRenderer().renderSingleBlock(Wayfarer.SPINDLE.defaultBlockState(),pose,g.bufferSource(),
            LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
        WingRenderer.draw(pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,BlockPos.ZERO,
            Direction.NORTH,plan,layout,progress*plan.ticks());
        g.flush();
        if(obstruction!=null)DockView.mark(g,pose.last().pose(),obstruction,ALERT);
        pose.popPose();g.disableScissor();
    }
    public void render(GuiGraphics g,int mx,int my,float dt){
        long now=Util.getMillis();
        if(playing>=0){
            progress=Mth.clamp((now-playing)/(50f*Math.max(1,plan.ticks())),0,1);
            if(progress>=1)playing=-1;
        }
        refresh();
        int end=x+w-9,line=y+extra;
        g.fill(0,0,width,height,0x99061118);
        Brass.base(g,x,y,w,h);
        g.drawString(font,"折翼工坊",x+30,y+10,IVORY,false);
        g.drawString(font,layout.size()+" / 49",x+82,y+10,GOLD,false);
        Brass.patch(g,x+22,y+27,7*cell+1,7*cell+1,192,320,150,95);
        for(int j=0;j<7;j++){
            int at=y+28+(6-j)*cell,stage=plan.stage(j);
            g.drawString(font,Integer.toString(j+1),x+9,at+(cell-8)/2,GROUP[stage],false);
            g.fill(x+17,at,x+20,at+cell-1,GROUP[stage]);
            for(int i=0;i<7;i++){
                int l=x+23+cell*i,n=plan.at(i,j),r=l+cell-1,b=at+cell-1;
                boolean over=mx>=l&&mx<=r&&my>=at&&my<=b;
                if(n==0)g.fill(l,at,r,b,0xff11272e);
                else Brass.tile(g,l,at,cell-1,cell-1,n);
                if(over)Brass.border(g,l,at,cell-1,cell-1,IVORY);
                if(j==0&&i==3)g.fill(l+1,b-2,r-1,b+1,n==0?ALERT:GOLD);
            }
        }
        for(int i=1;i<3;i++){
            int at=y+28+cell*(7-plan.start(i));
            if(plan.start(i)>=7)continue;
            g.fill(x+15,at-2,x+22,at+2,GROUP[i]);
            for(int j=x+23;j<x+21+7*cell;j+=6)g.fill(j,at-1,j+3,at,GROUP[i]);
        }
        String guide=fold!=0||mx>=x+6&&mx<x+23&&my>=y+27&&my<=line+134?"拖动色带移动折线":"从下往上画 · 右键擦除";
        g.drawString(font,guide,x+10,line+162,MUTED,false);
        scene(g,line,now);
        int rail=split+44,tip=end-3,playhead=rail+Math.round(progress*(tip-rail));
        g.fill(rail,line+123,tip,line+126,EDGE);
        g.fill(rail,line+123,playhead,line+126,FOAM);
        for(int j=0;j<3;j++){
            int mark=rail+Math.round(plan.begins(j)*(tip-rail)/(float)Math.max(1,plan.ticks()));
            if(plan.duration(j)>0)g.fill(mark,line+121,mark+1,line+128,GROUP[j]);
            g.drawString(font,STAGES[j],split,line+143+19*j,GROUP[j],false);
            g.drawString(font,""+bands(j),split+47,line+143+19*j,IVORY,false);
        }
        g.fill(playhead-1,line+119,playhead+2,line+130,GOLD);
        g.fill(x+9,line+198,end,line+199,EDGE);
        String info=plan.issue();
        if(info==null){
            info=inView(mx,my)?"拖动旋转  ·  滚轮缩放  ·  右键复位":
                "共 "+plan.ticks()+" 刻  ·  拖动进度条试展";
            if(paste.isHoveredOrFocused())info=clipboard==null?"先复制一份图样":"粘贴后可镜像给另一舷";
            if(playing>=0||scrubbing)info="试展  "+Math.round(progress*100)+"%   /   "+plan.ticks()+" 刻";
            for(int j=0;j<3;j++){
                if(style[j].isHoveredOrFocused())info=j==0?"甲板从轴座向外伸出":"翻转需要额外净空，直推更省空间";
                if(more[j].isHoveredOrFocused()||less[j].isHoveredOrFocused())info="移动折线，七排由下向上分配";
                if(speed[j].isHoveredOrFocused())info="调整"+STAGES[j]+"速度  ·  "+plan.duration(j)+" 刻";
            }
        }
        if(obstruction!=null)info="受阻  "+Parlor.location(obstruction.getX(),-obstruction.getZ())+"  第 "+(obstruction.getY()+1)+" 层";
        g.drawString(font,fit(font,info,end-120-x),x+9,line+209,save.active&&obstruction==null?FOAM:ALERT,false);
        super.render(g,mx,my,dt);
        for(var widget:children())if(widget instanceof Brass.Key key&&key.icon>=0&&key.isHovered())
            g.renderTooltip(font,key.getMessage(),mx,my);
    }
}
