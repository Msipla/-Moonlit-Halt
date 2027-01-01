package dev.mispla.wayfarer;

import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.Util;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

final class Shipyard extends Screen {
    private static final String[] COLORS={"潮汐青","夕照红","深海蓝"};
    private static final String[] FIT={"精装    含舷灯灶","空舱    自行布置","骨架    自建外壁"};
    private int type,color,fit;
    private int motors;
    private boolean guideOpen,guideOnly;
    private int lesson;
    private RigPreview rigs=new RigPreview(false);
    private boolean marked, surveyed;
    private Room.Fault fault;
    private Assembly.Revision revision;
    private List<BlockPos> mounts=List.of();
    private int mount;
    private final Gangway.Span demo=new Gangway.Span();
    private Hull.Blueprint extended;
    private BlockPos obstruction;
    private boolean balcony,parlor,interior,spindles;
    private Hull.Blueprint cabin;
    private long started;
    private static final int TRIAL=3;
    Shipyard(Hull.Blueprint shape, int motors, boolean marked, boolean surveyed, Room.Fault fault, Assembly.Revision revision) {
        this(0);
        this.revision=revision;
        this.preview=shape;
        rigs=new RigPreview(revision!=null);
        rigs.refresh(shape.blocks());
        spindles=shape.blocks().values().stream().anyMatch(s->s.is(Wayfarer.SPINDLE));
        mounts=shape.blocks().entrySet().stream().filter(e->e.getValue().getBlock() instanceof DeckMount&&!e.getValue().is(Wayfarer.SILL))
            .map(Map.Entry::getKey).sorted().toList();
        this.motors=motors;
        this.marked=marked;
        this.surveyed=surveyed;
        this.fault=fault;
    }
    private LoftDesk editor;
    Screen desk(Long ticket) {return desk(ticket,null);}
    Screen desk(Long ticket,SlidePlan rail) {
        if(ticket==null)return this;
        this.ticket=ticket;
        editor=new LoftDesk(this,preview,revision!=null,ticket);
        editor.saved=rail;
        editor.rigs.rail(rail);
        return editor;
    }
    // VS retires the terrain mesh before the independent hull sections arrive.
    // Keep the actual plan interactive through the handoff. Esc always leaves.
    private long ticket,deadline,firstFrame,seating;
    private int joint;
    private Long launched;
    public boolean isPauseScreen(){return deadline==0;}
    void accept(long ticket,Long ship){
        if(deadline==0||ticket!=this.ticket)return;
        if(ship==null)onClose();
        else if(launched==null){launched=ship;seating=Util.getMillis();}
    }
    void drawn(long id){
        if(launched!=null&&launched==id&&firstFrame==0)firstFrame=Util.getMillis();
    }
    public void tick(){
        if(deadline==0)return;
        long now=Util.getMillis();
        if(seating!=0){
            int index=now-seating<720?1:now-seating<1330?2:3;
            if(index>joint){
                joint=index;
                Joinery.sound(index==3?Wayfarer.PAWL:Wayfarer.JOIN,index==1?.86f:1.06f,.46f);
            }
        }
        if(now>=deadline||firstFrame!=0&&now-firstFrame>530&&now-seating>1850)onClose();
    }
    private void confirm() {
        if (revision==null){
            if(deadline!=0)return;
            deadline=Util.getMillis()+8500;
            inspectMode=0;resetView();rebuildWidgets();
            Cockpit.send(40);
            return;
        }
        var buf=net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        buf.writeBlockPos(revision.keel()).writeLong(revision.ticket());
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(Wayfarer.REFIT,buf);
        onClose();
    }
    private ShipyardSection section=ShipyardSection.EXTERIOR;
    private ShipyardSection.Stop stop;
    private Hull.Blueprint preview;
    private List<Map.Entry<BlockPos,BlockState>> surface;
    private int left,top,w,h,split;
    private final DockView view = new DockView();
    private double zoom=1;
    private int inspectMode;
    private static final String[] INSPECTIONS={"外观", "逐层", "部件", "舷桥"};
    private int deck;
    private boolean deckInitialized;
    private Instruments.Key deckDown,deckUp;
    static Shipyard guide(){
        var screen=new Shipyard(0);
        screen.guideOpen=screen.guideOnly=true;
        return screen;
    }
    Shipyard(int settings) {
        super(Component.literal("远行屋 · 工坊"));
        type=settings>=Estuary.ID?3+settings-Estuary.ID:settings%3;
        color=settings/3%3;
        fit=settings/9%3;
    }
    private int settings(){return type>=3?Estuary.ID+type-3:type+3*color+9*fit;}
    private Instruments.Key option(int x,int y,int size,String text,Runnable action) {
        return addRenderableWidget(new Brass.Key(x,y,size,19,text,action));
    }
    // A local fit test. Terrain, people and other vessels are checked again at deployment.
    private String partName() {
        if (mounts.isEmpty()) return "部件";
        var first=preview.blocks().get(mounts.get(0)).getBlock();
        for (var pos:mounts) if (!preview.blocks().get(pos).is(first)) return "部件";
        return first==Wayfarer.PARLOR?"花厅":first==Wayfarer.BALCONY?"阳台":"舷桥";
    }

