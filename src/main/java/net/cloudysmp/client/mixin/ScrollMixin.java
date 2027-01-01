package net.cloudysmp.client.mixin;

import net.cloudysmp.client.Freelook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// while freelooking the wheel zooms instead of changing your hotbar slot
@Mixin(targets = "net.minecraft.client.MouseHandler")
public class ScrollMixin {
    @Inject(method = "onScroll(JDD)V", at = @At("HEAD"), cancellable = true)
    private void cloudy$zoom(long window, double x, double y, CallbackInfo ci) {
        if (Freelook.scroll(y)) ci.cancel();
    }
}
