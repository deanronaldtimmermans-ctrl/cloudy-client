package net.cloudysmp.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// draws your swords as knives and other blades. Only on your screen: the real item never changes
public final class Swords {
    static final String[] STYLES = {"Knife", "Karambit", "Katana", "Dagger", "Butterfly", "Neon"};

    public static ItemStack skin(ItemStack stack) {
        if (!Settings.on("Cool Swords") || stack.isEmpty()) return stack;
        String material = stack.is(Items.NETHERITE_SWORD) ? "netherite" : stack.is(Items.DIAMOND_SWORD) ? "diamond"
                : stack.is(Items.IRON_SWORD) ? "iron" : stack.is(Items.GOLDEN_SWORD) ? "golden"
                : stack.is(Items.COPPER_SWORD) ? "copper" : stack.is(Items.STONE_SWORD) ? "stone"
                : stack.is(Items.WOODEN_SWORD) ? "wooden" : null;
        if (material == null) return stack;
        ItemStack look = stack.copy();
        look.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("cloudyclient",
                STYLES[Opt.get("Cool Swords", "style")].toLowerCase(java.util.Locale.ROOT) + "_" + material));
        return look;
    }
}
