package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import static dev.mispla.wayfarer.Instruments.*;

final class RoadView extends Screen {
    private final BlockPos keel;
    private final long id;
    private final Road.Face face;
    private final int page,columns,pages;
    private final java.util.Set<BlockPos> batch=new java.util.HashSet<>();
    private int x,y,left,top,size,selected=-1;
    private Brass.Key cut;
    RoadView(BlockPos keel,long id,Road.Face face,int page,int columns,int pages){
        super(Component.literal("房车 · 前方勘路"));
        this.page=page;this.columns=columns;this.pages=pages;
        this.keel=keel;this.id=id;this.face=face;
        for(var h:face.batch())batch.add(h.pos());
    }
    public boolean isPauseScreen(){return false;}
    protected void init(){
        x=(width-308)/2;y=(height-226)/2;
        size=Math.min(26,Math.min(270/face.width(),110/face.height()));
        left=x+154-size*face.width()/2;top=y+96-size*face.height()/2;
        cut=addRenderableWidget(new Brass.Key(x+215,y+196,81,19,"一键开路",this::send));
        cut.accent=GOLD;refresh();
        addRenderableWidget(new Brass.Key(x+12,y+196,60,19,"关闭",this::onClose));
        addRenderableWidget(new Brass.Key(x+77,y+196,62,19,"从头重测",()->Cockpit.send(16)));
        if(pages>1){
            addRenderableWidget(new Brass.Key(x+145,y+196,30,19,"<",()->request(Road.PREV))).active=page>0;
            addRenderableWidget(new Brass.Key(x+179,y+196,30,19,">",()->request(Road.NEXT))).active=page+1<pages;
        }
    }
    private void refresh(){
        cut.active=selected>=0||!batch.isEmpty();
        cut.setMessage(Component.literal(selected>=0?"清理这一格":"一键开路"));
    }
    private void send(){
        if(!cut.active||!connected())return;
        request(selected<0?Road.SWEEP:selected);
        onClose();
    }
    private void request(int action){
        var b=PacketByteBufs.create();
        b.writeBlockPos(keel).writeLong(id).writeShort(action);
        ClientPlayNetworking.send(Wayfarer.ROAD,b);
    }
    private boolean connected(){return Cockpit.ticks>0&&keel.equals(Cockpit.keel)&&!Cockpit.running&&Cockpit.mode==0&&!Cockpit.deckOut();}
    public void tick(){if(!connected())onClose();}
    private int index(double u,double v){
        if(u<left||v<top||u>=left+size*face.width()||v>=top+size*face.height())return -1;
        return (int)(u-left)/size+face.width()*((int)(v-top)/size);
    }
    public boolean mouseClicked(double u,double v,int button){
        int i=index(u,v);
        if(i<0)return super.mouseClicked(u,v,button);
        var hit=face.cells().get(i);
        if(button==0&&hit!=null&&hit.eligible())selected=selected==i?-1:i;
        else if(button==1)selected=-1;
        refresh();return true;
    }
    public void render(GuiGraphics g,int mx,int my,float dt){
        g.fill(0,0,width,height,0x90041318);
        Brass.base(g,x,y,308,226);
        g.drawString(font,"房车   /   前方五格",x+30,y+10,IVORY,false);
        right(g,font,pages>1?"左起 "+(page%columns+1)+"  下起 "+(page/columns+1)+"   "+(page+1)+"/"+pages:
            "迎面截面   "+face.width()+" × "+face.height(),x+294,y+10,GOLD);
        Brass.chart(g,x+11,y+31,286,130);
        int hot=index(mx,my);
        for(int i=0;i<face.cells().size();i++){
            int u=left+i%face.width()*size,v=top+i/face.width()*size;
            var h=face.cells().get(i);
            boolean lit=h!=null&&(selected<0?batch.contains(h.pos()):selected==i);
            int color=h==null?EDGE:lit?FOAM:h.eligible()?MUTED:ALERT;
            if(h!=null){
                g.fill(u,v,u+size,v+size,lit?0xff2b6159:h.eligible()?SLATE:0xff623f38);
                if(size>=19)g.renderItem(h.state().getBlock().asItem().getDefaultInstance(),u+(size-16)/2,v+(size-16)/2);
                else if(size>=11)g.drawString(font,""+h.depth(),u+3,v+2,IVORY,false);
            }
            Brass.border(g,u,v,size,size,i==selected?GOLD:i==hot?IVORY:color);
            if(i==selected)Brass.border(g,u-1,v-1,size+2,size+2,GOLD);
        }
        var hit=selected>=0?face.cells().get(selected):hot>=0?face.cells().get(hot):null;
        String label=hit==null?"绿色可清理，红色保留。点击一格可单独清理":(selected>=0?"选定   ":"")+hit.state().getBlock().getName().getString()+
            "   ·   前 "+hit.depth()+" 格    "+hit.pos().toShortString();
        g.drawString(font,fit(font,label,280),x+14,y+168,IVORY,false);
        String note=selected>=0?"只清黄框，再点一次恢复整片。岩土不掉落":
            batch.isEmpty()?"前方没有可清理的岩土":"本次清理 "+batch.size()+" 格绿色岩土，不掉落。请留意建筑";
        g.drawString(font,fit(font,note,280),x+14,y+181,selected>=0?GOLD:MUTED,false);
        super.render(g,mx,my,dt);
    }
}
