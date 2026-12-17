package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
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
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 11, 16), box(3, 11, 3, 13, 16, 13));

    Galley() {
        super(Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion()
            .lightLevel(s -> s.getValue(LIT) ? 13 : 0));
        registerDefaultState(defaultBlockState().setValue(DRAFT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DRAFT);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public void appendHoverText(ItemStack stack, BlockGetter world, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.translatable("tooltip.wayfarer.galley").withStyle(ChatFormatting.AQUA));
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

        private static void cook(Level level, BlockPos pos, BlockState state, Oven oven) {
            // Run the normal recipe, inventory, fuel and XP logic twice only while cooking.
            // Vanilla may change LIT on either pass, so never write back a stale state.
            serverTick(level, pos, state, oven);
            boolean draft = false;
            if (oven.getBlockState().getValue(LIT) && oven.dataAccess.get(DATA_COOKING_PROGRESS) > 0) {
                var ship = VSGameUtilsKt.getLoadedShipManagingPos((ServerLevel)level, pos);
                if (ship != null && !ship.isStatic() && ship.getVelocity().lengthSquared() >= 1) {
                    serverTick(level, pos, oven.getBlockState(), oven);
                    draft = oven.getBlockState().getValue(LIT) && !oven.getItem(SLOT_INPUT).isEmpty();
                }
            }
            var after = oven.getBlockState();
            if (after.getValue(DRAFT) != draft)
                level.setBlock(pos, after.setValue(DRAFT, draft), Block.UPDATE_CLIENTS);
        }
    }
}
