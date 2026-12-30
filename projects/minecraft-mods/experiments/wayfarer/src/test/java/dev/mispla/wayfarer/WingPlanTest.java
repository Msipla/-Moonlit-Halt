package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import org.joml.Vector3f;

/** Tests the matrices used by both the editor and the live renderer, without opening a window. */
final class WingPlanTest {
    private static void check(boolean ok,String event) {if(!ok)throw new AssertionError(event);}

    static void check() {
        var arch=WingPlan.EXAMPLES.get(0);
        for(var p:WingPlan.EXAMPLES) {
            check(p.equals(WingPlan.decode(p.encode())) && p.equals(p.mirrored().mirrored()),"pattern round trip");
            for(int i=0;i<WingPlan.BYTES;i++) {
                var bad=p.encode();bad[i]=-1;
                check(WingPlan.decode(bad)==null,"invalid field "+i);
            }
        }
        check(WingPlan.decode(Arrays.copyOf(arch.encode(),WingPlan.BYTES-1))==null,"truncated packet");
        check(arch.paint(3,0,0).issue()!=null,"missing axis");
        var narrow=new WingPlan("0001000"+"0".repeat(42),7,0,0,0);
        check(narrow.issue()==null && narrow.paint(0,1,2).issue()!=null,"detached panel");
        var mask=new byte[WingPlan.CELLS];
        mask[WingPlan.column(0,4)]=4;
        check(arch.obstruction(mask).equals(new BlockPos(0,2,-4)),"hidden swing");
        var slide=arch.alternative(mask);
        check(slide.turns()==2 && slide.tiles().equals(arch.tiles()) && slide.obstruction(mask)==null,"alternative");
        mask[WingPlan.column(0,1)]=1;
        check(arch.alternative(mask)==null,"occupied landing");
        int count=0;
        for(int deck=1;deck<=7;deck++)for(int wall=0;wall<=7-deck;wall++)for(int flip=0;flip<4;flip++) {
            var p=new WingPlan("1".repeat(49),deck,wall,flip,21);
            int roof=7-deck-wall;
            boolean legal=roof==0||wall>=2&&roof<=deck;
            check((p.issue()==null)==legal,"seams");
            if(legal){motion(p);count++;}
        }
        for(var p:WingPlan.EXAMPLES)motion(p);
        var t=new CompoundTag();var data=new CompoundTag();
        t.putLong("Root",new BlockPos(-2,0,1).asLong());t.putByte("Side",(byte)1);
        t.putByteArray("Plan",arch.encode());t.putBoolean("Open",true);
        var list=new net.minecraft.nbt.ListTag();list.add(t);data.put("WingPlans",list);
        var w=new Wings();w.read(data,false);
        check(w.status()==5 && !w.moving(),"cold open");
        var saved=new CompoundTag();w.write(saved,false);w.read(saved,false);
        check(w.design(new BlockPos(-2,0,1)).equals(arch)&&w.out(),"design lost");
        var view=new CompoundTag();w.write(view,true);
        var client=new Wings();client.read(view,true);
        check(client.visible().size()==1&&!client.moving(),"locked wing missing from client");
        var visible=client.visible().get(0);
        check(client.tiles(visible).equals(arch.layout()),"locked layout changed");
        check(!view.contains("WingPlans"),"draft sent to client");
        client.read(new CompoundTag(),true);
        check(client.visible().isEmpty(),"stale wing after stowing");
        // On the stern the two folded crowns reserve one lane each.
        var bay=new WingPlan("0011111"+"0021112"+"0021512"+"0043334"+"0043334"+"0024542"+"0004440",3,2,3,21);
        check(bay.issue()==null,"stern joints");
        motion(bay);
        var lamps=bay.layout();
        var emitter=lamps.stream().filter(tile->tile.ink()==5).findFirst().orElseThrow();
        int dark=net.minecraft.client.renderer.LightTexture.pack(3,8);
        check(WingRenderer.illumination(bay,lamps,emitter,0,dark)==dark,"unseen panel contributed light");
        check(WingRenderer.illumination(bay,lamps,emitter,bay.ticks(),dark)
            ==net.minecraft.client.renderer.LightTexture.pack(14,8),"light lost on lock");
        var root=new BlockPos(1,1,2);
        for(int x:new int[]{-3,3}){
            var fan=new RigPlan.Mount(new BlockPos(x,2,2),RigPlan.Kind.FAN,Direction.SOUTH);
            var swept=fan.space(Hull.Mode.SEA,Hull.Mode.SEA);
            for(var column:bay.envelope()){
                var at=Parlor.cell(root,Direction.SOUTH,column.x(),column.depth());
                for(int y=column.min();y<=column.max();y++)check(!swept.contains(at.above(y)),"fan lane");
            }
        }
        t.putLong("Start",220);t.putBoolean("Deploy",false);data.put("WingMotion",t);
        w.read(data,true);check(w.status()==6 && w.animation().tick(227)==arch.ticks()-7,"reverse");
        check(w.visible().equals(List.of(w.animation().mount())),"retracting wing not masked");
        var disk=new CompoundTag();w.write(disk,false);w.read(disk,false);check(!w.out(),"motion survived on disk");
        System.out.println("Wing checks passed: "+count+" full layouts, three cutouts, clearance, four bearings, editing and NBT");
    }

    private static void motion(WingPlan p) {
        var columns=new HashMap<Integer,WingPlan.Column>();
        for(var c:p.envelope()){
            check(c.depth()>=1 && c.depth()<=7 && c.max()<=7 && c.min()>=0,"outside survey");
            columns.put(WingPlan.column(c.x(),c.depth()),c);
        }
        var root=new BlockPos(1,2,4);
        for(var side:Direction.Plane.HORIZONTAL){
            var cells=new HashSet<BlockPos>();
            for(var tile:p.layout()){
                var pos=tile.pos(root,side);
                check(cells.add(pos),"duplicate target");
                var pose=new PoseStack();
                ParlorRenderer.orient(root,side,pose);
                check(WingRenderer.position(pose,p,tile,p.ticks()),"missing tile");
                var point=pose.last().pose().transformPosition(.5f,.5f,.5f,new Vector3f());
                check(point.distance(pos.getX()+.5f,pos.getY()+.5f,pos.getZ()+.5f)<.0001,"lock");
            }
        }
        var pose=new PoseStack();
        var point=new Vector3f();
        for(var tile:p.layout()){
            var last=new Vector3f();
            boolean visible=false;
            int stage=tile.stage();
            for(int h=0;h<=p.duration(stage)*2;h++){
                pose.pushPose();
                if(WingRenderer.position(pose,p,tile,p.begins(stage)+h*.5f)) {
                    var transform=pose.last().pose();
                    check(transform.determinant()>0,"inverted");
                    for(int i=0;i<4;i++) {
                        float t=(i&1)==0?.001f:.999f, s=i<2?.001f:.999f;
                        float y=stage==0?.8125f+.1875f*t:stage==1?t:.1875f*t;
                        float z=stage==1?.1875f*s:s;
                        transform.transformPosition(.5f,y,z,point);
                        int depth=(int)Math.floor(-.5-point.z)+1;
                        var c=columns.get(WingPlan.column(tile.x(),depth));
                        check(c!=null && point.y>=c.min() && point.y<=c.max()+1,"swept outside envelope");
                    }
                    if(visible)check(last.distance(point)<.85f,"discontinuous fold");
                    last.set(point);visible=true;
                } else check(!visible,"panel vanished");
                pose.popPose();
            }
        }
    }
}
