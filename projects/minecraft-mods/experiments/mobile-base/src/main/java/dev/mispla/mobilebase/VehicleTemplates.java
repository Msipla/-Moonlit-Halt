package dev.mispla.mobilebase;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

public final class VehicleTemplates implements ModInitializer {
    private static final SimpleCommandExceptionType MISSING = error("missing");
    private static final SimpleCommandExceptionType BOUNDARY = error("boundary");
    private static final SimpleCommandExceptionType OCCUPIED = error("occupied");
    private static final SimpleCommandExceptionType FAILED = error("failed");

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> {
            var command = Commands.literal("mobilebase_template")
                .requires(source -> source.hasPermission(2) && source.getPlayer() != null && source.getPlayer().isCreative());
            for (var name : List.of("rv", "boat", "aircraft", "submarine")) {
                command.then(Commands.literal(name)
                    .then(Commands.argument("origin", BlockPosArgument.blockPos())
                        .executes(ctx -> place(ctx.getSource(), name, BlockPosArgument.getBlockPos(ctx, "origin")))));
            }
            dispatcher.register(command);
        });
    }

    private static int place(CommandSourceStack source, String name, BlockPos origin)
            throws CommandSyntaxException {
        var level = source.getLevel();
        var template = level.getStructureManager().get(new ResourceLocation("mobilebase", name))
            .orElseThrow(MISSING::create);
        var settings = new StructurePlaceSettings().setIgnoreEntities(true);
        var bounds = template.getBoundingBox(settings, origin);
        var minimum = new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
        var maximum = new BlockPos(bounds.maxX(), bounds.maxY(), bounds.maxZ());
        var border = level.getWorldBorder();

        if (level.isOutsideBuildHeight(minimum) || level.isOutsideBuildHeight(maximum)
                || minimum.getX() < border.getMinX() || maximum.getX() + 1 > border.getMaxX()
                || minimum.getZ() < border.getMinZ() || maximum.getZ() + 1 > border.getMaxZ()) {
            throw BOUNDARY.create();
        }
        for (var position : BlockPos.betweenClosed(minimum, maximum)) {
            if (!level.hasChunk(position.getX() >> 4, position.getZ() >> 4) || VSGameUtilsKt.isBlockInShipyard(level, position)) {
                throw BOUNDARY.create();
            }
            if (!level.getBlockState(position).isAir()) throw OCCUPIED.create();
        }
        var volume = new AABB(minimum, maximum.offset(1, 1, 1));
        if (!level.getEntities(null, volume).isEmpty()
                || VSGameUtilsKt.getShipsIntersecting(level, volume).iterator().hasNext()) {
            throw OCCUPIED.create();
        }
        if (!template.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS)) {
            throw FAILED.create();
        }
        source.sendSuccess(() -> Component.translatable("mobilebase.template.placed"), false);
        return 1;
    }

    private static SimpleCommandExceptionType error(String reason) {
        return new SimpleCommandExceptionType(Component.translatable("mobilebase.template." + reason));
    }
}
