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
    static final BlockState EMPTY=AIR.defaultBlockState();
    static int code(BlockState s) {
        if(s==EMPTY)return 0;
        int id=STOCK.indexOf(s.getBlock());
        return id<0 || STOCK.get(id).defaultBlockState()!=s ? -1:id+1;
    }
    static BlockState material(int code){return code==0?EMPTY:STOCK.get(code-1).defaultBlockState();}
    static boolean fits(BlockPos pos){
        return Math.abs(pos.getX())<=15 && Math.abs(pos.getZ())<=15 && pos.getY()>=0 && pos.getY()<=15;
    }
    static void write(FriendlyByteBuf buf,Map<BlockPos,BlockState> edit) {
        buf.writeByte(edit.size());
        edit.forEach((p,s)->buf.writeByte(p.getX()).writeByte(p.getY()).writeByte(p.getZ()).writeByte(code(s)));
    }
    static Map<BlockPos,BlockState> read(FriendlyByteBuf buf) {
        if(!buf.isReadable())return null;
        int count=buf.readUnsignedByte();
        if(count<1||count>LIMIT||buf.readableBytes()!=4*count)return null;
        var edit=new LinkedHashMap<BlockPos,BlockState>();
        for(int i=0;i<count;i++){
            var pos=new BlockPos(buf.readByte(),buf.readByte(),buf.readByte());
            int id=buf.readUnsignedByte();
            if(!fits(pos)||pos.equals(BlockPos.ZERO)||id>STOCK.size()||edit.put(pos,material(id))!=null)return null;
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
    boolean hasHistory(boolean forward){return !(forward?redo:undo).isEmpty();}
    void history(boolean forward) {
        if(!hasHistory(forward))return;
        var stroke=(forward?redo:undo).pop();
        for(var s:stroke)put(s.at,forward?s.after:s.before);
        (forward?undo:redo).push(stroke);
    }
    String problem(){
        if(model.size()<5||model.size()>Assembly.LIMIT)return "基地需要 5 至 2048 格";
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
        var due=new int[STOCK.size()];
        delta.forEach((pos,to)->{
            int old=code(original(pos)),next=code(to);
            if(old>0)due[old-1]--;
            if(next>0)due[next-1]++;
        });
        return due;
    }
    record Quote(List<ItemStack> slots,String fault) {}
    Quote quote(List<ItemStack> items) {
        var slots=new ArrayList<ItemStack>(items.size());
        for(var stack:items)slots.add(stack.copy());
        var due=bill();
        for(int i=0;i<due.length;i++)if(due[i]>0){
            var block=STOCK.get(i);
            for(var stack:slots){
                if(due[i]==0)break;
                if(!stack.is(block.asItem())||stack.hasTag())continue;
                int take=Math.min(stack.getCount(),due[i]);
                stack.shrink(take);due[i]-=take;
            }
            if(due[i]>0)return new Quote(List.of(),"还缺 "+block.getName().getString()+" × "+due[i]);
        }
        for(int i=0;i<due.length;i++)if(due[i]<0){
            var item=STOCK.get(i).asItem();
            for(var stack:slots)if(stack.is(item)&&!stack.hasTag()){
                int n=Math.min(-due[i],Math.max(0,stack.getMaxStackSize()-stack.getCount()));
                stack.grow(n);due[i]+=n;
            }
            for(int j=0;j<slots.size()&&due[i]<0;j++)if(slots.get(j).isEmpty()){
                int n=Math.min(-due[i],item.getMaxStackSize());
                slots.set(j,new ItemStack(item,n));due[i]+=n;
            }
            if(due[i]<0)return new Quote(List.of(),"背包装不下拆回的材料");
        }
        return new Quote(slots,null);
    }
}
