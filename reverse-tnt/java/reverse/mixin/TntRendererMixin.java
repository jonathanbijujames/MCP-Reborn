package reverse.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import reverse.Horizon;
import reverse.ReverseTnt;

@Mixin(TntRenderer.class)
abstract class TntRendererMixin {
    @Inject(method = "createRenderState()Lnet/minecraft/client/renderer/entity/state/TntRenderState;", at = @At("HEAD"), cancellable = true)
    private void createState(CallbackInfoReturnable<TntRenderState> result) {
        result.setReturnValue(new Horizon.State());
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/PrimedTnt;Lnet/minecraft/client/renderer/entity/state/TntRenderState;F)V", at = @At("TAIL"))
    private void identify(PrimedTnt tnt, TntRenderState state, float partialTick, CallbackInfo ci) {
        ((Horizon.State) state).reverse = tnt.getBlockState().is(ReverseTnt.BLOCK);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/TntRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD"), cancellable = true)
    private void draw(TntRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (state instanceof Horizon.State hole && hole.reverse) {
            Horizon.submit(state, poses, collector, camera);
            ci.cancel();
        }
    }
}
