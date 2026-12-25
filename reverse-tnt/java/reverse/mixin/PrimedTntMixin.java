package reverse.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import reverse.ReverseTnt;
import reverse.Vortex;

@Mixin(PrimedTnt.class)
abstract class PrimedTntMixin {
    @Unique private Vortex reverseTnt$vortex;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void implode(CallbackInfo ci) {
        PrimedTnt tnt = (PrimedTnt) (Object) this;
        if (!tnt.getBlockState().is(ReverseTnt.BLOCK)) return;

        ci.cancel();
        int remaining = tnt.getFuse() - 1;
        tnt.setFuse(remaining);
        if (tnt.level() instanceof ServerLevel server && server.getGameRules().get(GameRules.TNT_EXPLODES)) {
            if (reverseTnt$vortex == null) reverseTnt$vortex = new Vortex(tnt);
            reverseTnt$vortex.tick(server, remaining);
        }
        if (remaining <= 0) tnt.discard();
    }
}