    private void tryMount() {
        demo.root=mounts.get(mount);
        demo.facing=preview.blocks().get(demo.root).getValue(DeckMount.FACING);
        demo.length=0;
        balcony=preview.blocks().get(demo.root).is(Wayfarer.BALCONY);
        var bounds=net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(preview.low(),preview.high());
        parlor=preview.blocks().get(demo.root).is(Wayfarer.PARLOR);
        interior=false;
        if (parlor) {
            obstruction=Parlor.obstruction(demo.root,demo.facing,preview.blocks()::containsKey);
            var box=net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(
                Parlor.cell(demo.root,demo.facing,-Parlor.RADIUS,1),
                Parlor.cell(demo.root,demo.facing,Parlor.RADIUS,Parlor.DEPTH).above(Parlor.RIDGE));
            cabin=new Hull.Blueprint(Map.of(),new BlockPos(box.minX(),box.minY(),box.minZ()),
                new BlockPos(box.maxX(),box.maxY(),box.maxZ()));
            bounds.encapsulate(cabin.low());
            bounds.encapsulate(cabin.high());
        } else if (balcony) {
            obstruction=Balcony.obstruction(demo.root,demo.facing,preview.blocks()::containsKey);
            if (obstruction==null) {
                for (int i=0;i<Balcony.TILES;i++) {
                    var cell=Balcony.offset(demo.root,demo.facing,i);
                    bounds.encapsulate(cell.above());
                }
            }
        } else {
            obstruction=Gangway.Span.obstruction(demo.root,true,preview.blocks()::containsKey);
            for (int i=1;i<=Gangway.REACH && obstruction==null;i++) {
                var cell=demo.at(i);
                obstruction=Gangway.Span.obstruction(cell,false,preview.blocks()::containsKey);
                if (obstruction==null) demo.length=i;
            }
            bounds.encapsulate(demo.at(demo.length));
        }
        extended=new Hull.Blueprint(preview.blocks(),new BlockPos(bounds.minX(),bounds.minY(),bounds.minZ()),
            new BlockPos(bounds.maxX(),bounds.maxY(),bounds.maxZ()));
        zoom=1;
        started=Util.getMillis();
        view.faceMount(demo.facing,balcony || parlor,started);
    }

