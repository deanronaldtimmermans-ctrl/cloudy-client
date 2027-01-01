package net.cloudysmp.client;

import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.cloudysmp.client.mixin.ContainerAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

// a dark purple inventory with the world blurred behind it
final class InventoryStyle {
    static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!styled(screen) || !(screen instanceof AbstractContainerScreen<?> inventory)) return;
            ScreenEvents.beforeRender(screen).register((s, g, mouseX, mouseY, delta) -> {
                if (!Settings.on("Inventory Blur")) return;
                try {
                    g.nextStratum();
                    g.blurBeforeThisStratum();
                    g.nextStratum();
                } catch (IllegalStateException alreadyBlurred) {
                    // the game only allows one blur per frame
                }
            });
            ScreenEvents.afterBackground(screen).register((s, g, mouseX, mouseY, delta) -> {
                if (!Settings.on("Glass Inventory")) return;
                ContainerAccessor spot = (ContainerAccessor) inventory;
                draw(g, inventory, spot.blxnk$left(), spot.blxnk$top());
            });
        });
    }

    // your inventory, chests (also /shop, /ah and /orders), the crafting table and shulker boxes
    static boolean styled(Object screen) {
        return screen instanceof InventoryScreen || screen instanceof ContainerScreen
                || screen instanceof CraftingScreen || screen instanceof ShulkerBoxScreen;
    }

    // for chests and tables: a panel as big as their slots
    private static void plain(GuiGraphics g, AbstractContainerScreen<?> screen, int x, int y) {
        int panel = 0xFF1E1730, rim = Theme.light(), bottom = 0;
        for (Slot slot : screen.getMenu().slots) bottom = Math.max(bottom, slot.y);
        int height = bottom + 23;
        Theme.box(g, x - 1, y - 1, 178, height + 2, rim);
        Theme.box(g, x, y, 176, height, panel);
        for (Slot slot : screen.getMenu().slots) slot(g, x + slot.x - 1, y + slot.y - 1, 0xFF34264F, 0xFF4A3670);
        // light strips behind the dark titles, so you can read them
        Theme.box(g, x + 5, y + 4, 166, 12, 0xFFCBB8F0);
        Theme.box(g, x + 5, y + height - 96, 166, 12, 0xFFCBB8F0);
        if (screen instanceof CraftingScreen) {
            g.fill(x + 92, y + 41, x + 106, y + 44, rim);
            g.fill(x + 106, y + 38, x + 108, y + 47, rim);
            g.fill(x + 108, y + 40, x + 110, y + 45, rim);
        }
    }

    private static void draw(GuiGraphics g, AbstractContainerScreen<?> screen, int x, int y) {
        if (!(screen instanceof InventoryScreen)) {
            plain(g, screen, x, y);
            return;
        }
        int panel = 0xFF1E1730, rim = Theme.light();
        // the panel goes around the player model, so you still see yourself
        g.fill(x + 3, y, x + 173, y + 8, panel);
        g.fill(x, y + 3, x + 26, y + 163, panel);
        g.fill(x + 26, y + 78, x + 176, y + 163, panel);
        g.fill(x + 75, y + 8, x + 176, y + 78, panel);
        g.fill(x + 173, y + 3, x + 176, y + 8, panel);
        g.fill(x + 3, y + 163, x + 173, y + 166, panel);
        g.fill(x + 1, y + 1, x + 3, y + 3, panel);
        g.fill(x + 173, y + 1, x + 175, y + 3, panel);
        g.fill(x + 1, y + 163, x + 3, y + 165, panel);
        g.fill(x + 173, y + 163, x + 175, y + 165, panel);
        g.fill(x + 3, y - 1, x + 173, y, rim);
        g.fill(x + 3, y + 166, x + 173, y + 167, rim);
        g.fill(x - 1, y + 3, x, y + 163, rim);
        g.fill(x + 176, y + 3, x + 177, y + 163, rim);
        for (Slot slot : screen.getMenu().slots) slot(g, x + slot.x - 1, y + slot.y - 1, 0xFF34264F, 0xFF4A3670);
        // behind the dark "Crafting" title, so you can read it
        Theme.box(g, x + 94, y + 4, 56, 12, 0xFFCBB8F0);
        g.fill(x + 135, y + 34, x + 146, y + 37, rim); // arrow
        g.fill(x + 146, y + 31, x + 148, y + 40, rim);
        g.fill(x + 148, y + 33, x + 150, y + 38, rim);
    }

    private static void slot(GuiGraphics g, int x, int y, int fill, int edge) {
        g.fill(x + 1, y, x + 17, y + 18, edge);
        g.fill(x, y + 1, x + 18, y + 17, edge);
        g.fill(x + 1, y + 1, x + 17, y + 17, fill);
    }
}
