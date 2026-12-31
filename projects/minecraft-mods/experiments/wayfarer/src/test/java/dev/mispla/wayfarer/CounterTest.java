package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import org.joml.Vector3f;

final class CounterTest {
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}

    static void check(){
        for(boolean solid:new boolean[]{false,true}){
            Vector3f previous=null;
            for(int i=0;i<=80;i++){
                float step=i/4f;
                double a=Math.toRadians(55*(2*SlidePlan.ease(step/ServingCounter.Tray.TRAVEL)-1));
                double y=8+3.6*Math.cos(a),z=8+3.6*Math.sin(a);
                var pose=new PoseStack();
                pose.translate(0,(y-8)/16,(z-8)/16);
                CounterRenderer.seat(pose,solid,step,y,z);
                var transform=pose.last().pose();
                var v=transform.transformPosition(new Vector3f());
                check(v.isFinite()&&transform.determinant()>0,"invalid item pose");
                if(step<=1)check(v.distance(.5f,.775f,-.5f)<1e-5,"pickup jumped");
                if(step>=10)check(v.distance(.5f,(float)((y+(solid?2.68:1.28))/16),(float)z/16)<1e-5,"off plate");
                if(previous!=null)check(v.distance(previous)<.08f&&v.z>=previous.z-1e-5,"discontinuous handoff");
                previous=v;
            }
        }
        for(var item:new Item[]{Items.WRITTEN_BOOK,Items.SHULKER_BOX,Items.IRON_PICKAXE}){
            var stack=new ItemStack(item).setHoverName(Component.literal("private"));
            var data=stack.getOrCreateTag();
            data.put("BlockEntityTag",new CompoundTag());
            data.putInt("CustomModelData",107);
            data.putString("pages","secret");
            var old=stack.copy();
            var visual=ServingCounter.Tray.display(stack);
            var tag=visual.getOrCreateTag();
            check(visual.is(item)&&tag.getInt("CustomModelData")==107,"model lost");
            check(!tag.contains("pages")&&!tag.contains("BlockEntityTag")&&!visual.hasCustomHoverName(),"private contents");
            tag.putInt("CustomModelData",10);
            check(ItemStack.matches(old,stack),"display changed held item");
        }
        System.out.println("Counter checks passed: two handoff paths, 162 poses, three display tags");
    }
}
