package net.cloudysmp.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.cloudysmp.client.Opt;
import net.cloudysmp.client.Settings;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public class FireMixin {
    @Inject(method = "submitFire", at = @At("HEAD"))
    private static void cloudy$start(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        pose.pushPose();
        if (Settings.on("Low Fire")) pose.translate(0.0F, Opt.get("Low Fire", "height") / 100.0F, 0.0F);
    }

    @Inject(method = "submitFire", at = @At("RETURN"))
    private static void cloudy$end(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        pose.popPose();
    }
}
