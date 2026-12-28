package net.cloudysmp.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.cloudysmp.client.Settings;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HandsMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void cloudy$start(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        pose.pushPose();
        // further from the camera looks smaller
        if (Settings.on("Small Items")) pose.translate(0.0F, 0.0F, -0.3F);
        if (Settings.on("Low Hands and Shield")) pose.translate(0.0F, -0.18F, 0.0F);
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void cloudy$end(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        pose.popPose();
    }
}
