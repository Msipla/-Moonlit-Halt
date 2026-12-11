package dev.mispla.abyss;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.ConnectingBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;

/** A dry inspection shaft and its signal lamp, above a verified underground footpath. */
final class LampStation {
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private LampStation() {}

    static boolean tryPlace(StructureWorldAccess world, BlockPos foot, Direction backing) {
        var top = world.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG, foot);
        // Select open, dry ground. A single stair approach at grade suits an unstaffed station.
        if (top.getY() < 60 || top.getY() - foot.getY() > 145 || !rockOrSoil(world.getBlockState(top.down()))) return false;
        for (Direction side : Direction.Type.HORIZONTAL) {
            var beside = top.offset(side);
            if (!world.getBlockState(beside).isAir() || !world.getBlockState(beside.up()).isAir()
                    || !world.getBlockState(beside.down()).isSideSolidFullSquare(world, beside.down(), Direction.UP)) return false;
        }
        if (!world.getBlockState(top.offset(backing).up(2)).isAir()
                || !world.getBlockState(top.offset(backing).up(3)).isAir()) return false;

        for (int y = foot.getY(); y < top.getY(); y++) {
            var rung = foot.withY(y);
            var material = world.getBlockState(rung);
            if (!material.isAir() && !rockOrSoil(material)) return false;
            var wall = world.getBlockState(rung.offset(backing));
            if (!wall.isAir() && !rockOrSoil(wall)) return false;
            for (Direction side : Direction.Type.HORIZONTAL) {
                if (!world.getFluidState(rung.offset(side)).isEmpty()) return false;
            }
        }

        var ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, backing.getOpposite());
        for (int y = foot.getY(); y < top.getY(); y++) {
            var rung = foot.withY(y);
            var back = rung.offset(backing);
            if ((y - foot.getY()) % 16 == 0) {
                world.setBlockState(back, GlimmeringAbyss.WARM_WINDOW.getDefaultState(), FLAGS);
            } else if (!world.getBlockState(back).isSideSolidFullSquare(world, back, backing.getOpposite())) {
                world.setBlockState(back, Blocks.DEEPSLATE_BRICKS.getDefaultState(), FLAGS);
            }
            world.setBlockState(rung, ladder, FLAGS);
        }
        world.setBlockState(top, Blocks.SPRUCE_TRAPDOOR.getDefaultState()
                .with(TrapdoorBlock.FACING, backing.getOpposite()), FLAGS);
        var post = top.offset(backing);
        world.setBlockState(post, Blocks.DEEPSLATE_BRICKS.getDefaultState(), FLAGS);
        world.setBlockState(post.up(), Blocks.STRIPPED_DARK_OAK_LOG.getDefaultState(), FLAGS);
        world.setBlockState(post.up(2), GlimmeringAbyss.WARM_WINDOW.getDefaultState(), FLAGS);
        world.setBlockState(post.up(3), Blocks.DEEPSLATE_TILE_SLAB.getDefaultState(), FLAGS);
        placeSurveyLanding(world, foot, top, backing);
        return true;
    }

    // A small cantilever shares the existing post. Its rung and the fall line stay clear.
    private static void placeSurveyLanding(StructureWorldAccess world, BlockPos foot, BlockPos top, Direction backing) {
        for (int y = foot.getY() + 16; y < Math.min(10, top.getY() - 4); y += 16) {
            BlockPos rung = foot.withY(y);
            for (Direction side : new Direction[]{backing.rotateYClockwise(), backing.rotateYCounterclockwise()}) {
                if (!landingFits(world, rung, side, backing)) continue;
                for (int row = 1; row <= 2; row++) {
                    for (int col = -1; col <= 1; col++) {
                        var tile = rung.offset(side, row).offset(backing, col);
                        world.setBlockState(tile.down(), Blocks.DARK_OAK_PLANKS.getDefaultState(), FLAGS);
                        if (row == 2 || col != 0) {
                            var rail = Blocks.IRON_BARS.getDefaultState();
                            if (row == 2 && col < 1) rail = rail.with(ConnectingBlock.FACING_PROPERTIES.get(backing), true);
                            if (row == 2 && col > -1) rail = rail.with(ConnectingBlock.FACING_PROPERTIES.get(backing.getOpposite()), true);
                            if (col != 0) rail = rail.with(ConnectingBlock.FACING_PROPERTIES.get(row == 1 ? side : side.getOpposite()), true);
                            world.setBlockState(tile, rail, FLAGS);
                        }
                    }
                }
                if (Boolean.getBoolean("abyss.shelf.audit"))
                    System.out.printf("ABYSS_SURVEY_LANDING rung=%s deck=%s%n", rung.toShortString(), rung.offset(side).toShortString());
                return;
            }
        }
    }

    private static boolean landingFits(StructureWorldAccess world, BlockPos rung, Direction side, Direction backing) {
        for (int row = 1; row <= 2; row++) {
            for (int col = -1; col <= 1; col++) {
                BlockPos tile = rung.offset(side, row).offset(backing, col);
                if (!world.getBlockState(tile.down()).isAir() || !world.getBlockState(tile).isAir()
                        || !world.getBlockState(tile.up()).isAir()) return false;
            }
        }
        return true;
    }

    private static boolean rockOrSoil(BlockState state) {
        return state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(BlockTags.DIRT)
                || state.isOf(Blocks.DRIPSTONE_BLOCK) || state.isOf(Blocks.GRAVEL)
                || state.isOf(Blocks.CLAY) || state.isIn(BlockTags.SAND)
                || state.isIn(BlockTags.COAL_ORES) || state.isIn(BlockTags.COPPER_ORES)
                || state.isIn(BlockTags.IRON_ORES);
    }
}
