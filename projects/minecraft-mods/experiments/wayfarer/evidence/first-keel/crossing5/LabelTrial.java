package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

public class LabelTrial extends RefillTrial {
    volatile int expect,seen;
    int frames;
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        FrameClock.watch(this);
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            int n=expect;
            if(n==0||seen==n||done||c.player==null||c.level==null)return;
            if(!(c.level.getBlockEntity(lamp) instanceof BerthLamp.Lens deck)
                    ||!(c.level.getBlockEntity(light) instanceof BerthLamp.Lens shore))return;
            var s=VSGameUtilsKt.getLoadedShipManagingPos(c.level,lamp);
            if(s==null)return;
            var v=s.getShipToWorld().transformPosition(new Vector3d(lamp.getX()+.5,lamp.getY()+.5,lamp.getZ()+.5));
            var diff=new Vec3(v.x,v.y,v.z).subtract(c.player.getEyePosition());
            c.player.setYRot((float)Math.toDegrees(Math.atan2(-diff.x,diff.z)));
            c.player.setXRot((float)Math.toDegrees(-Math.atan2(diff.y,diff.horizontalDistance())));
            if(++frames%25==0)say("client "+deck.assigned+" "+deck.quota+" "+shore.routed+" hit="+c.hitResult+" pos="+c.player.position());
            if(deck.quota!=n||!deck.assigned||!shore.assigned||!shore.routed||frames<24)return;
            check(deck.cargo==null&&shore.cargo==null,"client got labels without private routing");
            say("quota="+n+" crosshair="+c.hitResult+" hand="+c.player.getMainHandItem());
            Screenshot.grab(c.gameDirectory,world+"-target"+n+".png",c.getMainRenderTarget(),m->say(m.getString()));
            frames=0;seen=n;
        });
    }
    @Override void test(ServerPlayer p){
        if(stage<21){super.test(p);return;}
        age++;
        if(age>250){check(false,"label timeout "+stage+" seen="+seen);return;}
        var a=box(p,quay);var b=box(p,hold);
        int x=match(a,Items.TORCH),y=match(b,Items.TORCH);
        if(count(a)!=3||count(b)!=64||x+y!=16||y<11||y>12){check(false,"stock "+x+" "+y);return;}
        if(stage==21&&age==22){
            check(x==5&&y==11,"cold plain 5 and 11");
            var n=lens(p,lamp).getUpdateTag();
            check(n.size()==3&&n.getBoolean("Assigned")&&n.getInt("Quota")==11&&!n.contains("Freight"),"public tag "+n);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Shuttle.RULE));
            expect=11;next();return;
        }
        if(stage==22&&seen==11){
            quota(p,12);expect=12;next();return;
        }
        if(stage==23&&seen==12&&age>=60){
            check(x==4&&y==12,"quota 12 delivered one, four remain on shore");
            assertStock(p,3,64,"named intact");done=true;
        }
    }
}
