package net.cloudysmp.client;

import net.minecraft.world.inventory.ClickType;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.cloudysmp.client.mixin.ContainerAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

// like Mouse Tweaks: hold Shift and the left button and sweep over items to move them all
final class FastMouse {
    private static Slot last;

    static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container)) return;
            if (screen instanceof CreativeModeInventoryScreen) return;
            last = null;
            ScreenEvents.beforeRender(screen).register((s, g, mouseX, mouseY, delta) ->
                    sweep(container, mouseX, mouseY));
        });
    }

    private static void sweep(AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        if (!Settings.on("Fast Mouse")) return;
        Minecraft mc = Minecraft.getInstance();
        boolean shift = KeyState.down(340) || KeyState.down(344);
        if (!shift || !leftDown(mc) || !screen.getMenu().getCarried().isEmpty()) {
            last = null;
            return;
        }
        ContainerAccessor spot = (ContainerAccessor) screen;
        int x = mouseX - spot.blxnk$left(), y = mouseY - spot.blxnk$top();
        for (Slot slot : screen.getMenu().slots) {
            if (x < slot.x - 1 || x >= slot.x + 17 || y < slot.y - 1 || y >= slot.y + 17) continue;
            if (slot != last && slot.hasItem()) quickMove(mc, screen.getMenu().containerId, slot.index);
            last = slot;
            return;
        }
    }

    private static boolean leftDown(Minecraft mc) {
        return mc.mouseHandler.isLeftPressed();
    }

    // the same as a shift click
    private static void quickMove(Minecraft mc, int menu, int slot) {
        if (mc.gameMode != null) mc.gameMode.handleInventoryMouseClick(menu, slot, 0, ClickType.QUICK_MOVE, mc.player);
    }
}
