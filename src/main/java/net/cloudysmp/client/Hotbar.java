package net.cloudysmp.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

// dark purple hotbar, with your armor next to it
final class Hotbar {
    static boolean custom() {
        var p = Minecraft.getInstance().player;
        return Settings.on("Custom Hotbar") && p != null && !p.isSpectator();
    }

    static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        int left = g.guiWidth() / 2 - 91, top = g.guiHeight() - 22;
        Theme.box(g, left - 1, top - 1, 184, 23, 0xD81E1730);
        int selected = p.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            int x = left + 1 + i * 20;
            if (i == selected) {
                Theme.box(g, x - 1, top, 22, 21, Theme.light());
                Theme.box(g, x + 1, top + 2, 18, 17, 0xFF4A2D7A);
            } else {
                Theme.box(g, x + 1, top + 2, 18, 17, 0xC034264F);
            }
            item(g, mc, p.getInventory().getItem(i), x + 2, top + 3);
        }
        ItemStack off = p.getOffhandItem();
        if (!off.isEmpty()) {
            Theme.box(g, left - 27, top - 1, 23, 23, 0xD81E1730);
            item(g, mc, off, left - 24, top + 3);
        }
    }

    private static void item(GuiGraphicsExtractor g, Minecraft mc, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        g.item(stack, x, y);
        g.itemDecorations(mc.font, stack, x, y);
    }

    // small armor icons with the durability that is left, left of the hotbar
    static void armor(GuiGraphicsExtractor g) {
        if (!Settings.on("Armor By Hotbar")) return;
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || p.isSpectator()) return;
        int x = g.guiWidth() / 2 - 91 - 66, y = g.guiHeight() - 46;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = p.getItemBySlot(slots[i]);
            if (stack.isEmpty()) continue;
            int sy = y + i * 11;
            g.pose().pushMatrix();
            g.pose().translate((float) x, (float) sy);
            g.pose().scale(0.65F, 0.65F);
            g.item(stack, 0, 0);
            g.pose().popMatrix();
            if (!stack.isDamageableItem()) continue;
            int percent = CloudyClient.percent(stack);
            int color = percent > 50 ? 0xFFFFFFFF : percent > 20 ? 0xFFFFE14D : 0xFFFF5555;
            Theme.text(g, mc.font, String.valueOf(stack.getMaxDamage() - stack.getDamageValue()), x + 13, sy + 2,
                    color);
        }
    }
}
