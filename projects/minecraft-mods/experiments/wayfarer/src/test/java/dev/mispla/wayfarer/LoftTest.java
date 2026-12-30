package dev.mispla.wayfarer;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import org.joml.Matrix4f;

final class LoftTest {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void check(){
        var keel=BlockPos.ZERO;
        var old=GLASS.defaultBlockState();
        var next=LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        var src=new HashMap<BlockPos,BlockState>();
        for(int i=0;i<6;i++)src.put(keel.east(i),old);
        src.put(keel.above(),BARREL.defaultBlockState());
        var d=new Loft(src);
        var at=keel.east(2);
        var prior=new Loft(src);
        prior.stage(Map.of(at,next,at.east(),next,at.west(),next));
        var changed=new HashMap<>(src);
        changed.put(at.west(),next);
        changed.put(at.east(),IRON_BLOCK.defaultBlockState());
        var fresh=new Loft(changed);
        check(at.east().equals(fresh.recover(prior))&&fresh.changes().equals(Map.of(at,next)),"rebase excludes conflicts and applied changes");
        fresh.history(false);
        check(fresh.changes().isEmpty()&&fresh.model.equals(changed),"undo recovered draft without touching the new survey");
        check(d.stage(Map.of(keel,next))!=null,"keel");
        check(d.stage(Map.of(keel.above(),next,at,next))!=null && d.changes().isEmpty(),"atomic container rejection");
        check(d.stage(Map.of(at,Loft.EMPTY))==null && d.problem()!=null,"detached");
        d.history(false);
        check(d.problem()==null&&d.changes().isEmpty(),"undo removal");
        check(d.stage(Map.of(at,next))==null&&d.problem()==null,"window");
        check(!d.hasHistory(true),"history fork");
        var tagged=new ItemStack(Items.LIGHT_BLUE_STAINED_GLASS);
        tagged.setHoverName(Component.literal("protected"));
        check(d.quote(List.of(tagged,ItemStack.EMPTY)).fault()!=null,"tagged material");
        var glass=new ItemStack(Items.LIGHT_BLUE_STAINED_GLASS,6);
        check(d.quote(List.of(glass)).fault()!=null,"no room for salvaged glass");
        var bill=d.quote(List.of(glass,tagged,ItemStack.EMPTY));
        check(bill.fault()==null&&glass.getCount()==6&&bill.slots().get(0).getCount()==5
            &&bill.slots().get(2).is(Items.GLASS)&&bill.slots().get(1).hasTag(),"survival exchange");
        var kit=new ArrayList<>(Collections.nCopies(36,ItemStack.EMPTY));
        kit.set(8,glass);
        var salvage=d.quote(kit);
        check(salvage.slots().get(0).isEmpty()&&salvage.slots().get(9).is(Items.GLASS),"keep helm hand free");
        for(int j=9;j<36;j++)kit.set(j,tagged);
        check(d.quote(kit).slots().get(0).is(Items.GLASS),"last resort hotbar");
        d.history(false);d.history(true);
        check(d.model.get(at)==next && d.original(at)==old,"undo redo");
        var other=keel.north();
        check(d.stage(Map.of(at,old,other,old,keel.east(5),Loft.EMPTY))==null,"relocate");
        check(d.changes().size()==2&&d.quote(List.of()).fault()==null,"reuse material");
        var packet=new FriendlyByteBuf(Unpooled.buffer());
        try {
            Loft.write(packet,d.changes());
            check(Loft.read(packet).equals(d.changes()),"wire");
            var single=Map.of(at,next);
            for(int n=0;n<=11;n++){
                packet.clear();Loft.write(packet,single);
                if(n<10)packet.writerIndex(n);
                if(n==10)packet.setByte(9,255);
                if(n==11)packet.writeByte(0);
                check(Loft.read(packet)==null,"malformed "+n);
            }
            packet.clear();packet.writeByte(2);packet.writeBlockPos(at).writeByte(1);packet.writeBlockPos(at).writeByte(2);
            check(Loft.read(packet)==null,"duplicates");
            packet.clear();packet.writeByte(1);packet.writeBlockPos(new BlockPos(Loft.SPAN,0,0)).writeByte(1);
            check(Loft.read(packet)==null,"out of bounds");
        } finally {packet.release();}
        var large=new LinkedHashMap<BlockPos,BlockState>();
        for(int i=0;i<=128;i++)large.put(new BlockPos(i%15,1+i/15,7),next);
        check(d.stage(large)!=null&&d.changes().size()==2,"batch limit");
        for(int id=1;id<=Loft.LAST;id++){
            if(id==31||id==32)continue;
            int slot=Loft.slot(id);
            check(slot>=0&&slot<Loft.SLOTS,"invoice slot");
            if(id<31)check(Loft.code(Loft.material(id))==id,"furniture catalog");
            else if(id>=40)check(slot==32+Furnishing.of(id).ordinal(),"salon invoice");
            else check(slot==(id<37?24:25),"orientation and light must cost one type of item");
        }
        for(int i=0;i<=Loft.STOCK.size();i++)check(Loft.code(Loft.material(i))==i,"catalog");
        for(var side:Direction.values()){
            var m=new Matrix4f().translation(201,121,165).scale(17,-17,2);
            switch(side){
                case WEST->m.rotateY((float)Math.PI/2);
                case EAST->m.rotateY((float)-Math.PI/2);
                case NORTH->m.rotateY((float)Math.PI);
                case UP->m.rotateX((float)Math.PI/2);
                case DOWN->m.rotateX((float)-Math.PI/2);
                default->{}
            }
            m.translate(-.5f,-.5f,-.5f);
            var cells=List.of(keel.relative(side.getOpposite()),keel,keel.relative(side));
            var hit=BlockPick.find(m,cells,9,201,121);
            check(hit!=null&&hit.at().equals(cells.get(2))&&hit.side()==side,"visible face "+side+" "+hit);
            if(side==Direction.UP)check(BlockPick.find(m,cells,0,201,121).at().equals(keel),"cut plane");
            check(BlockPick.find(m,cells,9,50,90)==null,"empty canvas");
        }
        System.out.println("Loft checks passed: six faces, cut plane, group undo, material balance, protected slots, wire limits");
    }
}
