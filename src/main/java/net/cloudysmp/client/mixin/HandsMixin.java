package net.cloudysmp.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.cloudysmp.client.Opt;
import net.cloudysmp.client.Settings;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HandsMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void cloudy$start(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose,
            @Local(argsOnly = true) ItemStack stack) {
        pose.pushPose();
        if (Settings.on("Custom Shield") && stack.is(Items.SHIELD)) {
            pose.translate(Opt.get("Custom Shield", "side") / 100.0F,
                    Opt.get("Custom Shield", "height") / 100.0F,
                    (Opt.get("Custom Shield", "size") - 100) / 125.0F);
        }
        // further from the camera looks smaller
        if (Settings.on("Small Items")) {
            pose.translate(0.0F, 0.0F, -Opt.get("Small Items", "amount") / 100.0F);
        }
        if (Settings.on("Low Hands and Shield")) {
            pose.translate(Opt.get("Low Hands and Shield", "side") / 100.0F,
                    Opt.get("Low Hands and Shield", "height") / 100.0F, 0.0F);
        }
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void cloudy$end(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        pose.popPose();
    }
}
