package net.cloudysmp.client.mixin;

import net.cloudysmp.client.Swords;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// the sword in your hand
@Mixin(targets = "net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer")
public class SwordMixin {
    @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private ItemStack cloudy$blade(ItemStack stack) {
        return Swords.skin(stack);
    }
}
