package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Method;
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
            if (screen.getClass().getSimpleName().startsWith("Creative")) return;
            last = null;
            ScreenEvents.beforeExtract(screen).register((s, g, mouseX, mouseY, delta) ->
                    sweep(container, mouseX, mouseY));
        });
    }

    private static void sweep(AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        if (!Settings.on("Fast Mouse")) return;
        Minecraft mc = Minecraft.getInstance();
        boolean shift = InputConstants.isKeyDown(225) || InputConstants.isKeyDown(229);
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
        try {
            Object mouse = mc.getClass().getField("mouseHandler").get(mc);
            return (Boolean) mouse.getClass().getMethod("isLeftPressed").invoke(mouse);
        } catch (ReflectiveOperationException missing) {
            return false;
        }
    }

    // the same as a shift click; looked up by name, so it can never stop the build
    private static void quickMove(Minecraft mc, int menu, int slot) {
        try {
            Object game = mc.getClass().getField("gameMode").get(mc);
            for (Method method : game.getClass().getMethods()) {
                String name = method.getName();
                if (!name.equals("handleContainerInput") && !name.equals("handleInventoryMouseClick")) continue;
                Class<?>[] types = method.getParameterTypes();
                if (types.length != 5 || !types[3].isEnum()) continue;
                for (Object kind : types[3].getEnumConstants()) {
                    if (((Enum<?>) kind).name().equals("QUICK_MOVE")) {
                        method.invoke(game, menu, slot, 0, kind, mc.player);
                        return;
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException failed) {
            failed.printStackTrace();
        }
    }
}
