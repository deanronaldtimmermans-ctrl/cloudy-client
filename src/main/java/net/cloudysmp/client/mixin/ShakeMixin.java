package net.cloudysmp.client.mixin;

import net.cloudysmp.client.AnchorShake;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// shakes what you see only; your aim stays where it is
@Mixin(targets = "net.minecraft.client.Camera")
public class ShakeMixin {
    @ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private float cloudy$yaw(float yaw) {
        return yaw + AnchorShake.shake(0);
    }

    @ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private float cloudy$pitch(float pitch) {
        return pitch + AnchorShake.shake(1);
    }
}
