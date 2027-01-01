package net.cloudysmp.client.mixin;

import net.cloudysmp.client.Freelook;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// while freelooking the mouse does not turn you
@Mixin(targets = "net.minecraft.world.entity.Entity")
public class LookMixin {
    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
    private void cloudy$look(double x, double y, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && Freelook.turn(x, y)) ci.cancel();
    }
}
