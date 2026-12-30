package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;

/** A draft is a sparse delta against one survey. Positions are always keel-relative.
 * The wire format contains no item stacks, world IDs, custom states or block entity data. */
final class Loft {
    static final int LIMIT=128;
    static final List<Block> STOCK=List.of(
        SPRUCE_PLANKS, DARK_OAK_PLANKS, OAK_PLANKS, BIRCH_PLANKS, MANGROVE_PLANKS, WARPED_PLANKS, CHERRY_PLANKS, BAMBOO_PLANKS,
        GLASS, LIGHT_BLUE_STAINED_GLASS, CYAN_STAINED_GLASS, WHITE_STAINED_GLASS, BLACK_STAINED_GLASS, SEA_LANTERN, SHROOMLIGHT, OCHRE_FROGLIGHT,
        SMOOTH_QUARTZ, WHITE_CONCRETE, CYAN_TERRACOTTA, BRICKS, STONE_BRICKS, POLISHED_DEEPSLATE, CUT_COPPER, OXIDIZED_CUT_COPPER);
    // Slots 24 and 25 are the desk and lamp. Save IDs 25..32 predate the interior palette.
    private static final List<Block> HOME=List.of(CRAFTING_TABLE,BOOKSHELF,CARTOGRAPHY_TABLE,SMITHING_TABLE,WHITE_WOOL,RED_WOOL);
    // The old four crown IDs remain bright. Append dim and dark variants
    // only to construction packets. Rig and rail saves keep their old bounds.
    static final int LAST_SOCKET=RigPlan.LAST_LINK;
    static final int RIG=32+Furnishing.ALL.length, SLOTS=RIG+RigPlan.Kind.values().length, DESK=33, LAMP=37, LAST=Furnishing.LAST;
    static int slot(int id){
        if(id>=RigPlan.FIRST)return RIG+RigPlan.Kind.of(id).ordinal();
        if(id>=Furnishing.FIRST)return 32+Furnishing.of(id).ordinal();
        return id>=LAMP?25:id>=DESK?24:id>=25?id+1:id-1;}
    static Block sample(int slot){
        if(slot>=RIG)return switch(slot-RIG){case 0->Wayfarer.ARM;case 1->Wayfarer.BELT;
            case 2->Wayfarer.FAN;case 3->Wayfarer.DUCT;case 4->Wayfarer.FOIL;case 5->Wayfarer.WALK;
            default->throw new IllegalArgumentException("unknown workshop slot");};
        if(slot>=32)return Furnishing.ALL[slot-32].block();
        return slot<24?STOCK.get(slot):slot==24?Wayfarer.DESK:slot==25?Wayfarer.LAMP:HOME.get(slot-26);
    }
    static final BlockState EMPTY=AIR.defaultBlockState();
    // A dry, fixed landing needs no support from the adjacent wall. Do not
    // infer this from the shape alone (torches, signs and doors can detach).
    static boolean fixedStep(BlockState s){
        var type=s.getBlock().getClass();
        return (type==SlabBlock.class||type==StairBlock.class)&&s.getFluidState().isEmpty();
    }
    static int code(BlockState s) {
        if(s==EMPTY)return 0;
        if(s.getBlock() instanceof RigSocket socket){
            int facing=socket.kind.code(s.getValue(Interior.FRONT));
            if(socket.kind==RigPlan.Kind.FOIL)return RigSocket.link(s).code(facing);
            return socket.kind==RigPlan.Kind.FAN?facing+4*(2-s.getValue(Interior.LIGHT)):facing;
        }
        if(s.getBlock() instanceof Furniture f)return f.kind.encode(s);
        if(s.getBlock() instanceof Interior.Desk)return DESK+s.getValue(Interior.FRONT).get2DDataValue();
        if(s.getBlock() instanceof Interior.Lamp)return LAMP+s.getValue(Interior.LIGHT);
        int i=HOME.indexOf(s.getBlock());
        if(i>=0&&s==HOME.get(i).defaultBlockState())return 25+i;
        int id=STOCK.indexOf(s.getBlock());
        return id<0 || STOCK.get(id).defaultBlockState()!=s ? -1:id+1;
    }
    static BlockState material(int id){
        if(id==0)return EMPTY;
        if(id>=RigPlan.FIRST){
            var kind=RigPlan.Kind.of(id);
            int shade=kind==RigPlan.Kind.FAN?(id-kind.first)/4:0;
            var s=sample(slot(id)).defaultBlockState().setValue(Interior.FRONT,kind.face(id-4*shade));
            if(kind==RigPlan.Kind.FOIL)return s.setValue(RigSocket.LINK,RigPlan.Link.of(id).ordinal());
            return shade==0?s:s.setValue(Interior.LIGHT,2-shade);
        }
        if(id>=Furnishing.FIRST)return Furnishing.of(id).state(id);
        if(id>=LAMP)return Wayfarer.LAMP.defaultBlockState().setValue(Interior.LIGHT,id-LAMP);
        if(id>=DESK)return Wayfarer.DESK.defaultBlockState().setValue(Interior.FRONT,Direction.from2DDataValue(id-DESK));
        return sample(slot(id)).defaultBlockState();
    }
    // A local offset cannot exceed the entire VS chunk claim. Actual ownership,
    // world height and neighbouring cells are checked again at the work site.
    static final int SPAN=org.valkyrienskies.core.api.ships.properties.ChunkClaim.DIAMETER*16;
    static boolean fits(BlockPos pos){
        return Math.abs((long)pos.getX())<SPAN && Math.abs((long)pos.getZ())<SPAN &&
            pos.getY()>=0 && pos.getY()<=net.minecraft.world.level.dimension.DimensionType.MAX_Y;
    }
    static void write(FriendlyByteBuf buf,Map<BlockPos,BlockState> edit) {
        buf.writeByte(edit.size());
        edit.forEach((p,s)->buf.writeBlockPos(p).writeByte(code(s)));
    }
    static Map<BlockPos,BlockState> read(FriendlyByteBuf buf) {
        if(!buf.isReadable())return null;
        int count=buf.readUnsignedByte();
        if(count<1||count>LIMIT||buf.readableBytes()!=9*count)return null;
        var edit=new LinkedHashMap<BlockPos,BlockState>();
        for(int i=0;i<count;i++){
            var pos=buf.readBlockPos();
            int id=buf.readUnsignedByte();
            if(!fits(pos)||pos.equals(BlockPos.ZERO)||id>LAST_SOCKET||id==31||id==32||edit.put(pos,material(id))!=null)return null;
        }
        return edit;
    }

