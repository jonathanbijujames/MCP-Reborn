package reverse.mixin;

import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.SpawnTNTDispenseBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import reverse.ReverseTnt;

@Mixin(SpawnTNTDispenseBehavior.class)
abstract class DispenserMixin {
    @Redirect(method = "execute",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean markDispensed(ServerLevel level, Entity entity, BlockSource source, ItemStack stack) {
        if (stack.is(ReverseTnt.BLOCK.asItem())) {
            ReverseTnt.arm((PrimedTnt) entity);
        }
        return level.addFreshEntity(entity);
    }
}
