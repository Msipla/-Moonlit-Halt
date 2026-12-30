package dev.mispla.wayfarer;

import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import static dev.mispla.wayfarer.Instruments.*;

/** Each row addresses an existing, server-surveyed room. */
final class RoomPanel extends Screen {
    private final Screen helm;
    private final BlockPos keel;
    private int x,y,page;
    private int rows=4;
    private List<SlidePlan> plans=List.of();
    private SlidePlan forget;
    private final Brass.Key[] toggles=new Brass.Key[4],erase=new Brass.Key[4];
    private Brass.Key all,stow;
    RoomPanel(Screen helm,BlockPos keel){
        super(Component.literal("停驻布局"));
        this.helm=helm;this.keel=keel;
    }
    public boolean isPauseScreen(){return false;}
    public void onClose(){minecraft.setScreen(helm);}
    private void order(SlidePlan p,int action){
        if(action==Cabins.FORGET&&forget!=p){forget=p;return;}
        forget=null;
        var buf=PacketByteBufs.create();
        buf.writeBlockPos(keel).writeByte(action).writeBytes(p.encode());
        ClientPlayNetworking.send(Wayfarer.CABINS,buf);
        onClose();
    }
    private Brass.Key key(int u,int v,int w,String title,Runnable run){
        return addRenderableWidget(new Brass.Key(x+u,y+v,w,18,title,run));
    }
    protected void init(){
        var d=ShiftDisplay.currentDrive();
        if(d==null)return;
        x=(width-308)/2;y=(height-226)/2;
        plans=d.slide.rooms.plans();
        if(plans.isEmpty())return;
        rows=d.terrace.bay==null?4:3;
        if(rows==3){
            key(198,137,50,"翻开",()->{Cockpit.send(17);onClose();});
            key(252,137,38,"换用",()->Cockpit.send(18));
        }
        page=Math.min(page,(plans.size()-1)/rows);
        key(239,6,25,"<",()->{page--;forget=null;rebuildWidgets();}).active=page>0;
        key(270,6,25,">",()->{page++;forget=null;rebuildWidgets();}).active=(page+1)*rows<plans.size();
        for(int i=0;i<rows&&page*rows+i<plans.size();i++){
            var plan=plans.get(page*rows+i);
            int top=41+i*32;
            toggles[i]=key(198,top,50,"展开",()->order(plan,Cabins.TOGGLE));
            erase[i]=key(252,top,38,"撤销",()->order(plan,Cabins.FORGET));
        }
        key(12,196,66,"回到驾驶",this::onClose);
        stow=key(124,196,79,"依次收回",()->order(plans.get(0),Cabins.CLOSE));
        all=key(212,196,83,"依次展开",()->order(plans.get(0),Cabins.OPEN));
        all.accent=GOLD;
    }
    public void tick(){
        var d=ShiftDisplay.currentDrive();
        if(d==null||Cockpit.ticks<=0||!Cockpit.pilot||!keel.equals(Cockpit.keel)||Cockpit.running
            ||d.slide.moving()||d.terrace.out()||!d.slide.rooms.multiple())onClose();
    }
    public void render(GuiGraphics g,int mx,int my,float dt){
        var d=ShiftDisplay.currentDrive();
        if(d==null||plans.isEmpty())return;
        var rooms=d.slide.rooms;
        g.fill(0,0,width,height,0x90041318);
        Brass.base(g,x,y,308,226);
        g.drawString(font,"停驻布局   /   "+plans.size()+" 间",x+30,y+11,IVORY,false);
        right(g,font,(page+1)+" / "+((plans.size()-1)/rows+1),x+229,y+11,GOLD);
        Brass.chart(g,x+11,y+31,286,138);
        for(int i=0;i<rows&&page*rows+i<plans.size();i++){
            var p=plans.get(page*rows+i);
            int v=y+36+i*32;
            boolean open=rooms.open(p);
            g.fill(x+15,v,x+293,v+29,open?0xff154143:0xff0c2026);
            g.fill(x+15,v,x+17,v+29,open?GOLD:EDGE);
            // Elevation at the current stop. The gold mark indicates the moving part.
            int u=x+30,h=v+21;
            g.fill(u-9,h+1,u+9,h+3,EDGE);
            if(p.vertical()){
                int rise=open?9:1;
                g.fill(u-4,h-rise,u+4,h+1,MUTED);
                g.fill(u-6,h-rise-2,u+6,h-rise,GOLD);
                if(p.split()){
                    int gap=open?4:0;
                    g.fill(u-6-gap,h-15,u-gap,h-13,FOAM);
                    g.fill(u+gap,h-15,u+6+gap,h-13,FOAM);
                }
            }else{
                int offset=open?4:0;
                if(p.face().getAxisDirection()==net.minecraft.core.Direction.AxisDirection.NEGATIVE)offset=-offset;
                g.fill(u-5,h-10,u+5,h,EDGE);
                g.fill(u-5+offset,h-11,u+5+offset,h-9,FOAM);
                g.fill(u-5+offset,h-2,u+5+offset,h,GOLD);
            }
            var side=switch(p.face()){
                case NORTH->"前";case SOUTH->"后";case EAST->"右";case WEST->"左";default->"上";
            };
            g.drawString(font,p.title()+"  ·  "+side+"移 "+p.travel()+" 格",x+48,v+4,open?GOLD:IVORY,false);
            g.drawString(font,"起点  "+p.low().toShortString(),x+48,v+16,MUTED,false);
            toggles[i].setMessage(Component.literal(open?"收回":"展开"));
            erase[i].active=!open;
            erase[i].setMessage(Component.literal(forget==p?"确认":"撤销"));
            erase[i].accent=forget==p?ALERT:MUTED;
        }
        if(rows==3&&d.terrace.bay!=null){
            var bay=d.terrace.bay;
            int v=y+132;
            g.fill(x+15,v,x+293,v+29,0xff183233);
            g.fill(x+15,v,x+17,v+29,GOLD);
            g.fill(x+21,v+6,x+24,v+24,MUTED);
            if(bay.style()!=Terrace.Style.PIER)g.fill(x+24,v+6,x+24+bay.style().reach*4,v+9,GOLD);
            if(bay.style()!=Terrace.Style.SHADE)g.fill(x+24,v+21,x+24+bay.style().reach*4,v+24,FOAM);
            g.drawString(font,"独立翻舷 · "+bay.style().title,x+48,v+4,GOLD,false);
            g.drawString(font,bay.style()==Terrace.Style.SHADE?"外留 5 格 · 下方临空":"外留 "+bay.space()+" 格 · 无护栏",x+48,v+16,MUTED,false);
        }
        stow.active=plans.stream().anyMatch(rooms::open);
        all.active=plans.stream().anyMatch(p->!rooms.open(p));
        String hint=forget!=null?"再次确认只撤销该定程，保留实物":"先到固定甲板 · 按序只操作房间，受阻即停";
        g.drawString(font,fit(font,hint,280),x+14,y+176,forget!=null?GOLD:FOAM,false);
        super.render(g,mx,my,dt);
    }
}
