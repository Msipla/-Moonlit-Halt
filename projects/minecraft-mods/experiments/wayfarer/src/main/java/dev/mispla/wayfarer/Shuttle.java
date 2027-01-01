package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** A captive linear slide. The housing alone owns the payload, even across a save. */
final class Shuttle extends BaseEntityBlock {
    /** An accepted item has left the tray. Optional visual cue, never a second transfer. */
    interface Landing { void fromShuttle(Direction travel); }
    static final int MAX=6;
    static final DirectionProperty FACE=BlockStateProperties.FACING;
    static final Shuttle TRAY=new Shuttle(false), GATE=new Shuttle(true);
    static final Stroke STROKE=new Stroke();
    static final Item RULE=new Item(new Item.Properties().stacksTo(1)){
        @Override public InteractionResult useOn(UseOnContext ctx){
            var w=ctx.getLevel();var pos=ctx.getClickedPos();
            if(!ctx.isSecondaryUseActive())return InteractionResult.PASS;
            if(ctx.getHand()==InteractionHand.MAIN_HAND&&w.getBlockEntity(pos) instanceof Carousel.Wheel wheel){
                if(ctx.getPlayer() instanceof ServerPlayer p)wheel.redirect(p,ctx.getClickLocation());
                return InteractionResult.sidedSuccess(w.isClientSide);
            }
            if(!(w.getBlockEntity(pos) instanceof Unit u))return InteractionResult.PASS;
            if(ctx.getPlayer() instanceof ServerPlayer p)u.use(p,false);
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
        @Override public void appendHoverText(ItemStack stack,Level w,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("tooltip.wayfarer.link_rule").withStyle(ChatFormatting.AQUA));
        }
    };
    static BlockEntityType<Unit> TYPE;
    private final boolean gate;
    private Shuttle(boolean gate){
        super(Properties.of().strength(2.5f).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).noOcclusion());
        this.gate=gate;
    }
    static void register(){
        part("shuttle",TRAY);part("shutter",GATE);
        Registry.register(BuiltInRegistries.BLOCK,Wayfarer.id("slide_stroke"),STROKE);
        Registry.register(BuiltInRegistries.ITEM,Wayfarer.id("link_rule"),RULE);
        TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,Wayfarer.id("shuttle"),
            FabricBlockEntityTypeBuilder.create(Unit::new,TRAY,GATE).build());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
            .register(e->{e.accept(TRAY);e.accept(GATE);e.accept(RULE);});
    }
    private static void part(String name,Block block){
        Registry.register(BuiltInRegistries.BLOCK,Wayfarer.id(name),block);
        Registry.register(BuiltInRegistries.ITEM,Wayfarer.id(name),new BlockItem(block,new Item.Properties()));
    }
    @Override public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable(gate?"tooltip.wayfarer.shutter":"tooltip.wayfarer.shuttle").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.stroke").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(gate?"tooltip.wayfarer.shutter_signal":"tooltip.wayfarer.distribute")
                .withStyle(ChatFormatting.GRAY));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(FACE,gate?c.getClickedFace():c.getHorizontalDirection().getOpposite());
    }
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){
        return gate?Shapes.block():box(0,0,0,16,9,16);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Unit(p,s);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> t){
        return w.isClientSide?createTickerHelper(t,TYPE,(world,pos,state,u)->u.animate())
                :createTickerHelper(t,TYPE,(world,pos,state,u)->u.tick((ServerLevel)world));
    }
    @Override public void onRemove(BlockState s,Level w,BlockPos pos,BlockState next,boolean moving){
        if(!next.is(this)&&!w.isClientSide&&w.getBlockEntity(pos) instanceof Unit u){
            u.release();
            if(!u.empty())Containers.dropItemStack(w,pos.getX(),pos.getY(),pos.getZ(),u.load);
            u.load=ItemStack.EMPTY;
        }
        super.onRemove(s,w,pos,next,moving);
    }
    @Override public void neighborChanged(BlockState s,Level w,BlockPos p,Block block,BlockPos from,boolean moved){
        if(w.isClientSide||!(w.getBlockEntity(p) instanceof Unit u))return;
        boolean power=w.hasNeighborSignal(p);
        if(u.powered!=power){
            u.powered=power;u.setChanged();
            if(u.signal!=Linkage.Signal.PULSE){
                u.pending=!u.parked;
            }else if(power)Linkage.order(u,false);
        }
    }
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos pos){
        return w.getBlockEntity(pos) instanceof Unit u&&u.extended()?15:0;
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp&&w.getBlockEntity(pos) instanceof Unit u)u.use(sp,false);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    enum Route {
        DIRECT, ROUND, NEAREST;
        Route toggle(Route requested){return this==requested?DIRECT:requested;}
        int next(int length,int last,java.util.function.IntPredicate accepts){
            return Linkage.nextStop(length,this==NEAREST?0:last,accepts);
        }
        static Route read(CompoundTag n){
            if(!n.getBoolean("Distribute"))return DIRECT;
            return n.getBoolean("Nearest")?NEAREST:ROUND;
        }
    }

    // The cursor is independent of the world clock and never written to the save.
    static final class StrokeClock {
        private int pose;
        void read(int step,int direction){
            pose=direction==0?step:direction>0?Math.max(step,pose):Math.min(step,pose);
        }
        void tick(int motion,int duration){pose=Mth.clamp(pose+motion,0,duration);}
        double at(int motion,double time){return pose+motion*(time-Math.floor(time));}
    }

    static final class Unit extends BlockEntity implements WorldlyContainer {
        private int length,step;
        private final StrokeClock cursor=new StrokeClock();
        private long stamp;
        private int motion;
        private boolean powered,feed;
        private Route route=Route.DIRECT;
        private int lastStop,stop;
        private Linkage.Signal signal=Linkage.Signal.PULSE;
        private boolean pending;
        private ItemStack load=ItemStack.EMPTY;
        private BlockPos obstruction;
        BlockPos before,after;
        boolean rest,parked;
        Linkage.Job job=Linkage.Job.IDLE;

        Unit(BlockPos pos,BlockState state){super(TYPE,pos,state);length=gate()?1:2;}
        boolean gate(){return getBlockState().is(GATE);}
        Direction face(){return getBlockState().getValue(FACE);}
        public boolean requestStow(ServerPlayer player){return Linkage.stow(player,this);}
        public boolean readyForAssembly(){return stowed()&&empty()&&Linkage.idle(this);}
        public List<BlockPos> links(){
            var out=new ArrayList<BlockPos>(2);
            if(before!=null)out.add(worldPosition.offset(before));
            if(after!=null)out.add(worldPosition.offset(after));
            return out;
        }
        public boolean stowed(){return step==0&&motion==0&&job==Linkage.Job.IDLE&&!feed&&!pending;}
        boolean empty(){return load.isEmpty();}
        boolean extended(){return motion==0&&step==duration();}
        public BlockPos blockedAt(){return obstruction==null?null:worldPosition.offset(obstruction);}
        String location(BlockPos target){
            return VSGameUtilsKt.isBlockInShipyard(level,worldPosition)
                ?Linkage.relative(face(),target.subtract(worldPosition)):target.toShortString();
        }
        int reach(){return stop==0?length:stop;}
        boolean distributing(){return route!=Route.DIRECT;}
        Route route(){return route;}
        Linkage.Signal signal(){return signal;}
        boolean atEmptyStop(){
            return job==Linkage.Job.IDLE&&!parked&&!pending&&!feed&&signal==Linkage.Signal.PULSE
                    &&obstruction==null&&empty()&&!moving()&&(rest?step==0:extended());
        }
        boolean awaitingBin(){return distributing()&&stop==0&&!empty()&&step==0&&obstruction!=null&&obstruction.getY()<0;}
        boolean waitingAlone(){
            // A linked group may already have opened a gate. It must return in reverse order.
            return awaitingBin()&&before==null&&after==null&&job==Linkage.Job.OUT&&!moving()&&!parked;
        }
        boolean carryingTo(int n){return !empty()&&stop!=0&&stop==n;}
        List<BlockPos> sweep(){
            var path=new ArrayList<BlockPos>(reach());
            for(int n=1;n<=reach();n++)path.add(worldPosition.relative(face(),n));
            return path;
        }
        int length(){return length;}
        int duration(){return 10+reach()*9;}
        boolean moving(){return motion!=0;}
        // Client movement is local. The server alone decides when a path stops or clears.
        void animate(){
            if(moving()&&obstruction==null)cursor.tick(motion,duration());
        }
        float distance(double time){
            double pose=level!=null&&level.isClientSide?cursor.at(obstruction==null?motion:0,time):step;
            return reach()*SlidePlan.ease(pose/duration());
        }
        private void changed(){
            setChanged();
            if(level!=null&&!level.isClientSide){
                stamp=level.getGameTime();
                level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
            }
        }
        void block(BlockPos at){
            BlockPos rel=at==null?null:at.subtract(worldPosition);
            if(Objects.equals(rel,obstruction))return;
            obstruction=rel;changed();
            if(at!=null)sound(SoundEvents.CHAIN_HIT,.67f);
        }
        private void sound(SoundEvent event,float pitch){
            level.playSound(null,worldPosition,event,SoundSource.BLOCKS,.32f,pitch);
        }
        private void tick(ServerLevel w){
            if(pending&&w.getGameTime()%2==0&&Linkage.follow(this,signal,powered)){
                pending=false;setChanged();
            }
            if(moving()){
                if(obstruction!=null&&w.getGameTime()%5!=0)return;
                if(!reserve(w))return;
                step+=motion;
                setChanged();
                if(step==duration()||step==0){
                    motion=0;
                    if(step==0){release();stop=0;}
                    changed();
                    w.updateNeighbourForOutputSignal(worldPosition,getBlockState().getBlock());
                    sound(Wayfarer.PAWL,step==0?.92f:1.16f);
                }
                return;
            }
            if(feed&&w.getGameTime()%5==0&&!empty()&&step==0)Linkage.startFeed(this);
            if(before==null&&job!=Linkage.Job.IDLE)Linkage.advance(this);
        }
        boolean drive(boolean extend){
            if(moving())return false;
            if(extend?extended():step==0){
                if(!extend&&stop!=0){stop=0;changed();}
                block(null);return true;
            }
            if(obstruction!=null&&level.getGameTime()%5!=0)return false;
            if(extend&&distributing()&&!empty()&&stop==0){
                stop=route.next(length,lastStop,n->{
                    var dest=bin(n);
                    return dest!=null&&Linkage.receiver(dest,load,Direction.UP)>=0;
                });
                if(stop==0){block(worldPosition.relative(face(),lastStop%length+1).below());return false;}
            }
            if(!reserve((ServerLevel)level))return false;
            motion=extend?1:-1;changed();
            sound(Wayfarer.SERVO,extend?1.17f:1.36f);
            return false;
        }
        private boolean reserve(ServerLevel w){
            var path=sweep();
            BlockPos stop=ShuttleSpace.check(w,this,path);
            if(stop!=null){block(stop);return false;}
            for(int i=0;i<path.size();i++){
                BlockPos p=path.get(i);
                var s=w.getBlockState(p);
                if(!s.isAir()&&!Stroke.owns(s,face(),i+1)){block(p);return false;}
            }
            for(int i=0;i<path.size();i++){
                BlockPos p=path.get(i);
                if(Stroke.owns(w.getBlockState(p),face(),i+1))continue;
                if(!w.getBlockState(p).isAir()||!w.setBlock(p,STROKE.defaultBlockState().setValue(FACE,face())
                        .setValue(Stroke.INDEX,i+1),Block.UPDATE_ALL)){
                    if(step==0)release();
                    block(p);return false;
                }
            }
            block(null);return true;
        }
        private void release(){
            for(int n=1;n<=reach();n++){
                var p=worldPosition.relative(face(),n);
                if(level.hasChunkAt(p)&&Stroke.owns(level.getBlockState(p),face(),n))level.removeBlock(p,false);
            }
        }

        private void configure(ServerPlayer p,Route requested){
            route=route.toggle(requested);
            lastStop=0;
            String key=switch(route){case DIRECT->"direct";case ROUND->"round";case NEAREST->"nearest";};
            p.displayClientMessage(Component.translatable("message.wayfarer.shuttle."+key),true);
        }

        void use(ServerPlayer p,boolean end){
            var at=end?worldPosition.relative(face(),reach()):worldPosition;
            if(!p.mayBuild()||!Interior.inReach(p,at)||!level.mayInteract(p,at)||!level.mayInteract(p,worldPosition))return;
            var item=p.getMainHandItem();
            // Keep the base free to carry iron nuggets as normal cargo.
            boolean iron=end&&!gate()&&extended()&&empty()&&item.is(Items.IRON_NUGGET);
            if(iron||item.is(RULE)){
                var origin=iron?null:Linkage.take(p);
                if(end&&extended()&&empty()&&!(origin instanceof Unit)&&Linkage.idle(this)){
                    if(gate()){
                        signal=signal.next();pending=false;hint(p,signal.hint());
                    }else configure(p,iron?Route.NEAREST:Route.ROUND);
                    changed();sound(Wayfarer.PAWL,1.4f);
                }else if(!iron)Linkage.select(p,this,origin);
                return;
            }
            if(sweep().stream().anyMatch(cell->!level.mayInteract(p,cell))){
                hint(p,"行程经过受保护区域");return;
            }
            if(moving()){hint(p,obstruction==null?"行进中，请稍候":"请清理 "+location(blockedAt()));return;}
            if(item.isEmpty()&&waitingAlone()){
                if(p.isShiftKeyDown()){
                    // No stroke was reserved. Finish the stalled order before giving the load back.
                    var name=load.getHoverName();
                    job=Linkage.Job.IDLE;
                    obstruction=null;
                    take(p);
                    p.displayClientMessage(Component.translatable("message.wayfarer.shuttle.collected",name),true);
                }else p.displayClientMessage(Component.translatable("hint.wayfarer.workshop.collect",load.getHoverName()),true);
                return;
            }
            if(end&&!gate()&&extended()&&!empty()&&item.isEmpty()){
                take(p);block(null);return;
            }
            if(!item.isEmpty()){
                if(end&&!gate()&&extended()&&empty()){
                    if(!Linkage.sendBack(p,this)){
                        p.displayClientMessage(Component.translatable("message.wayfarer.shuttle.busy"),true);return;
                    }
                    load=item.split(1);feed=false;changed();sound(Wayfarer.PAWL,.83f);
                    p.displayClientMessage(Component.translatable("message.wayfarer.shuttle.return",load.getHoverName()),true);
                    return;
                }
                if(gate()||step!=0||!empty()||!Linkage.idle(this)){hint(p,"空手试动 · 联动尺连接下一座");return;}
                load=item.split(1);changed();sound(Wayfarer.PAWL,.83f);
                hint(p,"装好 "+load.getHoverName().getString()+" · 空手轻点送出");return;
            }
            if(p.isShiftKeyDown()){
                if(!empty()&&step==0&&Linkage.idle(this)){take(p);return;}
                if(!Linkage.idle(this)){hint(p,Linkage.returnHome(this));return;}
                if(step!=0){hint(p,"收回后再调行程");return;}
                length=length%MAX+1;lastStop=0;changed();sound(SoundEvents.LEVER_CLICK,1.15f);
                hint(p,"行程 "+length+" 格 · 落点 "+location(worldPosition.relative(face(),length)));return;
            }
            hint(p,Linkage.order(this,true));
        }
        void hint(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
        private void take(ServerPlayer p){
            ItemStack item=load;load=ItemStack.EMPTY;feed=false;changed();
            if(!p.getInventory().add(item))p.drop(item,false);
            sound(Wayfarer.PAWL,1.42f);
        }
        private Container bin(int n){
            var p=worldPosition.relative(face(),n).below();
            return ShuttleSpace.local(level,worldPosition,p)&&level.getBlockEntity(p) instanceof Container box?box:null;
        }
        boolean unload(){
            if(gate()||empty()||!extended())return true;
            if(distributing()){
                var box=bin(stop);
                if(box!=null&&Linkage.deposit(box,load,Direction.UP)){
                    lastStop=stop;
                    load=ItemStack.EMPTY;feed=false;sound(Wayfarer.PAWL,1.52f);
                    if(box instanceof Landing target)target.fromShuttle(Direction.DOWN);
                }else feed=true; // The bin changed en route. Carry the original home before reselecting.
                block(null);changed();return true;
            }
            var end=worldPosition.relative(face(),length);
            for(Direction d:new Direction[]{face(),Direction.DOWN}){
                var dest=end.relative(d);
                if(!ShuttleSpace.local(level,worldPosition,dest)){block(dest);return false;}
                if(!(level.getBlockEntity(dest) instanceof Container box))continue;
                if(!Linkage.deposit(box,load,d.getOpposite())){block(dest);return false;}
                load=ItemStack.EMPTY;feed=false;block(null);changed();sound(Wayfarer.PAWL,1.52f);
                if(box instanceof Landing target)target.fromShuttle(d);
                return true;
            }
            block(null);return false; // open counter: wait for a hand
        }
        void latch(boolean lock){feed=false;pending=false;parked=lock;changed();}

        // Only the back port of an empty slide accepts automatic input.
        private static final int[] NONE={},PORT={0};
        @Override public int[] getSlotsForFace(Direction side){return !gate()&&side==face().getOpposite()?PORT:NONE;}
        @Override public boolean canPlaceItemThroughFace(int i,ItemStack item,Direction d){
            return d==face().getOpposite()&&canPlaceItem(i,item);
        }
        @Override public boolean canPlaceItem(int i,ItemStack item){
            return i==0&&!parked&&!gate()&&empty()&&stowed()&&Linkage.idle(this);
        }
        @Override public boolean canTakeItemThroughFace(int i,ItemStack item,Direction d){return false;}
        @Override public int getContainerSize(){return gate()?0:1;}
        @Override public int getMaxStackSize(){return 1;}
        @Override public boolean isEmpty(){return empty();}
        @Override public ItemStack getItem(int i){return i==0?load:ItemStack.EMPTY;}
        @Override public ItemStack removeItem(int i,int count){
            if(i!=0||count<1)return ItemStack.EMPTY;
            var old=removeItemNoUpdate(i);changed();return old;
        }
        @Override public ItemStack removeItemNoUpdate(int i){
            if(i!=0)return ItemStack.EMPTY;
            var old=load;load=ItemStack.EMPTY;feed=false;return old;
        }
        @Override public void setItem(int i,ItemStack stack){
            if(i!=0||gate())return;
            load=stack;feed=!stack.isEmpty();changed();
        }
        @Override public boolean stillValid(Player p){return false;}
        @Override public void clearContent(){removeItem(0,1);}

        @Override protected void saveAdditional(CompoundTag n){
            super.saveAdditional(n);
            writeState(n,false);
        }
        private void writeState(CompoundTag n,boolean display){
            n.putInt("Travel",length);n.putInt("Step",step);n.putInt("Motion",motion);n.putLong("Clock",level==null?stamp:level.getGameTime());
            n.putBoolean("Parked",parked);
            if(signal!=Linkage.Signal.PULSE){
                n.putString("Signal",signal.name());n.putBoolean("Pending",pending);
            }
            if(distributing()){
                if(route==Route.NEAREST)n.putBoolean("Nearest",true);
                n.putBoolean("Distribute",true);n.putInt("LastStop",lastStop);n.putInt("Port",stop);
            }
            n.putBoolean("Power",powered);n.putBoolean("Feed",feed);n.putBoolean("Rest",rest);
            n.putString("Job",job.name());
            if(!empty())n.put("Cargo",(display?DisplayStack.of(load):load).save(new CompoundTag()));
            if(before!=null)n.putLong("Before",before.asLong());
            if(after!=null)n.putLong("After",after.asLong());
            if(obstruction!=null)n.putLong("Stop",obstruction.asLong());
        }
        @Override public void load(CompoundTag n){
            super.load(n);
            int previous=motion,span=reach();
            boolean clear=obstruction==null;
            length=Mth.clamp(n.getInt("Travel"),1,MAX);
            route=gate()?Route.DIRECT:Route.read(n);
            lastStop=distributing()?Mth.clamp(n.getInt("LastStop"),0,length):0;
            stop=distributing()?Mth.clamp(n.getInt("Port"),0,length):0;
            step=Mth.clamp(n.getInt("Step"),0,duration());
            motion=Integer.signum(n.getInt("Motion"));stamp=n.getLong("Clock");
            if(step==0&&motion<0||step==duration()&&motion>0)motion=0;
            parked=n.getBoolean("Parked");
            signal=switch(gate()?n.getString("Signal"):""){
                case "RETRACT"->Linkage.Signal.RETRACT;
                case "EXTEND"->Linkage.Signal.EXTEND;
                default->Linkage.Signal.PULSE;
            };
            pending=!parked&&signal!=Linkage.Signal.PULSE&&n.getBoolean("Pending");
            powered=n.getBoolean("Power");feed=n.getBoolean("Feed");rest=n.getBoolean("Rest");
            try{job=Linkage.Job.valueOf(n.getString("Job"));}catch(IllegalArgumentException e){job=Linkage.Job.IDLE;}
            load=ItemStack.of(n.getCompound("Cargo"));
            before=offset(n,"Before");after=offset(n,"After");obstruction=offset(n,"Stop");
            cursor.read(step,clear&&obstruction==null&&previous==motion&&span==reach()?motion:0);
        }
        private static BlockPos offset(CompoundTag n,String name){
            return n.contains(name)?BlockPos.of(n.getLong(name)):null;
        }
        @Override public CompoundTag getUpdateTag(){
            var n=new CompoundTag();
            writeState(n,true);
            return n;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }

    /** A reversible reservation, with no payload or mutable world coordinates. */
    static final class Stroke extends Block {
        static final IntegerProperty INDEX=IntegerProperty.create("reach",1,MAX);
        Stroke(){super(Properties.of().noOcclusion().dynamicShape().strength(-1,3600000).noLootTable()
            .pushReaction(PushReaction.BLOCK));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,INDEX);}
        static boolean owns(BlockState s,Direction d,int n){
            return s.is(STROKE)&&s.getValue(FACE)==d&&s.getValue(INDEX)==n;
        }
        static BlockPos source(BlockState s,BlockPos p){return p.relative(s.getValue(FACE),-s.getValue(INDEX));}
        static Unit unit(BlockState s,BlockGetter w,BlockPos p){
            var pos=source(s,p);
            if(w instanceof Level l&&!l.hasChunkAt(pos))return null;
            return w.getBlockEntity(pos) instanceof Unit u&&u.face()==s.getValue(FACE)&&u.reach()>=s.getValue(INDEX)?u:null;
        }
        @Override public void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moving){
            if(!w.isClientSide)w.scheduleTick(p,this,60);
        }
        @Override public void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource random){
            var u=unit(s,w,p);
            if(w.hasChunkAt(source(s,p))&&(u==null||u.step==0&&!u.moving()))w.removeBlock(p,false);
            else w.scheduleTick(p,this,60);
        }
        @Override public ItemStack getCloneItemStack(BlockGetter w,BlockPos p,BlockState s){return ItemStack.EMPTY;}
        @Override public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
        @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            Unit u=unit(s,w,p);
            if(u==null)return Shapes.empty();
            return section(u.face(),u.gate(),s.getValue(INDEX),u.distance(0));
        }
        // Reservation blocks keep the entire path clear. Only the part already
        // reached by the sleeve can support feet or be selected with the ruler.
        static VoxelShape section(Direction face,boolean gate,int cell,float distance){
            double end=distance-(cell-1);
            if(end<=0)return Shapes.empty();
            var axis=face.getAxis();
            boolean reverse=face.getAxisDirection()==Direction.AxisDirection.NEGATIVE;
            double extent=Math.min(1,end);
            double low=reverse?1-extent:0,high=reverse?1:extent;
            if(gate){
                if(extent==1)return Shapes.block();
                return switch(axis){
                    case X->Shapes.box(low,0,0,high,1,1);
                    case Y->Shapes.box(0,low,0,1,high,1);
                    case Z->Shapes.box(0,0,low,1,1,high);
                };
            }
            // The wider tray can straddle two cells. Rails trail behind it.
            boolean alongX=axis==Direction.Axis.X;
            var rails=alongX?Shapes.box(low,.3125,.125,high,.5,.875)
                            :Shapes.box(.125,.3125,low,.875,.5,high);
            if(end>=2)return rails;
            double tail=Math.max(0,end-1);
            if(reverse)high=1-tail;else low=tail;
            var tray=alongX?Shapes.box(low,.3125,0,high,.625,1)
                           :Shapes.box(0,.3125,low,1,.625,high);
            return tail==0?tray:Shapes.or(rails,tray);
        }
        @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
            Unit u=unit(s,w,pos);if(p instanceof ServerPlayer sp&&u!=null)u.use(sp,s.getValue(INDEX)==u.reach());
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
    }
}
