package dev.mispla.wayfarer;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** The cabinet stays in the socket. Only a view of its inventory moves out to the window. */
final class ParlorDesk {
    static final class Socket extends DeckMount implements EntityBlock {
        public BlockEntity newBlockEntity(BlockPos at,BlockState state) {return new Locker(at,state);}
        @Override public InteractionResult use(BlockState state,Level w,BlockPos pos,Player user,InteractionHand hand,BlockHitResult hit) {
            if (hand!=InteractionHand.MAIN_HAND || !user.isShiftKeyDown() || !user.getMainHandItem().isEmpty())
                return super.use(state,w,pos,user,hand,hit);
            if (user instanceof ServerPlayer p && !p.isSpectator()) open(p,pos,null);
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
        @Override public void onRemove(BlockState state,Level w,BlockPos pos,BlockState next,boolean piston) {
            if (!state.is(next.getBlock()) && !w.isClientSide && w.getBlockEntity(pos) instanceof Locker locker)
                Containers.dropContents(w,pos,locker.contents);
            super.onRemove(state,w,pos,next,piston);
        }
    }

    static final class Locker extends BlockEntity {
        final SimpleContainer contents=new SimpleContainer(27);
        Locker(BlockPos pos,BlockState state) {
            super(Wayfarer.LOCKER_TYPE,pos,state);
            contents.addListener(c->setChanged());
        }
        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            ContainerHelper.saveAllItems(tag,contents.items);
        }
        @Override public void load(CompoundTag tag) {
            super.load(tag);
            contents.items.clear();
            ContainerHelper.loadAllItems(tag,contents.items);
        }
    }

    interface Workplace {
        BlockPos at();
        boolean valid(Player player);
    }
    private record Session(Drive drive, Locker cabinet, BlockPos at, Parlor.Part part) implements Workplace {
        public boolean valid(Player user) {
            if (!(user instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()
                || cabinet.isRemoved() || drive.isRemoved() || Drive.aboard(p)!=drive) return false;
            var w=p.serverLevel();
            var root=cabinet.getBlockPos();
            if (w!=cabinet.getLevel() || !w.hasChunkAt(root) || !w.hasChunkAt(at) || w.getBlockEntity(root)!=cabinet) return false;
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,root);
            if (ship==null || ship!=VSGameUtilsKt.getLoadedShipManagingPos(w,drive.getBlockPos())) return false;
            var v=ship.getShipToWorld().transformPosition(new Vector3d(at.getX()+.5,at.getY()+.5,at.getZ()+.5));
            if (p.distanceToSqr(v.x,v.y,v.z)>64) return false;
            if (part==null) return root.equals(at);
            var patio=drive.patio;
            if (!patio.parlor || !patio.out() || patio.moving() || !ship.isStatic()
                || !root.equals(drive.getBlockPos().offset(patio.root))) return false;
            for (var piece:Parlor.PARTS) if (piece.part()==part)
                return piece.at(root,patio.facing).equals(at) && w.getBlockState(at)==piece.state(patio.facing);
            return false;
        }
    }

    static void open(ServerPlayer p,BlockPos at,Parlor.Part part) {
        var drive=Drive.aboard(p);
        if (drive==null) {p.displayClientMessage(Component.literal("请登上装配好的船再使用"),true);return;}
        var root=part==null ? at : drive.getBlockPos().offset(drive.patio.root);
        if (!p.serverLevel().hasChunkAt(root) || !(p.serverLevel().getBlockEntity(root) instanceof Locker cabinet)) return;
        var session=new Session(drive,cabinet,at,part);
        if (!session.valid(p)) return;
        if(part==null)p.openMenu(new SimpleMenuProvider((id,inv,user)->new Drawers(id,inv,session),
            Component.translatable("container.wayfarer.locker")));
        else work(p,session,part==Parlor.Part.ATLAS);
    }

    static void work(ServerPlayer p,Workplace place,boolean atlas){
        p.openMenu(new SimpleMenuProvider((id,inv,user)->atlas?new MapDesk(id,inv,place):new Table(id,inv,place),
            Component.translatable(atlas?"container.wayfarer.atlas":"container.wayfarer.bench")));
    }
    private static Workplace place(AbstractContainerMenu menu){
        return menu instanceof Table bench?bench.session:menu instanceof MapDesk map?map.session:null;
    }
    static boolean occupied(Level world,BlockPos at){
        for(var user:world.players()){
            var place=place(user.containerMenu);
            if(place!=null&&at.equals(place.at()))return true;
        }
        return false;
    }
    static boolean inUse(AbstractContainerMenu menu,Drive d) {
        return place(menu) instanceof Session session && session.drive==d
            || menu instanceof Drawers drawers && drawers.session.drive==d && drawers.session.part!=null;
    }
    private static final class Table extends CraftingMenu {
        final Workplace session;
        Table(int id,Inventory inv,Workplace s) {
            super(id,inv,ContainerLevelAccess.create(inv.player.level(),s.at()));
            session=s;
        }
        public boolean stillValid(Player player) {return session.valid(player);}
    }
    private static final class MapDesk extends CartographyTableMenu {
        final Workplace session;
        MapDesk(int id,Inventory inv,Workplace s) {
            super(id,inv,ContainerLevelAccess.create(inv.player.level(),s.at()));
            session=s;
        }
        public boolean stillValid(Player player) {return session.valid(player);}
    }
    private static final class Drawers extends ChestMenu {
        final Session session;
        Drawers(int id,Inventory inv,Session s) {
            super(MenuType.GENERIC_9x3,id,inv,s.cabinet.contents,3);
            session=s;
        }
        public boolean stillValid(Player player) {return session.valid(player);}
    }
}
