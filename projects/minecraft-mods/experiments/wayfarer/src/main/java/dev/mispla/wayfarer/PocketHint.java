package dev.mispla.wayfarer;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import static dev.mispla.wayfarer.Instruments.*;

/** Match the spoon under the crosshair to its key, even after the table turns. */
final class PocketHint {
    // One local guide, keyed by pocket rather than compass direction. It cannot
    // keep a departed world alive or reappear on a replacement block.
    private static WeakReference<OrderPanel.Face> sign=new WeakReference<>(null);
    private static WeakReference<Carousel.Wheel> marked=new WeakReference<>(null);
    private static int key, seen, previous;
    private static boolean direct, material;

    private static void trace(OrderPanel.Face panel,Carousel.Wheel wheel,int slot,int tick){
        if(!sign.refersTo(panel))sign=new WeakReference<>(panel);
        if(!marked.refersTo(wheel))marked=new WeakReference<>(wheel);
        direct=panel==null;
        material=direct&&wheel.rest(slot)==null;
        key=slot;
        previous=wheel.getItem(slot).getCount();
        seen=tick;
    }

    static int markedSlot(Carousel.Wheel wheel,int tick){
        if(!marked.refersTo(wheel))return -1;
        var panel=sign.get();
        int count=wheel.getItem(key).getCount();
        // A suggested empty dish is valid only while aiming, unlike a tool rest.
        if(material){
            if(tick>=seen&&tick-seen<2&&wheel.stowed()&&wheel.rest(key)==null&&count==0)return key;
            marked.clear();
            return -1;
        }
        boolean lost=direct?wheel.rest(key)==null||!wheel.stowed():
                panel==null||panel.isRemoved()||panel.source()!=wheel;
        if(tick<seen||tick-seen>=(direct?40:300)||count>previous||lost){
            marked.clear();
            return -1;
        }
        previous=count;
        return key;
    }

    private static String text(String key,Object... args){
        return I18n.get("hint.wayfarer.pocket."+key,args);
    }
    private static String direction(String a,String b,int distance){
        return distance==0?"":"  "+text(distance>0?a:b,Math.abs(distance));
    }

    // Diagnose what is visible at the port. A remote chest's contents are not
    // synced to this client. Never probe or simulate an insertion while drawing.
    static String outletHint(Direction face,BlockEntity receiver){
        if(receiver instanceof Shuttle.Unit tray){
            if(tray.gate())return "no_bin";
            if(heldAtBase(face,tray))return "cargo_held";
            return trayHint(face,tray.face(),tray.parked,tray.empty()&&tray.stowed());
        }else if(receiver instanceof PatternPress.Bed bed){
            if(bed.paused())return "resume_press";
            if(!bed.taught())return "teach";
            if(bed.output()>=0)return "take";
        }else if(!(receiver instanceof Container))return "no_bin";
        return "check_bin";
    }
    static String trayHint(Direction outlet,Direction tray,boolean parked,boolean clear){
        if(tray!=outlet)return "reverse";
        if(parked)return "resume_tray";
        return clear?"check_bin":"previous";
    }
    // The visible tray can be fed by other machines. Report its state, never who ordered it.
    static boolean heldAtBase(Direction outlet,BlockEntity receiver){
        return receiver instanceof Shuttle.Unit tray&&!tray.gate()
                &&cargoLocked(outlet,tray.face(),!tray.empty(),tray.getBlockPos(),tray.blockedAt());
    }

    static boolean cargoLocked(Direction outlet,Direction intake,boolean loaded,BlockPos base,BlockPos stop){
        return loaded&&intake==outlet&&base.equals(stop);
    }

    private static boolean holding(Carousel.Wheel wheel,int slot){
        if(!wheel.stowed()||wheel.front()!=slot)return false;
        var p=wheel.getBlockPos();
        var w=wheel.getLevel();
        var out=wheel.outlet();
        var dest=p.relative(out);
        return w!=null&&ShuttleSpace.local(w,p,dest)&&heldAtBase(out,w.getBlockEntity(dest));
    }

    private static void blocked(GuiGraphics g,Minecraft mc,Carousel.Wheel wheel,boolean panel){
        var dest=wheel.blockedAt();
        String cause=dest!=null&&ShuttleSpace.local(mc.level,wheel.getBlockPos(),dest)
                ?outletHint(wheel.outlet(),mc.level.getBlockEntity(dest)):"blocked";
        label(g,mc,wheel.target(),ALERT,text(panel?"cancel_key":"cancel_wheel",text(cause)));
    }

