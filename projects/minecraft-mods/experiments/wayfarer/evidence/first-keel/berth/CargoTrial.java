package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.core.Direction.*;

public class CargoTrial implements ClientModInitializer {
    final String world=System.getenv("PORT");
    final boolean cold=System.getenv("COLD")!=null;
    final BlockPos quay=new BlockPos(12,70,-15), light=quay.north(3), bridge=quay.west();
    volatile boolean ready,done;
    boolean boot;
    int tick,stage,age,finish;
    Drive d;
    BlockPos lamp,hold;
    static void say(String s){System.out.println("FREIGHT "+s);}
    void check(boolean ok,String s){say((ok?"PASS ":"FAIL ")+s);if(!ok)done=true;}
    void move(ServerPlayer p,double x,double y,double z){p.connection.teleport(x,y,z,-90,14);}
    void use(ServerPlayer p,BlockPos pos,boolean sneak){
        var w=p.serverLevel();
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),UP,pos,false);
        p.setShiftKeyDown(sneak);
        var hand=InteractionHand.MAIN_HAND;
        if(sneak)Shuttle.RULE.useOn(new UseOnContext(p,hand,hit));
        else w.getBlockState(pos).use(w,p,hand,hit);
        p.setShiftKeyDown(false);
    }
    void configure(ServerPlayer p,BlockPos l,BlockPos b){
        use(p,l,false);use(p,b,true);
        check(lens(p,l).cargo!=null,"select "+l+" and "+b+" at "+p.position());
    }
    BerthLamp.Lens lens(ServerPlayer p,BlockPos pos){return (BerthLamp.Lens)p.serverLevel().getBlockEntity(pos);}
    BarrelBlockEntity box(ServerPlayer p,BlockPos pos){return (BarrelBlockEntity)p.serverLevel().getBlockEntity(pos);}
    ItemStack supply(int n){
        return new ItemStack(Items.TORCH,n).setHoverName(Component.literal("白桅 · 夜泊"));
    }
    int count(BarrelBlockEntity box){
        int n=0;
        for(int i=0;i<box.getContainerSize();i++){
            var item=box.getItem(i);
            if(ItemStack.isSameItemSameTags(item,supply(1)))n+=item.getCount();
        }
        return n;
    }
    void assertStock(ServerPlayer p,int x,int y,String name){
        int a=count(box(p,quay)),b=count(box(p,hold));
        check(a==x&&b==y,name+" t="+p.serverLevel().getGameTime()+" shore="+a+" deck="+b);
    }
    void next(){
        stage++;age=0;say("stage="+stage+" at="+tick);
    }
    void test(ServerPlayer p){
        var w=p.serverLevel();
        if(++tick>1250){check(false,"timeout "+stage);return;}
        age++;
        if(tick%40==0)say("status "+stage+" "+tick+" "+p.position()+" d="+(d==null?null:d.form())+" light="+w.getBlockState(light));
        if(stage==0 && age==25){
            if(cold){stage=20;age=0;return;}
            p.setGameMode(GameType.CREATIVE);
            for(int x=-4;x<=4;x++)for(int z=0;z<=8;z++)w.setBlock(new BlockPos(x,68,z),OAK_PLANKS.defaultBlockState(),3);
            for(int x=12;x<=17;x++)for(int z=-18;z<=-12;z++)w.setBlock(new BlockPos(x,69,z),OAK_PLANKS.defaultBlockState(),3);
            w.setBlock(light,BerthLamp.LAMP.defaultBlockState().setValue(BerthLamp.FACING,WEST),3);
            w.setBlock(quay,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,WEST),3);
            move(p,.5,69.04,3.5);next();return;
        }
        if(stage==1&&age==25){
            String response=Hull.launch(w,new BlockPos(0,68,0),p,Whitecap.ID);
            check(response==null,"launch "+response);next();return;
        }
        if(stage==2&&age==58){move(p,.5,72.1,-16.5);next();return;}
        if((stage==3||stage==20)&&age>=30){
            d=Drive.aboard(p);if(d==null)return;
            lamp=d.getBlockPos().offset(Whitecap.BERTH);
            hold=d.getBlockPos().offset(Whitecap.FREIGHT);
            say("id "+d.getBlockPos()+" owner="+d.ownedBy(p)+" berth="+lamp+" hold="+hold);
            if(!cold)d.input(p,11);
            next();return;
        }
        if(stage==4&&d.form()==Hull.Mode.SEA&&d.shift==null&&lens(p,lamp).facing(lens(p,light))){
            p.setGameMode(GameType.SURVIVAL);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Shuttle.RULE));
            move(p,7.5,70.05,-16.5);
            box(p,quay).setItem(0,supply(4));
            next();return;
        }
        if(stage>=5&&stage<=13||stage>=21){
            var a=box(p,quay);var b=box(p,hold);
            if(a==null||b==null){check(false,"missing barrel");return;}
            say("ledger "+w.getGameTime()+" "+stage+" "+count(a)+" "+count(b));
        }
        if(stage==5&&age==30){
            assertStock(p,4,0,"two green lights idle");
            configure(p,lamp,hold);move(p,12.5,70.04,-16.5);next();return;
        }
        if(stage==6&&age==18){
            configure(p,light,quay);
            move(p,7.5,70.05,-16.5);next();return;
        }
        if(stage==7&&age==20){
            assertStock(p,4,0,"unpaired");
            w.setBlock(bridge,STONE.defaultBlockState(),3);
            use(p,lamp,false);move(p,12.5,70.04,-16.5);next();return;
        }
        if(stage==8&&age==16){
            use(p,light,false);
            var info=lens(p,light).saveWithoutMetadata();
            say("bound "+info);
            check(info.getCompound("Freight").hasUUID("Target"),"paired");next();return;
        }
        if(stage==9&&age==32){
            assertStock(p,4,0,"solid obstruction");
            var b=box(p,hold);
            for(int i=0;i<27;i++)b.setItem(i,new ItemStack(Items.COBBLESTONE,64));
            w.removeBlock(bridge,false);
            next();return;
        }
        if(stage==10&&age==32){
            assertStock(p,4,0,"full");
            box(p,hold).setItem(0,supply(63));
            next();return;
        }
        if(stage==11&&age==40){
            assertStock(p,3,64,"one space");
            move(p,7.5,70.05,-16.5);next();return;
        }
        if(stage==12&&age==32){
            assertStock(p,3,64,"close ledger");
            check(Drive.aboard(p)==d,"aboard before restart");done=true;return;
        }
        if(stage==21&&age==32){
            assertStock(p,3,64,"cold full");
            box(p,hold).setItem(1,ItemStack.EMPTY);
            next();return;
        }
        if(stage==22&&age==60){
            assertStock(p,0,67,"cold resume");
            var original=w.getBlockState(quay);
            w.removeBlock(quay,false);w.setBlock(quay,original,3);
            box(p,quay).setItem(0,supply(2));
            next();return;
        }
        if(stage==23&&age==35){
            assertStock(p,2,67,"quay barrel replaced");done=true;
        }
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
            if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
            ready=true;
            if(done&&++finish>15)c.stop();
        });
        ServerTickEvents.END_SERVER_TICK.register(srv->{
            if(done||!ready||srv.getPlayerList().getPlayers().isEmpty())return;
            try{test(srv.getPlayerList().getPlayers().get(0));}catch(Throwable ex){done=true;ex.printStackTrace();say("FAIL "+ex);}
        });
    }
}