    private final Map<BlockPos,BlockState> survey;
    private final LinkedHashMap<BlockPos,BlockState> delta=new LinkedHashMap<>();
    final Map<BlockPos,BlockState> model;
    private record Stroke(BlockPos at, BlockState before, BlockState after) {}
    private final Deque<List<Stroke>> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    Loft(Map<BlockPos,BlockState> source) {
        survey=Map.copyOf(source);
        model=new LinkedHashMap<>(source);
    }
    Map<BlockPos,BlockState> changes(){return Collections.unmodifiableMap(delta);}
    BlockState original(BlockPos pos){return survey.getOrDefault(pos,EMPTY);}
    private void put(BlockPos pos,BlockState state){
        if(state==EMPTY)model.remove(pos);else model.put(pos,state);
        if(original(pos)==state)delta.remove(pos);else delta.put(pos,state);
    }
    String stage(Map<BlockPos,BlockState> edits) {
        var strokes=new ArrayList<Stroke>();
        int size=delta.size();
        for(var e:edits.entrySet()){
            var pos=e.getKey();
            if(!fits(pos))return "越过整备范围";
            if(pos.equals(BlockPos.ZERO))return "请保留龙骨";
            var old=model.getOrDefault(pos,EMPTY);
            if(code(old)<0||code(e.getValue())<0)return "这类方块请在基地上亲手改造";
            if(old==e.getValue())continue;
            if(e.getValue()==original(pos))size--;else if(!delta.containsKey(pos))size++;
            strokes.add(new Stroke(pos.immutable(),old,e.getValue()));
        }
        if(size>LIMIT)return "每次最多改动 128 格";
        if(strokes.isEmpty())return "这里已经是所选材料";
        for(var s:strokes)put(s.at,s.after);
        if(undo.size()>=128)undo.removeLast();
        undo.push(strokes);redo.clear();
        return null;
    }
    // Rebase only untouched targets. A new occupant is never replaced by
    // simply pressing Confirm again, even when it is the same kind of lamp.
    BlockPos recover(Loft old){
        var safe=new LinkedHashMap<BlockPos,BlockState>();
        BlockPos conflict=null;
        for(var e:old.changes().entrySet()){
            var pos=e.getKey();
            if(original(pos)==e.getValue())continue;
            if(original(pos)==old.original(pos))safe.put(pos,e.getValue());
            else if(conflict==null)conflict=pos;
        }
        if(!safe.isEmpty())stage(safe);
        return conflict;
    }

