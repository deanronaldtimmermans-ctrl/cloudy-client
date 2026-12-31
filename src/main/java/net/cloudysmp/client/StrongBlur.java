package net.cloudysmp.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/*
 * Turns the game's "Menu Background Blur" all the way up while your inventory or the BlxnK menu is open,
 * and puts your own setting back when you close it. Looked up by name, so it can never stop the build.
 */
final class StrongBlur {
    private static Object before;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var screen = mc.gui.screen();
            boolean want = Settings.on("Inventory Blur")
                    && (screen instanceof InventoryScreen || screen instanceof MenuScreen);
            if (want == (before != null)) return;
            try {
                Object option = mc.options.getClass().getMethod("menuBackgroundBlurriness").invoke(mc.options);
                if (want) {
                    before = option.getClass().getMethod("get").invoke(option);
                    option.getClass().getMethod("set", Object.class).invoke(option, Integer.valueOf(10));
                } else {
                    option.getClass().getMethod("set", Object.class).invoke(option, before);
                    before = null;
                }
            } catch (ReflectiveOperationException missing) {
                missing.printStackTrace();
            }
        });
    }
}
