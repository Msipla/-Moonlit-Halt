package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A planted cutting is paid for in person. Only the slide, never a blueprint,
 * carries the live plant. Old boxes and the workshop palette start with herbs. */
final class BerryBox extends Furniture.Oriented implements BonemealableBlock {
    enum Crop implements StringRepresentable {
        HERBS, SWEET, RED, VINE, GOLD;
        public String getSerializedName(){return name().toLowerCase(java.util.Locale.ROOT);}
        boolean growing(){return this==SWEET||this==VINE;}
        boolean ripe(){return this==RED||this==GOLD;}
        Item fruit(){return this==SWEET||this==RED?Items.SWEET_BERRIES:Items.GLOW_BERRIES;}
        Crop pick(){return this==RED?SWEET:VINE;}
        Crop bloom(){return this==SWEET?RED:GOLD;}
    }
    static final EnumProperty<Crop> CROP=EnumProperty.create("crop",Crop.class);
    BerryBox(){
        super(Furnishing.GARDEN);
        registerDefaultState(defaultBlockState().setValue(CROP,Crop.HERBS));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        super.createBlockStateDefinition(b);b.add(CROP);
    }
    static boolean planted(BlockState s){return s.hasProperty(CROP)&&s.getValue(CROP)!=Crop.HERBS;}
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos p){
        var crop=s.getValue(CROP);
        return crop.ripe()?15:crop.growing()?1:0;
    }
    // Shipyard chunks do not necessarily receive vanilla random ticks.
    // A single pending check follows the plant when a shoe restores it.
    @Override public void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moving){
        if(!w.isClientSide&&s.getValue(CROP).growing())w.scheduleTick(p,this,1200);
    }
    @Override public void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource random){
        var crop=s.getValue(CROP);
        if(!crop.growing())return;
        if((w.getMaxLocalRawBrightness(p.above())>=9)==(crop==Crop.SWEET))
            w.setBlock(p,s.setValue(CROP,crop.bloom()),UPDATE_ALL);
        else w.scheduleTick(p,this,1200);
    }
    @Override public boolean isValidBonemealTarget(LevelReader w,BlockPos p,BlockState s,boolean client){
        return s.getValue(CROP).growing();
    }
    @Override public boolean isBonemealSuccess(Level w,RandomSource r,BlockPos p,BlockState s){return true;}
    @Override public void performBonemeal(ServerLevel w,RandomSource r,BlockPos p,BlockState s){
        var crop=s.getValue(CROP);
        if(crop.growing()&&w.getBlockState(p)==s)w.setBlock(p,s.setValue(CROP,crop.bloom()),UPDATE_ALL);
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player user,InteractionHand hand,BlockHitResult hit){
        var stack=user.getItemInHand(hand);
        var crop=s.getValue(CROP);
        boolean plant=stack.is(Items.SWEET_BERRIES)||stack.is(Items.GLOW_BERRIES);
        boolean feed=stack.is(Items.BONE_MEAL);
        if(!plant&&!feed&&(!stack.isEmpty()||hand!=InteractionHand.MAIN_HAND))return InteractionResult.PASS;
        if(!user.mayBuild()||user.isSpectator()||!w.mayInteract(user,pos))return InteractionResult.FAIL;
        if(!w.isClientSide&&(!(user instanceof ServerPlayer p)||!Interior.inReach(p,pos)))return InteractionResult.FAIL;
        if(feed&&crop.growing())return InteractionResult.PASS; // Vanilla bone meal and particles.
        if(w.isClientSide)return InteractionResult.SUCCESS;
        if(crop==Crop.HERBS&&plant){
            if(stack.hasTag())return hint(user,"plain");
            var seed=stack.is(Items.SWEET_BERRIES)?Crop.SWEET:Crop.VINE;
            if(!w.setBlock(pos,s.setValue(CROP,seed),UPDATE_ALL))return InteractionResult.FAIL;
            if(!user.getAbilities().instabuild)stack.shrink(1);
            w.playSound(null,pos,SoundEvents.CROP_PLANTED,SoundSource.BLOCKS,.55f,1f);
            return hint(user,seed.getSerializedName());
        }
        if(stack.isEmpty()&&(crop.ripe()||crop.growing()&&user.isShiftKeyDown())){
            var next=crop.ripe()?crop.pick():Crop.HERBS;
            if(!w.setBlock(pos,s.setValue(CROP,next),UPDATE_ALL))return InteractionResult.FAIL;
            // The empty main hand always has room for the single fruit.
            user.setItemInHand(hand,new ItemStack(crop.fruit()));
            w.playSound(null,pos,crop==Crop.RED?SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES:
                SoundEvents.CAVE_VINES_PICK_BERRIES,SoundSource.BLOCKS,.48f,1.12f);
            return InteractionResult.CONSUME;
        }
        return hint(user,crop.ripe()?"pick":crop.getSerializedName());
    }
    private static InteractionResult hint(Player user,String line){
        user.displayClientMessage(Component.translatable("tooltip.wayfarer.herb_box."+line),true);
        return InteractionResult.CONSUME;
    }
    @Override public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        for(String line:List.of("herbs","harvest","signal"))
            lines.add(Component.translatable("tooltip.wayfarer.herb_box."+line).withStyle(ChatFormatting.AQUA));
    }
}