    static void draw(GuiGraphics g,Minecraft mc){
        if(mc.player==null||mc.level==null||mc.player.isSpectator()||!mc.player.mayBuild()
                ||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        hit=localHit(mc,hit);
        var pos=hit.getBlockPos();
        var state=mc.level.getBlockState(pos);
        if(!state.is(Carousel.BLOCK)&&!state.is(OrderPanel.BLOCK)){
            WorkshopHint.draw(g,mc,hit,state);
            return;
        }
        var at=mc.level.getBlockEntity(pos);
        var held=mc.player.getMainHandItem();
        boolean ruler=held.is(Shuttle.RULE);
        if(at instanceof OrderPanel.Face panel){
            if(!panel.paired()){
                if(hit.getDirection()==panel.facing())label(g,mc,-1,FOAM,text("pair"));
                return;
            }
            int slot=panel.key(hit);
            boolean dust=held.is(net.minecraft.world.item.Items.REDSTONE);
            boolean compare=OrderPanel.clipTool(held);
            boolean thread=held.is(net.minecraft.world.item.Items.STRING);
            if(!held.isEmpty()&&!ruler&&!dust&&!compare&&!thread)return;
            var stock=panel.source();
            if(held.isEmpty()&&mc.player.isShiftKeyDown()&&hit.getDirection()==panel.facing()
                    &&stock!=null&&stock.recallKey()>=0){
                int target=stock.recallKey();
                String name=fit(mc.font,stock.getItem(target).getHoverName().getString(),82);
                label(g,mc,target,slot==target?FOAM:GOLD,text(slot==target?"recall":"aim_recall",name));
                return;
            }
            if(slot<0)return;
            if(thread){
                label(g,mc,slot,GOLD,text(panel.batch(slot)!=0?"untie":panel.canTie(slot)?"tie":"need_clips"));
            }else if(compare&&panel.watches(slot)){
                label(g,mc,slot,FOAM,text("unwatch",panel.sets(stock)));
            }else if(dust&&panel.bellKey()==slot){
                label(g,mc,slot,ALERT,text("forget"));
            }else if(stock==null){
                label(g,mc,-1,ALERT,text("lost"));
            }else if(compare){
                label(g,mc,slot,FOAM,text("watch"));
            }else if(dust){
                label(g,mc,slot,GOLD,text(panel.batch(slot)!=0?"bell_set":"bell"));
            }else if(ruler){
                trace(panel,stock,slot,mc.player.tickCount);
                var d=panel.bearing();
                label(g,mc,slot,GOLD,text("source")+direction("right","left",d.getX())+
                        direction("in","out",d.getZ())+direction("up","down",d.getY())+"  ·  "+text("rim"));
            }else if(stock.waiting()){
                blocked(g,mc,stock,true);
            }else if(stock.queued(slot)){
                label(g,mc,slot,GOLD,text("queued"));
            }else if(holding(stock,slot)){
                label(g,mc,slot,GOLD,text("cargo_held"));
            }else if(panel.batch(slot)!=0&&stock.stowed()&&!mc.player.isShiftKeyDown()){
                // Leave both rows of keys visible. Reflect the shortage, not the aimed key.
                int missing=panel.missingKeys(stock);
                int y=Math.min(g.guiHeight()/2+46,g.guiHeight()-88);
                if(missing==0){
                    keys(g,mc,panel.batch(slot),FOAM,text("send_set",panel.sets(stock)),y);
                }else{
                    String hint;
                    if(Integer.bitCount(missing)==1){
                        int i=Integer.numberOfTrailingZeros(missing);
                        var rest=stock.rest(i);
                        trace(panel,stock,i,mc.player.tickCount);
                        if(rest!=null)hint=text("return_tool",fit(mc.font,rest.label().getString(),84));
                        else if(stock.clipped(i))hint=text("refill",fit(mc.font,stock.getItem(i).getHoverName().getString(),84));
                        else hint=text("fill_dish");
                    }else hint=text("short",Integer.bitCount(missing));
                    keys(g,mc,missing,ALERT,hint,y);
                }
            }else if(stock.rest(slot)!=null&&stock.getItem(slot).isEmpty()){
                label(g,mc,slot,GOLD,text("away",stock.rest(slot).label().getString()));
            }else if(stock.clipped(slot)&&stock.available(slot)==0){
                label(g,mc,slot,GOLD,text("reserve"));
            }
            return;
        }
        if(!(at instanceof Carousel.Wheel wheel))return;
        if(wheel.waiting()){
            blocked(g,mc,wheel,false);
            return;
        }
        if(!wheel.stowed())return;
        int slot=wheel.at(hit.getLocation());
        if(ruler&&mc.player.isShiftKeyDown()){
            label(g,mc,slot,GOLD,text(slot<0?"aim_rim":slot==wheel.front()?"same":"turn"));
            return;
        }
        if(!ruler&&wheel.receipt()<0&&(slot<0||wheel.rest(slot)==null)){
            int spare=wheel.spare(held,slot);
            if(spare>=0){
                int missing=wheel.partNeed(held);
                if(missing>0){
                    trace(null,wheel,spare,mc.player.tickCount);
                    String name=fit(mc.font,held.getItem().getDescription().getString(),72);
                    keys(g,mc,1<<spare,spare==slot?FOAM:GOLD,
                            text(spare==slot?"feed_here":"feed",name,missing),g.guiHeight()/8);
                    return;
                }
            }
        }
        if(slot<0){
            if(ruler){
                label(g,mc,-1,FOAM,text(wheel.filtered()?"open":wheel.hasMarks()?"sort":"mark_first"));
            }else if(!held.isEmpty()&&wheel.hasMarks()){
                int home=wheel.toolGuide(held);
                if(home>=0){
                    var rest=wheel.rest(home);
                    trace(null,wheel,home,mc.player.tickCount);
                    String name=fit(mc.font,rest.label().getString(),80);
                    if(!rest.fits(held))label(g,mc,home,GOLD,text("check_name",name));
                    else if(!wheel.getItem(home).isEmpty())label(g,mc,home,GOLD,text("tool_taken",name));
                    else label(g,mc,home,FOAM,text("return_here",name));
                }else{
                    boolean ambiguous=home==Carousel.Wheel.AMBIGUOUS;
                    if((direct||ambiguous)&&marked.refersTo(wheel))marked.clear();
                    label(g,mc,-1,ambiguous?GOLD:FOAM,text(ambiguous?"check_tools":"return_hub"));
                }
            }else if(wheel.filtered()&&!wheel.hasMarks()){
                label(g,mc,-1,ALERT,text("closed"));
            }else if(held.isEmpty()&&!mc.player.isShiftKeyDown()&&wheel.next()>=0)
                label(g,mc,wheel.next(),FOAM,text(wheel.filtered()?"sorted_next":"next"));
            else if(wheel.filtered())label(g,mc,-1,FOAM,text("sorted"));
            return;
        }
        var item=wheel.getItem(slot);
        var rest=wheel.rest(slot);
        if(rest!=null){
            String name=fit(mc.font,rest.label().getString(),85);
            label(g,mc,slot,item.isEmpty()?GOLD:FOAM,text(ruler?"release":item.isEmpty()?"away":"here",name));
            return;
        }
        if(ruler&&ToolRest.mark(item)!=null){
            label(g,mc,slot,FOAM,text("mark"));
            return;
        }
        if(item.isEmpty()){
            label(g,mc,slot,GOLD,text(wheel.filtered()?"manual":"empty"));
            return;
        }
        int n=wheel.available(slot);
        String name=fit(mc.font,item.getHoverName().getString(),82);
        label(g,mc,slot,n>0?FOAM:GOLD,text(wheel.clipped(slot)?"pinned":"stock",name,n));
    }

    static int card(GuiGraphics g,Minecraft mc,int tint,String title){
        return card(g,mc,tint,title,g.guiHeight()/2+18);
    }
    static int card(GuiGraphics g,Minecraft mc,int tint,String title,int y){
        String line=fit(mc.font,title,g.guiWidth()-48);
        int width=mc.font.width(line)+27, x=(g.guiWidth()-width)/2;
        g.fill(x,y,x+width,y+17,0xe10c1b1f);
        g.fill(x,y,x+1,y+17,tint);
        g.drawString(mc.font,line,x+19,y+4,IVORY,false);
        return x+5;
    }

    private static void label(GuiGraphics g,Minecraft mc,int key,int tint,String title){
        keys(g,mc,key<0?0:1<<key,tint,title,g.guiHeight()/2+18);
    }
    private static void keys(GuiGraphics g,Minecraft mc,int mask,int tint,String title,int y){
        int x=card(g,mc,tint,title,y);
        for(int i=0;i<4;i++){
            int u=x+(i%2)*5,v=y+4+(i/2)*5;
            g.fill(u,v,u+4,v+4,(mask&(1<<i))!=0?tint:EDGE);
        }
    }
}
