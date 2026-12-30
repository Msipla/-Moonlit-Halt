package dev.mispla.wayfarer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.joml.primitives.AABBd;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

import java.util.List;

/** Shared deck-edge socket. All physical panels are written on the ship, never on the shore. */
class DeckMount extends HorizontalDirectionalBlock {
    DeckMount() {
        super(Properties.of().strength(3).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING); }
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING,ctx.getHorizontalDirection());
    }

    public void appendHoverText(ItemStack stack, BlockGetter world, List<Component> lines, TooltipFlag flags) {
        String key=this==Wayfarer.SILL?"tooltip.wayfarer.landing_sill":this==Wayfarer.PARLOR?"tooltip.wayfarer.parlor":this==Wayfarer.BALCONY?"tooltip.wayfarer.balcony":"tooltip.wayfarer.gangway";
        lines.add(Component.translatable(key+".place").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(key+".use").withStyle(ChatFormatting.GOLD));
    }

    public InteractionResult use(BlockState state,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit) {
        if (hand!=InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (p instanceof ServerPlayer player) {
            var drive=Drive.aboard(player);
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(player.serverLevel(),pos);
            if (drive==null || ship==null || !drive.ownedBy(player) || !player.mayBuild() || !player.isAlive()
                || ship!=VSGameUtilsKt.getLoadedShipManagingPos(player.serverLevel(),drive.getBlockPos())) {
                player.displayClientMessage(Component.literal("请由基地主人在基地上操作甲板部件"),true);
            } else if (this==Wayfarer.SILL) {
                var bay=new Terrace.Bay(pos.subtract(drive.getBlockPos()),state.getValue(FACING));
                drive.terrace.toggle(drive,player,ship,bay);
            } else if(drive.terrace.out()){
                drive.say(player,"请先收起露台");
            } else if (drive.slide.out()) {
                drive.say(player,"请先收回滑舱");
            } else if (drive.wings.moving()) {
                drive.say(player,"请等折翼锁定");
            } else if (this!=Wayfarer.GANGWAY && drive.patio.out()) {
                if (pos.equals(drive.getBlockPos().offset(drive.patio.root))) drive.patio.stow(drive,player,ship);
                else drive.say(player,"请先在驾驶台收起已展开的侧舱");
            } else if (this==Wayfarer.GANGWAY && drive.bridge.out()) {
                if (pos.equals(drive.getBlockPos().offset(drive.bridge.root))) drive.bridge.stow(drive,player,ship);
                else drive.say(player,"请先收回另一座舷桥 · 可在驾驶台操作");
            } else if (!drive.docked() || !ship.isStatic()) {
                drive.say(player,"仅供自建基地使用  ·  请退出潜航并停稳");
            } else if (drive.bridge.moving() || drive.patio.moving()) {
                drive.say(player,"请等另一部件锁定");
            } else if (this!=Wayfarer.GANGWAY) {
                drive.patio.deploy(drive,player,ship,pos,state.getValue(FACING));
            } else {
                drive.bridge.deploy(drive,player,ship,pos,state.getValue(FACING));
            }
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    static String outside(ServerPlayer player, LoadedServerShip ship, BlockPos cell, boolean extend, String occupied) {
        return outside(player,ship,cell,extend,occupied,2.95);
    }

    static String outside(ServerPlayer player,LoadedServerShip ship,BlockPos cell,boolean extend,String occupied,double top) {
        return outside(player,ship,cell,extend,occupied,.75,top);
    }

    static String outside(ServerPlayer player,LoadedServerShip ship,BlockPos cell,boolean extend,String occupied,double bottom,double top) {
        var area=footprint(ship,cell,bottom,top);
        var world=player.serverLevel();
        if (!world.getEntities((Entity)null,area,e->!e.isSpectator()).isEmpty())return occupied;
        if (!extend) return null;
        var drive=Drive.aboard(player);
        if(drive!=null&&drive.rig.manual()&&!drive.slide.open){
            var offset=cell.subtract(drive.getBlockPos());
            for(int i=(int)Math.floor(bottom);i<Math.ceil(top);i++){
                String hit=drive.rig.obstruction(offset.above(i),drive.form());
                if(hit!=null)return drive.form()==Hull.Mode.AIR?
                    "收舱可飞  ·  悬停禁推  /  "+hit:hit+"  ·  整备中可挪位或换向";
            }
        }
        for (var other:VSGameUtilsKt.getShipsIntersecting(world,area))
            if (other!=ship && other.getId()!=ship.getId()) return "附近有其他载具";
        return terrain(player,area);
    }

    static AABB footprint(LoadedServerShip ship,BlockPos cell,double bottom,double top) {
        // Transform the full walking volume, including head clearance, into terrain space.
        int x=cell.getX(),y=cell.getY(),z=cell.getZ();
        var b=new AABBd(x+.002,y+bottom,z+.002,x+.998,y+top-.002,z+.998).transform(ship.getShipToWorld());
        return new AABB(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ);
    }

    static String terrain(ServerPlayer player,AABB area) {
        var world=player.serverLevel();
        for (var p:BlockPos.betweenClosed(BlockPos.containing(area.minX,area.minY,area.minZ),
                                          BlockPos.containing(area.maxX,area.maxY,area.maxZ))) {
            if (world.isOutsideBuildHeight(p) || !world.hasChunkAt(p) || !world.getWorldBorder().isWithinBounds(p)
                || !world.mayInteract(player,p)) return "靠岸区域不可用";
            var state=world.getBlockState(p);
            if (!state.getCollisionShape(world,p).isEmpty() || !state.getFluidState().isEmpty())
                return "岸边净空不足";
        }
        return null;
    }
}
