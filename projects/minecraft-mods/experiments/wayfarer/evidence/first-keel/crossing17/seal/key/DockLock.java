package dev.mispla.wayfarer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/** Exercise live barrel changes after pairing in an isolated flat ocean. No delivery calls. */
public final class DockLock extends CargoTrial {
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((m,o)->{
            if(o)say("overlay "+tick+" "+m.getString());
        });
    }
    void setLock(BarrelBlockEntity barrel,boolean lock){
        var saved=barrel.saveWithoutMetadata();
        if(lock)saved.putString("Lock","试验专用门钥匙");else saved.remove("Lock");
        barrel.load(saved);
        barrel.setChanged();
    }
    void rejected(ServerPlayer p,String name){
        var result=lens(p,lamp).result;
        say("refusal "+name+" "+result+" tick="+tick);
        check(result==BerthCargo.Result.BARRELS,name);
    }
    @Override void test(ServerPlayer p){
        if(stage<9){super.test(p);return;}
        var a=box(p,quay);var b=box(p,hold);
        tick++;age++;
        if(age==20){
            assertStock(p,4,0,"blocked before locking");
            setLock(a,true);
            p.serverLevel().removeBlock(bridge,false);
        }else if(age==54){
            rejected(p,"locked source");assertStock(p,4,0,"shore");
            setLock(a,false);setLock(b,true);
        }else if(age==89){
            rejected(p,"locked destination");assertStock(p,4,0,"deck");
            setLock(b,false);
            b.setLootTable(BuiltInLootTables.SPAWN_BONUS_CHEST,123456L);
            b.setChanged();
        }else if(age==122){
            rejected(p,"ungenerated loot");
            var data=b.saveWithoutMetadata();
            check(data.contains("LootTable")&&!data.contains("Items")&&count(a)==4,"loot table untouched");
            if(done)return;
            // Clear the temporary table directly. Loading a tag with the field omitted does not clear it.
            b.setLootTable(null,0L);
            b.setChanged();
            var cleared=b.saveWithoutMetadata();
            check(!cleared.contains("LootTable")&&cleared.getList("Items",10).isEmpty(),"fixture restored");
            if(done)return;
            setLock(b,true);
            // Picking an unrelated hotbar slot is not a request to start a job.
            var key=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER);
            key.setHoverName(net.minecraft.network.chat.Component.literal("试验专用门钥匙"));
            p.getInventory().setItem(8,key);
            p.getInventory().selected=8;
            say("matching key held "+tick);
        }else if(age==164){
            check(p.getMainHandItem().getHoverName().getString().equals("试验专用门钥匙")
                &&b.saveWithoutMetadata().getString("Lock").equals("试验专用门钥匙"),"key and lock still match");
            say("while holding key "+tick+" shore="+count(a)+" deck="+count(b)+" result="+lens(p,lamp).result);
            p.getInventory().selected=0;
            setLock(b,false);
        }else if(age==214){
            assertStock(p,0,4,"unlocked");
            check(p.getHealth()==20,"health");done=true;
        }
    }
}
