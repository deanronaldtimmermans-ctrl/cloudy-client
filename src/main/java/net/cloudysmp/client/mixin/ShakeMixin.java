package net.cloudysmp.client.mixin;

import net.cloudysmp.client.AnchorShake;
import net.cloudysmp.client.Freelook;
import net.cloudysmp.client.Nametags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// the camera: anchor shake and freelook; your aim stays where it is
@Mixin(targets = "net.minecraft.client.Camera")
public class ShakeMixin {
    @ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private float cloudy$yaw(float yaw) {
        return Nametags.seenYaw(Freelook.yaw(yaw) + AnchorShake.shake(0));
    }

    @ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private float cloudy$pitch(float pitch) {
        return Nametags.seenPitch(Freelook.pitch(pitch) + AnchorShake.shake(1));
    }

    @ModifyVariable(method = "getMaxZoom(F)F", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private float cloudy$distance(float distance) {
        return Freelook.distance(distance);
    }
}
