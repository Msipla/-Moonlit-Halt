package dev.mispla.wayfarer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Items;

/** Resume the same staircase at the gravel face. The player already picked up four cobbles. */
public class HomeStairs extends FirstStairs {
    FirstFloor floor;
    @Override void run(Minecraft c){
        if(floor!=null){floor.run(c);return;}
        if(stage==0&&age>=33&&c.player!=null){
            if(c.player.getInventory().countItem(Items.STONE_PICKAXE)>0){
                startFloor(c);return;
            }
            if(stone(c)>=3){next(3);return;}
        }
        super.run(c);
    }
    void startFloor(Minecraft c){
        log("pick confirmed t="+c.level.getGameTime()+" "+c.player.position());
        shot(c,"stone");
        floor=new FirstFloor();
        floor.boot=true;
    }
    @Override void stop(Minecraft c,String reason){
        if(stage==10&&c.player.getInventory().countItem(Items.STONE_PICKAXE)==1){startFloor(c);return;}
        super.stop(c,reason);
    }
}
