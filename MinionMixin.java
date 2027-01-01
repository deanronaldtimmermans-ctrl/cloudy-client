package net.cloudysmp.client.mixin;

import net.cloudysmp.client.Mini;
import net.cloudysmp.client.Nametags;
import net.cloudysmp.client.OwnElytra;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class MinionMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
    private void cloudy$shrink(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
        boolean mine = (Object) entity == Minecraft.getInstance().player;
        OwnElytra.remember(state, mine);
        Nametags.remember(entity, state);
        if (mine) state.scale *= Mini.factor();
    }
}
