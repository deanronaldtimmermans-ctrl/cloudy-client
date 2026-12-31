package net.cloudysmp.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.cloudysmp.client.OwnElytra;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// with Wings on, your wings are your elytra: the game's own elytra is not drawn on you
@Mixin(targets = "net.minecraft.client.renderer.entity.layers.WingsLayer")
public class ElytraMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void cloudy$hide(CallbackInfo ci, @Local(argsOnly = true) HumanoidRenderState state) {
        if (OwnElytra.hide(state)) ci.cancel();
    }
}