    private void changeDeck(int delta) {
        deck=Math.max(preview.low().getY(),Math.min(preview.high().getY(),deck+delta));
        deckDown.active=deck>preview.low().getY();
        deckUp.active=deck<preview.high().getY();
    }
    private void resetView() {
        boolean open=section!=ShipyardSection.EXTERIOR;
        view.turn(open ? 86 : 32, open ? 68 : 19, Util.getMillis());
        zoom = 1;
    }
    private void locateFault() {
        deck = fault.offset().getY();
        inspectMode = 1;
        zoom = 1;
        view.turn(0, 90, Util.getMillis());
        rebuildWidgets();
    }
    private int viewTop() {return top + (motors > 0 ? 39 : section.stops.isEmpty() ? 27 : 50);}
    private boolean viewport(double x,double y) {return x>=left && x<split && y>=viewTop() && y<top+h-36;}
    @Override public boolean mouseScrolled(double x,double y,double delta) {
        if(viewport(x,y)) {
            zoom=Math.max(.65,Math.min(3,zoom*Math.pow(1.16,delta)));
            return true;
        }
        return super.mouseScrolled(x,y,delta);
    }
    // Exploded view of the accepted ship, rigid layer by rigid layer.
    // A bearing and its moving mechanism get exactly the same translation.
    static void seat(com.mojang.blaze3d.vertex.PoseStack pose,Hull.Blueprint hull,BlockPos pos,float stroke){
        if(stroke>=1)return;
        float layer=(pos.getY()-hull.low().getY())/(float)Math.max(1,hull.high().getY()-hull.low().getY());
        float free=Joinery.ease(stroke/.18f)*(1-Joinery.ease((stroke-.16f-.53f*layer)/.27f));
        pose.translate(pos.getX()*.15*free,layer*2.18*free,pos.getZ()*.15*free);
    }
    private boolean visible(Map.Entry<BlockPos,BlockState> entry) {
        var state=entry.getValue();
        return switch(inspectMode) {
            case 1 -> entry.getKey().getY()<=deck;
            case 2 -> entry.getKey().equals(BlockPos.ZERO) || Engine.motor(state) || state.getBlock() instanceof RigSocket
                || state.getBlock() instanceof Furniture || state.is(Wayfarer.CABINET)
                || state.getBlock() instanceof Interior.Desk || state.getBlock() instanceof Interior.Lamp
                || state.is(Wayfarer.RECORDER) || state.is(Wayfarer.HELM) || state.is(Wayfarer.BEACON) || state.is(Wayfarer.GALLEY) || state.is(Wayfarer.SPINDLE) || state.getBlock() instanceof DeckMount;
            default -> true;
        };
    }
    private boolean faultOnDeck() {
        return inspectMode == 1 && fault != null && fault.offset() != null && deck == fault.offset().getY();
    }
    private void select(int value) {
        boolean wasFlagship=settings()==Whitecap.ID;
        type=value;
        if(wasFlagship!=(settings()==Whitecap.ID))show(ShipyardSection.EXTERIOR);
        else rebuildWidgets();
    }
    private void show(ShipyardSection next) {
        section=next;
        stop=null;
        resetView();
        rebuildWidgets();
    }
    private void tour(int row) {
        int x=row;
        for(var choice:List.of(ShipyardSection.EXTERIOR,ShipyardSection.LIVING,ShipyardSection.GARDEN)){
            option(x,top+164,36,choice.label,()->show(choice)).selected=choice==section;
            x+=38;
        }
        if(section.stops.isEmpty())return;
        // The 320-wide menu has 178 pixels here. Eight Chinese labels use
        // 18 pixels each plus four of padding, so the narrow row shares edges.
        int step=Math.min(68,(split-left-2)/section.stops.size());
        int gap=step<24?0:2;
        x=left+(split-left-step*section.stops.size())/2;
        for(var point:section.stops){
            option(x,top+27,step-gap,point.name(),()->{
                stop=stop==point?null:point;
                resetView();
                if(stop!=null)zoom=2.5;
                rebuildWidgets();
            }).selected=stop==point;
            x+=step;
        }
    }
    protected void init() {
        w=Math.min(558,width-12);h=Math.min(308,height-12);
        left=(width-w)/2;top=(height-h)/2;split=left+w-130;
        if(motors==0)preview=guideOpen?lesson():Hull.build(settings());
        surface=new ArrayList<>(preview.blocks().entrySet());
        var row=split+9;
        if(deadline!=0){
            option(row,top+h-29,112,"返回现场",this::onClose);
            return;
        }
        if(motors!=0) {
            if(!deckInitialized){deck=preview.high().getY();deckInitialized=true;}
            if(h>=177)option(row,top+101,112,"查看 · "+(inspectMode==TRIAL?partName():INSPECTIONS[inspectMode]),()->{
                inspectMode=(inspectMode+1)%(mounts.isEmpty()?TRIAL:INSPECTIONS.length);
                if (inspectMode==TRIAL) tryMount();
                else if (inspectMode==0) resetView();
                if(inspectMode==1 && h<201)inspectMode=2;
                rebuildWidgets();
            });
            if(inspectMode==1 && h>=201){
                deckDown=option(row,top+125,53,"下一层",()->changeDeck(-1));
                deckUp=option(row+59,top+125,53,"上一层",()->changeDeck(1));
                changeDeck(0);
            }
            boolean locate = fault != null && fault.offset() != null;
            if (inspectMode==TRIAL && h>=201) {
                option(row,top+125,112,mounts.size()>1?"下一座"+partName():"重放试展",()->{
                    mount=(mount+1)%mounts.size();
                    tryMount();
                    rebuildWidgets();
                });
            } else if (locate && inspectMode != 1 && h >= 201) {
                option(row, top + 125, 112, "定位缺口", this::locateFault).accent = Instruments.ALERT;
            } else if (!mounts.isEmpty() && inspectMode!=1 && h>=201) {
                option(row,top+125,112,"试展"+partName()+" × "+mounts.size(),()->{
                    inspectMode=TRIAL;
                    tryMount();
                    rebuildWidgets();
                }).accent=Instruments.GOLD;
            }
            if (h >= 223) {
                if (locate && inspectMode == 1) {
                    option(row, top + 149, 53, "定位", this::locateFault).accent = Instruments.ALERT;
                    option(row + 59, top + 149, 53, "还原", this::resetView);
                } else if (inspectMode==TRIAL && parlor && obstruction==null) {
                    option(row,top+149,112,interior?"查看外观":"掀顶看内装",()->{
                        interior=!interior;
                        zoom=1;
                        if(interior)view.turn(demo.facing.toYRot()+164,48,Util.getMillis());
                        else view.faceMount(demo.facing,true,Util.getMillis());
                        rebuildWidgets();
                    }).accent=Instruments.FOAM;
                } else option(row, top + 149, 112, "还原视角", this::resetView);
            }
            if(editor!=null)option(row,top+h-53,112,"回到蓝图",()->minecraft.setScreen(editor));
            else option(row,top+h-53,112,"取消",this::onClose);
            String action=revision==null?"确认装配":fault!=null?"需先修补":!marked&&revision.hadRoom()?"改为开放甲板":"确认整备";
            if(revision==null && minecraft.player!=null && !minecraft.player.isCreative()
                    && minecraft.player.getMainHandItem().is(Wayfarer.KIT))action="装配 · 消耗展开器";
            var apply=option(row,top+h-29,112,action,this::confirm);
            if(rigs.installation!=null)apply.setMessage(Component.literal("请调整机械"));
            apply.active=rigs.installation==null&&(revision==null || fault==null);
            apply.accent=revision!=null && !marked && revision.hadRoom()?Instruments.ALERT:Instruments.GOLD;
            return;
        }
        if(!guideOnly)option(left+Math.min(133,split-left-72),top+4,68,guideOpen?"返回预设":"从零自建",()->{
            guideOpen=!guideOpen;show(ShipyardSection.EXTERIOR);
        }).accent=Instruments.GOLD;
        if(guideOpen){
            for(int i=0;i<4;i++){
                int step=i;
                option(row,top+34+22*i,112,LESSONS[i],()->{lesson=step;rebuildWidgets();}).selected=i==lesson;
            }
            option(row,top+h-29,112,lesson<3?"下一步":"收起图纸",()->{
                if(lesson==3)onClose();else{lesson++;rebuildWidgets();}
            }).accent=Instruments.GOLD;
            return;
        }
        for(int i=0;i<3+Design.CONFIGURATIONS-Estuary.ID;i++) {
            int n=i,id=i<3?i:Estuary.ID+i-3;
            addRenderableWidget(new Brass.Key(row,top+27+i*16,112,16,
                Design.title(id)+"  ·  "+Design.purpose(id),()->select(n))).selected=type==i;
        }
        if(type<3)option(row,top+123,112,"涂装    "+COLORS[color],()->{color=(color+1)%3;rebuildWidgets();});
        if(type<3)option(row,top+143,112,FIT[fit],()->{fit=(fit+1)%FIT.length;rebuildWidgets();});
        if(settings()==Whitecap.ID)tour(row);
        else option(row,top+164,112,section==ShipyardSection.CABIN?"返回外观":"俯看舱内",()->
            show(section==ShipyardSection.CABIN?ShipyardSection.EXTERIOR:ShipyardSection.CABIN));
        option(row,top+h-29,112,"装入展开器",()->{Cockpit.send(50+settings());onClose();}).accent=Instruments.GOLD;
    }
    private static final String[] LESSONS={"01   悬空起台","02   铁块与舵台","03   接入机组","04   亲手改装"};
    private static final String[][] TIPS={
        {"保持底部、四周悬空","拆掉支架，朝北为前","大小和轮廓由你定"},
        {"做指南针解锁舵台","底层嵌入铁块","上方放航行控制台","靠外沿，船外够得着"},
        {"至少连入一台机组","站在船外，拿联动尺","右击控制台再装配","登船右击舵台驾驶"},
        {"蓝图里选「机械」","首座接管自动布局","再点材料图标换向","停稳后可在舵台整备"}
    };
    private Hull.Blueprint lesson(){
        var map=new LinkedHashMap<BlockPos,BlockState>();
        for(int a=-2;a<=2;a++)for(int b=-4;b<=0;b++)
            if(b!=-4||Math.abs(a)<2)map.put(new BlockPos(a,0,b),net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState());
        if(lesson>=1){
            map.put(BlockPos.ZERO,net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState());
            map.put(BlockPos.ZERO.above(),Wayfarer.HELM.defaultBlockState());
        }
        if(lesson>=2)map.put(BlockPos.ZERO.west(),Wayfarer.MOTOR.defaultBlockState());
        if(lesson>=3){
            map.put(new BlockPos(2,0,-2),Loft.material(106));
            map.put(new BlockPos(-2,0,-2),Loft.material(107));
            map.put(new BlockPos(1,0,0),Loft.material(108));
        }
        rigs.refresh(map);
        return new Hull.Blueprint(map,new BlockPos(-2,0,-4),new BlockPos(2,1,0));
    }
    public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if(button==0 && viewport(x,y)) {
            view.drag(dx,dy);
            return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    public void render(GuiGraphics g,int mx,int my,float delta) {
        long now=Util.getMillis();
        float stroke=seating==0?1:Math.min(1,(now-seating)/1530f);
        g.fill(0,0,width,height,0x90061118);
        int bottom=top+h;
        Brass.base(g,left,top,w,h);
        Brass.chart(g,left+7,viewTop(),split-left-8,bottom-36-viewTop());
        g.drawString(font,"远行屋  /  工坊",left+30,top+10,Instruments.IVORY,false);
        g.drawString(font,guideOpen?"自建  /  "+(lesson+1)+"  ·  4":revision!=null?"自建基地   /   整备":motors>0?"自建基地   /   预览":"0"+(type+1)+"   "+Design.title(settings()),split+11,top+10,0xffffd794);
        float roomTravel=net.minecraft.util.Mth.clamp((now-started-300)/(Parlor.TICKS*50f),0,1);
        String guide = guideOpen?"拖动旋转 · 联动尺可重复用":inspectMode==TRIAL ?
            parlor ? obstruction!=null?"橙框标出受阻位置":interior?"合成  /  制图  /  储物":
                roomTravel<.36f?"01   伸出甲板":roomTravel<.63f?"02   升起花窗":roomTravel<1?"03   闭合天窗":"展开完成  ·  可掀顶查看内装" :
            balcony ? obstruction==null ? "外排九宫格 · 空手合成" : "橙框处需留出空间" :
            obstruction==null ? "仅测船侧 · 靠岸后复检" :
                obstruction.getX()==demo.root.getX() && obstruction.getZ()==demo.root.getZ() ? "桥座上方受阻" :
                (obstruction.getY()==demo.root.getY()?"踏板":"头顶")+"受阻 · 第 "+(demo.length+1)+" 格"
            : fault == null ? "拖动旋转 · 滚轮缩放" : fault.describe();
        g.drawString(font,Instruments.fit(font,guide,split-left-19),left+13,bottom-31,
            (inspectMode==TRIAL?obstruction==null:fault==null)?Instruments.MUTED:Instruments.ALERT);
        boolean inside=inspectMode==TRIAL && interior;
        if (inspectMode==TRIAL && parlor && !inside && obstruction==null && roomTravel<1) {
            int start=left+13, end=split-13;
            g.fill(start,bottom-37,end,bottom-36,Instruments.EDGE);
            g.fill(start,bottom-37,start+Math.round((end-start)*roomTravel),bottom-36,Instruments.GOLD);
        }
        g.drawString(font,inside?"花厅  /  35 格甲板": "宽 × 长 × 高    "+(inspectMode==TRIAL && parlor ? extended : preview).size(),left+13,bottom-17,0xffe3faf6);
        if(guideOpen){
            String[] lines=TIPS[lesson];
            for(int i=0;i<lines.length;i++)
                g.drawString(font,lines[i],split+12,top+129+i*15,i==0?Instruments.GOLD:Instruments.FOAM,false);
        }else if(motors>0){
            String cabin = !marked ? "开放式甲板" : !surveyed ? "已设定舱室边界"
                : fault == null ? "舱室密封通过" : fault.cause();
            String[] lines=revision!=null ? new String[]{"相连主体  "+surface.size()+" 格",cabin,
                "机组  "+revision.previousMotors()+" → "+motors, "保留物资与航线"} : new String[]{"主体 "+surface.size()+" 格  ·  机组 "+motors,cabin,"前方朝北 · 桨向南","装配后不可还原"};
            if(rigs.plan.manual())lines[2]="机组 "+motors+"  /  手装 "+rigs.plan.mounts().size()+" 座";
            for(int i=0;i<lines.length;i++)g.drawString(font,Instruments.fit(font,lines[i],109),split+11,top+35+i*15,
                i==1&&fault!=null?Instruments.ALERT:i<3?Instruments.FOAM:Instruments.GOLD);
            String subtitle=switch(inspectMode) {
                case 1 -> faultOnDeck() ? "橙色标记 · 第 "+(deck-preview.low().getY()+1)+" 层"
                    : "从龙骨向上 · 第 "+(deck-preview.low().getY()+1)+" 层";
                case 2 -> spindles ? "装配后潜行空手使用折翼枢轴改图" : "龙骨 · 驾驶 · 推进 · 舱界 · 炉灶 · 甲板部件";
                case TRIAL -> (parlor?"花厅 ":balcony?"阳台 ":"舷桥 ")+(mount+1)+"/"+mounts.size()+"  ·  "+
                    (parlor ? obstruction==null?"7 × 5 格":"展开受阻":balcony ? obstruction==null?"3 × 2 格":"展开受阻":demo.length==0?"主体遮挡":"可伸出 "+demo.length+" 格");
                default -> "完整主体  /  "+Math.round(zoom*100)+"%";
            };
            if(deadline!=0){
                subtitle=launched==null?"正在核对装配现场":stroke<.37f?"龙骨就位  ·  承托甲板":stroke<.76f?
                    "合拢舱壁  ·  安放内装":stroke<1?"锁合机座":firstFrame==0?"正在确认船体":"已接合  ·  可以登舱";
                String[] help={"空手右击舵台","先点缓行，再点离开","制动停稳才能换形"};
                for(int i=0;i<help.length;i++)g.drawString(font,help[i],split+11,top+111+i*16,Instruments.GOLD,false);
            }
            if(rigs.installation!=null)subtitle=rigs.installation.message();
            g.drawString(font,Instruments.fit(font,subtitle,split-left-19),left+13,top+27,
                rigs.installation==null?0xffa7cfce:Instruments.ALERT);
        } else {
            if(!section.stops.isEmpty()){
                g.drawString(font,stop==null?"点上方地名看细节":stop.first(),split+12,top+130,Instruments.GOLD);
                g.drawString(font,stop==null?"再点一次看全层":stop.second(),split+12,top+146,Instruments.FOAM);
            }else if(type>=3){
                g.drawString(font,settings()==Whitecap.ID?"海上餐厅  ·  升降花园":type==3?"客厅左侧  ·  滑舱":"开顶观星  ·  侧翼书房",split+12,top+130,0xffffd794);
                g.drawString(font,settings()==Whitecap.ID?"右舷收货  /  左舷观海":type==3?"右侧  ·  临水露台":"步足  /  涵道  /  水翼",split+12,top+146,0xffaaf2dc);
            }
            if(h>=252)g.drawString(font,type>=3?"多层  ·  可自由整备":type==0?"初次出发  ·  四栖房车":type==1?"浮航  /  潜航":"飞行  /  观景甲板",split+12,top+188,0xffaaf2dc);
            g.drawString(font,type<3&&fit==2?"未封舱 · 无法隔水":type==1?"从码头北缘下水":"潜行看净空，右击地面",split+12,top+(h>=252?202:183),0xffb7c5c7);
        }
        g.flush();
        g.enableScissor(left,viewTop(),split,bottom-36);
        var pose=g.pose();
        pose.pushPose();
        boolean open=section!=ShipyardSection.EXTERIOR;
        int cut = open ? section.cut : inspectMode == 1 ? deck : preview.high().getY();
        view.update(now);
        pose.translate((left+split)*.5, (viewTop()+bottom-36)*.5, 170);
        if (inspectMode==TRIAL && parlor)cut=inside ? cabin.low().getY()+3:extended.high().getY();
        boolean showRig=rigs.plan.manual()&&(guideOpen||motors>0&&(inspectMode==0||inspectMode==2));
        var span=showRig?rigs.view(preview):preview;
        view.apply(pose, inside?cabin:inspectMode==TRIAL?extended:span, showRig?span.high().getY():cut,
            inside?null:inspectMode==TRIAL?demo.root:stop!=null?stop.at():faultOnDeck() ? fault.offset() : null,
            split-left, bottom-36-viewTop(), (float)zoom*(1-.21f*Joinery.ease(stroke/.2f)*Joinery.ease((1-stroke)/.42f)));
        var frame=inspectMode==TRIAL||stop!=null ? new org.joml.Matrix4f(pose.last().pose()) : null;
        Lighting.setupFor3DItems();
        var renderer=minecraft.getBlockRenderer();
        if (!inside) for(var entry:surface) {
            var pos=entry.getKey();
            if(open && pos.getY()>cut || motors>0 && !visible(entry))continue;
            if(faultOnDeck() && pos.equals(fault.offset()))continue;
            pose.pushPose();
            pose.translate(pos.getX(),pos.getY(),pos.getZ());
            seat(pose,preview,pos,stroke);
            FurnitureRenderer.display(entry.getValue(),pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        if(showRig)rigs.draw(g,cut,true,null,preview,stroke);
        if (inspectMode==TRIAL) {
            if (parlor && obstruction==null)
                ParlorRenderer.render(demo.root,demo.facing,inside?1:roomTravel,inside,
                    pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            if (balcony && obstruction==null)
                BalconyRenderer.render(demo.root,demo.facing,(now-started-250)/(Balcony.TICKS*50f),
                    pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            float step=(now-started-250)/(Gangway.TICKS*50f);
            for (int i=1;i<=demo.length && step>0;i++,step--) {
                pose.pushPose();
                RotorRenderer.extend(pose,demo,i,Gangway.Span.ease(Math.min(1,step)));
                renderer.renderSingleBlock(demo.tread(i),pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
        if (faultOnDeck()) {
            var at = fault.offset();
            pose.pushPose();
            pose.translate(at.getX(), at.getY(), at.getZ());
            renderer.renderSingleBlock(net.minecraft.world.level.block.Blocks.ORANGE_CONCRETE.defaultBlockState(),
                pose, g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        g.flush();
        pose.popPose();
        if (frame!=null && !inside) {
            pose.pushPose();
            pose.translate(0,0,350);
            if (stop!=null) DockView.mark(g,frame,stop.at(),Instruments.GOLD);
            else if (!parlor || now-started<600) DockView.mark(g,frame,demo.root,Instruments.FOAM);
            if (obstruction!=null) DockView.mark(g,frame,obstruction,Instruments.ALERT);
            pose.popPose();
            g.flush();
        }
        g.disableScissor();
        super.render(g,mx,my,delta);
    }
}
