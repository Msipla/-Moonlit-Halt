package dev.mispla.wayfarer;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

public final class Wayfarer implements ModInitializer {
    static final ResourceLocation CONTROL = id("control"), STATUS = id("status");
    static ResourceLocation id(String path) { return new ResourceLocation("wayfarer", path); }
    static final Block CORE = new Keel();
    static final Block PANEL = plate(0), TRIM = plate(0), JET = plate(12), TREAD = plate(0), TURBINE = plate(0);
    static final Item KIT = new Kit();
    static BlockEntityType<Drive> TYPE;

    private static BlockBehaviour.Properties metal(int light) {
        return BlockBehaviour.Properties.of().strength(-1, 3600000).sound(SoundType.NETHERITE_BLOCK)
            .pushReaction(PushReaction.BLOCK).noLootTable().lightLevel(s -> light);
    }
    private static Block plate(int light) { return new Block(metal(light)); }

    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, id("keel"), CORE);
        Registry.register(BuiltInRegistries.BLOCK, id("panel"), PANEL);
        Registry.register(BuiltInRegistries.BLOCK, id("trim"), TRIM);
        Registry.register(BuiltInRegistries.BLOCK, id("jet"), JET);
        Registry.register(BuiltInRegistries.BLOCK, id("tread"), TREAD);
        Registry.register(BuiltInRegistries.BLOCK, id("turbine"), TURBINE);
        Registry.register(BuiltInRegistries.ITEM, id("kit"), KIT);
        TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("keel"),
            FabricBlockEntityTypeBuilder.create(Drive::new, CORE).build());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> e.accept(KIT));
        ServerPlayNetworking.registerGlobalReceiver(CONTROL, (server, player, handler, data, sender) -> {
            int action = data.readByte();
            server.execute(() -> {
                if(action>=50 && action<50+Design.CONFIGURATIONS && player.getMainHandItem().is(KIT) && player.mayBuild()) {
                    var kit=player.getMainHandItem();
                    kit.getOrCreateTag().putInt("Blueprint",action-50);
                    player.displayClientMessage(Component.literal(Design.chosen(kit).title+" · 方案已装入展开器"),true);
                    return;
                }
                Drive drive = Drive.aboard(player);
                if (drive != null && drive.getLevel() == player.level()) drive.input(player, action);
            });
        });
    }

    private static final class Keel extends Block implements EntityBlock {
        Keel() { super(metal(7)); }
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Drive(pos, state); }
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide || type != TYPE) return null;
            return (world, pos, block, be) -> ((Drive)be).tick((ServerLevel) world);
        }
    }

    private static final class Kit extends Item {
        Kit() { super(new Properties().stacksTo(1)); }
        public void appendHoverText(ItemStack kit, Level world, java.util.List<Component> lines, TooltipFlag flag) {
            var d=Design.chosen(kit);
            lines.add(Component.literal(d.title+" · "+d.purpose+"  /  主手按 G 配置"));
            lines.add(Component.literal("向北展开 · 从南端登舱 · 部署前留出净空"));
        }
        public InteractionResult useOn(UseOnContext ctx) {
            var player = ctx.getPlayer();
            if (player == null || !player.mayBuild()) return InteractionResult.FAIL;
            if (ctx.getLevel() instanceof ServerLevel world) {
                String error = Hull.launch(world, ctx.getClickedPos(), player, Design.settings(ctx.getItemInHand()));
                if (error != null) {
                    player.displayClientMessage(Component.literal(error), true);
                    return InteractionResult.FAIL;
                }
                if (!player.isCreative()) ctx.getItemInHand().shrink(1);
                player.displayClientMessage(Component.literal("远行屋已展开 · 从南端登舱，按 G 查看驾驶台"), false);
            }
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }
    }
}