    boolean hasHistory(boolean forward){return !(forward?redo:undo).isEmpty();}
    void history(boolean forward) {
        if(!hasHistory(forward))return;
        var stroke=(forward?redo:undo).pop();
        for(var s:stroke)put(s.at,forward?s.after:s.before);
        (forward?undo:redo).push(stroke);
    }
    String problem(){
        if(model.size()<5)return "基地至少需要 5 格";
        var remaining=new HashSet<>(model.keySet());
        var q=new ArrayDeque<BlockPos>();
        if(remaining.remove(BlockPos.ZERO))q.add(BlockPos.ZERO);
        while(!q.isEmpty()){
            var p=q.removeFirst();
            for(var d:Direction.values()){
                var n=p.relative(d);
                if(remaining.remove(n))q.addLast(n);
            }
        }
        return remaining.isEmpty()?null:"有 "+remaining.size()+" 格未接回基地";
    }

    /** Net costs. A dismantled panel can move across the ship in the same operation. */
    int[] bill(){
        var due=new int[SLOTS];
        delta.forEach((pos,to)->{
            int old=code(original(pos)),next=code(to);
            if(old>0)due[slot(old)]--;
            if(next>0)due[slot(next)]++;
        });
        return due;
    }
    record Quote(List<ItemStack> slots,String fault) {}
    Quote quote(List<ItemStack> items) {
        var slots=new ArrayList<ItemStack>(items.size());
        for(var stack:items)slots.add(stack.copy());
        var due=bill();
        for(int i=0;i<due.length;i++)if(due[i]>0){
            var block=sample(i);
            for(var stack:slots){
                if(due[i]==0)break;
                if(!stack.is(block.asItem())||stack.hasTag())continue;
                int take=Math.min(stack.getCount(),due[i]);
                stack.shrink(take);due[i]-=take;
            }
            if(due[i]>0)return new Quote(List.of(),"还缺 "+block.getName().getString()+" × "+due[i]);
        }
        for(int i=0;i<due.length;i++)if(due[i]<0){
            var item=sample(i).asItem();
            for(var stack:slots)if(stack.is(item)&&!stack.hasTag()){
                int n=Math.min(-due[i],Math.max(0,stack.getMaxStackSize()-stack.getCount()));
                stack.grow(n);due[i]+=n;
            }
            // Keep an empty hand free for the next lamp, seat or helm.
            // Fill the pack before opening another stack on the hotbar.
            int start=slots.size()==36?9:0;
            for(int offset=0;offset<slots.size()&&due[i]<0;offset++){
                int j=(start+offset)%slots.size();
                if(!slots.get(j).isEmpty())continue;
                int n=Math.min(-due[i],item.getMaxStackSize());
                slots.set(j,new ItemStack(item,n));due[i]+=n;
            }
            if(due[i]<0)return new Quote(List.of(),"背包装不下拆回的材料");
        }
        return new Quote(slots,null);
    }
}
