package dev.mispla.wayfarer;

import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** A shipboard smoker. Its draft indicator follows actual motion, not the selected gear. */
final class Galley extends SmokerBlock {
    private static final BooleanProperty DRAFT = BooleanProperty.create("draft");
    static final BooleanProperty READY = BooleanProperty.create("ready");
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 11, 16), box(3, 11, 3, 13, 16, 13));

    Galley() {
        super(Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion()
            .lightLevel(s -> s.getValue(LIT) ? 13 : s.getValue(READY) ? 5 : 0));
        registerDefaultState(defaultBlockState().setValue(DRAFT, false).setValue(READY, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DRAFT, READY);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public void appendHoverText(ItemStack stack, BlockGetter world, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.translatable("tooltip.wayfarer.galley").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.galley.ready").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.galley.assembly").withStyle(ChatFormatting.GRAY));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Oven(pos, state);
    }

    @Override protected void openContainer(Level level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof Oven oven) {
            player.openMenu(oven);
            player.awardStat(Stats.INTERACT_WITH_SMOKER);
        }
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Wayfarer.GALLEY_TYPE, Oven::cook);
    }

    static final class Oven extends AbstractFurnaceBlockEntity {
        Oven(BlockPos pos, BlockState state) {
            super(Wayfarer.GALLEY_TYPE, pos, state, RecipeType.SMOKING);
        }

        @Override protected Component getDefaultName() { return Component.translatable("block.wayfarer.galley"); }
        @Override protected int getBurnDuration(ItemStack fuel) { return super.getBurnDuration(fuel) / 2; }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) {
            return new SmokerMenu(id, inv, this, dataAccess);
        }

        private long nextBell;

        // The output slot is authoritative. A hopper taking food silences the lamp
        // on the following tick, and a cold restart never announces an old meal.
        private void announce(ServerLevel level, BlockPos pos, ItemStack food) {
            if (level.getGameTime() < nextBell) return;
            var ship = VSGameUtilsKt.getLoadedShipManagingPos(level, pos);
            if (ship == null) return;
            nextBell = level.getGameTime() + 300;
            var meal = Component.translatable("message.wayfarer.galley.ready", food.getItem().getDescription())
                .withStyle(ChatFormatting.GOLD);
            for (var player : level.players()) {
                if (!player.isAlive() || player.isSpectator() || player.containerMenu instanceof SmokerMenu) continue;
                var drive = Drive.aboard(player);
                if (drive == null || ship != VSGameUtilsKt.getLoadedShipManagingPos(level, drive.getBlockPos())
                    || !drive.canAnnounceMeal()) continue;
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, .42f, .88f);
                player.displayClientMessage(meal, true);
            }
        }

        private static void cook(Level level, BlockPos pos, BlockState state, Oven oven) {
            if (oven.advance((ServerLevel)level, pos, state, Oven::underWay))
                oven.announce((ServerLevel)level, pos, oven.getItem(SLOT_RESULT));
        }

        private static boolean underWay(ServerLevel level, BlockPos pos) {
            var ship = VSGameUtilsKt.getLoadedShipManagingPos(level, pos);
            return ship != null && !ship.isStatic() && ship.getVelocity().lengthSquared() >= 1;
        }

        boolean advance(ServerLevel level, BlockPos pos, BlockState state, BiPredicate<ServerLevel, BlockPos> moving) {
            // Run the normal recipe, inventory, fuel and XP logic twice only while cooking.
            // Vanilla may change LIT on either pass, so never write back a stale state.
            boolean empty = getItem(SLOT_RESULT).isEmpty();
            serverTick(level, pos, state, this);
            boolean draft = false;
            if (getBlockState().getValue(LIT) && dataAccess.get(DATA_COOKING_PROGRESS) > 0
                    && moving.test(level, pos)) {
                serverTick(level, pos, getBlockState(), this);
                draft = getBlockState().getValue(LIT) && !getItem(SLOT_INPUT).isEmpty();
            }
            var after = getBlockState();
            boolean ready = !getItem(SLOT_RESULT).isEmpty();
            if (after.getValue(DRAFT) != draft || after.getValue(READY) != ready)
                level.setBlock(pos, after.setValue(DRAFT, draft).setValue(READY, ready), Block.UPDATE_CLIENTS);
            return empty && ready;
        }
    }
}
