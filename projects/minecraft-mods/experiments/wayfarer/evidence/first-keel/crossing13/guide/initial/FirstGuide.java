package dev.mispla.wayfarer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.*;
import net.minecraft.world.phys.*;
import org.lwjgl.glfw.GLFW;

/** A separate fresh world for the earliest clue, no commands or inventory grants. */
public final class FirstGuide extends SurvivalTrail {
    final String[] steps={"root","measure","helm","motor"};
    AdvancementsScreen book;
    @Override void run(Minecraft c){
        if(System.getenv("RESUME")!=null)throw new IllegalStateException("fresh world only");
        if(stage==2&&c.player!=null&&c.level!=null&&goal!=null){
            var p=c.player;
            if(Vec3.atCenterOf(goal).subtract(p.getEyePosition()).horizontalDistance()<1.6){
                for(int dy:new int[]{0,-1,-2}){
                    var b=goal.above(dy);
                    if(!c.level.getBlockState(b).is(BlockTags.LOGS))continue;
                    look(c,b,true);
                    if(p.pick(4.4,1,false) instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(b)){
                        goal=b;break;
                    }
                }
            }
        }
        if(stage<5||stage==9){super.run(c);return;}
        age++;
        if(age>285){log("timeout "+stage);c.stop();return;}
        if(c.player==null||c.level==null)return;
        var guide=c.getConnection().getAdvancements();
        var tree=guide.getAdvancements();
        var root=tree.get(new ResourceLocation("wayfarer","journey/root"));
        if(stage==5){
            int i=first(c,ItemTags.PLANKS);
            if(i<0||root==null)return;
            if(age==32){log("new planks "+c.player.getInventory().getItem(i));shot(c,"notice");}
            if(age<122)return;
            book=new AdvancementsScreen(guide); c.setScreen(book);
            guide.setSelectedTab(root,true);
            log("selected "+root.getDisplay().getTitle().getString()+" t="+c.level.getGameTime());
            next(6);return;
        }
        if(stage==6&&c.screen==book){
            int index=(age-1)/23;
            if(index>=steps.length){book.onClose();try{RoomProbe.observe();}catch(Throwable e){log("survey error "+e);}next(9);return;}
            if(age%23==5){
                int minX=1000,maxX=0,minY=1000,maxY=0;
                for(String name:steps){
                    var node=tree.get(new ResourceLocation("wayfarer","journey/"+name));
                    if(node==null){log("missing "+name);next(9);return;}
                    var w=book.getAdvancementWidget(node);
                    if(w==null){log("no widget "+name);next(9);return;}
                    minX=Math.min(minX,w.getX());maxX=Math.max(maxX,w.getX()+28);
                    minY=Math.min(minY,w.getY());maxY=Math.max(maxY,w.getY()+27);
                }
                var node=tree.get(new ResourceLocation("wayfarer","journey/"+steps[index]));
                var widget=book.getAdvancementWidget(node);
                int x=(book.width-252)/2+9+117-(minX+maxX)/2+widget.getX()+13;
                int y=(book.height-140)/2+18+56-(minY+maxY)/2+widget.getY()+13;
                double s=c.getWindow().getGuiScale();
                GLFW.glfwSetCursorPos(c.getWindow().getWindow(),x*s,y*s);
                log("hover "+steps[index]+" "+x+","+y+" "+node.getDisplay().getDescription().getString());
            }
            if(age%23==20)shot(c,steps[index]);
        }
    }
}
