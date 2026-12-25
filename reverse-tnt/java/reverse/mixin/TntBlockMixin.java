package reverse.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import reverse.ReverseTnt;

@Mixin(TntBlock.class)
abstract class TntBlockMixin {
    @Redirect(method = "prime(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean markPrimed(Level server, Entity entity, Level level, BlockPos pos,
            LivingEntity source, ItemStack stack) {
        if (level.getBlockState(pos).is(ReverseTnt.BLOCK)) {
            ReverseTnt.arm((PrimedTnt) entity);
        }
        return server.addFreshEntity(entity);
    }

    @ModifyArg(method = "wasExploded",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private Entity markChained(Entity entity) {
        return (Object) this == ReverseTnt.BLOCK ? ReverseTnt.arm((PrimedTnt) entity) : entity;
    }
}
