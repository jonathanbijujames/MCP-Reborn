package reverse.mixin;

import com.mojang.math.Transformation;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccess {
    @Invoker void invokeSetTransformation(Transformation transform);
    @Invoker void invokeSetTransformationInterpolationDuration(int ticks);
    @Invoker void invokeSetTransformationInterpolationDelay(int ticks);
}
