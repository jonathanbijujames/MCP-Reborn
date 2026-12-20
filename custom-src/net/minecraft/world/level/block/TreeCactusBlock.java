package net.minecraft.world.level.block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class TreeCactusBlock extends CactusBlock implements BonemealableBlock {
    private static final BooleanProperty TREE = BooleanProperty.create("tree");
    private static final EnumProperty<Direction> PARENT = EnumProperty.create("parent", Direction.class);
    private static final Direction[] DIRECTIONS = {
        Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    public TreeCactusBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TREE, false).setValue(PARENT, Direction.DOWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TREE, PARENT);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!state.getValue(TREE)) {
            return super.canSurvive(state, level, pos);
        }

        Direction parent = state.getValue(PARENT);
        BlockState support = level.getBlockState(pos.relative(parent));
        return support.is(this) && support.getValue(TREE)
            || parent == Direction.DOWN && support.is(BlockTags.SUPPORTS_CACTUS);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(TREE)) {
            super.randomTick(state, level, pos, random);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return !state.getValue(TREE) && createGrowthPlan(level, pos) != null;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return isValidBonemealTarget(level, pos, state, source);
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        GrowthPlan plan = createGrowthPlan(level, pos);
        if (plan == null) {
            return;
        }

        // The insertion order places the trunk and each arm from its support outward.
        for (Map.Entry<BlockPos, BlockState> segment : plan.segments().entrySet()) {
            level.setBlockAndUpdate(segment.getKey(), segment.getValue());
        }

        BlockState leaves = Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (BlockPos tip : plan.tips()) {
            for (Direction direction : DIRECTIONS) {
                placeInAir(level, tip.relative(direction), leaves);
                placeInAir(level, tip.below().relative(direction), leaves);
            }
            placeInAir(level, tip.above(), Blocks.CACTUS_FLOWER.defaultBlockState());
        }
    }

    private GrowthPlan createGrowthPlan(LevelReader level, BlockPos pos) {
        BlockPos root = pos;
        while (isOrdinaryCactus(level.getBlockState(root.below()))) {
            root = root.below();
        }
        if (!level.getBlockState(root.below()).is(BlockTags.SUPPORTS_CACTUS)) {
            return null;
        }

        int oldHeight = 0;
        while (isOrdinaryCactus(level.getBlockState(root.above(oldHeight)))) {
            oldHeight++;
        }

        int height = Math.max(oldHeight + 2, 7 + Math.floorMod(root.getX() + root.getZ(), 2));
        int firstDirection = Math.floorMod(root.getX() * 31 + root.getZ(), DIRECTIONS.length);
        Map<BlockPos, BlockState> segments = new LinkedHashMap<>();
        List<BlockPos> tips = new ArrayList<>();

        for (int index = 0; index < height; index++) {
            segments.put(root.above(index), treeState(Direction.DOWN));
        }
        tips.add(root.above(height - 1));

        for (int branch = 0; branch < 3; branch++) {
            Direction direction = DIRECTIONS[(firstDirection + branch) % DIRECTIONS.length];
            BlockPos joint = root.above(height - 5 + branch);
            BlockPos elbow = joint.relative(direction, 2);
            segments.put(joint.relative(direction), treeState(direction.getOpposite()));
            segments.put(elbow, treeState(direction.getOpposite()));
            segments.put(elbow.above(), treeState(Direction.DOWN));
            segments.put(elbow.above(2), treeState(Direction.DOWN));
            tips.add(elbow.above(2));
        }

        for (BlockPos target : segments.keySet()) {
            if (!level.isInsideBuildHeight(target) || !level.hasChunkAt(target)) {
                return null;
            }
            BlockState existing = level.getBlockState(target);
            boolean existingTrunk = target.getX() == root.getX() && target.getZ() == root.getZ()
                && isOrdinaryCactus(existing);
            boolean oldFlower = target.equals(root.above(oldHeight)) && existing.is(Blocks.CACTUS_FLOWER);
            if (!existing.isAir() && !existingTrunk && !oldFlower) {
                return null;
            }
        }
        return new GrowthPlan(segments, tips);
    }

    private boolean isOrdinaryCactus(BlockState state) {
        return state.is(this) && !state.getValue(TREE);
    }

    private BlockState treeState(Direction parent) {
        return defaultBlockState().setValue(TREE, true).setValue(PARENT, parent);
    }

    private static void placeInAir(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.isInsideBuildHeight(pos) && level.hasChunkAt(pos) && level.isEmptyBlock(pos)) {
            level.setBlockAndUpdate(pos, state);
        }
    }

    private record GrowthPlan(Map<BlockPos, BlockState> segments, List<BlockPos> tips) {
    }
}
