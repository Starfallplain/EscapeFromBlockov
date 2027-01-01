package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.extraction.ExtractionPoint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** A six-chunk freight yard. All coordinates are local to a fresh void level. */
final class DemoYard {
    static final BlockPos ENTRY = new BlockPos(15, 80, 5);
    static final BlockPos EXIT = new BlockPos(15, 80, 40);
    static final BlockPos GUARD_HOME = new BlockPos(22, 80, 24);
    static final BlockPos GUARD_PATROL_A = new BlockPos(8, 80, 24);
    static final BlockPos GUARD_PATROL_B = new BlockPos(22, 80, 24);
    static final int RADIUS = 2;

    private final ServerLevel level;

    DemoYard(ServerLevel level) {
        this.level = level;
    }

    ExtractionPoint build() {
        return build("south_gate");
    }

    ExtractionPoint build(String gateId) {
        box(0, 78, 0, 30, 78, 46, Blocks.BEDROCK);
        box(0, 79, 0, 30, 79, 46, Blocks.GRAY_CONCRETE);
        for (int x : new int[]{0, 30}) {
            box(x, 80, 0, x, 83, 46, Blocks.STONE_BRICKS);
            for (int z = 2; z < 46; z += 7) {
                box(x, 80, z, x, 85, z, Blocks.POLISHED_ANDESITE);
                put(x, 86, z, Blocks.SEA_LANTERN);
            }
        }
        for (int z : new int[]{0, 46}) {
            box(0, 80, z, 30, 83, z, Blocks.STONE_BRICKS);
        }

        // Loading lanes, arrows and recessed lights are visible in either day or night.
        for (int x : new int[]{11, 19}) {
            for (int z = 4; z < 45; z++) {
                put(x, 79, z, z % 5 == 0 ? Blocks.SEA_LANTERN : Blocks.YELLOW_CONCRETE);
            }
        }
        for (int z = 9; z < 37; z += 8) {
            for (int i = 0; i <= 2; i++) {
                put(15 - i, 79, z - i, Blocks.WHITE_CONCRETE);
                put(15 + i, 79, z - i, Blocks.WHITE_CONCRETE);
            }
        }
        container(3, 80, 6, Blocks.BLUE_CONCRETE);
        container(3, 84, 6, Blocks.CYAN_TERRACOTTA);
        container(21, 80, 12, Blocks.RED_TERRACOTTA);
        container(5, 80, 26, Blocks.ORANGE_TERRACOTTA);
        container(22, 80, 30, Blocks.CYAN_CONCRETE);
        container(22, 84, 30, Blocks.BLUE_TERRACOTTA);

        // Bridge crane and suspended load, clear of the central walking lane.
        for (int x : new int[]{2, 28}) {
            box(x, 80, 21, x, 90, 22, Blocks.YELLOW_TERRACOTTA);
            box(x, 80, 21, x, 81, 22, Blocks.BLACK_CONCRETE);
        }
        box(1, 90, 21, 29, 91, 22, Blocks.YELLOW_CONCRETE);
        box(6, 89, 21, 9, 90, 22, Blocks.DEEPSLATE_TILES);
        for (int x : new int[]{7, 8}) box(x, 86, 21, x, 88, 21, Blocks.CHAIN);
        box(6, 83, 20, 9, 85, 22, Blocks.STRIPPED_SPRUCE_LOG);
        for (int x : new int[]{11, 19}) put(x, 89, 21, Blocks.SEA_LANTERN);

        // The marked floor and the server's extraction test share the same bounds.
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                put(EXIT.getX() + x, EXIT.getY() - 1, EXIT.getZ() + z,
                        Math.abs(x) == RADIUS && Math.abs(z) == RADIUS
                                ? Blocks.SEA_LANTERN : Blocks.LIME_CONCRETE);
            }
        }
        for (int x : new int[]{12, 18}) {
            box(x, 80, 38, x, 84, 38, Blocks.GREEN_CONCRETE);
            put(x, 83, 38, Blocks.SEA_LANTERN);
            put(x, 86, 38, Blocks.SEA_LANTERN);
        }
        box(12, 85, 38, 18, 85, 38, Blocks.LIME_CONCRETE);
        box(13, 80, 45, 17, 83, 45, Blocks.IRON_BLOCK);
        for (int x = 12; x <= 18; x++) {
            put(x, 84, 45, x % 2 == 0 ? Blocks.YELLOW_CONCRETE : Blocks.BLACK_CONCRETE);
        }
        return new ExtractionPoint(gateId, EXIT);
    }

    private void container(int x, int y, int z, Block color) {
        box(x, y, z, x + 4, y + 3, z + 9, color);
        for (int side : new int[]{x, x + 4}) {
            for (int rib = z; rib <= z + 9; rib += 3) {
                box(side, y, rib, side, y + 3, rib, Blocks.POLISHED_DEEPSLATE);
            }
        }
        for (int end : new int[]{z, z + 9}) {
            box(x + 2, y, end, x + 2, y + 3, end, Blocks.LIGHT_GRAY_CONCRETE);
            put(x + 1, y + 2, end, Blocks.WHITE_CONCRETE);
        }
    }

    private void box(int x, int y, int z, int endX, int endY, int endZ, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(x, y, z, endX, endY, endZ)) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void put(int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
