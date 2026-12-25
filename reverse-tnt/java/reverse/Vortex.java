package reverse;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import reverse.mixin.BlockDisplayAccess;
import reverse.mixin.DisplayAccess;

public final class Vortex {
    public static final int DURATION = 60;
    private static final int RANGE = 10;
    private static final int FLIGHT = 8;
    private static final int BLOCK_LIMIT = 128;
    private static final int CHAIN_DELAY = 6;
    private static final int CORE_RADIUS = 3;
    private static final List<BlockPos> OFFSETS = sphere();
    private final Vec3 center;
    private final BlockPos origin;
    private final AABB bounds;
    private int cursor;
    private int chainCursor;
    private int consumed;

    public Vortex(PrimedTnt tnt) {
        center = tnt.position().add(0, 0.5, 0);
        origin = BlockPos.containing(center);
        bounds = AABB.ofSize(center, RANGE * 2, RANGE * 2, RANGE * 2);
    }

    // Visit each position once, from the core outwards, sharing the order across charges.
    private static List<BlockPos> sphere() {
        List<BlockPos> offsets = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(-5, -5, -5, 5, 5, 5)) {
            if (pos.distSqr(BlockPos.ZERO) <= 25) offsets.add(pos.immutable());
        }
        offsets.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
        return List.copyOf(offsets);
    }

    public void tick(ServerLevel level, int remaining) {
        if (remaining == DURATION - 1 || remaining == 4) {
            level.playSound(null, origin, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.4F, remaining == 4 ? 0.6F : 1.6F);
        }
        if (remaining <= DURATION - CHAIN_DELAY && chainCursor < OFFSETS.size()) {
            primeNearby(level);
        }
        if (remaining > FLIGHT + 3 && remaining < DURATION - 4 && consumed < BLOCK_LIMIT && cursor < OFFSETS.size()) {
            absorbBlocks(level);
        }
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (!mob.isAlive() || mob.isSpectator()) continue;
            Vec3 delta = center.subtract(mob.getBoundingBox().getCenter());
            double distance = delta.length();
            if (distance >= RANGE) continue;
            if (remaining <= 4) {
                if (mob instanceof ServerPlayer player && distance <= CORE_RADIUS) {
                    player.stopRiding();
                    player.setDeltaMovement(Vec3.ZERO);
                    player.teleportTo(center.x, level.getMinY() - 65, center.z);
                    player.syncVelocity = true;
                }
                continue;
            }

            // Steer toward a capped velocity and brake near the core to avoid slingshotting.
            double speed = Math.min(distance * 0.38, 1.05 - 0.065 * distance);
            Vec3 desired = delta.normalize().scale(speed).add(0, 0.10, 0);
            mob.setDeltaMovement(mob.getDeltaMovement().lerp(desired, 0.42));
            mob.needsSync = true;
            if (mob instanceof Player) mob.syncVelocity = true;
        }
    }

    // Scan independently of debris limits so a solid wall cannot stop the chain.
    // Each newly primed charge starts its own delayed sweep on the server.
    private void primeNearby(ServerLevel level) {
        int primed = 0;
        for (int checks = 0; checks < 32 && primed < 3 && chainCursor < OFFSETS.size(); checks++) {
            BlockPos pos = origin.offset(OFFSETS.get(chainCursor++));
            if (!level.isLoaded(pos) || !level.getBlockState(pos).is(ReverseTnt.BLOCK)) continue;
            if (TntBlock.prime(level, pos)) {
                level.removeBlock(pos, false);
                primed++;
            }
        }
    }

    private void absorbBlocks(ServerLevel level) {
        int lifted = 0;
        for (int checks = 0; checks < 32 && lifted < 3 && cursor < OFFSETS.size() && consumed < BLOCK_LIMIT; checks++) {
            BlockPos pos = origin.offset(OFFSETS.get(cursor++));
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                    || state.getBlock() instanceof TntBlock || !state.isCollisionShapeFullBlock(level, pos)
                    || state.getDestroySpeed(level, pos) < 0 || state.getBlock().getExplosionResistance() >= 100) continue;

            if (level.removeBlock(pos, false)) {
                level.addFreshEntity(new Debris(level, pos, state, center));
                lifted++;
                consumed++;
            }
        }
    }

    // Vanilla display clients interpolate a single transform. No per-frame packets or item drops.
    private static class Debris extends Display.BlockDisplay {
        private final Vec3 destination;

        Debris(ServerLevel level, BlockPos pos, BlockState state, Vec3 center) {
            super(EntityTypes.BLOCK_DISPLAY, level);
            setPos(pos.getX(), pos.getY(), pos.getZ());
            destination = center.subtract(position());
            ((BlockDisplayAccess) this).invokeSetBlockState(state);
            ((DisplayAccess) this).invokeSetTransformationInterpolationDuration(FLIGHT);
        }

        @Override
        public void tick() {
            super.tick();
            if (tickCount == 2) {
                DisplayAccess display = (DisplayAccess) this;
                display.invokeSetTransformation(new Transformation(destination.toVector3f(), null, new Vector3f(0.01F), null));
                display.invokeSetTransformationInterpolationDelay(0);
            }
            if (tickCount >= FLIGHT + 2) discard();
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }
    }
}
