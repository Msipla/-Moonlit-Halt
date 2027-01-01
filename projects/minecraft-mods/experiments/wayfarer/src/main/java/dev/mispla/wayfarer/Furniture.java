package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import static dev.mispla.wayfarer.Interior.*;

/** One item per design. All persistent controls live in the block state. */
class Furniture extends Block {
    static final BooleanProperty FOLDED=BooleanProperty.create("folded");
    final Furnishing kind;
    static boolean ready(Level w,BlockPos pos){
        var be=w.getBlockEntity(pos);
        return be==null||be instanceof Pivot pivot&&!pivot.settling();
    }
    static Block create(Furnishing part){
        if(part==Furnishing.GARDEN)return new BerryBox();
        if(part==Furnishing.CLOCK)return new Clock();
        if(part.moving())return new Moving(part);
        if(part==Furnishing.PENDANT)return new Pendant();
        if(part==Furnishing.SCONCE)return new Sconce();
        return part.count>=4?new Oriented(part):new Furniture(part);
    }
    private static Properties settings(Furnishing k){
        var props=Properties.of().strength(1.5f).sound(SoundType.WOOD);
        if(k.start>=101)return props;
        props.noOcclusion();
        if(k==Furnishing.GARDEN)return props.lightLevel(s->s.getValue(BerryBox.CROP)==BerryBox.Crop.GOLD?12:0);
        if(k==Furnishing.PENDANT||k==Furnishing.SCONCE)
            return props.sound(SoundType.LANTERN).lightLevel(s->emission(s.getValue(LIGHT)));
        if(k==Furnishing.CHAIR||k==Furnishing.BUNK||k==Furnishing.SEA_RUG||k==Furnishing.SUN_RUG)
            props.sound(SoundType.WOOL);
        return props;
    }
    Furniture(Furnishing kind){super(settings(kind));this.kind=kind;}
    static class Oriented extends Furniture {
        Oriented(Furnishing kind){
            super(kind);
            registerDefaultState(defaultBlockState().setValue(FRONT,Direction.SOUTH));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT);}
        public BlockState getStateForPlacement(BlockPlaceContext ctx){
            var side=ctx.getClickedFace();
            boolean wall=kind==Furnishing.BLIND||kind==Furnishing.CLOCK||kind==Furnishing.SCONCE||
                kind==Furnishing.CUPS||kind==Furnishing.JOURNALS||kind==Furnishing.TABLE;
            return defaultBlockState().setValue(FRONT,wall&&side.getAxis().isHorizontal()?side:ctx.getHorizontalDirection().getOpposite());
        }
        public BlockState rotate(BlockState s,Rotation r){return s.setValue(FRONT,r.rotate(s.getValue(FRONT)));}
        public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FRONT)));}
    }
    private static final class Sconce extends Oriented {
        Sconce(){super(Furnishing.SCONCE);registerDefaultState(defaultBlockState().setValue(LIGHT,2));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT,LIGHT);}
    }
    private static final class Pendant extends Furniture implements EntityBlock {
        public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Pivot(pos,state);}
        Pendant(){super(Furnishing.PENDANT);registerDefaultState(defaultBlockState().setValue(LIGHT,2));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LIGHT);}
    }
    private static final class Clock extends Oriented implements EntityBlock {
        Clock(){super(Furnishing.CLOCK);}
        public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Pivot(p,s);}
    }
    private static final class Moving extends Oriented implements EntityBlock {
        Moving(Furnishing k){super(k);registerDefaultState(defaultBlockState().setValue(FOLDED,false));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT,FOLDED);}
        public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Pivot(p,s);}
    }
    /** No ticker, inventory or saved data. Interpolate in the renderer only. */
    static final class Pivot extends BlockEntity {
        private float from;
        private double start=Double.NEGATIVE_INFINITY;
        private boolean target;
        long tap=-100;
        Pivot(BlockPos p,BlockState s){super(Wayfarer.PIVOT_TYPE,p,s);target=s.hasProperty(FOLDED)&&s.getValue(FOLDED);}
        float pose(double now){
            float end=target?1:0;
            return from+(end-from)*SlidePlan.ease((now-start)/12);
        }
        @Override public void setBlockState(BlockState s){
            super.setBlockState(s);
            if(level==null||!s.hasProperty(FOLDED)||target==s.getValue(FOLDED))return;
            from=pose(level.getGameTime());start=level.getGameTime();target=!target;
        }
        boolean settling(){return level!=null&&level.getGameTime()-start<12;}
    }
    private static VoxelShape[] wall(double x,double bottom,double top,double depth){
        return new VoxelShape[]{box(x,bottom,0,16-x,top,depth),box(16-depth,bottom,x,16,top,16-x),
            box(x,bottom,16-depth,16-x,top,16),box(0,bottom,x,depth,top,16-x)};
    }
    private static final VoxelShape[] BACK=wall(1,6,15,4),RACK=wall(.5,2,15,6),
        LANTERN=wall(4,2,14,7),DIAL=wall(1,0,16,4),RAIL=wall(0,10.25,16,3),
        SHADE=wall(0,0,16,3),BRACKET=wall(.5,0,10,3),DOOR=wall(0,0,16,4);
    private static final VoxelShape CUSHION=box(1,0,1,15,6,15),MATTRESS=box(0,0,.5,16,7,15.5),
        TOP=box(.5,8,1,15.5,10,10.75),GARDEN=box(.5,0,3,15.5,13,13),
        SIDE_GARDEN=box(3,0,.5,13,13,15.5),
        PENDANT=box(3,5,3,13,16,13),RUG=box(0,0,0,16,.75,16);
    public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        int dir=s.hasProperty(FRONT)?s.getValue(FRONT).get2DDataValue():0;
        return switch(kind){
            case CHAIR -> Shapes.or(CUSHION,BACK[dir]);
            case BUNK -> MATTRESS;
            case TABLE -> s.getValue(FOLDED)?BRACKET[dir]:Shapes.or(TOP,BRACKET[dir]);
            case PENDANT -> PENDANT;
            case SCONCE -> LANTERN[dir];
            case HATCH -> DOOR[dir];
            case CLOCK -> DIAL[dir];
            case BLIND -> s.getValue(FOLDED)?RAIL[dir]:SHADE[dir];
            case GARDEN -> (dir&1)==0?GARDEN:SIDE_GARDEN;
            case CUPS,JOURNALS -> RACK[dir];
            case SEA_RUG,SUN_RUG -> RUG;
            default -> Shapes.block();
        };
    }
    public VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        return kind==Furnishing.CHAIR?CUSHION:getShape(s,w,p,ctx);
    }
    // Read the rider, never an occupied flag copied from a template or saved on logout.
    @Override public boolean hasAnalogOutputSignal(BlockState s){return kind==Furnishing.CHAIR;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos p){
        return kind==Furnishing.CHAIR&&CabinRest.busy(w,p)?15:0;
    }
    // Only a successful sit starts this check. Vanilla comparators also need
    // a notification on the falling edge, including a forced dismount.
    @Override public void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource random){
        if(kind!=Furnishing.CHAIR)return;
        if(CabinRest.busy(w,p))w.scheduleTick(p,this,4);
        else w.updateNeighbourForOutputSignal(p,this);
    }
    public InteractionResult use(BlockState s,Level w,BlockPos pos,Player user,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!user.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(kind==Furnishing.PENDANT&&user.isShiftKeyDown()&&!user.isSpectator()){
            if(!(w.getBlockEntity(pos) instanceof Pivot pivot))return InteractionResult.PASS;
            long now=w.getGameTime();
            if(now>=pivot.tap&&now-pivot.tap<14)return InteractionResult.CONSUME;
            if(w.isClientSide)pivot.tap=now;
            else if(user instanceof ServerPlayer p&&inReach(p,pos)){
                pivot.tap=now;
                var d=Drive.aboard(p);
                var path=d==null||!org.valkyrienskies.mod.common.VSGameUtilsKt.isBlockInShipyard(w,pos)?
                    LanternLine.Path.NONE:LanternLine.path(d,pos);
                boolean off=s.getValue(LIGHT)==0;
                String tip=path==LanternLine.Path.OPEN&&off?"风路通畅  ·  点亮后随风响":path.tip;
                boolean open=path==LanternLine.Path.OPEN;
                p.playNotifySound(Wayfarer.CHIME,SoundSource.BLOCKS,open?.29f:.18f,
                    open?1.08f:path==LanternLine.Path.GLASS?.93f:.78f);
                p.displayClientMessage(Component.literal("试铃  /  "+tip),true);
            }
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
        if(s.hasProperty(LIGHT))return Interior.dim(s,w,pos,user);
        if(kind==Furnishing.TABLE||kind==Furnishing.BLIND){
            if(!user.mayBuild()||user.isSpectator()||!w.mayInteract(user,pos))return InteractionResult.FAIL;
            if(!w.isClientSide){
                var next=s.cycle(FOLDED);
                if(w.getBlockEntity(pos) instanceof Pivot pivot&&pivot.settling())return InteractionResult.CONSUME;
                if(!canSwing(w,pos,next)){
                    user.displayClientMessage(Component.literal("请先留出开合空间"),true);
                    return InteractionResult.CONSUME;
                }
                if(w.setBlock(pos,next,Block.UPDATE_ALL))
                    w.playSound(null,pos,SoundEvents.WOODEN_TRAPDOOR_OPEN,SoundSource.BLOCKS,.09f,1.14f);
            }
        }else if(kind==Furnishing.CHAIR||kind==Furnishing.BUNK||kind==Furnishing.HATCH||kind==Furnishing.CLOCK){
            if(user instanceof ServerPlayer p&&Interior.inReach(p,pos)){
                switch(kind){
                    case CHAIR -> CabinRest.sit(p,pos);
                    case BUNK -> CabinRest.sleep(p,pos,s);
                    case HATCH -> CabinStorage.access(p,pos);
                    case CLOCK -> {
                        int time=(int)Math.floorMod(w.getDayTime()+6000,24000L);
                        var d=Drive.aboard(p);
                        String mode=d==null||!org.valkyrienskies.mod.common.VSGameUtilsKt.isBlockInShipyard(w,pos)?"":
                            "  ·  "+(d.shift==null?d.form().title:d.shift.from().title+" → "+d.shift.to().title);
                        String label=String.format(java.util.Locale.ROOT,"船钟  %02d:%02d",time/1000,time%1000*60/1000);
                        if(w.dimensionType().natural()&&w.getBlockState(pos.below()).is(Blocks.CARTOGRAPHY_TABLE)){
                            String phase=switch(w.getMoonPhase()){
                                case 0->"满月";case 1->"亏凸月";case 2->"下弦月";case 3->"残月";
                                case 4->"新月";case 5->"蛾眉月";case 6->"上弦月";default->"盈凸月";
                            };
                            var a=new org.joml.Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
                            var ship=org.valkyrienskies.mod.common.VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),pos);
                            if(ship!=null)ship.getShipToWorld().transformPosition(a);
                            var home=w.getSharedSpawnPos();
                            double dx=home.getX()+.5-a.x,dz=home.getZ()+.5-a.z;
                            mode=" · "+phase+" · 出生点 "+Math.round(Pilotage.azimuth(dx,dz))%360+"° / "+Math.round(Math.hypot(dx,dz))+" 格";
                            p.playNotifySound(Wayfarer.CHIME,SoundSource.BLOCKS,.24f,1.32f);
                        }
                        p.displayClientMessage(Component.literal(label+mode),true);
                    }
                    default -> {}
                }
            }
        }else return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    static boolean canSwing(Level w,BlockPos pos,BlockState next){
        if(!w.isUnobstructed(next,pos,CollisionContext.empty()))return false;
        if(!(w instanceof net.minecraft.server.level.ServerLevel world))return false;
        var ship=org.valkyrienskies.mod.common.VSGameUtilsKt.getLoadedShipManagingPos(world,pos);
        if(ship==null)return !org.valkyrienskies.mod.common.VSGameUtilsKt.isBlockInShipyard(world,pos);
        // Entity coordinates for a mounted ship are in world space.
        var space=DeckMount.footprint(ship,pos,0,next.is(Furnishing.TABLE.block())?.64:1);
        return world.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,space,e->!e.isSpectator()).isEmpty();
    }
    public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        if(kind.ordinal()<8)lines.add(Component.translatable("tooltip.wayfarer."+kind.name).withStyle(ChatFormatting.AQUA));
    }
    public void onRemove(BlockState state,Level w,BlockPos pos,BlockState next,boolean piston){
        if(!w.isClientSide&&!next.is(this)&&(kind==Furnishing.CHAIR||kind==Furnishing.BUNK))
            CabinRest.release(w,pos);
        super.onRemove(state,w,pos,next,piston);
    }
}
