package net.minecraft.world.level.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private static final int TRUNK_STAGE = 1;
    private static final int BRANCH_STAGE = 2;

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
        return createGrowthPlan(level, pos) != null;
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
        int placed = 0;
        for (Map.Entry<BlockPos, BlockState> segment : plan.segments().entrySet()) {
            if (plan.stage() == TRUNK_STAGE && placed == plan.trunkSize()) {
                break;
            }
            level.setBlockAndUpdate(segment.getKey(), segment.getValue());
            placed++;
        }

        if (plan.stage() <= BRANCH_STAGE) {
            level.setBlockAndUpdate(plan.root(), treeState(Direction.DOWN).setValue(AGE, plan.stage()));
            return;
        }

        for (Canopy canopy : plan.canopies()) {
            placeInAir(level, canopy.tip().above(), Blocks.CACTUS_FLOWER.defaultBlockState());
        }
        for (Canopy canopy : plan.canopies()) {
            growCanopy(level, canopy);
        }
    }

    private GrowthPlan createGrowthPlan(LevelReader level, BlockPos pos) {
        BlockPos root = findRoot(level, pos);
        if (root == null) {
            return null;
        }

        BlockState rootState = level.getBlockState(root);
        boolean growingTree = rootState.getValue(TREE);
        // AGE is unused by grown tree segments. On the root, 1 and 2 preserve progress
        // between applications and across saves; 0 is a finished or legacy tree.
        int stage = growingTree ? rootState.getValue(AGE) + 1 : TRUNK_STAGE;
        if (growingTree && (stage < BRANCH_STAGE || stage > BRANCH_STAGE + 1)) {
            return null;
        }
        int oldHeight = 0;
        while (isTrunk(level.getBlockState(root.above(oldHeight)), growingTree)) {
            oldHeight++;
        }

        int height = Math.max(oldHeight + (growingTree ? 0 : 2), 20 + Math.floorMod(root.getX() + root.getZ(), 5));
        int firstDirection = Math.floorMod(root.getX() * 31 + root.getZ(), DIRECTIONS.length);
        Map<BlockPos, BlockState> segments = new LinkedHashMap<>();
        List<Canopy> canopies = new ArrayList<>();

        for (int index = 0; index < height; index++) {
            segments.put(root.above(index), treeState(Direction.DOWN));
        }
        // A broad, stepped base tapers into the central spire.
        for (int y = 0; y < height / 2; y++) {
            BlockPos center = root.above(y);
            for (Direction direction : DIRECTIONS) {
                BlockPos side = center.relative(direction);
                segments.put(side, treeState(direction.getOpposite()));
                if (y < 5) {
                    Direction clockwise = direction.getClockWise();
                    segments.put(side.relative(clockwise), treeState(clockwise.getOpposite()));
                }
                if (y < 3) {
                    segments.put(side.relative(direction), treeState(direction.getOpposite()));
                }
            }
        }
        int trunkSize = segments.size();
        canopies.add(new Canopy(root.above(height - 1), 5, 3));

        // Broad lower boughs with ascending ends and smaller secondary branches.
        for (int branch = 0; branch < 4; branch++) {
            Direction direction = DIRECTIONS[(firstDirection + branch) % DIRECTIONS.length];
            BlockPos joint = root.above(height / 2 + branch % 2);
            BlockPos tip = growBranch(segments, joint, direction, 6 + branch % 2, 3);
            canopies.add(new Canopy(tip, 4, 2));

            Direction forkDirection = branch % 2 == 0 ? direction.getClockWise() : direction.getCounterClockWise();
            BlockPos fork = growBranch(segments, tip.below(2), forkDirection, 3, 1);
            canopies.add(new Canopy(fork, 3, 2));

            BlockPos upperJoint = root.above(height - 6 - branch % 2);
            BlockPos upperTip = growBranch(segments, upperJoint, direction, 4, 2);
            canopies.add(new Canopy(upperTip, 3, 2));
        }

        for (BlockPos target : segments.keySet()) {
            if (!level.isInsideBuildHeight(target) || !level.hasChunkAt(target)) {
                return null;
            }
            BlockState existing = level.getBlockState(target);
            boolean existingTrunk = target.getX() == root.getX() && target.getZ() == root.getZ()
                && isOrdinaryCactus(existing);
            boolean existingTreeSegment = growingTree && existing.is(this) && existing.getValue(TREE)
                && existing.getValue(PARENT) == segments.get(target).getValue(PARENT);
            boolean oldFlower = target.equals(root.above(oldHeight)) && existing.is(Blocks.CACTUS_FLOWER);
            if (!existing.isAir() && !existingTrunk && !existingTreeSegment && !oldFlower) {
                return null;
            }
        }
        return new GrowthPlan(root, stage, trunkSize, segments, canopies);
    }

    private BlockPos findRoot(LevelReader level, BlockPos pos) {
        Set<BlockPos> visited = new HashSet<>();
        BlockPos cursor = pos;
        while (level.isInsideBuildHeight(cursor) && level.hasChunkAt(cursor) && visited.add(cursor)) {
            BlockState segment = level.getBlockState(cursor);
            if (!segment.is(this)) {
                return null;
            }
            Direction parent = segment.getValue(TREE) ? segment.getValue(PARENT) : Direction.DOWN;
            BlockPos next = cursor.relative(parent);
            if (!level.hasChunkAt(next)) {
                return null;
            }
            BlockState support = level.getBlockState(next);
            if (parent == Direction.DOWN && support.is(BlockTags.SUPPORTS_CACTUS) && !support.is(this)) {
                return cursor;
            }
            cursor = next;
        }
        return null;
    }

    private boolean isTrunk(BlockState state, boolean growingTree) {
        return state.is(this) && state.getValue(TREE) == growingTree
            && (!growingTree || state.getValue(PARENT) == Direction.DOWN);
    }

    private BlockPos growBranch(Map<BlockPos, BlockState> segments, BlockPos joint, Direction direction, int reach, int rise) {
        BlockPos cursor = joint;
        for (int step = 1; step <= reach; step++) {
            cursor = cursor.relative(direction);
            segments.putIfAbsent(cursor, treeState(direction.getOpposite()));
            if (step % 2 == 0) {
                cursor = cursor.above();
                segments.putIfAbsent(cursor, treeState(Direction.DOWN));
            }
        }
        for (int step = 0; step < rise; step++) {
            cursor = cursor.above();
            segments.putIfAbsent(cursor, treeState(Direction.DOWN));
        }
        return cursor;
    }

    private static void growCanopy(ServerLevel level, Canopy canopy) {
        BlockState acacia = Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState azalea = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState flowering = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int radius = canopy.radius();
        int depth = canopy.depth();
        for (int y = -depth; y <= depth; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos target = canopy.tip().offset(x, y, z);
                    double distance = (x * x + z * z) / (double)(radius * radius)
                        + y * y / (double)(depth * depth);
                    int variation = Math.floorMod((int)target.asLong() ^ target.getY() * 37 ^ target.getZ() * 17, 11);
                    // Irregular edges and flowering upper surfaces give each crown texture.
                    if (distance > 1.0 || distance > 0.78 && variation < 3) {
                        continue;
                    }
                    BlockState leaves = y >= 0 && variation < 4 ? flowering : variation < 7 ? azalea : acacia;
                    placeInAir(level, target, leaves);
                }
            }
        }
        // A few tapered sprays hang beneath the outer foliage.
        for (Direction direction : DIRECTIONS) {
            BlockPos edge = canopy.tip().relative(direction, radius - 1).below();
            placeInAir(level, edge.below(), acacia);
            if (Math.floorMod(edge.getX() + edge.getZ(), 2) == 0) {
                placeInAir(level, edge.below(2), azalea);
            }
        }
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

    private record Canopy(BlockPos tip, int radius, int depth) {
    }

    private record GrowthPlan(BlockPos root, int stage, int trunkSize, Map<BlockPos, BlockState> segments, List<Canopy> canopies) {
    }
}
