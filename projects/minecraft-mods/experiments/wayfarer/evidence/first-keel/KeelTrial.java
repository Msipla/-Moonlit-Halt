package dev.mispla.wayfarer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.phys.*;
import static net.minecraft.world.level.block.Blocks.*;
import static dev.mispla.wayfarer.Wayfarer.*;

public class KeelTrial implements ClientModInitializer {
    BlockPos origin=new BlockPos(16,112,0);
    boolean boot;
    int tick;
    static void say(String s){System.out.println("KEEL "+s);}
    static void check(boolean ok,String s){say((ok?"PASS ":"FAIL ")+s);}
    void run(Minecraft c,java.util.function.Consumer<ServerPlayer> f){
        var id=c.player.getUUID();
        var srv=c.getSingleplayerServer();
        srv.execute(()->{try{f.accept(srv.getPlayerList().getPlayer(id));}
            catch(Throwable e){say("FAIL "+e);e.printStackTrace();}});
    }
    void photo(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->say(m.getString()));}
    void held(ServerPlayer p,Item item){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));}
    void build(ServerPlayer p,Item tool){
        var w=p.serverLevel();
        p.setGameMode(GameType.SURVIVAL);
        for(int x=-2;x<=2;x++) for(int z=2;z<=5;z++)
            w.setBlock(origin.offset(x,-1,z),STONE.defaultBlockState(),3);
        for(int x=-2;x<=2;x++)for(int z=-4;z<=0;z++)if(z!=-4||Math.abs(x)<2)
            w.setBlock(origin.offset(x,0,z),OAK_PLANKS.defaultBlockState(),3);
        w.setBlock(origin,IRON_BLOCK.defaultBlockState(),3);
        w.setBlock(origin.above(),HELM.defaultBlockState(),3);
        w.setBlock(origin.west(),MOTOR.defaultBlockState(),3);
        held(p,tool);
        p.connection.teleport(origin.getX()+.5,112.03,3.5,180,5);
    }
    void recipes(ServerPlayer p){
        var w=p.serverLevel();
        for(var wood:new Item[]{Items.OAK_PLANKS,Items.SPRUCE_PLANKS,Items.BIRCH_PLANKS,Items.DIRT}){
            var grid=new TransientCraftingContainer(p.inventoryMenu,3,3);
            grid.setItem(1,new ItemStack(Items.GLASS));
            grid.setItem(3,new ItemStack(Items.IRON_INGOT));
            grid.setItem(4,new ItemStack(Items.COMPASS));
            grid.setItem(5,new ItemStack(Items.IRON_INGOT));
            grid.setItem(7,new ItemStack(wood));
            boolean ok=w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,w)
                .map(r->r.assemble(grid,w.registryAccess()).is(HELM.asItem())).orElse(false);
            check(ok==(wood!=Items.DIRT),"helm "+wood+" match="+ok);
        }
    }
    void use(Minecraft c){
        var pos=origin.above();
        var hit=new BlockHitResult(Vec3.atCenterOf(pos).add(0,0,.43),Direction.SOUTH,pos,false);
        say("use "+c.player.getMainHandItem()+" "+c.gameMode.useItemOn(c.player,InteractionHand.MAIN_HAND,hit));
    }
    Button button(Minecraft c,String label){
        if(c.screen!=null)for(var w:c.screen.children())if(w instanceof Button b && b.getMessage().getString().contains(label))return b;
        return null;
    }
    void press(Minecraft c,String label){
        var b=button(c,label);
        check(b!=null&&b.active,label+" screen="+c.screen);
        if(b!=null&&b.active)b.onPress();
    }
    void close(Minecraft c){if(c.screen!=null)c.setScreen(null);}
    void unchanged(ServerPlayer p,Item item,String test){
        var w=p.serverLevel();
        check(w.getBlockState(origin).is(IRON_BLOCK)&&w.getBlockState(origin.above()).is(HELM)&&
            p.getMainHandItem().is(item)&&p.getMainHandItem().getCount()==1,test);
    }
    void moved(ServerPlayer p,boolean kit){
        var w=p.serverLevel();
        var hand=p.getMainHandItem();
        int air=0;
        for(int x=-2;x<=2;x++)for(int z=-4;z<=0;z++)if(z!=-4||Math.abs(x)<2)
            if(w.getBlockState(origin.offset(x,0,z)).isAir())air++;
        if(w.getBlockState(origin.above()).isAir())air++;
        var ships=org.valkyrienskies.mod.common.VSGameUtilsKt.getShipsIntersecting(w,new AABB(origin).inflate(4)).iterator();
        boolean vessel=ships.hasNext();
        check(vessel&&air==24&&(kit?hand.isEmpty():hand.is(Shuttle.RULE)&&hand.getCount()==1),
            "ship="+vessel+" cleared="+air+" kit="+kit+" hand="+hand);
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::step);}
    void step(Minecraft c){
        if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,"Keel");return;}
        if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
        switch(++tick){
        case 24 -> run(c,p->{build(p,Shuttle.RULE);recipes(p);});
        case 54 -> {
            check(c.player.getMainHandItem().is(Shuttle.RULE),"hold ruler");
            KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(71));
        }
        case 61 -> {
            check(c.screen instanceof Shipyard&&button(c,"下一步")!=null&&button(c,"返回预设")==null
                &&button(c,"装入展开器")==null,"ruler guide only");
            press(c,"下一步");press(c,"下一步");
        }
        case 66 -> photo(c,"first-plan");
        case 70 -> {close(c);Cockpit.send(51);}
        case 80 -> run(c,p->{
            check(!p.getMainHandItem().hasTag(),"preset command ignored");
            p.serverLevel().setBlock(origin.below(),DIRT.defaultBlockState(),3);
        });
        case 88 -> use(c);
        case 100 -> {
            check(c.screen==null,"scaffold refused");
            close(c);Cockpit.send(40);
        }
        case 110 -> run(c,p->{
            unchanged(p,Shuttle.RULE,"scaffold and tool retained");
            p.serverLevel().removeBlock(origin.below(),false);
        });
        case 120,155,193,313 -> use(c);
        case 131 -> {
            check(c.screen instanceof LoftDesk,"preview before tool swap");close(c);
            run(c,p->{held(p,KIT);Assembly.confirm(p);unchanged(p,KIT,"tool swap refused");held(p,Shuttle.RULE);});
        }
        case 166 -> {
            check(c.screen instanceof LoftDesk,"preview before extra block");close(c);
            run(c,p->{
                var extra=origin.east(3);var w=p.serverLevel();
                w.setBlock(extra,STONE.defaultBlockState(),3);
                Assembly.confirm(p);unchanged(p,Shuttle.RULE,"extra block refused");
                w.removeBlock(extra,false);
                Assembly.confirm(p);unchanged(p,Shuttle.RULE,"ticket spent");
            });
        }
        case 205,325 -> press(c,"检查与装配");
        case 211 -> photo(c,"first-check");
        case 214 -> press(c,"确认装配");
        case 254 -> {
            close(c);run(c,p->{moved(p,false);Assembly.confirm(p);moved(p,false);});
        }
        case 270 -> photo(c,"first-ship");
        case 285 -> {origin=origin.east(19);run(c,p->build(p,KIT));}
        case 331 -> press(c,"消耗展开器");
        case 373 -> {close(c);run(c,p->moved(p,true));}
        case 390 -> c.stop();
        }
    }
}
