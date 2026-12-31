package dev.mispla.wayfarer;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;

public class RefillTrial extends CargoTrial {
    final BlockPos press=quay.east(),wheel=quay.east(2);
    int match(Container c,Item item){
        int total=0;
        for(int i=0;i<c.getContainerSize();i++){
            var s=c.getItem(i);
            if(s.is(item)&&!s.hasTag())total+=s.getCount();
        }
        return total;
    }
    void point(ServerPlayer p,ItemStack item,int cell){
        var w=p.serverLevel();
        p.setItemInHand(InteractionHand.MAIN_HAND,item);
        var hit=new BlockHitResult(Vec3.atCenterOf(press).add(cell==1?.25:0,cell<0?0:-.35,0),UP,press,false);
        w.getBlockState(press).use(w,p,InteractionHand.MAIN_HAND,hit);
    }
    void quota(ServerPlayer p,int n){
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Shuttle.RULE));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.TORCH,n));
        use(p,lamp,true);
        check(p.getOffhandItem().getCount()==n&&lens(p,lamp).saveWithoutMetadata().getCompound("Freight")
            .getCompound("Request").getByte("Count")==n,"order "+n+" kept");
    }
    @Override void test(ServerPlayer p){
        if(stage<21){super.test(p);return;}
        tick++;age++;
        var w=p.serverLevel();var shore=box(p,quay);var deck=box(p,hold);
        if(stage==21){
            if(age==20){
                assertStock(p,3,64,"original sealed barrels");
                quota(p,6);deck.setItem(1,ItemStack.EMPTY);
                w.setBlock(press,PatternPress.BLOCK.defaultBlockState().setValue(PatternPress.FRONT,WEST),3);
                w.setBlock(wheel,Carousel.BLOCK.defaultBlockState().setValue(Interior.FRONT,WEST),3);
                w.setBlock(bridge.below(),OAK_PLANKS.defaultBlockState(),3);
                move(p,13.5,70.04,-16.5);next();
            }
            return;
        }
        var machine=(PatternPress.Bed)w.getBlockEntity(press);
        var rotor=(Carousel.Wheel)w.getBlockEntity(wheel);
        int a=match(shore,Items.TORCH),b=match(deck,Items.TORCH);
        int out=match(machine,Items.TORCH);
        int coal=match(rotor,Items.COAL)+match(machine,Items.COAL);
        int stick=match(rotor,Items.STICK)+match(machine,Items.STICK);
        if(stage>=23)say("run "+w.getGameTime()+" "+stage+" "+a+" "+b+" "+out+" "+coal+" "+stick+" "+count(shore)+" "+count(deck)+" "+machine.reading());
        if(tick>1800){check(false,"wait "+stage);return;}
        if(stage==22&&age==20){
            assertStock(p,3,64,"wrong variant skipped");
            point(p,new ItemStack(Items.COAL),1);
            point(p,new ItemStack(Items.STICK),4);
            point(p,ItemStack.EMPTY,-1);
            rotor.setItem(0,new ItemStack(Items.COAL,5));rotor.setItem(2,new ItemStack(Items.STICK,5));
            move(p,11.5,70.03,-14.5);next();return;
        }
        if(stage>=23 && (coal!=stick||coal*4+a+b+out!=24||count(shore)!=3||count(deck)!=64)){
            check(false,"conservation");return;
        }
        if(stage==23&&age==110){
            check(a==4&&b==0&&machine.stowed(),"crew crossing holds port "+p.position());
            point(p,new ItemStack(Items.TORCH,4),-1);
            point(p,new ItemStack(Shuttle.RULE),-1);
            check(machine.minimum()==4&&machine.callsForParts(),"shore minimum four");
            move(p,13.5,70.04,-16.5);next();return;
        }
        if(stage==24&&age>260&&machine.waiting()&&a==6&&b==6&&out==0&&coal==3){
            check(machine.minimum()==4,"stop at six, six remain");move(p,7.5,70.05,-16.5);next();return;
        }
        if(stage==25&&age==55){
            check(a==6&&b==6&&out==0&&coal==3,"steady without new demand");
            quota(p,11);next();return;
        }
        if(stage==26&&age>210&&machine.waiting()&&a==5&&b==11&&out==0&&coal==2){
            check(machine.minimum()==4,"eleven onboard, five ashore");
            assertStock(p,3,64,"original names retained");
            check(p.getOffhandItem().getCount()==11,"second sample retained");
            done=true;
        }
    }
}
