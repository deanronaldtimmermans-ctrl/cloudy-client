package net.cloudysmp.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/*
 * Turns the game's "Menu Background Blur" all the way up while your inventory or the BlxnK menu is open,
 * and puts your own setting back when you close it.
 */
final class StrongBlur {
    private static Object before;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var screen = mc.screen;
            boolean want = Settings.on("Inventory Blur")
                    && (InventoryStyle.styled(screen) || screen instanceof MenuScreen);
            if (want == (before != null)) return;
            var option = mc.options.menuBackgroundBlurriness();
            if (want) {
                before = option.get();
                option.set(10);
            } else {
                option.set((Integer) before);
                before = null;
            }
        });
    }
}
