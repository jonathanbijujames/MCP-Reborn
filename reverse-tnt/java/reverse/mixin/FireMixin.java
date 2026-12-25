package reverse.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.TntBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import reverse.ReverseTnt;

@Mixin(FireBlock.class)
abstract class FireMixin {

    // Fire replaces its target before calling prime, losing the identity of the TNT.
    @Inject(method = "checkBurnOut", cancellable = true, at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")
    })
    private void ignite(Level level, BlockPos pos, int chance, RandomSource random, int age, CallbackInfo ci) {
        if (level.getBlockState(pos).is(ReverseTnt.BLOCK)) {
            if (TntBlock.prime(level, pos)) level.removeBlock(pos, false);
            ci.cancel();
        }
    }
}
